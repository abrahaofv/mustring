package com.mustring

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

/**
 * Ligação de WhatsApp. O WhatsApp mostra a ligação como uma notificação de categoria "call",
 * com o nome do contato no título. Quando a ligação é atendida, a notificação passa a mostrar
 * o cronômetro; quando acaba, some.
 * Mesmo padrão do CaptureListenerService do lia-mobile: falha não derruba o serviço e o
 * conteúdo das notificações não vai para o log.
 */
class WhatsAppListener : NotificationListenerService() {

    private var chaveDaLigacao: String? = null

    override fun onListenerConnected() {
        conectado = true
        Log.i(TAG, "leitor de notificações conectado")
    }

    override fun onListenerDisconnected() {
        conectado = false
        requestRebind(componente(this))
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        runCatching { tratar(sbn) }.onFailure { Log.w(TAG, "falha ao ler notificação", it) }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.key == chaveDaLigacao) {
            chaveDaLigacao = null
            AlertaController.parar(this)
        }
    }

    private fun tratar(sbn: StatusBarNotification) {
        if (sbn.packageName !in PACOTES) return
        val n = sbn.notification
        if (n.category != Notification.CATEGORY_CALL) return

        val prefs = Prefs(this)
        val titulo = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()

        if (sbn.key == chaveDaLigacao) {
            // A mesma notificação foi atualizada: se ganhou cronômetro, ela atendeu.
            if (emAndamento(n)) {
                chaveDaLigacao = null
                AlertaController.parar(this)
            }
            return
        }

        if (prefs.ativo && prefs.ehONomeDele(titulo) && !emAndamento(n)) {
            Log.i(TAG, "ligação de WhatsApp dele")
            chaveDaLigacao = sbn.key
            AlertaController.iniciar(this, "WhatsApp")
        }
    }

    private fun emAndamento(n: Notification): Boolean {
        if (n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)) return true
        val texto = Prefs.normalizar(n.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: "")
        return texto.contains("em andamento") || texto.contains("ongoing")
    }

    companion object {
        private const val TAG = "mustring"
        private val PACOTES = setOf("com.whatsapp", "com.whatsapp.w4b")
        fun componente(ctx: Context) = ComponentName(ctx, WhatsAppListener::class.java)

        @Volatile
        var conectado = false

        /**
         * O Xiaomi às vezes derruba o serviço sem avisar. Pede o religamento e, se ele não estiver
         * conectado, desliga e liga o componente, o que força o Android a conectá-lo de novo.
         * Só age se o usuário já deu acesso às notificações.
         */
        fun religar(ctx: Context, forcar: Boolean = false) {
            val app = ctx.applicationContext
            val liberado = android.provider.Settings.Secure
                .getString(app.contentResolver, "enabled_notification_listeners")
                ?.contains(app.packageName) == true
            if (!liberado) return
            runCatching { NotificationListenerService.requestRebind(componente(app)) }
            if (conectado && !forcar) return
            runCatching {
                val pm = app.packageManager
                val c = componente(app)
                pm.setComponentEnabledSetting(c, android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED, android.content.pm.PackageManager.DONT_KILL_APP)
                pm.setComponentEnabledSetting(c, android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED, android.content.pm.PackageManager.DONT_KILL_APP)
            }
        }
    }
}
