# 交接文档：HTML 原型 → Compose 实现

> 读者：负责把原型实现为 Android 页面的代理（Codex）。
> 配套任务拆解见 `prototype/任务安排_原型实现.md`。

## 1. 权威来源与优先级

1. **业务验收**：`docs/产品规划.md`（流程、安全边界、完成判断）——与本文冲突时以它为准；
2. **视觉与交互基准**：`prototype/index.html`（浏览器打开即可操作对照，桌面打开左侧有演示控制栏）；
3. **本文**：把原型的 CSS/JS 规格翻译成 Compose 术语，数值均为定稿值；
4. `references/` 下的研究文档只作背景，不是规范。

当前阶段**网页解析已搁置**：UI 一律使用假数据仓库（demo 数据），不得依赖 `integration:qnu` 的页面结构；数据接口走 `core:domain` 模型。

## 2. 已落码的设计系统（core:ui，勿另起炉灶）

以下文件已建好，数值与原型一一对应，实现页面时**直接引用，不要重复定义**：

| 文件 | 内容 |
|---|---|
| `core/ui/.../theme/QztcColors.kt` | 浅/深两套完整色板 `QztcLightColors/QztcDarkColors`、8 色课程板 `CoursePalette`、`LocalQztcColors` |
| `core/ui/.../glass/GlassSettings.kt` | `GlassQuality` 三档、`GlassRole` 双层、用户可调参数与默认值、`LocalGlassSettings` |
| `core/ui/.../glass/GlassSurface.kt` | 全项目唯一玻璃表面入口（当前为半透明脚手架实现，T5 在内部替换渲染） |
| `core/ui/.../motion/MotionSpec.kt` | 全部动效时长与贝塞尔（按压、水滴相位、光扫、彩边周期…） |
| `app/.../QztcApp.kt` | 主题 + 三 Tab 骨架（底栏暂为 Material NavigationBar，T5 换玻璃 Dock） |

### 2.1 排版（sp）

| 角色 | 字号/行高 | 字重 | 用途 |
|---|---|---|---|
| time-focus | 29/34 | 800 | 聚焦卡大时间（tabular-nums） |
| page-title | 22/28 | 800 | 页面标题、详情课程名 |
| section | 12/16 | 700 | 分组标签（letterSpacing 2sp，mut 色） |
| course-title | 15/20 | 600-700 | 课程名（行内单行省略） |
| body | 13-14/20 | 400-500 | 教室、教师、说明 |
| meta | 11-12/16 | 500-600 | 周次、节次、同步时间 |
| compact | 9.5-11/13 | 600-700 | 周课表课块与表头 |

数字对齐处一律 `fontFeatureSettings = "tnum"`。字号不随视口连续缩放；系统字体放大时增高滚动，不缩字。

### 2.2 间距与形状（dp）

- 间距节奏：4 / 8 / 12 / 16 / 20 / 24 / 32；页面左右边距 16（手机基准 393dp）；
- 圆角：功能层玻璃 22-24、内容层卡片 18-20、周课块 10、胶囊 full；卡不嵌卡；
- 触摸目标 ≥ 48dp（图标本体 20-24）。

## 3. 玻璃系统

### 3.1 分层规则（硬约束）

| 表面 | 层 |
|---|---|
| 顶栏、底部 Dock、水滴菜单容器、Sheet、按住预览按钮 | FUNCTIONAL |
| 聚焦卡、课程行、周课块、表头/时间栏/午间带、详情分段、变更卡、同步卡 | CONTENT |
| **"我的"整页、教务 WebView、快照正文、通知** | 永远实色，无玻璃无背景 |

玻璃不叠玻璃；同屏 backdrop 采样源只建一个；静止状态不呼吸不扫光。

### 3.2 三档行为

| 档位 | 条件 | 表现 |
|---|---|---|
| FULL_LENS | API 33+ 且未降级 | backdrop 采样 + 模糊(参数) + 饱和 1.8 + 折射扭曲 + 色散描边 + 按压光扫 + 微噪点 |
| BLUR_TINT | API 31-32 | backdrop 模糊 + 色调 + 描边，无折射/色散/光扫 |
| SOLID_SURFACE | API 26-30 / 低内存 / 户外 | 实色 + line2 描边；`GlassSettings.outdoorReadable=true` 时强制 |

三档 DOM/操作路径完全一致，只换材质与动效；这是验收红线。

### 3.3 参数语义（对应原型 CSS 变量）

