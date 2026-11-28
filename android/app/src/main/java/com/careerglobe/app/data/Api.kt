package com.careerglobe.app.data

import com.careerglobe.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** An error the API answered with: `code` is stable, `message` is for people. status 0 = offline. */
class ApiError(val status: Int, val code: String, override val message: String) : Exception(message)

val AppJson = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false; isLenient = true }

/** How to get the current ID token (registered by the sign-in code). */
fun interface TokenSource { suspend fun token(): String? }

/** Typed client for the CareerGlobe API. Same rules as the web client: bearer token, JSON in and out. */
class Api(
    private val baseUrl: String = BuildConfig.API_URL.trimEnd('/'),
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
) {
    @Volatile var tokenSource: TokenSource = TokenSource { null }
    @Volatile var deviceId: String = ""

    fun url(path: String, query: Map<String, Any?> = emptyMap()): String {
        val b = (baseUrl + path).toHttpUrl().newBuilder()
        for ((k, v) in query) {
            if (v == null || v == "" || v == false) continue
            b.addQueryParameter(k, if (v == true) "1" else v.toString())
        }
        return b.build().toString()
    }

    suspend fun raw(
        method: String, path: String, query: Map<String, Any?> = emptyMap(),
        body: JsonElement? = null, form: RequestBody? = null, auth: Boolean = true
    ): JsonElement {
        val rb = Request.Builder().url(url(path, query)).header("Accept", "application/json")
        if (auth) tokenSource.token()?.let { rb.header("Authorization", "Bearer $it") }
        if (deviceId.isNotEmpty()) rb.header("X-Device-Id", deviceId)
        val payload: RequestBody? = when {
            form != null -> form
            body != null -> body.toString().toRequestBody("application/json".toMediaType())
            method == "GET" || method == "HEAD" -> null
            else -> "".toRequestBody()
        }
        rb.method(method, payload)
        val res = try { http.newCall(rb.build()).await() } catch (e: IOException) {
            throw ApiError(0, "offline", "You're offline or the server can't be reached.")
        }
        res.use {
            val text = withContext(Dispatchers.IO) { it.body.string() }
            val data: JsonElement? = if (text.isBlank()) null else runCatching { AppJson.parseToJsonElement(text) }.getOrNull()
            if (!it.isSuccessful) {
                val o = data as? JsonObject
                throw ApiError(
                    it.code,
                    o?.get("error")?.jsonPrimitive?.contentOrNull ?: "http_${it.code}",
                    o?.get("message")?.jsonPrimitive?.contentOrNull ?: "Something went wrong."
                )
            }
            return data ?: JsonNull
        }
    }

    suspend inline fun <reified T> get(path: String, query: Map<String, Any?> = emptyMap()): T =
        decode(raw("GET", path, query))

    suspend inline fun <reified T> post(path: String, body: JsonElement? = null, auth: Boolean = true): T =
        decode(raw("POST", path, body = body, auth = auth))

    suspend inline fun <reified T> put(path: String, body: JsonElement? = null): T = decode(raw("PUT", path, body = body))
    suspend inline fun <reified T> patch(path: String, body: JsonElement? = null): T = decode(raw("PATCH", path, body = body))
    suspend fun delete(path: String, body: JsonElement? = null) { raw("DELETE", path, body = body) }

    suspend fun upload(path: String, fileName: String, mime: String, bytes: ByteArray, fields: Map<String, String> = emptyMap()): JsonElement {
        val mb = MultipartBody.Builder().setType(MultipartBody.FORM)
        fields.forEach { (k, v) -> mb.addFormDataPart(k, v) }
        mb.addFormDataPart("file", fileName, bytes.toRequestBody(mime.toMediaType()))
        return raw("POST", path, form = mb.build())
    }

    inline fun <reified T> decode(e: JsonElement): T = AppJson.decodeFromJsonElement(e)
}

private suspend fun Call.await(): Response = suspendCancellableCoroutine { c ->
    c.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) { if (!c.isCancelled) c.resumeWithException(e) }
        override fun onResponse(call: Call, response: Response) { c.resume(response) }
    })
}

/** Small helpers to build request bodies. */
fun jsonOf(vararg pairs: Pair<String, Any?>): JsonObject = JsonObject(pairs.associate { (k, v) -> k to toJson(v) })

fun toJson(v: Any?): JsonElement = when (v) {
    null -> JsonNull
    is JsonElement -> v
    is Boolean -> JsonPrimitive(v)
    is Number -> JsonPrimitive(v)
    is String -> JsonPrimitive(v)
    is Iterable<*> -> kotlinx.serialization.json.JsonArray(v.map { toJson(it) })
    is Map<*, *> -> JsonObject(v.entries.associate { (k, x) -> k.toString() to toJson(x) })
    else -> JsonPrimitive(v.toString())
}
