package io.github.huanmen.timetable.core.ui.theme

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.huanmen.timetable.core.ui.R

/** Expressions of the app mascot. Faces are square busts; scenes are full-body portraits (about 3:4). */
enum class TimetableMascotPose(@DrawableRes val res: Int, val scene: Boolean = false) {
    Avatar(R.drawable.mascot_avatar),
    Happy(R.drawable.mascot_happy),
    Thinking(R.drawable.mascot_thinking),
    Searching(R.drawable.mascot_searching),
    Explain(R.drawable.mascot_explain),
    Celebrate(R.drawable.mascot_celebrate),
    Sleepy(R.drawable.mascot_sleepy),
    Warning(R.drawable.mascot_warning),
    Sorry(R.drawable.mascot_sorry),
    Error(R.drawable.mascot_error),
    Welcome(R.drawable.mascot_welcome, scene = true),
    Import(R.drawable.mascot_import, scene = true),
    NoClass(R.drawable.mascot_no_class, scene = true),
    AllDone(R.drawable.mascot_all_done, scene = true),
    NoNetwork(R.drawable.mascot_no_network, scene = true),
    Reminder(R.drawable.mascot_reminder, scene = true),
    Calendar(R.drawable.mascot_calendar, scene = true),
    Map(R.drawable.mascot_map, scene = true),
    Homework(R.drawable.mascot_homework, scene = true),
    Night(R.drawable.mascot_night, scene = true),
    GameGuide(R.drawable.mascot_game_guide, scene = true),
    GameCatch(R.drawable.mascot_game_catch, scene = true),
    GameFound(R.drawable.mascot_game_found, scene = true),
}

enum class TimetableDecoration(@DrawableRes val res: Int) {
    Citong(R.drawable.deco_citong), Fish(R.drawable.deco_fish), Ribbon(R.drawable.deco_ribbon), Stars(R.drawable.deco_stars),
}

/** Decorative by default; pass [contentDescription] only when the picture carries meaning on its own. */
@Composable
fun TimetableMascot(pose: TimetableMascotPose, modifier: Modifier = Modifier, size: Dp = if (pose.scene) 132.dp else 56.dp, contentDescription: String? = null) {
    Image(
        painterResource(pose.res), contentDescription,
        modifier.size(if (pose.scene) size * 0.78f else size, size),
        contentScale = ContentScale.Fit,
    )
}

@Composable
fun TimetableDecorationImage(decoration: TimetableDecoration, modifier: Modifier = Modifier, size: Dp = 28.dp) {
    Image(painterResource(decoration.res), null, modifier.size(size), contentScale = ContentScale.Fit)
}

/** Inline empty list placeholder: smaller than [TimetableEmptyState] and without a card, for use inside an existing page. */
@Composable
fun TimetableEmptyHint(
    text: String,
    modifier: Modifier = Modifier,
    pose: TimetableMascotPose = TimetableMascotPose.NoClass,
    detail: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = LocalTimetableColors.current
    Column(modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        TimetableMascot(pose, size = if (pose.scene) 112.dp else 64.dp)
        Spacer(Modifier.height(10.dp))
        Text(text, style = TimetableTypography.courseTitle, color = colors.ink, textAlign = TextAlign.Center)
        if (detail != null) {
            Spacer(Modifier.height(4.dp))
            Text(detail, Modifier.widthIn(max = 300.dp), style = TimetableTypography.meta, color = colors.mut, textAlign = TextAlign.Center)
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(12.dp))
            TimetableButton(onClick = onAction, tone = TimetableButtonTone.Tonal, small = true) { Text(actionLabel) }
        }
    }
}

/** A one-time hint that stays hidden after the user closes it. Keys must be stable across releases. */
@Composable
fun TimetableOnceTip(
    key: String,
    text: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector = Icons.Outlined.Lightbulb,
) {
    val context = LocalContext.current
    var visible by remember(key) { mutableStateOf(!TimetableTips.dismissed(context, key)) }
    if (!visible) return
    TimetableTipCard(text, modifier, title = title, icon = icon, onDismiss = {
        visible = false
        TimetableTips.dismiss(context, key)
    })
}

object TimetableTips {
    private const val PREFS = "timetable_tips"
    fun dismissed(context: Context, key: String) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(key, false)
    fun dismiss(context: Context, key: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(key, true).apply()
    }
    fun resetAll(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
