package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.sim.ControlMode
import com.example.sim.DrawDistance
import com.example.sim.TransmissionMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "rota_brasil_settings")

data class GameSettings(
    val controlMode: ControlMode = ControlMode.WHEEL,
    val transmissionMode: TransmissionMode = TransmissionMode.AUTO,
    val drawDistance: DrawDistance = DrawDistance.MEDIUM,
    val shadowsEnabled: Boolean = true,
    val realtimeMirrors: Boolean = true,
    val trafficDensity: Float = 0.65f,
    val targetFps: Int = 60,
    val ecoMode: Boolean = false,
    val pxChannel: Int = 5,
    val engineVolume: Float = 0.75f,
    val effectsVolume: Float = 0.80f,
    val radioVolume: Float = 0.65f,
    val mp3Volume: Float = 0.80f,
)

class GameSettingsStore(private val context: Context) {

    private object Keys {
        val CONTROL_MODE = stringPreferencesKey("control_mode")
        val TRANSMISSION_MODE = stringPreferencesKey("transmission_mode")
        val DRAW_DISTANCE = stringPreferencesKey("draw_distance")
        val SHADOWS_ENABLED = booleanPreferencesKey("shadows_enabled")
        val REALTIME_MIRRORS = booleanPreferencesKey("realtime_mirrors")
        val TRAFFIC_DENSITY = floatPreferencesKey("traffic_density")
        val TARGET_FPS = intPreferencesKey("target_fps")
        val ECO_MODE = booleanPreferencesKey("eco_mode")
        val PX_CHANNEL = intPreferencesKey("px_channel")
        val ENGINE_VOLUME = floatPreferencesKey("engine_volume")
        val EFFECTS_VOLUME = floatPreferencesKey("effects_volume")
        val RADIO_VOLUME = floatPreferencesKey("radio_volume")
        val MP3_VOLUME = floatPreferencesKey("mp3_volume")
    }

    val settingsFlow: Flow<GameSettings> = context.settingsDataStore.data.map { prefs ->
        GameSettings(
            controlMode = runCatching {
                ControlMode.valueOf(prefs[Keys.CONTROL_MODE] ?: ControlMode.WHEEL.name)
            }.getOrDefault(ControlMode.WHEEL),
            transmissionMode = runCatching {
                TransmissionMode.valueOf(prefs[Keys.TRANSMISSION_MODE] ?: TransmissionMode.AUTO.name)
            }.getOrDefault(TransmissionMode.AUTO),
            drawDistance = runCatching {
                DrawDistance.valueOf(prefs[Keys.DRAW_DISTANCE] ?: DrawDistance.MEDIUM.name)
            }.getOrDefault(DrawDistance.MEDIUM),
            shadowsEnabled = prefs[Keys.SHADOWS_ENABLED] ?: true,
            realtimeMirrors = prefs[Keys.REALTIME_MIRRORS] ?: true,
            trafficDensity = prefs[Keys.TRAFFIC_DENSITY] ?: 0.65f,
            targetFps = prefs[Keys.TARGET_FPS] ?: 60,
            ecoMode = prefs[Keys.ECO_MODE] ?: false,
            pxChannel = prefs[Keys.PX_CHANNEL] ?: 5,
            engineVolume = prefs[Keys.ENGINE_VOLUME] ?: 0.75f,
            effectsVolume = prefs[Keys.EFFECTS_VOLUME] ?: 0.80f,
            radioVolume = prefs[Keys.RADIO_VOLUME] ?: 0.65f,
            mp3Volume = prefs[Keys.MP3_VOLUME] ?: 0.80f,
        )
    }

    suspend fun updateSettings(transform: (GameSettings) -> GameSettings): GameSettings {
        lateinit var updated: GameSettings
        context.settingsDataStore.edit { prefs ->
            val current = GameSettings(
                controlMode = runCatching {
                    ControlMode.valueOf(prefs[Keys.CONTROL_MODE] ?: ControlMode.WHEEL.name)
                }.getOrDefault(ControlMode.WHEEL),
                transmissionMode = runCatching {
                    TransmissionMode.valueOf(prefs[Keys.TRANSMISSION_MODE] ?: TransmissionMode.AUTO.name)
                }.getOrDefault(TransmissionMode.AUTO),
                drawDistance = runCatching {
                    DrawDistance.valueOf(prefs[Keys.DRAW_DISTANCE] ?: DrawDistance.MEDIUM.name)
                }.getOrDefault(DrawDistance.MEDIUM),
                shadowsEnabled = prefs[Keys.SHADOWS_ENABLED] ?: true,
                realtimeMirrors = prefs[Keys.REALTIME_MIRRORS] ?: true,
                trafficDensity = prefs[Keys.TRAFFIC_DENSITY] ?: 0.65f,
                targetFps = prefs[Keys.TARGET_FPS] ?: 60,
                ecoMode = prefs[Keys.ECO_MODE] ?: false,
                pxChannel = prefs[Keys.PX_CHANNEL] ?: 5,
                engineVolume = prefs[Keys.ENGINE_VOLUME] ?: 0.75f,
                effectsVolume = prefs[Keys.EFFECTS_VOLUME] ?: 0.80f,
                radioVolume = prefs[Keys.RADIO_VOLUME] ?: 0.65f,
                mp3Volume = prefs[Keys.MP3_VOLUME] ?: 0.80f,
            )
            val next = transform(current)
            updated = next
            prefs[Keys.CONTROL_MODE] = next.controlMode.name
            prefs[Keys.TRANSMISSION_MODE] = next.transmissionMode.name
            prefs[Keys.DRAW_DISTANCE] = next.drawDistance.name
            prefs[Keys.SHADOWS_ENABLED] = next.shadowsEnabled
            prefs[Keys.REALTIME_MIRRORS] = next.realtimeMirrors
            prefs[Keys.TRAFFIC_DENSITY] = next.trafficDensity
            prefs[Keys.TARGET_FPS] = next.targetFps
            prefs[Keys.ECO_MODE] = next.ecoMode
            prefs[Keys.PX_CHANNEL] = next.pxChannel
            prefs[Keys.ENGINE_VOLUME] = next.engineVolume
            prefs[Keys.EFFECTS_VOLUME] = next.effectsVolume
            prefs[Keys.RADIO_VOLUME] = next.radioVolume
            prefs[Keys.MP3_VOLUME] = next.mp3Volume
        }
        return updated
    }
}
