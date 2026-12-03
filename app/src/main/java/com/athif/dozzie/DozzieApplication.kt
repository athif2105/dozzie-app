package com.athif.dozzie

import android.app.Application
import android.os.StrictMode
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch

class DozzieApplication : Application() {
    @OptIn(DelicateCoroutinesApi::class)
    override fun onCreate() {
        super.onCreate()
        // Fire-and-forget warm-up ping so a sleeping Render.com container
        // wakes up before the user triggers their first /ask call.
        GlobalScope.launch(Dispatchers.IO) { ApiClient.warmUp() }
        if (BuildConfig.DEBUG) {
            // Surface main-thread disk, network and slow calls in logcat ("StrictMode" tag).
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectAll()
                    .penaltyLog()
                    .build()
            )
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder()
                    .detectLeakedSqlLiteObjects()
                    .detectLeakedClosableObjects()
                    .penaltyLog()
                    .build()
            )
        }
    }
}
