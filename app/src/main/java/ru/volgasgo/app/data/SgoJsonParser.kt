package ru.volgasgo.app.data

import org.json.JSONArray
import org.json.JSONObject
import ru.volgasgo.app.model.SgoAnnouncement
import ru.volgasgo.app.model.SgoAssignment
import ru.volgasgo.app.model.SgoDay
import ru.volgasgo.app.model.SgoLesson
import ru.volgasgo.app.model.SgoMark
import ru.volgasgo.app.model.SubjectGradeSummary
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object SgoJsonParser {

    private val isoFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val ruDayFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale("ru"))
    private val htmlTagRegex = Regex("<[^>]*>")
    private val whitespaceRegex = Regex("\\s+")

    fun parseDiaryDays(rawJson: String): List<SgoDay> {
        val root = JSONObject(rawJson)
        val weekDays = root.optJSONArray("weekDays") ?: return emptyList()
        val result = ArrayList<SgoDay>(weekDays.length())

        for (i in 0 until weekDays.length()) {
            val dayObj = weekDays.optJSONObject(i) ?: continue
            val rawDate = dayObj.optString("date", "")
            val dateIso = rawDate.take(10)
            val title = formatDayTitle(dateIso)
            val lessonsArr = dayObj.optJSONArray("lessons") ?: JSONArray()
            val lessons = ArrayList<SgoLesson>(lessonsArr.length())

            for (j in 0 until lessonsArr.length()) {
                val lObj = lessonsArr.optJSONObject(j) ?: continue
                val assignments = parseAssignments(lObj.optJSONArray("assignments"))
                val number = lObj.optInt("number", j + 1)
                val subject = lObj.optString("subjectName", "Предмет")
                val startTime = lObj.optString("startTime", "")
                val endTime = lObj.optString("endTime", "")
                val room = lObj.optString("room", "")
                val teacherObj = lObj.optJSONObject("teacher")
                val teacher = teacherObj?.optString("name", "") ?: ""

                lessons.add(
                    SgoLesson(
                        number = number,
                        subject = subject,
                        startTime = startTime,
                        endTime = endTime,
                        room = room,
                        teacher = teacher,
                        assignments = assignments,
                    ),
                )
            }

            result.add(SgoDay(dateIso = dateIso, title = title, lessons = lessons.sortedBy { it.number }))
        }
        return result
    }

    private fun parseAssignments(arr: JSONArray?): List<SgoAssignment> {
        if (arr == null) return emptyList()
        val list = ArrayList<SgoAssignment>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val typeId = obj.optInt("typeId", 0)
            val typeName = obj.optString("typeName", "")
            val name = obj.optString("assignmentName", "").trim()
            val isHomework = typeId == 3 || typeName.contains("домашн", ignoreCase = true)

            val markObj = obj.optJSONObject("mark")
            val mark = if (markObj != null && !markObj.isNull("mark")) {
                val valStr = markObj.opt("mark")?.toString()?.trim().orEmpty()
                if (valStr.isNotEmpty() && valStr != "null") {
                    val rawWeight = obj.optDouble("weight", 10.0)
                    val normalizedWeight = if (rawWeight >= 5.0) rawWeight / 10.0 else rawWeight
                    SgoMark(
                        value = valStr,
                        weight = normalizedWeight.coerceAtLeast(0.1),
                        assignmentType = typeName,
                        comment = markObj.optString("comment", ""),
                    )
                } else {
                    null
                }
            } else {
                null
            }

            list.add(
                SgoAssignment(
                    id = obj.optInt("id", i),
                    type = typeName,
                    name = name,
                    isHomework = isHomework,
                    mark = mark,
                ),
            )
        }
        return list
    }

    fun buildSubjectSummaries(days: List<SgoDay>): List<SubjectGradeSummary> {
        val grouped = LinkedHashMap<String, MutableList<SgoMark>>()
        for (day in days) {
            for (lesson in day.lessons) {
                val marks = lesson.marks
                if (marks.isNotEmpty()) {
                    grouped.getOrPut(lesson.subject) { mutableListOf() }.addAll(marks)
                }
            }
        }
        return grouped.entries.map { (subject, marks) ->
            var sum = 0.0
            var weightTotal = 0.0
            for (m in marks) {
                val v = m.value.toDoubleOrNull() ?: continue
                val w = m.weight.coerceAtLeast(0.1)
                sum += v * w
                weightTotal += w
            }
            val avg = if (weightTotal > 0.0) sum / weightTotal else 0.0
            SubjectGradeSummary(subject = subject, marks = marks, average = avg)
        }.sortedByDescending { it.average }
    }

    fun parseAnnouncements(rawJson: String): List<SgoAnnouncement> {
        val trimmed = rawJson.trim()
        val arr = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            val obj = JSONObject(trimmed)
            obj.optJSONArray("announcements") ?: obj.optJSONArray("items") ?: JSONArray()
        }
        val list = ArrayList<SgoAnnouncement>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val authorObj = obj.optJSONObject("author")
            val author = authorObj?.optString("fio", authorObj.optString("name", "")) ?: ""
            val body = stripHtml(obj.optString("description", obj.optString("text", "")))
            list.add(
                SgoAnnouncement(
                    id = obj.optInt("id", i),
                    title = obj.optString("name", obj.optString("title", "Объявление")),
                    body = body,
                    author = author,
                    dateText = obj.optString("postDate", obj.optString("date", "")).take(10),
                ),
            )
        }
        return list
    }

    private fun stripHtml(input: String): String =
        input.replace(htmlTagRegex, " ")
            .replace("&nbsp;", " ")
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace(whitespaceRegex, " ")
            .trim()

    private fun formatDayTitle(dateIso: String): String {
        return try {
            val date = LocalDate.parse(dateIso, isoFormatter)
            date.format(ruDayFormatter).replaceFirstChar { it.uppercaseChar() }
        } catch (_: Exception) {
            dateIso
        }
    }
}
