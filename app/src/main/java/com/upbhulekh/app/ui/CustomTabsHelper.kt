package com.upbhulekh.app.ui

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.annotation.ColorInt
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent

/**
 * Hosts that require full Chrome cookies/login/OTP/JS-SPA support or strict
 * browser TLS chains — routed to Chrome Custom Tabs by default.
 */
private val CUSTOM_TAB_HOSTS = listOf(
    "results.digilocker.gov.in",
    "voters.eci.gov.in",
    "scholarship.up.gov.in",
    "scholarships.gov.in",
    "sewayojan.up.nic.in",
    "ncs.gov.in",
    "familyid.up.gov.in",
    "rrbapply.gov.in",
    "ibps.in",
    "employmentnews.gov.in",
    "cctnsup.gov.in"
)

fun shouldOpenInCustomTab(url: String?): Boolean {
    if (!isSafeHttpUrl(url)) return false
    val lower = url!!.trim().lowercase()
    val withoutScheme = lower.substringAfter("://")
    val host = withoutScheme.substringBefore('/').substringBefore('?').substringBefore(':')
    return CUSTOM_TAB_HOSTS.any { host == it || host.endsWith(".$it") }
}

/**
 * Opens an http/https URL in Chrome Custom Tabs styled with the active theme's
 * toolbar color. Falls back cleanly to [onFallback] or [safeOpenUrl] if no
 * Custom Tabs provider is installed or an exception occurs.
 */
fun openInCustomTab(
    context: Context,
    url: String,
    @ColorInt toolbarColor: Int,
    onFallback: (() -> Unit)? = null
): Boolean {
    if (!isSafeHttpUrl(url)) {
        Toast.makeText(context, "अमान्य लिंक।", Toast.LENGTH_SHORT).show()
        return false
    }
    return try {
        val colorParams = CustomTabColorSchemeParams.Builder()
            .setToolbarColor(toolbarColor)
            .build()
        val intent = CustomTabsIntent.Builder()
            .setDefaultColorSchemeParams(colorParams)
            .setShowTitle(true)
            .setShareState(CustomTabsIntent.SHARE_STATE_ON)
            .build()
        intent.launchUrl(context, Uri.parse(url.trim()))
        true
    } catch (_: Exception) {
        if (onFallback != null) {
            onFallback()
            true
        } else {
            safeOpenUrl(context, url)
        }
    }
}
