package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.ui.theme.KotoEditorialTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

class KotoAudioEngine(context: Context?) {

    private val appContext = context?.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val sampleRate = 24000
    private var soundtrackJob: Job? = null
    private var auraHumJob: Job? = null

    private val _energy = MutableStateFlow(0f)
    val energy: StateFlow<Float> = _energy.asStateFlow()

    @Volatile
    private var isAuraHumActive = false

    fun startTrack(theme: KotoEditorialTheme) {
        stopTrack()
        soundtrackJob = scope.launch {
            runCatching {
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(2048)

                val track = createStreamingTrack(minBuf) ?: return@runCatching
                track.play()

                try {
                    when (theme) {
                        KotoEditorialTheme.LINEN -> synthesizeVinylKeys(track)
                        KotoEditorialTheme.MIDNIGHT -> synthesizeMidnightLofi(track)
                        KotoEditorialTheme.MATCHA -> synthesizeRainyWindow(track)
                        KotoEditorialTheme.DUSK -> synthesizeVelvetSynth(track)
                    }
                } finally {
                    runCatching {
                        track.stop()
                        track.release()
                    }
                }
            }
        }
    }

    fun stopTrack() {
        soundtrackJob?.cancel()
        soundtrackJob = null
        _energy.value = 0f
    }

    private suspend fun CoroutineScope.synthesizeVinylKeys(track: AudioTrack) {
        val chords = arrayOf(
            floatArrayOf(261.63f, 329.63f, 392.00f, 493.88f), // Cmaj7
            floatArrayOf(220.00f, 261.63f, 329.63f, 392.00f), // Am7
            floatArrayOf(174.61f, 220.00f, 261.63f, 329.63f), // Fmaj7
            floatArrayOf(196.00f, 246.94f, 293.66f, 392.00f)  // G6
        )
        val chordDurationSamples = (sampleRate * 3.6f).toInt()
        val chunkSize = 1024
        val buffer = ShortArray(chunkSize)
        var chordIdx = 0
        var sampleInChord = 0
        var lpState = 0f

        while (isActive) {
            val chord = chords[chordIdx % chords.size]
            if (sampleInChord == 0) {
                _energy.value = 0.9f
            }
            for (i in 0 until chunkSize) {
                val t = (sampleInChord + i).toFloat() / sampleRate
                var sum = 0f
                for (n in chord.indices) {
                    val noteStart = n * 0.04f
                    if (t >= noteStart) {
                        val dt = t - noteStart
                        val env = if (dt < 0.12f) {
                            (dt / 0.12f) * 0.075f
                        } else {
                            0.075f * exp(-(dt - 0.12f) * 1.35f)
                        }
                        val phase = (dt * chord[n]) % 1f
                        val tri = 4f * abs(phase - 0.5f) - 1f
                        sum += tri * env
                    }
                }
                // Simple low-pass filter around 720Hz
                lpState += 0.16f * (sum - lpState)
                // Soft vinyl crackle pop
                val crackle = if (Random.nextFloat() > 0.9985f) {
                    (Random.nextFloat() * 2f - 1f) * 0.045f
                } else 0f

                val out = ((lpState + crackle) * 0.85f).coerceIn(-0.95f, 0.95f)
                buffer[i] = (out * Short.MAX_VALUE).toInt().toShort()
            }
            track.write(buffer, 0, chunkSize)
            _energy.value = (_energy.value * 0.92f).coerceAtLeast(0.08f)
            sampleInChord += chunkSize
            if (sampleInChord >= chordDurationSamples) {
                sampleInChord = 0
                chordIdx++
            }
        }
    }

    private suspend fun CoroutineScope.synthesizeMidnightLofi(track: AudioTrack) {
        val chords = arrayOf(
            floatArrayOf(220.00f, 261.63f, 329.63f, 392.00f),
            floatArrayOf(174.61f, 220.00f, 261.63f, 329.63f),
            floatArrayOf(196.00f, 246.94f, 293.66f, 349.23f),
            floatArrayOf(164.81f, 196.00f, 246.94f, 293.66f)
        )
        val chordDurationSamples = (sampleRate * 3.15f).toInt()
        val chunkSize = 1024
        val buffer = ShortArray(chunkSize)
        var chordIdx = 0
        var sampleInChord = 0
        var lpState = 0f

        while (isActive) {
            val chord = chords[chordIdx % chords.size]
            if (sampleInChord == 0) {
                _energy.value = 1.0f
            }
            for (i in 0 until chunkSize) {
                val dt = (sampleInChord + i).toFloat() / sampleRate
                val env = if (dt < 0.35f) {
                    (dt / 0.35f) * 0.08f
                } else {
                    0.08f * exp(-(dt - 0.35f) * 1.45f)
                }
                var sum = 0f
                for (n in chord.indices) {
                    val f = chord[n]
                    val wave = if (n % 2 == 0) {
                        sin(2.0 * PI * f * dt).toFloat()
                    } else {
                        val p = (dt * f) % 1f
                        4f * abs(p - 0.5f) - 1f
                    }
                    sum += wave * env
                }
                lpState += 0.15f * (sum - lpState)
                val out = (lpState * 0.9f).coerceIn(-0.95f, 0.95f)
                buffer[i] = (out * Short.MAX_VALUE).toInt().toShort()
            }
            track.write(buffer, 0, chunkSize)
            _energy.value = (_energy.value * 0.92f).coerceAtLeast(0.1f)
            sampleInChord += chunkSize
            if (sampleInChord >= chordDurationSamples) {
                sampleInChord = 0
                chordIdx++
            }
        }
    }

