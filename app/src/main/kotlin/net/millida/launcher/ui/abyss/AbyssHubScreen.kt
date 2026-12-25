package net.millida.launcher.ui.abyss

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import net.millida.launcher.core.abyss.AbyssApiClient
import net.millida.launcher.core.abyss.AbyssCosmeticItem
import net.millida.launcher.core.abyss.AbyssFriendRequest
import net.millida.launcher.core.abyss.AbyssMessage
import net.millida.launcher.core.abyss.AbyssNotification
import net.millida.launcher.core.abyss.AbyssUser

private enum class AbyssTab(val label: String) {
    COSMETICS("Cosmetics"),
    SHOP("Shop"),
    FRIENDS("Friends"),
    CHAT("Chat"),
    ACCOUNT("Account"),
}

private val QUICK_EMOJIS = listOf("🔥", "💜", "⚡", "👑", "🐉", "GG", "✨")

/**
 * Native Jetpack Compose Abyss Hub for Android 8+ ARM64.
 * Shares the exact same central backend, Abyss ID, Coins, Friends, Chat, and Cosmetics
 * as the Tauri 2 Desktop launcher with real-time WebSocket updates.
 */
@Composable
fun AbyssHubScreen(
    client: AbyssApiClient = remember { AbyssApiClient() },
    onClose: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val json = remember { Json { ignoreUnknownKeys = true } }
    var tab by remember { mutableStateOf(AbyssTab.COSMETICS) }
    var user by remember { mutableStateOf<AbyssUser?>(null) }
    var wsOnline by remember { mutableStateOf(false) }
    var backendUrl by remember { mutableStateOf(client.baseUrl) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isRegister by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var catalog by remember { mutableStateOf<List<AbyssCosmeticItem>>(emptyList()) }
    var selectedCategory by remember { mutableStateOf("all") }
    var friends by remember { mutableStateOf<List<AbyssUser>>(emptyList()) }
    var incoming by remember { mutableStateOf<List<AbyssFriendRequest>>(emptyList()) }
    var outgoing by remember { mutableStateOf<List<AbyssFriendRequest>>(emptyList()) }
    var searchQ by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<AbyssUser>>(emptyList()) }
    var activePeer by remember { mutableStateOf<AbyssUser?>(null) }
    var messages by remember { mutableStateOf<List<AbyssMessage>>(emptyList()) }
    var chatInput by remember { mutableStateOf("") }
    var notifications by remember { mutableStateOf<List<AbyssNotification>>(emptyList()) }
    var lowMemoryPreview by remember { mutableStateOf(false) }
    var loadoutName by remember { mutableStateOf("") }

    suspend fun refreshAll() {
        if (client.token == null) return
        runCatching {
            user = client.me()
            catalog = client.catalog()
            friends = client.friends()
            val reqs = client.requests()
            incoming = reqs.first
            outgoing = reqs.second
            notifications = client.notifications().first
        }
    }

    fun attachSocket() {
        client.connectSocket(
            onConnected = { wsOnline = it },
            onEvent = { ev ->
                scope.launch {
                    when (ev.event) {
                        "friend:request", "friend:accepted", "friend:removed", "presence:update",
                        "cosmetics:equipped", "cosmetics:inventory", "cosmetics:gifted",
                        "notification:new" -> refreshAll()
                        "message:new" -> {
                            refreshAll()
                            activePeer?.let { peer ->
                                runCatching {
                                    messages = client.messages(peer.id)
                                    client.markRead(peer.id)
                                }
                            }
                        }
                        "message:read" -> activePeer?.let { peer ->
                            runCatching { messages = client.messages(peer.id) }
                        }
                    }
                }
            },
        )
    }

    LaunchedEffect(Unit) {
        runCatching { catalog = client.catalog() }
    }
    DisposableEffect(Unit) {
        onDispose { client.disconnectSocket() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssPalette.Bg)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(AbyssPalette.SurfaceRaised)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("ABYSS ECOSYSTEM", color = AbyssPalette.ElectricBlue, fontWeight = FontWeight.Black, fontSize = 15.sp)
                Text(
                    text = user?.let { "${it.abyssId} • ${if (wsOnline) "● Live" else "○ Offline"}" } ?: "Sign in to sync with PC",
                    color = AbyssPalette.Muted,
                    fontSize = 11.sp,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                user?.let {
                    Text("✦ ${it.coins}", color = AbyssPalette.CoinGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                TextButton(onClick = onClose) { Text("Close", color = AbyssPalette.Text) }
            }
        }

        statusMsg?.let { msg ->
            Text(
                text = msg,
                color = AbyssPalette.ElectricBlue,
                fontSize = 12.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0x2800E5FF))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }

        val currentUser = user
        if (currentUser == null) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            ) {
                Text(
                    if (isRegister) "Create Abyss Account" else "Sign in to Abyss Account",
                    color = AbyssPalette.Text,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
                OutlinedTextField(value = backendUrl, onValueChange = { backendUrl = it }, label = { Text("Backend URL") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username or ABY-XXXX-XXXX") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        scope.launch {
                            client.baseUrl = backendUrl.trim()
                            runCatching {
                                if (isRegister) client.register(username, password) else client.login(username, password)
                            }.onSuccess { u ->
                                user = u
                                statusMsg = "Synced as ${u.username} (${u.abyssId})"
                                attachSocket()
                                refreshAll()
                            }.onFailure { e -> statusMsg = "Error: ${e.message}" }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AbyssPalette.ElectricBlue, contentColor = AbyssPalette.Bg),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (isRegister) "Create Account (+1000 Coins)" else "Sign In", fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { isRegister = !isRegister }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(if (isRegister) "Already have an account? Sign in" else "New here? Register", color = AbyssPalette.Purple)
                }
            }
        } else {
            // Main Content
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(12.dp)) {
                when (tab) {
                    AbyssTab.COSMETICS, AbyssTab.SHOP -> {
                        val cats = listOf("all") + catalog.map { it.category }.distinct()
                        val owned = currentUser.ownedCosmetics.toSet()
                        val itemsToShow = catalog.filter {
                            (selectedCategory == "all" || it.category == selectedCategory) &&
                                (tab == AbyssTab.SHOP || owned.contains(it.id))
                        }
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            item {
                                AbyssCharacterPreview(
                                    username = currentUser.username,
                                    equipped = currentUser.equipped,
                                    catalog = catalog,
                                    lowMemoryMode = lowMemoryPreview,
                                )
                            }
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    cats.forEach { cat ->
                                        val active = selectedCategory == cat
                                        Text(
                                            text = cat.replace("_", " ").uppercase(),
                                            color = if (active) AbyssPalette.Bg else AbyssPalette.Text,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (active) AbyssPalette.ElectricBlue else AbyssPalette.Surface)
                                                .clickable { selectedCategory = cat }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                            items(itemsToShow, key = { it.id }) { item ->
                                val isOwned = owned.contains(item.id)
                                val isEquipped = currentUser.equipped[item.slot] == item.id
                                val isFav = currentUser.favorites.contains(item.id)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(AbyssPalette.Surface)
                                        .border(1.dp, AbyssPalette.rarityColor(item.rarity).copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(item.rarity.uppercase(), color = AbyssPalette.rarityColor(item.rarity), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                if (item.inGameSupported) "IN-GAME" else "PREVIEW",
                                                color = if (item.inGameSupported) AbyssPalette.Online else AbyssPalette.Muted,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                if (isFav) "★" else "☆",
                                                color = if (isFav) AbyssPalette.CoinGold else AbyssPalette.Muted,
                                                modifier = Modifier.clickable {
                                                    scope.launch {
                                                        val favs = client.toggleFavorite(item.id)
                                                        user = user?.copy(favorites = favs)
                                                    }
                                                },
                                            )
                                        }
                                    }
                                    Text(item.name, color = AbyssPalette.Text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text(item.description, color = AbyssPalette.Muted, fontSize = 11.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (isOwned) {
                                            Button(
                                                onClick = {
                                                    scope.launch {
                                                        val eq = client.equipCosmetic(item.slot, if (isEquipped) null else item.id)
                                                        user = user?.copy(equipped = eq)
                                                        statusMsg = if (isEquipped) "Unequipped ${item.name}" else "Equipped ${item.name}! Synced to PC."
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = if (isEquipped) AbyssPalette.SurfaceRaised else AbyssPalette.ElectricBlue,
                                                    contentColor = if (isEquipped) AbyssPalette.Text else AbyssPalette.Bg,
                                                ),
                                            ) { Text(if (isEquipped) "Unequip" else "Equip", fontSize = 12.sp) }
                                        } else {
                                            Button(
                                                onClick = {
                                                    scope.launch {
                                                        runCatching { client.buyCosmetic(item.id) }
                                                            .onSuccess { (coins, list) ->
                                                                user = user?.copy(coins = coins, ownedCosmetics = list)
                                                                statusMsg = "Bought ${item.name}!"
                                                            }
                                                            .onFailure { e -> statusMsg = e.message }
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = AbyssPalette.Purple, contentColor = Color.White),
                                            ) { Text("Buy ✦ ${item.priceCoins}", fontSize = 12.sp) }
                                            friends.firstOrNull()?.let { firstFriend ->
                                                OutlinedButton(onClick = {
                                                    scope.launch {
                                                        runCatching { client.giftCosmetic(firstFriend.id, item.id) }
                                                            .onSuccess { coins ->
                                                                user = user?.copy(coins = coins)
                                                                statusMsg = "Gifted ${item.name} to ${firstFriend.username}!"
                                                            }
                                                            .onFailure { e -> statusMsg = e.message }
                                                    }
                                                }) { Text("Gift ${firstFriend.username}", fontSize = 11.sp) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AbyssTab.FRIENDS -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = searchQ,
                                        onValueChange = { searchQ = it },
                                        label = { Text("Username or ABY-XXXX-XXXX") },
                                        modifier = Modifier.weight(1f),
                                    )
                                    Button(onClick = {
                                        scope.launch {
                                            runCatching { searchResults = client.searchUsers(searchQ) }
                                                .onFailure { statusMsg = it.message }
                                        }
                                    }) { Text("Find") }
                                }
                            }
                            items(searchResults, key = { "s_${it.id}" }) { res ->
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AbyssPalette.Surface).padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(res.username, color = AbyssPalette.Text, fontWeight = FontWeight.Bold)
                                        Text(res.abyssId, color = AbyssPalette.ElectricBlue, fontSize = 11.sp)
                                    }
                                    if (!res.isFriend && !res.pendingOut) {
                                        Button(onClick = {
                                            scope.launch {
                                                runCatching { client.sendFriendRequest(res.abyssId) }
                                                    .onSuccess { statusMsg = "Request sent to ${res.username}!"; refreshAll() }
                                                    .onFailure { statusMsg = it.message }
                                            }
                                        }) { Text("Add") }
                                    } else {
                                        Text(if (res.isFriend) "Friends" else "Pending", color = AbyssPalette.Online, fontSize = 12.sp)
                                    }
                                }
                            }
                            if (incoming.isNotEmpty()) {
                                item { Text("Incoming Requests (${incoming.size})", color = AbyssPalette.Purple, fontWeight = FontWeight.Bold) }
                                items(incoming, key = { it.id }) { req ->
                                    Row(
                                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AbyssPalette.Surface).padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("${req.from?.username} (${req.from?.abyssId})", color = AbyssPalette.Text, fontSize = 13.sp)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Button(onClick = { scope.launch { client.acceptRequest(req.id); refreshAll() } }) { Text("Accept", fontSize = 11.sp) }
                                            OutlinedButton(onClick = { scope.launch { client.rejectRequest(req.id); refreshAll() } }) { Text("Reject", fontSize = 11.sp) }
                                        }
                                    }
                                }
                            }
                            item { Text("Friends (${friends.size})", color = AbyssPalette.ElectricBlue, fontWeight = FontWeight.Bold) }
                            items(friends, key = { it.id }) { f ->
                                Column(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AbyssPalette.Surface).padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        "${if (f.inGame) "🎮" else if (f.online) "🟢" else "⚫"} ${f.username}" +
                                            (if (f.unreadCount > 0) " (${f.unreadCount} new)" else ""),
                                        color = AbyssPalette.Text,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        when {
                                            f.inGame -> "In Game${f.serverIp?.let { " • $it" } ?: ""}"
                                            f.online -> "Online"
                                            else -> "Offline"
                                        } + " • Equipped: ${f.equipped.keys.joinToString().ifEmpty { "Default" }}",
                                        color = AbyssPalette.Muted,
                                        fontSize = 11.sp,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            activePeer = f
                                            tab = AbyssTab.CHAT
                                            scope.launch {
                                                messages = client.messages(f.id)
                                                client.markRead(f.id)
                                                refreshAll()
                                            }
                                        }) { Text("Chat", fontSize = 11.sp) }
                                        OutlinedButton(onClick = { scope.launch { client.removeFriend(f.id); refreshAll() } }) { Text("Remove", fontSize = 11.sp) }
                                        OutlinedButton(onClick = { scope.launch { client.blockUser(f.id); refreshAll() } }) { Text("Block", fontSize = 11.sp) }
                                    }
                                }
                            }
                        }
                    }

                    AbyssTab.CHAT -> {
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                friends.forEach { f ->
                                    val selected = activePeer?.id == f.id
                                    Text(
                                        text = "${f.username}${if (f.unreadCount > 0) " (${f.unreadCount})" else ""}",
                                        color = if (selected) AbyssPalette.Bg else AbyssPalette.Text,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) AbyssPalette.ElectricBlue else AbyssPalette.Surface)
                                            .clickable {
                                                activePeer = f
                                                scope.launch {
                                                    messages = client.messages(f.id)
                                                    client.markRead(f.id)
                                                    refreshAll()
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                    )
                                }
                            }
                            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(messages, key = { it.id }) { m ->
                                    val mine = m.fromId == currentUser.id
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = if (mine) 48.dp else 0.dp, end = if (mine) 0.dp else 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (mine) Color(0x66A855F7) else AbyssPalette.Surface)
                                            .padding(10.dp),
                                    ) {
                                        Text(m.body, color = AbyssPalette.Text, fontSize = 13.sp)
                                        if (mine) {
                                            Text(if (m.readAt != null) "✓✓ Read" else "✓ Sent", color = AbyssPalette.ElectricBlue, fontSize = 9.sp)
                                        }
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                QUICK_EMOJIS.forEach { em ->
                                    Text(
                                        em,
                                        color = AbyssPalette.Text,
                                        fontSize = 13.sp,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(AbyssPalette.Surface)
                                            .clickable { chatInput += em }
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = chatInput, onValueChange = { chatInput = it }, label = { Text("Message...") }, modifier = Modifier.weight(1f))
                                Button(onClick = {
                                    val peer = activePeer ?: return@Button
                                    val text = chatInput.trim()
                                    if (text.isEmpty()) return@Button
                                    scope.launch {
                                        runCatching { client.sendMessage(peer.id, text) }
                                            .onSuccess {
                                                chatInput = ""
                                                messages = client.messages(peer.id)
                                            }
                                            .onFailure { statusMsg = it.message }
                                    }
                                }) { Text("Send") }
                            }
                        }
                    }

                    AbyssTab.ACCOUNT -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            item {
                                Text("Account: ${currentUser.username}", color = AbyssPalette.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("Abyss ID: ${currentUser.abyssId}", color = AbyssPalette.ElectricBlue, fontSize = 13.sp)
                                Text("Balance: ✦ ${currentUser.coins} ABYSS COINS", color = AbyssPalette.CoinGold, fontSize = 13.sp)
                            }
                            item {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Low-Memory Safe Preview", color = AbyssPalette.Text, fontSize = 13.sp)
                                    Switch(checked = lowMemoryPreview, onCheckedChange = { lowMemoryPreview = it })
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Show Server IP When In-Game", color = AbyssPalette.Text, fontSize = 13.sp)
                                    Switch(
                                        checked = currentUser.privacy.showServer,
                                        onCheckedChange = { v ->
                                            scope.launch {
                                                val p = client.updatePrivacy(currentUser.privacy.copy(showServer = v))
                                                user = user?.copy(privacy = p)
                                            }
                                        },
                                    )
                                }
                            }
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(value = loadoutName, onValueChange = { loadoutName = it }, label = { Text("Save Loadout") }, modifier = Modifier.weight(1f))
                                    Button(onClick = {
                                        if (loadoutName.isNotBlank()) scope.launch {
                                            val list = client.saveLoadout(loadoutName.trim())
                                            user = user?.copy(loadouts = list)
                                            loadoutName = ""
                                            statusMsg = "Loadout saved!"
                                        }
                                    }) { Text("Save") }
                                }
                            }
                            items(currentUser.loadouts, key = { it.id }) { ld ->
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(AbyssPalette.Surface).padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(ld.name, color = AbyssPalette.Text)
                                    TextButton(onClick = {
                                        scope.launch {
                                            val eq = client.applyLoadout(ld.id)
                                            user = user?.copy(equipped = eq)
                                            statusMsg = "Applied ${ld.name}!"
                                        }
                                    }) { Text("Apply", color = AbyssPalette.ElectricBlue) }
                                }
                            }
                            item {
                                Text("Notifications (${notifications.size})", color = AbyssPalette.Purple, fontWeight = FontWeight.Bold)
                            }
                            items(notifications.take(8), key = { it.id }) { n ->
                                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(AbyssPalette.Surface).padding(8.dp)) {
                                    Text(n.title, color = AbyssPalette.ElectricBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text(n.body, color = AbyssPalette.Muted, fontSize = 11.sp)
                                }
                            }
                            item {
                                Spacer(Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            client.logout()
                                            user = null
                                            friends = emptyList()
                                            messages = emptyList()
                                            statusMsg = "Signed out (all data preserved on server)."
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("Sign Out", color = AbyssPalette.Danger) }
                            }
                        }
                    }
                }
            }

            // Native Mobile Bottom Navigation Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AbyssPalette.SurfaceRaised)
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                AbyssTab.entries.forEach { t ->
                    val active = tab == t
                    val badge = when (t) {
                        AbyssTab.FRIENDS -> if (incoming.isNotEmpty()) " (${incoming.size})" else ""
                        AbyssTab.CHAT -> {
                            val u = friends.sumOf { it.unreadCount }
                            if (u > 0) " ($u)" else ""
                        }
                        else -> ""
                    }
                    Text(
                        text = t.label + badge,
                        color = if (active) AbyssPalette.ElectricBlue else AbyssPalette.Muted,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Black else FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) Color(0x2800E5FF) else Color.Transparent)
                            .clickable { tab = t }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}
