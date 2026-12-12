package com.mustring

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

/**
 * Mantém o app vivo enquanto o alerta toca e mostra um aviso com o botão "Parar".
 * O som em si fica no AlertaController.
 */
class AlarmeService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACAO_PARAR) {
            AlertaController.parar(this)
            stopSelf()
            return START_NOT_STICKY
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CANAL, "Ligação do marido", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
            }
        )
        val parar = PendingIntent.getService(
            this, 1,
            Intent(this, AlarmeService::class.java).setAction(ACAO_PARAR),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notif = Notification.Builder(this, CANAL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("Ele está ligando!")
            .setContentText("Toque em Parar para silenciar")
            .setCategory(Notification.CATEGORY_ALARM)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Parar", parar).build())
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(ID, notif)
        }
        if (!AlertaController.estaTocando) stopSelf()
        return START_NOT_STICKY
    }

    companion object {
        private const val CANAL = "alerta"
        private const val ID = 42
        const val ACAO_PARAR = "com.mustring.PARAR"
    }
}
