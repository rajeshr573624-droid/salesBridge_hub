package com.rbit.apps.salesbridgehub.core

import com.rbit.apps.salesbridgehub.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** An error from the SalesBridge API ({ "error": "…" }) or the network (status 0). */
class ApiError(message: String, val status: Int) : Exception(message)

/** The SalesBridge REST API (the `api` Cloud Function behind /api/...), signed in with the Firebase ID token. */
object Api {
    private val base = BuildConfig.API_BASE.trimEnd('/')

    suspend fun get(path: String, query: Map<String, Any?> = emptyMap()): Any = request("GET", path, query, null)
    suspend fun post(path: String, body: JSONObject? = null): Any = request("POST", path, emptyMap(), body ?: JSONObject())
    suspend fun put(path: String, body: JSONObject): Any = request("PUT", path, emptyMap(), body)

    suspend fun obj(path: String, query: Map<String, Any?> = emptyMap()) = get(path, query) as? JSONObject ?: JSONObject()
    suspend fun arr(path: String, query: Map<String, Any?> = emptyMap()) = get(path, query) as? JSONArray ?: JSONArray()

    private suspend fun request(method: String, path: String, query: Map<String, Any?>, body: JSONObject?): Any {
        val token = try { Auth.idToken() } catch (e: AuthError) { throw ApiError(e.message ?: "Please sign in", if (e.permanent) 401 else 0) }
        val qs = query.filterValues { it != null && it.toString().isNotEmpty() }
            .entries.joinToString("&") { (k, v) -> URLEncoder.encode(k, "UTF-8") + "=" + URLEncoder.encode(v.toString(), "UTF-8") }
        val url = URL(base + path + if (qs.isEmpty()) "" else "?$qs")
        return withContext(Dispatchers.IO) {
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("Accept", "application/json")
                if (token != null) setRequestProperty("Authorization", "Bearer $token")
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
            }
            try {
                if (body != null) conn.outputStream.use { it.write(body.toString().toByteArray()) }
                val code = conn.responseCode
                val text = (if (code >= 400) conn.errorStream else conn.inputStream)?.bufferedReader()?.use { it.readText() } ?: ""
                val parsed: Any? = runCatching { JSONTokener(text).nextValue() }.getOrNull()
                if (code >= 400) {
                    val msg = (parsed as? JSONObject)?.optString("error")?.takeIf { it.isNotEmpty() } ?: "Request failed ($code)"
                    throw ApiError(msg, code)
                }
                parsed ?: JSONObject()
            } catch (e: ApiError) {
                throw e
            } catch (e: Exception) {
                throw ApiError("Can't reach SalesBridge. Check your internet connection and try again.", 0)
            } finally {
                conn.disconnect()
            }
        }
    }
}

// ---- JSON helpers: org.json returns "null" strings and 0 for missing values, so be explicit.

fun JSONObject.str(key: String): String = if (isNull(key)) "" else optString(key, "")
fun JSONObject.strOrNull(key: String): String? = if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }
fun JSONObject.num(key: String): Double = if (isNull(key)) 0.0 else optDouble(key, 0.0).let { if (it.isNaN()) 0.0 else it }
fun JSONObject.numOrNull(key: String): Double? = if (!has(key) || isNull(key)) null else optDouble(key).takeIf { !it.isNaN() }
fun JSONObject.int(key: String): Int = if (isNull(key)) 0 else optInt(key, 0)
fun JSONObject.intOrNull(key: String): Int? = if (!has(key) || isNull(key)) null else optInt(key)
fun JSONObject.bool(key: String): Boolean = when (val v = opt(key)) { is Boolean -> v; is Number -> v.toInt() != 0; else -> false }

inline fun <T> JSONArray?.mapObjects(f: (JSONObject) -> T): List<T> {
    if (this == null) return emptyList()
    return (0 until length()).mapNotNull { optJSONObject(it)?.let(f) }
}
