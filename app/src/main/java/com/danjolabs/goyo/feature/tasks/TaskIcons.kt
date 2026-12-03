package com.danjolabs.goyo.feature.tasks

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Hand-written icons the Tasks screens need beyond `Lucide` (which is generated; don't edit it). */
object TaskIcons {
    /** An empty 24 × 24 icon: keeps a menu option's text aligned under a checked one (`.menu .opt` padding-left 42). */
    val Blank: ImageVector by lazy {
        ImageVector.Builder("blank", 24.dp, 24.dp, 24f, 24f).build()
    }

    /** lucide `rotate-ccw`: Reopen a done task (tree menu). */
    val RotateCcw: ImageVector by lazy { stroke("rotate-ccw", "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8", "M3 3v5h5") }

    /** lucide `arrow-up`: the "↑ Before" drop zone in the tree. */
    val ArrowUp: ImageVector by lazy { stroke("arrow-up", "m5 12 7-7 7 7", "M12 19V5") }

    private fun stroke(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            // Black is only the path's paint; Icon tints it with a token colour.
            paths.forEach {
                addPath(
                    pathData = addPathNodes(it), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()
}
