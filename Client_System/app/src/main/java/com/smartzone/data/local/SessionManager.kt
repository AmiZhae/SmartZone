
package com.smartzone.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class SmartZoneSession(
    val serverUrl: String,
    val securityKey: String,
    val username: String
)

class SessionManager(context: Context) {

    private val preferences = context.applicationContext
        .getSharedPreferences(
            "smartzone_session",
            Context.MODE_PRIVATE
        )

    companion object {
        private const val KEY_ALIAS = "smartzone_session_key"
        private const val KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }

    private fun getSecretKey(): SecretKey {

        val keyStore = KeyStore.getInstance(KEYSTORE)
        keyStore.load(null)

        val existingKey = keyStore.getKey(
            KEY_ALIAS,
            null
        ) as? SecretKey

        if (existingKey != null) {
            return existingKey
        }

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            KEYSTORE
        )

        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or
                    KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(
                KeyProperties.BLOCK_MODE_GCM
            )
            .setEncryptionPaddings(
                KeyProperties.ENCRYPTION_PADDING_NONE
            )
            .setKeySize(256)
            .build()

        keyGenerator.init(spec)

        return keyGenerator.generateKey()
    }

    fun saveSession(session: SmartZoneSession) {

        val json = JSONObject().apply {
            put("server_url", session.serverUrl)
            put("security_key", session.securityKey)
            put("username", session.username)
        }

        val cipher = Cipher.getInstance(TRANSFORMATION)

        cipher.init(
            Cipher.ENCRYPT_MODE,
            getSecretKey()
        )

        val encrypted = cipher.doFinal(
            json.toString().toByteArray(Charsets.UTF_8)
        )

        preferences.edit()
            .putString(
                "session_data",
                Base64.encodeToString(
                    encrypted,
                    Base64.NO_WRAP
                )
            )
            .putString(
                "session_iv",
                Base64.encodeToString(
                    cipher.iv,
                    Base64.NO_WRAP
                )
            )
            .apply()
    }

    fun getSession(): SmartZoneSession? {

        return try {

            val encryptedData = preferences.getString(
                "session_data",
                null
            ) ?: return null

            val iv = preferences.getString(
                "session_iv",
                null
            ) ?: return null

            val cipher = Cipher.getInstance(
                TRANSFORMATION
            )

            cipher.init(
                Cipher.DECRYPT_MODE,
                getSecretKey(),
                GCMParameterSpec(
                    128,
                    Base64.decode(iv, Base64.NO_WRAP)
                )
            )

            val decrypted = cipher.doFinal(
                Base64.decode(
                    encryptedData,
                    Base64.NO_WRAP
                )
            )

            val json = JSONObject(
                String(decrypted, Charsets.UTF_8)
            )

            SmartZoneSession(
                serverUrl = json.getString("server_url"),
                securityKey = json.getString("security_key"),
                username = json.getString("username")
            )

        } catch (e: Exception) {

            clearSession()
            null
        }
    }

    fun clearSession() {
        preferences.edit().clear().apply()
    }
}
