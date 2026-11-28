package com.balamitra.domain.growth

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * WHO Child Growth Standards (2006) z-scores for children 0-60 months.
 * Same method and same LMS tables as the backend (backend/src/balamitra/who_lms.py):
 *
 *   z = ((y / M)^L - 1) / (L * S)
 *   Weight-for-age and weight-for-length/height use the WHO "restricted" adjustment beyond +-3 SD.
 *   Age in days = round(months * 30.4375). Length table below 731 days, height table from 731 days.
 *
 * LMS parameters: the .txt files in resources/who, copied from the WHO `anthro` package (see data/who/README.md).
 * Runs fully offline on the phone.
 */
object WhoLms {
    const val STANDARD = "WHO Child Growth Standards 2006"
    private const val DAYS_PER_MONTH = 30.4375
    private const val MAX_AGE_DAYS = 1856

    enum class Band { SEVERE_LOW, MODERATE_LOW, NORMAL, HIGH }
    enum class Overall { NORMAL, NEEDS_REVIEW, UNKNOWN }

    data class Lms(val l: Double, val m: Double, val s: Double)

    data class Assessment(val ageDays: Int, val waz: Double?, val haz: Double?, val whz: Double?) {
        val wfaBand get() = band(waz)
        val hfaBand get() = band(haz)
        val wfhBand get() = band(whz)
        val overall: Overall
            get() {
                val bands = listOfNotNull(wfaBand, hfaBand, wfhBand)
                if (bands.isEmpty()) return Overall.UNKNOWN
                return if (bands.all { it == Band.NORMAL }) Overall.NORMAL else Overall.NEEDS_REVIEW
            }
    }

    // sex code 1 = male, 2 = female; key = age in days, or length in mm
    private val tables = HashMap<String, Map<Int, Map<Int, Lms>>>()

    @Synchronized
    private fun table(name: String): Map<Int, Map<Int, Lms>> = tables.getOrPut(name) {
        val stream = WhoLms::class.java.getResourceAsStream("/who/$name.txt")
            ?: error("WHO table $name missing from resources")
        val out = mapOf(1 to HashMap<Int, Lms>(), 2 to HashMap<Int, Lms>())
        val byAge = name == "weianthro" || name == "lenanthro"
        stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.drop(1).filter { it.isNotBlank() }.forEach { line ->
                val p = line.split('\t')
                val key = if (byAge) p[1].trim().toInt() else (p[1].trim().toDouble() * 10).roundToInt()
                out.getValue(p[0].trim().toInt())[key] = Lms(p[2].toDouble(), p[3].toDouble(), p[4].toDouble())
            }
        }
        out
    }

    private fun sexCode(sex: String): Int = when (sex) {
        "M" -> 1
        "F" -> 2
        else -> throw IllegalArgumentException("sex must be 'M' or 'F'")
    }

    // Half-to-even, same as Python round(), so both sides pick the same WHO row (24 m = 730.5 d -> 730).
    fun monthsToDays(ageMonths: Double): Int = Math.rint(ageMonths * DAYS_PER_MONTH).toInt()

    internal fun zRaw(y: Double, p: Lms): Double =
        if (abs(p.l) < 1e-9) ln(y / p.m) / p.s else ((y / p.m).pow(p.l) - 1.0) / (p.l * p.s)

    internal fun sd(k: Double, p: Lms): Double =
        if (abs(p.l) < 1e-9) p.m * exp(p.s * k) else p.m * (1.0 + p.l * p.s * k).pow(1.0 / p.l)

    internal fun zRestricted(y: Double, p: Lms): Double {
        val z = zRaw(y, p)
        if (z > 3) {
            val sd3 = sd(3.0, p); val sd2 = sd(2.0, p)
            return 3 + (y - sd3) / (sd3 - sd2)
        }
        if (z < -3) {
            val sd3n = sd(-3.0, p); val sd2n = sd(-2.0, p)
            return -3 + (y - sd3n) / (sd2n - sd3n)
        }
        return z
    }

    internal fun lmsByAge(name: String, sex: String, ageDays: Int): Lms? = table(name)[sexCode(sex)]?.get(ageDays)

    private fun lmsByLength(name: String, sex: Int, lengthCm: Double): Lms? {
        val mm = lengthCm * 10
        val lo = floor(mm).toInt(); val hi = ceil(mm).toInt()
        val t = table(name)[sex] ?: return null
        val a = t[lo] ?: return null
        val b = t[hi] ?: return null
        if (lo == hi) return a
        val f = mm - lo
        return Lms(a.l + (b.l - a.l) * f, a.m + (b.m - a.m) * f, a.s + (b.s - a.s) * f)
    }

    fun wfa(weightKg: Double, ageDays: Int, sex: String): Double? {
        val code = sexCode(sex)
        if (ageDays !in 0..MAX_AGE_DAYS || weightKg <= 0) return null
        val p = table("weianthro")[code]?.get(ageDays) ?: return null
        return zRestricted(weightKg, p)
    }

    fun hfa(heightCm: Double, ageDays: Int, sex: String): Double? {
        val code = sexCode(sex)
        if (ageDays !in 0..MAX_AGE_DAYS || heightCm <= 0) return null
        val p = table("lenanthro")[code]?.get(ageDays) ?: return null
        return zRaw(heightCm, p)
    }

    fun wfh(weightKg: Double, heightCm: Double, ageDays: Int, sex: String): Double? {
        val code = sexCode(sex)
        if (weightKg <= 0 || heightCm <= 0 || ageDays > MAX_AGE_DAYS) return null
        val p = lmsByLength(if (ageDays < 731) "wflanthro" else "wfhanthro", code, heightCm) ?: return null
        return zRestricted(weightKg, p)
    }

    fun band(z: Double?): Band? = when {
        z == null -> null
        z < -3 -> Band.SEVERE_LOW
        z < -2 -> Band.MODERATE_LOW
        z > 2 -> Band.HIGH
        else -> Band.NORMAL
    }

    /** Worker-facing wording. Deliberately non-diagnostic. */
    fun bandLabel(b: Band?): String = when (b) {
        Band.SEVERE_LOW -> "Below -3 SD: refer to the health centre"
        Band.MODERATE_LOW -> "Between -3 and -2 SD: review with the supervisor"
        Band.NORMAL -> "Within the normal range (-2 to +2 SD)"
        Band.HIGH -> "Above +2 SD: review with the supervisor"
        null -> "Not measured"
    }

    /** Normalises "M"/"F" and older spellings ("Male", "Female", "boy", "girl"); null if unknown. */
    fun normaliseSex(sex: String): String? = when (sex.trim().uppercase()) {
        "M", "MALE", "BOY" -> "M"
        "F", "FEMALE", "GIRL" -> "F"
        else -> null
    }

    /** Never throws for unknown sex or out-of-range values: those indicators are just null. */
    fun assess(ageMonths: Double, sexIn: String, weightKg: Double?, heightCm: Double?): Assessment {
        val days = monthsToDays(ageMonths)
        val sex = normaliseSex(sexIn) ?: return Assessment(days, null, null, null)
        val waz = weightKg?.takeIf { it > 0 }?.let { wfa(it, days, sex) }
        val haz = heightCm?.takeIf { it > 0 }?.let { hfa(it, days, sex) }
        val whz = if (weightKg != null && heightCm != null && weightKg > 0 && heightCm > 0) wfh(weightKg, heightCm, days, sex) else null
        return Assessment(days, waz, haz, whz)
    }
}
