package com.athif.dozzie

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.athif.dozzie.ui.theme.DozzieTheme
import com.athif.dozzie.ui.theme.KoalaDark
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

// State machine for the circle-to-select and ask flow.
sealed class CircleState {
    object Idle : CircleState()
    data class Selecting(val shot: android.graphics.Bitmap) : CircleState()
    data class Cropped(val shot: android.graphics.Bitmap, val crop: android.graphics.Bitmap, val rect: PixelRect) : CircleState()
    data class Asking(
        val shot: android.graphics.Bitmap, val crop: android.graphics.Bitmap, val rect: PixelRect,
        val minimized: Boolean = false,
        val startedAtMs: Long = android.os.SystemClock.elapsedRealtime(),
    ) : CircleState()
    data class Result(
        val shot: android.graphics.Bitmap, val crop: android.graphics.Bitmap, val rect: PixelRect,
        val response: AskResponse,
        val minimized: Boolean = false,
        val chat: ChatState = ChatState(),
    ) : CircleState()
    data class Failed(
        val shot: android.graphics.Bitmap, val crop: android.graphics.Bitmap, val rect: PixelRect,
        val kind: AskFailureKind,
        val minimized: Boolean = false,
    ) : CircleState()
}

class FloatingKoalaService : Service() {

    companion object {
        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "dozzie_overlay"
        const val ACTION_STOP       = "com.athif.dozzie.ACTION_STOP"
        const val ACTION_REST_START = "com.athif.dozzie.ACTION_REST_START"
        const val ACTION_REST_END   = "com.athif.dozzie.ACTION_REST_END"
        const val EXTRA_PET_ID      = "pet_id"
        const val EXTRA_REST_UNTIL  = "rest_until"
    }

    private lateinit var windowManager: WindowManager
    private lateinit var floatingView: ComposeView
    private lateinit var layoutParams: WindowManager.LayoutParams

    private val owner = ComposeOwner()

    // Service-owned scope — never cancelled by Compose lifecycle
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    // Compose-observable state: changing petId automatically redraws the floating view
    private var petId by mutableStateOf("")

    // Bubble diameter in dp, kept in sync with the Settings pref
    private var currentSizeDp = 160

    // ── Long-press action menu state ─────────────────────────────────────────
    private var menuOpen    by mutableStateOf(false)
    private var menuAbove   = false          // menu flips above the bubble near the screen bottom
    private var menuBaseY   = 0              // bubble's y before the window grew
    private var longPressJob: Job? = null

    // ── Chat overlay state ────────────────────────────────────────────────────
    // bubbleHidden drives the bubble's scale/fade-out while the chat is up;
    // chatVisible drives the chat overlay's entrance/exit animations.
    private var bubbleHidden by mutableStateOf(false)
    private var chatVisible  by mutableStateOf(false)
    private var chatView: android.view.View? = null
    private var chatOwner: ComposeOwner? = null
    private var chatLayoutParams: WindowManager.LayoutParams? = null
    private var touchSlopPx = 0

    // ── Screen capture state ──────────────────────────────────────────────────
    private val captureManager: CaptureManager by lazy {
        CaptureManager(
            context             = this,
            onProjectionStopped = { onProjectionStopped() },
            upgradeForeground   = { mask -> applyForegroundMask(mask) },
            getMicGranted       = { isMicGranted() },
        )
    }
    private var circleState    by mutableStateOf<CircleState>(CircleState.Idle)
    private var captureNotice  by mutableStateOf<String?>(null)
    private val captureMutex = Mutex()
    private val askRepository: AskRepository by lazy { AskRepository.create(this) }
    private var askJob: kotlinx.coroutines.Job? = null
    private var askGen = 0   // incremented per ask; guards stale completions from cancelled jobs

    // ── Follow-up chat state ──────────────────────────────────────────────────
    private val followUpRepository: FollowUpRepository by lazy { FollowUpRepository.create(this) }
    private val titleRepository:    TitleRepository    by lazy { TitleRepository.create(this) }
    private var followUpJob: kotlinx.coroutines.Job? = null
    private var followUpGen = 0
    private var nextTtsId = 1  // unique gen for each AssistantMsg TTS (shared across both chat flows)
    private var titleGenDisabledForSession = false  // set true on 429 to suppress for rest of session

    // ── Home chat state ───────────────────────────────────────────────────────
    var homeChat by mutableStateOf(ChatState())
        private set
    private var homeChatJob: kotlinx.coroutines.Job? = null
    private var homeChatGen = 0

    // ── Chat history store ────────────────────────────────────────────────────
    private val historyStore: ChatHistoryStore by lazy { ChatHistoryStore.get(this) }
    val savedChats get() = historyStore.chats

    // ── Pill window (shows next to bubble when session is minimized) ──────────
    private var pillView: ComposeView? = null
    private var pillLayoutParams: WindowManager.LayoutParams? = null
    private var pillOwner: ComposeOwner? = null

    // ── Screen-off / focus listener ───────────────────────────────────────────
    private var screenOffReceiver: android.content.BroadcastReceiver? = null

    // ── Speaker (pre-warmed TTS) ──────────────────────────────────────────────
    private val speaker: DozzieSpeaker by lazy { DozzieSpeaker(this) }

    // Rest: job that wakes the bubble when the rest timer expires
    private var restJob: Job? = null

