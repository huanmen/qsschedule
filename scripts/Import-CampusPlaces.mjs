import { readFile, writeFile } from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const sourcePath = process.argv[2] || path.join(ROOT, "web", "campus-map", "data", "places.json");
const targetPath = process.argv[3] || path.join(ROOT, "android", "feature", "timetable", "src", "main", "assets", "campus", "places.json");

const source = JSON.parse(await readFile(sourcePath, "utf8"));
let existing = { version: 0, places: [] };
try {
  existing = JSON.parse(await readFile(targetPath, "utf8"));
} catch {
  existing = { version: 0, places: [] };
}

const existingById = new Map((existing.places || []).map((place) => [place.id, place]));
const places = (source.places || [])
  .filter((place) => place.source !== "map-reference-suggestion" && (place.status === "published" || !place.status))
  .map((place) => {
    const previous = existingById.get(place.id) || {};
    const latitude = Number(place.latitude);
    const longitude = Number(place.longitude);
    const name = String(place.name || "").trim();
    if (!name || !Number.isFinite(latitude) || !Number.isFinite(longitude)) return null;
    const record = {
      id: String(place.id),
      name,
      aliases: [...new Set((Array.isArray(place.aliases) ? place.aliases : []).map((item) => String(item).trim()).filter(Boolean))],
      category: String(place.category || previous.category || "other"),
      latitude,
      longitude,
    };
    const isDormitory = Boolean(place.isDormitory ?? previous.isDormitory);
    if (isDormitory) record.isDormitory = true;
    const note = String(place.note || previous.note || "").trim();
    if (note) record.note = note;
    record.status = "published";
    if (place.source || previous.source) record.source = place.source || previous.source;
    record.coordinateSystem = place.coordinateSystem || previous.coordinateSystem || "WGS84";
    return record;
  })
  .filter(Boolean);

const next = {
  version: Math.max(Number(existing.version) || 0, Number(source.version) || 0) + 1,
  updatedAt: new Date().toISOString(),
  places,
};

await writeFile(targetPath, `${JSON.stringify(next, null, 2)}\n`, "utf8");
console.log(`Imported ${places.length} published places -> ${path.relative(ROOT, targetPath)} (version ${next.version})`);
