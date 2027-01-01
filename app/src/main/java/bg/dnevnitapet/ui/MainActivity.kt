package bg.dnevnitapet.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

enum class Screen { HOME, HISTORY, FAVORITES, SETTINGS, CROP, MY_PHOTOS, ARCHIVE, WORK }

/** Opening a screen over the main one, and closing it (closing is quicker: it should feel light). */
private const val OPEN_MS = 360
private const val CLOSE_MS = 260

/** How far the back gesture moves the screen (share of the width) before it is let go. */
private const val DRAG_SHARE = 0.4f

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // The "Работен график" shortcut (long press on the icon, or its own icon on the home screen).
        if (savedInstanceState == null) openFrom(intent)
        // Screen checks of test builds open the painting screen directly.
        if (bg.dnevnitapet.BuildConfig.DEBUG && intent?.getBooleanExtra("debugArt", false) == true) vm.debugShowArt()
        setContent {
            AppTheme {
                var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
                // The crop editor returns to the screen it was opened from.
                var cropFrom by rememberSaveable { mutableStateOf(Screen.HOME) }
                // A screen asked for from outside (the schedule shortcut).
                val openRequest by vm.openScreen.collectAsStateWithLifecycle()
                LaunchedEffect(openRequest) {
                    openRequest?.let {
                        screen = it
                        vm.openHandled()
                    }
                }
                // The crop editor is dark by day too: the clock above it is white then.
                val night = isSystemInDarkTheme()
                LaunchedEffect(screen, night) {
                    WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !night && screen != Screen.CROP
                }
                val messages = remember { SnackbarHostState() }
                CollectMessages(vm, messages)
                CompositionLocalProvider(LocalMessages provides messages) {
                    // The main screen always stays ready underneath; the other screens slide in over
                    // it from the right and slide away again. Going back therefore never has to build
                    // the main screen first: it is simply uncovered, smoothly.
                    var overlay by remember { mutableStateOf(screen.takeIf { it != Screen.HOME }) }
                    // 0 = the screen on top is in place, 1 = it is off to the right.
                    val away = remember { Animatable(if (screen == Screen.HOME) 1f else 0f) }
                    val navScope = rememberCoroutineScope()
                    LaunchedEffect(screen) {
                        if (screen == Screen.HOME) {
                            if (overlay != null) {
                                away.animateTo(1f, tween(CLOSE_MS, easing = FastOutSlowInEasing))
                                overlay = null
                            }
                        } else {
                            val opening = overlay == null || away.value > 0.99f
                            overlay = screen
                            if (opening) {
                                away.snapTo(1f)
                                away.animateTo(0f, tween(OPEN_MS, easing = EmphasizedDecelerate))
                            } else if (away.value > 0f) {
                                away.animateTo(0f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow))
                            }
                        }
                    }
                    // The back gesture: the screen follows the finger to the right, the main screen
                    // shows underneath. Letting go closes it; changing one's mind slides it back.
                    PredictiveBackHandler(enabled = screen != Screen.HOME) { events ->
                        val to = if (screen == Screen.CROP) cropFrom else Screen.HOME
                        if (to != Screen.HOME) {
                            events.collect { }
                            screen = to
                            return@PredictiveBackHandler
                        }
                        try {
                            events.collect { e -> away.snapTo(e.progress.coerceIn(0f, 1f) * DRAG_SHARE) }
                            screen = Screen.HOME
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            navScope.launch { away.animateTo(0f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)) }
                            throw e
                        }
                    }
                    // Fully covered: the main screen is not drawn and not read out (saves work, and
                    // the screen readers and tests see only the screen on top).
                    val covered by remember { derivedStateOf { overlay != null && away.value < 0.001f } }
                    Box(Modifier.fillMaxSize()) {
                        Box(
                            Modifier.fillMaxSize()
                                .graphicsLayer {
                                    if (overlay != null) {
                                        // A little parallax: the main screen moves back slightly while covered.
                                        translationX = -size.width * 0.08f * (1f - away.value)
                                        alpha = if (covered) 0f else 1f
                                    }
                                }
                                .then(if (covered) Modifier.clearAndSetSemantics { } else Modifier),
                        ) {
                            HomeScreen(vm, onNavigate = {
                                if (it == Screen.CROP) cropFrom = Screen.HOME
                                screen = it
                            })
                        }
                        val top = overlay
                        if (top != null) {
                            // A soft shade over the main screen gives depth while the screen slides.
                            Box(Modifier.fillMaxSize().graphicsLayer { alpha = 0.32f * (1f - away.value) }.background(Color.Black))
                            Box(
                                Modifier.fillMaxSize().graphicsLayer {
                                    translationX = size.width * away.value
                                    val r = (away.value * 6f).coerceAtMost(1f) * 28.dp.toPx()
                                    if (r > 0f) {
                                        shape = RoundedCornerShape(r)
                                        clip = true
                                    }
                                },
                            ) {
                                // Between two screens on top (Settings → My photos, History → crop): a quick cross-fade.
                                AnimatedContent(
                                    targetState = top,
                                    transitionSpec = {
                                        (fadeIn(tween(220, delayMillis = 50, easing = EmphasizedDecelerate)) + scaleIn(tween(260, easing = EmphasizedDecelerate), initialScale = 0.97f)) togetherWith
                                            fadeOut(tween(110, easing = EmphasizedAccelerate))
                                    },
                                    contentKey = { it },
                                    label = "on top",
                                ) { shown ->
                                    when (shown) {
                                        Screen.HOME -> Unit
                                        Screen.MY_PHOTOS -> MyPhotosScreen(
                                            vm,
                                            onBack = { screen = Screen.HOME },
                                            onOpenCrop = {
                                                cropFrom = Screen.MY_PHOTOS
                                                screen = Screen.CROP
                                            },
                                        )
                                        Screen.HISTORY -> ImageGridScreen(vm, favorites = false, onBack = { screen = Screen.HOME }, onOpenCrop = {
                                            cropFrom = Screen.HISTORY
                                            screen = Screen.CROP
                                        })
                                        Screen.FAVORITES -> ImageGridScreen(vm, favorites = true, onBack = { screen = Screen.HOME }, onOpenCrop = {
                                            cropFrom = Screen.FAVORITES
                                            screen = Screen.CROP
                                        })
                                        Screen.SETTINGS -> SettingsScreen(vm, onBack = { screen = Screen.HOME }, onOpenMyPhotos = { screen = Screen.MY_PHOTOS })
                                        Screen.CROP -> CropScreen(vm, onClose = { screen = cropFrom })
                                        Screen.ARCHIVE -> ArchiveScreen(vm, onBack = { screen = Screen.HOME })
                                        Screen.WORK -> WorkScreen(vm, onBack = { screen = Screen.HOME })
                                    }
                                }
                            }
                        }
                    }
                    // Short messages, over whichever screen is open: on the main screen at the top (its
                    // buttons are at the bottom), on the others at the bottom (above "Добави снимки").
                    Box(Modifier.fillMaxSize()) {
                        if (screen == Screen.HOME) {
                            val s by vm.settings.collectAsStateWithLifecycle()
                            val switchShown = s.onboarded && s.photoMode == bg.dnevnitapet.model.PhotoMode.MINE
                            MessageHost(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = if (switchShown) 104.dp else 56.dp))
                        } else {
                            MessageHost(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = if (screen == Screen.MY_PHOTOS) 84.dp else 8.dp))
                        }
                    }
                }
                // The app starts: the logo animation (about 2 s); the greeting follows it.
                val splashPhase by vm.splash.collectAsStateWithLifecycle()
                val splash = splashPhase != MainViewModel.SplashPhase.DONE
                var splashShown by remember { mutableStateOf(vm.splash.value != MainViewModel.SplashPhase.DONE) }
                if (splashShown) {
                    SplashLogo(
                        sunset = vm.splashSunset,
                        anchor = { vm.logoAnchor.value },
                        ready = vm::awaitFirstPicture,
                        onPhase = vm::splashPhase,
                        onFinished = { splashShown = false },
                    )
                }
                // A newer version on GitHub: asked at every start until it is installed.
                val release by vm.updateAvailable.collectAsStateWithLifecycle()
                val dismissed by vm.updatePromptDismissed.collectAsStateWithLifecycle()
                val updateState by vm.updateState.collectAsStateWithLifecycle()
                val now by vm.settings.collectAsStateWithLifecycle()
                release?.let { r ->
                    // (Not over "Как се казваш?": one question at a time.)
                    if (!dismissed && screen != Screen.CROP && !splash && now.nameAsked) {
                        UpdateDialog(
                            r,
                            downloading = updateState == MainViewModel.UpdateState.Downloading,
                            onUpdate = vm::installUpdate,
                            onLater = vm::dismissUpdatePrompt,
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        openFrom(intent)
    }

    private fun openFrom(intent: android.content.Intent?) {
        if (intent?.action == ACTION_OPEN_WORK) vm.requestOpen(Screen.WORK)
    }

    override fun onResume() {
        super.onResume()
        vm.onResume()
    }

    override fun onPause() {
        vm.onPause()
        super.onPause()
    }
}
