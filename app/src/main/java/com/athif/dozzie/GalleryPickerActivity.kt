package com.athif.dozzie

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts

/**
 * Invisible helper activity for the chat overlay's Gallery option.
 *
 * A Service-hosted overlay can't receive activity results (no Activity behind
 * it), so this translucent shell launches the photo picker, hands the picked
 * image back to the chat through the callback, and finishes itself immediately.
 */
class GalleryPickerActivity : ComponentActivity() {

    companion object {
        // Set by the chat overlay right before launching this activity
        private var onPicked: ((Uri?) -> Unit)? = null

        fun pickImage(callback: (Uri?) -> Unit) {
            onPicked = callback
        }
    }

    private val picker = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        onPicked?.invoke(uri)
        onPicked = null
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Rotation/recreation while the picker is up — cancel cleanly instead
        // of launching the picker a second time
        if (savedInstanceState != null) {
            onPicked?.invoke(null)
            onPicked = null
            finish()
            return
        }
        runCatching {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }.onFailure {
            // Picker unavailable — fail soft so the chat keeps working
            onPicked?.invoke(null)
            onPicked = null
            finish()
        }
    }
}
