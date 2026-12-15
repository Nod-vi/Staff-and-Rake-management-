package com.example.model

import com.example.domain.RakeFormationEngine
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ScheduledRakeJobOption(
  val optionId: String,
  val date: LocalDate,
  val road: MaintenanceRoad,
  val roadDisplayLabel: String,
  val roadShortLabel: String,
  val entry: RoadScheduleEntry,
  val liveRake: RakeFormation?,
  val isDraft: Boolean = false
) {
  val rakeName: String
    get() = liveRake?.rakeName?.takeIf { it.isNotBlank() } ?: entry.rakeName

  val compactRakeNumber: String
    get() = JobCardEngine.formatCompactRakeNumber(rakeName, liveRake)

  val scheduleSummary: String
    get() = JobCardEngine.extractDistinctScheduleTypes(entry, liveRake)
      .joinToString(" / ") { it.boardLabel }
      .ifBlank { "No schedule" }

  val dropdownLabel: String
    get() = buildString {
      append(roadShortLabel)
      append(" · ")
      append(compactRakeNumber.ifBlank { rakeName })
      val summary = scheduleSummary
      if (summary != "No schedule") {
        append(" (")
        append(summary)
        append(")")
      }
      if (isDraft) {
        append(" [Draft]")
      }
    }
}

data class JobCardCoachCell(
  val position: Int,
  val coachNumberDisplay: String,
  val coachRoleTag: String = "",
  val scheduleCode: String = ""
)

data class JobCardRepairLine(
  val id: String,
  val slNo: String = "",
  val coachNumbers: List<String> = emptyList(),
  val repairText: String = "",
  val attentionPaid: String = "",
  val isAutoScheduleLine: Boolean = false
)

data class JobCardSlipData(
  val sectionName: String,
  val dateDisplay: String,
  val rakeNumberDisplay: String,
  val issuedTime: String,
  val issuedByName: String,
  val coachCells: List<JobCardCoachCell>,
  val repairLines: List<JobCardRepairLine>,
  val hasSelectedSchedule: Boolean
)

data class JobCardSheetDocument(
  val scheduleDate: LocalDate,
  val rakeName: String,
  val compactRakeNumber: String,
  val hasSelectedSchedule: Boolean,
  val topSlip: JobCardSlipData,
  val bottomSlip: JobCardSlipData
)

object JobCardEngine {

  const val DEFAULT_GRID_COLUMNS = 16
  const val DEFAULT_TOP_SECTION = "Electrical"
  const val DEFAULT_BOTTOM_SECTION = "Pneumatic"
  const val HEADER_TITLE = "South Central Railway/ EMU Car Shed/ MLY. Job-Card."

  private val jobCardDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd/MM/yy", Locale.ENGLISH)

  fun formatJobCardDate(date: LocalDate): String = date.format(jobCardDateFormatter)

  /**
   * Shortens a coach number relative to the rake's first coach prefix when both share the same
   * 3-digit series prefix (e.g. `198870` + `198868` -> `868`), matching railway Job Card shorthand.
   */
  fun shortenCoachToken(token: String, referenceFirstCoach: String): String {
    val clean = token.trim()
    val ref = referenceFirstCoach.trim()
    if (clean.length >= 6 && ref.length >= 6) {
      val refPrefix = ref.take(3)
      if (refPrefix.all(Char::isDigit) && clean.startsWith(refPrefix)) {
        val suffix = clean.drop(3)
        if (suffix.isNotBlank()) return suffix
      }
    }
    return clean
  }

  /**
   * Formats rake numbers like `198870-198866-198869` into Job-Card style `198870+866+869`.
   */
  fun formatCompactRakeNumber(rakeName: String, liveRake: RakeFormation? = null): String {
    val primaryTokens = extractPrimaryCoachNumbers(rakeName, liveRake)
    if (primaryTokens.isEmpty()) return rakeName.trim()
    val first = primaryTokens.first()
    return buildList {
      add(first)
      primaryTokens.drop(1).forEach { token ->
        add(shortenCoachToken(token, first))
      }
    }.joinToString("+")
  }

