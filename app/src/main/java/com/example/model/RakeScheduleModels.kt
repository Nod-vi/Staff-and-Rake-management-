package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class MaintenanceRoad(
  val label: String,
  val shortLabel: String,
  val isExtension: Boolean = false,
  val standardPitCoaches: Int = RakeScheduleEngine.STANDARD_PIT_COACHES_PER_ROAD
) {
  ROAD_1("Road 1", "R1"),
  ROAD_2("Road 2", "R2"),
  ROAD_3("Road 3", "R3"),
  ROAD_4("Road Ext", "Ext", isExtension = true);

  companion object {
    val primaryRoads: List<MaintenanceRoad> = listOf(ROAD_1, ROAD_2, ROAD_3)

    fun fromKey(raw: String?): MaintenanceRoad? {
      val clean = raw?.trim().orEmpty()
      if (clean.isEmpty()) return null
      val upper = clean.uppercase()
      if (upper in setOf("ROAD_EXT", "ROAD_1_EXT", "ROAD_2_EXT", "ROAD_3_EXT", "EXT_1", "EXT_2", "EXT_3", "EXTENSION", "EXT", "ROAD 4", "R4")) {
        return ROAD_4
      }
      return entries.firstOrNull {
        it.name.equals(clean, ignoreCase = true) ||
          it.label.equals(clean, ignoreCase = true) ||
          it.shortLabel.equals(clean, ignoreCase = true)
      }
    }

    fun inferExtensionTargetFromKey(rawKey: String?): MaintenanceRoad? = when (rawKey?.trim()?.uppercase()) {
      "ROAD_1_EXT", "EXT_1", "R1_EXT", "R1 EXT", "ROAD 1 EXT" -> ROAD_1
      "ROAD_2_EXT", "EXT_2", "R2_EXT", "R2 EXT", "ROAD 2 EXT" -> ROAD_2
      "ROAD_3_EXT", "EXT_3", "R3_EXT", "R3 EXT", "ROAD 3 EXT" -> ROAD_3
      else -> null
    }

    fun normalizeExtensionTarget(raw: String?): MaintenanceRoad {
      val parsed = fromKey(raw) ?: inferExtensionTargetFromKey(raw)
      return if (parsed != null && !parsed.isExtension) parsed else ROAD_1
    }

    /**
     * Orders roads in shed display sequence so an assigned extension road appears
     * immediately after the primary road (Road 1, Road 2, or Road 3) it extends.
     */
    fun orderedForDisplay(roads: Map<MaintenanceRoad, RoadScheduleEntry>): List<MaintenanceRoad> {
      val extEntry = roads[ROAD_4]?.takeIf { it.rakeId.isNotBlank() }
      val extParent = extEntry?.extensionOfRoad
      return buildList {
        primaryRoads.forEach { primary ->
          add(primary)
          if (extEntry != null && extParent == primary) {
            add(ROAD_4)
          }
        }
        if (extEntry == null) {
          add(ROAD_4)
        }
      }
    }
  }
}

enum class ScheduleGranularity(
  val label: String,
  val shortLabel: String
) {
  BASIC_UNIT_WISE("Basic Unit Wise", "Unit Wise"),
  COACH_WISE("Coach Wise", "Coach Wise");

  companion object {
    fun fromRaw(raw: String?): ScheduleGranularity =
      entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: BASIC_UNIT_WISE
  }
}

