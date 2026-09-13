import { createServer } from "node:http";
import { randomBytes, randomUUID, scryptSync, timingSafeEqual } from "node:crypto";
import { existsSync, readFileSync } from "node:fs";
import { promises as fs } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

function loadDotEnv(filePath) {
  if (!existsSync(filePath)) return;
  for (const line of readFileSync(filePath, "utf8").split(/\r?\n/)) {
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
}

const ROOT = path.dirname(fileURLToPath(import.meta.url));
loadDotEnv(path.join(ROOT, ".env"));
const DATA_PATH = process.env.MAP_DATA_PATH || path.join(ROOT, "data", "places.json");
const USERS_PATH = process.env.MAP_USERS_PATH || path.join(ROOT, "data", "users.json");
const SCHOOL_CALENDAR_PATH = process.env.SCHOOL_CALENDAR_PATH || path.join(ROOT, "data", "school-calendar.json");
const BIND = process.env.MAP_BIND || "127.0.0.1";
const PORT = Number(process.env.PORT || 19120);
const ADMIN_TOKEN = String(process.env.MAP_ADMIN_TOKEN || "");
const LOCAL_EDITOR = process.env.MAP_LOCAL_EDITOR === "1"
  || (process.env.MAP_LOCAL_EDITOR !== "0" && !existsSync(USERS_PATH) && !ADMIN_TOKEN);
const CATEGORIES = new Set(["building", "service", "entrance", "landmark", "other"]);
const ROLE_LABELS = Object.freeze({ user: "协作用户", admin: "管理员" });
const ROLE_PERMISSIONS = Object.freeze({
  user: new Set(["suggest"]),
  admin: new Set(["suggest", "review", "manage"])
});
const MAP_BOUNDS = { minLatitude: 24.8642, minLongitude: 118.659, maxLatitude: 24.8782, maxLongitude: 118.6765 };
const AMAP_WALKING_URL = "https://restapi.amap.com/v5/direction/walking";
const AMAP_STATIC_MAP_URL = "https://restapi.amap.com/v3/staticmap";
const AMAP_PLACE_SEARCH_URL = "https://restapi.amap.com/v3/place/text";
const AMAP_ROUTE_TIMEOUT_MS = Math.max(1000, Number(process.env.AMAP_ROUTE_TIMEOUT_MS || 8000));
const submissions = new Map();
const routeRequests = new Map();
const sessions = new Map();
const OFFICIAL_HOLIDAYS = Object.freeze({
  2025: [
    ["2025-01-01","元旦","HOLIDAY"],["2025-01-28","春节","HOLIDAY"],["2025-01-29","春节","HOLIDAY"],["2025-01-30","春节","HOLIDAY"],["2025-01-31","春节","HOLIDAY"],["2025-02-01","春节","HOLIDAY"],["2025-02-02","春节","HOLIDAY"],["2025-02-03","春节","HOLIDAY"],["2025-02-04","春节","HOLIDAY"],
    ["2025-04-04","清明节","HOLIDAY"],["2025-04-05","清明节","HOLIDAY"],["2025-04-06","清明节","HOLIDAY"],["2025-05-01","劳动节","HOLIDAY"],["2025-05-02","劳动节","HOLIDAY"],["2025-05-03","劳动节","HOLIDAY"],["2025-05-04","劳动节","HOLIDAY"],["2025-05-05","劳动节","HOLIDAY"],["2025-05-31","端午节","HOLIDAY"],["2025-06-01","端午节","HOLIDAY"],["2025-06-02","端午节","HOLIDAY"],["2025-10-01","国庆中秋","HOLIDAY"],["2025-10-02","国庆中秋","HOLIDAY"],["2025-10-03","国庆中秋","HOLIDAY"],["2025-10-04","国庆中秋","HOLIDAY"],["2025-10-05","国庆中秋","HOLIDAY"],["2025-10-06","国庆中秋","HOLIDAY"],["2025-10-07","国庆中秋","HOLIDAY"],["2025-10-08","国庆中秋","HOLIDAY"],
    ["2025-01-26","春节调休","MAKEUP"],["2025-02-08","春节调休","MAKEUP"],["2025-04-27","劳动节调休","MAKEUP"],["2025-09-28","国庆调休","MAKEUP"],["2025-10-11","国庆调休","MAKEUP"]
  ],
  2026: [
    ["2026-01-01","元旦","HOLIDAY"],["2026-01-02","元旦","HOLIDAY"],["2026-01-03","元旦","HOLIDAY"],["2026-02-15","春节","HOLIDAY"],["2026-02-16","春节","HOLIDAY"],["2026-02-17","春节","HOLIDAY"],["2026-02-18","春节","HOLIDAY"],["2026-02-19","春节","HOLIDAY"],["2026-02-20","春节","HOLIDAY"],["2026-02-21","春节","HOLIDAY"],["2026-02-22","春节","HOLIDAY"],["2026-02-23","春节","HOLIDAY"],["2026-04-04","清明节","HOLIDAY"],["2026-04-05","清明节","HOLIDAY"],["2026-04-06","清明节","HOLIDAY"],["2026-05-01","劳动节","HOLIDAY"],["2026-05-02","劳动节","HOLIDAY"],["2026-05-03","劳动节","HOLIDAY"],["2026-05-04","劳动节","HOLIDAY"],["2026-05-05","劳动节","HOLIDAY"],["2026-06-19","端午节","HOLIDAY"],["2026-06-20","端午节","HOLIDAY"],["2026-06-21","端午节","HOLIDAY"],["2026-09-25","中秋节","HOLIDAY"],["2026-09-26","中秋节","HOLIDAY"],["2026-09-27","中秋节","HOLIDAY"],["2026-10-01","国庆节","HOLIDAY"],["2026-10-02","国庆节","HOLIDAY"],["2026-10-03","国庆节","HOLIDAY"],["2026-10-04","国庆节","HOLIDAY"],["2026-10-05","国庆节","HOLIDAY"],["2026-10-06","国庆节","HOLIDAY"],["2026-10-07","国庆节","HOLIDAY"],
    ["2026-01-04","元旦调休","MAKEUP"],["2026-02-14","春节调休","MAKEUP"],["2026-02-28","春节调休","MAKEUP"],["2026-05-09","劳动节调休","MAKEUP"],["2026-09-20","国庆调休","MAKEUP"],["2026-10-10","国庆调休","MAKEUP"]
  ]
});

const now = () => new Date().toISOString();
const json = (value) => JSON.stringify(value);

async function readDatabase() {
  try {
    const parsed = JSON.parse(await fs.readFile(DATA_PATH, "utf8"));
    const parsedPlaces = Array.isArray(parsed.places) ? parsed.places : [];
    const legacyReferences = parsedPlaces
      .filter((place) => place.source === "map-reference-suggestion")
      .map(({ status, submittedBy, batchNumber, ...place }) => ({
        ...place,
        source: "amap-public-reference",
        note: "高德公开地点参考，仅用于对照，不属于本地地点",
      }));
    const storedReferences = Array.isArray(parsed.referenceSuggestions) ? parsed.referenceSuggestions : [];
    return {
      version: parsed.version || 1,
      updatedAt: parsed.updatedAt || now(),
      places: parsedPlaces.filter((place) => place.source !== "map-reference-suggestion"),
      referenceSuggestions: [
        ...storedReferences.filter((reference) => !legacyReferences.some((legacy) => legacy.id === reference.id)),
        ...legacyReferences,
      ],
      aliasSuggestions: Array.isArray(parsed.aliasSuggestions) ? parsed.aliasSuggestions : [],
      locationSuggestions: Array.isArray(parsed.locationSuggestions) ? parsed.locationSuggestions : [],
    };
  } catch {
    return { version: 1, updatedAt: now(), places: [], referenceSuggestions: [], aliasSuggestions: [], locationSuggestions: [] };
  }
}

async function writeDatabase(database) {
  database.updatedAt = now();
  const tempPath = `${DATA_PATH}.tmp`;
  await fs.writeFile(tempPath, `${json(database)}\n`, "utf8");
  await fs.rename(tempPath, DATA_PATH);
}

async function readUsers() {
  try {
    const parsed = JSON.parse(await fs.readFile(USERS_PATH, "utf8"));
    return Array.isArray(parsed.users) ? parsed.users : [];
  } catch { return []; }
}

async function writeUsers(users) {
  const tempPath = `${USERS_PATH}.tmp`;
  await fs.writeFile(tempPath, `${json({ version: 1, users })}\n`, "utf8");
  await fs.rename(tempPath, USERS_PATH);
}

function passwordHash(password) {
  const salt = randomBytes(16).toString("base64url");
  return `scrypt$${salt}$${scryptSync(String(password || ""), salt, 64).toString("hex")}`;
}

function verifyPassword(password, stored) {
  const [algorithm, salt, expectedHex] = String(stored || "").split("$");
  if (algorithm !== "scrypt" || !salt || !/^[0-9a-f]{128}$/i.test(expectedHex || "")) return false;
  const actual = scryptSync(String(password || ""), salt, 64);
  const expected = Buffer.from(expectedHex, "hex");
  return expected.length === actual.length && timingSafeEqual(expected, actual);
}

function send(response, status, value, headers = {}) {
  const body = typeof value === "string" ? value : json(value);
  response.writeHead(status, { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store", "X-Content-Type-Options": "nosniff", ...headers });
  response.end(body);
}

function fail(response, status, message) { send(response, status, { error: message }); }

function sendBinary(response, status, body, contentType, headers = {}) {
  response.writeHead(status, {
    "Content-Type": contentType,
    "Cache-Control": "private, max-age=300",
    "X-Content-Type-Options": "nosniff",
    ...headers,
  });
  response.end(body);
}

function getToken(request) {
  const bearer = request.headers.authorization || "";
  return bearer.startsWith("Bearer ") ? bearer.slice(7) : String(request.headers["x-admin-token"] || "");
}

const LOCAL_ADMIN = Object.freeze({
  id: "local-editor",
  username: "本机编辑",
  role: "admin",
  roleLabel: ROLE_LABELS.admin,
  permissions: [...ROLE_PERMISSIONS.admin],
});

function currentUser(request) {
  const token = getToken(request);
  if (token) {
    if (ADMIN_TOKEN && token === ADMIN_TOKEN) {
      return { id: "legacy-admin", username: "管理员", role: "admin", roleLabel: ROLE_LABELS.admin, permissions: [...ROLE_PERMISSIONS.admin] };
    }
    const session = sessions.get(token);
    if (!session || session.expiresAt < Date.now()) { sessions.delete(token); }
    else return session.user;
  }
  if (LOCAL_EDITOR) return LOCAL_ADMIN;
  return null;
}

function hasPermission(user, permission) { return Boolean(user && ROLE_PERMISSIONS[user.role]?.has(permission)); }
function isAdmin(request) { return hasPermission(currentUser(request), "manage"); }
function roleLabel(role) { return ROLE_LABELS[role] || "访客"; }
function userProfile(user) {
  const role = user?.role === "admin" ? "admin" : "user";
  return { id: user.id || `user-${randomUUID()}`, username: user.username, role, roleLabel: roleLabel(role), permissions: [...ROLE_PERMISSIONS[role]] };
}

async function readBody(request) {
  let size = 0;
  let body = "";
  for await (const chunk of request) {
    size += chunk.length;
    if (size > 64 * 1024) throw new Error("请求内容过大");
    body += chunk;
  }
  if (!body) return {};
  return JSON.parse(body);
}

function text(value, max) { return typeof value === "string" ? value.trim().slice(0, max) : ""; }

function aliases(value) {
  const source = Array.isArray(value) ? value : String(value || "").split(/[，,、\n]/);
  return [...new Set(source.map((item) => text(item, 60)).filter(Boolean))].slice(0, 20);
}

function coordinates(value) {
  const latitude = Number(value?.latitude);
  const longitude = Number(value?.longitude);
  if (!Number.isFinite(latitude) || !Number.isFinite(longitude)) return null;
  if (latitude < MAP_BOUNDS.minLatitude || latitude > MAP_BOUNDS.maxLatitude || longitude < MAP_BOUNDS.minLongitude || longitude > MAP_BOUNDS.maxLongitude) return null;
  return { latitude: Number(latitude.toFixed(7)), longitude: Number(longitude.toFixed(7)) };
}

function routeRateLimited(request) {
  const address = request.socket.remoteAddress || "unknown";
  const entry = routeRequests.get(address) || { count: 0, expires: Date.now() + 60_000 };
  if (entry.expires < Date.now()) { entry.count = 0; entry.expires = Date.now() + 60_000; }
  entry.count += 1;
  routeRequests.set(address, entry);
  return entry.count > 60;
}

const GCJ_PI = Math.PI;
const GCJ_AXIS = 6378245.0;
const GCJ_EE = 0.00669342162296594323;

function outOfChina(latitude, longitude) {
  return longitude < 72.004 || longitude > 137.8347 || latitude < 0.8293 || latitude > 55.8271;
}

function transformLatitude(x, y) {
  let value = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * Math.sqrt(Math.abs(x));
  value += (20.0 * Math.sin(6.0 * x * GCJ_PI) + 20.0 * Math.sin(2.0 * x * GCJ_PI)) * 2.0 / 3.0;
  value += (20.0 * Math.sin(y * GCJ_PI) + 40.0 * Math.sin(y / 3.0 * GCJ_PI)) * 2.0 / 3.0;
  value += (160.0 * Math.sin(y / 12.0 * GCJ_PI) + 320 * Math.sin(y * GCJ_PI / 30.0)) * 2.0 / 3.0;
  return value;
}

function transformLongitude(x, y) {
  let value = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * Math.sqrt(Math.abs(x));
  value += (20.0 * Math.sin(6.0 * x * GCJ_PI) + 20.0 * Math.sin(2.0 * x * GCJ_PI)) * 2.0 / 3.0;
  value += (20.0 * Math.sin(x * GCJ_PI) + 40.0 * Math.sin(x / 3.0 * GCJ_PI)) * 2.0 / 3.0;
  value += (150.0 * Math.sin(x / 12.0 * GCJ_PI) + 300.0 * Math.sin(x / 30.0 * GCJ_PI)) * 2.0 / 3.0;
  return value;
}

function wgs84ToGcj02(point) {
  if (outOfChina(point.latitude, point.longitude)) return point;
  const dLatitude = transformLatitude(point.longitude - 105.0, point.latitude - 35.0);
  const dLongitude = transformLongitude(point.longitude - 105.0, point.latitude - 35.0);
  const radians = point.latitude / 180.0 * GCJ_PI;
  const magic = 1 - GCJ_EE * Math.sin(radians) ** 2;
  const sqrtMagic = Math.sqrt(magic);
  return {
    latitude: point.latitude + (dLatitude * 180.0) / ((GCJ_AXIS * (1 - GCJ_EE)) / (magic * sqrtMagic) * GCJ_PI),
    longitude: point.longitude + (dLongitude * 180.0) / (GCJ_AXIS / sqrtMagic * Math.cos(radians) * GCJ_PI),
  };
}

function gcj02ToWgs84(point) {
  if (outOfChina(point.latitude, point.longitude)) return point;
  const converted = wgs84ToGcj02(point);
  return {
    latitude: Number((point.latitude * 2 - converted.latitude).toFixed(7)),
    longitude: Number((point.longitude * 2 - converted.longitude).toFixed(7)),
  };
}

function routePoints(path, fallbackOrigin, fallbackDestination) {
  const points = [];
  const append = (point) => {
    if (!point || !Number.isFinite(point.latitude) || !Number.isFinite(point.longitude)) return;
    const previous = points.at(-1);
    if (!previous || previous.latitude !== point.latitude || previous.longitude !== point.longitude) points.push(point);
  };
  append(fallbackOrigin);
  for (const step of path.steps || []) {
    for (const pair of String(step.polyline || "").split(";")) {
      const [longitude, latitude] = pair.split(",").map(Number);
      if (Number.isFinite(latitude) && Number.isFinite(longitude)) append(gcj02ToWgs84({ latitude, longitude }));
    }
  }
  append(fallbackDestination);
  return points;
}

async function amapWalkingRoute(origin, destination) {
  const key = String(process.env.AMAP_WEB_SERVICE_KEY || "").trim();
  if (!key) throw Object.assign(new Error("高德路线服务尚未配置"), { statusCode: 503 });
  const amapOrigin = wgs84ToGcj02(origin);
  const amapDestination = wgs84ToGcj02(destination);
  const query = new URLSearchParams({
    key,
    origin: `${amapOrigin.longitude.toFixed(6)},${amapOrigin.latitude.toFixed(6)}`,
    destination: `${amapDestination.longitude.toFixed(6)},${amapDestination.latitude.toFixed(6)}`,
    show_fields: "cost,polyline",
    isindoor: "0",
    output: "JSON",
  });
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), AMAP_ROUTE_TIMEOUT_MS);
  let response;
  try {
    response = await fetch(`${AMAP_WALKING_URL}?${query}`, {
      headers: { Accept: "application/json" },
      signal: controller.signal,
    });
  } catch (error) {
    if (error.name === "AbortError") throw Object.assign(new Error("高德路线请求超时"), { statusCode: 504 });
    throw Object.assign(new Error("高德路线服务暂不可用"), { statusCode: 502 });
  } finally {
    clearTimeout(timeout);
  }
  const payload = await response.json().catch(() => null);
  const path = payload?.route?.paths?.[0];
  if (!response.ok || payload?.status !== "1" || !path) {
    throw Object.assign(new Error("高德未返回可用路线"), { statusCode: 502 });
  }
  return {
    provider: "amap",
    mode: "walking",
    coordinateSystem: "WGS84",
    distanceMeters: Number(path.distance) || 0,
    durationSeconds: Number(path.cost?.duration || path.duration) || 0,
    points: routePoints(path, origin, destination),
    steps: (path.steps || []).map((step) => ({
      instruction: text(step.instruction, 240),
      roadName: text(step.road_name || step.road, 100),
      distanceMeters: Number(step.step_distance || step.distance) || 0,
      durationSeconds: Number(step.duration) || 0,
    })).filter((step) => step.instruction),
    fetchedAt: now(),
  };
}

async function amapStaticMap(center, width, height, zoom) {
  const key = String(process.env.AMAP_WEB_SERVICE_KEY || "").trim();
  if (!key) throw Object.assign(new Error("高德地图服务尚未配置"), { statusCode: 503 });
  const amapCenter = wgs84ToGcj02(center);
  const query = new URLSearchParams({
    key,
    location: `${amapCenter.longitude.toFixed(6)},${amapCenter.latitude.toFixed(6)}`,
    zoom: String(zoom),
    size: `${width}*${height}`,
    scale: "1",
    traffic: "0",
  });
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), AMAP_ROUTE_TIMEOUT_MS);
  let response;
  try {
    response = await fetch(`${AMAP_STATIC_MAP_URL}?${query}`, { signal: controller.signal });
  } catch (error) {
    if (error.name === "AbortError") throw Object.assign(new Error("高德地图请求超时"), { statusCode: 504 });
    throw Object.assign(new Error("高德地图服务暂不可用"), { statusCode: 502 });
  } finally {
    clearTimeout(timeout);
  }
  const contentType = response.headers.get("content-type") || "";
  const body = Buffer.from(await response.arrayBuffer());
  if (!response.ok || !contentType.startsWith("image/")) {
    throw Object.assign(new Error("高德未返回可用地图"), { statusCode: 502 });
  }
  return { body, contentType };
}

