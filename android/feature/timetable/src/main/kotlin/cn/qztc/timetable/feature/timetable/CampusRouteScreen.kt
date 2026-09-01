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

@SuppressLint("MissingPermission")
@Composable
fun CampusRouteScreen(
    rawDestination: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    amapWebKey: String = "",
    amapSecurityJsCode: String = "",
) {
    val context = LocalContext.current
    val colors = LocalQztcColors.current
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
    val route = destination?.let { CampusRouteGraph.route(origin, it) }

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
                    Text("已保留原始地点“$rawDestination”，可以返回后使用外部地图搜索。", style = QztcTypography.body, color = colors.mut)
                }
            }
        } else {
            val mapModifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = QztcSpacing.lg)
                .aspectRatio(campusMapAspectRatio)
            if (amapWebKey.isNotBlank()) {
                CampusAmapMap(
                    origin = origin.coordinate,
                    destination = destination.coordinate,
                    points = CampusRouteGraph.points,
                    fallbackRoute = route?.points?.map(CampusPoint::coordinate).orEmpty(),
                    apiKey = amapWebKey,
                    securityJsCode = amapSecurityJsCode,
                    modifier = mapModifier,
                )
            } else {
                CampusMapCanvas(
                    route = route,
                    current = currentPoint,
                    destination = destination,
                    modifier = mapModifier,
                )
            }
            GlassSurface(GlassRole.CONTENT, Modifier.fillMaxWidth().padding(QztcSpacing.lg)) {
                Column(Modifier.padding(QztcSpacing.lg), verticalArrangement = Arrangement.spacedBy(QztcSpacing.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.NearMe, contentDescription = null, tint = colors.accent)
                        Spacer(Modifier.width(QztcSpacing.sm))
                        Text("步行路线", style = QztcTypography.courseTitle, color = colors.ink)
                    }
                    Text(
                        if (route == null) "暂时无法生成路线，请确认地点仍在东海校区范围内。"
                        else "${origin.name} → ${destination.name} · 约 ${route.distanceMeters} 米",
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
                        if (amapWebKey.isNotBlank()) {
                            "高德动态底图与步行路线按联网道路数据更新；无网络时会回退到本地校园路网。"
                        } else {
                            "当前未配置高德地图 Key，显示本地校园路网示意；配置后可使用动态底图和实时路线。"
                        },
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
    route: CampusRoute?,
    current: CampusPoint?,
    destination: CampusPoint,
    modifier: Modifier,
) {
    val colors = LocalQztcColors.current
    val all = CampusRouteGraph.points
    val minLat = all.minOf { it.coordinate.latitude }
    val maxLat = all.maxOf { it.coordinate.latitude }
    val minLon = all.minOf { it.coordinate.longitude }
    val maxLon = all.maxOf { it.coordinate.longitude }
    val routeIds = route?.points?.map(CampusPoint::id)?.toSet().orEmpty()
    Box(modifier) {
        Canvas(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(QztcCorners.content)),
        ) {
            drawRoundRect(
                color = colors.appBg,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()),
            )
            drawRoundRect(
                color = Color(0xFFDAECDD).copy(alpha = if (colors.isDark) .16f else .62f),
                topLeft = Offset(size.width * .04f, size.height * .05f),
                size = androidx.compose.ui.geometry.Size(size.width * .92f, size.height * .90f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(18.dp.toPx()),
            )
            fun pointOffset(point: CampusPoint): Offset {
                val graphX = ((point.coordinate.longitude - minLon) / (maxLon - minLon)).toFloat()
                val graphY = (1f - (point.coordinate.latitude - minLat) / (maxLat - minLat)).toFloat()
                val x = .08f + graphX * .84f
                val y = .08f + graphY * .84f
                return Offset(
                    24.dp.toPx() + x * (size.width - 48.dp.toPx()),
                    24.dp.toPx() + y * (size.height - 48.dp.toPx()),
                )
            }
            CampusRouteGraph.connections.forEach { (a, b) ->
                drawLine(
                    colors.line2.copy(alpha = .78f),
                    pointOffset(CampusRouteGraph.point(a)),
                    pointOffset(CampusRouteGraph.point(b)),
                    3.dp.toPx(),
                    StrokeCap.Round,
                )
            }
            route?.points?.zipWithNext()?.forEach { (a, b) ->
                drawLine(colors.accent.copy(alpha = .92f), pointOffset(a), pointOffset(b), 5.dp.toPx(), StrokeCap.Round)
            }
            val paint = android.graphics.Paint().apply {
                color = colors.ink.toArgb()
                textSize = 10.5.dp.toPx()
                isAntiAlias = true
            }
            val labelBackgroundPaint = android.graphics.Paint().apply {
                color = colors.solid.copy(alpha = .88f).toArgb()
                isAntiAlias = true
            }
            all.forEach { point ->
                val center = pointOffset(point)
                val isRoute = point.id in routeIds
                drawRoundRect(
                    color = when {
                        point.id == destination.id -> colors.dangerSoft
                        point == current -> colors.accentSoft
                        else -> colors.solid.copy(alpha = .88f)
                    },
                    topLeft = center - Offset(10.dp.toPx(), 7.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(20.dp.toPx(), 14.dp.toPx()),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(5.dp.toPx()),
                )
                drawCircle(
                    when {
                        point.id == destination.id -> colors.danger
                        point == current -> colors.accent
                        else -> colors.solid.copy(alpha = .94f)
                    },
                    7.dp.toPx(),
                    center,
                )
                drawCircle(if (isRoute) colors.accent else colors.line2, 7.dp.toPx(), center, style = Stroke(width = 2.dp.toPx()))
            }

            val labelPaddingX = 5.dp.toPx()
            val labelHeight = 19.dp.toPx()
            val labelGap = 9.dp.toPx()
            val mapInset = 4.dp.toPx()
            val labelRadius = 6.dp.toPx()
            val placedLabels = mutableListOf<android.graphics.RectF>()
            val pointCenters = all.associateWith(::pointOffset)

            fun fitInsideMap(rect: android.graphics.RectF): android.graphics.RectF {
                val fitted = android.graphics.RectF(rect)
                if (fitted.left < mapInset) fitted.offset(mapInset - fitted.left, 0f)
                if (fitted.right > size.width - mapInset) fitted.offset(size.width - mapInset - fitted.right, 0f)
                if (fitted.top < mapInset) fitted.offset(0f, mapInset - fitted.top)
                if (fitted.bottom > size.height - mapInset) fitted.offset(0f, size.height - mapInset - fitted.bottom)
                return fitted
            }

            fun overlapsNode(rect: android.graphics.RectF, owner: CampusPoint): Boolean =
                pointCenters.any { (point, center) ->
                    point != owner && rect.contains(center.x, center.y)
                }

            all.sortedByDescending { point ->
                when {
                    point.id == destination.id -> 3
                    point == current -> 2
                    point.id in routeIds -> 1
                    else -> 0
                }
            }.forEach { point ->
                val center = pointCenters.getValue(point)
                val labelWidth = paint.measureText(point.name) + labelPaddingX * 2
                val candidates = listOf(
                    android.graphics.RectF(center.x + labelGap, center.y - labelHeight / 2, center.x + labelGap + labelWidth, center.y + labelHeight / 2),
                    android.graphics.RectF(center.x - labelGap - labelWidth, center.y - labelHeight / 2, center.x - labelGap, center.y + labelHeight / 2),
                    android.graphics.RectF(center.x - labelWidth / 2, center.y - labelGap - labelHeight, center.x + labelWidth / 2, center.y - labelGap),
                    android.graphics.RectF(center.x - labelWidth / 2, center.y + labelGap, center.x + labelWidth / 2, center.y + labelGap + labelHeight),
                ).map(::fitInsideMap)
                val labelRect = candidates.firstOrNull { candidate ->
                    placedLabels.none { android.graphics.RectF.intersects(it, candidate) } && !overlapsNode(candidate, point)
                } ?: candidates.minBy { candidate ->
                    placedLabels.count { android.graphics.RectF.intersects(it, candidate) } +
                        if (overlapsNode(candidate, point)) 2 else 0
                }
                drawContext.canvas.nativeCanvas.drawRoundRect(labelRect, labelRadius, labelRadius, labelBackgroundPaint)
                val baseline = labelRect.centerY() - (paint.ascent() + paint.descent()) / 2f
                drawContext.canvas.nativeCanvas.drawText(point.name, labelRect.left + labelPaddingX, baseline, paint)
                placedLabels += labelRect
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