    // Drag tracking
    private var dragInitX = 0
    private var dragInitY = 0
    private var dragTouchX = 0f
    private var dragTouchY = 0f
    private var dragging = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        android.util.Log.i("DozzieBuild", "overlay start build=624381c ts=${System.currentTimeMillis()}")
        createNotificationChannel()
        touchSlopPx = ViewConfiguration.get(this).scaledTouchSlop
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // specialUse = the floating overlay. The microphone type is added
            // ONLY when the runtime mic grant already exists — starting the FGS
            // with the microphone type without it throws SecurityException.
            val micGranted = ContextCompat.checkSelfPermission(
                this, android.Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            val types = if (micGranted)
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            else
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            startForeground(NOTIFICATION_ID, notification, types)
        } else {
            @Suppress("DEPRECATION")
            startForeground(NOTIFICATION_ID, notification)
        }
        owner.init()
        screenOffReceiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: android.content.Context, intent: android.content.Intent) {
                if (intent.action == android.content.Intent.ACTION_SCREEN_OFF) {
                    val cs = circleState
                    if (cs is CircleState.Asking && !cs.minimized) onMinimize()
                }
            }
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(screenOffReceiver, android.content.IntentFilter(android.content.Intent.ACTION_SCREEN_OFF), RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(screenOffReceiver, android.content.IntentFilter(android.content.Intent.ACTION_SCREEN_OFF))
        }
        // Warm up the backend early so a sleeping Render.com container is ready
        // by the time the user draws their first circle.
        serviceScope.launch(kotlinx.coroutines.Dispatchers.IO) { ApiClient.warmUp() }
        // Load saved chats so the drawer is populated before the first open.
        serviceScope.launch { historyStore.load() }
        // Read the saved pet from DataStore, then build the floating view.
        // If the bubble was dismissed (or the system sticky-restarted us after
        // the user turned it off), don't resurrect it.
        serviceScope.launch {
            if (!AppPreferences.bubbleEnabled(this@FloatingKoalaService).first()) {
                stopSelf()
                return@launch
            }
            petId = AppPreferences.selectedPet(this@FloatingKoalaService).first()
            currentSizeDp = AppPreferences.bubbleSizeDp(this@FloatingKoalaService).first()
            setupFloatingView(currentSizeDp)
            // Check if a rest session is still active from before the service was killed/restarted.
            // Same ceiling as HomeScreen's restore validation: a bedtime window can be up to ~24 h.
            val endMs   = AppPreferences.restUntil(this@FloatingKoalaService).first()
            val startMs = AppPreferences.restStartMs(this@FloatingKoalaService).first()
            val now     = System.currentTimeMillis()
            val restIsValid = endMs > now && startMs > 0L && startMs <= now &&
                (endMs - startMs) <= 26 * 3_600_000L
            if (restIsValid) {
                scheduleRestEnd(endMs)
            } else if (endMs != 0L) {
                // Leftover/broken session — drop it rather than hiding the bubble forever
                AppPreferences.clearRestSession(this@FloatingKoalaService)
            }
            // else: view is already visible from setupFloatingView
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP       -> { stopSelf(); return START_STICKY }
            ACTION_REST_START -> {
                val endMs = intent.getLongExtra(EXTRA_REST_UNTIL, 0L)
                serviceScope.launch { AppPreferences.setRestUntil(this@FloatingKoalaService, endMs) }
                scheduleRestEnd(endMs)
                return START_STICKY
            }
            ACTION_REST_END   -> { endRest(); return START_STICKY }
        }
        // If the caller passes a petId (e.g. HomeScreen toggle), honour it immediately.
        intent?.getStringExtra(EXTRA_PET_ID)
            ?.takeIf { it.isNotEmpty() }
            ?.let { petId = it }
        // Keep the bubble size in sync — Settings pokes the service after a size change
        serviceScope.launch {
            applyBubbleSize(AppPreferences.bubbleSizeDp(this@FloatingKoalaService).first())
        }
        return START_STICKY
    }

    override fun onDestroy() {
        restJob?.cancel()
        screenOffReceiver?.let { try { unregisterReceiver(it) } catch (_: Exception) {} }
        screenOffReceiver = null
        askJob?.cancel(); askJob = null
        serviceScope.cancel()
        removePillView()
        onCircleClose()   // recycles any held bitmaps
        removeChatView()
        captureManager.destroy()
        owner.destroy()
        if (::floatingView.isInitialized) windowManager.removeView(floatingView)
        speaker.shutdown()
        super.onDestroy()
    }

    // ── Rest helpers ──────────────────────────────────────────────────────────

    private fun showBubble() {
        if (!::floatingView.isInitialized) return
        layoutParams.flags = layoutParams.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        floatingView.visibility = View.VISIBLE
        windowManager.updateViewLayout(floatingView, layoutParams)
        // Force a fresh measure+layout so the pet canvas never redraws a frame
        // at a stale size (the "giant pet" glitch) after being hidden
        floatingView.requestLayout()
    }

    private fun hideBubble() {
        if (!::floatingView.isInitialized) return
        layoutParams.flags = layoutParams.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        floatingView.visibility = View.INVISIBLE
        windowManager.updateViewLayout(floatingView, layoutParams)
    }

    private fun scheduleRestEnd(endMs: Long) {
        hideBubble()
        restJob?.cancel()
        restJob = serviceScope.launch {
            val remaining = endMs - System.currentTimeMillis()
            if (remaining > 0) delay(remaining)
            endRest()
        }
    }

    private fun endRest() {
        restJob?.cancel()
        restJob = null
        serviceScope.launch { AppPreferences.clearRestSession(this@FloatingKoalaService) }
        showBubble()
    }

    // Resizes the live bubble (no-op when unchanged or view not built yet)
    private fun applyBubbleSize(sizeDp: Int) {
        if (sizeDp <= 0 || !::floatingView.isInitialized || sizeDp == currentSizeDp) return
        currentSizeDp = sizeDp
        val sizePx = (sizeDp * resources.displayMetrics.density).toInt()
        layoutParams.width  = sizePx
        layoutParams.height = sizePx
        windowManager.updateViewLayout(floatingView, layoutParams)
    }

    // ── Notification ─────────────────────────────────────────────────────────

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID, "Dozzie", NotificationManager.IMPORTANCE_LOW
        ).apply { description = "Floating pet overlay" }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setContentTitle("Dozzie")
        .setContentText("Your pet is floating")
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setOngoing(true)
        .addAction(
            0, "Dismiss",
            PendingIntent.getService(
                this, 0,
                Intent(this, FloatingKoalaService::class.java).also { it.action = ACTION_STOP },
                PendingIntent.FLAG_IMMUTABLE,
            )
        )
        .build()

    // ── Floating view ─────────────────────────────────────────────────────────

    @SuppressLint("ClickableViewAccessibility")
    private fun setupFloatingView(sizeDp: Int) {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val sizePx = (sizeDp * resources.displayMetrics.density).toInt()

        layoutParams = WindowManager.LayoutParams(
            sizePx, sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // NOT_FOCUSABLE keeps the keyboard out; WATCH_OUTSIDE_TOUCH fires one
            // ACTION_OUTSIDE when the user taps anywhere outside the bubble —
            // that's how a tap outside closes the action menu.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        )
        layoutParams.gravity = Gravity.TOP or Gravity.START
        layoutParams.x = 0
        layoutParams.y = 200

        floatingView = ComposeView(this).apply {
            owner.attachToView(this)
            setContent {
                DozzieTheme {
                    // Bubble exits by shrinking away; returns with a springy pop
                    val bubbleScale by animateFloatAsState(
                        targetValue   = if (bubbleHidden) 0f else 1f,
                        animationSpec = if (bubbleHidden)
                            tween(170, easing = FastOutSlowInEasing)
                        else
                            spring(dampingRatio = 0.55f, stiffness = 420f),
                        label         = "bubbleScale",
                    )
                    val bubbleAlpha by animateFloatAsState(
                        targetValue   = if (bubbleHidden) 0f else 1f,
                        animationSpec = tween(170),
                        label         = "bubbleAlpha",
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = bubbleScale
                                scaleY = bubbleScale
                                alpha  = bubbleAlpha
                            },
                    ) {
                        // Tap-catcher: any tap that doesn't land on a pill closes
                        // the menu (declared first so the pills stay on top)
                        if (menuOpen) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication        = null,
                                    ) { hideMenu() },
                            )
                        }

                        // Long-press action menu — X = dismiss · logo = open the app.
                        // Declared BEFORE the pet so the pills fly out from BEHIND
                        // the bubble (their final slots are outside its bounds).
                        if (menuOpen) {
                            MenuZone(
                                menuAbove = menuAbove,
                                onDismiss = { hideMenu(); dismissBubble() },
                                onOpenApp = { hideMenu(); openDozzieApp() },
                                modifier  = Modifier
                                    .align(if (menuAbove) Alignment.TopCenter else Alignment.BottomCenter),
                            )
                        }

                        // Pet — top of the window normally; drops to the bottom
                        // when the menu flipped above it near the screen edge
                        Box(
                            modifier = Modifier
                                .align(if (menuAbove) Alignment.BottomCenter else Alignment.TopCenter)
                                .fillMaxWidth()
                                .aspectRatio(1f),
                        ) {
                            // petId is mutableStateOf — Compose redraws whenever it changes
                            when (petId) {
                                "otter"    -> OtterCanvas(modifier    = Modifier.fillMaxSize())
                                "capybara" -> CapybaraCanvas(modifier = Modifier.fillMaxSize())
                                "fox"      -> FoxCanvas(modifier      = Modifier.fillMaxSize())
                                else       -> KoalaCanvas(modifier    = Modifier.fillMaxSize())
                            }
                        }
                    }
                }
            }
        }

        // Touch listener outside apply{} so `this` refers to FloatingKoalaService,
        // not ComposeView — otherwise layoutParams resolves to View.layoutParams.
        // Gestures: quick tap = open chat · move = drag · hold still = action menu.
        floatingView.setOnTouchListener { v, event ->
            // While the menu is open, hand events to the Compose content so the
            // option pills get tapped (taps elsewhere land on the menu backdrop)
            if (menuOpen) {
                if (event.action == MotionEvent.ACTION_DOWN) dragging = false
                return@setOnTouchListener false
            }
            when (event.action) {
                // A touch anywhere outside the bubble also closes the menu
                MotionEvent.ACTION_OUTSIDE -> {
                    if (menuOpen) hideMenu()
                }
                MotionEvent.ACTION_DOWN -> {
                    dragging     = false
                    dragInitX    = layoutParams.x
                    dragInitY    = layoutParams.y
                    dragTouchX   = event.rawX
                    dragTouchY   = event.rawY
                    // Hold still ~450 ms → action menu (drag cancels it)
                    longPressJob?.cancel()
                    longPressJob = serviceScope.launch {
                        delay(450)
                        if (!dragging && !menuOpen) {
                            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            showMenu()
                        }
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - dragTouchX
                    val dy = event.rawY - dragTouchY
                    if (!dragging && dx * dx + dy * dy > touchSlopPx * touchSlopPx) {
                        dragging = true
                        longPressJob?.cancel()
                    }
                    if (dragging) {
                        layoutParams.x = dragInitX + dx.toInt()
                        layoutParams.y = dragInitY + dy.toInt()
                        windowManager.updateViewLayout(floatingView, layoutParams)
                        // Reposition the pill to follow the bubble
                        val pView   = pillView
                        val pParams = pillLayoutParams
                        if (pView != null && pParams != null) {
                            repositionPill(pView.width, pView.height)
                        }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    longPressJob?.cancel()
                    val dx = event.rawX - dragTouchX
                    val dy = event.rawY - dragTouchY
                    if (!dragging && dx * dx + dy * dy <= touchSlopPx * touchSlopPx) {
                        openChat()
                    }
                }
            }
            true
        }

        windowManager.addView(floatingView, layoutParams)
        owner.resume()
    }

    // ── Chat overlay (bubble tap → frost → chat) ──────────────────────────────

    private var chatOpenJob: Job? = null

    // ── Long-press action menu ────────────────────────────────────────────────
    // Grows the window by a 64 dp zone to host the two pills below the bubble
    // (flips above when the bubble is near the screen bottom so nothing is cut)

    private fun showMenu() {
        if (menuOpen || !::floatingView.isInitialized) return
        val dm = resources.displayMetrics
        val menuZone = (64 * dm.density).toInt()
        menuBaseY = layoutParams.y
        menuAbove = menuBaseY + layoutParams.height + menuZone > dm.heightPixels
        if (menuAbove) layoutParams.y = menuBaseY - menuZone
        layoutParams.height += menuZone
        windowManager.updateViewLayout(floatingView, layoutParams)
        menuOpen = true
        // Hide pill during menu (menu shifts layoutParams.y, so pill would be misaligned)
        pillView?.visibility = android.view.View.INVISIBLE
    }

    private fun hideMenu() {
        if (!menuOpen || !::floatingView.isInitialized) return
        layoutParams.height = (currentSizeDp * resources.displayMetrics.density).toInt()
        if (menuAbove) layoutParams.y = menuBaseY
        windowManager.updateViewLayout(floatingView, layoutParams)
        menuOpen = false
        // Re-show and reposition pill after menu is gone
        val pView   = pillView
        if (pView != null) {
            repositionPill(pView.width, pView.height)
            pView.visibility = android.view.View.VISIBLE
        }
    }

    private fun dismissBubble() {
        // Write the pref on an app-scoped scope so it lands even though
        // stopSelf() tears this scope down
        AppPreferences.setBubbleEnabledInBackground(applicationContext, false)
        stopSelf()
    }

    private fun openDozzieApp() {
        // NEW_TASK (required from a service) + SINGLE_TOP: if Dozzie is alive in
        // the background, reuse the existing MainActivity (recents-style resume)
        // instead of stacking a fresh instance that starts over at the splash
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                ),
        )
        // MainActivity.onResume() hides the bubble by itself
    }

    private fun isMicGranted() = ContextCompat.checkSelfPermission(
        this, android.Manifest.permission.RECORD_AUDIO,
    ) == PackageManager.PERMISSION_GRANTED

    /** Re-publish the FGS with the given type mask (noop below API 29). */
    private fun applyForegroundMask(mask: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        runCatching { startForeground(NOTIFICATION_ID, buildNotification(), mask) }
    }

    fun upgradeForegroundForMic() {
        applyForegroundMask(buildFgsMask(isMicGranted(), captureManager.isActive))
    }

    // ── Screen capture helpers ────────────────────────────────────────────────

    private fun hideChatForCapture() {
        val params = chatLayoutParams ?: return
        val view   = chatView ?: return
        if (Build.VERSION.SDK_INT >= 30) params.alpha = 0f else view.visibility = View.INVISIBLE
        params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun showChatAfterCapture() {
        val params = chatLayoutParams ?: return
        val view   = chatView ?: return
        if (Build.VERSION.SDK_INT >= 30) params.alpha = 1f else view.visibility = View.VISIBLE
        params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private suspend fun requestConsent(): Boolean = suspendCancellableCoroutine { cont ->
        CaptureConsentActivity.requestConsent { resultCode, data ->
            if (!cont.isActive) return@requestConsent
            if (resultCode == android.app.Activity.RESULT_OK && data != null) {
                val ok = captureManager.onConsentGranted(resultCode, data)
                cont.resume(ok)
            } else {
                cont.resume(false)
            }
        }
        startActivity(
            Intent(this, CaptureConsentActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        cont.invokeOnCancellation { CaptureConsentActivity.requestConsent { _, _ -> } }
    }

    private fun onProjectionStopped() {
        applyForegroundMask(buildFgsMask(isMicGranted(), projectionActive = false))
    }

    private fun showCaptureNotice(msg: String) {
        captureNotice = msg
        serviceScope.launch { delay(2500L); if (captureNotice == msg) captureNotice = null }
    }

    // ── Circle-to-select state transitions ────────────────────────────────────

    private fun onCircleDone(rect: PixelRect) {
        val shot = (circleState as? CircleState.Selecting)?.shot ?: return
        android.util.Log.d("DozzieCircle", "[onCircleDone] thread=${Thread.currentThread().name} shot=${shot.width}x${shot.height}")
        serviceScope.launch {
            val t0 = android.os.SystemClock.elapsedRealtime()
            val crop = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                android.graphics.Bitmap.createBitmap(shot, rect.left, rect.top, rect.width, rect.height)
            }
            android.util.Log.d("DozzieCircle",
                "[createBitmap done] thread=${Thread.currentThread().name} crop=${crop.width}x${crop.height} dt=${android.os.SystemClock.elapsedRealtime() - t0}ms")
            if ((circleState as? CircleState.Selecting)?.shot !== shot) {
                android.util.Log.d("DozzieCircle", "[onCircleDone] state changed during crop; discarding")
                if (crop !== shot) crop.recycle()
                return@launch
            }
            // Skip Cropped/confirm step — go straight to Asking.
            startAsk(shot, crop, rect)
        }
    }

    private fun onCircleRedraw() {
        val prevJob = askJob
        askJob = null
        val cs = circleState
        val (shot, crop) = when (cs) {
            is CircleState.Cropped -> Pair(cs.shot, cs.crop)
            is CircleState.Asking  -> Pair(cs.shot, cs.crop)
            is CircleState.Failed  -> Pair(cs.shot, cs.crop)
            else                   -> return
        }
        circleState = CircleState.Selecting(shot)
        // Defer crop recycle if encodeImage might still be running
        if (crop !== shot) {
            if (prevJob != null && prevJob.isActive) {
                prevJob.invokeOnCompletion {
                    android.os.Handler(android.os.Looper.getMainLooper()).post { crop.recycle() }
                }
                prevJob.cancel()
            } else {
                prevJob?.cancel()
                crop.recycle()
            }
        } else {
            prevJob?.cancel()
        }
    }

    // ── Ask flow ──────────────────────────────────────────────────────────────

    private fun onAskConfirm() {
        val cs = circleState as? CircleState.Cropped ?: return
        startAsk(cs.shot, cs.crop, cs.rect)
    }

    private fun onAskCancel() {
        // Stop circle = real cancel; onCircleClose handles job and deferred bitmap recycle
        onCircleClose()
    }

    private fun onMinimize() {
        val (newPhase, effect) = reducePhase(phaseFromCircleState(), PhaseEvent.Minimize)
        applyMinimizeEffect(effect, newPhase)
    }

    private fun applyMinimizeEffect(effect: PhaseEffect, newPhase: Phase) {
        when (effect) {
            PhaseEffect.ShowPill -> {
                // Minimize Asking/Failed: close overlay WITHOUT closeChat() (its !chatVisible guard
                // has a 50ms window where it returns early). Go direct: removeChatView+showBubble.
                syncCircleState(newPhase)
                serviceScope.launch {
                    removeChatView()
                    showBubble()
                    bubbleHidden = false
                    addPillView()
                }
            }
            PhaseEffect.EndSessionKeepChat -> {
                // Minimize Result: session ends; chat stays open (shows Idle/main screen)
                syncCircleState(newPhase)
                endSession()
                // Chat overlay stays; Compose re-renders to show main chat screen
            }
            else -> {}
        }
    }

    private fun phaseFromCircleState(): Phase = when (val cs = circleState) {
        is CircleState.Idle      -> Phase.Idle
        is CircleState.Selecting -> Phase.Selecting
        is CircleState.Cropped   -> Phase.Selecting
        is CircleState.Asking    -> Phase.Asking(askGen, cs.minimized)
        is CircleState.Result    -> Phase.ResultP(askGen, cs.minimized)
        is CircleState.Failed    -> Phase.ErrorP(cs.kind, askGen, cs.minimized)
    }

    private fun syncCircleState(phase: Phase) {
        val cs = circleState
        circleState = when {
            phase is Phase.Asking && cs is CircleState.Asking ->
                cs.copy(minimized = phase.minimized)
            phase is Phase.ResultP && cs is CircleState.Result ->
                cs.copy(minimized = phase.minimized)
            phase is Phase.ErrorP && cs is CircleState.Failed ->
                cs.copy(minimized = phase.minimized)
            else -> cs
        }
    }

    private fun endSession() {
        followUpJob?.cancel()
        followUpJob = null
        val prevJob   = askJob
        val prevState = circleState
        askJob = null
        circleState = CircleState.Idle
        removePillView()
        when (prevState) {
            is CircleState.Asking, is CircleState.Result, is CircleState.Failed -> {
                if (prevJob != null && !prevJob.isCompleted) {
                    prevJob.invokeOnCompletion {
                        android.os.Handler(android.os.Looper.getMainLooper()).post { recyclePair(prevState) }
                    }
                    prevJob.cancel()
                } else {
                    recyclePair(prevState)
                }
            }
            else -> {}
        }
    }

    private fun addPillView() {
        if (pillView != null || !::windowManager.isInitialized) return
        val dm = resources.displayMetrics
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            android.graphics.PixelFormat.TRANSLUCENT,
        )
        params.gravity = android.view.Gravity.TOP or android.view.Gravity.START
        // Initial position estimate using max pill width; layout listener corrects on first measure
        val estMaxDp = minOf(260, (dm.widthPixels / dm.density * 0.8f).toInt())
        val estW = (estMaxDp * dm.density).toInt()
        val estH = (60 * dm.density).toInt()
        positionPill(params, dm, estW, estH)
        pillLayoutParams = params
        val pOwner = ComposeOwner().apply { init() }
        pillOwner = pOwner
        val view = ComposeView(this).apply {
            pOwner.attachToView(this)
            setContent {
                DozzieTheme {
                    BubbleStatusPill(
                        circleState = circleState,
                        onClick     = { openChat() },
                    )
                }
            }
        }
        // Reposition whenever the pill's measured size changes (wrap-content + animateContentSize)
        var lastW = 0; var lastH = 0
        view.addOnLayoutChangeListener { _, left, top, right, bottom, _, _, _, _ ->
            val w = right - left; val h = bottom - top
            if (w != lastW || h != lastH) {
                lastW = w; lastH = h
                repositionPill(w, h)
            }
        }
        pillView = view
        try {
            windowManager.addView(view, params)
            pOwner.resume()
        } catch (_: Exception) {
            pillView  = null
            pillOwner = null
        }
    }

    private fun removePillView() {
        pillView?.let { view ->
            if (::windowManager.isInitialized) {
                try { windowManager.removeView(view) } catch (_: Exception) {}
            }
        }
        pillView  = null
        pillLayoutParams = null
        pillOwner?.destroy()
        pillOwner = null
    }

    private fun positionPill(
        params: WindowManager.LayoutParams,
        dm: android.util.DisplayMetrics,
        pillW: Int,
        pillH: Int,
    ) {
        val gap      = (8 * dm.density).toInt()
        val bubbleX  = layoutParams.x
        val bubbleY  = layoutParams.y
        val bubbleSz = (currentSizeDp * dm.density).toInt()
        val cx       = bubbleX + bubbleSz / 2
        // Anchor: edge nearest to bubble center is fixed; pill is centered on cx, clamped to screen.
        // When bubble is near a screen edge, the pill is pushed inward (the near edge of the pill
        // tracks the bubble center; if clamped, the far edge is the fixed reference).
        val px       = (cx - pillW / 2).coerceIn(0, maxOf(0, dm.widthPixels - pillW))
        val aboveY   = bubbleY - pillH - gap
        params.x = px
        params.y = if (aboveY >= 0) aboveY else bubbleY + bubbleSz + gap
    }

    /** Called from addOnLayoutChangeListener when pill size changes; re-centers above bubble. */
    private fun repositionPill(viewW: Int, viewH: Int) {
        val p = pillLayoutParams ?: return
        val v = pillView ?: return
        if (!::windowManager.isInitialized) return
        val dm = resources.displayMetrics
        val newX: Int
        val newY: Int
        val gap      = (8 * dm.density).toInt()
        val bubbleX  = layoutParams.x
        val bubbleY  = layoutParams.y
        val bubbleSz = (currentSizeDp * dm.density).toInt()
        val cx       = bubbleX + bubbleSz / 2
        newX = (cx - viewW / 2).coerceIn(0, maxOf(0, dm.widthPixels - viewW))
        val aboveY = bubbleY - viewH - gap
        newY = if (aboveY >= 0) aboveY else bubbleY + bubbleSz + gap
        if (p.x != newX || p.y != newY) {
            p.x = newX; p.y = newY
            try { windowManager.updateViewLayout(v, p) } catch (_: Exception) {}
        }
    }

    private fun onRetry() {
        if (askJob?.isActive == true) return  // debounce: ignore double-taps
        val cs = circleState as? CircleState.Failed ?: return
        startAsk(cs.shot, cs.crop, cs.rect)
    }

    private fun startAsk(shot: android.graphics.Bitmap, crop: android.graphics.Bitmap, rect: PixelRect) {
        followUpJob?.cancel()
        followUpJob = null
        val gen = ++askGen
        circleState = CircleState.Asking(shot, crop, rect)
        askJob = serviceScope.launch {
            val outcome = try {
                askRepository.ask(crop)
            } catch (_: kotlinx.coroutines.CancellationException) {
                return@launch  // silent cancel — do NOT show error
            }
            // Guard: drop stale completions from a previous ask or after cancel
            val asking = circleState as? CircleState.Asking ?: return@launch
            if (gen != askGen) return@launch
            val wasMinimized = asking.minimized
            when (outcome) {
                is AskOutcome.Success -> {
                    circleState = CircleState.Result(shot, crop, rect, outcome.response, minimized = wasMinimized)
                    // Pre-warm TTS with the detected locale so it's ready before the user taps
                    val resp = outcome.response
                    val originalText = resp.original ?: ""
                    speaker.prepareLocale(localeForShown(false, "", null)) // English warm-up
                    if (!originalText.isBlank()) {
                        speaker.prepareLocale(localeForShown(true, originalText, resp.language))
                    }
                    if (wasMinimized) {
                        // Update the pill text — pill window already up; Compose re-reads circleState
                    }
                }
                is AskOutcome.Failure.SessionExpired -> {
                    onCircleClose()
                    SessionManager.notifySessionExpired()
                }
                is AskOutcome.Failure.RateLimited  ->
                    circleState = CircleState.Failed(shot, crop, rect, AskFailureKind.RateLimited, minimized = wasMinimized)
                is AskOutcome.Failure.NoNetwork    ->
                    circleState = CircleState.Failed(shot, crop, rect, AskFailureKind.NoNetwork, minimized = wasMinimized)
                is AskOutcome.Failure.ServerWaking ->
                    circleState = CircleState.Failed(shot, crop, rect, AskFailureKind.ServerWaking, minimized = wasMinimized)
                is AskOutcome.Failure.UpstreamError ->
                    circleState = CircleState.Failed(shot, crop, rect, AskFailureKind.UpstreamError, minimized = wasMinimized)
            }
        }
    }

    // ── Follow-up: send new question ──────────────────────────────────────────

    internal fun startFollowUp(question: String) {
        if (!canSendFollowUp(question, false, false)) return
        val cs = circleState as? CircleState.Result ?: return
        if (cs.chat.inFlight || cs.chat.cooldownActive) return
        circleState = cs.copy(chat = cs.chat.copy(
            thread   = cs.chat.thread + ChatItem.UserMsg(question) + ChatItem.Thinking,
            inFlight = true,
        ))
        launchFollowUpJob(question)
    }

    // ── Follow-up: retry after error ──────────────────────────────────────────

    internal fun retryFollowUp(question: String) {
        val cs = circleState as? CircleState.Result ?: return
        if (cs.chat.inFlight || cs.chat.cooldownActive) return
        circleState = cs.copy(chat = cs.chat.copy(
            thread   = cs.chat.thread.dropLast(1) + ChatItem.Thinking,
            inFlight = true,
        ))
        launchFollowUpJob(question)
    }

    private fun launchFollowUpJob(question: String) {
        val cs0 = circleState as? CircleState.Result ?: return
        val gen = ++followUpGen
        val ctx = FollowUpContext(
            original = cs0.response.original ?: "",
            english  = cs0.response.english  ?: cs0.response.reply,
            meaning  = cs0.response.meaning  ?: "",
            language = cs0.response.language ?: "",
        )
        followUpJob?.cancel()
        followUpJob = serviceScope.launch {
            val history = buildFollowUpHistory(
                (circleState as? CircleState.Result)?.chat?.thread ?: emptyList()
            )
            launchChatJob(
                question          = question,
                context           = ctx,
                history           = history,
                getChat           = { (circleState as? CircleState.Result)?.chat },
                isGenCurrent      = { gen == followUpGen },
                onCancelCleanup   = { cs ->
                    val r = circleState as? CircleState.Result
                    if (r != null && gen == followUpGen)
                        circleState = r.copy(chat = applyStop(cs))
                },
                onCooldownExpired = {
                    serviceScope.launch {
                        kotlinx.coroutines.delay(3000L)
                        val cs2 = circleState as? CircleState.Result ?: return@launch
                        if (gen == followUpGen)
                            circleState = cs2.copy(chat = cs2.chat.copy(cooldownActive = false))
                    }
                },
                applyResult       = { newChat ->
                    val cs = circleState as? CircleState.Result ?: return@launchChatJob
                    circleState = cs.copy(chat = newChat)
                },
                onSessionExpired  = { onCircleClose(); SessionManager.notifySessionExpired() },
            )
        }
    }

    // ── Home chat: send ───────────────────────────────────────────────────────

    internal fun startHomeChat(question: String) {
        if (!canSendFollowUp(question, homeChat.inFlight, homeChat.cooldownActive)) return
        // Assign a chat id on the first message
        val chatId = homeChat.chatId ?: java.util.UUID.randomUUID().toString()
        homeChat = homeChat.copy(
            thread   = homeChat.thread + ChatItem.UserMsg(question) + ChatItem.Thinking,
            inFlight = true,
            chatId   = chatId,
        )
        // Save immediately so the chat survives even if the reply fails
        val snapId     = chatId
        val snapThread = homeChat.thread
        serviceScope.launch { historyStore.saveThread(snapId, snapThread, System.currentTimeMillis()) }
        launchHomeChatJob(question)
    }

    internal fun retryHomeChat(question: String) {
        if (homeChat.inFlight || homeChat.cooldownActive) return
        homeChat = homeChat.copy(
            thread   = homeChat.thread.dropLast(1) + ChatItem.Thinking,
            inFlight = true,
        )
        launchHomeChatJob(question)
    }

    internal fun stopHomeChat() {
        ++homeChatGen
        homeChatJob?.cancel()
        homeChatJob = null
        homeChat = applyStop(homeChat)
    }

    internal fun stopFollowUp() {
        ++followUpGen
        followUpJob?.cancel()
        followUpJob = null
        val cs = circleState as? CircleState.Result ?: return
        circleState = cs.copy(chat = applyStop(cs.chat))
    }

    internal fun regenerateHomeChat() {
        val (newState, question) = prepareRegenerate(homeChat) ?: return
        homeChat = newState
        launchHomeChatJob(question)
    }

    internal fun regenerateFollowUp() {
        val cs = circleState as? CircleState.Result ?: return
        val (newState, question) = prepareRegenerate(cs.chat) ?: return
        circleState = cs.copy(chat = newState)
        launchFollowUpJob(question)
    }

    internal fun rateHomeChat(ttsId: Int, r: Rating) {
        homeChat = homeChat.copy(thread = applyRating(homeChat.thread, ttsId, r))
    }

    internal fun rateFollowUp(ttsId: Int, r: Rating) {
        val cs = circleState as? CircleState.Result ?: return
        circleState = cs.copy(chat = cs.chat.copy(thread = applyRating(cs.chat.thread, ttsId, r)))
    }

    internal fun editHomeChat(newText: String) {
        val firstMsgEdit = homeChat.thread.filterIsInstance<ChatItem.UserMsg>().size == 1
        val (newState, question) = prepareEdit(homeChat, newText) ?: return
        val chatId = homeChat.chatId ?: java.util.UUID.randomUUID().toString()
        homeChat = newState.copy(chatId = chatId)
        val snapId     = chatId
        val snapThread = homeChat.thread
        if (firstMsgEdit) titleAttempts.remove(chatId)  // allow regeneration after edit
        serviceScope.launch {
            historyStore.saveThread(snapId, snapThread, System.currentTimeMillis(), resetTitleGenerated = firstMsgEdit)
        }
        launchHomeChatJob(question)
    }

    internal fun renameHomeChat(id: String, title: String) {
        serviceScope.launch { historyStore.rename(id, title) }
    }

    private val titleAttempts = mutableMapOf<String, Int>()  // chatId → attempt count

    /**
     * Fire-and-forget title generation.
     * Guards: session-wide 429 disable, titleManual, titleGenerated, stale chat,
     * max 2 attempts, requires at least 1 user + 1 assistant message.
     */
    private fun maybeGenerateTitle(id: String, chat: ChatState) {
        if (titleGenDisabledForSession) return
        val existing = historyStore.chats.value.find { it.id == id }
        if (existing?.titleManual == true || existing?.titleGenerated == true) return
        val attempts = titleAttempts.getOrDefault(id, 0)
        if (attempts >= 2) return
        // Need at least first user message and first assistant reply
        val firstUser = chat.thread.filterIsInstance<ChatItem.UserMsg>().firstOrNull() ?: return
        val firstAsst = chat.thread.filterIsInstance<ChatItem.AssistantMsg>().firstOrNull() ?: return
        titleAttempts[id] = attempts + 1
        serviceScope.launch {
            val outcome = titleRepository.generateTitle(firstUser.text, firstAsst.text)
            when (outcome) {
                is TitleOutcome.Success -> {
                    // Stale-result guard: only apply if chat still exists and not manually renamed
                    val current = historyStore.chats.value.find { it.id == id }
                    if (current != null && !current.titleManual) {
                        historyStore.applyGeneratedTitle(id, outcome.title)
                    }
                }
                is TitleOutcome.Failure.RateLimited -> titleGenDisabledForSession = true
                is TitleOutcome.Failure.Skipped     -> { /* will retry up to max 2 */ }
            }
        }
    }

    internal fun editFollowUp(newText: String) {
        val cs = circleState as? CircleState.Result ?: return
        val (newState, question) = prepareEdit(cs.chat, newText) ?: return
        circleState = cs.copy(chat = newState)
        launchFollowUpJob(question)
    }

    /** Cancel any in-flight request and reset homeChat to [state]. */
    private fun resetHomeChat(state: ChatState = ChatState()) {
        homeChatJob?.cancel()
        homeChatJob = null
        ++homeChatGen
        speaker.stop()
        homeChat = state
    }

    internal fun startNewHomeChat() {
        resetHomeChat()
    }

    internal fun loadHomeChat(saved: SavedChat) {
        val newState = ChatState(
            thread   = toThread(saved) { nextTtsId++ },
            inFlight = false,
            chatId   = saved.id,
        )
        resetHomeChat(newState)
    }

    internal fun deleteHomeChat(id: String) {
        if (homeChat.chatId == id) resetHomeChat()
        serviceScope.launch { historyStore.delete(id) }
    }

    private fun launchHomeChatJob(question: String) {
        val gen = ++homeChatGen
        homeChatJob?.cancel()
        homeChatJob = serviceScope.launch {
            val history = buildFollowUpHistory(homeChat.thread)
            launchChatJob(
                question          = question,
                context           = null,   // plain-chat mode — no context field sent
                history           = history,
                getChat           = { homeChat },
                isGenCurrent      = { gen == homeChatGen },
                onCancelCleanup   = { cs ->
                    if (gen == homeChatGen)
                        homeChat = applyStop(cs)
                },
                onCooldownExpired = {
                    serviceScope.launch {
                        kotlinx.coroutines.delay(3000L)
                        if (gen == homeChatGen)
                            homeChat = homeChat.copy(cooldownActive = false)
                    }
                },
                applyResult = { newChat ->
                    homeChat = newChat
                    // Save after a successful assistant reply (home chat only)
                    val id = newChat.chatId ?: return@launchChatJob
                    if (newChat.thread.lastOrNull() is ChatItem.AssistantMsg) {
                        val snapId     = id
                        val snapThread = newChat.thread
                        serviceScope.launch {
                            historyStore.saveThread(snapId, snapThread, System.currentTimeMillis())
                        }
                        // AI title generation: only after first reply, when no title yet
                        maybeGenerateTitle(id, newChat)
                    }
                },
                onSessionExpired  = { closeChat(); SessionManager.notifySessionExpired() },
            )
        }
    }

    // ── Shared chat job runner (result-sheet and home chat) ───────────────────

    private suspend fun launchChatJob(
        question:          String,
        context:           FollowUpContext?,
        history:           List<FollowUpHistoryItem>,
        getChat:           () -> ChatState?,
        isGenCurrent:      () -> Boolean,
        onCancelCleanup:   (ChatState) -> Unit,
        onCooldownExpired: () -> Unit,
        applyResult:       (ChatState) -> Unit,
        onSessionExpired:  () -> Unit,
    ) {
        val outcome = try {
            followUpRepository.followUp(question, context, history)
        } catch (e: kotlinx.coroutines.CancellationException) {
            val cs = getChat()
            if (cs != null && isGenCurrent()) onCancelCleanup(cs)
            throw e
        }

        if (!isGenCurrent()) return
        val cs = getChat() ?: return

        val newChat = applyFollowUpOutcome(
            chat              = cs,
            outcome           = outcome,
            question          = question,
            ttsIdSupplier     = { nextTtsId++ },
            onCooldownExpired = onCooldownExpired,
        )
        if (newChat == null) {
            onSessionExpired()
        } else {
            applyResult(newChat)
        }
    }

    private fun onCircleClose() {
        speaker.stop()
        followUpJob?.cancel()
        followUpJob = null
        val prevJob   = askJob
        val prevState = circleState
        askJob = null
        circleState = CircleState.Idle
        removePillView()

        when (prevState) {
            is CircleState.Selecting -> prevState.shot.recycle()
            is CircleState.Cropped,
            is CircleState.Asking,
            is CircleState.Result,
            is CircleState.Failed -> {
                if (prevJob != null && prevJob.isActive) {
                    // encodeImage(crop) may still be running in Dispatchers.Default;
                    // recycling now would crash it. Wait for the job to finish first.
                    prevJob.invokeOnCompletion {
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            recyclePair(prevState)
                        }
                    }
                    prevJob.cancel()
                } else {
                    recyclePair(prevState)
                }
            }
            is CircleState.Idle -> {}
        }
    }

    private fun recyclePair(cs: CircleState) {
        val (shot, crop) = when (cs) {
            is CircleState.Cropped -> Pair(cs.shot, cs.crop)
            is CircleState.Asking  -> Pair(cs.shot, cs.crop)
            is CircleState.Result  -> Pair(cs.shot, cs.crop)
            is CircleState.Failed  -> Pair(cs.shot, cs.crop)
            else                   -> return
        }
        if (crop !== shot) crop.recycle()
        shot.recycle()
    }

    private suspend fun captureScreen() {
        // Block new capture if a session already exists (Asking/Result/Failed)
        if (circleState !is CircleState.Idle) return
        // Single-capture guard: a double-tap should not open two consent dialogs
        // or queue a second capture behind the first.
        if (!captureMutex.tryLock()) return
        var windowsHidden = false
        try {
            // Hide the chat overlay before showing the consent dialog so the
            // system dialog is not obscured by the overlay window.
            hideChatForCapture()
            windowsHidden = true

            if (!captureManager.isActive) {
                // 90-second timeout in case the dialog is abandoned without delivering
                // a result (e.g., process restart of the dialog host).
                val granted = withTimeoutOrNull(90_000L) { requestConsent() } ?: false
                if (!granted) {
                    showCaptureNotice(captureResultToNotice(CaptureResult.Denied)!!)
                    return
                }
            }

            val result = captureManager.grabFrame(
                hideWindows = { /* already hidden */ },
                showWindows = { /* deferred — restore after state is set */ },
            )

            captureResultToNotice(result)?.let { showCaptureNotice(it) }
            if (result is CaptureResult.Success) {
                circleState = CircleState.Selecting(result.bitmap)
                delay(32L)   // two frames so Compose sees Selecting before the chat un-hides
                windowsHidden = false
                showChatAfterCapture()
            }
        } finally {
            // Restore chat and release the lock on every exit path, including
            // CancellationException (e.g., service destroyed mid-capture).
            if (windowsHidden) showChatAfterCapture()
            captureMutex.unlock()
        }
    }

    private fun openChat() {
        if (chatView != null || !::floatingView.isInitialized) return
        if (chatOpenJob?.isActive == true) return  // debounce: ignore second tap during open animation
        val (newPhase, effect) = reducePhase(phaseFromCircleState(), PhaseEvent.BubbleTap)
        when (effect) {
            PhaseEffect.OpenOverlay -> {
                // Reopen a minimized session
                syncCircleState(newPhase)
                removePillView()
                bubbleHidden = true
                chatOpenJob = serviceScope.launch {
                    delay(190)
                    hideBubble()
                    addChatView()
                }
            }
            else -> {
                // Session not minimized or Idle — normal open (Idle triggers captureScreen)
                bubbleHidden = true
                chatOpenJob = serviceScope.launch {
                    delay(190)
                    hideBubble()
                    addChatView()
                }
            }
        }
    }

    private fun addChatView() {
        if (chatView != null) return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val owner = ComposeOwner().apply { init() }
        val chatParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // Focusable (no NOT_FOCUSABLE flag) so the text field can take input
            // and the keyboard opens; ADJUST_RESIZE lifts the input bar above it.
            // LAYOUT_IN_SCREEN + NO_LIMITS let the window lay out BEHIND the
            // status bar and down to the nav bar — the frost covers everything.
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        )
        chatParams.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE // no-op: insets fitting is off; Compose lifts the UI via imePadding
        // Overlays avoid the system bars by default on API 30+ — opt out so the
        // frost runs edge-to-edge, behind the status bar and down to the nav bar.
        if (Build.VERSION.SDK_INT >= 30) chatParams.fitInsetsTypes = 0
        // Render behind display cutouts so the selection canvas covers every pixel
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            chatParams.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            chatParams.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        chatLayoutParams = chatParams
        val composeView = ComposeView(this).apply {
            owner.attachToView(this)
            setContent {
                DozzieTheme {
                    // Starts hidden so the entrance animations actually play
                    // after the window is attached, then the service flips it.
                    DozzieChatOverlay(
                        petId              = petId,
                        visible            = chatVisible,
                        onClose            = { closeChat() },
                        onMicGranted       = { upgradeForegroundForMic() },
                        onCircle           = { serviceScope.launch { captureScreen() } },
                        circleState        = circleState,
                        onCircleDone       = { rect -> onCircleDone(rect) },
                        onCircleRedraw     = { onCircleRedraw() },
                        onCircleClose      = { onCircleClose() },
                        onAskConfirm       = { onAskConfirm() },
                        onAskCancel        = { onAskCancel() },
                        onMinimize         = { onMinimize() },
                        onRetry            = { onRetry() },
                        captureNotice      = captureNotice,
                        speaker            = speaker,
                        onSendFollowUp     = { q -> startFollowUp(q) },
                        onRetryFollowUp    = { q -> retryFollowUp(q) },
                        onStopFollowUp     = { stopFollowUp() },
                        onRegenFollowUp    = { regenerateFollowUp() },
                        onRateFollowUp     = { ttsId, r -> rateFollowUp(ttsId, r) },
                        onEditFollowUp     = { text -> editFollowUp(text) },
                        homeChatThread     = homeChat.thread,
                        homeChatChatId     = homeChat.chatId,
                        homeChatInFlight   = homeChat.inFlight,
                        homeChatCooldown   = homeChat.cooldownActive,
                        onSendHomeChat     = { q -> startHomeChat(q) },
                        onRetryHomeChat    = { q -> retryHomeChat(q) },
                        onStopHomeChat     = { stopHomeChat() },
                        onRegenHomeChat    = { regenerateHomeChat() },
                        onRateHomeChat     = { ttsId, r -> rateHomeChat(ttsId, r) },
                        onEditHomeChat     = { text -> editHomeChat(text) },
                        savedChats         = savedChats,
                        onNewHomeChat      = { startNewHomeChat() },
                        onLoadHomeChat     = { saved -> loadHomeChat(saved) },
                        onDeleteHomeChat   = { id -> deleteHomeChat(id) },
                        onRenameHomeChat   = { id, title -> renameHomeChat(id, title) },
                    )
                }
            }
        }
        val view = android.widget.FrameLayout(this).also {
            it.addView(composeView)
            owner.attachToView(it)   // root view the WindowManager holds must also carry the owners
        }
        // Back key: Selecting = cancel; Asking/Result/Failed = minimize
        view.setOnKeyListener { _, keyCode, event ->
            if (keyCode == android.view.KeyEvent.KEYCODE_BACK &&
                event.action == android.view.KeyEvent.ACTION_UP &&
                circleState !is CircleState.Idle
            ) {
                when (circleState) {
                    is CircleState.Selecting -> onCircleClose()
                    else -> onMinimize()
                }
                true
            } else false
        }
        // API 33+: predictive-back system also sends OnBackInvoked for overlay windows
        if (Build.VERSION.SDK_INT >= 33) {
            view.addOnAttachStateChangeListener(object : android.view.View.OnAttachStateChangeListener {
                private var registered = false
                @Suppress("NewApi")
                override fun onViewAttachedToWindow(v: android.view.View) {
                    if (registered) return
                    registered = true
                    v.findOnBackInvokedDispatcher()?.registerOnBackInvokedCallback(
                        android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                    ) {
                        when (circleState) {
                            is CircleState.Idle -> {}
                            is CircleState.Selecting -> onCircleClose()
                            else -> onMinimize()
                        }
                    }
                }
                override fun onViewDetachedFromWindow(v: android.view.View) {}
            })
        }
        chatOwner = owner
        chatView  = view
        wm.addView(view, chatParams)
        owner.resume()
        // Flip visible on the next frame so AnimatedVisibility plays its entrance
        serviceScope.launch {
            delay(50)
            chatVisible = true
        }
    }

    private fun closeChat() {
        if (chatView == null || !chatVisible) return
        chatOpenJob?.cancel()
        chatOpenJob = null
        chatVisible = false
        // Cancel home chat immediately so the job can't deliver a late result
        homeChatJob?.cancel()
        homeChatJob = null
        ++homeChatGen  // invalidate any in-flight cooldown timers
        speaker.stop()
        serviceScope.launch {
            delay(260)          // let the exit animations play
            homeChat = ChatState()   // clear after fade so greeting doesn't flash back in
            removeChatView()
            showBubble()
            bubbleHidden = false
        }
    }

    private fun removeChatView() {
        chatView?.let { view ->
            if (::windowManager.isInitialized) {
                try { windowManager.removeView(view) } catch (_: Exception) { /* not attached */ }
            }
        }
        chatView = null
        chatLayoutParams = null
        chatOwner?.destroy()
        chatOwner = null
        chatVisible = false
    }
}