enum class RakeScheduleType(
  val code: String,
  val boardLabel: String,
  val fullLabel: String
) {
  NONE("None", "—", "No Schedule"),
  TRIP("Trip", "Trip", "Trip Schedule"),
  IA("IA", "IA", "IA Schedule"),
  IC("IC", "IC", "IC Schedule"),
  IC2("IC₂", "IC₂", "IC₂ Schedule"),
  BRAKE_SCHEDULE("BRAKE SCHEDULE", "BRAKE SCHEDULE", "Brake Schedule"),
  POH("POH", "POH", "POH Schedule"),
  APOH("A/POH", "A/POH", "A/POH Schedule"),
  SPECIAL_ATTENTION("Special attention", "Special attention", "Special Attention"),
  WEEKLY("Weekly", "Weekly", "Weekly Schedule"),
  MONTHLY("Monthly", "Monthly", "Monthly Schedule"),
  QUARTERLY("Quarterly", "Quarterly", "Quarterly Schedule"),
  NINTH_MONTHLY("NINE-MONTHLY", "NINE-MONTHLY", "Nine-Monthly Schedule");

  val shareSheetLabel: String
    get() = when (this) {
      WEEKLY -> "Weekly Sch"
      MONTHLY -> "Monthly Sch"
      QUARTERLY -> "Quarterly Sch"
      NINTH_MONTHLY -> "NINE-MONTHLY"
      else -> boardLabel
    }

  companion object {
    val emuMemuOptions: List<RakeScheduleType> = listOf(
      TRIP, IA, IC, IC2, BRAKE_SCHEDULE, APOH, SPECIAL_ATTENTION
    )
    val vandeBharatOptions: List<RakeScheduleType> = listOf(
      WEEKLY, MONTHLY, QUARTERLY, NINTH_MONTHLY
    )
    val activeOptions: List<RakeScheduleType> = listOf(
      TRIP, IA, IC, IC2, BRAKE_SCHEDULE, APOH, SPECIAL_ATTENTION, WEEKLY, MONTHLY, QUARTERLY, NINTH_MONTHLY
    )

    fun fromRaw(raw: String?): RakeScheduleType = when (raw?.trim()?.uppercase()) {
      "TRIP", "TI" -> TRIP
      "IA" -> IA
      "IC" -> IC
      "IC2", "IC₂", "IC-2", "IC 2" -> IC2
      "BRAKE_SCHEDULE", "BRAKE SCHEDULE", "BRAKE-SCHEDULE", "BRAKE SCH", "BRAKE" -> BRAKE_SCHEDULE
      "POH", "POH SCH" -> POH
      "APOH", "A/POH", "A-POH", "A POH", "A/POH SCH" -> APOH
      "SPECIAL_ATTENTION", "SPECIAL ATTENTION", "SPECIALATTENTION",
      "SPL ATTENTION", "SPL_ATTENTION", "SPL ATTN" -> SPECIAL_ATTENTION
      "WEEKLY", "WEEKLY SCH" -> WEEKLY
      "MONTHLY", "MONTHLY SCH" -> MONTHLY
      "QUARTERLY", "QUARTERLY SCH" -> QUARTERLY
      "NINTH_MONTHLY", "NINE-MONTHLY", "NINE MONTHLY", "NINE_MONTHLY", "NINE-MONTHLY SCH",
      "9TH_MONTHLY", "9TH MONTHLY", "9TH MONTHLY SCH",
      "9 MONTHLY", "9M" -> NINTH_MONTHLY
      else -> NONE
    }
  }
}

data class RakeLastMaintenanceDates(
  val lastIaDate: String = "",
  val lastIcDate: String = "",
  val lastPohDate: String = "",
  val lastMonthlyDate: String = "",
  val lastQuarterlyDate: String = "",
  val lastNinthMonthlyDate: String = "",
  val lastSs1Date: String = ""
) {
  val hasAnyDate: Boolean
    get() = lastIaDate.isNotBlank() ||
      lastIcDate.isNotBlank() ||
      lastPohDate.isNotBlank() ||
      lastMonthlyDate.isNotBlank() ||
      lastQuarterlyDate.isNotBlank() ||
      lastNinthMonthlyDate.isNotBlank() ||
      lastSs1Date.isNotBlank()
}

data class ScheduleTargetItem(
  val key: String,
  val title: String,
  val subtitle: String,
  val boardExpression: String,
  val coaches: List<RakeCoach>
)

@Keep
@IgnoreExtraProperties
data class RoadScheduleEntry(
  val road: String = MaintenanceRoad.ROAD_1.name,
  val rakeId: String = "",
  val rakeName: String = "",
  val rakeCategory: String = RakeCategory.EMU_3PHASE_12CAR.name,
  val coachCount: Long = 0L,
  val granularity: String = ScheduleGranularity.BASIC_UNIT_WISE.name,
  val itemSchedules: Map<String, String> = emptyMap(),
  val itemLabels: Map<String, String> = emptyMap(),
  val remarks: String = "",
  val startEnd: String = "",
  val finishEnd: String = "",
  val extensionOf: String = ""
) {
  @get:Exclude
  val roadEnum: MaintenanceRoad get() = MaintenanceRoad.fromKey(road) ?: MaintenanceRoad.ROAD_1

  @get:Exclude
  val extensionOfRoad: MaintenanceRoad
    get() = MaintenanceRoad.normalizeExtensionTarget(extensionOf)

  @get:Exclude
  val categoryEnum: RakeCategory get() = RakeCategory.fromRaw(rakeCategory)

  @get:Exclude
  val granularityEnum: ScheduleGranularity get() = ScheduleGranularity.fromRaw(granularity)

  @get:Exclude
  val scheduledItemCount: Int
    get() = itemSchedules.values.count { RakeScheduleType.fromRaw(it) != RakeScheduleType.NONE }

  @get:Exclude
  val directionLabel: String
    get() {
      val s = startEnd.trim()
      val f = finishEnd.trim()
      return when {
        s.isNotBlank() && f.isNotBlank() -> "$s ⇄ $f"
        s.isNotBlank() -> s
        f.isNotBlank() -> f
        else -> ""
      }
    }

  fun displayLabel(roadKey: MaintenanceRoad = roadEnum): String =
    if (roadKey.isExtension) "${extensionOfRoad.label} Ext" else roadKey.label

  fun displayShortLabel(roadKey: MaintenanceRoad = roadEnum): String =
    if (roadKey.isExtension) "${extensionOfRoad.shortLabel} Ext" else roadKey.shortLabel

  fun toFirestoreMap(roadKey: MaintenanceRoad): Map<String, Any> {
    val cleanSchedules = itemSchedules.entries
      .asSequence()
      .filter { (k, v) -> k.isNotBlank() && RakeScheduleType.fromRaw(v) != RakeScheduleType.NONE }
      .take(RakeScheduleEngine.MAX_COACHES_PER_RAKE)
      .associate { (k, v) -> k.trim().take(24) to RakeScheduleType.fromRaw(v).name }
    val cleanLabels = itemLabels.entries
      .asSequence()
      .filter { (k, v) -> k.isNotBlank() && v.isNotBlank() }
      .take(RakeScheduleEngine.MAX_COACHES_PER_RAKE)
      .associate { (k, v) -> k.trim().take(24) to v.trim().take(80) }
    val resolvedCategory = categoryEnum
    val resolvedGranularity = RakeScheduleEngine.granularityFor(resolvedCategory)
    return buildMap {
      put("road", roadKey.name)
      put("rakeId", rakeId.trim().take(128))
      put("rakeName", rakeName.trim().take(80))
      put("rakeCategory", resolvedCategory.name)
      put("coachCount", coachCount.coerceIn(1L, RakeScheduleEngine.MAX_COACHES_PER_RAKE.toLong()))
      put("granularity", resolvedGranularity.name)
      put("itemSchedules", cleanSchedules)
      put("itemLabels", cleanLabels)
      put("remarks", remarks.trim().take(200))
      val cleanStart = startEnd.trim().take(20)
      val cleanFinish = finishEnd.trim().take(20)
      if (cleanStart.isNotEmpty()) put("startEnd", cleanStart)
      if (cleanFinish.isNotEmpty()) put("finishEnd", cleanFinish)
      if (roadKey.isExtension) {
        put("extensionOf", extensionOfRoad.name)
      }
    }
  }
}

