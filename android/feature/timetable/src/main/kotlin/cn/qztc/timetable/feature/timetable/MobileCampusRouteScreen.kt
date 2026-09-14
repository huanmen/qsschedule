package cn.qztc.timetable.feature.timetable

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.*
import android.location.*
import android.os.*
import android.view.Surface
import android.view.WindowManager
import android.webkit.*
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.Keep
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.webkit.WebViewAssetLoader
import cn.qztc.timetable.core.domain.model.ScheduleLocation
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcPageTopBar
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.ByteArrayInputStream

@Keep
internal class OfflineMapBridge(
    private val repository: OfflinePlaceRepository,
    private val locate: () -> Unit,
    private val importAction: () -> Unit,
    private val export: (String) -> Unit,
    private val navigate: (String, Double, Double) -> Unit,
    private val pick: (ScheduleLocation) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    @JavascriptInterface fun readEdits(): String = repository.readEdits()
    @JavascriptInterface fun writeEdits(text: String): String = runCatching { repository.saveEdits(text); "" }.getOrDefault("保存失败，原数据保留")
    @JavascriptInterface fun requestLocation() { main.post(locate) }
    @JavascriptInterface fun importEdits() { main.post(importAction) }
    @JavascriptInterface fun exportEdits(text: String) {
        if (runCatching { OfflinePlaceRepository.validate(text) }.isSuccess) main.post { export(text) }
    }
    @JavascriptInterface fun chooseLocation(text: String) {
        if (text.length > 4096) return
        runCatching {
            val p = JSONObject(text); val c = p.getJSONObject("coordinate")
            val lat = c.getDouble("lat"); val lng = c.getDouble("lng")
            require(lat in 24.860..24.878 && lng in 118.659..118.682)
            ScheduleLocation(p.optString("name").take(160), p.optString("placeId").takeIf { it.isNotBlank() }, lat, lng)
        }.onSuccess { point -> main.post { pick(point) } }
    }
    @JavascriptInterface fun openNavigation(name: String, latitude: Double, longitude: Double) {
        if (name.length <= 160 && latitude in 24.85..24.89 && longitude in 118.65..118.69) main.post { navigate(name,latitude,longitude) }
    }
}

