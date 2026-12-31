package ru.volgasgo.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.volgasgo.app.data.SgoJsonParser
import ru.volgasgo.app.data.net.SgoApiClient
import ru.volgasgo.app.data.net.UpdateChecker
import ru.volgasgo.app.data.security.SgoCookieVault
import ru.volgasgo.app.model.MainUiState
import ru.volgasgo.app.model.SessionState
import ru.volgasgo.app.model.TermPeriod
import ru.volgasgo.app.worker.KeepAliveWorker
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val vault = SgoCookieVault(application)
    private val api = SgoApiClient(vault)
    private val isoFmt = DateTimeFormatter.ISO_LOCAL_DATE

    private var weekAnchor: LocalDate = LocalDate.now()
        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _schoolResults = MutableStateFlow<List<SgoApiClient.SchoolItem>>(emptyList())
    val schoolResults: StateFlow<List<SgoApiClient.SchoolItem>> = _schoolResults.asStateFlow()

    private val _isSearchingSchools = MutableStateFlow(false)
    val isSearchingSchools: StateFlow<Boolean> = _isSearchingSchools.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val updateChecker = UpdateChecker()
    private val _availableUpdate = MutableStateFlow<UpdateChecker.ReleaseInfo?>(null)
    val availableUpdate: StateFlow<UpdateChecker.ReleaseInfo?> = _availableUpdate.asStateFlow()

    private val _updateProgress = MutableStateFlow<Float?>(null)
    val updateProgress: StateFlow<Float?> = _updateProgress.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val termCache = java.util.concurrent.ConcurrentHashMap<String, List<ru.volgasgo.app.model.SubjectGradeSummary>>()

    init {
        loadInitialState()
        checkForUpdates(manual = false)
    }

    private fun currentWeekBounds(): Pair<String, String> {
        val start = weekAnchor.format(isoFmt)
        val end = weekAnchor.plusDays(6).format(isoFmt)
        return start to end
    }

    private fun buildDefaultTerms(): Pair<List<TermPeriod>, String> {
        val today = LocalDate.now()
        val startYear = if (today.monthValue >= 9) today.year else today.year - 1
        val t1Start = LocalDate.of(startYear, 9, 1)
        val t1End = LocalDate.of(startYear, 11, 20)
        val t2Start = LocalDate.of(startYear, 11, 21)
        val t2End = LocalDate.of(startYear + 1, 2, 20)
        val t3Start = LocalDate.of(startYear + 1, 2, 21)
        val t3End = LocalDate.of(startYear + 1, 5, 31)

        val terms = listOf(
            TermPeriod("t1", "1 триместр", "1 трим.", t1Start.format(isoFmt), t1End.format(isoFmt)),
            TermPeriod("t2", "2 триместр", "2 трим.", t2Start.format(isoFmt), t2End.format(isoFmt)),
            TermPeriod("t3", "3 триместр", "3 трим.", t3Start.format(isoFmt), t3End.format(isoFmt)),
            TermPeriod("year", "Учебный год", "Год", t1Start.format(isoFmt), t3End.format(isoFmt)),
        )
        val currentId = when {
            !today.isAfter(t1End) -> "t1"
            !today.isAfter(t2End) -> "t2"
            else -> "t3"
        }
        return terms to currentId
    }

    private fun loadInitialState() {
        val (weekStart, weekEnd) = currentWeekBounds()
        val (terms, currentTermId) = buildDefaultTerms()
        val cachedDiary = vault.readDiaryCache()?.let { runCatching { SgoJsonParser.parseDiaryDays(it) }.getOrNull() }.orEmpty()
        val cachedAnnouncements = vault.readAnnouncementsCache()
            ?.let { runCatching { SgoJsonParser.parseAnnouncements(it) }.getOrNull() }
            .orEmpty()
        val summaries = SgoJsonParser.buildSubjectSummaries(cachedDiary)
        val hasSession = vault.hasSession()

        _uiState.update {
            it.copy(
                sessionState = when {
                    hasSession && cachedDiary.isNotEmpty() -> SessionState.OFFLINE_CACHED
                    hasSession -> SessionState.ACTIVE
                    else -> SessionState.NOT_LOGGED_IN
                },
                studentName = vault.getStudentName(),
                schoolName = vault.getSchoolName(),
                lastSyncMillis = vault.getLastSyncMillis(),
                weekStartIso = weekStart,
                weekEndIso = weekEnd,
                days = cachedDiary,
                termPeriods = terms,
                selectedTermId = currentTermId,
                termSummaries = summaries,
                announcements = cachedAnnouncements,
                keepAliveEnabled = vault.isKeepAliveEnabled(),
                keepAliveMinutes = vault.getKeepAliveMinutes(),
                baseUrl = vault.getBaseUrl(),
                themeMode = vault.getThemeMode(),
            )
        }

        if (vault.isKeepAliveEnabled() && hasSession) {
            KeepAliveWorker.schedule(getApplication(), vault.getKeepAliveMinutes())
        }
        if (hasSession) {
            refreshAll()
        }
    }

    fun restoreCookiesIntoWebView() {
        vault.restoreIntoWebView()
    }

    fun onEsiaAuthCaptured(atToken: String?) {
        vault.syncFromWebView()
        if (!atToken.isNullOrBlank()) {
            vault.saveAtToken(atToken)
        }
        if (vault.isKeepAliveEnabled()) {
            KeepAliveWorker.schedule(getApplication(), vault.getKeepAliveMinutes())
        }
        _uiState.update {
            it.copy(
                sessionState = SessionState.ACTIVE,
                snackbarMessage = "Сессия Госуслуг сохранена",
            )
        }
        refreshAll()
    }

    fun shiftWeek(deltaWeeks: Long) {
        weekAnchor = weekAnchor.plusWeeks(deltaWeeks)
        val (weekStart, weekEnd) = currentWeekBounds()
        _uiState.update { it.copy(weekStartIso = weekStart, weekEndIso = weekEnd) }
        refreshAll()
    }

    fun refreshAll() {
        if (!vault.hasSession()) {
            _uiState.update {
                it.copy(
                    sessionState = SessionState.NOT_LOGGED_IN,
                    isLoading = false,
                )
            }
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoading = true) }
            try {
                vault.syncFromWebView()
                val contextOk = api.pingSession()
                if (!contextOk) {
                    throw SgoApiClient.ApiException(401, "Сессия недействительна")
                }

                var studentId = vault.getStudentId()
                if (studentId <= 0) {
                    api.fetchDiaryInit()
                    studentId = vault.getStudentId()
                }
                val yearId = vault.getYearId()
                val (weekStart, weekEnd) = currentWeekBounds()

                val diaryDays = if (studentId > 0) {
                    val rawDiary = api.fetchDiary(studentId, yearId, weekStart, weekEnd)
                    SgoJsonParser.parseDiaryDays(rawDiary)
                } else {
                    emptyList()
                }

                val announcements = runCatching {
                    val rawAnn = api.fetchAnnouncements(20)
                    SgoJsonParser.parseAnnouncements(rawAnn)
                }.getOrDefault(_uiState.value.announcements)

                _uiState.update {
                    it.copy(
                        sessionState = SessionState.ACTIVE,
                        isLoading = false,
                        studentName = vault.getStudentName(),
                        schoolName = vault.getSchoolName(),
                        lastSyncMillis = vault.getLastSyncMillis(),
                        weekStartIso = weekStart,
                        weekEndIso = weekEnd,
                        days = diaryDays,
                        announcements = announcements,
                    )
                }
                val activeTerm = _uiState.value.selectedTerm
                if (activeTerm != null && studentId > 0) {
                    loadTermGradesInternal(activeTerm, studentId, yearId)
                }
            } catch (e: SgoApiClient.ApiException) {
                val nextState = if (e.authExpired) SessionState.EXPIRED else {
                    if (_uiState.value.days.isNotEmpty()) SessionState.OFFLINE_CACHED else SessionState.EXPIRED
                }
                _uiState.update {
                    it.copy(
                        sessionState = nextState,
                        isLoading = false,
                        snackbarMessage = e.message ?: "Ошибка авторизации",
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        sessionState = if (it.days.isNotEmpty()) SessionState.OFFLINE_CACHED else it.sessionState,
                        isLoading = false,
                        snackbarMessage = e.message ?: "Нет связи с sgo.volganet.ru",
                    )
                }
            }
        }
    }

    fun toggleKeepAlive(enabled: Boolean) {
        vault.setKeepAliveEnabled(enabled)
        if (enabled && vault.hasSession()) {
            KeepAliveWorker.schedule(getApplication(), vault.getKeepAliveMinutes())
        } else {
            KeepAliveWorker.cancel(getApplication())
        }
        _uiState.update { it.copy(keepAliveEnabled = enabled) }
    }

    fun setKeepAliveMinutes(minutes: Int) {
        vault.setKeepAliveMinutes(minutes)
        if (vault.isKeepAliveEnabled() && vault.hasSession()) {
            KeepAliveWorker.schedule(getApplication(), minutes)
        }
        _uiState.update {
            it.copy(
                keepAliveMinutes = minutes,
                snackbarMessage = "Интервал keep-alive: $minutes мин",
            )
        }
    }

    fun setThemeMode(mode: String) {
        vault.setThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun saveBaseUrl(url: String) {
        vault.setBaseUrl(url)
        _uiState.update {
            it.copy(
                baseUrl = vault.getBaseUrl(),
                snackbarMessage = "Адрес портала обновлён",
            )
        }
    }

    fun logout() {
        KeepAliveWorker.cancel(getApplication())
        termCache.clear()
        vault.clearSession()
        _uiState.update {
            MainUiState(
                weekStartIso = currentWeekBounds().first,
                weekEndIso = currentWeekBounds().second,
                baseUrl = vault.getBaseUrl(),
                themeMode = vault.getThemeMode(),
                keepAliveEnabled = vault.isKeepAliveEnabled(),
                keepAliveMinutes = vault.getKeepAliveMinutes(),
                snackbarMessage = "Сессия и cookie очищены",
            )
        }
    }

    fun searchSchools(query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _schoolResults.value = emptyList()
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _isSearchingSchools.value = true
            try {
                _schoolResults.value = api.searchSchools(trimmed)
            } catch (_: Exception) {
                _schoolResults.value = emptyList()
            } finally {
                _isSearchingSchools.value = false
            }
        }
    }

    fun loginWithCredentials(school: SgoApiClient.SchoolItem, login: String, password: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _authError.value = null
            _uiState.update { it.copy(isLoading = true) }
            try {
                api.loginWithCredentials(school, login, password)
                if (vault.isKeepAliveEnabled()) {
                    KeepAliveWorker.schedule(getApplication(), vault.getKeepAliveMinutes())
                }
                _uiState.update {
                    it.copy(
                        sessionState = SessionState.ACTIVE,
                        studentName = vault.getStudentName(),
                        schoolName = vault.getSchoolName(),
                        lastSyncMillis = vault.getLastSyncMillis(),
                        isLoading = false,
                        snackbarMessage = "Добро пожаловать в zyfe",
                    )
                }
                refreshAll()
            } catch (e: Exception) {
                _authError.value = e.message ?: "Ошибка входа"
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun selectTerm(termId: String) {
        val term = _uiState.value.termPeriods.firstOrNull { it.id == termId } ?: return
        val cached = termCache[termId]
        if (cached != null) {
            _uiState.update {
                it.copy(
                    selectedTermId = termId,
                    termSummaries = cached,
                    isTermLoading = false,
                )
            }
            return
        }
        _uiState.update { it.copy(selectedTermId = termId) }
        val studentId = vault.getStudentId()
        if (studentId <= 0 || !vault.hasSession()) return
        viewModelScope.launch(Dispatchers.IO) {
            loadTermGradesInternal(term, studentId, vault.getYearId())
        }
    }

    private suspend fun loadTermGradesInternal(term: TermPeriod, studentId: Int, yearId: Int) {
        _uiState.update { it.copy(isTermLoading = true) }
        try {
            val startDate = LocalDate.parse(term.startIso, isoFmt)
            val endDateRaw = LocalDate.parse(term.endIso, isoFmt)
            val today = LocalDate.now()
            val endDate = if (endDateRaw.isAfter(today)) today else endDateRaw
            if (startDate.isAfter(endDate)) {
                _uiState.update { it.copy(termSummaries = emptyList(), isTermLoading = false) }
                return
            }

            val ranges = ArrayList<Pair<String, String>>()
            var chunkStart = startDate
            while (!chunkStart.isAfter(endDate)) {
                val chunkEnd = chunkStart.plusDays(27).let { if (it.isAfter(endDate)) endDate else it }
                ranges.add(chunkStart.format(isoFmt) to chunkEnd.format(isoFmt))
                chunkStart = chunkEnd.plusDays(1)
            }

            val allDays = coroutineScope {
                ranges.map { (startStr, endStr) ->
                    async(Dispatchers.IO) {
                        val rawChunk = runCatching {
                            api.fetchDiary(studentId, yearId, startStr, endStr, false)
                        }.getOrNull()
                        if (!rawChunk.isNullOrBlank()) {
                            SgoJsonParser.parseDiaryDays(rawChunk)
                        } else {
                            emptyList()
                        }
                    }
                }.awaitAll().flatten()
            }

            val summaries = SgoJsonParser.buildSubjectSummaries(allDays)
            termCache[term.id] = summaries
            _uiState.update {
                if (it.selectedTermId == term.id) {
                    it.copy(termSummaries = summaries, isTermLoading = false)
                } else {
                    it.copy(isTermLoading = false)
                }
            }
        } catch (_: Exception) {
            _uiState.update { it.copy(isTermLoading = false) }
        }
    }

    fun checkForUpdates(manual: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            _isCheckingUpdate.value = true
            val info = updateChecker.checkForUpdate()
            _isCheckingUpdate.value = false
            if (info != null) {
                _availableUpdate.value = info
            } else if (manual) {
                _uiState.update { it.copy(snackbarMessage = "Установлена последняя версия (${BuildConfig.VERSION_NAME})") }
            }
        }
    }

    fun dismissUpdateDialog() {
        _availableUpdate.value = null
        _updateProgress.value = null
    }

    fun downloadAndInstallUpdate(info: UpdateChecker.ReleaseInfo) {
        val url = info.apkDownloadUrl ?: run {
            _uiState.update { it.copy(snackbarMessage = "APK не прикреплён к релизу ${info.tagName}") }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _updateProgress.value = 0f
            try {
                val apkFile = updateChecker.downloadApk(
                    getApplication(),
                    url,
                    info.tagName,
                ) { frac -> _updateProgress.value = frac }
                _updateProgress.value = null
                _availableUpdate.value = null
                UpdateChecker.installApk(getApplication(), apkFile)
            } catch (e: Exception) {
                _updateProgress.value = null
                _uiState.update { it.copy(snackbarMessage = e.message ?: "Ошибка загрузки обновления") }
            }
        }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
