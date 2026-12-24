package bg.dnevnitapet.ui

import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.animateColorAsState
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import bg.dnevnitapet.R
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bg.dnevnitapet.model.PhotoMode
import bg.dnevnitapet.model.StoredImage
import bg.dnevnitapet.sources.SourceRegistry
import bg.dnevnitapet.story.StoryText
import bg.dnevnitapet.util.Power
import bg.dnevnitapet.wallpaper.MyPhotos
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import bg.dnevnitapet.i18n.tr

/**
 * Main screen: the pictures as a swipeable gallery (history ← current wallpaper → upcoming),
 * with the controls on top. Swiping only previews; "Избери" sets the picture as wallpaper.
 * A tap on the picture hides everything (full screen); another tap brings it all back.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(vm: MainViewModel, onNavigate: (Screen) -> Unit) {
    val st by vm.library.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val pickPhotos = rememberPhotoPicker(vm)
    val loadingMore by vm.loadingMore.collectAsStateWithLifecycle()
    val previewKey by vm.previewKey.collectAsStateWithLifecycle()
    val browseOnline by vm.browseOnline.collectAsStateWithLifecycle()
    val entrance by vm.entrance.collectAsStateWithLifecycle()
    val translations by vm.translations.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showInfo by remember { mutableStateOf(false) }
    // The logo's card ("Днес" / "Моят дневник") and the story it can open.
    var showToday by rememberSaveable { mutableStateOf(false) }
    var storyOf by remember { mutableStateOf<StoredImage?>(null) }
    val archiveState by vm.archive.collectAsStateWithLifecycle()
    var immersive by rememberSaveable { mutableStateOf(false) }
    var resumeTick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumeTick++
        onPauseOrDispose { }
    }
    val unrestricted = remember(resumeTick) { Power.isUnrestricted(context) }
    val saveToGallery = rememberGallerySave(vm)

    // Every opening: the picture settles in (zooms out a little), the controls rise from below and
    // a short phrase shows for a moment. Starts in the "before" state so nothing flashes first.
    val entering = vm.entrance.value != null
    val pictureScale = remember { Animatable(if (entering) ENTRANCE_ZOOM else 1f) }
    val controlsIn = remember { Animatable(if (entering) 0f else 1f) }
    // A cold start: the logo flies into the bar, so the bar must stand still (no rising) until it lands.
    var riseControls by remember { mutableStateOf(vm.splash.value == MainViewModel.SplashPhase.DONE) }
    val splashPhase by vm.splash.collectAsStateWithLifecycle()
    LaunchedEffect(splashPhase) { if (splashPhase == MainViewModel.SplashPhase.DONE) riseControls = true }
    val phraseAlpha = remember { Animatable(0f) }
    var phrase by remember { mutableStateOf("") }
    LaunchedEffect(entrance?.id) {
        val e = entrance ?: return@LaunchedEffect
        phrase = e.phrase
        try {
            pictureScale.snapTo(ENTRANCE_ZOOM)
            controlsIn.snapTo(0f)
            phraseAlpha.snapTo(0f)
            val withPhrase = e.phrase.isNotEmpty()
            // A cold start: the logo animation leads in. The picture settles while the colour fades
            // into it, the phrase shows over it, and the buttons rise when the logo has landed.
            if (vm.splash.value != MainViewModel.SplashPhase.DONE) {
                vm.splash.first { it != MainViewModel.SplashPhase.LOGO }
                coroutineScope {
                    launch { pictureScale.animateTo(1f, tween(2400, easing = CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f))) }
                    launch {
                        vm.splash.first { it.ordinal >= MainViewModel.SplashPhase.LANDED.ordinal }
                        controlsIn.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
                    }
                    if (withPhrase) {
                        delay(450)
                        phraseAlpha.animateTo(1f, tween(500))
                        delay(2200)
                        phraseAlpha.animateTo(0f, tween(600))
                    }
                }
            } else {
                // With a phrase about 4 seconds in all (a tap ends it); after the morning greeting only the motion.
                coroutineScope {
                    launch {
                        pictureScale.animateTo(1f, tween(if (withPhrase) 3200 else 1400, easing = CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f)))
                    }
                    launch {
                        delay(if (withPhrase) 3300L else 150L)
                        controlsIn.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
                    }
                    if (withPhrase) {
                        phraseAlpha.animateTo(1f, tween(450))
                        delay(2850)
                        phraseAlpha.animateTo(0f, tween(600))
                    }
                }
            }
        } finally {
            riseControls = true
            // Interrupted or done: everything in its normal place.
            withContext(NonCancellable) {
                pictureScale.snapTo(1f)
                controlsIn.snapTo(1f)
                phraseAlpha.snapTo(0f)
            }
        }
        vm.entranceDone()
    }

    val current = st.current
    // Only own photos in use: "Моите снимки" / "От интернет" switches what comes after the current one.
    val showSourceSwitch = settings.onboarded && settings.photoMode == PhotoMode.MINE
    val onlineView = showSourceSwitch && browseOnline
    val list = remember(st, settings.photoMode, onlineView) { vm.browseList(st, settings, onlineView) }
    val latestList by rememberUpdatedState(list)
    val onboarded by rememberUpdatedState(settings.onboarded)
    val desiredKey = previewKey ?: current?.key
    // One extra page after the last picture: reaching it downloads more.
    val pagerState = rememberPagerState(
        initialPage = list.indexOfFirst { it.key == desiredKey }.coerceAtLeast(0),
        pageCount = { latestList.size + 1 },
    )

    // The gallery decides what is on screen. The app only moves it on explicit requests
    // ("към сегашния", after "Избери", after setup, back after a while) – never in reaction to the
    // gallery's own movement, which would make the two fight each other.
    suspend fun scrollToKey(key: String) {
        val target = withTimeoutOrNull(3_000) {
            snapshotFlow { latestList.indexOfFirst { it.key == key } }.first { it >= 0 }
        } ?: return
        bg.dnevnitapet.util.Diag.i("scroll to $key: page ${pagerState.currentPage} -> $target")
        if (target == pagerState.currentPage) return
        if (abs(target - pagerState.currentPage) <= 3) pagerState.animateScrollToPage(target) else pagerState.scrollToPage(target)
    }
    LaunchedEffect(Unit) {
        vm.scrollRequests.collect { key -> scrollToKey(key) }
    }
    // The wallpaper changed (widget, tile, automatic change) while nothing is being browsed.
    LaunchedEffect(current?.key) {
        val key = current?.key ?: return@LaunchedEffect
        if (vm.previewKey.value == null) scrollToKey(key)
    }
    // Pager → ViewModel: the picture the user swiped to.
    LaunchedEffect(pagerState) {
        // A start begins with the picture chosen for it, whatever page Android remembers from before.
        vm.takeStartKey()?.let { key ->
            val start = latestList.indexOfFirst { it.key == key }
            if (start >= 0 && start != pagerState.currentPage) pagerState.scrollToPage(start)
        }
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val item = latestList.getOrNull(page)
            if (item != null) vm.setPreview(item.key) else if (onboarded) vm.loadMore()
        }
    }

    // Back after a while: another picture comes up softly over the one left on the screen; when it
    // is all there, the gallery moves to it underneath.
    val arriving by vm.arriving.collectAsStateWithLifecycle()
    val arriveAlpha = remember { Animatable(0f) }
    var arrivingLoaded by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(arriving?.key) {
        val key = arriving?.key ?: return@LaunchedEffect
        try {
            withTimeoutOrNull(2_000) { snapshotFlow { arrivingLoaded }.first { it == key } }
            arriveAlpha.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
            val target = latestList.indexOfFirst { it.key == key }
            if (target >= 0) pagerState.scrollToPage(target)
            // The gallery draws it from the memory in the meantime.
            delay(250)
        } finally {
            withContext(NonCancellable) { arriveAlpha.snapTo(0f) }
            arrivingLoaded = null
            vm.arrived()
        }
    }

    // Full screen also hides the status and navigation bars.
    val view = LocalView.current
    DisposableEffect(immersive) {
        val window = view.context.findActivity()?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (immersive) controller.hide(WindowInsetsCompat.Type.systemBars()) else controller.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            window?.let { WindowCompat.getInsetsController(it, view).show(WindowInsetsCompat.Type.systemBars()) }
        }
    }
    BackHandler(enabled = immersive) { immersive = false }

    val page = pagerState.currentPage
    val shown: StoredImage? = list.getOrNull(page)
    val isCurrent = shown != null && shown.key == current?.key
    val shownIsMine = MyPhotos.isMine(shown?.key)
    // Pages after the current wallpaper are the upcoming ones; before it, the history.
    val currentIndex = list.indexOfFirst { it.key == current?.key }
    val historyCount = st.history.size
    val openingPicture by vm.openingPicture.collectAsStateWithLifecycle()
    val upcomingNumber = page - (if (currentIndex >= 0) currentIndex else historyCount - 1)
    val position = when {
        shown == null -> ""
        isCurrent -> if (shownIsMine) tr("Сегашният ти тапет · моя снимка") else tr("Сегашният ти тапет")
        // The picture this opening began with.
        shown.key == openingPicture?.key -> tr("За теб")
        page < historyCount -> tr("От историята · ") + Format.moment(shown.shownAt)
        onlineView -> tr("От интернет · {0}", upcomingNumber)
        else -> tr("Предстояща {0}", upcomingNumber) + if (shownIsMine) tr(" · моя снимка") else ""
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF101418))) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = pictureScale.value
                scaleY = pictureScale.value
            },
            beyondViewportPageCount = 1,
            key = { p -> latestList.getOrNull(p)?.key ?: "loading-${latestList.size}" },
        ) { p ->
            val item = latestList.getOrNull(p)
            if (item != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(File(item.file)).build(),
                    contentDescription = item.candidate.title,
                    contentScale = ContentScale.Crop,
                    onSuccess = { if (p == pagerState.currentPage) vm.firstPictureShown() },
                    onError = { if (p == pagerState.currentPage) vm.firstPictureShown() },
                    modifier = Modifier.fillMaxSize().pointerInput(Unit) {
                        detectTapGestures(onTap = { immersive = !immersive })
                    },
                )
            } else {
                LaunchedEffect(Unit) { vm.firstPictureShown() }
                EndPage(
                    loading = loadingMore || busy,
                    onboarded = settings.onboarded,
                    empty = latestList.isEmpty(),
                    onlyMine = settings.photoMode == PhotoMode.MINE && !onlineView,
                    onRetry = vm::loadMore,
                    onAddPhotos = pickPhotos,
                )
            }
        }
        arriving?.let { a ->
            AsyncImage(
                model = remember(a.key) { ImageRequest.Builder(context).data(File(a.file)).crossfade(false).build() },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = { arrivingLoaded = a.key },
                onError = { arrivingLoaded = a.key },
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    alpha = arriveAlpha.value
                    scaleX = pictureScale.value
                    scaleY = pictureScale.value
                },
            )
        }

        AnimatedVisibility(visible = !immersive, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    alpha = controlsIn.value
                    translationY = if (riseControls) (1f - controlsIn.value) * 28.dp.toPx() else 0f
                },
            ) {
                // Light scrims only behind the text: most of the picture stays clear (they do not block swipes or taps).
                Box(
                    Modifier.fillMaxWidth().height(110.dp)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.38f), Color.Transparent))),
                )
                Box(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(if (settings.onboarded) 300.dp else 480.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f)))),
                )

                // Glass capsules: the logo with the name, and each button in its own dark circle,
                // so everything reads on any picture without darkening the top of it.
                Row(
                    Modifier.statusBarsPadding().fillMaxWidth().padding(start = 10.dp, end = 8.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    // The logo: a tap opens "Днес" / "Моят дневник".
                    val logoPress = remember { MutableInteractionSource() }
                    Surface(
                        onClick = { showToday = !showToday },
                        shape = RoundedCornerShape(50),
                        color = GlassColor,
                        border = if (showToday) BorderStroke(2.dp, SelectedOrange) else null,
                        interactionSource = logoPress,
                        modifier = Modifier.weight(1f, fill = false).pressScale(logoPress, 0.94f).semantics { contentDescription = tr("Днес") },
                    ) {
                        Row(Modifier.padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painterResource(R.mipmap.ic_launcher_background),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(32.dp)
                                    // Where the start-up logo lands: its exact place and size on the screen.
                                    .onGloballyPositioned { if (settings.nameAsked) vm.setLogoAnchor(it.boundsInRoot()) }
                                    // Hidden while the flying logo is on its way; it shows in the same frame it lands.
                                    .graphicsLayer { alpha = if (splashPhase == MainViewModel.SplashPhase.DONE) 1f else 0f }
                                    .clip(CircleShape),
                            )
                            Spacer(Modifier.width(7.dp))
                            // The name on two lines, the second centred under the first.
                            val scale = LocalDensity.current.fontScale
                            val name = AppName.copy(fontSize = (13f / scale).sp, lineHeight = (14f / scale).sp)
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(tr("Дневен"), color = Color.White, style = name, maxLines = 1, softWrap = false)
                                Text(tr("Тапет"), color = Color.White, style = name, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    Row(Modifier.padding(start = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GlassButton(Icons.Filled.Search, tr("Архив")) { onNavigate(Screen.ARCHIVE) }
                        GlassButton(Icons.Filled.History, tr("История")) { onNavigate(Screen.HISTORY) }
                        GlassButton(Icons.Outlined.AddPhotoAlternate, tr("Моите снимки")) { onNavigate(Screen.MY_PHOTOS) }
                        GlassButton(Icons.Outlined.PhotoLibrary, tr("Любими")) { onNavigate(Screen.FAVORITES) }
                        GlassButton(Icons.Filled.Settings, tr("Настройки")) { onNavigate(Screen.SETTINGS) }
                    }
                }
                if (showSourceSwitch) {
                    SourceSwitch(
                        online = onlineView,
                        onSelect = vm::setBrowseOnline,
                        modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 60.dp),
                    )
                }

                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                ) {
                    if (!settings.onboarded) return@Column
                    if (!unrestricted && settings.autoChange) {
                        Surface(
                            onClick = { onNavigate(Screen.SETTINGS) },
                            shape = RoundedCornerShape(50),
                            color = Color(0xCC5A3B00),
                            modifier = Modifier.padding(bottom = 10.dp),
                        ) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Warning, null, tint = Color(0xFFFFD58A), modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(tr("Телефонът може да спира смяната – настрой"), color = Color.White, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    // Line 1: which picture this is, and "Задръж" / "Пусни".
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f).padding(end = 8.dp)) {
                            if (shown != null && !isCurrent) {
                                Surface(
                                    onClick = vm::showCurrent,
                                    shape = RoundedCornerShape(50),
                                    color = GlassColor,
                                    border = BorderStroke(1.dp, SelectedOrange.copy(alpha = 0.85f)),
                                ) {
                                    Text(
                                        tr("{0}  ·  към сегашния", position),
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    )
                                }
                            } else if (shown != null) {
                                Text(
                                    position,
                                    color = Color.White.copy(alpha = 0.88f),
                                    style = MaterialTheme.typography.labelLarge.copy(shadow = TextShadow),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        HoldChip(held = !settings.autoChange, onClick = vm::toggleHold)
                    }

                    if (shown != null) {
                        // Line 2: the title, "любима" and everything else behind "⋯".
                        var menuOpen by remember { mutableStateOf(false) }
                        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                StoryText.title(shown.candidate, translations.entries),
                                color = Color.White,
                                style = MaterialTheme.typography.titleLarge.copy(shadow = TextShadow),
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            val isFavorite = st.isFavorite(shown.key)
                            // Liking a picture: the heart pops up and settles with a little bounce.
                            val heart = remember(shown.key) { Animatable(1f) }
                            var wasFavorite by remember(shown.key) { mutableStateOf(isFavorite) }
                            LaunchedEffect(shown.key, isFavorite) {
                                if (isFavorite && !wasFavorite) {
                                    heart.snapTo(0.55f)
                                    heart.animateTo(1f, spring(dampingRatio = 0.32f, stiffness = 420f))
                                }
                                wasFavorite = isFavorite
                            }
                            val heartTint by animateColorAsState(if (isFavorite) Color(0xFFFF8A95) else Color.White, tween(250), label = "heart")
                            IconButton(onClick = { vm.toggleFavorite(shown.key) }) {
                                Icon(
                                    if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = if (isFavorite) tr("Махни от любими") else tr("Добави в любими"),
                                    tint = heartTint,
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = heart.value
                                        scaleY = heart.value
                                    },
                                )
                            }
                            Box {
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(Icons.Filled.MoreVert, contentDescription = tr("Още"), tint = Color.White)
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text(tr("Информация за снимката")) },
                                        leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            showInfo = true
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(tr("Нагласи изрязването")) },
                                        leadingIcon = { Icon(Icons.Filled.Crop, contentDescription = null) },
                                        enabled = !busy,
                                        onClick = {
                                            menuOpen = false
                                            vm.openCrop(shown)
                                            onNavigate(Screen.CROP)
                                        },
                                    )
                                    if (!shownIsMine) {
                                        DropdownMenuItem(
                                            text = { Text(tr("Запази в галерията")) },
                                            leadingIcon = { Icon(Icons.Filled.Download, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                saveToGallery(shown)
                                            },
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(tr("Сподели")) },
                                        leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            if (!Share.share(context, shown)) vm.hint(tr("Няма приложение, с което да се сподели"))
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(tr("Не показвай повече")) },
                                        leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null) },
                                        enabled = !busy,
                                        onClick = {
                                            menuOpen = false
                                            vm.block(shown.key)
                                        },
                                    )
                                    HorizontalDivider()
                                    val next = remember(st.lastChangeAt, settings, resumeTick) { vm.nextPlanned() }
                                    Text(
                                        when {
                                            !settings.autoChange -> tr("Тапетът е задържан – не се сменя сам")
                                            next != null -> tr("Следваща смяна: ") + Format.moment(next)
                                            else -> tr("Готови снимки: {0}", st.queue.size)
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    )
                                }
                            }
                        }
                        // Line 3: where it comes from.
                        Text(
                            listOf(SourceRegistry.name(shown.candidate.sourceId), shown.candidate.author)
                                .filter { it.isNotBlank() }.joinToString(" · "),
                            color = Color.White.copy(alpha = 0.75f),
                            style = MaterialTheme.typography.labelMedium.copy(shadow = TextShadow),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Text(
                            if (loadingMore || busy) tr("Изтеглям снимки…") else tr("Няма повече готови снимки"),
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium.copy(shadow = TextShadow),
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }

                    // Line 4: ‹  Избери / Това е тапетът ти  ›
                    Row(
                        Modifier.padding(top = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        RoundNav(Icons.AutoMirrored.Filled.ArrowBack, tr("Предишна"), loading = false) {
                            bg.dnevnitapet.util.Diag.i(tr("tap Предишна page={0} size={1}", pagerState.currentPage, list.size))
                            if (pagerState.currentPage > 0) {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                            } else {
                                vm.hint(tr("Това е най-старата снимка в историята"))
                            }
                        }
                        Button(
                            onClick = {
                                bg.dnevnitapet.util.Diag.i(tr("tap Избери page={0} shown={1}", pagerState.currentPage, shown?.key))
                                shown?.let { vm.choose(it.key) }
                            },
                            enabled = shown != null && !isCurrent && !busy,
                            modifier = Modifier.weight(1f).height(52.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color.Black,
                                disabledContainerColor = Color.White.copy(alpha = 0.18f),
                                disabledContentColor = Color.White.copy(alpha = 0.9f),
                            ),
                        ) {
                            when {
                                busy -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = if (isCurrent) Color.White else Color.Black)
                                isCurrent -> {
                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(tr("Това е тапетът ти"), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                                }
                                else -> Text(tr("Избери"), maxLines = 1, softWrap = false, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                        RoundNav(Icons.AutoMirrored.Filled.ArrowForward, tr("Следваща"), loading = loadingMore) {
                            bg.dnevnitapet.util.Diag.i(tr("tap Следваща page={0} size={1} scrolling={2}", pagerState.currentPage, list.size, pagerState.isScrollInProgress))
                            if (pagerState.currentPage < list.size) {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                            } else {
                                vm.loadMore()
                            }
                        }
                    }
                }
            }
        }

        // While the opening greeting plays, a tap anywhere ends it at once.
        if (entrance != null) {
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    detectTapGestures(onTap = { vm.entranceDone() })
                },
            )
        }
        if (phraseAlpha.value > 0f && phrase.isNotEmpty()) {
            GreetingText(
                phrase, settings.userName, TextAlign.Center,
                Modifier.align(Alignment.Center).padding(horizontal = 24.dp).padding(bottom = 80.dp)
                    .graphicsLayer { alpha = phraseAlpha.value },
            )
        }

        // The logo's card: a tap outside or "back" closes it.
        if (showToday && !immersive) {
            BackHandler { showToday = false }
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { showToday = false } },
            )
        }
        AnimatedVisibility(
            visible = showToday && !immersive,
            // The card grows out of the logo (top left) and folds back into it.
            enter = fadeIn(tween(220, easing = EmphasizedDecelerate)) +
                androidx.compose.animation.scaleIn(
                    tween(380, easing = EmphasizedDecelerate),
                    initialScale = 0.85f,
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.08f, 0f),
                ),
            exit = fadeOut(tween(160, easing = EmphasizedAccelerate)) +
                androidx.compose.animation.scaleOut(
                    tween(200, easing = EmphasizedAccelerate),
                    targetScale = 0.9f,
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.08f, 0f),
                ),
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(start = 10.dp, end = 10.dp, top = 60.dp),
        ) {
            val dayFact by vm.dayFact.collectAsStateWithLifecycle()
            val workPlan by vm.workPlan.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.loadDayFact() }
            val today = remember(st, settings, archiveState, translations, resumeTick, dayFact, workPlan) {
                val cur = st.current
                val next = vm.nextPlanned()
                TodayInfo(
                    name = settings.userName,
                    currentTitle = cur?.let { StoryText.title(it.candidate, translations.entries) },
                    currentSource = cur?.let { SourceRegistry.name(it.candidate.sourceId) }.orEmpty(),
                    currentFile = cur?.file?.takeIf { java.io.File(it).exists() },
                    changedAt = cur?.shownAt ?: 0,
                    autoChange = settings.autoChange,
                    nextAt = next ?: 0L,
                    ready = st.queue.size,
                    shownCount = maxOf(st.shownCount, archiveState.entries.count { it.shownAt > 0 }),
                    favorites = st.favorites.size,
                    streak = Diary.streak(st.openedDays, java.time.LocalDate.now()),
                    topCategories = categoryNames(Diary.topCategories(st.favorites.map { it.candidate }, bg.dnevnitapet.sources.CategoryClassifier::classify)),
                    topSource = Diary.topSource(st.favorites.map { it.candidate }, archiveState.entries.filter { it.shownAt > 0 }.map { it.candidate }),
                    firstDay = st.firstDay,
                    fact = dayFact,
                    work = workCardLines(workPlan),
                )
            }
            TodayPanel(
                today,
                onStory = {
                    storyOf = st.current
                },
                onFavorites = {
                    showToday = false
                    onNavigate(Screen.FAVORITES)
                },
                onHistory = {
                    showToday = false
                    onNavigate(Screen.HISTORY)
                },
                onWork = {
                    showToday = false
                    onNavigate(Screen.WORK)
                },
            )
        }

        // "Пауза за изкуство" after every 30 pictures browsed.
        val artShow by vm.art.collectAsStateWithLifecycle()
        AnimatedVisibility(visible = artShow != null, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
            artShow?.let { a -> ArtBreak(a, settings.userName, busy, onApply = { vm.applyArt(a) }, onClose = vm::closeArt, onAnswer = vm::answerArt) }
        }

        // First start: four short pages about the app.
        if (!settings.onboarded) {
            if (settings.language.isBlank()) {
                // First start: the language first.
                LanguagePicker(suggested = bg.dnevnitapet.i18n.I18n.language) { lang ->
                    context.findActivity()?.let { vm.setLanguage(lang, it) }
                }
            } else if (settings.nameAsked) {
                WelcomeScreen(settings.userName, unrestricted, busy, onAllow = { Power.requestUnrestricted(context) }, onStart = vm::startOnboarding)
            }
        }
        // "Как се казваш?": once, after the language or – for those who already use the app – at a start.
        val askName = !settings.nameAsked && (settings.onboarded || settings.language.isNotBlank())
        AnimatedVisibility(visible = askName, enter = EnterTransition.None, exit = fadeOut(tween(450)), modifier = Modifier.fillMaxSize()) {
            NameScreen(
                logoVisible = splashPhase == MainViewModel.SplashPhase.DONE,
                onLogoPlaced = { if (askName) vm.setLogoAnchor(it) },
                onDone = vm::answerName,
            )
        }
        // First opening of the day: "Добро утро" and today's picture.
        val greeting by vm.greeting.collectAsStateWithLifecycle()
        AnimatedVisibility(visible = greeting != null, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
            val g = greeting
            if (g != null) DailyGreeting(g.greeting, settings.userName, g.date, g.line, onDone = vm::closeGreeting)
        }
    }

    // Once after an update: "Какво ново".
    val whatsNew by vm.whatsNew.collectAsStateWithLifecycle()
    if (whatsNew.isNotEmpty() && settings.onboarded) {
        WhatsNewSheet(
            bg.dnevnitapet.BuildConfig.VERSION_NAME,
            settings.userName,
            whatsNew,
            onOpenSettings = {
                vm.closeWhatsNew()
                onNavigate(Screen.SETTINGS)
            },
            onDone = vm::closeWhatsNew,
        )
    }

    storyOf?.let { InfoSheet(it, onDismiss = { storyOf = null }, onSave = { saveToGallery(it) }) }
    if (showInfo && shown != null) {
        InfoSheet(shown, onDismiss = { showInfo = false }, onSave = { saveToGallery(shown) })
    }
}

/** The page after the last prepared picture: shows the download progress or "no more". */
@Composable
private fun EndPage(
    loading: Boolean,
    onboarded: Boolean,
    empty: Boolean,
    onlyMine: Boolean,
    onRetry: () -> Unit,
    onAddPhotos: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF1B2A41), Color(0xFF324A5F), Color(0xFF0C1821))),
        ),
        contentAlignment = Alignment.Center,
    ) {
        if (!onboarded && empty) return@Box
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp).padding(bottom = 200.dp)) {
            if (loading) {
                CircularProgressIndicator(color = Color.White)
                Spacer(Modifier.height(16.dp))
                Text(tr("Изтеглям още снимки…"), color = Color.White, style = MaterialTheme.typography.titleMedium)
            } else if (onboarded && onlyMine) {
                Text(
                    if (empty) tr("Още нямаш добавени снимки.") else tr("Това са всичките ти снимки.\nПлъзни назад или добави още."),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onAddPhotos,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                ) { Text(tr("Добави снимки")) }
            } else if (onboarded) {
                Text(
                    tr("Няма повече готови снимки.\nПлъзни назад или опитай пак."),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onRetry,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                ) { Text(tr("Опитай пак")) }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Soft shadow under white text, so it stays readable on light pictures without a dark band. */
private val TextShadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 1.5f), 6f)

