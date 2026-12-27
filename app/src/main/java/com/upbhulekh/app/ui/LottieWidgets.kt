package com.upbhulekh.app.ui

import android.content.Context
import android.provider.Settings
import androidx.annotation.RawRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.upbhulekh.app.R

private fun isReducedMotionEnabled(context: Context): Boolean = runCatching {
    val scale = Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
    )
    scale == 0f
}.getOrDefault(false)

@RawRes
fun weatherLottieRes(wmoCode: Int, isNight: Boolean = false): Int = when (wmoCode) {
    0 -> if (isNight) R.raw.weather_night else R.raw.weather_sunny
    1, 2, 3 -> R.raw.weather_cloudy
    45, 48 -> R.raw.weather_fog
    51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> R.raw.weather_rain
    71, 73, 75, 77 -> R.raw.weather_cloudy
    95, 96, 99 -> R.raw.weather_storm
    else -> if (isNight) R.raw.weather_night else R.raw.weather_cloudy
}

@Composable
fun WeatherLottieAnimation(
    wmoCode: Int,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    isNight: Boolean = false
) {
    if (LocalInspectionMode.current) {
        Text("☀️", fontSize = 28.sp, modifier = modifier)
        return
    }
    val context = LocalContext.current
    val reducedMotion = remember { isReducedMotionEnabled(context) }
    val resId = weatherLottieRes(wmoCode, isNight)
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(resId))
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = if (reducedMotion) 1 else LottieConstants.IterateForever,
        isPlaying = !reducedMotion
    )
    LottieAnimation(
        composition = composition,
        progress = { if (reducedMotion) 0.5f else progress },
        modifier = modifier.size(size)
    )
}

@Composable
fun SuccessLottieBadge(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    if (LocalInspectionMode.current) {
        Text("✓", fontSize = 24.sp, modifier = modifier)
        return
    }
    val context = LocalContext.current
    val reducedMotion = remember { isReducedMotionEnabled(context) }
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.state_success))
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = 1,
        isPlaying = !reducedMotion
    )
    LottieAnimation(
        composition = composition,
        progress = { if (reducedMotion) 1f else progress },
        modifier = modifier.size(size)
    )
}
