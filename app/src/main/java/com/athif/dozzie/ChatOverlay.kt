package com.athif.dozzie

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.athif.dozzie.ui.theme.Fredoka
import com.athif.dozzie.ui.theme.KoalaCream
import com.athif.dozzie.ui.theme.KoalaDark
import com.athif.dozzie.ui.theme.KoalaPeach
import com.athif.dozzie.ui.theme.KoalaGrey
import com.athif.dozzie.ui.theme.SoftGrey
import com.athif.dozzie.ui.theme.MutedText
import com.athif.dozzie.ui.theme.Nunito
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

// ─────────────────────────────────────────────────────────────────────────────
// Dozzie chat overlay — hosted by FloatingKoalaService in its own window.
//
// Layer stack, all living directly on the glass (no box):
//   1. ChatBackdrop — the frosted veil (swappable: "fake frost" scrim today;
//      a MediaProjection-blurred capture can crossfade in later).
//   2. Greeting layer — the pet's head + the "<pet name> can …" typewriter line.
//      The conversation surface itself arrives in a later step.

/** Which backdrop the chat is currently showing. More modes can join later. */
internal enum class ChatBackdropMode { FakeFrost /*, RealCapture — future */ }

/**
 * The frosted veil. "Fake frost" = cool, near-opaque glass wash: a bright
 * sheen at the top where light catches the pane, cooling into translucent
 * blue-grey — the underlying app survives only as a faint shadow.
 */
@Composable
internal fun ChatBackdrop(mode: ChatBackdropMode) {
    when (mode) {
        ChatBackdropMode.FakeFrost -> Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White),
        )
    }
}

/**
 * The overlay content. The service starts the window with `visible = false`
 * and flips it, so the veil visibly *forms*; on close the fades play before
 * the service tears the window down and re-inflates the bubble.
 */
