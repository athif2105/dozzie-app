package com.athif.dozzie

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import com.athif.dozzie.ui.theme.CardBorder
import com.athif.dozzie.ui.theme.Fredoka
import com.athif.dozzie.ui.theme.GreenText
import com.athif.dozzie.ui.theme.KoalaCream
import com.athif.dozzie.ui.theme.KoalaDark
import com.athif.dozzie.ui.theme.KoalaGrey
import com.athif.dozzie.ui.theme.MutedText
import com.athif.dozzie.ui.theme.Nunito
import com.athif.dozzie.ui.theme.SoftGrey
import kotlinx.coroutines.launch

// Destructive-action colour — a muted brick red, warmer than a system red
private val DangerText = Color(0xFFB4574A)

/**
 * Settings hub. Sections are ordered so future work slots in without reshuffling:
 * Account → My Dozzie → Companion (becomes Dozzie Chat) → Bedtime → Motion → About.
 * Sleep window is live and editable; Motion is informational until its override ships.
 */
@Composable
fun SettingsScreen(navController: NavController) {
    val context        = LocalContext.current
    val scope          = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val view           = LocalView.current

    val petId         by AppPreferences.selectedPet(context).collectAsState(initial = "")
    val email         by AppPreferences.email(context).collectAsState(initial = "")
    val bubbleEnabled by AppPreferences.bubbleEnabled(context).collectAsState(initial = false)
    val bubbleSize    by AppPreferences.bubbleSizeDp(context).collectAsState(initial = 160)
    val bubbleOn      by rememberUpdatedState(bubbleEnabled)
    val bedStart      by AppPreferences.bedtimeStart(context).collectAsState(initial = Bedtime.DEFAULT_START_MIN)
    val bedEnd        by AppPreferences.bedtimeEnd(context).collectAsState(initial = Bedtime.DEFAULT_END_MIN)
    val bedStartNow   by rememberUpdatedState(bedStart)
    val bedEndNow     by rememberUpdatedState(bedEnd)

    var overlayGranted by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var showSignOut    by remember { mutableStateOf(false) }
    var showDelete     by remember { mutableStateOf(false) }
    var showSizeDialog by remember { mutableStateOf(false) }
    var showLicenses   by remember { mutableStateOf(false) }
    val currentName    = petName(petId)

    // Android 13+ runtime notification permission — requested whenever the floating
    // pet is turned on so its foreground-service notification shows.
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    fun requestNotifPermissionIfMissing() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // ── Sleep-window editor ──────────────────────────────────────────────────
    var showSleepEditor by remember { mutableStateOf(false) }
    var pickerOpen      by remember { mutableStateOf(false) }
    var pickerIsStart   by remember { mutableStateOf(true) }
    var draftStart      by remember { mutableIntStateOf(Bedtime.DEFAULT_START_MIN) }
    var draftEnd        by remember { mutableIntStateOf(Bedtime.DEFAULT_END_MIN) }

    fun openSleepEditor() {
        draftStart      = bedStart
        draftEnd        = bedEnd
        pickerOpen      = false
        showSleepEditor = true
    }

    fun saveSleepWindow() {
        // App-scoped write so the window is stored even if the screen closes right away
        AppPreferences.setBedtimeWindowInBackground(context, draftStart, draftEnd)
        pickerOpen      = false
        showSleepEditor = false
    }

    BackHandler(enabled = showSleepEditor) {
        if (pickerOpen) pickerOpen = false else showSleepEditor = false
    }

    fun startBubble() {
        context.startForegroundService(
            Intent(context, FloatingKoalaService::class.java)
                .putExtra(FloatingKoalaService.EXTRA_PET_ID, petId),
        )
    }

    fun openOverlaySettings() {
        context.startActivity(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            ),
        )
    }

    fun setBubble(on: Boolean) {
        scope.launch {
            AppPreferences.setBubbleEnabled(context, on)
            if (on) {
                if (Settings.canDrawOverlays(context)) {
                    requestNotifPermissionIfMissing()
                    startBubble()
                } else openOverlaySettings()
            } else {
                context.stopService(Intent(context, FloatingKoalaService::class.java))
            }
        }
    }

    fun deleteEverything() {
        scope.launch {
            context.stopService(Intent(context, FloatingKoalaService::class.java))
            // One atomic wipe: pet, mood, rest, login, onboarding — everything.
            // The user lands back on fresh onboarding (right-to-erasure compliance).
            AppPreferences.deleteAll(context)
            navController.navigate(Routes.MEET_DOZZIE) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    fun chooseBubbleSize(dp: Int) {
        showSizeDialog = false
        AppPreferences.setBubbleSizeDpInBackground(context, dp)
        // Poke a running service so the live bubble resizes immediately
        if (bubbleEnabled && overlayGranted) {
            context.startService(
                Intent(context, FloatingKoalaService::class.java)
                    .putExtra(FloatingKoalaService.EXTRA_PET_ID, petId),
            )
        }
    }

    fun signOut() {
        scope.launch {
            SessionManager.performSignOut(context)
            navController.navigate(Routes.AUTH) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    // Refresh the permission status whenever we come back from system settings,
    // and bring the pet out if the switch is on and permission was just granted.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = Settings.canDrawOverlays(context)
                overlayGranted = granted
                if (bubbleOn && granted) startBubble()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Settings is always a light surface, so status-bar icons stay dark while here
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.let { WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = true }
        onDispose {
            val night = Bedtime.isNow(bedStartNow, bedEndNow)
            window?.let { WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = !night }
        }
    }

    // Light grey canvas — SoftGrey (#EEF0F3) so the white cards read softly against it
    Box(Modifier.fillMaxSize().background(SoftGrey)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // Status-bar padding stays OUTSIDE the scroll (content starts below the clock);
                // the nav-bar inset is NOT consumed here, so the scroll viewport runs to the
                // physical bottom edge — content is clipped by the screen, not mid-air.
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                CircleIconButton(onClick = { navController.popBackStack() }) {
                    Icon(
                        imageVector        = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint               = KoalaDark,
                        modifier           = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Text(
                    text       = "Settings",
                    fontFamily = Fredoka,
                    fontWeight = FontWeight.SemiBold,
                    fontSize   = 30.sp,
                    color      = KoalaDark,
                )
            }

            Spacer(Modifier.height(26.dp))

            // ── Account ──────────────────────────────────────────────────────
            SectionLabel("Account")
            SettingsCard {
                SettingsRow(
                    title    = "Signed in",
                    subtitle = email.ifEmpty { null },
                    trailing = { RowMeta("Google") },
                )
                RowDivider()
                SettingsRow(
                    title      = "Sign out",
                    titleColor = DangerText,
                    onClick    = { showSignOut = true },
                )
                RowDivider()
                SettingsRow(
                    title      = "Delete account & data",
                    titleColor = DangerText,
                    onClick    = { showDelete = true },
                )
            }

            // ── My Dozzie ────────────────────────────────────────────────────
            SectionLabel("My Dozzie")
            SettingsCard {
                SettingsRow(
                    leading  = { PetFace(petId, 38.dp) },
                    title    = currentName,
                    trailing = { RowMeta("Tap to change") },
                    onClick  = {
                        navController.navigate("${Routes.CHOOSE_DOZZIE}?from=settings")
                    },
                )
            }

            // ── Companion ────────────────────────────────────────────────────
            SectionLabel("Companion")
            SettingsCard {
                SettingsRow(
                    title    = "Floating pet",
                    // No subtitle when the pet is off — the switch alone says it
                    subtitle = if (bubbleEnabled) "Visible over other apps" else null,
                    trailing = {
                        DozzieSwitch(checked = bubbleEnabled, onCheckedChange = { setBubble(it) })
                    },
                )
                RowDivider()
                SettingsRow(
                    title    = "Overlay permission",
                    // "Granted" lives on the right now; the subtitle only shows the ask
                    subtitle = if (overlayGranted) null else "Not granted — tap to allow",
                    trailing = {
                        if (overlayGranted) {
                            RowMeta("Granted", GreenText)
                        } else {
                            Text(
                                text       = "Allow",
                                fontFamily = Nunito,
                                fontWeight = FontWeight.Bold,
                                fontSize   = 13.sp,
                                color      = KoalaDark,
                            )
                        }
                    },
                    onClick  = { openOverlaySettings() },
                )
                RowDivider()
                SettingsRow(
                    title    = "Bubble size",
                    subtitle = "How big the floating pet is",
                    trailing = { RowMeta("$bubbleSize dp") },
                    onClick  = { showSizeDialog = true },
                )
                RowDivider()
                SettingsRow(
                    title    = "Dozzie Chat",
                    subtitle = "Talk with your pet — coming soon",
                    enabled  = false,
                    trailing = { SoonPill() },
                )
            }

            // ── Bedtime ──────────────────────────────────────────────────────
            SectionLabel("Bedtime")
            SettingsCard {
                SettingsRow(
                    title    = "Sleep window",
                    subtitle = "${Bedtime.format(bedStart)} – ${Bedtime.format(bedEnd)} · every night",
                    trailing = { Chevron() },
                    onClick  = { openSleepEditor() },
                )
            }

            // ── Motion & sound (both rows are placeholders for the next pass) ─
            SectionLabel("Motion & sound")
            SettingsCard {
                SettingsRow(
                    title    = "Reduce motion",
                    subtitle = "Follows your device setting",
                    enabled  = false,
                    trailing = { SoonPill() },
                )
                RowDivider()
                SettingsRow(
                    title    = "Sound & haptics",
                    subtitle = "Control game sounds and vibration",
                    enabled  = false,
                    trailing = { SoonPill() },
                )
            }

            // ── About ────────────────────────────────────────────────────────
            SectionLabel("About")
            SettingsCard {
                SettingsRow(
                    title    = "Version",
                    subtitle = "Dozzie for Android",
                    trailing = {
                        Text(
                            text       = BuildConfig.VERSION_NAME,
                            fontFamily = Nunito,
                            fontWeight = FontWeight.Bold,
                            fontSize   = 13.sp,
                            color      = KoalaGrey,
                        )
                    },
                )
                RowDivider()
                SettingsRow(
                    title    = "Privacy policy",
                    trailing = { Chevron() },
                    onClick  = { AppLinks.openUrl(context, AppLinks.PRIVACY_POLICY) },
                )
                RowDivider()
                SettingsRow(
                    title    = "Terms of service",
                    trailing = { Chevron() },
                    onClick  = { AppLinks.openUrl(context, AppLinks.TERMS) },
                )
                RowDivider()
                SettingsRow(
                    title    = "Report a problem",
                    subtitle = "Tell us what went wrong",
                    trailing = { Chevron() },
                    onClick  = { AppLinks.openSupportMail(context, "Dozzie Android") },
                )
                RowDivider()
                SettingsRow(
                    title    = "Open-source licenses",
                    trailing = { Chevron() },
                    onClick  = { showLicenses = true },
                )
            }

            Spacer(Modifier.height(28.dp))
            Text(
                text       = "Your pet and progress stay on this device.",
                fontFamily = Nunito,
                fontSize   = 12.sp,
                color      = KoalaGrey,
                textAlign  = TextAlign.Center,
                modifier   = Modifier.fillMaxWidth(),
            )
            // Clears the gesture-navigation area when scrolled fully to the bottom
            Spacer(Modifier.navigationBarsPadding().height(32.dp))
        }

        // ── Sign-out confirmation ────────────────────────────────────────────
        if (showSignOut) Scrim { showSignOut = false }
        AnimatedVisibility(
            visible  = showSignOut,
            enter    = scaleIn(initialScale = 0.85f, animationSpec = tween(200)) + fadeIn(tween(180)),
            exit     = scaleOut(targetScale = 0.85f, animationSpec = tween(160)) + fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 28.dp),
        ) {
            SignOutCard(
                onCancel  = { showSignOut = false },
                onConfirm = { showSignOut = false; signOut() },
            )
        }

        // ── Sleep window editor ──────────────────────────────────────────────
        if (showSleepEditor) {
            Scrim { if (pickerOpen) pickerOpen = false else showSleepEditor = false }
        }
        AnimatedVisibility(
            visible  = showSleepEditor,
            enter    = scaleIn(initialScale = 0.85f, animationSpec = tween(200)) + fadeIn(tween(180)),
            exit     = scaleOut(targetScale = 0.85f, animationSpec = tween(160)) + fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
        ) {
            SleepWindowCard(
                petName     = currentName,
                startMin    = draftStart,
                endMin      = draftEnd,
                onEditStart = { pickerIsStart = true;  pickerOpen = true },
                onEditEnd   = { pickerIsStart = false; pickerOpen = true },
                onCancel    = { showSleepEditor = false },
                onSave      = { saveSleepWindow() },
            )
        }

        // Time picker sits above the editor card
        if (pickerOpen) Scrim { pickerOpen = false }
        AnimatedVisibility(
            visible  = pickerOpen,
            enter    = scaleIn(initialScale = 0.85f, animationSpec = tween(200)) + fadeIn(tween(180)),
            exit     = scaleOut(targetScale = 0.85f, animationSpec = tween(160)) + fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 16.dp),
        ) {
            SleepTimePickerCard(
                title         = if (pickerIsStart) "Bedtime" else "Wake-up time",
                initialMinute = if (pickerIsStart) draftStart else draftEnd,
                onDismiss     = { pickerOpen = false },
                onConfirm     = { minute ->
                    if (pickerIsStart) draftStart = minute else draftEnd = minute
                    pickerOpen = false
                },
            )
        }

        // ── Delete-account confirmation ──────────────────────────────────────
        if (showDelete) Scrim { showDelete = false }
        AnimatedVisibility(
            visible  = showDelete,
            enter    = scaleIn(initialScale = 0.85f, animationSpec = tween(200)) + fadeIn(tween(180)),
            exit     = scaleOut(targetScale = 0.85f, animationSpec = tween(160)) + fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 28.dp),
        ) {
            DeleteCard(
                onCancel  = { showDelete = false },
                onConfirm = { showDelete = false; deleteEverything() },
            )
        }

        // ── Bubble size picker ───────────────────────────────────────────────
        if (showSizeDialog) Scrim { showSizeDialog = false }
        AnimatedVisibility(
            visible  = showSizeDialog,
            enter    = scaleIn(initialScale = 0.85f, animationSpec = tween(200)) + fadeIn(tween(180)),
            exit     = scaleOut(targetScale = 0.85f, animationSpec = tween(160)) + fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 28.dp),
        ) {
            BubbleSizeCard(
                currentDp = bubbleSize,
                onSelect  = { chooseBubbleSize(it) },
                onDismiss = { showSizeDialog = false },
            )
        }

        // ── Open-source licenses ─────────────────────────────────────────────
        if (showLicenses) Scrim { showLicenses = false }
        AnimatedVisibility(
            visible  = showLicenses,
            enter    = scaleIn(initialScale = 0.85f, animationSpec = tween(200)) + fadeIn(tween(180)),
            exit     = scaleOut(targetScale = 0.85f, animationSpec = tween(160)) + fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 16.dp),
        ) {
            LicensesCard(onDismiss = { showLicenses = false })
        }
    }
}

