package com.upbhulekh.app.ui.theme

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.upbhulekh.app.R

enum class AppThemePreset(
    val id: String,
    val titleHi: String,
    val subtitleHi: String,
    val previewStart: Color,
    val previewEnd: Color,
    val forceDark: Boolean = false,
    val forceLight: Boolean = false
) {
    EMERALD(
        id = "emerald",
        titleHi = "पन्ना ग्लास (हरा)",
        subtitleHi = "क्लासिक भूलेख हरा व टील फ्रॉस्टेड ग्लास",
        previewStart = Color(0xFF1B5E20),
        previewEnd = Color(0xFF26A69A)
    ),
    OCEAN(
        id = "ocean",
        titleHi = "नीलम ग्लास (नीला)",
        subtitleHi = "शांत सागर नीला व एक्वा लिक्विड ग्लास",
        previewStart = Color(0xFF0D47A1),
        previewEnd = Color(0xFF00ACC1)
    ),
    SUNSET(
        id = "sunset",
        titleHi = "अंबर ग्लास (केसरिया)",
        subtitleHi = "रॉयल अंबर व गोल्डन सनसेट ग्लास",
        previewStart = Color(0xFFBF360C),
        previewEnd = Color(0xFFFFB300)
    ),
    AMETHYST(
        id = "amethyst",
        titleHi = "जामुनी ग्लास (बैंगनी)",
        subtitleHi = "मॉडर्न इंडिगो व लैवेंडर ऑरोरा ग्लास",
        previewStart = Color(0xFF4A148C),
        previewEnd = Color(0xFF7E57C2)
    ),
    MIDNIGHT(
        id = "midnight",
        titleHi = "मिडनाइट डार्क ग्लास",
        subtitleHi = "आँखों के लिए आरामदायक गहरा डार्क ग्लास",
        previewStart = Color(0xFF0F2027),
        previewEnd = Color(0xFF2CE6A8),
        forceDark = true
    ),
    FROST_DARK(
        id = "frost_dark",
        titleHi = "फ्रॉस्ट डार्क (ब्लर ग्लास)",
        subtitleHi = "डार्क ब्लर बैकग्राउंड पर चमकदार लाइट लिक्विड ग्लास",
        previewStart = Color(0xFF0B1020),
        previewEnd = Color(0xFFE2E8F0),
        forceDark = true
    ),
    CRYSTAL_LIGHT(
        id = "crystal_light",
        titleHi = "क्रिस्टल लाइट (लाइट ग्लास)",
        subtitleHi = "साफ़ ब्राइट बैकग्राउंड पर प्योर ट्रांसपेरेंट लाइट लिक्विड ग्लास",
        previewStart = Color(0xFFE0F2FE),
        previewEnd = Color(0xFFFFFFFF),
        forceLight = true
    ),
    OBSIDIAN_DARK(
        id = "obsidian_dark",
        titleHi = "ओब्सीडियन डार्क (डार्क ग्लास)",
        subtitleHi = "स्लीक जेट-ब्लैक बैकग्राउंड पर स्मोकी डार्क लिक्विड ग्लास",
        previewStart = Color(0xFF09090B),
        previewEnd = Color(0xFF52525B),
        forceDark = true
    );

    companion object {
        fun fromId(id: String?): AppThemePreset =
            entries.firstOrNull { it.id == id } ?: OBSIDIAN_DARK
    }
}

fun loadSavedTheme(context: Context): AppThemePreset {
    val id = context.getSharedPreferences("bhulekh", Context.MODE_PRIVATE)
        .getString("glass_theme", AppThemePreset.OBSIDIAN_DARK.id)
    return AppThemePreset.fromId(id)
}

fun saveTheme(context: Context, preset: AppThemePreset) {
    context.getSharedPreferences("bhulekh", Context.MODE_PRIVATE)
        .edit().putString("glass_theme", preset.id).apply()
}

