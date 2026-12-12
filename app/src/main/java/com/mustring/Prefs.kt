package com.mustring

import android.content.Context
import java.text.Normalizer

/** Configurações salvas no celular: número do marido, nome no WhatsApp e chave liga/desliga. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("toca", Context.MODE_PRIVATE)

    var numero: String
        get() = sp.getString("numero", "") ?: ""
        set(v) = sp.edit().putString("numero", v.trim()).apply()

    var nomeWhatsApp: String
        get() = sp.getString("nome", "") ?: ""
        set(v) = sp.edit().putString("nome", v.trim()).apply()

    var ativo: Boolean
        get() = sp.getBoolean("ativo", true)
        set(v) = sp.edit().putBoolean("ativo", v).apply()

    /** Compara pelos últimos 8 dígitos, para ignorar +55, DDD e o 9 extra. */
    fun ehONumeroDele(recebido: String?): Boolean {
        val alvo = digitos(numero).takeLast(8)
        val chegou = digitos(recebido ?: "").takeLast(8)
        return alvo.length == 8 && alvo == chegou
    }

    /** O título da notificação do WhatsApp é o nome do contato como está salvo no celular dela. */
    fun ehONomeDele(titulo: String?): Boolean {
        val alvo = normalizar(nomeWhatsApp)
        if (alvo.isEmpty() || titulo.isNullOrBlank()) return false
        return normalizar(titulo) == alvo || normalizar(titulo).contains(alvo)
    }

    companion object {
        fun digitos(s: String) = s.filter { it.isDigit() }
        fun normalizar(s: String): String =
            Normalizer.normalize(s, Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "")
                .lowercase()
                .trim()
    }
}
