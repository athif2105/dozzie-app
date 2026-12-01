package com.athif.dozzie

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.athif.dozzie.ui.theme.DozzieTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Eagerly init ApiClient so the authenticator is wired before the first
        // API call.  Safe to call multiple times — returns the cached singleton.
        ApiClient.getInstance(applicationContext)
        ApiClient.authenticator?.onRefreshFailed = { SessionManager.notifySessionExpired() }

        setContent {
            DozzieTheme {
                NavGraph()
            }
        }
    }

    // Hide the bubble while the app is in the foreground
    override fun onResume() {
        super.onResume()
        stopService(Intent(this, FloatingKoalaService::class.java))
    }

    // Restore the bubble when the user leaves the app
    override fun onStop() {
        super.onStop()
        lifecycleScope.launch {
            if (AppPreferences.bubbleEnabled(this@MainActivity).first()) {
                startForegroundService(Intent(this@MainActivity, FloatingKoalaService::class.java))
            }
        }
    }
}
