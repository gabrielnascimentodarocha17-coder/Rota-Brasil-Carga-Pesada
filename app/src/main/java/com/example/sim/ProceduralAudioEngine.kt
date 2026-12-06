package com.example.sim

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

enum class SoundEffectType {
    ENGINE_START,
    ENGINE_STOP,
    AIR_BRAKE,
    TURN_SIGNAL_TICK,
    REVERSE_BEEP,
    GEAR_SHIFT,
    TURBO_BLOWOFF,
    TRAILER_COUPLE,
    HOSE_CONNECT,
    POTHOLE_THUD,
    RADAR_BEEP,
    TOLL_CHIME,
    REFUEL_CLICK,
    WORKSHOP_WRENCH,
    CARGO_LOADED,
    FREIGHT_DELIVERED,
    UI_CLICK,
}

private class SfxVoice(
    val type: SoundEffectType,
    val totalSamples: Int,
) {
    var pos: Int = 0
    var phaseA: Double = 0.0
    var phaseB: Double = 0.0
    var lp: Double = 0.0
}

/**
 * Motor de áudio 100% offline a 44.1 kHz:
 * - Síntese multi-harmônica de motor diesel (audível em alto-falantes de celular e fones),
 *   turbo assobiando sob carga, freio motor, rolagem de pneus na pista e buzina a ar bitrem.
 * - Mixer polifônico de efeitos (ignição, freio a ar, seta, ré, marchas, engate, buracos, radar, clima, UI).
 * - Gestão de foco de áudio e pausa/retomada limpa com o ciclo de vida.
 */
class ProceduralAudioEngine(private val context: Context) {

    companion object {
        private const val SAMPLE_RATE = 22050
        private const val CHUNK_SAMPLES = 512
        private const val MAX_ACTIVE_VOICES = 14
    }

    private var audioTrack: AudioTrack? = null
    private var synthJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null
    private var resumeMp3OnForeground = false

    private val pendingEffects = ConcurrentLinkedQueue<SoundEffectType>()
    private val activeVoices = ArrayList<SfxVoice>(MAX_ACTIVE_VOICES)

    @Volatile var currentRpm: Float = 720f
    @Volatile var throttleLevel: Float = 0f
    @Volatile var speedKmh: Float = 0f
    @Volatile var surfaceIsDirt: Boolean = false
    @Volatile var engineBrakeOn: Boolean = false
    @Volatile var directedExhaust: Boolean = false
    @Volatile var hornPressed: Boolean = false
    @Volatile var pxStaticPulse: Float = 0f
    @Volatile var engineVolume: Float = 0.75f
    @Volatile var effectsVolume: Float = 0.80f
    @Volatile var radioVolume: Float = 0.65f
    @Volatile var mp3Volume: Float = 0.80f
    @Volatile var isDrivingActive: Boolean = false
    @Volatile var rainIntensity: Float = 0f
    @Volatile var thunderPulse: Float = 0f
    @Volatile var isAppPaused: Boolean = false
    @Volatile private var keepAliveTicks: Int = 0
    @Volatile private var turnTickPolarity: Boolean = false
    private var noiseSeed: Int = 0x13579BDF

    private fun nextNoiseSigned(): Double {
        noiseSeed = noiseSeed * 1664525 + 1013904223
        return ((noiseSeed shr 16).toShort().toDouble()) / 65536.0
    }

    private fun fastSoftTanh(x: Double): Double {
        val c = x.coerceIn(-3.0, 3.0)
        val c2 = c * c
        return c * (27.0 + c2) / (27.0 + 9.0 * c2)
    }

    private val playlist = mutableListOf<Uri>()
    private var currentTrackIndex = 0
    var currentTrackTitle: String = "Nenhuma música selecionada"
        private set
    var isMp3Playing: Boolean = false
        private set

