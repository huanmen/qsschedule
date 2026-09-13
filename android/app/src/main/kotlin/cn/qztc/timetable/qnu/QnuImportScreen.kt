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
import android.webkit.RenderProcessGoneDetail
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout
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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import cn.qztc.timetable.core.domain.imports.ImportedTimetable
import cn.qztc.timetable.core.domain.imports.PersonalClassMerger
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcPageTopBar
import cn.qztc.timetable.core.ui.theme.QztcSpacing
import cn.qztc.timetable.core.ui.theme.QztcTopIconButton
import cn.qztc.timetable.core.ui.theme.QztcTypography
import cn.qztc.timetable.integration.qnu.QnuTimetableImporter
import cn.qztc.timetable.integration.qnu.QnuTimetableParser
import cn.qztc.timetable.integration.qnu.android.QnuEndpointPolicy
import cn.qztc.timetable.integration.qnu.android.QnuSessionCaptureResult
import cn.qztc.timetable.integration.qnu.android.QnuSessionSnapshot
import cn.qztc.timetable.integration.qnu.android.QnuSessionStore
import cn.qztc.timetable.integration.qnu.android.QnuWebSessionCapture
import cn.qztc.timetable.snapshot.SnapshotStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
import kotlin.coroutines.resume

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
    onSaveCredentials: (QnuSavedCredentials) -> Unit = {},
    onClearCredentials: () -> Unit = {},
    onBack: () -> Unit,
    onImported: (ImportedTimetable) -> Unit,
    onSnapshotSaved: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = LocalQztcColors.current
    val scope = rememberCoroutineScope()
    val capture = remember { QnuWebSessionCapture() }
    val sessionStore = remember(context) { QnuSessionStore(context) }
    val snapshotStore = remember(context) { SnapshotStore(context) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(QnuEndpointPolicy.INITIAL_WEBVIEW_URL) }
    var status by remember { mutableStateOf("正在打开泉师教务系统…") }
    var capturedSession by remember { mutableStateOf<QnuSessionSnapshot?>(null) }
    var importStarted by remember { mutableStateOf(false) }
    var semesterCatalog by remember { mutableStateOf<QnuSchoolSemesterCatalog?>(null) }
    var selectedSemester by remember { mutableStateOf<QnuSchoolSemester?>(null) }
    var pendingSemester by remember { mutableStateOf<QnuSchoolSemester?>(null) }
    var showSemesterPicker by remember { mutableStateOf(false) }
    var semesterPickerOffered by remember { mutableStateOf(false) }
    var intranetGate by remember { mutableStateOf(IntranetGate.Checking) }
    var pageLoading by remember { mutableStateOf(true) }
    var showAccount by remember { mutableStateOf(false) }
    var personalBuffer by remember { mutableStateOf<ImportedTimetable?>(null) }
    var classBuffer by remember { mutableStateOf<ImportedTimetable?>(null) }
    var mergeReview by remember { mutableStateOf<PersonalClassMerger.Result?>(null) }
    var accountUser by remember(savedCredentials) { mutableStateOf(savedCredentials?.username.orEmpty()) }
    var accountPassword by remember(savedCredentials) { mutableStateOf(savedCredentials?.password.orEmpty()) }
    val diagnostics = remember(context) { QnuImportDiagnostics(context) }
    var importJob by remember { mutableStateOf<Job?>(null) }
    var rendererFailed by remember { mutableStateOf(false) }
    val exportDiagnostics = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if(uri != null) scope.launch {
            runCatching { val report=diagnostics.exportText();withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)?.use { it.write(report.toByteArray()) } } }
                .onSuccess { status="诊断已导出，不包含账号和课程内容" }.onFailure { status="诊断导出失败" }
        }
    }

    LaunchedEffect(Unit) {
        diagnostics.record("open_import")
        intranetGate = if (withContext(Dispatchers.IO) { QnuIntranetProbe.isReachable() }) {
            IntranetGate.Ready
        } else {
            IntranetGate.NeedVpn
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && intranetGate != IntranetGate.Ready) {
                scope.launch {
                    if (withContext(Dispatchers.IO) { QnuIntranetProbe.isReachable() }) {
                        intranetGate = IntranetGate.Ready
                        status = "正在打开泉师教务系统…"
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        onDispose {
            importJob?.cancel()
            webView?.apply {
                stopLoading()
                clearHistory()
                webViewClient = WebViewClient()
                removeAllViews()
                destroy()
            }
            webView = null
        }
    }

    fun failOneClick(message: String, reopenSemesterPicker: Boolean = false) {
        importStarted = false
        status = message
        if (reopenSemesterPicker) showSemesterPicker = semesterCatalog != null
    }

    fun rememberSession(url: String) {
        when (val result = capture.capture(url)) {
            is QnuSessionCaptureResult.Captured -> {
                runCatching { sessionStore.save(result.session) }
                    .onFailure { status = "无法安全保存本次教务会话，请重新登录后再试" }
                capturedSession = result.session
            }
            QnuSessionCaptureResult.NoActiveSession -> Unit
            QnuSessionCaptureResult.RejectedUrl -> Unit
        }
    }

    fun finishMergedImport(personal: ImportedTimetable?, classTable: ImportedTimetable?) {
        personalBuffer = personal
        classBuffer = classTable
        when {
            personal != null && classTable != null -> {
                val review = PersonalClassMerger.merge(personal.state, classTable.state)
                if (review.needsReview) {
                    importStarted = false
                    status = "已读取个人课表和班级课表，请确认班级课表多出的课程或教师"
                    mergeReview = review
                } else {
                    status = "已合并个人课表与班级课表，正在写入本机…"
                    onImported(personal.copy(state = review.preferred))
                }
            }
            personal != null -> {
                status = "已读取个人课表（班级课表暂不可用），正在写入本机…"
                onImported(personal)
            }
            classTable != null -> {
                status = "已读取班级课表（个人课表暂不可用），正在写入本机…"
                onImported(classTable)
            }
            else -> failOneClick("自动读取课表失败，请确认已登录并连上学校内网后再试")
        }
    }

    fun startOneClickImport() {
        if(importStarted || pageLoading || rendererFailed) return
        val view = webView ?: return
        val semester = selectedSemester
        if (semester == null) {
            status = "请先选择要导入的学期"
            showSemesterPicker = semesterCatalog != null
            return
        }
        val semesterId = semester.semesterId
        val selectionUrl = QnuEndpointPolicy.courseSelectionUrl(semester.yearId, semester.termId)
        if (semesterId == null || selectionUrl == null) {
            status = "无法确认课表所属学期，请重新选择"
            showSemesterPicker = semesterCatalog != null
            return
        }
        importStarted = true
        diagnostics.record("begin_import")
        personalBuffer = null
        classBuffer = null
        status = "正在自动读取个人课表和班级课表…"
        importJob?.cancel()
        importJob = scope.launch {
            try {
                if (!QnuEndpointPolicy.isCourseSelectionUrl(currentUrl)) {
                    view.loadUrl(selectionUrl)
                    if (!waitUntil { !pageLoading && QnuEndpointPolicy.isCourseSelectionUrl(currentUrl) }) {
                        failOneClick("无法打开学期课表入口，请确认已登录后再试")
                        return@launch
                    }
                    delay(400)
                }
                status = "正在读取课程安排表…"
                diagnostics.record("read_arrangements")
                val arrangementProfiles = readTimetableHtml(view)
                    ?.let { withContext(Dispatchers.Default) { QnuTimetableParser.parseHtml(it).courseProfiles } }
                    .orEmpty()
                status = "正在打开个人课表…"
                if (!clickSchoolTimetable(view, QnuTimetableKind.PERSONAL)) {
                    failOneClick("页面上没有找到个人课表入口")
                    return@launch
                }
                waitUntil { !pageLoading && QnuEndpointPolicy.isTimetableUrl(currentUrl) }
                delay(450)
                rememberSession(currentUrl)
                status = "正在解析个人课表…"
                diagnostics.record("parse_personal")
                val personal = parseTimetableFromWebView(view, semesterId)
                    ?.let { QnuTimetableImporter.applyCourseProfiles(it, arrangementProfiles) }

                status = "正在打开班级课表…"
                view.loadUrl(selectionUrl)
                if (!waitUntil { !pageLoading && QnuEndpointPolicy.isCourseSelectionUrl(currentUrl) }) {
                    finishMergedImport(personal, null)
                    return@launch
                }
                delay(450)
                val classOpened = clickSchoolTimetable(view, QnuTimetableKind.CLASS)
                val classTable = if (classOpened) {
                    waitUntil { !pageLoading && QnuEndpointPolicy.isTimetableUrl(currentUrl) }
                    delay(450)
                    rememberSession(currentUrl)
                    status = "正在解析班级课表…"
                    diagnostics.record("parse_class")
                    parseTimetableFromWebView(view, semesterId)
                        ?.let { QnuTimetableImporter.applyCourseProfiles(it, arrangementProfiles) }
                } else {
                    null
                }
                if (personal == null && classTable == null) {
                    failOneClick(
                        message = "${semester.label}没有可导入课程，请选择其他学期",
                        reopenSemesterPicker = true,
                    )
                    return@launch
                }
                diagnostics.record("merge_ready")
                finishMergedImport(personal, classTable)
            } catch (cancelled: CancellationException) {
                diagnostics.record("cancel_import")
                throw cancelled
            } catch (error: Exception) {
                diagnostics.record("import_error",error)
                failOneClick("自动导入失败，请确认已登录并连上学校内网后再试")
            } finally {
                importStarted = false
            }
        }
    }

    // 顶栏和系统返回都离开导入页。教务登录会堆很多网页历史，
    // 如果把返回交给 WebView，用户会一直停在学校页面里出不去。
    BackHandler(onBack = onBack)

    mergeReview?.let { review ->
        ClassMergeReviewScreen(
            result = review,
            onConfirm = { merged ->
                val source = personalBuffer ?: classBuffer
                if (source != null) {
                    onImported(source.copy(state = merged, diagnostics = source.diagnostics))
                }
            },
            onBack = { mergeReview = null },
        )
        return
    }

    if (intranetGate != IntranetGate.Ready) {
        Column(modifier.fillMaxSize().background(colors.solid2)) {
            QztcPageTopBar(
                title = "教务导入",
                subtitle = if (intranetGate == IntranetGate.Checking) "正在检查校园网…" else "需要先连接校园 VPN",
                onBack = onBack,
            )
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (intranetGate == IntranetGate.Checking) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(color = colors.accent)
                        Text("正在检查是否已连接校园网", style = QztcTypography.body, color = colors.ink)
                    }
                } else {
                    Column(
                        Modifier.padding(horizontal = QztcSpacing.xl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(QztcSpacing.lg),
                    ) {
                        Text("教务系统在校园网内", style = QztcTypography.pageTitle, color = colors.ink)
                        Text(
                            "导入课表前需要先打开校园 VPN（EasyConnect）并完成连接。连上后再回到这里，App 会自动继续打开教务页面。",
                            style = QztcTypography.body,
                            color = colors.mut,
                        )
                        Button(
                            onClick = {
                                if (EasyConnectBridge.isInstalled(context)) {
                                    EasyConnectBridge.open(context)
                                    status = "请在 VPN 中完成连接后返回"
                                } else {
                                    status = "未安装 EasyConnect，请先安装校园 VPN"
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (EasyConnectBridge.isInstalled(context)) "打开校园 VPN" else "未安装校园 VPN")
                        }
                        TextButton(
                            onClick = {
                                scope.launch {
                                    intranetGate = IntranetGate.Checking
                                    intranetGate = if (withContext(Dispatchers.IO) { QnuIntranetProbe.isReachable() }) {
                                        IntranetGate.Ready
                                    } else {
                                        IntranetGate.NeedVpn
                                    }
                                }
                            },
                        ) {
                            Text("我已连接，重新检测")
                        }
                        if (status.isNotBlank() && intranetGate == IntranetGate.NeedVpn) {
                            Text(status, style = QztcTypography.meta, color = colors.mut)
                        }
                    }
                }
            }
        }
        return
    }

    Column(modifier.fillMaxSize().background(colors.solid2)) {
        QztcPageTopBar(
            title = "教务导入",
            subtitle = status,
            onBack = onBack,
            actions = {
                QztcTopIconButton(
                    icon = Icons.Outlined.CalendarMonth,
                    contentDescription = "选择导入学期",
                    onClick = { showSemesterPicker = true },
                    enabled = !importStarted && semesterCatalog != null,
                )
                QztcTopIconButton(
                    icon = Icons.Outlined.CameraAlt,
                    contentDescription = "保存教务课表截图",
                    onClick = {
                    val view = webView ?: return@QztcTopIconButton
                    if (!QnuEndpointPolicy.isSnapshotCaptureUrl(currentUrl) || view.width <= 0 || view.height <= 0) {
                        status = "请先打开已登录的教务页面再截图"
                        return@QztcTopIconButton
                    }
                    scope.launch {
                        runCatching {
                            val bitmap = runCatching { captureFullWebPage(view) }
                                .getOrElse { captureVisibleWebPage(view) }
                            withContext(Dispatchers.IO) { snapshotStore.saveWebPage(bitmap) }
                        }.onSuccess {
                            onSnapshotSaved()
                            status = "已保存课表截图，可在数据与快照中查看"
                        }.onFailure { error ->
                            status = error.message ?: "截图保存失败"
                        }
                    }
                    },
                    enabled = !importStarted && QnuEndpointPolicy.isSnapshotCaptureUrl(currentUrl),
                )
                QztcTopIconButton(
                    icon = Icons.Outlined.FileDownload,
                    contentDescription = "一键导入课表",
                    onClick = { startOneClickImport() },
                    enabled = !importStarted && selectedSemester != null,
                )
                QztcTopIconButton(
                    icon = Icons.Outlined.Refresh,
                    contentDescription = "刷新页面",
                    onClick = { webView?.reload() },
                    enabled = !importStarted,
                )
            },
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = QztcSpacing.lg, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = colors.accent, modifier = Modifier.size(14.dp))
            Text("登录并选择学期后，可一键导入个人课表和班级课表", style = QztcTypography.meta, color = colors.mut)
        }
        if (selectedSemester != null && !importStarted) {
            Button(
                onClick = { startOneClickImport() },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = QztcSpacing.lg, vertical = QztcSpacing.sm),
            ) {
                Text("一键导入 ${selectedSemester?.label.orEmpty()}")
            }
        }
        TextButton(onClick = { showAccount = !showAccount }) {
            Text(if (showAccount) "收起账号" else if (savedCredentials != null) "已保存教务账号" else "登录自动填充")
        }
        TextButton(onClick = { exportDiagnostics.launch("教务导入-诊断.json") }) { Text("导出导入诊断") }
        if (showAccount) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = QztcSpacing.lg, vertical = QztcSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(QztcSpacing.sm),
            ) {
                OutlinedTextField(
                    value = accountUser,
                    onValueChange = { accountUser = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("教务账号") },
                )
                OutlinedTextField(
                    value = accountPassword,
                    onValueChange = { accountPassword = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("密码") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(QztcSpacing.sm)) {
                    Button(
                        onClick = {
                            if (accountUser.isNotBlank() && accountPassword.isNotEmpty()) {
                                onSaveCredentials(QnuSavedCredentials(accountUser.trim(), accountPassword))
                                status = "教务账号已加密保存，仅用于本页自动填充"
                            } else {
                                status = "请输入账号和密码后再保存"
                            }
                        },
                    ) { Text("加密保存") }
                    if (savedCredentials != null) {
                        TextButton(
                            onClick = {
                                accountUser = ""
                                accountPassword = ""
                                onClearCredentials()
                            },
                        ) { Text("清除") }
                    }
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if(rendererFailed) {
                Column(Modifier.padding(QztcSpacing.xl)) {
                    Text("教务网页异常退出，原课表和登录会话已保留。")
                    Button(onClick = { rendererFailed=false;pageLoading=true;diagnostics.record("retry_renderer") }) { Text("重新打开网页") }
                }
            } else AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = {
                    if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
                        WebView.setWebContentsDebuggingEnabled(true)
                    }
                    WebView(context).also { view ->
                        webView = view
                        view.setBackgroundColor(colors.solid2.toArgb())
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
                                status = "正在打开课表页…"
                                view.post { view.loadUrl(url) }
                                return true
                            }
                            return false
                        }
                        view.webViewClient = object : WebViewClient() {
                            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                                diagnostics.record("renderer_gone",rendererCrashed=detail.didCrash())
                                importJob?.cancel();importStarted=false;pageLoading=false;rendererFailed=true
                                if(webView===view)webView=null
                                (view.parent as? ViewGroup)?.removeView(view)
                                view.destroy()
                                return true
                            }
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                                handleNavigation(request.url.toString(), request.isForMainFrame)

                            @Suppress("DEPRECATION")
                            override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean =
                                handleNavigation(url, true)

                            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                                if(view!==webView)return
                                diagnostics.record("page_started")
                                currentUrl = url
                                pageLoading = true
                                if (importStarted) return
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
                                if(view!==webView)return
                                diagnostics.record("page_finished")
                                currentUrl = url
                                pageLoading = false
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
                                            if(view!==webView)return@readSemesterCatalog
                                            semesterCatalog = catalog
                                            val pageSemester = catalog.selectedSemester()
                                            val requested = pendingSemester
                                            when {
                                                importStarted -> {
                                                    if (selectedSemester == null) selectedSemester = pageSemester
                                                }
                                                requested != null && requested.sameSchoolIds(pageSemester) -> {
                                                    pendingSemester = null
                                                    selectedSemester = requested
                                                    status = "已选 ${requested.label}，可一键导入"
                                                }
                                                else -> {
                                                    selectedSemester = pageSemester
                                                    status = "请选择要导入的学期，然后一键导入"
                                                    if (!semesterPickerOffered) {
                                                        semesterPickerOffered = true
                                                        showSemesterPicker = true
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    QnuEndpointPolicy.isTimetableUrl(url) -> {
                                        rememberSession(url)
                                        if (!importStarted) {
                                            status = when (capture.capture(url)) {
                                                is QnuSessionCaptureResult.Captured -> "已到达课表页，选择学期后可一键导入"
                                                QnuSessionCaptureResult.NoActiveSession -> "未找到登录会话，请重新登录"
                                                QnuSessionCaptureResult.RejectedUrl -> "当前页面地址不受信任"
                                            }
                                        }
                                    }
                                }
                            }

                            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                                if (request.isForMainFrame) {
                                    diagnostics.record("page_network_error")
                                    pageLoading = false
                                    intranetGate = IntranetGate.NeedVpn
                                    status = "无法打开教务页面，请先连接校园 VPN"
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
            if (pageLoading || importStarted) {
                Box(
                    Modifier.fillMaxSize().background(colors.solid2.copy(alpha = if (pageLoading) 0.88f else 0.32f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(color = colors.accent)
                        Text(status, style = QztcTypography.body, color = colors.ink)
                    }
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
                    personalBuffer = null
                    classBuffer = null
                    status = "已选 ${semester.label}，可一键导入"
                    webView?.loadUrl(selectionUrl)
                }
            },
            onDismiss = { showSemesterPicker = false },
        )
    }
}

private enum class IntranetGate { Checking, NeedVpn, Ready }

private fun captureVisibleWebPage(view: WebView): Bitmap {
    val width = view.width.coerceAtLeast(1)
    val height = view.height.coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    view.draw(Canvas(bitmap))
    return bitmap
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
                    check(!encoded.isNullOrBlank() && encoded != "null") { "无法读取页面尺寸" }
                    val parsed = JSONTokener(encoded).nextValue()
                    val root = when (parsed) {
                        is JSONObject -> parsed
                        is String -> JSONObject(parsed)
                        else -> error("无法读取页面尺寸")
                    }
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
                "选定学期后会自动读取个人课表和班级课表。没有课程可随时返回重选。",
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

private fun clickSchoolTimetableSync(
    view: WebView,
    kind: QnuTimetableKind,
    onResult: (Boolean) -> Unit,
) {
    val label = kind.pageButton
    view.evaluateJavascript(
        """
        (() => {
          const button = Array.from(document.querySelectorAll('input, button, a'))
            .find(element => (element.value || element.textContent || '').replace(/\s+/g, '') === '$label');
          if (!button) return false;
          window.open = (url) => {
            window.location.href = new URL(url, document.baseURI).href;
            return window;
          };
          button.click();
          return true;
        })();
        """.trimIndent(),
    ) { encoded -> onResult(encoded == "true") }
}

private suspend fun clickSchoolTimetable(view: WebView, kind: QnuTimetableKind): Boolean =
    suspendCancellableCoroutine { continuation ->
        view.post {
            clickSchoolTimetableSync(view, kind) { found ->
                if (continuation.isActive) continuation.resume(found)
            }
        }
    }

private suspend fun waitUntil(timeoutMs: Long = 12_000, predicate: () -> Boolean): Boolean {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() < deadline) {
        if (predicate()) return true
        delay(200)
    }
    return predicate()
}

private suspend fun parseTimetableFromWebView(view: WebView, semesterId: String): ImportedTimetable? {
    var previous: String? = null
    repeat(8) { attempt ->
        delay(if (attempt == 0) 400 else 350)
        val html = readTimetableHtml(view) ?: return@repeat
        if(html == previous)return@repeat
        previous=html
        val imported = withContext(Dispatchers.Default) {
            QnuTimetableImporter.importHtml(html, semesterId)
        }
        val missingGrid = imported.diagnostics.any { diagnostic ->
            diagnostic.code == "NO_TIMETABLE" || diagnostic.code == "EMPTY_INPUT" || diagnostic.code == "DECODE_FAILED"
        }
        if (!missingGrid && imported.state.meetings.isNotEmpty()) return imported
    }
    return null
}

private suspend fun readTimetableHtml(view: WebView): String? = withTimeout(6_000) {
    val encoded = suspendCancellableCoroutine<String?> { continuation ->
        view.post {
            if(!continuation.isActive)return@post
            view.evaluateJavascript(READ_TIMETABLE_HTML_SCRIPT) { result ->
                if (continuation.isActive) continuation.resume(result)
            }
        }
    }
    withContext(Dispatchers.Default) {
        if(encoded.isNullOrBlank()||encoded=="null")null else {
            val html=JSONTokener(encoded).nextValue() as? String
            require(html!="__QZTC_TOO_LARGE__") { "课表页面过大，请重新打开学期后重试" }
            html?.takeIf { it.isNotBlank() }
        }
    }
}

private enum class QnuTimetableKind(val label: String, val pageButton: String) {
    PERSONAL("个人课表", "个人课表"),
    CLASS("班级课表", "班级课表"),
}

private const val READ_TIMETABLE_HTML_SCRIPT = """
(() => {
  const docs = [];
  const collect = (doc) => {
    if (!doc || docs.includes(doc) || docs.length >= 32) return;
    docs.push(doc);
    for (const frame of doc.querySelectorAll('iframe, frame')) {
      try { collect(frame.contentDocument); } catch (e) {}
    }
  };
  collect(document);
  const preferred = docs.find(doc => doc.querySelector('#timetable, table.infolist_hr')) || docs[0];
  const html = preferred?.documentElement?.outerHTML || '';
  return html.length > 2000000 ? '__QZTC_TOO_LARGE__' : html;
})();
"""

