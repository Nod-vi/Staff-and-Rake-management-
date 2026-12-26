package com.example.domain

import com.example.model.DutyArea
import com.example.model.LeaveRecord
import com.example.model.ReferenceSlotEntry
import com.example.model.ReferenceSlotSpec
import com.example.model.ReferenceWeekDay
import com.example.model.ShiftSlotAssignment
import com.example.model.ShiftSlotSpec
import com.example.model.ShiftType
import com.example.model.SlotRoleType
import com.example.model.StaffMember
import com.example.model.WeeklyRestDay
import com.example.model.isMedDutyActive
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

enum class ConflictReason(val label: String, val isHardExclusion: Boolean) {
  ON_LEAVE("On approved leave", true),
  SUPERVISORY_ONLY("Supervisory (SSE/JE) — Non-duty", false),
  WEEKLY_REST("Scheduled weekly rest day", false),
  REQUIRES_POINTSMAN("Slot requires Pointsman certification", false),
  REQUIRES_SHUNTER("Slot requires Shunter designation", true),
  SHUNTER_ONLY("Shunter can only be assigned to Shunter slots", true),
  DUTY_AREA_MISMATCH("Not qualified for this duty area", false),
  SAME_SHIFT_DUPLICATE("Already assigned in this shift", false),
  CONSECUTIVE_SHIFT_REST("Already assigned for this duty day / mandatory rest violation", false)
}

data class CandidateEvaluation(
  val staff: StaffMember,
  val conflicts: List<ConflictReason>,
  val weeklyShiftCount: Int
) {
  val isFullyEligible: Boolean get() = conflicts.isEmpty()
  val isOnLeave: Boolean get() = conflicts.any { it == ConflictReason.ON_LEAVE }
  val primaryConflictLabel: String?
    get() = conflicts.firstOrNull()?.label
}

data class ShiftCoverageSummary(
  val shiftType: ShiftType,
  val pointsmanFilled: Int,
  val pointsmanTarget: Int,
  val shedFilled: Int,
  val shedMinTarget: Int,
  val shedMaxTarget: Int,
  val stationFilled: Int,
  val stationTarget: Int,
  val medActive: Boolean,
  val medFilled: Int,
  val medTarget: Int,
  val shunterFilled: Int = 0
) {
  val isPointsmanCompliant: Boolean get() = pointsmanFilled >= pointsmanTarget
  val isShedCompliant: Boolean get() = shedFilled in shedMinTarget..shedMaxTarget
  val isStationCompliant: Boolean get() = stationFilled == stationTarget
  val isMedCompliant: Boolean get() = !medActive || medFilled == medTarget
  val isFullyCompliant: Boolean
    get() = isPointsmanCompliant && isShedCompliant && isStationCompliant && isMedCompliant
}

data class UnassignedStaffCheckResult(
  val unassignedStaff: List<StaffMember>,
  val alreadyOnLeaveCount: Int,
  val alreadyOnRestCount: Int,
  val assignedStaffCount: Int
)

object ShiftSchedulerEngine {
  const val SHUNTER_SLOT_INDEX = 6
  const val DEFAULT_GENERAL_STAFF_SLOTS = 3
  const val MAX_GENERAL_STAFF_SLOTS = 20

  fun isGeneralStaffSlotIndex(slotIndex: Int): Boolean =
    slotIndex in 0..25 && slotIndex != SHUNTER_SLOT_INDEX

  fun generalStaffDisplayNumber(slotIndex: Int): Int =
    if (slotIndex < SHUNTER_SLOT_INDEX) slotIndex + 1 else slotIndex

  fun resolveGeneralStaffSlotIndices(extraIndices: Collection<Int> = emptyList()): List<Int> {
    val indices = LinkedHashSet<Int>()
    for (i in 0 until DEFAULT_GENERAL_STAFF_SLOTS) {
      indices += i
    }
    extraIndices.filter(::isGeneralStaffSlotIndex).sorted().forEach { indices += it }
    return indices.sorted()
  }

  fun nextGeneralStaffSlotIndex(existingIndices: Collection<Int>): Int? {
    val resolved = resolveGeneralStaffSlotIndices(existingIndices)
    if (resolved.size >= MAX_GENERAL_STAFF_SLOTS) return null
    val used = resolved.toHashSet()
    for (candidate in 0..25) {
      if (candidate != SHUNTER_SLOT_INDEX && candidate !in used) {
        return candidate
      }
    }
    return null
  }

  fun buildGeneralStaffSlotSpec(dateStr: String, slotIndex: Int): ShiftSlotSpec {
    return ShiftSlotSpec(
      date = dateStr,
      shiftType = ShiftType.SHIFT_08_17,
      dutyArea = DutyArea.SHED,
      roleType = SlotRoleType.GENERAL_DUTY,
      slotIndex = slotIndex,
      label = "General Staff ${generalStaffDisplayNumber(slotIndex)} (Optional)",
      isRequired = false
    )
  }

  fun buildGeneralStaffReferenceSlotSpec(dayOfWeek: DayOfWeek, slotIndex: Int): ReferenceSlotSpec {
    return ReferenceSlotSpec(
      dayOfWeek = dayOfWeek,
      shiftType = ShiftType.SHIFT_08_17,
      dutyArea = DutyArea.SHED,
      roleType = SlotRoleType.GENERAL_DUTY,
      slotIndex = slotIndex,
      label = "General Staff ${generalStaffDisplayNumber(slotIndex)} (Optional)",
      isRequired = false
    )
  }

  /**
   * Checks all operational duty staff (!isSupervisory) for [dutyDate] against [workingAssignments]
   * and approved [leaves]. Any operational staff member who is neither assigned in [dutyDate]'s
   * operational cycle, nor covered by an approved leave, nor on their scheduled weekly rest day
   * is returned in [UnassignedStaffCheckResult.unassignedStaff].
   */
  fun findUnassignedDutyStaffForDate(
    dutyDate: LocalDate,
    staffList: List<StaffMember>,
    workingAssignments: List<ShiftSlotAssignment>,
    leaves: List<LeaveRecord>
  ): UnassignedStaffCheckResult {
    val dutyDateStr = dutyDate.toString()
    val assignedStaffIds = workingAssignments
      .asSequence()
      .filter { it.dutyDateStr == dutyDateStr && it.staffId.isNotBlank() }
      .mapTo(HashSet()) { it.staffId }
    val onLeaveStaffIds = leaves
      .asSequence()
      .filter { it.isBlockingDate(dutyDateStr) }
      .mapTo(HashSet()) { it.staffId }

    val unassigned = mutableListOf<StaffMember>()
    var assignedCount = 0
    var leaveCount = 0
    var restCount = 0

    staffList
      .asSequence()
      .filter { !it.isSupervisory }
      .sortedWith(compareBy<StaffMember>({ it.serialNo }, { it.name }))
      .forEach { staff ->
        when {
          staff.id in assignedStaffIds -> assignedCount++
          staff.id in onLeaveStaffIds -> leaveCount++
          staff.restDayEnum.dayOfWeek == dutyDate.dayOfWeek -> restCount++
          else -> unassigned += staff
        }
      }

    return UnassignedStaffCheckResult(
      unassignedStaff = unassigned,
      alreadyOnLeaveCount = leaveCount,
      alreadyOnRestCount = restCount,
      assignedStaffCount = assignedCount
    )
  }

