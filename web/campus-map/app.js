const deployedBase = location.pathname.startsWith("/qztc/ditu") ? "/qztc/ditu" : "";
const dataUrl = `${deployedBase}/data/campus-map.json`;
const apiUrl = `${deployedBase}/api`;
const AMAP_REFERENCE_URL = "https://www.amap.com/search?query=泉州师范学院东海校区";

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
  external: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M14 4h6v6M20 4l-9 9"/><path d="M18 13v5a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h5"/></svg>',
  edit: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M4 20h4l10.5-10.5a2.8 2.8 0 0 0-4-4L4 16v4Z"/><path d="m13.5 6.5 4 4"/></svg>',
  trash: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><path d="M4 7h16M9 7V4h6v3M7 7l1 13h8l1-13"/></svg>',
  user: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="8" r="3.2"/><path d="M5 20c.8-3.4 3.2-5.1 7-5.1s6.2 1.7 7 5.1"/></svg>',
  logout: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M10 5H5v14h5"/><path d="m14 8 4 4-4 4M8 12h10"/></svg>'
};

const state = {
  dataset: null,
  places: [],
  aliasSuggestions: [],
  locationSuggestions: [],
  selected: null,
  route: null,
  routeActive: false,
  routeRequestId: 0,
  location: null,
  customOrigin: loadCustomOrigin(),
  addMode: false,
  originMode: false,
  adjustingPlace: null,
  suggestingLocation: null,
  labelBoxes: [],
  markerObstacles: [],
  dialogContext: null,
  deleteCandidate: null,
  navigationCandidate: null,
  selectedSuggestionBatches: new Set(),
  view: { zoom: 1, panX: 0, panY: 0 },
  layers: { building: true, road: true, path: true, landscape: true, publishedMarker: true, label: true, basemapLabel: false },
  authToken: sessionStorage.getItem("qnu-campus-map-auth-token") || "",
  user: null
};

const dom = {
  canvas: document.querySelector("#map-canvas"), frame: document.querySelector("#map-frame"), loading: document.querySelector("#map-loading"),
  status: document.querySelector("#map-status"), coordinate: document.querySelector("#coordinate-readout"), routeSummary: document.querySelector("#route-summary"),
  zoomReadout: document.querySelector("#zoom-readout"), search: document.querySelector("#search-input"), searchSection: document.querySelector("#search-results-section"),
  searchResults: document.querySelector("#search-results"), searchCount: document.querySelector("#search-count"), selectedSection: document.querySelector("#selected-section"),
  selectedPlace: document.querySelector("#selected-place"), addButton: document.querySelector("#add-button"), mapModeIndicator: document.querySelector("#map-mode-indicator"), amapReferenceButton: document.querySelector("#amap-reference-button"),
  dialog: document.querySelector("#place-dialog"), form: document.querySelector("#place-form"), dialogTitle: document.querySelector("#dialog-title"),
  dialogCoordinate: document.querySelector("#dialog-coordinate"), dialogFootnote: document.querySelector("#dialog-footnote"), placeName: document.querySelector("#place-name"),
  placeAliases: document.querySelector("#place-aliases"), submitPlace: document.querySelector("#submit-place"), toast: document.querySelector("#toast"),
  setOriginButton: document.querySelector("#set-origin-button"), authButton: document.querySelector("#auth-button"), suggestionsButton: document.querySelector("#suggestions-button"),
  authDialog: document.querySelector("#auth-dialog"), authForm: document.querySelector("#auth-form"), authTitle: document.querySelector("#auth-title"),
  authDescription: document.querySelector("#auth-description"), authUsername: document.querySelector("#auth-username"), authPassword: document.querySelector("#auth-password"),
  loginFields: document.querySelector("#login-fields"), accountPanel: document.querySelector("#account-panel"), authSubmit: document.querySelector("#auth-submit"), authSwitch: document.querySelector("#auth-switch"),
  deleteDialog: document.querySelector("#delete-dialog"), deleteForm: document.querySelector("#delete-form"), deletePlaceName: document.querySelector("#delete-place-name"), confirmDeletePlace: document.querySelector("#confirm-delete-place"),
  navigationDialog: document.querySelector("#navigation-dialog"), navigationPlaceName: document.querySelector("#navigation-place-name"),
  suggestionsDialog: document.querySelector("#suggestions-dialog"), suggestionList: document.querySelector("#suggestion-list"), suggestionsDescription: document.querySelector("#suggestions-description"),
  sidebarSuggestionList: document.querySelector("#sidebar-suggestion-list"), sidebarSuggestionCount: document.querySelector("#sidebar-suggestion-count")
};

const canvasContext = dom.canvas.getContext("2d");
const rad = Math.PI / 180;
let canvasSize = { width: 1, height: 1, ratio: 1 };
let pointer = null;
let toastTimer = 0;
let authMode = "login";

function escapeHtml(value) {
  return String(value || "").replace(/[&<>'"]/g, (character) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", "'": "&#39;", '"': "&quot;" })[character]);
}

function formatCoordinate(point) { return `${point.latitude.toFixed(6)}, ${point.longitude.toFixed(6)}`; }
function categoryName(category, place = null) {
  if (place?.isDormitory) return "宿舍楼";
  return ({ building: "教学建筑", service: "服务设施", entrance: "出入口", landmark: "公共空间", other: "其他地点" })[category] || "校内地点";
}
function isPublished(place) { return place.status === "published"; }
const rolePermissions = { user: ["suggest"], admin: ["suggest", "review", "manage"] };
function hasPermission(permission) {
  const permissions = Array.isArray(state.user?.permissions) ? state.user.permissions : rolePermissions[state.user?.role] || [];
  return permissions.includes(permission);
}
function canSuggest() { return hasPermission("suggest"); }
function canReview() { return hasPermission("review"); }
function canManage() { return hasPermission("manage"); }
function isAdmin() { return canManage(); }
function authHeaders() { return state.authToken ? { Authorization: `Bearer ${state.authToken}` } : {}; }
function loadCustomOrigin() {
  try {
    const saved = JSON.parse(localStorage.getItem("qnu-campus-map-custom-origin") || "null");
    return Number.isFinite(saved?.latitude) && Number.isFinite(saved?.longitude) ? { ...saved, id: "custom-origin", name: "自定义起点" } : null;
  } catch { return null; }
}
function saveCustomOrigin(origin) {
  state.customOrigin = origin ? { ...origin, id: "custom-origin", name: "自定义起点" } : null;
  if (state.customOrigin) localStorage.setItem("qnu-campus-map-custom-origin", JSON.stringify(state.customOrigin));
  else localStorage.removeItem("qnu-campus-map-custom-origin");
}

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

function hydrateIconsIn(root = document) {
  root.querySelectorAll("[data-icon]").forEach((element) => {
    const icon = icons[element.dataset.icon];
    if (!icon) return;
    if (element.tagName === "SPAN") element.innerHTML = icon;
    else element.insertAdjacentHTML("afterbegin", icon);
  });
}
function hydrateIcons() { hydrateIconsIn(document); }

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
    state.locationSuggestions = payload.locationSuggestions || [];
    renderSuggestions();
    if (!quiet) setStatus(`已加载 ${state.places.filter(isPublished).length} 个已发布地点`, "success");
  } catch (error) {
    if (!quiet) setStatus("地点服务暂不可用，地图仍可浏览", "error");
    showToast(error.message);
  }
}

async function initialise() {
  hydrateIcons();
  try {
    const [mapResponse] = await Promise.all([fetch(dataUrl), loadPlaces({ quiet: true }), restoreSession()]);
    if (!mapResponse.ok) throw new Error("无法读取校园矢量数据");
    state.dataset = await mapResponse.json();
    resizeCanvas();
    resetView();
    dom.loading.hidden = true;
    const buildingCount = state.dataset.features.filter((feature) => feature.kind === "building").length;
    const roadCount = state.dataset.features.filter((feature) => feature.kind === "road" || feature.kind === "path").length;
    setStatus(`本地矢量地图 · ${buildingCount} 栋建筑 · ${roadCount} 条道路与路径`, "success");
    updateAddMode();
  } catch (error) {
    dom.loading.innerHTML = `<span>地图加载失败：${escapeHtml(error.message)}</span>`;
    setStatus("地图加载失败", "error");
  }
}

