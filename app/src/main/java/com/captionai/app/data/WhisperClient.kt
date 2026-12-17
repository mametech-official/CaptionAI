package com.captionai.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class WhisperException(message: String) : Exception(message)

class WhisperClient {

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.MINUTES)
        .readTimeout(5, TimeUnit.MINUTES)
        .build()

    suspend fun transcribe(apiKey: String, audio: File, languageCode: String?): List<Word> {
        if (apiKey.isBlank()) throw WhisperException("API anahtarı girilmemiş. Ayarlar'dan ekleyin.")
        if (audio.length() > MAX_BYTES) {
            throw WhisperException("Ses dosyası 25 MB sınırını aşıyor. Daha kısa bir video deneyin.")
        }

        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", audio.name, audio.asRequestBody("audio/mp4".toMediaType()))
            .addFormDataPart("model", "whisper-1")
            .addFormDataPart("response_format", "verbose_json")
            .addFormDataPart("timestamp_granularities[]", "word")
            .addFormDataPart("timestamp_granularities[]", "segment")
        if (!languageCode.isNullOrBlank()) multipart.addFormDataPart("language", languageCode)

        val request = Request.Builder()
            .url("https://api.openai.com/v1/audio/transcriptions")
            .header("Authorization", "Bearer $apiKey")
            .post(multipart.build())
            .build()

        val call = http.newCall(request)
        val response = suspendCancellableCoroutine<Response> { cont ->
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) {
                        cont.resumeWithException(
                            WhisperException("Ağ hatası: ${e.message ?: "bağlantı kurulamadı"}")
                        )
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    cont.resume(response)
                }
            })
        }

        val (code, body) = withContext(Dispatchers.IO) {
            response.use { it.code to (it.body?.string() ?: "") }
        }

        if (code !in 200..299) throw WhisperException(errorMessage(code, body))

        val words = try {
            parseWords(JSONObject(body))
        } catch (e: Exception) {
            throw WhisperException("Yanıt çözümlenemedi: ${e.message}")
        }
        if (words.isEmpty()) throw WhisperException("Videoda konuşma bulunamadı.")
        return words
    }

    private fun errorMessage(code: Int, body: String): String {
        val apiMsg = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message")
        }.getOrNull()
        val base = when (code) {
            401 -> "API anahtarı geçersiz (401)."
            403 -> "Bu anahtarın Whisper erişimi yok (403)."
            413 -> "Ses dosyası çok büyük (413)."
            429 -> "İstek limiti veya bakiye yetersiz (429)."
            in 500..599 -> "OpenAI sunucu hatası ($code). Biraz sonra tekrar deneyin."
            else -> "İstek başarısız ($code)."
        }
        return if (!apiMsg.isNullOrBlank()) "$base\n$apiMsg" else base
    }

    private fun parseWords(json: JSONObject): List<Word> {
        val out = mutableListOf<Word>()

        val arr = json.optJSONArray("words")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val text = o.optString("word").trim()
                if (text.isEmpty()) continue
                val s = (o.optDouble("start", 0.0) * 1000).toLong()
                val e = (o.optDouble("end", 0.0) * 1000).toLong()
                out += Word(text, s, maxOf(e, s + 50))
            }
        }
        if (out.isNotEmpty()) return out

        // Yedek: kelime zamanı yoksa segmentleri kelimelere eşit dağıt
        val segs = json.optJSONArray("segments") ?: return out
        for (i in 0 until segs.length()) {
            val seg = segs.getJSONObject(i)
            val parts = seg.optString("text").trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            if (parts.isEmpty()) continue
            val s = (seg.optDouble("start", 0.0) * 1000).toLong()
            val e = (seg.optDouble("end", 0.0) * 1000).toLong()
            val step = (e - s).coerceAtLeast(parts.size * 50L) / parts.size
            parts.forEachIndexed { k, p ->
                out += Word(p, s + k * step, s + (k + 1) * step)
            }
        }
        return out
    }

    private companion object {
        const val MAX_BYTES = 25L * 1024 * 1024
    }
}
