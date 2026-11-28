package com.balamitra.ai

import com.balamitra.core.model.BenchmarkMetrics
import com.balamitra.core.model.DevelopmentDomain
import com.balamitra.core.model.StructuredObservationDraft
import com.balamitra.data.local.ChildEntity
import com.balamitra.domain.safety.SafetyGuardrail
import kotlin.system.measureTimeMillis

/**
 * OFFLINE RULE-BASED FALLBACK. Keyword and regex matching, no machine learning.
 * Used only when the phone is offline or the cloud model is unavailable; every result it
 * produces is labelled as such in the UI. The child is always the one the worker selected.
 */
class OfflineRuleBasedParser : LLMEngine {

    override suspend fun extractStructuredObservation(
        rawUtterance: String,
        targetLanguageCode: String
    ): Pair<StructuredObservationDraft, BenchmarkMetrics> {
        return extractStructuredObservation(rawUtterance, targetLanguageCode, null)
    }

    suspend fun extractStructuredObservation(
        rawUtterance: String,
        targetLanguageCode: String,
        contextChild: ChildEntity? = null
    ): Pair<StructuredObservationDraft, BenchmarkMetrics> {
        var draft: StructuredObservationDraft
        val latency = measureTimeMillis {
            draft = parseMultilingualUtterance(rawUtterance, targetLanguageCode, contextChild)
        }
        return Pair(draft, BenchmarkMetrics(engineLatencyMs = latency, isOfflineEngine = true))
    }

    override fun getModelName(): String = ENGINE_LABEL

    override fun isLocalInference(): Boolean = true

