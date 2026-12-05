# 泉师课表：SideStore免费安装与续签

适用于使用自己的免费Apple账号安装IPA的用户。首次需要电脑和USB数据线，之后通过手机上的SideStore续签。每位用户自行签名；别人已经签好的IPA不能直接用于任意设备。

## 一、准备

- iPhone、USB数据线、Windows电脑，以及可完成双重认证的Apple账号。
- 从[iloader官方仓库](https://github.com/nab138/iloader/releases)下载Windows版。此次使用2.4.1。
- Windows需有Apple设备通信驱动；iloader无法识别设备时，按其提示安装Apple官方驱动，连接手机并确认信任。
- 保留已有课表时先在App的数据管理中导出备份。更新通常使用覆盖安装；只有主动验证全新安装时才卸载旧App。

## 二、在电脑安装SideStore

1. 安装并打开iloader，选择已连接且解锁的iPhone。
2. 在iloader中登录自己的Apple账号，完成双重认证。
3. 选择SideStore（Stable）。等待下载、签名安装和写入配对文件三项全部完成。
4. 打开手机上的SideStore。若iOS提示开发者信任或开发者模式，按系统提示完成。

安装阶段若报 `Failed to list developer devices` / `error sending request`，先确认电脑能访问Apple服务，再退出并重开iloader重试一次。本次重试后成功，不需要撤销证书或更换Nightly。遇到撤销现有证书提示时先核对影响，它可能使其他自签App失效。

## 三、连接本地VPN

1. 从App Store安装[LocalDevVPN](https://apps.apple.com/us/app/localdevvpn/id6755608044)，开发者Coxson Engineering LLC。
2. 打开后使用默认配置连接，由本人允许系统添加VPN配置。
3. SideStore → Settings → Connection Config，开启Use Local VPN。Device IP和RemotePair Port保持空白以使用自动发现。

LocalDevVPN用于连接手机本机服务，校园VPN不能代替它。若App Store提示地区不可用，需先解决该应用的获取方式，不能跳过本地VPN步骤。

报 `DeviceEndpointNotInitialized` 或连接配置中的Tunnel IP、Device IP、Reachable均为N/A时，先检查LocalDevVPN是否连接及是否被其他VPN替换。不要因此重置已写入的配对文件。

## 四、登录并完成首次续签

在SideStore登录与iloader相同的Apple账号，再进入My Apps → Refresh All。电脑端登录不会自动完成手机端登录。

### 登录报-80045时

本次测试通过以下社区处理步骤恢复登录和首次Refresh All；它是当前问题的临时处理方法，不是所有用户的必做步骤：

1. Settings → User Customizations，关闭On-Device Anisette；如提示重启则重新打开SideStore。
2. Settings → Anisette Servers，按名称选择SideStore (New)，关闭Enable Auto Rotation。
3. User Customizations → Anisette Client Configuration → Remote Server Sync，点击Fetch，再点击Save as Overrides。
4. 返回User Customizations，点击Reset adi.pb，清除旧的Anisette认证缓存。此项与Reset Pairing File不同。
5. 重新登录并完成双重认证，再点击My Apps → Refresh All。

该方案使用远程Anisette服务生成认证所需数据。仅在SideStore登录界面填写密码和验证码，不发给教程作者或其他人。

来源：[SideStore问题记录与社区处理步骤](https://github.com/SideStore/SideStore/issues/1675#issuecomment-6363989273)。

## 五、安装泉师课表

1. 将带 `sidestore` 后缀的泉师课表IPA保存到iPhone“文件”App。
2. SideStore → My Apps → 左上角＋，选择IPA。
3. 如询问是否保留扩展，选择Keep App Extensions／保留扩展。今日课表小组件需要Widget扩展。
4. 等待泉师课表出现在已安装列表，打开App。
5. 全新安装时，点击今日或周课表空白页的“导入课表”，直接切换到“我的”，再进入导入课表入口。学校页面需要有效的校园网或校园VPN会话；如需切换VPN，先完成SideStore的签名操作。

若出现 `An invalid value '泉师课表' ... appIdName`，说明注册App ID时中文名称被拒绝。使用兼容包：其注册用名称为英文，中文桌面名通过本地化资源提供。不要继续重试原文件。

## 六、小组件与更新验收

安装成功不等于小组件数据共享已通过。需要依次核对：

1. App能正常启动并导入课程。
2. 桌面添加小组件时能找到“泉师课表／今日课表”。
3. 小组件显示当前学期的课程，App修改课程后能够更新。
4. 在SideStore刷新泉师课表后，App及小组件仍正常。

目前已确认SideStore登录和自身首次续签成功，兼容包已进入App首次使用页。SideStore重新签名后的Widget共享数据及课程更新仍待实机验证。现有第94版实现支持原始App Group和xtool前缀；SideStore若重新映射共享组，可能还需适配，不能把“保留扩展”作为共享数据成功的证明。

## 七、日常续签

免费签名有效期为7天。到期前连接LocalDevVPN，打开SideStore → My Apps → Refresh All，并检查刷新结果。显示7 DAYS也可能只是初次安装的剩余有效期，应确认本次刷新操作成功。

先验证手动续签稳定，再配置快捷指令自动刷新；自动任务失败时仍需手动处理。更新课表IPA时使用相同Apple账号和应用标识覆盖安装，保留课表数据。

## 本次验证记录

- iloader 2.4.1完成SideStore安装与配对文件写入。
- 本地VPN连接错误处理后，进入Apple账号登录步骤。
- 按上述Anisette流程解决-80045；用户确认登录及Refresh All成功。
- 原IPA因中文App ID注册名称失败；提供英文注册名和中文本地化名称的兼容IPA后，用户截图显示泉师课表首次使用页。
- 第95版将空白页按钮改为“导入课表”，直接切换“我的”；今日眼睛图标从20pt缩小为16pt，点击区域保持36×36pt。
