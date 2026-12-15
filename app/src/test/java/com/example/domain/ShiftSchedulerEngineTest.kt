package com.example.domain

import com.example.model.Designation
import com.example.model.DutyArea
import com.example.model.LeaveRecord
import com.example.model.LeaveStatus
import com.example.model.LeaveType
import com.example.model.ShiftSlotAssignment
import com.example.model.ShiftType
import com.example.model.StaffMember
import com.example.model.WeeklyRestDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ShiftSchedulerEngineTest {

  private fun staffMember(
    id: String,
    serialNo: Long,
    name: String,
    designation: Designation = Designation.TECH_I,
    restDay: WeeklyRestDay = WeeklyRestDay.SUNDAY,
    stationDuty: Boolean = true,
    shedDuty: Boolean = true
  ) = StaffMember(
    id = id,
    userId = "ppio_main",
    serialNo = serialNo,
    name = name,
    designation = designation.name,
    stationDuty = stationDuty,
    shedDuty = shedDuty,
    weeklyRestDay = restDay.name
  )

  @Test
  fun findUnassignedDutyStaffForDate_excludesSupervisoryAssignedLeaveAndWeeklyRestStaff() {
    // 2026-12-07 is a MONDAY
    val dutyDate = LocalDate.of(2026, 12, 7)
    val prevNightDate = dutyDate.minusDays(1) // 2026-12-06 Sunday night (part of Dec 7 duty cycle)

    val sse = staffMember("s_sse", 1, "SSE OFFICER", Designation.SSE, WeeklyRestDay.SUNDAY, stationDuty = false, shedDuty = false)
    val je = staffMember("s_je", 2, "JE OFFICER", Designation.JE, WeeklyRestDay.SUNDAY, stationDuty = false, shedDuty = false)
    val assignedNight = staffMember("s_night", 3, "NIGHT WORKER", Designation.TECH_I, WeeklyRestDay.TUESDAY)
    val assignedMorning = staffMember("s_morn", 4, "MORNING WORKER", Designation.TECH_I, WeeklyRestDay.WEDNESDAY)
    val onApprovedLeave = staffMember("s_leave", 5, "LEAVE WORKER", Designation.TECH_II, WeeklyRestDay.THURSDAY)
    val onPendingLeave = staffMember("s_pend_leave", 6, "PENDING LEAVE WORKER", Designation.TECH_II, WeeklyRestDay.FRIDAY)
    val onWeeklyRest = staffMember("s_rest", 7, "MONDAY REST WORKER", Designation.TECH_III, WeeklyRestDay.MONDAY)
    val unassigned1 = staffMember("s_free_1", 8, "UNASSIGNED ONE", Designation.TECH_I, WeeklyRestDay.SATURDAY)
    val unassigned2 = staffMember("s_free_2", 9, "UNASSIGNED TWO", Designation.TECH_III, WeeklyRestDay.NONE)

    val staffList = listOf(
      unassigned2,
      sse,
      onWeeklyRest,
      assignedNight,
      onPendingLeave,
      je,
      unassigned1,
      assignedMorning,
      onApprovedLeave
    )

    val daySlots = ShiftSchedulerEngine.buildDutyDaySlots(dutyDate)
    val nightSlot = daySlots.first { it.shiftType == ShiftType.SHIFT_22_06 }
    val morningSlot = daySlots.first { it.shiftType == ShiftType.SHIFT_06_14 }

    val workingAssignments = listOf(
      ShiftSlotAssignment(
        id = nightSlot.documentId,
        date = prevNightDate.toString(),
        shiftType = ShiftType.SHIFT_22_06.name,
        dutyArea = nightSlot.dutyArea.name,
        roleType = nightSlot.roleType.name,
        slotIndex = nightSlot.slotIndex.toLong(),
        staffId = assignedNight.id,
        staffName = assignedNight.name
      ),
      ShiftSlotAssignment(
        id = morningSlot.documentId,
        date = dutyDate.toString(),
        shiftType = ShiftType.SHIFT_06_14.name,
        dutyArea = morningSlot.dutyArea.name,
        roleType = morningSlot.roleType.name,
        slotIndex = morningSlot.slotIndex.toLong(),
        staffId = assignedMorning.id,
        staffName = assignedMorning.name
      ),
      // Assignment on a DIFFERENT date must NOT count as assigned on dutyDate
      ShiftSlotAssignment(
        id = "${dutyDate.plusDays(1)}_SHIFT_06_14_SHED_1",
        date = dutyDate.plusDays(1).toString(),
        shiftType = ShiftType.SHIFT_06_14.name,
        dutyArea = DutyArea.SHED.name,
        slotIndex = 1L,
        staffId = unassigned1.id,
        staffName = unassigned1.name
      )
    )

    val leaves = listOf(
      LeaveRecord(
        id = "l_approved",
        staffId = onApprovedLeave.id,
        staffName = onApprovedLeave.name,
        leaveType = LeaveType.CL.name,
        startDate = "2026-12-06",
        endDate = "2026-12-08",
        status = LeaveStatus.APPROVED.name
      ),
      // Pending leave is NOT blocking yet, so staff should still appear in unassigned check
      LeaveRecord(
        id = "l_pending",
        staffId = onPendingLeave.id,
        staffName = onPendingLeave.name,
        leaveType = LeaveType.CL.name,
        startDate = "2026-12-07",
        endDate = "2026-12-07",
        status = LeaveStatus.PENDING.name
      )
    )

    val result = ShiftSchedulerEngine.findUnassignedDutyStaffForDate(
      dutyDate = dutyDate,
      staffList = staffList,
      workingAssignments = workingAssignments,
      leaves = leaves
    )

    assertEquals(2, result.assignedStaffCount)
    assertEquals(1, result.alreadyOnLeaveCount)
    assertEquals(1, result.alreadyOnRestCount)
    assertEquals(
      listOf(onPendingLeave.id, unassigned1.id, unassigned2.id),
      result.unassignedStaff.map { it.id }
    )
  }

  @Test
  fun findUnassignedDutyStaffForDate_returnsEmptyWhenAllOperationalStaffAccountedFor() {
    val dutyDate = LocalDate.of(2026, 12, 8) // Tuesday
    val daySlots = ShiftSchedulerEngine.buildDutyDaySlots(dutyDate)
    val slot0 = daySlots.first { it.shiftType == ShiftType.SHIFT_06_14 }

    val assigned = staffMember("s1", 1, "TECH A", Designation.TECH_I, WeeklyRestDay.SUNDAY)
    val restToday = staffMember("s2", 2, "TECH B", Designation.TECH_II, WeeklyRestDay.TUESDAY)
    val leaveToday = staffMember("s3", 3, "TECH C", Designation.TECH_III, WeeklyRestDay.WEDNESDAY)

    val result = ShiftSchedulerEngine.findUnassignedDutyStaffForDate(
      dutyDate = dutyDate,
      staffList = listOf(assigned, restToday, leaveToday),
      workingAssignments = listOf(
        ShiftSlotAssignment(
          id = slot0.documentId,
          date = dutyDate.toString(),
          shiftType = ShiftType.SHIFT_06_14.name,
          dutyArea = slot0.dutyArea.name,
          slotIndex = slot0.slotIndex.toLong(),
          staffId = assigned.id,
          staffName = assigned.name
        )
      ),
      leaves = listOf(
        LeaveRecord(
          id = "l1",
          staffId = leaveToday.id,
          staffName = leaveToday.name,
          leaveType = LeaveType.LAP.name,
          startDate = "2026-12-08",
          endDate = "2026-12-08",
          status = LeaveStatus.APPROVED.name
        )
      )
    )

    assertTrue(result.unassignedStaff.isEmpty())
    assertEquals(1, result.assignedStaffCount)
    assertEquals(1, result.alreadyOnLeaveCount)
    assertEquals(1, result.alreadyOnRestCount)
  }

  @Test
  fun copyAssignmentsFromLastWeek_copiesMatchingSlotsAndSkipsLeaveAndFilledSlots() {
    val targetDutyDate = LocalDate.of(2026, 12, 14) // Monday
    val lastWeekDutyDate = targetDutyDate.minusDays(7) // 2026-12-07 Monday

    val nightStaff = staffMember("s_night", 1, "NIGHT TECH", Designation.TECH_I, WeeklyRestDay.TUESDAY)
    val morningStaff = staffMember("s_morn", 2, "MORNING TECH", Designation.TECH_I, WeeklyRestDay.WEDNESDAY)
    val onLeaveStaff = staffMember("s_leave", 3, "ON LEAVE TECH", Designation.TECH_II, WeeklyRestDay.THURSDAY)
    val alreadyAssignedStaff = staffMember("s_existing", 4, "EXISTING TECH", Designation.TECH_II, WeeklyRestDay.FRIDAY)

    val lastWeekSlots = ShiftSchedulerEngine.buildDutyDaySlots(lastWeekDutyDate)
    val targetSlots = ShiftSchedulerEngine.buildDutyDaySlots(targetDutyDate)

    val lastNight = lastWeekSlots.first { it.shiftType == ShiftType.SHIFT_22_06 }
    val lastMorning0 = lastWeekSlots.filter { it.shiftType == ShiftType.SHIFT_06_14 }[0]
    val lastMorning1 = lastWeekSlots.filter { it.shiftType == ShiftType.SHIFT_06_14 }[1]
    val lastAfternoon = lastWeekSlots.first { it.shiftType == ShiftType.SHIFT_14_22 }

    val targetMorning1 = targetSlots.filter { it.shiftType == ShiftType.SHIFT_06_14 }[1]

    val existingAssignments = listOf(
      ShiftSlotAssignment(
        id = lastNight.documentId,
        date = lastNight.date,
        shiftType = lastNight.shiftType.name,
        dutyArea = lastNight.dutyArea.name,
        roleType = lastNight.roleType.name,
        slotIndex = lastNight.slotIndex.toLong(),
        staffId = nightStaff.id,
        staffName = nightStaff.name
      ),
      ShiftSlotAssignment(
        id = lastMorning0.documentId,
        date = lastMorning0.date,
        shiftType = lastMorning0.shiftType.name,
        dutyArea = lastMorning0.dutyArea.name,
        roleType = lastMorning0.roleType.name,
        slotIndex = lastMorning0.slotIndex.toLong(),
        staffId = morningStaff.id,
        staffName = morningStaff.name
      ),
      ShiftSlotAssignment(
        id = lastMorning1.documentId,
        date = lastMorning1.date,
        shiftType = lastMorning1.shiftType.name,
        dutyArea = lastMorning1.dutyArea.name,
        roleType = lastMorning1.roleType.name,
        slotIndex = lastMorning1.slotIndex.toLong(),
        staffId = alreadyAssignedStaff.id,
        staffName = alreadyAssignedStaff.name
      ),
      ShiftSlotAssignment(
        id = lastAfternoon.documentId,
        date = lastAfternoon.date,
        shiftType = lastAfternoon.shiftType.name,
        dutyArea = lastAfternoon.dutyArea.name,
        roleType = lastAfternoon.roleType.name,
        slotIndex = lastAfternoon.slotIndex.toLong(),
        staffId = onLeaveStaff.id,
        staffName = onLeaveStaff.name
      ),
      // Target slot already occupied on target day
      ShiftSlotAssignment(
        id = targetMorning1.documentId,
        date = targetMorning1.date,
        shiftType = targetMorning1.shiftType.name,
        dutyArea = targetMorning1.dutyArea.name,
        roleType = targetMorning1.roleType.name,
        slotIndex = targetMorning1.slotIndex.toLong(),
        staffId = alreadyAssignedStaff.id,
        staffName = alreadyAssignedStaff.name
      )
    )

    val leaves = listOf(
      LeaveRecord(
        id = "l_target",
        staffId = onLeaveStaff.id,
        staffName = onLeaveStaff.name,
        leaveType = LeaveType.CL.name,
        startDate = targetDutyDate.toString(),
        endDate = targetDutyDate.toString(),
        status = LeaveStatus.APPROVED.name
      )
    )

    val result = ShiftSchedulerEngine.copyAssignmentsFromLastWeek(
      dutyDates = listOf(targetDutyDate),
      userId = "ppio_main",
      staffList = listOf(nightStaff, morningStaff, onLeaveStaff, alreadyAssignedStaff),
      existingAssignments = existingAssignments,
      leaves = leaves,
      overwriteExisting = false
    )

    assertEquals(4, result.sourceFoundCount)
    assertEquals(2, result.assignments.size)
    assertEquals(1, result.skippedAlreadyFilledCount)
    assertEquals(1, result.skippedOnLeaveCount)
    assertEquals(0, result.skippedDuplicateStaffCount)
    assertEquals(1, result.vacatedDueToLeave.size)
    assertEquals(onLeaveStaff.id, result.vacatedDueToLeave.first().staffId)
    assertEquals(LeaveType.CL.code, result.vacatedDueToLeave.first().leaveTypeCode)
    assertTrue(result.assignments.any { it.shiftType == ShiftType.SHIFT_22_06.name && it.staffId == nightStaff.id && it.date == targetDutyDate.minusDays(1).toString() })
    assertTrue(result.assignments.any { it.shiftType == ShiftType.SHIFT_06_14.name && it.staffId == morningStaff.id && it.date == targetDutyDate.toString() })
  }

  @Test
  fun copyAssignmentsFromLastWeek_vacatesExistingTargetSlotWhenAssignedStaffIsOnLeaveThisWeek() {
    val targetDutyDate = LocalDate.of(2026, 12, 15) // Tuesday
    val lastWeekDutyDate = targetDutyDate.minusDays(7) // 2026-12-08 Tuesday

    val leaveStaff = staffMember("s_leave_target", 1, "LEAVE TARGET TECH", Designation.TECH_I, WeeklyRestDay.SUNDAY)
    val lastWeekSlot = ShiftSchedulerEngine.buildDutyDaySlots(lastWeekDutyDate)
      .first { it.shiftType == ShiftType.SHIFT_06_14 }
    val targetSlot = ShiftSchedulerEngine.buildDutyDaySlots(targetDutyDate)
      .first { it.shiftType == ShiftType.SHIFT_06_14 }

    val existingAssignments = listOf(
      ShiftSlotAssignment(
        id = lastWeekSlot.documentId,
        date = lastWeekSlot.date,
        shiftType = lastWeekSlot.shiftType.name,
        dutyArea = lastWeekSlot.dutyArea.name,
        roleType = lastWeekSlot.roleType.name,
        slotIndex = lastWeekSlot.slotIndex.toLong(),
        staffId = leaveStaff.id,
        staffName = leaveStaff.name
      ),
      ShiftSlotAssignment(
        id = targetSlot.documentId,
        date = targetSlot.date,
        shiftType = targetSlot.shiftType.name,
        dutyArea = targetSlot.dutyArea.name,
        roleType = targetSlot.roleType.name,
        slotIndex = targetSlot.slotIndex.toLong(),
        staffId = leaveStaff.id,
        staffName = leaveStaff.name
      )
    )

    val leaves = listOf(
      LeaveRecord(
        id = "l_lap",
        staffId = leaveStaff.id,
        staffName = leaveStaff.name,
        leaveType = LeaveType.LAP.name,
        startDate = "2026-12-14",
        endDate = "2026-12-16",
        status = LeaveStatus.APPROVED.name
      )
    )

    val result = ShiftSchedulerEngine.copyAssignmentsFromLastWeek(
      dutyDates = listOf(targetDutyDate),
      userId = "ppio_main",
      staffList = listOf(leaveStaff),
      existingAssignments = existingAssignments,
      leaves = leaves,
      overwriteExisting = false
    )

    assertTrue(result.assignments.isEmpty())
    assertEquals(listOf(targetSlot.documentId), result.slotIdsToVacate)
    assertEquals(1, result.vacatedDueToLeave.size)
    assertEquals("LAP", result.vacatedDueToLeave.first().leaveTypeCode)
    assertEquals("2026-12-14 to 2026-12-16", result.vacatedDueToLeave.first().leaveRange)
  }
}

