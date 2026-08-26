# 任务包 02：泉师 HTML 解析技术验证

## 目标

在 Android UI 之前验证泉师教务课表 HTML 是否能稳定转换为项目领域模型。这是最高优先级技术风险。

## 实施要求

1. 读取 `AGENTS.md`、项目摘要和 PRD 数据模型；
2. 在 `integration:qnu` 实现纯 Kotlin 解析边界，不让 domain 依赖 DOM 或网页字段；
3. 解析课程名、课程号、教师、教室、星期、节次、周次、单双周和连续节次；
4. 覆盖补课、调课、停课、代课、教师/教室变化和冲突；
5. 支持页面声明的 UTF-8、GBK 等编码；输入边界应保留原始字节而不是假设 String 编码已经正确；
6. 添加脱敏或合成 fixture，不允许提交个人学号、账号、密码、Cookie 或真实截图；
7. 为每个规则增加单元测试，并测试空表、未知字段和解析失败；
8. 输出标准的 `Course`、`CourseMeeting`、`ClassOccurrence` 和 `ScheduleException` 候选数据。

## 禁止

- 不登录泉师教务系统；
- 不把真实会话信息放进 fixture；
- 不在本任务实现 WorkManager、WebView 或 UI；
- 不把 HTML 解析逻辑放到 `core:domain`。

## 验收

```bash
cd android
./gradlew :integration:qnu:test
./gradlew test
```

必须报告无法确认的页面规则，并给出需要用户补充的脱敏样本类型。
