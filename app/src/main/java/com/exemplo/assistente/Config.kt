package com.exemplo.assistente

import android.content.Context

/** Chaves e caminhos ficam só no aparelho (armazenamento privado do app). */
object Config {
    const val CLAUDE_KEY = "claude_key"
    const val PICOVOICE_KEY = "picovoice_key"
    const val PPN_PATH = "ppn_path"
    const val PV_PATH = "pv_path"

    fun get(c: Context, k: String): String =
        c.getSharedPreferences("config", Context.MODE_PRIVATE).getString(k, "") ?: ""

    fun set(c: Context, k: String, v: String) =
        c.getSharedPreferences("config", Context.MODE_PRIVATE).edit().putString(k, v).apply()
}
