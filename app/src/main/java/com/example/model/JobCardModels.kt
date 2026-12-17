package com.example.model

import com.example.domain.RakeFormationEngine
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class JobCardSection(val label: String) {
  ELECTRICAL("ELECTRICAL"),
  PNEUMATIC("PNEUMATIC"),
  MECHANICAL("MECHANICAL"),
  ROTARY("ROTARY"),
  BODY("BODY"),
  MEDHA("MEDHA");

  companion object {
    fun fromRaw(value: String?): JobCardSection? =
      entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) }
  }
}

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

  val categoryEnum: RakeCategory
    get() = liveRake?.categoryEnum ?: entry.categoryEnum

  val compactRakeNumber: String
    get() = JobCardEngine.formatCompactRakeNumber(rakeName, liveRake, categoryEnum)

  val applicableSections: List<JobCardSection>
    get() = JobCardEngine.sectionsForCategory(categoryEnum)

  val scheduleSummary: String
    get() = JobCardEngine.extractUnitOrCoachScheduleCodes(entry, liveRake, categoryEnum)
      .joinToString("/")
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
  val scheduleCode: String = "",
  val unitIndex: Int? = null
)

data class JobCardScheduleSpan(
  val startCol: Int,
  val colSpan: Int,
  val scheduleCode: String,
  val isUnitGroup: Boolean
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
  val section: JobCardSection? = null,
  val sectionName: String,
  val dateDisplay: String,
  val rakeNumberDisplay: String,
  val issuedTime: String,
  val issuedByName: String,
  val coachCells: List<JobCardCoachCell>,
  val scheduleSpans: List<JobCardScheduleSpan>,
  val repairLines: List<JobCardRepairLine>,
  val hasSelectedSchedule: Boolean
)

data class JobCardSheetDocument(
  val scheduleDate: LocalDate,
  val rakeName: String,
  val compactRakeNumber: String,
  val hasSelectedSchedule: Boolean,
  val slips: List<JobCardSlipData>
) {
  val pageCount: Int
    get() = ((slips.size + 1) / 2).coerceAtLeast(1)
}

object JobCardEngine {

  const val DEFAULT_GRID_COLUMNS = 16
  const val HEADER_TITLE = "South Central Railway/ EMU Car Shed/ MLY. Job-Card."

  private val jobCardDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd/MM/yy", Locale.ENGLISH)

  /**
   * Returns the exact sections that receive a Job Card for each rake category:
   * - 3-Phase EMU, 3-Phase MEMU, Spare Unit: first 6 sections
   *   (ELECTRICAL, PNEUMATIC, MECHANICAL, ROTARY, BODY, MEDHA)
   * - BHEL MEMU & Conventional EMU: first 6 sections EXCEPT MEDHA (5 cards)
   *   (ELECTRICAL, PNEUMATIC, MECHANICAL, ROTARY, BODY)
   * - Vande Bharat: 5 sections EXCEPT BODY
   *   (ELECTRICAL, PNEUMATIC, MECHANICAL, ROTARY, MEDHA)
   */
  fun sectionsForCategory(category: RakeCategory): List<JobCardSection> = when (category) {
    RakeCategory.EMU_3PHASE_12CAR,
    RakeCategory.MEMU_3PHASE_12CAR,
    RakeCategory.SPARE_UNIT -> listOf(
      JobCardSection.ELECTRICAL,
      JobCardSection.PNEUMATIC,
      JobCardSection.MECHANICAL,
      JobCardSection.ROTARY,
      JobCardSection.BODY,
      JobCardSection.MEDHA
    )

    RakeCategory.MEMU_BHEL,
    RakeCategory.EMU_CONV_9CAR -> listOf(
      JobCardSection.ELECTRICAL,
      JobCardSection.PNEUMATIC,
      JobCardSection.MECHANICAL,
      JobCardSection.ROTARY,
      JobCardSection.BODY
    )

    RakeCategory.VANDE_BHARAT -> listOf(
      JobCardSection.ELECTRICAL,
      JobCardSection.PNEUMATIC,
      JobCardSection.MECHANICAL,
      JobCardSection.ROTARY,
      JobCardSection.MEDHA
    )
  }

  fun formatJobCardDate(date: LocalDate): String = date.format(jobCardDateFormatter)