  fun buildDaySlots(
    date: LocalDate,
    extraGeneralSlotIndices: Collection<Int> = emptyList()
  ): List<ShiftSlotSpec> {
    val slots = mutableListOf<ShiftSlotSpec>()
    ShiftType.entries.forEach { shift ->
      slots += buildSlotsForShift(date, shift, extraGeneralSlotIndices)
    }
    return slots
  }

  /**
   * Builds the operational duty cycle for [dutyDate]:
   * starts with previous day's 22/06 night shift (e.g. 16th 22/06 for 17th duty),
   * followed by [dutyDate]'s 06/14, 14/22, and 08/17 shifts.
   */
  fun buildDutyDaySlots(
    dutyDate: LocalDate,
    extraGeneralSlotIndices: Collection<Int> = emptyList()
  ): List<ShiftSlotSpec> {
    val slots = mutableListOf<ShiftSlotSpec>()
    ShiftType.entries.forEach { shift ->
      slots += buildSlotsForShift(shift.startDateForDutyDate(dutyDate), shift, extraGeneralSlotIndices)
    }
    return slots
  }

  fun buildSlotsForShift(
    date: LocalDate,
    shift: ShiftType,
    extraGeneralSlotIndices: Collection<Int> = emptyList()
  ): List<ShiftSlotSpec> {
    val dateStr = date.toString()
    val slots = mutableListOf<ShiftSlotSpec>()
    if (shift.isGeneralShift) {
      // Dedicated optional Shunter slot in General Shift (08/17)
      slots += ShiftSlotSpec(
        date = dateStr,
        shiftType = shift,
        dutyArea = DutyArea.SHED,
        roleType = SlotRoleType.SHUNTER,
        slotIndex = SHUNTER_SLOT_INDEX,
        label = "General Shunter (Optional)",
        isRequired = false
      )
      // General Shift (08/17): 0 to 3 default personnel + any dynamically added general fields
      resolveGeneralStaffSlotIndices(extraGeneralSlotIndices).forEach { idx ->
        slots += buildGeneralStaffSlotSpec(dateStr, idx)
      }
    } else {
      // Dedicated Pointsman slot (1 per shift)
      slots += ShiftSlotSpec(
        date = dateStr,
        shiftType = shift,
        dutyArea = DutyArea.SHED,
        roleType = SlotRoleType.POINTSMAN,
        slotIndex = 0,
        label = "Shed Pointsman",
        isRequired = true
      )
      // Dedicated Shunter slot (1 per shift, similar to Pointsman)
      slots += ShiftSlotSpec(
        date = dateStr,
        shiftType = shift,
        dutyArea = DutyArea.SHED,
        roleType = SlotRoleType.SHUNTER,
        slotIndex = SHUNTER_SLOT_INDEX,
        label = "Shed Shunter",
        isRequired = false
      )
      // Other than Pointsman & Shunter: 3 to 5 personnel in Shed per shift
      for (idx in 1..3) {
        slots += ShiftSlotSpec(
          date = dateStr,
          shiftType = shift,
          dutyArea = DutyArea.SHED,
          roleType = SlotRoleType.GENERAL_DUTY,
          slotIndex = idx,
          label = "Shed Duty $idx",
          isRequired = true
        )
      }
      for (idx in 4..5) {
        slots += ShiftSlotSpec(
          date = dateStr,
          shiftType = shift,
          dutyArea = DutyArea.SHED,
          roleType = SlotRoleType.GENERAL_DUTY,
          slotIndex = idx,
          label = "Shed Duty $idx (Optional)",
          isRequired = false
        )
      }

      // Station Duty: 2 personnel per shift (SC for 06/14 and 14/22; UR for 22/06)
      val stationArea = shift.stationArea
      if (stationArea != null) {
        for (idx in 0..1) {
          slots += ShiftSlotSpec(
            date = dateStr,
            shiftType = shift,
            dutyArea = stationArea,
            roleType = SlotRoleType.GENERAL_DUTY,
            slotIndex = idx,
            label = "${stationArea.label} ${idx + 1}",
            isRequired = true
          )
        }
      }

      // Medchal (MED) Station Duty: 1 Station-qualified person in 22/06 Night Shift Mon Night – Thu Night only
      if (shift == ShiftType.SHIFT_22_06 && date.isMedDutyActive()) {
        slots += ShiftSlotSpec(
          date = dateStr,
          shiftType = shift,
          dutyArea = DutyArea.STATION_MED,
          roleType = SlotRoleType.GENERAL_DUTY,
          slotIndex = 0,
          label = "Medchal (MED) (Mon–Thu Night)",
          isRequired = true
        )
      }
    }
    return slots
  }

  fun evaluateCandidatesForSlot(
    slot: ShiftSlotSpec,
    staffList: List<StaffMember>,
    assignments: List<ShiftSlotAssignment>,
    leaves: List<LeaveRecord>
  ): List<CandidateEvaluation> {
    val targetDate = LocalDate.parse(slot.date)
    val dutyDate = slot.shiftType.dutyDateForStartDate(targetDate)
    val dutyDateStr = dutyDate.toString()
    val weekStart = dutyDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekEnd = weekStart.plusDays(6)
    val weekStartStr = weekStart.toString()
    val weekEndStr = weekEnd.toString()
    val prevDateStr = targetDate.minusDays(1).toString()
    val nextDateStr = targetDate.plusDays(1).toString()

    val weeklyCountByStaff = HashMap<String, Int>(staffList.size * 2)
    val relevantAssignmentsByStaff = HashMap<String, MutableList<ShiftSlotAssignment>>(staffList.size * 2)
    for (a in assignments) {
      if (a.dutyDateStr in weekStartStr..weekEndStr) {
        weeklyCountByStaff[a.staffId] = (weeklyCountByStaff[a.staffId] ?: 0) + 1
      }
      if (a.id != slot.documentId && (a.date == slot.date || a.date == prevDateStr || a.date == nextDateStr)) {
        relevantAssignmentsByStaff.getOrPut(a.staffId) { ArrayList(3) }.add(a)
      }
    }

    val leavesByStaff = HashMap<String, MutableList<LeaveRecord>>()
    for (l in leaves) {
      if (l.isBlockingDate(dutyDateStr)) {
        leavesByStaff.getOrPut(l.staffId) { ArrayList(1) }.add(l)
      }
    }

    val dutyStaff = staffList.filter { staff ->
      if (slot.roleType == SlotRoleType.SHUNTER) {
        staff.isShunter
      } else {
        !staff.isSupervisory && !staff.isShunter
      }
    }

    return dutyStaff
      .map { staff ->
        val conflicts = detectConflictsIndexed(
          staff = staff,
          slot = slot,
          dutyDate = dutyDate,
          prevDateStr = prevDateStr,
          nextDateStr = nextDateStr,
          staffRelevantAssignments = relevantAssignmentsByStaff[staff.id] ?: emptyList(),
          hasActiveLeaveToday = leavesByStaff.containsKey(staff.id)
        )
        CandidateEvaluation(
          staff = staff,
          conflicts = conflicts,
          weeklyShiftCount = weeklyCountByStaff[staff.id] ?: 0
        )
      }
      .sortedWith(
        compareBy<CandidateEvaluation>(
          { !it.isFullyEligible },
          { if (slot.roleType == SlotRoleType.SHUNTER) !it.staff.isShunter else false },
          { it.isOnLeave },
          { it.conflicts.size },
          { it.weeklyShiftCount },
          { it.staff.serialNo }
        )
      )
  }