@Keep
@IgnoreExtraProperties
data class DailyRakeScheduleRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val date: String = "",
  val roads: Map<String, RoadScheduleEntry> = emptyMap(),
  val remarks: String = "",
  val updatedByUid: String = "",
  val updatedByName: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
) {
  @get:Exclude
  val assignedRoadCount: Int
    get() = MaintenanceRoad.entries.count { road ->
      roads[road.name]?.rakeId?.isNotBlank() == true
    }

  @get:Exclude
  val assignedPrimaryRoadCount: Int
    get() = MaintenanceRoad.primaryRoads.count { road ->
      roads[road.name]?.rakeId?.isNotBlank() == true
    }

  @get:Exclude
  val hasExtensionRoad: Boolean
    get() = roads[MaintenanceRoad.ROAD_4.name]?.rakeId?.isNotBlank() == true

  @get:Exclude
  val roadCountSummary: String
    get() = if (hasExtensionRoad) "$assignedPrimaryRoadCount/3+Ext" else "$assignedPrimaryRoadCount/3"

  @get:Exclude
  val totalCoachesOccupied: Int
    get() = MaintenanceRoad.entries.sumOf { road ->
      roads[road.name]?.takeIf { it.rakeId.isNotBlank() }?.coachCount?.toInt() ?: 0
    }

  @get:Exclude
  val totalScheduledItems: Int
    get() = MaintenanceRoad.entries.sumOf { road ->
      roads[road.name]?.scheduledItemCount ?: 0
    }
}

@Keep
@IgnoreExtraProperties
data class RakeScheduleApprovalRequest(
  @DocumentId val id: String = "",
  val depotId: String = "ppio_main",
  val scheduleDate: String = "",
  val status: String = DutyDraftStatus.PENDING.name,
  val roads: Map<String, RoadScheduleEntry> = emptyMap(),
  val remarks: String = "",
  val submittedByUid: String = "",
  val submittedByName: String = "",
  val reviewedByUid: String = "",
  val reviewedByName: String = "",
  val reviewNotes: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
) {
  @get:Exclude val statusEnum: DutyDraftStatus get() = DutyDraftStatus.fromRaw(status)

  @get:Exclude
  val assignedRoadCount: Int
    get() = MaintenanceRoad.entries.count { road ->
      roads[road.name]?.rakeId?.isNotBlank() == true
    }

  @get:Exclude
  val assignedPrimaryRoadCount: Int
    get() = MaintenanceRoad.primaryRoads.count { road ->
      roads[road.name]?.rakeId?.isNotBlank() == true
    }

  @get:Exclude
  val hasExtensionRoad: Boolean
    get() = roads[MaintenanceRoad.ROAD_4.name]?.rakeId?.isNotBlank() == true

  @get:Exclude
  val roadCountSummary: String
    get() = if (hasExtensionRoad) "$assignedPrimaryRoadCount/3+Ext" else "$assignedPrimaryRoadCount/3"

  @get:Exclude
  val totalScheduledItems: Int
    get() = MaintenanceRoad.entries.sumOf { road ->
      roads[road.name]?.scheduledItemCount ?: 0
    }
}

