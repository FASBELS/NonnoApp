package com.example.nonnoapp.core.session

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.google.gson.Gson
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

@androidx.annotation.Keep
data class Account(
    val id: String,
    val role: String,
    val fullName: String,
    val email: String?,
    val phone: String?,
)

@androidx.annotation.Keep
data class AccountSession(
    val token: String,
    val expiresAt: Long,
    val user: Account,
    val refreshToken: String? = null,
    val refreshExpiresAt: Long = 0,
)

class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("nonno_session", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val state = MutableStateFlow(read())
    val session = state.asStateFlow()

    fun current(): AccountSession? =
        state.value?.takeIf { it.expiresAt > System.currentTimeMillis() }

    fun remembered(): AccountSession? {
        val now = System.currentTimeMillis()
        return state.value?.takeIf {
            it.expiresAt > now || (it.refreshToken != null && it.refreshExpiresAt > now)
        }
    }

    @Synchronized
    fun replace(expected: AccountSession, value: AccountSession): Boolean {
        if (state.value?.token != expected.token) return false
        save(value)
        return true
    }

    @Synchronized
    fun clear(expected: AccountSession) {
        if (state.value?.token == expected.token) clear()
    }

    @Synchronized
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return (store.getKey("nonno_session_v1", null) as? SecretKey)
            ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                .apply {
                    init(
                        KeyGenParameterSpec.Builder(
                                "nonno_session_v1",
                                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                            )
                            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                            .build(),
                    )
                }
                .generateKey()
    }

    private fun read(): AccountSession? = runCatching {
        val encoded = prefs.getString("encrypted", null) ?: return null
        val bytes = Base64.decode(encoded, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        gson.fromJson(
            String(cipher.doFinal(bytes.copyOfRange(12, bytes.size)), Charsets.UTF_8),
            AccountSession::class.java,
        )
    }
        .getOrNull()

    @Synchronized
    fun updateAccount(account: Account) {
        val active = state.value?.takeIf { it.user.id == account.id } ?: return
        save(active.copy(user = account))
    }

    @Synchronized
    fun save(value: AccountSession) {
        val cipher =
            Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val bytes = cipher.iv + cipher.doFinal(gson.toJson(value).toByteArray(Charsets.UTF_8))
        check(
            prefs
                .edit()
                .putString("encrypted", Base64.encodeToString(bytes, Base64.NO_WRAP))
                .commit(),
        )
        state.value = value
    }

    @Synchronized
    fun clear() {
        prefs.edit().clear().commit()
        state.value = null
    }
}