@Composable
internal fun DozzieChatOverlay(
    petId: String,
    visible: Boolean,
    onClose: () -> Unit,
    onMicGranted: () -> Unit = {},
    onCircle: () -> Unit = {},
    circleState: CircleState = CircleState.Idle,
    onCircleDone: (PixelRect) -> Unit = {},
    onCircleRedraw: () -> Unit = {},
    onCircleClose: () -> Unit = {},
    onAskConfirm: () -> Unit = {},
    onAskCancel: () -> Unit = {},
    onMinimize: () -> Unit = {},
    onRetry: () -> Unit = {},
    captureNotice: String? = null,
    speaker: DozzieSpeaker? = null,
    onSendFollowUp:  (String) -> Unit = {},
    onRetryFollowUp: (String) -> Unit = {},
    onStopFollowUp:  () -> Unit = {},
    onRegenFollowUp: () -> Unit = {},
    onRateFollowUp:  (Int, Rating) -> Unit = { _, _ -> },
    onEditFollowUp:  (String) -> Unit = {},
    homeChatThread:  List<ChatItem> = emptyList(),
    homeChatChatId:  String? = null,
    homeChatInFlight: Boolean = false,
    homeChatCooldown: Boolean = false,
    onSendHomeChat:  (String) -> Unit = {},
    onRetryHomeChat: (String) -> Unit = {},
    onStopHomeChat:  () -> Unit = {},
    onRegenHomeChat: () -> Unit = {},
    onRateHomeChat:  (Int, Rating) -> Unit = { _, _ -> },
    onEditHomeChat:  (String) -> Unit = {},
    savedChats:       kotlinx.coroutines.flow.StateFlow<List<SavedChat>>? = null,
    onNewHomeChat:    () -> Unit = {},
    onLoadHomeChat:   (SavedChat) -> Unit = {},
    onDeleteHomeChat: (String) -> Unit = {},
    onRenameHomeChat: (String, String) -> Unit = { _, _ -> },
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Chats-drawer state
        var showHistory by remember { mutableStateOf(false) }

        // Home-chat speaker state (which bubble is reading aloud, and word highlight)
        var homeChatSpeakingTtsId by remember { mutableStateOf<Int?>(null) }
        var homeChatSpeakerHs     by remember { mutableStateOf<HighlightState?>(null) }
        // Stable callback so we can re-register it after ResultScreen disposes it
        val homeCallback = remember {
            object : DozzieSpeakerCallback {
                override fun onPreparing() {}
                override fun onStart() {}
                override fun onRange(si: Int, ws: Int, we: Int) {
                    if (homeChatSpeakingTtsId != null)
                        homeChatSpeakerHs = HighlightState(si, ws, we)
                }
                override fun onDone()  { homeChatSpeakingTtsId = null; homeChatSpeakerHs = null }
                override fun onError(msg: String) { homeChatSpeakingTtsId = null; homeChatSpeakerHs = null }
            }
        }
        DisposableEffect(speaker) {
            speaker?.callback = homeCallback
            onDispose { if (speaker?.callback === homeCallback) speaker?.callback = null }
        }
        var editingHomeChat by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(homeChatChatId) { editingHomeChat = null }
        var openCardIdx by remember { mutableStateOf<Int?>(null) }
        // Close tap-card whenever the chat context changes
        LaunchedEffect(homeChatChatId, homeChatInFlight) { openCardIdx = null }
        var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LaunchedEffect(Unit) { while (true) { delay(30_000L); nowMs = System.currentTimeMillis() } }
        val clipboard = LocalClipboardManager.current

        // Typewriter reveal: track which AssistantMsg ttsIds have finished revealing
        var revealFinishedIds by remember {
            mutableStateOf<Set<Int>>(
                homeChatThread.filterIsInstance<ChatItem.AssistantMsg>()
                    .map { it.ttsId }.toSet()
            )
        }
        // When a new request starts (send/stop/regen/edit), finish all current reveals
        LaunchedEffect(homeChatInFlight) {
            if (homeChatInFlight) {
                revealFinishedIds = revealFinishedIds +
                    homeChatThread.filterIsInstance<ChatItem.AssistantMsg>().map { it.ttsId }.toSet()
            }
        }
        // When a different chat is loaded, pre-mark all its messages as already revealed
        LaunchedEffect(homeChatChatId) {
            revealFinishedIds = revealFinishedIds +
                homeChatThread.filterIsInstance<ChatItem.AssistantMsg>().map { it.ttsId }.toSet()
        }

        // Plus-panel + attachments state
        val context            = LocalContext.current
        val keyboardController = LocalSoftwareKeyboardController.current
        var plusOpen           by remember { mutableStateOf(false) }
        var attachedImage      by remember { mutableStateOf<android.net.Uri?>(null) }
        // Invisible catcher: when the + panel is open, any tap outside it
        // (and outside the input bar) closes the panel — no visual change
        if (plusOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null,
                    ) { plusOpen = false },
            )
        }

        // When the drawer opens, finish all in-progress reveals so action rows become visible
        LaunchedEffect(showHistory) {
            if (showHistory) {
                revealFinishedIds = revealFinishedIds +
                    homeChatThread.filterIsInstance<ChatItem.AssistantMsg>().map { it.ttsId }.toSet()
            }
        }

        // The veil — a slightly long, eased fade so the frost reads as *settling*
        // over the screen, in step with the bubble shrinking away beside it.
        // (Deliberately NOT tappable — closing is the X button's job; an
        // accidental tap on the glass must never kill the chat.)
        AnimatedVisibility(
            visible = visible,
            enter   = fadeIn(tween(420, easing = FastOutSlowInEasing)),
            exit    = fadeOut(tween(240, easing = FastOutSlowInEasing)),
        ) {
            ChatBackdrop(ChatBackdropMode.FakeFrost)
        }

        // Greeting — fades in just after the frost lands; crossfades out when
        // the first message is sent (thread becomes non-empty)
        AnimatedVisibility(
            visible = visible && homeChatThread.isEmpty(),
            enter   = fadeIn(tween(450, delayMillis = 150, easing = FastOutSlowInEasing)),
            exit    = fadeOut(tween(180, easing = FastOutSlowInEasing)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    // The gap below the head shrinks (36 → 12), which would pull the
                    // head DOWN as the column re-centers — this offset pins the head
                    // exactly in place, so the text alone rises (a full 24 dp up).
                    modifier = Modifier.offset(y = (-12).dp),
                ) {
                    // The chosen pet's head — the real SVG-rig art, head only
                    Box(
                        modifier         = Modifier.size(200.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        PetHeaderHead(petId = petId)
                    }
                    Spacer(Modifier.height(12.dp))
                    TypewriterGreeting(petId = petId)
                }
            }
        }

        // Wordmark watermark — top center, fades in a beat after the greeting
        AnimatedVisibility(
            visible  = visible,
            enter    = fadeIn(tween(600, delayMillis = 2000, easing = FastOutSlowInEasing)),
            exit     = fadeOut(tween(160, easing = FastOutSlowInEasing)),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Image(
                painter            = painterResource(R.drawable.dozzie_wordmark),
                contentDescription = "Dozzie",
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(top = 36.dp)
                    .width(110.dp),
            )
        }

        // History button — dark circle with the list glyph, top-left
        AnimatedVisibility(
            visible  = visible,
            enter    = fadeIn(tween(400, delayMillis = 280, easing = FastOutSlowInEasing)),
            exit     = fadeOut(tween(160, easing = FastOutSlowInEasing)),
            modifier = Modifier.align(Alignment.TopStart),
        ) {
            Box(
                modifier = Modifier
                    .statusBarsPadding()
                    // 38dp top padding puts the button's center (22dp down) at
                    // 60dp from the status bar — exactly the wordmark's center
                    // (36dp top padding + half its 47.7dp height).
                    .padding(start = 16.dp, top = 38.dp)
                    .size(44.dp)
                    .shadow(8.dp, CircleShape, ambientColor = Color(0x26000000), spotColor = Color(0x33000000))
                    .clip(CircleShape)
                    .background(WordOrange)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null,
                    ) { openCardIdx = null; showHistory = true },
                contentAlignment = Alignment.Center,
            ) {
                // Show-sidebar icon — panel outline + divider + right chevron
                Canvas(modifier = Modifier.size(18.dp)) {
                    val sw     = 1.6.dp.toPx()
                    val radius = CornerRadius(2.dp.toPx())
                    val w = size.width; val h = size.height
                    // Panel outline
                    drawRoundRect(
                        color        = Color.White,
                        style        = androidx.compose.ui.graphics.drawscope.Stroke(sw),
                        cornerRadius = radius,
                    )
                    // Sidebar divider
                    val divX = w * 0.36f
                    drawLine(
                        color       = Color.White,
                        start       = Offset(divX, sw / 2f),
                        end         = Offset(divX, h - sw / 2f),
                        strokeWidth = sw,
                    )
                    // Right-pointing chevron in the right section
                    val cx   = divX + (w - divX) * 0.5f
                    val cy   = h * 0.5f
                    val arm  = 2.8.dp.toPx()
                    val path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(cx - arm * 0.5f, cy - arm)
                        lineTo(cx + arm * 0.5f, cy)
                        lineTo(cx - arm * 0.5f, cy + arm)
                    }
                    drawPath(
                        path  = path,
                        color = Color.White,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = sw,
                            cap   = androidx.compose.ui.graphics.StrokeCap.Round,
                            join  = androidx.compose.ui.graphics.StrokeJoin.Round,
                        ),
                    )
                }
            }
        }

        // Close button — dark circle with the X, top right, centre-aligned
        // with the wordmark (same 38dp offset as the history button on the left)
        AnimatedVisibility(
            visible  = visible,
            enter    = fadeIn(tween(400, delayMillis = 280, easing = FastOutSlowInEasing)),
            exit     = fadeOut(tween(160, easing = FastOutSlowInEasing)),
            modifier = Modifier.align(Alignment.TopEnd),
        ) {
            Box(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(end = 16.dp, top = 38.dp)
                    .size(44.dp)
                    .shadow(8.dp, CircleShape, ambientColor = Color(0x26000000), spotColor = Color(0x33000000))
                    .clip(CircleShape)
                    .background(KoalaDark)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null,
                    ) { onClose() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector        = Icons.Filled.Close,
                    contentDescription = "Close chat",
                    tint               = Color.White,
                    modifier           = Modifier.size(20.dp),
                )
            }
        }

        // Input bar — pinned above the nav bar, fades in last
        AnimatedVisibility(
            visible  = visible,
            enter    = fadeIn(tween(400, delayMillis = 280, easing = FastOutSlowInEasing)),
            exit     = fadeOut(tween(160, easing = FastOutSlowInEasing)),
            modifier = Modifier
                .fillMaxSize()
                // Top padding clears the wordmark (36dp top + ~48dp height) and history button
                .statusBarsPadding()
                .padding(top = 92.dp),
        ) {
            // The column fills the remaining space, pushing chips+bar to the bottom
            Column(
                modifier          = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                    .padding(bottom = 28.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Bottom,
            ) {
                // ── Home chat thread — appears above the input controls ────────
                val lazyState = androidx.compose.foundation.lazy.rememberLazyListState()
                // Scroll to newest when thread grows or a different chat is loaded
                LaunchedEffect(homeChatThread.size, homeChatChatId) {
                    if (homeChatThread.isNotEmpty()) lazyState.animateScrollToItem(0)
                }
                AnimatedVisibility(
                    visible = homeChatThread.isNotEmpty(),
                    enter   = fadeIn(tween(220)),
                    exit    = fadeOut(tween(180)),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth(),
                ) {
                    val animScale = remember {
                        android.provider.Settings.Global.getFloat(
                            context.contentResolver,
                            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
                        )
                    }
                    val lastAssistantIdx = homeChatThread.indexOfLast { it is ChatItem.AssistantMsg }
                    val lastUserIdx      = homeChatThread.indexOfLast { it is ChatItem.UserMsg }
                    // reverseLayout=true: index 0 = newest (bottom); canScrollForward = older msgs above
                    val topAlpha by animateFloatAsState(
                        targetValue   = if (lazyState.canScrollForward) 1f else 0f,
                        animationSpec = tween(150),
                        label         = "threadTopFade",
                    )
                    val botAlpha by animateFloatAsState(
                        targetValue   = if (lazyState.canScrollBackward) 1f else 0f,
                        animationSpec = tween(150),
                        label         = "threadBotFade",
                    )
                    androidx.compose.foundation.lazy.LazyColumn(
                        state          = lazyState,
                        reverseLayout  = true,
                        modifier       = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                val topPx = 24.dp.toPx()
                                val botPx = 12.dp.toPx()
                                val h     = size.height
                                if (topAlpha > 0f) drawRect(
                                    brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                                        0f to Color.Transparent,
                                        1f to Color.Black,
                                        startY = 0f, endY = topPx,
                                    ),
                                    alpha     = topAlpha,
                                    blendMode = BlendMode.DstIn,
                                )
                                if (botAlpha > 0f) drawRect(
                                    brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                                        0f to Color.Black,
                                        1f to Color.Transparent,
                                        startY = h - botPx, endY = h,
                                    ),
                                    alpha     = botAlpha,
                                    blendMode = BlendMode.DstIn,
                                )
                            },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 12.dp, bottom = 4.dp),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                    ) {
                        items(
                            count = homeChatThread.size,
                            key   = { i -> i },
                        ) { reverseIdx ->
                            val originalIdx = homeChatThread.size - 1 - reverseIdx
                            val item        = homeChatThread[originalIdx]
                            ChatBubble(
                                item              = item,
                                petId             = petId,
                                chatSpeakingTtsId = homeChatSpeakingTtsId,
                                chatSpeakerHs     = homeChatSpeakerHs,
                                animEnabled       = animScale > 0f,
                                speaker           = speaker,
                                onRetryFollowUp   = onRetryHomeChat,
                                onSpeakBubble     = { ttsId, text ->
                                    if (homeChatSpeakingTtsId == ttsId) {
                                        speaker?.stop()
                                        homeChatSpeakingTtsId = null
                                    } else {
                                        homeChatSpeakingTtsId = ttsId
                                        homeChatSpeakerHs     = null
                                        // Re-claim callback in case ResultScreen disposed it
                                        speaker?.callback = homeCallback
                                        speaker?.speak(
                                            gen      = ttsId,
                                            segments = listOf(TtsSegment(text)),
                                            locale   = java.util.Locale.getDefault(),
                                            tapMs    = android.os.SystemClock.elapsedRealtime(),
                                        )
                                    }
                                },
                                isLatestAssistant = originalIdx == lastAssistantIdx,
                                isLatestUser      = originalIdx == lastUserIdx,
                                inFlight          = homeChatInFlight,
                                cooldownActive    = homeChatCooldown,
                                onCopy            = { text -> clipboard.setText(AnnotatedString(text)) },
                                onRegen           = onRegenHomeChat,
                                onRate            = onRateHomeChat,
                                onEdit            = {
                                    if (item is ChatItem.UserMsg) editingHomeChat = item.text
                                },
                                nowMs             = nowMs,
                                style             = ChatBubbleStyle.HomeGlass,
                                isCardOpen        = openCardIdx == originalIdx,
                                onToggleCard      = { openCardIdx = if (openCardIdx == originalIdx) null else originalIdx },
                                onCloseCard       = { openCardIdx = null },
                                revealFinished    = if (item is ChatItem.AssistantMsg) item.ttsId in revealFinishedIds else false,
                                onRevealFinished  = { if (item is ChatItem.AssistantMsg) revealFinishedIds = revealFinishedIds + item.ttsId },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))

                // ── Attached image chip ────────────────────────────────────────
                val imageBitmap = remember(attachedImage) {
                    attachedImage?.let { uri ->
                        runCatching {
                            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                            BitmapFactory.decodeStream(
                                context.contentResolver.openInputStream(uri), null, opts,
                            )?.asImageBitmap()
                        }.getOrNull()
                    }
                }
                AnimatedVisibility(
                    visible = attachedImage != null,
                    enter   = fadeIn(tween(150)) + scaleIn(initialScale = 0.85f, animationSpec = tween(150)),
                    exit    = fadeOut(tween(150)),
                    modifier = Modifier.align(Alignment.Start),
                ) {
                    imageBitmap?.let { bmp ->
                        Box(modifier = Modifier.padding(4.dp)) {
                            Image(
                                bitmap            = bmp,
                                contentDescription = "Attached image",
                                modifier           = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                                contentScale       = ContentScale.Crop,
                            )
                            // Remove badge
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 6.dp, y = (-6).dp)
                                    .size(22.dp)
                                    .shadow(4.dp, CircleShape)
                                    .clip(CircleShape)
                                    .background(KoalaDark)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication        = null,
                                    ) { attachedImage = null },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector        = Icons.Filled.Close,
                                    contentDescription = "Remove image",
                                    tint               = Color.White,
                                    modifier           = Modifier.size(12.dp),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))

                // + options panel — rises above the bar, bottom item first
                PlusPanel(
                    plusOpen  = plusOpen,
                    onGallery = {
                        GalleryPickerActivity.pickImage { uri -> attachedImage = uri }
                        context.startActivity(
                            Intent(context, GalleryPickerActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    },
                    onCircle  = { plusOpen = false; keyboardController?.hide(); onCircle() },
                )
                Spacer(Modifier.height(10.dp))

                // Quick-action chips — tap to trigger without opening the + menu
                QuickActionsRow(
                    actions = listOf(
                        QuickAction(
                            label = "Circle to translate",
                            icon  = { Icon(Icons.Filled.CropFree, null, tint = WordOrange, modifier = Modifier.size(20.dp)) },
                            onTap = { keyboardController?.hide(); onCircle() },
                        ),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))

                ChatInputBar(
                    plusOpen       = plusOpen,
                    onPlusTap      = { plusOpen = !plusOpen },
                    inFlight       = homeChatInFlight,
                    cooldownActive = homeChatCooldown,
                    editingText    = editingHomeChat,
                    onSend         = { q ->
                        openCardIdx = null
                        if (editingHomeChat != null) {
                            onEditHomeChat(q)
                            editingHomeChat = null
                        } else {
                            onSendHomeChat(q)
                        }
                    },
                    onStop         = { openCardIdx = null; onStopHomeChat() },
                    onCancelEdit   = { editingHomeChat = null },
                )
            }
        }

        // ── Previous chats drawer ────────────────────────────────────────────
        // Scrim over the frost — tap closes the drawer (not the chat).
        // Appears INSTANTLY so the dark backing never lags behind the panel.
        AnimatedVisibility(
            visible = showHistory,
            enter   = fadeIn(snap()),
            exit    = fadeOut(tween(150)),
        ) {
            // Scrim over the frost — tap closes the drawer (not the chat)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x59000000))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null,
                    ) { showHistory = false },
            )
        }
        AnimatedVisibility(
            visible = showHistory,
            enter   = slideInHorizontally(
                initialOffsetX = { -it },
                animationSpec  = spring(dampingRatio = 0.85f, stiffness = 380f),
            ),
            exit    = slideOutHorizontally(
                targetOffsetX = { -it },
                animationSpec = tween(220, easing = FastOutSlowInEasing),
            ),
        ) {
            ChatsDrawer(
                savedChats    = savedChats?.collectAsState()?.value ?: emptyList(),
                activeChatId  = homeChatChatId,
                onNewChat     = { keyboardController?.hide(); showHistory = false; onNewHomeChat() },
                onLoadChat    = { saved -> keyboardController?.hide(); showHistory = false; onLoadHomeChat(saved) },
                onDeleteChat  = { id -> onDeleteHomeChat(id) },
                onRenameChat  = { id, title -> onRenameHomeChat(id, title) },
                onClose       = { showHistory = false },
                modifier      = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(0.78f)
                    .statusBarsPadding()
                    .windowInsetsPadding(
                        androidx.compose.foundation.layout.WindowInsets.navigationBars
                    ),
            )
        }

        // ── Capture failure notice pill ──────────────────────────────────────
        captureNotice?.let { notice ->
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 100.dp, start = 20.dp, end = 20.dp),
            ) {
                Box(
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    androidx.compose.material3.Text(
                        text     = notice,
                        color    = Color.White,
                        fontSize = 14.sp,
                        fontFamily = Nunito,
                    )
                }
            }
        }

        // ── Circle-to-select / ask overlays ─────────────────────────────────
        when (val cs = circleState) {
            is CircleState.Idle     -> { /* nothing */ }
            is CircleState.Selecting -> SelectionScreen(
                shot         = cs.shot,
                onCancel     = onCircleClose,
                onCircleDone = onCircleDone,
            )
            is CircleState.Cropped  -> {
                // Should not be reached (onCircleDone skips directly to Asking),
                // but fall back gracefully by auto-confirming.
                androidx.compose.runtime.LaunchedEffect(cs) { onAskConfirm() }
            }
            is CircleState.Asking   -> if (!cs.minimized) TranslateOverlay(
                shot       = cs.shot,
                rect       = cs.rect,
                petId      = petId,
                startedAtMs = cs.startedAtMs,
                onCancel   = onAskCancel,
                onMinimize = onMinimize,
            )
            is CircleState.Result   -> if (!cs.minimized) ResultScreen(
                shot                   = cs.shot,
                response               = cs.response,
                onClose                = onCircleClose,
                onMinimize             = onMinimize,
                speaker                = speaker,
                petId                  = petId,
                chatThread             = cs.chat.thread,
                followUpInFlight       = cs.chat.inFlight,
                followUpCooldownActive = cs.chat.cooldownActive,
                onSendFollowUp         = onSendFollowUp,
                onRetryFollowUp        = onRetryFollowUp,
                onStopFollowUp         = onStopFollowUp,
                onRegenFollowUp        = onRegenFollowUp,
                onRateFollowUp         = onRateFollowUp,
                onEditFollowUp         = onEditFollowUp,
            )
            is CircleState.Failed   -> if (!cs.minimized) AskErrorScreen(
                shot       = cs.shot,
                kind       = cs.kind,
                onRetry    = onRetry,
                onRedraw   = onCircleRedraw,
                onClose    = onCircleClose,
                onMinimize = onMinimize,
            )
        }
    }
}

