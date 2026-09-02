package cn.qztc.timetable.qnu

import android.graphics.Bitmap
import android.graphics.Canvas
import android.annotation.SuppressLint
import android.content.pm.ApplicationInfo
import android.net.http.SslError
import android.view.View
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import cn.qztc.timetable.core.domain.imports.ImportedTimetable
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcSpacing
import cn.qztc.timetable.core.ui.theme.QztcTypography
import cn.qztc.timetable.integration.qnu.android.HttpsQnuPageFetcher
import cn.qztc.timetable.integration.qnu.android.QnuAcquisitionCoordinator
import cn.qztc.timetable.integration.qnu.android.QnuAcquisitionResult
import cn.qztc.timetable.integration.qnu.android.QnuEndpointPolicy
import cn.qztc.timetable.integration.qnu.android.QnuSessionCaptureResult
import cn.qztc.timetable.integration.qnu.android.QnuSessionSnapshot
import cn.qztc.timetable.integration.qnu.android.QnuSessionStore
import cn.qztc.timetable.integration.qnu.android.QnuWebSessionCapture
import cn.qztc.timetable.snapshot.SnapshotStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.json.JSONTokener
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * 前台教务登录与首次导入页面。WebView 只负责学校网页交互，解析和持久化由原生层完成。
 * 页面外跳被限制在泉师教务和统一身份认证域名内。用户已授权的课表 Cookie 可加密保留在本机，
 * 仅用于后续受限同步，绝不写入数据库、日志或导出文件。
 */
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun QnuImportScreen(
    savedCredentials: QnuSavedCredentials?,
    onBack: () -> Unit,
    onImported: (ImportedTimetable) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = LocalQztcColors.current
    val scope = rememberCoroutineScope()
    val capture = remember { QnuWebSessionCapture() }
    val sessionStore = remember(context) { QnuSessionStore(context) }
    val coordinator = remember { QnuAcquisitionCoordinator(HttpsQnuPageFetcher()) }
    val snapshotStore = remember(context) { SnapshotStore(context) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(QnuEndpointPolicy.INITIAL_WEBVIEW_URL) }
    var status by remember { mutableStateOf("正在打开泉师教务系统…") }
    var sessionToAcquire by remember { mutableStateOf<QnuSessionSnapshot?>(null) }
    var capturedSession by remember { mutableStateOf<QnuSessionSnapshot?>(null) }
    var importStarted by remember { mutableStateOf(false) }
    var semesterCatalog by remember { mutableStateOf<QnuSchoolSemesterCatalog?>(null) }
    var selectedSemester by remember { mutableStateOf<QnuSchoolSemester?>(null) }
    var pendingSemester by remember { mutableStateOf<QnuSchoolSemester?>(null) }
    var showSemesterPicker by remember { mutableStateOf(false) }
    var semesterPickerOffered by remember { mutableStateOf(false) }
    var vpnLaunchAttempted by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, vpnLaunchAttempted) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && vpnLaunchAttempted) {
                vpnLaunchAttempted = false
                webView?.reload()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                stopLoading()
                clearHistory()
                webViewClient = WebViewClient()
                removeAllViews()
                destroy()
            }
        }
    }

    DisposableEffect(sessionToAcquire) {
        val session = sessionToAcquire ?: return@DisposableEffect onDispose { }
        importStarted = true
        status = "已找到课表，正在读取并解析…"
        val job = scope.launch {
            val semesterId = selectedSemester?.semesterId
            if (semesterId == null) {
                importStarted = false
                status = "无法确认课表所属学期，请重新选择"
                showSemesterPicker = semesterCatalog != null
                sessionToAcquire = null
                return@launch
            }
            when (val result = coordinator.acquire(session, semesterId)) {
                is QnuAcquisitionResult.Ready -> {
                    status = "课表解析完成，正在写入本机…"
                    onImported(result.timetable)
                }
                QnuAcquisitionResult.ReauthenticationRequired -> {
                    importStarted = false
                    status = "登录会话已失效，请在页面中重新登录后再试"
                }
                is QnuAcquisitionResult.Failed -> {
                    importStarted = false
                    status = when {
                        result.reason == cn.qztc.timetable.integration.qnu.android.QnuAcquisitionFailure.EMPTY_TIMETABLE -> {
                            showSemesterPicker = semesterCatalog != null
                            "${selectedSemester?.label.orEmpty()}没有可导入课程，请选择其他学期"
                        }
                        result.fetchFailure != null -> "读取课表失败：${result.fetchFailure}"
                        else -> "课表页面结构无法识别，请确认已打开个人课表"
                    }
                }
            }
            sessionToAcquire = null
        }
        onDispose { job.cancel() }
    }

    // The web page owns its own login history. App back should leave the import flow instead of
    // replaying an earlier login page, especially when this screen was opened from Sync Center.
    fun goBackWithinImport() = onBack()

    BackHandler(enabled = !importStarted, onBack = ::goBackWithinImport)

    Column(modifier.fillMaxSize().background(colors.solid2)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = QztcSpacing.sm, vertical = QztcSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = ::goBackWithinImport, enabled = !importStarted) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = colors.ink)
            }
            Column(Modifier.weight(1f)) {
                Text("教务导入", style = QztcTypography.pageTitle, color = colors.ink)
                Text(status, style = QztcTypography.meta, color = colors.mut, maxLines = 2)
            }
            IconButton(
                onClick = { showSemesterPicker = true },
                enabled = !importStarted && semesterCatalog != null,
            ) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = "选择导入学期", tint = colors.ink)
            }
            IconButton(
                onClick = {
                    val view = webView ?: return@IconButton
                    if (!QnuEndpointPolicy.isTimetableUrl(currentUrl) || view.width <= 0 || view.height <= 0) {
                        status = "请先打开个人课表页面再截图"
                        return@IconButton
                    }
                    scope.launch {
                        runCatching {
                            val bitmap = captureFullWebPage(view)
                            withContext(Dispatchers.IO) { snapshotStore.saveWebPage(bitmap) }
                        }.onSuccess {
                            status = "已保存完整课表截图，可在数据与快照中放大查看"
                        }.onFailure { error ->
                            status = error.message ?: "截图保存失败"
                        }
                    }
                },
                enabled = !importStarted && QnuEndpointPolicy.isTimetableUrl(currentUrl),
            ) {
                Icon(Icons.Outlined.CameraAlt, contentDescription = "保存教务课表截图", tint = colors.ink)
            }
            IconButton(
                onClick = { sessionToAcquire = capturedSession },
                enabled = !importStarted && capturedSession != null,
            ) {
                Icon(Icons.Outlined.FileDownload, contentDescription = "导入当前课表", tint = colors.ink)
            }
            IconButton(
                onClick = { webView?.reload() },
                enabled = !importStarted,
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = "刷新页面", tint = colors.ink)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = QztcSpacing.lg, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = colors.accent, modifier = Modifier.size(14.dp))
            Text("仅允许泉师教务域名，登录信息由学校网页处理", style = QztcTypography.meta, color = colors.mut)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = {
                    if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
                        WebView.setWebContentsDebuggingEnabled(true)
                    }
                    WebView(context).also { view ->
                        webView = view
                        view.settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            allowFileAccess = false
                            allowContentAccess = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        }
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(view, true)
                        fun handleNavigation(url: String, isMainFrame: Boolean): Boolean {
                            QnuEndpointPolicy.upgradeInsecureAcademicCasCallback(url)?.let { secureUrl ->
                                status = "统一认证完成，正在安全进入教务系统…"
                                view.post { view.loadUrl(secureUrl) }
                                return true
                            }
                            if (!QnuEndpointPolicy.isAllowedWebViewUrl(url)) {
                                status = "已阻止离开泉师登录范围"
                                return true
                            }
                            if (!isMainFrame && QnuEndpointPolicy.isTimetableUrl(url)) {
                                status = "已找到个人课表，正在打开…"
                                view.post { view.loadUrl(url) }
                                return true
                            }
                            return false
                        }
                        view.webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                                handleNavigation(request.url.toString(), request.isForMainFrame)

                            @Suppress("DEPRECATION")
                            override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean =
                                handleNavigation(url, true)

                            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                                currentUrl = url
                                status = if (QnuEndpointPolicy.isPortalMainUrl(url)) {
                                    "登录成功，正在进入教务系统…"
                                } else if (QnuEndpointPolicy.isAuthenticationUrl(url)) {
                                    "请在页面中完成登录和验证码"
                                } else if (QnuEndpointPolicy.isAcademicHomeUrl(url)) {
                                    "正在打开学期列表…"
                                } else if (QnuEndpointPolicy.isCourseSelectionUrl(url)) {
                                    "正在读取可导入学期…"
                                } else {
                                    "正在加载教务页面…"
                                }
                            }

                            override fun onPageFinished(view: WebView, url: String) {
                                currentUrl = url
                                when {
                                    QnuEndpointPolicy.isPortalMainUrl(url) -> {
                                        status = "登录成功，正在进入教务系统…"
                                        installPortalSsoBridge(view)
                                    }
                                    QnuEndpointPolicy.isAuthenticationUrl(url) -> {
                                        status = if (savedCredentials == null) {
                                            "请在页面中完成登录和验证码"
                                        } else {
                                            "已从加密设置中填入账号，请确认后登录"
                                        }
                                        savedCredentials?.let { autofillCredentials(view, it) }
                                    }
                                    QnuEndpointPolicy.isAcademicHomeUrl(url) -> {
                                        status = "正在打开学期列表…"
                                        view.post { view.loadUrl(QnuEndpointPolicy.CURRENT_TIMETABLE_ENTRY_URL) }
                                    }
                                    QnuEndpointPolicy.isCourseSelectionUrl(url) -> {
                                        readSemesterCatalog(view) { catalog ->
                                            semesterCatalog = catalog
                                            val pageSemester = catalog.selectedSemester()
                                            selectedSemester = pageSemester
                                            val requested = pendingSemester
                                            if (requested != null && requested.sameSchoolIds(pageSemester)) {
                                                pendingSemester = null
                                                selectedSemester = requested
                                                status = "正在打开 ${requested.label} 个人课表…"
                                                openPersonalTimetable(view)
                                            } else if (savedCredentials != null && pageSemester != null) {
                                                status = "正在打开 ${pageSemester.label} 当前课表…"
                                                openPersonalTimetable(view)
                                            } else {
                                                status = "请选择要导入的学期"
                                                if (!semesterPickerOffered) {
                                                    semesterPickerOffered = true
                                                    showSemesterPicker = true
                                                }
                                            }
                                        }
                                    }
                                    QnuEndpointPolicy.isTimetableUrl(url) -> {
                                        if (!importStarted && capturedSession == null) {
                                            when (val result = capture.capture(url)) {
                                                is QnuSessionCaptureResult.Captured -> {
                                                    runCatching { sessionStore.save(result.session) }
                                                        .onFailure { status = "无法安全保存本次教务会话，请重新登录后再试" }
                                                    capturedSession = result.session
                                                    status = "已到达个人课表，可先保存截图，再点右上角导入"
                                                }
                                                QnuSessionCaptureResult.NoActiveSession -> status = "未找到登录会话，请重新登录"
                                                QnuSessionCaptureResult.RejectedUrl -> status = "当前页面地址不受信任"
                                            }
                                        }
                                    }
                                }
                            }

                            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                                if (request.isForMainFrame) {
                                    status = if (EasyConnectBridge.isInstalled(context)) {
                                        "未连接学校内网，已打开 EasyConnect，请点击连接后返回"
                                    } else {
                                        "教务页面加载失败，请安装或打开学校 VPN"
                                    }
                                    if (!vpnLaunchAttempted && EasyConnectBridge.open(context)) {
                                        vpnLaunchAttempted = true
                                    }
                                }
                            }

                            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                                handler.cancel()
                                status = "学校页面安全连接失败，请检查系统时间和 VPN"
                            }
                        }
                        view.loadUrl(QnuEndpointPolicy.INITIAL_WEBVIEW_URL)
                    }
                },
                update = { view ->
                    webView = view
                    if (currentUrl.isBlank()) view.loadUrl(QnuEndpointPolicy.INITIAL_WEBVIEW_URL)
                },
            )
            if (importStarted) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = .08f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(status, style = QztcTypography.body, color = colors.ink)
                }
            }
        }
    }

    val catalog = semesterCatalog
    if (showSemesterPicker && catalog != null) {
        QnuSemesterPickerSheet(
            catalog = catalog,
            selected = selectedSemester,
            onSelect = { semester ->
                val selectionUrl = QnuEndpointPolicy.courseSelectionUrl(semester.yearId, semester.termId)
                if (selectionUrl == null) {
                    status = "学校返回的学期参数无效"
                } else {
                    showSemesterPicker = false
                    pendingSemester = semester
                    selectedSemester = semester
                    importStarted = false
                    capturedSession = null
                    status = "正在查询 ${semester.label}…"
                    webView?.loadUrl(selectionUrl)
                }
            },
            onDismiss = { showSemesterPicker = false },
        )
    }
}