object RakeScheduleEngine {

  const val STANDARD_PIT_COACHES_PER_ROAD = 12
  const val MAX_COACHES_PER_RAKE = 24
  const val TOTAL_STANDARD_PIT_CAPACITY = STANDARD_PIT_COACHES_PER_ROAD * 3

  private val shareDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy (EEEE)")
  private val maintenanceDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy")

  fun documentId(date: LocalDate): String = date.toString()

  fun normalizeIsoDate(raw: String?): String {
    val clean = raw?.trim()?.take(10).orEmpty()
    if (clean.length != 10) return ""
    return runCatching { LocalDate.parse(clean).toString() }.getOrDefault("")
  }

  fun maxIsoDate(first: String, second: String): String {
    val a = normalizeIsoDate(first)
    val b = normalizeIsoDate(second)
    return when {
      a.isBlank() -> b
      b.isBlank() -> a
      b > a -> b
      else -> a
    }
  }

  fun formatMaintenanceDate(isoDate: String): String {
    val clean = normalizeIsoDate(isoDate)
    if (clean.isBlank()) return ""
    return runCatching { LocalDate.parse(clean).format(maintenanceDateFormatter) }.getOrDefault(clean)
  }

  private class MutableMaintenanceDates(
    var ia: String = "",
    var ic: String = "",
    var poh: String = "",
    var monthly: String = "",
    var quarterly: String = "",
    var ninthMonthly: String = ""
  ) {
    fun mergeType(type: RakeScheduleType, normalizedDate: String) {
      if (normalizedDate.isBlank()) return
      when (type) {
        RakeScheduleType.IA -> if (ia.isBlank() || normalizedDate > ia) ia = normalizedDate
        RakeScheduleType.IC, RakeScheduleType.IC2 -> if (ic.isBlank() || normalizedDate > ic) ic = normalizedDate
        RakeScheduleType.POH -> if (poh.isBlank() || normalizedDate > poh) poh = normalizedDate
        RakeScheduleType.MONTHLY -> if (monthly.isBlank() || normalizedDate > monthly) monthly = normalizedDate
        RakeScheduleType.QUARTERLY -> if (quarterly.isBlank() || normalizedDate > quarterly) quarterly = normalizedDate
        RakeScheduleType.NINTH_MONTHLY -> if (ninthMonthly.isBlank() || normalizedDate > ninthMonthly) ninthMonthly = normalizedDate
        else -> Unit
      }
    }
  }

  private fun maxNormalizedIso(first: String, second: String): String = when {
    first.isBlank() -> second
    second.isBlank() -> first
    second > first -> second
    else -> first
  }

  /**
   * Single-pass O(schedules + rakes) computation of latest maintenance done dates for all [rakes].
   * Parses each schedule document date once and safely ignores any malformed schedule record.
   * Keyed by `rake.id.ifBlank { rake.rakeName }`.
   */
  fun computeAllLastMaintenanceDates(
    rakes: List<RakeFormation>,
    schedules: List<DailyRakeScheduleRecord>
  ): Map<String, RakeLastMaintenanceDates> {
    if (rakes.isEmpty()) return emptyMap()
    val byId = HashMap<String, MutableMaintenanceDates>()
    val byNameLower = HashMap<String, MutableMaintenanceDates>()

    schedules.forEach { record ->
      runCatching {
        val schedDate = normalizeIsoDate(record.date.ifBlank { record.id })
        if (schedDate.isBlank()) return@runCatching
        record.roads.values.forEach { entry ->
          val entryId = entry.rakeId.trim()
          val entryNameLower = entry.rakeName.trim().lowercase()
          if (entryId.isBlank() && entryNameLower.isBlank()) return@forEach
          val idAcc = if (entryId.isNotBlank()) byId.getOrPut(entryId) { MutableMaintenanceDates() } else null
          val nameAcc = if (entryNameLower.isNotBlank()) byNameLower.getOrPut(entryNameLower) { MutableMaintenanceDates() } else null
          entry.itemSchedules.values.forEach { rawType ->
            val parsedType = RakeScheduleType.fromRaw(rawType)
            if (parsedType != RakeScheduleType.NONE) {
              idAcc?.mergeType(parsedType, schedDate)
              nameAcc?.mergeType(parsedType, schedDate)
            }
          }
        }
      }
    }

    val result = LinkedHashMap<String, RakeLastMaintenanceDates>(rakes.size)
    rakes.forEach { rake ->
      val key = rake.id.ifBlank { rake.rakeName }
      val targetId = rake.id.trim()
      val targetNameLower = rake.rakeName.trim().lowercase()
      val idAcc = if (targetId.isNotBlank()) byId[targetId] else null
      val nameAcc = if (targetNameLower.isNotBlank()) byNameLower[targetNameLower] else null

      val bestIa = maxNormalizedIso(
        normalizeIsoDate(rake.lastIaDate),
        maxNormalizedIso(idAcc?.ia.orEmpty(), nameAcc?.ia.orEmpty())
      )
      val bestIc = maxNormalizedIso(
        normalizeIsoDate(rake.lastIcDate),
        maxNormalizedIso(idAcc?.ic.orEmpty(), nameAcc?.ic.orEmpty())
      )
      val bestPoh = maxNormalizedIso(
        normalizeIsoDate(rake.lastPohDate),
        maxNormalizedIso(idAcc?.poh.orEmpty(), nameAcc?.poh.orEmpty())
      )
      val bestMonthly = maxNormalizedIso(
        normalizeIsoDate(rake.lastMonthlyDate),
        maxNormalizedIso(idAcc?.monthly.orEmpty(), nameAcc?.monthly.orEmpty())
      )
      val bestQuarterly = maxNormalizedIso(
        normalizeIsoDate(rake.lastQuarterlyDate),
        maxNormalizedIso(idAcc?.quarterly.orEmpty(), nameAcc?.quarterly.orEmpty())
      )
      val bestNinthMonthly = maxNormalizedIso(
        normalizeIsoDate(rake.lastNinthMonthlyDate),
        maxNormalizedIso(idAcc?.ninthMonthly.orEmpty(), nameAcc?.ninthMonthly.orEmpty())
      )
      val bestSs1 = normalizeIsoDate(rake.lastSs1Date)

      result[key] = RakeLastMaintenanceDates(
        lastIaDate = bestIa,
        lastIcDate = bestIc,
        lastPohDate = bestPoh,
        lastMonthlyDate = bestMonthly,
        lastQuarterlyDate = bestQuarterly,
        lastNinthMonthlyDate = bestNinthMonthly,
        lastSs1Date = bestSs1
      )
    }
    return result
  }