  fun isDtcFullCategory(category: RakeCategory): Boolean =
    category == RakeCategory.VANDE_BHARAT || category == RakeCategory.EMU_3PHASE_12CAR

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
   * Extracts the primary identifying coach numbers for BOTH `Rake no:` and Line 1 `Coach no`:
   * - Vande Bharat & 3-Phase EMU: 2 DTC numbers (full numbers)
   * - MEMU & Spare Unit: DMC numbers
   * - Conventional EMU: MC numbers
   */
  fun extractPrimaryCoachNumbers(
    rakeName: String,
    liveRake: RakeFormation? = null,
    categoryOverride: RakeCategory? = null
  ): List<String> {
    if (liveRake != null && liveRake.sortedCoaches.isNotEmpty()) {
      val category = categoryOverride ?: liveRake.categoryEnum
      val sorted = liveRake.sortedCoaches
      val targetRole = when (category) {
        RakeCategory.VANDE_BHARAT, RakeCategory.EMU_3PHASE_12CAR -> CoachRole.DTC
        RakeCategory.EMU_CONV_9CAR -> CoachRole.MC
        RakeCategory.MEMU_3PHASE_12CAR, RakeCategory.MEMU_BHEL, RakeCategory.SPARE_UNIT -> CoachRole.DMC
      }
      val roleMatches = sorted
        .filter { it.coachRoleEnum == targetRole }
        .map { RakeFormationEngine.formatCoachTokenForName(it) }
        .filter(String::isNotBlank)
      if (roleMatches.isNotEmpty()) {
        return if (isDtcFullCategory(category) && roleMatches.size > 2) {
          listOf(roleMatches.first(), roleMatches.last())
        } else {
          roleMatches
        }
      }
      val derived = RakeFormationEngine.deriveRakeName(category, sorted)
      val tokens = derived.split("-", "+", "/", " ").map(String::trim).filter(String::isNotBlank)
      if (tokens.isNotEmpty()) return tokens
    }
    return rakeName.trim()
      .split("-", "+", "/", " ")
      .map(String::trim)
      .filter(String::isNotBlank)
  }

  /**
   * Formats the `Rake no:` value:
   * - Vande Bharat & 3-Phase EMU: both full DTC numbers joined with `+` (e.g. `240101+240120`, `188396+188397`)
   * - MEMU (DMC) & Conventional EMU (MC): first full + shortened matching suffixes joined with `+` (e.g. `198870+866+869`)
   */
  fun formatCompactRakeNumber(
    rakeName: String,
    liveRake: RakeFormation? = null,
    categoryOverride: RakeCategory? = null
  ): String {
    val category = categoryOverride ?: liveRake?.categoryEnum
    val primaryTokens = extractPrimaryCoachNumbers(rakeName, liveRake, category)
    if (primaryTokens.isEmpty()) return rakeName.trim()
    if (category != null && isDtcFullCategory(category)) {
      return primaryTokens.joinToString("+")
    }
    val first = primaryTokens.first()
    return buildList {
      add(first)
      primaryTokens.drop(1).forEach { token ->
        add(shortenCoachToken(token, first))
      }
    }.joinToString("+")
  }

  /**
   * Short schedule codes used exclusively before the first-line text (`W/W/W/M/W`, `T/IA/T`, etc.).
   */
  fun shortCodeForSchedule(type: RakeScheduleType): String = when (type) {
    RakeScheduleType.NONE -> ""
    RakeScheduleType.TRIP -> "T"
    RakeScheduleType.IA -> "IA"
    RakeScheduleType.IC -> "IC"
    RakeScheduleType.IC2 -> "IC₂"
    RakeScheduleType.BRAKE_SCHEDULE -> "BRAKE SCHEDULE"
    RakeScheduleType.POH -> "POH"
    RakeScheduleType.APOH -> "A/POH"
    RakeScheduleType.SPECIAL_ATTENTION -> "Special attention"
    RakeScheduleType.WEEKLY -> "W"
    RakeScheduleType.MONTHLY -> "M"
    RakeScheduleType.QUARTERLY -> "Q"
    RakeScheduleType.NINTH_MONTHLY -> "9M"
  }

