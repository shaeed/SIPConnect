package com.shaeed.fcmclient.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoipAppTest {

    @Test
    fun fromKey_returnsMatchingApp() {
        assertEquals(VoipApp.ZOIPER, VoipApp.fromKey("zoiper"))
        assertEquals(VoipApp.LINPHONE, VoipApp.fromKey("linphone"))
    }

    @Test
    fun fromKey_blankOrNullFallsBackToZoiper() {
        // SharedPreferences.getKeyValue returns "" when unset, so existing installs must keep ZoIPer.
        assertEquals(VoipApp.ZOIPER, VoipApp.DEFAULT)
        assertEquals(VoipApp.ZOIPER, VoipApp.fromKey(""))
        assertEquals(VoipApp.ZOIPER, VoipApp.fromKey(null))
    }

    @Test
    fun fromKey_unknownKeyFallsBackToDefault() {
        assertEquals(VoipApp.DEFAULT, VoipApp.fromKey("some-removed-app"))
        assertEquals(VoipApp.DEFAULT, VoipApp.fromKey("ZOIPER"))
    }

    @Test
    fun keysAndPackagesAreStableAndUnique() {
        val keys = VoipApp.entries.map { it.key }
        assertEquals("Persisted keys must be unique", keys.size, keys.toSet().size)

        val packages = VoipApp.entries.map { it.packageName }
        assertEquals("Package names must be unique", packages.size, packages.toSet().size)

        // Guards against a rename silently orphaning saved preferences.
        assertEquals(listOf("zoiper", "linphone"), keys)
        assertEquals("com.zoiper.android.app", VoipApp.ZOIPER.packageName)
        assertEquals("org.linphone", VoipApp.LINPHONE.packageName)

        assertTrue(VoipApp.entries.all { it.displayName.isNotBlank() })
    }
}
