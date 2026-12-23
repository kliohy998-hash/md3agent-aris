package dev.huecoder.md3agent.feature.sky

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import dev.huecoder.md3agent.data.settings.SkyWeatherMode
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Current sky weather choice from Settings, provided at the app root. */
val LocalSkyWeatherMode = compositionLocalOf<SkyWeatherMode> { SkyWeatherMode.AUTO }

private data class SkyPalette(
    val top: Color,
    val middle: Color,
    val bottom: Color,
    val starAlpha: Float,
)

private fun paletteFor(phase: SkyPhase): SkyPalette = when (phase) {
    SkyPhase.NIGHT_DEEP -> SkyPalette(Color(0xFF02040A), Color(0xFF060B18), Color(0xFF0B1226), 1f)
    SkyPhase.DAWN -> SkyPalette(Color(0xFF35507F), Color(0xFFC77B5A), Color(0xFFF2B880), 0.35f)
    SkyPhase.DAY -> SkyPalette(Color(0xFF3E8FE0), Color(0xFF6FB3EE), Color(0xFFBFE3FF), 0f)
    SkyPhase.SUNSET -> SkyPalette(Color(0xFF3B2E63), Color(0xFFC65B7C), Color(0xFFFF9A3D), 0.25f)
    SkyPhase.NIGHT -> SkyPalette(Color(0xFF050914), Color(0xFF0A1428), Color(0xFF101C36), 1f)
}

private fun Color.lerpTo(other: Color, fraction: Float): Color = Color(
    red = red + (other.red - red) * fraction,
    green = green + (other.green - green) * fraction,
    blue = blue + (other.blue - blue) * fraction,
    alpha = alpha + (other.alpha - alpha) * fraction,
)

/**
 * Halis animated sky background: gradient by local time (deep night, dawn, day,
 * sunset, night), sun following its arc at dawn/day/sunset, moon and twinkling
 * stars at night, drifting clouds when Cloudy, falling rain drops when Rain.
 * AUTO resolves to time-only clear sky (no location permission is requested, so
 * the app never pretends to detect real weather); Rain/Cloudy are real manual
 * choices in Settings > Appearance. A translucent theme veil keeps text readable.
 */
