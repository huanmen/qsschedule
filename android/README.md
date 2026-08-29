# Android 工程

这是泉州师范学院课程表 App 的 Android Studio 工程入口，使用 Kotlin、Jetpack Compose 和 Gradle。工程可以直接在 Android Studio 中打开、运行和构建。

## 当前内容

- app/：应用入口，当前没有完整产品页面；
- core/domain/：课程、课次、周次和变化等领域基础；
- core/data/：Room 数据基础与仓储测试；
- integration/qnu/：泉师页面导入、解析和脱敏 fixture；
- integration/qnu-android/：Android 侧课表地址校验、WebView 会话读取、HTTPS 获取和页面状态识别；
- core/ui/、feature/：后续实现可以使用的工程边界，是否保留或调整由实现方根据职责决定。

当前目录不是最终页面实现，也不规定后续视觉或液态玻璃技术。产品目标以 ../docs/产品规划.md 为准，研究和设计探索见 ../references/。

教务获取链路已通过合成 Cookie、脱敏 GBK 页面和 Android 模拟器测试。真实登录、验证码、会话过期、后台调度和教务页面变化仍需在用户自己的账号与设备上验证；测试与日志不得保存真实凭据或完整个人课表。

## 本地构建

前置条件：JDK 17 或更高版本，以及 Android SDK Platform 34 / Build Tools 34.0.0。

    cd android
    .\gradlew.bat test lint assembleDebug

## 安全边界

不得把真实账号、密码、Cookie、Token、个人课表、签名文件、local.properties 或构建产物提交到仓库。