// ── Building blocks ───────────────────────────────────────────────────────────

@Composable
private fun SectionLabel(text: String) {
    Text(
        text          = text.uppercase(),
        fontFamily    = Nunito,
        fontWeight    = FontWeight.ExtraBold,
        fontSize      = 11.sp,
        letterSpacing = 1.2.sp,
        color         = KoalaGrey,
        modifier      = Modifier.padding(start = 6.dp, top = 18.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White),
    ) {
        content()
    }
}

@Composable
private fun SettingsRow(
    leading: (@Composable () -> Unit)? = null,
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null,
    titleColor: Color = KoalaDark,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null && enabled)
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null,
                    ) { onClick() }
                else Modifier,
            )
            .heightIn(min = 68.dp)
            .padding(start = 16.dp, top = 14.dp, end = 20.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text       = title,
                fontFamily = Nunito,
                fontWeight = FontWeight.Bold,
                fontSize   = 15.sp,
                color      = if (enabled) titleColor else titleColor.copy(alpha = 0.55f),
            )
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text       = subtitle,
                    fontFamily = Nunito,
                    fontSize   = 12.5.sp,
                    color      = if (enabled) MutedText else MutedText.copy(alpha = 0.6f),
                    maxLines   = 1,
                    overflow   = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}

@Composable
private fun RowDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp)
            .height(1.dp)
            .background(CardBorder.copy(alpha = 0.55f)),
    )
}

