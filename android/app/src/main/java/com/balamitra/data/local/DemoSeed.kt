package com.balamitra.data.local

import android.content.Context
import com.balamitra.core.model.DevelopmentDomain
import com.balamitra.core.model.GrowthStatus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * SYNTHETIC demo roster. Loaded only when the worker turns on Demo mode.
 * Source: assets/demo_children.json, written by data/generate_synthetic.py (seed 2026),
 * the same generator that feeds the web demo and the cloud dashboard. No real children.
 */
object DemoSeed {
    private const val DAY = 86_400_000L

    data class Bundle(
        val centreId: String,
        val children: List<ChildEntity>,
        val growth: List<GrowthObservationEntity>,
        val nutrition: List<NutritionObservationEntity>,
        val development: List<DevelopmentObservationEntity>
    )

    fun parse(json: String, now: Long = System.currentTimeMillis()): Bundle {
        val root = Json.parseToJsonElement(json).jsonObject
        require(root["synthetic"]?.jsonPrimitive?.booleanOrNull == true) { "refusing to load non-synthetic data" }
        val centre = root["centre_id"]?.jsonPrimitive?.contentOrNull ?: "AWC-DEMO-00"
        val children = mutableListOf<ChildEntity>()
        val growth = mutableListOf<GrowthObservationEntity>()
        val nutrition = mutableListOf<NutritionObservationEntity>()
        val development = mutableListOf<DevelopmentObservationEntity>()

        (root["children"] as JsonArray).forEach { el ->
            val c = el.jsonObject
            val pid = c.str("pid")
            val id = "demo_$pid"
            val names = c["names"]!!.jsonObject
            val carer = c["caregiver"]?.jsonObject
            val months = c["age_months"]!!.jsonPrimitive.intOrNull ?: 36
            children += ChildEntity(
                id = id,
                name = names.str("en"),
                nameTe = names.str("te"),
                nameHi = names.str("hi"),
                ageYears = months / 12,
                ageMonths = months,
                gender = c.str("sex"),
                preferredLanguage = "te",
                baselineNotes = "Synthetic demo child",
                motherName = carer?.str("en") ?: "",
                enrollmentId = "DEMO-$pid",
                villageWard = centre,
                isDemoChild = true,
                pid = pid,
                createdAtEpochMs = now - 120 * DAY
            )
            val w = c["weight_kg"]?.jsonPrimitive?.doubleOrNull
            val h = c["height_cm"]?.jsonPrimitive?.doubleOrNull
            if (w != null) {
                growth += GrowthObservationEntity(
                    childId = id, timestampEpochMs = now - 7 * DAY, weightKg = w, heightCm = h,
                    trajectoryStatus = GrowthStatus.STABLE, notes = "Synthetic demo measurement"
                )
            }
            (c["history"] as? JsonArray)?.forEach { hEl ->
                val e = hEl.jsonObject
                val ts = now - (e["days_ago"]?.jsonPrimitive?.intOrNull ?: 0) * DAY
                val foods = e["foods"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
                if (foods.isNotEmpty()) {
                    nutrition += NutritionObservationEntity(childId = id, timestampEpochMs = ts, mealType = "Lunch",
                        foodsEaten = foods.joinToString(", "), appetiteNotes = "")
                }
                val domain = runCatching { DevelopmentDomain.valueOf(e.str("domain")) }.getOrDefault(DevelopmentDomain.LANGUAGE_COGNITIVE)
                development += DevelopmentObservationEntity(childId = id, timestampEpochMs = ts, domain = domain,
                    observationText = e.str("observation"), rawWorkerSpeech = null, needsFollowUp = false, confidence = 1.0)
            }
        }
        return Bundle(centre, children, growth, nutrition, development)
    }

    private fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.contentOrNull ?: ""

    /** Inserts the demo roster once (no-op if the roster already has children). */
    suspend fun seedIfEmpty(context: Context, db: BalamitraDatabase): Boolean {
        if (db.childDao().countChildren() > 0) return false
        val json = context.assets.open("demo_children.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val b = parse(json)
        db.childDao().insertChildren(b.children)
        db.observationDao().insertGrowths(b.growth)
        db.observationDao().insertNutritions(b.nutrition)
        db.observationDao().insertDevelopments(b.development)
        return true
    }
}
