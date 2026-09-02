const deployedBase = location.pathname.startsWith("/qztc/ditu") ? "/qztc/ditu" : "";
const dataUrl = `${deployedBase}/data/campus-map.json`;
const apiUrl = `${deployedBase}/api`;

const icons = {
  search: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round"><circle cx="11" cy="11" r="6.5"/><path d="m16 16 4.2 4.2"/></svg>',
  locate: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><circle cx="12" cy="12" r="3.3"/><path d="M12 2v3M12 19v3M2 12h3M19 12h3"/></svg>',
  plus: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M12 5v14M5 12h14"/></svg>',
  close: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="m6 6 12 12M18 6 6 18"/></svg>',
  fit: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><path d="M4 9V4h5M15 4h5v5M20 15v5h-5M9 20H4v-5"/></svg>',
  refresh: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><path d="M20 11a8 8 0 0 0-14.8-4M4 5v4h4M4 13a8 8 0 0 0 14.8 4M20 19v-4h-4"/></svg>',
  download: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><path d="M12 3v12M7.5 10.5 12 15l4.5-4.5M4 20h16"/></svg>',
  pin: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"><path d="M20 10c0 5-8 11-8 11S4 15 4 10a8 8 0 1 1 16 0Z"/><circle cx="12" cy="10" r="2.5"/></svg>',
  compass: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"><circle cx="12" cy="12" r="8.5"/><path d="m15.5 8.5-2 5-5 2 2-5 5-2Z"/></svg>',
  check: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="m5 12 4.2 4.2L19 6.5"/></svg>',
  route: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><circle cx="6" cy="18" r="2.1"/><circle cx="18" cy="6" r="2.1"/><path d="M7.8 16.9c2.2-1.6.8-4.2 3.4-5.7 2-1.2 3.4.1 5.1-1.9"/></svg>',
  edit: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M4 20h4l10.5-10.5a2.8 2.8 0 0 0-4-4L4 16v4Z"/><path d="m13.5 6.5 4 4"/></svg>',
  trash: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><path d="M4 7h16M9 7V4h6v3M7 7l1 13h8l1-13"/></svg>'
};

const state = {
  dataset: null,
  places: [],
  aliasSuggestions: [],
  selected: null,
  route: null,
  location: null,
  graph: null,
  addMode: false,
  dialogContext: null,
  view: { zoom: 1, panX: 0, panY: 0 },
  layers: { building: true, road: true, path: true, landscape: true, label: true },
  adminToken: sessionStorage.getItem("qnu-campus-map-admin-token") || ""
};

const dom = {
  canvas: document.querySelector("#map-canvas"), frame: document.querySelector("#map-frame"), loading: document.querySelector("#map-loading"),
  status: document.querySelector("#map-status"), coordinate: document.querySelector("#coordinate-readout"), routeSummary: document.querySelector("#route-summary"),
  zoomReadout: document.querySelector("#zoom-readout"), search: document.querySelector("#search-input"), searchSection: document.querySelector("#search-results-section"),
  searchResults: document.querySelector("#search-results"), searchCount: document.querySelector("#search-count"), selectedSection: document.querySelector("#selected-section"),
  selectedPlace: document.querySelector("#selected-place"), addButton: document.querySelector("#add-button"), addModeIndicator: document.querySelector("#add-mode-indicator"),
  dialog: document.querySelector("#place-dialog"), form: document.querySelector("#place-form"), dialogTitle: document.querySelector("#dialog-title"),
  dialogCoordinate: document.querySelector("#dialog-coordinate"), dialogFootnote: document.querySelector("#dialog-footnote"), placeName: document.querySelector("#place-name"),
  placeAliases: document.querySelector("#place-aliases"), placeCategory: document.querySelector("#place-category"), placeNote: document.querySelector("#place-note"),
  submitPlace: document.querySelector("#submit-place"), toast: document.querySelector("#toast"), publishedCount: document.querySelector("#published-count"),
  pendingCount: document.querySelector("#pending-count"), aliasCount: document.querySelector("#alias-count"), adminToken: document.querySelector("#admin-token")
};

const canvasContext = dom.canvas.getContext("2d");
const rad = Math.PI / 180;
let canvasSize = { width: 1, height: 1, ratio: 1 };
let pointer = null;
let toastTimer = 0;

