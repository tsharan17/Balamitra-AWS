package com.balamitra.cloud

import com.balamitra.core.model.DevelopmentDomain
import com.balamitra.domain.growth.WhoLms
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Builds the ONLY thing the phone syncs to the cloud: counts for the whole centre for one
 * month. No ids, no names, no dates of birth, no free text. Small-count suppression (<5)
 * is applied by the server before anything is displayed.
 */
object CentreAggregates {
    data class ChildGrowth(val ageMonths: Int, val sex: String, val weightKg: Double?, val heightCm: Double?)

    private fun key(b: WhoLms.Band?) = when (b) {
        WhoLms.Band.SEVERE_LOW -> "severe_low"
        WhoLms.Band.MODERATE_LOW -> "moderate_low"
        WhoLms.Band.NORMAL -> "normal"
        WhoLms.Band.HIGH -> "high"
        null -> "missing"
    }

    fun build(children: List<ChildGrowth>, observationDomains: List<DevelopmentDomain>): JsonObject {
        val bands: Map<String, HashMap<String, Int>> = listOf("waz", "haz", "whz").associateWith { HashMap<String, Int>() }
        children.forEach { c ->
            val a = WhoLms.assess(c.ageMonths.toDouble(), c.sex, c.weightKg, c.heightCm)
            bands.getValue("waz").merge(key(a.wfaBand), 1) { x, y -> x + y }
            bands.getValue("haz").merge(key(a.hfaBand), 1) { x, y -> x + y }
            bands.getValue("whz").merge(key(a.wfhBand), 1) { x, y -> x + y }
        }
        return buildJsonObject {
            put("children", children.size)
            bands.forEach { (ind, m) ->
                put(ind, buildJsonObject {
                    listOf("severe_low", "moderate_low", "normal", "high", "missing").forEach { put(it, m[it] ?: 0) }
                })
            }
            put("observations_by_domain", buildJsonObject {
                DevelopmentDomain.values().forEach { d -> put(d.name, observationDomains.count { it == d }) }
            })
        }
    }
}
