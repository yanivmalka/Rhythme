package com.example.rhythme

import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rhythme.ui.theme.Accent
import com.example.rhythme.ui.theme.ThemeMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Items of the ☰ menu. */
enum class MenuItem(@StringRes val titleRes: Int, val icon: ImageVector) {
    PROFILE(R.string.menu_profile, Icons.Filled.Person),
    LANGUAGE(R.string.menu_language, Icons.Filled.Language),
    APPEARANCE(R.string.menu_appearance, Icons.Filled.Palette),
    INSTRUMENT(R.string.menu_instrument, Icons.Filled.MusicNote),
    ABOUT(R.string.menu_about, Icons.Filled.Info),
}

@Composable
fun AppDrawerContent(settings: PlaySettings, onSelect: (MenuItem) -> Unit) {
    ModalDrawerSheet(modifier = Modifier.width(300.dp)) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 28.dp)) {
            Text(stringResource(R.string.app_name), fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
            Text(
                settings.profileName.ifBlank { stringResource(R.string.profile_guest) },
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))
        MenuItem.entries.forEach { item ->
            NavigationDrawerItem(
                label = { Text(stringResource(item.titleRes)) },
                icon = { Icon(item.icon, contentDescription = null) },
                selected = false,
                onClick = { onSelect(item) },
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
    }
}

/** Common frame for the menu screens: back arrow + title, scrollable content. */
@Composable
private fun MenuPage(@StringRes title: Int, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 16.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
            }
            Text(stringResource(title), fontSize = 24.sp)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp),
            content = content
        )
    }
}

@Composable
fun ProfileScreen(settings: PlaySettings, progressManager: ProgressManager, onBack: () -> Unit) {
    val all = remember { progressManager.getAllProgress() }
    val lessonCount = LessonCurriculum.lessons.size
    MenuPage(R.string.menu_profile, onBack) {
        OutlinedTextField(
            value = settings.profileName,
            onValueChange = { settings.profileName = it.take(30) },
            label = { Text(stringResource(R.string.profile_name_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Star, contentDescription = null, tint = StarGold, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(R.string.profile_stats_stars, all.sumOf { it.stars }, lessonCount * LessonProgress.MAX_STARS),
                fontSize = 18.sp
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.profile_stats_lessons, all.count { it.attempts > 0 }, lessonCount), fontSize = 16.sp)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.profile_stats_holds, all.sumOf { it.attempts }), fontSize = 16.sp)
        Spacer(Modifier.height(28.dp))
        Text(
            stringResource(R.string.profile_cloud_note),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun LanguageScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    MenuPage(R.string.menu_language, onBack) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Text(stringResource(R.string.lang_unsupported), fontSize = 15.sp)
            return@MenuPage
        }
        val localeManager = context.getSystemService(LocaleManager::class.java)
        val current = localeManager.applicationLocales.toLanguageTags()
        // (tag, label): "" = follow the phone; Hebrew is "iw" on Android
        val options = listOf(
            "" to stringResource(R.string.lang_system),
            "en" to stringResource(R.string.lang_english),
            "iw" to stringResource(R.string.lang_hebrew),
        )
        options.forEach { (tag, label) ->
            val selected = if (tag.isEmpty()) current.isEmpty() else current.startsWith(tag) ||
                (tag == "iw" && current.startsWith("he"))
            ChoiceRow(label, selected) {
                // Android restarts the screen in the new language
                localeManager.applicationLocales =
                    if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
            }
        }
    }
}