    fun startSynth(scope: CoroutineScope) {
        if (synthJob?.isActive == true) return
        audioManager = runCatching { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()

        synthJob = scope.launch(Dispatchers.Default) {
            var track: AudioTrack? = null
            var hasRequestedFocus = false

            val buffer = ShortArray(CHUNK_SAMPLES)
            var firingPhase = 0.0
            var turboPhase = 0.0
            var hornPhaseA = 0.0
            var hornPhaseB = 0.0
            var thunderPhase = 0.0
            var rainLp = 0.0
            var exhaustLp = 0.0
            var roadLp = 0.0
            var smoothedRpm = 720.0
            var smoothedThrottle = 0.0
            var turboSpool = 0.0
            var prevTurboSpool = 0.0

            while (isActive) {
                if (isAppPaused) {
                    if (track?.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        runCatching { track?.pause() }
                    }
                    delay(60L)
                    continue
                }

                drainPendingEffects()

                val needsAudio = isDrivingActive ||
                    activeVoices.isNotEmpty() ||
                    hornPressed ||
                    pxStaticPulse > 0.01f ||
                    rainIntensity > 0.04f ||
                    thunderPulse > 0.01f

                if (needsAudio) {
                    keepAliveTicks = 18 // ~420ms de cauda antes de pausar o stream em silêncio
                } else if (keepAliveTicks > 0) {
                    keepAliveTicks--
                } else {
                    if (track?.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        runCatching { track?.pause() }
                    }
                    delay(48L)
                    continue
                }

                if (!hasRequestedFocus) {
                    hasRequestedFocus = true
                    requestAudioFocus()
                }

                if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
                    track = buildAudioTrack()
                    audioTrack = track
                    if (track == null) {
                        delay(150L)
                        continue
                    }
                }
                if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                    runCatching { track.play() }
                }

                val targetRpm = currentRpm.coerceIn(600f, 2400f).toDouble()
                val targetThr = throttleLevel.coerceIn(0f, 1f).toDouble()
                smoothedRpm += (targetRpm - smoothedRpm) * 0.16
                smoothedThrottle += (targetThr - smoothedThrottle) * 0.22

                // Spool do turbo e detecção de alívio (blow-off) ao tirar o pé em alta rotação
                val targetSpool = smoothedThrottle * ((smoothedRpm - 820.0) / 1450.0).coerceIn(0.0, 1.0)
                turboSpool += (targetSpool - turboSpool) * 0.12
                if (isDrivingActive && prevTurboSpool > 0.42 && targetSpool < prevTurboSpool - 0.26) {
                    enqueueVoice(SoundEffectType.TURBO_BLOWOFF)
                }
                prevTurboSpool = turboSpool

                // Frequência de explosão de um diesel 6 cilindros (3 explosões por volta)
                val firingFreq = (smoothedRpm / 60.0) * 3.0 // 36 Hz @ 720 RPM -> 120 Hz @ 2400 RPM
                val bassGain = if (directedExhaust) 1.38 else 1.0
                val loadGain = 0.72 + smoothedThrottle * 0.55
                val absSpeed = abs(speedKmh).toDouble()
                val engVol = engineVolume.coerceIn(0f, 1f).toDouble()
                val sfxVol = effectsVolume.coerceIn(0f, 1f).toDouble()
                val radVol = radioVolume.coerceIn(0f, 1f).toDouble()
                val hornActive = hornPressed
                val pxActive = pxStaticPulse > 0.008f
                val rainAmt = rainIntensity.coerceIn(0f, 1f).toDouble()
                val jakeActive = engineBrakeOn && smoothedRpm > 900.0 && smoothedThrottle < 0.12 && absSpeed > 8.0

                for (i in buffer.indices) {
                    var sample = 0.0

                    // 1. Motor Diesel + Turbo + Freio Motor
                    if (isDrivingActive) {
                        firingPhase += (2.0 * PI * firingFreq) / SAMPLE_RATE
                        if (firingPhase > 2.0 * PI * 16.0) firingPhase -= 2.0 * PI * 16.0

                        // Stack harmônico com forte presença em 72–450 Hz para soar encorpado em alto-falantes de celular
                        val f1 = sin(firingPhase) * 0.26
                        val f2 = sin(firingPhase * 2.0) * 0.46 * bassGain
                        val f3 = sin(firingPhase * 3.0 + 0.4) * 0.34
                        val f4 = sin(firingPhase * 4.0 + 0.9) * 0.24
                        val f6 = sin(firingPhase * 6.0) * (0.11 + smoothedThrottle * 0.12)

                        val white = nextNoiseSigned()
                        exhaustLp = exhaustLp * 0.84 + white * 0.16
                        val exhaustGrit = exhaustLp * (if (jakeActive) 0.72 else (0.18 + smoothedThrottle * 0.26))
                        val jakeBark = if (jakeActive) sin(firingPhase * 1.5) * 0.36 else 0.0

                        val dieselRaw = (f1 + f2 + f3 + f4 + f6 + exhaustGrit + jakeBark) * loadGain
                        val dieselBody = fastSoftTanh(dieselRaw * 0.95) * 0.58

                        // Assobio progressivo da turbina (1.1 kHz .. 3.4 kHz)
                        val turboFreq = 1120.0 + turboSpool * 2280.0
                        turboPhase += (2.0 * PI * turboFreq) / SAMPLE_RATE
                        if (turboPhase > 2.0 * PI) turboPhase -= 2.0 * PI
                        val turboWhistle = sin(turboPhase) * turboSpool * 0.11

                        sample += (dieselBody + turboWhistle) * engVol

                        // Ruído de rolagem dos pneus no asfalto / terra em velocidade
                        if (absSpeed > 6.0) {
                            val roadSpeedRatio = ((absSpeed - 6.0) / 100.0).coerceIn(0.0, 1.0)
                            val roadWhite = nextNoiseSigned()
                            val lpAlpha = if (surfaceIsDirt) 0.74 else 0.88
                            roadLp = roadLp * lpAlpha + roadWhite * (1.0 - lpAlpha)
                            sample += roadLp * (if (surfaceIsDirt) 0.24 else 0.13) * roadSpeedRatio * sfxVol
                        }
                    }

                    // 2. Buzina Bitrem a Ar (dupla corneta harmonizada)
                    if (hornActive) {
                        hornPhaseA += (2.0 * PI * 311.0) / SAMPLE_RATE
                        hornPhaseB += (2.0 * PI * 392.0) / SAMPLE_RATE
                        if (hornPhaseA > 2.0 * PI) hornPhaseA -= 2.0 * PI
                        if (hornPhaseB > 2.0 * PI) hornPhaseB -= 2.0 * PI
                        val hornWave = sin(hornPhaseA) * 0.5 + sin(hornPhaseB) * 0.5 +
                            sin(hornPhaseA * 2.0) * 0.16 + sin(hornPhaseB * 2.0) * 0.14
                        sample += fastSoftTanh(hornWave * 1.1) * 0.42 * sfxVol
                    }

                    // 3. Chuva no teto & trovoadas (controlado pelo slider de Rádio & Clima)
                    if (rainAmt > 0.04) {
                        val white = nextNoiseSigned()
                        rainLp = rainLp * 0.82 + white * 0.18
                        sample += rainLp * 0.28 * rainAmt * radVol
                    }

                    if (thunderPulse > 0.01f) {
                        thunderPhase += (2.0 * PI * 58.0) / SAMPLE_RATE
                        if (thunderPhase > 2.0 * PI) thunderPhase -= 2.0 * PI
                        val boom = sin(thunderPhase) * 0.65 + sin(thunderPhase * 1.7) * 0.35 + nextNoiseSigned() * 0.55
                        sample += boom * 0.46 * thunderPulse * radVol
                        thunderPulse *= 0.99992f
                    }

                    if (pxActive) {
                        sample += nextNoiseSigned() * 0.42 * pxStaticPulse * radVol
                        pxStaticPulse *= 0.9991f
                    }

                    // 4. Mixer Polifônico de Efeitos Discretos (Ignição, Ar, Seta, Ré, Marchas, Carreta, Pista, Menus)
                    if (activeVoices.isNotEmpty()) {
                        var sfxMix = 0.0
                        var idx = activeVoices.size - 1
                        while (idx >= 0) {
                            val v = activeVoices[idx]
                            sfxMix += renderVoiceSample(v)
                            v.pos++
                            if (v.pos >= v.totalSamples) {
                                activeVoices.removeAt(idx)
                            }
                            idx--
                        }
                        sample += sfxMix * sfxVol
                    }

                    // Soft limiter para evitar qualquer distorção/clipping ao somar múltiplas vozes
                    val softLimited = fastSoftTanh(sample * 1.05)
                    buffer[i] = (softLimited * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                }

                track.write(buffer, 0, buffer.size)
            }
        }
    }

