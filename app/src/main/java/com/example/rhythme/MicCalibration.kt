package com.example.rhythme

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.os.SystemClock
import com.example.rhythme.ui.theme.Gold
import com.example.rhythme.ui.theme.Ink
import com.example.rhythme.ui.theme.Miss
import com.example.rhythme.ui.theme.Hit as ReleaseGreen
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** How many takes of the sound a calibration records. */
private const val TAKES = 5

/**
 * In the microphone's menu: what kind of sound counts as a press (any sound, a clap, a finger snap,
 * a drum, the voice, whistling, an instrument), calibrating it to the player's own sound, and a
 * live answer to "was that one taken?".
 */
@Composable
internal fun MicSoundPanel(settings: PlaySettings, micRef: Array<MicInput?>, active: Boolean) {
    var calibrating by remember { mutableStateOf(false) }
    val source = settings.micSource
    val profile = settings.micProfile
    Column(Modifier.padding(top = 8.dp)) {
        Text(stringResource(R.string.mic_src_title), fontSize = 14.sp)
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (s in MicSource.entries) {
                FilterChip(
                    selected = s == source,
                    onClick = withTap { settings.micSource = s },
                    label = { Text(stringResource(s.nameRes), fontSize = 13.sp) }
                )
            }
        }
        Text(
            stringResource(
                when {
                    source == MicSource.ANY -> R.string.mic_src_any_hint
                    source.percussive -> R.string.mic_src_hit_hint
                    else -> R.string.mic_src_held_hint
                }
            ),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (source != MicSource.ANY) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                Text(
                    stringResource(if (profile?.calibrated == true) R.string.mic_cal_done else R.string.mic_cal_preset),
                    fontSize = 12.sp,
                    color = if (profile?.calibrated == true) ReleaseGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (profile?.calibrated == true) {
                    TextButton(onClick = withTap { settings.saveMicCalibration(null) }) { Text(stringResource(R.string.mic_cal_reset)) }
                }
                OutlinedButton(onClick = withTap { calibrating = true }, enabled = active) { Text(stringResource(R.string.mic_cal_start)) }
            }
            HeardIndicator(micRef, active)
        }
    }
    if (calibrating) {
        val mic = micRef[0]
        if (mic == null) calibrating = false
        else CalibrationDialog(source, mic,
            onDone = { p, sens ->
                settings.saveMicCalibration(p)
                settings.micSensitivity = sens
                calibrating = false
            },
            onCancel = { calibrating = false })
    }
}

/** The last sound heard: taken (green, with how alike it was) or not taken (red). */
@Composable
private fun HeardIndicator(micRef: Array<MicInput?>, active: Boolean) {
    var text by remember { mutableStateOf<Pair<Boolean, Int>?>(null) }
    LaunchedEffect(active) {
        while (active) {
            val m = micRef[0]
            text = if (m != null && m.lastHeardAt > 0 && SystemClock.uptimeMillis() - m.lastHeardAt < 1800) {
                m.lastAccepted to (m.lastMatch * 100).roundToInt().coerceIn(0, 100)
            } else null
            delay(100)
        }
        text = null
    }
    val t = text
    Text(
        when {
            t == null -> stringResource(R.string.mic_heard_wait)
            t.first -> stringResource(R.string.mic_heard_ok, t.second)
            else -> stringResource(R.string.mic_heard_no, t.second)
        },
        fontSize = 12.sp,
        color = when {
            t == null -> MaterialTheme.colorScheme.onSurfaceVariant
            t.first -> ReleaseGreen
            else -> Miss
        }
    )
}

/**
 * Records [TAKES] takes of the player's sound, then keeps their color as the profile and sets the
 * sensitivity a little under how loud they were.
 */
@Composable
private fun CalibrationDialog(source: MicSource, mic: MicInput, onDone: (SoundProfile, Int) -> Unit, onCancel: () -> Unit) {
    val takes = remember { mutableStateListOf<FloatArray>() }
    val levels = remember { mutableStateListOf<Float>() }
    DisposableEffect(mic) {
        mic.capture = { bands, above ->
            if (takes.size < TAKES) { takes.add(bands); levels.add(above) }
        }
        onDispose { mic.capture = null }
    }
    val done = takes.size >= TAKES
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.mic_cal_title, stringResource(source.nameRes))) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(if (done) R.string.mic_cal_finished else if (source.percussive) R.string.mic_cal_hit_steps else R.string.mic_cal_held_steps, TAKES),
                    fontSize = 14.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in 0 until TAKES) {
                        Box(
                            Modifier.size(18.dp).clip(CircleShape)
                                .background(if (i < takes.size) Gold else Ink.copy(alpha = 0.15f))
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = done, onClick = withTap {
                val p = SoundProfile.fromTakes(source, takes.toList())
                // A little under the softest take, so the same sound always passes
                val sens = ((levels.minOrNull() ?: 14f) * 0.6f).roundToInt().coerceIn(6, 30)
                onDone(p, sens)
            }) { Text(stringResource(R.string.mic_cal_save)) }
        },
        dismissButton = {
            Row {
                if (takes.isNotEmpty()) TextButton(onClick = withTap { takes.clear(); levels.clear() }) { Text(stringResource(R.string.mic_cal_again)) }
                TextButton(onClick = withTap(onCancel)) { Text(stringResource(R.string.sd_close)) }
            }
        }
    )
}