function escapeHtml(value) {
  return String(value || "").replace(/[&<>'"]/g, (character) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", "'": "&#39;", '"': "&quot;" })[character]);
}

function formatCoordinate(point) { return `${point.latitude.toFixed(6)}, ${point.longitude.toFixed(6)}`; }
function categoryName(category, place = null) {
  if (place?.isDormitory) return "宿舍楼";
  return ({ building: "教学建筑", service: "服务设施", entrance: "出入口", landmark: "公共空间", other: "其他地点" })[category] || "校内地点";
}
function isPublished(place) { return place.status === "published"; }
function authHeaders() { return state.adminToken ? { Authorization: `Bearer ${state.adminToken}` } : {}; }

function setStatus(text, tone = "normal") {
  dom.status.textContent = text;
  dom.status.style.color = tone === "error" ? "#bd5e58" : tone === "success" ? "#2b806f" : "";
}

function showToast(message) {
  clearTimeout(toastTimer);
  dom.toast.textContent = message;
  dom.toast.classList.add("visible");
  toastTimer = setTimeout(() => dom.toast.classList.remove("visible"), 3300);
}

function hydrateIcons() {
  document.querySelectorAll("[data-icon]").forEach((element) => {
    const icon = icons[element.dataset.icon];
    if (!icon) return;
    if (element.tagName === "SPAN") element.innerHTML = icon;
    else element.insertAdjacentHTML("afterbegin", icon);
  });
}

async function request(path, options = {}) {
  const response = await fetch(`${apiUrl}${path}`, { headers: { ...(options.body ? { "Content-Type": "application/json" } : {}), ...authHeaders(), ...(options.headers || {}) }, ...options });
  const payload = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(payload.error || "请求失败");
  return payload;
}

async function loadPlaces({ quiet = false } = {}) {
  try {
    const payload = await request("/places");
    state.places = payload.places || [];
    state.aliasSuggestions = payload.aliasSuggestions || [];
    updateCounts();
    if (!quiet) setStatus(`已加载 ${state.places.filter(isPublished).length} 个已发布地点`, "success");
  } catch (error) {
    if (!quiet) setStatus("地点服务暂不可用，地图仍可浏览", "error");
    showToast(error.message);
  }
}

async function initialise() {
  hydrateIcons();
  dom.adminToken.value = state.adminToken;
  try {
    const [mapResponse] = await Promise.all([fetch(dataUrl), loadPlaces({ quiet: true })]);
    if (!mapResponse.ok) throw new Error("无法读取校园矢量数据");
    state.dataset = await mapResponse.json();
    state.graph = buildGraph(state.dataset.features || []);
    resizeCanvas();
    resetView();
    dom.loading.hidden = true;
    const buildingCount = state.dataset.features.filter((feature) => feature.kind === "building").length;
    const roadCount = state.dataset.features.filter((feature) => feature.kind === "road" || feature.kind === "path").length;
    setStatus(`本地矢量地图 · ${buildingCount} 栋建筑 · ${roadCount} 条道路与路径`, "success");
  } catch (error) {
    dom.loading.innerHTML = `<span>地图加载失败：${escapeHtml(error.message)}</span>`;
    setStatus("地图加载失败", "error");
  }
}

function updateCounts() {
  dom.publishedCount.textContent = state.places.filter(isPublished).length;
  dom.pendingCount.textContent = state.places.filter((place) => !isPublished(place)).length;
  dom.aliasCount.textContent = state.places.reduce((total, place) => total + (place.aliases || []).length, 0);
}

function world(point) {
  const bounds = state.dataset.bounds;
  const centerLatitude = (bounds.minLatitude + bounds.maxLatitude) / 2;
  return { x: (point.longitude - bounds.minLongitude) * 111320 * Math.cos(centerLatitude * rad), y: (bounds.maxLatitude - point.latitude) * 110540 };
}

function mapMetrics() {
  const bounds = state.dataset.bounds;
  const start = world({ latitude: bounds.minLatitude, longitude: bounds.minLongitude });
  const end = world({ latitude: bounds.maxLatitude, longitude: bounds.maxLongitude });
  const worldWidth = Math.abs(end.x - start.x); const worldHeight = Math.abs(end.y - start.y);
  const padding = Math.min(70, Math.max(34, canvasSize.width * .07));
  const baseScale = Math.min((canvasSize.width - padding * 2) / worldWidth, (canvasSize.height - padding * 2) / worldHeight);
  return { scale: baseScale * state.view.zoom, centerX: canvasSize.width / 2, centerY: canvasSize.height / 2, midX: worldWidth / 2, midY: worldHeight / 2 };
}

function screenPoint(point) {
  const value = world(point); const metrics = mapMetrics();
  return { x: metrics.centerX + (value.x - metrics.midX) * metrics.scale + state.view.panX, y: metrics.centerY + (value.y - metrics.midY) * metrics.scale + state.view.panY };
}

function coordinateAt(x, y) {
  const metrics = mapMetrics();
  const localX = (x - metrics.centerX - state.view.panX) / metrics.scale + metrics.midX;
  const localY = (y - metrics.centerY - state.view.panY) / metrics.scale + metrics.midY;
  const bounds = state.dataset.bounds; const centerLatitude = (bounds.minLatitude + bounds.maxLatitude) / 2;
  return { longitude: bounds.minLongitude + localX / (111320 * Math.cos(centerLatitude * rad)), latitude: bounds.maxLatitude - localY / 110540 };
}

function resizeCanvas() {
  const rect = dom.canvas.getBoundingClientRect(); const ratio = Math.min(window.devicePixelRatio || 1, 2);
  canvasSize = { width: Math.max(1, rect.width), height: Math.max(1, rect.height), ratio };
  dom.canvas.width = Math.round(canvasSize.width * ratio); dom.canvas.height = Math.round(canvasSize.height * ratio);
  canvasContext.setTransform(ratio, 0, 0, ratio, 0, 0);
  draw();
}

function resetView() { state.view = { zoom: 1, panX: 0, panY: 0 }; updateZoom(); draw(); }
function updateZoom() { dom.zoomReadout.textContent = `${Math.round(state.view.zoom * 100)}%`; }
function zoomAt(factor, x = canvasSize.width / 2, y = canvasSize.height / 2) {
  const before = coordinateAt(x, y); state.view.zoom = Math.max(.7, Math.min(5, state.view.zoom * factor));
  const after = screenPoint(before); state.view.panX += x - after.x; state.view.panY += y - after.y; updateZoom(); draw();
}

function pathFor(points, close = false) {
  if (!points?.length) return;
  const start = screenPoint(points[0]); canvasContext.beginPath(); canvasContext.moveTo(start.x, start.y);
  for (let index = 1; index < points.length; index += 1) { const point = screenPoint(points[index]); canvasContext.lineTo(point.x, point.y); }
  if (close) canvasContext.closePath();
}

function drawFeatures(kind, style) {
  for (const feature of state.dataset.features || []) {
    if (!kind(feature)) continue;
    const polygon = feature.kind === "building" || ["water", "green", "sport", "parking"].includes(feature.kind);
    pathFor(feature.points, polygon);
    if (style.fill) { canvasContext.fillStyle = style.fill(feature); canvasContext.fill(); }
    if (style.stroke) { canvasContext.strokeStyle = style.stroke(feature); canvasContext.lineWidth = style.width(feature); canvasContext.lineJoin = "round"; canvasContext.lineCap = "round"; canvasContext.stroke(); }
  }
}

function buildingPaint(feature) {
  const type = `${feature.buildingClass} ${feature.subtype}`;
  if (/school|education|university/.test(type)) return { fill: "#dae9ef", edge: "#9db9c6", shadow: "rgba(80,113,125,.18)" };
  if (/library|culture|entertainment|civic/.test(type)) return { fill: "#eee2d5", edge: "#c9ab97", shadow: "rgba(126,91,67,.16)" };
  if (/apartments|residential|dormitory/.test(type)) return { fill: "#e8e1d7", edge: "#c8b9aa", shadow: "rgba(104,91,76,.14)" };
  return { fill: "#e4e8e1", edge: "#b8c5bc", shadow: "rgba(75,93,82,.16)" };
}

function drawBuildings() {
  for (const feature of state.dataset.features || []) {
    if (feature.kind !== "building") continue;
    const paint = buildingPaint(feature);
    pathFor(feature.points, true);
    canvasContext.save();
    canvasContext.fillStyle = paint.fill;
    canvasContext.shadowColor = paint.shadow;
    canvasContext.shadowBlur = 4;
    canvasContext.shadowOffsetY = 2;
    canvasContext.fill();
    canvasContext.restore();
    pathFor(feature.points, true);
    canvasContext.strokeStyle = paint.edge;
    canvasContext.lineWidth = feature.name ? 1.45 : 1.05;
    canvasContext.lineJoin = "round";
    canvasContext.stroke();
    canvasContext.strokeStyle = "rgba(255,255,255,.62)";
    canvasContext.lineWidth = .48;
    canvasContext.stroke();
  }
}

function drawTextLabel(text, point, { size = 11, color = "#5f6a72", weight = 600, align = "left" } = {}) {
  if (!text) return;
  canvasContext.save();
  canvasContext.font = `${weight} ${size}px Inter, system-ui, "Microsoft YaHei", sans-serif`;
  canvasContext.textAlign = align;
  canvasContext.textBaseline = "middle";
  canvasContext.lineJoin = "round";
  canvasContext.strokeStyle = "rgba(255,255,255,.9)";
  canvasContext.lineWidth = Math.max(3, size * .34);
  canvasContext.strokeText(text, point.x, point.y);
  canvasContext.fillStyle = color;
  canvasContext.fillText(text, point.x, point.y);
  canvasContext.restore();
}

function drawRoadLabels() {
  const names = new Set();
  for (const feature of state.dataset.features || []) {
    if (feature.kind !== "road" || !feature.name || names.has(feature.name) || feature.points.length < 2) continue;
    const middle = feature.points[Math.floor(feature.points.length / 2)];
    const point = screenPoint(middle);
    if (point.x < 20 || point.y < 20 || point.x > canvasSize.width - 20 || point.y > canvasSize.height - 20) continue;
    drawTextLabel(feature.name, point, { size: state.view.zoom > 1.25 ? 10 : 9, color: "#a27f68", weight: 500, align: "center" });
    names.add(feature.name);
  }
}

function drawBuildingLabels() {
  if (state.view.zoom < 1.02) return;
  for (const feature of state.dataset.features || []) {
    if (feature.kind !== "building" || !feature.name) continue;
    const point = screenPoint(feature.labelPoint || feature.points[Math.floor(feature.points.length / 2)]);
    if (point.x < -80 || point.y < -30 || point.x > canvasSize.width + 80 || point.y > canvasSize.height + 30) continue;
    drawTextLabel(feature.name, point, { size: state.view.zoom > 1.65 ? 10 : 9, color: "#405257", weight: 700, align: "center" });
  }
}

function drawNamedFeatureLabels() {
  for (const feature of state.dataset.features || []) {
    if (!feature.name || !["water", "green", "sport", "parking", "poi-area"].includes(feature.kind)) continue;
    const point = screenPoint(feature.labelPoint || feature.points[Math.floor(feature.points.length / 2)]);
    if (point.x < -80 || point.y < -30 || point.x > canvasSize.width + 80 || point.y > canvasSize.height + 30) continue;
    drawTextLabel(feature.name, point, { size: state.view.zoom > 1.45 ? 9 : 8, color: "#5e766b", weight: 650, align: "center" });
  }
}

function drawMapChrome() {
  const margin = 18;
  const scaleStart = { x: margin, y: canvasSize.height - 24 };
  const scaleMeters = 100;
  const center = state.dataset.bounds;
  const latitude = (center.minLatitude + center.maxLatitude) / 2;
  const a = screenPoint({ latitude, longitude: center.minLongitude });
  const b = screenPoint({ latitude, longitude: center.minLongitude + scaleMeters / (111320 * Math.cos(latitude * rad)) });
  const length = Math.max(36, Math.min(110, Math.abs(b.x - a.x)));
  canvasContext.save();
  canvasContext.strokeStyle = "rgba(77,91,98,.82)";
  canvasContext.fillStyle = "rgba(255,255,255,.84)";
  canvasContext.lineWidth = 2;
  canvasContext.beginPath(); canvasContext.moveTo(scaleStart.x, scaleStart.y); canvasContext.lineTo(scaleStart.x + length, scaleStart.y); canvasContext.stroke();
  canvasContext.beginPath(); canvasContext.moveTo(scaleStart.x, scaleStart.y - 4); canvasContext.lineTo(scaleStart.x, scaleStart.y + 4); canvasContext.moveTo(scaleStart.x + length, scaleStart.y - 4); canvasContext.lineTo(scaleStart.x + length, scaleStart.y + 4); canvasContext.stroke();
  drawTextLabel("100 m", { x: scaleStart.x + length / 2, y: scaleStart.y - 11 }, { size: 9, color: "#69757c", weight: 600, align: "center" });
  const compassX = canvasSize.width - 34; const compassY = 33;
  canvasContext.beginPath(); canvasContext.arc(compassX, compassY, 17, 0, Math.PI * 2); canvasContext.fillStyle = "rgba(255,255,255,.86)"; canvasContext.fill();
  canvasContext.strokeStyle = "rgba(198,207,211,.94)"; canvasContext.lineWidth = 1; canvasContext.stroke();
  canvasContext.fillStyle = "#c95e59"; canvasContext.beginPath(); canvasContext.moveTo(compassX, compassY - 12); canvasContext.lineTo(compassX - 4, compassY + 4); canvasContext.lineTo(compassX, compassY + 1); canvasContext.lineTo(compassX + 4, compassY + 4); canvasContext.closePath(); canvasContext.fill();
  drawTextLabel("N", { x: compassX, y: compassY - 22 }, { size: 9, color: "#a95450", weight: 800, align: "center" });
  canvasContext.restore();
}

function drawRoute() {
  if (!state.route?.points?.length) return;
  pathFor(state.route.points); canvasContext.lineJoin = "round"; canvasContext.lineCap = "round";
  canvasContext.strokeStyle = "rgba(255,255,255,.98)"; canvasContext.lineWidth = 10; canvasContext.stroke();
  canvasContext.strokeStyle = "#3d8fe6"; canvasContext.lineWidth = 5; canvasContext.stroke();
  const points = state.route.points.filter((_, index) => index % 3 === 1);
  for (const point of points) {
    const center = screenPoint(point);
    canvasContext.beginPath(); canvasContext.arc(center.x, center.y, 2.2, 0, Math.PI * 2); canvasContext.fillStyle = "#ffffff"; canvasContext.fill();
  }
}

function drawMarker(place, variant = "place") {
  const point = screenPoint(place); const selected = state.selected?.id === place.id;
  const color = variant === "current" ? "#347fc8" : selected ? "#d55c57" : isPublished(place) ? "#33826f" : "#c18a48";
  canvasContext.save();
  canvasContext.shadowColor = "rgba(48,65,72,.2)"; canvasContext.shadowBlur = 5; canvasContext.shadowOffsetY = 2;
  canvasContext.beginPath(); canvasContext.moveTo(point.x, point.y + 10); canvasContext.bezierCurveTo(point.x - 12, point.y - 3, point.x - 9, point.y - 12, point.x, point.y - 12); canvasContext.bezierCurveTo(point.x + 9, point.y - 12, point.x + 12, point.y - 3, point.x, point.y + 10); canvasContext.fillStyle = "#ffffff"; canvasContext.fill();
  canvasContext.shadowColor = "transparent";
  canvasContext.beginPath(); canvasContext.moveTo(point.x, point.y + 8); canvasContext.bezierCurveTo(point.x - 9, point.y - 3, point.x - 7, point.y - 9, point.x, point.y - 9); canvasContext.bezierCurveTo(point.x + 7, point.y - 9, point.x + 9, point.y - 3, point.x, point.y + 8); canvasContext.fillStyle = color; canvasContext.fill();
  canvasContext.beginPath(); canvasContext.arc(point.x, point.y - 2, selected ? 4.1 : 3.1, 0, Math.PI * 2); canvasContext.fillStyle = "rgba(255,255,255,.96)"; canvasContext.fill();
  if (variant === "current") { canvasContext.beginPath(); canvasContext.arc(point.x, point.y - 2, 8.5, 0, Math.PI * 2); canvasContext.strokeStyle = "rgba(52,127,200,.26)"; canvasContext.lineWidth = 2; canvasContext.stroke(); }
  canvasContext.restore();
}

function drawLabel(place, force = false) {
  if (!force && state.view.zoom < 1.08 && place.source === "public-poi-reference" && !place.isDormitory) return;
  const point = screenPoint(place);
  if (!force && (point.x < -20 || point.y < -20 || point.x > canvasSize.width + 20 || point.y > canvasSize.height + 20)) return;
  drawTextLabel(place.name, { x: point.x + 12, y: point.y - 12 }, { size: selectedLabelSize(place), color: "#425258", weight: state.selected?.id === place.id ? 750 : 650 });
}

function selectedLabelSize(place) { return state.selected?.id === place.id ? 12 : state.view.zoom > 1.4 ? 11 : 10; }

function draw() {
  if (!state.dataset || !canvasSize.width) return;
  canvasContext.clearRect(0, 0, canvasSize.width, canvasSize.height);
  canvasContext.fillStyle = "#f2f1ed"; canvasContext.fillRect(0, 0, canvasSize.width, canvasSize.height);
  if (state.layers.landscape) {
    drawFeatures((feature) => feature.kind === "water", { fill: () => "#c4e3ee", stroke: () => "#a6d0dc", width: () => 1 });
    drawFeatures((feature) => ["green", "sport", "parking"].includes(feature.kind), { fill: (feature) => feature.kind === "parking" ? "#e1e0db" : feature.kind === "sport" ? "#d5e8c8" : "#d4e9ce", stroke: () => "#bbd8b5", width: () => 1 });
  }
  const boundary = state.dataset.campusBoundary || [];
  if (boundary.length) { pathFor(boundary, true); canvasContext.fillStyle = "rgba(232, 244, 226, .42)"; canvasContext.fill(); canvasContext.strokeStyle = "#b4d0a8"; canvasContext.lineWidth = 1.4; canvasContext.stroke(); }
  if (state.layers.road) {
    drawFeatures((feature) => feature.kind === "road", { stroke: (feature) => ["primary", "secondary", "tertiary"].includes(feature.subtype) ? "#f4d49b" : "#ffffff", width: (feature) => feature.subtype === "tertiary" ? 7 : feature.subtype === "residential" ? 5 : 4 });
    drawFeatures((feature) => feature.kind === "road", { stroke: (feature) => ["primary", "secondary", "tertiary"].includes(feature.subtype) ? "#d7ad75" : "#d7d6cf", width: (feature) => feature.subtype === "tertiary" ? 1.3 : .95 });
  }
  if (state.layers.path) drawFeatures((feature) => feature.kind === "path", { stroke: () => "#9db9a8", width: () => 1.7 });
  if (state.layers.building) {
    drawBuildings();
  }
  if (state.layers.label) { drawRoadLabels(); drawBuildingLabels(); drawNamedFeatureLabels(); }
  drawRoute();
  if (state.layers.label) {
    for (const place of state.places.filter(isPublished)) { drawMarker(place); drawLabel(place); }
    for (const place of state.places.filter((place) => !isPublished(place))) drawMarker(place);
    for (const poi of (state.dataset.features || []).filter((feature) => feature.kind === "poi" && feature.name).slice(0, 12)) drawLabel(poi, false);
  }
  if (state.location) { drawMarker({ ...state.location, id: "current-location" }, "current"); drawLabel({ ...state.location, name: "当前位置" }, true); }
  if (state.selected && state.layers.label) drawLabel(state.selected, true);
  drawMapChrome();
}

function distanceMeters(a, b) {
  const latitude = ((a.latitude + b.latitude) / 2) * rad;
  const x = (a.longitude - b.longitude) * 111320 * Math.cos(latitude); const y = (a.latitude - b.latitude) * 110540;
  return Math.hypot(x, y);
}

function buildGraph(features) {
  const nodes = new Map(); const edges = new Map();
  const connect = (from, to, weight) => { if (!edges.has(from)) edges.set(from, []); edges.get(from).push({ id: to, weight }); };
  for (const feature of features) {
    if (!(["road", "path"].includes(feature.kind)) || !feature.nodeIds?.length) continue;
    feature.nodeIds.forEach((id, index) => nodes.set(id, feature.points[index]));
    for (let index = 1; index < feature.nodeIds.length; index += 1) {
      const a = feature.nodeIds[index - 1]; const b = feature.nodeIds[index]; const multiplier = feature.kind === "path" ? .92 : feature.subtype?.includes("link") ? 2.5 : 1;
      const weight = distanceMeters(nodes.get(a), nodes.get(b)) * multiplier; connect(a, b, weight); connect(b, a, weight);
    }
  }
  return { nodes, edges };
}

function nearestGraphNode(point) {
  let result = null;
  for (const [id, candidate] of state.graph.nodes) { const distance = distanceMeters(point, candidate); if (!result || distance < result.distance) result = { id, point: candidate, distance }; }
  return result;
}

function shortestPath(startId, endId) {
  const distances = new Map([[startId, 0]]); const previous = new Map(); const pending = new Set([startId]);
  while (pending.size) {
    let current = null; for (const candidate of pending) if (!current || distances.get(candidate) < distances.get(current)) current = candidate;
    if (current === endId) break; pending.delete(current);
    for (const edge of state.graph.edges.get(current) || []) {
      const nextDistance = distances.get(current) + edge.weight;
      if (nextDistance < (distances.get(edge.id) ?? Infinity)) { distances.set(edge.id, nextDistance); previous.set(edge.id, current); pending.add(edge.id); }
    }
  }
  if (!distances.has(endId)) return null;
  const ids = []; for (let cursor = endId; cursor; cursor = previous.get(cursor)) { ids.unshift(cursor); if (cursor === startId) break; }
  return { ids, distance: distances.get(endId) };
}

function rebuildRoute() {
  if (!state.selected || !state.graph) { state.route = null; dom.routeSummary.textContent = "选择地点后可规划校内步行路线"; draw(); return; }
  const defaultOrigin = state.places.find((place) => place.id === "qnu-main-entrance") || state.places[0]; const origin = state.location || defaultOrigin;
  if (!origin) return;
  const start = nearestGraphNode(origin); const end = nearestGraphNode(state.selected);
  const path = start && end ? shortestPath(start.id, end.id) : null;
  if (!path) { state.route = { points: [origin, state.selected], distance: distanceMeters(origin, state.selected) }; }
  else state.route = { points: [origin, ...path.ids.map((id) => state.graph.nodes.get(id)), state.selected], distance: path.distance + start.distance + end.distance };
  const prefix = state.location ? "从当前位置" : "从东海校区大门";
  dom.routeSummary.textContent = `${prefix}到${state.selected.name} · 约 ${Math.max(1, Math.round(state.route.distance / 10) * 10)} 米`;
  draw();
}

function centerOn(point, zoom = Math.max(state.view.zoom, 1.7)) {
  if (!state.dataset) return;
  state.view.zoom = zoom; state.view.panX = 0; state.view.panY = 0;
  const current = screenPoint(point); state.view.panX += canvasSize.width / 2 - current.x; state.view.panY += canvasSize.height / 2 - current.y;
  updateZoom(); draw();
}

function selectPlace(place, { center = true } = {}) {
  state.selected = place; state.addMode = false; updateAddMode(); renderSelected();
  if (center) centerOn(place); rebuildRoute();
}

function renderSelected() {
  if (!state.selected) { dom.selectedSection.hidden = true; return; }
  const place = state.selected; const aliases = (place.aliases || []).map((alias) => `<span class="alias-chip">${escapeHtml(alias)}</span>`).join("");
  const pendingAliases = state.aliasSuggestions.filter((suggestion) => suggestion.placeId === place.id && suggestion.status === "pending");
  const admin = Boolean(state.adminToken);
  dom.selectedSection.hidden = false;
  dom.selectedPlace.innerHTML = `
    <article class="selected-card">
      <h3>${escapeHtml(place.name)}${isPublished(place) ? "" : '<span class="result-status">待确认</span>'}</h3>
      <div class="place-meta">${escapeHtml(categoryName(place.category, place))} · ${escapeHtml(formatCoordinate(place))}</div>
      ${place.note ? `<p class="place-meta">${escapeHtml(place.note)}</p>` : ""}
      ${aliases ? `<div class="alias-list">${aliases}</div>` : ""}
      <div class="selected-actions">
        <button class="secondary-button" id="route-place" data-icon="route">查看路线</button>
        <button class="text-button" id="suggest-alias" data-icon="edit">补充别称</button>
      </div>
      ${admin && !isPublished(place) ? `<div class="admin-actions"><button class="secondary-button" id="publish-place">发布地点</button><button class="text-button" id="delete-place">删除</button></div>` : ""}
      ${admin && pendingAliases.length ? `<div class="admin-actions">${pendingAliases.map((suggestion) => `<button class="secondary-button approve-alias" data-id="${suggestion.id}">采纳：${escapeHtml(suggestion.aliases.join("、"))}</button>`).join("")}</div>` : ""}
    </article>`;
  document.querySelector("#route-place")?.addEventListener("click", () => { centerOn(place); rebuildRoute(); });
  document.querySelector("#suggest-alias")?.addEventListener("click", () => openPlaceDialog({ mode: "alias", place }));
  document.querySelector("#publish-place")?.addEventListener("click", () => publishPlace(place));
  document.querySelector("#delete-place")?.addEventListener("click", () => deletePlace(place));
  document.querySelectorAll(".approve-alias").forEach((button) => button.addEventListener("click", () => approveAlias(button.dataset.id)));
}

function searchPlaces(query = dom.search.value) {
  const normalized = query.trim().toLocaleLowerCase();
  if (!normalized) { dom.searchSection.hidden = true; dom.searchResults.replaceChildren(); return; }
  const results = state.places.filter((place) => [place.name, place.note, ...(place.aliases || [])].join(" ").toLocaleLowerCase().includes(normalized)).slice(0, 12);
  dom.searchSection.hidden = false; dom.searchCount.textContent = results.length;
  dom.searchResults.innerHTML = results.length ? results.map((place) => `<button class="result-item" data-id="${place.id}" ${state.selected?.id === place.id ? 'aria-current="true"' : ""}><strong>${escapeHtml(place.name)}${isPublished(place) ? "" : '<span class="result-status">待确认</span>'}</strong><small>${escapeHtml((place.aliases || []).join(" · ") || categoryName(place.category, place))}</small></button>`).join("") : '<div class="empty-state">未找到地点。你可以新增标记或补充别称。</div>';
  dom.searchResults.querySelectorAll("[data-id]").forEach((button) => button.addEventListener("click", () => { const place = state.places.find((item) => item.id === button.dataset.id); if (place) selectPlace(place); }));
}

function updateAddMode() {
  dom.frame.classList.toggle("adding", state.addMode); dom.addModeIndicator.hidden = !state.addMode;
  dom.addButton.innerHTML = `${icons.plus}${state.addMode ? "取消放置" : "新增地点"}`;
  dom.addButton.classList.toggle("secondary-button", state.addMode); dom.addButton.classList.toggle("primary-button", !state.addMode);
}

function openPlaceDialog(context) {
  state.dialogContext = context;
  const isAlias = context.mode === "alias";
  const point = context.place || context.coordinate;
  dom.dialogTitle.textContent = isAlias ? `补充“${context.place.name}”的别称` : "新增校内地点";
  dom.dialogCoordinate.textContent = formatCoordinate(point);
  dom.dialogFootnote.textContent = isAlias ? "别称会进入待确认列表，审核后才会用于正式搜索。" : "提交后会进入待确认列表，审核后才会进入正式地点包。";
  dom.placeName.value = isAlias ? context.place.name : ""; dom.placeName.disabled = isAlias;
  dom.placeCategory.value = isAlias ? context.place.category : "building"; dom.placeCategory.disabled = isAlias;
  dom.placeAliases.value = ""; dom.placeNote.value = "";
  dom.submitPlace.innerHTML = `${icons.check}${isAlias ? "提交别称" : "提交地点"}`;
  dom.dialog.showModal(); dom.placeAliases.focus();
}

async function submitDialog(event) {
  event.preventDefault(); const context = state.dialogContext; if (!context) return;
  const aliasValues = dom.placeAliases.value.split(/[，,、\n]/).map((value) => value.trim()).filter(Boolean);
  try {
    dom.submitPlace.disabled = true;
    if (context.mode === "alias") {
      await request(`/places/${encodeURIComponent(context.place.id)}/aliases`, { method: "POST", body: JSON.stringify({ aliases: aliasValues, note: dom.placeNote.value }) });
      showToast("别称已提交，等待确认");
    } else {
      const payload = await request("/places", { method: "POST", body: JSON.stringify({ name: dom.placeName.value, aliases: aliasValues, category: dom.placeCategory.value, note: dom.placeNote.value, ...context.coordinate }) });
      showToast("地点已提交，等待确认"); state.selected = payload.place;
    }
    dom.dialog.close(); await loadPlaces({ quiet: true }); renderSelected(); searchPlaces(); draw();
  } catch (error) { showToast(error.message); }
  finally { dom.submitPlace.disabled = false; }
}

async function publishPlace(place) { try { await request(`/places/${encodeURIComponent(place.id)}/publish`, { method: "POST" }); await loadPlaces({ quiet: true }); state.selected = state.places.find((item) => item.id === place.id); renderSelected(); searchPlaces(); draw(); showToast("地点已发布"); } catch (error) { showToast(error.message); } }
async function deletePlace(place) { if (!confirm(`删除“${place.name}”？`)) return; try { await request(`/places/${encodeURIComponent(place.id)}`, { method: "DELETE" }); state.selected = null; await loadPlaces({ quiet: true }); renderSelected(); searchPlaces(); draw(); showToast("地点已删除"); } catch (error) { showToast(error.message); } }
async function approveAlias(id) { try { await request(`/suggestions/${encodeURIComponent(id)}/approve`, { method: "POST" }); await loadPlaces({ quiet: true }); state.selected = state.places.find((item) => item.id === state.selected?.id); renderSelected(); searchPlaces(); draw(); showToast("别称已采纳"); } catch (error) { showToast(error.message); } }

async function downloadPackage(scope) {
  try {
    const response = await fetch(`${apiUrl}/export?scope=${scope}`, { headers: authHeaders() }); const payload = await response.json(); if (!response.ok) throw new Error(payload.error || "导出失败");
    const blob = new Blob([JSON.stringify(payload, null, 2)], { type: "application/json" }); const link = document.createElement("a"); link.href = URL.createObjectURL(blob); link.download = `qnu-campus-${scope === "all" ? "backup" : "places"}-${new Date().toISOString().slice(0, 10)}.json`; link.click(); URL.revokeObjectURL(link.href); showToast("地点包已开始下载");
  } catch (error) { showToast(error.message); }
}

function locateUser() {
  if (!navigator.geolocation) { showToast("当前浏览器不支持定位"); return; }
  setStatus("正在获取当前位置");
  navigator.geolocation.getCurrentPosition((position) => {
    state.location = { latitude: position.coords.latitude, longitude: position.coords.longitude, name: "当前位置" }; centerOn(state.location, Math.max(state.view.zoom, 1.5)); rebuildRoute(); setStatus("已定位当前位置", "success");
  }, () => { setStatus("未获取到当前位置", "error"); showToast("请允许浏览器使用位置，或检查定位服务"); }, { enableHighAccuracy: true, timeout: 10000, maximumAge: 30000 });
}

function placeFromCanvasPoint(x, y) {
  let closest = null;
  for (const place of state.places) { const point = screenPoint(place); const distance = Math.hypot(point.x - x, point.y - y); if (distance < 24 && (!closest || distance < closest.distance)) closest = { place, distance }; }
  return closest?.place || null;
}

function pointInsidePolygon(point, polygon) {
  let inside = false;
  for (let index = 0, previous = polygon.length - 1; index < polygon.length; previous = index++) {
    const current = polygon[index];
    const earlier = polygon[previous];
    const crosses = (current.y > point.y) !== (earlier.y > point.y);
    if (crosses && point.x < (earlier.x - current.x) * (point.y - current.y) / (earlier.y - current.y) + current.x) inside = !inside;
  }
  return inside;
}

function buildingFromCanvasPoint(x, y) {
  if (!state.dataset) return null;
  const target = { x, y };
  for (const feature of state.dataset.features || []) {
    if (feature.kind !== "building" || !feature.placeId || feature.points.length < 3) continue;
    const polygon = feature.points.map(screenPoint);
    if (!pointInsidePolygon(target, polygon)) continue;
    const place = state.places.find((item) => item.id === feature.placeId);
    if (place) return place;
  }
  return null;
}

function canvasPointerPosition(event) { const rect = dom.canvas.getBoundingClientRect(); return { x: event.clientX - rect.left, y: event.clientY - rect.top }; }

function bindEvents() {
  new ResizeObserver(resizeCanvas).observe(dom.frame);
  document.querySelector("#search-form").addEventListener("submit", (event) => { event.preventDefault(); const first = dom.searchResults.querySelector("[data-id]"); first?.click(); });
  dom.search.addEventListener("input", () => searchPlaces());
  dom.addButton.addEventListener("click", () => { state.addMode = !state.addMode; updateAddMode(); if (state.addMode) showToast("请在地图上点击要标记的位置"); });
  document.querySelector("#clear-selection").addEventListener("click", () => { state.selected = null; state.route = null; renderSelected(); rebuildRoute(); searchPlaces(); draw(); });
  document.querySelector("#fit-button").addEventListener("click", resetView); document.querySelector("#reset-view-button").addEventListener("click", resetView);
  document.querySelector("#zoom-in").addEventListener("click", () => zoomAt(1.2)); document.querySelector("#zoom-out").addEventListener("click", () => zoomAt(1 / 1.2));
  document.querySelector("#locate-button").addEventListener("click", locateUser); document.querySelector("#refresh-button").addEventListener("click", async () => { await loadPlaces(); searchPlaces(); renderSelected(); draw(); });
  document.querySelectorAll("[data-layer]").forEach((input) => input.addEventListener("change", () => { state.layers[input.dataset.layer] = input.checked; draw(); }));
  document.querySelector("#save-token").addEventListener("click", () => { state.adminToken = dom.adminToken.value.trim(); if (state.adminToken) sessionStorage.setItem("qnu-campus-map-admin-token", state.adminToken); else sessionStorage.removeItem("qnu-campus-map-admin-token"); renderSelected(); showToast(state.adminToken ? "管理令牌仅保存在本次浏览会话中" : "已清除管理令牌"); });
  document.querySelector("#download-published").addEventListener("click", () => downloadPackage("published")); document.querySelector("#download-all").addEventListener("click", () => downloadPackage("all"));
  dom.form.addEventListener("submit", submitDialog); dom.dialog.querySelectorAll('[value="cancel"]').forEach((button) => button.addEventListener("click", () => dom.dialog.close()));
  dom.canvas.addEventListener("pointerdown", (event) => { const position = canvasPointerPosition(event); pointer = { id: event.pointerId, x: position.x, y: position.y, startX: position.x, startY: position.y, panX: state.view.panX, panY: state.view.panY }; dom.canvas.setPointerCapture(event.pointerId); dom.canvas.classList.add("dragging"); });
  dom.canvas.addEventListener("pointermove", (event) => { const position = canvasPointerPosition(event); if (state.dataset) dom.coordinate.textContent = formatCoordinate(coordinateAt(position.x, position.y)); if (!pointer || pointer.id !== event.pointerId) return; state.view.panX = pointer.panX + position.x - pointer.x; state.view.panY = pointer.panY + position.y - pointer.y; draw(); });
  dom.canvas.addEventListener("pointerup", (event) => { const position = canvasPointerPosition(event); const wasClick = pointer && Math.hypot(position.x - pointer.startX, position.y - pointer.startY) < 7; pointer = null; dom.canvas.classList.remove("dragging"); if (!wasClick || !state.dataset) return; if (state.addMode) { const coordinate = coordinateAt(position.x, position.y); state.addMode = false; updateAddMode(); openPlaceDialog({ mode: "new", coordinate }); return; } const place = placeFromCanvasPoint(position.x, position.y) || buildingFromCanvasPoint(position.x, position.y); if (place) selectPlace(place, { center: false }); });
  dom.canvas.addEventListener("pointerleave", () => { if (!pointer) dom.coordinate.textContent = "--"; });
  dom.canvas.addEventListener("wheel", (event) => { event.preventDefault(); const position = canvasPointerPosition(event); zoomAt(event.deltaY > 0 ? 1 / 1.14 : 1.14, position.x, position.y); }, { passive: false });
  window.addEventListener("keydown", (event) => { if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === "k") { event.preventDefault(); dom.search.focus(); } if (event.key === "Escape" && state.addMode) { state.addMode = false; updateAddMode(); } });
}

bindEvents();
initialise();
