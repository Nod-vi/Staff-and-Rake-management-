package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.time.LocalDate
import kotlin.math.roundToInt

enum class DefectSeverity(val label: String) {
  MINOR("Minor"),
  MAJOR("Major"),
  CRITICAL("Critical");

  companion object {
    fun fromRaw(value: String?): DefectSeverity =
      entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: MINOR
  }
}

enum class DefectStatus(val label: String) {
  OPEN("Open"),
  RESOLVED("Resolved");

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
  SEVERITY("Severity"),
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
  val severity: String = DefectSeverity.MINOR.name,
  val status: String = DefectStatus.OPEN.name,
  val reportedByUid: String = "",
  val reportedByName: String = "",
  val reportedByRole: String = "",
  val resolvedByUid: String = "",
  val resolvedByName: String = "",
  val resolutionNotes: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
) {
  @get:Exclude
  val severityEnum: DefectSeverity get() = DefectSeverity.fromRaw(severity)

  @get:Exclude
  val statusEnum: DefectStatus get() = DefectStatus.fromRaw(status)

  @get:Exclude
  val isOpen: Boolean get() = statusEnum == DefectStatus.OPEN
}

object OnlineDefectEngine {

  /**
   * Station duty staff (linked StaffMember with stationDuty == true) and Shift Incharge & above
   * roles (or any role with EDIT_WITH_APPROVAL / FULL_CONTROL on DEFECTS) can log online defects.
   */
  fun canLogOnlineDefects(
    roleAccess: ResolvedRoleAccess,
    linkedStaff: StaffMember?
  ): Boolean = roleAccess.canLogDefects || (linkedStaff?.stationDuty == true)

  /**
   * Shift Incharge & above (FULL_CONTROL on DEFECTS) can resolve, reopen, or edit any defect.
   * Station duty staff can resolve/reopen defects they logged themselves.
   */
  fun canUpdateDefect(
    defect: OnlineDefectRecord,
    actorUid: String,
    roleAccess: ResolvedRoleAccess,
    linkedStaff: StaffMember?
  ): Boolean {
    if (roleAccess.canManageDefects) return true
    if (!canLogOnlineDefects(roleAccess, linkedStaff)) return false
    return actorUid.isNotBlank() && defect.reportedByUid == actorUid
  }

  fun canDeleteDefect(roleAccess: ResolvedRoleAccess): Boolean = roleAccess.canManageDefects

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
    val critical = scopedDefects.count { it.severityEnum == DefectSeverity.CRITICAL }

    val groupedByCategory = scopedDefects.groupBy { resolveRakeCategory(it, rakeCategoryById) }

    val stats = RakeCategory.entries.map { category ->
      val items = groupedByCategory[category].orEmpty()
      val catTotal = items.size
      val catOpen = items.count { it.isOpen }
      val catResolved = catTotal - catOpen
      val catCritical = items.count { it.severityEnum == DefectSeverity.CRITICAL }
      val catMajor = items.count { it.severityEnum == DefectSeverity.MAJOR }
      val catMinor = items.count { it.severityEnum == DefectSeverity.MINOR }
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
            { list -> list.count { it.severityEnum == DefectSeverity.CRITICAL } }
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
          criticalCount = group.count { it.severityEnum == DefectSeverity.CRITICAL },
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

  fun formatShareText(
    defects: List<OnlineDefectRecord>,
    headerTitle: String = "PPIO ONLINE DEFECTS"
  ): String {
    if (defects.isEmpty()) return "$headerTitle\nNo defects in current filter."
    return buildString {
      appendLine(headerTitle)
      appendLine("Total: ${defects.size} (${defects.count { it.isOpen }} Open, ${defects.count { !it.isOpen }} Resolved)")
      appendLine()
      defects.forEachIndexed { idx, d ->
        val posRole = if (d.coachPosition > 0L && d.coachRole.isNotBlank()) {
          " (${d.coachPosition}.${d.coachRole})"
        } else if (d.coachRole.isNotBlank()) {
          " (${d.coachRole})"
        } else {
          ""
        }
        val statusTag = if (d.isOpen) "OPEN" else "RESOLVED"
        appendLine("${idx + 1}. [${statusTag} | ${d.severityEnum.label.uppercase()}] ${d.rakeName} — Coach ${d.coachNumber}$posRole")
        appendLine("   Defect: ${d.defectDescription}")
        appendLine("   Logged: ${d.date} by ${d.reportedByName.ifBlank { "Depot Staff" }}")
        if (!d.isOpen && (d.resolvedByName.isNotBlank() || d.resolutionNotes.isNotBlank())) {
          val notePart = d.resolutionNotes.trim().takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
          appendLine("   Resolved by: ${d.resolvedByName.ifBlank { "Depot Control" }}$notePart")
        }
      }
    }.trimEnd()
  }
}
