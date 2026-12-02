package com.athif.dozzie

import android.content.Intent
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

/**
 * Invisible shell that shows the system MediaProjection consent dialog.
 *
 * The bubble runs in a foreground service (no Activity), so the system
 * dialog must be driven from an Activity.  Same pattern as
 * [GalleryPickerActivity] and [MicPermissionActivity]: a companion-object
 * callback is set before the Activity is launched and cleared on delivery.
 *
 * The Activity finishes itself immediately after delivering the result,
 * keeping no task in the recents screen.
 */
class CaptureConsentActivity : ComponentActivity() {

    companion object {
        private var onResult: ((resultCode: Int, data: Intent?) -> Unit)? = null

        /** Set the callback, then launch this activity with FLAG_ACTIVITY_NEW_TASK. */
        fun requestConsent(callback: (resultCode: Int, data: Intent?) -> Unit) {
            onResult = callback
        }
    }

    private val consentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        onResult?.invoke(result.resultCode, result.data)
        onResult = null
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            // Recreation (rotation) while dialog was up — cancel cleanly
            onResult?.invoke(RESULT_CANCELED, null)
            onResult = null
            finish()
            return
        }
        val mgr = getSystemService(MediaProjectionManager::class.java)
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // API 34+: request the default display explicitly so the user can't
            // pick "single app" and capture the wrong surface.
            mgr.createScreenCaptureIntent(
                MediaProjectionConfig.createConfigForDefaultDisplay(),
            )
        } else {
            @Suppress("DEPRECATION")
            mgr.createScreenCaptureIntent()
        }
        consentLauncher.launch(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        // Delivery guard: if the activity is destroyed without delivering a result
        // (back-stack kill, process death, etc.) the coroutine waiting in the
        // service must still resume so it doesn't hang forever.
        if (onResult != null) {
            onResult?.invoke(RESULT_CANCELED, null)
            onResult = null
        }
    }
}
