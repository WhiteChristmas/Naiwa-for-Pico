package com.example.picospatialdemo.pa7f3c912.ui.voice.components

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme

internal enum class Glyph(val path: String) {
    Wave("M2 10v4 M7 6v12 M12 2v20 M17 7v10 M22 10v4"),
    Monitor("M4 4h16q2 0 2 2v9q0 2 -2 2H4q-2 0 -2 -2V6q0 -2 2 -2Z M12 17v4 M8 21h8"),
    Mic("M9 5a3 3 0 0 1 6 0v7a3 3 0 0 1 -6 0Z M5 11v1a7 7 0 0 0 14 0v-1 M12 19v3"),
    Muted("M3 3l18 18 M9 5a3 3 0 0 1 6 0v5 M9 9v3q0 4 5 2 M5 11v1a7 7 0 0 0 11 6 M19 11v1l-.4 2 M12 19v3"),
    Send("M12 20V4 M5 11l7 -7 7 7"),
    Clear("M3 6h18 M9 6V3h6v3 M6 6l1 15h10l1 -15 M10 10v7 M14 10v7"),
    Sliders("M3 7h4 M13 7h8 M3 17h9 M18 17h3 M7 7a3 3 0 1 0 6 0a3 3 0 1 0 -6 0 M12 17a3 3 0 1 0 6 0a3 3 0 1 0 -6 0"),
    Folder("M2 6q0 -2 2 -2h5l3 3h8q2 0 2 2v9q0 2 -2 2H4q-2 0 -2 -2Z M3 10h18"),
    Code("M7 7l-5 5 5 5 M17 7l5 5 -5 5 M14 4l-4 16"),
    Tasks("M3 6l2 2 4 -5 M12 6h9 M3 16l2 2 4 -5 M12 16h9"),
    Insert("M19 5L5 19 M5 8v11h11"),
    Panel("M3 5q0 -2 2 -2h14q2 0 2 2v14q0 2 -2 2H5q-2 0 -2 -2Z M14 3v18"),
    Power("M12 3v8 M18.36 6.64a9 9 0 1 1 -12.73 0"),
}

@Composable
internal fun VoiceIcon(
    glyph: Glyph,
    description: String? = null,
    tint: Color? = null,
    size: Dp = 24.dp,
) {
    val stroke = PicoTheme.colorScheme.labelPrimary
    val vector = remember(glyph, stroke) {
        ImageVector.Builder(glyph.name, 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = PathParser().parsePathString(glyph.path).toNodes(),
                stroke = SolidColor(stroke),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }
    val painter = rememberVectorPainter(vector)
    if (tint == null) {
        Icon(painter, description, modifier = Modifier.size(size))
    } else {
        Icon(painter, description, modifier = Modifier.size(size), tint = tint)
    }
}
