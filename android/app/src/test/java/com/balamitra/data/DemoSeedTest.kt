package com.balamitra.data

import com.balamitra.data.local.DemoSeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DemoSeedTest {
    private val asset = File("src/main/assets/demo_children.json").readText(Charsets.UTF_8)

    @Test fun loadsSyntheticRosterWithPseudonymousIds() {
        val b = DemoSeed.parse(asset, now = 1_000_000_000_000L)
        assertTrue(b.children.size >= 8)
        b.children.forEach {
            assertTrue(it.pid.matches(Regex("^p_[0-9a-f]{8}$")))
            assertTrue(it.isDemoChild)
            assertTrue(it.ageMonths in 0..60)
        }
        assertEquals(b.children.size, b.growth.size)
        assertTrue(b.development.isNotEmpty())
    }

    @Test fun assetHasNoIdNumbersOrPhones() {
        assertFalse(asset.contains("aadhaar", ignoreCase = true))
        assertFalse(Regex("\\b\\d{4}\\s?\\d{4}\\s?\\d{4}\\b").containsMatchIn(asset))
        assertFalse(Regex("\\b[6-9]\\d{9}\\b").containsMatchIn(asset))
    }

    @Test(expected = IllegalArgumentException::class)
    fun refusesNonSyntheticFiles() {
        DemoSeed.parse("""{"synthetic": false, "children": []}""")
    }
}