@Immutable
data class GlassPalette(
    val isDark: Boolean,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val orb1: Color,
    val orb2: Color,
    val orb3: Color,
    val cardTop: Color,
    val cardBottom: Color,
    val cardBorderTop: Color,
    val cardBorderBottom: Color,
    val bannerTop: Color,
    val bannerBottom: Color,
    val bannerBorder: Color,
    val bannerContent: Color,
    val dialogTop: Color,
    val dialogBottom: Color,
    val dialogBorderTop: Color,
    val dialogBorderBottom: Color,
    val scrim: Color,
    val fieldFill: Color,
    val fieldBorder: Color,
    val accentGlow: Color
)

val LocalGlassPalette = staticCompositionLocalOf {
    buildGlassPalette(AppThemePreset.OBSIDIAN_DARK, dark = true)
}

private fun buildLightColorScheme(primary: Color, secondary: Color, tertiary: Color, container: Color): ColorScheme =
    lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = container,
        onPrimaryContainer = Color(0xFF0E1D14),
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = container.copy(alpha = 0.75f),
        onSecondaryContainer = Color(0xFF0C1D1B),
        tertiary = tertiary,
        onTertiary = Color.White,
        error = Color(0xFFC62828),
        onError = Color.White,
        errorContainer = Color(0xFFFFEBEE),
        onErrorContainer = Color(0xFF410002),
        background = Color.Transparent,
        onBackground = Color(0xFF121A16),
        surface = Color(0xCCFFFFFF),
        onSurface = Color(0xFF121A16),
        surfaceVariant = Color(0x99FFFFFF),
        onSurfaceVariant = Color(0xFF3E4C46),
        outline = primary.copy(alpha = 0.35f),
        outlineVariant = Color(0x40FFFFFF)
    )

private fun buildDarkColorScheme(primary: Color, secondary: Color, tertiary: Color, container: Color): ColorScheme =
    darkColorScheme(
        primary = primary,
        onPrimary = Color(0xFF061611),
        primaryContainer = container,
        onPrimaryContainer = Color(0xFFEAFBF3),
        secondary = secondary,
        onSecondary = Color(0xFF061614),
        secondaryContainer = container.copy(alpha = 0.8f),
        onSecondaryContainer = Color(0xFFE0F7F4),
        tertiary = tertiary,
        onTertiary = Color(0xFF1E1700),
        error = Color(0xFFEF9A9A),
        onError = Color(0xFF690005),
        background = Color.Transparent,
        onBackground = Color(0xFFF0F6F4),
        surface = Color(0xFF142124),
        onSurface = Color(0xFFF0F6F4),
        surfaceVariant = Color(0xFF1F3135),
        onSurfaceVariant = Color(0xFFC6D4CF),
        outline = primary.copy(alpha = 0.45f),
        outlineVariant = Color(0x28FFFFFF)
    )

