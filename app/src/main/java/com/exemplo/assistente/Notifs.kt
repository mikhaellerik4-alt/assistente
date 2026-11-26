package com.exemplo.assistente

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.concurrent.atomic.AtomicInteger

object Notifs {
    private const val CH_FIXA = "fixa"       // notificação permanente, silenciosa
    private const val CH_AVISOS = "avisos"   // lembretes, mensagens e avisos
    private val ids = AtomicInteger((System.currentTimeMillis() % 100000).toInt() + 100)

    private fun canais(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel("assistente") // canal antigo da v1.0.0
        nm.createNotificationChannel(NotificationChannel(CH_FIXA, "Assistente ativo", NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel(CH_AVISOS, "Lembretes e avisos", NotificationManager.IMPORTANCE_HIGH))
    }

    private fun abrirApp(c: Context): PendingIntent = PendingIntent.getActivity(
        c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun fixa(c: Context): Notification {
        canais(c)
        return Notification.Builder(c, CH_FIXA).setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Assistente ouvindo a palavra de ativação")
            .setContentIntent(abrirApp(c))
            .setOngoing(true).build()
    }

    fun mostrar(c: Context, titulo: String, texto: String, abrir: Intent? = null) {
        canais(c)
        val id = ids.incrementAndGet()
        val pi = if (abrir != null)
            PendingIntent.getActivity(c, id, abrir, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        else abrirApp(c)
        val b = Notification.Builder(c, CH_AVISOS).setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(titulo).setContentText(texto)
            .setStyle(Notification.BigTextStyle().bigText(texto))
            .setContentIntent(pi).setAutoCancel(true)
        try {
            c.getSystemService(NotificationManager::class.java).notify(id, b.build())
        } catch (_: SecurityException) { /* permissão de notificação negada */ }
    }
}
