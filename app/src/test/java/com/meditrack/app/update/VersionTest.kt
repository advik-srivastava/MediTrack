package com.meditrack.app.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {
    @Test fun newerVersionsWin() {
        assertTrue(UpdateManager.isNewer("1.2.1", "1.2.0"))
        assertTrue(UpdateManager.isNewer("v1.10.0", "1.9.9"))
        assertTrue(UpdateManager.isNewer("2.0", "1.9.9"))
    }

    @Test fun sameOrOlderIsNotAnUpdate() {
        assertFalse(UpdateManager.isNewer("1.2.0", "1.2.0"))
        assertFalse(UpdateManager.isNewer("1.1.9", "1.2.0"))
        assertFalse(UpdateManager.isNewer("1.2", "1.2.0"))
    }
}
