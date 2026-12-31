package com.evglukhov.twobrotherschess.data.online

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal data class SavedMatch(val url: String, val token: String, val gameId: String?)

/** Accessed on the client IO dispatcher. The server address is authenticated with the ciphertext. */
internal class OnlineSessionStore(context: Context, name: String = "online_session") {
    private val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    @Synchronized
    fun load(): SavedMatch? {
        val url = prefs.getString("url", null) ?: return null
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val iv = Base64.decode(prefs.getString("iv", null), Base64.NO_WRAP)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD(url.toByteArray())
            val bytes = Base64.decode(prefs.getString("data", null), Base64.NO_WRAP)
            val fields = cipher.doFinal(bytes).decodeToString().split('\n', limit = 2)
            SavedMatch(url, fields.first(), fields.last().ifEmpty { null })
        }.onFailure { clear() }.getOrNull()
    }

    @Synchronized
    fun save(match: SavedMatch) {
        runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key())
            cipher.updateAAD(match.url.toByteArray())
            val bytes = cipher.doFinal((match.token + "\n" + match.gameId.orEmpty()).toByteArray())
            prefs.edit()
                .putString("url", match.url)
                .putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                .putString("data", Base64.encodeToString(bytes, Base64.NO_WRAP))
                .apply()
        }.onFailure { clear() }
    }

    @Synchronized
    fun clear() = prefs.edit().clear().apply()

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).run {
            init(spec)
            generateKey()
        }
    }

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS = "online_session_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
    }
}
