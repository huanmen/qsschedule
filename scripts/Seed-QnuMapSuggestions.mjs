import { readFile, writeFile } from "node:fs/promises";

const [inputPath, outputPath] = process.argv.slice(2);
if (!inputPath || !outputPath) throw new Error("Usage: node scripts/Seed-QnuMapSuggestions.mjs <places.json> <output-places.json>");

const database = JSON.parse((await readFile(inputPath, "utf8")).replace(/^\uFEFF/, ""));
const PI = Math.PI;
const EARTH_RADIUS = 6378245.0;
const EARTH_ECCENTRICITY = 0.00669342162296594323;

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
    candidate = { latitude: candidate.latitude - (projected.latitude - latitude), longitude: candidate.longitude - (projected.longitude - longitude) };
  }
  return { latitude: Number(candidate.latitude.toFixed(7)), longitude: Number(candidate.longitude.toFixed(7)) };
}

const suggestions = [
  ["qnu-suggest-back-gate", "后山出入口", ["浅水湾后门", "柯厝路入口"], 24.872317, 118.668205],
  ["qnu-suggest-food-street", "后山餐饮街", ["柯厝路美食街", "师院后街"], 24.872317, 118.668205],
  ["qnu-suggest-bbq-欢乐聚", "欢乐聚烧烤（师院店）", ["欢乐聚烧烤"], 24.870576, 118.668338],
  ["qnu-suggest-bbq-1plus1", "1+1疯狂烧烤炒菜烤鱼（师院店）", ["1+1烧烤", "师院烧烤"], 24.870470, 118.668284],
  ["qnu-suggest-food-chicken", "咕咕叽瓦香鸡米饭（师院店）", ["瓦香鸡师院店"], 24.872075, 118.668875],
  ["qnu-suggest-community", "理工学院对面社区", ["集壁小区", "石壁安置小区", "理工学院对面"], 24.868466, 118.674156],
  ["qnu-suggest-community-bbq", "益嘉烧烤·烤鱼小龙虾（师院店）", ["集壁烧烤"], 24.868323, 118.674319],
  ["qnu-suggest-community-noodles", "老嗲沙茶面（师院店）", ["石壁沙茶面"], 24.868513, 118.674683],
  ["qnu-suggest-community-rice", "真味肉浇蛋炒饭", ["集壁炒饭"], 24.868466, 118.674156],
  ["qnu-suggest-sports-west", "西侧运动场", ["操场", "田径场"], 24.870467, 118.662589],
  ["qnu-suggest-sports-north", "北侧运动场", ["北操场", "球场"], 24.873638, 118.668332],
  ["qnu-suggest-junxiu-food", "东海湾俊园餐饮街", ["俊园美食街", "师院南侧餐饮"], 24.866342, 118.663820],
];

const places = (database.places || []).filter((place) => place.source !== "map-reference-suggestion");
const referenceSuggestions = [...(database.referenceSuggestions || [])];
let added = 0;
for (const [id, name, aliases, latitude, longitude] of suggestions) {
  const coordinate = id.startsWith("qnu-suggest-sports-") ? { latitude, longitude } : gcj02ToWgs84(latitude, longitude);
  const reference = {
    id,
    name,
    aliases,
    category: "other",
    ...coordinate,
    note: "高德公开地点参考，仅用于对照，不属于本地地点",
    source: "amap-public-reference",
    coordinateSystem: "WGS84",
    coordinateSource: "AMap public POI reference converted from GCJ-02",
    createdAt: new Date().toISOString(),
  };
  const current = referenceSuggestions.find((candidate) => candidate.id === id);
  if (current) Object.assign(current, reference);
  else referenceSuggestions.push(reference);
  added += 1;
}

await writeFile(outputPath, `${JSON.stringify({ ...database, version: Math.max(Number(database.version) || 1, 4), updatedAt: new Date().toISOString(), places, referenceSuggestions }, null, 2)}\n`, "utf8");
console.log(`Stored ${added} map reference suggestions separately; wrote ${outputPath}`);
