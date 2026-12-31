package ru.volgasgo.app.model

enum class SessionState {
    NOT_LOGGED_IN,
    ACTIVE,
    OFFLINE_CACHED,
    EXPIRED,
}

data class SgoMark(
    val value: String,
    val weight: Double = 1.0,
    val assignmentType: String = "",
    val comment: String = "",
)

data class SgoAssignment(
    val id: Int,
    val type: String,
    val name: String,
    val isHomework: Boolean,
    val mark: SgoMark? = null,
)

data class SgoLesson(
    val number: Int,
    val subject: String,
    val startTime: String,
    val endTime: String,
    val room: String,
    val teacher: String,
    val assignments: List<SgoAssignment>,
) {
    val homeworkText: String
        get() = assignments.filter { it.isHomework }.joinToString("\n") { it.name }

    val marks: List<SgoMark>
        get() = assignments.mapNotNull { it.mark }
}

data class SgoDay(
    val dateIso: String,
    val title: String,
    val lessons: List<SgoLesson>,
)

data class SubjectGradeSummary(
    val subject: String,
    val marks: List<SgoMark>,
    val average: Double,
)

data class TermPeriod(
    val id: String,
    val title: String,
    val shortTitle: String,
    val startIso: String,
    val endIso: String,
)

data class SgoAnnouncement(
    val id: Int,
    val title: String,
    val body: String,
    val author: String,
    val dateText: String,
)

data class MainUiState(
    val sessionState: SessionState = SessionState.NOT_LOGGED_IN,
    val isLoading: Boolean = false,
    val isTermLoading: Boolean = false,
    val studentName: String = "",
    val schoolName: String = "",
    val lastSyncMillis: Long = 0L,
    val weekStartIso: String = "",
    val weekEndIso: String = "",
    val days: List<SgoDay> = emptyList(),
    val termPeriods: List<TermPeriod> = emptyList(),
    val selectedTermId: String = "",
    val termSummaries: List<SubjectGradeSummary> = emptyList(),
    val announcements: List<SgoAnnouncement> = emptyList(),
    val keepAliveEnabled: Boolean = true,
    val keepAliveMinutes: Int = 30,
    val baseUrl: String = "https://sgo.volganet.ru",
    val themeMode: String = "system",
    val snackbarMessage: String? = null,
) {
    val subjectSummaries: List<SubjectGradeSummary>
        get() = termSummaries

    val selectedTerm: TermPeriod?
        get() = termPeriods.firstOrNull { it.id == selectedTermId } ?: termPeriods.firstOrNull()

    val overallAverage: Double
        get() {
            var weightedSum = 0.0
            var totalWeight = 0.0
            for (summary in termSummaries) {
                for (mark in summary.marks) {
                    val numeric = mark.value.toDoubleOrNull() ?: continue
                    val w = mark.weight.coerceAtLeast(0.1)
                    weightedSum += numeric * w
                    totalWeight += w
                }
            }
            return if (totalWeight > 0.0) weightedSum / totalWeight else 0.0
        }

    val totalMarksCount: Int
        get() = termSummaries.sumOf { it.marks.size }

    val homeworkCount: Int
        get() = days.sumOf { day -> day.lessons.count { it.homeworkText.isNotBlank() } }

    val totalLessonsCount: Int
        get() = days.sumOf { it.lessons.size }
}