/** Head shot of the active pet — the real head art, no circular backdrop. */
@Composable
private fun PetFace(petId: String, size: androidx.compose.ui.unit.Dp) {
    Box(
        modifier         = Modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        val avatar = Modifier.fillMaxSize()
        when (petId) {
            "otter"    -> OtterHeadAvatar(avatar)
            "capybara" -> CapybaraHeadAvatar(avatar)
            "fox"      -> FoxHeadAvatar(avatar)
            else       -> KoalaHeadAvatar(avatar)
        }
    }
}

@Composable
private fun Chevron() {
    Icon(
        imageVector        = Icons.Filled.ChevronRight,
        contentDescription = null,
        tint               = KoalaGrey,
        modifier           = Modifier.size(20.dp),
    )
}

/** Small bold label shown at the right edge of a settings row. Never wraps. */
@Composable
private fun RowMeta(text: String, color: Color = KoalaGrey) {
    Text(
        text       = text,
        fontFamily = Nunito,
        fontWeight = FontWeight.Bold,
        fontSize   = 13.sp,
        color      = color,
        maxLines   = 1,
    )
}

@Composable
private fun DozzieSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Switch(
        checked         = checked,
        onCheckedChange = onCheckedChange,
        colors          = SwitchDefaults.colors(
            checkedThumbColor   = Color.White,
            checkedTrackColor   = KoalaDark,
            checkedBorderColor  = Color.Transparent,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = Color(0xFFDDE2E8),
            uncheckedBorderColor = Color.Transparent,
        ),
    )
}

