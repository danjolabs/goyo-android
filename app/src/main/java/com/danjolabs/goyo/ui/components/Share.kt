package com.danjolabs.goyo.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent

/** The Android share sheet with [text], [subject] for apps that take one (mail). */
fun shareText(context: Context, subject: String, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    try {
        context.startActivity(Intent.createChooser(send, null))
    } catch (_: ActivityNotFoundException) {
        // Nothing can take text; leave the page as it is.
    }
}
