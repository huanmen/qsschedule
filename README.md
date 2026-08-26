# 泉州师范学院课程表 App

Android 多模块工程骨架已建立，尚未实现业务功能。V1 首发 Android 8.0+，只面向泉州师范学院，采用本地优先架构。后续使用 Cursor Cloud Agent 按少量阶段推进，每个阶段提供目标和必要边界，具体实现与视觉方案由代理结合现有代码自主决定。

## 当前入口

- `当前项目状态.md`：已确认决策、当前阶段、文档结构和下一步；
- `AGENTS.md`：Cursor 本地/云端代理必须遵守的项目规则、模型报告和安全边界；
- `docs/agent/项目上下文摘要_V1.0.md`：低 token 入口，只包含冻结决策和实施顺序；
- `docs/agent/执行路线图与完成定义_V1.0.md`：任务依赖、当前状态、人工门禁和整个 V1 的完成口径；
- `docs/agent/云端代理运行手册_V1.0.md`：分支、模型、任务提示词和验证流程；
- `docs/agent/云端任务提示词模板.md`：只读审查、开发和模型查询的可复制提示词；
- `docs/agent/tasks/`：可独立派发给云端代理的阶段目标；
- `课程表APP产品需求文档_V1.5.md`：唯一有效 PRD，仅维护 Markdown；
- `docs/design/页面框架与设计自由度_V1.0.md`：简洁页面地图、核心流程和可自由设计范围；
- `docs/design/主推方案_焦点镜片_V1.0.md`、`docs/design/备用方案_静水浮层_V1.0.md`：既有视觉与动效参考；
- `docs/design/界面排版与布局_V1.0.md`、`docs/design/线框图与交互说明_V1.0.md`：可选的详细设计参考；
- `docs/design/前端原型设计要求_V1.0.md`：供任意原型设计 AI 使用的页面、状态、视觉和交付要求；
- `docs/research/`：液态玻璃、技术实现、页面方案和泉师 MHT 结构调研；
- `android/integration/qnu/src/test/resources/fixtures/`：由真实离线页面提取的脱敏 GBK 课表样本。

Android 工程位于 `android/`，当前只提供可编译骨架；后续再逐步加入解析器、本地数据、页面、同步和材质能力。`web/` 落地页远程分支不属于当前 Android 产品实现，不要与主线混合。

历史 PRD、Word、ADR、史莱姆临时研究和其他旧稿不保留在当前工作区；已跟踪内容可从 Git 历史恢复。