  fun detectConflicts(
    staff: StaffMember,
    slot: ShiftSlotSpec,
    targetDate: LocalDate,
    assignments: List<ShiftSlotAssignment>,
    leaves: List<LeaveRecord>
  ): List<ConflictReason> {
    val dateStr = slot.date
    val dutyDate = slot.shiftType.dutyDateForStartDate(targetDate)
    val dutyDateStr = dutyDate.toString()
    val prevDateStr = targetDate.minusDays(1).toString()
    val nextDateStr = targetDate.plusDays(1).toString()
    val relevant = assignments.filter {
      it.id != slot.documentId &&
        it.staffId == staff.id &&
        (it.date == dateStr || it.date == prevDateStr || it.date == nextDateStr)
    }
    val hasLeave = leaves.any { it.staffId == staff.id && it.isBlockingDate(dutyDateStr) }
    return detectConflictsIndexed(
      staff = staff,
      slot = slot,
      dutyDate = dutyDate,
      prevDateStr = prevDateStr,
      nextDateStr = nextDateStr,
      staffRelevantAssignments = relevant,
      hasActiveLeaveToday = hasLeave
    )
  }

  private fun detectConflictsIndexed(
    staff: StaffMember,
    slot: ShiftSlotSpec,
    dutyDate: LocalDate,
    prevDateStr: String,
    nextDateStr: String,
    staffRelevantAssignments: List<ShiftSlotAssignment>,
    hasActiveLeaveToday: Boolean
  ): List<ConflictReason> {
    val conflicts = ArrayList<ConflictReason>(3)
    val dateStr = slot.date

    if (hasActiveLeaveToday) {
      conflicts += ConflictReason.ON_LEAVE
    }
    if (staff.isSupervisory) {
      conflicts += ConflictReason.SUPERVISORY_ONLY
    }
    if (staff.restDayEnum.dayOfWeek == dutyDate.dayOfWeek) {
      conflicts += ConflictReason.WEEKLY_REST
    }

    // Pointsman role strictly requires Pointsman competency;
    // Pointsmen are also permitted in Shed/Station/General roles if qualified via shedDuty / stationDuty.
    if (slot.roleType == SlotRoleType.POINTSMAN && !staff.isPointsman) {
      conflicts += ConflictReason.REQUIRES_POINTSMAN
    }

    // Shunter slots strictly require Shunter-designation staff, and Shunter staff can ONLY
    // be assigned to Shunter slots (never Shed, Station, Pointsman, or regular General Shift).
    if (staff.isShunter) {
      if (slot.roleType != SlotRoleType.SHUNTER) {
        conflicts += ConflictReason.SHUNTER_ONLY
      }
    } else if (slot.roleType == SlotRoleType.SHUNTER) {
      conflicts += ConflictReason.REQUIRES_SHUNTER
    } else {
      // Duty qualification rules for non-Shunter staff:
      // Shed & General Shift require shedDuty; SC, UR, and MED require stationDuty.
      when (slot.dutyArea) {
        DutyArea.SHED -> if (!staff.shedDuty) conflicts += ConflictReason.DUTY_AREA_MISMATCH
        DutyArea.STATION_SC,
        DutyArea.STATION_UR,
        DutyArea.STATION_MED -> if (!staff.stationDuty) conflicts += ConflictReason.DUTY_AREA_MISMATCH
      }
    }

    // Same shift duplicate check
    if (staffRelevantAssignments.any { it.date == dateStr && it.shiftType == slot.shiftType.name }) {
      conflicts += ConflictReason.SAME_SHIFT_DUPLICATE
    }

    // One assignment per duty day (prev day 22/06 + day 06/14, 14/22, 08/17) + transition rest check.
    // Note: Same calendar date 14/22 or 08/17 (duty date D) and 22/06 (duty date D+1) belong to
    // consecutive duty dates and are explicitly permitted without conflict.
    val hasRestViolation = when (slot.shiftType) {
      ShiftType.SHIFT_22_06 -> staffRelevantAssignments.any {
        it.date == nextDateStr && (
          it.shiftType == ShiftType.SHIFT_06_14.name ||
            it.shiftType == ShiftType.SHIFT_14_22.name ||
            it.shiftType == ShiftType.SHIFT_08_17.name
          )
      }
      ShiftType.SHIFT_06_14 -> staffRelevantAssignments.any {
        (it.date == prevDateStr && it.shiftType == ShiftType.SHIFT_22_06.name) ||
          (it.date == dateStr && (
            it.shiftType == ShiftType.SHIFT_14_22.name ||
              it.shiftType == ShiftType.SHIFT_08_17.name
            ))
      }
      ShiftType.SHIFT_14_22 -> staffRelevantAssignments.any {
        (it.date == prevDateStr && it.shiftType == ShiftType.SHIFT_22_06.name) ||
          (it.date == dateStr && (
            it.shiftType == ShiftType.SHIFT_06_14.name ||
              it.shiftType == ShiftType.SHIFT_08_17.name
            ))
      }
      ShiftType.SHIFT_08_17 -> staffRelevantAssignments.any {
        (it.date == prevDateStr && it.shiftType == ShiftType.SHIFT_22_06.name) ||
          (it.date == dateStr && (
            it.shiftType == ShiftType.SHIFT_06_14.name ||
              it.shiftType == ShiftType.SHIFT_14_22.name
            ))
      }
    }
    if (hasRestViolation) {
      conflicts += ConflictReason.CONSECUTIVE_SHIFT_REST
    }

    return conflicts
  }

  fun suggestReplacements(
    slot: ShiftSlotSpec,
    staffList: List<StaffMember>,
    assignments: List<ShiftSlotAssignment>,
    leaves: List<LeaveRecord>,
    excludeStaffId: String? = null,
    limit: Int = 5
  ): List<CandidateEvaluation> {
    return evaluateCandidatesForSlot(slot, staffList, assignments, leaves)
      .filter { it.staff.id != excludeStaffId && it.isFullyEligible }
      .take(limit)
  }

  fun computeShiftCoverage(
    date: LocalDate,
    assignments: List<ShiftSlotAssignment>
  ): List<ShiftCoverageSummary> {
    val dateStr = date.toString()
    val dayAssignments = assignments.filter { it.date == dateStr }
    val medActive = date.isMedDutyActive()

    return ShiftType.entries.map { shift ->
      computeCoverageForShift(
        shift = shift,
        shiftItems = dayAssignments.filter { it.shiftType == shift.name },
        medActiveForDate = medActive
      )
    }
  }

