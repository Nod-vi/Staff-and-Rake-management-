package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToInt

enum class DefectSeverity(
  val label: String,
  val shortLabel: String
) {
  ATTENDED("Attended", "Attended"),
  TEMPORARILY_ATTENDED("Temporarily Attended", "Temp. Attended"),
  NEED_SHED_ATTENTION("Need Shed Attention", "Need Shed Attn.");

  companion object {
    fun fromRaw(value: String?): DefectSeverity {
      val clean = value?.trim()?.uppercase().orEmpty()
      return when (clean) {
        "ATTENDED", "MINOR" -> ATTENDED
        "TEMPORARILY_ATTENDED", "MAJOR" -> TEMPORARILY_ATTENDED
        "NEED_SHED_ATTENTION", "CRITICAL" -> NEED_SHED_ATTENTION
        else -> NEED_SHED_ATTENTION
      }
    }
  }
}

enum class DefectStatus(val label: String) {
  OPEN("Open"),
  RESOLVED("Resolved"),
  ATTENDED_IN_SHED("Attended in Shed");

  companion object {
    fun fromRaw(value: String?): DefectStatus =
      entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: OPEN
  }
}

enum class DefectTimeWindow(val label: String, val days: Long?) {
  LAST_7_DAYS("7D", 7L),
  LAST_30_DAYS("30D", 30L),
  ALL_TIME("All", null)
}

enum class DefectChartBreakdownMode(val label: String) {
  SEVERITY("Condition"),
  STATUS("Open / Resolved")
}

data class RakeTypeDefectStat(
  val category: RakeCategory,
  val totalCount: Int,
  val openCount: Int,
  val resolvedCount: Int,
  val criticalCount: Int,
  val majorCount: Int,
  val minorCount: Int,
  val fleetCount: Int,
  val sharePercent: Int,
  val defectsPerRake: Float,
  val topRakeId: String?,
  val topRakeName: String?,
  val topRakeCount: Int,
  val topCoachNumber: String?,
  val topCoachCount: Int
)

data class RecurrentIssueHotspot(
  val rakeId: String,
  val rakeName: String,
  val rakeCategory: RakeCategory,
  val coachNumber: String,
  val totalCount: Int,
  val openCount: Int,
  val criticalCount: Int,
  val latestDate: String,
  val latestDescription: String
)

data class DefectFrequencyDashboardData(
  val totalDefects: Int,
  val openDefects: Int,
  val resolvedDefects: Int,
  val criticalDefects: Int,
  val byRakeType: List<RakeTypeDefectStat>,
  val highestFrequencyType: RakeTypeDefectStat?,
  val recurrentHotspots: List<RecurrentIssueHotspot>
)

@Keep
@IgnoreExtraProperties
data class OnlineDefectRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val date: String = "",
  val rakeId: String = "",
  val rakeName: String = "",
  val rakeCategory: String = "",
  val coachNumber: String = "",
  val coachRole: String = "",
  val coachPosition: Long = 0L,
  val coachEndTag: String = "",
  val defectDescription: String = "",
  val severity: String = DefectSeverity.NEED_SHED_ATTENTION.name,
  val status: String = DefectStatus.OPEN.name,
  val reportedByUid: String = "",
  val reportedByName: String = "",
  val reportedByRole: String = "",
  val resolvedByUid: String = "",
  val resolvedByName: String = "",
  val resolutionNotes: String = "",
  val attendedScheduleDate: String = "",
  val attendedJobCardSection: String = "",
  val photoBase64List: List<String> = emptyList(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
) {
  @get:Exclude
  val severityEnum: DefectSeverity get() = DefectSeverity.fromRaw(severity)

  @get:Exclude
  val statusEnum: DefectStatus get() = DefectStatus.fromRaw(status)

  @get:Exclude
  val attendedJobCardSectionEnum: JobCardSection?
    get() = JobCardSection.fromRaw(attendedJobCardSection)

  @get:Exclude
  val isOpen: Boolean get() = statusEnum == DefectStatus.OPEN

  @get:Exclude
  val isArchivedInShed: Boolean get() = statusEnum == DefectStatus.ATTENDED_IN_SHED

  @get:Exclude
  val isActiveInDefectsMenu: Boolean get() = !isArchivedInShed
}