private fun buildColorScheme(preset: AppThemePreset, dark: Boolean): ColorScheme = when (preset) {
    AppThemePreset.EMERALD -> if (dark) {
        buildDarkColorScheme(Color(0xFF6FE39B), Color(0xFF5EEAD4), Color(0xFFE6C86E), Color(0xFF0F3D29))
    } else {
        buildLightColorScheme(Color(0xFF166534), Color(0xFF0F766E), Color(0xFF9A6700), Color(0xFFC8F5D4))
    }
    AppThemePreset.OCEAN -> if (dark) {
        buildDarkColorScheme(Color(0xFF7CC4FA), Color(0xFF5CE1E6), Color(0xFFFFD57E), Color(0xFF0F2F5A))
    } else {
        buildLightColorScheme(Color(0xFF1557B0), Color(0xFF00838F), Color(0xFF8C5B00), Color(0xFFCCE4FF))
    }
    AppThemePreset.SUNSET -> if (dark) {
        buildDarkColorScheme(Color(0xFFFFB273), Color(0xFFFFD166), Color(0xFFFF8FAB), Color(0xFF4A250A))
    } else {
        buildLightColorScheme(Color(0xFFB4430E), Color(0xFFD97706), Color(0xFF9D174D), Color(0xFFFFE1C2))
    }
    AppThemePreset.AMETHYST -> if (dark) {
        buildDarkColorScheme(Color(0xFFD0A9FF), Color(0xFF93C5FD), Color(0xFFF9A8D4), Color(0xFF341A5E))
    } else {
        buildLightColorScheme(Color(0xFF5B21B6), Color(0xFF4F46E5), Color(0xFFBE185D), Color(0xFFE9D5FF))
    }
    AppThemePreset.MIDNIGHT -> buildDarkColorScheme(
        Color(0xFF4FFFB0), Color(0xFF38BDF8), Color(0xFFFCD34D), Color(0xFF0F3A2F)
    )
    AppThemePreset.FROST_DARK -> buildDarkColorScheme(
        Color(0xFFE2F1FF), Color(0xFF93C5FD), Color(0xFFCBD5E1), Color(0xFF1E293B)
    )
    AppThemePreset.CRYSTAL_LIGHT -> buildLightColorScheme(
        Color(0xFF111827), Color(0xFF374151), Color(0xFF4B5563), Color(0xFFE5E7EB)
    )
    AppThemePreset.OBSIDIAN_DARK -> buildDarkColorScheme(
        Color(0xFFFFFFFF), Color(0xFFA1A1AA), Color(0xFFD4D4D8), Color(0xFF27272A)
    )
}