  /**
   * Computes coverage for the operational duty cycle of [dutyDate]:
   * previous day's 22/06 night shift + [dutyDate]'s 06/14, 14/22, and 08/17 shifts.
   */
  fun computeDutyDayCoverage(
    dutyDate: LocalDate,
    assignments: List<ShiftSlotAssignment>
  ): List<ShiftCoverageSummary> {
    val prevDate = dutyDate.minusDays(1)
    val dutyDateStr = dutyDate.toString()
    val prevDateStr = prevDate.toString()
    val relevant = assignments.filter { it.date == dutyDateStr || it.date == prevDateStr }

    return ShiftType.entries.map { shift ->
      val shiftDate = shift.startDateForDutyDate(dutyDate)
      val shiftDateStr = shiftDate.toString()
      computeCoverageForShift(
        shift = shift,
        shiftItems = relevant.filter { it.date == shiftDateStr && it.shiftType == shift.name },
        medActiveForDate = shiftDate.isMedDutyActive()
      )
    }
  }

  private fun computeCoverageForShift(
    shift: ShiftType,
    shiftItems: List<ShiftSlotAssignment>,
    medActiveForDate: Boolean
  ): ShiftCoverageSummary {
    return if (shift.isGeneralShift) {
      val shunterCount = shiftItems.count {
        it.dutyArea == DutyArea.SHED.name && it.roleType == SlotRoleType.SHUNTER.name
      }
      val generalCount = shiftItems.count {
        it.dutyArea == DutyArea.SHED.name && it.roleType != SlotRoleType.SHUNTER.name
      }
      ShiftCoverageSummary(
        shiftType = shift,
        pointsmanFilled = 0,
        pointsmanTarget = 0,
        shedFilled = generalCount,
        shedMinTarget = 0,
        shedMaxTarget = maxOf(DEFAULT_GENERAL_STAFF_SLOTS, generalCount),
        stationFilled = 0,
        stationTarget = 0,
        medActive = false,
        medFilled = 0,
        medTarget = 0,
        shunterFilled = shunterCount
      )
    } else {
      val pointsmanCount = shiftItems.count {
        it.dutyArea == DutyArea.SHED.name && it.roleType == SlotRoleType.POINTSMAN.name
      }
      val shunterCount = shiftItems.count {
        it.dutyArea == DutyArea.SHED.name && it.roleType == SlotRoleType.SHUNTER.name
      }
      val shedNonPointsmanCount = shiftItems.count {
        it.dutyArea == DutyArea.SHED.name &&
          it.roleType != SlotRoleType.POINTSMAN.name &&
          it.roleType != SlotRoleType.SHUNTER.name
      }
      val stationCount = shift.stationArea?.let { area ->
        shiftItems.count { it.dutyArea == area.name }
      } ?: 0
      val medCount = shiftItems.count { it.dutyArea == DutyArea.STATION_MED.name }

      ShiftCoverageSummary(
        shiftType = shift,
        pointsmanFilled = pointsmanCount,
        pointsmanTarget = 1,
        shedFilled = shedNonPointsmanCount,
        shedMinTarget = 3,
        shedMaxTarget = 5,
        stationFilled = stationCount,
        stationTarget = 2,
        medActive = shift == ShiftType.SHIFT_22_06 && medActiveForDate,
        medFilled = medCount,
        medTarget = if (shift == ShiftType.SHIFT_22_06 && medActiveForDate) 1 else 0,
        shunterFilled = shunterCount
      )
    }
  }

  /**
   * Automatically assigns missing required slots (Pointsman, Station, MED, 3..5 Shed per shift)
   * and optional General Shift (08/17) 0..3 personnel depending on remaining availability.
   */
  fun generateAssignmentsForDates(
    userId: String,
    dates: List<LocalDate>,
    staffList: List<StaffMember>,
    existingAssignments: List<ShiftSlotAssignment>,
    leaves: List<LeaveRecord>,
    overwriteNonOverrides: Boolean = false
  ): List<ShiftSlotAssignment> {
    val slotGroups = dates.map { date -> buildDaySlots(date) }
    val targetSlotIds = slotGroups.flatten().mapTo(HashSet()) { it.documentId }
    return generateAssignmentsForSlotGroups(
      userId = userId,
      slotGroups = slotGroups,
      targetSlotIds = targetSlotIds,
      staffList = staffList,
      existingAssignments = existingAssignments,
      leaves = leaves,
      overwriteNonOverrides = overwriteNonOverrides
    )
  }

  /**
   * Automatically assigns missing slots across operational duty cycles for [dutyDates],
   * where each duty date starts with `(dutyDate - 1) 22/06` followed by `(dutyDate) 06/14, 14/22, 08/17`.
   */
  fun generateAssignmentsForDutyDates(
    userId: String,
    dutyDates: List<LocalDate>,
    staffList: List<StaffMember>,
    existingAssignments: List<ShiftSlotAssignment>,
    leaves: List<LeaveRecord>,
    overwriteNonOverrides: Boolean = false
  ): List<ShiftSlotAssignment> {
    val slotGroups = dutyDates.map { dutyDate -> buildDutyDaySlots(dutyDate) }
    val targetSlotIds = slotGroups.flatten().mapTo(HashSet()) { it.documentId }
    return generateAssignmentsForSlotGroups(
      userId = userId,
      slotGroups = slotGroups,
      targetSlotIds = targetSlotIds,
      staffList = staffList,
      existingAssignments = existingAssignments,
      leaves = leaves,
      overwriteNonOverrides = overwriteNonOverrides
    )
  }