    private suspend fun CoroutineScope.synthesizeRainyWindow(track: AudioTrack) {
        val chimes = floatArrayOf(523.25f, 587.33f, 659.25f, 783.99f)
        val chimeIntervalSamples = (sampleRate * 3.5f).toInt()
        val chunkSize = 1024
        val buffer = ShortArray(chunkSize)
        var b0 = 0f
        var b1 = 0f
        var b2 = 0f
        var sampleInChime = 0
        var currentChimeFreq = chimes[0]
        var lpRain = 0f

        while (isActive) {
            if (sampleInChime == 0) {
                currentChimeFreq = chimes[Random.nextInt(chimes.size)]
                _energy.value = 0.75f
            }
            for (i in 0 until chunkSize) {
                val w = Random.nextFloat() * 2f - 1f
                b0 = 0.997f * b0 + w * 0.029f
                b1 = 0.985f * b1 + w * 0.032f
                b2 = 0.950f * b2 + w * 0.048f
                val pink = (b0 + b1 + b2 + w * 0.015f) * 0.14f
                lpRain += 0.14f * (pink - lpRain)

                val dt = (sampleInChime + i).toFloat() / sampleRate
                val chimeEnv = if (dt < 0.08f) {
                    (dt / 0.08f) * 0.065f
                } else {
                    0.065f * exp(-(dt - 0.08f) * 1.7f)
                }
                val chime = sin(2.0 * PI * currentChimeFreq * dt).toFloat() * chimeEnv
                val out = (lpRain + chime).coerceIn(-0.95f, 0.95f)
                buffer[i] = (out * Short.MAX_VALUE).toInt().toShort()
            }
            track.write(buffer, 0, chunkSize)
            _energy.value = (_energy.value * 0.93f).coerceAtLeast(0.12f)
            sampleInChime += chunkSize
            if (sampleInChime >= chimeIntervalSamples) {
                sampleInChime = 0
            }
        }
    }

    private suspend fun CoroutineScope.synthesizeVelvetSynth(track: AudioTrack) {
        val droneFreqs = floatArrayOf(110f, 164.81f, 220f)
        val arp = floatArrayOf(329.63f, 392.00f, 493.88f, 587.33f, 493.88f)
        val arpIntervalSamples = (sampleRate * 0.82f).toInt()
        val chunkSize = 1024
        val buffer = ShortArray(chunkSize)
        var globalSample = 0L
        var sampleInArp = 0
        var arpStep = 0
        var lpDrone = 0f

        while (isActive) {
            val arpFreq = arp[arpStep % arp.size]
            if (sampleInArp == 0) {
                _energy.value = 0.85f
            }
            for (i in 0 until chunkSize) {
                val totalT = (globalSample + i).toFloat() / sampleRate
                var droneSum = 0f
                for (f in droneFreqs) {
                    val saw = 2f * ((totalT * f) % 1f) - 1f
                    droneSum += saw * 0.04f
                }
                lpDrone += 0.06f * (droneSum - lpDrone)

                val dt = (sampleInArp + i).toFloat() / sampleRate
                val arpEnv = if (dt < 0.07f) {
                    (dt / 0.07f) * 0.06f
                } else {
                    0.06f * exp(-(dt - 0.07f) * 2.4f)
                }
                val p = (dt * arpFreq) % 1f
                val tri = 4f * abs(p - 0.5f) - 1f
                val out = (lpDrone + tri * arpEnv).coerceIn(-0.95f, 0.95f)
                buffer[i] = (out * Short.MAX_VALUE).toInt().toShort()
            }
            track.write(buffer, 0, chunkSize)
            _energy.value = (_energy.value * 0.91f).coerceAtLeast(0.15f)
            globalSample += chunkSize
            sampleInArp += chunkSize
            if (sampleInArp >= arpIntervalSamples) {
                sampleInArp = 0
                arpStep++
            }
        }
    }

    // Tactile SFX: Lift-off pop/whoosh (280Hz -> 520Hz)
    fun playLiftOff() {
        playOneShot(durationSec = 0.12f) { t ->
            val progress = (t / 0.11f).coerceIn(0f, 1f)
            val freq = 280f * (520f / 280f).pow(progress)
            val env = if (t < 0.02f) (t / 0.02f) * 0.22f else 0.22f * exp(-(t - 0.02f) * 38f)
            sin(2.0 * PI * freq * t).toFloat() * env
        }
    }