private fun buildGlassPalette(preset: AppThemePreset, dark: Boolean): GlassPalette {
    val accent1: Color
    val accent2: Color
    val accent3: Color
    val bgLightTop: Color
    val bgLightMid: Color
    val bgLightBottom: Color
    val bgDarkTop: Color
    val bgDarkMid: Color
    val bgDarkBottom: Color
    val bannerTintLight: Color
    val bannerTintDark: Color

    when (preset) {
        AppThemePreset.EMERALD -> {
            accent1 = Color(0xFF34D399)
            accent2 = Color(0xFF2DD4BF)
            accent3 = Color(0xFFA7F3D0)
            bgLightTop = Color(0xFFEAFBF3)
            bgLightMid = Color(0xFFE2F5F2)
            bgLightBottom = Color(0xFFF2F9F6)
            bgDarkTop = Color(0xFF071612)
            bgDarkMid = Color(0xFF0B221D)
            bgDarkBottom = Color(0xFF081415)
            bannerTintLight = Color(0xFF14532D)
            bannerTintDark = Color(0xFF0F3A2A)
        }
        AppThemePreset.OCEAN -> {
            accent1 = Color(0xFF38BDF8)
            accent2 = Color(0xFF22D3EE)
            accent3 = Color(0xFF818CF8)
            bgLightTop = Color(0xFFE8F3FF)
            bgLightMid = Color(0xFFE3F7FA)
            bgLightBottom = Color(0xFFF1F6FD)
            bgDarkTop = Color(0xFF061322)
            bgDarkMid = Color(0xFF0B2239)
            bgDarkBottom = Color(0xFF081420)
            bannerTintLight = Color(0xFF0D47A1)
            bannerTintDark = Color(0xFF0E2F58)
        }
        AppThemePreset.SUNSET -> {
            accent1 = Color(0xFFFB923C)
            accent2 = Color(0xFFFBBF24)
            accent3 = Color(0xFFFB7185)
            bgLightTop = Color(0xFFFFF3E6)
            bgLightMid = Color(0xFFFFEFE6)
            bgLightBottom = Color(0xFFFDF6EE)
            bgDarkTop = Color(0xFF1B0F0A)
            bgDarkMid = Color(0xFF2B1810)
            bgDarkBottom = Color(0xFF171014)
            bannerTintLight = Color(0xFF9A3412)
            bannerTintDark = Color(0xFF47200D)
        }
        AppThemePreset.AMETHYST -> {
            accent1 = Color(0xFFA78BFA)
            accent2 = Color(0xFF60A5FA)
            accent3 = Color(0xFFF472B6)
            bgLightTop = Color(0xFFF3ECFF)
            bgLightMid = Color(0xFFECEEFF)
            bgLightBottom = Color(0xFFF7F2FC)
            bgDarkTop = Color(0xFF110A21)
            bgDarkMid = Color(0xFF1D1235)
            bgDarkBottom = Color(0xFF110F24)
            bannerTintLight = Color(0xFF4C1D95)
            bannerTintDark = Color(0xFF2E1656)
        }
        AppThemePreset.MIDNIGHT -> {
            accent1 = Color(0xFF2CE6A8)
            accent2 = Color(0xFF38BDF8)
            accent3 = Color(0xFF6366F1)
            bgLightTop = Color(0xFF050A0E)
            bgLightMid = Color(0xFF0B161C)
            bgLightBottom = Color(0xFF060B10)
            bgDarkTop = Color(0xFF050A0E)
            bgDarkMid = Color(0xFF0B161C)
            bgDarkBottom = Color(0xFF060B10)
            bannerTintLight = Color(0xFF0D2824)
            bannerTintDark = Color(0xFF0D2824)
        }
        AppThemePreset.FROST_DARK -> {
            accent1 = Color(0xFF60A5FA)
            accent2 = Color(0xFFA78BFA)
            accent3 = Color(0xFF2DD4BF)
            bgLightTop = Color(0xFF070B14)
            bgLightMid = Color(0xFF0E1424)
            bgLightBottom = Color(0xFF090D16)
            bgDarkTop = Color(0xFF070B14)
            bgDarkMid = Color(0xFF0E1424)
            bgDarkBottom = Color(0xFF090D16)
            bannerTintLight = Color(0xFF1E293B)
            bannerTintDark = Color(0xFF1E293B)
        }
        AppThemePreset.CRYSTAL_LIGHT -> {
            accent1 = Color(0xFFE5E7EB)
            accent2 = Color(0xFFF3F4F6)
            accent3 = Color(0xFFD1D5DB)
            bgLightTop = Color(0xFFFFFFFF)
            bgLightMid = Color(0xFFF7F7F8)
            bgLightBottom = Color(0xFFEEEEF0)
            bgDarkTop = Color(0xFFFFFFFF)
            bgDarkMid = Color(0xFFF7F7F8)
            bgDarkBottom = Color(0xFFEEEEF0)
            bannerTintLight = Color(0xFFFFFFFF)
            bannerTintDark = Color(0xFFFFFFFF)
        }
        AppThemePreset.OBSIDIAN_DARK -> {
            accent1 = Color(0xFF27272A)
            accent2 = Color(0xFF18181B)
            accent3 = Color(0xFF3F3F46)
            bgLightTop = Color(0xFF000000)
            bgLightMid = Color(0xFF050506)
            bgLightBottom = Color(0xFF000000)
            bgDarkTop = Color(0xFF000000)
            bgDarkMid = Color(0xFF050506)
            bgDarkBottom = Color(0xFF000000)
            bannerTintLight = Color(0xFF111113)
            bannerTintDark = Color(0xFF111113)
        }
    }

    if (preset == AppThemePreset.CRYSTAL_LIGHT) {
        return GlassPalette(
            isDark = false,
            bgTop = bgLightTop,
            bgMid = bgLightMid,
            bgBottom = bgLightBottom,
            orb1 = accent1.copy(alpha = 0.40f),
            orb2 = accent2.copy(alpha = 0.35f),
            orb3 = accent3.copy(alpha = 0.30f),
            cardTop = Color(0xE0FFFFFF),
            cardBottom = Color(0xA8FFFFFF),
            cardBorderTop = Color(0xFFFFFFFF),
            cardBorderBottom = Color(0xB3D1D5DB),
            bannerTop = Color(0xF0FFFFFF),
            bannerBottom = Color(0xD6F4F4F5),
            bannerBorder = Color(0xFFD4D4D8),
            bannerContent = Color(0xFF111827),
            dialogTop = Color(0xF7FFFFFF),
            dialogBottom = Color(0xECF4F4F5),
            dialogBorderTop = Color(0xFFFFFFFF),
            dialogBorderBottom = Color(0xB3D4D4D8),
            scrim = Color(0x4D000000),
            fieldFill = Color(0xD9FFFFFF),
            fieldBorder = Color(0x99A1A1AA),
            accentGlow = Color(0x22000000)
        )
    }

    if (preset == AppThemePreset.OBSIDIAN_DARK) {
        return GlassPalette(
            isDark = true,
            bgTop = bgDarkTop,
            bgMid = bgDarkMid,
            bgBottom = bgDarkBottom,
            orb1 = accent1.copy(alpha = 0.22f),
            orb2 = accent2.copy(alpha = 0.18f),
            orb3 = accent3.copy(alpha = 0.14f),
            cardTop = Color(0x1EFFFFFF),
            cardBottom = Color(0x0AFFFFFF),
            cardBorderTop = Color(0x3DFFFFFF),
            cardBorderBottom = Color(0x12FFFFFF),
            bannerTop = Color(0xCC121214),
            bannerBottom = Color(0xB3050506),
            bannerBorder = Color(0x33FFFFFF),
            bannerContent = Color(0xFFFFFFFF),
            dialogTop = Color(0xF0121214),
            dialogBottom = Color(0xEB050506),
            dialogBorderTop = Color(0x4DFFFFFF),
            dialogBorderBottom = Color(0x1AFFFFFF),
            scrim = Color(0xBF000000),
            fieldFill = Color(0x17FFFFFF),
            fieldBorder = Color(0x33FFFFFF),
            accentGlow = Color(0x22FFFFFF)
        )
    }

    if (preset == AppThemePreset.FROST_DARK) {
        return GlassPalette(
            isDark = true,
            bgTop = bgDarkTop,
            bgMid = bgDarkMid,
            bgBottom = bgDarkBottom,
            orb1 = accent1.copy(alpha = 0.42f),
            orb2 = accent2.copy(alpha = 0.34f),
            orb3 = accent3.copy(alpha = 0.28f),
            cardTop = Color(0x47FFFFFF),
            cardBottom = Color(0x22FFFFFF),
            cardBorderTop = Color(0x99FFFFFF),
            cardBorderBottom = Color(0x33FFFFFF),
            bannerTop = Color(0x52FFFFFF),
            bannerBottom = Color(0x2AFFFFFF),
            bannerBorder = Color(0x99FFFFFF),
            bannerContent = Color(0xFFFFFFFF),
            dialogTop = Color(0xCC1E293B),
            dialogBottom = Color(0xBA0F172A),
            dialogBorderTop = Color(0xB3FFFFFF),
            dialogBorderBottom = Color(0x44FFFFFF),
            scrim = Color(0xA6000000),
            fieldFill = Color(0x33FFFFFF),
            fieldBorder = Color(0x66FFFFFF),
            accentGlow = Color(0x5593C5FD)
        )
    }

    return if (dark) {
        GlassPalette(
            isDark = true,
            bgTop = bgDarkTop,
            bgMid = bgDarkMid,
            bgBottom = bgDarkBottom,
            orb1 = accent1.copy(alpha = 0.28f),
            orb2 = accent2.copy(alpha = 0.22f),
            orb3 = accent3.copy(alpha = 0.16f),
            cardTop = Color(0x28FFFFFF),
            cardBottom = Color(0x11FFFFFF),
            cardBorderTop = Color(0x55FFFFFF),
            cardBorderBottom = Color(0x14FFFFFF),
            bannerTop = bannerTintDark.copy(alpha = 0.86f),
            bannerBottom = bannerTintDark.copy(alpha = 0.68f),
            bannerBorder = Color(0x4DFFFFFF),
            bannerContent = Color(0xFFF4FAF8),
            dialogTop = Color(0xEB101B1B),
            dialogBottom = Color(0xDE0B1416),
            dialogBorderTop = Color(0x66FFFFFF),
            dialogBorderBottom = Color(0x1FFFFFFF),
            scrim = Color(0x99000000),
            fieldFill = Color(0x1EFFFFFF),
            fieldBorder = Color(0x44FFFFFF),
            accentGlow = accent1.copy(alpha = 0.35f)
        )
    } else {
        GlassPalette(
            isDark = false,
            bgTop = bgLightTop,
            bgMid = bgLightMid,
            bgBottom = bgLightBottom,
            orb1 = accent1.copy(alpha = 0.36f),
            orb2 = accent2.copy(alpha = 0.28f),
            orb3 = accent3.copy(alpha = 0.28f),
            cardTop = Color(0xB8FFFFFF),
            cardBottom = Color(0x70FFFFFF),
            cardBorderTop = Color(0xEEFFFFFF),
            cardBorderBottom = Color(0x66FFFFFF),
            bannerTop = bannerTintLight.copy(alpha = 0.86f),
            bannerBottom = bannerTintLight.copy(alpha = 0.72f),
            bannerBorder = Color(0x80FFFFFF),
            bannerContent = Color.White,
            dialogTop = Color(0xECFFFFFF),
            dialogBottom = Color(0xD8F2F7F6),
            dialogBorderTop = Color(0xFFFFFFFF),
            dialogBorderBottom = Color(0x77FFFFFF),
            scrim = Color(0x5C0B1C19),
            fieldFill = Color(0xA6FFFFFF),
            fieldBorder = Color(0xB8FFFFFF),
            accentGlow = accent1.copy(alpha = 0.26f)
        )
    }
}