@Composable
private fun SoonPill() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(SoftGrey)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text          = "SOON",
            fontFamily    = Nunito,
            fontWeight    = FontWeight.ExtraBold,
            fontSize      = 9.sp,
            letterSpacing = 0.8.sp,
            color         = KoalaGrey,
        )
    }
}

@Composable
private fun Scrim(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .clickable(
                indication        = null,
                interactionSource = remember { MutableInteractionSource() },
            ) { onClick() },
    )
}

@Composable
private fun CircleIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(Color.White)
            .border(1.dp, CardBorder, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication        = null,
            ) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun SignOutCard(onCancel: () -> Unit, onConfirm: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Color.White)
            .padding(horizontal = 22.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text       = "Sign out?",
            fontFamily = Fredoka,
            fontWeight = FontWeight.SemiBold,
            fontSize   = 22.sp,
            color      = KoalaDark,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text       = "Your pet and progress stay on this device. You can sign back in anytime.",
            fontFamily = Nunito,
            fontSize   = 14.sp,
            lineHeight = 20.sp,
            color      = MutedText,
            textAlign  = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DialogPill(
                text    = "Cancel",
                primary = false,
                onClick = onCancel,
                modifier = Modifier.weight(1f),
            )
            DialogPill(
                text    = "Sign out",
                primary = true,
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SleepWindowCard(
    petName: String,
    startMin: Int,
    endMin: Int,
    onEditStart: () -> Unit,
    onEditEnd: () -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    val length   = Bedtime.windowLengthMin(startMin, endMin)
    val tooShort = length < Bedtime.MIN_SLEEP_MIN

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Color.White)
            .padding(horizontal = 22.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text       = "$petName's sleep window",
            fontFamily = Fredoka,
            fontWeight = FontWeight.SemiBold,
            fontSize   = 22.sp,
            color      = KoalaDark,
        )
        Spacer(Modifier.height(18.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(SoftGrey),
        ) {
            TimeFieldRow(label = "Bedtime", time = Bedtime.format(startMin), onClick = onEditStart)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(1.dp)
                    .background(Color.White),
            )
            TimeFieldRow(label = "Wakes up", time = Bedtime.format(endMin), onClick = onEditEnd)
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = when {
                length == 0 -> "Bedtime and wake-up time can't be the same."
                tooShort    -> "Dozzie needs at least 6 hours of sleep — that window is ${Bedtime.formatLength(length)}."
                else        -> "Dozzie needs at least 6 hours of sleep."
            },
            fontFamily = Nunito,
            fontWeight = if (tooShort) FontWeight.Bold else FontWeight.Normal,
            fontSize   = 12.5.sp,
            lineHeight = 18.sp,
            color      = if (tooShort) DangerText else KoalaGrey,
        )

        Spacer(Modifier.height(20.dp))
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DialogPill(
                text     = "Cancel",
                primary  = false,
                onClick  = onCancel,
                modifier = Modifier.weight(1f),
            )
            DialogPill(
                text     = "Save",
                primary  = true,
                onClick  = onSave,
                modifier = Modifier.weight(1f),
                enabled  = !tooShort,
            )
        }
    }
}

