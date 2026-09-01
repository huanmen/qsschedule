package cn.qztc.timetable.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.core.ui.glass.GlassRole
import cn.qztc.timetable.core.ui.glass.GlassSurface
import cn.qztc.timetable.core.ui.theme.LocalQztcColors
import cn.qztc.timetable.core.ui.theme.QztcSpacing
import cn.qztc.timetable.core.ui.theme.QztcTypography

private const val REPOSITORY_URL = "https://github.com/huanmen/qsschedule"

@Composable
fun PrivacyAboutScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalQztcColors.current
    val context = LocalContext.current
    Column(modifier.fillMaxSize().background(colors.solid2)) {
        Row(
            Modifier.fillMaxWidth().height(60.dp).padding(horizontal = QztcSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = colors.ink)
            }
            Text("隐私与关于", style = QztcTypography.pageTitle, color = colors.ink)
        }
        Column(
            Modifier.fillMaxWidth().padding(QztcSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(QztcSpacing.md),
        ) {
            GlassSurface(role = GlassRole.CONTENT, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(QztcSpacing.xl), verticalArrangement = Arrangement.spacedBy(QztcSpacing.sm)) {
                    Text("本地优先", style = QztcTypography.courseTitle, color = colors.ink)
                    Text("课表、导入记录和快照默认保存在本机。教务登录信息使用 Android Keystore 保护，不会写入日志或分享内容。", style = QztcTypography.body, color = colors.mut)
                    Text("后台同步只在用户开启后运行，学校页面和网络请求仍受系统权限与学校网络条件影响。", style = QztcTypography.body, color = colors.mut)
                    Text("定位权限仅用于校内路线起点和路线更新，位置不会写入课表、快照或日志，也不会由本项目上传。", style = QztcTypography.body, color = colors.mut)
                }
            }
            GlassSurface(
                role = GlassRole.CONTENT,
                modifier = Modifier.fillMaxWidth().clickable {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(REPOSITORY_URL))) }
                },
            ) {
                Row(Modifier.fillMaxWidth().padding(QztcSpacing.xl), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Code, contentDescription = null, tint = colors.accent)
                    Column(Modifier.padding(start = QztcSpacing.md).weight(1f)) {
                        Text("项目代码仓库", style = QztcTypography.courseTitle, color = colors.ink)
                        Text("GitHub · huanmen/qsschedule", style = QztcTypography.meta, color = colors.mut)
                    }
                    Text("打开", style = QztcTypography.meta, color = colors.accentDeep)
                }
            }
            Spacer(Modifier.height(QztcSpacing.sm))
            Text("泉师课程表 · Android", style = QztcTypography.meta, color = colors.mut, modifier = Modifier.padding(horizontal = QztcSpacing.sm))
        }
    }
}