object OnlineDefectEngine {

  private val STATION_DUTY_AREAS: Set<DutyArea> = setOf(
    DutyArea.STATION_SC,
    DutyArea.STATION_UR,
    DutyArea.STATION_MED
  )

  /**
   * Resolves the active operational shift and its assignment date for [now]:
   * - 06:00–13:59 -> today's 06/14 Morning Shift
   * - 14:00–21:59 -> today's 14/22 Afternoon Shift
   * - 22:00–23:59 -> today's 22/06 Night Shift
   * - 00:00–05:59 -> yesterday's 22/06 Night Shift (overnight shift continuing until 06:00)
   */
  fun activeShiftWindow(now: LocalDateTime = LocalDateTime.now()): Pair<LocalDate, ShiftType> {
    val today = now.toLocalDate()
    return when (now.hour) {
      in 6..13 -> today to ShiftType.SHIFT_06_14
      in 14..21 -> today to ShiftType.SHIFT_14_22
      in 22..23 -> today to ShiftType.SHIFT_22_06
      else -> today.minusDays(1) to ShiftType.SHIFT_22_06
    }
  }

  /**
   * Returns true only if [linkedStaff] is actively assigned to a Station Duty slot
   * (`STATION_SC`, `STATION_UR`, or `STATION_MED`) in the currently running shift.
   */
  fun isCurrentlyOnStationDuty(
    linkedStaff: StaffMember?,
    assignments: List<ShiftSlotAssignment>,
    now: LocalDateTime = LocalDateTime.now()
  ): Boolean {
    val staffId = linkedStaff?.id?.trim().orEmpty()
    if (staffId.isBlank()) return false
    val (activeDate, activeShift) = activeShiftWindow(now)
    val activeDateStr = activeDate.toString()
    return assignments.any { assignment ->
      assignment.staffId == staffId &&
        assignment.date == activeDateStr &&
        assignment.shiftTypeEnum == activeShift &&
        assignment.dutyAreaEnum in STATION_DUTY_AREAS
    }
  }

  /**
   * Roles with `EDIT_WITH_APPROVAL` or `FULL_CONTROL` on `DEFECTS` (Admin, SSE, Supervisor, JE,
   * Shift Incharge, and Storemate by default) can always log online defects.
   * Technicians (with `READ_ONLY` on `DEFECTS`) can log defects ONLY while actively assigned to
   * a Station Duty slot in the current shift.
   */
  fun canLogOnlineDefects(
    roleAccess: ResolvedRoleAccess,
    linkedStaff: StaffMember?,
    assignments: List<ShiftSlotAssignment> = emptyList(),
    now: LocalDateTime = LocalDateTime.now()
  ): Boolean = roleAccess.canLogDefects || isCurrentlyOnStationDuty(linkedStaff, assignments, now)

  /**
   * Closing, resolving, or reopening any online defect is controlled per role by Admin
   * via the "Add to Job Card & Close Defects" permission in Roles Manager.
   */
  fun canUpdateDefect(
    defect: OnlineDefectRecord,
    actorUid: String,
    roleAccess: ResolvedRoleAccess,
    linkedStaff: StaffMember?
  ): Boolean = roleAccess.canManageDefectJobCard

  fun canDeleteDefect(roleAccess: ResolvedRoleAccess): Boolean = roleAccess.canManageDefects

  /**
   * Adding active online defects from a scheduled rake into the shed Job Card (archiving them
   * under Attended in Shed) is controlled per role by Admin in Roles Manager.
   */
  fun canArchiveToJobCard(roleAccess: ResolvedRoleAccess): Boolean =
    roleAccess.canManageDefectJobCard

