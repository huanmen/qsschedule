# 方案 C：液态玻璃课表页技术参考

> 历史辅助资料：本文记录前期技术比较。文中的方案名称、页面范围、参考库和实现判断仅用于说明当时的研究，不是当前产品决策，也不指定任何页面、组件或实现技术的位置。当前依据以 `docs/产品规划.md` 为准。

## 1. 调研范围

| 项目 | 内容 |
|---|---|
| 调研日期 | 2026-08-26 |
| 适用平台 | Android 8.0+，Kotlin，Jetpack Compose |
| 已选方案 | Apple 交互原则 + GitHub 视觉效果库 + 项目自建能力分档 |
| 页面范围 | 方案 C 作为全局技术底座；焦点镜片主推，静水浮层备用 |
| 视觉补充 | 除“我的”外，页面背景支持本地动态图片；“我的”使用实色设置页 |

> 重要：其他页面的结构采用结果见 `references/research/其他页面三方案对比_V1.0.md`。今日页采用“下一节聚焦”，正式主备见 `references/design/主推方案_焦点镜片_V1.0.md` 与 `references/design/备用方案_静水浮层_V1.0.md`；原始比较见 `references/research/今日页液态玻璃动效三方案_V1.0.md`。

## 2. 方案 C 的落地结论

方案 C 不是把三个库同时塞进 App，而是分工：

1. Apple 官方资料负责层级、形状、交互反馈和“玻璃只在功能层”的设计原则。
2. GitHub 项目负责 backdrop 采样、blur、AGSL 折射、边缘高光和动态图片解码等技术参考。
3. 项目自己负责 `GlassSurface`、设备能力判断、低内存降级、户外模式和页面状态联动。

生产代码不直接让页面依赖第三方 modifier。页面只声明 `GlassRole` 和 `GlassInteractionState`，具体实现由 `core:glass` 选择。

```text
PageState
  -> GlassCapability
  -> GlassQuality
  -> GlassSurface / SolidSurface
  -> AnimationPolicy
```

## 3. Apple 官方资料：可借鉴什么

### 3.1 官方教程和 API

