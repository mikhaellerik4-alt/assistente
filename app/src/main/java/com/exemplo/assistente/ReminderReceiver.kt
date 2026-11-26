package com.exemplo.assistente

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Notifs.mostrar(c, "Lembrete", i.getStringExtra("titulo") ?: "")
        val id = i.getIntExtra("id", -1)
        if (id >= 0) Lembretes.remover(c, id)
    }
}

/**
 * Depois de reiniciar o celular ou atualizar o app: reagenda os lembretes e
 * avisa para reativar o assistente. O Android 14+ não deixa ligar o microfone
 * sozinho nesses momentos; é preciso abrir o app uma vez.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Lembretes.reagendarTodos(c)
        if (Config.get(c, Config.CLAUDE_KEY).isNotBlank())
            Notifs.mostrar(c, "Assistente desligado", "Toque aqui e depois em \"Salvar e iniciar\" para reativar.")
    }
}
