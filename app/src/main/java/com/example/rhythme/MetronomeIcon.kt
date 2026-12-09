package com.example.rhythme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Classic pyramid metronome with its pendulum (Material icons have none). Tinted like any Icon. */
val MetronomeIcon: ImageVector by lazy {
    ImageVector.Builder(name = "Metronome", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .path( // body
            stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(8.5f, 2.5f); lineTo(15.5f, 2.5f); lineTo(19.5f, 21.5f); lineTo(4.5f, 21.5f); close()
            moveTo(5.6f, 17f); lineTo(18.4f, 17f) // base
        }
        .path( // pendulum, swung to the right
            stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round
        ) {
            moveTo(12f, 17f); lineTo(16.6f, 5.2f)
        }
        .path(fill = SolidColor(Color.Black)) { // sliding weight on the pendulum
            moveTo(13.4f, 10.0f); lineTo(15.8f, 10.9f); lineTo(15.2f, 12.6f); lineTo(12.8f, 11.7f); close()
        }
        .build()
}

/** A chord: three note heads stacked on one stem (Material icons have none). Tinted like any Icon. */
val ChordIcon: ImageVector by lazy {
    ImageVector.Builder(name = "Chord", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round) {
            moveTo(15.2f, 19f); lineTo(15.2f, 2.5f) // the stem
        }
        .path(fill = SolidColor(Color.Black)) { // three heads, a third apart
            for (y in floatArrayOf(19f, 14f, 9f)) {
                moveTo(15.2f, y)
                arcTo(3.6f, 2.6f, -20f, false, true, 8f, y + 0.6f)
                arcTo(3.6f, 2.6f, -20f, false, true, 15.2f, y)
                close()
            }
        }
        .build()
}

/** A drum with two sticks (Material icons have none). Tinted like any Icon. */
val DrumIcon: ImageVector by lazy {
    ImageVector.Builder(name = "Drum", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .path(
            stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
        ) {
            // The head (an ellipse) and the shell under it
            moveTo(3.5f, 11f)
            arcTo(8.5f, 3f, 0f, false, true, 20.5f, 11f)
            arcTo(8.5f, 3f, 0f, false, true, 3.5f, 11f)
            moveTo(3.5f, 11f); lineTo(3.5f, 18f)
            arcTo(8.5f, 3f, 0f, false, false, 20.5f, 18f)
            lineTo(20.5f, 11f)
            // The sticks
            moveTo(9f, 9.5f); lineTo(4.5f, 2.5f)
            moveTo(15f, 9.5f); lineTo(19.5f, 2.5f)
        }
        .build()
}