function inCampus(point) {
  return point && point.latitude >= MAP_BOUNDS.minLatitude && point.latitude <= MAP_BOUNDS.maxLatitude &&
    point.longitude >= MAP_BOUNDS.minLongitude && point.longitude <= MAP_BOUNDS.maxLongitude;
}

function localPlaceSearch(database, keywords) {
  const needle = String(keywords || "").trim().toLowerCase();
  if (!needle) return [];
  return database.places
    .filter((place) => place.status === "published" || !place.status)
    .map((place) => {
      const names = [place.name, ...(Array.isArray(place.aliases) ? place.aliases : [])];
      const matched = names.some((name) => String(name || "").toLowerCase().includes(needle) || needle.includes(String(name || "").toLowerCase()));
      if (!matched) return null;
      const position = coordinates(place);
      if (!position) return null;
      return {
        id: String(place.id || ""),
        name: text(place.name, 80),
        address: text(names.find((name) => name && name !== place.name) || "", 160),
        type: text(place.category, 120) || "campus",
        latitude: position.latitude,
        longitude: position.longitude,
      };
    })
    .filter(Boolean);
}

function mergeSearchResults(local, remote, limit = 12) {
  const seen = new Set();
  const merged = [];
  for (const result of [...local, ...remote]) {
    const key = String(result?.name || "").trim().toLowerCase();
    if (!key || seen.has(key) || merged.length >= limit) continue;
    seen.add(key);
    merged.push(result);
  }
  return merged;
}

