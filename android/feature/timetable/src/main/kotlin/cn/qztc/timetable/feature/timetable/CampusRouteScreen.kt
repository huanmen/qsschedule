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
    val placeCatalog = remember(context) { CampusPlaceRepository.load(context) }
    val destination = remember(rawDestination, placeCatalog) {
        placeCatalog.resolve(rawDestination) ?: CampusRouteGraph.resolve(rawDestination)
    }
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

    val currentPoint = currentLocation?.let { placeCatalog.nearest(it) ?: CampusRouteGraph.nearest(it) }
    val origin = currentPoint ?: placeCatalog.point("qnu-main-entrance") ?: CampusRouteGraph.point("main-entrance")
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
                landmarks = placeCatalog.places,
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
    landmarks: List<CampusPoint>,
    modifier: Modifier,
) {
    val colors = LocalQztcColors.current
    var zoom by remember(dataset) { mutableStateOf(1f) }
    var pan by remember(dataset) { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        zoom = (zoom * zoomChange).coerceIn(.92f, 4.5f)
        pan += panChange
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

            drawRect(if (colors.isDark) Color(0xFF1D2527) else Color(0xFFF2F1ED))
            dataset.features.filter { it.kind in setOf("water", "green", "sport", "parking") }.forEach { feature ->
                    val color = when (feature.kind) {
                        "water" -> Color(0xFFC4E3EE)
                        "sport" -> Color(0xFFD5E8C8)
                        "parking" -> Color(0xFFE1E0DB)
                        else -> Color(0xFFD4E9CE)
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
                    drawPath(boundary, Color(0xFFE8F4E2).copy(alpha = if (colors.isDark) .12f else .42f))
                    drawPath(boundary, Color(0xFFB4D0A8).copy(alpha = .8f), style = Stroke(width = 1.4.dp.toPx()))
            }
            dataset.features.filter { it.kind == "building" }.forEach { feature ->
                    val buildingType = "${feature.buildingClass} ${feature.subtype}"
                    val buildingFill = when {
                        buildingType.contains("school") || buildingType.contains("education") || buildingType.contains("university") -> Color(0xFFDAE9EF)
                        listOf("library", "culture", "entertainment", "civic").any(buildingType::contains) -> Color(0xFFEEE2D5)
                        listOf("apartments", "residential", "dormitory").any(buildingType::contains) -> Color(0xFFE8E1D7)
                        else -> Color(0xFFE4E8E1)
                    }
                    val buildingEdge = when {
                        buildingType.contains("school") || buildingType.contains("education") || buildingType.contains("university") -> Color(0xFF9DB9C6)
                        listOf("library", "culture", "entertainment", "civic").any(buildingType::contains) -> Color(0xFFC9AB97)
                        listOf("apartments", "residential", "dormitory").any(buildingType::contains) -> Color(0xFFC8B9AA)
                        else -> Color(0xFFB8C5BC)
                    }
                    drawPath(featurePath(feature), buildingFill.copy(alpha = if (colors.isDark) .44f else .98f))
                    drawPath(featurePath(feature), buildingEdge.copy(alpha = .94f), style = Stroke(width = if (feature.name.isNotBlank()) 1.45.dp.toPx() else 1.05.dp.toPx()))
                    drawPath(featurePath(feature), Color.White.copy(alpha = if (colors.isDark) .16f else .62f), style = Stroke(width = .48.dp.toPx()))
            }
            dataset.features.filter { it.kind == "road" || it.kind == "path" }.forEach { feature ->
                    val path = feature.points
                    if (path.size < 2) return@forEach
                    val pathColor = if (feature.kind == "path") Color(0xFF9DB9A8) else if (feature.subtype in setOf("primary", "secondary", "tertiary")) Color(0xFFF4D49B) else Color.White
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
                        drawPath(line, Color(0xFFD7AD75).copy(alpha = if (feature.subtype in setOf("primary", "secondary", "tertiary")) .72f else .42f), style = Stroke(width = width + 2.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                    }
                    drawPath(line, pathColor.copy(alpha = if (colors.isDark) .60f else .96f), style = Stroke(width = width, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
            dataset.features.filter { it.kind == "road" && it.name.isNotBlank() }.distinctBy { it.name }.forEach { feature ->
                    val point = mapOffset(feature.points[feature.points.size / 2])
                    val roadPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color(0xFFA27F68).toArgb()
                        textSize = 9.dp.toPx()
                        textAlign = android.graphics.Paint.Align.CENTER
                    }
                    val roadHalo = android.graphics.Paint(roadPaint).apply {
                        color = Color.White.copy(alpha = .9f).toArgb()
                        style = android.graphics.Paint.Style.STROKE
                        strokeWidth = 3.2.dp.toPx()
                    }
                    drawContext.canvas.nativeCanvas.drawText(feature.name, point.x, point.y, roadHalo)
                    drawContext.canvas.nativeCanvas.drawText(feature.name, point.x, point.y, roadPaint)
            }
            if (zoom > 1.02f) {
                dataset.features.filter { it.kind == "building" && it.name.isNotBlank() }.forEach { feature ->
                    val point = mapOffset(feature.labelPoint ?: feature.points[feature.points.size / 2])
                    val buildingPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color(0xFF4F5E60).toArgb()
                        textSize = 8.5.dp.toPx()
                        textAlign = android.graphics.Paint.Align.CENTER
                    }
                    val buildingHalo = android.graphics.Paint(buildingPaint).apply {
                        color = Color.White.copy(alpha = .94f).toArgb()
                        style = android.graphics.Paint.Style.STROKE
                        strokeWidth = 3.dp.toPx()
                    }
                    drawContext.canvas.nativeCanvas.drawText(feature.name, point.x, point.y, buildingHalo)
                    drawContext.canvas.nativeCanvas.drawText(feature.name, point.x, point.y, buildingPaint)
                }
            }
            if (zoom > .96f) {
                dataset.features.filter {
                    it.name.isNotBlank() && it.kind in setOf("water", "green", "sport", "parking", "poi-area")
                }.forEach { feature ->
                    val point = mapOffset(feature.labelPoint ?: feature.points[feature.points.size / 2])
                    val areaPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = when (feature.kind) {
                            "water" -> Color(0xFF5D91A1).toArgb()
                            "sport" -> Color(0xFF6F9674).toArgb()
                            else -> Color(0xFF75917D).toArgb()
                        }
                        textSize = 8.dp.toPx()
                        textAlign = android.graphics.Paint.Align.CENTER
                    }
                    val areaHalo = android.graphics.Paint(areaPaint).apply {
                        color = Color.White.copy(alpha = .88f).toArgb()
                        style = android.graphics.Paint.Style.STROKE
                        strokeWidth = 2.8.dp.toPx()
                    }
                    drawContext.canvas.nativeCanvas.drawText(feature.name, point.x, point.y, areaHalo)
                    drawContext.canvas.nativeCanvas.drawText(feature.name, point.x, point.y, areaPaint)
                }
            }
            if (route.size >= 2) {
                    val routeLine = Path().apply {
                        route.forEachIndexed { index, point ->
                            val offset = mapOffset(point)
                            if (index == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
                        }
                    }
                    drawPath(routeLine, Color.White.copy(alpha = .98f), style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                    drawPath(routeLine, Color(0xFF3D8FE6), style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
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
                val outerPin = Path().apply {
                    moveTo(center.x, center.y + 12.dp.toPx())
                    cubicTo(center.x - 12.dp.toPx(), center.y - 3.dp.toPx(), center.x - 9.dp.toPx(), center.y - 14.dp.toPx(), center.x, center.y - 14.dp.toPx())
                    cubicTo(center.x + 9.dp.toPx(), center.y - 14.dp.toPx(), center.x + 12.dp.toPx(), center.y - 3.dp.toPx(), center.x, center.y + 12.dp.toPx())
                    close()
                }
                drawPath(outerPin, Color.White.copy(alpha = .98f))
                val innerPin = Path().apply {
                    moveTo(center.x, center.y + 9.dp.toPx())
                    cubicTo(center.x - 9.dp.toPx(), center.y - 3.dp.toPx(), center.x - 7.dp.toPx(), center.y - 11.dp.toPx(), center.x, center.y - 11.dp.toPx())
                    cubicTo(center.x + 7.dp.toPx(), center.y - 11.dp.toPx(), center.x + 9.dp.toPx(), center.y - 3.dp.toPx(), center.x, center.y + 9.dp.toPx())
                    close()
                }
                drawPath(innerPin, color)
                drawCircle(Color.White.copy(alpha = .96f), 4.dp.toPx(), Offset(center.x, center.y - 2.dp.toPx()))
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
            landmarks.filter { it.id != destination.id }.forEach { landmark ->
                val center = mapOffset(landmark.coordinate)
                drawCircle(Color.White.copy(alpha = .92f), 5.dp.toPx(), center)
                drawCircle(Color(0xFF33826F), 3.dp.toPx(), center)
                val baseline = center.y - 7.dp.toPx()
                val haloPaint = android.graphics.Paint(paint).apply {
                    color = Color.White.copy(alpha = .9f).toArgb()
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 3.dp.toPx()
                }
                drawContext.canvas.nativeCanvas.drawText(landmark.name, center.x + 7.dp.toPx(), baseline, haloPaint)
                drawContext.canvas.nativeCanvas.drawText(landmark.name, center.x + 7.dp.toPx(), baseline, paint)
            }
            val scalePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = Color(0xFF69757C).toArgb()
                textSize = 9.dp.toPx()
                textAlign = android.graphics.Paint.Align.CENTER
            }
            val scaleStart = Offset(18.dp.toPx(), size.height - 22.dp.toPx())
            val scaleEnd = Offset(scaleStart.x + 64.dp.toPx(), scaleStart.y)
            drawLine(Color(0xFF69757C), scaleStart, scaleEnd, strokeWidth = 2.dp.toPx())
            drawLine(Color(0xFF69757C), Offset(scaleStart.x, scaleStart.y - 4.dp.toPx()), Offset(scaleStart.x, scaleStart.y + 4.dp.toPx()), strokeWidth = 2.dp.toPx())
            drawLine(Color(0xFF69757C), Offset(scaleEnd.x, scaleEnd.y - 4.dp.toPx()), Offset(scaleEnd.x, scaleEnd.y + 4.dp.toPx()), strokeWidth = 2.dp.toPx())
            drawContext.canvas.nativeCanvas.drawText("100 m", (scaleStart.x + scaleEnd.x) / 2f, scaleStart.y - 8.dp.toPx(), scalePaint)
            val compassCenter = Offset(size.width - 30.dp.toPx(), 28.dp.toPx())
            drawCircle(Color.White.copy(alpha = .86f), 17.dp.toPx(), compassCenter)
            drawContext.canvas.nativeCanvas.drawText("N", compassCenter.x, compassCenter.y - 21.dp.toPx(), scalePaint)
            val north = Path().apply {
                moveTo(compassCenter.x, compassCenter.y - 12.dp.toPx())
                lineTo(compassCenter.x - 4.dp.toPx(), compassCenter.y + 4.dp.toPx())
                lineTo(compassCenter.x, compassCenter.y + 1.dp.toPx())
                lineTo(compassCenter.x + 4.dp.toPx(), compassCenter.y + 4.dp.toPx())
                close()
            }
            drawPath(north, Color(0xFFC95E59))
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
