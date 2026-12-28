package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class RakePositionSession(val label: String, val shortLabel: String) {
  MORNING("Morning", "Morning"),
  EVENING("Evening", "Evening");

  companion object {
    fun fromRaw(value: String?): RakePositionSession =
      entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: MORNING
  }
}

enum class RakePositionGroup(val label: String, val subtitle: String) {
  EMU("EMU Links (R1 – R12)", "3-Phase & Conventional EMUs · Morning & Evening"),
  MEMU("MEMU Links & Trains", "3-Phase & BHEL MEMUs · Morning only")
}

enum class RakePositionTag(
  val label: String,
  val group: RakePositionGroup,
  val sheetLinkLabel: String = label,
  val defaultMorningTrainNo: String = ""
) {
  R1("R1", RakePositionGroup.EMU, "R-1", "47101"),
  R2("R2", RakePositionGroup.EMU, "R-2", "47213"),
  R3("R3", RakePositionGroup.EMU, "R-3", "47153"),
  R4("R4", RakePositionGroup.EMU, "R-4", "47173"),
  R5("R5", RakePositionGroup.EMU, "R-5", "47150"),
  R6("R6", RakePositionGroup.EMU, "R-6", "47151"),
  R7("R7", RakePositionGroup.EMU, "R-7", "47206"),
  R8("R8", RakePositionGroup.EMU, "R-8", "47177"),
  R9("R9", RakePositionGroup.EMU, "R-9", "47154"),
  R10("R10", RakePositionGroup.EMU, "R-10", "47222"),
  R11("R11", RakePositionGroup.EMU, "R-11", "47231"),
  R12("R12", RakePositionGroup.EMU, "R-12", "47253"),
  TRAIN_67785("67785", RakePositionGroup.MEMU, "67785-FM-WADI", ""),
  TRAIN_17693("17693", RakePositionGroup.MEMU, "17693-KCG-RC", ""),
  TRAIN_67776("67776", RakePositionGroup.MEMU, "67776-MRGA-KCG", ""),
  SC_MEMU("67764 (KZJ-SC)", RakePositionGroup.MEMU, "67764 (KZJ-SC)", ""),
  DKJ_MEMU("67765 (KZJ-DKJ)", RakePositionGroup.MEMU, "67765 (KZJ-DKJ)", ""),
  BPQ_MEMU("17003 (Ramagiri MEMU)", RakePositionGroup.MEMU, "17003 (Ramagiri MEMU)", "");

  companion object {
    val emuTags: List<RakePositionTag> = entries.filter { it.group == RakePositionGroup.EMU }
    val memuTags: List<RakePositionTag> = entries.filter { it.group == RakePositionGroup.MEMU }
    val kzjMemuTags: Set<RakePositionTag> = setOf(SC_MEMU, DKJ_MEMU, BPQ_MEMU)
    val nonKzjMemuTags: List<RakePositionTag> = memuTags.filterNot { it in kzjMemuTags }

    fun memuTagsForShare(includeKzjRakes: Boolean): List<RakePositionTag> =
      if (includeKzjRakes) memuTags else nonKzjMemuTags

    fun fromKey(key: String?): RakePositionTag? {
      val clean = key?.trim().orEmpty()
      if (clean.isBlank()) return null
      return entries.firstOrNull {
        it.name.equals(clean, ignoreCase = true) ||
          it.label.equals(clean, ignoreCase = true)
      } ?: when (clean.uppercase()) {
        "TRAIN_17694", "17694" -> TRAIN_17693
        "SC MEMU" -> SC_MEMU
        "DKJ MEMU" -> DKJ_MEMU
        "BPQ MEMU" -> BPQ_MEMU
        else -> null
      }
    }
  }
}

@Keep
@IgnoreExtraProperties
data class RakePositionRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val date: String = "",
  val session: String = RakePositionSession.MORNING.name,
  val positions: Map<String, String> = emptyMap(),
  val positionLabels: Map<String, String> = emptyMap(),
  val trainNumbers: Map<String, String> = emptyMap(),
  val tmrNumbers: Map<String, String> = emptyMap(),
  val remarks: String = "",
  val updatedByUid: String = "",
  val updatedByName: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
) {
  @get:Exclude
  val sessionEnum: RakePositionSession get() = RakePositionSession.fromRaw(session)

  @get:Exclude
  val assignedCount: Int
    get() = positions.entries.count { (key, value) ->
      val tag = RakePositionTag.fromKey(key)
      tag != null && RakePositionEngine.isTagAllowedInSession(tag, sessionEnum) && value.isNotBlank()
    }
}

