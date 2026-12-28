package io.github.huanmen.timetable.campus

import androidx.compose.runtime.Composable
import io.github.huanmen.timetable.core.campus.CampusAccess
import kotlinx.coroutines.flow.Flow

/**
 * App 自带的校园网：在校外也能连上学校网站。由各学校版本的 Host.kt 提供，全进程只有一个。
 *
 * 用户填好账号并开启后，课表、成绩、作业、定时检查和插件都通过它访问学校。
 */
interface BuiltInCampus : CampusAccess {
    suspend fun ready(): Boolean

    /** “我的”里显示的状态。 */
    val summary: Flow<String>

    @Composable fun Settings(onBack: () -> Unit)

    /** 盖在整个 App 上的界面。任何页面都可能发起登录，短信验证码要在当前页面上输入。 */
    @Composable fun Overlay()
}
