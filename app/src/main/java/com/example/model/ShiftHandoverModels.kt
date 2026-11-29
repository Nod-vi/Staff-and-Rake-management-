package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.time.LocalDate

enum class ShiftNotePriority(val label: String) {
  NORMAL("Normal"),
  IMPORTANT("Important"),
  URGENT("Urgent");

  companion object {
    fun fromRaw(value: String?): ShiftNotePriority =
      entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NORMAL
  }
}

@Keep
@IgnoreExtraProperties
data class ShiftHandoverRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val date: String = "",
  val fromShift: String = ShiftType.SHIFT_06_14.name,
  val toShift: String = ShiftType.SHIFT_14_22.name,
  val priority: String = ShiftNotePriority.NORMAL.name,
  val note: String = "",
  val createdByUid: String = "",
  val createdByName: String = "",
  val acknowledgedByUid: String = "",
  val acknowledgedByName: String = "",
  val forwardedToDate: String = "",
  val forwardedToShift: String = "",
  val forwardedByUid: String = "",
  val forwardedByName: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
) {
  @get:Exclude val fromShiftEnum: ShiftType get() = ShiftType.fromRaw(fromShift)
  @get:Exclude val toShiftEnum: ShiftType get() = ShiftType.fromRaw(toShift)
  @get:Exclude val priorityEnum: ShiftNotePriority get() = ShiftNotePriority.fromRaw(priority)
  @get:Exclude val isAcknowledged: Boolean get() = acknowledgedByUid.isNotBlank() || acknowledgedByName.isNotBlank()
  @get:Exclude val isCompleted: Boolean get() = isAcknowledged
  @get:Exclude val isExplicitlyForwarded: Boolean get() = forwardedToDate.isNotBlank() && forwardedToShift.isNotBlank()
  @get:Exclude val forwardedToShiftEnum: ShiftType?
    get() = forwardedToShift.takeIf { it.isNotBlank() }?.let { ShiftType.fromRaw(it) }
}

@Keep
@IgnoreExtraProperties
data class ShuntingInstructionRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val date: String = "",
  val shiftType: String = ShiftType.SHIFT_06_14.name,
  val priority: String = ShiftNotePriority.NORMAL.name,
  val instructions: String = "",
  val createdByUid: String = "",
  val createdByName: String = "",
  val createdByRole: String = UserRole.SSE.name,
  val completedByUid: String = "",
  val completedByName: String = "",
  val forwardedToDate: String = "",
  val forwardedToShift: String = "",
  val forwardedByUid: String = "",
  val forwardedByName: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
) {
  @get:Exclude val shiftTypeEnum: ShiftType get() = ShiftType.fromRaw(shiftType)
  @get:Exclude val priorityEnum: ShiftNotePriority get() = ShiftNotePriority.fromRaw(priority)
  @get:Exclude val isCompleted: Boolean get() = completedByUid.isNotBlank() || completedByName.isNotBlank()
  @get:Exclude val isExplicitlyForwarded: Boolean get() = forwardedToDate.isNotBlank() && forwardedToShift.isNotBlank()
  @get:Exclude val forwardedToShiftEnum: ShiftType?
    get() = forwardedToShift.takeIf { it.isNotBlank() }?.let { ShiftType.fromRaw(it) }
}

object ShiftHandoverEngine {
  val OPERATIONAL_SHIFTS: List<ShiftType> = listOf(
    ShiftType.SHIFT_06_14,
    ShiftType.SHIFT_14_22,
    ShiftType.SHIFT_22_06
  )

  fun canAccessShiftHandover(role: UserRole): Boolean =
    role == UserRole.SHIFT_INCHARGE || role == UserRole.SSE || role == UserRole.ADMIN

  fun canManageShuntingInstructions(role: UserRole): Boolean =
    role == UserRole.SSE || role == UserRole.ADMIN

  fun nextShift(shift: ShiftType): ShiftType = when (shift) {
    ShiftType.SHIFT_06_14 -> ShiftType.SHIFT_14_22
    ShiftType.SHIFT_14_22 -> ShiftType.SHIFT_22_06
    ShiftType.SHIFT_22_06 -> ShiftType.SHIFT_06_14
    ShiftType.SHIFT_08_17 -> ShiftType.SHIFT_14_22
  }

