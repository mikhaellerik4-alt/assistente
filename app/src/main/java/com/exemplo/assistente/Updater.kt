package com.exemplo.assistente

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File

/** Atualização OTA: consulta a última Release do GitHub, baixa o APK e abre o instalador. */
object Updater {

    fun verificar(act: Activity, instalar: Boolean, aviso: (String) -> Unit) {
        Thread {
            fun say(s: String) = act.runOnUiThread { aviso(s) }
            try {
                val http = OkHttpClient()
                val req = Request.Builder()
                    .url("https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/latest")
                    .header("Accept", "application/vnd.github+json").build()
                val json = http.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) throw RuntimeException("GitHub respondeu ${r.code}")
                    JSONObject(r.body!!.string())
                }
                val tag = json.getString("tag_name").removePrefix("v")
                if (!maisNovo(tag, BuildConfig.VERSION_NAME)) {
                    say("Você está na versão mais recente (${BuildConfig.VERSION_NAME})."); return@Thread
                }
                if (!instalar) {
                    say("Nova versão $tag disponível. Toque em \"Buscar e instalar atualização\"."); return@Thread
                }
                val assets = json.getJSONArray("assets")
                var url: String? = null
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.getString("name").endsWith(".apk")) url = a.getString("browser_download_url")
                }
                if (url == null) { say("A versão $tag não tem APK anexado."); return@Thread }

                say("Baixando a versão $tag...")
                val dir = File(act.cacheDir, "update").apply { mkdirs() }
                val apk = File(dir, "update.apk")
                http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                    if (!r.isSuccessful) throw RuntimeException("Download falhou (${r.code})")
                    apk.outputStream().use { o -> r.body!!.byteStream().copyTo(o) }
                }
                act.runOnUiThread { abrirInstalador(act, apk, aviso) }
            } catch (e: Exception) {
                say("Não foi possível atualizar: ${e.message}")
            }
        }.start()
    }

    private fun abrirInstalador(act: Activity, apk: File, aviso: (String) -> Unit) {
        if (!act.packageManager.canRequestPackageInstalls()) {
            aviso("Permita instalar apps deste aplicativo e toque em atualizar de novo.")
            act.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${act.packageName}")))
            return
        }
        val uri = FileProvider.getUriForFile(act, "${act.packageName}.fileprovider", apk)
        act.startActivity(Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    private fun maisNovo(remota: String, atual: String): Boolean {
        val a = remota.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val b = atual.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
