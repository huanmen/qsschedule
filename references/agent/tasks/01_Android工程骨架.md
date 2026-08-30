# 任务包 01：Android 工程骨架

状态：已由本地环境完成，云端代理不要重复执行。

## 目标

建立最小可编译 Android 工程，验证 Gradle wrapper、Kotlin、Jetpack Compose、模块依赖和构建链路。不实现任何业务页面、领域逻辑、数据读写或教务接入。

## 已建立内容

1. `android/` Kotlin Android 工程和 Gradle wrapper；
2. version catalog；
3. `app`、`core:domain`、`core:data`、`core:ui`、`integration:qnu`、`feature:timetable`、`feature:settings` 模块；
4. 包名 `cn.qztc.timetable`；
5. 单 Activity 与空 Compose content；
6. Java 17 字节码目标、Android SDK 34、minSdk 26；
7. Windows 中文路径构建兼容处理。

## 明确未实现

- 今日页、周课表、课程详情和个人页；
- 导航流程、假数据和视觉主题；
- 领域模型、Room、仓储、同步和变更工作流；
- WebView、网络登录、解析器、凭据和云服务；
- 液态玻璃、动态背景和截图能力。

## 验证

```bash
cd android
./gradlew test lint assembleDebug
```

后续任务必须在现有工程上增量开发，不重新生成项目或一次性实现整个 App。
