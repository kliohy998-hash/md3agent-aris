package dev.huecoder.md3agent.feature.sky

import dev.huecoder.md3agent.data.settings.SkyWeatherMode
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.sin

// Halis animated sky: pure time-of-day logic (no Android/Compose deps, unit-testable).
// Phases by device local time:
//   00:00-05:00 deep night with stars
//   05:00-07:00 dawn (sun rising)
//   07:00-17:30 day (blue sky)
//   17:30-19:00 sunset (low sun, orange/pink/purple)
//   19:00-24:00 night (dark sky, stars, moon)
// Weather modes AUTO/CLEAR/CLOUDY/RAIN are resolved here; AUTO intentionally
// means "by time only" because the app has no location permission and does not
// pretend to know real rain. The user picks Rain/Cloudy manually in Settings.

enum class SkyPhase(val isDark: Boolean) {
    NIGHT_DEEP(true),
    DAWN(false),
    DAY(false),
    SUNSET(false),
    NIGHT(true),
}

enum class ResolvedSkyWeather { CLEAR, CLOUDY, RAIN }

const val SKY_DAWN_START_MINUTE = 5 * 60
const val SKY_DAY_START_MINUTE = 7 * 60
const val SKY_SUNSET_START_MINUTE = 17 * 60 + 30
const val SKY_NIGHT_START_MINUTE = 19 * 60

fun phaseForMinuteOfDay(minuteOfDay: Int): SkyPhase {
    val minute = minuteOfDay.coerceIn(0, 1439)
    return when {
        minute < SKY_DAWN_START_MINUTE -> SkyPhase.NIGHT_DEEP
        minute < SKY_DAY_START_MINUTE -> SkyPhase.DAWN
        minute < SKY_SUNSET_START_MINUTE -> SkyPhase.DAY
        minute < SKY_NIGHT_START_MINUTE -> SkyPhase.SUNSET
        else -> SkyPhase.NIGHT
    }
}

fun resolveSkyWeather(mode: SkyWeatherMode): ResolvedSkyWeather = when (mode) {
    SkyWeatherMode.AUTO, SkyWeatherMode.CLEAR -> ResolvedSkyWeather.CLEAR
    SkyWeatherMode.CLOUDY -> ResolvedSkyWeather.CLOUDY
    SkyWeatherMode.RAIN -> ResolvedSkyWeather.RAIN
}

/** 0 at 05:00, 0.5 at 12:00, 1 at 19:00. Drives the sun arc. */
fun sunProgress(minuteOfDay: Int): Float {
    val span = (SKY_NIGHT_START_MINUTE - SKY_DAWN_START_MINUTE).toFloat()
    return ((minuteOfDay - SKY_DAWN_START_MINUTE).coerceIn(0, span.toInt())).toFloat() / span
}

/** 0 at 19:00, 0.5 at 00:00, 1 at 05:00 (wraps midnight). Drives the moon arc. */
fun moonProgress(minuteOfDay: Int): Float {
    val sinceNightStart = ((minuteOfDay - SKY_NIGHT_START_MINUTE) % 1440 + 1440) % 1440
    val span = 10 * 60f
    return sinceNightStart.coerceAtMost(span.toInt()).toFloat() / span
}

/** Sun/moon arc height: 0 at horizon ends, 1 at mid-arc. */
fun arcHeight(progress: Float): Float = sin(progress.coerceIn(0f, 1f) * PI).toFloat()

fun currentMinuteOfDay(): Int {
    val now = Calendar.getInstance()
    return now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
}