object RakePositionEngine {

  const val CANCELLED_VALUE = "__CANCELLED__"
  const val CANCELLED_LABEL = "CANCELLED"
  const val CUSTOM_TEXT_PREFIX = "__CUSTOM__:"
  const val MAX_CUSTOM_TEXT_LENGTH = 80

  private val shareDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy (EEE)")
  private val dashRunWithSpacesRegex = Regex("\\s*[-–—]+\\s*")
  private val multiOrUnicodeDashRegex = Regex("[-–—]{2,}|[–—]")

  fun isCancelledSelection(rawValue: String?): Boolean {
    val clean = rawValue?.trim().orEmpty()
    return clean == CANCELLED_VALUE || clean.equals(CANCELLED_LABEL, ignoreCase = true)
  }

  fun isCustomTextSelection(rawValue: String?): Boolean {
    val clean = rawValue?.trim().orEmpty()
    return clean.startsWith(CUSTOM_TEXT_PREFIX) && clean.removePrefix(CUSTOM_TEXT_PREFIX).isNotBlank()
  }

  fun isSpecialSelection(rawValue: String?): Boolean =
    isCancelledSelection(rawValue) || isCustomTextSelection(rawValue)

  fun encodeCustomText(text: String): String {
    val clean = text.trim()
      .replace('\n', ' ')
      .replace('\r', ' ')
      .trim()
      .take(MAX_CUSTOM_TEXT_LENGTH)
    return if (clean.isBlank()) "" else "$CUSTOM_TEXT_PREFIX$clean"
  }

  fun decodeCustomText(rawValue: String?): String {
    val clean = rawValue?.trim().orEmpty()
    if (!clean.startsWith(CUSTOM_TEXT_PREFIX)) return ""
    return clean.removePrefix(CUSTOM_TEXT_PREFIX).trim().take(MAX_CUSTOM_TEXT_LENGTH)
  }

  fun dutyHoursLabel(session: RakePositionSession): String = when (session) {
    RakePositionSession.MORNING -> "06:00-14:00 hrs"
    RakePositionSession.EVENING -> "14:00-22:00 hrs"
  }

  fun dutyHoursLabel(shiftType: ShiftType): String = when (shiftType) {
    ShiftType.SHIFT_06_14 -> "06:00-14:00 hrs"
    ShiftType.SHIFT_14_22 -> "14:00-22:00 hrs"
    ShiftType.SHIFT_22_06 -> "22:00-06:00 hrs"
    ShiftType.SHIFT_08_17 -> "08:00-17:00 hrs"
  }

  fun defaultTrainNumber(tag: RakePositionTag, session: RakePositionSession): String =
    if (session == RakePositionSession.MORNING) tag.defaultMorningTrainNo else ""

  fun normalizeTagMapKeys(rawMap: Map<String, String>): Map<String, String> {
    if (rawMap.isEmpty()) return emptyMap()
    val normalized = LinkedHashMap<String, String>()
    // Remap legacy/alias keys first so canonical enum names take precedence when both appear.
    rawMap.forEach { (rawKey, rawValue) ->
      val cleanKey = rawKey.trim()
      val cleanValue = rawValue.trim()
      if (cleanKey.isBlank() || cleanValue.isBlank()) return@forEach
      val resolvedTag = RakePositionTag.fromKey(cleanKey)
      val canonicalKey = resolvedTag?.name ?: cleanKey
      if (resolvedTag == null || cleanKey != resolvedTag.name) {
        normalized.putIfAbsent(canonicalKey, cleanValue)
      }
    }
    rawMap.forEach { (rawKey, rawValue) ->
      val cleanKey = rawKey.trim()
      val cleanValue = rawValue.trim()
      if (cleanKey.isBlank() || cleanValue.isBlank()) return@forEach
      val resolvedTag = RakePositionTag.fromKey(cleanKey)
      if (resolvedTag != null && cleanKey == resolvedTag.name) {
        normalized[resolvedTag.name] = cleanValue
      }
    }
    return normalized
  }

  fun resolveTagEntry(map: Map<String, String>, tag: RakePositionTag): String {
    val direct = map[tag.name]?.trim().orEmpty()
    if (direct.isNotBlank()) return direct
    return map.entries
      .firstOrNull { (k, v) -> v.isNotBlank() && RakePositionTag.fromKey(k) == tag }
      ?.value
      ?.trim()
      .orEmpty()
  }

