package com.example.rhythme

import android.os.Bundle
import android.text.TextUtils
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.activity.compose.BackHandler
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.rhythme.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private lateinit var hapticManager: HapticManager
    private lateinit var audioManager: AudioManager
    private lateinit var progressManager: ProgressManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.install(this) // a crash is kept, and offered for sharing at the next start
        hapticManager = HapticManager(this)
        audioManager = AudioManager()
        audioManager.loadSamples(assets) // recordings of the real instruments
        progressManager = ProgressManager(this)

        enableEdgeToEdge()
        setContent {
            // Layout direction follows the active language. Android can leave it stale after the
            // per-app language is cleared (Hebrew text in a left-to-right layout until restart).
            val locale = LocalConfiguration.current.locales[0]
            val direction = if (TextUtils.getLayoutDirectionFromLocale(locale) == View.LAYOUT_DIRECTION_RTL)
                LayoutDirection.Rtl else LayoutDirection.Ltr
            val playSettings = remember { PlaySettings(getSharedPreferences("rhythme_settings", MODE_PRIVATE)).apply { onAppOpen() } }
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
            MyApplicationTheme(mode = playSettings.themeMode, accent = playSettings.accent) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        var currentScreen by remember { mutableStateOf<Screen>(Screen.Play(null)) }
                        var lastPlay by remember { mutableStateOf(Screen.Play(null)) } // where "back" returns to
                        val drawerState = rememberDrawerState(DrawerValue.Closed)
                        val scope = rememberCoroutineScope()
                        val updates = remember { UpdateController(this@MainActivity) }
                        LaunchedEffect(Unit) { updates.check(silent = true) } // offer a newer GitHub build
                        CrashReportDialog() // after a crash: what went wrong, to share

                        fun goPlay(screen: Screen.Play) { lastPlay = screen; currentScreen = screen }

                        // Phone back button: menu closes first, then sub-screens return to play
                        BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
                        BackHandler(enabled = !drawerState.isOpen && currentScreen !is Screen.Play) { currentScreen = lastPlay }

                        ModalNavigationDrawer(
                            drawerState = drawerState,
                            gesturesEnabled = drawerState.isOpen, // edge swipes stay free for the slider and pager
                            drawerContent = {
                                AppDrawerContent(playSettings) { item ->
                                    scope.launch { drawerState.close() }
                                    currentScreen = Screen.Menu(item)
                                }
                            }
                        ) {
                            // Screens fade through each other (short, ease-out). Keyed by screen type so a
                            // lesson change inside the play screen updates in place instead of fading.
                            AnimatedContent(
                                targetState = currentScreen,
                                transitionSpec = {
                                    fadeIn(tween(SCREEN_FADE_MS, delayMillis = 90, easing = LinearOutSlowInEasing)) togetherWith
                                        fadeOut(tween(90))
                                },
                                contentKey = { it::class },
                                label = "screen"
                            ) { screen ->
                            when (screen) {
                                is Screen.Play -> {
                                    RhythmPlayScreen(
                                        playSettings,
                                        hapticManager,
                                        audioManager,
                                        progressManager,
                                        screen.lesson,
                                        onOpenLessons = { currentScreen = Screen.Lessons },
                                        onOpenMenu = { scope.launch { drawerState.open() } },
                                        onLessonChange = { lesson -> goPlay(Screen.Play(lesson)) }
                                    )
                                }
                                is Screen.Lessons -> {
                                    LessonScreen(
                                        progressManager,
                                        onLessonSelected = { lesson -> goPlay(Screen.Play(lesson)) },
                                        onBack = { goPlay(Screen.Play(null)) },
                                        onTwoPlayers = { currentScreen = Screen.TwoPlayers }
                                    )
                                }
                                is Screen.TwoPlayers -> {
                                    TwoPlayerScreen(
                                        playSettings,
                                        hapticManager,
                                        audioManager,
                                        onBack = { currentScreen = Screen.Lessons }
                                    )
                                }
                                is Screen.Menu -> {
                                    val back = { currentScreen = lastPlay }
                                    when (screen.item) {
                                        MenuItem.PROFILE -> ProfileScreen(playSettings, progressManager, back)
                                        MenuItem.LANGUAGE -> LanguageScreen(back)
                                        MenuItem.APPEARANCE -> AppearanceScreen(playSettings, back)
                                        MenuItem.INSTRUMENT -> InstrumentScreen(playSettings, audioManager, hapticManager, back)
                                        MenuItem.ABOUT -> AboutScreen(updates, back)
                                    }
                                }
                            }
                            }
                        }
                        UpdatePrompt(updates)
                    }
            }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        audioManager.start()
    }

    override fun onStop() {
        super.onStop()
        if (BackgroundPlayback.active) return // the player chose to play on in the background
        audioManager.stopTone()
        audioManager.stopTone2()
        audioManager.stop()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (BackgroundPlayback.active) BackgroundPlayback.stop(this)
        hapticManager.stop()
        audioManager.stopTone()
        audioManager.release()
    }
}

sealed class Screen {
    data class Play(val lesson: Lesson?) : Screen()
    object Lessons : Screen()
    object TwoPlayers : Screen()
    data class Menu(val item: MenuItem) : Screen()
}
