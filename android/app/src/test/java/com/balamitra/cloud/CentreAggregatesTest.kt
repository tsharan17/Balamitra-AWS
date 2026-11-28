package com.balamitra.cloud

import com.balamitra.core.model.DevelopmentDomain
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CentreAggregatesTest {
    @Test fun countsAddUpAndContainNoIdentifiers() {
        val kids = listOf(
            CentreAggregates.ChildGrowth(24, "M", 8.0, 78.0),   // severe low weight-for-age
            CentreAggregates.ChildGrowth(47, "F", 13.7, 98.9),  // normal
            CentreAggregates.ChildGrowth(30, "F", null, null),  // not measured
        )
        val c = CentreAggregates.build(kids, listOf(DevelopmentDomain.MOTOR, DevelopmentDomain.MOTOR, DevelopmentDomain.SELF_CARE))
        assertEquals(3, c["children"]!!.jsonPrimitive.int)
        for (ind in listOf("waz", "haz", "whz")) {
            val g = c[ind]!!.jsonObject
            assertEquals(ind, 3, g.values.sumOf { it.jsonPrimitive.int })
        }
        assertEquals(1, c["waz"]!!.jsonObject["severe_low"]!!.jsonPrimitive.int)
        assertEquals(1, c["waz"]!!.jsonObject["missing"]!!.jsonPrimitive.int)
        assertEquals(2, c["observations_by_domain"]!!.jsonObject["MOTOR"]!!.jsonPrimitive.int)
        val text = c.toString()
        assertFalse(text.contains("p_")); assertFalse(text.contains("name"))
    }
}
