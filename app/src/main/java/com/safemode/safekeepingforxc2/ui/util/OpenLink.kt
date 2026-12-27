package com.safemode.safekeepingforxc2.ui.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.net.toUri

/** Opens a page in the browser, or says so when there is none. Compose's own UriHandler crashes then. */
fun openLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No browser found to open the link.", Toast.LENGTH_LONG).show()
    }
}
