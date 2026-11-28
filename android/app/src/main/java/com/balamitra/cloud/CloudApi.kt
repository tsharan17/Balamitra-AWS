package com.balamitra.cloud

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.balamitra.app.BuildConfig
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class CloudException(val status: Int, message: String) : IOException(message)

/** Every byte this app sends or receives, counted for the "data used" screen (real numbers). */
class NetworkUsage(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("net_usage", Context.MODE_PRIVATE)
    private fun today() = LocalDate.now().toString()

    @Synchronized fun add(sent: Long, received: Long) {
        val day = today()
        val e = prefs.edit()
        if (prefs.getString("day", null) != day) e.putString("day", day).putLong("bytes", 0).putInt("calls", 0)
        val base = if (prefs.getString("day", null) == day) prefs.getLong("bytes", 0) else 0
        val calls = if (prefs.getString("day", null) == day) prefs.getInt("calls", 0) else 0
        e.putLong("bytes", base + sent + received).putInt("calls", calls + 1).apply()
    }

    fun bytesToday(): Long = if (prefs.getString("day", null) == today()) prefs.getLong("bytes", 0) else 0
    fun callsToday(): Int = if (prefs.getString("day", null) == today()) prefs.getInt("calls", 0) else 0
}

/**
 * Client for the Balamitra API (API Gateway -> Lambda -> Amazon Bedrock).
 * Callers must only pass de-identified text (see privacy/Deidentifier).
 * No request or response bodies are logged.
 */
class CloudApi(private val context: Context, private val base: String = BuildConfig.API_BASE) {
    private val usage = NetworkUsage(context)
    private val json = Json { ignoreUnknownKeys = true }
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(28, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun request(method: String, path: String, body: JsonObject?, token: String? = null): JsonObject {
        val payload = body?.toString()
        val rb = payload?.toRequestBody("application/json".toMediaType())
        val req = Request.Builder().url(base + path).method(method, rb).apply {
            if (token != null) header("Authorization", "Bearer $token")
        }.build()
        http.newCall(req).execute().use { res ->
            val text = res.body?.string() ?: ""
            usage.add((payload?.length ?: 0).toLong() + 400, text.length.toLong() + 300) // + approx. headers
            val obj = runCatching { json.parseToJsonElement(text).jsonObject }.getOrDefault(JsonObject(emptyMap()))
            if (!res.isSuccessful) throw CloudException(res.code, obj["error"]?.jsonPrimitive?.contentOrNull ?: "HTTP ${res.code}")
            return obj
        }
    }

    // ---- typed calls -------------------------------------------------------------

    data class Engine(val modelId: String, val latencyMs: Long)
    data class Extraction(
        val foods: List<String>, val weightKg: Double?, val heightCm: Double?,
        val observations: List<Pair<String, String>>, // (text_en, domain)
        val primaryDomain: String?, val engine: Engine
    )

    fun extract(deidentifiedTranscript: String, lang: String, pid: String, ageMonths: Int, sex: String): Extraction {
        val t0 = System.currentTimeMillis()
        val r = request("POST", "/v1/observations/extract", buildJsonObject {
            put("transcript", deidentifiedTranscript)
            put("language", lang)
            put("child", buildJsonObject { put("pid", pid); put("age_months", ageMonths); put("sex", sex) })
        })
        val rec = r["record"]!!.jsonObject
        return Extraction(
            foods = (rec["foods"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList(),
            weightKg = rec["weight_kg"]?.jsonPrimitive?.doubleOrNull,
            heightCm = rec["height_cm"]?.jsonPrimitive?.doubleOrNull,
            observations = (rec["observations"] as? JsonArray)?.map {
                val o = it.jsonObject
                (o["text_en"]?.jsonPrimitive?.contentOrNull ?: "") to (o["domain"]?.jsonPrimitive?.contentOrNull ?: "LANGUAGE_COGNITIVE")
            } ?: emptyList(),
            primaryDomain = rec["primary_domain"]?.jsonPrimitive?.contentOrNull,
            engine = engineOf(r, t0)
        )
    }

    data class ParentMessage(val message: String, val homeTip: String, val safetyNotice: String, val engine: Engine)

    fun parentMessage(lang: String, ageMonths: Int, sex: String, foods: List<String>, observations: List<String>,
                      growthStatus: String, activity: String?): ParentMessage {
        val t0 = System.currentTimeMillis()
        val r = request("POST", "/v1/explanations/parent", buildJsonObject {
            put("language", lang)
            put("record", buildJsonObject {
                put("age_months", ageMonths); put("sex", sex)
                put("foods", strings(foods)); put("observations", strings(observations))
                put("growth_status", growthStatus)
                if (activity != null) put("activity", activity)
            })
        })
        return ParentMessage(r.s("message"), r.s("home_tip"), r.s("safety_notice"), engineOf(r, t0))
    }

    data class HistoryItem(val daysAgo: Int, val foods: List<String>, val observation: String, val domain: String)
    data class Insight(val patterns: List<Pair<String, List<Int>>>, val activity: String, val why: String,
                       val domain: String?, val alternatives: List<String>, val engine: Engine)

    fun connectDots(lang: String, ageMonths: Int, sex: String, history: List<HistoryItem>,
                    waz: Double?, haz: Double?, whz: Double?): Insight {
        val t0 = System.currentTimeMillis()
        val r = request("POST", "/v1/insights/connect-dots", buildJsonObject {
            put("language", lang)
            put("child", buildJsonObject { put("age_months", ageMonths); put("sex", sex) })
            put("growth", buildJsonObject { put("waz", num(waz)); put("haz", num(haz)); put("whz", num(whz)) })
            put("history", buildJsonArray {
                history.take(12).forEach { h ->
                    add(buildJsonObject {
                        put("days_ago", h.daysAgo); put("foods", strings(h.foods))
                        put("observation", h.observation); put("domain", h.domain)
                    })
                }
            })
        })
        val s = r["suggestion"]?.jsonObject ?: JsonObject(emptyMap())
        return Insight(
            patterns = (r["patterns"] as? JsonArray)?.map { p ->
                val o = p.jsonObject
                o.s("summary") to ((o["evidence"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.intOrNull } ?: emptyList())
            } ?: emptyList(),
            activity = s.s("activity"), why = s.s("why"), domain = s["domain"]?.jsonPrimitive?.contentOrNull,
            alternatives = (r["alternatives"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList(),
            engine = engineOf(r, t0)
        )
    }

    /** Centre-level counts only. The server takes the centre from the signed-in worker's token. */
    fun syncAggregates(idToken: String, period: String, counts: JsonObject): JsonObject =
        request("POST", "/v1/sync/aggregates", buildJsonObject { put("period", period); put("counts", counts) }, idToken)

    private fun engineOf(r: JsonObject, t0: Long): Engine {
        val e = r["engine"]?.jsonObject
        return Engine(e?.s("model_id") ?: "", System.currentTimeMillis() - t0)
    }

    private fun JsonObject.s(k: String) = this[k]?.jsonPrimitive?.contentOrNull ?: ""
    private fun strings(l: List<String>) = buildJsonArray { l.forEach { add(JsonPrimitive(it)) } }
    private fun num(d: Double?): JsonElement = if (d == null) JsonNull else JsonPrimitive(d)
}