  private fun generateAssignmentsForSlotGroups(
    userId: String,
    slotGroups: List<List<ShiftSlotSpec>>,
    targetSlotIds: Set<String>,
    staffList: List<StaffMember>,
    existingAssignments: List<ShiftSlotAssignment>,
    leaves: List<LeaveRecord>,
    overwriteNonOverrides: Boolean
  ): List<ShiftSlotAssignment> {
    val workingAssignments = if (overwriteNonOverrides) {
      existingAssignments.filter { it.isEmergencyOverride || !targetSlotIds.contains(it.id) }.toMutableList()
    } else {
      existingAssignments.toMutableList()
    }

    val createdOrUpdated = mutableListOf<ShiftSlotAssignment>()

    for (daySlots in slotGroups) {
      val orderedSlots = daySlots.sortedWith(
        compareBy<ShiftSlotSpec>(
          { spec ->
            when {
              spec.roleType == SlotRoleType.POINTSMAN -> 0
              spec.dutyArea == DutyArea.STATION_MED -> 1
              spec.dutyArea == DutyArea.STATION_SC || spec.dutyArea == DutyArea.STATION_UR -> 2
              !spec.shiftType.isGeneralShift && spec.isRequired -> 3
              !spec.shiftType.isGeneralShift && spec.slotIndex == 4 -> 4
              spec.shiftType.isGeneralShift -> 5
              else -> 6
            }
          },
          { it.slotIndex },
          { it.shiftType.ordinal }
        )
      )

      for (slot in orderedSlots) {
        // Shunter is assigned manually per shift by Supervisor/Admin/Storemate so auto-assign
        // preserves existing Shed/Station/Pointsman technician allocation.
        if (slot.roleType == SlotRoleType.SHUNTER) continue
        val docId = slot.documentId
        val alreadyAssigned = workingAssignments.any { it.id == docId }
        if (alreadyAssigned) continue

        val candidates = evaluateCandidatesForSlot(slot, staffList, workingAssignments, leaves)
          .filter { it.isFullyEligible }
          .sortedWith(
            compareBy<CandidateEvaluation>(
              { it.weeklyShiftCount },
              // For non-Pointsman slots, prefer non-Pointsman staff first so Pointsmen remain available for Pointsman slots
              {
                if (slot.roleType != SlotRoleType.POINTSMAN && it.staff.isPointsman) 1 else 0
              },
              // For Station/MED slots, prefer Station-only staff first so Dual staff remain available for Shed
              {
                if (slot.dutyArea != DutyArea.SHED && it.staff.shedDuty) 1 else 0
              },
              // For Shed/General slots, prefer Shed-only staff first so Dual staff remain available for Station
              {
                if (slot.dutyArea == DutyArea.SHED && it.staff.stationDuty) 1 else 0
              },
              { it.staff.serialNo }
            )
          )

        val chosen = candidates.firstOrNull()?.staff ?: continue
        val newAssignment = ShiftSlotAssignment(
          id = docId,
          userId = userId,
          date = slot.date,
          shiftType = slot.shiftType.name,
          dutyArea = slot.dutyArea.name,
          roleType = slot.roleType.name,
          slotIndex = slot.slotIndex.toLong(),
          staffId = chosen.id,
          staffName = chosen.name,
          isEmergencyOverride = false,
          overrideReason = ""
        )
        workingAssignments += newAssignment
        createdOrUpdated += newAssignment
      }
    }

    return createdOrUpdated
  }

  /**
   * Distributes staggered weekly rest days fairly across active duty staff.
   */
  fun computeBalancedRestDays(staffList: List<StaffMember>): Map<String, WeeklyRestDay> {
    val active = staffList.filter { !it.isSupervisory }
    val days = listOf(
      WeeklyRestDay.SUNDAY,
      WeeklyRestDay.MONDAY,
      WeeklyRestDay.TUESDAY,
      WeeklyRestDay.WEDNESDAY,
      WeeklyRestDay.THURSDAY,
      WeeklyRestDay.FRIDAY,
      WeeklyRestDay.SATURDAY
    )
    val pointsmen = active.filter { it.isPointsman }
    val stationNonPm = active.filter { !it.isPointsman && it.stationDuty }
    val shedOnly = active.filter { !it.isPointsman && !it.stationDuty }

    val result = mutableMapOf<String, WeeklyRestDay>()
    listOf(pointsmen, stationNonPm, shedOnly).forEach { group ->
      group.forEachIndexed { index, member ->
        result[member.id] = days[index % days.size]
      }
    }
    return result
  }

  /**
   * Copies shift assignments from exactly 7 days earlier (same weekday of last week)
   * into [dutyDates].
   * - If a staff member from last week (or already occupying the target slot) is on approved
   *   leave on that target date, the slot is vacated and recorded in [CopyFromLastWeekResult.vacatedDueToLeave]
   *   so the UI can clearly indicate why the place was vacated.
   * - Otherwise skips already-occupied slots (unless [overwriteExisting] is true), removed staff,
   *   or staff already assigned in that duty cycle.
   */
  fun copyAssignmentsFromLastWeek(
    userId: String,
    dutyDates: List<LocalDate>,
    staffList: List<StaffMember>,
    existingAssignments: List<ShiftSlotAssignment>,
    leaves: List<LeaveRecord>,
    overwriteExisting: Boolean = false
  ): CopyFromLastWeekResult {
    val staffById = staffList.associateBy { it.id }
    val existingById = existingAssignments.associateBy { it.id }
    val existingByComposite = existingAssignments.associateBy {
      "${it.date}|${it.shiftType}|${it.dutyArea}|${it.slotIndex}"
    }
    val occupiedSlotIds = existingAssignments.mapTo(HashSet()) { it.id }

    val copied = mutableListOf<ShiftSlotAssignment>()
    val vacatedDueToLeave = mutableListOf<VacatedLeaveSlotInfo>()
    val slotIdsToVacate = LinkedHashSet<String>()
    var sourceFoundCount = 0
    var skippedAlreadyFilled = 0
    var skippedOnLeave = 0
    var skippedDuplicateStaff = 0
    var skippedMissingStaff = 0

    fun findBlockingLeave(staffId: String, slotDateStr: String, dutyDateStr: String): LeaveRecord? =
      leaves.firstOrNull { leave ->
        leave.staffId == staffId &&
          (leave.isBlockingDate(slotDateStr) || leave.isBlockingDate(dutyDateStr))
      }

    fun formatLeaveRange(leave: LeaveRecord): String =
      if (leave.startDate == leave.endDate || leave.endDate.isBlank()) leave.startDate
      else "${leave.startDate} to ${leave.endDate}"

    dutyDates.sorted().forEach { dutyDate ->
      val dutyDateStr = dutyDate.toString()
      val prevWeekGeneralDateStr = dutyDate.minusDays(7).toString()
      val extraGeneralIndices = existingAssignments
        .filter {
          it.shiftType == ShiftType.SHIFT_08_17.name &&
            it.roleType != SlotRoleType.SHUNTER.name &&
            (it.date == dutyDateStr || it.date == prevWeekGeneralDateStr)
        }
        .map { it.slotIndex.toInt() }
      val slots = buildDutyDaySlots(dutyDate, extraGeneralIndices)
      val assignedStaffInCycle = existingAssignments
        .filter { !overwriteExisting && it.dutyDateStr == dutyDateStr && it.staffId.isNotBlank() }
        .mapTo(HashSet()) { it.staffId }

      // First vacate any existing target-day assignment whose assigned staff is on blocking leave
      slots.forEach { slot ->
        val currentTarget = existingById[slot.documentId] ?: return@forEach
        if (currentTarget.staffId.isBlank()) return@forEach
        val targetBlockingLeave = findBlockingLeave(currentTarget.staffId, slot.date, dutyDateStr)
        if (targetBlockingLeave != null) {
          slotIdsToVacate += slot.documentId
          occupiedSlotIds -= slot.documentId
          assignedStaffInCycle -= currentTarget.staffId
          val staffName = staffById[currentTarget.staffId]?.name
            ?: currentTarget.staffName.ifBlank { targetBlockingLeave.staffName }
          vacatedDueToLeave += VacatedLeaveSlotInfo(
            slotId = slot.documentId,
            dutyDate = dutyDateStr,
            slotDate = slot.date,
            shiftType = slot.shiftType,
            dutyArea = slot.dutyArea,
            slotLabel = slot.label,
            staffId = currentTarget.staffId,
            staffName = staffName,
            leaveTypeCode = targetBlockingLeave.leaveTypeEnum.code,
            leaveRange = formatLeaveRange(targetBlockingLeave)
          )
        }
      }

      slots.forEach { slot ->
        val targetSlotDate = runCatching { LocalDate.parse(slot.date) }.getOrNull() ?: return@forEach
        val sourceSlotDateStr = targetSlotDate.minusDays(7).toString()
        val sourceDocId = slot.copy(date = sourceSlotDateStr).documentId
        val sourceAssignment = existingById[sourceDocId]
          ?: existingByComposite["$sourceSlotDateStr|${slot.shiftType.name}|${slot.dutyArea.name}|${slot.slotIndex}"]
          ?: return@forEach

        sourceFoundCount++

        if (!overwriteExisting && slot.documentId in occupiedSlotIds) {
          skippedAlreadyFilled++
          return@forEach
        }

        val staff = staffById[sourceAssignment.staffId]
        if (staff == null) {
          skippedMissingStaff++
          return@forEach
        }

        val blockingLeave = findBlockingLeave(staff.id, slot.date, dutyDateStr)
        if (blockingLeave != null) {
          skippedOnLeave++
          if (vacatedDueToLeave.none { it.slotId == slot.documentId }) {
            vacatedDueToLeave += VacatedLeaveSlotInfo(
              slotId = slot.documentId,
              dutyDate = dutyDateStr,
              slotDate = slot.date,
              shiftType = slot.shiftType,
              dutyArea = slot.dutyArea,
              slotLabel = slot.label,
              staffId = staff.id,
              staffName = staff.name,
              leaveTypeCode = blockingLeave.leaveTypeEnum.code,
              leaveRange = formatLeaveRange(blockingLeave)
            )
          }
          return@forEach
        }

        if (staff.id in assignedStaffInCycle) {
          skippedDuplicateStaff++
          return@forEach
        }

        val copiedAssignment = ShiftSlotAssignment(
          id = slot.documentId,
          userId = userId,
          date = slot.date,
          shiftType = slot.shiftType.name,
          dutyArea = slot.dutyArea.name,
          roleType = slot.roleType.name,
          slotIndex = slot.slotIndex.toLong(),
          staffId = staff.id,
          staffName = staff.name,
          isEmergencyOverride = false,
          overrideReason = ""
        )
        copied += copiedAssignment
        occupiedSlotIds += slot.documentId
        assignedStaffInCycle += staff.id
      }
    }

    return CopyFromLastWeekResult(
      assignments = copied,
      sourceFoundCount = sourceFoundCount,
      skippedAlreadyFilledCount = skippedAlreadyFilled,
      skippedOnLeaveCount = skippedOnLeave,
      skippedDuplicateStaffCount = skippedDuplicateStaff,
      skippedMissingStaffCount = skippedMissingStaff,
      vacatedDueToLeave = vacatedDueToLeave,
      slotIdsToVacate = slotIdsToVacate.toList()
    )
  }

