package com.balamitra.data.model

import com.balamitra.domain.growth.WhoLms
import java.util.Locale

/**
 * Monthly growth summary, DE-IDENTIFIED: random pseudonymous id, age in months, sex,
 * measurements and WHO z-scores only. No child name, no parent names, no Aadhaar.
 * The columns follow the kind of fields a supervisor's register needs; this is NOT an
 * official Poshan Tracker / MoWCD format and does not upload anywhere.
 */
data class GrowthExportRow(
    val pid: String,
    val ageMonths: Int,
    val sex: String,
    val weightKg: Double?,
    val heightCm: Double?
)

object PoshanTrackerRepository {
    const val CSV_HEADER = "Pseudonymous_ID,Age_Months,Sex,Weight_Kg,Height_Cm,WAZ,HAZ,WHZ,Weight_for_Age,Height_for_Age,Weight_for_Height,Standard"

    private fun z(v: Double?) = v?.let { String.format(Locale.US, "%.2f", it) } ?: ""
    private fun band(b: WhoLms.Band?) = b?.name?.lowercase() ?: "not_measured"

    fun generateCsvString(rows: List<GrowthExportRow>): String {
        val sb = StringBuilder(CSV_HEADER).append("\n")
        rows.forEach { r ->
            val a = WhoLms.assess(r.ageMonths.toDouble(), r.sex, r.weightKg, r.heightCm)
            sb.append(listOf(
                r.pid, r.ageMonths, r.sex, r.weightKg ?: "", r.heightCm ?: "",
                z(a.waz), z(a.haz), z(a.whz), band(a.wfaBand), band(a.hfaBand), band(a.wfhBand),
                "WHO 2006"
            ).joinToString(",")).append("\n")
        }
        return sb.toString()
    }
}
