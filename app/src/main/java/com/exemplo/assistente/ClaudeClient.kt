package com.exemplo.assistente

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/** Erro da API com uma frase curta para ser falada. */
class ApiErro(val codigo: Int, corpo: String) : RuntimeException("API $codigo: $corpo") {
    val falado: String = when {
        codigo == 401 -> "A chave do Claude está inválida. Confira no app."
        codigo == 403 -> "A chave do Claude não tem permissão para isso."
        codigo == 400 && corpo.contains("credit", true) -> "Sua conta do Claude está sem crédito."
        codigo == 429 -> "Atingi o limite de uso por agora. Tente de novo em instantes."
        codigo == 529 || codigo >= 500 -> "O servidor do Claude está sobrecarregado. Tente de novo."
        else -> "O servidor recusou o pedido, código $codigo."
    }
}

class ClaudeClient(private val ctx: Context, private val tools: Tools) {
    private val http = OkHttpClient.Builder().readTimeout(90, TimeUnit.SECONDS).build()
    private var history = JSONArray()

    fun reset() { history = JSONArray() }

    private fun system() = """Você é um assistente pessoal por voz, em português do Brasil.
Responda em 1 ou 2 frases curtas, faladas em voz alta, sem markdown nem listas.
Data e hora atuais: ${ZonedDateTime.now()}.
Use as ferramentas quando o usuário pedir, ou quando a conversa deixar claro um compromisso, lembrete ou item de compra; depois confirme em poucas palavras o que fez.
Se faltar informação essencial (ex.: horário), pergunte.
Mensagens a terceiros são apenas preparadas; o usuário toca na notificação para enviar. Pesquise na web só quando necessário."""

    private fun call(): JSONObject {
        val body = JSONObject()
            .put("model", "claude-sonnet-5-5")
            .put("max_tokens", 1024)
            .put("system", system())
            .put("tools", tools.definitions())
            .put("messages", history)
        val req = Request.Builder().url("https://api.anthropic.com/v1/messages")
            .header("x-api-key", Config.get(ctx, Config.CLAUDE_KEY))
            .header("anthropic-version", "2023-06-01")
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        http.newCall(req).execute().use { r ->
            val txt = r.body?.string() ?: ""
            if (!r.isSuccessful) throw ApiErro(r.code, txt)
            return JSONObject(txt)
        }
    }

    /** Chamar fora da thread principal. Devolve sempre uma frase para falar. */
    fun ask(userText: String): String {
        val copia = JSONArray(history.toString()) // para desfazer se algo falhar no meio
        return try {
            perguntar(userText)
        } catch (e: ApiErro) {
            history = copia; e.falado
        } catch (e: IOException) {
            history = copia; "Estou sem conexão com a internet."
        } catch (e: Exception) {
            history = copia; "Tive um problema ao processar isso."
        }
    }

    private fun perguntar(userText: String): String {
        history.put(JSONObject().put("role", "user").put("content", userText))
        repeat(6) {
            val resp = call()
            val content = resp.getJSONArray("content")
            history.put(JSONObject().put("role", "assistant").put("content", content))
            val stop = resp.optString("stop_reason")
            if (stop == "pause_turn") return@repeat // busca web longa: continua
            if (stop != "tool_use") return falar(content).ifBlank { "Feito." }
            val results = JSONArray()
            for (i in 0 until content.length()) {
                val b = content.getJSONObject(i)
                if (b.getString("type") != "tool_use") continue
                val out = runCatching { tools.run(b.getString("name"), b.getJSONObject("input")) }
                    .getOrElse { "Erro: ${it.message}" }
                results.put(JSONObject().put("type", "tool_result")
                    .put("tool_use_id", b.getString("id")).put("content", out))
            }
            history.put(JSONObject().put("role", "user").put("content", results))
        }
        return "Não consegui concluir isso."
    }

    private fun falar(content: JSONArray): String {
        val sb = StringBuilder()
        for (i in 0 until content.length()) {
            val b = content.getJSONObject(i)
            if (b.getString("type") == "text") sb.append(b.getString("text")).append(' ')
        }
        return sb.toString().trim()
    }
}
