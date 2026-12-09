package com.lotterysimulator.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lotterysimulator.domain.LotteryGame
import kotlinx.coroutines.flow.first

private val Context.simulatorSettings by preferencesDataStore(name = "simulator_settings")

class SettingsStore(context: Context) {
    private val store = context.applicationContext.simulatorSettings

    suspend fun load(): SimulatorSettings {
        val preferences = store.data.first()
        val defaults = SimulatorSettings()
        val gameName = preferences[DEFAULT_GAME]
        val lengthName = preferences[RUN_LENGTH]
        val speedName = preferences[SPEED]
        return SimulatorSettings(
            defaultGame = gameName?.let { runCatching { LotteryGame.valueOf(it) }.getOrNull() }
                ?: defaults.defaultGame,
            runLength = lengthName?.let { runCatching { RunLength.valueOf(it) }.getOrNull() }
                ?: defaults.runLength,
            soundEnabled = preferences[SOUND] ?: defaults.soundEnabled,
            speed = speedName?.let { runCatching { SimSpeed.valueOf(it) }.getOrNull() } ?: defaults.speed,
            quickPicksPerDraw = (preferences[QUICK_PICKS] ?: defaults.quickPicksPerDraw).coerceIn(0, 20),
            realSchedule = preferences[REAL_SCHEDULE] ?: defaults.realSchedule,
            drawsPerWeek = (preferences[DRAWS_PER_WEEK] ?: defaults.drawsPerWeek).coerceIn(1, 7),
            powerballJackpot = preferences[POWERBALL_JACKPOT] ?: defaults.powerballJackpot,
            megaMillionsJackpot = preferences[MEGA_MILLIONS_JACKPOT] ?: defaults.megaMillionsJackpot,
            superLottoJackpot = preferences[SUPERLOTTO_JACKPOT] ?: defaults.superLottoJackpot,
        )
    }

    suspend fun jackpot(game: LotteryGame): Long = load().jackpot(game)

    suspend fun save(settings: SimulatorSettings) {
        store.edit { preferences ->
            preferences[DEFAULT_GAME] = settings.defaultGame.name
            preferences[RUN_LENGTH] = settings.runLength.name
            preferences[SOUND] = settings.soundEnabled
            preferences[SPEED] = settings.speed.name
            preferences[QUICK_PICKS] = settings.quickPicksPerDraw.coerceIn(0, 20)
            preferences[REAL_SCHEDULE] = settings.realSchedule
            preferences[DRAWS_PER_WEEK] = settings.drawsPerWeek.coerceIn(1, 7)
            preferences[POWERBALL_JACKPOT] = settings.powerballJackpot.coerceAtLeast(0L)
            preferences[MEGA_MILLIONS_JACKPOT] = settings.megaMillionsJackpot.coerceAtLeast(0L)
            preferences[SUPERLOTTO_JACKPOT] = settings.superLottoJackpot.coerceAtLeast(0L)
        }
    }

    private companion object {
        val DEFAULT_GAME = stringPreferencesKey("default_game")
        val RUN_LENGTH = stringPreferencesKey("run_length")
        val SOUND = booleanPreferencesKey("sound_enabled")
        val SPEED = stringPreferencesKey("sim_speed")
        val QUICK_PICKS = intPreferencesKey("quick_picks_per_draw")
        val REAL_SCHEDULE = booleanPreferencesKey("real_schedule")
        val DRAWS_PER_WEEK = intPreferencesKey("draws_per_week")
        val POWERBALL_JACKPOT = longPreferencesKey("powerball_jackpot")
        val MEGA_MILLIONS_JACKPOT = longPreferencesKey("mega_millions_jackpot")
        val SUPERLOTTO_JACKPOT = longPreferencesKey("superlotto_jackpot")
    }
}