    private fun buildAudioTrack(): AudioTrack? {
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(CHUNK_SAMPLES * 2)
        val bufBytes = maxOf(minBuf * 2, CHUNK_SAMPLES * 4)

        return runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
                .also { it.play() }
        }.getOrNull()
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAcceptsDelayedFocusGain(true)
                    .setOnAudioFocusChangeListener { change ->
                        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                            hornPressed = false
                        }
                    }
                    .build().also { focusRequest = it }
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
            }
        }
    }

    fun onAppPause() {
        isAppPaused = true
        hornPressed = false
        runCatching {
            if (audioTrack?.playState == AudioTrack.PLAYSTATE_PLAYING) {
                audioTrack?.pause()
            }
        }
        runCatching {
            if (mediaPlayer?.isPlaying == true) {
                resumeMp3OnForeground = true
                mediaPlayer?.pause()
                isMp3Playing = false
            }
        }
    }

    fun onAppResume() {
        isAppPaused = false
        requestAudioFocus()
        runCatching {
            if (audioTrack?.state == AudioTrack.STATE_INITIALIZED && isDrivingActive) {
                audioTrack?.play()
            }
        }
        if (resumeMp3OnForeground) {
            resumeMp3OnForeground = false
            runCatching {
                mediaPlayer?.start()
                isMp3Playing = mediaPlayer?.isPlaying == true
            }
        }
    }

    fun playEffect(type: SoundEffectType) {
        if (isAppPaused) return
        pendingEffects.offer(type)
        keepAliveTicks = 18
    }

    private fun drainPendingEffects() {
        while (true) {
            val type = pendingEffects.poll() ?: break
            enqueueVoice(type)
        }
    }

    private fun enqueueVoice(type: SoundEffectType) {
        if (activeVoices.size >= MAX_ACTIVE_VOICES) {
            activeVoices.removeAt(0)
        }
        val durationSec = when (type) {
            SoundEffectType.ENGINE_START -> 0.60
            SoundEffectType.ENGINE_STOP -> 0.36
            SoundEffectType.AIR_BRAKE -> 0.30
            SoundEffectType.TURN_SIGNAL_TICK -> 0.045
            SoundEffectType.REVERSE_BEEP -> 0.22
            SoundEffectType.GEAR_SHIFT -> 0.14
            SoundEffectType.TURBO_BLOWOFF -> 0.24
            SoundEffectType.TRAILER_COUPLE -> 0.38
            SoundEffectType.HOSE_CONNECT -> 0.22
            SoundEffectType.POTHOLE_THUD -> 0.28
            SoundEffectType.RADAR_BEEP -> 0.34
            SoundEffectType.TOLL_CHIME -> 0.30
            SoundEffectType.REFUEL_CLICK -> 0.32
            SoundEffectType.WORKSHOP_WRENCH -> 0.44
            SoundEffectType.CARGO_LOADED -> 0.46
            SoundEffectType.FREIGHT_DELIVERED -> 0.72
            SoundEffectType.UI_CLICK -> 0.032
        }
        if (type == SoundEffectType.TURN_SIGNAL_TICK) {
            turnTickPolarity = !turnTickPolarity
        }
        activeVoices.add(SfxVoice(type, (SAMPLE_RATE * durationSec).toInt().coerceAtLeast(1)))
    }

    private fun renderVoiceSample(v: SfxVoice): Double {
        val t = v.pos.toDouble() / SAMPLE_RATE
        val progress = v.pos.toDouble() / v.totalSamples.toDouble()
        val inv = 1.0 - progress

        return when (v.type) {
            SoundEffectType.ENGINE_START -> {
                // Arranque elétrico ritmado (0..0.38s) + pega grave do diesel (0.38..0.60s)
                if (progress < 0.65) {
                    val crankPulse = 0.5 + 0.5 * sin(2.0 * PI * 7.5 * t)
                    v.phaseA += (2.0 * PI * 145.0) / SAMPLE_RATE
                    val noise = nextNoiseSigned() * 0.25
                    (sin(v.phaseA) * 0.35 + noise) * crankPulse * 0.52
                } else {
                    val flare = 1.0 - ((progress - 0.65) / 0.35)
                    v.phaseB += (2.0 * PI * (120.0 + flare * 55.0)) / SAMPLE_RATE
                    (sin(v.phaseB) * 0.55 + sin(v.phaseB * 2.0) * 0.32) * flare * 0.60
                }
            }
            SoundEffectType.ENGINE_STOP -> {
                val freq = 105.0 * inv + 42.0
                v.phaseA += (2.0 * PI * freq) / SAMPLE_RATE
                (sin(v.phaseA) * 0.5 + sin(v.phaseA * 2.0) * 0.28) * inv * 0.48
            }
            SoundEffectType.AIR_BRAKE -> {
                // Sopro pneumático forte (pssshhh!) com clique metálico no início
                val env = (1.0 - progress) * (1.0 - progress)
                val white = nextNoiseSigned()
                val hp = white - v.lp * 0.72
                v.lp = white
                val click = if (progress < 0.07) sin(2.0 * PI * 680.0 * t) * 0.35 else 0.0
                hp * env * 0.92 + click
            }
            SoundEffectType.TURN_SIGNAL_TICK -> {
                val freq = if (turnTickPolarity) 1180.0 else 940.0
                v.phaseA += (2.0 * PI * freq) / SAMPLE_RATE
                sin(v.phaseA) * (inv * inv) * 0.28
            }
            SoundEffectType.REVERSE_BEEP -> {
                val attack = (progress / 0.06).coerceAtMost(1.0)
                val release = ((1.0 - progress) / 0.12).coerceAtMost(1.0)
                v.phaseA += (2.0 * PI * 1080.0) / SAMPLE_RATE
                (sin(v.phaseA) * 0.75 + sin(v.phaseA * 2.0) * 0.15) * attack * release * 0.34
            }
            SoundEffectType.GEAR_SHIFT -> {
                // Engate mecânico duplo na caixa seca
                val env = inv * inv
                val f = if (progress < 0.45) 190.0 else 280.0
                v.phaseA += (2.0 * PI * f) / SAMPLE_RATE
                val knock = sin(v.phaseA) * 0.45 + nextNoiseSigned() * 0.22
                knock * env * 0.62
            }
            SoundEffectType.TURBO_BLOWOFF -> {
                val env = (1.0 - progress)
                val white = nextNoiseSigned()
                v.lp = v.lp * 0.65 + white * 0.35
                val flutter = 0.6 + 0.4 * sin(2.0 * PI * 28.0 * t)
                (white - v.lp) * env * flutter * 0.55
            }
            SoundEffectType.TRAILER_COUPLE -> {
                // Batida grave da quinta roda + trava pneumática
                val clankEnv = ((1.0 - progress * 2.4).coerceAtLeast(0.0))
                v.phaseA += (2.0 * PI * 130.0) / SAMPLE_RATE
                val clank = (sin(v.phaseA) + sin(v.phaseA * 2.3) * 0.5) * clankEnv * 0.55
                val air = if (progress > 0.35) nextNoiseSigned() * inv * 0.65 else 0.0
                clank + air
            }
            SoundEffectType.HOSE_CONNECT -> {
                val white = nextNoiseSigned()
                v.phaseA += (2.0 * PI * 540.0) / SAMPLE_RATE
                (white * 0.55 + sin(v.phaseA) * 0.25) * (inv * inv) * 0.75
            }
            SoundEffectType.POTHOLE_THUD -> {
                // Impacto pesado na suspensão + mola
                val f = 92.0 * inv + 46.0
                v.phaseA += (2.0 * PI * f) / SAMPLE_RATE
                (sin(v.phaseA) * 0.75 + nextNoiseSigned() * 0.35) * (inv * inv) * 0.68
            }
            SoundEffectType.RADAR_BEEP -> {
                val beepA = if (progress in 0.0..0.38 || progress in 0.54..0.95) 1.0 else 0.0
                v.phaseA += (2.0 * PI * 1640.0) / SAMPLE_RATE
                sin(v.phaseA) * beepA * 0.32
            }
            SoundEffectType.TOLL_CHIME -> {
                val f = if (progress < 0.45) 880.0 else 1318.5
                v.phaseA += (2.0 * PI * f) / SAMPLE_RATE
                sin(v.phaseA) * inv * 0.32
            }
            SoundEffectType.REFUEL_CLICK -> {
                v.phaseA += (2.0 * PI * (if (progress < 0.3) 620.0 else 880.0)) / SAMPLE_RATE
                val flow = nextNoiseSigned() * 0.25 * inv
                sin(v.phaseA) * (1.0 - progress * 0.7) * 0.25 + flow
            }
            SoundEffectType.WORKSHOP_WRENCH -> {
                // Chave pneumática dupla (zzzt-zzzt)
                val pulse = if (progress in 0.05..0.38 || progress in 0.52..0.88) 1.0 else 0.0
                v.phaseA += (2.0 * PI * 240.0) / SAMPLE_RATE
                val grit = nextNoiseSigned() * 0.35
                (sin(v.phaseA) * 0.38 + sin(v.phaseA * 3.0) * 0.22 + grit) * pulse * 0.45
            }
            SoundEffectType.CARGO_LOADED -> {
                val f = when {
                    progress < 0.33 -> 523.25
                    progress < 0.66 -> 659.25
                    else -> 783.99
                }
                v.phaseA += (2.0 * PI * f) / SAMPLE_RATE
                sin(v.phaseA) * (1.0 - progress * 0.45) * 0.32
            }
            SoundEffectType.FREIGHT_DELIVERED -> {
                val f = when {
                    progress < 0.22 -> 523.25
                    progress < 0.44 -> 659.25
                    progress < 0.66 -> 783.99
                    else -> 1046.50
                }
                v.phaseA += (2.0 * PI * f) / SAMPLE_RATE
                (sin(v.phaseA) * 0.75 + sin(v.phaseA * 2.0) * 0.18) * (1.0 - progress * 0.4) * 0.36
            }
            SoundEffectType.UI_CLICK -> {
                v.phaseA += (2.0 * PI * 920.0) / SAMPLE_RATE
                sin(v.phaseA) * (inv * inv) * 0.16
            }
        }
    }

    fun triggerPxStaticBurst() {
        pxStaticPulse = 1.0f
        keepAliveTicks = 18
    }

    fun triggerThunder(intensity: Float = 0.9f) {
        thunderPulse = intensity.coerceIn(0.35f, 1.0f)
        keepAliveTicks = 24
    }

    fun setMp3Playlist(uris: List<Uri>) {
        if (uris.isEmpty()) return
        playlist.clear()
        playlist.addAll(uris)
        currentTrackIndex = 0
        playCurrentTrack()
    }

    fun toggleMp3PlayPause() {
        val mp = mediaPlayer ?: run {
            if (playlist.isNotEmpty()) playCurrentTrack()
            return
        }
        if (mp.isPlaying) {
            mp.pause()
            isMp3Playing = false
        } else {
            mp.start()
            isMp3Playing = true
        }
    }

    fun nextMp3Track() {
        if (playlist.isEmpty()) return
        currentTrackIndex = (currentTrackIndex + 1) % playlist.size
        playCurrentTrack()
    }

    fun updateMp3Volume(vol: Float) {
        mp3Volume = vol
        runCatching { mediaPlayer?.setVolume(vol, vol) }
    }

    private fun playCurrentTrack() {
        val uri = playlist.getOrNull(currentTrackIndex) ?: return
        runCatching {
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer().apply {
                setDataSource(context, uri)
                setVolume(mp3Volume, mp3Volume)
                setOnCompletionListener { nextMp3Track() }
                prepare()
                start()
            }
            isMp3Playing = true
            currentTrackTitle = uri.lastPathSegment?.substringAfterLast('/') ?: "Faixa ${currentTrackIndex + 1}"
        }.onFailure {
            isMp3Playing = false
            currentTrackTitle = "Erro ao abrir MP3"
        }
    }

    fun release() {
        synthJob?.cancel()
        runCatching { audioTrack?.stop() }
        runCatching { audioTrack?.release() }
        audioTrack = null
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
            }
        }
    }
}