// ── Previous chats drawer ────────────────────────────────────────────────────
// Lists saved conversations. Storage lands with the chatbox step — until then
// the drawer shows its empty state.

private val DrawerActiveColor = Color(0xFFFFF1EC)  // coral tint for active chat row

@Composable
private fun ChatsDrawer(
    savedChats:   List<SavedChat>     = emptyList(),
    activeChatId: String?             = null,
    onNewChat:    () -> Unit          = {},
    onLoadChat:   (SavedChat) -> Unit = {},
    onDeleteChat: (String) -> Unit    = {},
    onRenameChat: (String, String) -> Unit = { _, _ -> },
    onClose:      () -> Unit,
    modifier:     Modifier            = Modifier,
) {
    var searchText by remember { mutableStateOf("") }
    val context     = LocalContext.current
    val displayName by AppPreferences.displayName(context).collectAsState(initial = "")
    val photoUrl    by AppPreferences.photoUrl(context).collectAsState(initial = "")
    val firstName   = firstNameFrom(displayName).ifEmpty { "You" }

    val now      = remember { System.currentTimeMillis() }
    val filtered = remember(savedChats, searchText) { filterByTitle(savedChats, searchText) }
    val groups   = remember(filtered, now) { groupChatsByDate(filtered, now) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    // Rename dialog state
    var renameDialogId   by remember { mutableStateOf<String?>(null) }
    var renameDialogText by remember { mutableStateOf("") }
    // Per-row three-dots menu state
    var menuOpenId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .shadow(16.dp, RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp), ambientColor = Color(0x26000000), spotColor = Color(0x33000000))
            .clip(RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp))
            .background(Color.White)
            // consume all touches so they don't fall through to the scrim
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {

        // ── Header ────────────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 10.dp, top = 32.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter            = painterResource(R.drawable.dozzie_wordmark),
                contentDescription = "Dozzie",
                contentScale       = ContentScale.FillHeight,
                modifier           = Modifier.height(40.dp),
            )
            Spacer(Modifier.weight(1f))
            // Hide-sidebar button — panel outline with left chevron
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null,
                    ) { onClose() },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(18.dp)) {
                    val sw     = 1.6.dp.toPx()
                    val radius = CornerRadius(2.dp.toPx())
                    val w = size.width; val h = size.height
                    drawRoundRect(
                        color        = KoalaDark,
                        style        = androidx.compose.ui.graphics.drawscope.Stroke(sw),
                        cornerRadius = radius,
                    )
                    val divX = w * 0.36f
                    drawLine(
                        color       = KoalaDark,
                        start       = Offset(divX, sw / 2f),
                        end         = Offset(divX, h - sw / 2f),
                        strokeWidth = sw,
                    )
                    val cx   = divX + (w - divX) * 0.5f
                    val cy   = h * 0.5f
                    val arm  = 2.8.dp.toPx()
                    val path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(cx + arm * 0.5f, cy - arm)
                        lineTo(cx - arm * 0.5f, cy)
                        lineTo(cx + arm * 0.5f, cy + arm)
                    }
                    drawPath(
                        path  = path,
                        color = KoalaDark,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = sw,
                            cap   = androidx.compose.ui.graphics.StrokeCap.Round,
                            join  = androidx.compose.ui.graphics.StrokeJoin.Round,
                        ),
                    )
                }
            }
        }

        // ── Search ────────────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 10.dp)
                .shadow(5.dp, RoundedCornerShape(10.dp), ambientColor = Color(0x12000000), spotColor = Color(0x1A000000))
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector        = Icons.Filled.Search,
                contentDescription = null,
                tint               = MutedText,
                modifier           = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value         = searchText,
                onValueChange = { searchText = it },
                singleLine    = true,
                textStyle     = TextStyle(fontFamily = Nunito, fontSize = HomeChatType.drawerSearch, color = KoalaDark),
                cursorBrush   = SolidColor(WordOrange),
                modifier      = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box {
                        if (searchText.isEmpty()) {
                            Text(
                                text       = "Search chats",
                                fontFamily = Nunito,
                                fontSize   = HomeChatType.drawerSearch,
                                color      = MutedText.copy(alpha = 0.6f),
                            )
                        }
                        inner()
                    }
                },
            )
        }

        // ── Chat list area ────────────────────────────────────────────────────
        Box(
            modifier         = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            if (filtered.isEmpty()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // Two-bubble illustration
                    Canvas(modifier = Modifier.size(width = 112.dp, height = 76.dp)) {
                        val w  = size.width
                        val h  = size.height
                        val r  = CornerRadius(14.dp.toPx())
                        val lh = 2.2.dp.toPx()
                        val lr = CornerRadius(lh / 2f)

                        val b1w = w * 0.63f
                        val b1h = h * 0.45f
                        drawRoundRect(
                            color        = Color(0xFFEEF0F3).copy(alpha = 0.65f),
                            topLeft      = Offset(w - b1w, 0f),
                            size         = Size(b1w, b1h),
                            cornerRadius = r,
                        )
                        val b1r = w - 12.dp.toPx()
                        val l1w = b1w * 0.52f
                        val l2w = b1w * 0.32f
                        drawRoundRect(Color(0xFFCDD1D7), Offset(b1r - l1w, b1h * 0.28f), Size(l1w, lh), lr)
                        drawRoundRect(Color(0xFFCDD1D7), Offset(b1r - l2w, b1h * 0.60f), Size(l2w, lh), lr)

                        val b2w = w * 0.60f
                        val b2h = h * 0.43f
                        val b2y = h - b2h
                        drawRoundRect(
                            color        = KoalaPeach.copy(alpha = 0.22f),
                            topLeft      = Offset(0f, b2y),
                            size         = Size(b2w, b2h),
                            cornerRadius = r,
                        )
                        val b2x = 12.dp.toPx()
                        drawRoundRect(KoalaPeach.copy(alpha = 0.65f), Offset(b2x, b2y + b2h * 0.28f), Size(b2w * 0.48f, lh), lr)
                        drawRoundRect(KoalaPeach.copy(alpha = 0.65f), Offset(b2x, b2y + b2h * 0.60f), Size(b2w * 0.28f, lh), lr)
                    }
                    Spacer(Modifier.height(26.dp))
                    Text(
                        text       = "No chats yet. Say hi to Dozzie.",
                        fontFamily = Nunito,
                        fontWeight = FontWeight.Medium,
                        fontSize   = HomeChatType.drawerEmpty,
                        color      = MutedText,
                    )
                }
            } else {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier          = Modifier.fillMaxSize(),
                    contentPadding    = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp),
                ) {
                    groups.forEach { group ->
                        item(key = "header_${group.label}") {
                            Text(
                                text       = group.label,
                                fontFamily = Nunito,
                                fontWeight = FontWeight.Medium,
                                fontSize   = HomeChatType.drawerGroup,
                                color      = MutedText.copy(alpha = 0.6f),
                                modifier   = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp),
                            )
                        }
                        items(
                            count = group.chats.size,
                            key   = { i -> group.chats[i].id },
                        ) { i ->
                            val chat      = group.chats[i]
                            val isActive  = chat.id == activeChatId
                            val isPending = chat.id == pendingDeleteId

                            if (isPending) {
                                Row(
                                    modifier          = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .background(Color(0xFFFFF0EE))
                                        .padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text       = "Delete this chat?",
                                        fontFamily = Nunito,
                                        fontSize   = 14.sp,
                                        color      = KoalaDark,
                                        modifier   = Modifier.weight(1f),
                                    )
                                    Text(
                                        text     = "Cancel",
                                        fontFamily = Nunito,
                                        fontSize = 13.sp,
                                        color    = MutedText,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication        = null,
                                            ) { pendingDeleteId = null }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text     = "Delete",
                                        fontFamily = Nunito,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color    = Color(0xFFE05252),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication        = null,
                                            ) { pendingDeleteId = null; onDeleteChat(chat.id) }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = if (isActive) 8.dp else 0.dp)
                                        .clip(if (isActive) RoundedCornerShape(14.dp) else RoundedCornerShape(0.dp))
                                        .background(if (isActive) DrawerActiveColor else Color.Transparent),
                                ) {
                                    Row(
                                        modifier          = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication        = null,
                                            ) { onLoadChat(chat) }
                                            .padding(start = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text       = chat.title.ifBlank { "Untitled" },
                                            fontFamily = Nunito,
                                            fontWeight = FontWeight.Medium,
                                            fontSize   = HomeChatType.drawerTitle,
                                            color      = KoalaDark,
                                            maxLines   = 1,
                                            overflow   = TextOverflow.Ellipsis,
                                            modifier   = Modifier.weight(1f).padding(vertical = 8.dp),
                                        )
                                        // Three-dots menu
                                        Box {
                                            Box(
                                                modifier         = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication        = null,
                                                    ) { menuOpenId = chat.id },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector        = Icons.Filled.MoreVert,
                                                    contentDescription = "More options",
                                                    tint               = MutedText.copy(alpha = 0.5f),
                                                    modifier           = Modifier.size(18.dp),
                                                )
                                            }
                                            DropdownMenu(
                                                expanded         = menuOpenId == chat.id,
                                                onDismissRequest = { menuOpenId = null },
                                            ) {
                                                DropdownMenuItem(
                                                    text    = { Text("Rename", fontFamily = Nunito) },
                                                    onClick = {
                                                        menuOpenId       = null
                                                        renameDialogId   = chat.id
                                                        renameDialogText = chat.title
                                                    },
                                                )
                                                DropdownMenuItem(
                                                    text    = { Text("Delete", fontFamily = Nunito, color = Color(0xFFE05252)) },
                                                    onClick = { menuOpenId = null; pendingDeleteId = chat.id },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ── In-tree rename dialog ─────────────────────────────────────────────
        if (renameDialogId != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x59000000))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null,
                    ) { renameDialogId = null },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .shadow(12.dp, RoundedCornerShape(18.dp), ambientColor = Color(0x1A000000), spotColor = Color(0x26000000))
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                ) {
                    Column {
                        Text(
                            text       = "Rename chat",
                            fontFamily = Nunito,
                            fontWeight = FontWeight.SemiBold,
                            fontSize   = 16.sp,
                            color      = KoalaDark,
                        )
                        Spacer(Modifier.height(12.dp))
                        BasicTextField(
                            value         = renameDialogText,
                            onValueChange = { if (it.length <= 40) renameDialogText = it },
                            singleLine    = true,
                            textStyle     = TextStyle(fontFamily = Nunito, fontSize = HomeChatType.drawerRename, color = KoalaDark),
                            cursorBrush   = SolidColor(WordOrange),
                            modifier      = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFFEFEBE7), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End) {
                            Text(
                                text     = "Cancel",
                                fontFamily = Nunito,
                                fontSize = 14.sp,
                                color    = MutedText,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication        = null,
                                    ) { renameDialogId = null }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            val validTitle = validateRename(renameDialogText)
                            Text(
                                text     = "Save",
                                fontFamily = Nunito,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color    = if (validTitle != null) WordOrange else MutedText.copy(alpha = 0.4f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication        = null,
                                        enabled           = validTitle != null,
                                    ) {
                                        val id = renameDialogId ?: return@clickable
                                        validTitle?.let { onRenameChat(id, it) }
                                        renameDialogId = null
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
        // ── End rename dialog ─────────────────────────────────────────────────

        // ── Bottom: Profile + New Chat ────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 20.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Profile
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null,
                    ) { /* TODO: open profile */ }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Profile avatar — photo if available, initial letter fallback
                Box(
                    modifier         = Modifier.size(32.dp).clip(CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    // Initial-letter fallback always rendered underneath
                    Box(
                        modifier         = Modifier.fillMaxSize().background(WordOrange),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text       = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "Y",
                            fontFamily = Nunito,
                            fontWeight = FontWeight.Bold,
                            fontSize   = 13.sp,
                            color      = Color.White,
                        )
                    }
                    if (photoUrl.isNotEmpty()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(photoUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = null,
                            contentScale       = ContentScale.Crop,
                            modifier           = Modifier.fillMaxSize(),
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text       = firstName,
                    fontFamily = Nunito,
                    fontWeight = FontWeight.Medium,
                    fontSize   = 15.sp,
                    color      = KoalaDark,
                    maxLines   = 1,
                    overflow   = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.weight(1f))
            // New Chat — floating peach pill, wordmark "zz" salmon
            Row(
                modifier = Modifier
                    .shadow(6.dp, RoundedCornerShape(50), ambientColor = Color(0x18000000), spotColor = Color(0x26000000))
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFFF9A28C))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null,
                    ) { onNewChat() }
                    .padding(start = 12.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector        = Icons.Filled.Edit,
                    contentDescription = "New chat",
                    tint               = Color.White,
                    modifier           = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text       = "New Chat",
                    fontFamily = Nunito,
                    fontWeight = FontWeight.SemiBold,
                    fontSize   = 14.sp,
                    color      = Color.White,
                )
            }
        }
    }
}

