package com.mustring

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

/** Uma pessoa cujas ligações devem tocar alto. Nome e número são opcionais, mas um dos dois é obrigatório. */
data class Contato(val nome: String, val numero: String)

/** Configurações salvas no celular: lista de pessoas e chave liga/desliga. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("toca", Context.MODE_PRIVATE)

    var ativo: Boolean
        get() = sp.getBoolean("ativo", true)
        set(v) = sp.edit().putBoolean("ativo", v).apply()

    var contatos: List<Contato>
        get() = lerContatos()
        set(v) = sp.edit().putString("contatos", paraJson(v)).apply()

    fun adicionar(c: Contato) {
        contatos = contatos + c
    }

    fun remover(c: Contato) {
        contatos = contatos - c
    }

    /** Compara pelos últimos 8 dígitos, para ignorar +55, DDD e o 9 extra. */
    fun ehONumeroDele(recebido: String?): Boolean {
        val chegou = digitos(recebido ?: "").takeLast(8)
        if (chegou.length < 8) return false
        return contatos.any { digitos(it.numero).takeLast(8) == chegou }
    }

    /** O título da notificação do WhatsApp é o nome do contato como está salvo no celular dela. Igualdade exata. */
    fun ehONomeDele(titulo: String?): Boolean {
        if (titulo.isNullOrBlank()) return false
        val t = normalizar(titulo)
        return contatos.any { normalizar(it.nome).let { n -> n.isNotEmpty() && n == t } }
    }

    private fun lerContatos(): List<Contato> {
        val json = sp.getString("contatos", null)
        if (json != null) {
            return runCatching {
                val arr = JSONArray(json)
                (0 until arr.length()).map {
                    val o = arr.getJSONObject(it)
                    Contato(o.optString("nome"), o.optString("numero"))
                }
            }.getOrDefault(emptyList())
        }
        // Versão antiga guardava uma pessoa só: migra para a lista na primeira leitura.
        val nome = sp.getString("nome", "")?.trim().orEmpty()
        val numero = sp.getString("numero", "")?.trim().orEmpty()
        if (nome.isEmpty() && numero.isEmpty()) return emptyList()
        val migrado = listOf(Contato(nome, numero))
        sp.edit().putString("contatos", paraJson(migrado)).remove("nome").remove("numero").apply()
        return migrado
    }

    private fun paraJson(lista: List<Contato>): String {
        val arr = JSONArray()
        lista.forEach { arr.put(JSONObject().put("nome", it.nome).put("numero", it.numero)) }
        return arr.toString()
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
