const PI = Math.PI;
const AXIS = 6378245;
const EE = 0.00669342162296594323;
const TILE = 256;
const BOUNDS = { minLatitude: 24.8642, minLongitude: 118.659, maxLatitude: 24.8782, maxLongitude: 118.6765 };

const presets = {
  "d-zone": { latitude: 24.8746148, longitude: 118.6686448, zoom: 17 },
  "c-zone": { latitude: 24.8750755, longitude: 118.6672017, zoom: 17 },
  "a-zone": { latitude: 24.87178, longitude: 118.66533, zoom: 17 },
  "b-zone": { latitude: 24.87326, longitude: 118.66559, zoom: 17 },
  gate: { latitude: 24.8678, longitude: 118.6632, zoom: 17 },
  campus: { latitude: 24.8712, longitude: 118.666, zoom: 15 },
};

const view = { ...presets["d-zone"] };
const align = { x: 0, y: 0 };
const settledOffset = { x: 0, y: 0 };
let mapData = { features: [], places: [], boundary: [] };
let basemap = null;
let drag = null;
let hoverName = "";

function outOfChina(latitude, longitude) {
  return longitude < 72.004 || longitude > 137.8347 || latitude < 0.8293 || latitude > 55.8271;
}
function transformLatitude(x, y) {
  let value = -100 + 2 * x + 3 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * Math.sqrt(Math.abs(x));
  value += (20 * Math.sin(6 * x * PI) + 20 * Math.sin(2 * x * PI)) * 2 / 3;
  value += (20 * Math.sin(y * PI) + 40 * Math.sin(y / 3 * PI)) * 2 / 3;
  value += (160 * Math.sin(y / 12 * PI) + 320 * Math.sin(y * PI / 30)) * 2 / 3;
  return value;
}
function transformLongitude(x, y) {
  let value = 300 + x + 2 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * Math.sqrt(Math.abs(x));
  value += (20 * Math.sin(6 * x * PI) + 20 * Math.sin(2 * x * PI)) * 2 / 3;
  value += (20 * Math.sin(x * PI) + 40 * Math.sin(x / 3 * PI)) * 2 / 3;
  value += (150 * Math.sin(x / 12 * PI) + 300 * Math.sin(x / 30 * PI)) * 2 / 3;
  return value;
}
function wgs84ToGcj02(point) {
  if (outOfChina(point.latitude, point.longitude)) return point;
  const dLatitude = transformLatitude(point.longitude - 105, point.latitude - 35);
  const dLongitude = transformLongitude(point.longitude - 105, point.latitude - 35);
  const radians = point.latitude / 180 * PI;
  const magic = 1 - EE * Math.sin(radians) ** 2;
  const sqrtMagic = Math.sqrt(magic);
  return {
    latitude: point.latitude + (dLatitude * 180) / ((AXIS * (1 - EE)) / (magic * sqrtMagic) * PI),
    longitude: point.longitude + (dLongitude * 180) / (AXIS / sqrtMagic * Math.cos(radians) * PI),
  };
}
function gcj02ToWgs84(point) {
  const converted = wgs84ToGcj02(point);
  return {
    latitude: point.latitude * 2 - converted.latitude,
    longitude: point.longitude * 2 - converted.longitude,
  };
}

function project(longitude, latitude) {
  const sine = Math.sin(latitude * PI / 180);
  return {
    x: (longitude + 180) / 360,
    y: 0.5 - Math.log((1 + sine) / (1 - sine)) / (4 * PI),
  };
}
function unproject(pixelX, pixelY, zoom) {
  const scaled = TILE * 2 ** zoom;
  const longitude = pixelX / scaled * 360 - 180;
  const n = PI - 2 * PI * pixelY / scaled;
  return { longitude, latitude: 180 / PI * Math.atan(Math.sinh(n)) };
}
function worldPixelGcj(point, zoom) {
  const scaled = TILE * 2 ** zoom;
  const projected = project(point.longitude, point.latitude);
  return { x: projected.x * scaled, y: projected.y * scaled };
}
function toGcj(point) {
  if (point.gcjLatitude != null) return { latitude: point.gcjLatitude, longitude: point.gcjLongitude };
  return wgs84ToGcj02(point);
}

const canvas = document.querySelector("#compare-canvas");
const statusNode = document.querySelector("#status");
const zoomLabel = document.querySelector("#zoom-label");
const opacityInput = document.querySelector("#opacity");
const shiftXInput = document.querySelector("#shift-x");
const shiftYInput = document.querySelector("#shift-y");
const hitNode = document.querySelector("#hit");

function clampView() {
  view.latitude = Math.min(BOUNDS.maxLatitude, Math.max(BOUNDS.minLatitude, view.latitude));
  view.longitude = Math.min(BOUNDS.maxLongitude, Math.max(BOUNDS.minLongitude, view.longitude));
  view.zoom = Math.min(17, Math.max(14, Math.round(view.zoom)));
}

function overlayPan() {
  return drag ? { x: drag.offsetX, y: drag.offsetY } : { x: 0, y: 0 };
}

function imagePan() {
  return drag ? { x: drag.offsetX, y: drag.offsetY } : settledOffset;
}