  /**
   * Extracts the stacked driving/unit coach numbers written on Line 1 under `Coach no`
   * (e.g. `["198870", "198866", "198869"]`).
   */
  fun extractPrimaryCoachNumbers(rakeName: String, liveRake: RakeFormation? = null): List<String> {
    if (liveRake != null && liveRake.sortedCoaches.isNotEmpty()) {
      val derived = RakeFormationEngine.deriveRakeName(liveRake.categoryEnum, liveRake.sortedCoaches)
      val tokens = derived.split("-", "+", "/", " ").map(String::trim).filter(String::isNotBlank)
      if (tokens.isNotEmpty()) return tokens
    }
    return rakeName.trim()
      .split("-", "+", "/", " ")
      .map(String::trim)
      .filter(String::isNotBlank)
  }

  fun shortCodeForSchedule(type: RakeScheduleType): String = when (type) {
    RakeScheduleType.NONE -> ""
    RakeScheduleType.TRIP -> "T"
    RakeScheduleType.IA -> "IA"
    RakeScheduleType.IC -> "IC"
    RakeScheduleType.IC2 -> "IC₂"
    RakeScheduleType.BRAKE_SCHEDULE -> "BRK"
    RakeScheduleType.POH -> "POH"
    RakeScheduleType.APOH -> "A/POH"
    RakeScheduleType.SPECIAL_ATTENTION -> "SPL"
    RakeScheduleType.WEEKLY -> "W"
    RakeScheduleType.MONTHLY -> "M"
    RakeScheduleType.QUARTERLY -> "Q"
    RakeScheduleType.NINTH_MONTHLY -> "9M"
  }

  fun extractDistinctScheduleTypes(
    entry: RoadScheduleEntry,
    liveRake: RakeFormation?
  ): List<RakeScheduleType> {
    val ordered = LinkedHashSet<RakeScheduleType>()
    if (liveRake != null && liveRake.sortedCoaches.isNotEmpty()) {
      val targets = RakeScheduleEngine.buildTargets(liveRake)
      targets.forEach { target ->
        val parsed = RakeScheduleType.fromRaw(entry.itemSchedules[target.key])
        if (parsed != RakeScheduleType.NONE) {
          ordered.add(parsed)
        }
      }
    }
    if (ordered.isEmpty()) {
      entry.itemSchedules.entries
        .sortedBy { it.key }
        .forEach { (_, raw) ->
          val parsed = RakeScheduleType.fromRaw(raw)
          if (parsed != RakeScheduleType.NONE) {
            ordered.add(parsed)
          }
        }
    }
    return ordered.toList()
  }

  /**
   * Builds the reference-style first line in the Repairs column, e.g.:
   * - `Trip / IA Schedule to be carried out →`
   * - `Trip Schedule to be carried out →`
   * - `Brake Schedule to be carried out →`
   */
  fun buildFirstLineRepairText(scheduleTypes: List<RakeScheduleType>): String {
    val active = scheduleTypes.filter { it != RakeScheduleType.NONE }.distinct()
    if (active.isEmpty()) return ""
    if (active.size == 1) {
      val single = active.first()
      return when (single) {
        RakeScheduleType.BRAKE_SCHEDULE -> "Brake Schedule to be carried out →"
        RakeScheduleType.SPECIAL_ATTENTION -> "Special attention to be carried out →"
        else -> "${single.boardLabel} Schedule to be carried out →"
      }
    }
    val joined = active.joinToString(" / ") { type ->
      when (type) {
        RakeScheduleType.BRAKE_SCHEDULE -> "Brake"
        else -> type.boardLabel
      }
    }
    return "$joined Schedule to be carried out →"
  }