  /**
   * Computes the latest maintenance done dates for [rake] by combining all saved daily rake
   * maintenance schedule records with any baseline/manual dates saved on [rake]:
   * - EMU/MEMU/BHEL/Spare: IA, IC (including IC₂), POH
   * - Vande Bharat: Monthly, Quarterly, 9th Monthly, and SS1
   */
  fun computeLastMaintenanceDates(
    rake: RakeFormation,
    schedules: List<DailyRakeScheduleRecord>
  ): RakeLastMaintenanceDates {
    val key = rake.id.ifBlank { rake.rakeName }
    return computeAllLastMaintenanceDates(listOf(rake), schedules)[key]
      ?: RakeLastMaintenanceDates()
  }

  /**
   * Conventional EMU rakes are scheduled coach-wise.
   * All other rakes (3-Phase EMU, 3-Phase MEMU, BHEL MEMU, Vande Bharat, Spare Unit)
   * are scheduled basic-unit-wise where each entire basic unit gets a single schedule type.
   */
  fun granularityFor(category: RakeCategory): ScheduleGranularity = when (category) {
    RakeCategory.EMU_CONV_9CAR -> ScheduleGranularity.COACH_WISE
    RakeCategory.EMU_3PHASE_12CAR,
    RakeCategory.MEMU_3PHASE_12CAR,
    RakeCategory.MEMU_BHEL,
    RakeCategory.VANDE_BHARAT,
    RakeCategory.SPARE_UNIT -> ScheduleGranularity.BASIC_UNIT_WISE
  }

  /**
   * Schedule types applicable to each rake category:
   * - EMU, MEMU, BHEL, Spare Unit: Trip, IA, IC, IC₂, BRAKE SCHEDULE, A/POH, Special attention
   * - Vande Bharat: Weekly, Monthly, Quarterly, NINE-MONTHLY
   */
  fun scheduleOptionsFor(category: RakeCategory): List<RakeScheduleType> = when (category) {
    RakeCategory.VANDE_BHARAT -> RakeScheduleType.vandeBharatOptions
    RakeCategory.EMU_3PHASE_12CAR,
    RakeCategory.EMU_CONV_9CAR,
    RakeCategory.MEMU_3PHASE_12CAR,
    RakeCategory.MEMU_BHEL,
    RakeCategory.SPARE_UNIT -> RakeScheduleType.emuMemuOptions
  }

  /**
   * Past dates (before [today]) are strictly locked so no user other than Admin
   * can edit, clear, reassign roads, or delete saved Today's Schedule data.
   */
  fun isPastDateLocked(
    date: LocalDate,
    role: UserRole,
    today: LocalDate = LocalDate.now()
  ): Boolean = date.isBefore(today) && role != UserRole.ADMIN

  fun canEditScheduleForDate(
    date: LocalDate,
    roleAccess: ResolvedRoleAccess,
    today: LocalDate = LocalDate.now()
  ): Boolean = roleAccess.canEditRakes && !isPastDateLocked(date, roleAccess.role, today)

