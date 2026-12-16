package com.example.share

import com.example.model.Competency
import com.example.model.Designation
import com.example.model.DutyArea
import com.example.model.LeaveRecord
import com.example.model.LeaveStatus
import com.example.model.LeaveType
import com.example.model.ShiftSlotAssignment
import com.example.model.ShiftType
import com.example.model.SlotRoleType
import com.example.model.StaffMember
import com.example.model.WeeklyRestDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeeklyRosterExporterTest {

  @Test
  fun buildWeeklyRosterData_alignsToMondayAndMapsAllColumnsAccurately() {
    // Wednesday 2026-11-25 should align to Monday 2026-11-23 .. Sunday 2026-11-29
    val referenceDate = LocalDate.of(2026, 11, 25)
    val monday = LocalDate.of(2026, 11, 23)
    val friday = LocalDate.of(2026, 11, 27)

    val staffList = listOf(
      StaffMember(
        id = "s1",
        serialNo = 1,
        name = "A. KUMAR",
        designation = Designation.TECH_I.name,
        shedDuty = true,
        stationDuty = true,
        weeklyRestDay = WeeklyRestDay.SUNDAY.name
      ),
      StaffMember(
        id = "s2",
        serialNo = 2,
        name = "B. RAO",
        designation = Designation.TECH_II.name,
        competency = Competency.POINTSMAN.name,
        shedDuty = true,
        stationDuty = true,
        weeklyRestDay = WeeklyRestDay.MONDAY.name
      ),
      StaffMember(
        id = "s3",
        serialNo = 3,
        name = "C. SHARMA",
        designation = Designation.KHP.name,
        shedDuty = true,
        weeklyRestDay = WeeklyRestDay.MONDAY.name
      ),
      StaffMember(
        id = "s4",
        serialNo = 4,
        name = "D. NAIDU",
        designation = Designation.SHUNTER.name,
        shedDuty = true,
        weeklyRestDay = WeeklyRestDay.MONDAY.name
      ),
      StaffMember(
        id = "s5",
        serialNo = 5,
        name = "E. SUPERVISOR",
        designation = Designation.SSE.name,
        shedDuty = false,
        stationDuty = false,
        weeklyRestDay = WeeklyRestDay.MONDAY.name
      )
    )

    val assignments = listOf(
      ShiftSlotAssignment(
        id = "a1",
        date = monday.toString(),
        shiftType = ShiftType.SHIFT_06_14.name,
        dutyArea = DutyArea.SHED.name,
        roleType = SlotRoleType.GENERAL_DUTY.name,
        slotIndex = 0,
        staffId = "s1",
        staffName = "A. KUMAR"
      ),
      ShiftSlotAssignment(
        id = "a2",
        date = monday.toString(),
        shiftType = ShiftType.SHIFT_06_14.name,
        dutyArea = DutyArea.STATION_SC.name,
        roleType = SlotRoleType.GENERAL_DUTY.name,
        slotIndex = 0,
        staffId = "s2",
        staffName = "B. RAO"
      ),
      ShiftSlotAssignment(
        id = "a3",
        date = monday.toString(),
        shiftType = ShiftType.SHIFT_06_14.name,
        dutyArea = DutyArea.SHED.name,
        roleType = SlotRoleType.POINTSMAN.name,
        slotIndex = 99,
        staffId = "s2",
        staffName = "B. RAO"
      ),
      ShiftSlotAssignment(
        id = "a4",
        date = monday.toString(),
        shiftType = ShiftType.SHIFT_22_06.name,
        dutyArea = DutyArea.STATION_UR.name,
        roleType = SlotRoleType.GENERAL_DUTY.name,
        slotIndex = 0,
        staffId = "s1",
        staffName = "A. KUMAR"
      ),
      ShiftSlotAssignment(
        id = "a5",
        date = monday.toString(),
        shiftType = ShiftType.SHIFT_22_06.name,
        dutyArea = DutyArea.STATION_MED.name,
        roleType = SlotRoleType.GENERAL_DUTY.name,
        slotIndex = 0,
        staffId = "s3",
        staffName = "C. SHARMA"
      ),
      ShiftSlotAssignment(
        id = "a6",
        date = monday.toString(),
        shiftType = ShiftType.SHIFT_22_06.name,
        dutyArea = DutyArea.SHED.name,
        roleType = SlotRoleType.SHUNTER.name,
        slotIndex = 98,
        staffId = "s4",
        staffName = "D. NAIDU"
      ),
      ShiftSlotAssignment(
        id = "a7",
        date = monday.toString(),
        shiftType = ShiftType.SHIFT_08_17.name,
        dutyArea = DutyArea.SHED.name,
        roleType = SlotRoleType.GENERAL_DUTY.name,
        slotIndex = 0,
        staffId = "s1",
        staffName = "A. KUMAR"
      ),
      ShiftSlotAssignment(
        id = "a8",
        date = friday.toString(),
        shiftType = ShiftType.SHIFT_22_06.name,
        dutyArea = DutyArea.STATION_MED.name,
        roleType = SlotRoleType.GENERAL_DUTY.name,
        slotIndex = 0,
        staffId = "s3",
        staffName = "C. SHARMA"
      )
    )

    val leaves = listOf(
      LeaveRecord(
        id = "l1",
        staffId = "s3",
        staffName = "C. SHARMA",
        leaveType = LeaveType.CL.name,
        startDate = monday.toString(),
        endDate = monday.toString(),
        status = LeaveStatus.APPROVED.name
      ),
      LeaveRecord(
        id = "l2",
        staffId = "s1",
        staffName = "A. KUMAR",
        leaveType = LeaveType.LAP.name,
        startDate = monday.toString(),
        endDate = monday.toString(),
        status = LeaveStatus.PENDING.name
      )
    )

    val dataWithoutShunter = WeeklyRosterExporter.buildWeeklyRosterData(
      weekStartDate = monday,
      staffList = staffList,
      assignments = assignments,
      leaves = leaves,
      includeShunter = false
    )

    assertEquals(monday, dataWithoutShunter.weekStartDate)
    assertEquals(LocalDate.of(2026, 11, 29), dataWithoutShunter.weekEndDate)
    assertEquals(7, dataWithoutShunter.days.size)

    val monBlock = dataWithoutShunter.days.first()
    assertEquals("MONDAY", monBlock.dayName)
    assertEquals("23-Nov-2026", monBlock.dateLabel)
    assertEquals(listOf("A. KUMAR"), monBlock.morning.shedStaff)
    assertEquals(listOf("B. RAO"), monBlock.morning.stationStaff)
    assertEquals("B. RAO", monBlock.morning.pointsmanName)
    assertEquals(listOf("A. KUMAR"), monBlock.night.stationStaff)
    assertTrue(monBlock.night.showMedActive)
    assertEquals("C. SHARMA", monBlock.night.medStaff)
    assertNull(monBlock.night.shunterName)
    assertEquals(listOf("A. KUMAR"), monBlock.spareGeneralStaff)

    // C. SHARMA is on APPROVED leave on Monday so excluded from REST and shown in ON LEAVE;
    // A. KUMAR's PENDING leave is excluded; supervisory staff & shunter (when includeShunter=false) are excluded from REST.
    assertEquals(listOf("B. RAO"), monBlock.restStaff)
    assertEquals(listOf("C. SHARMA (CL)"), monBlock.onLeaveStaff)

    // Friday night MED must be inactive
    val friBlock = dataWithoutShunter.days[4]
    assertEquals("FRIDAY", friBlock.dayName)
    assertFalse(friBlock.night.showMedActive)
    assertNull(friBlock.night.medStaff)

    // With includeShunter = true, shunter appears in shift and Monday rest
    val dataWithShunter = WeeklyRosterExporter.buildWeeklyRosterData(
      weekStartDate = monday,
      staffList = staffList,
      assignments = assignments,
      leaves = leaves,
      includeShunter = true
    )
    assertEquals("D. NAIDU", dataWithShunter.days.first().night.shunterName)
    assertEquals(listOf("B. RAO", "D. NAIDU"), dataWithShunter.days.first().restStaff)

    // Selecting a Wednesday start date downloads 7 days starting from that Wednesday (Wed .. Tue)
    val customStartData = WeeklyRosterExporter.buildWeeklyRosterData(
      weekStartDate = referenceDate,
      staffList = staffList,
      assignments = assignments,
      leaves = leaves,
      includeShunter = false
    )
    assertEquals(referenceDate, customStartData.weekStartDate)
    assertEquals(referenceDate.plusDays(6), customStartData.weekEndDate)
    assertEquals(7, customStartData.days.size)
    assertEquals("WEDNESDAY", customStartData.days.first().dayName)
    assertEquals("25-Nov-2026", customStartData.days.first().dateLabel)
    assertEquals("TUESDAY", customStartData.days.last().dayName)
    assertEquals("01-Dec-2026", customStartData.days.last().dateLabel)
    assertEquals(friday, customStartData.days[2].date)
  }
}