// ── Greeting typewriter ──────────────────────────────────────────────────────

// "<pet name> can ___" — every word maps to a real or roadmap feature:
// chat (this), translate & capture (the onboarding promises), play (the
// mini-games), listen (companion angle), remind & joke & help (roadmap).
private val CHAT_WORDS = listOf(
    "chat", "translate", "capture", "play", "listen", "remind", "joke", "help",
)

// The rotating verb's color — the brand peach from the wordmark's "zz"
private val WordOrange = KoalaPeach

@Composable
private fun TypewriterGreeting(petId: String) {
    var wordIndex by remember { mutableIntStateOf(0) }
    var charCount by remember { mutableIntStateOf(0) }
    var deleting  by remember { mutableStateOf(false) }

    // The typewriter loop: type → hold → delete → next word
    LaunchedEffect(petId) {
        while (true) {
            val word = CHAT_WORDS[wordIndex % CHAT_WORDS.size]
            if (!deleting) {
                if (charCount < word.length) {
                    charCount++
                    delay(55)          // typing pace
                } else {
                    delay(1_600)       // hold the full word
                    deleting = true
                }
            } else {
                if (charCount > 0) {
                    charCount--
                    delay(28)          // delete faster than type
                } else {
                    deleting = false
                    wordIndex++
                    delay(320)         // beat before the next word
                }
            }
        }
    }

    val word  = CHAT_WORDS[wordIndex % CHAT_WORDS.size]
    val shown = word.take(charCount)

    // Caret blink
    val caretAlpha by rememberInfiniteTransition(label = "caret").animateFloat(
        initialValue  = 1f,
        targetValue   = 0f,
        animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label         = "caretAlpha",
    )

    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text       = "${petName(petId)} can ",
            fontFamily = Fredoka,
            fontWeight = FontWeight.SemiBold,
            fontSize   = 30.sp,
            color      = KoalaDark,
        )
        Text(
            text       = shown,
            fontFamily = Fredoka,
            fontWeight = FontWeight.SemiBold,
            fontSize   = 30.sp,
            color      = WordOrange,
        )
        // Caret
        Box(
            modifier = Modifier
                .padding(start = 2.dp, bottom = 4.dp)
                .size(width = 3.dp, height = 28.dp)
                .clip(RoundedCornerShape(50))
                .background(WordOrange.copy(alpha = caretAlpha)),
        )
    }
}

