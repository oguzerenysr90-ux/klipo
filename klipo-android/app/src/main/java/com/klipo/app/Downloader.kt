package com.klipo.app

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder

/** Doğrudan dosya linklerini indirir ve Download/Klipo klasörüne kaydeder. */
object Downloader {

    /** @param onProgress 0f..1f arası ilerleme; toplam boyut bilinmiyorsa -1f */
    suspend fun download(
        context: Context,
        link: String,
        onProgress: (Float) -> Unit
    ): String = withContext(Dispatchers.IO) {
        if (!link.startsWith("https://")) {
            throw IOException("Lütfen https:// ile başlayan bir link gir.")
        }
        val conn = (URL(link).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Klipo/0.1 (Android)")
        }
        try {
            if (conn.responseCode !in 200..299) {
                throw IOException("Sunucu hata verdi (${conn.responseCode}).")
            }
            val mime = conn.contentType?.substringBefore(';')?.trim().orEmpty()
            if (mime.startsWith("text/")) {
                throw IOException("Bu link doğrudan bir video veya ses dosyası değil.")
            }
            val total = conn.contentLengthLong
            val name = fileName(link, mime)

            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                if (mime.isNotEmpty()) put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Klipo")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("Dosya oluşturulamadı.")

            try {
                val out = resolver.openOutputStream(uri)
                    ?: throw IOException("Dosya yazılamadı.")
                out.use { output ->
                    conn.inputStream.use { input ->
                        val buffer = ByteArray(64 * 1024)
                        var sum = 0L
                        while (true) {
                            ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            sum += read
                            onProgress(if (total > 0) (sum.toFloat() / total).coerceIn(0f, 1f) else -1f)
                        }
                    }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Throwable) {
                resolver.delete(uri, null, null)
                throw e
            }
            name
        } finally {
            conn.disconnect()
        }
    }

    private fun fileName(link: String, mime: String): String {
        val last = try {
            URLDecoder.decode(URL(link).path.substringAfterLast('/'), "UTF-8")
        } catch (e: Exception) {
            ""
        }.trim()
        val base = if (last.isNotEmpty()) last else "klipo_${System.currentTimeMillis()}"
        if (base.contains('.')) return base
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "bin"
        return "$base.$ext"
    }
}
