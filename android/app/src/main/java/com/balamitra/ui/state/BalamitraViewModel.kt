package com.balamitra.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.balamitra.cloud.CloudException
import com.balamitra.cloud.NetworkUsage
import com.balamitra.cloud.SyncStatus
import com.balamitra.cloud.SyncWorker
import com.balamitra.core.model.ActivityOutcome
import com.balamitra.core.model.ActivityRecommendation
import com.balamitra.core.model.BenchmarkMetrics
import com.balamitra.core.model.CentreInsightSummary
import com.balamitra.core.model.ConnectTheDotsResult
import com.balamitra.core.model.Language
import com.balamitra.core.model.OverrideReason
import com.balamitra.core.model.StructuredObservationDraft
import com.balamitra.core.model.WhatChangedResult
import com.balamitra.data.local.ChildEntity
import com.balamitra.data.local.DevelopmentObservationEntity
import com.balamitra.data.local.GrowthObservationEntity
import com.balamitra.data.local.MaterialInventoryEntity
import com.balamitra.data.local.NutritionObservationEntity
import com.balamitra.data.model.AnganwadiWorker
import com.balamitra.data.model.CenterDailyStatus
import com.balamitra.data.model.DefaultWorkerSession
import com.balamitra.data.repository.ChildRepository
import com.balamitra.domain.growth.WhoLms
import com.balamitra.domain.nutrition.MultiDayNutritionResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppTab { TODAY, CHILDREN, OBSERVE, INSIGHTS }

/** A child the worker may want to see today, and the real reason why. */
data class TodayPriority(val child: ChildEntity, val reason: String, val needsReview: Boolean)

data class BalamitraUiState(
    val isAuthenticated: Boolean = false,
    val attendanceMap: Map<String, Boolean> = emptyMap(),
    val isAttendanceDialogOpen: Boolean = false,
    val currentWorker: AnganwadiWorker = DefaultWorkerSession.defaultWorker,
    val centerStatus: CenterDailyStatus = DefaultWorkerSession.defaultDailyStatus,
    val currentLanguage: Language = Language.ENGLISH,
    val activeTab: AppTab = AppTab.TODAY,
    /** True when results come from the offline fallback: no validated network, or forced offline. */
    val isOfflineProofActive: Boolean = true,
    val forceOffline: Boolean = false,
    /** True when not signed in with a Cognito account (synthetic data, no sync). */
    val isDemoMode: Boolean = true,
    val isWorkerSignedIn: Boolean = false,
    val signedInAs: String = "",
    val loginError: String? = null,
    val isSigningIn: Boolean = false,
    val isBusyMode: Boolean = false,
    val children: List<ChildEntity> = emptyList(),
    val selectedChild: ChildEntity? = null,
    val selectedGrowth: WhoLms.Assessment? = null,
    val growthHistory: List<GrowthObservationEntity> = emptyList(),
    val nutritionHistory: List<NutritionObservationEntity> = emptyList(),
    val developmentHistory: List<DevelopmentObservationEntity> = emptyList(),
    val materials: List<MaterialInventoryEntity> = emptyList(),
    val currentRecommendation: ActivityRecommendation? = null,
    val whatChangedResult: WhatChangedResult? = null,
    val connectTheDotsResult: ConnectTheDotsResult? = null,
    val isWhatChangedDialogOpen: Boolean = false,
    val isConnectTheDotsDialogOpen: Boolean = false,
    val isWorking: Boolean = false,
    val isWhyDialogOpen: Boolean = false,
    val isOverrideDialogOpen: Boolean = false,
    val isReObserveDialogOpen: Boolean = false,
    val isParentExplainDialogOpen: Boolean = false,
    val parentExplanationText: String = "",
    val parentHomeTip: String = "",
    val parentEngineLabel: String = "",
    val parentExplainLanguage: Language = Language.ENGLISH,
    val isListeningToVoice: Boolean = false,
    val voiceTranscript: String = "",
    val audioAmplitude: Float = 0f,
    val structuredDraft: StructuredObservationDraft? = null,
    val isVoiceConfirmationOpen: Boolean = false,
    val centreInsights: CentreInsightSummary? = null,
    val todayPriorities: List<TodayPriority> = emptyList(),
    val benchmarkMetrics: BenchmarkMetrics? = null,
    val toastMessage: String? = null,
    val textScale: Float = 1.0f,
    val multiDayNutritionResult: MultiDayNutritionResult? = null,
    val dataUsedTodayBytes: Long = 0L,
    val cloudCallsToday: Int = 0,
    val syncMessage: String = "Not synced yet.",
    val cloudModelId: String = "",
    val exportCsv: String = "",
    val isDataMonitorDialogOpen: Boolean = false,
    val isAddChildDialogOpen: Boolean = false,
    val isEvaluatorTourOpen: Boolean = false,
    val evaluatorTourStep: Int = 1,
    val isPoshanCsvDialogOpen: Boolean = false
)