  fun previousShift(shift: ShiftType): ShiftType = when (shift) {
    ShiftType.SHIFT_06_14 -> ShiftType.SHIFT_22_06
    ShiftType.SHIFT_14_22 -> ShiftType.SHIFT_06_14
    ShiftType.SHIFT_22_06 -> ShiftType.SHIFT_14_22
    ShiftType.SHIFT_08_17 -> ShiftType.SHIFT_06_14
  }

  fun shiftSlotIndex(shift: ShiftType): Int = when (shift) {
    ShiftType.SHIFT_06_14 -> 0
    ShiftType.SHIFT_14_22 -> 1
    ShiftType.SHIFT_22_06 -> 2
    ShiftType.SHIFT_08_17 -> 0
  }

  /**
   * Monotonic chronological index for every shift across calendar days:
   * - (D, 06/14) -> 3*D + 0
   * - (D, 14/22) -> 3*D + 1
   * - (D, 22/06) -> 3*D + 2
   * - (D+1, 06/14) -> 3*(D+1) + 0 = 3*D + 3 (strictly +1 from 22/06)
   */
  fun shiftOrdinal(shiftDate: LocalDate, shift: ShiftType): Long =
    shiftDate.toEpochDay() * 3L + shiftSlotIndex(shift)

  /**
   * Resolves the outgoing (previous) shift's assignment date & shift type for a live shift.
   * Example: If live shift is 2026-11-29 06/14, the outgoing shift was 2026-11-28 22/06.
   */
  fun previousShiftDateAndType(activeShiftDate: LocalDate, activeShift: ShiftType): Pair<LocalDate, ShiftType> =
    when (activeShift) {
      ShiftType.SHIFT_06_14 -> activeShiftDate.minusDays(1) to ShiftType.SHIFT_22_06
      ShiftType.SHIFT_14_22 -> activeShiftDate to ShiftType.SHIFT_06_14
      ShiftType.SHIFT_22_06 -> activeShiftDate to ShiftType.SHIFT_14_22
      ShiftType.SHIFT_08_17 -> activeShiftDate to ShiftType.SHIFT_06_14
    }

  /**
   * Resolves the incoming (next) shift's assignment date & shift type for a live shift.
   * Example: If live shift is 2026-11-29 22/06, the incoming shift is 2026-11-30 06/14.
   */
  fun nextShiftDateAndType(activeShiftDate: LocalDate, activeShift: ShiftType): Pair<LocalDate, ShiftType> =
    when (activeShift) {
      ShiftType.SHIFT_06_14 -> activeShiftDate to ShiftType.SHIFT_14_22
      ShiftType.SHIFT_14_22 -> activeShiftDate to ShiftType.SHIFT_22_06
      ShiftType.SHIFT_22_06 -> activeShiftDate.plusDays(1) to ShiftType.SHIFT_06_14
      ShiftType.SHIFT_08_17 -> activeShiftDate to ShiftType.SHIFT_14_22
    }

  /**
   * Effective target (date, shift) for a ShiftHandoverRecord:
   * - If explicitly forwarded, uses (forwardedToDate, forwardedToShift).
   * - Otherwise uses the incoming shift directly following (date, fromShift).
   */
  fun effectiveTarget(record: ShiftHandoverRecord): Pair<LocalDate, ShiftType>? {
    if (record.isExplicitlyForwarded) {
      val fwdDate = runCatching { LocalDate.parse(record.forwardedToDate) }.getOrNull()
      val fwdShift = record.forwardedToShiftEnum
      if (fwdDate != null && fwdShift != null) return fwdDate to fwdShift
    }
    val baseDate = runCatching { LocalDate.parse(record.date) }.getOrNull() ?: return null
    return nextShiftDateAndType(baseDate, record.fromShiftEnum)
  }

  /**
   * Effective target (date, shift) for a ShuntingInstructionRecord:
   * - If explicitly forwarded, uses (forwardedToDate, forwardedToShift).
   * - Otherwise uses the SSE-assigned (date, shiftType).
   */
  fun effectiveTarget(record: ShuntingInstructionRecord): Pair<LocalDate, ShiftType>? {
    if (record.isExplicitlyForwarded) {
      val fwdDate = runCatching { LocalDate.parse(record.forwardedToDate) }.getOrNull()
      val fwdShift = record.forwardedToShiftEnum
      if (fwdDate != null && fwdShift != null) return fwdDate to fwdShift
    }
    val baseDate = runCatching { LocalDate.parse(record.date) }.getOrNull() ?: return null
    return baseDate to record.shiftTypeEnum
  }