@Composable
fun UPBhulekhTheme(
    themePreset: AppThemePreset = AppThemePreset.OBSIDIAN_DARK,
    systemDark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val effectiveDark = when {
        themePreset.forceDark -> true
        themePreset.forceLight -> false
        else -> systemDark
    }
    val colorScheme = buildColorScheme(themePreset, effectiveDark)
    val glass = buildGlassPalette(themePreset, effectiveDark)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = (view.context as? Activity) ?: return@SideEffect
            val window = activity.window
            window.statusBarColor = glass.bgTop.toArgb()
            window.navigationBarColor = glass.bgBottom.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !effectiveDark
            controller.isAppearanceLightNavigationBars = !effectiveDark
        }
    }

    CompositionLocalProvider(LocalGlassPalette provides glass) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = Shapes,
            content = content
        )
    }
}

// ==================== TYPOGRAPHY ====================

val NotoSansDevanagari = FontFamily(
    Font(R.font.noto_sans_devanagari_regular, FontWeight.Normal),
    Font(R.font.noto_sans_devanagari_regular, FontWeight.Medium),
    Font(R.font.noto_sans_devanagari_bold, FontWeight.SemiBold),
    Font(R.font.noto_sans_devanagari_bold, FontWeight.Bold),
    Font(R.font.noto_sans_devanagari_bold, FontWeight.ExtraBold)
)

val Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = NotoSansDevanagari,
        fontWeight = FontWeight.Bold,
        fontSize = 57.sp,
        lineHeight = 64.sp
    ),
    displayMedium = TextStyle(
        fontFamily = NotoSansDevanagari,
        fontWeight = FontWeight.Bold,
        fontSize = 45.sp,
        lineHeight = 52.sp
    ),
    displaySmall = TextStyle(
        fontFamily = NotoSansDevanagari,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 44.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = NotoSansDevanagari,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = NotoSansDevanagari,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = NotoSansDevanagari,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp
    ),
    titleLarge = TextStyle(
        fontFamily = NotoSansDevanagari,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = NotoSansDevanagari,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    titleSmall = TextStyle(
        fontFamily = NotoSansDevanagari,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = NotoSansDevanagari,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = NotoSansDevanagari,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = NotoSansDevanagari,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = NotoSansDevanagari,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = NotoSansDevanagari,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = NotoSansDevanagari,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp
    )
)

// ==================== SHAPES ====================

val Shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)