  /**
   * Builds the 16+ column coach & schedule strip shown on the top-right of the Job Card.
   * When [option] is null, returns 16 blank cells so only the printed grid is shown.
   */
  fun buildCoachCells(option: ScheduledRakeJobOption?): List<JobCardCoachCell> {
    if (option == null) {
      return List(DEFAULT_GRID_COLUMNS) { idx ->
        JobCardCoachCell(position = idx + 1, coachNumberDisplay = "", coachRoleTag = "", scheduleCode = "")
      }
    }

    val liveRake = option.liveRake
    val entry = option.entry
    val filled = mutableListOf<JobCardCoachCell>()

    if (liveRake != null && liveRake.sortedCoaches.isNotEmpty()) {
      val sorted = liveRake.sortedCoaches
      val firstCoachNum = sorted.first().coachNumber.trim()
      val targets = RakeScheduleEngine.buildTargets(liveRake)
      val scheduleByPosition = HashMap<Long, RakeScheduleType>()
      targets.forEach { target ->
        val sched = RakeScheduleType.fromRaw(entry.itemSchedules[target.key])
        target.coaches.forEach { coach ->
          scheduleByPosition[coach.position] = sched
        }
      }

      sorted.forEachIndexed { idx, coach ->
        val rawNum = coach.coachNumber.trim()
        val isBoundaryCoach = idx == 0 || idx == sorted.lastIndex
        val displayNum = if (isBoundaryCoach) {
          rawNum
        } else {
          shortenCoachToken(rawNum, firstCoachNum)
        }
        val role = coach.coachRoleEnum
        val showRoleTag = !isBoundaryCoach && (role == CoachRole.DMC || role == CoachRole.DTC || role == CoachRole.MC)
        val schedType = scheduleByPosition[coach.position] ?: RakeScheduleType.NONE
        filled.add(
          JobCardCoachCell(
            position = idx + 1,
            coachNumberDisplay = displayNum,
            coachRoleTag = if (showRoleTag) role.code else "",
            scheduleCode = shortCodeForSchedule(schedType)
          )
        )
      }
    } else {
      // Fallback when rake formation isn't loaded: extract tokens from itemLabels + itemSchedules
      val keys = (entry.itemLabels.keys + entry.itemSchedules.keys).distinct().sorted()
      keys.forEach { key ->
        val schedType = RakeScheduleType.fromRaw(entry.itemSchedules[key])
        val code = shortCodeForSchedule(schedType)
        val labelTokens = entry.itemLabels[key].orEmpty()
          .split("+")
          .map(String::trim)
          .filter(String::isNotBlank)
        if (labelTokens.isEmpty()) {
          filled.add(
            JobCardCoachCell(
              position = filled.size + 1,
              coachNumberDisplay = key,
              scheduleCode = code
            )
          )
        } else {
          labelTokens.forEach { tok ->
            filled.add(
              JobCardCoachCell(
                position = filled.size + 1,
                coachNumberDisplay = tok,
                scheduleCode = code
              )
            )
          }
        }
      }
    }

    val totalColumns = maxOf(DEFAULT_GRID_COLUMNS, filled.size)
    while (filled.size < totalColumns) {
      filled.add(
        JobCardCoachCell(
          position = filled.size + 1,
          coachNumberDisplay = "",
          coachRoleTag = "",
          scheduleCode = ""
        )
      )
    }
    return filled
  }

  /**
   * Collects all scheduled rakes for [date] from published schedules (or falls back to staged/pending
   * drafts for that date so newly added schedules immediately populate Job Cards).
   */
  fun scheduledOptionsForDate(
    date: LocalDate,
    rakes: List<RakeFormation>,
    rakeSchedules: List<DailyRakeScheduleRecord>,
    rakeDrafts: List<RakeScheduleApprovalRequest> = emptyList(),
    stagedRoadsForDate: Map<String, RoadScheduleEntry>? = null
  ): List<ScheduledRakeJobOption> {
    val dateId = RakeScheduleEngine.documentId(date)
    val rakesById = rakes.associateBy { it.id.trim() }
    val rakesByNameLower = rakes.associateBy { it.rakeName.trim().lowercase() }

    val publishedRecord = rakeSchedules.firstOrNull {
      it.date.trim() == dateId || it.id.trim() == dateId
    }
    val pendingDraft = rakeDrafts
      .filter { it.scheduleDate.trim() == dateId && it.statusEnum == DutyDraftStatus.PENDING }
      .maxByOrNull { it.updatedAt?.seconds ?: 0L }

    fun parseRoads(raw: Map<String, RoadScheduleEntry>): Map<MaintenanceRoad, RoadScheduleEntry> {
      val parsed = LinkedHashMap<MaintenanceRoad, RoadScheduleEntry>()
      raw.forEach { (key, entry) ->
        val road = MaintenanceRoad.fromKey(key) ?: entry.roadEnum
        if (entry.rakeId.isNotBlank()) {
          parsed[road] = entry
        }
      }
      return parsed
    }

    val (roadsMap, isDraft) = when {
      stagedRoadsForDate != null && stagedRoadsForDate.values.any { it.rakeId.isNotBlank() } ->
        parseRoads(stagedRoadsForDate) to true
      publishedRecord != null && publishedRecord.assignedRoadCount > 0 ->
        parseRoads(publishedRecord.roads) to false
      pendingDraft != null && pendingDraft.assignedRoadCount > 0 ->
        parseRoads(pendingDraft.roads) to true
      else -> emptyMap<MaintenanceRoad, RoadScheduleEntry>() to false
    }

    if (roadsMap.isEmpty()) return emptyList()

    val orderedRoads = MaintenanceRoad.orderedForDisplay(roadsMap)
    return orderedRoads.mapNotNull { road ->
      val entry = roadsMap[road]?.takeIf { it.rakeId.isNotBlank() } ?: return@mapNotNull null
      val liveRake = rakesById[entry.rakeId.trim()]
        ?: rakesByNameLower[entry.rakeName.trim().lowercase()]
      ScheduledRakeJobOption(
        optionId = "${dateId}_${road.name}_${entry.rakeId.trim()}",
        date = date,
        road = road,
        roadDisplayLabel = entry.displayLabel(road),
        roadShortLabel = entry.displayShortLabel(road),
        entry = entry,
        liveRake = liveRake,
        isDraft = isDraft
      )
    }
  }