async function amapPlaceSearch(keywords) {
  const key = String(process.env.AMAP_WEB_SERVICE_KEY || "").trim();
  if (!key) throw Object.assign(new Error("高德搜索服务尚未配置"), { statusCode: 503 });
  const query = new URLSearchParams({
    key,
    keywords,
    city: "泉州",
    citylimit: "true",
    location: (() => {
      const center = wgs84ToGcj02({
        latitude: (MAP_BOUNDS.minLatitude + MAP_BOUNDS.maxLatitude) / 2,
        longitude: (MAP_BOUNDS.minLongitude + MAP_BOUNDS.maxLongitude) / 2,
      });
      return `${center.longitude.toFixed(6)},${center.latitude.toFixed(6)}`;
    })(),
    radius: "2500",
    offset: "25",
    page: "1",
    extensions: "all",
    output: "JSON",
  });
  const response = await fetch(`${AMAP_PLACE_SEARCH_URL}?${query}`, { signal: AbortSignal.timeout(AMAP_ROUTE_TIMEOUT_MS) });
  const payload = await response.json().catch(() => null);
  if (!response.ok || payload?.status !== "1") {
    throw Object.assign(new Error(payload?.info || "高德搜索暂不可用"), { statusCode: 502 });
  }
  return (Array.isArray(payload.pois) ? payload.pois : []).map((poi) => {
    const [longitude, latitude] = String(poi.location || "").split(",").map(Number);
    if (!Number.isFinite(latitude) || !Number.isFinite(longitude)) return null;
    const position = coordinates(gcj02ToWgs84({ latitude, longitude }));
    if (!inCampus(position)) return null;
    return {
      id: text(poi.id, 80),
      name: text(poi.name, 80),
      address: text(poi.address, 160),
      type: text(poi.type, 120),
      latitude: position.latitude,
      longitude: position.longitude,
    };
  }).filter(Boolean);
}

