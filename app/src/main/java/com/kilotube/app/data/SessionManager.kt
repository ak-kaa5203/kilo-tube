package com.kilotube.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.WebStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class AccountSession(
    val isLoggedIn: Boolean = false,
    val cookies: String = "",
    val accountName: String = "",
    val accountHandle: String = "",
    val accountEmail: String = "",
    val avatarUrl: String? = null
) {
    val sapisid: String?
        get() = extractCookieValue("SAPISID")
            ?: extractCookieValue("__Secure-3PAPISID")
            ?: extractCookieValue("__Secure-1PAPISID")

    fun extractCookieValue(name: String): String? {
        if (cookies.isBlank()) return null
        return cookies.split(";")
            .map { it.trim() }
            .firstOrNull { it.startsWith("$name=") }
            ?.substringAfter("=")
            ?.takeIf { it.isNotBlank() }
    }

    fun buildSapisidHashHeader(origin: String = "https://www.youtube.com"): String? {
        val id = sapisid ?: return null
        val timestamp = System.currentTimeMillis() / 1000L
        val raw = "$timestamp $id $origin"
        val digest = MessageDigest.getInstance("SHA-1").digest(raw.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${timestamp}_${hex}"
    }
}

object SessionManager {
    private const val PREFS_NAME = "kilotube_secure_session"
    private const val KEY_ALIAS = "kilotube_session_aes_key"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private const val PREF_COOKIES = "enc_cookies"
    private const val PREF_NAME = "account_name"
    private const val PREF_HANDLE = "account_handle"
    private const val PREF_EMAIL = "account_email"
    private const val PREF_AVATAR = "account_avatar"

    private lateinit var appContext: Context
    private val _session = MutableStateFlow(AccountSession())
    val session: StateFlow<AccountSession> = _session.asStateFlow()

    fun init(context: Context) {
        appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val encryptedCookies = prefs.getString(PREF_COOKIES, null)
        val cookies = encryptedCookies?.let { decrypt(it) }.orEmpty()
        val hasAuth = cookies.contains("SAPISID=") || cookies.contains("__Secure-3PAPISID=")
        if (hasAuth) {
            _session.value = AccountSession(
                isLoggedIn = true,
                cookies = cookies,
                accountName = prefs.getString(PREF_NAME, "").orEmpty(),
                accountHandle = prefs.getString(PREF_HANDLE, "").orEmpty(),
                accountEmail = prefs.getString(PREF_EMAIL, "").orEmpty(),
                avatarUrl = prefs.getString(PREF_AVATAR, null)
            )
        } else {
            _session.value = AccountSession()
        }
    }

    fun saveCookies(cookies: String) {
        val encrypted = encrypt(cookies)
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(PREF_COOKIES, encrypted).apply()
        _session.value = _session.value.copy(
            isLoggedIn = true,
            cookies = cookies
        )
    }

    fun updateProfile(name: String, handle: String, email: String = "", avatarUrl: String?) {
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(PREF_NAME, name)
            .putString(PREF_HANDLE, handle)
            .putString(PREF_EMAIL, email)
            .putString(PREF_AVATAR, avatarUrl)
            .apply()
        _session.value = _session.value.copy(
            accountName = name,
            accountHandle = handle,
            accountEmail = email,
            avatarUrl = avatarUrl
        )
    }

    fun logout() {
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        }
        runCatching {
            WebStorage.getInstance().deleteAllData()
        }
        _session.value = AccountSession()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val dataB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        return "$ivB64:$dataB64"
    }

    private fun decrypt(payload: String): String? {
        return runCatching {
            val parts = payload.split(":")
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val data = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        }.getOrNull()
    }
}