| 资料 | 可借鉴内容 | Android 对应方式 |
|---|---|---|
| [Adopting Liquid Glass](https://developer.apple.com/documentation/technologyoverviews/adopting-liquid-glass) | 先整理导航层和内容层，再逐步采用材质；不要为了材质重写整个页面 | 先完成普通 Compose 页面，再把顶部栏、底栏和操作入口包进 `GlassSurface` |
| [Landmarks: Building an app with Liquid Glass](https://developer.apple.com/documentation/swiftui/landmarks-building-an-app-with-liquid-glass) | 工具栏分组、背景延伸、玻璃控件、玻璃形状和动画的完整样例 | 用于页面分层和交互构图参考；不能直接复制 SwiftUI 代码 |
| [`glassEffect(_:in:)`](https://developer.apple.com/documentation/swiftui/view/glasseffect%28_%3Ain%3A%29) | `regular`、`clear`、形状、tint、interactive 以及绑定 view bounds | `GlassSurface(role, shape, tint, interactionState)` 的 API 设计参考 |
| [Applying Liquid Glass to custom views](https://developer.apple.com/documentation/SwiftUI/Applying-Liquid-Glass-to-custom-views) | 自定义控件的 interactive 状态、玻璃 ID、形状和 morph 过渡 | 参考状态机和形状联动；Android 使用 `updateTransition` 或 `AnimatedContent` 实现 |
| [Meet Liquid Glass](https://developer.apple.com/videos/play/wwdc2025/219/) | lensing、环境响应、滚动边缘、交互时内部亮起和避免 glass-on-glass | 作为动效验收标准，不直接承诺 Android 端完全一致 |

### 3.2 对本项目最重要的三条原则

- 玻璃主要属于顶部导航、底部导航、工具栏和临时操作层，课程网格仍然是内容层；
- 文字较多、背景复杂时优先 regular 类高不透明效果，clear 只适合视觉内容丰富且文字较少的区域；
- 多个玻璃元素应归为少量有关系的组，避免 glass-on-glass 和每个控件独立发光。

Apple 的 `GlassEffectContainer` 和 `glassEffectID` 可以启发“底部导航选中胶囊移动”和“详情操作组形状联动”，但本项目不需要复制 Apple 的系统动画细节。

## 4. GitHub 项目与代码参考

### 4.1 液态玻璃和 backdrop

| 项目 | 参考重点 | 本项目采用方式 |
|---|---|---|
| [skydoves/Cloudy](https://github.com/skydoves/Cloudy) | backdrop blur、独立 liquid glass、API 33 AGSL、API 30 以下 scrim/CPU fallback、状态回调 | 首选 PoC 参考；重点验证顶部栏和底部导航共享采样，以及 API 26-30 的 scrim 降级 |
| [chrisbanes/haze](https://github.com/chrisbanes/haze) | 模块化 visual effect、共享 `HazeState`、blur/tint、Compose 示例和 Android 兼容思路 | 作为 blur/backdrop 的第二实现候选；不在未完成版本评估前锁定 2.x alpha |
| [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) | `Backdrop`、lensing、vibrancy、highlight、AGSL shader 和底层形状效果 | 作为 API 33+ 折射原理参考；项目自建上层组件，不直接把页面绑定到其 API |
| [BuildItCode/LiquidGlass](https://github.com/BuildItCode/LiquidGlass) | 命名图层采样、adaptive luminance、`LiquidBottomTabs` 等高层组件 | 作为底部导航和环境亮度策略的实现参考；其 min SDK 31，不满足全版本目标 |
| [saratlse/LiquidGlassAndroid](https://github.com/saratlse/LiquidGlassAndroid) | 最小 lens + blur + chromatic dispersion + press spring 样例 | 作为按压按钮和局部折射的实验基线 |

### 4.2 动态背景图片

| 项目/接口 | 参考重点 | 本项目采用方式 |
|---|---|---|
| [Android `AnimatedImageDrawable`](https://developer.android.com/reference/android/graphics/drawable/AnimatedImageDrawable) | API 28+ 支持多帧 GIF/WebP；后续帧在后台解码，只有显示时才动画 | API 28+ 的系统解码路径；页面离开或退到后台时停止 |
| [Coil `coil-gif`](https://github.com/coil-kt/coil/blob/main/coil-gif/README.md) | API 28+ 使用 `AnimatedImageDecoder`，旧版本使用 `GifDecoder`，支持 animated WebP | 若本地资源和缓存需求较多，使用 Coil 统一解码、缩放和生命周期；动态背景只保留一份活动请求 |
| [Coil image loaders](https://github.com/coil-kt/coil/blob/main/docs/image_loaders.md) | 单例 ImageLoader、内存缓存、磁盘缓存和内存占用控制 | `core:background` 共享一个 ImageLoader，禁止每个页面创建自己的 loader |

动态背景 V1 只支持本地 GIF/动态 WebP 和静态图片的低频平移/缩放。V1 不支持视频背景、网络实时流和每页多张同时播放。

## 5. Jetpack Compose 官方动画 API 对照

| 页面交互 | 推荐 API | 处理方式 |
|---|---|---|
| 周次切换的整体内容替换 | `AnimatedContent` 或 `Crossfade` | 对周表数据状态做整体过渡；不逐卡片 stagger |
| 午间区域展开/折叠 | `animateContentSize` | 只动画容器高度，网格列宽和时间对齐不变 |
| 课程详情打开/关闭 | `AnimatedVisibility` 或 Navigation Compose transition | BottomSheet/详情页短距离移动 + 遮罩 |
| 课程卡片到详情页 | `SharedTransitionLayout` / `sharedBounds` | 只共享课程色面和标题区域；文字过长时优先 shared bounds |
| 按住变化预览 | `MutableInteractionSource` + `updateTransition` | 按下状态改变玻璃高光、压缩和候选课表状态；松开立即恢复 |
| 底部导航选中状态 | `animateIntOffsetAsState` 或 `updateTransition` | 只移动一个选中胶囊，不给每个 Tab 创建玻璃层 |
| 当前时间线 | `drawBehind` / `drawWithCache` | 只在分钟或课次变化时更新，避免每帧重组 |
| 动态背景播放 | `AnimatedImageDrawable`/Coil + lifecycle | 只在页面可见和用户允许动态时播放 |

Compose 官方动画指南说明：尺寸变化用 `animateContentSize`，内容替换用 `AnimatedContent`，导航可用 Navigation Compose 的 enter/exit transition；动画如果只改变绘制属性，应优先使用 lambda modifier 或 `graphicsLayer`，避免触发布局和组合阶段。

## 6. 各页面共同技术边界（不是页面方案结论）

### 6.1 今日页

结构：

```text
动态背景层
  -> 顶部 GlassSurface：日期、同步状态、待处理变化
  -> 内容层：下一节课、当前课次、今日剩余课次
  -> 临时层：课程详情、提醒设置、变更摘要
  -> 底部 GlassSurface：今日 / 周课表 / 我的
```

动效：

- 下一节课是内容层的主视觉，不做玻璃卡片；
- 当前课次使用时间线和轻微状态变化，不循环闪烁；
- 点击课程时用 shared bounds 或 BottomSheet 连接课程摘要与详情；
- 同步状态只在顶部入口变化，成功后短暂显示确认，不做全屏 loading；
- 动态背景只作为远景，内容表面加稳定遮罩，避免动画纹理穿过课程文字。

### 6.2 周课表页

结构：

```text
动态背景层
  -> GlassSurface：周次/学期/同步/变化预览
  -> 内容层：固定七列、时间栏、课程网格
  -> GlassSurface：按住预览操作
  -> GlassSurface：底部导航
```

动效：

- 周次切换对网格整体使用 `AnimatedContent`，左右滑动和淡入保持连续；
- 顶部玻璃在网格滚动经过时只调整 tint、alpha 和 shadow；
- 午间折叠用 `animateContentSize`，折叠时保留“午休”分隔语义；
- 按住预览用两个预计算的 UI 状态切换，不重新解析数据、不重新截图；
- 课程卡片不实时采样背景，不做独立弹跳。

### 6.3 课程详情页

结构：

- 背景动态图片可见，但详情内容使用稳定实色/高不透明度表面；
- 顶部返回和操作入口使用小范围 GlassSurface；
- 内容分为共享课程信息、上课安排、实际课次、变更记录；
- 变更记录使用时间线、标签、前后值和来源，不依赖颜色单独表达。

动效：课程摘要到详情使用 shared bounds；新增安排使用 AnimatedVisibility；编辑表单使用 animateContentSize；保存后显示可撤销反馈。

### 6.4 变更详情页

- 动态背景仅出现在列表背后的远景区域；
- 顶部变化数量和返回入口使用 GlassSurface；
- 每条变化以稳定列表项显示原值/新值，新增、修改、停课、冲突使用图标、文字和边框；
- “应用变更”“忽略本次”“撤销应用”使用清晰的实色/高对比操作区，不让玻璃材质隐藏危险操作。

动效：列表插入使用单次 `AnimatedVisibility` 或轻微 `animateItem`；快照加载用静态占位；按住预览按钮与周表共享同一个 `PreviewState`。

### 6.5 教务导入页

- 欢迎页、解析中、导入预览和错误页支持动态背景；
- 真正的教务 WebView 内容不叠加 App 的动态背景，避免遮挡学校页面；
- 登录、解析、预览、验证码、失败重试按步骤呈现，不用连续动画表示“正在努力”；
- 截图按钮属于功能层，可使用 GlassSurface，但原网页截图结果是静态图片。

### 6.6 我的页

“我的”明确不使用液态玻璃，也不使用动态背景。它参考小米 HyperOS 设置页的组织方式，但不复制其图标和视觉资产：

- 页面使用稳定的实色背景和单列滚动；
- 顶部显示当前学期、最后同步时间和待处理变更数量；
- 设置项按分组标题组织，组内是连续列表行，不做一层套一层的卡片；
- 左侧是简洁图标或图标占位，中央是标题与辅助说明，右侧是开关、当前值或箭头；
- 点击进入二级页面，开关类设置尽量在当前行完成；
- 重要危险操作放在数据管理分组末尾，并使用明确的确认页；
- 动效只使用系统级 ripple、列表展开和页面 push/pop，不使用折射、玻璃高光或背景呼吸。

建议分组：当前学期、导入与同步、提醒与作息、个性化、数据管理、隐私与关于。动态背景、液态玻璃质量、户外高可读和减少动态效果均从这里设置，但设置页本身保持实色。

## 7. 动态背景图片设计

### 7.1 用户体验

- 除明确禁用区域外，App 自有页面支持动态背景，包括学期/作息、提醒、个性化和数据管理等独立二级任务页；
- “我的”入口及其分组列表、原始教务 WebView、截图/快照正文和通知快照不使用动态背景；
- 用户可以选择关闭背景、使用静态图片、使用动态 GIF/动态 WebP，或仅对静态图片启用低频平移/缩放；
- 背景选择后自动生成静态首帧作为低性能和无障碍回退图；
- 动态背景不影响页面滚动、文字对比、玻璃采样和截图结果。

### 7.2 资源与性能

- 动态背景只允许一个当前资源处于播放状态，页面切换时停止前一个资源；
- 页面不可见、App 进入后台、系统省电、减少动态效果或户外高可读模式开启时暂停；
- 图片先按当前屏幕尺寸下采样，再进入内存；不把原图和全部帧长期缓存；
- API 28+ 优先使用 `AnimatedImageDrawable`/`AnimatedImageDecoder`；API 26-27 展示静态首帧或由 Coil `GifDecoder` 评估兼容性；
- V1 不支持视频背景、网络自动下载背景和多张背景叠加；
- 动态背景必须有加载失败、解码失败、过大和不支持格式的静态降级状态。

### 7.3 背景与液态玻璃的关系

动态图片是背景层，液态玻璃是功能层，二者之间必须有内容保护层：

```text
动态图片 -> 低对比遮罩/亮度限制 -> 课程内容层 -> 少量 GlassSurface
```

背景不直接出现在课程文字区域。GlassSurface 只读取已经经过亮度限制的背景，背景纹理过亮时自动提高表面不透明度或切换 `BLUR_TINT`/`SOLID_SURFACE`。

## 8. 建议的代码组织

```text
core:glass
├── GlassCapability.kt
├── GlassQuality.kt
├── GlassRole.kt
├── GlassSurface.kt
├── BackdropCoordinator.kt
└── GlassAnimationPolicy.kt

core:background
├── BackgroundAsset.kt
├── BackgroundProfile.kt
├── AnimatedBackgroundController.kt
├── BackgroundDecoder.kt
├── BackgroundLifecycle.kt
└── BackgroundMemoryPolicy.kt

feature:today
├── TodayScreen.kt
├── TodayUiState.kt
└── TodayMotion.kt

feature:week
├── WeekScreen.kt
├── WeekGrid.kt
├── WeekPreviewState.kt
└── WeekMotion.kt

feature:settings
├── SettingsScreen.kt
├── SettingsGroup.kt
├── SettingsRow.kt
└── PersonalizationScreen.kt
```

建议先做可替换的 `GlassRenderer` 和 `BackgroundRenderer` 接口，再接第三方库。这样 Haze、Cloudy 或 Kyant0 的实验不会侵入页面和领域层。

## 9. 参考链接

- [Apple Materials](https://developer.apple.com/design/human-interface-guidelines/materials)
- [Apple Adopting Liquid Glass](https://developer.apple.com/documentation/technologyoverviews/adopting-liquid-glass)
- [Apple Landmarks: Building an app with Liquid Glass](https://developer.apple.com/documentation/swiftui/landmarks-building-an-app-with-liquid-glass)
- [Apple Applying Liquid Glass to custom views](https://developer.apple.com/documentation/SwiftUI/Applying-Liquid-Glass-to-custom-views)
- [Android Compose animation quick guide](https://developer.android.com/develop/ui/compose/animation/quick-guide)
- [Android shared element transitions](https://developer.android.com/develop/ui/compose/animation/shared-elements)
- [Android Compose blur](https://developer.android.com/reference/kotlin/androidx/compose/ui/draw/blur.modifier)
- [Android AnimatedImageDrawable](https://developer.android.com/reference/android/graphics/drawable/AnimatedImageDrawable)
- [Android Compose image loading and optimization](https://developer.android.com/develop/ui/compose/graphics/images/optimization)
- [Cloudy](https://github.com/skydoves/Cloudy)
- [Haze](https://github.com/chrisbanes/haze)
- [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)
- [BuildItCode/LiquidGlass](https://github.com/BuildItCode/LiquidGlass)
- [Coil GIF decoder](https://github.com/coil-kt/coil/tree/main/coil-gif)
- [Xiaomi HyperOS](https://www.mi.com/global/hyperos)
