package com.upbhulekh.app.ui.theme

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Full-screen liquid glass ambient background with soft glowing aurora orbs
 * so frosted cards, slim banners, and popups visibly refract light.
 */
@Composable
fun GlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val g = LocalGlassPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(g.bgTop, g.bgMid, g.bgBottom)
                )
            )
    ) {
        val orbModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier.fillMaxSize().blur(44.dp)
        } else {
            Modifier.fillMaxSize()
        }
        Canvas(modifier = orbModifier) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(g.orb1, Color.Transparent),
                    center = Offset(w * 0.14f, h * 0.12f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.14f, h * 0.12f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(g.orb2, Color.Transparent),
                    center = Offset(w * 0.92f, h * 0.34f),
                    radius = w * 0.78f
                ),
                radius = w * 0.78f,
                center = Offset(w * 0.92f, h * 0.34f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(g.orb3, Color.Transparent),
                    center = Offset(w * 0.30f, h * 0.86f),
                    radius = w * 0.90f
                ),
                radius = w * 0.90f,
                center = Offset(w * 0.30f, h * 0.86f)
            )
        }
        content()
    }
}

/**
 * Frosted liquid-glass card with diagonal specular highlight gradient
 * and crisp luminous rim border.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    onClick: (() -> Unit)? = null,
    elevation: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val g = LocalGlassPalette.current
    val fillBrush = Brush.linearGradient(
        colors = listOf(g.cardTop, g.cardBottom)
    )
    val borderBrush = Brush.linearGradient(
        colors = listOf(g.cardBorderTop, g.cardBorderBottom)
    )
    val baseModifier = modifier
        .then(if (elevation > 0.dp) Modifier.shadow(elevation, shape, clip = false) else Modifier)
        .clip(shape)
        .background(fillBrush, shape)
        .border(width = 1.dp, brush = borderBrush, shape = shape)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)

    Column(modifier = baseModifier, content = content)
}

/**
 * Compact frosted pill / banner container used for the slim floating AppBar.
 */
@Composable
fun GlassBannerSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    content: @Composable RowScope.() -> Unit
) {
    val g = LocalGlassPalette.current
    val fillBrush = Brush.horizontalGradient(
        colors = listOf(g.bannerTop, g.bannerBottom)
    )
    Row(
        modifier = modifier
            .shadow(
                elevation = if (g.isDark) 8.dp else 6.dp,
                shape = shape,
                ambientColor = g.accentGlow,
                spotColor = g.accentGlow
            )
            .clip(shape)
            .background(fillBrush, shape)
            .border(width = 1.dp, color = g.bannerBorder, shape = shape),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/**
 * Frosted liquid-glass modal popup dialog used across the whole app
 * (pickers, Khatauni ROR detail, Vaad case detail, etc.).
 */
@Composable
fun GlassDialog(
    onDismissRequest: () -> Unit,
    title: @Composable (() -> Unit)? = null,
    buttons: @Composable (RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val g = LocalGlassPalette.current
    val shape = RoundedCornerShape(26.dp)
    val fillBrush = Brush.verticalGradient(
        colors = listOf(g.dialogTop, g.dialogBottom)
    )
    val borderBrush = Brush.linearGradient(
        colors = listOf(g.dialogBorderTop, g.dialogBorderBottom)
    )

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(g.scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismissRequest
                )
                .padding(horizontal = 20.dp, vertical = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = Color.Transparent,
                shape = shape,
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 20.dp,
                        shape = shape,
                        ambientColor = g.accentGlow,
                        spotColor = g.accentGlow
                    )
                    .clip(shape)
                    .background(fillBrush, shape)
                    .border(width = 1.25.dp, brush = borderBrush, shape = shape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { /* consume inside taps */ }
                    )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp)
                ) {
                    if (title != null) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            androidx.compose.material3.ProvideTextStyle(
                                value = MaterialTheme.typography.titleLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            ) {
                                title()
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    content()
                    if (buttons != null) {
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                            content = buttons
                        )
                    }
                }
            }
        }
    }
}

/**
 * Translucent glass drag handle pill for ModalBottomSheet.
 */
@Composable
fun GlassDragHandle() {
    val g = LocalGlassPalette.current
    Box(
        modifier = Modifier
            .padding(top = 10.dp, bottom = 6.dp)
            .width(40.dp)
            .height(4.dp)
            .clip(RoundedCornerShape(50))
            .background(if (g.isDark) Color(0x66FFFFFF) else Color(0x55122620))
    )
}
