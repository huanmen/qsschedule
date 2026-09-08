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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.pow
import kotlin.math.roundToInt
import cn.qztc.timetable.core.ui.glass.GlassRole
import cn.qztc.timetable.core.ui.glass.GlassSurface
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcCorners
import cn.qztc.timetable.core.ui.theme.QztcSpacing
import cn.qztc.timetable.core.ui.theme.QztcTypography

@SuppressLint("MissingPermission")
@Composable
fun CampusRouteScreen(
    rawDestination: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = LocalQztcColors.current
    val placeCatalog = remember(context) { CampusPlaceRepository.load(context) }
    var destination by remember(rawDestination, placeCatalog) {
        mutableStateOf(
        placeCatalog.resolve(rawDestination)
        )
    }
    var searchQuery by remember(rawDestination) { mutableStateOf(rawDestination) }
    var searchRequestedQuery by remember { mutableStateOf<String?>(null) }
    var searchResults by remember { mutableStateOf<List<CampusSearchResult>>(emptyList()) }
    var searchLoading by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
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
            ?.takeIf(::isCampusCoordinate)
    }

    LaunchedEffect(hasPermission) { readLastLocation() }
    DisposableEffect(hasPermission) {
        if (!hasPermission) return@DisposableEffect onDispose { }
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                currentLocation = CampusCoordinate(location.latitude, location.longitude)
                    .takeIf(::isCampusCoordinate)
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

    val currentPoint = currentLocation?.let(placeCatalog::nearest)
    val entrance = placeCatalog.point("qnu-main-entrance")
    val originCoordinate = currentLocation ?: entrance?.coordinate
    val originLabel = if (currentLocation != null) "当前位置" else entrance?.name ?: "校门"
    val selectedDestination = destination
    var route by remember(selectedDestination) { mutableStateOf<CampusMapRoute?>(null) }
    var routeLoading by remember(selectedDestination) { mutableStateOf(false) }
    var routeError by remember(selectedDestination) { mutableStateOf<String?>(null) }
    val routeApi = remember { CampusMapApi() }

    LaunchedEffect(searchRequestedQuery) {
        val query = searchRequestedQuery?.trim().orEmpty()
        if (query.isBlank()) return@LaunchedEffect
        searchLoading = true
        searchError = null
        try {
            searchResults = routeApi.searchPlaces(query)
            if (searchResults.isEmpty()) searchError = "校园范围内没有找到相关地点"
        } catch (error: CampusMapApiException) {
            searchResults = emptyList()
            searchError = error.message ?: "地点搜索暂时不可用"
        } finally {
            searchLoading = false
        }
    }

    LaunchedEffect(originCoordinate, selectedDestination) {
        route = null
        routeError = null
        if (originCoordinate == null || selectedDestination == null) return@LaunchedEffect
        routeLoading = true
        try {
            route = routeApi.walkingRoute(originCoordinate, selectedDestination.coordinate)
        } catch (error: CampusMapApiException) {
            routeError = error.message ?: "高德路线暂时无法获取"
        } finally {
            routeLoading = false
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
                Text(selectedDestination?.name ?: "未收录地点", style = QztcTypography.meta, color = colors.mut)
            }
            IconButton(
                onClick = {
                    if (hasPermission) readLastLocation() else permissionLauncher.launch(locationPermissions)
                },
            ) {
                Icon(Icons.Outlined.MyLocation, contentDescription = "使用当前位置", tint = colors.accent)
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = QztcSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(QztcSpacing.sm),
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("搜索校内建筑、教室或地点") },
            )
            IconButton(
                onClick = { searchRequestedQuery = searchQuery },
                enabled = searchQuery.isNotBlank() && !searchLoading,
            ) {
                if (searchLoading) {
                    CircularProgressIndicator(Modifier.width(22.dp).height(22.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.Search, contentDescription = "搜索地点", tint = colors.accent)
                }
            }
        }
        if (searchLoading || searchError != null || searchResults.isNotEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = QztcSpacing.lg, vertical = QztcSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                searchError?.let { Text(it, style = QztcTypography.meta, color = colors.mut) }
                searchResults.take(6).forEach { result ->
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            destination = result.point()
                            searchQuery = result.name
                            searchResults = emptyList()
                            searchError = null
                        }.padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(result.name, style = QztcTypography.body, color = colors.ink)
                            if (result.address.isNotBlank()) Text(result.address, style = QztcTypography.meta, color = colors.mut)
                        }
                        Text("校园内", style = QztcTypography.meta, color = colors.accent)
                    }
                }
            }
        }

        if (selectedDestination == null) {
            GlassSurface(GlassRole.CONTENT, Modifier.fillMaxWidth().padding(QztcSpacing.lg)) {
                Column(Modifier.padding(QztcSpacing.lg), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("暂未收录这个校内地点", style = QztcTypography.courseTitle, color = colors.ink)
                    Text("已保留原始地点“$rawDestination”。请使用上方搜索框选择校内地点。", style = QztcTypography.body, color = colors.mut)
                }
            }
        } else {
            val mapOrigin = originCoordinate ?: selectedDestination.coordinate
            val mapCenter = CampusCoordinate(
                (mapOrigin.latitude + selectedDestination.coordinate.latitude) / 2.0,
                (mapOrigin.longitude + selectedDestination.coordinate.longitude) / 2.0,
            )
            CampusAmapView(
                api = routeApi,
                initialCenter = mapCenter,
                route = currentRoute?.points.orEmpty(),
                current = currentLocation ?: mapOrigin,
                destination = selectedDestination,
                modifier = Modifier.fillMaxWidth().padding(horizontal = QztcSpacing.lg),
            )
            GlassSurface(GlassRole.CONTENT, Modifier.fillMaxWidth().padding(QztcSpacing.lg)) {
                Column(Modifier.padding(QztcSpacing.lg), verticalArrangement = Arrangement.spacedBy(QztcSpacing.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.NearMe, contentDescription = null, tint = colors.accent)
                        Spacer(Modifier.width(QztcSpacing.sm))
                        Text("步行路线", style = QztcTypography.courseTitle, color = colors.ink)
                    }
                    Text(
                        when {
                            routeLoading -> "正在请求高德步行路线"
                            routeError != null -> routeError!!
                            currentRoute == null -> "暂未获取路线"
                            else -> "$originLabel → ${selectedDestination.name} · 约 ${currentRoute.distanceMeters} 米"
                        },
                        style = QztcTypography.body,
                        color = colors.ink,
                    )
                    Text(
                        if (currentPoint == null) "未取得校内定位，当前以东海校区主入口为起点。"
                        else "路线由服务器调用高德生成，坐标仅用于本次请求。",
                        style = QztcTypography.meta,
                        color = colors.mut,
                    )
                    Button(
                        onClick = {
                            if (!openCampusExternalNavigation(context, originCoordinate, selectedDestination)) {
                                routeError = "当前设备没有可用的地图软件或浏览器"
                            }
                        },
                        enabled = !routeLoading,
                    ) {
                        Text("地图软件导航")
                    }
                    Text(
                        "地图由高德地图服务提供 · 仅显示东海校区范围",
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
private fun CampusAmapView(
    api: CampusMapApi,
    initialCenter: CampusCoordinate,
    route: List<CampusCoordinate>,
    current: CampusCoordinate,
    destination: CampusPoint,
    modifier: Modifier,
) {
    val colors = LocalQztcColors.current
    val density = LocalDensity.current
    val bounds = remember {
        CampusMapBounds(24.8642, 118.6590, 24.8782, 118.6765)
    }
    var zoom by remember(initialCenter, destination.id) { mutableStateOf(16) }
    var center by remember(initialCenter, destination.id) { mutableStateOf(initialCenter) }
    var bitmap by remember(initialCenter, destination.id) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var mapLoading by remember(initialCenter, destination.id) { mutableStateOf(false) }
    var mapError by remember(initialCenter, destination.id) { mutableStateOf<String?>(null) }

    BoxWithConstraints(
        modifier.aspectRatio(1f).clip(RoundedCornerShape(QztcCorners.content)),
    ) {
        val widthPx = with(density) { maxWidth.roundToPx() }.coerceIn(300, 900)
        val centerForRequest = clampCampusCenter(center, zoom, widthPx, bounds)
        LaunchedEffect(centerForRequest, zoom, widthPx) {
            center = centerForRequest
            mapLoading = true
            mapError = null
            try {
                bitmap = api.staticMap(centerForRequest, zoom, widthPx, widthPx)
            } catch (error: CampusMapApiException) {
                bitmap = null
                mapError = error.message ?: "高德地图暂时无法加载"
            } finally {
                mapLoading = false
            }
        }

        val transformState = rememberTransformableState { zoomChange, panChange, _ ->
            val nextZoom = (zoom + kotlin.math.log2(zoomChange.toDouble())).roundToInt().coerceIn(12, 17)
            val pixelsPerLongitude = CampusAmapProjection.pixelsPerLongitude(nextZoom)
            val pixelsPerLatitude = CampusAmapProjection.pixelsPerLatitude(center.latitude, nextZoom)
            center = clampCampusCenter(
                CampusCoordinate(
                    center.latitude + panChange.y / pixelsPerLatitude,
                    center.longitude - panChange.x / pixelsPerLongitude,
                ),
                nextZoom,
                widthPx,
                bounds,
            )
            zoom = nextZoom
        }

        Box(
            Modifier.fillMaxSize().background(Color(0xFFE9EEF0)).transformable(transformState),
        ) {
            bitmap?.let { image ->
                Image(
                    bitmap = image.asImageBitmap(),
                    contentDescription = "高德校园地图",
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Canvas(Modifier.fillMaxSize()) {
                fun screenPoint(point: CampusCoordinate): Offset {
                    val centerGcj = CampusAmapProjection.wgs84ToGcj02(center)
                    val pointGcj = CampusAmapProjection.wgs84ToGcj02(point)
                    val worldSize = 256.0 * 2.0.pow(zoom.toDouble())
                    val x = size.width / 2f + ((pointGcj.longitude - centerGcj.longitude) * worldSize / 360.0).toFloat()
                    val y = size.height / 2f + ((CampusAmapProjection.mercatorY(pointGcj.latitude) - CampusAmapProjection.mercatorY(centerGcj.latitude)) * worldSize).toFloat()
                    return Offset(x, y)
                }

                if (route.size >= 2) {
                    val routePath = Path().apply {
                        route.forEachIndexed { index, point ->
                            val position = screenPoint(point)
                            if (index == 0) moveTo(position.x, position.y) else lineTo(position.x, position.y)
                        }
                    }
                    drawPath(routePath, Color.White.copy(alpha = .96f), style = Stroke(10.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                    drawPath(routePath, Color(0xFF287FE0), style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                }

                val markerPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color(0xFF243238).toArgb()
                    textSize = 11.dp.toPx()
                }
                fun drawMarker(point: CampusCoordinate, color: Color, label: String) {
                    val position = screenPoint(point)
                    drawCircle(Color.White.copy(alpha = .96f), 14.dp.toPx(), position)
                    drawCircle(color, 10.dp.toPx(), position)
                    drawCircle(Color.White, 4.dp.toPx(), position)
                    drawContext.canvas.nativeCanvas.drawText(label, position.x + 18.dp.toPx(), position.y + 4.dp.toPx(), markerPaint)
                }
                drawMarker(current, colors.accent, "当前位置")
                drawMarker(destination.coordinate, colors.danger, destination.name)
            }

            if (mapLoading) {
                CircularProgressIndicator(
                    Modifier.align(Alignment.Center).width(32.dp).height(32.dp),
                    color = colors.accent,
                    strokeWidth = 3.dp,
                )
            }
            mapError?.let { message ->
                Text(
                    message,
                    style = QztcTypography.meta,
                    color = colors.ink,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 14.dp).background(Color.White.copy(alpha = .92f)).padding(10.dp),
                )
            }
            Row(
                Modifier.align(Alignment.BottomEnd).padding(10.dp).background(Color.White.copy(alpha = .92f), RoundedCornerShape(8.dp)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        val nextZoom = (zoom + 1).coerceAtMost(17)
                        zoom = nextZoom
                        center = clampCampusCenter(center, nextZoom, widthPx, bounds)
                    },
                    enabled = zoom < 17,
                ) { Icon(Icons.Outlined.Add, contentDescription = "放大地图", tint = colors.ink) }
                Text("${zoom}级", style = QztcTypography.meta, color = colors.ink)
                IconButton(
                    onClick = {
                        val nextZoom = (zoom - 1).coerceAtLeast(12)
                        zoom = nextZoom
                        center = clampCampusCenter(center, nextZoom, widthPx, bounds)
                    },
                    enabled = zoom > 12,
                ) { Icon(Icons.Outlined.Remove, contentDescription = "缩小地图", tint = colors.ink) }
            }
        }
    }
}

private fun clampCampusCenter(
    candidate: CampusCoordinate,
    zoom: Int,
    widthPx: Int,
    bounds: CampusMapBounds,
): CampusCoordinate {
    val lonSpan = widthPx / CampusAmapProjection.pixelsPerLongitude(zoom)
    val latSpan = widthPx / CampusAmapProjection.pixelsPerLatitude(candidate.latitude, zoom)
    val minLongitude = if (lonSpan >= bounds.maxLongitude - bounds.minLongitude) (bounds.minLongitude + bounds.maxLongitude) / 2 else bounds.minLongitude + lonSpan / 2
    val maxLongitude = if (lonSpan >= bounds.maxLongitude - bounds.minLongitude) minLongitude else bounds.maxLongitude - lonSpan / 2
    val minLatitude = if (latSpan >= bounds.maxLatitude - bounds.minLatitude) (bounds.minLatitude + bounds.maxLatitude) / 2 else bounds.minLatitude + latSpan / 2
    val maxLatitude = if (latSpan >= bounds.maxLatitude - bounds.minLatitude) minLatitude else bounds.maxLatitude - latSpan / 2
    return CampusCoordinate(
        candidate.latitude.coerceIn(minLatitude, maxLatitude),
        candidate.longitude.coerceIn(minLongitude, maxLongitude),
    )
}

private fun isCampusCoordinate(point: CampusCoordinate): Boolean =
    point.latitude in 24.8642..24.8782 && point.longitude in 118.6590..118.6765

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
            if (zoom >= 1.35f) {
                dataset.features
                    .filter {
                        it.kind == "road" &&
                            it.name.isNotBlank() &&
                            (zoom >= 1.75f || it.subtype in setOf("primary", "secondary"))
                    }
                    .distinctBy { it.name }
                    .take(if (zoom >= 1.75f) 14 else 6)
                    .forEach { feature ->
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
            }
            if (zoom >= 1.65f) {
                dataset.features
                    .filter { it.kind == "building" && it.name.isNotBlank() }
                    .take(if (zoom >= 2.25f) 36 else 12)
                    .forEach { feature ->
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
            if (zoom >= 1.45f) {
                dataset.features
                    .filter {
                        it.name.isNotBlank() && it.kind in setOf("water", "green", "sport", "parking", "poi-area")
                    }
                    .take(if (zoom >= 2.1f) 16 else 6)
                    .forEach { feature ->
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
            if (zoom >= 1.75f) {
                dataset.features
                    .filter { it.kind == "poi" && it.name.isNotBlank() }
                    .take(if (zoom >= 2.25f) 14 else 6)
                    .forEach { feature ->
                        drawContext.canvas.nativeCanvas.drawText(
                            feature.name,
                            mapOffset(feature.points.first()).x,
                            mapOffset(feature.points.first()).y,
                            paint,
                        )
                    }
            }
            if (zoom >= 1.45f) {
                landmarks
                    .filter { it.id != destination.id }
                    .sortedBy { CampusRouteGraph.distanceMeters(it.coordinate, destination.coordinate) }
                    .take(if (zoom >= 2.2f) 20 else 6)
                    .forEach { landmark ->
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