  /**
   * ShiftIncharge, SSE, and Admin can reassign or swap road numbers of already-scheduled rakes
   * when morning pit placement changes from the previous day's plan.
   */
  fun canChangeScheduleRoads(role: UserRole): Boolean =
    role == UserRole.SHIFT_INCHARGE || role == UserRole.SSE || role == UserRole.ADMIN

  fun canChangeScheduleRoadsForDate(
    date: LocalDate,
    role: UserRole,
    today: LocalDate = LocalDate.now()
  ): Boolean = canChangeScheduleRoads(role) && !isPastDateLocked(date, role, today)

  /**
   * Moves the scheduled rake from [fromRoad] to [toRoad].
   * If [toRoad] already has a scheduled rake, the two rakes swap road numbers while preserving
   * all unit/coach schedules, labels, and road remarks intact.
   * Extension road assignment (`extensionOf`) is normalized cleanly when moving into or out of [MaintenanceRoad.ROAD_4].
   */
  fun moveOrSwapRoad(
    roads: Map<MaintenanceRoad, RoadScheduleEntry>,
    fromRoad: MaintenanceRoad,
    toRoad: MaintenanceRoad
  ): Map<MaintenanceRoad, RoadScheduleEntry> {
    if (fromRoad == toRoad) return roads
    val source = roads[fromRoad]?.takeIf { it.rakeId.isNotBlank() } ?: return roads
    val target = roads[toRoad]?.takeIf { it.rakeId.isNotBlank() }
    val updated = LinkedHashMap<MaintenanceRoad, RoadScheduleEntry>(roads)

    val toExtensionOf = if (toRoad.isExtension) {
      when {
        target != null -> target.extensionOfRoad.name
        source.extensionOf.isNotBlank() -> source.extensionOfRoad.name
        !fromRoad.isExtension -> fromRoad.name
        else -> MaintenanceRoad.ROAD_1.name
      }
    } else {
      ""
    }
    updated[toRoad] = source.copy(road = toRoad.name, extensionOf = toExtensionOf)

    if (target != null) {
      val fromExtensionOf = if (fromRoad.isExtension) {
        source.extensionOfRoad.name
      } else {
        ""
      }
      updated[fromRoad] = target.copy(road = fromRoad.name, extensionOf = fromExtensionOf)
    } else {
      updated.remove(fromRoad)
    }
    return updated
  }

  /**
   * Standard basic unit size per rake family:
   * - 3-Phase EMU: 3-car basic units (DTC/NDTC + MC + TC -> 4 units in 12-car)
   * - 3-Phase MEMU / BHEL MEMU: 4-car basic units (DMC + TC1 + TC2 + TC3 -> 3 units in 12-car)
   * - Vande Bharat: 4-car basic units (4 units in 16-car, 5 units in 20-car)
   * - Spare Unit: 1 single basic unit
   * - Conventional EMU: 1 coach per target (coach-wise)
   */
  fun basicUnitSizeFor(category: RakeCategory): Int = when (category) {
    RakeCategory.EMU_CONV_9CAR -> 1
    RakeCategory.EMU_3PHASE_12CAR -> 3
    RakeCategory.MEMU_3PHASE_12CAR,
    RakeCategory.MEMU_BHEL,
    RakeCategory.VANDE_BHARAT -> 4
    RakeCategory.SPARE_UNIT -> 4
  }

  /**
   * Complete rakes (1..24 coaches) can be scheduled on Road 1, Road 2, or Road 3.
   */
  fun isEligibleForRoad(rake: RakeFormation): Boolean =
    rake.id.isNotBlank() && rake.carCount in 1..MAX_COACHES_PER_RAKE

  /**
   * Returns complete rakes not already assigned to another road.
   * Keeps the rake currently selected for [road] visible so the picker can highlight it.
   */
  fun availableRakesForRoad(
    road: MaintenanceRoad,
    allRakes: List<RakeFormation>,
    currentRoadSelections: Map<MaintenanceRoad, RoadScheduleEntry>
  ): List<RakeFormation> {
    val selectedElsewhere = currentRoadSelections.entries
      .asSequence()
      .filter { (key, entry) -> key != road && entry.rakeId.isNotBlank() }
      .map { it.value.rakeId.trim() }
      .toSet()

    return allRakes
      .asSequence()
      .filter { isEligibleForRoad(it) }
      .filter { rake -> !selectedElsewhere.contains(rake.id.trim()) }
      .sortedWith(compareBy<RakeFormation>({ it.sortOrder }, { it.rakeName.uppercase() }))
      .toList()
  }