  /**
   * Full schedule type label displayed under the coach numbers (unit-wise / coach-wise grid row).
   */
  fun fullGridLabelForSchedule(type: RakeScheduleType): String = when (type) {
    RakeScheduleType.NONE -> ""
    RakeScheduleType.TRIP -> "Trip"
    RakeScheduleType.IA -> "IA"
    RakeScheduleType.IC -> "IC"
    RakeScheduleType.IC2 -> "IC₂"
    RakeScheduleType.BRAKE_SCHEDULE -> "Brake Schedule"
    RakeScheduleType.POH -> "POH"
    RakeScheduleType.APOH -> "A/POH"
    RakeScheduleType.SPECIAL_ATTENTION -> "Special Attention"
    RakeScheduleType.WEEKLY -> "Weekly"
    RakeScheduleType.MONTHLY -> "Monthly"
    RakeScheduleType.QUARTERLY -> "Quarterly"
    RakeScheduleType.NINTH_MONTHLY -> "Nine-Monthly"
  }

  /**
   * Extracts per-unit schedule codes (in exact basic-unit order) for all unit-scheduled rakes
   * (Vande Bharat, 3-Phase EMU, 3-Phase MEMU, BHEL MEMU, Spare Unit) — e.g. `["W","W","W","M","W"]`
   * or `["T","IA","T"]` — and distinct active codes for coach-wise Conventional EMU.
   */
  fun extractUnitOrCoachScheduleCodes(
    entry: RoadScheduleEntry,
    liveRake: RakeFormation?,
    categoryOverride: RakeCategory? = null
  ): List<String> {
    val category = categoryOverride ?: liveRake?.categoryEnum ?: entry.categoryEnum
    val granularity = RakeScheduleEngine.granularityFor(category)

    if (liveRake != null && liveRake.sortedCoaches.isNotEmpty()) {
      val targets = RakeScheduleEngine.buildTargets(liveRake)
      val activeCodes = targets.mapNotNull { target ->
        val parsed = RakeScheduleType.fromRaw(entry.itemSchedules[target.key])
        if (parsed == RakeScheduleType.NONE) null else shortCodeForSchedule(parsed)
      }
      if (activeCodes.isNotEmpty()) {
        return if (granularity == ScheduleGranularity.COACH_WISE) {
          activeCodes.distinct()
        } else {
          activeCodes
        }
      }
    }

    val fallbackCodes = entry.itemSchedules.entries
      .sortedBy { it.key }
      .mapNotNull { (_, raw) ->
        val parsed = RakeScheduleType.fromRaw(raw)
        if (parsed == RakeScheduleType.NONE) null else shortCodeForSchedule(parsed)
      }
    return if (granularity == ScheduleGranularity.COACH_WISE) {
      fallbackCodes.distinct()
    } else {
      fallbackCodes
    }
  }

  /**
   * Builds the reference-style first line in the Repairs column prefixed by per-unit short codes, e.g.:
   * - `W/W/W/M/W Schedule to be carried out →`
   * - `T/IA/T Schedule to be carried out →`
   * - `T/T/IA/T Schedule to be carried out →`
   */
  fun buildFirstLineRepairText(scheduleCodes: List<String>): String {
    val active = scheduleCodes.map(String::trim).filter(String::isNotBlank)
    if (active.isEmpty()) return ""
    return "${active.joinToString("/")} Schedule to be carried out →"
  }