function rateLimited(request) {
  const address = request.socket.remoteAddress || "unknown";
  const entry = submissions.get(address) || { count: 0, expires: Date.now() + 3600000 };
  if (entry.expires < Date.now()) { entry.count = 0; entry.expires = Date.now() + 3600000; }
  entry.count += 1; submissions.set(address, entry);
  return entry.count > 30;
}

function nextBatchNumber(database) {
  const values = [...database.places, ...database.aliasSuggestions, ...database.locationSuggestions]
    .map((item) => Number(item.batchNumber))
    .filter((value) => Number.isInteger(value) && value > 0);
  return Math.max(0, ...values) + 1;
}

function publicDatabase(database) {
  const placeById = new Map(database.places.map((place) => [place.id, place]));
  return {
    version: database.version,
    updatedAt: database.updatedAt,
    places: database.places.filter((place) => place.status !== "rejected").map(({ submittedBy, ...place }) => place),
    aliasSuggestions: database.aliasSuggestions
      .filter((suggestion) => suggestion.status === "pending")
      .map(({ id, placeId, aliases: values, status, createdAt, batchNumber, placeSnapshot }) => ({ id, placeId, aliases: values, status, createdAt, batchNumber, place: placeSnapshot || snapshotPlace(placeById.get(placeId)) })),
    locationSuggestions: database.locationSuggestions
      .filter((suggestion) => suggestion.status === "pending")
      .map(({ id, placeId, from, to, status, createdAt, batchNumber, placeSnapshot }) => ({ id, placeId, from, to, status, createdAt, batchNumber, place: placeSnapshot || snapshotPlace(placeById.get(placeId)) })),
  };
}