  fun buildReferenceDaySlots(
    dayOfWeek: DayOfWeek,
    extraGeneralSlotIndices: Collection<Int> = emptyList()
  ): List<ReferenceSlotSpec> {
    val slots = mutableListOf<ReferenceSlotSpec>()
    ShiftType.entries.forEach { shift ->
      slots += buildReferenceSlotsForShift(dayOfWeek, shift, extraGeneralSlotIndices)
    }
    return slots
  }

  fun buildReferenceSlotsForShift(
    dayOfWeek: DayOfWeek,
    shift: ShiftType,
    extraGeneralSlotIndices: Collection<Int> = emptyList()
  ): List<ReferenceSlotSpec> {
    val slots = mutableListOf<ReferenceSlotSpec>()
    if (shift.isGeneralShift) {
      slots += ReferenceSlotSpec(
        dayOfWeek = dayOfWeek,
        shiftType = shift,
        dutyArea = DutyArea.SHED,
        roleType = SlotRoleType.SHUNTER,
        slotIndex = SHUNTER_SLOT_INDEX,
        label = "General Shunter (Optional)",
        isRequired = false
      )
      resolveGeneralStaffSlotIndices(extraGeneralSlotIndices).forEach { idx ->
        slots += buildGeneralStaffReferenceSlotSpec(dayOfWeek, idx)
      }
    } else {
      slots += ReferenceSlotSpec(
        dayOfWeek = dayOfWeek,
        shiftType = shift,
        dutyArea = DutyArea.SHED,
        roleType = SlotRoleType.POINTSMAN,
        slotIndex = 0,
        label = "Shed Pointsman",
        isRequired = true
      )
      slots += ReferenceSlotSpec(
        dayOfWeek = dayOfWeek,
        shiftType = shift,
        dutyArea = DutyArea.SHED,
        roleType = SlotRoleType.SHUNTER,
        slotIndex = SHUNTER_SLOT_INDEX,
        label = "Shed Shunter",
        isRequired = false
      )
      for (idx in 1..3) {
        slots += ReferenceSlotSpec(
          dayOfWeek = dayOfWeek,
          shiftType = shift,
          dutyArea = DutyArea.SHED,
          roleType = SlotRoleType.GENERAL_DUTY,
          slotIndex = idx,
          label = "Shed Duty $idx",
          isRequired = true
        )
      }
      for (idx in 4..5) {
        slots += ReferenceSlotSpec(
          dayOfWeek = dayOfWeek,
          shiftType = shift,
          dutyArea = DutyArea.SHED,
          roleType = SlotRoleType.GENERAL_DUTY,
          slotIndex = idx,
          label = "Shed Duty $idx (Optional)",
          isRequired = false
        )
      }
      val stationArea = shift.stationArea
      if (stationArea != null) {
        for (idx in 0..1) {
          slots += ReferenceSlotSpec(
            dayOfWeek = dayOfWeek,
            shiftType = shift,
            dutyArea = stationArea,
            roleType = SlotRoleType.GENERAL_DUTY,
            slotIndex = idx,
            label = "${stationArea.label} ${idx + 1}",
            isRequired = true
          )
        }
      }
      if (shift == ShiftType.SHIFT_22_06 && dayOfWeek.isMedDutyActive()) {
        slots += ReferenceSlotSpec(
          dayOfWeek = dayOfWeek,
          shiftType = shift,
          dutyArea = DutyArea.STATION_MED,
          roleType = SlotRoleType.GENERAL_DUTY,
          slotIndex = 0,
          label = "Medchal (MED) (Mon–Thu Night)",
          isRequired = true
        )
      }
    }
    return slots
  }

