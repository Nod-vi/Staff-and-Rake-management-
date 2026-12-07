package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineDefectEngineTest {

  private val stationTechStaff = StaffMember(
    id = "staff_7",
    name = "P. RAM KUMAR",
    designation = Designation.SR_TECH.name,
    stationDuty = true,
    shedDuty = false
  )

  private val shedOnlyTechStaff = StaffMember(
    id = "staff_9",
    name = "R. YADAGIRI",
    designation = Designation.SR_TECH.name,
    stationDuty = false,
    shedDuty = true
  )

  @Test
  fun permissions_allowCurrentStationDutyTechniciansStoremateAndOfficersOnly() {
    val techAccess = RoleAccessPolicy.resolve(UserRole.TECHNICIAN)
    val storeAccess = RoleAccessPolicy.resolve(UserRole.STOREMATE)
    val siAccess = RoleAccessPolicy.resolve(UserRole.SHIFT_INCHARGE)
    val jeAccess = RoleAccessPolicy.resolve(UserRole.JE)
    val sseAccess = RoleAccessPolicy.resolve(UserRole.SSE)
    val supAccess = RoleAccessPolicy.resolve(UserRole.SUPERVISOR)
    val adminAccess = RoleAccessPolicy.resolve(UserRole.ADMIN)

    val morningNow = java.time.LocalDateTime.of(2026, 12, 6, 9, 30) // 06:00-14:00
    val afternoonNow = java.time.LocalDateTime.of(2026, 12, 6, 16, 15) // 14:00-22:00
    val lateNightNow = java.time.LocalDateTime.of(2026, 12, 6, 22, 45) // 22:00-23:59 (today night shift)
    val afterMidnightNow = java.time.LocalDateTime.of(2026, 12, 7, 2, 10) // 00:00-05:59 (yesterday 2026-12-06 night shift)

    val morningStationSlot = ShiftSlotAssignment(
      id = "2026-12-06_SHIFT_06_14_STATION_SC_0",
      date = "2026-12-06",
      shiftType = ShiftType.SHIFT_06_14.name,
      dutyArea = DutyArea.STATION_SC.name,
      staffId = stationTechStaff.id,
      staffName = stationTechStaff.name
    )
    val morningShedSlot = ShiftSlotAssignment(
      id = "2026-12-06_SHIFT_06_14_SHED_1",
      date = "2026-12-06",
      shiftType = ShiftType.SHIFT_06_14.name,
      dutyArea = DutyArea.SHED.name,
      staffId = shedOnlyTechStaff.id,
      staffName = shedOnlyTechStaff.name
    )
    val nightUrStationSlot = ShiftSlotAssignment(
      id = "2026-12-06_SHIFT_22_06_STATION_UR_0",
      date = "2026-12-06",
      shiftType = ShiftType.SHIFT_22_06.name,
      dutyArea = DutyArea.STATION_UR.name,
      staffId = stationTechStaff.id,
      staffName = stationTechStaff.name
    )

    // Station-qualified technician NOT assigned to current station shift CANNOT log defects
    assertFalse(OnlineDefectEngine.canLogOnlineDefects(techAccess, stationTechStaff, emptyList(), morningNow))
    // Assigned to morning station shift CAN log during morning, CANNOT during afternoon
    assertTrue(OnlineDefectEngine.canLogOnlineDefects(techAccess, stationTechStaff, listOf(morningStationSlot), morningNow))
    assertFalse(OnlineDefectEngine.canLogOnlineDefects(techAccess, stationTechStaff, listOf(morningStationSlot), afternoonNow))
    // Assigned to night station shift CAN log both at 22:45 and overnight at 02:10 next morning
    assertTrue(OnlineDefectEngine.canLogOnlineDefects(techAccess, stationTechStaff, listOf(nightUrStationSlot), lateNightNow))
    assertTrue(OnlineDefectEngine.canLogOnlineDefects(techAccess, stationTechStaff, listOf(nightUrStationSlot), afterMidnightNow))
    assertFalse(OnlineDefectEngine.canLogOnlineDefects(techAccess, stationTechStaff, listOf(nightUrStationSlot), morningNow))

    // Shed-duty technician in current shift and unlinked technician CANNOT log defects
    assertFalse(OnlineDefectEngine.canLogOnlineDefects(techAccess, shedOnlyTechStaff, listOf(morningShedSlot), morningNow))
    assertFalse(OnlineDefectEngine.canLogOnlineDefects(techAccess, null, listOf(morningStationSlot), morningNow))

    // Storemate, Shift Incharge, JE, SSE, Supervisor, and Admin CAN ALWAYS log defects
    assertTrue(OnlineDefectEngine.canLogOnlineDefects(storeAccess, shedOnlyTechStaff, emptyList(), morningNow))
    assertTrue(OnlineDefectEngine.canLogOnlineDefects(storeAccess, null, emptyList(), morningNow))
    assertTrue(OnlineDefectEngine.canLogOnlineDefects(siAccess, null, emptyList(), morningNow))
    assertTrue(OnlineDefectEngine.canLogOnlineDefects(jeAccess, null, emptyList(), morningNow))
    assertTrue(OnlineDefectEngine.canLogOnlineDefects(sseAccess, null, emptyList(), morningNow))
    assertTrue(OnlineDefectEngine.canLogOnlineDefects(supAccess, null, emptyList(), morningNow))
    assertTrue(OnlineDefectEngine.canLogOnlineDefects(adminAccess, null, emptyList(), morningNow))

    // Delete is restricted to Shift Incharge and above (FULL_CONTROL on DEFECTS); Storemate & Tech cannot delete
    assertFalse(OnlineDefectEngine.canDeleteDefect(techAccess))
    assertFalse(OnlineDefectEngine.canDeleteDefect(storeAccess))
    assertTrue(OnlineDefectEngine.canDeleteDefect(siAccess))
    assertTrue(OnlineDefectEngine.canDeleteDefect(jeAccess))
    assertTrue(OnlineDefectEngine.canDeleteDefect(sseAccess))
    assertTrue(OnlineDefectEngine.canDeleteDefect(supAccess))
    assertTrue(OnlineDefectEngine.canDeleteDefect(adminAccess))
  }

  @Test
  fun canUpdateDefect_honorsAdminRoleJobCardAccessOverrides() {
    val defaultTechAccess = RoleAccessPolicy.resolve(UserRole.TECHNICIAN)
    val defaultSiAccess = RoleAccessPolicy.resolve(UserRole.SHIFT_INCHARGE)
    val customOverrides = mapOf(
      UserRole.TECHNICIAN.name to true,
      UserRole.SHIFT_INCHARGE.name to false
    )
    val grantedTechAccess = RoleAccessPolicy.resolve(UserRole.TECHNICIAN, emptyMap(), customOverrides)
    val revokedSiAccess = RoleAccessPolicy.resolve(UserRole.SHIFT_INCHARGE, emptyMap(), customOverrides)

    val ownDefect = OnlineDefectRecord(
      id = "def_1",
      rakeId = "rake_1",
      coachNumber = "188396",
      reportedByUid = "uid_station_tech"
    )
    val otherDefect = OnlineDefectRecord(
      id = "def_2",
      rakeId = "rake_1",
      coachNumber = "188397",
      reportedByUid = "uid_other_staff"
    )

    // By default Technician cannot close/archive even own defects; Shift Incharge can
    assertFalse(OnlineDefectEngine.canUpdateDefect(ownDefect, "uid_station_tech", defaultTechAccess, stationTechStaff))
    assertFalse(OnlineDefectEngine.canUpdateDefect(otherDefect, "uid_station_tech", defaultTechAccess, stationTechStaff))
    assertTrue(OnlineDefectEngine.canUpdateDefect(otherDefect, "uid_si", defaultSiAccess, null))

    // When Admin customizes roleJobCardAccess, permissions follow the override dynamically
    assertTrue(OnlineDefectEngine.canUpdateDefect(ownDefect, "uid_station_tech", grantedTechAccess, stationTechStaff))
    assertTrue(OnlineDefectEngine.canUpdateDefect(otherDefect, "uid_station_tech", grantedTechAccess, shedOnlyTechStaff))
    assertFalse(OnlineDefectEngine.canUpdateDefect(otherDefect, "uid_si", revokedSiAccess, null))
  }

  @Test
  fun severityFromRaw_mapsNewTagsAndLegacyValuesBackwardsCompatibly() {
    assertEquals(DefectSeverity.ATTENDED, DefectSeverity.fromRaw("ATTENDED"))
    assertEquals(DefectSeverity.TEMPORARILY_ATTENDED, DefectSeverity.fromRaw("TEMPORARILY_ATTENDED"))
    assertEquals(DefectSeverity.NEED_SHED_ATTENTION, DefectSeverity.fromRaw("NEED_SHED_ATTENTION"))
    assertEquals(DefectSeverity.ATTENDED, DefectSeverity.fromRaw("MINOR"))
    assertEquals(DefectSeverity.TEMPORARILY_ATTENDED, DefectSeverity.fromRaw("MAJOR"))
    assertEquals(DefectSeverity.NEED_SHED_ATTENTION, DefectSeverity.fromRaw("CRITICAL"))
  }

  @Test
  fun openDefectCountsByCoach_countsOnlyOpenDefectsForSelectedRake() {
    val defects = listOf(
      OnlineDefectRecord(id = "1", rakeId = "r1", coachNumber = "188396", status = DefectStatus.OPEN.name),
      OnlineDefectRecord(id = "2", rakeId = "r1", coachNumber = "188396", status = DefectStatus.OPEN.name),
      OnlineDefectRecord(id = "3", rakeId = "r1", coachNumber = "188396", status = DefectStatus.RESOLVED.name),
      OnlineDefectRecord(id = "4", rakeId = "r1", coachNumber = "388", status = DefectStatus.OPEN.name),
      OnlineDefectRecord(id = "5", rakeId = "r2", coachNumber = "188396", status = DefectStatus.OPEN.name)
    )

    val counts = OnlineDefectEngine.openDefectCountsByCoach(defects, "r1")
    assertEquals(mapOf("188396" to 2, "388" to 1), counts)
    assertEquals(3, OnlineDefectEngine.openDefectCountForRake(defects, "r1"))
    assertEquals(1, OnlineDefectEngine.openDefectCountForRake(defects, "r2"))
  }

  @Test
  fun formatShareText_includesRakeCoachSeverityDescriptionAndResolution() {
    val text = OnlineDefectEngine.formatShareText(
      listOf(
        OnlineDefectRecord(
          id = "1",
          date = "2026-11-28",
          rakeName = "188396-188397",
          coachNumber = "188396",
          coachRole = "DTC",
          coachPosition = 1L,
          defectDescription = "Cab wiper motor sluggish",
          severity = DefectSeverity.TEMPORARILY_ATTENDED.name,
          status = DefectStatus.OPEN.name,
          reportedByName = "P. RAM KUMAR"
        )
      )
    )

    assertTrue(text.contains("188396-188397"))
    assertTrue(text.contains("Coach 188396 (1.DTC)"))
    assertTrue(text.contains("TEMPORARILY ATTENDED"))
    assertTrue(text.contains("Cab wiper motor sluggish"))
    assertTrue(text.contains("P. RAM KUMAR"))
  }

  @Test
  fun buildFrequencyDashboard_aggregatesByRakeTypeResolvesFallbackCategoryAndDetectsHotspots() {
    val today = java.time.LocalDate.of(2026, 11, 28)
    val rakes = listOf(
      RakeFormation(id = "r_emu1", rakeName = "EMU-3P-01", category = RakeCategory.EMU_3PHASE_12CAR.name),
      RakeFormation(id = "r_emu2", rakeName = "EMU-3P-02", category = RakeCategory.EMU_3PHASE_12CAR.name),
      RakeFormation(id = "r_memu1", rakeName = "MEMU-3P-01", category = RakeCategory.MEMU_3PHASE_12CAR.name)
    )
    val defects = listOf(
      OnlineDefectRecord(
        id = "d1",
        date = "2026-11-28",
        rakeId = "r_emu1",
        rakeName = "EMU-3P-01",
        rakeCategory = RakeCategory.EMU_3PHASE_12CAR.name,
        coachNumber = "188396",
        defectDescription = "Door closing slow",
        severity = DefectSeverity.NEED_SHED_ATTENTION.name,
        status = DefectStatus.OPEN.name
      ),
      // Blank rakeCategory should fall back to matching RakeFormation category
      OnlineDefectRecord(
        id = "d2",
        date = "2026-11-25",
        rakeId = "r_emu1",
        rakeName = "EMU-3P-01",
        rakeCategory = "",
        coachNumber = "188396",
        defectDescription = "Door relay tripped again",
        severity = DefectSeverity.TEMPORARILY_ATTENDED.name,
        status = DefectStatus.RESOLVED.name
      ),
      // Older than 7D (40 days ago) — included in ALL_TIME, excluded from LAST_7_DAYS / LAST_30_DAYS
      OnlineDefectRecord(
        id = "d3",
        date = "2026-10-15",
        rakeId = "r_memu1",
        rakeName = "MEMU-3P-01",
        rakeCategory = RakeCategory.MEMU_3PHASE_12CAR.name,
        coachNumber = "90122",
        defectDescription = "Cab fan noisy",
        severity = DefectSeverity.ATTENDED.name,
        status = DefectStatus.OPEN.name
      )
    )

    val allTime = OnlineDefectEngine.buildFrequencyDashboard(
      defects = defects,
      rakes = rakes,
      window = DefectTimeWindow.ALL_TIME,
      today = today
    )
    assertEquals(3, allTime.totalDefects)
    assertEquals(2, allTime.openDefects)
    assertEquals(1, allTime.resolvedDefects)
    assertEquals(1, allTime.criticalDefects)
    assertEquals(RakeCategory.EMU_3PHASE_12CAR, allTime.highestFrequencyType?.category)

    val emuStat = allTime.byRakeType.first { it.category == RakeCategory.EMU_3PHASE_12CAR }
    assertEquals(2, emuStat.totalCount)
    assertEquals(1, emuStat.openCount)
    assertEquals(1, emuStat.resolvedCount)
    assertEquals(1, emuStat.criticalCount)
    assertEquals(1, emuStat.majorCount)
    assertEquals(2, emuStat.fleetCount)
    assertEquals(1.0f, emuStat.defectsPerRake, 0.001f)
    assertEquals("EMU-3P-01", emuStat.topRakeName)
    assertEquals("188396", emuStat.topCoachNumber)

    val memuStat = allTime.byRakeType.first { it.category == RakeCategory.MEMU_3PHASE_12CAR }
    assertEquals(1, memuStat.totalCount)
    assertEquals(1, memuStat.minorCount)

    // Recurrent hotspot detected for EMU-3P-01 Coach 188396 (2 defects)
    assertEquals(1, allTime.recurrentHotspots.size)
    val hotspot = allTime.recurrentHotspots.first()
    assertEquals("EMU-3P-01", hotspot.rakeName)
    assertEquals("188396", hotspot.coachNumber)
    assertEquals(2, hotspot.totalCount)
    assertEquals(1, hotspot.openCount)
    assertEquals("Door closing slow", hotspot.latestDescription)

    // 7-day window excludes 2026-10-15 MEMU defect
    val last7 = OnlineDefectEngine.buildFrequencyDashboard(
      defects = defects,
      rakes = rakes,
      window = DefectTimeWindow.LAST_7_DAYS,
      today = today
    )
    assertEquals(2, last7.totalDefects)
    assertEquals(0, last7.byRakeType.first { it.category == RakeCategory.MEMU_3PHASE_12CAR }.totalCount)
  }
}
