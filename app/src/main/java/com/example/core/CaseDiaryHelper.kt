package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import com.example.data.CaseDiaryEntry
import com.example.data.DiaryCaseStatus
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class DiaryFilterBucket(val label: String) {
    TODAY("Today"),
    TOMORROW("Tomorrow"),
    UPCOMING("Upcoming"),
    OVERDUE("Overdue"),
    ALL("All Active"),
    DISPOSED("Disposed")
}

data class DiaryBucketCounts(
    val today: Int = 0,
    val tomorrow: Int = 0,
    val upcoming: Int = 0,
    val overdue: Int = 0,
    val allActive: Int = 0,
    val disposed: Int = 0
)

/**
 * Pure, lightweight helper for eCourts Case Diary & Daily Cause List bucketing,
 * sorting, multi-field search, date arithmetic, URL validation, and zero-permission
 * Calendar / WhatsApp share intents.
 */
object CaseDiaryHelper {

    private val isoFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val displayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)

    val commonCaseStages: List<String> = listOf(
        "Admission / Filing Scrutiny",
        "Notice / Summons",
        "Appearance / Written Statement",
        "Issues / Framing of Charges",
        "Evidence (Plaintiff / Prosecution)",
        "Cross-Examination",
        "Arguments / Final Hearing",
        "Orders / Interim Relief",
        "Reserved for Judgment",
        "Execution / Compliance",
        "Disposed / Dismissed"
    )

    fun todayIso(): String = LocalDate.now().format(isoFormatter)

    fun parseIsoDate(raw: String?): LocalDate? {
        if (raw.isNullOrBlank()) return null
        return runCatching { LocalDate.parse(raw.trim().take(10), isoFormatter) }.getOrNull()
    }

    fun formatDisplayDate(isoDate: String?): String {
        val parsed = parseIsoDate(isoDate) ?: return isoDate.orEmpty().ifBlank { "Date not set" }
        return parsed.format(displayFormatter)
    }

    fun plusDaysIso(baseIso: String?, days: Long, today: LocalDate = LocalDate.now()): String {
        val base = parseIsoDate(baseIso) ?: today
        return base.plusDays(days).format(isoFormatter)
    }

    fun relativeDayLabel(isoDate: String?, today: LocalDate = LocalDate.now()): String {
        val d = parseIsoDate(isoDate) ?: return "No date"
        val diff = ChronoUnit.DAYS.between(today, d)
        return when {
            diff == 0L -> "Today"
            diff == 1L -> "Tomorrow"
            diff in 2L..7L -> "In $diff days"
            diff > 7L -> formatDisplayDate(isoDate)
            diff == -1L -> "1 day overdue"
            else -> "${-diff} days overdue"
        }
    }

    fun isValidOrderUrl(raw: String?): Boolean {
        val u = raw?.trim().orEmpty()
        if (u.isEmpty()) return false
        return (u.startsWith("https://", ignoreCase = true) || u.startsWith("http://", ignoreCase = true)) &&
            !u.contains(" ") && u.length <= 600
    }

    fun computeCounts(entries: List<CaseDiaryEntry>, today: LocalDate = LocalDate.now()): DiaryBucketCounts {
        val tomorrow = today.plusDays(1)
        val weekEnd = today.plusDays(7)
        var todayC = 0
        var tomorrowC = 0
        var upcomingC = 0
        var overdueC = 0
        var activeC = 0
        var disposedC = 0
        for (e in entries) {
            if (DiaryCaseStatus.fromWire(e.caseStatus) == DiaryCaseStatus.DISPOSED) {
                disposedC++
                continue
            }
            activeC++
            val d = parseIsoDate(e.nextHearingDate) ?: continue
            when {
                d.isBefore(today) -> overdueC++
                d.isEqual(today) -> todayC++
                d.isEqual(tomorrow) -> {
                    tomorrowC++
                    upcomingC++
                }
                !d.isAfter(weekEnd) -> upcomingC++
            }
        }
        return DiaryBucketCounts(
            today = todayC,
            tomorrow = tomorrowC,
            upcoming = upcomingC,
            overdue = overdueC,
            allActive = activeC,
            disposed = disposedC
        )
    }

    fun filterAndSort(
        entries: List<CaseDiaryEntry>,
        bucket: DiaryFilterBucket,
        query: String,
        today: LocalDate = LocalDate.now()
    ): List<CaseDiaryEntry> {
        val tomorrow = today.plusDays(1)
        val weekEnd = today.plusDays(7)
        val q = query.trim().lowercase(Locale.ENGLISH)

        val filtered = entries.filter { e ->
            val isDisposed = DiaryCaseStatus.fromWire(e.caseStatus) == DiaryCaseStatus.DISPOSED
            val nextDate = parseIsoDate(e.nextHearingDate)
            val inBucket = when (bucket) {
                DiaryFilterBucket.DISPOSED -> isDisposed
                DiaryFilterBucket.ALL -> !isDisposed
                DiaryFilterBucket.TODAY -> !isDisposed && nextDate?.isEqual(today) == true
                DiaryFilterBucket.TOMORROW -> !isDisposed && nextDate?.isEqual(tomorrow) == true
                DiaryFilterBucket.UPCOMING -> !isDisposed && nextDate != null && nextDate.isAfter(today) && !nextDate.isAfter(weekEnd)
                DiaryFilterBucket.OVERDUE -> !isDisposed && nextDate != null && nextDate.isBefore(today)
            }
            if (!inBucket) return@filter false
            if (q.isEmpty()) return@filter true

            e.caseTitle.lowercase(Locale.ENGLISH).contains(q) ||
                e.petitioner.lowercase(Locale.ENGLISH).contains(q) ||
                e.respondent.lowercase(Locale.ENGLISH).contains(q) ||
                (e.cnrNumber?.lowercase(Locale.ENGLISH)?.contains(q) == true) ||
                (e.registrationNumber?.lowercase(Locale.ENGLISH)?.contains(q) == true) ||
                (e.filingNumber?.lowercase(Locale.ENGLISH)?.contains(q) == true) ||
                (e.firNumber?.lowercase(Locale.ENGLISH)?.contains(q) == true) ||
                (e.policeStation?.lowercase(Locale.ENGLISH)?.contains(q) == true) ||
                e.courtComplex.lowercase(Locale.ENGLISH).contains(q) ||
                (e.courtHall?.lowercase(Locale.ENGLISH)?.contains(q) == true) ||
                (e.judgeName?.lowercase(Locale.ENGLISH)?.contains(q) == true) ||
                (e.actsAndSections?.lowercase(Locale.ENGLISH)?.contains(q) == true) ||
                e.caseStage.lowercase(Locale.ENGLISH).contains(q) ||
                e.practiceArea.lowercase(Locale.ENGLISH).contains(q)
        }

        return when (bucket) {
            DiaryFilterBucket.TODAY, DiaryFilterBucket.TOMORROW -> filtered.sortedWith(
                compareBy<CaseDiaryEntry> { it.courtComplex.ifBlank { "zzz" }.lowercase(Locale.ENGLISH) }
                    .thenBy { it.courtHall.orEmpty().ifBlank { "zzz" }.lowercase(Locale.ENGLISH) }
                    .thenBy { numericItemOrder(it.itemNumber) }
                    .thenBy { it.caseTitle.lowercase(Locale.ENGLISH) }
            )
            DiaryFilterBucket.DISPOSED -> filtered.sortedByDescending { it.decisionDate ?: it.nextHearingDate ?: "" }
            else -> filtered.sortedWith(
                compareBy<CaseDiaryEntry> { it.nextHearingDate?.takeIf { s -> s.isNotBlank() } ?: "9999-12-31" }
                    .thenBy { numericItemOrder(it.itemNumber) }
            )
        }
    }

    /**
     * Parses courtroom item numbers such as "12", "4A", "Item 7" into a stable numeric sort key.
     */
    fun numericItemOrder(itemNo: String?): Int {
        if (itemNo.isNullOrBlank()) return Int.MAX_VALUE
        val digits = Regex("\\d+").find(itemNo)?.value ?: return Int.MAX_VALUE
        return digits.toIntOrNull() ?: Int.MAX_VALUE
    }

    fun groupCauseListByCourt(entries: List<CaseDiaryEntry>): Map<String, List<CaseDiaryEntry>> {
        return entries.groupBy { e ->
            val complex = e.courtComplex.ifBlank { "Unspecified Court" }
            val hall = e.courtHall?.takeIf { it.isNotBlank() }?.let { " • Hall $it" }.orEmpty()
            "$complex$hall"
        }
    }

    fun buildShareSummary(entry: CaseDiaryEntry): String = buildString {
        appendLine("Case Hearing Update")
        appendLine("Case: ${entry.caseTitle}")
        if (!entry.cnrNumber.isNullOrBlank()) appendLine("CNR: ${entry.cnrNumber}")
        if (!entry.registrationNumber.isNullOrBlank()) {
            val yr = entry.registrationYear?.takeIf { it.isNotBlank() }?.let { "/$it" }.orEmpty()
            appendLine("Reg. No.: ${entry.registrationNumber}$yr")
        }
        val courtLine = listOfNotNull(
            entry.courtComplex.takeIf { it.isNotBlank() },
            entry.courtHall?.takeIf { it.isNotBlank() }?.let { "Hall $it" },
            entry.itemNumber?.takeIf { it.isNotBlank() }?.let { "Item #$it" }
        ).joinToString(" | ")
        if (courtLine.isNotBlank()) appendLine("Court: $courtLine")
        if (!entry.nextHearingDate.isNullOrBlank()) {
            val timePart = entry.nextHearingTime?.takeIf { it.isNotBlank() }?.let { " at $it" }.orEmpty()
            appendLine("Next Date: ${formatDisplayDate(entry.nextHearingDate)}$timePart")
        }
        if (entry.caseStage.isNotBlank()) appendLine("Stage: ${entry.caseStage}")
        if (!entry.nextPurpose.isNullOrBlank()) appendLine("Purpose: ${entry.nextPurpose}")
    }.trim()

    fun launchCalendarInsert(context: Context, entry: CaseDiaryEntry, onError: (String) -> Unit) {
        val date = parseIsoDate(entry.nextHearingDate)
        if (date == null) {
            onError("Set a Next Hearing Date before adding to Calendar.")
            return
        }
        val startMillis = date.atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val endMillis = date.atTime(11, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val location = listOfNotNull(
            entry.courtComplex.takeIf { it.isNotBlank() },
            entry.courtHall?.takeIf { it.isNotBlank() }?.let { "Hall $it" }
        ).joinToString(", ")

        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, "Hearing: ${entry.caseTitle}")
            putExtra(CalendarContract.Events.EVENT_LOCATION, location)
            putExtra(CalendarContract.Events.DESCRIPTION, buildShareSummary(entry))
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
        }
        runCatching { context.startActivity(intent) }
            .onFailure { onError("No calendar app found on this device.") }
    }

    fun launchShareOrWhatsApp(context: Context, entry: CaseDiaryEntry, preferWhatsApp: Boolean, onError: (String) -> Unit) {
        val message = buildShareSummary(entry)
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        if (preferWhatsApp) {
            val waIntent = Intent(baseIntent).apply { `package` = "com.whatsapp" }
            val launched = runCatching { context.startActivity(waIntent) }.isSuccess
            if (launched) return
        }
        runCatching {
            context.startActivity(Intent.createChooser(baseIntent, "Share Hearing Date"))
        }.onFailure {
            onError("Unable to open share menu.")
        }
    }

    fun openSafeUrl(context: Context, rawUrl: String, onError: (String) -> Unit) {
        if (!isValidOrderUrl(rawUrl)) {
            onError("Order link must start with https:// or http://")
            return
        }
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl.trim())).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            onError("No browser found to open this order link.")
        }
    }
}
