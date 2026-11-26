package com.exemplo.assistente

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.ServiceCompat
import ai.picovoice.porcupine.PorcupineManager
import java.util.Locale
import java.util.concurrent.Executors

class AssistantService : Service() {
    companion object {
        const val ACAO_RECARREGAR = "recarregar"
        const val ACAO_PARAR = "parar"
        @Volatile var rodando = false
    }

    private lateinit var claude: ClaudeClient
    private var porcupine: PorcupineManager? = null
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private var silencios = 0
    private var emConversa = false
    private var recemCriado = true // onCreate já carregou a configuração
    private var sessao = 0 // invalida callbacks atrasados de reconhecedores antigos
    private val despedidas = Regex("(obrigad|tchau|pode parar|encerrar|era só isso)", RegexOption.IGNORE_CASE)

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        try {
            ServiceCompat.startForeground(this, 1, Notifs.fixa(this), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } catch (e: Exception) {
            // Android 14+: o microfone só pode ser ligado com o app aberto.
            Notifs.mostrar(this, "Assistente desligado", "Abra o app e toque em \"Salvar e iniciar\".")
            stopSelf(); return
        }
        rodando = true
        claude = ClaudeClient(this, Tools(this))
        tts = TextToSpeech(this) { st ->
            if (st == TextToSpeech.SUCCESS) tts?.language = Locale("pt", "BR")
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            @Deprecated("API antiga") override fun onError(id: String?) { main.post { depoisDeFalar() } }
            override fun onDone(id: String?) { main.post { depoisDeFalar() } }
        })
        iniciarWakeWord()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACAO_PARAR -> stopSelf()
            ACAO_RECARREGAR -> if (rodando && !recemCriado) { pararWakeWord(); iniciarWakeWord() }
        }
        recemCriado = false
        // Não pedir ao sistema para reiniciar sozinho: no Android 14+ isso derrubaria o app.
        return START_NOT_STICKY
    }

    private fun pararWakeWord() {
        sessao++; emConversa = false
        recognizer?.destroy(); recognizer = null
        porcupine?.let { runCatching { it.stop() }; runCatching { it.delete() } }
        porcupine = null
    }

    private fun iniciarWakeWord() {
        val key = Config.get(this, Config.PICOVOICE_KEY)
        val ppn = Config.get(this, Config.PPN_PATH)
        val pv = Config.get(this, Config.PV_PATH)
        if (key.isBlank() || ppn.isBlank() || pv.isBlank() || Config.get(this, Config.CLAUDE_KEY).isBlank()) {
            Notifs.mostrar(this, "Configuração incompleta", "Abra o app e preencha as chaves e os arquivos.")
            stopSelf(); return
        }
        try {
            porcupine = PorcupineManager.Builder()
                .setAccessKey(key).setKeywordPath(ppn).setModelPath(pv)
                .build(this) { main.post { aoAtivar() } }
            porcupine?.start()
        } catch (e: Exception) {
            Notifs.mostrar(this, "Erro na palavra de ativação", e.message ?: "Verifique a chave e os arquivos.")
            stopSelf()
        }
    }

    private fun aoAtivar() {
        if (emConversa) return
        emConversa = true
        runCatching { porcupine?.stop() } // libera o microfone para o reconhecedor
        silencios = 0
        claude.reset()
        falar("Pois não?")
    }

    private fun falar(texto: String) {
        sessao++
        recognizer?.destroy(); recognizer = null
        val t = texto.ifBlank { "Feito." }
        val r = tts?.speak(t, TextToSpeech.QUEUE_FLUSH, null, "fala") ?: TextToSpeech.ERROR
        if (r != TextToSpeech.SUCCESS) main.postDelayed({ depoisDeFalar() }, 300)
    }

    private fun depoisDeFalar() { if (emConversa) escutar() }

    private fun escutar() {
        recognizer?.destroy()
        val minha = ++sessao
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(r: Bundle?) {
                    if (minha != sessao) return
                    sessao++ // só um resultado por vez
                    val t = r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if (t.isBlank()) return semFala()
                    if (despedidas.containsMatchIn(t)) return encerrar()
                    silencios = 0
                    worker.execute {
                        val resp = claude.ask(t)
                        main.post { if (emConversa) falar(resp) }
                    }
                }
                override fun onError(e: Int) {
                    if (minha != sessao) return
                    sessao++
                    semFala()
                }
                override fun onReadyForSpeech(p: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(v: Float) {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(p: Bundle?) {}
                override fun onEvent(t: Int, p: Bundle?) {}
            })
            startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR"))
        }
    }

    private fun semFala() { if (++silencios >= 2) encerrar() else escutar() }

    private fun encerrar() {
        sessao++; emConversa = false
        recognizer?.destroy(); recognizer = null
        runCatching { porcupine?.start() }
    }

    override fun onDestroy() {
        rodando = false
        pararWakeWord(); tts?.shutdown(); worker.shutdown()
        super.onDestroy()
    }
}