/** Captures the full school page at a desktop-sized width, rather than only the visible WebView. */
private suspend fun captureFullWebPage(view: WebView): Bitmap = suspendCancellableCoroutine { continuation ->
    val originalWidth = view.width.coerceAtLeast(1)
    val originalHeight = view.height.coerceAtLeast(1)
    val originalScrollX = view.scrollX
    val originalScrollY = view.scrollY
    val captureWidth = max(originalWidth, DESKTOP_CAPTURE_WIDTH_PX).coerceAtMost(MAX_CAPTURE_WIDTH_PX)
    val metricsScript = """
        (() => {
          const root = document.documentElement;
          const body = document.body;
          const table = document.querySelector('#timetable, table.infolist_hr, table');
          const rect = table?.getBoundingClientRect();
          return JSON.stringify({
            width: Math.max(root?.scrollWidth || 0, body?.scrollWidth || 0, rect ? rect.right + window.scrollX : 0),
            height: Math.max(root?.scrollHeight || 0, body?.scrollHeight || 0, rect ? rect.bottom + window.scrollY + 24 : 0)
          });
        })()
    """.trimIndent()

    fun restoreView() {
        view.measure(
            View.MeasureSpec.makeMeasureSpec(originalWidth, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(originalHeight, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, originalWidth, originalHeight)
        view.scrollTo(originalScrollX, originalScrollY)
    }

    fun fail(error: Throwable) {
        restoreView()
        if (continuation.isActive) continuation.resumeWith(Result.failure(error))
    }

    continuation.invokeOnCancellation { view.post(::restoreView) }

    view.post {
        if (!continuation.isActive) return@post
        view.measure(
            View.MeasureSpec.makeMeasureSpec(captureWidth, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(originalHeight, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, captureWidth, originalHeight)
        view.scrollTo(0, 0)
        view.postDelayed({
            view.evaluateJavascript(metricsScript) { encoded ->
                if (!continuation.isActive) {
                    restoreView()
                    return@evaluateJavascript
                }
                runCatching {
                    val jsonText = JSONTokener(encoded).nextValue() as String
                    val root = JSONObject(jsonText)
                    val pageHeight = root.optDouble("height", 0.0).roundToInt().coerceAtLeast(originalHeight)
                    val pageWidth = root.optDouble("width", 0.0).roundToInt().coerceAtLeast(captureWidth)
                    check(pageWidth <= MAX_CAPTURE_WIDTH_PX && pageHeight <= MAX_CAPTURE_HEIGHT_PX) { "课表页面尺寸过大，无法生成截图" }
                    check(pageWidth.toLong() * pageHeight <= MAX_CAPTURE_PIXELS) { "课表页面尺寸过大，无法生成截图" }
                    Bitmap.createBitmap(pageWidth, pageHeight, Bitmap.Config.ARGB_8888)
                }.onSuccess { bitmap ->
                    view.measure(
                        View.MeasureSpec.makeMeasureSpec(bitmap.width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(bitmap.height, View.MeasureSpec.EXACTLY),
                    )
                    view.layout(0, 0, bitmap.width, bitmap.height)
                    view.draw(Canvas(bitmap))
                    restoreView()
                    continuation.resumeWith(Result.success(bitmap))
                }.onFailure(::fail)
            }
        }, CAPTURE_LAYOUT_SETTLE_MS)
    }
}

private const val DESKTOP_CAPTURE_WIDTH_PX = 1920
private const val MAX_CAPTURE_WIDTH_PX = 2560
private const val MAX_CAPTURE_HEIGHT_PX = 12000
private const val MAX_CAPTURE_PIXELS = 32_000_000L
private const val CAPTURE_LAYOUT_SETTLE_MS = 160L

private fun autofillCredentials(view: WebView, credentials: QnuSavedCredentials) {
    val username = JSONObject.quote(credentials.username)
    val password = JSONObject.quote(credentials.password)
    view.evaluateJavascript(
        """
        (() => {
          if (window.__qnuCredentialAutofillStarted) return;
          window.__qnuCredentialAutofillStarted = true;
          const setValue = (element, value) => {
            if (!element) return;
            const setter = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value')?.set;
            if (setter) setter.call(element, value); else element.value = value;
            element.dispatchEvent(new Event('input', { bubbles: true }));
            element.dispatchEvent(new Event('change', { bubbles: true }));
          };
          const documents = (root) => {
            const result = [root];
            for (const frame of root.querySelectorAll('frame, iframe')) {
              try {
                if (frame.contentDocument) result.push(...documents(frame.contentDocument));
              } catch (_) {}
            }
            return result;
          };
          let attempts = 0;
          const fill = () => {
            attempts += 1;
            let filled = false;
            try {
              for (const doc of documents(document)) {
                const password = doc.querySelector('input[type="password"]');
                const username = doc.querySelector(
                  'input[autocomplete="username"], input[name*="username" i], input[id*="username" i], input[name*="user" i], input[id*="user" i], input[name*="account" i], input[id*="account" i], input[placeholder*="账号"], input[placeholder*="学号"]'
                );
                if (username && password) {
                  setValue(username, $username);
                  setValue(password, $password);
                  filled = true;
                  break;
                }
              }
            } catch (_) {}
            if (filled || attempts >= 80) clearInterval(timer);
          };
          const timer = setInterval(fill, 250);
          fill();
        })();
        """.trimIndent(),
        null,
    )
}

/** The school portal opens a blank popup and posts its SSO form into it; keep that POST in this WebView. */
private fun installPortalSsoBridge(view: WebView) {
    view.evaluateJavascript(
        """
        (() => {
          if (window.__qnuPortalBridgeInstalled) return;
          window.__qnuPortalBridgeInstalled = true;
          let attempts = 0;
          let launched = false;
          const patch = () => {
            attempts += 1;
            try {
              const menuFrame = document.querySelector('iframe#menuFrame, frame#menuFrame, iframe[name="menuFrame"], frame[name="menuFrame"]');
              if (menuFrame?.contentWindow) {
                menuFrame.contentWindow.open = () => window.top;
                const entry = menuFrame.contentDocument?.querySelector('li[title*="教务管理系统"]');
                if (entry && !launched) {
                  launched = true;
                  clearInterval(timer);
                  entry.click();
                  return;
                }
              }
            } catch (_) {}
            if (attempts >= 120) clearInterval(timer);
          };
          const timer = setInterval(patch, 250);
          patch();
        })();
        """.trimIndent(),
        null,
    )
}

private data class QnuSchoolOption(val id: String, val label: String)

private data class QnuSchoolSemester(
    val yearId: String,
    val yearLabel: String,
    val termId: String,
    val termLabel: String,
) {
    val label: String = "$yearLabel $termLabel"
    val semesterId: String? = QnuSemesterFactory.id(yearLabel, termLabel)
}

private data class QnuSchoolSemesterCatalog(
    val years: List<QnuSchoolOption>,
    val terms: List<QnuSchoolOption>,
    val selectedYearId: String,
    val selectedTermId: String,
) {
    fun selectedSemester(): QnuSchoolSemester? {
        val year = years.firstOrNull { it.id == selectedYearId } ?: return null
        val term = terms.firstOrNull { it.id == selectedTermId } ?: return null
        return QnuSchoolSemester(year.id, year.label, term.id, term.label)
    }
}

private fun QnuSchoolSemester.sameSchoolIds(other: QnuSchoolSemester?): Boolean =
    other != null && yearId == other.yearId && termId == other.termId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QnuSemesterPickerSheet(
    catalog: QnuSchoolSemesterCatalog,
    selected: QnuSchoolSemester?,
    onSelect: (QnuSchoolSemester) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalQztcColors.current
    val years = remember(catalog) {
        val currentYear = LocalDate.now().year
        catalog.years
            .filter { option ->
                val year = option.label.take(4).toIntOrNull()
                year == null || year in (currentYear - 5)..currentYear
            }
            .sortedByDescending { it.label.toIntOrNull() ?: Int.MIN_VALUE }
    }
    val initialYearIndex = remember(years, catalog.selectedYearId) {
        years.indexOfFirst { it.id == catalog.selectedYearId }.coerceAtLeast(0)
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialYearIndex)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = QztcSpacing.xxl)) {
            Text(
                "选择导入学期",
                style = QztcTypography.pageTitle,
                color = colors.ink,
                modifier = Modifier.padding(horizontal = QztcSpacing.xl, vertical = QztcSpacing.sm),
            )
            Text(
                "选择后会打开学校生成的个人课表；没有课程可随时返回重选。",
                style = QztcTypography.meta,
                color = colors.mut,
                modifier = Modifier.padding(horizontal = QztcSpacing.xl, vertical = QztcSpacing.xs),
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
                state = listState,
            ) {
                items(years, key = QnuSchoolOption::id) { year ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = QztcSpacing.lg, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            year.label,
                            style = QztcTypography.body,
                            color = colors.ink,
                            modifier = Modifier.padding(start = QztcSpacing.sm).weight(1f),
                        )
                        catalog.terms.forEach { term ->
                            val option = QnuSchoolSemester(year.id, year.label, term.id, term.label)
                            val isSelected = option.sameSchoolIds(selected)
                            TextButton(
                                onClick = { onSelect(option) },
                                modifier = Modifier
                                    .padding(horizontal = 1.dp)
                                    .background(
                                        if (isSelected) colors.accentSoft else Color.Transparent,
                                        RoundedCornerShape(12.dp),
                                    ),
                            ) {
                                Text(
                                    term.label,
                                    color = if (isSelected) colors.accentDeep else colors.mut,
                                    style = QztcTypography.body,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun readSemesterCatalog(view: WebView, onResult: (QnuSchoolSemesterCatalog) -> Unit) {
    view.evaluateJavascript(
        """
        (() => JSON.stringify({
          years: Array.from(document.querySelector('select[name="year"]')?.options || [])
            .map(option => ({ id: option.value, label: option.textContent.trim() })),
          terms: Array.from(document.querySelector('select[name="term"]')?.options || [])
            .map(option => ({ id: option.value, label: option.textContent.trim() })),
          selectedYearId: document.querySelector('select[name="year"]')?.value || '',
          selectedTermId: document.querySelector('select[name="term"]')?.value || ''
        }))()
        """.trimIndent(),
    ) { encoded ->
        runCatching {
            val jsonText = JSONTokener(encoded).nextValue() as String
            val root = JSONObject(jsonText)
            val years = root.getJSONArray("years").let { array ->
                List(array.length()) { index ->
                    array.getJSONObject(index).let { QnuSchoolOption(it.getString("id"), it.getString("label")) }
                }
            }
            val terms = root.getJSONArray("terms").let { array ->
                List(array.length()) { index ->
                    array.getJSONObject(index).let { QnuSchoolOption(it.getString("id"), it.getString("label")) }
                }
            }
            QnuSchoolSemesterCatalog(
                years = years,
                terms = terms,
                selectedYearId = root.getString("selectedYearId"),
                selectedTermId = root.getString("selectedTermId"),
            )
        }.getOrNull()?.takeIf { it.years.isNotEmpty() && it.terms.isNotEmpty() }?.let(onResult)
    }
}

/** Uses the school's generated button URL so student and semester identifiers are never guessed in-app. */
private fun openPersonalTimetable(view: WebView) {
    view.evaluateJavascript(
        """
        (() => {
          const button = Array.from(document.querySelectorAll('input, button, a'))
            .find(element => (element.value || element.textContent || '').replace(/\s+/g, '') === '个人课表');
          if (!button) return false;
          window.open = (url) => {
            window.location.href = new URL(url, document.baseURI).href;
            return window;
          };
          button.click();
          return true;
        })();
        """.trimIndent(),
        null,
    )
}