@Composable
private fun TimeFieldRow(label: String, time: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication        = null,
            ) { onClick() }
            .padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text       = label,
            fontFamily = Nunito,
            fontWeight = FontWeight.Bold,
            fontSize   = 14.sp,
            color      = KoalaDark,
            modifier   = Modifier.weight(1f),
        )
        Text(
            text       = time,
            fontFamily = Nunito,
            fontWeight = FontWeight.ExtraBold,
            fontSize   = 15.sp,
            color      = KoalaDark,
        )
        Spacer(Modifier.width(2.dp))
        Chevron()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SleepTimePickerCard(
    title: String,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val state = rememberTimePickerState(
        initialHour   = (initialMinute / 60) % 24,
        initialMinute = initialMinute % 60,
        is24Hour      = false,
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Color.White)
            .padding(horizontal = 12.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text       = title,
            fontFamily = Fredoka,
            fontWeight = FontWeight.SemiBold,
            fontSize   = 20.sp,
            color      = KoalaDark,
        )
        Spacer(Modifier.height(10.dp))
        TimePicker(
            state  = state,
            colors = TimePickerDefaults.colors(
                containerColor                     = Color.White,
                clockDialColor                     = SoftGrey,
                selectorColor                      = KoalaDark,
                timeSelectorSelectedContainerColor = KoalaDark,
                timeSelectorSelectedContentColor   = Color.White,
                periodSelectorSelectedContainerColor = KoalaDark,
                periodSelectorSelectedContentColor   = Color.White,
            ),
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier              = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DialogPill(
                text     = "Cancel",
                primary  = false,
                onClick  = onDismiss,
                modifier = Modifier.weight(1f),
            )
            DialogPill(
                text     = "Set",
                primary  = true,
                onClick  = { onConfirm(state.hour * 60 + state.minute) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DialogPill(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    container: Color? = null,
) {
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(50))
            .background(
                when {
                    container != null  -> container
                    primary && enabled -> KoalaDark
                    else               -> SoftGrey
                }
            )
            .clickable(
                enabled           = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication        = null,
            ) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text       = text,
            fontFamily = Nunito,
            fontWeight = FontWeight.Bold,
            fontSize   = 15.sp,
            color      = when {
                !enabled                          -> KoalaGrey
                container != null || primary      -> Color.White
                else                              -> KoalaDark
            },
        )
    }
}

@Composable
private fun DeleteCard(onCancel: () -> Unit, onConfirm: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Color.White)
            .padding(horizontal = 22.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text       = "Delete your Dozzie?",
            fontFamily = Fredoka,
            fontWeight = FontWeight.SemiBold,
            fontSize   = 22.sp,
            color      = KoalaDark,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text       = "This permanently deletes your account, your pet and all progress. This can't be undone.",
            fontFamily = Nunito,
            fontSize   = 14.sp,
            lineHeight = 20.sp,
            color      = MutedText,
            textAlign  = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DialogPill(
                text     = "Cancel",
                primary  = false,
                onClick  = onCancel,
                modifier = Modifier.weight(1f),
            )
            DialogPill(
                text      = "Delete",
                primary   = true,
                onClick   = onConfirm,
                modifier  = Modifier.weight(1f),
                container = DangerText,
            )
        }
    }
}