    private fun parseMultilingualUtterance(
        text: String,
        languageCode: String,
        contextChild: ChildEntity?
    ): StructuredObservationDraft {
        val lower = text.lowercase()

        // 1. Weight, only if actually spoken
        val weightRegex = Regex(
            """(?:(?:weight|బరువు|వజన్|वजन)\s*(?:is|ఉంది|है|:|గా)?\s*(\d+(?:\.\d+)?))|(?:(\d+(?:\.\d+)?)\s*(?:kilos?|kg|kgs|kilo|కిలోలు|కిలో|కేజీ|కేజి|किलो|किलोग्राम))""",
            RegexOption.IGNORE_CASE
        )
        val weightMatch = weightRegex.find(text)
        val weightKg: Double? = if (weightMatch != null) {
            val groupVal = weightMatch.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }
                ?: weightMatch.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() }
            groupVal?.toDoubleOrNull()
        } else {
            null
        }
        // 2. Height, only if actually spoken with a unit (never invented)
        val heightRegex = Regex(
            """(\d+(?:\.\d+)?)\s*(?:cm|centimet(?:er|re)s?|సెం\.?మీ|సెంటీమీటర్లు|सेमी|सेंटीमीटर)""",
            RegexOption.IGNORE_CASE
        )
        val heightCm: Double? = heightRegex.find(text)?.groupValues?.get(1)?.toDoubleOrNull()?.takeIf { it in 40.0..130.0 }

        // 4. Extract nutrition items (empty if none mentioned, NEVER force canned items)
        val foods = mutableListOf<String>()
        if (lower.contains("rice") || text.contains("चावल") || text.contains("అన్నం") || text.contains("బియ్యం")) foods.add("Rice")
        if (lower.contains("dal") || lower.contains("daal") || text.contains("दाल") || text.contains("పప్పు")) foods.add("Dal")
        if (lower.contains("banana") || text.contains("केला") || text.contains("అరటిపండు") || text.contains("అరటి")) foods.add("Banana")
        if (lower.contains("egg") || text.contains("अंडा") || text.contains("గుడ్డు") || text.contains("కోడిగుడ్డు")) foods.add("Egg")
        if (lower.contains("milk") || text.contains("दूध") || text.contains("పాలు")) foods.add("Milk")
        if (lower.contains("khichdi") || text.contains("खिचड़ी") || text.contains("కిచిడీ")) foods.add("Khichdi")
        if (lower.contains("roti") || lower.contains("chapati") || text.contains("रोटी") || text.contains("రొట్టె") || text.contains("చపాతీ")) foods.add("Roti")
        if (lower.contains("upma") || text.contains("उपमा") || text.contains("ఉప్మా")) foods.add("Upma")
        if (lower.contains("fruit") || text.contains("फल") || text.contains("పండ్లు") || text.contains("పండు")) foods.add("Fruits")
        if (lower.contains("vegetable") || text.contains("सब्जी") || text.contains("కూరగాయలు") || text.contains("కూర")) foods.add("Vegetables")

        // 5. Extract development observations & identify domain
        val devObservations = mutableListOf<String>()
        var targetDomain = DevelopmentDomain.LANGUAGE_COGNITIVE

        if (lower.contains("colour") || lower.contains("color") || text.contains("रंग") || text.contains("రంగు")) {
            devObservations.add("Identifies primary colours independently")
        }
        if (lower.contains("instruction") || lower.contains("help") || text.contains("निर्देश") || text.contains("సూచనలు") || text.contains("సహాయం")) {
            devObservations.add("Follows sequential instructions with supportive worker guidance")
        }
        if (lower.contains("block") || lower.contains("stack") || lower.contains("toy") || text.contains("బొమ్మ") || text.contains("పేర్చ") || text.contains("బ్లాక్") || text.contains("खिलौने")) {
            devObservations.add("Demonstrated fine motor coordination during object manipulation & stacking")
            targetDomain = DevelopmentDomain.MOTOR
        }
        if (lower.contains("draw") || lower.contains("scribble") || text.contains("గీయ") || text.contains("చిత్ర") || text.contains("चित्र")) {
            devObservations.add("Engaged in visual representation & fine motor pencil grasp")
            targetDomain = DevelopmentDomain.MOTOR
        }
        if (lower.contains("run") || lower.contains("jump") || text.contains("పరిగె") || text.contains("గెంతు") || text.contains("दौड़") || text.contains("कूद")) {
            devObservations.add("Demonstrated active gross motor agility & movement")
            targetDomain = DevelopmentDomain.MOTOR
        }
        if (lower.contains("share") || lower.contains("friend") || text.contains("స్నేహితు") || text.contains("పంచు") || text.contains("दोस्त") || text.contains("बांट")) {
            devObservations.add("Participated cooperatively and shared materials with peers")
            targetDomain = DevelopmentDomain.SOCIO_EMOTIONAL
        }
        if (lower.contains("sing") || lower.contains("rhyme") || lower.contains("song") || text.contains("పాట") || text.contains("గానం") || text.contains("कविता")) {
            devObservations.add("Participated enthusiastically in rhythmic verbal communication & rhymes")
            targetDomain = DevelopmentDomain.LANGUAGE_COGNITIVE
        }

        // If no keyword match, preserve the worker's genuine observation phrasing
        if (devObservations.isEmpty()) {
            val cleaned = text.trim()
            if (cleaned.isNotBlank()) {
                devObservations.add("Observed: $cleaned")
            } else {
                devObservations.add("Active daily participation observed")
            }
        }

        // Sanitize through safety guardrail (strictly non-diagnostic)
        val sanitizedObservations = devObservations.map { SafetyGuardrail.sanitizeOutput(it) }

        val now = System.currentTimeMillis()
        val dateFmt = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault())

        return StructuredObservationDraft(
            childId = contextChild?.id,
            childName = contextChild?.name ?: "",
            ageYears = contextChild?.ageYears ?: 0,
            ageMonths = contextChild?.ageMonths ?: 0,
            sex = contextChild?.gender ?: "",
            weightKg = weightKg?.takeIf { it in 1.5..40.0 },
            heightCm = heightCm,
            foodsObserved = foods,
            developmentObservations = sanitizedObservations,
            targetDomain = targetDomain.name,
            rawUtterance = text,
            detectedLanguage = languageCode,
            confidence = 0.0, // rule-based: no confidence score
            engineKind = "offline",
            engineLabel = ENGINE_LABEL,
            observationDateMillis = now,
            observationDateFormatted = dateFmt.format(java.util.Date(now))
        )
    }

    companion object {
        const val ENGINE_LABEL = "Offline rule-based fallback (keyword matching, no AI)"
    }
}