  /**
   * Builds the top-right Coach row and unit-grouped (or coach-wise for Conventional EMU) Schedule row.
   * - Vande Bharat & 3-Phase EMU: DTC coach numbers are always FULL; no DTC/DMC tags are added.
   * - 3-Phase MEMU & BHEL MEMU: all DMC coach numbers (including the middle unit DMC) stay FULL
   *   like on the daily schedule whiteboard, while TC coaches shorten against the leading prefix.
   * - All rakes except Conventional EMU: coaches are grouped into basic units and each unit gets one
   *   merged schedule span showing the full schedule type in the bottom row.
   * - When [option] is null, returns 16 blank cells so only the printed grid is shown.
   */
  fun buildCoachGrid(option: ScheduledRakeJobOption?): Pair<List<JobCardCoachCell>, List<JobCardScheduleSpan>> {
    if (option == null) {
      val blankCells = List(DEFAULT_GRID_COLUMNS) { idx ->
        JobCardCoachCell(position = idx + 1, coachNumberDisplay = "", scheduleCode = "", unitIndex = null)
      }
      val blankSpans = List(DEFAULT_GRID_COLUMNS) { idx ->
        JobCardScheduleSpan(startCol = idx, colSpan = 1, scheduleCode = "", isUnitGroup = false)
      }
      return blankCells to blankSpans
    }

    val liveRake = option.liveRake
    val entry = option.entry
    val category = option.categoryEnum
    val granularity = RakeScheduleEngine.granularityFor(category)
    val isUnitGrouped = granularity == ScheduleGranularity.BASIC_UNIT_WISE
    val keepFullDtc = isDtcFullCategory(category)
    val keepFullMemuDmc = category == RakeCategory.MEMU_3PHASE_12CAR || category == RakeCategory.MEMU_BHEL

    val filledCells = mutableListOf<JobCardCoachCell>()
    val filledSpans = mutableListOf<JobCardScheduleSpan>()

    if (liveRake != null && liveRake.sortedCoaches.isNotEmpty()) {
      val sorted = liveRake.sortedCoaches
      val firstCoachNum = sorted.first().coachNumber.trim()
      val targets = RakeScheduleEngine.buildTargets(liveRake)

      var currentCol = 0
      targets.forEachIndexed { targetIdx, target ->
        val schedType = RakeScheduleType.fromRaw(entry.itemSchedules[target.key])
        val schedLabel = fullGridLabelForSchedule(schedType)
        val unitStartCol = currentCol

        target.coaches.forEach { coach ->
          val rawNum = coach.coachNumber.trim()
          val isBoundaryCoach = currentCol == 0 || currentCol == sorted.lastIndex
          val isDtcCoach = coach.coachRoleEnum == CoachRole.DTC
          val isDmcCoach = coach.coachRoleEnum == CoachRole.DMC
          val displayNum = when {
            keepFullDtc && isDtcCoach -> rawNum
            keepFullMemuDmc && isDmcCoach -> rawNum
            isBoundaryCoach -> rawNum
            else -> shortenCoachToken(rawNum, firstCoachNum)
          }
          filledCells.add(
            JobCardCoachCell(
              position = currentCol + 1,
              coachNumberDisplay = displayNum,
              scheduleCode = schedLabel,
              unitIndex = if (isUnitGrouped) targetIdx else null
            )
          )
          currentCol += 1
        }

        val unitSpanSize = target.coaches.size.coerceAtLeast(1)
        if (isUnitGrouped) {
          filledSpans.add(
            JobCardScheduleSpan(
              startCol = unitStartCol,
              colSpan = unitSpanSize,
              scheduleCode = schedLabel,
              isUnitGroup = true
            )
          )
        } else {
          for (offset in 0 until unitSpanSize) {
            filledSpans.add(
              JobCardScheduleSpan(
                startCol = unitStartCol + offset,
                colSpan = 1,
                scheduleCode = schedLabel,
                isUnitGroup = false
              )
            )
          }
        }
      }
    } else {
      val keys = (entry.itemLabels.keys + entry.itemSchedules.keys).distinct().sorted()
      var currentCol = 0
      keys.forEachIndexed { targetIdx, key ->
        val schedType = RakeScheduleType.fromRaw(entry.itemSchedules[key])
        val label = fullGridLabelForSchedule(schedType)
        val labelTokens = entry.itemLabels[key].orEmpty()
          .split("+")
          .map(String::trim)
          .filter(String::isNotBlank)
          .ifEmpty { listOf(key) }
        val unitStartCol = currentCol
        labelTokens.forEach { tok ->
          filledCells.add(
            JobCardCoachCell(
              position = currentCol + 1,
              coachNumberDisplay = tok,
              scheduleCode = label,
              unitIndex = if (isUnitGrouped) targetIdx else null
            )
          )
          currentCol += 1
        }
        if (isUnitGrouped) {
          filledSpans.add(
            JobCardScheduleSpan(
              startCol = unitStartCol,
              colSpan = labelTokens.size,
              scheduleCode = label,
              isUnitGroup = true
            )
          )
        } else {
          for (offset in labelTokens.indices) {
            filledSpans.add(
              JobCardScheduleSpan(
                startCol = unitStartCol + offset,
                colSpan = 1,
                scheduleCode = label,
                isUnitGroup = false
              )
            )
          }
        }
      }
    }

    val totalColumns = maxOf(DEFAULT_GRID_COLUMNS, filledCells.size)
    while (filledCells.size < totalColumns) {
      val colIdx = filledCells.size
      filledCells.add(
        JobCardCoachCell(
          position = colIdx + 1,
          coachNumberDisplay = "",
          scheduleCode = "",
          unitIndex = null
        )
      )
      filledSpans.add(
        JobCardScheduleSpan(
          startCol = colIdx,
          colSpan = 1,
          scheduleCode = "",
          isUnitGroup = false
        )
      )
    }

    return filledCells to filledSpans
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
    val scheduleCodes = extractUnitOrCoachScheduleCodes(option.entry, option.liveRake, option.categoryEnum)
    val firstLineText = buildFirstLineRepairText(scheduleCodes)
    val primaryCoaches = extractPrimaryCoachNumbers(option.rakeName, option.liveRake, option.categoryEnum)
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
   * Builds repair lines for defects marked "Added to Job Card" in Dashboard for [option]'s rake and date,
   * grouped by their selected [JobCardSection] (restricted to sections applicable to that rake category).
   */
  fun buildArchivedDefectLinesBySection(
    option: ScheduledRakeJobOption?,
    onlineDefects: List<OnlineDefectRecord>
  ): Map<JobCardSection, List<JobCardRepairLine>> {
    if (option == null || onlineDefects.isEmpty()) return emptyMap()
    val applicable = sectionsForCategory(option.categoryEnum).toSet()
    val attendedOnDate = OnlineDefectEngine.attendedDefectsForRakeOnDate(
      defects = onlineDefects,
      rakeId = option.entry.rakeId,
      rakeName = option.rakeName,
      scheduleDateIso = option.date.toString()
    )
    if (attendedOnDate.isEmpty()) return emptyMap()
    return attendedOnDate
      .mapNotNull { defect ->
        val section = defect.attendedJobCardSectionEnum ?: return@mapNotNull null
        if (section !in applicable) return@mapNotNull null
        val desc = defect.defectDescription.trim()
        if (desc.isBlank()) return@mapNotNull null
        val coachNum = defect.coachNumber.trim()
        section to JobCardRepairLine(
          id = "archived_defect_${defect.id}",
          slNo = "",
          coachNumbers = listOfNotNull(coachNum.takeIf { it.isNotBlank() }),
          repairText = desc,
          attentionPaid = "",
          isAutoScheduleLine = false
        )
      }
      .groupBy({ it.first }, { it.second })
  }

  /**
   * Builds ALL applicable Job Cards for [option] based on its rake category:
   * - 3-Phase EMU / 3-Phase MEMU / Spare Unit: 6 cards (ELECTRICAL, PNEUMATIC, MECHANICAL, ROTARY, BODY, MEDHA)
   * - BHEL MEMU / Conventional EMU: 5 cards (ELECTRICAL, PNEUMATIC, MECHANICAL, ROTARY, BODY — no MEDHA)
   * - Vande Bharat: 5 cards (ELECTRICAL, PNEUMATIC, MECHANICAL, ROTARY, MEDHA — no BODY)
   * - Blank form ([option] == null): 2 blank printed template slips (1 printable A4 landscape sheet).
   */
  fun buildSheetDocument(
    scheduleDate: LocalDate,
    option: ScheduledRakeJobOption?,
    issuedTime: String = "",
    issuedByName: String = "",
    customFirstLineText: String? = null,
    extraLinesBySection: Map<JobCardSection, List<JobCardRepairLine>> = emptyMap(),
    archivedDefects: List<OnlineDefectRecord> = emptyList()
  ): JobCardSheetDocument {
    val (coachCells, scheduleSpans) = buildCoachGrid(option)

    if (option == null) {
      val blankSlip = JobCardSlipData(
        section = null,
        sectionName = "",
        dateDisplay = "",
        rakeNumberDisplay = "",
        issuedTime = "",
        issuedByName = "",
        coachCells = coachCells,
        scheduleSpans = scheduleSpans,
        repairLines = emptyList(),
        hasSelectedSchedule = false
      )
      return JobCardSheetDocument(
        scheduleDate = scheduleDate,
        rakeName = "",
        compactRakeNumber = "",
        hasSelectedSchedule = false,
        slips = listOf(blankSlip, blankSlip)
      )
    }

    val dateDisplay = formatJobCardDate(scheduleDate)
    val rakeNoDisplay = option.compactRakeNumber
    val autoFirst = buildAutoFirstLine(option)?.let { base ->
      if (!customFirstLineText.isNullOrBlank()) base.copy(repairText = customFirstLineText.trim()) else base
    }
    val archivedBySection = buildArchivedDefectLinesBySection(option, archivedDefects)
    val sections = sectionsForCategory(option.categoryEnum)

    val slips = sections.map { section ->
      val archivedLines = archivedBySection[section].orEmpty()
      val sectionExtras = extraLinesBySection[section].orEmpty()
      val combinedBodyLines = (archivedLines + sectionExtras).mapIndexed { idx, line ->
        line.copy(slNo = (idx + 2).toString())
      }
      val lines = buildList {
        if (autoFirst != null) add(autoFirst)
        addAll(combinedBodyLines)
      }
      JobCardSlipData(
        section = section,
        sectionName = section.label,
        dateDisplay = dateDisplay,
        rakeNumberDisplay = rakeNoDisplay,
        issuedTime = issuedTime.trim(),
        issuedByName = issuedByName.trim(),
        coachCells = coachCells,
        scheduleSpans = scheduleSpans,
        repairLines = lines,
        hasSelectedSchedule = true
      )
    }

    return JobCardSheetDocument(
      scheduleDate = scheduleDate,
      rakeName = option.rakeName,
      compactRakeNumber = rakeNoDisplay,
      hasSelectedSchedule = true,
      slips = slips
    )
  }

  /**
   * Computes one uniform font size (between [maxFontSizeSp] and [minFontSizeSp]) to be shared across
   * ALL repair lines inside the Repairs box so every inserted repair keeps the exact same font and
   * automatically scales to fit comfortably inside the available box area.
   */
  fun resolveUniformRepairFontSizeSp(
    repairLines: List<JobCardRepairLine>,
    repairsColWidthDp: Float = 296f,
    attnColWidthDp: Float = 304f,
    availableHeightDp: Float = 158f,
    maxFontSizeSp: Float = 15.0f,
    minFontSizeSp: Float = 8.5f
  ): Float {
    if (repairLines.isEmpty()) return maxFontSizeSp
    val safeHeight = availableHeightDp.coerceAtLeast(48f)
    val safeRepairsW = repairsColWidthDp.coerceAtLeast(80f)
    val safeAttnW = attnColWidthDp.coerceAtLeast(80f)

    var candidate = maxFontSizeSp
    while (candidate >= minFontSizeSp) {
      val avgCharWidthDp = candidate * 0.54f
      val repairsCharsPerLine = (safeRepairsW / avgCharWidthDp).toInt().coerceAtLeast(8)
      val attnCharsPerLine = (safeAttnW / avgCharWidthDp).toInt().coerceAtLeast(8)
      val lineStepDp = candidate * 1.32f

      var totalHeight = 0f
      repairLines.forEachIndexed { idx, line ->
        val repairWrappedCount = estimateWrappedLineCount(line.repairText, repairsCharsPerLine)
        val attnWrappedCount = estimateWrappedLineCount(line.attentionPaid, attnCharsPerLine)
        val coachCount = line.coachNumbers.count { it.isNotBlank() }
        val rowLines = maxOf(1, coachCount, repairWrappedCount, attnWrappedCount)
        totalHeight += rowLines * lineStepDp + 6f
        if (idx > 0) totalHeight += 6f
      }
      if (totalHeight <= safeHeight) {
        return candidate
      }
      candidate -= 0.5f
    }
    return minFontSizeSp
  }

  private fun estimateWrappedLineCount(text: String, maxCharsPerLine: Int): Int {
    val clean = text.trim()
    if (clean.isEmpty()) return 0
    var lines = 0
    clean.split("\n").forEach { paragraph ->
      val words = paragraph.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
      if (words.isEmpty()) return@forEach
      var currentLen = 0
      words.forEach { word ->
        if (currentLen == 0) {
          currentLen = word.length
          lines += 1
        } else if (currentLen + 1 + word.length <= maxCharsPerLine) {
          currentLen += 1 + word.length
        } else {
          currentLen = word.length
          lines += 1
        }
      }
    }
    return lines
  }
}
