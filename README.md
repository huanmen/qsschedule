# 课程表框架

一个可以换成任何学校的 Android 课程表，支持 Android 8.0 及以上。界面、提醒、小组件和插件系统都写好了，接入学校只需要写“怎么拿到数据”。

仓库里自带一所示例学校，数据全是编的，下载后直接就能运行。

## 有哪些页面

- **不用写学校代码就有**：今日、周课表、日历、活动安排、提醒、桌面小组件、课表快照、主题与背景、插件市场
- **写了对应能力才会出现**：停课调课、作业、成绩、学分、校历、校园地图、定时检查

## 运行

用 Android Studio 打开 `android` 目录，选 `demoDebug` 运行。命令行：

```
cd android
./gradlew :app:assembleDemoDebug
```

需要 JDK 17。

## 接入你的学校

1. 复制 `android/app/src/demo`，改名成你的学校，例如 `myschool`。
2. 在 `android/app/build.gradle.kts` 的 `productFlavors` 里加上 `create("myschool")`，写自己的应用编号和名称；日历网页也要照 `demo` 加一行 `sourceSets`。
3. 照着 `DemoSchool.kt` 实现 `School`。必填的只有五项：

   | 名称 | 内容 |
   |---|---|
   | `id`、`name` | 英文短名和学校名。短名发布后不要改 |
   | `periods` | 每节课几点上、几点下 |
   | `accounts` | 怎么保存账号，要加密 |
   | `timetable` | 导入页：登录、选学期，最后交出课表 |

4. 其余能力写一个多一个入口：

   | 名称 | 页面 |
   |---|---|
   | `changes` | 停课调课 |
   | `homework` | 作业 |
   | `grades`、`credits`、`creditAdvice` | 成绩、学分、学分解读 |
   | `calendar` | 校历 |
   | `map` | 校园地图，网页和地点数据自己提供 |
   | `background` | 后台定时检查 |
   | `campusProbe` | 只有校园网能打开的网址，用来判断要不要连校园网 |

5. 在 `Host.kt` 里填上学校、插件、服务器、源码地址和隐私说明。没有服务器就留空，检查更新和公告会自动隐藏。`PRIVACY.md` 也要一起改。
6. 换掉 `res` 里的图标。空页面里的小人在 `core/ui` 的 `mascot_*`，在自己的版本里放同名图片就能替换。

读不到数据时抛出 `SchoolFailure`，写清楚原因；需要用户动手时带上 `SchoolAction`，页面会给出对应的按钮。

## 写一个插件

实现 `PluginController`，加进 `Host.kt` 的 `hostPlugins`，它就会出现在插件市场。示例见 `WeekLoadPlugin.kt`。

页面通过 `PluginHost` 读课表、存活动、打开其他页面。想给 App 或其他插件提供能力，再实现一个扩展接口：

| 接口 | 作用 |
|---|---|
| `CampusAccessProvider` | 在校外连上校园网 |
| `OverlayProvider` | 盖在整个 App 上的界面 |
| `DockProvider` | 底栏多一个入口 |
| `RulePackProvider` | 安装别人发布的规则包 |
| `PublicEventsProvider` | 给日历补充公开日程 |

卸载时 `uninstall` 要删干净插件自己的数据，App 替它存的提醒、授权和置顶会一起清掉。

## 目录

```
android/app          主程序：main 是通用部分，demo 是示例学校
android/core/school  学校要实现的接口
android/core/domain  课表、周次、调课等规则，不依赖 Android
android/core/data    本机数据库
android/core/ui      主题和控件
android/core/campus* 校园网连接的接口和提示
android/feature      课表、设置、成绩等页面
web/calendar         日历页的网页
```

## 地图定位

定位用的是高德 SDK。要用地图时，在 `android/local.properties` 里写 `amapLocationKey=你的密钥`；不写也能编译。

## 许可

自己编写的代码用 [MIT](LICENSE)，第三方组件见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

接入前请确认学校允许这样读取数据，并把收集了什么、发给谁照实写进隐私说明。