function snapshotPlace(place) {
  if (!place) return null;
  return {
    id: place.id,
    name: place.name,
    aliases: Array.isArray(place.aliases) ? place.aliases.slice(0, 20) : [],
    category: place.category,
    latitude: place.latitude,
    longitude: place.longitude,
  };
}

function addLocationHistory(place, from, to, source) {
  if (Math.abs(from.latitude - to.latitude) < 0.0000001 && Math.abs(from.longitude - to.longitude) < 0.0000001) return;
  place.locationHistory = [...(Array.isArray(place.locationHistory) ? place.locationHistory : []), { from, to, source, changedAt: now() }].slice(-20);
}

function exportPackage(database, includePending) {
  const localPlaces = database.places.filter((place) => place.source !== "map-reference-suggestion");
  const places = includePending ? localPlaces : localPlaces.filter((place) => place.status === "published");
  return { formatVersion: 1, source: "QNU community map", coordinateSystem: "WGS84", attribution: "© OpenStreetMap contributors · ODbL 1.0", bounds: MAP_BOUNDS, exportedAt: now(), places };
}

async function handleApi(request, response, url) {
  if (request.method === "OPTIONS") { response.writeHead(204, { "Access-Control-Allow-Methods": "GET,POST,PATCH,DELETE,OPTIONS", "Access-Control-Allow-Headers": "Content-Type, Authorization, X-Admin-Token" }); response.end(); return true; }
  const database = await readDatabase();
  const segments = url.pathname.split("/").filter(Boolean);
  if (url.pathname === "/api/health" && request.method === "GET") {
    send(response, 200, { ok: true, updatedAt: database.updatedAt, localEditor: LOCAL_EDITOR });
    return true;
  }
  if (url.pathname === "/api/calendar/holidays" && request.method === "GET") {
    const year = Number(url.searchParams.get("year"));
    const records = Number.isInteger(year) ? OFFICIAL_HOLIDAYS[year] : null;
    if (!records) { fail(response, 404, "该年份尚未发布校历安排"); return true; }
    const etag = `W/\"holidays-${year}-v1\"`;
    if (request.headers["if-none-match"] === etag) { response.writeHead(304, { ETag: etag, "Cache-Control": "public, max-age=86400" }); response.end(); return true; }
    send(response, 200, { year, version: 1, source: "国务院年度节假日安排（经服务端核验）", publishedAt: "2026-01-01", days: records.map(([date,name,kind]) => ({ date, name: date === "2025-10-06" ? "中秋节" : name === "国庆中秋" ? "国庆节" : name, kind })) }, { ETag: etag, "Cache-Control": "public, max-age=86400" });
    return true;
  }
  if (url.pathname === "/api/calendar/school" && request.method === "GET") {
    const requested = text(url.searchParams.get("schoolYear"), 20);
    try {
      const calendar = JSON.parse(await fs.readFile(SCHOOL_CALENDAR_PATH, "utf8"));
      if (requested && calendar.schoolYear !== requested) { fail(response, 404, "该学年校历尚未发布"); return true; }
      send(response, 200, calendar, { "Cache-Control": "public, max-age=3600" });
    } catch { fail(response, 404, "学校校历尚未同步"); }
    return true;
  }
  if (url.pathname === "/api/map/static" && request.method === "GET") {
    const center = coordinates({ latitude: url.searchParams.get("latitude"), longitude: url.searchParams.get("longitude") });
    const zoom = Number(url.searchParams.get("zoom"));
    const width = Math.min(1024, Math.max(300, Number(url.searchParams.get("width")) || 768));
    const height = Math.min(1024, Math.max(300, Number(url.searchParams.get("height")) || 768));
    if (!center || !Number.isInteger(zoom) || zoom < 12 || zoom > 17) { fail(response, 400, "地图中心或缩放级别无效"); return true; }
    try {
      const image = await amapStaticMap(center, width, height, zoom);
      sendBinary(response, 200, image.body, image.contentType, { "Cache-Control": "no-store" });
    } catch (error) {
      fail(response, error.statusCode || 502, error.message || "地图服务暂不可用");
    }
    return true;
  }
  if (url.pathname === "/api/search" && request.method === "GET") {
    const keywords = text(url.searchParams.get("keywords"), 80);
    if (!keywords) { send(response, 200, { results: [] }); return true; }
    const local = localPlaceSearch(database, keywords);
    let remote = [];
    try { remote = await amapPlaceSearch(keywords); }
    catch { remote = []; }
    send(response, 200, { results: mergeSearchResults(local, remote) });
    return true;
  }
  if (url.pathname === "/api/route" && request.method === "POST") {
    if (routeRateLimited(request)) { fail(response, 429, "路线请求过于频繁，请稍后再试"); return true; }
    let body;
    try { body = await readBody(request); } catch (error) { fail(response, 400, error.message || "请求格式错误"); return true; }
    const origin = coordinates(body.origin);
    const destination = coordinates(body.destination);
    if (!origin || !destination) { fail(response, 400, "起点或终点不在校园地图范围内"); return true; }
    try {
      send(response, 200, await amapWalkingRoute(origin, destination));
    } catch (error) {
      fail(response, error.statusCode || 502, error.message || "路线服务暂不可用");
    }
    return true;
  }
  if (url.pathname === "/api/auth/login" && request.method === "POST") {
    let body; try { body = await readBody(request); } catch (error) { fail(response, 400, error.message || "请求格式错误"); return true; }
    const username = text(body.username, 80);
    const user = (await readUsers()).find((candidate) => candidate.username === username);
    if (!user || !verifyPassword(body.password, user.passwordHash)) { fail(response, 401, "账号或密码不正确"); return true; }
    const sessionUser = userProfile(user);
    const token = randomBytes(32).toString("base64url");
    sessions.set(token, { user: sessionUser, expiresAt: Date.now() + 24 * 60 * 60 * 1000 });
    send(response, 200, { token, user: sessionUser }); return true;
  }
  if (url.pathname === "/api/auth/register" && request.method === "POST") {
    let body; try { body = await readBody(request); } catch (error) { fail(response, 400, error.message || "请求格式错误"); return true; }
    const username = text(body.username, 80);
    const password = String(body.password || "");
    if (username.length < 2 || password.length < 6) { fail(response, 400, "账号至少 2 个字符，密码至少 6 个字符"); return true; }
    const users = await readUsers();
    if (users.some((candidate) => candidate.username === username)) { fail(response, 409, "账号已存在"); return true; }
    const user = { id: `user-${randomUUID()}`, username, passwordHash: passwordHash(password), role: "user" };
    users.push(user); await writeUsers(users);
    const sessionUser = userProfile({ id: user.id, username: user.username, role: "user" });
    const token = randomBytes(32).toString("base64url");
    sessions.set(token, { user: sessionUser, expiresAt: Date.now() + 24 * 60 * 60 * 1000 });
    send(response, 201, { token, user: sessionUser }); return true;
  }
  if (url.pathname === "/api/auth/me" && request.method === "GET") {
    const user = currentUser(request); if (!user) { fail(response, 401, "未登录"); return true; }
    send(response, 200, { user, localEditor: LOCAL_EDITOR }); return true;
  }
  if (url.pathname === "/api/auth/logout" && request.method === "POST") { sessions.delete(getToken(request)); send(response, 200, { ok: true }); return true; }
  if (url.pathname === "/api/places" && request.method === "GET") { send(response, 200, publicDatabase(database)); return true; }
  if (url.pathname === "/api/places" && request.method === "POST") {
    const user = currentUser(request); if (!user) { fail(response, 401, "请登录后提交建议"); return true; }
    if (!hasPermission(user, "suggest")) { fail(response, 403, "当前账号没有提交建议权限"); return true; }
    if (rateLimited(request)) { fail(response, 429, "提交过于频繁，请稍后再试"); return true; }
    let body; try { body = await readBody(request); } catch (error) { fail(response, 400, error.message || "请求格式错误"); return true; }
    const name = text(body.name, 80); const position = coordinates(body); const values = aliases(body.aliases); const category = "other";
    if (!name || !position) { fail(response, 400, "请提供地点名称和地图范围内的坐标"); return true; }
    const place = {
      id: `community-${randomUUID()}`,
      name,
      aliases: values,
      category,
      ...position,
      note: "",
      status: hasPermission(user, "manage") ? "published" : "pending",
      source: hasPermission(user, "manage") ? "local-editor" : "community",
      coordinateSystem: "WGS84",
      submittedBy: user.username,
      batchNumber: nextBatchNumber(database),
      createdAt: now(),
    };
    database.places.push(place); await writeDatabase(database); send(response, 201, { place }); return true;
  }
  if (segments[0] !== "api") return false;
  if (segments[1] === "export" && request.method === "GET") {
    const all = url.searchParams.get("scope") === "all";
    if (all && !hasPermission(currentUser(request), "manage")) { fail(response, currentUser(request) ? 403 : 401, "需要地点管理权限"); return true; }
    send(response, 200, exportPackage(database, all)); return true;
  }
  if (segments[1] === "places" && segments[2] && segments[3] === "publish" && request.method === "POST") {
    if (!hasPermission(currentUser(request), "review")) { fail(response, currentUser(request) ? 403 : 401, "需要审核权限"); return true; }
    const place = database.places.find((item) => item.id === segments[2]); if (!place) { fail(response, 404, "地点不存在"); return true; }
    place.status = "published"; place.reviewedAt = now(); await writeDatabase(database); send(response, 200, { place }); return true;
  }
  if (segments[1] === "places" && segments[2] && segments[3] === "reject" && request.method === "POST") {
    if (!hasPermission(currentUser(request), "review")) { fail(response, currentUser(request) ? 403 : 401, "需要审核权限"); return true; }
    const place = database.places.find((item) => item.id === segments[2]); if (!place) { fail(response, 404, "地点不存在"); return true; }
    place.status = "rejected"; place.reviewedAt = now(); await writeDatabase(database); send(response, 200, { place }); return true;
  }
  if (segments[1] === "places" && segments[2] && segments[3] === "location-suggestions" && request.method === "POST") {
    const user = currentUser(request); if (!user) { fail(response, 401, "请登录后提交位置建议"); return true; }
    if (!hasPermission(user, "suggest")) { fail(response, 403, "当前账号没有提交建议权限"); return true; }
    if (rateLimited(request)) { fail(response, 429, "提交过于频繁，请稍后再试"); return true; }
    const place = database.places.find((item) => item.id === segments[2]); if (!place || place.status === "rejected") { fail(response, 404, "地点不存在"); return true; }
    let body; try { body = await readBody(request); } catch (error) { fail(response, 400, error.message || "请求格式错误"); return true; }
    const to = coordinates(body); if (!to) { fail(response, 400, "建议位置不在校园地图范围内"); return true; }
    const from = coordinates(place); if (!from) { fail(response, 400, "当前地点坐标无效"); return true; }
    const duplicate = database.locationSuggestions.some((item) => item.placeId === place.id && item.status === "pending" && item.to.latitude === to.latitude && item.to.longitude === to.longitude);
    if (duplicate) { fail(response, 409, "已有相同的位置建议"); return true; }
    const suggestion = { id: `location-${randomUUID()}`, placeId: place.id, placeSnapshot: snapshotPlace(place), from, to, status: "pending", submittedBy: user.username, batchNumber: nextBatchNumber(database), createdAt: now() };
    database.locationSuggestions.push(suggestion); await writeDatabase(database); send(response, 201, { suggestion }); return true;
  }
  if (segments[1] === "location-suggestions" && segments[2] && segments[3] === "approve" && request.method === "POST") {
    if (!hasPermission(currentUser(request), "review")) { fail(response, currentUser(request) ? 403 : 401, "需要审核权限"); return true; }
    const suggestion = database.locationSuggestions.find((item) => item.id === segments[2]); if (!suggestion) { fail(response, 404, "位置建议不存在"); return true; }
    const place = database.places.find((item) => item.id === suggestion.placeId); if (!place) { fail(response, 404, "对应地点不存在"); return true; }
    const from = coordinates(place); const to = coordinates(suggestion.to); if (!from || !to) { fail(response, 400, "位置建议坐标无效"); return true; }
    addLocationHistory(place, from, to, "community-location-suggestion");
    Object.assign(place, to, { coordinateSystem: "WGS84", coordinateSource: "community-location-suggestion", positionUpdatedAt: now() });
    suggestion.status = "approved"; suggestion.reviewedAt = now(); await writeDatabase(database); send(response, 200, { place, suggestion }); return true;
  }
  if (segments[1] === "location-suggestions" && segments[2] && segments[3] === "reject" && request.method === "POST") {
    if (!hasPermission(currentUser(request), "review")) { fail(response, currentUser(request) ? 403 : 401, "需要审核权限"); return true; }
    const suggestion = database.locationSuggestions.find((item) => item.id === segments[2]); if (!suggestion) { fail(response, 404, "位置建议不存在"); return true; }
    suggestion.status = "rejected"; suggestion.reviewedAt = now(); await writeDatabase(database); send(response, 200, { suggestion }); return true;
  }
  if (segments[1] === "places" && segments[2] && request.method === "PATCH") {
    if (!hasPermission(currentUser(request), "manage")) { fail(response, currentUser(request) ? 403 : 401, "需要地点管理权限"); return true; }
    const place = database.places.find((item) => item.id === segments[2]); if (!place) { fail(response, 404, "地点不存在"); return true; }
    let body; try { body = await readBody(request); } catch (error) { fail(response, 400, error.message || "请求格式错误"); return true; }
    let changed = false;
    if (body.name !== undefined) { const name = text(body.name, 80); if (!name) { fail(response, 400, "地点名称不能为空"); return true; } place.name = name; changed = true; }
    if (body.aliases !== undefined) { place.aliases = aliases(body.aliases); changed = true; }
    if (body.latitude !== undefined || body.longitude !== undefined) {
      const position = coordinates(body); if (!position) { fail(response, 400, "坐标不在校园地图范围内"); return true; }
      const from = coordinates(place); if (from) addLocationHistory(place, from, position, "administrator-adjusted");
      Object.assign(place, position, { coordinateSystem: "WGS84", coordinateSource: "administrator-adjusted", positionUpdatedAt: now() }); changed = true;
    }
    if (!changed) { fail(response, 400, "没有可保存的修改"); return true; }
    place.updatedAt = now();
    await writeDatabase(database); send(response, 200, { place }); return true;
  }
  if (segments[1] === "places" && segments[2] && segments[3] === "aliases" && request.method === "POST") {
    const user = currentUser(request); if (!user) { fail(response, 401, "请登录后提交建议"); return true; }
    if (!hasPermission(user, "suggest")) { fail(response, 403, "当前账号没有提交建议权限"); return true; }
    if (rateLimited(request)) { fail(response, 429, "提交过于频繁，请稍后再试"); return true; }
    const place = database.places.find((item) => item.id === segments[2]); if (!place) { fail(response, 404, "地点不存在"); return true; }
    let body; try { body = await readBody(request); } catch (error) { fail(response, 400, error.message || "请求格式错误"); return true; }
    const values = aliases(body.aliases); if (!values.length) { fail(response, 400, "请至少填写一个别称"); return true; }
    if (hasPermission(user, "manage")) {
      place.aliases = [...new Set([...(place.aliases || []), ...values])].slice(0, 20);
      place.updatedAt = now();
      await writeDatabase(database);
      send(response, 200, { place });
      return true;
    }
    const suggestion = { id: `alias-${randomUUID()}`, placeId: place.id, placeSnapshot: snapshotPlace(place), aliases: values, note: "", status: "pending", submittedBy: user.username, batchNumber: nextBatchNumber(database), createdAt: now() };
    database.aliasSuggestions.push(suggestion); await writeDatabase(database); send(response, 201, { suggestion }); return true;
  }
  if (segments[1] === "places" && segments[2] && request.method === "DELETE") {
    if (!hasPermission(currentUser(request), "manage")) { fail(response, currentUser(request) ? 403 : 401, "需要地点管理权限"); return true; }
    const before = database.places.length; database.places = database.places.filter((item) => item.id !== segments[2]); if (database.places.length === before) { fail(response, 404, "地点不存在"); return true; }
    database.aliasSuggestions = database.aliasSuggestions.filter((item) => item.placeId !== segments[2]);
    database.locationSuggestions = database.locationSuggestions.filter((item) => item.placeId !== segments[2]);
    await writeDatabase(database); send(response, 200, { ok: true }); return true;
  }
  if (segments[1] === "suggestions" && segments[2] && segments[3] === "approve" && request.method === "POST") {
    if (!hasPermission(currentUser(request), "review")) { fail(response, currentUser(request) ? 403 : 401, "需要审核权限"); return true; }
    const suggestion = database.aliasSuggestions.find((item) => item.id === segments[2]); if (!suggestion) { fail(response, 404, "别称建议不存在"); return true; }
    const place = database.places.find((item) => item.id === suggestion.placeId); if (!place) { fail(response, 404, "对应地点不存在"); return true; }
    place.aliases = [...new Set([...place.aliases, ...suggestion.aliases])].slice(0, 20); suggestion.status = "approved"; suggestion.reviewedAt = now(); await writeDatabase(database); send(response, 200, { place, suggestion }); return true;
  }
  if (segments[1] === "suggestions" && segments[2] && segments[3] === "reject" && request.method === "POST") {
    if (!hasPermission(currentUser(request), "review")) { fail(response, currentUser(request) ? 403 : 401, "需要审核权限"); return true; }
    const suggestion = database.aliasSuggestions.find((item) => item.id === segments[2]); if (!suggestion) { fail(response, 404, "别称建议不存在"); return true; }
    suggestion.status = "rejected"; suggestion.reviewedAt = now(); await writeDatabase(database); send(response, 200, { suggestion }); return true;
  }
  fail(response, 404, "接口不存在"); return true;
}

