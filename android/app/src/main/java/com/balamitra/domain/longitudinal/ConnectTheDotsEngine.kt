package com.balamitra.domain.longitudinal

import com.balamitra.core.model.ActivityOutcome
import com.balamitra.core.model.ConnectTheDotsResult
import com.balamitra.core.model.DevelopmentDomain
import com.balamitra.core.model.Language
import com.balamitra.data.local.ActivityAttemptEntity
import com.balamitra.data.local.ChildEntity
import com.balamitra.data.local.DevelopmentObservationEntity

/**
 * OFFLINE RULES (no AI). Used when the cloud model cannot be reached.
 * It only counts and quotes what was actually recorded for this child: the evidence list is
 * the child's real recent observations, the "pattern" is the development area they mention
 * most, and the suggestion is a fixed low-cost activity for that area.
 */
object ConnectTheDotsEngine {
    const val ENGINE_LABEL = "Offline rules (no AI): counts of recorded observations"

    private val ACTIVITY = mapOf(
        DevelopmentDomain.MOTOR to mapOf(
            Language.ENGLISH to "Stack 5-6 empty matchboxes into a tower, knock it down and rebuild.",
            Language.TELUGU to "5-6 ఖాళీ అగ్గిపెట్టెలతో గోపురం కట్టి, పడగొట్టి మళ్లీ కట్టించండి.",
            Language.HINDI to "5-6 खाली माचिस की डिब्बियों से मीनार बनवाएँ, गिराएँ और फिर बनवाएँ."),
        DevelopmentDomain.LANGUAGE_COGNITIVE to mapOf(
            Language.ENGLISH to "Show 3 vegetables, name each, then ask the child to hand you one by name.",
            Language.TELUGU to "3 కూరగాయలు చూపించి పేర్లు చెప్పండి, తర్వాత పేరు చెప్పి ఒకటి ఇవ్వమనండి.",
            Language.HINDI to "3 सब्ज़ियाँ दिखाकर नाम बताएँ, फिर नाम लेकर एक माँगें."),
        DevelopmentDomain.SOCIO_EMOTIONAL to mapOf(
            Language.ENGLISH to "Roll a ball between two children; each says the other's name before rolling.",
            Language.TELUGU to "ఇద్దరు పిల్లల మధ్య బంతి దొర్లించండి; దొర్లించే ముందు ఒకరి పేరు ఒకరు చెప్పాలి.",
            Language.HINDI to "दो बच्चों के बीच गेंद लुढ़काएँ; लुढ़काने से पहले एक-दूसरे का नाम बोलें."),
        DevelopmentDomain.SELF_CARE to mapOf(
            Language.ENGLISH to "Hand-washing song before the meal; the child washes and dries hands alone.",
            Language.TELUGU to "భోజనానికి ముందు చేతులు కడుక్కునే పాట; పిల్లలు సొంతంగా చేతులు కడిగి తుడుచుకోవాలి.",
            Language.HINDI to "खाने से पहले हाथ धोने का गाना; बच्चा खुद हाथ धोकर पोंछे."),
    )

    fun connectDots(
        child: ChildEntity,
        developmentHistory: List<DevelopmentObservationEntity>,
        activityAttempts: List<ActivityAttemptEntity>,
        language: Language = Language.ENGLISH
    ): ConnectTheDotsResult {
        val recent = developmentHistory.sortedByDescending { it.timestampEpochMs }.take(8)
        val evidence = recent.mapIndexed { i, o -> "#${i + 1} [${o.domain.label}] ${o.observationText}" } +
            activityAttempts.take(3).map { "Activity ${it.activityId}: ${it.outcome.label}" }
        val top = recent.groupingBy { it.domain }.eachCount().maxByOrNull { it.value }
        val domain = top?.key ?: DevelopmentDomain.LANGUAGE_COGNITIVE
        val helped = activityAttempts.count { it.outcome != ActivityOutcome.INDEPENDENT }

        val pattern = when {
            recent.isEmpty() -> when (language) {
                Language.TELUGU -> "ఇంకా గమనికలు నమోదు కాలేదు."
                Language.HINDI -> "अभी तक कोई अवलोकन दर्ज नहीं है।"
                Language.ENGLISH -> "No observations recorded yet."
            }
            else -> when (language) {
                Language.TELUGU -> "చివరి ${recent.size} గమనికల్లో ${top!!.value} '${domain.label}' గురించి. సహాయంతో చేసిన ఆటలు: $helped."
                Language.HINDI -> "पिछले ${recent.size} अवलोकनों में से ${top!!.value} '${domain.label}' के बारे में हैं। मदद से की गई गतिविधियाँ: $helped."
                Language.ENGLISH -> "${top!!.value} of the last ${recent.size} observations are about ${domain.label}. Activities done with help: $helped."
            }
        }
        val acts = ACTIVITY.getValue(domain)
        val alternatives = ACTIVITY.filterKeys { it != domain }.values.take(2).map { it.getValue(language) }
        return ConnectTheDotsResult(
            title = child.name,
            patternIdentified = pattern,
            historicalEvidence = evidence,
            recommendation = acts.getValue(language),
            domain = domain,
            alternatives = alternatives,
            engineLabel = ENGINE_LABEL
        )
    }
}
