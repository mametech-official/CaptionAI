package com.captionai.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** API anahtarı Android Keystore ile şifrelenmiş olarak saklanır; koda gömülü değildir. */
class SettingsStore(context: Context) {

    private val prefs: SharedPreferences = create(context.applicationContext)

    var apiKey: String
        get() = prefs.getString(KEY_API, "") ?: ""
        set(value) = prefs.edit().putString(KEY_API, value.trim()).apply()

    /** "auto" = otomatik algıla */
    var languageCode: String
        get() = prefs.getString(KEY_LANG, "tr") ?: "tr"
        set(value) = prefs.edit().putString(KEY_LANG, value).apply()

    /** "gemini" veya "openai" */
    var provider: String
        get() = prefs.getString(KEY_PROVIDER, "gemini") ?: "gemini"
        set(value) = prefs.edit().putString(KEY_PROVIDER, value).apply()

    var geminiKey: String
        get() = prefs.getString(KEY_GEMINI, "") ?: ""
        set(value) = prefs.edit().putString(KEY_GEMINI, value.trim()).apply()

    var geminiModel: String
        get() = prefs.getString(KEY_GEMINI_MODEL, GeminiClient.DEFAULT_MODEL) ?: GeminiClient.DEFAULT_MODEL
        set(value) = prefs.edit().putString(KEY_GEMINI_MODEL, value.trim()).apply()

    fun activeKey(): String = if (provider == "gemini") geminiKey else apiKey

    private companion object {
        const val KEY_PROVIDER = "provider"
        const val KEY_GEMINI = "gemini_api_key"
        const val KEY_GEMINI_MODEL = "gemini_model"
        const val FILE = "secure_prefs"
        const val KEY_API = "openai_api_key"
        const val KEY_LANG = "language_code"

        fun create(context: Context): SharedPreferences {
            fun build(): SharedPreferences {
                val masterKey = MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                return EncryptedSharedPreferences.create(
                    context, FILE, masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
            }
            return try {
                build()
            } catch (e: Exception) {
                context.deleteSharedPreferences(FILE)
                build()
            }
        }
    }
}