const MIME = { ".html": "text/html; charset=utf-8", ".js": "text/javascript; charset=utf-8", ".css": "text/css; charset=utf-8", ".json": "application/json; charset=utf-8", ".svg": "image/svg+xml", ".png": "image/png", ".jpg": "image/jpeg" };
async function serveStatic(request, response, url) {
  if (request.method !== "GET" && request.method !== "HEAD") { fail(response, 405, "方法不支持"); return; }
  let pathname; try { pathname = decodeURIComponent(url.pathname); } catch { fail(response, 400, "路径格式错误"); return; }
  if (pathname === "/") pathname = "/index.html";
  if (pathname.includes("..")) { fail(response, 400, "非法路径"); return; }
  let filePath = path.join(ROOT, pathname.replace(/^\/+/, ""));
  try { const info = await fs.stat(filePath); if (info.isDirectory()) filePath = path.join(filePath, "index.html"); const body = await fs.readFile(filePath); response.writeHead(200, { "Content-Type": MIME[path.extname(filePath)] || "application/octet-stream", "Cache-Control": pathname.endsWith(".json") ? "no-cache" : "public, max-age=300", "X-Content-Type-Options": "nosniff" }); if (request.method !== "HEAD") response.end(body); else response.end(); }
  catch { fail(response, 404, "资源不存在"); }
}

createServer(async (request, response) => {
  const url = new URL(request.url || "/", `http://${request.headers.host || "localhost"}`);
  try { if (url.pathname.startsWith("/api/")) await handleApi(request, response, url); else await serveStatic(request, response, url); }
  catch (error) { console.error(error); if (!response.headersSent) fail(response, 500, "服务器内部错误"); }
}).listen(PORT, BIND, () => console.log(`QNU campus map listening on http://${BIND}:${PORT}${LOCAL_EDITOR ? " (local editor)" : ""}`));
