package io.github.huanmen.timetable.core.school

import io.github.huanmen.timetable.core.domain.model.CampusArea
import io.github.huanmen.timetable.core.domain.model.CampusPlace

/**
 * 校园地图。
 *
 * 地图网页和地点数据由学校放进 assets 的 `offline-campus`，入口是 `mobile.html`。
 * App 提供定位、外部导航、选点和用户修改的保存。
 */
interface CampusMap {
    /** 地图画到的范围，超出就不能选点或编辑。 */
    val area: CampusArea
    /** 比 [area] 稍大，定位落在外面时当作不在学校。 */
    val nearby: CampusArea
    /** 用户修改地图后，存档文件里的格式名。发布后不要改。 */
    val editFormat: String
    /** 以前的版本把修改存在网页里时用的键，没有就留空。 */
    val webStorageKey: String? get() = null
    /** 随包地点数据的版本。改了 `initial-edits.json` 就换一个，用户的修改会保留。 */
    val dataVersion: String

    /** 把课表里的教室写法整理成好读的样子，如“教一404”变成“教一楼4楼404室”。 */
    fun roomName(room: String): String = room
    /** 教室所在的楼。 */
    fun buildingName(room: String): String = room
    /** 教室的位置，交给手机上的地图软件导航；找不到时返回空。 */
    fun locate(room: String): CampusPlace?
    /** 旧版地图里用户给地点起的别名，按地点名称归类。 */
    fun legacyAliases(): Map<String, Set<String>> = emptyMap()
}
