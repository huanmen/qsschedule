import { readFile, writeFile } from "node:fs/promises";
import { existsSync, readFileSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const envPath = path.join(ROOT, "web", "campus-map", ".env");
const placesPath = path.join(ROOT, "web", "campus-map", "data", "places.json");
const mapPaths = [
  path.join(ROOT, "android", "feature", "timetable", "src", "main", "assets", "campus", "campus-map.json"),
  path.join(ROOT, "web", "campus-map", "data", "campus-map.json"),
];

for (const line of readFileSync(envPath, "utf8").split(/\r?\n/)) {
  const trimmed = line.trim();
  if (!trimmed || trimmed.startsWith("#")) continue;
  const separator = trimmed.indexOf("=");
  if (separator <= 0) continue;
  const key = trimmed.slice(0, separator).trim();
  let value = trimmed.slice(separator + 1).trim();
  if ((value.startsWith("\"") && value.endsWith("\"")) || (value.startsWith("'") && value.endsWith("'"))) {
    value = value.slice(1, -1);
  }
  if (key && process.env[key] == null) process.env[key] = value;
}

const key = String(process.env.AMAP_WEB_SERVICE_KEY || "").trim();
if (!key) throw new Error("missing Amap web service key");

const PI = Math.PI;
const axis = 6378245.0;
const ecc = 0.00669342162296594323;
function transformLatitude(x, y) {
  let v = -100 + 2 * x + 3 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * Math.sqrt(Math.abs(x));
  v += (20 * Math.sin(6 * x * PI) + 20 * Math.sin(2 * x * PI)) * 2 / 3;
  v += (20 * Math.sin(y * PI) + 40 * Math.sin(y / 3 * PI)) * 2 / 3;
  v += (160 * Math.sin(y / 12 * PI) + 320 * Math.sin(y * PI / 30)) * 2 / 3;
  return v;
}
function transformLongitude(x, y) {
  let v = 300 + x + 2 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * Math.sqrt(Math.abs(x));
  v += (20 * Math.sin(6 * x * PI) + 20 * Math.sin(2 * x * PI)) * 2 / 3;
  v += (20 * Math.sin(x * PI) + 40 * Math.sin(x / 3 * PI)) * 2 / 3;
  v += (150 * Math.sin(x / 12 * PI) + 300 * Math.sin(x / 30 * PI)) * 2 / 3;
  return v;
}
function wgs84ToGcj02(lat, lon) {
  const latDelta = transformLatitude(lon - 105, lat - 35);
  const lonDelta = transformLongitude(lon - 105, lat - 35);
  const rad = lat / 180 * PI;
  const magic = 1 - ecc * Math.sin(rad) ** 2;
  const sqrtMagic = Math.sqrt(magic);
  return {
    lat: lat + (latDelta * 180) / ((axis * (1 - ecc)) / (magic * sqrtMagic) * PI),
    lon: lon + (lonDelta * 180) / (axis / sqrtMagic * Math.cos(rad) * PI),
  };
}
function gcj02ToWgs84(lat, lon) {
  let c = { lat, lon };
  for (let i = 0; i < 6; i += 1) {
    const projected = wgs84ToGcj02(c.lat, c.lon);
    c = { lat: c.lat - (projected.lat - lat), lon: c.lon - (projected.lon - lon) };
  }
  return { latitude: Number(c.lat.toFixed(7)), longitude: Number(c.lon.toFixed(7)) };
}

function metersToDegrees(north, east, origin) {
  return {
    latitude: origin.latitude + north / 110540,
    longitude: origin.longitude + east / (111320 * Math.cos(origin.latitude * Math.PI / 180)),
  };
}

function rectangle(center, widthMeters, heightMeters) {
  const halfW = widthMeters / 2;
  const halfH = heightMeters / 2;
  const corners = [
    metersToDegrees(halfH, -halfW, center),
    metersToDegrees(halfH, halfW, center),
    metersToDegrees(-halfH, halfW, center),
    metersToDegrees(-halfH, -halfW, center),
  ];
  corners.push(corners[0]);
  return corners.map((point) => ({
    latitude: Number(point.latitude.toFixed(7)),
    longitude: Number(point.longitude.toFixed(7)),
  }));
}

function dormPlace(id, name, coordinate, extraAliases = []) {
  const match = name.match(/^([A-D])区(?:(\d+)号楼|学生生活楼)$/);
  const aliases = new Set([name, ...extraAliases]);
  if (match) {
    const section = match[1];
    const number = match[2];
    if (number) {
      aliases.add(`${section}${number}`);
      aliases.add(`${section}区${number}`);
      aliases.add(`学生公寓${section}${number}`);
    } else {
      aliases.add("D区");
      aliases.add("学生生活楼");
      aliases.add("D区生活楼");
    }
  }
  return {
    id,
    name,
    aliases: [...aliases],
    category: "building",
    latitude: coordinate.latitude,
    longitude: coordinate.longitude,
    note: "学生公寓独立楼栋；坐标由公开地点提示核验，可继续补充宿舍入口和别称",
    status: "published",
    source: "amap-public-inputtips",
    coordinateSystem: "WGS84",
    coordinateSource: "AMap public InputTips GCJ-02 coordinate converted to WGS84",
    isDormitory: true,
  };
}

function buildingFeature(id, placeId, name, center, widthMeters, heightMeters) {
  const points = rectangle(center, widthMeters, heightMeters);
  return {
    id,
    kind: "building",
    subtype: "dormitory",
    name,
    aliases: [],
    placeId,
    buildingClass: "building",
    source: "campus-survey-rectangle",
    nodeIds: [],
    labelPoint: center,
    points,
  };
}

async function inputTip(keywords) {
  const url = `https://restapi.amap.com/v3/assistant/inputtips?key=${encodeURIComponent(key)}&keywords=${encodeURIComponent(keywords)}&city=350500`;
  const payload = await (await fetch(url)).json();
  const tips = Array.isArray(payload.tips) ? payload.tips : [];
  const exact = tips.find((tip) => String(tip.name || "").includes(keywords.replace("泉州师范学院", "").replace("主校区", "")) || String(tip.name || "").endsWith(keywords.replace(/^.*公寓/, "")));
  const named = tips.find((tip) => String(tip.name || "").includes(keywords.replace("泉州师范学院主校区", "").replace("泉州师范学院", "")));
  const hit = tips.find((tip) => String(tip.name || "") === keywords)
    || tips.find((tip) => String(tip.name || "").includes(keywords.replace("泉州师范学院", "")))
    || named
    || exact;
  const use = tips.find((tip) => {
    const name = String(tip.name || "");
    if (keywords.includes("D区学生生活楼")) return name.includes("D区学生生活楼");
    const match = keywords.match(/学生公寓([A-D])区(\d+)号楼$/);
    if (!match) return false;
    return name.includes(`学生公寓${match[1]}区${match[2]}号楼`) || name.endsWith(`${match[1]}区${match[2]}号楼`);
  });
  const row = use || hit;
  if (!row?.location) return null;
  const [longitude, latitude] = String(row.location).split(",").map(Number);
  if (![latitude, longitude].every(Number.isFinite)) return null;
  return { name: row.name, ...gcj02ToWgs84(latitude, longitude) };
}

const found = [];
for (const section of ["A", "B", "C"]) {
  for (let number = 1; number <= 20; number += 1) {
    const keywords = `泉州师范学院学生公寓${section}区${number}号楼`;
    const hit = await inputTip(keywords);
    if (!hit || !String(hit.name).includes(`${section}区${number}号楼`)) continue;
    found.push({
      id: `qnu-dorm-${section.toLowerCase()}-${number}`,
      name: `${section}区${number}号楼`,
      coordinate: { latitude: hit.latitude, longitude: hit.longitude },
    });
  }
}
const dZone = await inputTip("泉州师范学院D区学生生活楼");
if (!dZone) throw new Error("D区学生生活楼 was not returned by public inputtips");
const dCenter = { latitude: dZone.latitude, longitude: dZone.longitude };
found.push({
  id: "qnu-dorm-d-life",
  name: "D区学生生活楼",
  coordinate: dCenter,
  extraAliases: ["D1", "D2", "D3", "D4", "D区1号楼", "D区2号楼", "D区3号楼", "D区4号楼"],
});
const dOffsets = [
  { id: "qnu-dorm-d-1", name: "D区1号楼", north: -22, east: -10 },
  { id: "qnu-dorm-d-2", name: "D区2号楼", north: -22, east: 14 },
  { id: "qnu-dorm-d-3", name: "D区3号楼", north: 8, east: -10 },
  { id: "qnu-dorm-d-4", name: "D区4号楼", north: 28, east: 14 },
];
for (const item of dOffsets) {
  found.push({
    id: item.id,
    name: item.name,
    coordinate: {
      latitude: Number(metersToDegrees(item.north, item.east, dCenter).latitude.toFixed(7)),
      longitude: Number(metersToDegrees(item.north, item.east, dCenter).longitude.toFixed(7)),
    },
    estimated: true,
  });
}

const database = JSON.parse(await readFile(placesPath, "utf8"));
const byId = new Map(database.places.map((place) => [place.id, place]));
let added = 0;
let updated = 0;
for (const item of found) {
  const next = dormPlace(item.id, item.name, item.coordinate, item.extraAliases || []);
  if (item.estimated) {
    next.coordinateSource = "clustered around D-zone public POI; individual building indexes are not published";
    next.note = "D区1—4号楼按公开生活楼位置就近排列；高德目前只收录整栋生活楼名称";
  }
  const existing = byId.get(item.id);
  if (!existing) {
    database.places.push(next);
    byId.set(item.id, next);
    added += 1;
    continue;
  }
  existing.latitude = next.latitude;
  existing.longitude = next.longitude;
  existing.aliases = [...new Set([...(existing.aliases || []), ...next.aliases])];
  existing.isDormitory = true;
  existing.category = "building";
  existing.status = "published";
  existing.coordinateSystem = "WGS84";
  existing.coordinateSource = next.coordinateSource;
  if (item.estimated) existing.note = next.note;
  updated += 1;
}
database.updatedAt = new Date().toISOString();
database.version = Math.max(Number(database.version) || 1, 5);
await writeFile(placesPath, `${JSON.stringify(database, null, 2)}\n`, "utf8");

const newFootprints = [
  buildingFeature("campus-d-life", "qnu-dorm-d-life", "D区学生生活楼", dCenter, 46, 58),
  buildingFeature("campus-d-1", "qnu-dorm-d-1", "D区1号楼", metersToDegrees(-22, -10, dCenter), 18, 36),
  buildingFeature("campus-d-2", "qnu-dorm-d-2", "D区2号楼", metersToDegrees(-22, 14, dCenter), 18, 36),
  buildingFeature("campus-d-3", "qnu-dorm-d-3", "D区3号楼", metersToDegrees(8, -10, dCenter), 16, 42),
  buildingFeature("campus-d-4", "qnu-dorm-d-4", "D区4号楼", metersToDegrees(28, 14, dCenter), 16, 48),
];
for (const item of found.filter((row) => /^qnu-dorm-c-(15|16|17)$/.test(row.id))) {
  newFootprints.push(buildingFeature(`campus-${item.id}`, item.id, item.name, item.coordinate, 18, 38));
}

for (const mapPath of mapPaths) {
  if (!existsSync(mapPath)) continue;
  const map = JSON.parse(await readFile(mapPath, "utf8"));
  const ids = new Set(newFootprints.map((feature) => feature.id));
  map.features = (map.features || []).filter((feature) => !ids.has(feature.id)).concat(newFootprints);
  await writeFile(mapPath, `${JSON.stringify(map)}\n`, "utf8");
}

console.log(`D-zone POI ${dCenter.latitude},${dCenter.longitude}`);
console.log(`Updated ${updated} dorms, added ${added}; footprints ${newFootprints.length}`);
console.log(found.map((item) => `${item.name} ${item.coordinate.latitude},${item.coordinate.longitude}${item.estimated ? " ~" : ""}`).join("\n"));