/** "Предишна" / "Следваща": round arrow buttons beside the main button. */
@Composable
private fun RoundNav(icon: ImageVector, description: String, loading: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.42f),
        modifier = Modifier.size(52.dp).semantics { contentDescription = description },
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
            } else {
                Icon(icon, contentDescription = null, tint = Color.White)
            }
        }
    }
}

/** "Задръж": keep the wallpaper you like (the automatic change pauses); "Пусни" resumes it. */
@Composable
private fun HoldChip(held: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        // On hold = switched on, so orange like everything chosen in the app (the colour glides).
        color = animateColorAsState(if (held) SelectedOrange else GlassColor, tween(280, easing = Emphasized), label = "hold").value,
        contentColor = animateColorAsState(if (held) OnSelectedOrange else Color.White, tween(280, easing = Emphasized), label = "holdText").value,
        border = if (held) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (held) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                if (held) tr("Пусни") else tr("Задръж"),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * "Моите снимки" / "От интернет": with only own photos in use, the internet pictures can still be
 * browsed and chosen on the main screen (the automatic change keeps using the own photos).
 */
@Composable
private fun SourceSwitch(online: Boolean, onSelect: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(50), color = GlassColor, modifier = modifier) {
        Row(Modifier.padding(3.dp)) {
            SwitchPart(tr("Моите снимки"), selected = !online) { onSelect(false) }
            SwitchPart(tr("От интернет"), selected = online) { onSelect(true) }
        }
    }
}

@Composable
private fun SwitchPart(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = animateColorAsState(if (selected) SelectedOrange else Color.Transparent, tween(260, easing = Emphasized), label = "part").value,
        contentColor = animateColorAsState(if (selected) OnSelectedOrange else Color.White, tween(260, easing = Emphasized), label = "partText").value,
        modifier = Modifier.semantics { this.selected = selected },
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

/** How much bigger the picture starts when the app opens (it settles to normal size). */
private const val ENTRANCE_ZOOM = 1.12f

/** The app's name in the logo capsule (two short lines). */
private val AppName = androidx.compose.ui.text.TextStyle(fontFamily = Manrope, fontSize = 13.sp, lineHeight = 14.sp, fontWeight = FontWeight.ExtraBold)

/** The dark see-through colour of the glass capsules at the top. */
private val GlassColor = Color(0xFF16110D).copy(alpha = 0.45f)

/** A button of the top bar: its icon in a dark see-through circle. */
@Composable
private fun GlassButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = GlassColor,
        interactionSource = press,
        modifier = Modifier.size(40.dp).pressScale(press, 0.88f).semantics { contentDescription = description },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}