  fun effectiveTrainNumber(
    tag: RakePositionTag,
    session: RakePositionSession,
    savedTrainNumbers: Map<String, String>
  ): String {
    val saved = resolveTagEntry(savedTrainNumbers, tag)
    return saved.ifBlank { defaultTrainNumber(tag, session) }
  }

  fun resolveOnDutyStaffLines(
    date: LocalDate,
    session: RakePositionSession,
    assignments: List<ShiftSlotAssignment>
  ): List<String> {
    val dateStr = date.toString()
    val requiredShift = requiredStationShiftForSession(session)
    return assignments
      .asSequence()
      .filter { assignment ->
        assignment.date == dateStr &&
          assignment.shiftTypeEnum == requiredShift &&
          assignment.dutyAreaEnum != DutyArea.SHED &&
          assignment.staffName.isNotBlank()
      }
      .sortedBy { it.slotIndex }
      .map { assignment ->
        "${assignment.staffName.trim().uppercase()}-(${assignment.dutyAreaEnum.shortCode})"
      }
      .distinct()
      .toList()
  }

  fun formatSheetRakeNumber(rawDisplay: String, isCustomText: Boolean = false): String {
    val clean = rawDisplay.trim()
    if (clean.isBlank()) return ""
    if (isCancelledSelection(clean)) return CANCELLED_LABEL
    if (isCustomText) {
      return clean
        .replace(Regex("\\s*[-–—]{2,}\\s*"), "-")
        .replace(multiOrUnicodeDashRegex, "-")
    }
    return clean.replace(dashRunWithSpacesRegex, "-")
  }

  fun sanitizeTagTextMap(
    rawMap: Map<String, String>,
    session: RakePositionSession,
    maxLength: Int = 32
  ): Map<String, String> {
    val clean = LinkedHashMap<String, String>()
    tagsForSession(session).forEach { tag ->
      val value = resolveTagEntry(rawMap, tag).take(maxLength)
      if (value.isNotBlank()) {
        clean[tag.name] = value
      }
    }
    return clean
  }

  fun documentId(date: LocalDate, session: RakePositionSession): String =
    "${date}_${session.name}"

  fun defaultSessionForHour(hourOfDay: Int): RakePositionSession =
    if (hourOfDay < 14) RakePositionSession.MORNING else RakePositionSession.EVENING

  fun previousSession(
    date: LocalDate,
    session: RakePositionSession
  ): Pair<LocalDate, RakePositionSession> = when (session) {
    RakePositionSession.EVENING -> date to RakePositionSession.MORNING
    RakePositionSession.MORNING -> date.minusDays(1) to RakePositionSession.EVENING
  }

  /**
   * Morning updates all 18 tags (R1–R12 + 67785, 17693, 67776, SC MEMU, DKJ MEMU, BPQ MEMU).
   * Evening updates R1–R12 (EMU links) only.
   */
  fun tagsForSession(session: RakePositionSession): List<RakePositionTag> = when (session) {
    RakePositionSession.MORNING -> RakePositionTag.entries
    RakePositionSession.EVENING -> RakePositionTag.emuTags
  }

  /**
   * Tags included when sharing or exporting a Rake Position sheet.
   * By default (includeKzjRakes = false), Morning share includes only up to 67776 and hides
   * the 3 KZJ MEMU rakes below it (SC MEMU, DKJ MEMU, BPQ MEMU).
   */
  fun tagsForSessionShare(
    session: RakePositionSession,
    includeKzjRakes: Boolean = false
  ): List<RakePositionTag> = when (session) {
    RakePositionSession.MORNING ->
      RakePositionTag.emuTags + RakePositionTag.memuTagsForShare(includeKzjRakes)
    RakePositionSession.EVENING -> RakePositionTag.emuTags
  }

  fun isTagAllowedInSession(tag: RakePositionTag, session: RakePositionSession): Boolean =
    session == RakePositionSession.MORNING || tag.group == RakePositionGroup.EMU

  /**
   * Required Station shift for updating a Rake Position session:
   * - Morning position -> 06/14 Station assigned staff
   * - Evening position -> 14/22 Station assigned staff
   */
  fun requiredStationShiftForSession(session: RakePositionSession): ShiftType = when (session) {
    RakePositionSession.MORNING -> ShiftType.SHIFT_06_14
    RakePositionSession.EVENING -> ShiftType.SHIFT_14_22
  }

