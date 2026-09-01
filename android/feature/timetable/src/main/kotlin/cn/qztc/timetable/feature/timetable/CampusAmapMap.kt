package cn.qztc.timetable.feature.timetable

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcCorners
import org.json.JSONObject

/**
 * Renders the live AMap JS map inside the app. The page is only used when the app build has a
 * local Web API key; without one CampusRouteScreen keeps its deterministic vector fallback.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun CampusAmapMap(
    origin: CampusCoordinate,
    destination: CampusCoordinate,
    points: List<CampusPoint>,
    fallbackRoute: List<CampusCoordinate> = emptyList(),
    apiKey: String,
    securityJsCode: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = LocalQztcColors.current
    val page = remember(apiKey, securityJsCode, points, fallbackRoute) {
        buildAmapPage(apiKey, securityJsCode, points, fallbackRoute)
    }
    val originJson = remember(origin) { coordinateJson(origin) }
    val destinationJson = remember(destination) { coordinateJson(destination) }

    AndroidView(
        modifier = modifier
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(QztcCorners.content))
            .background(colors.appBg),
        factory = {
            WebView(context).apply {
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = false
                    cacheMode = WebSettings.LOAD_DEFAULT
                    allowFileAccess = false
                    allowContentAccess = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                }
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String) {
                        // AndroidView can update before the remote AMap script has loaded.
                        view.evaluateJavascript(
                            "window.setRouteOrigin && window.setRouteOrigin($originJson, $destinationJson);",
                            null,
                        )
                    }
                }
                loadDataWithBaseURL(
                    "https://qsschedule.local/",
                    page,
                    "text/html",
                    "UTF-8",
                    null,
                )
            }
        },
        update = { view ->
            view.evaluateJavascript(
                "window.setRouteOrigin && window.setRouteOrigin($originJson, $destinationJson);",
                null,
            )
        },
    )
}

private fun buildAmapPage(
    apiKey: String,
    securityJsCode: String,
    points: List<CampusPoint>,
    fallbackRoute: List<CampusCoordinate>,
): String {
    val securityConfig = if (securityJsCode.isBlank()) {
        ""
    } else {
        "window._AMapSecurityConfig = { securityJsCode: ${JSONObject.quote(securityJsCode)} };"
    }
    val pointJson = points.joinToString(",", prefix = "[", postfix = "]") { point ->
        "{name:${JSONObject.quote(point.name)},position:${coordinateJson(point.coordinate)}}"
    }
    val fallbackJson = fallbackRoute.joinToString(",", prefix = "[", postfix = "]", transform = ::coordinateJson)
    val scriptUrl = "https://webapi.amap.com/maps?v=2.0&key=${Uri.encode(apiKey)}&plugin=AMap.Walking,AMap.Scale,AMap.ToolBar,AMap.TileLayer.Traffic"
    return """
        <!doctype html>
        <html lang="zh-CN">
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no">
          <style>
            html, body, #map { width: 100%; height: 100%; margin: 0; overflow: hidden; }
            body { background: #eef6f1; }
          </style>
          <script>$securityConfig</script>
          <script src="$scriptUrl"></script>
        </head>
        <body>
          <div id="map"></div>
          <script>
            const campusPoints = $pointJson;
            const localFallbackPath = $fallbackJson;
            let map;
            let originMarker;
            let destinationMarker;
            let walking;
            let fallbackLine;
            let currentOrigin;
            let currentDestination;
            let campusMarkers = [];

            function markerLabel(point) {
              return new AMap.Marker({
                position: point.position,
                title: point.name,
                label: { content: point.name, direction: 'top', offset: new AMap.Pixel(0, -8) }
              });
            }

            function showFallbackPath() {
              if (fallbackLine) map.remove(fallbackLine);
              if (!localFallbackPath || localFallbackPath.length < 2) return;
              fallbackLine = new AMap.Polyline({
                path: localFallbackPath,
                strokeColor: '#3f8f7b',
                strokeWeight: 6,
                strokeOpacity: .88,
                lineJoin: 'round',
                lineCap: 'round'
              });
              map.add(fallbackLine);
            }

            function drawWalkingRoute() {
              if (walking) walking.clear();
              walking = new AMap.Walking({
                map: map,
                hideMarkers: true,
                isOutline: true,
                outlineColor: '#ffffff',
                autoFitView: false
              });
              walking.search(currentOrigin, currentDestination, function(status) {
                if (status !== 'complete') showFallbackPath();
                map.setFitView(campusMarkers.concat([originMarker, destinationMarker]), false, [34, 34, 34, 34]);
              });
            }

            function updateMarkers() {
              if (originMarker) map.remove(originMarker);
              if (destinationMarker) map.remove(destinationMarker);
              originMarker = new AMap.Marker({
                position: currentOrigin,
                title: '当前位置',
                content: '<div style="width:16px;height:16px;border-radius:50%;background:#3f8f7b;border:3px solid white;box-shadow:0 2px 8px #567;box-sizing:border-box"></div>',
                offset: new AMap.Pixel(-8, -8)
              });
              destinationMarker = new AMap.Marker({
                position: currentDestination,
                title: '上课地点',
                content: '<div style="width:18px;height:18px;border-radius:50% 50% 50% 0;background:#d65e64;border:3px solid white;transform:rotate(-45deg);box-shadow:0 2px 8px #567;box-sizing:border-box"></div>',
                offset: new AMap.Pixel(-9, -9)
              });
              map.add([originMarker, destinationMarker]);
            }

            window.setRouteOrigin = function(origin, destination) {
              currentOrigin = origin;
              currentDestination = destination;
              if (!map) return;
              updateMarkers();
              drawWalkingRoute();
            };

            AMapLoaderReady = function() {};
            map = new AMap.Map('map', {
              viewMode: '2D',
              zoom: 16.7,
              center: [118.6695, 24.8672],
              resizeEnable: true,
              mapStyle: 'amap://styles/whitesmoke'
            });
            map.addControl(new AMap.Scale({ position: 'LB' }));
            map.addControl(new AMap.ToolBar({ position: 'RB', liteStyle: true }));
            const traffic = new AMap.TileLayer.Traffic({ autoRefresh: true, interval: 180, zIndex: 8 });
            map.add(traffic);
            campusMarkers = campusPoints.map(markerLabel);
            map.add(campusMarkers);
            currentOrigin = campusPoints[0].position;
            currentDestination = campusPoints[0].position;
            updateMarkers();
            drawWalkingRoute();
          </script>
        </body>
        </html>
    """.trimIndent()
}

private fun coordinateJson(coordinate: CampusCoordinate): String =
    "[${coordinate.longitude},${coordinate.latitude}]"
