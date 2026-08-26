---
status: accepted
---

# V1 采用 Android 原生技术栈

V1 只交付 Android 客户端，并采用 Kotlin、Jetpack Compose、Room、WorkManager 与 Android Keystore，不继续使用原 PRD 中的 Flutter 方案。产品依赖教务 WebView 会话、后台同步、通知和安全凭据等 Android 平台能力，原生方案能减少桥接与插件依赖，更便于控制内存、安装体积和厂商后台兼容性；iOS 客户端延后评估。