function canvasPoint(point) {
  const center = worldPixelGcj(wgs84ToGcj02(view), view.zoom);
  const pixel = worldPixelGcj(toGcj(point), view.zoom);
  const pan = overlayPan();
  return {
    x: pixel.x - center.x + canvas.width / 2 + align.x + pan.x,
    y: pixel.y - center.y + canvas.height / 2 + align.y + pan.y,
  };
}

function drawPath(context, points, fill, stroke, width = 1.4) {
  if (!points || points.length < 2) return;
  context.beginPath();
  points.forEach((point, index) => {
    const pixel = canvasPoint(point);
    if (index === 0) context.moveTo(pixel.x, pixel.y);
    else context.lineTo(pixel.x, pixel.y);
  });
  context.closePath();
  if (fill) {
    context.fillStyle = fill;
    context.fill();
  }
  if (stroke) {
    context.strokeStyle = stroke;
    context.lineWidth = width;
    context.stroke();
  }
}

function render() {
  const context = canvas.getContext("2d");
  context.clearRect(0, 0, canvas.width, canvas.height);
  const pan = imagePan();
  if (basemap) context.drawImage(basemap, pan.x, pan.y, canvas.width, canvas.height);
  else {
    context.fillStyle = "#d7dee6";
    context.fillRect(0, 0, canvas.width, canvas.height);
  }
  const alpha = Number(opacityInput.value) / 100;
  context.save();
  context.globalAlpha = alpha;
  drawPath(context, mapData.boundary, "rgba(15, 23, 42, .04)", "rgba(15, 23, 42, .45)", 2);
  for (const feature of mapData.features) {
    if (feature.kind === "water") drawPath(context, feature.points, "rgba(14, 165, 233, .18)", "rgba(2, 132, 199, .8)");
    else if (feature.kind === "green") drawPath(context, feature.points, "rgba(34, 197, 94, .12)", "rgba(21, 128, 61, .55)");
    else if (feature.kind === "sport") drawPath(context, feature.points, "rgba(34, 197, 94, .2)", "rgba(21, 128, 61, .9)");
    else if (feature.kind === "road") drawPath(context, feature.points, null, "rgba(37, 99, 235, .62)", 1.6);
    else if (feature.kind === "path") drawPath(context, feature.points, null, "rgba(14, 116, 144, .7)", 1.1);
    else if (feature.kind === "building") {
      const estimated = feature.source === "campus-survey-rectangle";
      drawPath(
        context,
        feature.points,
        estimated ? "rgba(234, 88, 12, .28)" : "rgba(185, 28, 28, .22)",
        estimated ? "rgba(194, 65, 12, .95)" : "rgba(153, 27, 27, .95)",
        estimated ? 2 : 1.3,
      );
    }
  }
  context.font = "11px Microsoft YaHei, sans-serif";
  for (const feature of mapData.features) {
    if (feature.kind !== "building" || !feature.name || view.zoom < 16) continue;
    const pixel = canvasPoint(feature.label);
    context.fillStyle = feature.source === "campus-survey-rectangle" ? "#9a3412" : "#111827";
    context.fillText(feature.name, pixel.x + 4, pixel.y - 4);
  }
  for (const place of mapData.places) {
    const pixel = canvasPoint(place);
    context.beginPath();
    context.arc(pixel.x, pixel.y, 4.2, 0, PI * 2);
    context.fillStyle = "#1d4ed8";
    context.fill();
    context.strokeStyle = "white";
    context.lineWidth = 1.2;
    context.stroke();
  }
  context.restore();
}

function setStatus(text) {
  statusNode.textContent = text;
}

function namedTarget(point) {
  const pixel = canvasPoint(point);
  return { ...point, pixel };
}

function nearestName(clientX, clientY) {
  const bounds = canvas.getBoundingClientRect();
  const x = (clientX - bounds.left) * (canvas.width / bounds.width);
  const y = (clientY - bounds.top) * (canvas.height / bounds.height);
  let best = null;
  const consider = (item, label) => {
    const dx = item.pixel.x - x;
    const dy = item.pixel.y - y;
    const distance = Math.hypot(dx, dy);
    if (distance > 28) return;
    if (!best || distance < best.distance) best = { label, distance };
  };
  for (const place of mapData.places) consider(namedTarget(place), place.name);
  for (const feature of mapData.features) {
    if (!feature.name) continue;
    consider(namedTarget(feature.label), `${feature.name}${feature.source === "campus-survey-rectangle" ? "（估计轮廓）" : ""}`);
  }
  return best?.label || "";
}

function resizeCanvas() {
  const bounds = canvas.getBoundingClientRect();
  const width = Math.min(1024, Math.max(480, Math.round(bounds.width)));
  const height = Math.min(1024, Math.max(360, Math.round(bounds.height)));
  if (canvas.width !== width || canvas.height !== height) {
    canvas.width = width;
    canvas.height = height;
    loadBasemap();
    return;
  }
  render();
}

