package com.captionai.app.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Google Gemini ile konuşmayı kelime zamanlarıyla yazıya döker.
 * Not: Gemini kesin kelime zamanı vermez, zamanlar model tahminidir.
 */
class GeminiClient {

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.MINUTES)
        .readTimeout(5, TimeUnit.MINUTES)
        .build()

    suspend fun transcribe(
        apiKey: String,
        model: String,
        audio: File,
        languageCode: String?,
        durationMs: Long
    ): List<Word> {
        if (apiKey.isBlank()) throw WhisperException("Gemini API anahtarı girilmemiş. Ayarlar'dan ekleyin.")
        if (audio.length() > MAX_BYTES) {
            throw WhisperException("Ses dosyası çok büyük (18 MB sınırı). Daha kısa bir video deneyin.")
        }
        val b64 = withContext(Dispatchers.IO) { Base64.encodeToString(audio.readBytes(), Base64.NO_WRAP) }

        var code = 0
        var body = ""
        for (mime in MIMES) {
            val r = post(apiKey, model.ifBlank { DEFAULT_MODEL }, buildBody(b64, mime, languageCode))
            code = r.first
            body = r.second
            if (code in 200..299) break
            if (code == 400 && body.contains("mime", ignoreCase = true)) continue
            break
        }
        if (code !in 200..299) throw WhisperException(errorMessage(code, body))

        val words = try {
            parse(JSONObject(body), durationMs)
        } catch (e: WhisperException) {
            throw e
        } catch (e: Exception) {
            throw WhisperException("Yanıt çözümlenemedi: ${e.message}")
        }
        if (words.isEmpty()) throw WhisperException("Videoda konuşma bulunamadı.")
        return words
    }

    private fun buildBody(b64: String, mime: String, languageCode: String?): String {
        val lang = if (languageCode.isNullOrBlank()) "Detect the spoken language automatically."
        else "The spoken language is ${languageLabel(languageCode)}."
        val prompt = "Transcribe the speech in this audio word by word. $lang " +
            "Return ONLY a JSON object of the form " +
            "{\"words\":[{\"word\":\"...\",\"start\":0.00,\"end\":0.00}]} " +
            "where start and end are decimal seconds from the very beginning of the audio. " +
            "Keep the original language, do not translate, and do not add words that are not spoken. " +
            "If there is no speech return {\"words\":[]}."
        val parts = JSONArray()
            .put(JSONObject().put("text", prompt))
            .put(JSONObject().put("inline_data", JSONObject().put("mime_type", mime).put("data", b64)))
        return JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", parts)))
            .put(
                "generationConfig",
                JSONObject().put("responseMimeType", "application/json").put("temperature", 0.0)
            )
            .toString()
    }

    private suspend fun post(apiKey: String, model: String, json: String): Pair<Int, String> {
        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
            .header("x-goog-api-key", apiKey)
            .post(json.toRequestBody("application/json".toMediaType()))
            .build()
        val call = http.newCall(request)
        val response = suspendCancellableCoroutine<Response> { cont ->
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(
                        WhisperException("Ağ hatası: ${e.message ?: "bağlantı kurulamadı"}")
                    )
                }

                override fun onResponse(call: Call, response: Response) {
                    cont.resume(response)
                }
            })
        }
        return withContext(Dispatchers.IO) { response.use { it.code to (it.body?.string() ?: "") } }
    }

    private fun errorMessage(code: Int, body: String): String {
        val apiMsg = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message")
        }.getOrNull()
        val base = when (code) {
            400 -> "İstek reddedildi (400). Anahtar veya model adı hatalı olabilir."
            401, 403 -> "Gemini API anahtarı geçersiz veya yetkisiz ($code)."
            404 -> "Model bulunamadı (404). Ayarlar'dan model adını kontrol edin."
            429 -> "Gemini istek limiti doldu (429). Biraz bekleyip tekrar deneyin."
            in 500..599 -> "Gemini sunucu hatası ($code). Biraz sonra tekrar deneyin."
            else -> "İstek başarısız ($code)."
        }
        return if (!apiMsg.isNullOrBlank()) "$base\n$apiMsg" else base
    }

    private fun parse(resp: JSONObject, durationMs: Long): List<Word> {
        val block = resp.optJSONObject("promptFeedback")?.optString("blockReason")
        if (!block.isNullOrBlank()) throw WhisperException("Gemini isteği engelledi: $block")

        val partsArr = resp.optJSONArray("candidates")?.optJSONObject(0)
            ?.optJSONObject("content")?.optJSONArray("parts")
            ?: throw WhisperException("Gemini boş yanıt döndürdü.")
        val sb = StringBuilder()
        for (i in 0 until partsArr.length()) sb.append(partsArr.getJSONObject(i).optString("text"))
        var text = sb.toString().trim()
        val a = text.indexOf('{')
        val b = text.lastIndexOf('}')
        if (a < 0 || b <= a) throw WhisperException("Gemini yanıtı JSON değil.")
        text = text.substring(a, b + 1)

        val arr = JSONObject(text).optJSONArray("words") ?: return emptyList()
        val texts = mutableListOf<String>()
        val starts = mutableListOf<Long>()
        val ends = mutableListOf<Long>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val w = o.optString("word").trim()
            if (w.isEmpty()) continue
            texts += w
            starts += parseTime(o.opt("start"))
            ends += parseTime(o.opt("end"))
        }
        if (texts.isEmpty()) return emptyList()

        var valid = true
        for (i in texts.indices) {
            if (starts[i] < 0 || ends[i] < starts[i]) valid = false
            if (i > 0 && starts[i] < starts[i - 1]) valid = false
        }
        if (durationMs > 0 && ends.last() > durationMs * 1.2 + 2000) valid = false
        if (starts.last() == 0L) valid = false

        if (!valid) return distribute(texts, if (durationMs > 0) durationMs else texts.size * 400L)

        val out = mutableListOf<Word>()
        for (i in texts.indices) {
            val s = starts[i]
            var e = ends[i]
            if (i + 1 < texts.size && starts[i + 1] > s) e = minOf(e, starts[i + 1])
            out += Word(texts[i], s, maxOf(e, s + 80))
        }
        return out
    }

    /** Geçersiz zaman gelirse kelimeleri harf sayısına göre süreye yayar. */
    private fun distribute(texts: List<String>, totalMs: Long): List<Word> {
        val weights = texts.map { it.length + 1 }
        val sum = weights.sum().toDouble()
        var t = 0.0
        return texts.mapIndexed { i, w ->
            val s = t
            t += totalMs * weights[i] / sum
            Word(w, s.toLong(), maxOf(t.toLong(), s.toLong() + 80))
        }
    }

    /** Sayı (saniye) ya da "m:ss.s" metnini ms'ye çevirir. */
    private fun parseTime(v: Any?): Long {
        return when (v) {
            is Number -> (v.toDouble() * 1000).toLong()
            is String -> {
                val s = v.trim()
                if (s.contains(":")) {
                    val p = s.split(":")
                    val mins = p[0].toDoubleOrNull() ?: 0.0
                    val secs = p.getOrNull(1)?.toDoubleOrNull() ?: 0.0
                    ((mins * 60 + secs) * 1000).toLong()
                } else (s.toDoubleOrNull() ?: 0.0).times(1000).toLong()
            }
            else -> 0L
        }
    }

    companion object {
        const val DEFAULT_MODEL = "gemini-3.8-flash"
        private const val MAX_BYTES = 18L * 1024 * 1024
        private val MIMES = listOf("audio/m4a", "audio/mp4", "audio/aac")
    }
}
