package com.danjolabs.goyo.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.danjolabs.goyo.GoyoApplication
import com.danjolabs.goyo.MainActivity
import com.danjolabs.goyo.navigation.DeepLink
import com.danjolabs.goyo.navigation.DeepLinks
import com.danjolabs.goyo.ui.theme.DarkGoyoColors
import com.danjolabs.goyo.ui.theme.GoyoColors
import com.danjolabs.goyo.ui.theme.LightGoyoColors

/** Goyo's colour tokens for widgets, light or dark with the launcher. */
internal object WidgetColors {
    private fun token(pick: (GoyoColors) -> Color): ColorProvider =
        ColorProvider(pick(LightGoyoColors), pick(DarkGoyoColors))

    val background = token { it.background }
    val foreground = token { it.foreground }
    val muted = token { it.mutedForeground }
    val destructive = token { it.destructive }
}

/** Opens the app at [link]. An app already open gets the link in onNewIntent instead of a second copy on top. */
internal fun Context.open(link: DeepLink): Action = actionStartActivity(
    Intent(this, MainActivity::class.java)
        .setData(Uri.parse(DeepLinks.uri(link)))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
)

private val TargetMin = 48.dp
private val Gutter = 16.dp

/**
 * A widget's card: a header with the destination's icon, its title and [count] (tapping it opens [open]), an
 * optional [trailing] button, then [content].
 */
@Composable
internal fun WidgetFrame(
    @DrawableRes icon: Int,
    title: String,
    count: Int?,
    open: Action,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(16.dp).background(WidgetColors.background),
    ) {
        Row(GlanceModifier.fillMaxWidth().height(TargetMin), verticalAlignment = Alignment.CenterVertically) {
            Row(
                GlanceModifier.defaultWeight().height(TargetMin).padding(start = Gutter).clickable(open),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, null, WidgetColors.foreground)
                Spacer(GlanceModifier.width(8.dp))
                Text(
                    title,
                    style = TextStyle(
                        color = WidgetColors.foreground,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
                if (count != null) {
                    Spacer(GlanceModifier.width(6.dp))
                    Text("$count", style = TextStyle(color = WidgetColors.muted, fontSize = 16.sp), maxLines = 1)
                }
            }
            trailing?.invoke()
        }
        content()
    }
}

@Composable
internal fun Icon(
    @DrawableRes icon: Int,
    description: String?,
    color: ColorProvider,
    modifier: GlanceModifier = GlanceModifier,
) {
    Image(ImageProvider(icon), description, modifier.size(20.dp), colorFilter = ColorFilter.tint(color))
}

/** A 48 dp square button showing [icon]. */
@Composable
internal fun IconButton(@DrawableRes icon: Int, description: String, onClick: Action) {
    Box(GlanceModifier.size(TargetMin).clickable(onClick), contentAlignment = Alignment.Center) {
        Icon(icon, description, WidgetColors.foreground)
    }
}

/** A list row: [title] over an optional [detail], one line each, with optional [leading] and [trailing] buttons. */
@Composable
internal fun WidgetRow(
    title: String,
    detail: String?,
    onClick: Action,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        leading?.invoke()
        Column(
            GlanceModifier.defaultWeight().padding(
                start = if (leading == null) Gutter else 0.dp,
                end = if (trailing == null) Gutter else 0.dp,
                top = 6.dp,
                bottom = 6.dp,
            )
                .clickable(onClick),
        ) {
            Text(title, style = TextStyle(color = WidgetColors.foreground, fontSize = 14.sp), maxLines = 1)
            if (!detail.isNullOrEmpty()) {
                Text(detail, style = TextStyle(color = WidgetColors.muted, fontSize = 12.sp), maxLines = 1)
            }
        }
        trailing?.invoke()
    }
}

/** A section label in a list ("Overdue · 2", "Tomorrow"). */
@Composable
internal fun SectionLabel(text: String, late: Boolean = false) {
    Text(
        text,
        modifier = GlanceModifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 8.dp, bottom = 2.dp),
        style = TextStyle(
            color = if (late) WidgetColors.destructive else WidgetColors.muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        ),
        maxLines = 1,
    )
}

/** What a list says when it has no rows. */
@Composable
internal fun EmptyMessage(text: String, modifier: GlanceModifier = GlanceModifier) {
    Box(modifier.fillMaxSize().padding(Gutter), contentAlignment = Alignment.Center) {
        Text(text, style = TextStyle(color = WidgetColors.muted, fontSize = 14.sp))
    }
}

/** The app's store, which may be loaded for the first time here when no activity has run. */
internal val Context.goyo: GoyoApplication get() = applicationContext as GoyoApplication
