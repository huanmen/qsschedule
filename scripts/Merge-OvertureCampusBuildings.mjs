import { readFile, writeFile } from "node:fs/promises";

const [baseMapPath, geoJsonPath, outputPath, placesPath] = process.argv.slice(2);
if (!baseMapPath || !geoJsonPath || !outputPath) {
  throw new Error("Usage: node scripts/Merge-OvertureCampusBuildings.mjs <base-map.json> <overture-buildings.geojson> <output-map.json> [places.json]");
}

const [baseMap, source, placeDatabase] = await Promise.all([
  readFile(baseMapPath, "utf8").then(JSON.parse),
  readFile(geoJsonPath, "utf8").then(JSON.parse),
  placesPath ? readFile(placesPath, "utf8").then(JSON.parse) : Promise.resolve({ places: [] }),
]);

const boundary = baseMap.campusBoundary || [];
if (boundary.length < 3) throw new Error("The base map does not include a campus boundary.");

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

const namedBuildings = (placeDatabase.places || [])
  .filter((place) => place.category === "building")
  .map((place) => ({
    place,
    coordinate: { latitude: Number(place.latitude), longitude: Number(place.longitude) },
  }));

const sourceBuildingCandidates = (source.features || [])
  .filter((feature) => feature.geometry?.type === "Polygon" && Array.isArray(feature.geometry.coordinates?.[0]))
  .map((feature) => ({ feature, coordinate: (() => { const center = ringCenter(feature.geometry.coordinates[0]); return { latitude: center[1], longitude: center[0] }; })() }));
// Match labels globally so two nearby catalog entries cannot be attached to the same footprint.
// Unmatched places remain searchable and keep their catalog marker, but do not get a guessed
// building label when the open footprint data is not precise enough.
const namedMatchByFeatureId = new Map();
const assignedFeatureIds = new Set();
const possibleMatches = namedBuildings.flatMap((candidate) => sourceBuildingCandidates
  .map((building) => ({
    featureId: building.feature.id,
    place: candidate.place,
    distance: distanceMeters(building.coordinate, candidate.coordinate),
  }))
  .filter((match) => match.distance <= 120))
  .sort((first, second) => first.distance - second.distance);
for (const match of possibleMatches) {
  if (assignedFeatureIds.has(match.featureId) || [...namedMatchByFeatureId.values()].some((place) => place.id === match.place.id)) continue;
  namedMatchByFeatureId.set(match.featureId, match.place);
  assignedFeatureIds.add(match.featureId);
}

function toFeature(sourceFeature) {
  const ring = sourceFeature.geometry?.coordinates?.[0];
  if (sourceFeature.geometry?.type !== "Polygon" || !Array.isArray(ring) || ring.length < 4) return null;
  if (!isInsideCampus(ringCenter(ring))) return null;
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
baseMap.source = "OpenStreetMap road network with Overture building footprints cropped to the QNU campus boundary";
baseMap.attribution = "© OpenStreetMap contributors · ODbL 1.0 · Overture Maps Foundation";
baseMap.features = (baseMap.features || []).filter((feature) => feature.kind !== "building").concat(buildings);

await writeFile(outputPath, `${JSON.stringify(baseMap)}\n`, "utf8");
console.log(`Merged ${buildings.length} Overture building footprints into ${outputPath}`);
