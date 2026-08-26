# Android 工程

泉州师范学院课程表 Android 客户端的可编译工程骨架。工程采用 Kotlin、Jetpack Compose 和多模块结构，只建立开发边界，不实现业务页面、数据读写或教务系统接入。

## 模块

- `app`：应用入口和后续功能装配位置；当前启动后不渲染业务内容。
- `core:domain`：预留领域模型与用例边界。
- `core:data`：预留本地数据、仓储和同步实现。
- `core:ui`：预留主题、通用组件和动效基础设施。
- `integration:qnu`：预留泉师教务系统适配实现。
- `feature:timetable`：预留今日页、周课表和课程详情功能。
- `feature:settings`：预留个人页与设置功能。

## 本地构建

前置条件：JDK 17 或更高版本，以及 Android SDK Platform 34 / Build Tools 34.0.0。

```powershell
cd android
.\gradlew.bat test lint assembleDebug
```

通常情况下，Debug APK 输出到 `app/build/outputs/apk/debug/app-debug.apk`。当 Windows 工程路径包含中文时，构建脚本会把生成物转移到 `%USERPROFILE%/.gradle/qztc-timetable-build/`，以避开 Java 测试进程的路径编码问题；Gradle 日志会显示实际输出位置。

## 当前边界

- 没有实现今日页、周课表、课程详情或个人页。
- 没有领域模型、数据库、仓储、网络请求、教务解析和后台任务实现。
- 没有加入演示数据、视觉主题或液态玻璃组件。
- 业务实现应按仓库中的任务包逐项完成，每个任务独立验证和提交。
