package com.fodorico.turnos.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.fodorico.turnos.data.TurnosException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** The answer wasn't the server's JSON: the address points to another kind of server. */
const val UNEXPECTED_ANSWER = "unexpected_answer"

/** The server could not be reached: no connection, a wrong address or no answer in time. */
class ServerUnreachable(cause: IOException) : IOException(cause.message, cause)

/**
 * A small JSON client for the Turnos API, on the platform's own HTTP stack so the app needs no
 * extra library. Every call runs on the IO dispatcher.
 */
class ApiClient(baseUrl: String, private val timeoutMillis: Int = 15_000) {

    private val base = baseUrl.trimEnd('/')

    suspend fun get(path: String, token: String? = null): Any = call("GET", path, null, token)

    /** A text answer as it comes, like a CSV file. */
    suspend fun getText(path: String, token: String? = null): String = call("GET", path, null, token, raw = true) as String

    suspend fun post(path: String, body: JSONObject? = null, token: String? = null): Any = call("POST", path, body, token)

    suspend fun put(path: String, body: JSONObject, token: String? = null): Any = call("PUT", path, body, token)

    suspend fun delete(path: String, token: String? = null): Any = call("DELETE", path, null, token)

    /** HttpURLConnection can't send PATCH: it goes as a POST that the server reads as a PATCH. */
    suspend fun patch(path: String, body: JSONObject, token: String? = null): Any = call("POST", path, body, token, override = "PATCH")

    private suspend fun call(
        method: String,
        path: String,
        body: JSONObject?,
        token: String?,
        override: String? = null,
        raw: Boolean = false,
    ): Any = withContext(Dispatchers.IO) {
        val connection = try {
            URL(base + path).openConnection() as HttpURLConnection
        } catch (e: IOException) {
            throw ServerUnreachable(e)
        }
        try {
            connection.requestMethod = method
            connection.connectTimeout = timeoutMillis
            connection.readTimeout = timeoutMillis
            connection.setRequestProperty("Accept", "application/json")
            token?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
            override?.let { connection.setRequestProperty("X-HTTP-Method-Override", it) }
            val payload = body?.toString()?.toByteArray(Charsets.UTF_8)
            if (payload != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                try {
                    connection.outputStream.use { it.write(payload) }
                } catch (e: IOException) {
                    throw ServerUnreachable(e)
                }
            }
            val (status, bytes) = try {
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                status to (stream?.use { it.readBytes() } ?: ByteArray(0))
            } catch (e: IOException) {
                throw ServerUnreachable(e)
            }
            if (status !in 200..299) {
                val code = runCatching { JSONObject(bytes.decodeToString()).opt("detail") as? String }.getOrNull()
                throw TurnosException(status, code)
            }
            if (raw) return@withContext bytes.decodeToString().removePrefix("\uFEFF")
            try {
                parse(bytes.decodeToString())
            } catch (_: JSONException) {
                throw TurnosException(status, UNEXPECTED_ANSWER)
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(text: String): Any = when {
        text.isBlank() -> JSONObject()
        text.trim() == "null" -> JSONObject.NULL
        text.trimStart().startsWith("[") -> JSONArray(text)
        else -> JSONObject(text)
    }
}