@Composable
private fun BubbleSizeCard(
    currentDp: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Color.White)
            .padding(horizontal = 22.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text       = "Bubble size",
            fontFamily = Fredoka,
            fontWeight = FontWeight.SemiBold,
            fontSize   = 22.sp,
            color      = KoalaDark,
        )
        Spacer(Modifier.height(16.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(SoftGrey),
        ) {
            BubbleSizeRow("Small", "120 dp — subtle",        120, currentDp, onSelect)
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(Color.White))
            BubbleSizeRow("Medium", "160 dp — just right",   160, currentDp, onSelect)
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(Color.White))
            BubbleSizeRow("Large", "200 dp — easy to spot",  200, currentDp, onSelect)
        }
        Spacer(Modifier.height(18.dp))
        DialogPill(
            text     = "Done",
            primary  = true,
            onClick  = onDismiss,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun BubbleSizeRow(
    label: String,
    subtitle: String,
    dp: Int,
    currentDp: Int,
    onSelect: (Int) -> Unit,
) {
    val selected = currentDp == dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication        = null,
            ) { onSelect(dp) }
            .padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text       = label,
                fontFamily = Nunito,
                fontWeight = FontWeight.Bold,
                fontSize   = 14.sp,
                color      = KoalaDark,
            )
            Text(
                text       = subtitle,
                fontFamily = Nunito,
                fontSize   = 12.sp,
                color      = MutedText,
            )
        }
        // Radio dot
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .border(2.dp, if (selected) KoalaDark else CardBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(KoalaDark))
            }
        }
    }
}