    // Tactile SFX: Deep bassy Slam thud (140Hz -> 38Hz)
    fun playSlam() {
        playOneShot(durationSec = 0.26f) { t ->
            val progress = (t / 0.22f).coerceIn(0f, 1f)
            val freq = 140f * (38f / 140f).pow(progress)
            val env = 0.72f * exp(-t * 16f)
            sin(2.0 * PI * freq * t).toFloat() * env
        }
    }

    // Tactile SFX: Soft airy chime for Whisper / Resonate / Reaction / Blend
    fun playChime(freq: Float = 659.25f) {
        playOneShot(durationSec = 0.72f) { t ->
            val env = if (t < 0.025f) (t / 0.025f) * 0.24f else 0.24f * exp(-(t - 0.025f) * 6.5f)
            sin(2.0 * PI * freq * t).toFloat() * env
        }
    }

    // Tactile SFX: Dual-note harmonic chime for Aura Blend
    fun playAuraBlendChime() {
        playChime(587.33f)
        scope.launch {
            delay(110)
            playChime(880.0f)
        }
    }

    // Tactile SFX: Crisp double wood-tap Knock
    fun playKnock() {
        playOneShot(durationSec = 0.23f) { t ->
            var sample = 0f
            val offsets = floatArrayOf(0f, 0.14f)
            for (offset in offsets) {
                if (t >= offset && t <= offset + 0.075f) {
                    val dt = t - offset
                    val progress = (dt / 0.055f).coerceIn(0f, 1f)
                    val freq = 250f * (95f / 250f).pow(progress)
                    val env = 0.55f * exp(-dt * 52f)
                    val p = (dt * freq) % 1f
                    val tri = 4f * abs(p - 0.5f) - 1f
                    sample += tri * env
                }
            }
            sample.coerceIn(-0.95f, 0.95f)
        }
    }

    fun startAuraHum() {
        if (isAuraHumActive) return
        isAuraHumActive = true
        auraHumJob?.cancel()
        auraHumJob = scope.launch {
            runCatching {
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(1024)
                val track = createStreamingTrack(minBuf) ?: return@runCatching
                track.play()
                val chunk = ShortArray(512)
                var sampleCount = 0L
                try {
                    while (isActive && isAuraHumActive) {
                        for (i in chunk.indices) {
                            val t = (sampleCount + i).toFloat() / sampleRate
                            val env = (t / 0.35f).coerceAtMost(1f) * 0.16f
                            val s = sin(2.0 * PI * 124.0 * t).toFloat() * env
                            chunk[i] = (s * Short.MAX_VALUE).toInt().toShort()
                        }
                        sampleCount += chunk.size
                        track.write(chunk, 0, chunk.size)
                    }
                    // Gentle 120ms release tail
                    for (r in 0 until 4) {
                        val releaseFactor = 1f - (r + 1) / 4f
                        for (i in chunk.indices) {
                            val t = (sampleCount + i).toFloat() / sampleRate
                            val s = sin(2.0 * PI * 124.0 * t).toFloat() * 0.16f * releaseFactor
                            chunk[i] = (s * Short.MAX_VALUE).toInt().toShort()
                        }
                        sampleCount += chunk.size
                        track.write(chunk, 0, chunk.size)
                    }
                } finally {
                    runCatching {
                        track.stop()
                        track.release()
                    }
                }
            }
        }
    }

    fun stopAuraHum() {
        isAuraHumActive = false
    }

    private fun playOneShot(durationSec: Float, generator: (Float) -> Float) {
        scope.launch {
            runCatching {
                val totalSamples = (sampleRate * durationSec).toInt().coerceAtLeast(256)
                val pcm = ShortArray(totalSamples)
                for (i in 0 until totalSamples) {
                    val t = i.toFloat() / sampleRate
                    val v = generator(t).coerceIn(-0.95f, 0.95f)
                    pcm[i] = (v * Short.MAX_VALUE).toInt().toShort()
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(totalSamples * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, totalSamples)
                track.play()
                delay((durationSec * 1000L).toLong() + 80L)
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }

    private fun createStreamingTrack(bufferSizeInBytes: Int): AudioTrack? {
        return runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferSizeInBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull()
    }

    fun vibrate(durationMs: Long = 14L) {
        runCatching {
            val vibrator = getVibrator() ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(
                        durationMs,
                        VibrationEffect.DEFAULT_AMPLITUDE
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        }
    }

    fun vibratePattern(timings: LongArray) {
        runCatching {
            val vibrator = getVibrator() ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val patternWithZeroDelay = LongArray(timings.size + 1)
                patternWithZeroDelay[0] = 0L
                System.arraycopy(timings, 0, patternWithZeroDelay, 1, timings.size)
                vibrator.vibrate(VibrationEffect.createWaveform(patternWithZeroDelay, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(timings, -1)
            }
        }
    }

    private fun getVibrator(): Vibrator? {
        val ctx = appContext ?: return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun release() {
        stopTrack()
        stopAuraHum()
        scope.cancel()
    }
}