  /**
   * Resolves the canonical [RakeCategory] for a defect, falling back to the matching
   * [RakeFormation] if the defect's stored category string is blank or legacy.
   */
  fun resolveRakeCategory(
    defect: OnlineDefectRecord,
    rakeCategoryById: Map<String, RakeCategory>
  ): RakeCategory {
    val raw = defect.rakeCategory.trim()
    if (raw.isNotBlank()) {
      RakeCategory.entries.firstOrNull {
        it.name.equals(raw, ignoreCase = true) ||
          it.label.equals(raw, ignoreCase = true) ||
          it.shortLabel.equals(raw, ignoreCase = true)
      }?.let { return it }
    }
    rakeCategoryById[defect.rakeId.trim()]?.let { return it }
    return RakeCategory.EMU_3PHASE_12CAR
  }

  fun filterByTimeWindow(
    defects: List<OnlineDefectRecord>,
    window: DefectTimeWindow,
    today: LocalDate = LocalDate.now()
  ): List<OnlineDefectRecord> {
    val days = window.days ?: return defects
    val cutoff = today.minusDays(days - 1L)
    return defects.filter { defect ->
      val parsed = runCatching { LocalDate.parse(defect.date.trim()) }.getOrNull()
      parsed != null && !parsed.isBefore(cutoff)
    }
  }

  /**
   * Aggregates reported defects per [RakeCategory] and detects recurrent maintenance hotspots
   * (same rake & coach reported >= 2 times) to power the defect frequency analytics dashboard.
   */
  fun buildFrequencyDashboard(
    defects: List<OnlineDefectRecord>,
    rakes: List<RakeFormation>,
    window: DefectTimeWindow = DefectTimeWindow.ALL_TIME,
    today: LocalDate = LocalDate.now()
  ): DefectFrequencyDashboardData {
    val rakeCategoryById = rakes.associate { it.id.trim() to it.categoryEnum }
    val fleetCountsByCategory = rakes.groupingBy { it.categoryEnum }.eachCount()
    val scopedDefects = filterByTimeWindow(defects, window, today)

    val total = scopedDefects.size
    val open = scopedDefects.count { it.isOpen }
    val resolved = total - open
    val critical = scopedDefects.count { it.severityEnum == DefectSeverity.NEED_SHED_ATTENTION }

    val groupedByCategory = scopedDefects.groupBy { resolveRakeCategory(it, rakeCategoryById) }

    val stats = RakeCategory.entries.map { category ->
      val items = groupedByCategory[category].orEmpty()
      val catTotal = items.size
      val catOpen = items.count { it.isOpen }
      val catResolved = catTotal - catOpen
      val catCritical = items.count { it.severityEnum == DefectSeverity.NEED_SHED_ATTENTION }
      val catMajor = items.count { it.severityEnum == DefectSeverity.TEMPORARILY_ATTENDED }
      val catMinor = items.count { it.severityEnum == DefectSeverity.ATTENDED }
      val fleetCount = fleetCountsByCategory[category] ?: 0
      val share = if (total > 0) ((catTotal * 100f) / total.toFloat()).roundToInt() else 0
      val perRake = if (fleetCount > 0) catTotal.toFloat() / fleetCount.toFloat() else 0f

      val topRakeGroup = items
        .filter { it.rakeName.isNotBlank() }
        .groupBy { it.rakeId.trim().ifBlank { it.rakeName.trim().uppercase() } }
        .values
        .maxWithOrNull(
          compareBy<List<OnlineDefectRecord>>(
            { it.size },
            { list -> list.count { it.isOpen } },
            { list -> list.count { it.severityEnum == DefectSeverity.NEED_SHED_ATTENTION } }
          )
        )

      val topCoachEntry = items
        .filter { it.coachNumber.isNotBlank() }
        .groupingBy { it.coachNumber.trim().uppercase() }
        .eachCount()
        .maxByOrNull { it.value }

      RakeTypeDefectStat(
        category = category,
        totalCount = catTotal,
        openCount = catOpen,
        resolvedCount = catResolved,
        criticalCount = catCritical,
        majorCount = catMajor,
        minorCount = catMinor,
        fleetCount = fleetCount,
        sharePercent = share,
        defectsPerRake = perRake,
        topRakeId = topRakeGroup?.firstOrNull()?.rakeId?.takeIf { it.isNotBlank() },
        topRakeName = topRakeGroup?.firstOrNull()?.rakeName?.takeIf { it.isNotBlank() },
        topRakeCount = topRakeGroup?.size ?: 0,
        topCoachNumber = topCoachEntry?.key,
        topCoachCount = topCoachEntry?.value ?: 0
      )
    }

    val highest = stats
      .filter { it.totalCount > 0 }
      .maxWithOrNull(
        compareBy<RakeTypeDefectStat>({ it.totalCount }, { it.openCount }, { it.criticalCount })
      )

    val hotspots = scopedDefects
      .filter { it.rakeName.isNotBlank() && it.coachNumber.isNotBlank() }
      .groupBy {
        val rakeKey = it.rakeId.trim().ifBlank { it.rakeName.trim().uppercase() }
        "$rakeKey::${it.coachNumber.trim().uppercase()}"
      }
      .values
      .filter { it.size >= 2 }
      .map { group ->
        val latest = group.maxWithOrNull(
          compareBy<OnlineDefectRecord>({ it.date }, { it.createdAt?.seconds ?: 0L })
        ) ?: group.first()
        RecurrentIssueHotspot(
          rakeId = latest.rakeId.trim(),
          rakeName = latest.rakeName.trim(),
          rakeCategory = resolveRakeCategory(latest, rakeCategoryById),
          coachNumber = latest.coachNumber.trim().uppercase(),
          totalCount = group.size,
          openCount = group.count { it.isOpen },
          criticalCount = group.count { it.severityEnum == DefectSeverity.NEED_SHED_ATTENTION },
          latestDate = latest.date.trim(),
          latestDescription = latest.defectDescription.trim()
        )
      }
      .sortedWith(
        compareByDescending<RecurrentIssueHotspot> { it.totalCount }
          .thenByDescending { it.openCount }
          .thenByDescending { it.criticalCount }
          .thenByDescending { it.latestDate }
      )
      .take(5)

    return DefectFrequencyDashboardData(
      totalDefects = total,
      openDefects = open,
      resolvedDefects = resolved,
      criticalDefects = critical,
      byRakeType = stats,
      highestFrequencyType = highest,
      recurrentHotspots = hotspots
    )
  }

