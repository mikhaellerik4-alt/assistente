package com.exemplo.assistente

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import java.io.File

class MainActivity : ComponentActivity() {
    private lateinit var status: TextView
    private lateinit var aviso: TextView
    private lateinit var claudeKey: EditText
    private lateinit var picoKey: EditText

    private val pickPpn = registerForActivityResult(ActivityResultContracts.OpenDocument()) {
        copiar(it, "palavra.ppn", Config.PPN_PATH, ".ppn")
    }
    private val pickPv = registerForActivityResult(ActivityResultContracts.OpenDocument()) {
        copiar(it, "modelo.pv", Config.PV_PATH, ".pv")
    }

    private fun permissoesNecessarias(): Array<String> {
        val l = mutableListOf(
            Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
        if (Build.VERSION.SDK_INT >= 33) l.add(Manifest.permission.POST_NOTIFICATIONS)
        return l.toTypedArray()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        fun texto(t: String, tam: Float = 15f): TextView = TextView(this).apply {
            text = t; textSize = tam; setPadding(0, dp(12), 0, dp(4))
        }.also { col.addView(it) }
        fun campo(dica: String, chave: String): EditText = EditText(this).apply {
            hint = dica
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(Config.get(this@MainActivity, chave))
        }.also { col.addView(it) }
        fun botao(t: String, acao: () -> Unit): Button = Button(this).apply {
            text = t; isAllCaps = false; setOnClickListener { acao() }
        }.also { col.addView(it) }

        texto("Assistente", 24f)
        botao("📖  Como configurar (passo a passo)") { startActivity(Intent(this, HelpActivity::class.java)) }
        texto("Chave da API do Claude (Anthropic)")
        claudeKey = campo("sk-ant-...", Config.CLAUDE_KEY)
        texto("Chave do Picovoice (AccessKey)")
        picoKey = campo("AccessKey", Config.PICOVOICE_KEY)
        botao("Escolher palavra de ativação (.ppn)") { pickPpn.launch(arrayOf("*/*")) }
        botao("Escolher modelo de idioma (.pv)") { pickPv.launch(arrayOf("*/*")) }
        status = texto("")
        aviso = texto("")
        botao("▶  Salvar e iniciar") { salvarEIniciar() }
        botao("■  Parar assistente") {
            stopService(Intent(this, AssistantService::class.java))
            aviso.text = "Assistente parado."
            status.postDelayed({ atualizarStatus() }, 500)
        }
        botao("Liberar bateria (manter ouvindo em segundo plano)") { abrirBateria() }
        botao("Buscar e instalar atualização") {
            Updater.verificar(this, true) { aviso.text = it }
        }
        texto("Versão ${BuildConfig.VERSION_NAME}", 12f)

        setContentView(ScrollView(this).apply { addView(col) })
        atualizarStatus()
        Updater.verificar(this, false) { if (it.startsWith("Nova")) aviso.text = it }

        // Primeira abertura: mostra o passo a passo.
        val p = getSharedPreferences("config", MODE_PRIVATE)
        if (!p.getBoolean("ajuda_vista", false)) {
            p.edit().putBoolean("ajuda_vista", true).apply()
            startActivity(Intent(this, HelpActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) atualizarStatus()
    }

    private fun copiar(uri: Uri?, nome: String, chave: String, ext: String) {
        if (uri == null) return
        try {
            val f = File(filesDir, nome)
            contentResolver.openInputStream(uri)?.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
            Config.set(this, chave, f.absolutePath)
            val n = uri.lastPathSegment.orEmpty()
            aviso.text = if (n.endsWith(ext, true) || !n.contains('.')) "Arquivo $ext carregado."
                         else "Atenção: o arquivo escolhido não parece ser $ext."
        } catch (e: Exception) {
            aviso.text = "Não consegui ler o arquivo: ${e.message}"
        }
        atualizarStatus()
    }

    private fun atualizarStatus() {
        fun ok(k: String) = if (Config.get(this, k).isBlank()) "❌ faltando" else "✅ ok"
        val faltam = permissoesNecessarias().filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        val alarme = if (Lembretes.podeAgendar(this)) "✅ ok" else "❌ falta permitir"
        status.text = "Chave do Claude: ${ok(Config.CLAUDE_KEY)}\n" +
            "Chave do Picovoice: ${ok(Config.PICOVOICE_KEY)}\n" +
            "Palavra de ativação (.ppn): ${ok(Config.PPN_PATH)}\n" +
            "Modelo de idioma (.pv): ${ok(Config.PV_PATH)}\n" +
            "Permissões: ${if (faltam.isEmpty()) "✅ ok" else "❌ faltam ${faltam.size}"}\n" +
            "Alarmes e lembretes: $alarme\n" +
            "Assistente: ${if (AssistantService.rodando) "🟢 ligado" else "⚪ desligado"}"
    }

    private fun salvarEIniciar() {
        Config.set(this, Config.CLAUDE_KEY, claudeKey.text.toString().trim())
        Config.set(this, Config.PICOVOICE_KEY, picoKey.text.toString().trim())
        val faltam = permissoesNecessarias().filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (faltam.isNotEmpty()) { requestPermissions(faltam.toTypedArray(), 1); return }
        iniciar()
    }

    override fun onRequestPermissionsResult(code: Int, p: Array<out String>, r: IntArray) {
        super.onRequestPermissionsResult(code, p, r)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) iniciar()
        else aviso.text = "O microfone é necessário para o assistente funcionar."
        atualizarStatus()
    }

    private fun iniciar() {
        if (!Lembretes.podeAgendar(this) && Build.VERSION.SDK_INT >= 31) {
            aviso.text = "Ative \"Alarmes e lembretes\" para este app e volte aqui."
            runCatching {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
            }
        }
        val i = Intent(this, AssistantService::class.java).setAction(AssistantService.ACAO_RECARREGAR)
        try {
            startForegroundService(i)
            aviso.text = "Assistente em execução. Diga a palavra de ativação. Pode fechar esta tela."
        } catch (e: Exception) {
            aviso.text = "Não consegui iniciar: ${e.message}"
        }
        status.postDelayed({ atualizarStatus() }, 800)
    }

    private fun abrirBateria() {
        val pm = getSystemService(PowerManager::class.java)
        if (pm.isIgnoringBatteryOptimizations(packageName)) {
            aviso.text = "A bateria já está liberada para este app."; return
        }
        runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        aviso.text = "Na lista, encontre \"Assistente\" e escolha \"Não otimizar\" / \"Sem restrições\"."
    }
}
