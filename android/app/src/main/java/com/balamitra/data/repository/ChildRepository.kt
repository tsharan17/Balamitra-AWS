package com.balamitra.data.repository

import android.content.Context
import com.balamitra.ai.LLMEngine
import com.balamitra.ai.OfflineRuleBasedParser
import com.balamitra.ai.ParentExplanationGenerator
import com.balamitra.ai.STTEngine
import com.balamitra.cloud.CloudApi
import com.balamitra.cloud.CloudException
import com.balamitra.cloud.CognitoAuth
import com.balamitra.core.model.ActivityOutcome
import com.balamitra.core.model.ActivityRecommendation
import com.balamitra.core.model.BenchmarkMetrics
import com.balamitra.core.model.CentreInsightSummary
import com.balamitra.core.model.ConnectTheDotsResult
import com.balamitra.core.model.DevelopmentDomain
import com.balamitra.core.model.GrowthStatus
import com.balamitra.core.model.Language
import com.balamitra.core.model.OverrideReason
import com.balamitra.core.model.StructuredObservationDraft
import com.balamitra.core.model.WhatChangedResult
import com.balamitra.data.local.ActivityAttemptEntity
import com.balamitra.data.local.BalamitraDatabase
import com.balamitra.data.local.ChildEntity
import com.balamitra.data.local.DemoSeed
import com.balamitra.data.local.DevelopmentObservationEntity
import com.balamitra.data.local.GrowthObservationEntity
import com.balamitra.data.local.MaterialInventoryEntity
import com.balamitra.data.local.NutritionObservationEntity
import com.balamitra.data.local.WorkerOverrideLogEntity
import com.balamitra.data.model.GrowthExportRow
import com.balamitra.data.model.PoshanTrackerRepository
import com.balamitra.domain.growth.GrowthEngine
import com.balamitra.domain.growth.WhoLms
import com.balamitra.domain.longitudinal.ConnectTheDotsEngine
import com.balamitra.domain.longitudinal.LongitudinalComparisonEngine
import com.balamitra.domain.recommendation.PersonalizedActivityEngine
import com.balamitra.domain.safety.SafetyGuardrail
import com.balamitra.privacy.Deidentifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Single entry point for data and engines. For every AI-shaped task it tries the cloud
 * (only when online, and only with de-identified input) and falls back to a clearly
 * labelled offline rule-based engine otherwise. Results always say which engine made them.
 */
