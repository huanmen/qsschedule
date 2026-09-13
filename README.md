# 泉州师范学院课程表 App

这是一个面向泉州师范学院学生的 Android 课程表项目。项目已包含可运行的 Compose 界面、泉师教务导入、历史学期切换、本地变更确认与会话受限的后台检查；发布前仍需真实设备与学校账号验证。

## 先看什么

- docs/产品规划.md：唯一的产品目标、核心流程、安全边界和完成判断；
- AGENTS.md：实现代理需要遵守的项目级规则；
- 当前项目状态.md：当前代码、资料层级和未完成事项；
- docs/发布与验证.md：构建、CI 与发布前的验证范围；
- PRIVACY.md：本地数据、凭据和会话的处理边界；
- android/：可由 Android Studio 打开和构建的 Android 工程。

## 辅助资料

references/ 保存历史研究、设计探索和代理协作资料。它们只用于了解背景、发现可行性或对比方案，不是产品规范，不要求复刻其中的界面、液态玻璃技术、组件库、API 或架构。

## 当前工程状态

- Android 工程可直接在 Android Studio 打开；
- 已实现今日、周课表、设置、教务导入、学期切换、学期校历（放假/调休）、Room 持久化、变更确认/恢复和同步记录；
- 放假与调休日可从系统节假日日历只读获取，或填入国务院已公布安排，不会写入系统日历；
- 自动同步只在已有加密会话保持有效时执行，不会在后台使用账号密码登录；
- 已接入未来 7 天上课提醒、变化通知、本地快照、网页课表截图和用户主动 JSON/ICS 导出；这些功能仍须在目标设备、通知权限与学校 VPN 环境中完成发布前验证；
- references/ 中的研究和历史资料不属于当前产品规范。

## 构建

    powershell -ExecutionPolicy Bypass -File scripts/Verify-Android.ps1

提交前也可单独执行仓库敏感信息检查：

    powershell -ExecutionPolicy Bypass -File scripts/Verify-Repository.ps1
