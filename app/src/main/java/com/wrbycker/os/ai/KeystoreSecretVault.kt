package com.wrbycker.os.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

sealed interface KeyReadResult {
    data class Present(val apiKey: String) : KeyReadResult
    data object Empty : KeyReadResult
    data class Invalidated(val reason: String) : KeyReadResult
}

internal interface VaultCryptoBackend {
    fun encrypt(plainBytes: ByteArray): Pair<ByteArray, ByteArray>
    fun decrypt(iv: ByteArray, ciphertext: ByteArray): ByteArray
    fun deleteKey()
}

internal class AndroidKeystoreCryptoBackend(
    private val keyAlias: String
) : VaultCryptoBackend {
    override fun encrypt(plainBytes: ByteArray): Pair<ByteArray, ByteArray> {
        val secretKey = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        return cipher.iv to cipher.doFinal(plainBytes)
    }

    override fun decrypt(iv: ByteArray, ciphertext: ByteArray): ByteArray {
        val secretKey = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }

    override fun deleteKey() {
        runCatching {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            if (keyStore.containsAlias(keyAlias)) {
                keyStore.deleteEntry(keyAlias)
            }
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

class KeystoreSecretVault internal constructor(
    context: Context,
    private val crypto: VaultCryptoBackend
) {
    constructor(context: Context) : this(context, AndroidKeystoreCryptoBackend(KEY_ALIAS))

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveApiKey(rawKey: String): Boolean {
        val trimmed = rawKey.trim()
        if (trimmed.isBlank()) {
            clearApiKey()
            return true
        }
        val bytes = trimmed.toByteArray(Charsets.UTF_8)
        return try {
            writeEncrypted(bytes)
            true
        } catch (_: KeyPermanentlyInvalidatedException) {
            resetKeystoreAndClear()
            runCatching {
                writeEncrypted(bytes)
                true
            }.getOrDefault(false)
        } catch (_: GeneralSecurityException) {
            resetKeystoreAndClear()
            runCatching {
                writeEncrypted(bytes)
                true
            }.getOrDefault(false)
        } catch (_: Exception) {
            false
        }
    }

    private fun writeEncrypted(plainBytes: ByteArray) {
        val (iv, encrypted) = crypto.encrypt(plainBytes)
        val encoded = "${Base64.encodeToString(iv, Base64.NO_WRAP)}:${Base64.encodeToString(encrypted, Base64.NO_WRAP)}"
        prefs.edit().putString(KEY_API_BLOB, encoded).apply()
    }

    fun readApiKeySafe(): KeyReadResult {
        val blob = prefs.getString(KEY_API_BLOB, null) ?: return KeyReadResult.Empty
        val parts = blob.split(":")
        if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            clearApiKey()
            return KeyReadResult.Invalidated("Token corrupto limpiado. Vuelve a ingresar tu API Key.")
        }
        return try {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val plain = String(crypto.decrypt(iv, ciphertext), Charsets.UTF_8)
            KeyReadResult.Present(plain)
        } catch (_: KeyPermanentlyInvalidatedException) {
            resetKeystoreAndClear()
            KeyReadResult.Invalidated("La clave del Keystore expiró por cambios de seguridad. Ingresa tu API Key nuevamente.")
        } catch (_: AEADBadTagException) {
            resetKeystoreAndClear()
            KeyReadResult.Invalidated("No se pudo verificar la integridad de la API Key. Vuelve a ingresarla.")
        } catch (_: GeneralSecurityException) {
            resetKeystoreAndClear()
            KeyReadResult.Invalidated("Error de descifrado en Keystore. Vuelve a ingresar tu API Key.")
        } catch (_: IllegalArgumentException) {
            clearApiKey()
            KeyReadResult.Invalidated("Formato de clave inválido limpiado. Ingresa tu API Key nuevamente.")
        }
    }

    fun readApiKey(): String? = (readApiKeySafe() as? KeyReadResult.Present)?.apiKey

    fun hasApiKey(): Boolean = !prefs.getString(KEY_API_BLOB, null).isNullOrBlank()

    fun maskedKeyPreview(): String {
        val key = readApiKey() ?: return ""
        if (key.length <= 8) return "••••••••"
        return "${key.take(4)}••••••••${key.takeLast(4)}"
    }

    fun clearApiKey() {
        prefs.edit().remove(KEY_API_BLOB).apply()
    }

    private fun resetKeystoreAndClear() {
        clearApiKey()
        crypto.deleteKey()
    }

    companion object {
        private const val KEY_ALIAS = "wrbycker_os_byok_aes_gcm"
        private const val PREFS_NAME = "wrbycker_keystore_vault"
        private const val KEY_API_BLOB = "enc_api_key"
    }
}