class ChildRepository(
    private val appContext: Context,
    private val database: BalamitraDatabase,
    val sttEngine: STTEngine,
    val llmEngine: LLMEngine,
    val cloud: CloudApi,
    val auth: CognitoAuth
) {
    private val offlineParser = OfflineRuleBasedParser()

    fun getChildren(isDemoMode: Boolean): Flow<List<ChildEntity>> = database.childDao().getAllChildren()

    suspend fun seedDemoRosterIfEmpty(): Boolean = withContext(Dispatchers.IO) { DemoSeed.seedIfEmpty(appContext, database) }

    suspend fun registerNewChild(child: ChildEntity, initialWeightKg: Double?, initialHeightCm: Double?) {
        database.childDao().insertChild(child)
        if (initialWeightKg != null && initialWeightKg > 0.0) {
            database.observationDao().insertGrowth(
                GrowthObservationEntity(
                    childId = child.id,
                    timestampEpochMs = System.currentTimeMillis(),
                    weightKg = initialWeightKg,
                    heightCm = initialHeightCm,
                    trajectoryStatus = GrowthStatus.STABLE,
                    notes = "Measurement at enrolment"
                )
            )
        }
    }

    suspend fun lastObservationTime(childId: String): Long? = database.observationDao().lastObservationTime(childId)

    suspend fun getChildById(childId: String): ChildEntity? = database.childDao().getChildById(childId)
    fun getGrowthHistory(childId: String): Flow<List<GrowthObservationEntity>> = database.observationDao().getGrowthHistory(childId)
    fun getNutritionHistory(childId: String): Flow<List<NutritionObservationEntity>> = database.observationDao().getNutritionHistory(childId)
    fun getDevelopmentHistory(childId: String): Flow<List<DevelopmentObservationEntity>> = database.observationDao().getDevelopmentHistory(childId)
    fun getMaterials(): Flow<List<MaterialInventoryEntity>> = database.materialDao().getAllMaterials()
    suspend fun updateMaterialAvailability(id: String, isAvailable: Boolean) = database.materialDao().updateAvailability(id, isAvailable)

    // ---- privacy helpers ------------------------------------------------------------

    /** Names to mask: this child (-> <CHILD>) and everyone else on the roster (-> <PERSON>). */
    private suspend fun roster(child: ChildEntity): Pair<List<String>, List<String>> {
        val all = database.childDao().getAllChildrenOnce()
        val others = all.filter { it.id != child.id }.flatMap { it.nameVariants() + it.caregiverNames() } + child.caregiverNames()
        return child.nameVariants() to others
    }

    private suspend fun deid(text: String, child: ChildEntity): String {
        val (mine, others) = roster(child)
        return Deidentifier.deidentify(text, mine, others).text
    }

    suspend fun growthOf(child: ChildEntity): WhoLms.Assessment {
        val g = database.observationDao().latestGrowth(child.id)
        return WhoLms.assess(child.ageMonths.toDouble(), child.gender, g?.weightKg, g?.heightCm)
    }

    private fun canUseCloud(forceOffline: Boolean) = !forceOffline && cloud.isOnline()

    private fun reasonOf(e: Exception) = when (e) {
        is CloudException -> if (e.status == 503) "cloud model unavailable" else "HTTP ${e.status}"
        else -> "no network"
    }

    // ---- observation extraction -------------------------------------------------------

    suspend fun extractObservation(utterance: String, langCode: String, child: ChildEntity?, forceOffline: Boolean):
        Pair<StructuredObservationDraft, BenchmarkMetrics> = withContext(Dispatchers.IO) {
        var reason = if (forceOffline) "offline (forced for the demo)" else "no network"
        if (child != null && canUseCloud(forceOffline)) {
            try {
                val masked = deid(utterance, child)
                val r = cloud.extract(masked, langCode, child.pid, child.ageMonths, child.gender)
                val name = child.name
                val draft = StructuredObservationDraft(
                    childId = child.id,
                    childName = name,
                    ageYears = child.ageYears,
                    ageMonths = child.ageMonths,
                    sex = child.gender,
                    weightKg = r.weightKg,
                    heightCm = r.heightCm,
                    foodsObserved = r.foods,
                    developmentObservations = r.observations.map { Deidentifier.reidentify(it.first, name) },
                    targetDomain = r.primaryDomain ?: r.observations.firstOrNull()?.second ?: "LANGUAGE_COGNITIVE",
                    rawUtterance = utterance,
                    detectedLanguage = langCode,
                    confidence = 0.0,
                    engineKind = "cloud",
                    engineLabel = "Cloud LLM · Amazon Bedrock · ${r.engine.modelId}",
                    observationDateMillis = System.currentTimeMillis()
                )
                return@withContext draft to BenchmarkMetrics(r.engine.latencyMs, isOfflineEngine = false, modelId = r.engine.modelId)
            } catch (e: Exception) {
                reason = reasonOf(e)
            }
        }
        val (draft, m) = offlineParser.extractStructuredObservation(utterance, langCode, child)
        draft.copy(engineLabel = "${OfflineRuleBasedParser.ENGINE_LABEL} · $reason") to m
    }

    suspend fun saveConfirmedObservation(draft: StructuredObservationDraft): Long {
        val childId = draft.childId ?: throw IllegalArgumentException("Select a child before saving")
        val timestamp = if (draft.observationDateMillis > 0) draft.observationDateMillis else System.currentTimeMillis()

        if (draft.weightKg != null) {
            val latestGrowth = database.observationDao().getLatestGrowthPair(childId).firstOrNull()
            database.observationDao().insertGrowth(
                GrowthObservationEntity(
                    childId = childId,
                    timestampEpochMs = timestamp,
                    weightKg = draft.weightKg,
                    heightCm = draft.heightCm ?: latestGrowth?.heightCm,
                    trajectoryStatus = GrowthEngine.evaluateTrajectory(draft.weightKg, latestGrowth?.weightKg),
                    notes = "Confirmed by the worker (${draft.engineKind})"
                )
            )
        }
        if (draft.foodsObserved.isNotEmpty()) {
            database.observationDao().insertNutrition(
                NutritionObservationEntity(
                    childId = childId, timestampEpochMs = timestamp, mealType = "Lunch",
                    foodsEaten = draft.foodsObserved.joinToString(", "), appetiteNotes = ""
                )
            )
        }
        val sanitizedDevText = SafetyGuardrail.sanitizeOutput(draft.developmentObservations.joinToString("; "))
        val domain = runCatching { DevelopmentDomain.valueOf(draft.targetDomain) }.getOrDefault(DevelopmentDomain.LANGUAGE_COGNITIVE)
        return database.observationDao().insertDevelopment(
            DevelopmentObservationEntity(
                childId = childId,
                timestampEpochMs = timestamp,
                domain = domain,
                observationText = sanitizedDevText,
                rawWorkerSpeech = draft.rawUtterance,
                needsFollowUp = sanitizedDevText.contains("help", ignoreCase = true) || sanitizedDevText.contains("guidance", ignoreCase = true),
                confidence = draft.confidence
            )
        )
    }

    // ---- insights ---------------------------------------------------------------------

    suspend fun computeWhatChanged(childId: String, language: Language = Language.ENGLISH): WhatChangedResult {
        val child = database.childDao().getChildById(childId) ?: throw IllegalArgumentException("Child not found")
        val growths = database.observationDao().getGrowthHistory(childId).first()
        val devs = database.observationDao().getRecentDevelopmentObservations(childId)
        val attempts = database.activityAttemptDao().getRecentAttempts(childId)
        return LongitudinalComparisonEngine.compareObservations(child, growths, devs, attempts, language)
    }

    suspend fun computeConnectTheDots(childId: String, language: Language, forceOffline: Boolean): ConnectTheDotsResult =
        withContext(Dispatchers.IO) {
            val child = database.childDao().getChildById(childId) ?: throw IllegalArgumentException("Child not found")
            val devs = database.observationDao().getRecentDevelopmentObservations(childId)
            val attempts = database.activityAttemptDao().getRecentAttempts(childId)
            var reason = if (forceOffline) "offline (forced for the demo)" else "no network"
            if (devs.isNotEmpty() && canUseCloud(forceOffline)) {
                try {
                    val now = System.currentTimeMillis()
                    val nutr = database.observationDao().getNutritionHistory(childId).first()
                    val history = devs.sortedBy { it.timestampEpochMs }.takeLast(12).map { d ->
                        val sameDay = nutr.firstOrNull { kotlin.math.abs(it.timestampEpochMs - d.timestampEpochMs) < 43_200_000L }
                        CloudApi.HistoryItem(
                            daysAgo = ((now - d.timestampEpochMs) / 86_400_000L).toInt().coerceIn(0, 730),
                            foods = sameDay?.foodsEaten?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList(),
                            observation = deid(d.observationText, child),
                            domain = d.domain.name
                        )
                    }
                    val g = growthOf(child)
                    val r = cloud.connectDots(language.code, child.ageMonths, child.gender, history, g.waz, g.haz, g.whz)
                    val name = child.name
                    return@withContext ConnectTheDotsResult(
                        title = name,
                        patternIdentified = r.patterns.joinToString("\n") { (s, ev) -> "• ${Deidentifier.reidentify(s, name)} (evidence ${ev.joinToString(", ") { "#$it" }})" },
                        historicalEvidence = history.mapIndexed { i, h -> "#${i + 1} (${h.daysAgo} days ago) ${Deidentifier.reidentify(h.observation, name)}" },
                        recommendation = Deidentifier.reidentify(r.activity, name) + if (r.why.isNotBlank()) "\nWhy: " + Deidentifier.reidentify(r.why, name) else "",
                        domain = r.domain?.let { runCatching { DevelopmentDomain.valueOf(it) }.getOrNull() } ?: DevelopmentDomain.LANGUAGE_COGNITIVE,
                        alternatives = r.alternatives.map { Deidentifier.reidentify(it, name) },
                        engineLabel = "Cloud LLM · Amazon Bedrock · ${r.engine.modelId}"
                    )
                } catch (e: Exception) {
                    reason = reasonOf(e)
                }
            }
            val off = ConnectTheDotsEngine.connectDots(child, devs, attempts, language)
            off.copy(engineLabel = "${off.engineLabel} · $reason")
        }

    suspend fun getPersonalizedRecommendation(childId: String, language: Language = Language.ENGLISH): ActivityRecommendation {
        val child = database.childDao().getChildById(childId) ?: throw IllegalArgumentException("Child not found")
        return PersonalizedActivityEngine.recommendActivity(
            child = child,
            activities = database.activityDao().getAllActivities().first(),
            availableMaterials = database.materialDao().getAvailableMaterials(),
            developmentHistory = database.observationDao().getRecentDevelopmentObservations(childId),
            recentAttempts = database.activityAttemptDao().getRecentAttempts(childId),
            overrideLogs = database.workerOverrideDao().getOverridesForChild(childId),
            language = language
        )
    }

    suspend fun recordActivityAttempt(childId: String, activityId: String, outcome: ActivityOutcome, workerNotes: String, materialsUsed: String): Long =
        database.activityAttemptDao().insertAttempt(
            ActivityAttemptEntity(childId = childId, activityId = activityId, timestampEpochMs = System.currentTimeMillis(),
                outcome = outcome, workerObservationNotes = workerNotes, materialsUsed = materialsUsed)
        )

    suspend fun logWorkerOverride(childId: String, suggestedActivityId: String, chosenActivityId: String?, reason: OverrideReason, note: String?) {
        database.workerOverrideDao().logOverride(
            WorkerOverrideLogEntity(childId = childId, suggestedActivityId = suggestedActivityId,
                chosenActivityId = chosenActivityId, reason = reason, additionalNote = note)
        )
    }

    /** Returns (message, home tip, engine label). */
    suspend fun getParentExplanation(childId: String, language: Language, forceOffline: Boolean, activity: String?): Triple<String, String, String> =
        withContext(Dispatchers.IO) {
            val child = database.childDao().getChildById(childId) ?: throw IllegalArgumentException("Child not found")
            val devs = database.observationDao().getRecentDevelopmentObservations(childId).sortedByDescending { it.timestampEpochMs }
            val foods = database.observationDao().getNutritionHistory(childId).first().maxByOrNull { it.timestampEpochMs }
                ?.foodsEaten?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()
            var reason = if (forceOffline) "offline (forced for the demo)" else "no network"
            if (canUseCloud(forceOffline)) {
                try {
                    val g = growthOf(child)
                    val status = when (g.overall) {
                        WhoLms.Overall.NORMAL -> "normal"; WhoLms.Overall.NEEDS_REVIEW -> "needs_review"; WhoLms.Overall.UNKNOWN -> "unknown"
                    }
                    val r = cloud.parentMessage(language.code, child.ageMonths, child.gender, foods,
                        devs.take(3).map { deid(it.observationText, child) }, status, activity?.let { deid(it, child) })
                    val name = child.name
                    return@withContext Triple(Deidentifier.reidentify(r.message, name), Deidentifier.reidentify(r.homeTip, name),
                        "Cloud LLM · Amazon Bedrock · ${r.engine.modelId} · guardrail checked")
                } catch (e: Exception) {
                    reason = reasonOf(e)
                }
            }
            val (msg, tip) = ParentExplanationGenerator.generateExplanation(child.name, language, devs.firstOrNull()?.observationText, devs.firstOrNull()?.domain)
            Triple(msg, tip, "${ParentExplanationGenerator.ENGINE_LABEL} · $reason")
        }

    /** Real counts from this phone's database. Nothing is padded or invented. */
    suspend fun getCentreInsights(): CentreInsightSummary {
        val oneWeekAgo = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
        val children = database.childDao().getAllChildrenOnce()
        val weekObs = database.observationDao().developmentSince(oneWeekAgo)
        val needsReview = children.count { growthOf(it).overall == WhoLms.Overall.NEEDS_REVIEW }
        val top = weekObs.groupingBy { it.domain }.eachCount().toList().sortedByDescending { it.second }.take(3)
        return CentreInsightSummary(
            activeChildrenCount = children.size,
            observationsLoggedThisWeek = weekObs.size,
            activitiesCompletedThisWeek = database.activityAttemptDao().countAttemptsSince(oneWeekAgo),
            followupsPendingCount = needsReview + database.observationDao().countPendingFollowUps(),
            topFocusDomains = top,
            resourceHighlight = "$needsReview of ${children.size} children have a WHO growth indicator outside -2 to +2 SD at their last measurement (review with the supervisor)."
        )
    }

    suspend fun exportRows(): List<GrowthExportRow> = database.childDao().getAllChildrenOnce().map { c ->
        val g = database.observationDao().latestGrowth(c.id)
        GrowthExportRow(c.pid, c.ageMonths, c.gender, g?.weightKg, g?.heightCm)
    }

    suspend fun exportCsv(): String = PoshanTrackerRepository.generateCsvString(exportRows())

    suspend fun getMultiDayNutritionAnalysis(childId: String, language: Language = Language.ENGLISH): com.balamitra.domain.nutrition.MultiDayNutritionResult {
        val child = database.childDao().getChildById(childId)
        val nutrs = database.observationDao().getNutritionHistory(childId).first()
        return com.balamitra.domain.nutrition.MultiDayNutritionEngine.analyzeMultiDayNutrition(child?.name ?: "Child", nutrs, language)
    }
}