  /**
   * True if this handover note should appear in the active shift's "For This Shift" board:
   * - Targeted directly at the active shift (whether pending or completed in this shift), OR
   * - Targeted at ANY earlier shift and NOT yet marked complete (automatic carry-forward!).
   */
  fun isHandoverActiveForShift(
    record: ShiftHandoverRecord,
    activeShiftDate: LocalDate,
    activeShift: ShiftType
  ): Boolean {
    val (targetDate, targetShift) = effectiveTarget(record) ?: return false
    val targetOrd = shiftOrdinal(targetDate, targetShift)
    val activeOrd = shiftOrdinal(activeShiftDate, activeShift)
    return targetOrd == activeOrd || (targetOrd < activeOrd && !record.isCompleted)
  }

  fun isHandoverAutoCarriedForward(
    record: ShiftHandoverRecord,
    activeShiftDate: LocalDate,
    activeShift: ShiftType
  ): Boolean {
    if (record.isCompleted) return false
    val (targetDate, targetShift) = effectiveTarget(record) ?: return false
    return shiftOrdinal(targetDate, targetShift) < shiftOrdinal(activeShiftDate, activeShift)
  }

  fun isHandoverOutgoingForShift(
    record: ShiftHandoverRecord,
    activeShiftDate: LocalDate,
    activeShift: ShiftType
  ): Boolean {
    val activeDateStr = activeShiftDate.toString()
    if (record.date == activeDateStr && record.fromShiftEnum == activeShift) return true
    val (nextDate, nextShift) = nextShiftDateAndType(activeShiftDate, activeShift)
    val (targetDate, targetShift) = effectiveTarget(record) ?: return false
    return record.isExplicitlyForwarded && targetDate == nextDate && targetShift == nextShift
  }

  fun canForwardHandover(
    record: ShiftHandoverRecord,
    activeShiftDate: LocalDate,
    activeShift: ShiftType
  ): Boolean {
    if (record.isCompleted) return false
    val (targetDate, targetShift) = effectiveTarget(record) ?: return false
    return shiftOrdinal(targetDate, targetShift) <= shiftOrdinal(activeShiftDate, activeShift)
  }

  /**
   * True if this shunting instruction should appear in the ShiftIncharge's "This Shift" board:
   * - Targeted directly at the active shift (pending or completed), OR
   * - Targeted at ANY earlier shift and NOT yet marked complete (automatic carry-forward!).
   */
  fun isShuntingActiveForShift(
    record: ShuntingInstructionRecord,
    activeShiftDate: LocalDate,
    activeShift: ShiftType
  ): Boolean {
    val (targetDate, targetShift) = effectiveTarget(record) ?: return false
    val targetOrd = shiftOrdinal(targetDate, targetShift)
    val activeOrd = shiftOrdinal(activeShiftDate, activeShift)
    return targetOrd == activeOrd || (targetOrd < activeOrd && !record.isCompleted)
  }

  fun isShuntingAutoCarriedForward(
    record: ShuntingInstructionRecord,
    activeShiftDate: LocalDate,
    activeShift: ShiftType
  ): Boolean {
    if (record.isCompleted) return false
    val (targetDate, targetShift) = effectiveTarget(record) ?: return false
    return shiftOrdinal(targetDate, targetShift) < shiftOrdinal(activeShiftDate, activeShift)
  }

  fun isShuntingForNextShift(
    record: ShuntingInstructionRecord,
    activeShiftDate: LocalDate,
    activeShift: ShiftType
  ): Boolean {
    val (nextDate, nextShift) = nextShiftDateAndType(activeShiftDate, activeShift)
    val (targetDate, targetShift) = effectiveTarget(record) ?: return false
    return targetDate == nextDate && targetShift == nextShift
  }

  fun canForwardShunting(
    record: ShuntingInstructionRecord,
    activeShiftDate: LocalDate,
    activeShift: ShiftType
  ): Boolean {
    if (record.isCompleted) return false
    val (targetDate, targetShift) = effectiveTarget(record) ?: return false
    return shiftOrdinal(targetDate, targetShift) <= shiftOrdinal(activeShiftDate, activeShift)
  }
}
