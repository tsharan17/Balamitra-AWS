package com.balamitra.domain

import com.balamitra.domain.growth.WhoLms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Same reference checks as backend/tests/test_who_lms.py.
 * Reference values: WHO simplified field tables (rounded to 0.1 kg / 0.1 cm), so +-0.07 z tolerance.
 */
class WhoLmsTest {
    private fun days(m: Int) = WhoLms.monthsToDays(m.toDouble())

    @Test fun medianGivesZero() {
        assertEquals(0.0, WhoLms.wfa(3.3464, 0, "M")!!, 1e-6)
        assertEquals(0.0, WhoLms.hfa(49.8842, 0, "M")!!, 1e-6)
    }

    @Test fun weightForAgeMatchesWhoTables() {
        // Boys 24 months: -3SD 8.6, -2SD 9.7, median 12.2, +2SD 15.3
        assertEquals(-3.0, WhoLms.wfa(8.6, days(24), "M")!!, 0.07)
        assertEquals(-2.0, WhoLms.wfa(9.7, days(24), "M")!!, 0.07)
        assertEquals(0.0, WhoLms.wfa(12.2, days(24), "M")!!, 0.07)
        assertEquals(2.0, WhoLms.wfa(15.3, days(24), "M")!!, 0.07)
        // Girls 12 months: -2SD 7.0, median 8.9
        assertEquals(-2.0, WhoLms.wfa(7.0, days(12), "F")!!, 0.07)
        assertEquals(0.0, WhoLms.wfa(8.9, days(12), "F")!!, 0.07)
    }

    @Test fun heightForAgeMatchesWhoTables() {
        assertEquals(0.0, WhoLms.hfa(86.4, days(24), "F")!!, 0.07)
        assertEquals(0.0, WhoLms.hfa(110.0, days(60), "M")!!, 0.07)
        assertEquals(-2.0, WhoLms.hfa(100.7, days(60), "M")!!, 0.07)
    }

    @Test fun weightForHeightSwitchesTablesAtTwoYears() {
        val zLen = WhoLms.wfh(10.0, 80.0, days(18), "M")
        val zHgt = WhoLms.wfh(10.0, 80.0, days(36), "M")
        assertNotNull(zLen); assertNotNull(zHgt)
        assertNotEquals(zLen!!, zHgt!!, 1e-9)
        assertNull(WhoLms.wfh(5.0, 50.0, days(36), "M"))
    }

    @Test fun weightForHeightInterpolates() {
        val d = days(36)
        val a = WhoLms.wfh(13.0, 95.0, d, "F")!!
        val b = WhoLms.wfh(13.0, 95.1, d, "F")!!
        val mid = WhoLms.wfh(13.0, 95.05, d, "F")!!
        assertTrue(mid >= minOf(a, b) && mid <= maxOf(a, b))
    }

    @Test fun restrictedZIsContinuousAtPlusThree() {
        val d = days(24)
        val p = WhoLms.lmsByAge("weianthro", "M", d)!!
        val sd3 = WhoLms.sd(3.0, p)
        assertEquals(3.0, WhoLms.wfa(sd3, d, "M")!!, 1e-6)
        assertTrue(WhoLms.wfa(sd3 + 0.01, d, "M")!! > 3.0)
    }

    @Test fun assessmentBands() {
        val a = WhoLms.assess(38.0, "F", 12.4, null)
        assertNotNull(a.waz); assertNull(a.haz); assertNull(a.whz)
        val low = WhoLms.assess(24.0, "M", 8.0, 78.0)
        assertEquals(WhoLms.Band.SEVERE_LOW, low.wfaBand)
        assertEquals(WhoLms.Overall.NEEDS_REVIEW, low.overall)
        assertEquals(WhoLms.Overall.UNKNOWN, WhoLms.assess(24.0, "M", null, null).overall)
    }

    @Test fun matchesBackendForGeneratedChild() {
        // First synthetic child in web/src/data/demo.json (backend computed waz -1.10, haz -0.76, whz -0.95)
        val a = WhoLms.assess(47.0, "F", 13.7, 98.9)
        assertEquals(-1.10, a.waz!!, 0.006)
        assertEquals(-0.76, a.haz!!, 0.006)
        assertEquals(-0.95, a.whz!!, 0.006)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnknownSex() { WhoLms.wfa(10.0, 100, "X") }

    @Test fun outOfRangeAgeIsNull() { assertNull(WhoLms.wfa(10.0, 5000, "M")) }

    @Test fun assessAcceptsLegacySexSpellingsAndNeverThrows() {
        val m = WhoLms.assess(24.0, "M", 11.0, 85.0)
        val male = WhoLms.assess(24.0, "Male", 11.0, 85.0)
        assertEquals(m.waz!!, male.waz!!, 1e-9)
        val unknown = WhoLms.assess(24.0, "X", 11.0, 85.0)
        assertNull(unknown.waz); assertNull(unknown.haz); assertNull(unknown.whz)
    }
}
