package com.upbhulekh.app.ui

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.upbhulekh.app.R

/**
 * Cached bundled Noto Sans Devanagari [Typeface] loader for PDF rendering
 * so Devanagari matras render crisply and identically on every Android device.
 */
object PdfTypefaces {
    @Volatile private var regularCache: Typeface? = null
    @Volatile private var boldCache: Typeface? = null

    fun regular(context: Context?): Typeface {
        regularCache?.let { return it }
        if (context == null) return Typeface.DEFAULT
        return runCatching {
            ResourcesCompat.getFont(context.applicationContext, R.font.noto_sans_devanagari_regular)
        }.getOrNull()?.also { regularCache = it } ?: Typeface.DEFAULT
    }

    fun bold(context: Context?): Typeface {
        boldCache?.let { return it }
        if (context == null) return Typeface.DEFAULT_BOLD
        return runCatching {
            ResourcesCompat.getFont(context.applicationContext, R.font.noto_sans_devanagari_bold)
        }.getOrNull()?.also { boldCache = it } ?: Typeface.DEFAULT_BOLD
    }
}
