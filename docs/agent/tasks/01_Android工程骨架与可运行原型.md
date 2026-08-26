# 任务包 01：Android 工程骨架与可运行原型

## 目标

创建最小可运行 Android 工程，证明 Gradle、Compose、模块依赖和云端构建链路可用。不接入真实教务系统，不实现完整业务。

## 输入

- `AGENTS.md`
- `docs/agent/项目上下文摘要_V1.0.md`
- `课程表APP产品需求文档_V1.5.md` 第 7 章和第 8 章

## 实施要求

1. 在 `android/` 创建 Kotlin Android 工程和 Gradle wrapper；
2. 使用 version catalog 管理插件和依赖版本；
3. 创建 `app`、`core:domain`、`core:data`、`core:ui`、`integration:qnu`、`feature:timetable`、`feature:settings`；
4. 包名暂用稳定、可替换的 `cn.qztc.timetable`；
5. 使用单 Activity + Compose 导航壳；
6. 用本地假数据显示今日、周课表和我的三个入口；
7. 周课表整周同时可见，只允许竖向滚动；
8. “我的”使用实色设置列表；
9. 设计 `GlassSurface` 的接口和 `SOLID_SURFACE` 实现，不写 shader；
10. 添加最小 domain 单元测试和 Compose 导航测试；
11. 不添加 WebView、网络登录、真实凭据或云服务。

## 验收

```bash
cd android
./gradlew test
./gradlew lint
./gradlew assembleDebug
```

回复必须包含实际 model slug、模块依赖图、构建结果和未解决风险。
