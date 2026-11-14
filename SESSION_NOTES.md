# SESSION_NOTES

- 当前目录：`C:\Users\HP\Desktop\liteprojects\课程表`（本仓库分支 `feat/html-app-redesign-20261003`，HEAD `c0db389`）
- **真正要提交的仓库是另一个**：`C:\Users\HP\Desktop\liteprojects\qsschedule-public`，分支 `feat/zhoukemeng-20261030`，HEAD `b786ef8`
- 本文件只对「课程表 → qsschedule-public」这条线有效；本目录的 git 状态**不代表** qsschedule-public 的提交范围

## 目标

1. 把「舟可梦」这批该提交的提交掉；
2. 然后读 `output/imagegen/zkm-siesta-tidecourt`（提示词 + 参考图），做一个**可旋转翻看的小镇场景**，至少容纳 15 个小人。

## 已完成

- qsschedule-public 里 7 个 Kotlin 文件已提交（相关提交 `caf6f36`）：GlassSurface、StudyScreen、QztcApp、QztcSurfaces、QztcControls、MineGalleryTest、AssistantContext
- 参考素材目录已就位：`qsschedule-public\output\imagegen\zkm-siesta-tidecourt\`（`01-overview.png`、`02-interiors*.png` 及对应 `.prompt.txt`，多个 webp 预览）

## 待提交（qsschedule-public）

- 未跟踪：`YardScene.kt`、`assets/zkm/yard/`、`chibi*.py`、`yard*.py`、`yard_pack.py`、`hd_hair.py`、`hd.py`、`hd_ops.py`、`review.py`
- 已修改：`generate*.py`、`quickview*.py`、`roster*.py`、`vox*.py`、`voxlib*.py`
- **范围待确认，不要 `git add -A`**：`docs/OCT*`、`server/`、`web/`、`README.md`、`PRIVACY.md`、`.gitignore` 与本批无关；`x.year` 疑似误生成；`server/qsschedule/downloads/` 疑似构建产物

## 待办

1. 先划定提交范围（只 `git add` 舟可梦相关），给出 `git status --short` 预览，等用户点头再提交
2. 提交后读 `output/imagegen/zkm-siesta-tidecourt` 下的 `.prompt.txt` 与参考图
3. 实现小镇场景：可 360° 旋转/翻看、小人间距不重叠、至少 15 个站位
4. 验证：`./gradlew :feature:campusbuddy:testDebugUnitTest`，再 `git status --short` 确认工作区干净

## 已知坑

- 会话里混着两个仓库：任何"工作区状态"必须写明是哪个目录跑出来的
- `/pickup` 只认本文件的「待办」，不要重新扫 1976 条改动

## 断点 2026-11-01

- qsschedule-public 实际在 `feat/zkm-tidecourt-20261031`；舟可梦已在 `3cb82c1` 提交，小镇场景已在 `3dc75cd..d48d016` 实现（可旋转、剖开房屋、49 站位、默认 15 个小人）
- 无头 Chrome 检查：无脚本错误；nav 自检 unreachable/close/noRoute 均为空，仅 `east-bench` 接近点距 0.95（阈值 0.8）
- `:feature:campusbuddy:testDebugUnitTest` 61 通过 / 0 失败
- 未处理（与本批无关，未提交）：`docs/competition-cards/*.png`、`docs/oct13-*`、`server/qsschedule/downloads/`、`x.year`
- 待人工：真机 WebView 上看帧率与触摸旋转

## 断点 2026-11-01 23:08
- 进行中：继续按参考图还原小镇的视觉外观；用户明确不接受“能运行就算完成”，当前仍未达到参考图效果，不能交付为已完成。
  - 目标：以 `output/imagegen/zkm-siesta-tidecourt/01-overview.png`、`02-interiors-v2.png`、`03-dusk.png` 及制作说明为准，完成可旋转、可剖开房屋、至少 15 个小人的小镇；测试期全图鉴可见、所有种类容易遇到，最终通过 ADB 更新手机。
  - 工作仓库：`C:\Users\HP\Desktop\liteprojects\qsschedule-public`，分支 `feat/zkm-tidecourt-20261031`；本笔记在“课程表”目录，不能混淆两仓库。
  - 已完成回顾：`d48d016` 提交叶团/灌木/院落绿植；用户真机确认启动、旋转和房屋剖开成功，但外观还原不合格。旧版浏览器检查为 49 个站位、默认 15 个实例，不能算 15 种角色（当前图鉴 14 种）。
  - 已完成回顾：`ee4fd90` 提交 Debug 测试模式，图鉴全彩、名称/介绍/360° 预览可见且不伪造收服记录；校园各物种等概率，练习按顺序轮换全部物种（正式模式仍按原稀有度）。此前 62 个单元测试通过；新包已构建，但安装报 `No connected devices!`，最后一次 ADB 列表为空，并未装到手机。
  - 未提交进展：`yard.js` 改为混合长短石砖与中央环形铺装、底座深度 -2.7、新增管线、扩大树冠；`plaza.js` 移除舞台背板并加花箱、移除阳伞并加果汁杯；这些新改动尚未渲染、导航验收或运行测试。
  - 视觉差距：相机与参考不一致，咖啡屋主立面/阳台朝向、建筑比例、台地/池岸层次、植被密度与材质光照仍需对照；不要只加摆件就声称还原。前一次“截图完整”的结论不可靠，竖屏有裁边；绿色网格来自 `debug=nav`，外观对比必须关闭。
- 下一步：调整 `qsschedule-public/android/feature/campusbuddy/src/main/assets/zkm/town/main.js:67` 的初始相机与全景取景，用无导航覆盖层的方形截图对照 `01-overview.png`，同时检查刚改的石砖是否出现环形接缝/空洞及树冠遮挡，再逐项继续还原。
- 验证：`python "$env:TEMP\town_check.py" "C:\Users\HP\Desktop\liteprojects\qsschedule-public\android\feature\campusbuddy\src\main\assets\zkm\town" "$env:TEMP\town_clean" 0 "tod=day" 900x900`
  - 后续收尾：渲染满意后再验证至少 15 实例、导航/交互与手机竖屏；在 qsschedule-public/android 跑 `.\gradlew.bat :feature:campusbuddy:testDebugUnitTest`，ADB 重连后安装；旧 nav 提醒 `east-bench` 接近点距 0.95 尚未处理。临时渲染脚本/截图在 TEMP，丢失时需要重建。
- 未提交文件（本任务，相对 qsschedule-public）：`android/feature/campusbuddy/src/main/assets/zkm/town/yard.js`、`android/feature/campusbuddy/src/main/assets/zkm/town/plaza.js`；本次另追加 `C:\Users\HP\Desktop\liteprojects\课程表\SESSION_NOTES.md`。其他无关未跟踪文件不动，不用 `git add -A`。

## 断点 2026-11-02 00:05
- 进行中：按参考图还原小镇，功能及测试便利性已推进并装机，但外观仍未达到用户要求的“跟参考图一样”，不可宣布最终完成。
  - 已提交：qsschedule-public / feat/zkm-tidecourt-20261031 / `d38b9c7`；22 文件，本任务源码工作区干净；无关 docs/server/x.year 等未动。
  - 本轮：统一建筑与导航变换；重做咖啡屋朝向/前阳台/开放店面，调整建筑比例；池后高台和台阶、石砌池盆、植被/屋顶/材质细节；全景/全院剖视/昼夜按钮；修复竖屏裁边和小人互穿。
  - 测试期：全图鉴彩色可看、各物种等概率与练习循环；默认庭院预览全部 14 种、至少 15 实例，点测试居民可看图鉴详情；不伪造收服记录或广播测试居民，可关闭；正式模式不启用这些测试便利项。
  - 验证：65 单元测试通过；浏览器 49 站位均可达且无超阈值接近距离，15 小人模拟 120 秒无重叠；实际剖视/掀楼层、原生 ready/roster 桥和竖屏取景通过。截图与 JSON 在 qsschedule-public/output/town-acceptance-20261101/。
  - 手机：9f6a60cb 重新连接，最新 debug APK 已经 adb install -r 成功，保留用户数据；本轮未完成新版真机庭院帧率/美术验收。
- 下一步：从 `qsschedule-public/android/tools/zkm-assets/TOWN_ACCEPTANCE.md:32` 的视觉差距继续逐项对照；重点完善参考图的咖啡屋室内可见陈列、精细材质/软阴影、池岸与喷口及整体比例，不再将自动测试通过当成美术完成。
- 验证：在 qsschedule-public/android 运行 `python tools/zkm-assets/scripts/town_check.py --seconds 120 --output ../output/town-acceptance-20261101`，对比输出与 output/imagegen/zkm-siesta-tidecourt 的 01-overview、02-interiors-v2、03-dusk。
- 未提交文件（本任务）：仅本笔记 `C:\Users\HP\Desktop\liteprojects\课程表\SESSION_NOTES.md`；qsschedule-public 的本任务改动已提交。

## 断点 2026-11-02 06:37
- 进行中：小镇参考图还原继续推进；最新仍是测试迭代，不满足“与参考图完全一样”，不能标记最终美术完成。
  - 仓库：qsschedule-public，分支 feat/zkm-tidecourt-20261031，最新提交 `26ab1dc`（15 文件）；本任务源码已提交，无关文件未动。
  - 本轮结构：修正咖啡屋/工坊/客舍的 U 形及垂直立面关系；池与栈道改到左侧，高台与四级台阶同步移动；底座更厚；导航、座位、门口与实体几何同步。
  - 本轮外观：新增 shore.js 贝壳喷口/流水/水圈；圆头冲浪板、正确立向推车车轮、可见的高气象塔与灯串；加宽并下移遮篷，点心柜/工坊柜台前移，调整树冠以露出水景。
  - 本轮材质：surfaces.js 一张 512px 灰泥/木材/金属/石材图集 + PBR；studio.js 本地生成环境反射，WebGL context 恢复时重建，无外部 HDR 下载。
  - 验证：65 单测通过，APK 构建成功；浏览器 49 站位可达、无 far/deadPortal；15 小人模拟 120 秒全部移动且无重叠；四个视角、剖视/掀层、原生 bridge、竖屏、WebGL 丢失/恢复通过。软件渲染统计 195 calls / 455852 triangles，不等于手机帧率。
  - 对照图：qsschedule-public/output/town-comparison/latest-compare.jpg（参考/本轮前/最新）；完整截图与 report.json：output/town-acceptance-20261102/。
  - 安装状态：最新 APK 为 qsschedule-public/android/app/build/outputs/apk/debug/app-debug.apk，已构建但未安装；最后 ADB 无设备。此前手机安装的是 d38b9c7 版本，不要误称这次已装机。全图鉴/均衡遭遇/全员预览功能保留。
- 下一步：对照参考图继续改 `qsschedule-public/android/feature/campusbuddy/src/main/assets/zkm/town/cafe.js:21` 的单一大坡顶/阁楼体量，使之更接近参考中的高低分段屋顶；同时补可见室内陈列与细部密度，不要仅换相机就宣布还原。
- 验证：在 qsschedule-public/android 运行 `python tools/zkm-assets/scripts/town_check.py --seconds 120 --output ../output/town-acceptance-20261102`；源码修改后再跑 `gradlew.bat :feature:campusbuddy:testDebugUnitTest :app:assembleDebug`。
- 未提交文件（本任务）：仅本笔记 `C:\Users\HP\Desktop\liteprojects\课程表\SESSION_NOTES.md`。临时预览工具 `$env:TEMP\town_render_current.py` 可用，正式回归脚本已在仓库中。

## 断点 2026-11-11 12:55
- 说明：11-02 之后的工作（细节精修、网页知识库、插件可用性、广告辅助诊断、雷达校园地图、1.5.6 发布）没有记在本文件，记录在 `qsschedule-public/docs/ACTIVE-HANDOFF.md` 与 `docs/handoff/`，以及本仓库 `docs/release-1.5.6.md`。接续时先读 ACTIVE-HANDOFF 顶部段落。
- 已完成：
  - qsschedule-public 分支 `codex/android-1-5-6-rc1`，工作区按主题提交为 7 个提交（`5295546`、`5ca96b2`、`b161169`、`d2af503`、`57ca92f`、`441c26c`、`82da9eb`），未推送。
  - 1.5.6（22）已于 11-09 正式发布，小助手和舟可梦在正式版隐藏。
  - 11-11 重跑：app 349 / campusbuddy 75 / timetable 96 / core:data 30 单测全过；town_check 120 秒 PASS，输出在 qsschedule-public/output/town-acceptance-20261111/。
  - Debug APK 已 install -r 到 9f6a60cb（保留数据）；手机当时在用别的应用，没有启动 App，本包未做真机界面验收。
- 未提交（qsschedule-public）：`server/qsschedule/rotate_portal_password.py`（口令最短长度 16→1，待用户确认）；无关的 `docs/competition-cards/*.png`、`docs/oct13-*`、`server/qsschedule/downloads/`、`x.year` 不动，不用 `git add -A`。
- 仍未完成：小镇外观未达参考图一致；角色美术待用户复核；助手校园网教务刷新与提醒通知未端到端验收；助手缺少修改/删除已有日程的工具（目前只有 draft_activity 起草后用户确认）。
- 下一步：用户确认口令脚本改动与是否推送；在真机上验收小院取景、角色外观和助手权限流程；再补 CALENDAR_EDIT 下的修改/删除日程工具（沿用草稿确认流程），之后继续 `qsschedule-public/android/tools/zkm-assets/TOWN_ACCEPTANCE.md` 的视觉差距。
- 验证：在 qsschedule-public/android 运行 `.\gradlew.bat :app:testDebugUnitTest :feature:campusbuddy:testDebugUnitTest :feature:timetable:testDebugUnitTest :core:data:testDebugUnitTest` 和 `python tools/zkm-assets/scripts/town_check.py --seconds 120 --output ../output/town-acceptance-20261111`。
## 断点 2026-11-11 19:10
- 已完成（qsschedule-public，分支 codex/android-1-5-6-rc1，未推送）：
  - 14 个体素小人第二版：方块头 + 原型五官，发型/服装/装备逐人不同，带悬空体素检查；脚本 `android/tools/zkm-assets/scripts/cast.py`，说明在同目录上级 README.md。下午的圆头版（提交 eae76e9）已被替换。
  - 助手新增删除日历活动（确认卡片后才删除）；助手 100 项、app 共 350 项、campusbuddy 75 项单测通过；town_check 120 秒 PASS。
- 未完成：小镇扩建和去火柴盒感（用户允许改布局、要求精致有景深）尚未开始；角色美术待用户看 `android/tools/zkm-assets/out/render_sheet.png`；APK 未安装（连接的是另一台手机 483c31fa）；`server/qsschedule/rotate_portal_password.py` 仍未提交，待用户确认。
- 参考：用户选定画风 pixiv うめ。artworks/120952775、终末地 Q 版 149255904，访问 pixiv 需本机代理 127.0.0.1:7897；参考图在 `android/tools/zkm-assets/ref/style/`（不入库）。用户给过生图 API 密钥，未使用、未写入文件。
- 下一步：按用户对角色图的反馈修角色；然后开始小镇扩建，从 `qsschedule-public/android/feature/campusbuddy/src/main/assets/zkm/town/placement.js` 的三栋建筑布局入手，改动后必须跑 town_check。
- 验证：qsschedule-public/android 下 `python tools/zkm-assets/scripts/cast.py`（无 FLOATING）、`python tools/zkm-assets/scripts/pack.py`（QA OK）、`python tools/zkm-assets/scripts/town_check.py --seconds 120 --output ../output/town-acceptance-20261111c`。

## 断点 2026-11-11 23:50
- 已完成（qsschedule-public，分支 codex/android-1-5-6-rc1，未推送）：角色扩到 20 个；小镇屋顶和窗户细化；调试包里两个插件可见；按两份审查报告修了一批确定的问题；舟可梦引导页重做并换了新生成的看板娘图。详情见 `qsschedule-public/docs/ACTIVE-HANDOFF.md` 顶部段落。
- 验证：app 353、campusbuddy 77 项单测通过；town_check 120 秒 PASS；Redmi K60 Pro（483c31fa）上实测引导页、雷达、图鉴、小院正常。
- 未完成：小镇布局扩建；审查报告里未修的条目（`qsschedule-public/output/review/*.md`）；真机收服/放笼/串门/助手对话未测；`server/qsschedule/rotate_portal_password.py` 仍待用户确认。
- 下一步：先修审查报告里影响大的未修项，从 `qsschedule-public/android/feature/campusbuddy/src/main/kotlin/cn/qztc/timetable/feature/campusbuddy/ui/RadarTab.kt:113` 的定位权限判断开始；然后继续扩充干员和小镇布局。
- 验证：qsschedule-public/android 下 `.\gradlew.bat :app:testDebugUnitTest :feature:campusbuddy:testDebugUnitTest`，`python tools/zkm-assets/scripts/town_check.py --seconds 120 --output ../output/town-acceptance-20261111d`。
- 备注：用户授权可操作手机、可开子代理、可用生图接口（密钥只走环境变量，不写入文件）。

## 断点 2026-11-12 01:00
- 用户给出小镇精致度标杆 `https://github.com/lancheq/cranewick`，并指出水池石头摆放不合理。标准已写入 `qsschedule-public/android/tools/zkm-assets/TOWN_STYLE.md`，改小镇前必读。
- 已完成：水池石头重新构图；舟可梦定位权限说明和收服锁竖屏；均已提交（未推送）并装到 483c31fa。town_check 120 秒 PASS。
- 未完成：TOWN_STYLE.md 最后一节列出的差距（墙面贴图、窗内暖光、屋顶细节、布局扩建、地面材质）；审查报告里未修的助手条目；继续扩充干员。
- 下一步：按 TOWN_STYLE.md 的差距逐项做，从 `qsschedule-public/android/feature/campusbuddy/src/main/assets/zkm/town/kit.js` 的 `wall()` 加窗内暖光和墙面材质变化开始。
- 验证：qsschedule-public/android 下 `python tools/zkm-assets/scripts/town_check.py --seconds 120 --output ../output/town-acceptance-20261112` 和 `python tools/zkm-assets/scripts/town_joinery_check.py`。

## 断点 2026-11-12 18:40
- 已完成（qsschedule-public，未推送）：水池池壁改为整齐砌石、去掉贴墙散石；东区扩建（街道、书店和钟楼、花园、摊位），62 个活动点全部可达；干员多选页 `android/tools/zkm-assets/picker/operator-picker.html`。
- 待用户：在选择页里选出要做的干员，把复制出的名单发回来。
- 未完成：扩建后真机帧率未测（69 万三角形，超预算；测量时手机锁屏）；TOWN_STYLE.md 最后一节的差距；审查报告里未修的助手条目。
- 下一步：用户解锁手机后先量小院帧率，从 `qsschedule-public/android/feature/campusbuddy/src/main/assets/zkm/town/quarter.js` 的 `tower()` 和 `fruitTree()` 减面；然后做用户选出的干员。
- 验证：qsschedule-public/android 下 `python tools/zkm-assets/scripts/town_check.py --seconds 120 --output ../output/town-acceptance-20261112b`、`python tools/zkm-assets/scripts/town_joinery_check.py`。

## 断点 2026-11-12 22:30
- 已完成（qsschedule-public，未推送）：皮肤选择页（352 干员、1115 套造型，带立绘）；换装功能全链路（建模、渲染、打包、小镇、App 详情弹窗），示范皮肤阿米娅「报童」。campusbuddy 82、app 353 项单测通过。
- 待用户：打开 `qsschedule-public/android/tools/zkm-assets/picker/operator-picker.html` 选干员和皮肤，把复制出的清单发回来。
- 未完成：真机未测换装界面和扩建后的帧率（手机锁屏）；小镇其余差距见 TOWN_STYLE.md；助手审查未修项。
- 下一步：拿到清单后在 `qsschedule-public/android/tools/zkm-assets/scripts/cast.py` 里按清单加干员（追加到 CAST 末尾）和皮肤（登记到 OUTFITS），流程见同目录上级 README.md 的“皮肤”一节。
- 验证：qsschedule-public/android 下 `.\gradlew.bat :feature:campusbuddy:testDebugUnitTest`、`python tools/zkm-assets/scripts/cast.py`（无 FLOATING）、`python tools/zkm-assets/scripts/pack.py --method 4`（QA OK）。

## 断点 2026-11-13 02:00
- 用户清单 `C:/Users/HP/Desktop/名单.txt`：332 套造型、201 个干员。工作队列在 `qsschedule-public/android/tools/zkm-assets/picker/queue.json`（status: todo/done）。
- 已完成 14 套（已有 9 个干员的皮肤），已提交未推送；campusbuddy 83 项单测、pack QA、town_check 均通过；未装机（手机锁屏）。
- 剩余 318 套：192 个新干员（六星 108 个）。全部做完约 45MB 图集，需要用户决定分发方式（按需下载 / 分批）。
- 下一步：从 queue.json 里 status=todo 且 star=6 的干员开始，每批约 10 个新干员，流程见 `qsschedule-public/android/tools/zkm-assets/README.md` 的“皮肤”和“新增干员”。新干员必须追加到 CAST、roster.SPECIES、pack.ORDER、Species.kt 回退名单的末尾。
- 验证：qsschedule-public/android 下 `python tools/zkm-assets/scripts/cast.py`（无 FLOATING）、`python tools/zkm-assets/scripts/pack.py --method 4`（QA OK）、`.\gradlew.bat :feature:campusbuddy:testDebugUnitTest`。

## 断点 2026-11-13 23:30
- 已完成（qsschedule-public，未推送）：造型按需下载（App 端、服务器路由、发布脚本）；新增 18 个六星干员共 30 套造型（cast_ext/b01–b03）。队列 44/332。campusbuddy 88、app 353 项单测通过，pack QA OK。
- 未上传：造型包没有传到服务器，服务器路由也没部署。上传前 App 里下载会失败。需要用户同意后运行 `python scripts/Publish-ZkmLooks.py --publish` 并部署 `server/qsschedule/app.py`。
- 未并入：`cast_ext/b04.py`（6 个干员）已写好，`ext_check.py b04` 报死芒出画框，修好后在 `cast_ext/__init__.py` 的 ORDER 末尾加 'b04'。
- 未测：真机（锁屏）、真实网络下载。
- 下一步：修 b04 并登记；继续按 `qsschedule-public/android/tools/zkm-assets/picker/queue.json` 里 status=todo 的六星分批建模，每批 6 个，流程见 `qsschedule-public/android/tools/zkm-assets/README.md` 的“批量新增干员”，子代理提示词模板在 `qsschedule-public/output/modelling/b01.prompt.txt`（output 不入库，丢了就按 README 重写）。
- 验证：qsschedule-public/android/tools/zkm-assets 下 `python scripts/ext_check.py b04`、`python scripts/pack.py --method 4`（QA OK）；qsschedule-public/android 下 `.\gradlew.bat :feature:campusbuddy:testDebugUnitTest`；qsschedule-public/server/qsschedule 下 `python -m unittest test_backend`。

## 断点 2026-11-14 03:00
- 用户授权：造型包上传已同意；之后“自己不断修不断完成”。补充要求：对照官方 Q 版小人取舍皮肤细节（工具 `qsschedule-public/android/tools/zkm-assets/picker/chibi_ref.py`）。
- 已完成（qsschedule-public，未推送）：服务器路由部署、92 个造型包上线并抽查；干员 68 个，队列 92/332；流水线 `scripts/ship.py`、分批 `scripts/dispatch.py`。
- 进行中：b09–b13 五个后台代理在建模（报告在 qsschedule-public/output/modelling/）。回来后对每批跑 `python scripts/ext_check.py bNN`，通过的加进 `scripts/cast_ext/__init__.py` 的 ORDER，再 `python scripts/ship.py`、跑测试、`python scripts/Publish-ZkmLooks.py --publish`、提交。
- 未做：b01–b08 没有对照官方小人复查；真机和 App 内真实下载未测；服务器磁盘只剩约 770MB；小镇其余差距、助手审查未修项。
- 下一步：收 b09–b13；然后 `python scripts/dispatch.py --batches 5 --size 6 --launch` 继续；抽空用 chibi_ref.py 复查 b01–b08。
- 验证：qsschedule-public/android/tools/zkm-assets 下 `python scripts/ship.py`（末行 SHIP 输出 queue 进度）；qsschedule-public/android 下 `.\gradlew.bat :feature:campusbuddy:testDebugUnitTest`。

## 断点 2026-11-14 16:00
- 已完成（qsschedule-public，未推送）：干员 92 个、队列 135/332 已发布；对照工具 `scripts/compare.py`；按官方小人修正了 7 套造型。
- 进行中：b16/b21/b23/b24 已登记并在跑 `scripts/ship.py`（日志 /tmp/ship6.log，可能已丢，重跑即可）；b22 已过检查待登记；b25–b28 四个后台代理在建模。
- 下一步：ship 完成后跑测试、`python scripts/Publish-ZkmLooks.py --publish`、提交；每来一批先 `python scripts/ext_check.py bNN` 和 `python scripts/compare.py bNN`，再加进 `scripts/cast_ext/__init__.py` 的 ORDER；然后 `python scripts/dispatch.py --batches 4 --size 6 --launch` 继续，直到 queue.json 没有 todo。之后用 compare.py 复查 b02–b08。
- 验证：qsschedule-public/android/tools/zkm-assets 下 `python scripts/ship.py`（末行给出 queue 进度）；qsschedule-public/android 下 `.\gradlew.bat :feature:campusbuddy:testDebugUnitTest`。
- 注意：服务器磁盘约 750MB；代理偶发“403 insufficient balance”；批次号不要重用。

## 断点 2026-11-15 02:00
- 已完成（qsschedule-public，未推送，最新提交 b6bada1）：干员 140 个、队列 213/332 已发布。
- 进行中：b28/b29/b31/b32 已登记，`scripts/ship.py --redo reedalter,reedalter__museum,reedalter__flare` 在跑（/tmp/ship8.log）；b33–b37 五个代理在建模。
- 下一步（每一步单独执行并看退出码）：ship 完成后 `.\gradlew.bat :feature:campusbuddy:testDebugUnitTest :app:assembleDebug` → `python tools/zkm-assets/scripts/town_check.py --seconds 60 --output ../output/town-wip` → `python scripts/Publish-ZkmLooks.py --publish` → 提交。新批次：`ext_check.py bNN`、`compare.py bNN` 看图、加进 ORDER。全部建完后按 `qsschedule-public/android/tools/zkm-assets/REVIEW.md` 修待修项，并对照 b04–b09。
- 需要用户处理：服务器磁盘只剩约 480MB，占用在 /tmp 和 /var/log（非本项目）。
- 未测：真机、App 内真实下载。

## 断点 2026-11-16
- 已完成（qsschedule-public，未推送，最新提交 a42e120）：名单 332/332 全部建模上线，212 个干员、333 个造型包、52.8MB 已发布到服务器。没有在跑的代理。
- 下一步：按 `qsschedule-public/android/tools/zkm-assets/REVIEW.md` 修待修项，`python scripts/compare.py b04`…`b09` 对照；修完用 `python scripts/ship.py --redo id,id__outfit` 重渲染，再测试、发布、提交（各自单独执行）。然后继续小镇（减面、精致度、扩建）和两个插件的评审遗留项（`output/review/*.md`）。
- 需要用户处理：服务器磁盘剩 509MB（/tmp、/var/log，非本项目）；`server/qsschedule/rotate_portal_password.py` 的改动是否保留；是否推送。
- 未测：真机上的换装、造型下载、小镇帧率。

## 断点 2026-11-16 晚
- 已完成（qsschedule-public，未推送，最新提交 eebe798）：钟塔与书店脱开并加了回归规则；b04–b09 对照官方小人并修了 8 个角色；真机（22127RK46C，adb 在 C:\Users\HP\AppData\Local\Android\Sdk\platform-tools）验证了换装、造型下载、小镇 29.5 帧。详见 `qsschedule-public/android/tools/zkm-assets/REVIEW.md` 末两节。
- 下一步：REVIEW.md 里的未修项（多萝西耳朵、谬因圆帽、霍尔海雅背面羽翼、b38–b40 三处、流明）；成年男性体型基型；小镇精致度；插件评审遗留项。
- 助手聊天未测：用户给的 free.hiyo.top 接口只允许编程客户端，要求伪装成 DeepSeek Harness 的请求头，这一步没有做，等用户给普通接口或自己在手机上配置。
- 仍需用户决定：服务器磁盘、rotate_portal_password.py、是否推送。

## 断点 2026-11-17
- 已完成（qsschedule-public，未推送）：帕拉斯/红豆/幽灵鲨修正；服务器后台「兑换码与公共API」已部署（含 nginx 规则，均有备份）；App 端兑换码、供应商保存切换、公共API、小镇图标按钮、朝向雷达、长条放笼按钮。详见 `qsschedule-public/docs/ACTIVE-HANDOFF.md` 顶部。
- 注意：服务器上公共API 现在配的是用户的测试接口（dddai），正式使用前要在后台换掉或删除。free.hiyo.top 那个接口要求伪装客户端请求头，没有做。
- 下一步：手机解锁后验证界面（雷达旋转、图标、兑换、供应商切换、公共API 聊天）；之后回到 REVIEW.md 未修项和小镇。
- 验证命令：`server/qsschedule` 下 `python -m unittest discover -p "test_*.py"`；`android` 下 `.\gradlew.bat :feature:campusbuddy:testDebugUnitTest :app:assembleDebug`。

## 服务器磁盘只读检查（采集于服务器时间 2026-11-12 19 点）
- 根盘只剩约 435MB；主要占用是 containerd 24GB、闽南语备份4.3GB、系统目录业务备份2.5GB，不只是临时文件和日志。
- 未执行任何清理/停服。清理候选和容量估计见 qsschedule-public/docs/SERVER-DISK-AUDIT.md；优先构建缓存约2.09GB、核实后的旧临时目录，再处理旧备份。
- 4个停止的 rollback 容器需确认回滚需求；运行中的QQ数据卷不得删除。bili-whale-backup 多次退出码1，原因尚未确认。

## 服务器磁盘清理与备份修复完成（服务器时间 2026-11-12）
- 已授权执行：超过7天未使用的Docker构建缓存、三个旧临时部署目录、闽南语保留7份归档、InterManual保留当前和最新3版本。可用从434MB升至5.0GB；修复并新生成Whale备份后4.7GB，92%。
- 闽南语备份脚本已改为新备份验证后只保留最新7份（包括手动生成份数）；Whale失败是UnicodeEncodeError，JSON导出改为ensure_ascii=True，保留数据不改库。两个服务实际备份均成功，哈希验证通过。
- 未动运行中的业务镜像、卷、QQ数据、回滚容器、日志、snap和其他项目历史备份；Whale原14每日点策略未变，新备份368MB，仍需留意增长。
- 完整记录和原脚本备份位置见qsschedule-public/docs/SERVER-DISK-AUDIT.md文末。

## 断点 2026-11-18
- 已完成（qsschedule-public，未推送）：角色复查表小项、17位成年男性拉高体型、助手5项修复、舟可梦3项修复、小镇窗内暖光。细节在 qsschedule-public/docs/ACTIVE-HANDOFF.md 顶部。
- 下一步：手机解锁并连上后做真机验证；等用户定稀有度权重；继续 REVIEW.md 与 TOWN_STYLE.md 的未完成项、助手评审第3、7–10项。
- 验证命令同前：android 下 gradlew :feature:campusbuddy:testDebugUnitTest :app:testDebugUnitTest --tests "*assistant*"；python tools/zkm-assets/scripts/town_check.py --seconds 60 --output ../output/town-wip。

## 断点 2026-11-19
- 已完成（qsschedule-public，未推送）：舟可梦账号+六星保底（服务器已部署）、图鉴懒加载、真机验证大部分、助手评审3/8/9/10。细节与未验证项见 qsschedule-public/docs/ACTIVE-HANDOFF.md 顶部。
- 服务器公共API仍是用户的测试接口（dddai）；手机上有测试兑换的史尔特尔和报童阿米娅。
- 下一步：真实捕捉验证保底弹窗；小镇其余差距；高个女性体型；等用户意见。

## 断点 2026-11-20
- 已完成（本地提交，未推送）：小镇重新打光、9位高个女性体型、助手设置按钮、Whale备份保留5日、妮芙/流明收尾。见 qsschedule-public/docs/ACTIVE-HANDOFF.md 顶部。
- 推送暂停：GitHub 与 gitee 远程都是公开仓库，公开 main 不含 server/ 与内部文档，等用户确认推送范围。
- 公共API仍是 dddai 测试接口；joystar 接口当日额度用尽未采用。
- 未验证：新打光的真机帧率与观感、真实捕捉触发保底、自建供应商切换。

## 断点 2026-11-21
- 已推送到私有仓库 huanmen/qsschedule-privary 的 codex/android-1-5-6-rc1 分支（公开仓库未推）。
- 新宣传页与后台主题已部署上线：https://huanmen.com.cn/qsschedule/site/ 。说明见 qsschedule-public/docs/ACTIVE-HANDOFF.md 顶部。
- 仍未验证：新打光的真机帧率、真实捕捉触发保底、自建供应商切换。公共API仍是 dddai 测试接口。

## 断点 2026-11-22
- 用户否决了新宣传页（大字风格、logo、把插件当头图），要求：用生图API和看板娘图生成素材；主题回到课程表本身；另做带真机截图、圆圈指引、可模拟操作的操作手册。详见 qsschedule-public/docs/ACTIVE-HANDOFF.md 顶部。
- 素材：qsschedule-public/output/manual-shots/ 有真机截图（含真实教师姓名，公开前要打码）。
- 已验证：自建供应商保存切换、新打光真机观感。公共API现为 dddai gpt-5.6-sol。
- 下一步：重做宣传页 + 做操作手册 → 本地预览 → 部署 → 推私有仓库。

## 断点 2026-11-23
- 宣传页已按用户意见重做上线（课程表为头图、App 风格背景、液态玻璃、保留下载与插件数据）；操作手册第一版上线：https://huanmen.com.cn/qsschedule/site/guide （8 个任务 20 步，真机截图+可点圆圈）。
- 手册待补的任务清单和做法见 qsschedule-public/docs/ACTIVE-HANDOFF.md 顶部。等用户看过再继续。

## 断点 2026-11-13 晚：站点与 App 一轮完成，空岛待做
- 仓库 `qsschedule-public`，分支 `codex/android-1-5-6-rc1`，已推 `private`。权威进度见 `qsschedule-public/docs/ACTIVE-HANDOFF.md` 顶部三节。
- 已上线：真机截图（模拟器 QssScreens + 虚构样本库，真实教室、虚构教师）、看板娘重绘、App 图标作 logo、手册分组目录与滚动高亮、黄昏亮灯修复、下载统计方案 A（每日加盐摘要，不存 IP）。
- App 修复（已提交）：日历活动时间、学期名截断、课程详情重复编辑入口、编辑页顶栏固定、地图 GNSS ANR、活动编辑器、插件市场文案。
- 下一步：空岛重做（规模大，建议新会话 `/pickup` 后开始）；高德 POI 已换算为 WGS-84，在 `portal/scene/campus-poi.json`。
- 密钥只走环境变量，已 git grep 全历史确认未入库。

## 断点 2026-11-13 10:43
- 进行中：空岛重做尚未开始；高德 POI 已换算为 WGS-84（`qsschedule-public/server/qsschedule/portal/scene/campus-poi.json`）。
- 下一步：重做 `qsschedule-public/server/qsschedule/portal/scene/campus-scene.js:119`（startCampusScene）——浮岛岩体、体积云海、按实景提高建筑精度、体素小人、生图进镜头、WebGL/图片/玻璃融合；`data.names` 目前未渲染。
- 验证：`PYTHONIOENCODING=utf-8 python /tmp/scene_preview.py`（输出到 `qsschedule-public/output/scene-preview/`）
- 未提交文件：`qsschedule-public/docs/h68.png`、`docs/h78.png`、`docs/h84.png`、`docs/night.png`（场景预览截图，误放 docs，不应提交，可删）

## 断点 2026-11-13 空岛第 1 步
- qsschedule-public 新分支 `feat/sky-island-20261113`：浮岛岩体已改为单块收尖岩（`campus-scene.js` 的 `islandRock()`），相机俯角降到 .38；已提交。
- 下一步：体积云海（岛下方云层，替换 `campus-scene.js` 里 16 个圆周云精灵），然后 `data.names` 标签、建筑精度、体素小人、生图/玻璃融合。
- 验证：`PYTHONIOENCODING=utf-8 python /tmp/scene_preview.py`（看 output/scene-preview/h60、h84）。

## 断点 2026-11-13 空岛第 2 步
- 云海已提交（`cloudTile()`/`cloudLayer()`，4 层，随光照变暗）；draw calls 35→31。
- 已知：preview 脚本同一浏览器连续加载偶发白屏，单独重跑即正常（`/tmp/scene_night.py` 可单帧渲染）。
- 下一步：`data.names` 地名标签（27 个，渲染为随相机朝向的标签，夜间可读），然后建筑精度、体素小人、生图/玻璃融合。

## 断点 2026-11-13 空岛第 3 步
- 地名玻璃标签已提交（`nameTags()`，DOM 层，选项 `labels`、方法 `setLabels`）。网站首页是否显示标签未决定（site.js 未改，默认显示）。
- 下一步：建筑精度（`data.skyline` 508 个外轮廓目前未用；楼高与屋顶细节），然后体素小人、生图/玻璃融合。

## 断点 2026-11-13 空岛第 4 步
- 建筑精度已提交（女儿墙、红砖/暖白外墙、墙根暗化）；`data.skyline` 是岛外城市，浮岛不用。
- 下一步：体素小人（InstancedMesh，沿道路走动），然后生图/玻璃融合。

## 断点 2026-11-13 空岛第 5–7 步
- qsschedule-public `feat/sky-island-20261113`（未推送、未部署），最新 `HEAD`：体素学生+可选缩放（`zoom` 选项，仅预览页开）、路面朝向修复、站点窄屏关标签、体素小浮岛。桌面 36 calls / 112k 三角。
- 阻塞：生图进镜头需要 `ROLLDEK_KEY`，当前环境（进程和用户级）都没有。
- 下一步：拿到密钥后生成岩壁/草地可平铺贴图用于 `islandRock()` 与岛面；之后真机看帧率；推送与部署等用户确认。
- 验证：`/tmp/s1.py`（单帧 h60）、`/tmp/s3.py`（拉近）、`/tmp/site_shot.py 1280 800 site-desk`、`/tmp/site_shot.py 390 844 site-phone`；脚本在 TEMP，丢了按 `/tmp/scene_preview.py` 改。

## 断点 2026-11-13 空岛上线
- qsschedule-public `feat/sky-island-20261113` 已推 `private`（最新 `d80437a`），已部署到 https://huanmen.com.cn/qsschedule/site/ ；备份 `/opt/qsschedule/backups/site-20261113T114436Z`、`site-20261113T114906Z`、`portal-py-20261113T114651Z`。
- 本轮新增：生图岩层/草地贴图（rolldek gpt-image-2.6-sunburst，原图在 output/scene-tex/，不入库）、首页缩放（Ctrl/⌘+滚轮或双指，`surface` 选项修好了首页拖动旋转）、portal.py 允许 scene/*.webp、标签样式移到 scene/tags.css（线上 CSP 禁 inline style）。
- 本地站点测试 `/tmp/site_shot.py` 已带线上 CSP 头。
- 未验证：真机手机浏览器帧率/发热；首页双指缩放的真机手感。密钥只在命令环境变量里用过，未落盘。
- 下一步：真机看首页；视情况把岛面贴图细节/夜景再调；手册页换同一套视觉（旧待办）。

## 断点 2026-11-13 空岛 v2 · P1 完成
- 用户第二轮意见与 7 阶段计划：`qsschedule-public/docs/sky-island-v2-plan.md`（权威，按 P1→P7 做）。
- P1 已提交并推 private：`portal/scene/terrain.json`（SRTM 30 m，局部米制，原点 lon 118.667711 / lat 24.871249，x 东 z 南）。等高线核对图 `output/terrain/contours.png`：中北部约 55 m 小山，A/B 区在山坡，东南降到 0–10 m。
- 下一步 P2：`campus-scene.js` 读 terrain.json，岛面按高程起伏（双线性插值，竖向夸张约 3×），建筑/道路/树/小人贴地；岛占屏更大；然后建筑按类型分形体。
- 用户说明：“小人”=舟可梦干员（复用 App `android/feature/campusbuddy/src/main/assets/zkm/town/residents.js` 的体素模型）；B 站数字周边参考已在用户手机打开（可 adb 截屏），P7 用。
- 用户给的 rolldek 密钥只在聊天里，未落盘；需要时请用户再给或设 `ROLLDEK_KEY`。

## 断点 2026-11-13 12:05
- 进行中：空岛 v2（计划 `qsschedule-public/docs/sky-island-v2-plan.md`，P1 地形已提交 27ff872 并推 private；P2–P7 未开始）。
- 下一步：P2 —— `qsschedule-public/server/qsschedule/portal/scene/campus-scene.js:339` 的平板岛面改为读 `scene/terrain.json` 的起伏网格（双线性插值、竖向约 3×），建筑/道路/树/小人贴地，岛占屏更大。
- 验证：`cd qsschedule-public && PYTHONIOENCODING=utf-8 python /tmp/s1.py`（单帧 h60）与 `python /tmp/site_shot.py 1280 800 site-desk`（带线上 CSP）。
- 未提交文件：无（本任务）；无关的 `docs/h68.png`、`docs/h78.png`、`docs/h84.png`、`docs/night.png`、`x.year` 不动。

## 断点 2026-11-13 空岛 v2 · P2 完成
- qsschedule-public `feat/sky-island-20261113`：P2a `733d709`（岛面按 terrain.json 起伏 2.6×，岩体上沿跟随，道路/场地/建筑/树/灯/小人/标签贴地，取景 .8）、P2b `f6ba91c`（按地名分形体：学院/档案馆/礼堂红砖+坡屋顶+燕尾脊，圆礼堂锥顶，体育馆金属拱顶，编号楼平顶+女儿墙+设备+楼梯间，平行近邻加二层连廊）。未推送。
- 验证：/tmp/s1.py、/tmp/s3.py、$TEMP/s3mid.py（zoom .42）、$TEMP/s3night.py 无报错；site_shot 桌面/手机正常（手机本就不显示标签）；server 单测仅 test_kb_admin 偶发失败，单跑通过。
- 下一步 P3：替换 `campus-scene.js` 的 `islandRock()` 单块岩为仙境岛底（多块悬浮岩、瀑布入云海、垂藤根须、发光晶簇、薄雾、飞鸟光点，夜间发光），桌面 ≤60 calls。
- 未提交文件：无（本任务）；无关的 docs/h*.png、docs/night.png、x.year 等不动。

## 断点 2026-11-13 空岛 v2 · P3 完成
- qsschedule-public `feat/sky-island-20261113` 提交 `f668d45`（`campus-scene.js` 的 `underworld()`）：姊妹悬浮岩+草顶树、池塘溪流→双片瀑布入云海、垂藤根须、夜间发青光晶簇+光晕、薄雾、光点、飞鸟；主岩 980→860。桌面约 40 calls。未推送。
- 保留了原体素小浮岛（风格与新岩体混搭，待用户定去留）。
- 验证：/tmp/s1.py、$TEMP/s1night.py、site_shot 桌面/手机无报错。
- 下一步 P4：页面融合与镜头叙事（`site.js` 滚动驱动镜头沿路线飞、内容卡锚定岛上地点），先读 `qsschedule-public/docs/sky-island-v2-plan.md` P4 与 `portal/site.js:54`。

## 断点 2026-11-13 空岛 v2 · P4 完成
- qsschedule-public `feat/sky-island-20261113` 提交 `49edff8`：section 的 data-place/-zoom/-pitch 驱动镜头（早 A区8号楼、午俯瞰 A区10号楼、傍晚档案馆、夜瀑布、数据页全岛），途中抬升；宽屏图+卡片靠一侧、视口偏移让地点落在空出的半屏；卡片到地点有虚线引线+脉冲图钉。场景新增 flyTo/where/project/onFrame，拖动改为 yaw 偏移。未推送。
- 验证：$TEMP/site_tour.py（1440×900 与 390×844 逐节截图，输出 output/scene-preview/tour-*、ptour-*）无报错；server 单测通过（test_kb_admin 偶发）。
- 未完成：手机端图钉被卡片/插画挡住（"卡片跟随镜头停靠"未做）；傍晚卡片文字对比度偏低（原有样式）。
- 下一步 P5：舟可梦体素小人入网页，先读 plan P5 与 `qsschedule-public/android/tools/zkm-assets/README.md`。

## 断点 2026-11-13 空岛 v2 · P4 手机端 + P5 完成
- qsschedule-public `feat/sky-island-20261113`：`666a182` 手机端每个有地点的章节在卡片上方留出“岛窗”，镜头对准窗内，图钉+引线落在窗里；`2d17678` P5：舟可梦体素小人进网页（`scene/folk.js` + `folk.json`，全员一次绘制，加载失败保留方块学生）。未推送、未部署。
- 选角：老师 重岳/缪尔赛思/寒芒克洛丝/晓歌/凯尔希（各自档案里的教职依据写在 `android/tools/zkm-assets/scripts/web_cast.py` 的 TEACHERS）；学生 26 名按身高+档案里以孩子相称的次数选，明确成年的在 ADULTS 排除。`picker/profiles.json` 含 PRTS 原文片段，不入库。
- 真机（K60 Pro，Chrome 经 CDP）：整页滚动 60 fps、无超过 25 ms 的帧（含小人）。服务器单测 78 项通过。
- 待用户确认：选角名单；folk.json 504 KB（gzip 134 KB），线上 nginx 是否对 json 开 gzip 未核实。
- 下一步 P6：教室与课堂循环——在早晨章节的 A区8号楼做可剖视教室，按作息时钟让 folk 里的学生/老师进场、上课、下课。

## 断点 2026-11-13 空岛 v2 · P6 完成
- qsschedule-public `feat/sky-island-20261113`：`88edb14` 用户指定选角（老师 重岳/缪尔赛思/赫德雷/晓歌/凯尔希；学生 铃兰/伊芙利特/阿米娅/迷迭香/巫恋/乌啾/凛冬/早露 + 结伴四人 祥子/睦/初华/海铃）；`dc1b93b` P6：教学楼地名（朝阳/荣茂/千墅/理工/文科/宝龙/王爱约/俊秀图书馆，来自 App places.json，`scene/tools/teaching_places.py`），朝阳/荣茂/千墅补楼体（Overture 无轮廓），朝阳楼一楼玻璃教室 + 导演表作息（`folk.js` 顶部 DIRECTOR）。早晨章节改为 08:25·早课 看进教室；午间→荣茂楼，傍晚→俊秀图书馆。未推送、未部署。
- 用户纠正：A/B/C/D 区是宿舍区，不是教学楼。
- 验证：真机 K60 Pro（`?debug` 暴露 window.__scene，Chrome 经 CDP）进场/第一节/课间/第二节均正常，滚动约 60 fps；无头浏览器只有约 6 fps，测作息要手动调用 `__scene.folk().update()`；服务器单测 78 项通过。
- 已知不足：室内同一路线上的人会重叠；教室图钉压在窗户中间；朝阳楼等补楼的位置按 App 坐标就近贴路，非真实轮廓。
- 下一步 P7：看板娘周边卡（需生图接口与密钥，先问用户）。

## 断点 2026-11-13 空岛 v2 · P6 返工 + 手机手感 + 动态卡片 + P7 完成
- qsschedule-public `feat/sky-island-20261113`（未推送、未部署），按顺序：
  - `e47e9be` 教室搬进理工楼：沿立面窗格开两层三开间玻璃幕墙（三段拉伸、纹理连续），阶梯教室；人物全场统一 1.7 m（用户：不要室外放大、室内缩小）。
  - `55ec766` 阶梯教室精细内饰由 Antigravity 建模（`scene/lecture_hall.js`）。调用法：Antigravity 开着时，读 language_server 进程命令行里的 `--csrf_token` 设到 `ANTIGRAVITY_CSRF_TOKEN`，`ANTIGRAVITY_LS_ADDRESS=127.0.0.1:<端口>`（本次 12580，端口会变，用 netstat 查该进程监听端口逐个试），`language_server.exe agentapi new-conversation --model=pro "读 spec 文件并照做"`；对话无工作区，回复存在内部库里，所以让它把产物写到指定路径再审查。
  - `c1ca6b3` 手机手感：手指只横划转岛、竖划交给滚动；卡片上方岛窗可拖；插画缩成卡角小立绘；镜头过渡在手机上几乎不抬升。
  - `59bbccf` `b902cfc` 卡片换成真 App 录屏（模拟器 QssScreens + 示例库，`$TEMP/erec.py today|week|calendar|zkm`），只在可见时播放；portal.py 支持 Range（Safari 需要）。
  - `fc642c2` P7 曦桐周边：立牌/吧唧/色纸/镭射票，图由 RollDek gpt-image-2.6-sunburst 生成（`portal/merch/tools/make_merch.py`，密钥只从环境变量 ROLLDEK_IMG_KEY 读，原图在 output/merch/），材质与反光为 CSS/JS。网关会拦截敏感词（如“吐舌”）。
- 验证：真机 K60 Pro 教室在 08:25 已开课、迟到者走进来，整页滚动约 60 fps；竖划不再转岛、横划可转；录屏逐段播放；周边横滑正常。server 测试 portal 通过，test_plugin_admin 在 Windows 上偶发连接重置（与本次改动无关，改动前同样失败）。
- 未完成/待确认：用户在对话中明文给过 RollDek 密钥（生图、视频各一），建议用户之后轮换；seedance 视频未使用；手机整页仍约 11 屏；推送与部署等用户确认。

## 断点 2026-11-14 空岛 v2 推送与部署
- 已推 `private`（huanmen/qsschedule-privary）`feat/sky-island-20261113`：`27ff872..fc642c2`。公开仓库 origin/gitee 未推（含服务器代码，按惯例只推 private）。提交前扫描新提交无密钥。
- 已部署到 https://huanmen.com.cn/qsschedule/site/ ：服务器 root@139.199.191.194，替换 6 个、新增 21 个文件（只部署 git HEAD 的版本，不含 tools/ 生成脚本和测试），重启 qsschedule-portal。备份 `/opt/qsschedule/backups/site-20261114T014046Z`（回滚：把其中文件拷回 /opt/qsschedule/ 对应路径、删掉新增文件、重启服务）。部署前核对过线上文件与上次部署的 d80437a 完全一致；服务器上 `portal/portal.py` 是不在 git 里的旧杂文件，未动。
- 验证：服务器上经 nginx+TLS 取 24 个文件逐字节与提交一致；视频 Range 206；后台 API 未登录 401；统计 API 200。
- 未验证：外网真机打开（手机已断开 USB）。本机代理 TUN 把该域名解析到 198.18.0.128 且握手失败，本机无法直连核对，属本机网络问题。

## 断点 2026-11-14 宣传页 v3（重做）
- 用户要求放弃空岛方案、参考 Awwwards 重做；选定「开场微缩泉师 + 正文手机跟着演」。qsschedule-public 新分支 `feat/site-v3`（已推 private，未合并），文件在 `server/qsschedule/portal/v3/`，预览 https://huanmen.com.cn/qsschedule/site/v3/ （首页未替换，`portal.py` 新增 `/v3/` 路由，tools/ 不对外）。
- 内容：开场微缩校园（Antigravity/Imagen 3 出图，Seedance 2.5 出 8 秒推镜，随滚动逐帧播放）；`phone.js` 手机里 HTML 复刻 App（示例数据，可点，随滚动演示今日/周课表调课/日历/成绩/插件）；曦桐站在手机旁按章节换表情；`cards.js` 曦桐收藏卡（用户纠正：B 站收藏集「昔时我见」式电子卡，不是实物周边）2 张大隐藏动态场景 + 3 张小隐藏特典。
- 生成：`v3/tools/gen.py`（密钥只读环境变量 ROLLDEK_IMG_KEY/ROLLDEK_VIDEO_KEY；先 api-cn.rolldek.com 再 rolldek.com；视频走原生 `/api/v3/contents/generations/tasks`，模型 doubao-seedance-2-5-260628），`v3/tools/media.py`（webp、透明抠图、可拖动视频 gop4、卡片循环 xfade）。image 2.6 两个模型一直满载，图改由 Antigravity 出。
- 部署：`$TEMP/deploy_v3.py`（比对哈希只传变化文件、512KB 分块重试、服务器端备份/检查/回滚）。最近备份 `/opt/qsschedule/backups/site-v3-20261114T090021Z`。上行链路很慢，大文件 scp 会断。
- 未做/待定：真机手感（手机未连）；把 v3 换成首页等用户确认；服务器上旧占位图 v3/media/ph-*.webp 未删（无引用）。
