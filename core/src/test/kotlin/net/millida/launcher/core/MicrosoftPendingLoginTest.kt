package net.millida.launcher.core

import net.millida.launcher.core.account.MemoryVault
import net.millida.launcher.core.account.MicrosoftPendingLogin
import net.millida.launcher.core.account.PendingMicrosoftLogin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The Microsoft device code outlives the process: the launcher writes it when the browser page opens
 * and reads it back after the system has killed the app.
 */
class MicrosoftPendingLoginTest {

    private val vault = MemoryVault()
    private val deadline = 1_000_000L

    private fun pending(device: String = "dev-1") = PendingMicrosoftLogin(
        deviceCode = device,
        userCode = "ABCD-1234",
        verificationUri = "https://microsoft.com/link",
        intervalSec = 5,
        deadlineMs = deadline,
    )

    @Test
    fun `a code written by one process is read back by the next`() {
        MicrosoftPendingLogin(vault).remember(pending())

        // a new process: a fresh store over the same vault
        val restored = MicrosoftPendingLogin(vault).read(nowMs = deadline - 1)

        assertEquals(pending(), restored)
    }

    @Test
    fun `an expired code is dropped and not returned`() {
        val store = MicrosoftPendingLogin(vault)
        store.remember(pending())

        assertNull(store.read(nowMs = deadline))
        assertNull(MicrosoftPendingLogin(vault).read(nowMs = 0))
    }

    @Test
    fun `a corrupt record is dropped`() {
        vault.write(MicrosoftPendingLogin.KEY, "{not json")

        assertNull(MicrosoftPendingLogin(vault).read(nowMs = 0))
        assertNull(vault.read(MicrosoftPendingLogin.KEY))
    }

    @Test
    fun `clear forgets the code`() {
        val store = MicrosoftPendingLogin(vault)
        store.remember(pending())

        store.clear()

        assertNull(store.read(nowMs = 0))
    }

    @Test
    fun `clearIf does not drop a newer sign-in`() {
        val store = MicrosoftPendingLogin(vault)
        store.remember(pending("newer"))

        store.clearIf("older")

        assertEquals("newer", store.read(nowMs = 0)?.deviceCode)
        store.clearIf("newer")
        assertNull(store.read(nowMs = 0))
    }
}
