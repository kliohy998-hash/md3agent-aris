package dev.huecoder.md3agent.feature.sky

import dev.huecoder.md3agent.data.settings.SkyWeatherMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SkyModelsTest {
    @Test
    fun phasesFollowTheClock() {
        assertEquals(SkyPhase.NIGHT_DEEP, phaseForMinuteOfDay(0))
        assertEquals(SkyPhase.NIGHT_DEEP, phaseForMinuteOfDay(299))
        assertEquals(SkyPhase.DAWN, phaseForMinuteOfDay(300))
        assertEquals(SkyPhase.DAWN, phaseForMinuteOfDay(419))
        assertEquals(SkyPhase.DAY, phaseForMinuteOfDay(420))
        assertEquals(SkyPhase.DAY, phaseForMinuteOfDay(1049))
        assertEquals(SkyPhase.SUNSET, phaseForMinuteOfDay(1050))
        assertEquals(SkyPhase.SUNSET, phaseForMinuteOfDay(1139))
        assertEquals(SkyPhase.NIGHT, phaseForMinuteOfDay(1140))
        assertEquals(SkyPhase.NIGHT, phaseForMinuteOfDay(1439))
    }

    @Test
    fun nightPhasesAreDark() {
        assertTrue(phaseForMinuteOfDay(60).isDark)
        assertTrue(phaseForMinuteOfDay(1380).isDark)
        assertTrue(!phaseForMinuteOfDay(720).isDark)
        assertTrue(!phaseForMinuteOfDay(1080).isDark)
    }

    @Test
    fun weatherModesResolveHonestly() {
        assertEquals(ResolvedSkyWeather.CLEAR, resolveSkyWeather(SkyWeatherMode.AUTO))
        assertEquals(ResolvedSkyWeather.CLEAR, resolveSkyWeather(SkyWeatherMode.CLEAR))
        assertEquals(ResolvedSkyWeather.CLOUDY, resolveSkyWeather(SkyWeatherMode.CLOUDY))
        assertEquals(ResolvedSkyWeather.RAIN, resolveSkyWeather(SkyWeatherMode.RAIN))
    }

    @Test
    fun sunAndMoonProgress() {
        assertEquals(0f, sunProgress(300), 0.001f)
        assertEquals(0.5f, sunProgress(720), 0.001f)
        assertEquals(1f, sunProgress(1140), 0.001f)
        assertEquals(0f, moonProgress(1140), 0.001f)
        assertEquals(0.5f, moonProgress(0), 0.001f)
        assertEquals(1f, moonProgress(300), 0.001f)
        assertEquals(0f, arcHeight(0f), 0.001f)
        assertEquals(1f, arcHeight(0.5f), 0.001f)
        assertEquals(0f, arcHeight(1f), 0.001f)
    }
}