  /**
   * Counts OPEN defects per coach number for [rakeId] so coaches with active issues
   * display live badges directly on the rake formation grid.
   */
  fun openDefectCountsByCoach(
    defects: List<OnlineDefectRecord>,
    rakeId: String
  ): Map<String, Int> {
    val cleanRakeId = rakeId.trim()
    if (cleanRakeId.isBlank()) return emptyMap()
    return defects
      .asSequence()
      .filter { it.isOpen && it.rakeId.trim() == cleanRakeId && it.coachNumber.isNotBlank() }
      .groupingBy { it.coachNumber.trim().uppercase() }
      .eachCount()
  }

  fun openDefectCountForRake(
    defects: List<OnlineDefectRecord>,
    rakeId: String
  ): Int {
    val cleanRakeId = rakeId.trim()
    if (cleanRakeId.isBlank()) return 0
    return defects.count { it.isOpen && it.rakeId.trim() == cleanRakeId }
  }

  /**
   * Returns all active (OPEN) online defects matching a scheduled rake by [rakeId]
   * (with case-insensitive [rakeName] fallback for legacy entries).
   */
  fun activeDefectsForRake(
    defects: List<OnlineDefectRecord>,
    rakeId: String,
    rakeName: String = ""
  ): List<OnlineDefectRecord> {
    val cleanId = rakeId.trim()
    val cleanName = rakeName.trim()
    if (cleanId.isBlank() && cleanName.isBlank()) return emptyList()
    return defects.filter { d ->
      d.isOpen && (
        (cleanId.isNotBlank() && d.rakeId.trim() == cleanId) ||
          (cleanName.isNotBlank() && d.rakeName.trim().equals(cleanName, ignoreCase = true))
        )
    }
  }

