package net.millida.launcher.core.account

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import net.millida.launcher.core.mojang.MojangJson

/**
 * A Microsoft device-code sign-in the player is confirming in a browser. The system may end the
 * launcher's process while they do, so the code, its polling interval and its deadline live in the
 * vault until the sign-in finishes, is cancelled, or the code expires.
 */
data class PendingMicrosoftLogin(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val intervalSec: Int,
    val deadlineMs: Long,
)

class MicrosoftPendingLogin(private val vault: SecretVault) {

    fun remember(pending: PendingMicrosoftLogin) {
        val record = buildJsonObject {
            put("deviceCode", pending.deviceCode)
            put("userCode", pending.userCode)
            put("verificationUri", pending.verificationUri)
            put("intervalSec", pending.intervalSec)
            put("deadlineMs", pending.deadlineMs)
        }
        vault.write(KEY, MojangJson.encodeToString(JsonObject.serializer(), record))
    }

    /** The stored sign-in if its code has not run out; an expired or unreadable record is dropped. */
    fun read(nowMs: Long = System.currentTimeMillis()): PendingMicrosoftLogin? {
        val stored = vault.read(KEY) ?: return null
        val pending = decode(stored)
        if (pending == null || pending.deadlineMs <= nowMs) {
            clear()
            return null
        }
        return pending
    }

    /** Forgets the sign-in only if it is still [deviceCode]: a newer sign-in must not be dropped by an older job. */
    fun clearIf(deviceCode: String) {
        val stored = vault.read(KEY) ?: return
        val owner = decode(stored)?.deviceCode
        if (owner == null || owner == deviceCode) clear()
    }

    fun clear() = vault.remove(KEY)

    private fun decode(stored: String): PendingMicrosoftLogin? = try {
        val record = MojangJson.parseToJsonElement(stored).jsonObject
        val deviceCode = record.text("deviceCode")
        val userCode = record.text("userCode")
        val deadlineMs = record["deadlineMs"]?.jsonPrimitive?.longOrNull
        if (deviceCode.isEmpty() || userCode.isEmpty() || deadlineMs == null) {
            null
        } else {
            PendingMicrosoftLogin(
                deviceCode = deviceCode,
                userCode = userCode,
                verificationUri = record.text("verificationUri"),
                intervalSec = record["intervalSec"]?.jsonPrimitive?.intOrNull ?: DEFAULT_INTERVAL_SEC,
                deadlineMs = deadlineMs,
            )
        }
    } catch (malformed: IllegalArgumentException) {
        null
    }

    private fun JsonObject.text(key: String): String = this[key]?.jsonPrimitive?.content.orEmpty()

    companion object {
        const val KEY = "microsoft-pending-login"
        const val DEFAULT_INTERVAL_SEC = 5
    }
}
