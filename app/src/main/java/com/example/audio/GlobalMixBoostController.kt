package com.example.audio

import android.media.audiofx.AudioEffect
import android.media.audiofx.LoudnessEnhancer
import kotlin.math.roundToInt

/**
 * Best-effort device-wide output-mix enhancer.
 *
 * Android exposes session 0 as the global output mix. This route is deprecated
 * and OEM/audio-policy dependent; the controller reports failure instead of
 * pretending that gain is active when the effect cannot obtain control.
 */
class GlobalMixBoostController {

    data class Result(
        val available: Boolean,
        val enabled: Boolean,
        val gainMb: Int,
        val message: String,
    )

    private var enhancer: LoudnessEnhancer? = null

    @Synchronized
    fun applyBoostPercent(percent: Int): Result {
        val clamped = percent.coerceIn(0, 200)
        val gainMb = when {
            clamped <= 100 -> 0
            else -> (((clamped / 100.0) - 1.0).coerceAtMost(1.0) * 602.0).roundToInt() * 10
        }

        return try {
            val effect = enhancer ?: LoudnessEnhancer(0).also { enhancer = it }
            if (!effect.hasControl()) {
                return Result(false, false, 0, "Android no concedió control del efecto global.")
            }
            effect.setTargetGain(gainMb)
            effect.enabled = gainMb > 0
            val actual = effect.targetGain.roundToInt()
            val active = effect.enabled && effect.hasControl() && actual == gainMb
            Result(true, active, actual, if (active || gainMb == 0) {
                "Efecto global conectado al mezclador de salida."
            } else {
                "El dispositivo no confirmó la ganancia solicitada."
            })
        } catch (error: SecurityException) {
            release()
            Result(false, false, 0, "Permiso denegado por la política de audio del dispositivo.")
        } catch (error: IllegalArgumentException) {
            release()
            Result(false, false, 0, "El dispositivo no admite LoudnessEnhancer global.")
        } catch (error: UnsupportedOperationException) {
            release()
            Result(false, false, 0, "El efecto global no está disponible en este dispositivo.")
        } catch (error: RuntimeException) {
            release()
            Result(false, false, 0, "Error del motor de audio: ${error.message ?: "desconocido"}.")
        }
    }

    @Synchronized
    fun release() {
        try {
            enhancer?.enabled = false
            enhancer?.release()
        } catch (_: Exception) {
        } finally {
            enhancer = null
        }
    }
}