- 功能层背景 = `glassFunctionalBase` 以 `functionalAlpha+0.17 → functionalAlpha-0.18` 做 135° 渐变两端；模糊 `functionalBlur`（默认 13dp）；
- 内容层背景 = `glassContentBase` alpha `contentAlpha`（默认 .50）；模糊 `contentBlur`（默认 14dp）；
- 描边 `glassBorder` 1dp + 顶部内侧 1dp 高光 `glassHighlight` + 底部内斜面阴影 + 双层投影；
- 微噪点：静态噪声位图叠加，alpha ≈ 0.045（消色带）；
- 色散：细 1.4dp 彩虹 conic 描边只出现在 FULL 档功能层边缘，opacity .4（深色 .5），screen 混合。

### 3.4 Android 技术路线建议

- backdrop 采样底座：优先评估 [chrisbanes/Haze](https://github.com/chrisbanes/haze)（稳定版）；不合适则 RenderNode/`Modifier.blur` 自研。**业务页面只准调 `GlassSurface`，第三方 modifier 封装在 core:ui 内**；
- 折射/色散：API 33+ `RuntimeShader`（AGSL）作用于采样结果；折射用低频噪声位移（原型 feTurbulence baseFrequency 0.009/0.015、位移 scale 14 的观感）；
- 按压光扫：`drawWithCache` + 一次性 550ms 线性渐变高光带扫过（-170%→190%），pointer down 触发，禁循环；
- 噪点/色散描边：普通 draw 层即可，不进采样管线。

## 4. 关键交互规格

### 4.1 今日页课程行：选中 → 水滴菜单

状态机：`未选中 --点击--> 选中(光边) --再点--> 菜单展开 --再点/外点/滚动--> 收起(仍选中)`；点另一行 = 关旧菜单 + 选新行。

**选中光边**：accent 1.6dp 描边 + 柔和投影；FULL 档为旋转 conic 彩边（周期 3400ms，`SELECTED_EDGE_SPIN_MS`），reduceMotion 停转保留静态描边。**不显示"已选中"等文字。**

**水滴菜单时序**（`MotionSpec` 已有常量；容器与课程行**同高同圆角 18dp**，打开时测量实际行高）：

| 时刻 | 相位 | 细节 |
|---|---|---|
| 0ms | 弹开间距 + 凝聚 | 行下方高度 0→行高+14dp（180ms ease）；水滴在**点击点 X**（clamp 12%-88%）的行底边凝出，水滴形=尖端朝上圆肚朝下，scale 0→1，120ms `DropCondense` |
| 110ms | 坠落 | translateY 至容器底，重力式 `DropFall` 180ms，纵向拉长 scale(0.9, 1.32) |
| 300ms | 落地铺开 | 水滴压扁消失 scale(1.9, 0.35)；左右溅两颗 7dp 水花（抛物线 380/360ms）；液面从落点 X 沿底部漫开（宽 26dp→全宽，`PoolSpread`）同时涨满容器高（12dp→行高，`PoolRise` 延迟 50ms）；容器整体 scaleY 0.9→1.045→1 弹性起伏（origin 底边） |
| ~420ms | 按钮浮上 | 详情/提醒/导航 三按钮 translateY 9dp→0 + 渐显，逐个延迟 40ms |

液滴/水花/液面用 metaball 手法融合（自绘 Canvas：高斯模糊+alpha 阈值，或近似的重叠圆过渡）；**reduceMotion / SOLID 档直接展开容器不放水滴**。收起 = 高度 0（170ms）后移除。

按钮去向：详情=课程详情页（共享课程色面+标题过渡）；提醒=BottomSheet（全局默认+本课覆盖）；导航=操作 Sheet（打开地图/复制教室）。TalkBack：行自定义操作提供"打开课程菜单"，三按钮为可聚焦节点。

### 4.2 周课表

- 周一至周日**始终同屏**，只竖向滚动；横向手势方向锁定后=切周（阈值 60dp），绝不横向平移网格；
- 列宽：无周末课时周六/日收窄为 0.55 份；时间栏 44dp；
- 单节行高 58dp，连堂合并为一块；午间无课自动折叠为 30dp 带（点击展开 64dp），任一午间节次有课强制展开；
- 表头/时间栏/午间带/角落格都是 CONTENT 玻璃底衬（8dp 模糊），自定义壁纸下文字加光晕（见 §5.3）；
- **左上角角落格 = 变化预览按钮显隐开关**：仅当周=本周且有待处理变化时出现；faint 色小眼睛图标、与邻格同材质；有待处理时右上 6dp 橙点；开=accent 色。预览按钮默认**隐藏**；
- 按住"看变化后"：按下立即换预计算的变化后状态（调课块移动+原时段虚框"已调至…"、停课划线+"停"角标），松手立即恢复；旁附"切换"钮给不便长按用户；预览态顶端有橙色提示胶囊；预览期间禁止写数据；
- 顶栏只显示"第 N 周"+（本周 / 回本周胶囊），不显示日期范围；点标题开周次选择 Sheet；
- 点日期表头跳到今日页查看该天。

### 4.3 其他

- 顶栏滚动响应：列表 scrollTop>12dp 时功能层玻璃加厚（渐变两端都到高 alpha + 投影加深），300ms 过渡；
- Dock：共享玻璃底座 + 单个选中胶囊移动（`DockPill` 贝塞尔）；
- 聚焦卡：状态机 Before/In/Between/AfterLast/NoClass（原型左栏 6 个时间场景全要能重现）；时间按分钟界更新，不逐帧；
- 变更中心（壳）：账本式前后对照（"变化前"删除线灰/"变化后"橙），应用/忽略需确认，应用后 Snackbar 撤销 + 处理记录里可撤销；数据先用内存假 ChangeSet。

## 5. 背景系统

### 5.1 内置场景（双主题）

浅色晨空：垂直渐变 `#7FC4E4→#A9D9E9(34%)→#EFE0CB(68%)→#F6CFA2` + 右上日光辉 + 3 朵模糊漂云（90-150s 往返，`bg-static`/reduceMotion 暂停）+ 底部两层圆顶远山（`#8DB9A4→#6D9C88` / `#A6C8B4→#84AB96`）。
深色夜空：`#060D1D→#0C1830(42%)→#1A2A4A(78%)→#2C3A58` + 左上月亮（64dp 本体+辉光，置于顶栏后方避开网格）+ 15 颗散点星 + 深色远山。
实现建议：一次性 Canvas/Brush 绘制 + 云用两三个低频动画偏移；禁逐帧分配对象。

### 5.2 自定义壁纸

- 入口：个性化 › 背景 › 自定义图片；系统 Photo Picker 选图；
- 裁剪：手机屏比例取景框（393:852），图片 cover 铺放，拖动平移选保留区；平移量→`background-position` 百分比换算：`coverScale=max(frameW/imgW, frameH/imgH)`，溢出 `ov=img*coverScale-frame`，`Δpct=-Δpx/ov*100`（clamp 0-100，无溢出轴锁 50%）；
- 应用后按主题叠遮罩：浅色 `白 .30→.13(38%)→.26` 垂直渐变；深色 `#060C12 .54→.30(38%)→.58`；
- 壁纸模式下场景层全部隐藏；"关闭背景"/户外模式隐藏整个背景层。

### 5.3 壁纸下的可读性

裸文字（分组标签、进程线文字、状态栏、表头/时间栏文字）加光晕 text-shadow：浅色 `rgba(255,255,255,.85)`、深色 `rgba(4,10,16,.85)`，8dp 扩散；分组标签升为 ink 色。Compose 用 `Shadow(color, blurRadius)` 或双层描绘。

## 6. 玻璃参数设置（T8）

DataStore 字段：`theme(system/light/dark)`、`glassQuality(auto/full/blur/solid)`、`fnAlpha .15-.80`、`fnBlur 0-30dp`、`ctAlpha .20-.95`、`ctBlur 0-30dp`、`bgSource(scene/image)`、`bgImageUri`、`bgPosX/Y`、`bgMotion(dynamic/static/off)`、`outdoor`、`reduceMotion(另需读系统设置取或)`、`homeDestination`。
调节页四条滑杆实时生效（改 `GlassSettings` 即全局生效，无需重建页面）+"恢复默认"；"我的 › 玻璃透明度"行显示当前两层透明度值。

## 7. 验收清单（每任务完成后自查）

- [ ] 三档 + 户外 + reduceMotion 下操作路径一致、信息不减少；
- [ ] 正文对比度 ≥ 4.5:1，图标/边界 ≥ 3:1（壁纸最差区域抽查）；
- [ ] 变更状态有文字/图标，不只靠颜色；
- [ ] 触摸目标 ≥ 48dp；TalkBack 能完成选课、菜单、预览切换；
- [ ] 静止无常驻动画；滚动、切周、水滴动画在模拟器无肉眼掉帧；
- [ ] `./gradlew.bat test lint assembleDebug` 通过；
- [ ] 无账号/Cookie/真实学号/个人课表进入代码、资源、测试或截图。

## 8. 明确不做 / 禁止

- 不做：云账号、多学校、视频背景、实时史莱姆物理、拖拽改课（SleepDown 的编辑模式超出 V1）；
- 禁止：给"我的"加玻璃/背景/头像卡；课程文字放进折射区；每张课程卡独立采样；把第三方玻璃库暴露给业务页面；伪造同步进度百分比。
