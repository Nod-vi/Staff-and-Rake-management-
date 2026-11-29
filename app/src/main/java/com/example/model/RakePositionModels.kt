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
  val group: RakePositionGroup
) {
  R1("R1", RakePositionGroup.EMU),
  R2("R2", RakePositionGroup.EMU),
  R3("R3", RakePositionGroup.EMU),
  R4("R4", RakePositionGroup.EMU),
  R5("R5", RakePositionGroup.EMU),
  R6("R6", RakePositionGroup.EMU),
  R7("R7", RakePositionGroup.EMU),
  R8("R8", RakePositionGroup.EMU),
  R9("R9", RakePositionGroup.EMU),
  R10("R10", RakePositionGroup.EMU),
  R11("R11", RakePositionGroup.EMU),
  R12("R12", RakePositionGroup.EMU),
  TRAIN_67785("67785", RakePositionGroup.MEMU),
  TRAIN_17694("17694", RakePositionGroup.MEMU),
  TRAIN_67776("67776", RakePositionGroup.MEMU),
  SC_MEMU("SC MEMU", RakePositionGroup.MEMU),
  DKJ_MEMU("DKJ MEMU", RakePositionGroup.MEMU),
  BPQ_MEMU("BPQ MEMU", RakePositionGroup.MEMU);

  companion object {
    val emuTags: List<RakePositionTag> = entries.filter { it.group == RakePositionGroup.EMU }
    val memuTags: List<RakePositionTag> = entries.filter { it.group == RakePositionGroup.MEMU }

    fun fromKey(key: String?): RakePositionTag? =
      entries.firstOrNull {
        it.name.equals(key?.trim(), ignoreCase = true) ||
          it.label.equals(key?.trim(), ignoreCase = true)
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

  private val shareDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy (EEE)")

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
   * Morning updates all 18 tags (R1–R12 + 67785, 17694, 67776, SC MEMU, DKJ MEMU, BPQ MEMU).
   * Evening updates R1–R12 (EMU links) only.
   */
  fun tagsForSession(session: RakePositionSession): List<RakePositionTag> = when (session) {
    RakePositionSession.MORNING -> RakePositionTag.entries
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
   * Evaluates whether the current user can create or update the Rake Position for [date] and [session].
   */
  fun canEditRakePosition(
    date: LocalDate,
    session: RakePositionSession,
    roleAccess: ResolvedRoleAccess,
    linkedStaffId: String,
    assignments: List<ShiftSlotAssignment>
  ): Boolean =
    hasFullRakePositionAccess(roleAccess) ||
      isAssignedStationStaffForSession(date, session, linkedStaffId, assignments)

  /**
   * EMU links (R1..R12) allow ONLY 3-Phase EMU and Conventional EMU rakes.
   * MEMU links (67785, 17694, 67776, SC MEMU, DKJ MEMU, BPQ MEMU) allow ONLY 3-Phase MEMU and BHEL MEMU rakes.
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
   * The rake currently selected for [tag] itself remains included so the dropdown can highlight it.
   */
  fun availableRakesForTag(
    tag: RakePositionTag,
    allRakes: List<RakeFormation>,
    currentSelections: Map<String, String>
  ): List<RakeFormation> {
    val selectedElsewhere = currentSelections
      .asSequence()
      .filter { (key, value) -> key != tag.name && value.isNotBlank() }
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
   * so no rake can ever be saved in two tags within the same session.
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
      val rawId = rawSelections[tag.name]?.trim().orEmpty()
      if (rawId.isBlank()) return@forEach
      val rake = rakesById[rawId]
      if (rake != null) {
        if (!isEligibleForGroup(rake, tag.group)) return@forEach
        if (!usedRakeIds.add(rawId)) return@forEach
        cleanPositions[tag.name] = rawId.take(128)
        cleanLabels[tag.name] = rake.rakeName.trim().take(80)
      } else {
        // Preserve historical snapshot label if the rake was deleted later, still enforcing uniqueness
        val fallbackLabel = existingLabels[tag.name]?.trim().orEmpty()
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
    val rakeId = positions[tag.name]?.trim().orEmpty()
    if (rakeId.isBlank()) return ""
    return rakesById[rakeId]?.rakeName?.trim().takeIf { !it.isNullOrBlank() }
      ?: positionLabels[tag.name]?.trim().orEmpty()
  }

  fun formatShareText(
    date: LocalDate,
    session: RakePositionSession,
    positions: Map<String, String>,
    positionLabels: Map<String, String>,
    allRakes: List<RakeFormation>,
    remarks: String = ""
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
        RakePositionTag.memuTags.forEach { tag ->
          val label = resolveDisplayLabel(tag, positions, positionLabels, rakesById)
            .ifBlank { "—" }
          appendLine("${tag.label.padEnd(9)} : $label")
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
