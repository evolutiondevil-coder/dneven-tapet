package bg.dnevnitapet.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.ExperimentalTransitionApi
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.scaleOut
import androidx.compose.animation.AnimatedContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

enum class Screen { HOME, HISTORY, FAVORITES, SETTINGS, CROP, MY_PHOTOS, ARCHIVE }

/** How long moving between screens takes. */
private const val NAV_MS = 420

@OptIn(ExperimentalAnimationApi::class, ExperimentalTransitionApi::class)
class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Screen checks of test builds open the painting screen directly.
        if (bg.dnevnitapet.BuildConfig.DEBUG && intent?.getBooleanExtra("debugArt", false) == true) vm.debugShowArt()
        setContent {
            AppTheme {
                var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
                // The crop editor returns to the screen it was opened from.
                var cropFrom by rememberSaveable { mutableStateOf(Screen.HOME) }
                // The screens as one transition that can also follow a finger: Android's
                // "predictive back" shows the screen you go back to underneath while you swipe.
                val nav = remember { SeekableTransitionState(screen) }
                val navScope = rememberCoroutineScope()
                LaunchedEffect(screen) { if (nav.currentState != screen || nav.targetState != screen) nav.animateTo(screen) }
                PredictiveBackHandler(enabled = screen != Screen.HOME) { events ->
                    val from = screen
                    val to = if (from == Screen.CROP) cropFrom else Screen.HOME
                    try {
                        events.collect { e -> nav.seekTo(e.progress.coerceIn(0f, 1f), targetState = to) }
                        // Let go: finish the way back from where the finger left it.
                        screen = to
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        // Changed one's mind: the screen glides back into place.
                        navScope.launch { nav.animateTo(from) }
                        throw e
                    }
                }
                val transition = rememberTransition(nav, label = "screens")
                transition.AnimatedContent(
                    transitionSpec = {
                        val back = targetState == Screen.HOME || initialState == Screen.CROP
                        (if (back) {
                            // Going back: the screen shrinks and slides towards the edge, the one
                            // behind it comes forward from a little further back.
                            (
                                slideInHorizontally(tween(NAV_MS, easing = Emphasized)) { w -> -w / 10 } +
                                    fadeIn(tween(NAV_MS / 2, easing = EmphasizedDecelerate))
                                ) togetherWith (
                                scaleOut(tween(NAV_MS, easing = Emphasized), targetScale = 0.9f) +
                                    slideOutHorizontally(tween(NAV_MS, easing = Emphasized)) { w -> w / 6 } +
                                    fadeOut(tween(NAV_MS / 2, delayMillis = NAV_MS / 2, easing = EmphasizedAccelerate))
                                ) using SizeTransform(clip = false)
                        } else {
                            // Going deeper: the new screen glides in from the right as the old one
                            // steps aside (Material's shared axis).
                            (
                                slideInHorizontally(tween(NAV_MS, easing = EmphasizedDecelerate)) { w -> w / 8 } +
                                    fadeIn(tween(NAV_MS * 2 / 3, delayMillis = 40, easing = EmphasizedDecelerate))
                                ) togetherWith (
                                slideOutHorizontally(tween(NAV_MS, easing = EmphasizedDecelerate)) { w -> -w / 14 } +
                                    fadeOut(tween(NAV_MS / 3, easing = EmphasizedAccelerate))
                                ) using SizeTransform(clip = false)
                        }).apply { targetContentZIndex = if (back) -1f else 1f }
                    },
                    contentKey = { it },
                ) { shown ->
                    // A screen on its way out gets round corners, like a card being put away.
                    val corner by this.transition.animateDp(label = "corner") { state ->
                        if (state == androidx.compose.animation.EnterExitState.PostExit) 32.dp else 0.dp
                    }
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            if (corner > 0.dp) {
                                shape = RoundedCornerShape(corner)
                                clip = true
                            }
                        },
                    ) {
                        when (shown) {
                            Screen.HOME -> HomeScreen(vm, onNavigate = {
                                if (it == Screen.CROP) cropFrom = Screen.HOME
                                screen = it
                            })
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
                        onPhase = vm::splashPhase,
                        onFinished = { splashShown = false },
                    )
                }
                // A newer version on GitHub: asked at every start until it is installed.
                val release by vm.updateAvailable.collectAsStateWithLifecycle()
                val dismissed by vm.updatePromptDismissed.collectAsStateWithLifecycle()
                val updateState by vm.updateState.collectAsStateWithLifecycle()
                release?.let { r ->
                    if (!dismissed && screen != Screen.CROP && !splash) {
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

    override fun onResume() {
        super.onResume()
        vm.onResume()
    }

    override fun onPause() {
        vm.onPause()
        super.onPause()
    }
}