@Composable
fun AnimatedSkyBackground(modifier: Modifier = Modifier) {
    val mode = LocalSkyWeatherMode.current
    val resolved = resolveSkyWeather(mode)
    var minuteOfDay by remember { mutableIntStateOf(currentMinuteOfDay()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            minuteOfDay = currentMinuteOfDay()
        }
    }
    val phase = phaseForMinuteOfDay(minuteOfDay)
    val base = paletteFor(phase)
    val target = when (resolved) {
        ResolvedSkyWeather.CLEAR -> base
        ResolvedSkyWeather.CLOUDY -> SkyPalette(
            top = base.top.lerpTo(Color(0xFF5A6675), 0.65f),
            middle = base.middle.lerpTo(Color(0xFF7B8794), 0.65f),
            bottom = base.bottom.lerpTo(Color(0xFF9AA5B1), 0.65f),
            starAlpha = base.starAlpha * 0.1f,
        )
        ResolvedSkyWeather.RAIN -> SkyPalette(
            top = base.top.lerpTo(Color(0xFF232C38), 0.8f),
            middle = base.middle.lerpTo(Color(0xFF2F3A48), 0.8f),
            bottom = base.bottom.lerpTo(Color(0xFF3E4A5A), 0.8f),
            starAlpha = 0f,
        )
    }
    val top by animateColorAsState(target.top, label = "halisSkyTop")
    val middle by animateColorAsState(target.middle, label = "halisSkyMiddle")
    val bottom by animateColorAsState(target.bottom, label = "halisSkyBottom")
    val starAlpha by animateFloatAsState(target.starAlpha, label = "halisSkyStars")

    val context = LocalContext.current
    val animationsEnabled = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val rainCycle: Float
    val driftCycle: Float
    if (animationsEnabled) {
        val rainTransition = rememberInfiniteTransition(label = "halisRain")
        val rainValue by rainTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Restart),
            label = "halisRainCycle",
        )
        rainCycle = rainValue
        val driftTransition = rememberInfiniteTransition(label = "halisDrift")
        val driftValue by driftTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(60_000, easing = LinearEasing), RepeatMode.Reverse),
            label = "halisDriftCycle",
        )
        driftCycle = driftValue
    } else {
        rainCycle = 0.37f
        driftCycle = 0.5f
    }

    val scrim = MaterialTheme.colorScheme.surface
    val sunP = sunProgress(minuteOfDay)
    val moonP = moonProgress(minuteOfDay)
    val showSun = phase == SkyPhase.DAWN || phase == SkyPhase.DAY || phase == SkyPhase.SUNSET
    val showMoon = phase == SkyPhase.NIGHT || phase == SkyPhase.NIGHT_DEEP
    val celestialAlpha = when (resolved) {
        ResolvedSkyWeather.CLEAR -> 1f
        ResolvedSkyWeather.CLOUDY -> 0.25f
        ResolvedSkyWeather.RAIN -> 0.08f
    }
    val stars = remember {
        val rnd = Random(20261223)
        List(120) { Triple(rnd.nextFloat(), rnd.nextFloat() * 0.62f, rnd.nextFloat()) }
    }
    val clouds = remember {
        val rnd = Random(7)
        List(7) { Triple(rnd.nextFloat(), 0.04f + rnd.nextFloat() * 0.26f, 0.7f + rnd.nextFloat() * 0.9f) }
    }
    val drops = remember {
        val rnd = Random(99)
        List(110) { Triple(rnd.nextFloat(), rnd.nextFloat(), 0.8f + rnd.nextFloat() * 0.7f) }
    }

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(top, middle, bottom)))

        stars.forEach { (x, y, seed) ->
            val twinkle = 0.45f + 0.55f * (sin(driftCycle * 2f * PI.toFloat() * 3f + seed * 6.2831f) * 0.5f + 0.5f)
            val alpha = starAlpha * twinkle
            if (alpha > 0.02f) {
                drawCircle(Color.White.copy(alpha = alpha), radius = 1.2f + seed * 1.6f, center = Offset(x * w, y * h))
            }
        }

        if (showSun) {
            val sx = (0.12f + 0.76f * sunP) * w
            val sy = (0.66f - arcHeight(sunP) * 0.44f) * h
            val sunsetAmount = when (phase) {
                SkyPhase.SUNSET -> 1f
                SkyPhase.DAWN -> 0.6f
                else -> 0f
            }
            val sunColor = Color(0xFFFFF3B0).lerpTo(Color(0xFFFF7B33), sunsetAmount)
            val r = w * (0.055f + 0.045f * sunsetAmount)
            drawCircle(sunColor.copy(alpha = celestialAlpha * 0.16f), radius = r * 2.4f, center = Offset(sx, sy))
            drawCircle(sunColor.copy(alpha = celestialAlpha * 0.26f), radius = r * 1.55f, center = Offset(sx, sy))
            drawCircle(sunColor.copy(alpha = celestialAlpha), radius = r, center = Offset(sx, sy))
        }

        if (showMoon) {
            val mx = (0.15f + 0.7f * moonP) * w
            val my = (0.52f - arcHeight(moonP) * 0.34f) * h
            val r = w * 0.045f
            drawCircle(Color(0xFFF5F0DC).copy(alpha = celestialAlpha), radius = r, center = Offset(mx, my))
            drawCircle(top, radius = r * 0.88f, center = Offset(mx + r * 0.5f, my - r * 0.3f))
        }

        if (resolved != ResolvedSkyWeather.CLEAR) {
            val cloudColor = if (resolved == ResolvedSkyWeather.RAIN) Color(0xFF39434F) else Color(0xFFD9DEE6)
            val cloudAlpha = if (resolved == ResolvedSkyWeather.RAIN) 0.95f else 0.8f
            clouds.forEachIndexed { index, (baseX, y, scale) ->
                val span = 0.18f * ((index % 3) + 1)
                val cx = (baseX + (driftCycle - 0.5f) * span) * w
                val cy = y * h
                val ow = w * 0.34f * scale
                val oh = h * 0.055f * scale
                drawOval(
                    color = cloudColor.copy(alpha = cloudAlpha),
                    topLeft = Offset(cx - ow * 0.5f, cy - oh * 0.5f),
                    size = Size(ow, oh),
                )
                drawOval(
                    color = cloudColor.copy(alpha = cloudAlpha * 0.85f),
                    topLeft = Offset(cx - ow * 0.42f, cy - oh * 0.95f),
                    size = Size(ow * 0.55f, oh * 0.9f),
                )
                drawOval(
                    color = cloudColor.copy(alpha = cloudAlpha * 0.85f),
                    topLeft = Offset(cx + ow * 0.08f, cy - oh * 0.8f),
                    size = Size(ow * 0.5f, oh * 0.85f),
                )
            }
        }

        if (resolved == ResolvedSkyWeather.RAIN) {
            val rainColor = Color.White.copy(alpha = 0.45f)
            drops.forEach { (x, seedY, speed) ->
                val y = ((seedY + rainCycle * speed) % 1f) * h
                val len = h * 0.028f * speed
                drawLine(
                    color = rainColor,
                    start = Offset(x * w, y),
                    end = Offset(x * w - len * 0.18f, y + len),
                    strokeWidth = 2.5f,
                    cap = StrokeCap.Round,
                )
            }
        }

        drawRect(scrim.copy(alpha = 0.16f))
    }
}
