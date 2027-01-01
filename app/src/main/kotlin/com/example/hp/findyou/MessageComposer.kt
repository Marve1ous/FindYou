package com.example.hp.findyou

import android.content.res.Resources
import com.example.hp.findyou.device.LocationResult
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Plain coordinates keep the preview self-contained, with no third-party map requests. */
class MessageComposer(private val resources: Resources) {
    fun compose(kind: MessageKind, fix: LocationResult.Fix?): String = buildString {
        val base = when (kind) {
            MessageKind.HELP -> R.string.help_message
            MessageKind.SAFE -> R.string.safe_message
            MessageKind.CHECK_IN_REQUEST -> R.string.request_message
        }
        append(resources.getString(base))
        if (fix != null) {
            val time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT))
            val latitude = "%.5f".format(Locale.ROOT, fix.latitude)
            val longitude = "%.5f".format(Locale.ROOT, fix.longitude)
            appendLine()
            append(resources.getString(R.string.position, time, latitude, longitude))
            fix.accuracyMeters?.let {
                appendLine()
                append(resources.getString(R.string.accuracy, it))
            }
        }
    }
}
