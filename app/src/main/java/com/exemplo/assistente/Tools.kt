package com.exemplo.assistente

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.provider.ContactsContract
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class Tools(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("assistente", Context.MODE_PRIVATE)

    fun definitions() = JSONArray("""[
 {"name":"calcular","description":"Avalia uma expressão matemática com + - * / e parênteses; decimais com ponto. Converta porcentagens antes (ex.: 15% de 80 vira 80*0.15).","input_schema":{"type":"object","properties":{"expressao":{"type":"string"}},"required":["expressao"]}},
 {"name":"compras_adicionar","description":"Adiciona itens à lista de compras.","input_schema":{"type":"object","properties":{"itens":{"type":"array","items":{"type":"string"}}},"required":["itens"]}},
 {"name":"compras_listar","description":"Lê a lista de compras.","input_schema":{"type":"object","properties":{}}},
 {"name":"compras_remover","description":"Remove itens da lista de compras.","input_schema":{"type":"object","properties":{"itens":{"type":"array","items":{"type":"string"}}},"required":["itens"]}},
 {"name":"criar_lembrete","description":"Agenda um lembrete com notificação.","input_schema":{"type":"object","properties":{"titulo":{"type":"string"},"quando_iso":{"type":"string","description":"Data e hora local ISO-8601, ex.: 2026-11-25T15:00"}},"required":["titulo","quando_iso"]}},
 {"name":"criar_compromisso","description":"Cria um evento na agenda do celular.","input_schema":{"type":"object","properties":{"titulo":{"type":"string"},"inicio_iso":{"type":"string"},"fim_iso":{"type":"string","description":"Opcional; padrão 1 hora depois"},"local":{"type":"string"}},"required":["titulo","inicio_iso"]}},
 {"name":"enviar_mensagem","description":"Prepara uma mensagem para um contato; o usuário confirma o envio tocando na notificação.","input_schema":{"type":"object","properties":{"app":{"type":"string","enum":["whatsapp","instagram","outro"]},"contato":{"type":"string","description":"Nome do contato ou número"},"texto":{"type":"string"}},"required":["app","contato","texto"]}},
 {"type":"web_search_20250305","name":"web_search","max_uses":3}
]""")

    fun run(nome: String, a: JSONObject): String = when (nome) {
        "calcular" -> calcular(a.getString("expressao"))
        "compras_adicionar" -> { val l = compras(); l.addAll(lista(a)); salvar(l); "Adicionado. Agora: ${l.joinToString()}" }
        "compras_listar" -> compras().let { if (it.isEmpty()) "Lista vazia" else it.joinToString() }
        "compras_remover" -> { val l = compras(); val r = lista(a).map { it.lowercase() }
            l.removeAll { it.lowercase() in r }; salvar(l); "Removido. Agora: ${l.joinToString()}" }
        "criar_lembrete" -> lembrete(a.getString("titulo"), a.getString("quando_iso"))
        "criar_compromisso" -> compromisso(a.getString("titulo"), a.getString("inicio_iso"),
            a.optString("fim_iso"), a.optString("local"))
        "enviar_mensagem" -> mensagem(a.getString("app"), a.getString("contato"), a.getString("texto"))
        else -> "Ferramenta desconhecida"
    }

    // ---------- compras ----------
    private fun lista(a: JSONObject) = (0 until a.getJSONArray("itens").length()).map { a.getJSONArray("itens").getString(it) }
    private fun compras(): MutableList<String> {
        val j = JSONArray(prefs.getString("compras", "[]"))
        return (0 until j.length()).map { j.getString(it) }.toMutableList()
    }
    private fun salvar(l: List<String>) = prefs.edit().putString("compras", JSONArray(l).toString()).apply()

    // ---------- contas ----------
    private fun calcular(e: String) = try {
        val v = Calc(e.replace(" ", "").replace(",", ".")).parse()
        if (v == Math.floor(v) && Math.abs(v) < 1e15) v.toLong().toString() else "%.4f".format(v)
    } catch (ex: Exception) { "Expressão inválida" }

    private class Calc(val s: String) {
        var p = 0
        fun parse(): Double { val v = expr(); require(p == s.length); return v }
        fun peek() = if (p < s.length) s[p] else '\u0000'
        fun expr(): Double { var v = term()
            while (peek() == '+' || peek() == '-') { val o = s[p++]; val t = term(); v = if (o == '+') v + t else v - t }
            return v }
        fun term(): Double { var v = factor()
            while (peek() == '*' || peek() == '/') { val o = s[p++]; val f = factor(); v = if (o == '*') v * f else v / f }
            return v }
        fun factor(): Double {
            if (peek() == '-') { p++; return -factor() }
            if (peek() == '(') { p++; val v = expr(); require(peek() == ')'); p++; return v }
            val st = p; while (peek().isDigit() || peek() == '.') p++
            return s.substring(st, p).toDouble()
        }
    }

    // ---------- lembrete ----------
    private fun lembrete(titulo: String, quando: String): String {
        val t = Datas.paraMillis(quando)
        if (t <= System.currentTimeMillis()) return "Esse horário já passou; peça um horário futuro"
        if (!Lembretes.podeAgendar(ctx)) return "Falta permitir alarmes e lembretes nas configurações do Android"
        Lembretes.adicionar(ctx, titulo, t)
        return "Lembrete criado para $quando"
    }

    // ---------- agenda ----------
    private fun compromisso(titulo: String, ini: String, fim: String, local: String): String {
        val zone = ZoneId.systemDefault()
        val i = Datas.paraMillis(ini)
        val f = if (fim.isBlank()) i + 3_600_000 else Datas.paraMillis(fim)
        val calId = ctx.contentResolver.query(CalendarContract.Calendars.CONTENT_URI,
            arrayOf(CalendarContract.Calendars._ID),
            "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ? AND ${CalendarContract.Calendars.VISIBLE} = 1",
            arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString()),
            "${CalendarContract.Calendars.IS_PRIMARY} DESC"
        )?.use { if (it.moveToFirst()) it.getLong(0) else null } ?: return "Nenhuma agenda com permissão de escrita"
        val v = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, calId)
            put(CalendarContract.Events.TITLE, titulo)
            put(CalendarContract.Events.DTSTART, i)
            put(CalendarContract.Events.DTEND, f)
            put(CalendarContract.Events.EVENT_TIMEZONE, zone.id)
            if (local.isNotBlank()) put(CalendarContract.Events.EVENT_LOCATION, local)
        }
        ctx.contentResolver.insert(CalendarContract.Events.CONTENT_URI, v)
            ?: return "Não consegui salvar na agenda"
        return "Compromisso salvo na agenda"
    }

    // ---------- mensagens ----------
    private fun numero(contato: String): String? {
        val dig = contato.filter { it.isDigit() }
        val bruto = if (dig.length >= 8) dig else ctx.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?", arrayOf("%$contato%"), null
        )?.use { if (it.moveToFirst()) it.getString(0).filter(Char::isDigit) else null } ?: return null
        return if (bruto.length in 10..11) "55$bruto" else bruto
    }

    private fun mensagem(app: String, contato: String, texto: String): String {
        val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto)
        val intent = when (app) {
            "whatsapp" -> {
                val n = numero(contato) ?: return "Não encontrei o número de $contato"
                Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$n?text=${Uri.encode(texto)}")).setPackage("com.whatsapp")
            }
            "instagram" -> share.setPackage("com.instagram.android")
            else -> Intent.createChooser(share, "Enviar")
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        Notifs.mostrar(ctx, "Mensagem pronta para $contato", "Toque para abrir e enviar", intent)
        return "Mensagem preparada. O usuário precisa tocar na notificação para enviar."
    }
}

/** Aceita "2026-11-25T15:00", "2026-11-25T15:00:00", com ou sem fuso ("-03:00", "Z"). */
object Datas {
    fun paraMillis(s: String): Long {
        val t = s.trim().replace(' ', 'T')
        runCatching { return OffsetDateTime.parse(t).toInstant().toEpochMilli() }
        runCatching { return ZonedDateTime.parse(t).toInstant().toEpochMilli() }
        return LocalDateTime.parse(t).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
}
