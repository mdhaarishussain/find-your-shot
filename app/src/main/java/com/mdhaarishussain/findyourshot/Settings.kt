package com.mdhaarishussain.findyourshot

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import com.mdhaarishussain.findyourshot.core.SceneAi
import com.mdhaarishussain.findyourshot.core.edit.Guides
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** The few choices the app remembers. The AI key is locked with a key that never leaves the phone's own key store. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var service: SceneAi.Service
        get() = SceneAi.Service.entries.firstOrNull { it.name == prefs.getString("service", null) } ?: SceneAi.Service.CLAUDE
        set(v) = prefs.edit { putString("service", v.name) }

    var guide: Guides.Kind
        get() = Guides.Kind.entries.firstOrNull { it.name == prefs.getString("guide", null) } ?: Guides.Kind.NONE
        set(v) = prefs.edit { putString("guide", v.name) }

    /** The look that the camera is set to, or null for none. */
    var film: String?
        get() = prefs.getString("film", null)
        set(v) = prefs.edit { putString("film", v) }

    var keepWhole: Boolean
        get() = prefs.getBoolean("keepWhole", false)
        set(v) = prefs.edit { putBoolean("keepWhole", v) }

    fun model(s: SceneAi.Service): String = prefs.getString("model-${s.name}", null)?.takeIf { it.isNotBlank() } ?: s.model
    fun setModel(s: SceneAi.Service, v: String) = prefs.edit { putString("model-${s.name}", v.trim()) }

    fun hasKey(s: SceneAi.Service) = prefs.contains("key-${s.name}")

    fun key(s: SceneAi.Service): String? = runCatching {
        val raw = Base64.decode(prefs.getString("key-${s.name}", null) ?: return null, Base64.NO_WRAP)
        val c = Cipher.getInstance(CIPHER)
        c.init(Cipher.DECRYPT_MODE, lock(), GCMParameterSpec(128, raw, 0, 12))
        String(c.doFinal(raw, 12, raw.size - 12), Charsets.UTF_8)
    }.getOrNull()

    /** @return false when the phone's key store refused. The key is then not kept at all. */
    fun setKey(s: SceneAi.Service, key: String?): Boolean {
        if (key.isNullOrBlank()) { prefs.edit { remove("key-${s.name}") }; return true }
        return runCatching {
            val c = Cipher.getInstance(CIPHER)
            c.init(Cipher.ENCRYPT_MODE, lock())
            val out = c.iv + c.doFinal(key.trim().toByteArray(Charsets.UTF_8))
            prefs.edit { putString("key-${s.name}", Base64.encodeToString(out, Base64.NO_WRAP)) }
        }.isSuccess
    }

    private fun lock(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build(),
            )
            generateKey()
        }
    }

    private companion object { const val CIPHER = "AES/GCM/NoPadding"; const val ALIAS = "scene-ai" }
}