async function loadBasemap() {
  clampView();
  zoomLabel.textContent = `缩放 ${view.zoom}`;
  setStatus("正在拉取高德背景…");
  const query = new URLSearchParams({
    latitude: view.latitude.toFixed(7),
    longitude: String(view.longitude.toFixed(7)),
    zoom: String(view.zoom),
    width: String(canvas.width),
    height: String(canvas.height),
  });
  try {
    const response = await fetch(`/api/map/static?${query}`);
    if (!response.ok) {
      const payload = await response.json().catch(() => ({ error: "高德背景不可用" }));
      throw new Error(payload.error || "高德背景不可用");
    }
    const blob = await response.blob();
    basemap = await createImageBitmap(blob);
    settledOffset.x = 0;
    settledOffset.y = 0;
    setStatus(hoverName || "红线=开放数据建筑，橙线=本地估计矩形，蓝点=地点。可拖动、点选。");
  } catch (error) {
    basemap = null;
    setStatus(error.message || "高德背景不可用");
  }
  render();
}

const loadSoon = (() => {
  let timer = 0;
  return () => {
    window.clearTimeout(timer);
    timer = window.setTimeout(loadBasemap, 240);
  };
})();

function prepareFeature(feature) {
  const points = (feature.points || []).map((point) => {
    const gcj = wgs84ToGcj02(point);
    return { latitude: point.latitude, longitude: point.longitude, gcjLatitude: gcj.latitude, gcjLongitude: gcj.longitude };
  });
  const labelSource = feature.labelPoint || points[Math.floor(points.length / 2)] || { latitude: 0, longitude: 0 };
  const labelGcj = wgs84ToGcj02(labelSource);
  return {
    kind: feature.kind,
    name: feature.name || "",
    source: feature.source || "",
    points,
    label: { latitude: labelSource.latitude, longitude: labelSource.longitude, gcjLatitude: labelGcj.latitude, gcjLongitude: labelGcj.longitude },
  };
}

async function loadLocal() {
  const [mapResponse, placeResponse] = await Promise.all([
    fetch("/data/campus-map.json"),
    fetch("/api/places"),
  ]);
  const map = await mapResponse.json();
  const places = await placeResponse.json();
  mapData = {
    features: (map.features || []).map(prepareFeature),
    boundary: (map.campusBoundary || []).map((point) => {
      const gcj = wgs84ToGcj02(point);
      return { ...point, gcjLatitude: gcj.latitude, gcjLongitude: gcj.longitude };
    }),
    places: (places.places || []).filter((place) => place.status !== "rejected").map((place) => {
      const gcj = wgs84ToGcj02(place);
      return { name: place.name, latitude: Number(place.latitude), longitude: Number(place.longitude), gcjLatitude: gcj.latitude, gcjLongitude: gcj.longitude };
    }),
  };
  render();
}

function applyPreset(name) {
  Object.assign(view, presets[name]);
  loadBasemap();
}

document.querySelector("#preset").addEventListener("change", (event) => applyPreset(event.target.value));
opacityInput.addEventListener("input", render);
shiftXInput.addEventListener("input", () => {
  align.x = Number(shiftXInput.value);
  render();
});
shiftYInput.addEventListener("input", () => {
  align.y = Number(shiftYInput.value);
  render();
});
document.querySelector("#zoom-in").addEventListener("click", () => {
  view.zoom = Math.min(17, view.zoom + 1);
  loadBasemap();
});
document.querySelector("#zoom-out").addEventListener("click", () => {
  view.zoom = Math.max(14, view.zoom - 1);
  loadBasemap();
});
canvas.addEventListener("pointerdown", (event) => {
  drag = { x: event.clientX, y: event.clientY, offsetX: 0, offsetY: 0, latitude: view.latitude, longitude: view.longitude };
  canvas.setPointerCapture(event.pointerId);
});
canvas.addEventListener("pointermove", (event) => {
  if (!drag) return;
  drag.offsetX = event.clientX - drag.x;
  drag.offsetY = event.clientY - drag.y;
  render();
});
canvas.addEventListener("pointerup", (event) => {
  if (!drag) return;
  const center = worldPixelGcj(wgs84ToGcj02({ latitude: drag.latitude, longitude: drag.longitude }), view.zoom);
  const moved = unproject(center.x - drag.offsetX, center.y - drag.offsetY, view.zoom);
  settledOffset.x = drag.offsetX;
  settledOffset.y = drag.offsetY;
  Object.assign(view, gcj02ToWgs84(moved));
  drag = null;
  clampView();
  render();
  loadSoon();
  const name = nearestName(event.clientX, event.clientY);
  if (name) {
    hoverName = name;
    hitNode.textContent = name;
  }
});
canvas.addEventListener("click", (event) => {
  const name = nearestName(event.clientX, event.clientY);
  hoverName = name;
  hitNode.textContent = name || "未点到命名建筑或地点";
});
canvas.addEventListener("wheel", (event) => {
  event.preventDefault();
  view.zoom = Math.max(14, Math.min(17, view.zoom + (event.deltaY < 0 ? 1 : -1)));
  loadSoon();
}, { passive: false });
window.addEventListener("resize", resizeCanvas);

resizeCanvas();
loadLocal();
loadBasemap();