class BalamitraViewModel(
    private val repository: ChildRepository,
    private val usage: NetworkUsage,
    private val syncStatus: SyncStatus,
    private val appContext: android.content.Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(BalamitraUiState())
    val uiState: StateFlow<BalamitraUiState> = _uiState.asStateFlow()

    init {
        loadChildren()
        loadMaterials()
        // Real network state, checked every few seconds (cheap, no traffic).
        viewModelScope.launch {
            while (true) {
                refreshNetwork()
                delay(5_000)
            }
        }
        viewModelScope.launch {
            val session = withContext(Dispatchers.IO) { runCatching { repository.auth.currentSession() }.getOrNull() }
            if (session != null) onSignedIn(session.username, "worker" in session.groups)
        }
    }

    private fun refreshNetwork() {
        val online = repository.cloud.isOnline()
        _uiState.update {
            it.copy(
                isOfflineProofActive = it.forceOffline || !online,
                dataUsedTodayBytes = usage.bytesToday(),
                cloudCallsToday = usage.callsToday(),
                syncMessage = syncStatus.message()
            )
        }
    }

    // ---- sign-in ----------------------------------------------------------------------

    /** Sign in with a Cognito worker account. The password is never stored. */
    fun login(username: String, password: String) {
        if (username.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(loginError = "Enter username and password, or use Demo mode.") }
            return
        }
        _uiState.update { it.copy(isSigningIn = true, loginError = null) }
        viewModelScope.launch {
            try {
                val s = withContext(Dispatchers.IO) { repository.auth.signIn(username.trim(), password) }
                onSignedIn(s.username, "worker" in s.groups)
            } catch (e: CloudException) {
                _uiState.update { it.copy(isSigningIn = false, loginError = e.message) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isSigningIn = false, loginError = "No network. Use Demo mode to work offline.") }
            }
        }
    }

    private suspend fun onSignedIn(username: String, isWorker: Boolean) {
        repository.seedDemoRosterIfEmpty()
        if (isWorker) SyncWorker.schedulePeriodic(appContext)
        _uiState.update {
            it.copy(
                isAuthenticated = true, isSigningIn = false, isDemoMode = false,
                isWorkerSignedIn = isWorker, signedInAs = username,
                toastMessage = if (isWorker) "Signed in as $username (worker). Synthetic data." else "Signed in as $username. Sync needs a worker account."
            )
        }
        refreshCentreInsights()
    }

    /** Demo mode: no account, synthetic roster, everything works; sync is off. */
    fun enterDemoMode() {
        viewModelScope.launch {
            repository.seedDemoRosterIfEmpty()
            _uiState.update {
                it.copy(isAuthenticated = true, isDemoMode = true, isWorkerSignedIn = false, signedInAs = "",
                    loginError = null, toastMessage = "Demo mode: synthetic children only.")
            }
            refreshCentreInsights()
        }
    }

    fun logout() {
        viewModelScope.launch(Dispatchers.IO) { repository.auth.signOut() }
        _uiState.update { it.copy(isAuthenticated = false, isWorkerSignedIn = false, signedInAs = "", isDemoMode = true) }
    }

    fun syncNow() {
        SyncWorker.syncNow(appContext)
        _uiState.update { it.copy(syncMessage = "Sync queued (runs when online)...") }
    }

    // ---- settings ---------------------------------------------------------------------

    fun setLanguage(language: Language) {
        _uiState.update { it.copy(currentLanguage = language, parentExplainLanguage = language) }
        _uiState.value.selectedChild?.let { selectChild(it) }
    }

    fun setActiveTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == AppTab.INSIGHTS || tab == AppTab.TODAY) refreshCentreInsights()
    }

    /** Demo switch: force the offline fallback even when the phone is online. */
    fun toggleOfflineProof() {
        _uiState.update { it.copy(forceOffline = !it.forceOffline) }
        refreshNetwork()
        _uiState.update { it.copy(toastMessage = if (it.forceOffline) "Forced offline: offline rule-based fallback will be used." else "Cloud allowed when the network is available.") }
    }

    fun toggleDemoMode() {
        // Demo mode now means "not signed in"; leaving it requires signing in.
        if (!_uiState.value.isDemoMode) logout()
    }

    fun toggleBusyMode() {
        _uiState.update { it.copy(isBusyMode = !it.isBusyMode) }
    }

    // ---- roster -----------------------------------------------------------------------

    private fun loadChildren() {
        viewModelScope.launch {
            repository.getChildren(_uiState.value.isDemoMode).collectLatest { list ->
                _uiState.update { state ->
                    state.copy(
                        children = list,
                        selectedChild = state.selectedChild?.let { s -> list.find { it.id == s.id } } ?: list.firstOrNull(),
                        centerStatus = state.centerStatus.copy(registeredChildrenCount = list.size)
                    )
                }
                _uiState.value.selectedChild?.let { selectChild(it) }
                refreshCentreInsights()
            }
        }
    }

    private fun loadMaterials() {
        viewModelScope.launch {
            repository.getMaterials().collectLatest { mats -> _uiState.update { it.copy(materials = mats) } }
        }
    }

    fun selectChild(child: ChildEntity) {
        _uiState.update { it.copy(selectedChild = child) }
        viewModelScope.launch {
            val growths = repository.getGrowthHistory(child.id).first()
            val nutrs = repository.getNutritionHistory(child.id).first()
            val devs = repository.getDevelopmentHistory(child.id).first()
            val rec = repository.getPersonalizedRecommendation(child.id, _uiState.value.currentLanguage)
            val nutritionAnalysis = repository.getMultiDayNutritionAnalysis(child.id, _uiState.value.currentLanguage)
            val g = repository.growthOf(child)
            _uiState.update {
                it.copy(
                    growthHistory = growths, nutritionHistory = nutrs, developmentHistory = devs,
                    currentRecommendation = rec, multiDayNutritionResult = nutritionAnalysis, selectedGrowth = g
                )
            }
        }
    }

    // ---- insights ---------------------------------------------------------------------

    fun openWhatChanged() {
        viewModelScope.launch {
            val childId = _uiState.value.selectedChild?.id ?: return@launch
            val result = repository.computeWhatChanged(childId, _uiState.value.currentLanguage)
            _uiState.update { it.copy(whatChangedResult = result, isWhatChangedDialogOpen = true) }
        }
    }

    fun closeWhatChanged() = _uiState.update { it.copy(isWhatChangedDialogOpen = false) }

    fun openConnectTheDots() {
        viewModelScope.launch {
            val childId = _uiState.value.selectedChild?.id ?: return@launch
            _uiState.update { it.copy(isWorking = true) }
            val result = repository.computeConnectTheDots(childId, _uiState.value.currentLanguage, _uiState.value.forceOffline)
            refreshNetwork()
            _uiState.update { it.copy(connectTheDotsResult = result, isConnectTheDotsDialogOpen = true, isWorking = false) }
        }
    }

    fun closeConnectTheDots() = _uiState.update { it.copy(isConnectTheDotsDialogOpen = false) }

    fun openWhyDialog() = _uiState.update { it.copy(isWhyDialogOpen = true) }
    fun closeWhyDialog() = _uiState.update { it.copy(isWhyDialogOpen = false) }
    fun openOverrideDialog() = _uiState.update { it.copy(isOverrideDialogOpen = true) }
    fun closeOverrideDialog() = _uiState.update { it.copy(isOverrideDialogOpen = false) }

    fun recordWorkerOverride(reason: OverrideReason, note: String?) {
        viewModelScope.launch {
            val child = _uiState.value.selectedChild ?: return@launch
            val currentRec = _uiState.value.currentRecommendation ?: return@launch
            repository.logWorkerOverride(child.id, currentRec.id, null, reason, note)
            val updatedRec = repository.getPersonalizedRecommendation(child.id, _uiState.value.currentLanguage)
            _uiState.update {
                it.copy(currentRecommendation = updatedRec, isOverrideDialogOpen = false,
                    toastMessage = "Your choice is saved. The next suggestion avoids this activity.")
            }
        }
    }

    fun openReObserveDialog() = _uiState.update { it.copy(isReObserveDialogOpen = true) }
    fun closeReObserveDialog() = _uiState.update { it.copy(isReObserveDialogOpen = false) }

    fun submitReObservation(outcome: ActivityOutcome) {
        viewModelScope.launch {
            val child = _uiState.value.selectedChild ?: return@launch
            val currentRec = _uiState.value.currentRecommendation ?: return@launch
            repository.recordActivityAttempt(
                childId = child.id, activityId = currentRec.id, outcome = outcome,
                workerNotes = "Outcome recorded by the worker: ${outcome.label}",
                materialsUsed = currentRec.requiredMaterials.joinToString(", ")
            )
            val newRec = repository.getPersonalizedRecommendation(child.id, _uiState.value.currentLanguage)
            _uiState.update {
                it.copy(currentRecommendation = newRec, isReObserveDialogOpen = false,
                    toastMessage = "Outcome saved. Next suggestion uses it (rules, not AI).")
            }
        }
    }

    fun openParentExplainDialog() {
        viewModelScope.launch {
            val st = _uiState.value
            val childId = st.selectedChild?.id ?: return@launch
            _uiState.update { it.copy(isWorking = true) }
            val (text, homeTip, label) = repository.getParentExplanation(
                childId, st.parentExplainLanguage, st.forceOffline, st.currentRecommendation?.title
            )
            refreshNetwork()
            _uiState.update {
                it.copy(parentExplanationText = text, parentHomeTip = homeTip, parentEngineLabel = label,
                    isParentExplainDialogOpen = true, isWorking = false)
            }
        }
    }

    fun setParentExplainLanguage(lang: Language) {
        _uiState.update { it.copy(parentExplainLanguage = lang) }
        openParentExplainDialog()
    }

    fun closeParentExplainDialog() = _uiState.update { it.copy(isParentExplainDialogOpen = false) }

    fun toggleMaterial(id: String, isAvailable: Boolean) {
        viewModelScope.launch {
            repository.updateMaterialAvailability(id, isAvailable)
            _uiState.value.selectedChild?.let { child ->
                val newRec = repository.getPersonalizedRecommendation(child.id, _uiState.value.currentLanguage)
                _uiState.update { it.copy(currentRecommendation = newRec) }
            }
        }
    }

    // ---- voice observation -----------------------------------------------------------

    fun setListeningState(isListening: Boolean) = _uiState.update { it.copy(isListeningToVoice = isListening) }
    fun showToast(message: String) = _uiState.update { it.copy(toastMessage = message) }

    fun startVoiceObservation(language: Language) {
        viewModelScope.launch {
            _uiState.update { it.copy(isListeningToVoice = true, voiceTranscript = "") }
            try {
                repository.sttEngine.startListening(language).collectLatest { utterance ->
                    _uiState.update { it.copy(voiceTranscript = utterance, isListeningToVoice = false) }
                    processVoiceUtterance(utterance, language.code, _uiState.value.selectedChild)
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isListeningToVoice = false, toastMessage = "Could not record audio. Type the note instead.") }
            }
        }
    }

    fun processVoiceUtterance(utterance: String, langCode: String, child: ChildEntity? = null) {
        viewModelScope.launch {
            val targetChild = child ?: _uiState.value.selectedChild
            if (targetChild == null) {
                _uiState.update { it.copy(toastMessage = "Select a child first.") }
                return@launch
            }
            _uiState.update { it.copy(isWorking = true) }
            val (draft, metrics) = repository.extractObservation(utterance, langCode, targetChild, _uiState.value.forceOffline)
            refreshNetwork()
            _uiState.update {
                it.copy(
                    voiceTranscript = utterance, structuredDraft = draft, benchmarkMetrics = metrics,
                    cloudModelId = metrics.modelId ?: it.cloudModelId,
                    isVoiceConfirmationOpen = true, isWorking = false
                )
            }
        }
    }

    fun confirmAndSaveDraft() {
        viewModelScope.launch {
            val draft = _uiState.value.structuredDraft ?: return@launch
            try {
                repository.saveConfirmedObservation(draft)
            } catch (e: IllegalArgumentException) {
                _uiState.update { it.copy(toastMessage = e.message) }
                return@launch
            }
            _uiState.value.children.find { it.id == draft.childId }?.let { selectChild(it) }
            _uiState.update {
                it.copy(isVoiceConfirmationOpen = false, structuredDraft = null, voiceTranscript = "",
                    toastMessage = "Saved for ${draft.childName} after your check.")
            }
            refreshCentreInsights()
        }
    }

    fun updateDraft(draft: StructuredObservationDraft) = _uiState.update { it.copy(structuredDraft = draft) }
    fun dismissVoiceConfirmation() = _uiState.update { it.copy(isVoiceConfirmationOpen = false, structuredDraft = null) }
    fun dismissToast() = _uiState.update { it.copy(toastMessage = null) }

    fun setTextScale(scale: Float) = _uiState.update { it.copy(textScale = scale) }

    fun cycleTextScale() {
        val next = when (_uiState.value.textScale) { 1.0f -> 1.18f; 1.18f -> 1.35f; else -> 1.0f }
        _uiState.update { it.copy(textScale = next) }
    }

    // ---- dialogs ----------------------------------------------------------------------

    fun openDataMonitorDialog() {
        refreshNetwork()
        _uiState.update { it.copy(isDataMonitorDialogOpen = true) }
    }

    fun closeDataMonitorDialog() = _uiState.update { it.copy(isDataMonitorDialogOpen = false) }
    fun openAddChildDialog() = _uiState.update { it.copy(isAddChildDialogOpen = true) }
    fun closeAddChildDialog() = _uiState.update { it.copy(isAddChildDialogOpen = false) }

    /** Enrol a child. Parent names are optional and never leave the phone. No Aadhaar. */
    fun registerChild(
        name: String, ageYears: Int, gender: String, fatherName: String, motherName: String,
        villageWard: String, weightKg: Double?, heightCm: Double?, notes: String
    ) {
        viewModelScope.launch {
            val newChild = ChildEntity(
                id = "child_" + java.util.UUID.randomUUID().toString().substring(0, 8),
                name = name.trim(),
                ageYears = ageYears,
                gender = if (gender.startsWith("F", ignoreCase = true)) "F" else "M",
                preferredLanguage = _uiState.value.currentLanguage.code,
                baselineNotes = notes,
                fatherName = fatherName.trim(),
                motherName = motherName.trim(),
                villageWard = villageWard.trim(),
                isDemoChild = false,
                createdAtEpochMs = System.currentTimeMillis()
            )
            repository.registerNewChild(newChild, weightKg, heightCm)
            selectChild(newChild)
            _uiState.update { it.copy(isAddChildDialogOpen = false, toastMessage = "${newChild.name} enrolled.") }
        }
    }

    fun setAttendanceDialogOpen(open: Boolean) = _uiState.update { it.copy(isAttendanceDialogOpen = open) }

    fun toggleAttendance(childId: String) {
        val m = _uiState.value.attendanceMap.toMutableMap()
        m[childId] = !(m[childId] ?: false)
        _uiState.update { it.copy(attendanceMap = m) }
    }

    fun markAllPresent() = _uiState.update { s -> s.copy(attendanceMap = s.children.associate { it.id to true }) }

    fun setEvaluatorTourOpen(open: Boolean) = _uiState.update { it.copy(isEvaluatorTourOpen = open, evaluatorTourStep = 1) }
    fun setEvaluatorTourStep(step: Int) = _uiState.update { it.copy(evaluatorTourStep = step.coerceIn(1, 6)) }

    fun setPoshanCsvDialogOpen(open: Boolean) {
        _uiState.update { it.copy(isPoshanCsvDialogOpen = open) }
        if (open) viewModelScope.launch {
            val csv = repository.exportCsv()
            _uiState.update { it.copy(exportCsv = csv) }
        }
    }

    fun copyPoshanCsvToClipboard(context: android.content.Context, csvContent: String) {
        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("De-identified growth CSV", csvContent))
        val rows = (csvContent.lines().count { it.isNotBlank() } - 1).coerceAtLeast(0)
        _uiState.update { it.copy(toastMessage = "Copied de-identified CSV ($rows rows, no names).") }
    }

    private fun refreshCentreInsights() {
        viewModelScope.launch {
            val insights = repository.getCentreInsights()
            val priorities = buildPriorities()
            val csv = repository.exportCsv()
            _uiState.update { it.copy(centreInsights = insights, todayPriorities = priorities, exportCsv = csv) }
        }
    }

    /** WHO growth flags first, then children not observed for the longest time. Real data only. */
    private suspend fun buildPriorities(): List<TodayPriority> {
        val now = System.currentTimeMillis()
        val list = _uiState.value.children.map { c ->
            val g = repository.growthOf(c)
            val last = repository.lastObservationTime(c.id)
            val days = last?.let { ((now - it) / 86_400_000L).toInt() }
            val reason = when {
                g.overall == WhoLms.Overall.NEEDS_REVIEW -> {
                    val parts = listOfNotNull(
                        g.waz?.takeIf { it < -2 }?.let { "weight-for-age %.1f SD".format(it) },
                        g.haz?.takeIf { it < -2 }?.let { "height-for-age %.1f SD".format(it) },
                        g.whz?.takeIf { it < -2 || it > 2 }?.let { "weight-for-height %.1f SD".format(it) }
                    )
                    "WHO growth check: ${parts.joinToString(", ").ifBlank { "outside -2 to +2 SD" }}. Review with supervisor."
                }
                days == null -> "No observation recorded yet."
                else -> "Last observation $days days ago."
            }
            Triple(TodayPriority(c, reason, g.overall == WhoLms.Overall.NEEDS_REVIEW), g.overall == WhoLms.Overall.NEEDS_REVIEW, days ?: Int.MAX_VALUE)
        }
        return list.sortedWith(compareByDescending<Triple<TodayPriority, Boolean, Int>> { it.second }.thenByDescending { it.third })
            .take(3).map { it.first }
    }
}

class BalamitraViewModelFactory(
    private val repository: ChildRepository,
    private val appContext: android.content.Context
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BalamitraViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return BalamitraViewModel(repository, NetworkUsage(appContext), SyncStatus(appContext), appContext.applicationContext) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
