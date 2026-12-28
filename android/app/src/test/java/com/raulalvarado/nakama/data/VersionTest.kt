package com.raulalvarado.nakama.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {
    @Test
    fun comparesVersionNamesNumerically() {
        assertTrue(compareVersionNames("1.10.0", "1.9.0") > 0)
        assertTrue(compareVersionNames("v1.1.0", "1.0.0") > 0)
        assertEquals(0, compareVersionNames("1.1.0", "v1.1.0"))
        assertEquals(0, compareVersionNames("1.1", "1.1.0"))
        assertTrue(compareVersionNames("1.1.1-beta", "1.1.0") > 0)
    }
}
