# Android 工程

这是泉州师范学院课程表 App 的 Android Studio 工程入口，使用 Kotlin、Jetpack Compose 和 Gradle。工程可以直接在 Android Studio 中打开、运行和构建。

## 当前内容

- app/：可运行的 Compose 应用入口，包含今日、周课表、我的、导入、同步、变化、提醒、快照和导出流程；
- core/domain/：课程、课次、周次、校历日期和变化等领域基础；
- core/data/：Room 数据基础与仓储测试；
- integration/qnu/：泉师页面导入、解析和脱敏 fixture；
- integration/qnu-android/：Android 侧课表地址校验、WebView 会话读取、HTTPS 获取和页面状态识别；
- core/ui/、feature/：共享视觉基础与课程、设置功能模块。

当前目录不是最终页面实现，也不规定后续视觉或液态玻璃技术。产品目标以 ../docs/产品规划.md 为准，研究和设计探索见 ../references/。

教务获取链路已通过合成 Cookie、脱敏 GBK 页面和 Android 模拟器测试。真实登录、验证码、会话过期、后台调度和教务页面变化仍需在用户自己的账号与设备上验证；测试与日志不得保存真实凭据或完整个人课表。

校园地图现已接入本地轻量地图：WebViewAssetLoader 加载 `feature/timetable/src/main/assets/offline-campus/app.html`，底图、SVG 操场、地点、标签和步行路网均在设备上运行；地图不调用服务器、高德 API 或远程 CDN。入口为“我的 / 校园地图”，课程详情中的地点导航也复用此页面。用户点击“地图软件导航”时才交给已安装的高德地图或系统浏览器。

地图首次安装的数据来自 2026-09-13 19:33 导出的最新编辑文件，之后保留本机编辑。使用“地图编辑 / 导入编辑、导出编辑”通过系统文件选择器迁移；桌面浏览器未导出的修改不会自动同步。旧版地点名称映射仍保留，课程地点导航会读取自定义别名。旧 Canvas 及 API 代码作为历史实现保留，当前入口不调用它们。

校历导入支持系统日历只读获取，以及本地内置的 2025、2026 年国务院日期；未内置年份明确提示，绝不推测补班日期。系统日历读取在 IO 调度器运行，结果仅加入当前学期缺失的日期，已有手动修改不覆盖。调休日若未提供补课星期，需要在校历中指定后再按学校安排使用。导入只是填入草稿，点击“保存学期与校历”后写入 Room。

## 本地构建

前置条件：JDK 17 或 21，以及 Android SDK Platform 34 / Build Tools 34.0.0。
当前 Gradle/Kotlin 配置请使用 JDK 17 或 21；本机 JDK 25 会在 Gradle 初始化阶段失败。

    cd android
    .\gradlew.bat test lint :app:assembleDebug :app:assembleRelease

## 安全边界

不得把真实账号、密码、Cookie、Token、个人课表、签名文件、local.properties 或构建产物提交到仓库。读取系统日历只用于识别节假日和调休名称，不得把完整私人日程写入日志或测试样本。
