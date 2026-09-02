import { createServer } from "node:http";
import { randomBytes, randomUUID, scryptSync, timingSafeEqual } from "node:crypto";
import { promises as fs } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const ROOT = path.dirname(fileURLToPath(import.meta.url));
const DATA_PATH = path.join(ROOT, "data", "places.json");
const USERS_PATH = process.env.MAP_USERS_PATH || path.join(ROOT, "data", "users.json");
const PORT = Number(process.env.PORT || 19120);
const ADMIN_TOKEN = String(process.env.MAP_ADMIN_TOKEN || "");
const CATEGORIES = new Set(["building", "service", "entrance", "landmark", "other"]);
const MAP_BOUNDS = { minLatitude: 24.8642, minLongitude: 118.659, maxLatitude: 24.8782, maxLongitude: 118.6765 };
const submissions = new Map();
const sessions = new Map();

const now = () => new Date().toISOString();
const json = (value) => JSON.stringify(value);

async function readDatabase() {
  try {
    const parsed = JSON.parse(await fs.readFile(DATA_PATH, "utf8"));
    return { version: 1, updatedAt: parsed.updatedAt || now(), places: Array.isArray(parsed.places) ? parsed.places : [], aliasSuggestions: Array.isArray(parsed.aliasSuggestions) ? parsed.aliasSuggestions : [], locationSuggestions: Array.isArray(parsed.locationSuggestions) ? parsed.locationSuggestions : [] };
  } catch {
    return { version: 1, updatedAt: now(), places: [], aliasSuggestions: [], locationSuggestions: [] };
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

function getToken(request) {
  const bearer = request.headers.authorization || "";
  return bearer.startsWith("Bearer ") ? bearer.slice(7) : String(request.headers["x-admin-token"] || "");
}

function currentUser(request) {
  const token = getToken(request);
  if (!token) return null;
  if (ADMIN_TOKEN && token === ADMIN_TOKEN) return { id: "legacy-admin", username: "管理员", role: "admin" };
  const session = sessions.get(token);
  if (!session || session.expiresAt < Date.now()) { sessions.delete(token); return null; }
  return session.user;
}

function isAdmin(request) { return currentUser(request)?.role === "admin"; }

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
  return {
    version: database.version,
    updatedAt: database.updatedAt,
    places: database.places.filter((place) => place.status !== "rejected").map(({ submittedBy, ...place }) => place),
    aliasSuggestions: database.aliasSuggestions
      .filter((suggestion) => suggestion.status === "pending")
      .map(({ id, placeId, aliases: values, status, createdAt, batchNumber }) => ({ id, placeId, aliases: values, status, createdAt, batchNumber })),
    locationSuggestions: database.locationSuggestions
      .filter((suggestion) => suggestion.status === "pending")
      .map(({ id, placeId, from, to, status, createdAt, batchNumber }) => ({ id, placeId, from, to, status, createdAt, batchNumber })),
  };
}

function addLocationHistory(place, from, to, source) {
  if (Math.abs(from.latitude - to.latitude) < 0.0000001 && Math.abs(from.longitude - to.longitude) < 0.0000001) return;
  place.locationHistory = [...(Array.isArray(place.locationHistory) ? place.locationHistory : []), { from, to, source, changedAt: now() }].slice(-20);
}

function exportPackage(database, includePending) {
  const places = includePending ? database.places : database.places.filter((place) => place.status === "published");
  return { formatVersion: 1, source: "QNU community map", coordinateSystem: "WGS84", attribution: "© OpenStreetMap contributors · ODbL 1.0", bounds: MAP_BOUNDS, exportedAt: now(), places };
}

async function handleApi(request, response, url) {
  if (request.method === "OPTIONS") { response.writeHead(204, { "Access-Control-Allow-Methods": "GET,POST,PATCH,DELETE,OPTIONS", "Access-Control-Allow-Headers": "Content-Type, Authorization, X-Admin-Token" }); response.end(); return true; }
  const database = await readDatabase();
  const segments = url.pathname.split("/").filter(Boolean);
  if (url.pathname === "/api/health" && request.method === "GET") { send(response, 200, { ok: true, updatedAt: database.updatedAt }); return true; }
  if (url.pathname === "/api/auth/login" && request.method === "POST") {
    let body; try { body = await readBody(request); } catch (error) { fail(response, 400, error.message || "请求格式错误"); return true; }
    const username = text(body.username, 80);
    const user = (await readUsers()).find((candidate) => candidate.username === username);
    if (!user || !verifyPassword(body.password, user.passwordHash)) { fail(response, 401, "账号或密码不正确"); return true; }
    const sessionUser = { id: user.id || `user-${randomUUID()}`, username: user.username, role: user.role === "admin" ? "admin" : "user" };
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
    const sessionUser = { id: user.id, username: user.username, role: "user" };
    const token = randomBytes(32).toString("base64url");
    sessions.set(token, { user: sessionUser, expiresAt: Date.now() + 24 * 60 * 60 * 1000 });
    send(response, 201, { token, user: sessionUser }); return true;
  }
  if (url.pathname === "/api/auth/me" && request.method === "GET") {
    const user = currentUser(request); if (!user) { fail(response, 401, "未登录"); return true; }
    send(response, 200, { user }); return true;
  }
  if (url.pathname === "/api/auth/logout" && request.method === "POST") { sessions.delete(getToken(request)); send(response, 200, { ok: true }); return true; }
  if (url.pathname === "/api/places" && request.method === "GET") { send(response, 200, publicDatabase(database)); return true; }
  if (url.pathname === "/api/places" && request.method === "POST") {
    const user = currentUser(request); if (!user) { fail(response, 401, "请登录后提交建议"); return true; }
    if (rateLimited(request)) { fail(response, 429, "提交过于频繁，请稍后再试"); return true; }
    let body; try { body = await readBody(request); } catch (error) { fail(response, 400, error.message || "请求格式错误"); return true; }
    const name = text(body.name, 80); const position = coordinates(body); const values = aliases(body.aliases); const category = "other";
    if (!name || !position) { fail(response, 400, "请提供地点名称和地图范围内的坐标"); return true; }
    const place = { id: `community-${randomUUID()}`, name, aliases: values, category, ...position, note: "", status: "pending", source: "community", coordinateSystem: "WGS84", submittedBy: user.username, batchNumber: nextBatchNumber(database), createdAt: now() };
    database.places.push(place); await writeDatabase(database); send(response, 201, { place }); return true;
  }
  if (segments[0] !== "api") return false;
  if (segments[1] === "export" && request.method === "GET") {
    const all = url.searchParams.get("scope") === "all";
    if (all && !isAdmin(request)) { fail(response, 401, "需要管理员令牌"); return true; }
    send(response, 200, exportPackage(database, all)); return true;
  }
  if (segments[1] === "places" && segments[2] && segments[3] === "publish" && request.method === "POST") {
    if (!isAdmin(request)) { fail(response, 401, "需要管理员权限"); return true; }
    const place = database.places.find((item) => item.id === segments[2]); if (!place) { fail(response, 404, "地点不存在"); return true; }
    place.status = "published"; place.reviewedAt = now(); await writeDatabase(database); send(response, 200, { place }); return true;
  }
  if (segments[1] === "places" && segments[2] && segments[3] === "reject" && request.method === "POST") {
    if (!isAdmin(request)) { fail(response, 401, "需要管理员权限"); return true; }
    const place = database.places.find((item) => item.id === segments[2]); if (!place) { fail(response, 404, "地点不存在"); return true; }
    place.status = "rejected"; place.reviewedAt = now(); await writeDatabase(database); send(response, 200, { place }); return true;
  }
  if (segments[1] === "places" && segments[2] && segments[3] === "location-suggestions" && request.method === "POST") {
    const user = currentUser(request); if (!user) { fail(response, 401, "请登录后提交位置建议"); return true; }
    if (rateLimited(request)) { fail(response, 429, "提交过于频繁，请稍后再试"); return true; }
    const place = database.places.find((item) => item.id === segments[2]); if (!place || place.status === "rejected") { fail(response, 404, "地点不存在"); return true; }
    let body; try { body = await readBody(request); } catch (error) { fail(response, 400, error.message || "请求格式错误"); return true; }
    const to = coordinates(body); if (!to) { fail(response, 400, "建议位置不在校园地图范围内"); return true; }
    const from = coordinates(place); if (!from) { fail(response, 400, "当前地点坐标无效"); return true; }
    const duplicate = database.locationSuggestions.some((item) => item.placeId === place.id && item.status === "pending" && item.to.latitude === to.latitude && item.to.longitude === to.longitude);
    if (duplicate) { fail(response, 409, "已有相同的位置建议"); return true; }
    const suggestion = { id: `location-${randomUUID()}`, placeId: place.id, from, to, status: "pending", submittedBy: user.username, batchNumber: nextBatchNumber(database), createdAt: now() };
    database.locationSuggestions.push(suggestion); await writeDatabase(database); send(response, 201, { suggestion }); return true;
  }
  if (segments[1] === "location-suggestions" && segments[2] && segments[3] === "approve" && request.method === "POST") {
    if (!isAdmin(request)) { fail(response, 401, "需要管理员权限"); return true; }
    const suggestion = database.locationSuggestions.find((item) => item.id === segments[2]); if (!suggestion) { fail(response, 404, "位置建议不存在"); return true; }
    const place = database.places.find((item) => item.id === suggestion.placeId); if (!place) { fail(response, 404, "对应地点不存在"); return true; }
    const from = coordinates(place); const to = coordinates(suggestion.to); if (!from || !to) { fail(response, 400, "位置建议坐标无效"); return true; }
    addLocationHistory(place, from, to, "community-location-suggestion");
    Object.assign(place, to, { coordinateSystem: "WGS84", coordinateSource: "community-location-suggestion", positionUpdatedAt: now() });
    suggestion.status = "approved"; suggestion.reviewedAt = now(); await writeDatabase(database); send(response, 200, { place, suggestion }); return true;
  }
  if (segments[1] === "location-suggestions" && segments[2] && segments[3] === "reject" && request.method === "POST") {
    if (!isAdmin(request)) { fail(response, 401, "需要管理员权限"); return true; }
    const suggestion = database.locationSuggestions.find((item) => item.id === segments[2]); if (!suggestion) { fail(response, 404, "位置建议不存在"); return true; }
    suggestion.status = "rejected"; suggestion.reviewedAt = now(); await writeDatabase(database); send(response, 200, { suggestion }); return true;
  }
  if (segments[1] === "places" && segments[2] && request.method === "PATCH") {
    if (!isAdmin(request)) { fail(response, 401, "需要管理员权限"); return true; }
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
    if (rateLimited(request)) { fail(response, 429, "提交过于频繁，请稍后再试"); return true; }
    const place = database.places.find((item) => item.id === segments[2]); if (!place) { fail(response, 404, "地点不存在"); return true; }
    let body; try { body = await readBody(request); } catch (error) { fail(response, 400, error.message || "请求格式错误"); return true; }
    const values = aliases(body.aliases); if (!values.length) { fail(response, 400, "请至少填写一个别称"); return true; }
    const suggestion = { id: `alias-${randomUUID()}`, placeId: place.id, aliases: values, note: "", status: "pending", submittedBy: user.username, batchNumber: nextBatchNumber(database), createdAt: now() };
    database.aliasSuggestions.push(suggestion); await writeDatabase(database); send(response, 201, { suggestion }); return true;
  }
  if (segments[1] === "places" && segments[2] && request.method === "DELETE") {
    if (!isAdmin(request)) { fail(response, 401, "需要管理员令牌"); return true; }
    const before = database.places.length; database.places = database.places.filter((item) => item.id !== segments[2]); if (database.places.length === before) { fail(response, 404, "地点不存在"); return true; }
    database.aliasSuggestions = database.aliasSuggestions.filter((item) => item.placeId !== segments[2]);
    database.locationSuggestions = database.locationSuggestions.filter((item) => item.placeId !== segments[2]);
    await writeDatabase(database); send(response, 200, { ok: true }); return true;
  }
  if (segments[1] === "suggestions" && segments[2] && segments[3] === "approve" && request.method === "POST") {
    if (!isAdmin(request)) { fail(response, 401, "需要管理员权限"); return true; }
    const suggestion = database.aliasSuggestions.find((item) => item.id === segments[2]); if (!suggestion) { fail(response, 404, "别称建议不存在"); return true; }
    const place = database.places.find((item) => item.id === suggestion.placeId); if (!place) { fail(response, 404, "对应地点不存在"); return true; }
    place.aliases = [...new Set([...place.aliases, ...suggestion.aliases])].slice(0, 20); suggestion.status = "approved"; suggestion.reviewedAt = now(); await writeDatabase(database); send(response, 200, { place, suggestion }); return true;
  }
  if (segments[1] === "suggestions" && segments[2] && segments[3] === "reject" && request.method === "POST") {
    if (!isAdmin(request)) { fail(response, 401, "需要管理员权限"); return true; }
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
}).listen(PORT, "127.0.0.1", () => console.log(`QNU campus map listening on http://127.0.0.1:${PORT}`));
