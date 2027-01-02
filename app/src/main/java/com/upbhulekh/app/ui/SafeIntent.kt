package com.upbhulekh.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/**
 * Pure check allowing only http/https URLs before handing off to an external
 * browser or in-app WebView load. Blocks javascript:, file:, content:, data:, etc.
 */
fun isSafeHttpUrl(url: String?): Boolean {
    val trimmed = url?.trim().orEmpty()
    if (trimmed.isEmpty()) return false
    val lower = trimmed.lowercase(java.util.Locale.ROOT)
    val rest = when {
        lower.startsWith("https://") -> trimmed.substring(8)
        lower.startsWith("http://") -> trimmed.substring(7)
        else -> return false
    }
    val host = rest.substringBefore('/').substringBefore('?').substringBefore('#')
    return host.isNotEmpty() && host.none { it.isWhitespace() }
}

/**
 * Starts an Activity safely, catching [ActivityNotFoundException] or unexpected
 * intent failures and displaying a short Hindi Toast instead of crashing.
 */
fun safeStartActivity(
    context: Context,
    intent: Intent,
    fallbackMsg: String = "इस कार्य के लिए कोई ऐप उपलब्ध नहीं है।"
): Boolean = try {
    context.startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    Toast.makeText(context, fallbackMsg, Toast.LENGTH_SHORT).show()
    false
} catch (_: Exception) {
    Toast.makeText(context, fallbackMsg, Toast.LENGTH_SHORT).show()
    false
}

/** Opens an http/https URL in an external browser safely. */
fun safeOpenUrl(
    context: Context,
    url: String,
    fallbackMsg: String = "लिंक खोलने के लिए ब्राउज़र नहीं मिला।"
): Boolean {
    if (!isSafeHttpUrl(url)) {
        Toast.makeText(context, fallbackMsg, Toast.LENGTH_SHORT).show()
        return false
    }
    return safeStartActivity(
        context,
        Intent(Intent.ACTION_VIEW, Uri.parse(url.trim())),
        fallbackMsg
    )
}

/** Opens the phone dialer safely for a helpline number. */
fun safeDial(context: Context, number: String): Boolean {
    val clean = number.trim()
    if (clean.isEmpty()) return false
    return safeStartActivity(
        context,
        Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", clean, null)),
        "कॉल करने के लिए डायलर ऐप नहीं मिला।"
    )
}

/** Opens an email app safely for a support address. */
fun safeEmail(context: Context, address: String): Boolean {
    val clean = address.trim()
    if (clean.isEmpty()) return false
    return safeStartActivity(
        context,
        Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$clean")),
        "ईमेल भेजने के लिए कोई ऐप नहीं मिला।"
    )
}

/** Shares formatted plain text (WhatsApp / Telegram / Messages / etc.). */
fun safeShareText(
    context: Context,
    text: String,
    chooserTitle: String = "शेयर करें"
): Boolean {
    if (text.isBlank()) return false
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    return safeStartActivity(
        context,
        Intent.createChooser(intent, chooserTitle),
        "शेयर करने के लिए कोई ऐप नहीं मिला।"
    )
}