async function restoreSession() {
  try {
    const payload = await request("/auth/me");
    state.user = payload.user || null;
  } catch {
    state.authToken = "";
    sessionStorage.removeItem("qnu-campus-map-auth-token");
    state.user = null;
  }
  renderAuthButton();
  renderSuggestions();
}

function renderAuthButton() {
  const label = state.user ? state.user.username : "登录";
  dom.authButton.innerHTML = `${icons.user}${escapeHtml(label)}`;
  dom.authButton.title = state.user?.id === "local-editor" ? "本机编辑，无需登录" : state.user ? "账户" : "登录协作地图";
  dom.authButton.classList.toggle("signed-in", Boolean(state.user));
  dom.suggestionsButton.title = canReview() ? "审核地点、别称和位置建议" : "查看待确认建议";
  dom.addButton.title = canManage() ? "在地图上新增正式地点" : canSuggest() ? "在地图上提交地点建议" : "登录后提交地点建议";
}

function openAmapReference() {
  const reference = new URL(AMAP_REFERENCE_URL);
  if (state.selected?.name) reference.searchParams.set("keyword", state.selected.name);
  const query = reference.toString();
  window.open(query, "_blank", "noopener,noreferrer");
  showToast("已打开高德参考页；外部标记不会写入本地地点");
}

function navigationCoordinate(point) {
  return `${point.longitude.toFixed(7)},${point.latitude.toFixed(7)},${point.name || ""}`;
}

function openNavigationDialog(place) {
  state.navigationCandidate = place;
  dom.navigationPlaceName.textContent = place.name;
  dom.navigationDialog.showModal();
}

function openAmapNavigation() {
  const place = state.navigationCandidate || state.selected;
  if (!place) return;
  const navigation = new URL("https://uri.amap.com/navigation");
  const origin = routeOrigin();
  if (origin) navigation.searchParams.set("from", navigationCoordinate(origin));
  navigation.searchParams.set("to", navigationCoordinate(place));
  navigation.searchParams.set("mode", "walk");
  navigation.searchParams.set("coordinate", "wgs84");
  navigation.searchParams.set("callnative", "1");
  window.open(navigation.toString(), "_blank", "noopener,noreferrer");
  dom.navigationDialog.close();
  showToast("已打开地图软件导航");
}

function openInAppRoute() {
  const place = state.navigationCandidate || state.selected;
  if (!place) return;
  state.selected = place;
  state.routeActive = true;
  dom.navigationDialog.close();
  centerOn(place);
  rebuildRoute();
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
  if (isCZoneBuilding(feature)) return { fill: "#e9f0ea", edge: "#b7c5bc", shadow: "rgba(110,130,120,.10)" };
  if (/school|education|university/.test(type)) return { fill: "#edf1f2", edge: "#bccbd0", shadow: "rgba(110,125,130,.10)" };
  if (/library|culture|entertainment|civic/.test(type)) return { fill: "#f3eee7", edge: "#d0c3b3", shadow: "rgba(130,110,90,.08)" };
  if (/apartments|residential|dormitory/.test(type)) return { fill: "#eeeae3", edge: "#cec5b8", shadow: "rgba(120,110,95,.08)" };
  return { fill: "#f0f1ee", edge: "#c4cdc7", shadow: "rgba(100,115,105,.08)" };
}

function isCZoneBuilding(feature) {
  if (feature.zone === "C") return true;
  const points = feature.points || [];
  if (!points.length) return false;
  const latitude = points.reduce((sum, point) => sum + point.latitude, 0) / points.length;
  const longitude = points.reduce((sum, point) => sum + point.longitude, 0) / points.length;
  return latitude >= 24.8738 && latitude <= 24.8761 && longitude >= 118.6655 && longitude <= 118.6685;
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
    canvasContext.lineWidth = isCZoneBuilding(feature) ? (state.view.zoom >= 1.35 ? 1.55 : 1.25) : feature.name ? 1.45 : 1.05;
    canvasContext.lineJoin = "round";
    canvasContext.stroke();
    canvasContext.strokeStyle = "rgba(255,255,255,.62)";
    canvasContext.lineWidth = isCZoneBuilding(feature) ? .62 : .48;
    canvasContext.stroke();
  }
}

