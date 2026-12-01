package com.athif.dozzie

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Central place for the external links the app surfaces (Auth, Settings About).
 * TODO: swap these placeholders for the real production URLs / inbox when live —
 * they are only referenced from here, so it's a one-file change.
 */
object AppLinks {
    const val PRIVACY_POLICY = "https://dozzie.app/privacy"
    const val TERMS          = "https://dozzie.app/terms"
    const val SUPPORT_EMAIL  = "support@dozzie.app"

    /** Opens the URL in the browser; silently ignores devices without one. */
    fun openUrl(context: Context, url: String) {
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (_: Exception) {
            // No browser installed — nothing sensible to do
        }
    }

    /** Opens the mail client with a pre-filled support draft. */
    fun openSupportMail(context: Context, subject: String) {
        try {
            context.startActivity(
                Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$SUPPORT_EMAIL"))
                    .putExtra(Intent.EXTRA_SUBJECT, subject)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (_: Exception) {
            // No mail client installed
        }
    }
}
