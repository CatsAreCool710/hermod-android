// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.settings

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** The engine noise suppressor's strength, in the engine: off, or low, medium or high. */
@Serializable
enum class EngineNoise { @SerialName("off") OFF, @SerialName("low") LOW, @SerialName("medium") MEDIUM, @SerialName("high") HIGH }

/** What other conversations' voices do while you talk. */
@Serializable
/** Voice quality: Auto, which steps down when the connection cannot keep up, or one kept to. */
enum class QualityChoice {
    @SerialName("auto") AUTO, @SerialName("minimal") MINIMAL, @SerialName("ultra_low") ULTRA_LOW, @SerialName("very_low") VERY_LOW,
    @SerialName("low") LOW, @SerialName("medium") MEDIUM, @SerialName("standard") STANDARD, @SerialName("high") HIGH,
    @SerialName("uhq") UHQ,
}

/** How quiet a voice voice activity still hears: low for a noisy room, high for a quiet one. */
enum class VoxSensitivity {
    @SerialName("lowest") LOWEST,
    @SerialName("very_low") VERY_LOW,
    @SerialName("low") LOW,
    @SerialName("medium") MEDIUM,
    @SerialName("high") HIGH,
    @SerialName("very_high") VERY_HIGH,
}

/** When the phone cannot keep up with the microphone's processing: turn it off, warn, or neither. */
enum class WhenTooSlow { @SerialName("turn_off") TURN_OFF, @SerialName("warn") WARN, @SerialName("nothing") NOTHING }

/** Half: while you talk, everything else is silent except your own turn's tones. */
enum class Duplex { @SerialName("full") FULL, @SerialName("half") HALF }

enum class WhileTalking { @SerialName("play") PLAY, @SerialName("quieter") QUIETER, @SerialName("silent") SILENT }

/** The parts of the engine's audio settings (audio.json) this phone shows. Others are kept as they are. */
@Serializable
data class EngineAudioSettings(
    @SerialName("hear_yourself") val hearYourself: Boolean = false,
    @SerialName("noise_suppression") val noise: EngineNoise = EngineNoise.OFF,
    @SerialName("while_talking") val whileTalking: WhileTalking = WhileTalking.QUIETER,
    @SerialName("sounds_off") val soundsOff: Set<String> = emptySet(),
    @SerialName("sounds_volume") val soundsVolume: Int = 50,
    @SerialName("away_minutes") val awayMinutes: Int = 10,
    @SerialName("quality") val quality: QualityChoice = QualityChoice.AUTO,
    /** How long each voice packet is, in ms: 0 for automatic, or 10, 20 or 40. */
    @SerialName("packet_ms") val packetMs: Int = 0,
    @SerialName("duplex") val duplex: Duplex = Duplex.FULL,
    /** Missed turns play this much faster, in percent, keeping their pitch. */
    @SerialName("replay_speed") val replaySpeed: Int = 100,
    /** Hermod's own echo canceller and automatic gain, in the engine. */
    @SerialName("echo_cancellation") val echoCancellation: Boolean = false,
    @SerialName("auto_gain") val autoGain: Boolean = false,
    @SerialName("when_too_slow") val whenTooSlow: WhenTooSlow = WhenTooSlow.TURN_OFF,
    @SerialName("vox_sensitivity") val voxSensitivity: VoxSensitivity = VoxSensitivity.MEDIUM,
    /** How long after you stop speaking a voice-activity turn ends. */
    @SerialName("vox_hang_ms") val voxHangMs: Int = 1000,
    /** The microphone's volume, in percent, 0 to 200: before echo, noise and gain. */
    @SerialName("mic_volume") val micVolume: Int = 100,
    /** Everything the engine plays, voices and sounds, in percent, 0 to 100. */
    @SerialName("output_volume") val outputVolume: Int = 100,
)

/**
 * The engine's audio settings, read through hermod-mobile and changed a key at a time, so
 * what this phone doesn't show (volumes per conversation) stays as it is.
 */
object EngineAudio {
    private const val TAG = "HermodSettings"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mutable = MutableStateFlow(EngineAudioSettings())
    val settings: StateFlow<EngineAudioSettings> = mutable.asStateFlow()

    fun load() {
        runCatching { json.decodeFromString<EngineAudioSettings>(uniffi.hermod_mobile.audioSettings()) }
            .onSuccess { mutable.value = it }
            .onFailure { Log.w(TAG, "audio settings would not read: ${it.javaClass.simpleName}") }
    }

    /** Changes them as [change] says, and keeps the keys that changed. */
    fun update(change: (EngineAudioSettings) -> EngineAudioSettings) {
        val before = json.encodeToJsonElement(EngineAudioSettings.serializer(), mutable.value) as JsonObject
        val next = change(mutable.value)
        val after = json.encodeToJsonElement(EngineAudioSettings.serializer(), next) as JsonObject
        val patch = JsonObject(after.filter { (k, v): Map.Entry<String, JsonElement> -> before[k] != v })
        if (patch.isEmpty()) return
        val problem = uniffi.hermod_mobile.updateAudioSettings(patch.toString())
        if (problem != null) {
            Log.w(TAG, "audio settings not changed: $problem")
            return
        }
        mutable.value = next
    }
}