/** Colors: dark, light or as the phone is set, and the app's color scheme (each fits both). */
@Composable
fun AppearanceScreen(settings: PlaySettings, onBack: () -> Unit) {
    MenuPage(R.string.menu_appearance, onBack) {
        Text(
            stringResource(R.string.appearance_mode),
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp)
        )
        listOf(
            ThemeMode.SYSTEM to R.string.theme_system,
            ThemeMode.DARK to R.string.theme_dark,
            ThemeMode.LIGHT to R.string.theme_light,
        ).forEach { (m, res) ->
            ChoiceRow(stringResource(res), settings.themeMode == m) { settings.themeMode = m }
        }
        Text(
            stringResource(R.string.appearance_colors),
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, top = 18.dp, bottom = 4.dp)
        )
        val dark = !com.example.rhythme.ui.theme.Palette.light
        Accent.entries.forEach { a ->
            val selected = settings.accent == a
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else Color.Transparent)
                    .clickable { settings.accent = a }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                // Both shades: for a dim room and for daylight; the one in use is the bigger one
                Box(Modifier.size(if (dark) 28.dp else 20.dp).clip(CircleShape).background(a.dark))
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(if (dark) 20.dp else 28.dp).clip(CircleShape).background(a.light))
                Spacer(Modifier.width(14.dp))
                Text(stringResource(a.nameRes), fontSize = 17.sp, modifier = Modifier.weight(1f))
                if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InstrumentScreen(settings: PlaySettings, audioManager: AudioManager, hapticManager: HapticManager, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var previewJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun preview() { // short preview of the current instrument and note
        audioManager.instrument = settings.instrument
        audioManager.frequency = settings.baseHz
        audioManager.toneLevel = volumeGain(settings.toneVolume)
        previewJob?.cancel()
        previewJob = scope.launch {
            audioManager.startTone(0.35f)
            delay(700)
            audioManager.stopTone()
        }
    }
    MenuPage(R.string.menu_instrument, onBack) {
        Text(
            stringResource(R.string.instrument_hint),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        Instrument.entries.forEach { instrument ->
            ChoiceRow(stringResource(instrument.nameRes), settings.instrument == instrument) {
                settings.instrument = instrument
                preview()
            }
        }

        // The note (pitch) the instrument plays while holding
        Text(
            stringResource(R.string.note_pitch_title),
            fontSize = 20.sp,
            modifier = Modifier.padding(top = 28.dp, bottom = 12.dp)
        )
        PitchChips(settings.pitchIndex) {
            settings.pitchIndex = it
            preview()
        }

        LevelSlider(R.string.volume_tone, settings.toneVolume, { settings.toneVolume = it }) { preview() }

        // Successive notes can walk up and down a scale that starts on that note
        Text(
            stringResource(R.string.scale_title),
            fontSize = 20.sp,
            modifier = Modifier.padding(top = 28.dp)
        )
        Text(
            stringResource(R.string.scale_hint),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        Scale.entries.forEach { scale ->
            ChoiceRow(stringResource(scale.nameRes), settings.scale == scale) {
                settings.scale = scale
                // Hear it: once up the scale
                audioManager.instrument = settings.instrument
                previewJob?.cancel()
                previewJob = scope.launch {
                    try {
                        for (step in scale.semitones.indices) {
                            audioManager.frequency = scale.hz(settings.baseHz, step)
                            audioManager.strike()
                            audioManager.startTone(0.35f)
                            delay(230)
                        }
                    } finally {
                        audioManager.stopTone()
                        audioManager.frequency = settings.baseHz
                    }
                }
            }
        }

        // The scale, the note and the octave may change by themselves, in harmony
        SwitchRow(stringResource(R.string.scale_auto), settings.scaleAuto) { settings.scaleAuto = it }
        SwitchRow(stringResource(R.string.note_auto), settings.noteAuto) { settings.noteAuto = it }
        SwitchRow(stringResource(R.string.octave_auto), settings.octaveAuto) { settings.octaveAuto = it }
        SwitchRow(stringResource(R.string.harmonic_title), settings.harmonicMoves) { settings.harmonicMoves = it }
        Text(
            stringResource(R.string.harmonic_hint),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        // The aids fade as the player locks in: each one by choice, or all of them in turn
        Text(
            stringResource(R.string.fading_title),
            fontSize = 20.sp,
            modifier = Modifier.padding(top = 28.dp)
        )
        Text(
            stringResource(R.string.fading_hint),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        SwitchRow(stringResource(R.string.fade_auto_title), settings.fadeAuto) { settings.fadeAuto = it }
        Column(Modifier.padding(horizontal = 8.dp)) { FadePaceChips(settings) }
        if (!settings.fadeAuto) {
            Aid.entries.forEach { aid ->
                SwitchRow(stringResource(aid.nameRes), settings.fadeOn(aid)) { settings.setFade(aid, it) }
            }
        }

        // When playing stops by itself, and the running man on the graph
        Spacer(Modifier.height(16.dp))
        AutoStopSlider(settings.autoStopSec) { settings.autoStopSec = it }
        SwitchRow(stringResource(R.string.runner_title), settings.practiceRunner) { settings.practiceRunner = it }
        Text(
            stringResource(R.string.runner_hint),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )

        LevelSlider(R.string.volume_click, settings.clickVolume, { settings.clickVolume = it }) {
            audioManager.playClick(volumeGain(settings.clickVolume), accent = 2)
        }

        // A sound where the note ends and the rest begins, its loudness and its note
        SwitchRow(stringResource(R.string.rest_sound_title), settings.restSound) {
            settings.restSound = it
            if (it) audioManager.playRestCue(settings.restPitch, volumeGain(settings.restVolume))
        }
        if (settings.restSound) {
            LevelSlider(R.string.volume_rest, settings.restVolume, { settings.restVolume = it }) {
                audioManager.playRestCue(settings.restPitch, volumeGain(settings.restVolume))
            }
            PitchTitle(R.string.rest_pitch_title)
            PitchChips(settings.restPitch, allowAuto = true) {
                settings.restPitch = it
                audioManager.playRestCue(it, volumeGain(settings.restVolume))
            }
        }

        // Imitate mode: the sound of the player's own press
        Text(
            stringResource(R.string.touch_sound_title),
            fontSize = 20.sp,
            modifier = Modifier.padding(top = 28.dp)
        )
        Text(
            stringResource(R.string.touch_sound_hint),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        TouchSound.entries.forEach { sound ->
            ChoiceRow(stringResource(sound.nameRes), settings.touchSound == sound) {
                settings.touchSound = sound
                audioManager.playTouchSound(sound, settings.touchPitch, volumeGain(settings.touchVolume))
            }
        }
        if (settings.touchSound != TouchSound.OFF) {
            LevelSlider(R.string.volume_touch, settings.touchVolume, { settings.touchVolume = it }) {
                audioManager.playTouchSound(settings.touchSound, settings.touchPitch, volumeGain(settings.touchVolume))
            }
        }
        if (settings.touchSound != TouchSound.OFF && settings.touchSound != TouchSound.CLICK) {
            PitchTitle(R.string.touch_pitch_title)
            PitchChips(settings.touchPitch, allowAuto = true) {
                settings.touchPitch = it
                audioManager.playTouchSound(settings.touchSound, it, volumeGain(settings.touchVolume))
            }
        }

        // Vibration strength
        Text(
            stringResource(R.string.vibration_strength_title, settings.vibrationStrength),
            fontSize = 20.sp,
            modifier = Modifier.padding(top = 28.dp)
        )
        if (hapticManager.hasAmplitudeControl) {
            Slider(
                value = settings.vibrationStrength.toFloat(),
                onValueChange = { settings.vibrationStrength = ((it + 5) / 10).toInt() * 10 },
                onValueChangeFinished = { // feel the chosen strength
                    hapticManager.strength = settings.vibrationStrength / 100f
                    hapticManager.vibrate(150, 255)
                },
                valueRange = 10f..100f,
                steps = 8
            )
        } else {
            Text(
                stringResource(R.string.vibration_strength_fixed),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun AboutScreen(updates: UpdateController, onBack: () -> Unit) {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
    }
    MenuPage(R.string.menu_about, onBack) {
        Text(stringResource(R.string.app_name), fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.about_version, version), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.about_text), fontSize = 16.sp, lineHeight = 24.sp)
        Text(
            stringResource(R.string.about_credits),
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp)
        )
        Spacer(Modifier.height(32.dp))
        UpdateSection(updates)
    }
}

/** Loudness of one kind of sound: its name with the level, and a slider (0..100). Letting go plays it. */
@Composable
private fun LevelSlider(@StringRes title: Int, value: Int, onChange: (Int) -> Unit, onRelease: () -> Unit) {
    Text(
        stringResource(title, value),
        fontSize = 15.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 8.dp, top = 14.dp)
    )
    Slider(
        value = value.toFloat(),
        onValueChange = { onChange(((it + 2.5f) / 5).toInt() * 5) },
        onValueChangeFinished = onRelease,
        valueRange = 0f..100f,
        steps = 19
    )
}

/** Small heading over a row of pitch chips, saying which sound they tune. */
@Composable
private fun PitchTitle(@StringRes title: Int) {
    Text(
        stringResource(title),
        fontSize = 15.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 8.dp, top = 14.dp, bottom = 8.dp)
    )
}

/** The eight notes as chips; used for the held note and for the cue sounds. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PitchChips(selected: Int, allowAuto: Boolean = false, onSelect: (Int) -> Unit) {
    val names = stringArrayResource(R.array.pitch_names)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Auto: a note that always fits the scale being played (see AUTO_PITCH)
        if (allowAuto) {
            FilterChip(
                selected = selected == AUTO_PITCH,
                onClick = { onSelect(AUTO_PITCH) },
                label = { Text(stringResource(R.string.pitch_auto), fontSize = 16.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) }
            )
        }
        names.forEachIndexed { i, name ->
            FilterChip(
                selected = selected == i,
                onClick = { onSelect(i) },
                label = { Text(name, fontSize = 18.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) }
            )
        }
    }
}

/** A setting that is on or off: label and switch; the whole row toggles it. */
@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 28.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(label, fontSize = 18.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 18.sp)
    }
}