  /**
   * Evaluates staff suitability for a fixed Sun–Sat Reference Week slot.
   * Reference Week is intentionally unaffected by leaves and live daily shifts allocation.
   */
  fun evaluateCandidatesForReferenceSlot(
    slot: ReferenceSlotSpec,
    staffList: List<StaffMember>,
    referenceDays: List<ReferenceWeekDay>
  ): List<CandidateEvaluation> {
    val dutyDayOfWeek = if (slot.shiftType == ShiftType.SHIFT_22_06) slot.dayOfWeek.plus(1) else slot.dayOfWeek
    val prevDay = slot.dayOfWeek.minus(1)
    val nextDay = slot.dayOfWeek.plus(1)

    val allEntries = referenceDays.flatMap { it.slots }.filter { it.staffId.isNotBlank() }
    val weeklyCountByStaff = HashMap<String, Int>(staffList.size * 2)
    val relevantEntriesByStaff = HashMap<String, MutableList<ReferenceSlotEntry>>(staffList.size * 2)
    allEntries.forEach { entry ->
      weeklyCountByStaff[entry.staffId] = (weeklyCountByStaff[entry.staffId] ?: 0) + 1
      if (entry.slotId != slot.slotId && (entry.dayOfWeekEnum == slot.dayOfWeek || entry.dayOfWeekEnum == prevDay || entry.dayOfWeekEnum == nextDay)) {
        relevantEntriesByStaff.getOrPut(entry.staffId) { ArrayList(3) }.add(entry)
      }
    }

    val dutyStaff = staffList.filter { staff ->
      if (slot.roleType == SlotRoleType.SHUNTER) {
        staff.isShunter
      } else {
        !staff.isSupervisory && !staff.isShunter
      }
    }

    return dutyStaff.map { staff ->
      val staffEntries = relevantEntriesByStaff[staff.id] ?: emptyList()
      val conflicts = ArrayList<ConflictReason>(3)
      if (staff.isSupervisory) {
        conflicts += ConflictReason.SUPERVISORY_ONLY
      }
      if (staff.restDayEnum.dayOfWeek == dutyDayOfWeek) {
        conflicts += ConflictReason.WEEKLY_REST
      }
      if (slot.roleType == SlotRoleType.POINTSMAN && !staff.isPointsman) {
        conflicts += ConflictReason.REQUIRES_POINTSMAN
      }
      if (staff.isShunter) {
        if (slot.roleType != SlotRoleType.SHUNTER) conflicts += ConflictReason.SHUNTER_ONLY
      } else if (slot.roleType == SlotRoleType.SHUNTER) {
        conflicts += ConflictReason.REQUIRES_SHUNTER
      } else {
        when (slot.dutyArea) {
          DutyArea.SHED -> if (!staff.shedDuty) conflicts += ConflictReason.DUTY_AREA_MISMATCH
          DutyArea.STATION_SC,
          DutyArea.STATION_UR,
          DutyArea.STATION_MED -> if (!staff.stationDuty) conflicts += ConflictReason.DUTY_AREA_MISMATCH
        }
      }
      if (staffEntries.any { it.dayOfWeekEnum == slot.dayOfWeek && it.shiftTypeEnum == slot.shiftType }) {
        conflicts += ConflictReason.SAME_SHIFT_DUPLICATE
      }
      val hasRestViolation = when (slot.shiftType) {
        ShiftType.SHIFT_22_06 -> staffEntries.any {
          it.dayOfWeekEnum == nextDay && (
            it.shiftTypeEnum == ShiftType.SHIFT_06_14 ||
              it.shiftTypeEnum == ShiftType.SHIFT_14_22 ||
              it.shiftTypeEnum == ShiftType.SHIFT_08_17
            )
        }
        ShiftType.SHIFT_06_14 -> staffEntries.any {
          (it.dayOfWeekEnum == prevDay && it.shiftTypeEnum == ShiftType.SHIFT_22_06) ||
            (it.dayOfWeekEnum == slot.dayOfWeek && (
              it.shiftTypeEnum == ShiftType.SHIFT_14_22 ||
                it.shiftTypeEnum == ShiftType.SHIFT_08_17
              ))
        }
        ShiftType.SHIFT_14_22 -> staffEntries.any {
          (it.dayOfWeekEnum == prevDay && it.shiftTypeEnum == ShiftType.SHIFT_22_06) ||
            (it.dayOfWeekEnum == slot.dayOfWeek && (
              it.shiftTypeEnum == ShiftType.SHIFT_06_14 ||
                it.shiftTypeEnum == ShiftType.SHIFT_08_17
              ))
        }
        ShiftType.SHIFT_08_17 -> staffEntries.any {
          (it.dayOfWeekEnum == prevDay && it.shiftTypeEnum == ShiftType.SHIFT_22_06) ||
            (it.dayOfWeekEnum == slot.dayOfWeek && (
              it.shiftTypeEnum == ShiftType.SHIFT_06_14 ||
                it.shiftTypeEnum == ShiftType.SHIFT_14_22
              ))
        }
      }
      if (hasRestViolation) {
        conflicts += ConflictReason.CONSECUTIVE_SHIFT_REST
      }
      CandidateEvaluation(
        staff = staff,
        conflicts = conflicts,
        weeklyShiftCount = weeklyCountByStaff[staff.id] ?: 0
      )
    }.sortedWith(
      compareBy<CandidateEvaluation>(
        { !it.isFullyEligible },
        { if (slot.roleType == SlotRoleType.SHUNTER) !it.staff.isShunter else false },
        { it.conflicts.size },
        { it.weeklyShiftCount },
        { it.staff.serialNo }
      )
    )
  }

