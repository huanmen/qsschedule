import { readFile, writeFile } from "node:fs/promises";

const [placesPath, mapPath, responsePath, outputPath, dormResponsePath] = process.argv.slice(2);
if (!placesPath || !mapPath || !responsePath || !outputPath) {
  throw new Error("Usage: node scripts/Merge-QnuPublicPois.mjs <places.json> <campus-map.json> <public-poi-response.json> <output-places.json> [dormitory-inputtips.json]");
}

const [database, map, response, dormResponse] = await Promise.all([
  readFile(placesPath, "utf8").then((value) => JSON.parse(value.replace(/^\uFEFF/, ""))),
  readFile(mapPath, "utf8").then((value) => JSON.parse(value.replace(/^\uFEFF/, ""))),
  readFile(responsePath, "utf8").then((value) => JSON.parse(value.replace(/^\uFEFF/, ""))),
  dormResponsePath
    ? readFile(dormResponsePath, "utf8").then((value) => JSON.parse(value.replace(/^\uFEFF/, "")))
    : Promise.resolve([]),
]);

const PI = Math.PI;
const EARTH_RADIUS = 6378245.0;
const EARTH_ECCENTRICITY = 0.00669342162296594323;
const CAMPUS_POI_PARENT = "B025303BCI";

function outsideChina(latitude, longitude) {
  return longitude < 72.004 || longitude > 137.8347 || latitude < 0.8293 || latitude > 55.8271;
}

function transformLatitude(x, y) {
  return -100 + 2 * x + 3 * y + .2 * y * y + .1 * x * y + .2 * Math.sqrt(Math.abs(x)) +
    (20 * Math.sin(6 * x * PI) + 20 * Math.sin(2 * x * PI)) * 2 / 3 +
    (20 * Math.sin(y * PI) + 40 * Math.sin(y / 3 * PI)) * 2 / 3 +
    (160 * Math.sin(y / 12 * PI) + 320 * Math.sin(y * PI / 30)) * 2 / 3;
}

function transformLongitude(x, y) {
  return 300 + x + 2 * y + .1 * x * x + .1 * x * y + .1 * Math.sqrt(Math.abs(x)) +
    (20 * Math.sin(6 * x * PI) + 20 * Math.sin(2 * x * PI)) * 2 / 3 +
    (20 * Math.sin(x * PI) + 40 * Math.sin(x / 3 * PI)) * 2 / 3 +
    (150 * Math.sin(x / 12 * PI) + 300 * Math.sin(x / 30 * PI)) * 2 / 3;
}

function wgs84ToGcj02(latitude, longitude) {
  if (outsideChina(latitude, longitude)) return { latitude, longitude };
  let latitudeOffset = transformLatitude(longitude - 105, latitude - 35);
  let longitudeOffset = transformLongitude(longitude - 105, latitude - 35);
  const latitudeRadians = latitude / 180 * PI;
  const magic = 1 - EARTH_ECCENTRICITY * Math.sin(latitudeRadians) ** 2;
  const sqrtMagic = Math.sqrt(magic);
  latitudeOffset = latitudeOffset * 180 / ((EARTH_RADIUS * (1 - EARTH_ECCENTRICITY)) / (magic * sqrtMagic) * PI);
  longitudeOffset = longitudeOffset * 180 / (EARTH_RADIUS / sqrtMagic * Math.cos(latitudeRadians) * PI);
  return { latitude: latitude + latitudeOffset, longitude: longitude + longitudeOffset };
}

function gcj02ToWgs84(latitude, longitude) {
  let candidate = { latitude, longitude };
  for (let index = 0; index < 5; index += 1) {
    const projected = wgs84ToGcj02(candidate.latitude, candidate.longitude);
    candidate = {
      latitude: candidate.latitude - (projected.latitude - latitude),
      longitude: candidate.longitude - (projected.longitude - longitude),
    };
  }
  return {
    latitude: Number(candidate.latitude.toFixed(7)),
    longitude: Number(candidate.longitude.toFixed(7)),
  };
}

function pointInsidePolygon(point, polygon) {
  let inside = false;
  for (let index = 0, previous = polygon.length - 1; index < polygon.length; previous = index++) {
    const current = polygon[index];
    const earlier = polygon[previous];
    const crosses = (current.latitude > point.latitude) !== (earlier.latitude > point.latitude);
    if (crosses && point.longitude < (earlier.longitude - current.longitude) * (point.latitude - current.latitude) /
      (earlier.latitude - current.latitude) + current.longitude) inside = !inside;
  }
  return inside;
}