  /**
   * Builds either individual coach schedule targets (Conventional EMU)
   * or grouped Basic Unit targets (3-Phase EMU, 3-Phase MEMU, BHEL MEMU, Vande Bharat, Spare Unit).
   * Each target carries a whiteboard-ready [ScheduleTargetItem.boardExpression] such as
   * `218091 + 101 + 102 + 103` (basic unit) or `109049B` (single coach).
   */
  fun buildTargets(rake: RakeFormation): List<ScheduleTargetItem> {
    val sorted = rake.sortedCoaches.take(MAX_COACHES_PER_RAKE)
    if (sorted.isEmpty()) return emptyList()

    val category = rake.categoryEnum
    val granularity = granularityFor(category)

    if (granularity == ScheduleGranularity.COACH_WISE) {
      return sorted.map { coach ->
        val altSuffix = coach.altNumber.trim().takeIf { it.isNotBlank() }?.let { "($it)" }.orEmpty()
        val endSuffix = coach.endTag.trim().takeIf { it.isNotBlank() }?.let { " [$it]" }.orEmpty()
        val coachNum = coach.coachNumber.trim().ifBlank { "C${coach.position}" }
        val boardExpr = "$coachNum$altSuffix"
        ScheduleTargetItem(
          key = "C_${coach.position}",
          title = "#${coach.position} · ${coach.coachRoleEnum.code} $boardExpr",
          subtitle = "${coach.coachRoleEnum.label}$endSuffix",
          boardExpression = boardExpr,
          coaches = listOf(coach)
        )
      }
    }

    val unitSize = if (category == RakeCategory.SPARE_UNIT) {
      sorted.size.coerceAtLeast(1)
    } else {
      basicUnitSizeFor(category)
    }

    return sorted.chunked(unitSize).mapIndexed { idx, chunk ->
      val unitNumber = idx + 1
      val firstPos = chunk.first().position
      val lastPos = chunk.last().position
      val boardExpr = chunk.joinToString(" + ") { coach ->
        val num = coach.coachNumber.trim().ifBlank { "${coach.coachRoleEnum.code}${coach.position}" }
        val alt = coach.altNumber.trim()
        if (alt.isNotBlank()) "$num($alt)" else num
      }
      ScheduleTargetItem(
        key = "U_$unitNumber",
        title = "Basic Unit $unitNumber",
        subtitle = "Coaches $firstPos–$lastPos · ${chunk.size}-Car Unit",
        boardExpression = boardExpr,
        coaches = chunk
      )
    }
  }

  /**
   * Builds a clean entry for a complete rake placed on [road], storing whiteboard-ready labels
   * (`218091 + 101 + 102 + 103` for Basic Units, or `109049B` for Conv EMU coaches).
   */
  fun createEntryForRake(
    road: MaintenanceRoad,
    rake: RakeFormation,
    existingSchedules: Map<String, String> = emptyMap(),
    remarks: String = "",
    startEnd: String = rake.startEnd,
    finishEnd: String = rake.finishEnd,
    extensionOf: String = ""
  ): RoadScheduleEntry {
    val targets = buildTargets(rake)
    val allowedKeys = targets.map { it.key }.toSet()
    val allowedTypes = scheduleOptionsFor(rake.categoryEnum).toSet()
    val cleanSchedules = existingSchedules.entries
      .filter { (k, v) ->
        val parsed = RakeScheduleType.fromRaw(v)
        allowedKeys.contains(k) && parsed != RakeScheduleType.NONE && allowedTypes.contains(parsed)
      }
      .associate { (k, v) -> k to RakeScheduleType.fromRaw(v).name }
    val labels = targets.associate { it.key to it.boardExpression.take(80) }
    val category = rake.categoryEnum
    val cleanExtensionOf = if (road.isExtension) {
      MaintenanceRoad.normalizeExtensionTarget(extensionOf).name
    } else {
      ""
    }
    return RoadScheduleEntry(
      road = road.name,
      rakeId = rake.id.trim(),
      rakeName = rake.rakeName.trim(),
      rakeCategory = category.name,
      coachCount = rake.carCount.coerceIn(1, MAX_COACHES_PER_RAKE).toLong(),
      granularity = granularityFor(category).name,
      itemSchedules = cleanSchedules,
      itemLabels = labels,
      remarks = remarks.trim().take(200),
      startEnd = startEnd.trim().take(20),
      finishEnd = finishEnd.trim().take(20),
      extensionOf = cleanExtensionOf
    )
  }

