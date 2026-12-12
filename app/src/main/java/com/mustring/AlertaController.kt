package com.mustring

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log

/**
 * Liga o alerta quando é ele ligando e desfaz tudo depois.
 * Guarda o estado de som do celular antes de mexer e devolve no fim.
 */
object AlertaController {
    private const val TAG = "mustring"
    private const val LIMITE_MS = 60_000L

    private val handler = Handler(Looper.getMainLooper())
    private var ativo = false
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private var modoAntes = AudioManager.RINGER_MODE_NORMAL
    private var volRingAntes = 0
    private var volAlarmAntes = 0
    private var filtroDndAntes = NotificationManager.INTERRUPTION_FILTER_ALL

    private val pararPorTempo = Runnable { Log.i(TAG, "limite de 60 s"); parar(appCtx ?: return@Runnable) }
    private var appCtx: Context? = null

    val estaTocando get() = ativo

    @Synchronized
    fun iniciar(context: Context, origem: String) {
        val ctx = context.applicationContext
        appCtx = ctx
        if (ativo) return
        ativo = true
        Log.i(TAG, "iniciar ($origem)")

        val audio = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        modoAntes = audio.ringerMode
        volRingAntes = audio.getStreamVolume(AudioManager.STREAM_RING)
        volAlarmAntes = audio.getStreamVolume(AudioManager.STREAM_ALARM)
        filtroDndAntes = nm.currentInterruptionFilter

        if (nm.isNotificationPolicyAccessGranted &&
            filtroDndAntes != NotificationManager.INTERRUPTION_FILTER_ALL
        ) {
            tentar("desligar Não perturbe") { nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL) }
        }
        tentar("modo normal") { audio.ringerMode = AudioManager.RINGER_MODE_NORMAL }
        tentar("volume do toque") {
            audio.setStreamVolume(AudioManager.STREAM_RING, audio.getStreamMaxVolume(AudioManager.STREAM_RING), 0)
        }
        tentar("volume do alarme") {
            audio.setStreamVolume(AudioManager.STREAM_ALARM, audio.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)
        }

        acordar(ctx)
        tocar(ctx)
        vibrar(ctx)
        tentar("serviço em primeiro plano") {
            ctx.startForegroundService(Intent(ctx, AlarmeService::class.java))
        }
        handler.postDelayed(pararPorTempo, LIMITE_MS)
    }

    @Synchronized
    fun parar(context: Context) {
        if (!ativo) return
        ativo = false
        val ctx = context.applicationContext
        Log.i(TAG, "parar")
        handler.removeCallbacks(pararPorTempo)

        player?.let { tentar("parar som") { it.stop(); it.release() } }
        player = null
        vibrator?.cancel()
        vibrator = null
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        tentar("parar serviço") { ctx.stopService(Intent(ctx, AlarmeService::class.java)) }

        val audio = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        tentar("restaurar volume do toque") { audio.setStreamVolume(AudioManager.STREAM_RING, volRingAntes, 0) }
        tentar("restaurar volume do alarme") { audio.setStreamVolume(AudioManager.STREAM_ALARM, volAlarmAntes, 0) }
        tentar("restaurar modo") { audio.ringerMode = modoAntes }
        if (nm.isNotificationPolicyAccessGranted && filtroDndAntes != NotificationManager.INTERRUPTION_FILTER_ALL) {
            tentar("religar Não perturbe") { nm.setInterruptionFilter(filtroDndAntes) }
        }
    }

    private fun tocar(ctx: Context) {
        val uri = RingtoneManager.getActualDefaultRingtoneUri(ctx, RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        tentar("tocar som") {
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(ctx, uri)
                isLooping = true
                prepare()
                start()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrar(ctx: Context) {
        tentar("vibrar") {
            val v = ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            v.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0, 800, 600), 0),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
            )
            vibrator = v
        }
    }

    private fun acordar(ctx: Context) {
        tentar("wake lock") {
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "mustring:alerta").apply {
                acquire(LIMITE_MS + 5_000)
            }
        }
    }

    private inline fun tentar(oque: String, bloco: () -> Unit) {
        try {
            bloco()
        } catch (e: Exception) {
            Log.w(TAG, "falhou: $oque", e)
        }
    }
}