function distanceMeters(first, second) {
  const latitude = (first.latitude + second.latitude) * Math.PI / 360;
  const x = (first.longitude - second.longitude) * 111320 * Math.cos(latitude);
  const y = (first.latitude - second.latitude) * 110540;
  return Math.hypot(x, y);
}

function normalizeName(value) {
  return String(value || "")
    .replace(/泉州师范学院|主校区|东海校区|[\s·._()（）-]/g, "")
    .toLocaleLowerCase();
}

function slug(value) {
  return String(value || "place")
    .replace(/泉州师范学院|主校区|东海校区/g, "")
    .replace(/[^\p{L}\p{N}]+/gu, "-")
    .replace(/^-+|-+$/g, "")
    .toLocaleLowerCase() || "place";
}

function categoryFor(name) {
  if (/广场|道路|路$/.test(name)) return "landmark";
  if (/停车场|公交站|驿站|警务室/.test(name)) return "service";
  return "building";
}

function aliasesFor(name) {
  const shortName = name.replace(/^泉州师范学院(?:主校区)?[-·]?/, "").trim();
  const aliases = new Set([shortName]);
  if (shortName.includes("学院")) aliases.add(shortName.replace(/泉州师范学院/g, ""));
  if (shortName.includes("-")) aliases.add(shortName.replace(/-/g, ""));
  aliases.delete(name);
  return [...aliases].filter(Boolean);
}

function dormitoryAliases(name) {
  const match = name.match(/学生公寓([A-D])区(\d+)号楼$/);
  if (!match) return aliasesFor(name);
  const [, section, number] = match;
  return [`${section}区${number}号楼`, `${section}${number}`, `${section}区${number}`, `学生公寓${section}${number}`];
}

const legacyReferences = (database.places || [])
  .filter((place) => place.source === "map-reference-suggestion")
  .map(({ status, submittedBy, batchNumber, ...place }) => ({
    ...place,
    source: "amap-public-reference",
    note: "高德公开地点参考，仅用于对照，不属于本地地点",
  }));
const places = (database.places || []).filter((place) => place.source !== "map-reference-suggestion").map((place) => ({ ...place }));
const storedReferences = Array.isArray(database.referenceSuggestions) ? database.referenceSuggestions.map((place) => ({ ...place })) : [];
const referenceSuggestions = [
  ...storedReferences.filter((reference) => !legacyReferences.some((legacy) => legacy.id === reference.id)),
  ...legacyReferences,
];
const names = new Set(places.flatMap((place) => [place.name, ...(place.aliases || [])].map(normalizeName)));
const campusBoundary = map.campusBoundary || [];
const acceptedCoordinates = [];
let mainEntranceUpdated = false;
let added = 0;
let skipped = 0;
let dormitoriesAdded = 0;

const mainCampus = (response.pois || []).find((poi) => poi.id === CAMPUS_POI_PARENT);
if (mainCampus?.entr_location && places.some((place) => place.id === "qnu-main-entrance")) {
  const [longitude, latitude] = mainCampus.entr_location.split(",").map(Number);
  if (Number.isFinite(latitude) && Number.isFinite(longitude)) {
    const coordinate = gcj02ToWgs84(latitude, longitude);
    const mainEntrance = places.find((place) => place.id === "qnu-main-entrance");
    Object.assign(mainEntrance, coordinate, {
      coordinateSystem: "WGS84",
      coordinateSource: "public campus entrance reference converted from GCJ-02",
    });
    mainEntranceUpdated = true;
  }
}

for (const poi of response.pois || []) {
  if (poi.parent !== CAMPUS_POI_PARENT || !poi.name || !poi.location) continue;
  if (/南安校区|附属|石狮|北峰|华侨大学|泉州职业技术大学|泉州幼儿师范|泉州开放大学/.test(poi.name)) continue;
  const [longitude, latitude] = poi.location.split(",").map(Number);
  if (![latitude, longitude].every(Number.isFinite)) continue;
  const coordinate = gcj02ToWgs84(latitude, longitude);
  if (campusBoundary.length >= 3 && !pointInsidePolygon(coordinate, campusBoundary)) {
    skipped += 1;
    continue;
  }
  const normalized = normalizeName(poi.name);
  if (!normalized || names.has(normalized)) {
    skipped += 1;
    continue;
  }
  if (acceptedCoordinates.some((point) => distanceMeters(point, coordinate) < 12)) {
    skipped += 1;
    continue;
  }
  const publicName = poi.name.replace(/^泉州师范学院[-·]?/, "");
  const baseId = `qnu-public-${slug(publicName)}`;
  let id = baseId;
  let suffix = 2;
  while (places.some((place) => place.id === id)) id = `${baseId}-${suffix++}`;
  places.push({
    id,
    name: publicName,
    aliases: aliasesFor(publicName),
    category: categoryFor(publicName),
    latitude: coordinate.latitude,
    longitude: coordinate.longitude,
    note: "公开地点参考坐标，可在协作地图中继续校验和补充别称",
    status: "published",
    source: "public-poi-reference",
    coordinateSystem: "WGS84",
    coordinateSource: "public POI reference converted from GCJ-02",
  });
  names.add(normalized);
  acceptedCoordinates.push(coordinate);
  added += 1;
}

