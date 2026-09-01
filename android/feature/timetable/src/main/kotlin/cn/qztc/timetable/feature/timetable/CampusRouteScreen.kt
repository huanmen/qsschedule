package cn.qztc.timetable.feature.timetable

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.ui.glass.GlassRole
import cn.qztc.timetable.core.ui.glass.GlassSurface
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcCorners
import cn.qztc.timetable.core.ui.theme.QztcSpacing
import cn.qztc.timetable.core.ui.theme.QztcTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@SuppressLint("MissingPermission")
@Composable
fun CampusRouteScreen(
    rawDestination: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = LocalQztcColors.current
    val mapDataset = remember(context) { CampusMapRepository.load(context) }
    val destination = remember(rawDestination) { CampusRouteGraph.resolve(rawDestination) }
    var hasPermission by remember { mutableStateOf(context.hasLocationPermission()) }
    var currentLocation by remember { mutableStateOf<CampusCoordinate?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        hasPermission = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    }

    fun readLastLocation() {
        if (!hasPermission) return
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val location = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
            .minByOrNull(Location::getAccuracy)
        currentLocation = location?.let { CampusCoordinate(it.latitude, it.longitude) }
    }

    LaunchedEffect(hasPermission) { readLastLocation() }
    DisposableEffect(hasPermission) {
        if (!hasPermission) return@DisposableEffect onDispose { }
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                currentLocation = CampusCoordinate(location.latitude, location.longitude)
            }

            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
            @Deprecated("Deprecated by Android")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        if (context.hasLocationPermission()) {
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).forEach { provider ->
                runCatching { manager.requestLocationUpdates(provider, 5_000L, 5f, listener) }
            }
        }
        onDispose { runCatching { manager.removeUpdates(listener) } }
    }

    val currentPoint = currentLocation?.let(CampusRouteGraph::nearest)
    val origin = currentPoint ?: CampusRouteGraph.point("main-entrance")
    val originCoordinate = currentLocation ?: origin.coordinate
    var route by remember(mapDataset, destination) { mutableStateOf<CampusMapRoute?>(null) }
    LaunchedEffect(mapDataset, originCoordinate, destination) {
        route = withContext(Dispatchers.Default) {
            destination?.let { CampusMapRouter.route(mapDataset, originCoordinate, it.coordinate) }
        }
    }
    val currentRoute = route

    Column(
        modifier
            .fillMaxSize()
            .background(colors.solid2)
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            Modifier.fillMaxWidth().height(60.dp).padding(horizontal = QztcSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = colors.ink)
            }
            Column(Modifier.weight(1f)) {
                Text("校内导航", style = QztcTypography.pageTitle, color = colors.ink)
                Text(destination?.name ?: "未收录地点", style = QztcTypography.meta, color = colors.mut)
            }
            IconButton(
                onClick = {
                    if (hasPermission) readLastLocation() else permissionLauncher.launch(locationPermissions)
                },
            ) {
                Icon(Icons.Outlined.MyLocation, contentDescription = "使用当前位置", tint = colors.accent)
            }
        }

        if (destination == null) {
            GlassSurface(GlassRole.CONTENT, Modifier.fillMaxWidth().padding(QztcSpacing.lg)) {
                Column(Modifier.padding(QztcSpacing.lg), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("暂未收录这个校内地点", style = QztcTypography.courseTitle, color = colors.ink)
                    Text("已保留原始地点“$rawDestination”。当前离线地图还没有这个校内地点的坐标映射。", style = QztcTypography.body, color = colors.mut)
                }
            }
        } else {
            val mapModifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = QztcSpacing.lg)
                .aspectRatio(campusMapAspectRatio)
            CampusMapCanvas(
                dataset = mapDataset,
                route = currentRoute?.points.orEmpty(),
                current = currentLocation ?: origin.coordinate,
                destination = destination,
                modifier = mapModifier,
            )
            GlassSurface(GlassRole.CONTENT, Modifier.fillMaxWidth().padding(QztcSpacing.lg)) {
                Column(Modifier.padding(QztcSpacing.lg), verticalArrangement = Arrangement.spacedBy(QztcSpacing.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.NearMe, contentDescription = null, tint = colors.accent)
                        Spacer(Modifier.width(QztcSpacing.sm))
                        Text("步行路线", style = QztcTypography.courseTitle, color = colors.ink)
                    }
                    Text(
                        if (currentRoute == null) "暂时无法生成路线，请确认地点仍在东海校区范围内。"
                        else "${origin.name} → ${destination.name} · 约 ${currentRoute.distanceMeters} 米",
                        style = QztcTypography.body,
                        color = colors.ink,
                    )
                    Text(
                        if (currentPoint == null) "未取得校内定位，当前以东海校区主入口为起点。"
                        else "已根据当前位置更新起点，位置变化时路线会重新计算。",
                        style = QztcTypography.meta,
                        color = colors.mut,
                    )
                    Text(
                        "泉师东海校区离线矢量地图 · ${mapDataset.attribution}",
                        style = QztcTypography.meta,
                        color = colors.mut,
                    )
                    if (!hasPermission) {
                        Text(
                            "允许定位后，可用当前位置更新路线。",
                            style = QztcTypography.meta,
                            color = colors.accentDeep,
                            modifier = Modifier.clickable { permissionLauncher.launch(locationPermissions) }.padding(vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CampusMapCanvas(
    dataset: CampusMapDataset,
    route: List<CampusCoordinate>,
    current: CampusCoordinate,
    destination: CampusPoint,
    modifier: Modifier,
) {
    val colors = LocalQztcColors.current
    var zoom by remember(dataset) { mutableStateOf(1f) }
    var pan by remember(dataset) { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        zoom = (zoom * zoomChange).coerceIn(.92f, 4.5f)
        pan += panChange
    }
    val allLandmarks = remember(dataset) {
        CampusRouteGraph.points.filter { point ->
            point.coordinate.latitude in dataset.bounds.minLatitude..dataset.bounds.maxLatitude &&
                point.coordinate.longitude in dataset.bounds.minLongitude..dataset.bounds.maxLongitude
        }
    }
    Box(modifier) {
        Canvas(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(QztcCorners.content))
                .transformable(transformState),
        ) {
            val padding = 18.dp.toPx()
            val minLat = dataset.bounds.minLatitude
            val maxLat = dataset.bounds.maxLatitude
            val minLon = dataset.bounds.minLongitude
            val maxLon = dataset.bounds.maxLongitude
            val latSpan = (maxLat - minLat).coerceAtLeast(.0001)
            val lonSpan = (maxLon - minLon).coerceAtLeast(.0001)
            val mapAspect = (lonSpan * kotlin.math.cos(Math.toRadians((minLat + maxLat) / 2)) / latSpan).toFloat()
            val canvasAspect = size.width / size.height.coerceAtLeast(1f)
            val mapWidth = if (mapAspect >= canvasAspect) size.width - 2 * padding else (size.height - 2 * padding) * mapAspect
            val mapHeight = if (mapAspect >= canvasAspect) (size.width - 2 * padding) / mapAspect else size.height - 2 * padding
            val mapLeft = (size.width - mapWidth) / 2f
            val mapTop = (size.height - mapHeight) / 2f
            val mapCenter = Offset(size.width / 2f, size.height / 2f)

            fun baseOffset(coordinate: CampusCoordinate): Offset {
                val x = ((coordinate.longitude - minLon) / lonSpan).toFloat()
                val y = (1f - (coordinate.latitude - minLat) / latSpan).toFloat()
                return Offset(mapLeft + x * mapWidth, mapTop + y * mapHeight)
            }

            fun mapOffset(coordinate: CampusCoordinate): Offset {
                val base = baseOffset(coordinate)
                return mapCenter + (base - mapCenter) * zoom + pan
            }

            fun featurePath(feature: CampusMapFeature): Path {
                return Path().apply {
                    feature.points.forEachIndexed { index, point ->
                        val offset = mapOffset(point)
                        if (index == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
                    }
                    if (feature.kind in setOf("building", "green", "water", "sport", "parking", "poi-area")) close()
                }
            }

            drawRect(colors.appBg)
            dataset.features.filter { it.kind in setOf("water", "green", "sport", "parking") }.forEach { feature ->
                    val color = when (feature.kind) {
                        "water" -> Color(0xFFB9DCE8)
                        "sport" -> Color(0xFFF1D2B2)
                        "parking" -> Color(0xFFD7DCE0)
                        else -> Color(0xFFC9E4C7)
                    }
                    drawPath(featurePath(feature), color.copy(alpha = if (colors.isDark) .24f else .76f))
            }
            if (dataset.campusBoundary.size >= 3) {
                    val boundary = Path().apply {
                        dataset.campusBoundary.forEachIndexed { index, point ->
                            val offset = mapOffset(point)
                            if (index == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
                        }
                        close()
                    }
                    drawPath(boundary, Color(0xFF8CB9A1).copy(alpha = if (colors.isDark) .18f else .22f))
                    drawPath(boundary, Color(0xFF5E9B83).copy(alpha = .62f), style = Stroke(width = 1.6.dp.toPx()))
            }
            dataset.features.filter { it.kind == "building" }.forEach { feature ->
                    drawPath(featurePath(feature), Color(0xFFF5E9D9).copy(alpha = if (colors.isDark) .52f else .96f))
                    drawPath(featurePath(feature), Color(0xFFC49D78).copy(alpha = .62f), style = Stroke(width = 1.dp.toPx()))
            }
            dataset.features.filter { it.kind == "road" || it.kind == "path" }.forEach { feature ->
                    val path = feature.points
                    if (path.size < 2) return@forEach
                    val pathColor = if (feature.kind == "path") Color(0xFFAABAAE) else Color(0xFFFAF7F0)
                    val width = when {
                        feature.kind == "path" -> 1.4.dp.toPx()
                        feature.subtype in setOf("primary", "secondary", "tertiary") -> 5.2.dp.toPx()
                        feature.subtype in setOf("service", "residential") -> 3.4.dp.toPx()
                        else -> 2.7.dp.toPx()
                    }
                    val line = Path().apply {
                        path.forEachIndexed { index, point ->
                            val offset = mapOffset(point)
                            if (index == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
                        }
                    }
                    if (feature.kind == "road") {
                        drawPath(line, Color(0xFFB9A99A).copy(alpha = .56f), style = Stroke(width = width + 2.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                    }
                    drawPath(line, pathColor.copy(alpha = if (colors.isDark) .60f else .96f), style = Stroke(width = width, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
            if (route.size >= 2) {
                    val routeLine = Path().apply {
                        route.forEachIndexed { index, point ->
                            val offset = mapOffset(point)
                            if (index == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
                        }
                    }
                    drawPath(routeLine, Color.White.copy(alpha = .92f), style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                    drawPath(routeLine, colors.accent.copy(alpha = .98f), style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }

            val paint = android.graphics.Paint().apply {
                color = colors.ink.toArgb()
                textSize = 10.dp.toPx()
                isAntiAlias = true
            }
            val labelBackgroundPaint = android.graphics.Paint().apply {
                color = colors.solid.copy(alpha = .94f).toArgb()
                isAntiAlias = true
            }
            fun drawMarker(point: CampusCoordinate, color: Color, label: String) {
                val center = mapOffset(point)
                drawCircle(Color.White.copy(alpha = .92f), 10.dp.toPx(), center)
                drawCircle(color, 7.dp.toPx(), center)
                val labelWidth = paint.measureText(label) + 12.dp.toPx()
                val rect = android.graphics.RectF(
                    center.x + 12.dp.toPx(),
                    center.y - 10.dp.toPx(),
                    center.x + 12.dp.toPx() + labelWidth,
                    center.y + 10.dp.toPx(),
                )
                drawContext.canvas.nativeCanvas.drawRoundRect(rect, 7.dp.toPx(), 7.dp.toPx(), labelBackgroundPaint)
                val baseline = rect.centerY() - (paint.ascent() + paint.descent()) / 2f
                drawContext.canvas.nativeCanvas.drawText(label, rect.left + 6.dp.toPx(), baseline, paint)
            }
            drawMarker(destination.coordinate, colors.danger, destination.name)
            drawMarker(current, colors.accent, "当前位置")
            dataset.features.filter { it.kind == "poi" && it.name.isNotBlank() }.take(14).forEach { feature ->
                drawContext.canvas.nativeCanvas.drawText(
                    feature.name,
                    mapOffset(feature.points.first()).x,
                    mapOffset(feature.points.first()).y,
                    paint,
                )
            }
            allLandmarks.filter { it.id != destination.id }.forEach { landmark ->
                val center = mapOffset(landmark.coordinate)
                drawCircle(colors.solid.copy(alpha = .92f), 4.dp.toPx(), center)
                drawContext.canvas.nativeCanvas.drawText(landmark.name, center.x + 6.dp.toPx(), center.y - 4.dp.toPx(), paint)
            }
        }
    }
}

private const val campusMapAspectRatio = 1625f / 1775f

private val locationPermissions = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

private fun Context.hasLocationPermission(): Boolean =
    checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