  /**
   * Copies fixed Sun–Sat Reference Week duties into [targetDates] following the exact same
   * validation, skip, duplicate-in-cycle, and leave-vacate rules as [copyAssignmentsFromLastWeek].
   *
   * When [isCalendarWeekMode] is true (Weekly Calendar Sun–Sat copy), each calendar date gets its
   * own 4 shifts (06/14, 14/22, 22/06, 08/17) while still checking operational duty-cycle duplicates
   * and blocking leaves. When false (Daily Shifts copy), each date uses its operational duty cycle.
   */
  fun copyAssignmentsFromReferenceWeek(
    userId: String,
    targetDates: List<LocalDate>,
    isCalendarWeekMode: Boolean,
    staffList: List<StaffMember>,
    existingAssignments: List<ShiftSlotAssignment>,
    referenceDays: List<ReferenceWeekDay>,
    leaves: List<LeaveRecord>,
    overwriteExisting: Boolean = false
  ): CopyFromLastWeekResult {
    val staffById = staffList.associateBy { it.id }
    val existingById = existingAssignments.associateBy { it.id }
    val occupiedSlotIds = existingAssignments.mapTo(HashSet()) { it.id }

    val refByKey = LinkedHashMap<String, ReferenceSlotEntry>()
    referenceDays.forEach { dayDoc ->
      dayDoc.slots.forEach { entry ->
        if (entry.staffId.isNotBlank()) {
          val dayName = entry.dayOfWeekEnum.name
          val key = "$dayName|${entry.shiftTypeEnum.name}|${entry.dutyAreaEnum.name}|${entry.slotIndex}"
          refByKey[key] = entry
        }
      }
    }

    val copied = mutableListOf<ShiftSlotAssignment>()
    val vacatedDueToLeave = mutableListOf<VacatedLeaveSlotInfo>()
    val slotIdsToVacate = LinkedHashSet<String>()
    var sourceFoundCount = 0
    var skippedAlreadyFilled = 0
    var skippedOnLeave = 0
    var skippedDuplicateStaff = 0
    var skippedMissingStaff = 0

    fun findBlockingLeave(staffId: String, slotDateStr: String, dutyDateStr: String): LeaveRecord? =
      leaves.firstOrNull { leave ->
        leave.staffId == staffId &&
          (leave.isBlockingDate(slotDateStr) || leave.isBlockingDate(dutyDateStr))
      }

    fun formatLeaveRange(leave: LeaveRecord): String =
      if (leave.startDate == leave.endDate || leave.endDate.isBlank()) leave.startDate
      else "${leave.startDate} to ${leave.endDate}"

    val targetSlots: List<ShiftSlotSpec> = targetDates.sorted().flatMap { date ->
      val dateStr = date.toString()
      val extraGeneralFromRef = refByKey.values
        .filter {
          it.dayOfWeekEnum == date.dayOfWeek &&
            it.shiftTypeEnum == ShiftType.SHIFT_08_17 &&
            it.roleTypeEnum != SlotRoleType.SHUNTER
        }
        .map { it.slotIndex.toInt() }
      val extraGeneralFromExisting = existingAssignments
        .filter {
          it.date == dateStr &&
            it.shiftType == ShiftType.SHIFT_08_17.name &&
            it.roleType != SlotRoleType.SHUNTER.name
        }
        .map { it.slotIndex.toInt() }
      val extraGeneralIndices = extraGeneralFromRef + extraGeneralFromExisting
      if (isCalendarWeekMode) {
        buildDaySlots(date, extraGeneralIndices)
      } else {
        buildDutyDaySlots(date, extraGeneralIndices)
      }
    }

    val cycleCache = HashMap<LocalDate, MutableSet<String>>()
    fun assignedStaffForCycle(dutyDate: LocalDate): MutableSet<String> =
      cycleCache.getOrPut(dutyDate) {
        val dutyDateStr = dutyDate.toString()
        existingAssignments
          .filter { !overwriteExisting && it.dutyDateStr == dutyDateStr && it.staffId.isNotBlank() }
          .mapTo(HashSet()) { it.staffId }
      }

    // 1. Vacate any existing target-slot assignment whose assigned staff is on blocking leave
    targetSlots.forEach { slot ->
      val currentTarget = existingById[slot.documentId] ?: return@forEach
      if (currentTarget.staffId.isBlank()) return@forEach
      val slotStartDate = runCatching { LocalDate.parse(slot.date) }.getOrNull() ?: return@forEach
      val dutyDate = slot.shiftType.dutyDateForStartDate(slotStartDate)
      val dutyDateStr = dutyDate.toString()
      val targetBlockingLeave = findBlockingLeave(currentTarget.staffId, slot.date, dutyDateStr)
      if (targetBlockingLeave != null) {
        slotIdsToVacate += slot.documentId
        occupiedSlotIds -= slot.documentId
        assignedStaffForCycle(dutyDate) -= currentTarget.staffId
        val staffName = staffById[currentTarget.staffId]?.name
          ?: currentTarget.staffName.ifBlank { targetBlockingLeave.staffName }
        vacatedDueToLeave += VacatedLeaveSlotInfo(
          slotId = slot.documentId,
          dutyDate = dutyDateStr,
          slotDate = slot.date,
          shiftType = slot.shiftType,
          dutyArea = slot.dutyArea,
          slotLabel = slot.label,
          staffId = currentTarget.staffId,
          staffName = staffName,
          leaveTypeCode = targetBlockingLeave.leaveTypeEnum.code,
          leaveRange = formatLeaveRange(targetBlockingLeave)
        )
      }
    }

    // 2. Copy matching Reference Week slots following identical rules to Copy from Last Week
    targetSlots.forEach { slot ->
      val slotStartDate = runCatching { LocalDate.parse(slot.date) }.getOrNull() ?: return@forEach
      val dutyDate = slot.shiftType.dutyDateForStartDate(slotStartDate)
      val dutyDateStr = dutyDate.toString()

      val refKey = "${slotStartDate.dayOfWeek.name}|${slot.shiftType.name}|${slot.dutyArea.name}|${slot.slotIndex}"
      val refEntry = refByKey[refKey] ?: return@forEach
      sourceFoundCount++

      if (!overwriteExisting && slot.documentId in occupiedSlotIds) {
        skippedAlreadyFilled++
        return@forEach
      }

      val staff = staffById[refEntry.staffId]
      if (staff == null) {
        skippedMissingStaff++
        return@forEach
      }

      val blockingLeave = findBlockingLeave(staff.id, slot.date, dutyDateStr)
      if (blockingLeave != null) {
        skippedOnLeave++
        if (vacatedDueToLeave.none { it.slotId == slot.documentId }) {
          vacatedDueToLeave += VacatedLeaveSlotInfo(
            slotId = slot.documentId,
            dutyDate = dutyDateStr,
            slotDate = slot.date,
            shiftType = slot.shiftType,
            dutyArea = slot.dutyArea,
            slotLabel = slot.label,
            staffId = staff.id,
            staffName = staff.name,
            leaveTypeCode = blockingLeave.leaveTypeEnum.code,
            leaveRange = formatLeaveRange(blockingLeave)
          )
        }
        return@forEach
      }

      val cycleStaff = assignedStaffForCycle(dutyDate)
      if (staff.id in cycleStaff) {
        skippedDuplicateStaff++
        return@forEach
      }

      val copiedAssignment = ShiftSlotAssignment(
        id = slot.documentId,
        userId = userId,
        date = slot.date,
        shiftType = slot.shiftType.name,
        dutyArea = slot.dutyArea.name,
        roleType = slot.roleType.name,
        slotIndex = slot.slotIndex.toLong(),
        staffId = staff.id,
        staffName = staff.name,
        isEmergencyOverride = false,
        overrideReason = ""
      )
      copied += copiedAssignment
      occupiedSlotIds += slot.documentId
      cycleStaff += staff.id
    }

    return CopyFromLastWeekResult(
      assignments = copied,
      sourceFoundCount = sourceFoundCount,
      skippedAlreadyFilledCount = skippedAlreadyFilled,
      skippedOnLeaveCount = skippedOnLeave,
      skippedDuplicateStaffCount = skippedDuplicateStaff,
      skippedMissingStaffCount = skippedMissingStaff,
      vacatedDueToLeave = vacatedDueToLeave,
      slotIdsToVacate = slotIdsToVacate.toList()
    )
  }
}

data class VacatedLeaveSlotInfo(
  val slotId: String,
  val dutyDate: String,
  val slotDate: String,
  val shiftType: ShiftType,
  val dutyArea: DutyArea,
  val slotLabel: String,
  val staffId: String,
  val staffName: String,
  val leaveTypeCode: String,
  val leaveRange: String
)

data class CopyFromLastWeekResult(
  val assignments: List<ShiftSlotAssignment>,
  val sourceFoundCount: Int,
  val skippedAlreadyFilledCount: Int,
  val skippedOnLeaveCount: Int,
  val skippedDuplicateStaffCount: Int,
  val skippedMissingStaffCount: Int,
  val vacatedDueToLeave: List<VacatedLeaveSlotInfo> = emptyList(),
  val slotIdsToVacate: List<String> = emptyList()
)
