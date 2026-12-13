package com.mustring

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import android.util.Log

/**
 * Ligação normal. Com READ_CALL_LOG o Android manda o aviso de "tocando" duas vezes:
 * uma sem número e outra com o número. Só a que tem o número interessa.
 */
class CallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val prefs = Prefs(context)
        WhatsAppListener.religar(context)
        val estado = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
        @Suppress("DEPRECATION")
        val numero = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)

        when (estado) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                if (prefs.ativo && prefs.ehONumeroDele(numero)) {
                    Log.i("mustring", "ligação normal dele")
                    AlertaController.iniciar(context, "ligação normal")
                }
            }
            // Atendeu (OFFHOOK) ou desligou (IDLE): para e restaura.
            TelephonyManager.EXTRA_STATE_OFFHOOK,
            TelephonyManager.EXTRA_STATE_IDLE -> AlertaController.parar(context)
        }
    }
}