  /**
   * Returns defects already archived to Job Card ("Attended in Shed") for a rake on [scheduleDateIso].
   */
  fun attendedDefectsForRakeOnDate(
    defects: List<OnlineDefectRecord>,
    rakeId: String,
    rakeName: String,
    scheduleDateIso: String
  ): List<OnlineDefectRecord> {
    val cleanId = rakeId.trim()
    val cleanName = rakeName.trim()
    val cleanDate = scheduleDateIso.trim()
    if (cleanDate.isBlank() || (cleanId.isBlank() && cleanName.isBlank())) return emptyList()
    return defects.filter { d ->
      d.isArchivedInShed &&
        d.attendedScheduleDate.trim() == cleanDate &&
        (
          (cleanId.isNotBlank() && d.rakeId.trim() == cleanId) ||
            (cleanName.isNotBlank() && d.rakeName.trim().equals(cleanName, ignoreCase = true))
          )
    }
  }

  /**
   * Multi-token case-insensitive search across rake name, coach number, defect remark,
   * reporter, schedule date, and resolution notes so searching a rake surfaces both active
   * remarks and archived "Attended in Shed" remarks.
   */
  fun matchesSearchQuery(
    defect: OnlineDefectRecord,
    rawQuery: String
  ): Boolean {
    val tokens = rawQuery.trim().lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
    if (tokens.isEmpty()) return true
    val haystack = buildString {
      append(defect.rakeName).append(' ')
      append(defect.rakeId).append(' ')
      append(defect.rakeCategory).append(' ')
      append(defect.coachNumber).append(' ')
      append(defect.coachRole).append(' ')
      append(defect.defectDescription).append(' ')
      append(defect.reportedByName).append(' ')
      append(defect.resolvedByName).append(' ')
      append(defect.resolutionNotes).append(' ')
      append(defect.date).append(' ')
      append(defect.attendedScheduleDate).append(' ')
      append(defect.attendedJobCardSection).append(' ')
      append(defect.statusEnum.label).append(' ')
      append(defect.severityEnum.label)
    }.lowercase()
    return tokens.all { token -> haystack.contains(token) }
  }

  fun formatShareText(
    defects: List<OnlineDefectRecord>,
    headerTitle: String = "PPIO ONLINE DEFECTS"
  ): String {
    if (defects.isEmpty()) return "$headerTitle\nNo defects in current filter."
    return buildString {
      appendLine(headerTitle)
      val openCount = defects.count { it.isOpen }
      val attendedCount = defects.count { it.isArchivedInShed }
      val resolvedCount = defects.size - openCount - attendedCount
      appendLine(
        buildString {
          append("Total: ${defects.size} ($openCount Open, $resolvedCount Resolved")
          if (attendedCount > 0) append(", $attendedCount Attended in Shed")
          append(")")
        }
      )
      appendLine()
      defects.forEachIndexed { idx, d ->
        val posRole = if (d.coachPosition > 0L && d.coachRole.isNotBlank()) {
          " (${d.coachPosition}.${d.coachRole})"
        } else if (d.coachRole.isNotBlank()) {
          " (${d.coachRole})"
        } else {
          ""
        }
        val statusTag = when (d.statusEnum) {
          DefectStatus.OPEN -> "OPEN"
          DefectStatus.RESOLVED -> "RESOLVED"
          DefectStatus.ATTENDED_IN_SHED -> buildString {
            append("ATTENDED IN SHED")
            if (d.attendedScheduleDate.isNotBlank()) append(" · ${d.attendedScheduleDate}")
            d.attendedJobCardSectionEnum?.let { append(" · ${it.label}") }
          }
        }
        appendLine("${idx + 1}. [$statusTag | ${d.severityEnum.label.uppercase()}] ${d.rakeName} — Coach ${d.coachNumber}$posRole")
        appendLine("   Defect: ${d.defectDescription}")
        appendLine("   Logged: ${d.date} by ${d.reportedByName.ifBlank { "Depot Staff" }}")
        if (!d.isOpen && (d.resolvedByName.isNotBlank() || d.resolutionNotes.isNotBlank())) {
          val notePart = d.resolutionNotes.trim().takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
          val actionVerb = if (d.isArchivedInShed) "Added to Job Card by" else "Resolved by"
          appendLine("   $actionVerb: ${d.resolvedByName.ifBlank { "Depot Control" }}$notePart")
        }
      }
    }.trimEnd()
  }
}
