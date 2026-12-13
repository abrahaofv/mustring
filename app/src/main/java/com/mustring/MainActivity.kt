package com.mustring

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/** Tela única: configurações, teste do alarme, permissões e guia do Xiaomi. */
class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var listaPermissoes: LinearLayout
    private lateinit var listaContatos: LinearLayout

    private fun aviso(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    private fun montarContatos() {
        listaContatos.removeAllViews()
        val todos = prefs.contatos
        if (todos.isEmpty()) {
            listaContatos.addView(texto("Nenhuma pessoa cadastrada. Adicione abaixo."))
            return
        }
        todos.forEach { c ->
            val linha = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(6), 0, dp(6))
            }
            val nome = c.nome.ifEmpty { "(sem nome)" }
            val numero = c.numero.ifEmpty { "(sem número)" }
            linha.addView(TextView(this).apply {
                text = "$nome\n$numero"
                textSize = 16f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            linha.addView(Button(this).apply {
                text = "Remover"
                setTextColor(Color.WHITE)
                setOnClickListener { prefs.remover(c); montarContatos() }
            })
            listaContatos.addView(linha)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)

        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(32), dp(20), dp(32))
        }
        setContentView(ScrollView(this).apply { addView(raiz) })

        raiz.addView(titulo("MustRing", 28f))
        raiz.addView(TextView(this).apply { text = "When it matters, it rings."; textSize = 15f; setTypeface(typeface, Typeface.ITALIC); setTextColor(Color.GRAY) })
        raiz.addView(texto("Quando uma das pessoas da lista ligar (ligação normal ou WhatsApp), o celular sai do silencioso e toca alto até você atender."))

        val chave = Switch(this).apply {
            text = "Ligado"
            textSize = 18f
            isChecked = prefs.ativo
            setOnCheckedChangeListener { _, v -> prefs.ativo = v }
        }
        raiz.addView(chave)

        raiz.addView(titulo("Pessoas", 20f))
        listaContatos = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        raiz.addView(listaContatos)
        montarContatos()

        raiz.addView(texto("Adicionar pessoa. Preencha o nome (igual aparece no WhatsApp) e/ou o número com DDD:"))
        val campoNome = EditText(this).apply {
            hint = "Nome, como aparece no WhatsApp"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        }
        raiz.addView(campoNome)
        val campoNumero = EditText(this).apply {
            hint = "Número com DDD"
            inputType = InputType.TYPE_CLASS_PHONE
        }
        raiz.addView(campoNumero)
        raiz.addView(botao("Adicionar") {
            val nome = campoNome.text.toString().trim()
            val numero = campoNumero.text.toString().trim()
            val digitos = Prefs.digitos(numero)
            when {
                nome.isEmpty() && numero.isEmpty() -> aviso("Preencha o nome ou o número")
                numero.isNotEmpty() && digitos.length < 8 -> aviso("O número precisa ter DDD e pelo menos 8 dígitos")
                prefs.contatos.any { it.nome.equals(nome, true) && it.numero == numero } -> aviso("Essa pessoa já está na lista")
                else -> {
                    prefs.adicionar(Contato(nome, numero))
                    campoNome.text.clear()
                    campoNumero.text.clear()
                    montarContatos()
                    aviso("Adicionada")
                }
            }
        })

        raiz.addView(botao("Testar alarme (8 segundos)") {
            AlertaController.iniciar(this, "teste")
            Handler(Looper.getMainLooper()).postDelayed({ AlertaController.parar(this) }, 8_000)
        })

        raiz.addView(titulo("Permissões", 20f))
        raiz.addView(texto("Todas precisam estar com ✅. Toque no botão de cada uma que estiver com ❌."))
        listaPermissoes = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        raiz.addView(listaPermissoes)

        raiz.addView(titulo("No Xiaomi (obrigatório)", 20f))
        raiz.addView(texto(
            "1. Se alguma permissão estiver bloqueada: abra \"Informações do app\", toque nos 3 pontinhos lá em cima e em \"Permitir configurações restritas\". Depois volte aqui.\n" +
            "2. Em \"Informações do app\" › Economia de bateria: escolha \"Sem restrições\".\n" +
            "3. Ative o \"Início automático\" do app.\n" +
            "4. Abra os apps recentes, segure o MustRing e toque no cadeado para travar."
        ))
        raiz.addView(botao("Abrir Informações do app") { abrirInfoApp() })
        raiz.addView(botao("Abrir Início automático") { abrirInicioAutomatico() })
    }

    override fun onResume() {
        super.onResume()
        WhatsAppListener.religar(this)
        montarPermissoes()
    }

    private fun montarPermissoes() {
        listaPermissoes.removeAllViews()
        val nm = getSystemService(NotificationManager::class.java)
        val pm = getSystemService(PowerManager::class.java)

        item("Telefone (saber quem liga)", temPermissao(Manifest.permission.READ_PHONE_STATE)) {
            requestPermissions(arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG), 1)
        }
        item("Registro de chamadas (ver o número)", temPermissao(Manifest.permission.READ_CALL_LOG)) {
            requestPermissions(arrayOf(Manifest.permission.READ_CALL_LOG), 2)
        }
        item("Acesso às notificações (WhatsApp)", listenerAtivo()) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        item("Acesso ao Não perturbe", nm.isNotificationPolicyAccessGranted) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        }
        item("Bateria sem restrição", pm.isIgnoringBatteryOptimizations(packageName)) {
            tentarAbrir(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        }
        if (Build.VERSION.SDK_INT >= 33) {
            item("Mostrar notificações", temPermissao(Manifest.permission.POST_NOTIFICATIONS)) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 3)
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        montarPermissoes()
        if (grantResults.any { it != PackageManager.PERMISSION_GRANTED }) {
            Toast.makeText(this, "Bloqueada? Use \"Permitir configurações restritas\" em Informações do app.", Toast.LENGTH_LONG).show()
        }
    }

    private fun item(nome: String, ok: Boolean, abrir: () -> Unit) {
        val linha = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(6), 0, dp(6))
        }
        linha.addView(TextView(this).apply {
            text = (if (ok) "✅ " else "❌ ") + nome
            textSize = 16f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (!ok) linha.addView(Button(this).apply { text = "Liberar"; setTextColor(Color.WHITE); setOnClickListener { abrir() } })
        listaPermissoes.addView(linha)
    }

    private fun temPermissao(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    private fun listenerAtivo(): Boolean {
        val ativos = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        val meu = ComponentName(this, WhatsAppListener::class.java)
        return ativos.split(":").any { ComponentName.unflattenFromString(it) == meu }
    }

    private fun abrirInfoApp() =
        tentarAbrir(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))

    private fun abrirInicioAutomatico() {
        val miui = Intent().setComponent(
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")
        )
        if (!tentarAbrir(miui, avisar = false)) abrirInfoApp()
    }

    private fun tentarAbrir(intent: Intent, avisar: Boolean = true): Boolean = try {
        startActivity(intent); true
    } catch (e: Exception) {
        if (avisar) Toast.makeText(this, "Não consegui abrir essa tela", Toast.LENGTH_SHORT).show()
        false
    }

    private fun titulo(t: String, tamanho: Float) = TextView(this).apply {
        text = t
        textSize = tamanho
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(Color.parseColor("#059669"))
        setPadding(0, dp(20), 0, dp(8))
    }

    private fun texto(t: String) = TextView(this).apply {
        text = t
        textSize = 16f
        setPadding(0, dp(4), 0, dp(4))
    }

    private fun botao(t: String, acao: () -> Unit) = Button(this).apply {
        text = t
        setTextColor(Color.WHITE)
        setOnClickListener { acao() }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