  /**
   * Validates, deduplicates complete rakes across Road 1 / Road 2 / Road 3 / Road Extension,
   * and guarantees Basic-Unit-Wise vs Coach-Wise granularity parity before persistence.
   */
  fun sanitizeAndDeduplicate(
    rawRoads: Map<MaintenanceRoad, RoadScheduleEntry>,
    allRakes: List<RakeFormation>
  ): Map<String, RoadScheduleEntry> {
    val rakesById = allRakes.associateBy { it.id.trim() }
    val usedRakeIds = LinkedHashSet<String>()
    val cleanRoads = LinkedHashMap<String, RoadScheduleEntry>()

    MaintenanceRoad.entries.forEach { road ->
      val raw = rawRoads[road] ?: return@forEach
      val rakeId = raw.rakeId.trim()
      if (rakeId.isBlank()) return@forEach
      if (!usedRakeIds.add(rakeId)) return@forEach

      val normalizedExtensionOf = if (road.isExtension) {
        MaintenanceRoad.normalizeExtensionTarget(raw.extensionOf).name
      } else {
        ""
      }

      val liveRake = rakesById[rakeId]
      if (liveRake != null) {
        if (!isEligibleForRoad(liveRake)) return@forEach
        cleanRoads[road.name] = createEntryForRake(
          road = road,
          rake = liveRake,
          existingSchedules = raw.itemSchedules,
          remarks = raw.remarks,
          startEnd = raw.startEnd,
          finishEnd = raw.finishEnd,
          extensionOf = normalizedExtensionOf
        )
      } else {
        val coachCount = raw.coachCount.toInt()
        if (coachCount !in 1..MAX_COACHES_PER_RAKE || raw.rakeName.isBlank()) return@forEach
        val category = raw.categoryEnum
        val granularity = granularityFor(category)
        val allowedTypes = scheduleOptionsFor(category).toSet()
        val cleanSchedules = raw.itemSchedules.entries
          .asSequence()
          .filter { (k, v) ->
            val parsed = RakeScheduleType.fromRaw(v)
            k.isNotBlank() && parsed != RakeScheduleType.NONE && allowedTypes.contains(parsed)
          }
          .take(MAX_COACHES_PER_RAKE)
          .associate { (k, v) -> k.trim().take(24) to RakeScheduleType.fromRaw(v).name }
        val cleanLabels = raw.itemLabels.entries
          .asSequence()
          .filter { (k, v) -> k.isNotBlank() && v.isNotBlank() }
          .take(MAX_COACHES_PER_RAKE)
          .associate { (k, v) -> k.trim().take(24) to v.trim().take(80) }
        cleanRoads[road.name] = RoadScheduleEntry(
          road = road.name,
          rakeId = rakeId.take(128),
          rakeName = raw.rakeName.trim().take(80),
          rakeCategory = category.name,
          coachCount = coachCount.toLong(),
          granularity = granularity.name,
          itemSchedules = cleanSchedules,
          itemLabels = cleanLabels,
          remarks = raw.remarks.trim().take(200),
          startEnd = raw.startEnd.trim().take(20),
          finishEnd = raw.finishEnd.trim().take(20),
          extensionOf = normalizedExtensionOf
        )
      }
    }

    return cleanRoads
  }

  fun formatShareText(
    date: LocalDate,
    roads: Map<MaintenanceRoad, RoadScheduleEntry>,
    allRakes: List<RakeFormation>,
    dayRemarks: String = ""
  ): String {
    val rakesById = allRakes.associateBy { it.id.trim() }
    val displayOrder = MaintenanceRoad.orderedForDisplay(roads)
    return buildString {
      appendLine("TODAY'S SCHEDULE")
      appendLine("Date: ${date.format(shareDateFormatter)}")
      appendLine()
      displayOrder.forEach { road ->
        val entry = roads[road]
        if (entry == null || entry.rakeId.isBlank()) {
          if (!road.isExtension) {
            appendLine("${road.shortLabel} (${road.label}): — Open —")
            appendLine()
          }
          return@forEach
        }
        val liveRake = rakesById[entry.rakeId.trim()]
        val rakeName = liveRake?.rakeName?.takeIf { it.isNotBlank() } ?: entry.rakeName
        val category = liveRake?.categoryEnum ?: entry.categoryEnum
        val granularity = granularityFor(category)
        val coachCount = liveRake?.carCount ?: entry.coachCount.toInt()
        val dir = entry.directionLabel.ifBlank { liveRake?.directionLabel.orEmpty() }
        val dirSuffix = if (dir.isNotBlank()) " · Dir: $dir" else ""
        val roadDisplay = entry.displayShortLabel(road)
        appendLine("$roadDisplay / ${category.shortLabel} → $rakeName ($coachCount-Car · ${granularity.label}$dirSuffix)")
        if (liveRake != null) {
          val targets = buildTargets(liveRake)
          targets.forEach { target ->
            val type = RakeScheduleType.fromRaw(entry.itemSchedules[target.key])
            appendLine("  • ${target.boardExpression}  ⇒  ${type.boardLabel}")
          }
        } else {
          val keys = (entry.itemLabels.keys + entry.itemSchedules.keys).distinct()
          keys.forEach { key ->
            val type = RakeScheduleType.fromRaw(entry.itemSchedules[key])
            val lbl = entry.itemLabels[key]?.ifBlank { key } ?: key
            appendLine("  • $lbl  ⇒  ${type.boardLabel}")
          }
        }
        if (entry.remarks.isNotBlank()) {
          appendLine("  Note: ${entry.remarks.trim()}")
        }
        appendLine()
      }
      val cleanRemarks = dayRemarks.trim()
      if (cleanRemarks.isNotBlank()) {
        appendLine("Depot Remarks: $cleanRemarks")
      }
    }.trimEnd()
  }
}
