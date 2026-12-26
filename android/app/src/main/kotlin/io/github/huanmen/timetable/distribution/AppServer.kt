package io.github.huanmen.timetable.distribution

/** 提供更新、公告和插件目录的服务器。App 没有服务器时，这些功能不出现。 */
class AppServer(
    val baseUrl: String,
    /** 服务器连不上时，从这里读更新清单。 */
    val mirrorManifestUrl: String? = null,
    /** 除服务器外允许下载安装包的网站，以点开头表示它的全部子域名。 */
    val mirrorHosts: Set<String> = emptySet(),
)