// InputTips exposes individual indexed dormitory buildings even when the general
// POI text endpoint only returns the A/B/C area aggregate. The response is kept
// outside the repository; only verified WGS84 points are written to the catalog.
for (const poi of Array.isArray(dormResponse) ? dormResponse : (dormResponse.tips || dormResponse.pois || [])) {
  if (!poi?.name || !poi.location || !/(学生公寓[A-D]区\d+号楼|D区学生生活楼)$/.test(poi.name)) continue;
  const [longitude, latitude] = String(poi.location).split(",").map(Number);
  if (![latitude, longitude].every(Number.isFinite)) continue;
  const coordinate = gcj02ToWgs84(latitude, longitude);
  if (campusBoundary.length >= 3 && !pointInsidePolygon(coordinate, campusBoundary)) {
    skipped += 1;
    continue;
  }
  const match = poi.name.match(/学生公寓([A-D])区(\d+)号楼$/) || poi.name.match(/([A-D])区学生生活楼$/);
  const section = match[1];
  const number = match[2];
  const publicName = number ? `${section}区${number}号楼` : `${section}区学生生活楼`;
  const id = number ? `qnu-dorm-${section.toLocaleLowerCase()}-${number}` : `qnu-dorm-${section.toLocaleLowerCase()}-life`;
  const aliases = number
    ? dormitoryAliases(`学生公寓${section}区${number}号楼`)
    : [`${section}区学生生活楼`, `${section}区`, "学生生活楼", `${section}区生活楼`];
  const existing = places.find((place) => place.id === id || normalizeName(place.name) === normalizeName(publicName));
  if (existing) {
    Object.assign(existing, {
      name: publicName,
      aliases,
      category: "building",
      latitude: coordinate.latitude,
      longitude: coordinate.longitude,
      note: "学生公寓独立楼栋；坐标由公开地点提示核验，可继续补充宿舍入口和别称",
      status: "published",
      source: "amap-public-inputtips",
      coordinateSystem: "WGS84",
      coordinateSource: "AMap public InputTips GCJ-02 coordinate converted to WGS84",
      isDormitory: true,
    });
    skipped += 1;
    continue;
  }
  places.push({
    id,
    name: publicName,
    aliases,
    category: "building",
    latitude: coordinate.latitude,
    longitude: coordinate.longitude,
    note: "学生公寓独立楼栋；坐标由公开地点提示核验，可继续补充宿舍入口和别称",
    status: "published",
    source: "amap-public-inputtips",
    coordinateSystem: "WGS84",
    coordinateSource: "AMap public InputTips GCJ-02 coordinate converted to WGS84",
    isDormitory: true,
  });
  names.add(normalizeName(publicName));
  dormitoriesAdded += 1;
}

const result = {
  ...database,
  version: Math.max(Number(database.version) || 1, 2),
  updatedAt: new Date().toISOString(),
  places,
  referenceSuggestions,
  dataSources: [
    { name: "OpenStreetMap / Overture Maps", purpose: "校内道路、路径与建筑平面轮廓" },
    { name: "公开地点参考数据", purpose: "校内建筑、学院、宿舍和公共设施名称与坐标校验" },
    { name: "高德公开地点提示", purpose: "可索引宿舍楼栋的坐标交叉核验，不复制地图底图或矢量数据" },
  ],
};
await writeFile(outputPath, `${JSON.stringify(result, null, 2)}\n`, "utf8");
console.log(`Updated main entrance: ${mainEntranceUpdated ? "yes" : "no"}`);
console.log(`Added ${added} public campus places and ${dormitoriesAdded} dormitory buildings; skipped ${skipped}; wrote ${outputPath}`);
