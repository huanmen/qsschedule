import { promises as fs } from "node:fs";
import path from "node:path";

const targetPath = path.resolve(process.argv[2] || "web/campus-map/data/places.json");
const PI = Math.PI;
const A = 6378245.0;
const EE = 0.00669342162296594323;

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
  const magic = 1 - EE * Math.sin(latitudeRadians) ** 2;
  const sqrtMagic = Math.sqrt(magic);
  latitudeOffset = latitudeOffset * 180 / ((A * (1 - EE)) / (magic * sqrtMagic) * PI);
  longitudeOffset = longitudeOffset * 180 / (A / sqrtMagic * Math.cos(latitudeRadians) * PI);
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

const document = JSON.parse((await fs.readFile(targetPath, "utf8")).replace(/^\uFEFF/, ""));
let migrated = 0;
document.places = (document.places || []).map((place) => {
  if (place.source !== "app-catalog" || place.coordinateSystem === "WGS84") return place;
  migrated += 1;
  return { ...place, ...gcj02ToWgs84(place.latitude, place.longitude), coordinateSystem: "WGS84" };
});
if (migrated === 0) {
  console.log(`No legacy GCJ-02 official coordinates found in ${targetPath}`);
  process.exit(0);
}
document.updatedAt = new Date().toISOString();

const temporaryPath = `${targetPath}.tmp`;
await fs.writeFile(temporaryPath, `${JSON.stringify(document, null, 2)}\n`, "utf8");
await fs.rename(temporaryPath, targetPath);
console.log(`Migrated ${migrated} official QNU catalog coordinates to WGS84 in ${targetPath}`);
