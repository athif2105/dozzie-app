package com.athif.dozzie

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.athif.dozzie.ui.theme.Fredoka
import com.athif.dozzie.ui.theme.KoalaCream
import com.athif.dozzie.ui.theme.KoalaDark
import com.athif.dozzie.ui.theme.MutedText
import com.athif.dozzie.ui.theme.Nunito
import com.athif.dozzie.ui.theme.PeachFill
import com.athif.dozzie.ui.theme.SoftGrey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// TODO: Add POST_NOTIFICATIONS runtime permission request (Android 13+) here when ready.
// TODO: Add Redmi/MIUI autostart and battery-optimisation exemption prompts here when ready.

@Composable
fun OverlayPermissionScreen(navController: NavController) {
    val context       = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope         = rememberCoroutineScope()
    var navigated     by remember { mutableStateOf(false) }
    var deniedOnce    by remember { mutableStateOf(false) }
    var toggleOn      by remember { mutableStateOf(false) }

    // Android 13+ notification permission — the floating service posts a notification
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    LaunchedEffect(Unit) {
        while (true) {
            delay(2000)
            toggleOn = true
            delay(2500)
            toggleOn = false
        }
    }

    fun goHome(startService: Boolean) {
        if (navigated) return
        navigated = true
        scope.launch {
            AppPreferences.setOverlayPromptDone(context, true)
            if (startService) {
                AppPreferences.setBubbleEnabled(context, true)
                // Android 13+ — ask for the notification permission the service needs
                if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED
                ) {
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                val petId = AppPreferences.selectedPet(context).first()
                context.startForegroundService(
                    Intent(context, FloatingKoalaService::class.java).apply {
                        putExtra(FloatingKoalaService.EXTRA_PET_ID, petId)
                    }
                )
            }
            navController.navigate(Routes.HOME) {
                popUpTo(Routes.OVERLAY_PERMISSION) { inclusive = true }
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (Settings.canDrawOverlays(context)) {
                    goHome(startService = true)
                } else if (deniedOnce) {
                    // User returned without granting — stay on screen, gentle message shown
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KoalaCream)
            .systemBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(80.dp))

        // Illustration: mini phone card + koala head + toggle pill
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            // Phone card
            Box(
                modifier = Modifier
                    .padding(end = 36.dp)   // leaves room for koala overlap on right
                    .width(240.dp)
                    .height(160.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(2.dp, KoalaDark, RoundedCornerShape(20.dp))
                    .background(Color.White),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.width(80.dp).height(10.dp).clip(RoundedCornerShape(5.dp)).background(SoftGrey))
                    Box(Modifier.width(140.dp).height(32.dp).clip(RoundedCornerShape(8.dp)).background(SoftGrey))
                    Box(Modifier.width(100.dp).height(28.dp).clip(RoundedCornerShape(8.dp)).background(PeachFill))
                    Box(Modifier.width(120.dp).height(28.dp).clip(RoundedCornerShape(8.dp)).background(SoftGrey))
                }
            }

            // Koala head overlapping right edge
            KoalaHead(
                sizeDp = 110.dp,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = (-28).dp, y = (-10).dp),
            )

            // "Display over other apps" toggle pill — overlapping bottom edge of card
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = 22.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White)
                    .border(1.dp, SoftGrey, RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Display over other apps",
                    fontFamily = Nunito,
                    fontWeight = FontWeight.Bold,
                    fontSize   = 13.sp,
                    color      = KoalaDark,
                )
                Switch(
                    checked         = toggleOn,
                    onCheckedChange = null,
                    modifier        = Modifier.height(24.dp),
                    colors          = SwitchDefaults.colors(
                        checkedThumbColor   = Color.White,
                        checkedTrackColor   = KoalaDark,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = SoftGrey,
                    ),
                )
            }
        }

        Spacer(Modifier.height(80.dp))

        Text(
            text       = "Let Dozzie float",
            fontFamily = Fredoka,
            fontWeight = FontWeight.SemiBold,
            fontSize   = 30.sp,
            color      = KoalaDark,
            textAlign  = TextAlign.Center,
        )

        Spacer(Modifier.height(28.dp))

        // Reassurance rows
        ReassuranceRow(
            icon     = Icons.Filled.Check,
            title    = "Allow one setting so he can show up over other apps.",
            iconSize = 20.dp,
        )
        Spacer(Modifier.height(16.dp))
        ReassuranceRow(
            icon  = Icons.Filled.Layers,
            title = "Dozzie is the only thing shown on top.",
        )
        Spacer(Modifier.height(16.dp))
        ReassuranceRow(
            icon  = Icons.Filled.TouchApp,
            title = "He looks only when you tap.",
        )
        Spacer(Modifier.height(16.dp))
        ReassuranceRow(
            icon  = Icons.Filled.Tune,
            title = "Switch off anytime.",
        )

        if (deniedOnce) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Permission wasn't granted. You can try again or skip for now.",
                fontFamily = Nunito,
                fontSize   = 13.sp,
                color      = MutedText,
                textAlign  = TextAlign.Center,
            )
        }

        Spacer(Modifier.weight(1f))

        PrimaryButton(
            text    = "Open settings",
            onClick = {
                deniedOnce = true
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}"),
                    ),
                )
            },
        )
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = { goHome(startService = false) }) {
            Text(
                text       = "Not now",
                fontFamily = Nunito,
                fontWeight = FontWeight.Bold,
                fontSize   = 16.sp,
                color      = MutedText,
            )
        }
        Spacer(Modifier.height(52.dp))
    }
}

@Composable
private fun ReassuranceRow(icon: ImageVector, title: String, iconSize: androidx.compose.ui.unit.Dp = 18.dp) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(PeachFill),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector        = icon,
                contentDescription = null,
                tint               = KoalaDark,
                modifier           = Modifier.size(iconSize),
            )
        }

        Text(
            text       = title,
            fontFamily = Nunito,
            fontWeight = FontWeight.Bold,
            fontSize   = 15.sp,
            color      = KoalaDark,
        )
    }
}
