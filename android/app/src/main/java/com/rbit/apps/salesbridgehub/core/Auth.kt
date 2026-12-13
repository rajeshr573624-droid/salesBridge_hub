package com.rbit.apps.salesbridgehub.core

import android.content.Context
import android.content.SharedPreferences
import com.rbit.apps.salesbridgehub.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Firebase Authentication (email + password) through its REST API: the same accounts the
 * SalesBridge web app uses, without bundling the Firebase SDK. The refresh token is kept in
 * app-private storage so the session survives restarts; ID tokens are refreshed before they expire.
 */
object Auth {
    private const val PREFS = "salesbridge_auth"
    private lateinit var prefs: SharedPreferences
    private val apiKey = BuildConfig.FIREBASE_API_KEY
    private val emulator = BuildConfig.AUTH_EMULATOR
    private val identityBase get() = if (emulator.isNotEmpty()) "$emulator/identitytoolkit.googleapis.com" else "https://identitytoolkit.googleapis.com"
    private val tokenBase get() = if (emulator.isNotEmpty()) "$emulator/securetoken.googleapis.com" else "https://securetoken.googleapis.com"

    private val mutex = Mutex()
    private var idToken: String? = null
    private var expiresAt = 0L

    private val _signedIn = MutableStateFlow(false)
    /** True while there is a stored session. */
    val signedIn: StateFlow<Boolean> = _signedIn

    val email: String? get() = prefs.getString("email", null)

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _signedIn.value = prefs.getString("refresh", null) != null
    }

    suspend fun signIn(email: String, password: String) {
        val body = JSONObject().put("email", email.trim()).put("password", password).put("returnSecureToken", true)
        val res = post("$identityBase/v1/accounts:signInWithPassword?key=$apiKey", body.toString(), "application/json")
        mutex.withLock {
            store(res.getString("idToken"), res.getString("refreshToken"), res.optString("expiresIn", "3600").toLong())
            prefs.edit().putString("email", res.optString("email", email.trim())).apply()
        }
        _signedIn.value = true
    }

    suspend fun sendPasswordReset(email: String) {
        if (email.isBlank()) throw AuthError("Enter your email address first")
        val body = JSONObject().put("requestType", "PASSWORD_RESET").put("email", email.trim())
        post("$identityBase/v1/accounts:sendOobCode?key=$apiKey", body.toString(), "application/json")
    }

    /** A valid ID token for the API, refreshing it when it's about to expire. Null when signed out. */
    suspend fun idToken(): String? = mutex.withLock {
        val refresh = prefs.getString("refresh", null) ?: return@withLock null
        if (idToken != null && System.currentTimeMillis() < expiresAt - 60_000) return@withLock idToken
        val form = "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(refresh, "UTF-8")
        val res = try {
            post("$tokenBase/v1/token?key=$apiKey", form, "application/x-www-form-urlencoded")
        } catch (e: AuthError) {
            if (e.permanent) clear()
            throw e
        }
        store(res.getString("id_token"), res.getString("refresh_token"), res.optString("expires_in", "3600").toLong())
        idToken
    }

    fun signOut() {
        clear()
    }

    private fun clear() {
        idToken = null
        expiresAt = 0
        prefs.edit().clear().apply()
        _signedIn.value = false
    }

    private fun store(token: String, refresh: String, expiresInSeconds: Long) {
        idToken = token
        expiresAt = System.currentTimeMillis() + expiresInSeconds * 1000
        prefs.edit().putString("refresh", refresh).apply()
    }

    private suspend fun post(url: String, body: String, contentType: String): JSONObject = withContext(Dispatchers.IO) {
        val conn = try {
            (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("Content-Type", contentType)
                outputStream.use { it.write(body.toByteArray()) }
            }
        } catch (e: Exception) {
            throw AuthError("Network error. Check your connection.")
        }
        try {
            val code = try { conn.responseCode } catch (e: Exception) { throw AuthError("Network error. Check your connection.") }
            val text = (if (code >= 400) conn.errorStream else conn.inputStream)?.bufferedReader()?.use { it.readText() } ?: ""
            val json = runCatching { JSONObject(text) }.getOrDefault(JSONObject())
            if (code >= 400) {
                val raw = json.optJSONObject("error")?.optString("message").orEmpty()
                throw AuthError(friendly(raw), permanent = raw.substringBefore(" ").let { it in PERMANENT })
            }
            json
        } finally {
            conn.disconnect()
        }
    }

    private val PERMANENT = setOf("TOKEN_EXPIRED", "USER_DISABLED", "USER_NOT_FOUND", "INVALID_REFRESH_TOKEN")

    private fun friendly(raw: String): String = when (raw.substringBefore(" ").substringBefore(":").trim()) {
        "INVALID_LOGIN_CREDENTIALS", "EMAIL_NOT_FOUND", "INVALID_PASSWORD" -> "Wrong email or password"
        "USER_DISABLED" -> "This account has been deactivated. Ask your admin."
        "TOO_MANY_ATTEMPTS_TRY_LATER" -> "Too many attempts. Wait a few minutes and try again."
        "INVALID_EMAIL" -> "Enter a valid email address"
        "MISSING_EMAIL" -> "Enter your email address"
        "MISSING_PASSWORD" -> "Enter your password"
        "TOKEN_EXPIRED", "INVALID_REFRESH_TOKEN", "USER_NOT_FOUND" -> "Your session has ended. Please sign in again."
        "API_KEY_HTTP_REFERRER_BLOCKED", "API_KEY_INVALID" -> "This app isn't allowed to sign in to SalesBridge yet (Firebase API key restrictions)."
        "" -> "Something went wrong. Try again."
        else -> raw
    }
}

class AuthError(message: String, val permanent: Boolean = false) : Exception(message)
