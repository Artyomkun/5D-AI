package android.src.main.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import androidx.core.content.edit

interface TokenStorage {
    fun save(session: AuthSession)
    fun load(): AuthSession?
    fun clear()
}

class KeystoreTokenStorage(context: Context) : TokenStorage {
    private val tokens = context.getSharedPreferences("auth_tokens", Context.MODE_PRIVATE)
    private val profile = context.getSharedPreferences("auth_profile", Context.MODE_PRIVATE)
    private var cachedKey: SecretKey? = null

    override fun save(session: AuthSession) {
        val encryptedAccess = encrypt(session.accessToken) ?: throw IllegalStateException("Не удалось зашифровать access token")
        val encryptedRefresh = encrypt(session.refreshToken) ?: throw IllegalStateException("Не удалось зашифровать refresh token")
        tokens.edit {
            putString(KEY_ACCESS_TOKEN, encryptedAccess)
            putString(KEY_REFRESH_TOKEN, encryptedRefresh)
            putLong(KEY_EXPIRES_AT, session.expiresAt)
        }
        profile.edit {
            putString(KEY_USER_ID, session.userId)
            putString(KEY_EMAIL, session.email ?: "")
        }
    }

    override fun load(): AuthSession? {
        val accessToken = tokens.getString(KEY_ACCESS_TOKEN, null)?.let { decrypt(it) } ?: return null
        val refreshToken = tokens.getString(KEY_REFRESH_TOKEN, null)?.let { decrypt(it) } ?: return null
        val userId = profile.getString(KEY_USER_ID, null) ?: return null
        val email = profile.getString(KEY_EMAIL, null)
        val expiresAt = tokens.getLong(KEY_EXPIRES_AT, 0)
        return AuthSession(
            userId = userId,
            email = email?.takeIf { it.isNotEmpty() },
            accessToken = accessToken,
            refreshToken = refreshToken,
            expiresAt = expiresAt
        )
    }

    override fun clear() {
        tokens.edit { clear() }
        profile.edit { clear() }
        cachedKey = null
        try {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(AUTH_KEY_ALIAS)
        } catch (e: Exception) {
            Log.e(TAG, "Не удалось удалить ключ из Keystore при clear", e)
        }
    }

    private fun getOrCreateKey(alias: String): SecretKey {
        cachedKey?.let { return it }
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(alias, null) as? SecretKey)?.let { found ->
            cachedKey = found
            return found
        }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val builder = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
         .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
         .setKeySize(256)

        keyGenerator.init(builder.build())
        val generated = keyGenerator.generateKey()
        cachedKey = generated
        return generated
    }

    private fun encryptWithKey(key: SecretKey, plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val combined = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decryptWithKey(key: SecretKey, encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val iv = combined.copyOfRange(0, IV_SIZE)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(combined.copyOfRange(IV_SIZE, combined.size)).toString(Charsets.UTF_8)
    }

    private fun encrypt(plain: String): String? = try {
        encryptWithKey(getOrCreateKey(AUTH_KEY_ALIAS), plain)
    } catch (e: Exception) {
        Log.e(TAG, "Ошибка шифрования токена", e)
        null
    }

    private fun decrypt(encoded: String): String? = try {
        decryptWithKey(getOrCreateKey(AUTH_KEY_ALIAS), encoded)
    } catch (e: Exception) {
        Log.e(TAG, "Ошибка расшифровки токена", e)
        null
    }

    private companion object {
        const val TAG = "KeystoreTokenStorage"
        const val AUTH_KEY_ALIAS = "ai_auth_token_key_v2"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val KEY_ACCESS_TOKEN = "access_token"
        const val KEY_REFRESH_TOKEN = "refresh_token"
        const val KEY_EXPIRES_AT = "expires_at"
        const val KEY_USER_ID = "user_id"
        const val KEY_EMAIL = "email"
    }
}
