package net.millida.launcher.core.abyss

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class AbyssPrivacy(
    val showOnline: Boolean = true,
    val showServer: Boolean = true,
    val allowFriendRequests: Boolean = true,
    val allowDms: Boolean = true,
    val allowGifts: Boolean = true,
)

@Serializable
data class AbyssCosmeticItem(
    val id: String,
    val name: String,
    val category: String,
    val slot: String,
    val rarity: String = "common",
    val priceCoins: Int = 0,
    val animated: Boolean = false,
    val inGameSupported: Boolean = false,
    val colors: List<String> = emptyList(),
    val description: String = "",
)

@Serializable
data class AbyssLoadout(
    val id: String,
    val name: String,
    val equipped: Map<String, String> = emptyMap(),
)

@Serializable
data class AbyssMessage(
    val id: String,
    val fromId: String,
    val toId: String,
    val body: String,
    val emoji: String? = null,
    val createdAt: Long = 0L,
    val readAt: Long? = null,
)

@Serializable
data class AbyssUser(
    val id: String,
    val abyssId: String,
    val username: String,
    val displayName: String = "",
    val status: String = "offline",
    val online: Boolean = false,
    val inGame: Boolean = false,
    val serverIp: String? = null,
    val mcVersion: String? = null,
    val lastActive: Long = 0L,
    val equipped: Map<String, String> = emptyMap(),
    val coins: Int = 0,
    val ownedCosmetics: List<String> = emptyList(),
    val favorites: List<String> = emptyList(),
    val loadouts: List<AbyssLoadout> = emptyList(),
    val privacy: AbyssPrivacy = AbyssPrivacy(),
    val unreadCount: Int = 0,
    val isFriend: Boolean = false,
    val pendingOut: Boolean = false,
    val pendingIn: Boolean = false,
)

@Serializable
data class AbyssFriendRequest(
    val id: String,
    val from: AbyssUser? = null,
    val to: AbyssUser? = null,
    val createdAt: Long = 0L,
)

@Serializable
data class AbyssNotification(
    val id: String,
    val type: String,
    val title: String,
    val body: String,
    val read: Boolean = false,
    val createdAt: Long = 0L,
)

data class AbyssWsEvent(
    val event: String,
    val data: JsonObject?,
)