// ── Input bar ────────────────────────────────────────────────────────────────
// Pill ("cylindrical") bar in the Claude-mobile style, living directly on the
// glass: + on the left, "Ask anything…" field, dictation glyph, circular ↑ send.
// + / waveform are visually in place (functionality later); sending does
// nothing yet — the brain and storage arrive in the next step.

@Composable
private fun ChatInputBar(
    plusOpen:      Boolean = false,
    onPlusTap:     () -> Unit = {},
    inFlight:      Boolean = false,
    cooldownActive: Boolean = false,
    editingText:   String? = null,
    onSend:        (String) -> Unit = {},
    onStop:        () -> Unit = {},
    onCancelEdit:  () -> Unit = {},
    modifier:      Modifier = Modifier,
) {
    var text           by remember { mutableStateOf("") }
    val canSend        = canSendFollowUp(text.trim(), inFlight, cooldownActive)
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(editingText) {
        if (editingText != null) {
            text = editingText
            delay(50L)
            focusRequester.requestFocus()
        }
    }

    fun trySend() {
        val q = text.trim()
        if (!canSendFollowUp(q, inFlight, cooldownActive)) return
        onSend(q)
        text = ""
    }

    Column(modifier = modifier) {
        // "Editing message" chip — only shown when editing
        AnimatedVisibility(visible = editingText != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text       = "Editing message",
                    fontSize   = 12.sp,
                    fontFamily = Nunito,
                    color      = MutedText,
                    modifier   = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication        = null,
                        ) { onCancelEdit() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Close, "Cancel editing", tint = MutedText, modifier = Modifier.size(14.dp))
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(6.dp, RoundedCornerShape(28.dp), ambientColor = Color(0x0F000000), spotColor = Color(0x1A000000))
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFFF4F5F7))
                .border(1.dp, Color(0xFFE3E7EC), RoundedCornerShape(28.dp)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(start = 8.dp, end = 6.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                // + — toggles the options panel; rotates into an × when open
                Box(
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication        = null,
                        ) { onPlusTap() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector        = Icons.Filled.Add,
                        contentDescription = "Options",
                        tint               = KoalaDark,
                        modifier           = Modifier
                            .size(24.dp)
                            .graphicsLayer { rotationZ = if (plusOpen) 45f else 0f },
                    )
                }

                // Text field
                BasicTextField(
                    value           = text,
                    onValueChange   = { text = it },
                    maxLines        = 5,
                    textStyle       = TextStyle(fontFamily = Nunito, fontSize = HomeChatType.inputText, color = KoalaDark),
                    cursorBrush     = SolidColor(WordOrange),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { trySend() }),
                    modifier        = Modifier
                        .weight(1f)
                        .padding(vertical = 18.dp)
                        .focusRequester(focusRequester),
                    decorationBox   = { inner ->
                        Box {
                            if (text.isEmpty()) {
                                Text(
                                    text       = "Ask anything…",
                                    fontFamily = Nunito,
                                    fontSize   = HomeChatType.inputText,
                                    color      = MutedText.copy(alpha = 0.55f),
                                )
                            }
                            inner()
                        }
                    },
                )

                // Mic icon — wired to voice input when backend is ready
                Icon(
                    imageVector        = Icons.Filled.GraphicEq,
                    contentDescription = "Voice input",
                    tint               = KoalaDark,
                    modifier           = Modifier
                        .padding(horizontal = 10.dp)
                        .padding(bottom = 18.dp)
                        .size(20.dp),
                )

                // Send / stop button — stop is always enabled when in-flight
                Box(
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (inFlight || canSend) WordOrange else Color(0xFF9FABB9))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication        = null,
                            enabled           = inFlight || canSend,
                        ) {
                            if (inFlight) onStop() else trySend()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (inFlight) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .background(Color.White, RoundedCornerShape(2.dp)),
                        )
                    } else {
                        Icon(
                            imageVector        = Icons.Filled.ArrowUpward,
                            contentDescription = "Send",
                            tint               = Color.White,
                            modifier           = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

// ── Quick-action chips — always-visible row directly above the input bar ──────

private data class QuickAction(
    val label: String,
    val icon:  @Composable () -> Unit,
    val onTap: () -> Unit,
)

@Composable
private fun QuickActionsRow(
    actions:  List<QuickAction>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
    ) {
        actions.forEach { action ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .shadow(4.dp, RoundedCornerShape(50), ambientColor = Color(0x1A000000), spotColor = Color(0x26000000))
                    .clip(RoundedCornerShape(50))
                    .background(Color.White)
                    .border(1.dp, Color(0xFFE3E7EC), RoundedCornerShape(50))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null,
                    ) { action.onTap() }
                    .padding(start = 14.dp, end = 18.dp),
            ) {
                action.icon()
                Spacer(Modifier.width(9.dp))
                Text(
                    text       = action.label,
                    fontFamily = Nunito,
                    fontWeight = FontWeight.Bold,
                    fontSize   = HomeChatType.chipLabel,
                    color      = KoalaDark,
                    maxLines   = 1,
                    overflow   = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ── Plus-panel: the options that scatter up out of the + button ──────────────
// Proper vector icons, one combined pill per option (icon + label together).
// Translate / Capture / Files are inert for now (their brains arrive with v2)
// — Gallery is live.

private data class PlusOption(
    val label: String,
    val icon: @Composable () -> Unit,
    val onTap: () -> Unit,
)

@Composable
private fun PlusPanel(
    plusOpen: Boolean,
    onGallery: () -> Unit,
    onCircle: () -> Unit,
) {
    val options = listOf(
        PlusOption("Translate", { Icon(Icons.Filled.Translate,  "Translate", tint = WordOrange, modifier = Modifier.size(20.dp)) }, onTap = {}),
        PlusOption("Capture",   { Icon(Icons.Filled.Screenshot, "Capture",   tint = WordOrange, modifier = Modifier.size(20.dp)) }, onTap = onCircle),
        PlusOption("Gallery",   { Icon(Icons.Filled.Image,      "Gallery",   tint = WordOrange, modifier = Modifier.size(20.dp)) }, onTap = onGallery),
        PlusOption("Files",     { Icon(Icons.Filled.Folder,     "Files",     tint = WordOrange, modifier = Modifier.size(20.dp)) }, onTap = {}),
    )

    Column(
        modifier = Modifier.padding(start = 4.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        options.forEachIndexed { i, option ->
            // Bottom item pops first, closest to the +
            val stagger = (options.size - 1 - i) * 45
            AnimatedVisibility(
                visible = plusOpen,
                enter   = fadeIn(tween(140, delayMillis = stagger)) +
                    scaleIn(initialScale = 0.4f, animationSpec = tween(220, delayMillis = stagger, easing = FastOutSlowInEasing)) +
                    slideInVertically(initialOffsetY = { it / 2 }, animationSpec = tween(220, delayMillis = stagger, easing = FastOutSlowInEasing)),
                exit    = fadeOut(tween(90)),
            ) {
                // One combined pill: icon + label together
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .shadow(6.dp, RoundedCornerShape(50), ambientColor = Color(0x1A000000), spotColor = Color(0x2E000000))
                        .clip(RoundedCornerShape(50))
                        .background(Color.White)
                        .border(1.dp, Color(0xFFE3E7EC), RoundedCornerShape(50))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication        = null,
                        ) { option.onTap() }
                        .padding(start = 14.dp, end = 18.dp, top = 10.dp, bottom = 10.dp),
                ) {
                    option.icon()
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text       = option.label,
                        fontFamily = Nunito,
                        fontWeight = FontWeight.Bold,
                        fontSize   = 13.sp,
                        color      = KoalaDark,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

// ── Voice wave — the listening indicator ─────────────────────────────────────
// 11 rounded bars, tallest at the centre. Idle = a gentle breathing wave;
// speaking = the bars surge with the mic amplitude.

@Composable
private fun VoiceWave(amplitude: Float, modifier: Modifier = Modifier) {
    val animAmp by animateFloatAsState(
        targetValue   = amplitude,
        animationSpec = tween(80, easing = LinearEasing),
        label         = "waveAmp",
    )
    Canvas(modifier = modifier) {
        val bars   = 15
        val barW   = size.width * 0.025f
        val gap    = (size.width - bars * barW) / (bars - 1)
        val baseH  = size.height * 0.15f
        val maxH   = size.height
        val center = (bars - 1) / 2f

        for (i in 0 until bars) {
            val dist    = abs(i - center) / center
            val profile = 1f - dist * 0.5f           // gentler taper — edges still move
            val h = (baseH + maxH * profile * animAmp)
                .coerceIn(baseH * 0.6f, maxH)
            drawRoundRect(
                color        = KoalaDark,
                topLeft      = Offset(i * (barW + gap), (size.height - h) / 2f),
                size         = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f),
            )
        }
    }
}

// ── Small local helpers ──────────────────────────────────────────────────────

/** The pet's head — dispatches to the real canvas art, head only, auto-fitted. */
@Composable
private fun PetHeaderHead(petId: String) {
    Box(modifier = Modifier.fillMaxSize()) {
        when (petId) {
            "otter"    -> OtterHeadAvatar(Modifier.fillMaxSize())
            "capybara" -> CapybaraHeadAvatar(Modifier.fillMaxSize())
            "fox"      -> FoxHeadAvatar(Modifier.fillMaxSize())
            else       -> KoalaHeadAvatar(Modifier.fillMaxSize())
        }
    }
}
