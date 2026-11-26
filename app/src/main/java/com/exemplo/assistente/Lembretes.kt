package com.exemplo.assistente

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lembretes guardados no aparelho. O Android apaga os alarmes ao reiniciar,
 * então eles são reagendados pelo BootReceiver a partir desta lista.
 */
object Lembretes {
    private fun prefs(c: Context) = c.getSharedPreferences("lembretes", Context.MODE_PRIVATE)

    private fun lista(c: Context): JSONArray = JSONArray(prefs(c).getString("lista", "[]"))
    private fun gravar(c: Context, a: JSONArray) = prefs(c).edit().putString("lista", a.toString()).apply()

    fun podeAgendar(c: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    @Synchronized
    fun adicionar(c: Context, titulo: String, quando: Long) {
        val p = prefs(c)
        val id = p.getInt("proximo_id", 1)
        p.edit().putInt("proximo_id", if (id >= 1_000_000) 1 else id + 1).apply()
        val a = lista(c).put(JSONObject().put("id", id).put("titulo", titulo).put("quando", quando))
        gravar(c, a)
        agendar(c, id, titulo, quando)
    }

    @Synchronized
    fun remover(c: Context, id: Int) {
        val a = lista(c); val nova = JSONArray()
        for (i in 0 until a.length()) a.getJSONObject(i).let { if (it.getInt("id") != id) nova.put(it) }
        gravar(c, nova)
    }

    /** Reagenda os futuros e descarta os que já passaram (avisando os perdidos). */
    @Synchronized
    fun reagendarTodos(c: Context) {
        val agora = System.currentTimeMillis()
        val a = lista(c); val nova = JSONArray()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            val quando = o.getLong("quando")
            if (quando > agora) {
                nova.put(o)
                if (podeAgendar(c)) agendar(c, o.getInt("id"), o.getString("titulo"), quando)
            } else if (agora - quando < 24 * 3_600_000L) {
                Notifs.mostrar(c, "Lembrete (atrasado)", o.getString("titulo"))
            }
        }
        gravar(c, nova)
    }

    private fun agendar(c: Context, id: Int, titulo: String, quando: Long) {
        val pi = PendingIntent.getBroadcast(c, id,
            Intent(c, ReminderReceiver::class.java).putExtra("id", id).putExtra("titulo", titulo),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        try {
            c.getSystemService(AlarmManager::class.java)
                .setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, pi)
        } catch (_: SecurityException) { /* permissão de alarme exato retirada */ }
    }
}
