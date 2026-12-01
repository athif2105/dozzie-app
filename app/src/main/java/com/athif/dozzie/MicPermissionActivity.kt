package com.athif.dozzie

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

/**
 * Invisible helper activity that asks for the RECORD_AUDIO permission.
 *
 * The chat overlay is hosted by a service (no Activity), and runtime
 * permission dialogs can only be requested from an Activity — so this
 * translucent shell asks, reports the grant/deny through the callback,
 * and finishes itself immediately.
 */
class MicPermissionActivity : ComponentActivity() {

    companion object {
        // Set by the chat overlay right before launching this activity
        private var onResult: ((Boolean) -> Unit)? = null

        fun requestMic(callback: (Boolean) -> Unit) {
            onResult = callback
        }
    }

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onResult?.invoke(granted)
        onResult = null
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            // Rotation/recreation while the dialog was up — cancel cleanly
            onResult?.invoke(false)
            onResult = null
            finish()
            return
        }
        val alreadyGranted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        if (alreadyGranted) {
            onResult?.invoke(true)
            onResult = null
            finish()
        } else {
            permLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}
