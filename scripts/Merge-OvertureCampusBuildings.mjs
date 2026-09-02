import { readFile, writeFile } from "node:fs/promises";

const [baseMapPath, geoJsonPath, outputPath, placesPath, updatedPlacesPath] = process.argv.slice(2);
if (!baseMapPath || !geoJsonPath || !outputPath) {
  throw new Error("Usage: node scripts/Merge-OvertureCampusBuildings.mjs <base-map.json> <overture-buildings.geojson> <output-map.json> [places.json] [updated-places.json]");
}

const [baseMap, source, placeDatabase] = await Promise.all([
  readFile(baseMapPath, "utf8").then(JSON.parse),
  readFile(geoJsonPath, "utf8").then(JSON.parse),
  placesPath ? readFile(placesPath, "utf8").then(JSON.parse) : Promise.resolve({ places: [] }),
]);

const boundary = baseMap.campusBoundary || [];
if (boundary.length < 3) throw new Error("The base map does not include a campus boundary.");

// Keep the campus outline for visual context, but include the immediately
// adjacent streets and residential blocks so nearby gates and shops can be
// positioned on the same local map.
const mapContext = { minLatitude: 24.8642, minLongitude: 118.659, maxLatitude: 24.8782, maxLongitude: 118.6765 };

function isInsideCampus([longitude, latitude]) {
  let inside = false;
  for (let index = 0, previous = boundary.length - 1; index < boundary.length; previous = index++) {
    const current = boundary[index];
    const earlier = boundary[previous];
    const crossesLatitude = (current.latitude > latitude) !== (earlier.latitude > latitude);
    const intersection = (earlier.longitude - current.longitude) * (latitude - current.latitude) / (earlier.latitude - current.latitude) + current.longitude;
    if (crossesLatitude && longitude < intersection) inside = !inside;
  }
  return inside;
}

function isInsideMapContext([longitude, latitude]) {
  return latitude >= mapContext.minLatitude && latitude <= mapContext.maxLatitude &&
    longitude >= mapContext.minLongitude && longitude <= mapContext.maxLongitude;
}

function ringCenter(ring) {
  const points = ring.slice(0, ring.length > 1 && ring[0][0] === ring.at(-1)[0] && ring[0][1] === ring.at(-1)[1] ? -1 : undefined);
  return [
    points.reduce((total, [longitude]) => total + longitude, 0) / points.length,
    points.reduce((total, [, latitude]) => total + latitude, 0) / points.length,
  ];
}

function distanceMeters(first, second) {
  const latitude = (first.latitude + second.latitude) * Math.PI / 360;
  const x = (first.longitude - second.longitude) * 111320 * Math.cos(latitude);
  const y = (first.latitude - second.latitude) * 110540;
  return Math.hypot(x, y);
}

function pointInsideRing([longitude, latitude], ring) {
  let inside = false;
  for (let index = 0, previous = ring.length - 1; index < ring.length; previous = index++) {
    const [currentLongitude, currentLatitude] = ring[index];
    const [previousLongitude, previousLatitude] = ring[previous];
    const crosses = (currentLatitude > latitude) !== (previousLatitude > latitude);
    if (crosses && longitude < (previousLongitude - currentLongitude) * (latitude - currentLatitude) /
      (previousLatitude - currentLatitude) + currentLongitude) inside = !inside;
  }
  return inside;
}

const sourceBuildingCandidates = (source.features || [])
  .filter((feature) => feature.geometry?.type === "Polygon" && Array.isArray(feature.geometry.coordinates?.[0]))
  .map((feature) => ({
    feature,
    ring: feature.geometry.coordinates[0],
    coordinate: (() => { const center = ringCenter(feature.geometry.coordinates[0]); return { latitude: center[1], longitude: center[0] }; })(),
  }))
  .filter(({ coordinate }) => isInsideMapContext([coordinate.longitude, coordinate.latitude]));

const namedBuildings = (placeDatabase.places || [])
  .filter((place) => place.category === "building")
  .map((place) => ({
    place,
    coordinate: { latitude: Number(place.latitude), longitude: Number(place.longitude) },
  }));