  /**
   * ShiftIncharge and above (ADMIN, SUPERVISOR, SSE, JE, SHIFT_INCHARGE) or any role
   * granted Edit/Full Control on RAKES has full access across all dates and sessions.
   */
  fun hasFullRakePositionAccess(roleAccess: ResolvedRoleAccess): Boolean =
    roleAccess.canEditRakes ||
      roleAccess.role == UserRole.ADMIN ||
      roleAccess.role == UserRole.SUPERVISOR ||
      roleAccess.role == UserRole.SSE ||
      roleAccess.role == UserRole.JE ||
      roleAccess.role == UserRole.SHIFT_INCHARGE

  /**
   * Returns true if [linkedStaffId] is assigned to a Station duty slot (non-Shed) on [date]
   * for the shift corresponding to [session] (06/14 for Morning, 14/22 for Evening).
   */
  fun isAssignedStationStaffForSession(
    date: LocalDate,
    session: RakePositionSession,
    linkedStaffId: String,
    assignments: List<ShiftSlotAssignment>
  ): Boolean {
    val cleanStaffId = linkedStaffId.trim()
    if (cleanStaffId.isBlank()) return false
    val dateStr = date.toString()
    val requiredShift = requiredStationShiftForSession(session)
    return assignments.any { assignment ->
      assignment.date == dateStr &&
        assignment.shiftTypeEnum == requiredShift &&
        assignment.dutyAreaEnum != DutyArea.SHED &&
        assignment.staffId.trim() == cleanStaffId
    }
  }

  /**
   * Past dates (before [today]) are strictly locked so no user other than Admin
   * can edit, clear, or delete saved Rake Position data.
   */
  fun isPastDateLocked(
    date: LocalDate,
    role: UserRole,
    today: LocalDate = LocalDate.now()
  ): Boolean = date.isBefore(today) && role != UserRole.ADMIN

  /**
   * Evaluates whether the current user can create or update the Rake Position for [date] and [session].
   */
  fun canEditRakePosition(
    date: LocalDate,
    session: RakePositionSession,
    roleAccess: ResolvedRoleAccess,
    linkedStaffId: String,
    assignments: List<ShiftSlotAssignment>,
    today: LocalDate = LocalDate.now()
  ): Boolean {
    if (isPastDateLocked(date, roleAccess.role, today)) return false
    return hasFullRakePositionAccess(roleAccess) ||
      isAssignedStationStaffForSession(date, session, linkedStaffId, assignments)
  }

  /**
   * EMU links (R1..R12) allow ONLY 3-Phase EMU and Conventional EMU rakes.
   * MEMU links (67785, 17693, 67776, SC MEMU, DKJ MEMU, BPQ MEMU) allow ONLY 3-Phase MEMU and BHEL MEMU rakes.
   */
  fun isEligibleForGroup(rake: RakeFormation, group: RakePositionGroup): Boolean = when (group) {
    RakePositionGroup.EMU ->
      rake.categoryEnum == RakeCategory.EMU_3PHASE_12CAR ||
        rake.categoryEnum == RakeCategory.EMU_CONV_9CAR
    RakePositionGroup.MEMU ->
      rake.categoryEnum == RakeCategory.MEMU_3PHASE_12CAR ||
        rake.categoryEnum == RakeCategory.MEMU_BHEL
  }

  /**
   * Returns eligible rakes for [tag] excluding any rake already selected in another tag.
   * Special selections ("CANCELLED" or custom text) never block real rakes.
   * The rake currently selected for [tag] itself remains included so the dropdown can highlight it.
   */
  fun availableRakesForTag(
    tag: RakePositionTag,
    allRakes: List<RakeFormation>,
    currentSelections: Map<String, String>
  ): List<RakeFormation> {
    val selectedElsewhere = currentSelections
      .asSequence()
      .filter { (key, value) ->
        key != tag.name &&
          RakePositionTag.fromKey(key) != tag &&
          value.isNotBlank() &&
          !isSpecialSelection(value)
      }
      .map { it.value.trim() }
      .toSet()

    return allRakes
      .asSequence()
      .filter { isEligibleForGroup(it, tag.group) }
      .filter { rake ->
        val rakeId = rake.id.trim()
        rakeId.isNotBlank() && !selectedElsewhere.contains(rakeId)
      }
      .sortedWith(compareBy<RakeFormation>({ it.sortOrder }, { it.rakeName.uppercase() }))
      .toList()
  }