@SuppressLint("SetJavaScriptEnabled", "MissingPermission")
@Composable
fun CampusRouteScreen(
    rawDestination: String, onBack: () -> Unit, onCoverBottomBar: (Boolean) -> Unit = {}, modifier: Modifier = Modifier,
    initialMode: String = "view", destinationLocation: ScheduleLocation? = null, onLocationPicked: (ScheduleLocation) -> Unit = {},
) {
    val context = LocalContext.current
    val colors = LocalQztcColors.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val repository = remember(context) { OfflinePlaceRepository(context) }
    var ready by remember { mutableStateOf(false) }
    var view by remember { mutableStateOf<WebView?>(null) }
    var pageReady by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var foreground by remember { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    var permission by remember { mutableStateOf(false) }
    var lastLocation by remember { mutableStateOf<Location?>(null) }
    var lastHeading by remember { mutableStateOf<Double?>(null) }
    var pendingExport by remember { mutableStateOf("") }
    val legacyAliases = remember(context) {
        val overrides = CampusAliasStore(context).loadOverrides()
        val catalog = CampusPlaceRepository.load(context)
        org.json.JSONArray().apply {
            for ((id, names) in overrides.aliases) catalog.point(id)?.let { put(JSONObject().put("name", it.name).put("aliases", org.json.JSONArray(names.toList()))) }
            for (extra in overrides.extras) put(JSONObject().put("name", extra.name).put("aliases", org.json.JSONArray(extra.aliases.toList())))
        }.toString()
    }
    val destination by rememberUpdatedState(rawDestination)
    val picked by rememberUpdatedState(onLocationPicked)
    val schedule = CampusScheduleOverlay.current
    fun call(script: String) { if(pageReady) view?.post { view?.evaluateJavascript("window.CampusApp && $script", null) } }
    fun status(text: String) { message = text; call("CampusApp.status(${JSONObject.quote(text)})") }
    fun sendLocation(location: Location) {
        val point = CampusAmapProjection.wgs84ToGcj02(CampusCoordinate(location.latitude, location.longitude))
        val payload=JSONObject().put("lat",point.latitude).put("lng",point.longitude).put("accuracy",location.accuracy.toDouble()).put("timestamp",location.time)
        call("CampusApp.setLocation($payload)")
    }
    LaunchedEffect(repository) {
        ready = repository.migrateWebStorage(context)
        if (!ready) message = "地图数据暂未读取成功，请返回重试，原编辑已保留"
    }
    DisposableEffect(owner) {
        fun refresh() { permission = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED }
        refresh()
        val observer = LifecycleEventObserver { _, event ->
            when(event) {
                Lifecycle.Event.ON_RESUME -> { refresh(); foreground = true; view?.onResume() }
                Lifecycle.Event.ON_PAUSE -> { foreground = false; view?.onPause() }
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        permission = result.values.any { it }
        if (!permission) status("未授予定位权限，可以手动选择起点")
    }
    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri != null) scope.launch {
            runCatching { withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val output = java.io.ByteArrayOutputStream(); val bytes = ByteArray(8192)
                    while(true) { val count=input.read(bytes); if(count<0) break; require(output.size()+count<=5*1024*1024); output.write(bytes,0,count) }
                    output.toString("UTF-8").removePrefix("\uFEFF")
                } ?: error("无法读取编辑文件")
            } }.onSuccess { call("CampusApp.importText(${JSONObject.quote(it)})") }.onFailure { status("导入失败，已有数据保留") }
        }
    }
    val exportFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if(uri != null) scope.launch {
            runCatching { withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)?.use { it.write(pendingExport.toByteArray()) } ?: error("无法写入") } }
                .onSuccess { status("编辑数据已导出") }.onFailure { status("导出失败") }
        }
    }
    BackHandler(onBack = onBack)
    DisposableEffect(Unit) {
        onCoverBottomBar(true)
        onDispose { onCoverBottomBar(false); view?.removeJavascriptInterface("CampusNative"); view?.destroy(); view=null }
    }
    DisposableEffect(permission,foreground) {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                val age = (SystemClock.elapsedRealtimeNanos()-location.elapsedRealtimeNanos)/1_000_000
                if(age !in 0..30_000) return
                val previous=lastLocation
                if(previous != null && location.elapsedRealtimeNanos < previous.elapsedRealtimeNanos) return
                if(previous != null && SystemClock.elapsedRealtimeNanos()-previous.elapsedRealtimeNanos < 15_000_000_000L && location.accuracy > maxOf(40f,previous.accuracy*2)) return
                lastLocation=location; sendLocation(location)
                if(lastHeading == null && location.hasBearing() && location.hasSpeed() && location.speed >= 1f) call("CampusApp.setHeading(${location.bearing})")
            }
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) { status("定位服务已关闭，可手动选择起点") }
            @Deprecated("Deprecated by Android") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        if(permission && foreground) {
            val providers=listOf(LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER).filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
            providers.forEach { provider -> runCatching {
                manager.getLastKnownLocation(provider)?.let(listener::onLocationChanged)
                manager.requestLocationUpdates(provider,1_000L,0f,listener,Looper.getMainLooper())
            } }
            if(providers.isEmpty()) status("请开启系统定位，或手动选择起点")
        }
        onDispose { runCatching { manager.removeUpdates(listener) } }
    }
    DisposableEffect(foreground) {
        val sensors=context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor=sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val matrix=FloatArray(9);val rotated=FloatArray(9);val orientation=FloatArray(3)
        var lastSent=0L
        val listener=object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if(event.accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE) { lastHeading=null;call("CampusApp.setHeading(null)");return }
                val now=SystemClock.elapsedRealtime();if(now-lastSent<100) return;lastSent=now
                SensorManager.getRotationMatrixFromVector(matrix,event.values)
                @Suppress("DEPRECATION") val rotation=(context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.rotation
                val axes=when(rotation) {
                    Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                SensorManager.remapCoordinateSystem(matrix,axes.first,axes.second,rotated)
                SensorManager.getOrientation(rotated,orientation)
                val declination=lastLocation?.let { GeomagneticField(it.latitude.toFloat(),it.longitude.toFloat(),it.altitude.toFloat(),it.time).declination } ?: 0f
                lastHeading=(Math.toDegrees(orientation[0].toDouble())+declination+360)%360
                call("CampusApp.setHeading($lastHeading)")
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if(foreground && sensor != null) sensors.registerListener(listener,sensor,SensorManager.SENSOR_DELAY_UI)
        onDispose { sensors.unregisterListener(listener) }
    }
    LaunchedEffect(pageReady,schedule,foreground) {
        if(!pageReady || !foreground) return@LaunchedEffect
        while(isActive) {
            val overlays=withContext(Dispatchers.Default) { CampusScheduleOverlay.markers(schedule,repository.places()) }
            call("CampusApp.setScheduleMarkers($overlays)"); delay(30_000)
        }
    }
    Column(modifier.fillMaxSize().background(colors.solid).imePadding()) {
        QztcPageTopBar(title = when(initialMode) { "edit" -> "地图编辑设置"; "pick" -> "选择地点"; else -> "校园地图" }, onBack = onBack)
        if(!ready && message.isNotBlank()) Text(message)
        if(ready) AndroidView(modifier=Modifier.weight(1f),factory={ ctx ->
            val loader=WebViewAssetLoader.Builder().addPathHandler("/assets/",WebViewAssetLoader.AssetsPathHandler(ctx)).build()
            WebView(ctx).apply {
                view=this
                settings.javaScriptEnabled=true;settings.domStorageEnabled=true
                settings.allowFileAccess=false;settings.allowContentAccess=false;settings.blockNetworkLoads=true
                addJavascriptInterface(OfflineMapBridge(repository,
                    locate={ if(permission) { lastLocation?.let(::sendLocation); status("") } else permissions.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)) },
                    importAction={ importFile.launch(arrayOf("application/json","text/plain")) },
                    export={ pendingExport=it;exportFile.launch("泉师地图-地点编辑.json") },
                    navigate={ name,lat,lng ->
                        val coordinate=CampusAmapProjection.gcj02ToWgs84(CampusCoordinate(lat,lng))
                        runCatching { openCampusExternalNavigation(ctx,lastLocation?.let { CampusCoordinate(it.latitude,it.longitude) },CampusPoint("offline-destination",name,coordinate)) }.onFailure { status("无法打开外部地图") }
                    },pick={ picked(it) }),"CampusNative")
                webViewClient=object : WebViewClient() {
                    override fun shouldInterceptRequest(view: WebView,request: WebResourceRequest): WebResourceResponse {
                        if(OfflineMapPolicy.allows(request.url.toString())) loader.shouldInterceptRequest(request.url)?.let { response ->
                            if(request.url.path?.endsWith(".webp")==true) response.mimeType="image/webp"
                            return response
                        }
                        return WebResourceResponse("text/plain","UTF-8",404,"Not Found",emptyMap(),ByteArrayInputStream(ByteArray(0)))
                    }
                    override fun shouldOverrideUrlLoading(view: WebView,request: WebResourceRequest)=!OfflineMapPolicy.allows(request.url.toString())
                    override fun onPageFinished(view: WebView,url: String) {
                        if(url != OfflineMapPolicy.START) return
                        pageReady=true;call("CampusApp.setMode(${JSONObject.quote(initialMode)})")
                        call("CampusApp.setAliases($legacyAliases)")
                        fun hex(color: androidx.compose.ui.graphics.Color) = "#%06x".format(color.toArgb() and 0xffffff)
                        val theme=JSONObject().put("accent",hex(colors.accent)).put("ink",hex(colors.ink))
                            .put("muted",hex(colors.mut)).put("surface",hex(colors.solid)).put("on-accent",hex(colors.onAccent))
                        call("CampusApp.setTheme($theme)")
                        // The mobile map owns the calibrated coordinates. For a room such as
                        // "朝阳409", pass the text through and let its catalog resolve the
                        // building instead of injecting the older native catalog coordinate.
                        val binding=destinationLocation?.takeIf { !it.placeId.isNullOrBlank() || it.latitude != null }
                        if(binding != null) {
                            val p=JSONObject().put("name",binding.name).put("placeId",binding.placeId)
                            if(binding.latitude != null) p.put("coordinate",JSONObject().put("lat",binding.latitude).put("lng",binding.longitude))
                            call("CampusApp.setDestination($p)")
                        } else call("CampusApp.setDestination(${JSONObject.quote(destination)})")
                        lastLocation?.let(::sendLocation);call("CampusApp.setHeading($lastHeading)")
                    }
                    override fun onReceivedError(view: WebView,request: WebResourceRequest,error: WebResourceError) {
                        if(request.isForMainFrame) status("地图加载失败，请返回重试")
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                        if (message.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                            status("地图脚本错误：${message.message().take(140)}")
                        }
                        return true
                    }
                }
                loadUrl(OfflineMapPolicy.START)
            }
        })
    }
}