// ── Long-press menu zone: the two pills SCATTER out of the bubble ────────────
// Each pill starts at the bubble's centre — small, tilted, stacked — then flies
// out to its slot with a springy overshoot, spinning as it travels. Like cards
// tossed out of a hand: staggered, spinning, settling with a slight tilt.

private data class ScatterSpec(
    val startX: Float,        // dp offset from the bubble's centre (mirror of its slot)
    val settleRot: Float,     // resting tilt in degrees
    val startRot: Float,      // tilt at launch
    val delayMs: Long,        // stagger
)

@Composable
private fun MenuZone(
    menuAbove: Boolean,
    onDismiss: () -> Unit,
    onOpenApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp),
    ) {
        // Distance from the bubble's centre to the zone's centre
        val startY = if (menuAbove) 112f else -112f

        val specs = listOf(
            ScatterSpec(startX =  31f, settleRot = -6f, startRot = -38f, delayMs = 0L),
            ScatterSpec(startX = -31f, settleRot =  6f, startRot =  38f, delayMs = 70L),
        )

        specs.forEachIndexed { i, spec ->
            val tx  = remember { Animatable(spec.startX) }
            val ty  = remember { Animatable(startY) }
            val rot = remember { Animatable(spec.startRot) }
            val sc  = remember { Animatable(0.2f) }

            LaunchedEffect(Unit) {
                delay(spec.delayMs)
                tx.snapTo(spec.startX)
                ty.snapTo(startY)
                rot.snapTo(spec.startRot)
                sc.snapTo(0.2f)
                coroutineScope {
                    launch { tx.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 380f)) }
                    launch { ty.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 380f)) }
                    launch { rot.animateTo(spec.settleRot, spring(dampingRatio = 0.55f, stiffness = 320f)) }
                    sc.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 340f))
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(x = if (i == 0) (-31).dp else 31.dp)
                    .size(48.dp)
                    .graphicsLayer {
                        translationX = tx.value.dp.toPx()
                        translationY = ty.value.dp.toPx()
                        rotationZ    = rot.value
                        scaleX       = sc.value
                        scaleY       = sc.value
                    }
                    .shadow(8.dp, CircleShape, ambientColor = Color(0x26000000), spotColor = Color(0x33000000))
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, Color(0x1A2E3642), CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null,
                    ) { if (i == 0) onDismiss() else onOpenApp() },
                contentAlignment = Alignment.Center,
            ) {
                if (i == 0) {
                    Icon(
                        imageVector        = Icons.Filled.Close,
                        contentDescription = "Dismiss bubble",
                        tint               = KoalaDark,
                        modifier           = Modifier.size(20.dp),
                    )
                } else {
                    Image(
                        painter            = painterResource(R.drawable.app_logo),
                        contentDescription = "Open Dozzie",
                        modifier           = Modifier.size(width = 34.dp, height = 24.dp),
                        contentScale       = ContentScale.Fit,
                    )
                }
            }
        }
    }
}

// ── Minimal Compose lifecycle host (no Activity needed) ───────────────────────
private class ComposeOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val controller = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle = lifecycleRegistry
    override val viewModelStore: ViewModelStore = store
    override val savedStateRegistry: SavedStateRegistry = controller.savedStateRegistry

    fun init() {
        controller.performAttach()
        controller.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
    }

    fun attachToView(view: android.view.View) {
        view.setViewTreeLifecycleOwner(this)
        view.setViewTreeViewModelStoreOwner(this)
        view.setViewTreeSavedStateRegistryOwner(this)
    }

    fun resume() {
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
    }

    fun destroy() {
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        store.clear()
    }
}
