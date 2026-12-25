package net.millida.launcher.core.abyss

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Production Supabase Kotlin Client for AbyssMobile-Compose (`millida/launcher-mobile`).
 * Uses ONLY client-safe SUPABASE_URL + SUPABASE_PUBLISHABLE_KEY (NEVER SUPABASE_SECRET_KEY!).
 * Speaks Supabase Auth, PostgREST, Edge Functions, Storage & Realtime Phoenix WebSockets via OkHttp.
 */
class AbyssSupabaseClient(
    @Volatile var supabaseUrl: String = "",
    @Volatile var publishableKey: String = "",
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build(),
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    @Volatile var accessToken: String? = null
    @Volatile var currentUserId: String? = null
    private var realtimeSocket: WebSocket? = null

    fun isConfigured(): Boolean =
        supabaseUrl.startsWith("https://", ignoreCase = true) && publishableKey.isNotBlank()

    private fun base(): String = supabaseUrl.trim().trimEnd('/')

    private suspend fun execute(path: String, method: String = "GET", body: JsonObject? = null): String =
        withContext(Dispatchers.IO) {
            if (!isConfigured()) throw IOException("Supabase URL / Publishable Key not configured")
            val builder = Request.Builder()
                .url("${base()}$path")
                .header("apikey", publishableKey)
                .header("Authorization", "Bearer ${accessToken ?: publishableKey}")
            val reqBody = body?.toString()?.toRequestBody(jsonMedia)
            when (method.uppercase()) {
                "GET" -> builder.get()
                "DELETE" -> builder.delete(reqBody)
                "PATCH" -> builder.patch(reqBody ?: "{}".toRequestBody(jsonMedia))
                else -> builder.post(reqBody ?: "{}".toRequestBody(jsonMedia))
            }
            client.newCall(builder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IOException("Supabase HTTP ${resp.code}: $raw")
                raw
            }
        }

    suspend fun signIn(email: String, password: String): JsonObject {
        val raw = execute("/auth/v1/token?grant_type=password", "POST", buildJsonObject {
            put("email", email.trim())
            put("password", password)
        })
        val obj = json.parseToJsonElement(raw).jsonObject
        accessToken = obj["access_token"]?.jsonPrimitive?.content
        currentUserId = obj["user"]?.jsonObject?.get("id")?.jsonPrimitive?.content
        return obj
    }

    suspend fun signUp(email: String, password: String, username: String): JsonObject {
        val raw = execute("/auth/v1/signup", "POST", buildJsonObject {
            put("email", email.trim())
            put("password", password)
            put("data", buildJsonObject {
                put("username", username.trim())
                put("display_name", username.trim())
            })
        })
        val obj = json.parseToJsonElement(raw).jsonObject
        accessToken = obj["access_token"]?.jsonPrimitive?.content
        currentUserId = obj["user"]?.jsonObject?.get("id")?.jsonPrimitive?.content
        return obj
    }

    suspend fun signOut() {
        runCatching { execute("/auth/v1/logout", "POST") }
        disconnectRealtime()
        accessToken = null
        currentUserId = null
    }

    suspend fun catalog(): JsonArray = json.parseToJsonElement(execute("/rest/v1/cosmetics_catalog?select=*")).jsonArray
    suspend fun invokeFunction(name: String, body: JsonObject): JsonObject =
        json.parseToJsonElement(execute("/functions/v1/$name", "POST", body)).jsonObject

    fun connectRealtime(onTableChange: (String) -> Unit, onStatus: (Boolean) -> Unit = {}) {
        disconnectRealtime()
        if (!isConfigured()) return
        val wsUrl = base().replace(Regex("^http", RegexOption.IGNORE_CASE), "ws") +
            "/realtime/v1/websocket?apikey=${URLEncoder.encode(publishableKey, "UTF-8")}&vsn=1.0.0"
        realtimeSocket = client.newWebSocket(Request.Builder().url(wsUrl).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                onStatus(true)
                val join = """{"topic":"realtime:public","event":"phx_join","payload":{"config":{"postgres_changes":[{"event":"*","schema":"public","table":"messages"},{"event":"*","schema":"public","table":"friend_requests"},{"event":"*","schema":"public","table":"friendships"},{"event":"*","schema":"public","table":"user_cosmetics"},{"event":"*","schema":"public","table":"notifications"}]}},"ref":"1"}"""
                webSocket.send(join)
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching {
                    val obj = json.parseToJsonElement(text).jsonObject
                    if (obj["event"]?.jsonPrimitive?.content == "postgres_changes") {
                        val tbl = obj["payload"]?.jsonObject?.get("data")?.jsonObject?.get("table")?.jsonPrimitive?.content.orEmpty()
                        if (tbl.isNotBlank()) onTableChange(tbl)
                    }
                }
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = onStatus(false)
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = onStatus(false)
        })
    }

    fun disconnectRealtime() {
        runCatching { realtimeSocket?.close(1000, "logout") }
        realtimeSocket = null
    }
}