  /**
   * Builds the default first auto-populated schedule repair line for [option].
   */
  fun buildAutoFirstLine(option: ScheduledRakeJobOption?): JobCardRepairLine? {
    if (option == null) return null
    val scheduleTypes = extractDistinctScheduleTypes(option.entry, option.liveRake)
    val firstLineText = buildFirstLineRepairText(scheduleTypes)
    val primaryCoaches = extractPrimaryCoachNumbers(option.rakeName, option.liveRake)
    if (firstLineText.isBlank() && primaryCoaches.isEmpty()) return null
    return JobCardRepairLine(
      id = "auto_schedule_line",
      slNo = "",
      coachNumbers = primaryCoaches,
      repairText = firstLineText.ifBlank { "Schedule to be carried out →" },
      attentionPaid = "",
      isAutoScheduleLine = true
    )
  }

  /**
   * Builds the complete 2-slip Job Card sheet (Top: Electrical, Bottom: Pneumatic).
   * When [option] is null, produces the clean blank printed template with empty handwritten fields.
   */
  fun buildSheetDocument(
    scheduleDate: LocalDate,
    option: ScheduledRakeJobOption?,
    topSectionName: String = DEFAULT_TOP_SECTION,
    bottomSectionName: String = DEFAULT_BOTTOM_SECTION,
    issuedTime: String = "",
    issuedByName: String = "",
    customFirstLineText: String? = null,
    topExtraLines: List<JobCardRepairLine> = emptyList(),
    bottomExtraLines: List<JobCardRepairLine> = emptyList()
  ): JobCardSheetDocument {
    val hasSchedule = option != null
    val coachCells = buildCoachCells(option)
    val dateDisplay = if (hasSchedule) formatJobCardDate(scheduleDate) else ""
    val rakeNoDisplay = if (hasSchedule) option!!.compactRakeNumber else ""
    val autoFirst = buildAutoFirstLine(option)?.let { base ->
      if (!customFirstLineText.isNullOrBlank()) base.copy(repairText = customFirstLineText.trim()) else base
    }

    fun assembleLines(extra: List<JobCardRepairLine>): List<JobCardRepairLine> {
      if (!hasSchedule && extra.isEmpty()) return emptyList()
      return buildList {
        if (autoFirst != null) add(autoFirst)
        addAll(extra)
      }
    }

    val topSlip = JobCardSlipData(
      sectionName = if (hasSchedule) topSectionName.trim() else "",
      dateDisplay = dateDisplay,
      rakeNumberDisplay = rakeNoDisplay,
      issuedTime = if (hasSchedule) issuedTime.trim() else "",
      issuedByName = if (hasSchedule) issuedByName.trim() else "",
      coachCells = coachCells,
      repairLines = assembleLines(topExtraLines),
      hasSelectedSchedule = hasSchedule
    )

    val bottomSlip = JobCardSlipData(
      sectionName = if (hasSchedule) bottomSectionName.trim() else "",
      dateDisplay = dateDisplay,
      rakeNumberDisplay = rakeNoDisplay,
      issuedTime = if (hasSchedule) issuedTime.trim() else "",
      issuedByName = if (hasSchedule) issuedByName.trim() else "",
      coachCells = coachCells,
      repairLines = assembleLines(bottomExtraLines),
      hasSelectedSchedule = hasSchedule
    )

    return JobCardSheetDocument(
      scheduleDate = scheduleDate,
      rakeName = option?.rakeName.orEmpty(),
      compactRakeNumber = rakeNoDisplay,
      hasSelectedSchedule = hasSchedule,
      topSlip = topSlip,
      bottomSlip = bottomSlip
    )
  }
}
