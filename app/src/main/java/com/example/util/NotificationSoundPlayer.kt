package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.data.model.SchoolRoutineDoc
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates a gentle, pleasant offline 2-tone notification chime using PCM AudioTrack,
 * plus a silent vibration pattern for end-of-class alerts.
 */
object NotificationSoundPlayer {
    private val playerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile
    private var lastPlayedAtMs: Long = 0L

    fun playGentleChime(throttleMs: Long = 1600L) {
        val now = System.currentTimeMillis()
        if (now - lastPlayedAtMs < throttleMs) return
        lastPlayedAtMs = now

        playerScope.launch {
            runCatching {
                val sampleRate = 22050
                val tone1Samples = (sampleRate * 0.11).toInt()
                val gapSamples = (sampleRate * 0.025).toInt()
                val tone2Samples = (sampleRate * 0.17).toInt()
                val totalSamples = tone1Samples + gapSamples + tone2Samples
                val pcm = ShortArray(totalSamples)

                fun fillTone(offset: Int, length: Int, freqHz: Double) {
                    for (i in 0 until length) {
                        val t = i.toDouble() / sampleRate.toDouble()
                        val attack = (i / (sampleRate * 0.012)).coerceAtMost(1.0)
                        val decay = exp(-t * 14.0)
                        val wave = sin(2.0 * PI * freqHz * t)
                        pcm[offset + i] = (wave * attack * decay * 9500.0).toInt().toShort()
                    }
                }

                // Soft pleasant C6 -> E6 chime
                fillTone(0, tone1Samples, 1046.50)
                fillTone(tone1Samples + gapSamples, tone2Samples, 1318.51)

                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(pcm.size * 2)

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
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
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                try {
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    Thread.sleep(360L)
                } finally {
                    runCatching { track.stop() }
                    runCatching { track.release() }
                }
            }
        }
    }

    /**
     * Triggers a double-pulse haptic vibration with ZERO audio sound
     * so end-of-class alerts never disturb ongoing classroom teaching.
     */
    fun vibrateSilentEndPattern(context: Context) {
        runCatching {
            val pattern = longArrayOf(0L, 300L, 150L, 300L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                val vib = vm?.defaultVibrator
                vib?.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (vib != null && vib.hasVibrator()) {
                    vib.vibrate(VibrationEffect.createWaveform(pattern, -1))
                }
            }
        }
    }
}

enum class ClassTimerPhase {
    PRE_END_WARNING,
    PERIOD_END
}

data class ClassTimerTrigger(
    val triggerKey: String,
    val dateKey: String,
    val classLevel: String,
    val periodNumber: Int,
    val subjectName: String,
    val startTime: String,
    val endTime: String,
    val phase: ClassTimerPhase,
    val minutesRemaining: Int
)

object ClassTimerScheduler {
    fun normalizeDigitsToAscii(raw: String): String {
        if (raw.isEmpty()) return ""
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                in '০'..'৯' -> sb.append(('0'.code + (ch.code - '০'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun parseTimeToMinutesOfDay(raw: String): Int? {
        val cleaned = normalizeDigitsToAscii(raw)
            .trim()
            .uppercase(Locale.ROOT)
        if (cleaned.isBlank()) return null

        val hasAm = cleaned.contains("AM")
        val hasPm = cleaned.contains("PM")
        val numericPart = cleaned
            .replace("AM", "")
            .replace("PM", "")
            .replace(".", ":")
            .trim()
        val parts = numericPart.split(":").map { it.trim().filter(Char::isDigit) }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null

        val rawHour = parts[0].toIntOrNull() ?: return null
        val minute = if (parts.size >= 2) parts[1].toIntOrNull() ?: return null else 0
        if (minute !in 0..59) return null

        val hour24 = when {
            hasAm -> {
                if (rawHour !in 1..12) return null
                if (rawHour == 12) 0 else rawHour
            }
            hasPm -> {
                if (rawHour !in 1..12) return null
                if (rawHour == 12) 12 else rawHour + 12
            }
            else -> {
                if (rawHour !in 0..23) return null
                rawHour
            }
        }
        return hour24 * 60 + minute
    }

    fun dayKeyForCalendar(dayOfWeek: Int): String? = when (dayOfWeek) {
        Calendar.SUNDAY -> "SUN"
        Calendar.MONDAY -> "MON"
        Calendar.TUESDAY -> "TUE"
        Calendar.WEDNESDAY -> "WED"
        Calendar.THURSDAY -> "THU"
        else -> null
    }

    fun evaluateDueTriggers(
        routines: List<SchoolRoutineDoc>,
        teacherNames: List<String>,
        nowCal: Calendar = Calendar.getInstance(),
        warningMinutes: Int = 5
    ): List<ClassTimerTrigger> {
        val todayKey = dayKeyForCalendar(nowCal.get(Calendar.DAY_OF_WEEK)) ?: return emptyList()
        val cleanNames = teacherNames.map { it.trim().lowercase(Locale.ROOT) }.filter { it.length >= 2 }
        if (cleanNames.isEmpty()) return emptyList()

        val nowMinute = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
        val dateKey = String.format(
            Locale.ROOT,
            "%04d-%02d-%02d",
            nowCal.get(Calendar.YEAR),
            nowCal.get(Calendar.MONTH) + 1,
            nowCal.get(Calendar.DAY_OF_MONTH)
        )
        val safeWarning = if (warningMinutes == 10) 10 else 5
        val results = mutableListOf<ClassTimerTrigger>()

        routines.forEach { routine ->
            routine.dayPeriods(todayKey).forEach { slot ->
                if (slot.isBreak) return@forEach
                val slotTeacher = slot.teacherName.trim().lowercase(Locale.ROOT)
                if (slotTeacher.isBlank()) return@forEach
                val matches = cleanNames.any { n -> slotTeacher.contains(n) || n.contains(slotTeacher) }
                if (!matches) return@forEach

                val endMin = parseTimeToMinutesOfDay(slot.endTime) ?: return@forEach
                val startMin = parseTimeToMinutesOfDay(slot.startTime)
                if (startMin != null && nowMinute < startMin) return@forEach

                val diff = endMin - nowMinute
                when {
                    diff in 1..safeWarning -> {
                        results += ClassTimerTrigger(
                            triggerKey = "$dateKey|${routine.classLevel}|${slot.periodNumber}|${ClassTimerPhase.PRE_END_WARNING.name}",
                            dateKey = dateKey,
                            classLevel = routine.classLevel,
                            periodNumber = slot.periodNumber,
                            subjectName = slot.subjectName.ifBlank { "Class" },
                            startTime = slot.startTime,
                            endTime = slot.endTime,
                            phase = ClassTimerPhase.PRE_END_WARNING,
                            minutesRemaining = diff
                        )
                    }
                    nowMinute in endMin..(endMin + 1) -> {
                        results += ClassTimerTrigger(
                            triggerKey = "$dateKey|${routine.classLevel}|${slot.periodNumber}|${ClassTimerPhase.PERIOD_END.name}",
                            dateKey = dateKey,
                            classLevel = routine.classLevel,
                            periodNumber = slot.periodNumber,
                            subjectName = slot.subjectName.ifBlank { "Class" },
                            startTime = slot.startTime,
                            endTime = slot.endTime,
                            phase = ClassTimerPhase.PERIOD_END,
                            minutesRemaining = 0
                        )
                    }
                }
            }
        }
        return results.distinctBy { it.triggerKey }
    }
}