  /**
   * Validates, filters by session eligibility (R1–R12 only in Evening; all 18 tags in Morning)
   * and EMU/MEMU category eligibility, and strictly deduplicates tag -> rakeId selections
   * so no real rake can ever be saved in two tags within the same session.
   * Special selections ("CANCELLED" and custom text) may appear on multiple tags freely.
   */
  fun sanitizeAndDeduplicate(
    rawSelections: Map<String, String>,
    allRakes: List<RakeFormation>,
    existingLabels: Map<String, String> = emptyMap(),
    session: RakePositionSession = RakePositionSession.MORNING
  ): Pair<Map<String, String>, Map<String, String>> {
    val rakesById = allRakes.associateBy { it.id.trim() }
    val usedRakeIds = LinkedHashSet<String>()
    val cleanPositions = LinkedHashMap<String, String>()
    val cleanLabels = LinkedHashMap<String, String>()

    tagsForSession(session).forEach { tag ->
      val rawId = resolveTagEntry(rawSelections, tag)
      if (rawId.isBlank()) return@forEach

      if (isCancelledSelection(rawId)) {
        cleanPositions[tag.name] = CANCELLED_VALUE
        cleanLabels[tag.name] = CANCELLED_LABEL
        return@forEach
      }

      if (isCustomTextSelection(rawId)) {
        val customText = decodeCustomText(rawId)
        if (customText.isNotBlank()) {
          cleanPositions[tag.name] = "$CUSTOM_TEXT_PREFIX$customText".take(128)
          cleanLabels[tag.name] = customText.take(MAX_CUSTOM_TEXT_LENGTH)
        }
        return@forEach
      }

      val rake = rakesById[rawId]
      if (rake != null) {
        if (!isEligibleForGroup(rake, tag.group)) return@forEach
        if (!usedRakeIds.add(rawId)) return@forEach
        cleanPositions[tag.name] = rawId.take(128)
        cleanLabels[tag.name] = rake.rakeName.trim().take(80)
      } else {
        // Preserve historical snapshot label if the rake was deleted later, still enforcing uniqueness
        val fallbackLabel = resolveTagEntry(existingLabels, tag)
        if (fallbackLabel.isNotBlank() && usedRakeIds.add(rawId)) {
          cleanPositions[tag.name] = rawId.take(128)
          cleanLabels[tag.name] = fallbackLabel.take(80)
        }
      }
    }

    return cleanPositions to cleanLabels
  }

  fun resolveDisplayLabel(
    tag: RakePositionTag,
    positions: Map<String, String>,
    positionLabels: Map<String, String>,
    rakesById: Map<String, RakeFormation>
  ): String {
    val rakeId = resolveTagEntry(positions, tag)
    if (rakeId.isBlank()) return ""
    if (isCancelledSelection(rakeId)) return CANCELLED_LABEL
    if (isCustomTextSelection(rakeId)) return decodeCustomText(rakeId)
    return rakesById[rakeId]?.rakeName?.trim().takeIf { !it.isNullOrBlank() }
      ?: resolveTagEntry(positionLabels, tag)
  }

  fun formatShareText(
    date: LocalDate,
    session: RakePositionSession,
    positions: Map<String, String>,
    positionLabels: Map<String, String>,
    allRakes: List<RakeFormation>,
    remarks: String = "",
    includeKzjRakes: Boolean = false
  ): String {
    val rakesById = allRakes.associateBy { it.id.trim() }
    return buildString {
      appendLine("PPIO RAKE POSITION — ${session.label.uppercase()}")
      appendLine("Date: ${date.format(shareDateFormatter)}")
      appendLine()
      appendLine("EMU LINKS (R1 – R12)")
      RakePositionTag.emuTags.forEach { tag ->
        val label = resolveDisplayLabel(tag, positions, positionLabels, rakesById)
          .ifBlank { "—" }
        appendLine("${tag.label.padEnd(4)} : $label")
      }
      if (session == RakePositionSession.MORNING) {
        appendLine()
        appendLine("MEMU TRAINS & LINKS")
        val memuTags = RakePositionTag.memuTagsForShare(includeKzjRakes)
        val labelWidth = memuTags.maxOfOrNull { it.label.length }?.coerceAtLeast(9) ?: 9
        memuTags.forEach { tag ->
          val label = resolveDisplayLabel(tag, positions, positionLabels, rakesById)
            .ifBlank { "—" }
          appendLine("${tag.label.padEnd(labelWidth)} : $label")
        }
      }
      val cleanRemarks = remarks.trim()
      if (cleanRemarks.isNotBlank()) {
        appendLine()
        appendLine("Remarks: $cleanRemarks")
      }
    }.trimEnd()
  }
}
