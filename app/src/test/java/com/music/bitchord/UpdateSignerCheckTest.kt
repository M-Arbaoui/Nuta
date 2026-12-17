package com.music.bitchord

import com.music.bitchord.data.AppUpdateChecker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The update has to be installable over what is on the phone, and Android only
 * replaces an app signed with the same key. Nuta moved to its own release key,
 * so this is the difference between "uninstall once and install" and a system
 * dialog that just says "App not installed".
 */
class UpdateSignerCheckTest {

    private val oldKey = "32594d0ae96c322d31d3a56b8ea0b1f7ecea82b6fa87039322b1b380ff2a43b9"
    private val newKey = "5db81567ac81eb7b795ab6a2934254d528911bce3c3102fd5e651963452c0abc"

    @Test
    fun `an update signed with another key cannot go over the installed app`() {
        assertFalse(AppUpdateChecker.sharesSigner(setOf(oldKey), setOf(newKey)))
    }

    @Test
    fun `the same key installs over itself`() {
        assertTrue(AppUpdateChecker.sharesSigner(setOf(newKey), setOf(newKey)))
    }

    @Test
    fun `a rotated key that keeps the old one in its lineage still installs`() {
        assertTrue(AppUpdateChecker.sharesSigner(setOf(oldKey, newKey), setOf(newKey)))
    }

    @Test
    fun `an unreadable signer on either side is left to the installer`() {
        assertTrue(AppUpdateChecker.sharesSigner(emptySet(), setOf(newKey)))
        assertTrue(AppUpdateChecker.sharesSigner(setOf(oldKey), emptySet()))
    }
}