function drawTextLabel(text, point, { size = 11, color = "#5f6a72", weight = 600, align = "left" } = {}) {
  if (!text) return;
  canvasContext.save();
  canvasContext.font = `${weight} ${size}px "Segoe UI", "Microsoft YaHei", system-ui, sans-serif`;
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

function labelRectangle(text, point, { size = 11, align = "left" } = {}) {
  canvasContext.save();
  canvasContext.font = `600 ${size}px "Segoe UI", "Microsoft YaHei", system-ui, sans-serif`;
  const width = canvasContext.measureText(text).width;
  canvasContext.restore();
  const left = align === "center" ? point.x - width / 2 : align === "right" ? point.x - width : point.x;
  return { left: left - 4, top: point.y - size / 2 - 4, right: left + width + 4, bottom: point.y + size / 2 + 4 };
}

function rectanglesOverlap(first, second) {
  return first.left < second.right && first.right > second.left && first.top < second.bottom && first.bottom > second.top;
}

function rectangleTouchesMarker(rectangle, marker) {
  const x = Math.max(rectangle.left, Math.min(marker.x, rectangle.right));
  const y = Math.max(rectangle.top, Math.min(marker.y, rectangle.bottom));
  return Math.hypot(marker.x - x, marker.y - y) < marker.radius + 3;
}

function drawManagedTextLabel(text, candidates, options = {}) {
  if (!text) return false;
  for (const candidate of candidates) {
    const point = { x: candidate.x, y: candidate.y };
    const align = candidate.align || options.align || "left";
    const rectangle = labelRectangle(text, point, { size: options.size, align });
    if (rectangle.right < 4 || rectangle.left > canvasSize.width - 4 || rectangle.bottom < 4 || rectangle.top > canvasSize.height - 4) continue;
    if (state.labelBoxes.some((box) => rectanglesOverlap(rectangle, box))) continue;
    if (state.markerObstacles.some((marker) => rectangleTouchesMarker(rectangle, marker))) continue;
    drawTextLabel(text, point, { ...options, align });
    state.labelBoxes.push(rectangle);
    return true;
  }
  return false;
}

function drawRoadLabels() {
  if (state.view.zoom < 1.24) return;
  const names = new Set();
  for (const feature of state.dataset.features || []) {
    if (feature.kind !== "road" || !feature.name || names.has(feature.name) || feature.points.length < 2) continue;
    const middle = feature.points[Math.floor(feature.points.length / 2)];
    const point = screenPoint(middle);
    if (point.x < 20 || point.y < 20 || point.x > canvasSize.width - 20 || point.y > canvasSize.height - 20) continue;
    drawManagedTextLabel(feature.name, [point], { size: state.view.zoom > 1.55 ? 10 : 9, color: "#9b775e", weight: 550, align: "center" });
    names.add(feature.name);
  }
}

function drawBuildingLabels() {
  if (state.view.zoom < 1.65) return;
  for (const feature of state.dataset.features || []) {
    if (feature.kind !== "building" || !feature.name) continue;
    const point = screenPoint(feature.labelPoint || feature.points[Math.floor(feature.points.length / 2)]);
    if (point.x < -80 || point.y < -30 || point.x > canvasSize.width + 80 || point.y > canvasSize.height + 30) continue;
    drawManagedTextLabel(feature.name, [
      point,
      { x: point.x, y: point.y - 14, align: "center" },
      { x: point.x, y: point.y + 14, align: "center" },
      { x: point.x - 18, y: point.y - 6, align: "right" },
      { x: point.x + 18, y: point.y - 6, align: "left" }
    ], { size: state.view.zoom > 1.65 ? 10 : 9, color: "#405257", weight: 700, align: "center" });
  }
}

function drawNamedFeatureLabels() {
  for (const feature of state.dataset.features || []) {
    if (!feature.name || !["water", "green", "sport", "parking", "poi-area"].includes(feature.kind)) continue;
    const point = screenPoint(feature.labelPoint || feature.points[Math.floor(feature.points.length / 2)]);
    if (point.x < -80 || point.y < -30 || point.x > canvasSize.width + 80 || point.y > canvasSize.height + 30) continue;
    drawManagedTextLabel(feature.name, [point], { size: state.view.zoom > 1.45 ? 9 : 8, color: "#5e766b", weight: 650, align: "center" });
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
  const color = variant === "current" ? "#1677ff" : variant === "relocation-source" ? "#8b95a0" : variant === "relocation-target" ? "#e15b5b" : selected ? "#e15b5b" : isPublished(place) ? "#1677ff" : "#f59e0b";
  canvasContext.save();
  canvasContext.shadowColor = "rgba(48,65,72,.2)"; canvasContext.shadowBlur = 5; canvasContext.shadowOffsetY = 2;
  canvasContext.beginPath(); canvasContext.moveTo(point.x, point.y + 10); canvasContext.bezierCurveTo(point.x - 12, point.y - 3, point.x - 9, point.y - 12, point.x, point.y - 12); canvasContext.bezierCurveTo(point.x + 9, point.y - 12, point.x + 12, point.y - 3, point.x, point.y + 10); canvasContext.fillStyle = "#ffffff"; canvasContext.fill();
  canvasContext.shadowColor = "transparent";
  canvasContext.beginPath(); canvasContext.moveTo(point.x, point.y + 8); canvasContext.bezierCurveTo(point.x - 9, point.y - 3, point.x - 7, point.y - 9, point.x, point.y - 9); canvasContext.bezierCurveTo(point.x + 7, point.y - 9, point.x + 9, point.y - 3, point.x, point.y + 8); canvasContext.fillStyle = color; canvasContext.fill();
  canvasContext.beginPath(); canvasContext.arc(point.x, point.y - 2, selected ? 4.1 : 3.1, 0, Math.PI * 2); canvasContext.fillStyle = "rgba(255,255,255,.96)"; canvasContext.fill();
  if (variant === "current") { canvasContext.beginPath(); canvasContext.arc(point.x, point.y - 2, 8.5, 0, Math.PI * 2); canvasContext.strokeStyle = "rgba(22,119,255,.26)"; canvasContext.lineWidth = 2; canvasContext.stroke(); }
  if (variant === "relocation-target") { canvasContext.beginPath(); canvasContext.arc(point.x, point.y - 2, 8.5, 0, Math.PI * 2); canvasContext.strokeStyle = "rgba(225,91,91,.34)"; canvasContext.setLineDash([3, 3]); canvasContext.lineWidth = 2; canvasContext.stroke(); canvasContext.setLineDash([]); }
  canvasContext.restore();
}

function drawLocationSuggestions() {
  for (const suggestion of state.locationSuggestions) {
    if (suggestion.status !== "pending" || !isSuggestionBatchVisible(suggestion)) continue;
    const from = suggestion.from; const to = suggestion.to;
    if (!from || !to) continue;
    const start = screenPoint(from); const end = screenPoint(to);
    canvasContext.save();
    canvasContext.strokeStyle = "rgba(225,91,91,.48)";
    canvasContext.lineWidth = 1.5;
    canvasContext.setLineDash([5, 4]);
    canvasContext.beginPath(); canvasContext.moveTo(start.x, start.y); canvasContext.lineTo(end.x, end.y); canvasContext.stroke();
    canvasContext.restore();
    const place = state.places.find((item) => item.id === suggestion.placeId);
    drawMarker({ ...from, id: `${suggestion.id}-from` }, "relocation-source");
    drawMarker({ ...to, id: `${suggestion.id}-to`, name: place?.name || "建议位置" }, "relocation-target");
    if (state.layers.label) drawManagedTextLabel(`${place?.name || "地点"}·建议位置`, [
      { x: end.x + 13, y: end.y - 14, align: "left" },
      { x: end.x + 13, y: end.y + 16, align: "left" },
      { x: end.x - 13, y: end.y - 14, align: "right" }
    ], { size: 9, color: "#c24c4c", weight: 600 });
  }
}

function drawLocationHistory() {
  if (!isAdmin() || !state.selected) return;
  const history = Array.isArray(state.selected.locationHistory) ? state.selected.locationHistory : [];
  const latest = history.at(-1);
  if (!latest?.from || !latest?.to) return;
  const start = screenPoint(latest.from); const end = screenPoint(latest.to);
  canvasContext.save();
  canvasContext.strokeStyle = "rgba(91,108,104,.52)";
  canvasContext.lineWidth = 1.5;
  canvasContext.setLineDash([4, 4]);
  canvasContext.beginPath(); canvasContext.moveTo(start.x, start.y); canvasContext.lineTo(end.x, end.y); canvasContext.stroke();
  canvasContext.restore();
  drawMarker({ ...latest.from, id: `${state.selected.id}-history-from` }, "relocation-source");
  if (state.layers.label) drawManagedTextLabel(`${state.selected.name}·原位置`, [
    { x: start.x + 13, y: start.y - 14, align: "left" },
    { x: start.x - 13, y: start.y - 14, align: "right" },
    { x: start.x, y: start.y + 25, align: "center" }
  ], { size: 9, color: "#647873", weight: 650 });
}

function clusterPlaces(places, distance) {
  if (!distance) return places.map((place) => ({ places: [place], point: screenPoint(place) }));
  const clusters = [];
  for (const place of places) {
    const point = screenPoint(place);
    let target = null;
    for (const cluster of clusters) {
      if (Math.hypot(cluster.point.x - point.x, cluster.point.y - point.y) < distance) { target = cluster; break; }
    }
    if (!target) clusters.push({ places: [place], point });
    else {
      target.places.push(place);
      target.point = { x: target.places.reduce((sum, item) => sum + screenPoint(item).x, 0) / target.places.length, y: target.places.reduce((sum, item) => sum + screenPoint(item).y, 0) / target.places.length };
    }
  }
  return clusters;
}

function visiblePlaceClusters(places) {
  const zoom = state.view.zoom;
  const distance = zoom >= 1.75 ? 0 : zoom >= 1.35 ? 18 : 30;
  const clusters = clusterPlaces(places, distance);
  if (zoom >= 1.35) return clusters;
  return clusters.filter((cluster) => cluster.places.length > 1 || !cluster.places[0].isDormitory);
}

function clusterName(cluster) {
  if (cluster.places.length === 1) return cluster.places[0].name;
  const places = cluster.places;
  if (places.every((place) => place.isDormitory)) return "宿舍区";
  if (places.every((place) => place.status === "pending")) return "待采纳建议";
  if (places.every((place) => place.category === "other")) return "校内地点";
  return `${categoryName(places[0])} ${places.length}处`;
}

function drawPlaceCluster(cluster, variant) {
  if (cluster.places.length === 1) {
    const place = cluster.places[0];
    drawMarker(place, variant);
    if (state.layers.label) drawLabel(place);
    return;
  }
  const { x, y } = cluster.point;
  const color = variant === "suggestion" ? "#f59e0b" : "#1677ff";
  const radius = Math.min(14, 8 + Math.log2(cluster.places.length) * 2);
  canvasContext.save();
  canvasContext.beginPath(); canvasContext.arc(x, y, radius + 2, 0, Math.PI * 2); canvasContext.fillStyle = "rgba(255,255,255,.96)"; canvasContext.fill();
  canvasContext.beginPath(); canvasContext.arc(x, y, radius, 0, Math.PI * 2); canvasContext.fillStyle = color; canvasContext.fill();
  canvasContext.fillStyle = "#fff"; canvasContext.font = "750 10px \"Segoe UI\", \"Microsoft YaHei\", system-ui, sans-serif"; canvasContext.textAlign = "center"; canvasContext.textBaseline = "middle"; canvasContext.fillText(String(cluster.places.length), x, y);
  canvasContext.restore();
  if (state.layers.label && (state.view.zoom >= 1.55 || cluster.places.length >= 3)) drawManagedTextLabel(clusterName(cluster), [
    { x: x + radius + 6, y: y - radius - 2, align: "left" },
    { x: x + radius + 6, y: y + radius + 10, align: "left" },
    { x: x - radius - 6, y: y - radius - 2, align: "right" }
  ], { size: 9, color: "#4d625d", weight: 700 });
}

function drawLabel(place, force = false) {
  if (!force && state.view.zoom < 1.55 && (place.isDormitory || place.status !== "published" || place.source !== "app-catalog")) return;
  const point = screenPoint(place);
  if (!force && (point.x < -20 || point.y < -20 || point.x > canvasSize.width + 20 || point.y > canvasSize.height + 20)) return;
  const size = selectedLabelSize(place);
  drawManagedTextLabel(place.name, [
    { x: point.x + 13, y: point.y - 14, align: "left" },
    { x: point.x + 13, y: point.y + 16, align: "left" },
    { x: point.x - 13, y: point.y - 14, align: "right" },
    { x: point.x - 13, y: point.y + 16, align: "right" },
    { x: point.x, y: point.y - 25, align: "center" },
    { x: point.x, y: point.y + 27, align: "center" }
  ], { size, color: "#425258", weight: state.selected?.id === place.id ? 750 : 650 });
}

function selectedLabelSize(place) { return state.selected?.id === place.id ? 12 : state.view.zoom > 1.4 ? 11 : 10; }

function draw() {
  if (!state.dataset || !canvasSize.width) return;
  canvasContext.clearRect(0, 0, canvasSize.width, canvasSize.height);
  state.labelBoxes = [];
  state.markerObstacles = [];
  for (const cluster of visiblePlaceClusters(state.places.filter((place) => isPublished(place) || (place.status === "pending" && isSuggestionBatchVisible(place))))) {
    state.markerObstacles.push({ x: cluster.point.x, y: cluster.point.y, radius: cluster.places.length === 1 ? 10 : Math.min(16, 10 + Math.log2(cluster.places.length) * 2) });
  }
  canvasContext.fillStyle = "#f5f5f2"; canvasContext.fillRect(0, 0, canvasSize.width, canvasSize.height);
  if (state.layers.landscape) {
    drawFeatures((feature) => feature.kind === "water", { fill: () => "#b9e5f4", stroke: () => "#9bd2e5", width: () => 1 });
    drawFeatures((feature) => ["green", "sport", "parking"].includes(feature.kind), { fill: (feature) => feature.kind === "parking" ? "#efefeb" : feature.kind === "sport" ? "#d8edc9" : "#dcefcf", stroke: () => "#b8d7ac", width: () => 1 });
  }
  const boundary = state.dataset.campusBoundary || [];
  if (boundary.length) { pathFor(boundary, true); canvasContext.fillStyle = "rgba(226, 242, 217, .55)"; canvasContext.fill(); canvasContext.strokeStyle = "#a5c99a"; canvasContext.lineWidth = 1.4; canvasContext.stroke(); }
  if (state.layers.road) {
    drawFeatures((feature) => feature.kind === "road", { stroke: (feature) => ["primary", "secondary", "tertiary"].includes(feature.subtype) ? "#f8cf83" : "#fbfaf6", width: (feature) => feature.subtype === "tertiary" ? 7 : feature.subtype === "residential" ? 4.2 : 3.6 });
    drawFeatures((feature) => feature.kind === "road", { stroke: (feature) => ["primary", "secondary", "tertiary"].includes(feature.subtype) ? "#e5b45d" : "#b9c5c1", width: (feature) => feature.subtype === "tertiary" ? 1.3 : 1.15 });
  }
  if (state.layers.path) drawFeatures((feature) => feature.kind === "path", { stroke: () => "#9ab8ab", width: () => 1.9 });
  if (state.layers.building) {
    drawBuildings();
  }
  if (state.layers.basemapLabel) { drawRoadLabels(); drawNamedFeatureLabels(); }
  drawRoute();
  if (state.layers.publishedMarker) {
    for (const cluster of visiblePlaceClusters(state.places.filter(isPublished))) drawPlaceCluster(cluster, "place");
  }
  for (const cluster of visiblePlaceClusters(state.places.filter((place) => !isPublished(place) && place.status === "pending" && isSuggestionBatchVisible(place)))) drawPlaceCluster(cluster, "suggestion");
  drawLocationSuggestions();
  drawLocationHistory();
  if (state.layers.basemapLabel) {
    drawBuildingLabels();
    for (const poi of (state.dataset.features || []).filter((feature) => feature.kind === "poi" && feature.name).slice(0, 12)) drawLabel(poi, false);
  }
  if (state.location) { drawMarker({ ...state.location, id: "current-location" }, "current"); drawLabel({ ...state.location, name: "当前位置" }, true); }
  if (state.customOrigin) { drawMarker(state.customOrigin, "current"); drawLabel(state.customOrigin, true); }
  if (state.selected && state.layers.label) drawLabel(state.selected, true);
  drawMapChrome();
}

function distanceMeters(a, b) {
  const latitude = ((a.latitude + b.latitude) / 2) * rad;
  const x = (a.longitude - b.longitude) * 111320 * Math.cos(latitude); const y = (a.latitude - b.latitude) * 110540;
  return Math.hypot(x, y);
}

function routeOrigin() {
  const fallback = state.places.find((place) => place.id === "qnu-main-entrance" && isPublished(place)) || state.places.find(isPublished);
  return state.location || state.customOrigin || fallback;
}

function routePrefix() {
  return state.location ? "从当前位置" : state.customOrigin ? "从自定义起点" : "从东海校区大门";
}

function routeSummary(route, pending = false) {
  if (!state.selected || !route) return state.selected ? "选择导航方式查看路线" : "选择地点后可查看导航";
  const distance = Math.max(1, Math.round((route.distanceMeters ?? 0) / 10) * 10);
  const duration = route.durationSeconds ? ` · ${Math.max(1, Math.round(route.durationSeconds / 60))} 分钟` : "";
  return `${routePrefix()}到${state.selected.name} · 约 ${distance} 米${duration} · ${pending ? "正在获取高德路线" : "高德步行路线"}`;
}

async function rebuildRoute() {
  const requestId = ++state.routeRequestId;
  if (!state.routeActive || !state.selected) {
    state.route = null;
    dom.routeSummary.textContent = state.selected ? "选择导航方式查看路线" : "选择地点后可查看导航";
    draw();
    return;
  }
  const origin = routeOrigin();
  if (!origin) {
    state.route = null;
    dom.routeSummary.textContent = "暂无可用起点，请先定位或设置起点";
    draw();
    return;
  }
  state.route = null;
  dom.routeSummary.textContent = "正在获取高德路线";
  draw();
  try {
    const controller = new AbortController();
    const timeout = setTimeout(() => controller.abort(), 9000);
    let payload;
    try {
      payload = await request("/route", {
        method: "POST",
        body: JSON.stringify({ origin, destination: state.selected }),
        signal: controller.signal,
      });
    } finally {
      clearTimeout(timeout);
    }
    if (requestId !== state.routeRequestId || !state.routeActive || !state.selected) return;
    const points = Array.isArray(payload.points) ? payload.points.filter((point) => Number.isFinite(point?.latitude) && Number.isFinite(point?.longitude)) : [];
    if (points.length < 2) throw new Error("服务器返回的路线为空");
    state.route = {
      provider: "amap",
      points,
      distanceMeters: Number(payload.distanceMeters) || distanceMeters(origin, state.selected),
      durationSeconds: Number(payload.durationSeconds) || 0,
      steps: Array.isArray(payload.steps) ? payload.steps : [],
    };
    dom.routeSummary.textContent = routeSummary(state.route);
  } catch (error) {
    if (requestId !== state.routeRequestId || !state.routeActive) return;
    state.route = null;
    dom.routeSummary.textContent = "高德路线暂时无法获取，请改用地图软件导航";
    showToast(error.name === "AbortError" ? "高德路线请求超时" : error.message || "高德路线暂时无法获取");
  }
  draw();
}

function centerOn(point, zoom = Math.max(state.view.zoom, 1.7)) {
  if (!state.dataset) return;
  state.view.zoom = zoom; state.view.panX = 0; state.view.panY = 0;
  const current = screenPoint(point); state.view.panX += canvasSize.width / 2 - current.x; state.view.panY += canvasSize.height / 2 - current.y;
  updateZoom(); draw();
}

function selectPlace(place, { center = true } = {}) {
  state.selected = place; state.routeActive = false; state.addMode = false; state.originMode = false; state.adjustingPlace = null; state.suggestingLocation = null; updateAddMode(); renderSelected();
  if (center) centerOn(place); rebuildRoute();
}

function renderSelected() {
  if (!state.selected) { dom.selectedSection.hidden = true; return; }
  const place = state.selected; const aliases = (place.aliases || []).map((alias) => `<span class="alias-chip">${escapeHtml(alias)}</span>`).join("");
  const canSuggestLocation = isPublished(place);
  const hasLocationSuggestion = state.locationSuggestions.some((item) => item.placeId === place.id);
  const locationHistory = canManage() && Array.isArray(place.locationHistory) ? place.locationHistory.slice(-5).reverse().map((item) => `<div><span>${escapeHtml(formatCoordinate(item.from))}</span><b>-></b><span>${escapeHtml(formatCoordinate(item.to))}</span></div>`).join("") : "";
  dom.selectedSection.hidden = false;
  dom.selectedPlace.innerHTML = `
    <article class="selected-card">
      <h3>${escapeHtml(place.name)}${isPublished(place) ? "" : '<span class="result-status">待确认</span>'}</h3>
      <div class="place-meta">${escapeHtml(categoryName(place.category, place))} · ${escapeHtml(formatCoordinate(place))}</div>
      ${hasLocationSuggestion ? '<div class="location-suggestion-note">已有位置建议，等待管理员审核</div>' : ""}
      ${locationHistory ? `<div class="location-history"><strong>位置变更记录</strong>${locationHistory}</div>` : ""}
      ${place.note ? `<p class="place-meta">${escapeHtml(place.note)}</p>` : ""}
      ${aliases ? `<div class="alias-list">${aliases}</div>` : ""}
      <div class="selected-actions">
        <button class="secondary-button small-action" id="route-place" data-icon="route">导航到这里</button>
        ${canManage() ? `<button class="secondary-button small-action" id="edit-place" data-icon="edit">编辑地点</button><button class="secondary-button small-action" id="adjust-place" data-icon="pin">${state.adjustingPlace?.id === place.id ? "取消调整" : "调整位置"}</button><button class="danger-button small-action" id="delete-place" data-icon="trash">删除地点</button>` : ""}
        ${canSuggestLocation && !canManage() ? `<button class="secondary-button small-action" id="suggest-location" data-icon="pin">${state.suggestingLocation?.id === place.id ? "取消改位" : "建议改位置"}</button>` : ""}
        <button class="secondary-button small-action" id="suggest-alias" data-icon="edit">${canManage() ? "补充别称" : "补充别称"}</button>
      </div>
    </article>`;
  hydrateIconsIn(dom.selectedPlace);
  document.querySelector("#route-place")?.addEventListener("click", () => openNavigationDialog(place));
  document.querySelector("#edit-place")?.addEventListener("click", () => openEditPlaceDialog(place));
  document.querySelector("#adjust-place")?.addEventListener("click", () => toggleAdjustPlace(place));
  document.querySelector("#delete-place")?.addEventListener("click", () => deletePlace(place));
  document.querySelector("#suggest-location")?.addEventListener("click", () => toggleSuggestLocation(place));
  document.querySelector("#suggest-alias")?.addEventListener("click", () => openPlaceDialog({ mode: "alias", place }));
}

function searchPlaces(query = dom.search.value) {
  const normalized = query.trim().toLocaleLowerCase();
  if (!normalized) { dom.searchSection.hidden = true; dom.searchResults.replaceChildren(); return; }
  const results = state.places.filter((place) => [place.name, place.note, ...(place.aliases || [])].join(" ").toLocaleLowerCase().includes(normalized)).slice(0, 12);
  dom.searchSection.hidden = false; dom.searchCount.textContent = results.length;
  dom.searchResults.innerHTML = results.length ? results.map((place) => `<button class="result-item" data-id="${place.id}" ${state.selected?.id === place.id ? 'aria-current="true"' : ""}><strong>${escapeHtml(place.name)}${isPublished(place) ? "" : '<span class="result-status">待确认</span>'}</strong><small>${escapeHtml((place.aliases || []).join(" · ") || categoryName(place.category, place))}</small></button>`).join("") : '<div class="empty-state">未找到地点。你可以新增标记或补充别称。</div>';
  dom.searchResults.querySelectorAll("[data-id]").forEach((button) => button.addEventListener("click", () => { const place = state.places.find((item) => item.id === button.dataset.id); if (place) selectPlace(place); }));
}

function toggleAdjustPlace(place) {
  if (!canManage()) { showToast("需要地点管理权限才能调整已有地点"); return; }
  state.adjustingPlace = state.adjustingPlace?.id === place.id ? null : { ...place };
  state.addMode = false;
  state.originMode = false;
  state.suggestingLocation = null;
  updateAddMode();
  renderSelected();
  if (state.adjustingPlace) { centerOn(place); showToast("请在地图上点击新的位置"); }
  else showToast("已取消调整位置");
}

async function saveAdjustedPlace(position) {
  const target = state.adjustingPlace;
  if (!target) return;
  try {
    const payload = await request(`/places/${encodeURIComponent(target.id)}`, { method: "PATCH", body: JSON.stringify(position) });
    const updated = payload.place;
    state.places = state.places.map((place) => place.id === updated.id ? updated : place);
    state.selected = updated;
    state.adjustingPlace = null;
    state.routeActive = false;
    updateAddMode();
    renderSelected();
    searchPlaces();
    rebuildRoute();
    showToast("地点位置已保存");
  } catch (error) { showToast(error.message); }
}

function toggleSuggestLocation(place) {
  if (!canSuggest()) { if (!state.user) openAuthDialog(); showToast(state.user ? "当前账号没有提交建议权限" : "请先登录后提交位置建议"); return; }
  state.suggestingLocation = state.suggestingLocation?.id === place.id ? null : { ...place };
  state.addMode = false;
  state.originMode = false;
  state.adjustingPlace = null;
  updateAddMode();
  renderSelected();
  if (state.suggestingLocation) { centerOn(place); showToast("请在地图上点击你认为更准确的位置"); }
  else showToast("已取消位置建议");
}

async function saveSuggestedLocation(position) {
  const target = state.suggestingLocation;
  if (!target) return;
  try {
    await request(`/places/${encodeURIComponent(target.id)}/location-suggestions`, { method: "POST", body: JSON.stringify(position) });
    state.suggestingLocation = null;
    await loadPlaces({ quiet: true });
    updateAddMode();
    renderSelected();
    draw();
    showToast("位置建议已提交，等待管理员审核");
  } catch (error) { showToast(error.message); }
}

function openEditPlaceDialog(place) {
  if (!canManage()) { showToast("需要地点管理权限才能编辑地点"); return; }
  state.dialogContext = { mode: "edit", place };
  dom.dialogTitle.textContent = "编辑地点";
  dom.dialogCoordinate.textContent = formatCoordinate(place);
  dom.dialogFootnote.textContent = "保存后会更新正式地点；位置请使用“调整位置”单独修改。";
  dom.placeName.disabled = false;
  dom.placeName.value = place.name || "";
  dom.placeAliases.value = (place.aliases || []).join("、");
  dom.submitPlace.innerHTML = `${icons.check}保存修改`;
  dom.dialog.showModal();
  dom.placeName.focus();
}

async function deletePlace(place) {
  if (!canManage()) { showToast("需要地点管理权限才能删除地点"); return; }
  state.deleteCandidate = place;
  dom.deletePlaceName.textContent = place.name;
  dom.deleteDialog.showModal();
}

async function confirmDeletePlace(event) {
  event.preventDefault();
  if (event.submitter !== dom.confirmDeletePlace) {
    state.deleteCandidate = null;
    dom.deleteDialog.close();
    return;
  }
  const place = state.deleteCandidate;
  if (!place) return;
  try {
    dom.confirmDeletePlace.disabled = true;
    await request(`/places/${encodeURIComponent(place.id)}`, { method: "DELETE" });
    state.deleteCandidate = null;
    dom.deleteDialog.close();
    state.selected = null;
    state.route = null;
    state.routeActive = false;
    await loadPlaces({ quiet: true });
    renderSelected();
    searchPlaces();
    draw();
    showToast("地点已删除");
  } catch (error) { showToast(error.message); }
  finally { dom.confirmDeletePlace.disabled = false; }
}

function updateAddMode() {
  const placementMode = state.addMode || state.originMode || state.adjustingPlace || state.suggestingLocation;
  const placementHint = state.adjustingPlace
    ? `点击地图调整“${escapeHtml(state.adjustingPlace.name)}”的位置`
    : state.suggestingLocation
      ? `点击地图建议“${escapeHtml(state.suggestingLocation.name)}”的新位置`
      : state.originMode
        ? "点击地图设置个人起点"
        : canManage()
          ? "点击地图新增地点"
          : "点击地图建议地点";
  dom.frame.classList.toggle("adding", Boolean(placementMode));
  dom.mapModeIndicator.hidden = !placementMode;
  dom.mapModeIndicator.innerHTML = `${icons.pin}${placementHint}`;
  dom.addButton.innerHTML = `${icons.plus}${state.addMode ? "取消放置" : canManage() ? "新增地点" : "建议地点"}`;
  dom.addButton.classList.toggle("secondary-button", state.addMode); dom.addButton.classList.toggle("primary-button", !state.addMode);
  dom.setOriginButton.innerHTML = `${icons.pin}${state.originMode ? "取消设定" : state.customOrigin ? "取消起点" : "设起点"}`;
  dom.setOriginButton.classList.toggle("active-action", state.originMode);
}

function openPlaceDialog(context) {
  if (!canSuggest()) { if (!state.user) openAuthDialog(); showToast(state.user ? "当前账号没有提交建议权限" : "请先登录后提交建议"); return; }
  state.dialogContext = context;
  const isAlias = context.mode === "alias";
  const managing = canManage();
  const point = context.place || context.coordinate;
  dom.dialogTitle.textContent = isAlias
    ? (managing ? `补充“${context.place.name}”的别称` : `建议“${context.place.name}”的别称`)
    : managing ? "新增地点" : "建议地点";
  dom.dialogCoordinate.textContent = formatCoordinate(point);
  dom.dialogFootnote.textContent = isAlias
    ? (managing ? "别称会立刻用于正式搜索。" : "别称会进入待采纳列表，管理员采纳后才会用于正式搜索。")
    : managing ? "保存后会立刻成为正式地点。改完后可以说一声，再导入 App。" : "提交后会显示为待采纳标记，管理员采纳后才会成为正式地点。";
  dom.placeName.value = isAlias ? context.place.name : "";
  dom.placeName.disabled = isAlias;
  dom.placeAliases.value = "";
  dom.submitPlace.innerHTML = `${icons.check}${isAlias ? (managing ? "保存别称" : "提交别称") : (managing ? "保存地点" : "提交地点")}`;
  dom.dialog.showModal();
  if (isAlias) dom.placeAliases.focus(); else dom.placeName.focus();
}

async function submitDialog(event) {
  event.preventDefault(); const context = state.dialogContext; if (!context) return;
  const aliasValues = dom.placeAliases.value.split(/[，,、\n]/).map((value) => value.trim()).filter(Boolean);
  try {
    dom.submitPlace.disabled = true;
    if (context.mode === "edit") {
      const payload = await request(`/places/${encodeURIComponent(context.place.id)}`, { method: "PATCH", body: JSON.stringify({ name: dom.placeName.value, aliases: aliasValues }) });
      state.selected = payload.place;
      showToast("地点信息已保存");
    } else if (context.mode === "alias") {
      await request(`/places/${encodeURIComponent(context.place.id)}/aliases`, { method: "POST", body: JSON.stringify({ aliases: aliasValues }) });
      showToast(canManage() ? "别称已保存" : "别称已提交，等待确认");
    } else {
      const payload = await request("/places", { method: "POST", body: JSON.stringify({ name: dom.placeName.value, aliases: aliasValues, ...context.coordinate }) });
      showToast(canManage() ? "地点已保存" : "地点已提交，等待确认"); state.selected = payload.place;
    }
    dom.dialog.close(); await loadPlaces({ quiet: true }); renderSelected(); searchPlaces(); draw();
  } catch (error) { showToast(error.message); }
  finally { dom.submitPlace.disabled = false; }
}

async function completeReview(url, message) {
  try {
    await request(url, { method: "POST" });
    await loadPlaces({ quiet: true });
    renderSuggestions();
    if (state.selected) state.selected = state.places.find((item) => item.id === state.selected.id) || state.selected;
    renderSelected(); searchPlaces(); draw(); showToast(message);
  } catch (error) { showToast(error.message); }
}

async function approvePlace(id) { await completeReview(`/places/${encodeURIComponent(id)}/publish`, "地点已采纳"); }
async function rejectPlace(id) { await completeReview(`/places/${encodeURIComponent(id)}/reject`, "建议已驳回"); }
async function approveAlias(id) { await completeReview(`/suggestions/${encodeURIComponent(id)}/approve`, "别称已采纳"); }
async function rejectAlias(id) { await completeReview(`/suggestions/${encodeURIComponent(id)}/reject`, "别称建议已驳回"); }
async function approveLocation(id) { await completeReview(`/location-suggestions/${encodeURIComponent(id)}/approve`, "位置已采纳，原位置已记录"); }
async function rejectLocation(id) { await completeReview(`/location-suggestions/${encodeURIComponent(id)}/reject`, "位置建议已驳回"); }

function suggestionBatchNumber(item) {
  return Number.isInteger(Number(item.batchNumber)) && Number(item.batchNumber) > 0 ? Number(item.batchNumber) : 1;
}

function isSuggestionBatchVisible(item) {
  return state.selectedSuggestionBatches.has(suggestionBatchNumber(item));
}

function renderSuggestionMarkup(compact = false) {
  const places = state.places.filter((place) => place.status === "pending");
  const aliases = state.aliasSuggestions.filter((suggestion) => suggestion.status === "pending");
  const locations = state.locationSuggestions.filter((suggestion) => suggestion.status === "pending");
  if (!places.length && !aliases.length && !locations.length) return '<div class="empty-state">当前没有待采纳建议。</div>';
  const batches = new Map();
  for (const place of places) {
    const number = suggestionBatchNumber(place);
    if (!batches.has(number)) batches.set(number, { places: [], aliases: [], locations: [] });
    batches.get(number).places.push(place);
  }
  for (const suggestion of aliases) {
    const number = suggestionBatchNumber(suggestion);
    if (!batches.has(number)) batches.set(number, { places: [], aliases: [], locations: [] });
    batches.get(number).aliases.push(suggestion);
  }
  for (const suggestion of locations) {
    const number = suggestionBatchNumber(suggestion);
    if (!batches.has(number)) batches.set(number, { places: [], aliases: [], locations: [] });
    batches.get(number).locations.push(suggestion);
  }
  const firstBatch = [...batches.keys()].sort((a, b) => a - b)[0];
  for (const number of state.selectedSuggestionBatches) if (!batches.has(number)) state.selectedSuggestionBatches.delete(number);
  const batchMarkup = [...batches.entries()].sort((a, b) => a[0] - b[0]).map(([number, batch]) => {
    const placeCards = batch.places.map((place) => `
      <article class="suggestion-card">
        <div><strong>${escapeHtml(place.name)}</strong><span class="suggestion-kind">地点建议</span></div>
        <small>${escapeHtml(formatCoordinate(place))}${place.aliases?.length ? ` · ${escapeHtml(place.aliases.join("、"))}` : ""}</small>
        <div class="suggestion-actions"><button class="secondary-button suggestion-focus" data-id="${escapeHtml(place.id)}">查看地图</button>${canReview() ? `<button class="primary-button review-approve" data-id="${escapeHtml(place.id)}">采纳</button><button class="text-button review-reject" data-id="${escapeHtml(place.id)}">驳回</button>` : ""}</div>
      </article>`).join("");
    const aliasCards = batch.aliases.map((suggestion) => {
      const livePlace = state.places.find((item) => item.id === suggestion.placeId);
      const place = livePlace || suggestion.place;
      return `<article class="suggestion-card${livePlace ? "" : " orphaned-card"}"><div><strong>${escapeHtml(place?.name || "地点已移出")}</strong><span class="suggestion-kind">别称建议</span></div><small>${escapeHtml((suggestion.aliases || []).join("、"))}${livePlace ? "" : " · 原地点已移出本地目录，可清理这条记录"}</small><div class="suggestion-actions">${livePlace ? `<button class="secondary-button suggestion-focus" data-id="${escapeHtml(livePlace.id)}">查看地图</button>` : ""}${canReview() ? `${livePlace ? `<button class="primary-button alias-approve" data-id="${escapeHtml(suggestion.id)}">采纳</button>` : ""}<button class="text-button alias-reject" data-id="${escapeHtml(suggestion.id)}">${livePlace ? "驳回" : "清理记录"}</button>` : ""}</div></article>`;
    }).join("");
    const locationCards = batch.locations.map((suggestion) => {
      const livePlace = state.places.find((item) => item.id === suggestion.placeId);
      const place = livePlace || suggestion.place;
      return `<article class="suggestion-card relocation-card${livePlace ? "" : " orphaned-card"}"><div><strong>${escapeHtml(place?.name || "地点已移出")}</strong><span class="suggestion-kind relocation-kind">位置建议</span></div><small>原位置：${escapeHtml(formatCoordinate(suggestion.from))}<br>建议位置：${escapeHtml(formatCoordinate(suggestion.to))}${livePlace ? "" : "<br>原地点已移出本地目录，可清理这条记录"}</small><div class="suggestion-actions">${livePlace ? `<button class="secondary-button suggestion-focus" data-id="${escapeHtml(livePlace.id)}">查看地图</button>` : ""}${canReview() ? `${livePlace ? `<button class="primary-button location-approve" data-id="${escapeHtml(suggestion.id)}">采纳位置</button>` : ""}<button class="text-button location-reject" data-id="${escapeHtml(suggestion.id)}">${livePlace ? "驳回" : "清理记录"}</button>` : ""}</div></article>`;
    }).join("");
    const checked = state.selectedSuggestionBatches.has(number) ? " checked" : "";
    return `<li class="suggestion-batch ${compact ? "suggestion-batch-compact" : ""}"><details class="suggestion-batch-details"${number === firstBatch ? " open" : ""}><summary class="suggestion-batch-heading"><span class="batch-heading-main"><input class="suggestion-batch-toggle" type="checkbox" data-batch="${number}"${checked} aria-label="在地图显示提交批次 ${number}"><strong>提交批次 ${number}</strong></span><span>${batch.places.length + batch.aliases.length + batch.locations.length} 条建议</span></summary>${placeCards}${aliasCards}${locationCards}</details></li>`;
  }).join("");
  return `<ol class="suggestion-batch-list">${batchMarkup}</ol>`;
}

function bindSuggestionActions(container) {
  if (!container) return;
  container.querySelectorAll(".suggestion-focus").forEach((button) => button.addEventListener("click", () => {
    const place = state.places.find((item) => item.id === button.dataset.id);
    if (place) { if (dom.suggestionsDialog.open) dom.suggestionsDialog.close(); selectPlace(place); }
  }));
  container.querySelectorAll(".review-approve").forEach((button) => button.addEventListener("click", () => approvePlace(button.dataset.id)));
  container.querySelectorAll(".review-reject").forEach((button) => button.addEventListener("click", () => rejectPlace(button.dataset.id)));
  container.querySelectorAll(".alias-approve").forEach((button) => button.addEventListener("click", () => approveAlias(button.dataset.id)));
  container.querySelectorAll(".alias-reject").forEach((button) => button.addEventListener("click", () => rejectAlias(button.dataset.id)));
  container.querySelectorAll(".location-approve").forEach((button) => button.addEventListener("click", () => approveLocation(button.dataset.id)));
  container.querySelectorAll(".location-reject").forEach((button) => button.addEventListener("click", () => rejectLocation(button.dataset.id)));
  container.querySelectorAll(".suggestion-batch-toggle").forEach((input) => input.addEventListener("click", (event) => {
    event.stopPropagation();
    const batch = Number(input.dataset.batch);
    if (input.checked) state.selectedSuggestionBatches.add(batch);
    else state.selectedSuggestionBatches.delete(batch);
    document.querySelectorAll(`.suggestion-batch-toggle[data-batch="${batch}"]`).forEach((other) => { other.checked = input.checked; });
    draw();
  }));
}

function renderSuggestions() {
  dom.suggestionList.innerHTML = renderSuggestionMarkup();
  dom.sidebarSuggestionList.innerHTML = renderSuggestionMarkup(true);
  dom.sidebarSuggestionCount.textContent = String(state.places.filter((place) => place.status === "pending").length + state.aliasSuggestions.filter((suggestion) => suggestion.status === "pending").length + state.locationSuggestions.filter((suggestion) => suggestion.status === "pending").length);
  bindSuggestionActions(dom.suggestionList);
  bindSuggestionActions(dom.sidebarSuggestionList);
}

function openSuggestionsDialog() {
  renderSuggestions();
  dom.suggestionsDescription.textContent = canReview() ? "按提交批次查看建议，并决定采纳或驳回。" : "按提交批次查看其他人提交的建议。";
  dom.suggestionsDialog.showModal();
}

function openAuthDialog() {
  const loggedIn = Boolean(state.user);
  dom.authTitle.textContent = loggedIn ? "当前账号" : authMode === "register" ? "创建协作账号" : "登录协作地图";
  dom.authDescription.textContent = loggedIn ? `${state.user.username}${canManage() ? " · 管理员" : " · 协作用户"}` : authMode === "register" ? "创建账号后即可提交地点和别称建议。" : "登录后可提交地点和别称建议。";
  dom.loginFields.hidden = loggedIn;
  dom.accountPanel.hidden = !loggedIn;
  dom.accountPanel.innerHTML = loggedIn ? `<div class="account-summary"><span class="account-avatar">${escapeHtml(state.user.username.slice(0, 1))}</span><div><strong>${escapeHtml(state.user.username)}</strong><small>建议会以待采纳状态进入地图</small></div></div>` : "";
  dom.authSubmit.innerHTML = loggedIn ? `${icons.logout}退出登录` : `${icons.check}${authMode === "register" ? "创建账号" : "登录"}`;
  dom.authSwitch.hidden = loggedIn;
  dom.authSwitch.textContent = authMode === "register" ? "已有账号，去登录" : "创建账号";
  dom.authUsername.required = !loggedIn;
  dom.authPassword.required = !loggedIn;
  if (!dom.authDialog.open) dom.authDialog.showModal();
}

function switchAuthMode() {
  authMode = authMode === "login" ? "register" : "login";
  dom.authPassword.value = "";
  openAuthDialog();
}

async function submitAuth(event) {
  event.preventDefault();
  if (state.user) {
    try { await request("/auth/logout", { method: "POST" }); } catch { /* local session can still be cleared */ }
    state.authToken = ""; state.user = null; sessionStorage.removeItem("qnu-campus-map-auth-token");
    renderAuthButton(); renderSelected(); dom.authDialog.close(); showToast("已退出登录"); return;
  }
  try {
    dom.authSubmit.disabled = true;
    const endpoint = authMode === "register" ? "/auth/register" : "/auth/login";
    const payload = await request(endpoint, { method: "POST", body: JSON.stringify({ username: dom.authUsername.value, password: dom.authPassword.value }) });
    state.authToken = payload.token; state.user = payload.user;
    sessionStorage.setItem("qnu-campus-map-auth-token", state.authToken);
    renderAuthButton(); renderSelected(); renderSuggestions(); draw(); dom.authDialog.close(); showToast(authMode === "register" ? "账号已创建" : "登录成功");
  } catch (error) { showToast(error.message); }
  finally { dom.authSubmit.disabled = false; }
}

function locateUser() {
  if (!navigator.geolocation) { showToast("当前浏览器不支持定位"); return; }
  setStatus("正在获取当前位置");
  navigator.geolocation.getCurrentPosition((position) => {
    state.location = { latitude: position.coords.latitude, longitude: position.coords.longitude, name: "当前位置" }; centerOn(state.location, Math.max(state.view.zoom, 1.5)); rebuildRoute(); setStatus("已定位当前位置", "success");
  }, () => { setStatus("未获取到当前位置", "error"); showToast("请允许浏览器使用位置，或检查定位服务"); }, { enableHighAccuracy: true, timeout: 10000, maximumAge: 30000 });
}

function toggleOriginMode() {
  if (!state.originMode && state.customOrigin) {
    saveCustomOrigin(null);
    state.route = null;
    state.routeActive = false;
    updateAddMode();
    rebuildRoute();
    showToast("已取消自定义起点");
    return;
  }
  state.originMode = !state.originMode;
  state.addMode = false;
  state.adjustingPlace = null;
  state.suggestingLocation = null;
  updateAddMode();
  renderSelected();
  showToast(state.originMode ? "请在地图上点击仅自己可见的起点" : "已取消设置起点");
}

function setOriginFromCanvas(position) {
  saveCustomOrigin({ latitude: coordinateAt(position.x, position.y).latitude, longitude: coordinateAt(position.x, position.y).longitude });
  state.originMode = false;
  state.routeActive = false;
  updateAddMode();
  rebuildRoute();
  showToast("个人起点已保存");
}

function placeFromCanvasPoint(x, y) {
  let closest = null;
  for (const cluster of visiblePlaceClusters(state.places.filter((place) => isPublished(place) || (place.status === "pending" && isSuggestionBatchVisible(place))))) {
    const place = cluster.places[0]; const distance = Math.hypot(cluster.point.x - x, cluster.point.y - y);
    if (distance < 24 && (!closest || distance < closest.distance)) closest = { place, distance };
  }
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
  dom.addButton.addEventListener("click", () => {
    if (!canSuggest()) { if (!state.user) openAuthDialog(); showToast(state.user ? "当前账号没有提交建议权限" : "请先登录后提交建议"); return; }
    state.addMode = !state.addMode; state.originMode = false; state.adjustingPlace = null; state.suggestingLocation = null; updateAddMode(); if (state.addMode) showToast("请在地图上点击要建议的位置");
  });
  dom.setOriginButton.addEventListener("click", toggleOriginMode);
  dom.authButton.addEventListener("click", openAuthDialog);
  dom.suggestionsButton.addEventListener("click", openSuggestionsDialog);
  dom.amapReferenceButton.addEventListener("click", openAmapReference);
  dom.authForm.addEventListener("submit", submitAuth);
  dom.authSwitch.addEventListener("click", switchAuthMode);
  dom.authDialog.querySelectorAll('[value="cancel"]').forEach((button) => button.addEventListener("click", (event) => { event.preventDefault(); dom.authDialog.close(); }));
  document.querySelector("#close-suggestions").addEventListener("click", () => dom.suggestionsDialog.close());
  document.querySelector("#close-navigation").addEventListener("click", () => dom.navigationDialog.close());
  document.querySelector("#cancel-navigation").addEventListener("click", () => dom.navigationDialog.close());
  document.querySelector("#amap-navigation").addEventListener("click", openAmapNavigation);
  document.querySelector("#in-app-navigation").addEventListener("click", openInAppRoute);
  dom.deleteForm.addEventListener("submit", confirmDeletePlace);
  document.querySelector("#cancel-delete").addEventListener("click", () => { state.deleteCandidate = null; dom.deleteDialog.close(); });
  document.querySelector("#cancel-delete-close").addEventListener("click", () => { state.deleteCandidate = null; dom.deleteDialog.close(); });
  document.querySelector("#clear-selection").addEventListener("click", () => { state.selected = null; state.route = null; state.routeActive = false; renderSelected(); rebuildRoute(); searchPlaces(); draw(); });
  document.querySelector("#fit-button").addEventListener("click", resetView); document.querySelector("#reset-view-button").addEventListener("click", resetView);
  document.querySelector("#zoom-in").addEventListener("click", () => zoomAt(1.2)); document.querySelector("#zoom-out").addEventListener("click", () => zoomAt(1 / 1.2));
  document.querySelector("#locate-button").addEventListener("click", locateUser);
  document.querySelectorAll("[data-layer]").forEach((input) => input.addEventListener("change", () => { state.layers[input.dataset.layer] = input.checked; draw(); }));
  dom.form.addEventListener("submit", submitDialog); dom.dialog.querySelectorAll('[value="cancel"]').forEach((button) => button.addEventListener("click", () => dom.dialog.close()));
  dom.canvas.addEventListener("pointerdown", (event) => { const position = canvasPointerPosition(event); pointer = { id: event.pointerId, x: position.x, y: position.y, startX: position.x, startY: position.y, panX: state.view.panX, panY: state.view.panY }; dom.canvas.setPointerCapture(event.pointerId); dom.canvas.classList.add("dragging"); });
  dom.canvas.addEventListener("pointermove", (event) => { const position = canvasPointerPosition(event); if (state.dataset) dom.coordinate.textContent = formatCoordinate(coordinateAt(position.x, position.y)); if (!pointer || pointer.id !== event.pointerId) return; state.view.panX = pointer.panX + position.x - pointer.x; state.view.panY = pointer.panY + position.y - pointer.y; draw(); });
  dom.canvas.addEventListener("pointerup", (event) => {
    const position = canvasPointerPosition(event);
    const wasClick = pointer && Math.hypot(position.x - pointer.startX, position.y - pointer.startY) < 7;
    pointer = null; dom.canvas.classList.remove("dragging");
    if (!wasClick || !state.dataset) return;
    if (state.adjustingPlace) { saveAdjustedPlace(coordinateAt(position.x, position.y)); return; }
    if (state.suggestingLocation) { saveSuggestedLocation(coordinateAt(position.x, position.y)); return; }
    if (state.originMode) { setOriginFromCanvas(position); return; }
    if (state.addMode) { const coordinate = coordinateAt(position.x, position.y); state.addMode = false; updateAddMode(); openPlaceDialog({ mode: "new", coordinate }); return; }
    const place = placeFromCanvasPoint(position.x, position.y) || buildingFromCanvasPoint(position.x, position.y); if (place) selectPlace(place, { center: false });
  });
  dom.canvas.addEventListener("pointerleave", () => { if (!pointer) dom.coordinate.textContent = "--"; });
  dom.canvas.addEventListener("wheel", (event) => { event.preventDefault(); const position = canvasPointerPosition(event); zoomAt(event.deltaY > 0 ? 1 / 1.14 : 1.14, position.x, position.y); }, { passive: false });
  window.addEventListener("keydown", (event) => { if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === "k") { event.preventDefault(); dom.search.focus(); } if (event.key === "Escape" && (state.addMode || state.originMode || state.adjustingPlace || state.suggestingLocation)) { state.addMode = false; state.originMode = false; state.adjustingPlace = null; state.suggestingLocation = null; updateAddMode(); renderSelected(); } });
}

bindEvents();
initialise();