@Composable
private fun LicensesCard(onDismiss: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 560.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(Color.White)
            .padding(horizontal = 22.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text       = "Open-source licenses",
            fontFamily = Fredoka,
            fontWeight = FontWeight.SemiBold,
            fontSize   = 22.sp,
            color      = KoalaDark,
        )
        Spacer(Modifier.height(12.dp))
        Column(
            modifier            = Modifier.verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text       = "Dozzie is built with open-source software:",
                fontFamily = Nunito,
                fontSize   = 13.sp,
                color      = MutedText,
            )
            Spacer(Modifier.height(10.dp))
            LicenseEntry("Jetpack Compose & Material 3", "Apache License 2.0 — Google")
            LicenseEntry("AndroidX Core, Lifecycle, Navigation, DataStore & Credentials", "Apache License 2.0 — Google")
            LicenseEntry("Google ID & Credential Manager (Play Services)", "Apache License 2.0 — Google")
            LicenseEntry("Fredoka & Nunito fonts", "SIL Open Font License 1.1")
            Spacer(Modifier.height(10.dp))
            Text(
                text       = "Full license texts ship with the source repository.",
                fontFamily = Nunito,
                fontSize   = 12.sp,
                color      = KoalaGrey,
            )
        }
        Spacer(Modifier.height(18.dp))
        DialogPill(
            text     = "Close",
            primary  = true,
            onClick  = onDismiss,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun LicenseEntry(name: String, license: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(
            text       = name,
            fontFamily = Nunito,
            fontWeight = FontWeight.Bold,
            fontSize   = 14.sp,
            color      = KoalaDark,
        )
        Text(
            text       = license,
            fontFamily = Nunito,
            fontSize   = 12.sp,
            color      = MutedText,
        )
    }
}
