package net.millida.launcher.core.abyss

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.int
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
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Shared OkHttp REST + WebSocket client for Abyss Ecosystem on Android 8+.
 * Uses the exact same API contracts and real-time events as the Tauri 2 Desktop client.
 */
class AbyssApiClient(
    @Volatile var baseUrl: String = "http://10.0.2.2:8787",
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build(),
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    @Volatile var token: String? = null
    private var activeSocket: WebSocket? = null

    private fun cleanBase(): String = baseUrl.trimEnd('/')

    private suspend fun request(
        path: String,
        method: String = "GET",
        body: JsonObject? = null,
        auth: Boolean = true,
    ): JsonObject = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url("${cleanBase()}$path")
        if (auth && !token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        val reqBody = body?.toString()?.toRequestBody(jsonMedia)
        when (method.uppercase()) {
            "GET" -> builder.get()
            "DELETE" -> builder.delete(reqBody)
            "PUT" -> builder.put(reqBody ?: "{}".toRequestBody(jsonMedia))
            else -> builder.post(reqBody ?: "{}".toRequestBody(jsonMedia))
        }
        client.newCall(builder.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
            if (!resp.isSuccessful) {
                val msg = obj?.get("error")?.jsonPrimitive?.content ?: "HTTP ${resp.code}"
                throw IOException(msg)
            }
            obj ?: JsonObject(emptyMap())
        }
    }

    // ---- Auth ----
    suspend fun register(username: String, password: String, displayName: String = username): AbyssUser {
        val res = request("/api/v1/auth/register", "POST", buildJsonObject {
            put("username", username.trim())
            put("password", password)
            put("displayName", displayName.trim())
        }, auth = false)
        token = res["token"]?.jsonPrimitive?.content
        return json.decodeFromJsonElement(res["user"]!!)
    }

    suspend fun login(usernameOrAbyssId: String, password: String): AbyssUser {
        val res = request("/api/v1/auth/login", "POST", buildJsonObject {
            put("username", usernameOrAbyssId.trim())
            put("password", password)
        }, auth = false)
        token = res["token"]?.jsonPrimitive?.content
        return json.decodeFromJsonElement(res["user"]!!)
    }

    suspend fun logout() {
        runCatching { request("/api/v1/auth/logout", "POST") }
        disconnectSocket()
        token = null
    }

    suspend fun me(): AbyssUser = json.decodeFromJsonElement(request("/api/v1/me")["user"]!!)

    suspend fun updatePrivacy(privacy: AbyssPrivacy): AbyssPrivacy {
        val res = request("/api/v1/me/privacy", "PUT", buildJsonObject {
            put("showOnline", privacy.showOnline)
            put("showServer", privacy.showServer)
            put("allowFriendRequests", privacy.allowFriendRequests)
            put("allowDms", privacy.allowDms)
            put("allowGifts", privacy.allowGifts)
        })
        return json.decodeFromJsonElement(res["privacy"]!!)
    }

    suspend fun setPresence(status: String, serverIp: String? = null, mcVersion: String? = null) {
        request("/api/v1/presence", "POST", buildJsonObject {
            put("status", status)
            if (serverIp != null) put("serverIp", serverIp)
            if (mcVersion != null) put("mcVersion", mcVersion)
        })
    }

    // ---- Friends ----
    suspend fun friends(): List<AbyssUser> =
        request("/api/v1/friends")["friends"]?.jsonArray?.map { json.decodeFromJsonElement<AbyssUser>(it) }.orEmpty()

    suspend fun requests(): Pair<List<AbyssFriendRequest>, List<AbyssFriendRequest>> {
        val res = request("/api/v1/friends/requests")
        val inc = res["incoming"]?.jsonArray?.map { json.decodeFromJsonElement<AbyssFriendRequest>(it) }.orEmpty()
        val out = res["outgoing"]?.jsonArray?.map { json.decodeFromJsonElement<AbyssFriendRequest>(it) }.orEmpty()
        return inc to out
    }

    suspend fun searchUsers(query: String): List<AbyssUser> {
        val enc = URLEncoder.encode(query.trim(), "UTF-8")
        return request("/api/v1/friends/search?q=$enc")["results"]?.jsonArray
            ?.map { json.decodeFromJsonElement<AbyssUser>(it) }.orEmpty()
    }

    suspend fun sendFriendRequest(ref: String) {
        request("/api/v1/friends/request", "POST", buildJsonObject {
            put("username", ref.trim())
            put("abyssId", ref.trim())
        })
    }

    suspend fun acceptRequest(requestId: String) {
        request("/api/v1/friends/accept", "POST", buildJsonObject { put("requestId", requestId) })
    }

    suspend fun rejectRequest(requestId: String) {
        request("/api/v1/friends/reject", "POST", buildJsonObject { put("requestId", requestId) })
    }

    suspend fun cancelRequest(requestId: String) {
        request("/api/v1/friends/cancel", "POST", buildJsonObject { put("requestId", requestId) })
    }

    suspend fun removeFriend(userId: String) {
        request("/api/v1/friends/remove", "POST", buildJsonObject { put("userId", userId) })
    }

    suspend fun blockUser(userId: String) {
        request("/api/v1/friends/block", "POST", buildJsonObject { put("userId", userId) })
    }

    // ---- Messages & Notifications ----
    suspend fun messages(peerId: String): List<AbyssMessage> =
        request("/api/v1/messages/${URLEncoder.encode(peerId, "UTF-8")}")["messages"]?.jsonArray
            ?.map { json.decodeFromJsonElement<AbyssMessage>(it) }.orEmpty()

    suspend fun sendMessage(peerId: String, body: String, emoji: String? = null): AbyssMessage {
        val res = request("/api/v1/messages/${URLEncoder.encode(peerId, "UTF-8")}", "POST", buildJsonObject {
            put("body", body)
            if (emoji != null) put("emoji", emoji)
        })
        return json.decodeFromJsonElement(res["message"]!!)
    }

    suspend fun markRead(peerId: String) {
        request("/api/v1/messages/${URLEncoder.encode(peerId, "UTF-8")}/read", "POST")
    }

    suspend fun notifications(): Pair<List<AbyssNotification>, Int> {
        val res = request("/api/v1/notifications")
        val list = res["notifications"]?.jsonArray?.map { json.decodeFromJsonElement<AbyssNotification>(it) }.orEmpty()
        val unread = res["unread"]?.jsonPrimitive?.int ?: 0
        return list to unread
    }

    // ---- Cosmetics ----
    suspend fun catalog(): List<AbyssCosmeticItem> =
        request("/api/v1/cosmetics/catalog", auth = false)["items"]?.jsonArray
            ?.map { json.decodeFromJsonElement<AbyssCosmeticItem>(it) }.orEmpty()

    suspend fun buyCosmetic(cosmeticId: String): Pair<Int, List<String>> {
        val res = request("/api/v1/cosmetics/buy", "POST", buildJsonObject { put("cosmeticId", cosmeticId) })
        val coins = res["coins"]?.jsonPrimitive?.int ?: 0
        val owned = res["ownedCosmetics"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
        return coins to owned
    }

    suspend fun equipCosmetic(slot: String, cosmeticId: String?): Map<String, String> {
        val res = request("/api/v1/cosmetics/equip", "POST", buildJsonObject {
            put("slot", slot)
            if (cosmeticId != null) put("cosmeticId", cosmeticId)
        })
        return res["equipped"]?.jsonObject?.mapValues { it.value.jsonPrimitive.content }.orEmpty()
    }

    suspend fun toggleFavorite(cosmeticId: String): List<String> {
        val res = request("/api/v1/cosmetics/favorite", "POST", buildJsonObject { put("cosmeticId", cosmeticId) })
        return res["favorites"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
    }

    suspend fun saveLoadout(name: String): List<AbyssLoadout> {
        val res = request("/api/v1/cosmetics/loadouts", "POST", buildJsonObject {
            put("action", "save")
            put("name", name)
        })
        return res["loadouts"]?.jsonArray?.map { json.decodeFromJsonElement<AbyssLoadout>(it) }.orEmpty()
    }

    suspend fun applyLoadout(loadoutId: String): Map<String, String> {
        val res = request("/api/v1/cosmetics/loadouts", "POST", buildJsonObject {
            put("action", "apply")
            put("loadoutId", loadoutId)
        })
        return res["equipped"]?.jsonObject?.mapValues { it.value.jsonPrimitive.content }.orEmpty()
    }

    suspend fun giftCosmetic(recipientUserId: String, cosmeticId: String, message: String = ""): Int {
        val res = request("/api/v1/cosmetics/gift", "POST", buildJsonObject {
            put("recipientUserId", recipientUserId)
            put("cosmeticId", cosmeticId)
            put("message", message)
        })
        return res["coins"]?.jsonPrimitive?.int ?: 0
    }

    // ---- Real-Time WebSocket ----
    fun connectSocket(onEvent: (AbyssWsEvent) -> Unit, onConnected: (Boolean) -> Unit = {}) {
        disconnectSocket()
        val tok = token ?: return
        val wsUrl = cleanBase().replace(Regex("^http", RegexOption.IGNORE_CASE), "ws") +
            "/ws?token=" + URLEncoder.encode(tok, "UTF-8")
        val req = Request.Builder().url(wsUrl).build()
        activeSocket = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                onConnected(true)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching {
                    val obj = json.parseToJsonElement(text).jsonObject
                    val event = obj["event"]?.jsonPrimitive?.content ?: return
                    val data = obj["data"] as? JsonObject
                    onEvent(AbyssWsEvent(event, data))
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                onConnected(false)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                onConnected(false)
            }
        })
    }

    fun disconnectSocket() {
        runCatching { activeSocket?.close(1000, "logout") }
        activeSocket = null
    }

    /**
     * Exports equipped cosmetics JSON into `<instanceDir>/abyss_wardrobe/cosmetics.json`
     * so AbyssWardrobeMod can load them in-game immediately on launch.
     */
    fun exportForCompanionMod(instanceDir: File, user: AbyssUser) {
        runCatching {
            val dir = File(instanceDir, "abyss_wardrobe").apply { mkdirs() }
            val payload = buildJsonObject {
                put("abyss_id", user.abyssId)
                put("username", user.username)
                put("backend_url", cleanBase())
                put("equipped", buildJsonObject {
                    user.equipped.forEach { (k, v) -> put(k, v) }
                })
                put("updated_at_ms", System.currentTimeMillis())
            }
            val tmp = File(dir, "cosmetics.json.tmp")
            val out = File(dir, "cosmetics.json")
            tmp.writeText(payload.toString())
            tmp.renameTo(out)
        }
    }
}
