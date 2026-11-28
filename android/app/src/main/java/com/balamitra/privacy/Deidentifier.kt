package com.balamitra.privacy

/**
 * Masks personal identifiers in free text BEFORE anything leaves the phone.
 * Kotlin port of backend/src/balamitra/deidentify.py (the backend runs it again as defence in depth).
 *
 * Catches:
 *  1. Known names from the centre roster: the child -> <CHILD>, anyone else -> <PERSON>,
 *     in Latin, Telugu and Devanagari. Indic names may carry attached case suffixes ("రవికి").
 *  2. Names introduced by a phrase ("mother Padma", "తల్లి పద్మ", "पिता रमेश", "Lakshmi garu").
 *  3. Phone numbers, 12-digit ID numbers, other 8+ digit runs, e-mails and full dates.
 *
 * Cannot promise: an unknown name with no introducing phrase. That is why the full roster is
 * always passed in, and why the cloud stores no free text at all.
 */
object Deidentifier {
    const val CHILD = "<CHILD>"
    const val PERSON = "<PERSON>"
    const val PHONE = "<PHONE>"
    const val ID = "<ID>"
    const val EMAIL = "<EMAIL>"
    const val DATE = "<DATE>"
    const val NUMBER = "<NUMBER>"

    private const val INDIC = "\\u0900-\\u097F\\u0C00-\\u0C7F"
    private const val WORD = "[\\p{L}\\p{M}\\p{Nd}_$INDIC]"
    private const val NB = "(?<!$WORD)"
    private const val NA = "(?!$WORD)"

    private val EMAIL_RE = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val PHONE_RE = Regex("(?<!\\d)(?:\\+?91[\\s-]?|0)?[6-9]\\d(?:[\\s-]?\\d){8}(?!\\d)")
    private val AADHAAR_RE = Regex("(?<!\\d)\\d{4}[\\s-]?\\d{4}[\\s-]?\\d{4}(?!\\d)")
    private val DATE_RE = Regex("(?<!\\d)(?:\\d{1,2}[/.-]\\d{1,2}[/.-]\\d{2,4}|\\d{4}-\\d{2}-\\d{2})(?!\\d)")
    private val LONG_NUMBER_RE = Regex("(?<![\\d.])\\d{8,}(?![\\d.])")

    private const val NAME_TOKEN = "([A-Z][a-zA-Z]+|[$INDIC]+)"
    private val NAME_PHRASE_RE = Regex(
        "(?:" +
            "(?i:my name is|name is|named|called|mother(?: is)?|father(?: is)?|guardian(?: is)?|mr\\.?|mrs\\.?|ms\\.?|smt\\.?|sri|shri|dr\\.?)\\s+" +
            "|(?:నా పేరు|పేరు|తల్లి|తండ్రి|అమ్మ|నాన్న|శ్రీమతి|శ్రీ)\\s+" +
            "|(?:मेरा नाम|नाम|माँ|माता|पिता|श्रीमती|श्री)\\s+" +
            ")" + NAME_TOKEN
    )
    private val SUFFIX_HONORIFIC_RE = Regex("$NB([A-Z][a-zA-Z]+|[$INDIC]+)\\s+(?:garu|gaaru|ji|గారు|जी)$NA")

    private val STOPWORDS = setOf("is", "was", "the", "a", "an", "and", "not", "has", "had", "child",
        "baby", "boy", "girl", "said", "told", "came", "says")

    data class Result(val text: String, val counts: Map<String, Int>) {
        val masked: Int get() = counts.values.sum()
    }

    private fun isIndic(s: String) = s.any { it in 'ऀ'..'ॿ' || it in 'ఀ'..'౿' }

    private fun namePattern(name: String): Regex {
        val escaped = Regex.escape(name.trim())
        return if (isIndic(name)) Regex(NB + escaped)
        else Regex(NB + escaped + NA, setOf(RegexOption.IGNORE_CASE))
    }

    fun deidentify(text: String?, childNames: List<String> = emptyList(), otherNames: List<String> = emptyList()): Result {
        val counts = linkedMapOf("child" to 0, "person" to 0, "phone" to 0, "id" to 0, "email" to 0, "date" to 0, "number" to 0)
        if (text.isNullOrEmpty()) return Result(text ?: "", counts)

        fun sub(re: Regex, repl: String, key: String, s: String): String {
            var n = 0
            val out = re.replace(s) { n++; repl }
            counts[key] = counts.getValue(key) + n
            return out
        }

        var out: String = text
        out = sub(EMAIL_RE, EMAIL, "email", out)
        out = sub(AADHAAR_RE, ID, "id", out)
        out = sub(PHONE_RE, PHONE, "phone", out)
        out = sub(DATE_RE, DATE, "date", out)
        out = sub(LONG_NUMBER_RE, NUMBER, "number", out)

        for ((names, repl, key) in listOf(Triple(childNames, CHILD, "child"), Triple(otherNames, PERSON, "person"))) {
            names.map { it.trim() }.filter { it.length >= 2 }.toSet().sortedByDescending { it.length }.forEach { name ->
                out = sub(namePattern(name), repl, key, out)
            }
        }

        out = NAME_PHRASE_RE.replace(out) { m ->
            val name = m.groupValues[1]
            if (name.lowercase() in STOPWORDS || name.startsWith("<")) m.value
            else {
                counts["person"] = counts.getValue("person") + 1
                m.value.substring(0, m.groups[1]!!.range.first - m.range.first) + PERSON
            }
        }
        out = SUFFIX_HONORIFIC_RE.replace(out) { m ->
            val name = m.groupValues[1]
            if (name.lowercase() in STOPWORDS) m.value
            else {
                counts["person"] = counts.getValue("person") + 1
                PERSON + m.value.substring(name.length)
            }
        }
        return Result(out, counts)
    }

    /** Put the child's name back into model output. Runs on the device only. */
    fun reidentify(text: String, childDisplayName: String): String = text.replace(CHILD, childDisplayName)
}
