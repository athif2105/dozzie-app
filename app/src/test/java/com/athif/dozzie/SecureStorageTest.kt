package com.athif.dozzie

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.AEADBadTagException

class SecureStorageTest {

    // ── openPrefs recovery logic ──────────────────────────────────────────────
    // We can't run EncryptedSharedPreferences in a JVM unit test (it needs
    // Android Keystore), so we test the recover-and-retry contract by mirroring
    // the same pattern with a fake that throws once then succeeds.

    private data class FakePrefs(val token: String?)

    private fun openWithRecovery(
        thrower: () -> FakePrefs,
        recover: () -> Unit,
        retrying: Boolean = false,
    ): FakePrefs = try {
        thrower()
    } catch (e: Exception) {
        if (retrying) throw e
        recover()
        openWithRecovery(thrower, recover, retrying = true)
    }

    @Test fun `recovery is called once and retry succeeds`() {
        var recoveryCalled = 0
        var attempts = 0
        val result = openWithRecovery(
            thrower = {
                attempts++
                if (attempts == 1) throw AEADBadTagException("bad tag")
                FakePrefs(token = null)
            },
            recover = { recoveryCalled++ },
        )
        assertNull(result.token)
        assertTrue("recover called once", recoveryCalled == 1)
        assertTrue("two open attempts", attempts == 2)
    }

    @Test fun `second failure propagates — no infinite loop`() {
        var threw = false
        try {
            openWithRecovery(
                thrower = { throw AEADBadTagException("persistent failure") },
                recover = {},
            )
        } catch (_: AEADBadTagException) {
            threw = true
        }
        assertTrue("exception propagated", threw)
    }

    @Test fun `no failure — recovery is never called`() {
        var recoveryCalled = 0
        val result = openWithRecovery(
            thrower = { FakePrefs(token = "tok123") },
            recover = { recoveryCalled++ },
        )
        assertTrue("token intact", result.token == "tok123")
        assertTrue("no recovery", recoveryCalled == 0)
    }
}
