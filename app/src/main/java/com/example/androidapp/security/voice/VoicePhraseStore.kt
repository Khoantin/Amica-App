package com.example.androidapp.security.voice

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Base64
import com.example.androidapp.pages.weather.CONTACT_UNLOCK_PHRASE
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.text.Normalizer
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

const val VOICE_PHRASE_MAX = 120

enum class VoicePhraseKind(val label: String) {
    ACCESS("Access"), DURESS("Duress"), CANCEL("Cancel")
}

data class VoicePhrases(
    val access: String = "",
    val duress: String = "",
    val cancel: String = ""
) {
    fun phrase(kind: VoicePhraseKind): String = when (kind) {
        VoicePhraseKind.ACCESS -> access
        VoicePhraseKind.DURESS -> duress
        VoicePhraseKind.CANCEL -> cancel
    }

    /** Why these can't be saved. Each phrase is optional. */
    fun validationError(): String? {
        val values = VoicePhraseKind.values().map { normalizeVoicePhrase(phrase(it)) }.filter { it.isNotEmpty() }
        if (values.any { it.split(' ').size < 3 || it.length > VOICE_PHRASE_MAX }) {
            return "Use 3 or more words per phrase, up to $VOICE_PHRASE_MAX characters."
        }
        if (values.distinct().size != values.size) return "Choose a different phrase for each action."
        return if (duress.isBlank()) null else duressError(duress)
    }

    /**
     * What the weather cover listens for. Phrases saved by earlier versions
     * that are no longer allowed are left out, without disabling the others.
     */
    fun usable(): Map<VoicePhraseKind, String> = VoicePhraseKind.values()
        .associateWith { normalizeVoicePhrase(phrase(it)) }
        .filterValues { it.isNotEmpty() && it.split(' ').size >= 3 }
        .filter { (kind, value) -> kind != VoicePhraseKind.DURESS || duressError(value) == null }

    companion object {
        /** Why [phrase] can't send an alert, or null if it can. */
        fun duressError(phrase: String): String? {
            val normalized = normalizeVoicePhrase(phrase)
            val words = normalized.split(' ').filter { it.isNotEmpty() }
            return when {
                words.size < 3 -> "Use at least 3 words."
                normalized.length > VOICE_PHRASE_MAX -> "Use up to $VOICE_PHRASE_MAX characters."
                words.distinct().size < 3 -> "Use at least 3 different words."
                normalized == CONTACT_UNLOCK_PHRASE -> "That phrase already opens the app. Choose another."
                words.all { it in EVERYDAY_WORDS } -> "That's too easy to say by chance. Add a less common word."
                else -> null
            }
        }

        // A phrase made only of these could come up in ordinary conversation,
        // or in someone asking a weather app a question.
        private val EVERYDAY_WORDS = """
            a an and are am is was be been the this that these those it its i im you your me my we us our they them
            he she to of in on at for with from up out so very really just not no yes ok okay please thank thanks
            hello hi hey bye goodbye good great fine nice morning afternoon evening night day today tonight tomorrow
            yesterday now later soon see how what whats hows when where who why which can could will would do does did
            doing done going go come get have has had like want need know think say tell show s m re ll t ve d
            weather forecast rain raining rainy snow snowing sun sunny cloud cloudy wind windy hot cold warm outside
            temperature degrees week weekend much many time there here all everyone
        """.split(Regex("\\s+")).filter { it.isNotEmpty() }.toSet()
    }
}

fun normalizeVoicePhrase(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT)
        .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
        .trim()
        .replace(Regex("\\s+"), " ")

/** Local encrypted storage, excluded from Android backup. Never logs phrases. */
class VoicePhraseStore(context: Context) {
    private val file = AtomicFile(File(context.applicationContext.noBackupFilesDir, "voice_phrases.enc"))
    private val alias = "deals_voice_phrases_v1"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build())
        }.generateKey()
    }

    fun load(): VoicePhrases {
        val bytes = try { file.readFully() } catch (_: java.io.FileNotFoundException) {
            return VoicePhrases()
        }
        val envelope = JSONObject(bytes.toString(Charsets.UTF_8))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128,
            Base64.decode(envelope.getString("iv"), Base64.NO_WRAP)))
        val plain = cipher.doFinal(Base64.decode(envelope.getString("data"), Base64.NO_WRAP))
        val json = JSONObject(plain.toString(Charsets.UTF_8))
        return VoicePhrases(json.getString("access"), json.getString("duress"), json.getString("cancel"))
    }

    fun save(phrases: VoicePhrases) {
        require(phrases.validationError() == null)
        val plain = JSONObject().put("access", phrases.access.trim())
            .put("duress", phrases.duress.trim()).put("cancel", phrases.cancel.trim())
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val data = cipher.doFinal(plain.toString().toByteArray(Charsets.UTF_8))
        val envelope = JSONObject()
            .put("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .put("data", Base64.encodeToString(data, Base64.NO_WRAP))
        val stream = file.startWrite()
        try {
            stream.write(envelope.toString().toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
    }

    fun clear() { file.delete() }
}