function normalizeName(value) {
  return String(value || "").replace(/[\s·._-]/g, "").toLocaleLowerCase();
}

// Only bind a place to a footprint when the open building data carries the same name.
// Distance-only matching is intentionally avoided: two neighbouring catalog entries can be
// closer to the same unnamed footprint, which would silently put a marker in the wrong place.
const namedMatchByFeatureId = new Map();
const assignedFeatureIds = new Set();
for (const candidate of namedBuildings) {
  const match = sourceBuildingCandidates.find(({ feature }) =>
    !assignedFeatureIds.has(feature.id) && normalizeName(feature.properties?.names?.primary) === normalizeName(candidate.place.name))
    || sourceBuildingCandidates.find(({ feature, ring }) =>
      !assignedFeatureIds.has(feature.id) && pointInsideRing(
        [candidate.coordinate.longitude, candidate.coordinate.latitude],
        ring,
      ));
  if (!match) continue;
  namedMatchByFeatureId.set(match.feature.id, candidate.place);
  assignedFeatureIds.add(match.feature.id);
}

function toFeature(sourceFeature) {
  const ring = sourceFeature.geometry?.coordinates?.[0];
  if (sourceFeature.geometry?.type !== "Polygon" || !Array.isArray(ring) || ring.length < 4) return null;
  if (!isInsideMapContext(ringCenter(ring))) return null;
  const properties = sourceFeature.properties || {};
  const center = ringCenter(ring);
  const buildingPoint = { latitude: center[1], longitude: center[0] };
  const place = namedMatchByFeatureId.get(sourceFeature.id);
  return {
    id: `overture-${sourceFeature.id}`,
    kind: "building",
    subtype: properties.subtype || "building",
    name: properties.names?.primary || place?.name || "",
    aliases: place?.aliases || [],
    placeId: place?.id || "",
    buildingClass: place?.category || properties.class || "building",
    source: "overture-buildings",
    nodeIds: [],
    labelPoint: buildingPoint,
    points: ring.map(([longitude, latitude]) => ({ latitude: Number(latitude.toFixed(7)), longitude: Number(longitude.toFixed(7)) })),
  };
}

const buildings = (source.features || []).map(toFeature).filter(Boolean);
baseMap.formatVersion = Math.max(Number(baseMap.formatVersion) || 1, 3);
baseMap.source = "OpenStreetMap campus roads and paths with Overture building footprints for the QNU campus and adjacent streets";
baseMap.attribution = "© OpenStreetMap contributors · ODbL 1.0 · Overture Maps Foundation";
baseMap.bounds = mapContext;
baseMap.generatedAt = "2026-09-02";
baseMap.dataSources = [
  { name: "OpenStreetMap", layer: "roads, paths, campus boundary and named POIs", license: "ODbL 1.0" },
  { name: "Overture Maps", layer: "building footprints", license: "Community License" },
];
baseMap.features = (baseMap.features || []).filter((feature) => feature.kind !== "building").concat(buildings);

await writeFile(outputPath, `${JSON.stringify(baseMap)}\n`, "utf8");
if (updatedPlacesPath) {
  const matchedCoordinates = new Map(
    [...namedMatchByFeatureId.entries()].map(([featureId, place]) => {
      const candidate = sourceBuildingCandidates.find(({ feature }) => feature.id === featureId);
      return [place.id, candidate?.coordinate];
    }).filter(([, coordinate]) => coordinate),
  );
  const updatedPlaces = {
    ...placeDatabase,
    places: (placeDatabase.places || []).map((place) => {
      const coordinate = matchedCoordinates.get(place.id);
      if (!coordinate) return place;
      return {
        ...place,
        latitude: Number(coordinate.latitude.toFixed(7)),
        longitude: Number(coordinate.longitude.toFixed(7)),
        coordinateSystem: "WGS84",
        coordinateSource: "Overture building footprint center",
      };
    }),
  };
  await writeFile(updatedPlacesPath, `${JSON.stringify(updatedPlaces, null, 2)}\n`, "utf8");
  console.log(`Aligned ${matchedCoordinates.size} building place coordinates in ${updatedPlacesPath}`);
}
console.log(`Merged ${buildings.length} Overture building footprints into ${outputPath}`);
