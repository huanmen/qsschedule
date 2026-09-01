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
function categoryName(category) { return ({ building: "教学建筑", service: "服务设施", entrance: "出入口", landmark: "公共空间", other: "其他地点" })[category] || "校内地点"; }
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
    setStatus(`本地矢量地图 · ${state.places.filter(isPublished).length} 个地点`, "success");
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

function drawRoute() {
  if (!state.route?.points?.length) return;
  pathFor(state.route.points); canvasContext.lineJoin = "round"; canvasContext.lineCap = "round";
  canvasContext.strokeStyle = "rgba(255,255,255,.92)"; canvasContext.lineWidth = 8; canvasContext.stroke();
  canvasContext.strokeStyle = "#2b806f"; canvasContext.lineWidth = 4; canvasContext.stroke();
}

function drawMarker(place, variant = "place") {
  const point = screenPoint(place); const selected = state.selected?.id === place.id;
  const color = variant === "current" ? "#3286c6" : selected ? "#c65e5a" : isPublished(place) ? "#2b806f" : "#c18a48";
  canvasContext.beginPath(); canvasContext.arc(point.x, point.y, selected ? 7.5 : 5.5, 0, Math.PI * 2); canvasContext.fillStyle = "rgba(255,255,255,.9)"; canvasContext.fill();
  canvasContext.beginPath(); canvasContext.arc(point.x, point.y, selected ? 5.3 : 3.6, 0, Math.PI * 2); canvasContext.fillStyle = color; canvasContext.fill();
}

function drawLabel(place, force = false) {
  const point = screenPoint(place);
  if (!force && (point.x < -20 || point.y < -20 || point.x > canvasSize.width + 20 || point.y > canvasSize.height + 20)) return;
  const label = place.name; canvasContext.font = '600 11px Inter, system-ui, sans-serif'; const width = canvasContext.measureText(label).width;
  const x = point.x + 9; const y = point.y - 9; canvasContext.fillStyle = "rgba(251,253,251,.88)"; canvasContext.fillRect(x - 4, y - 11, width + 8, 17);
  canvasContext.fillStyle = "#294b42"; canvasContext.fillText(label, x, y + 1);
}

function draw() {
  if (!state.dataset || !canvasSize.width) return;
  canvasContext.clearRect(0, 0, canvasSize.width, canvasSize.height);
  canvasContext.fillStyle = "#edf4ed"; canvasContext.fillRect(0, 0, canvasSize.width, canvasSize.height);
  if (state.layers.landscape) {
    drawFeatures((feature) => feature.kind === "water", { fill: () => "#b9dceb", stroke: () => "#9fc9db", width: () => 1 });
    drawFeatures((feature) => ["green", "sport", "parking"].includes(feature.kind), { fill: (feature) => feature.kind === "parking" ? "#dbe0d9" : feature.kind === "sport" ? "#d1e5c3" : "#cfe4cc", stroke: () => "#b8d2b4", width: () => 1 });
  }
  const boundary = state.dataset.campusBoundary || [];
  if (boundary.length) { pathFor(boundary, true); canvasContext.fillStyle = "rgba(226, 240, 227, .52)"; canvasContext.fill(); canvasContext.setLineDash([5, 6]); canvasContext.strokeStyle = "#a7c7ad"; canvasContext.lineWidth = 1.1; canvasContext.stroke(); canvasContext.setLineDash([]); }
  if (state.layers.road) {
    drawFeatures((feature) => feature.kind === "road", { stroke: () => "#fff9ef", width: (feature) => feature.subtype === "tertiary" ? 6 : feature.subtype === "residential" ? 4.5 : 3.6 });
    drawFeatures((feature) => feature.kind === "road", { stroke: () => "#dfb38d", width: (feature) => feature.subtype === "tertiary" ? 1.4 : .9 });
  }
  if (state.layers.path) drawFeatures((feature) => feature.kind === "path", { stroke: () => "#76a88e", width: () => 1.4 });
  if (state.layers.building) drawFeatures((feature) => feature.kind === "building", { fill: () => "#93b9aa", stroke: () => "#649382", width: () => 1.05 });
  drawRoute();
  if (state.layers.label) {
    for (const place of state.places.filter(isPublished)) { drawMarker(place); drawLabel(place); }
    for (const place of state.places.filter((place) => !isPublished(place))) drawMarker(place);
    for (const poi of (state.dataset.features || []).filter((feature) => feature.kind === "poi" && feature.name).slice(0, 12)) drawLabel(poi, false);
  }
  if (state.location) { drawMarker({ ...state.location, id: "current-location" }, "current"); drawLabel({ ...state.location, name: "当前位置" }, true); }
  if (state.selected && state.layers.label) drawLabel(state.selected, true);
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
      <div class="place-meta">${escapeHtml(categoryName(place.category))} · ${escapeHtml(formatCoordinate(place))}</div>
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
  dom.searchResults.innerHTML = results.length ? results.map((place) => `<button class="result-item" data-id="${place.id}" ${state.selected?.id === place.id ? 'aria-current="true"' : ""}><strong>${escapeHtml(place.name)}${isPublished(place) ? "" : '<span class="result-status">待确认</span>'}</strong><small>${escapeHtml((place.aliases || []).join(" · ") || categoryName(place.category))}</small></button>`).join("") : '<div class="empty-state">未找到地点。你可以新增标记或补充别称。</div>';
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
  dom.canvas.addEventListener("pointerup", (event) => { const position = canvasPointerPosition(event); const wasClick = pointer && Math.hypot(position.x - pointer.startX, position.y - pointer.startY) < 7; pointer = null; dom.canvas.classList.remove("dragging"); if (!wasClick || !state.dataset) return; if (state.addMode) { const coordinate = coordinateAt(position.x, position.y); state.addMode = false; updateAddMode(); openPlaceDialog({ mode: "new", coordinate }); return; } const place = placeFromCanvasPoint(position.x, position.y); if (place) selectPlace(place, { center: false }); });
  dom.canvas.addEventListener("pointerleave", () => { if (!pointer) dom.coordinate.textContent = "--"; });
  dom.canvas.addEventListener("wheel", (event) => { event.preventDefault(); const position = canvasPointerPosition(event); zoomAt(event.deltaY > 0 ? 1 / 1.14 : 1.14, position.x, position.y); }, { passive: false });
  window.addEventListener("keydown", (event) => { if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === "k") { event.preventDefault(); dom.search.focus(); } if (event.key === "Escape" && state.addMode) { state.addMode = false; updateAddMode(); } });
}

bindEvents();
initialise();
