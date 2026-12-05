package com.example.model

import com.example.data.DefaultRakeFormations
import com.example.domain.RakeFormationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RakeScheduleEngineTest {

  @Test
  fun granularityMatchesDepotRule_convEmuCoachWise_allOthersBasicUnitWise() {
    assertEquals(ScheduleGranularity.COACH_WISE, RakeScheduleEngine.granularityFor(RakeCategory.EMU_CONV_9CAR))
    assertEquals(ScheduleGranularity.BASIC_UNIT_WISE, RakeScheduleEngine.granularityFor(RakeCategory.EMU_3PHASE_12CAR))
    assertEquals(ScheduleGranularity.BASIC_UNIT_WISE, RakeScheduleEngine.granularityFor(RakeCategory.MEMU_3PHASE_12CAR))
    assertEquals(ScheduleGranularity.BASIC_UNIT_WISE, RakeScheduleEngine.granularityFor(RakeCategory.MEMU_BHEL))
    assertEquals(ScheduleGranularity.BASIC_UNIT_WISE, RakeScheduleEngine.granularityFor(RakeCategory.SPARE_UNIT))
    assertEquals(ScheduleGranularity.BASIC_UNIT_WISE, RakeScheduleEngine.granularityFor(RakeCategory.VANDE_BHARAT))
  }

  @Test
  fun scheduleOptionsMatchCategory_includesApohAndSpecialAttention() {
    val emuMemuExpected = listOf(
      RakeScheduleType.TRIP,
      RakeScheduleType.IA,
      RakeScheduleType.IC,
      RakeScheduleType.IC2,
      RakeScheduleType.BRAKE_SCHEDULE,
      RakeScheduleType.APOH,
      RakeScheduleType.SPECIAL_ATTENTION
    )
    assertEquals(emuMemuExpected, RakeScheduleEngine.scheduleOptionsFor(RakeCategory.EMU_3PHASE_12CAR))
    assertEquals(emuMemuExpected, RakeScheduleEngine.scheduleOptionsFor(RakeCategory.EMU_CONV_9CAR))
    assertEquals(emuMemuExpected, RakeScheduleEngine.scheduleOptionsFor(RakeCategory.MEMU_3PHASE_12CAR))
    assertEquals(emuMemuExpected, RakeScheduleEngine.scheduleOptionsFor(RakeCategory.MEMU_BHEL))
    assertEquals(emuMemuExpected, RakeScheduleEngine.scheduleOptionsFor(RakeCategory.SPARE_UNIT))
    assertFalse(RakeScheduleType.POH in emuMemuExpected)

    val vbOptions = RakeScheduleEngine.scheduleOptionsFor(RakeCategory.VANDE_BHARAT)
    assertEquals(
      listOf(
        RakeScheduleType.WEEKLY,
        RakeScheduleType.MONTHLY,
        RakeScheduleType.QUARTERLY,
        RakeScheduleType.NINTH_MONTHLY
      ),
      vbOptions
    )
    assertFalse(RakeScheduleType.TRIP in vbOptions)
    assertFalse(RakeScheduleType.BRAKE_SCHEDULE in vbOptions)
    assertFalse(RakeScheduleType.POH in vbOptions)
    assertFalse(RakeScheduleType.APOH in vbOptions)
    assertFalse(RakeScheduleType.SPECIAL_ATTENTION in vbOptions)

    assertEquals("IA", RakeScheduleType.IA.boardLabel)
    assertEquals("IA", RakeScheduleType.IA.code)
    assertEquals("IC", RakeScheduleType.IC.boardLabel)
    assertEquals("IC", RakeScheduleType.IC.code)
    assertEquals("IC₂", RakeScheduleType.IC2.boardLabel)
    assertEquals("IC₂", RakeScheduleType.IC2.code)
    assertEquals("BRAKE SCHEDULE", RakeScheduleType.BRAKE_SCHEDULE.boardLabel)
    assertEquals("BRAKE SCHEDULE", RakeScheduleType.BRAKE_SCHEDULE.code)
    assertEquals("BRAKE SCHEDULE", RakeScheduleType.BRAKE_SCHEDULE.shareSheetLabel)
    assertEquals("POH", RakeScheduleType.POH.boardLabel)
    assertEquals("POH", RakeScheduleType.POH.code)
    assertEquals("A/POH", RakeScheduleType.APOH.boardLabel)
    assertEquals("A/POH", RakeScheduleType.APOH.code)
    assertEquals("Special attention", RakeScheduleType.SPECIAL_ATTENTION.boardLabel)
    assertEquals("Special attention", RakeScheduleType.SPECIAL_ATTENTION.code)
    assertEquals("NINE-MONTHLY", RakeScheduleType.NINTH_MONTHLY.boardLabel)
    assertEquals("NINE-MONTHLY", RakeScheduleType.NINTH_MONTHLY.code)
    assertEquals("NINE-MONTHLY", RakeScheduleType.NINTH_MONTHLY.shareSheetLabel)
    assertEquals(RakeScheduleType.IA, RakeScheduleType.fromRaw("Ia"))
    assertEquals(RakeScheduleType.IC, RakeScheduleType.fromRaw("Ic"))
    assertEquals(RakeScheduleType.IC2, RakeScheduleType.fromRaw("IC2"))
    assertEquals(RakeScheduleType.IC2, RakeScheduleType.fromRaw("IC₂"))
    assertEquals(RakeScheduleType.BRAKE_SCHEDULE, RakeScheduleType.fromRaw("BRAKE SCHEDULE"))
    assertEquals(RakeScheduleType.BRAKE_SCHEDULE, RakeScheduleType.fromRaw("BRAKE_SCHEDULE"))
    assertEquals(RakeScheduleType.POH, RakeScheduleType.fromRaw("poh"))
    assertEquals(RakeScheduleType.APOH, RakeScheduleType.fromRaw("A/POH"))
    assertEquals(RakeScheduleType.APOH, RakeScheduleType.fromRaw("apoh"))
    assertEquals(RakeScheduleType.SPECIAL_ATTENTION, RakeScheduleType.fromRaw("Special attention"))
    assertEquals(RakeScheduleType.SPECIAL_ATTENTION, RakeScheduleType.fromRaw("SPECIAL_ATTENTION"))
    assertEquals(RakeScheduleType.NINTH_MONTHLY, RakeScheduleType.fromRaw("NINE-MONTHLY"))
    assertEquals(RakeScheduleType.NINTH_MONTHLY, RakeScheduleType.fromRaw("9th MONTHLY"))
    assertEquals(RakeScheduleType.NINTH_MONTHLY, RakeScheduleType.fromRaw("NINTH_MONTHLY"))
  }

  @Test
  fun buildTargets_groups3PhaseEmuInto3CarUnits_memuBhelVbInto4CarUnits_withBoardExpressions() {
    val emu3p = DefaultRakeFormations.all.first { it.categoryEnum == RakeCategory.EMU_3PHASE_12CAR }
    val emuTargets = RakeScheduleEngine.buildTargets(emu3p)
    assertEquals(4, emuTargets.size)
    assertEquals(listOf("U_1", "U_2", "U_3", "U_4"), emuTargets.map { it.key })
    assertTrue(emuTargets.all { it.coaches.size == 3 })
    assertTrue(emuTargets.all { it.boardExpression.contains(" + ") })

    val memu12 = DefaultRakeFormations.all.first {
      it.categoryEnum == RakeCategory.MEMU_3PHASE_12CAR && it.carCount == 12
    }
    val memuTargets = RakeScheduleEngine.buildTargets(memu12)
    assertEquals(3, memuTargets.size)
    assertEquals(listOf("U_1", "U_2", "U_3"), memuTargets.map { it.key })
    assertTrue(memuTargets.all { it.coaches.size == 4 })
    assertTrue(memuTargets.all { it.boardExpression.split(" + ").size == 4 })

    val bhelMemu = DefaultRakeFormations.all.first { it.categoryEnum == RakeCategory.MEMU_BHEL }
    val bhelTargets = RakeScheduleEngine.buildTargets(bhelMemu)
    assertEquals(bhelMemu.carCount / 4, bhelTargets.size)
    assertTrue(bhelTargets.all { it.coaches.size == 4 })

    val vb16 = RakeFormation(
      id = "vb_kcg_16",
      rakeName = "KCG VB 16-Car",
      category = RakeCategory.VANDE_BHARAT.name,
      coaches = RakeFormationEngine.buildTemplateCoaches(RakeCategory.VANDE_BHARAT, 16)
    )
    val vb16Targets = RakeScheduleEngine.buildTargets(vb16)
    assertEquals(4, vb16Targets.size)
    assertEquals(listOf("U_1", "U_2", "U_3", "U_4"), vb16Targets.map { it.key })
    assertTrue(vb16Targets.all { it.coaches.size == 4 })

    val vb20 = RakeFormation(
      id = "vb_ned_20",
      rakeName = "NED VB 20-Car",
      category = RakeCategory.VANDE_BHARAT.name,
      coaches = RakeFormationEngine.buildTemplateCoaches(RakeCategory.VANDE_BHARAT, 20)
    )
    val vb20Targets = RakeScheduleEngine.buildTargets(vb20)
    assertEquals(5, vb20Targets.size)
    assertEquals(listOf("U_1", "U_2", "U_3", "U_4", "U_5"), vb20Targets.map { it.key })
    assertTrue(vb20Targets.all { it.coaches.size == 4 })
  }

  @Test
  fun buildTargets_conventionalEmuIsCoachWisePerCoach() {
    val convEmu = DefaultRakeFormations.all.first { it.categoryEnum == RakeCategory.EMU_CONV_9CAR }
    val targets = RakeScheduleEngine.buildTargets(convEmu)
    assertEquals(convEmu.carCount, targets.size)
    assertEquals("C_1", targets.first().key)
    assertEquals("C_${convEmu.carCount}", targets.last().key)
    assertTrue(targets.all { it.coaches.size == 1 && it.boardExpression.isNotBlank() })
  }

  @Test
  fun roadEligibilityAndUniqueness_allowsCompleteRakesUpTo24_andExcludesDuplicates() {
    val emu3p = DefaultRakeFormations.all.first { it.categoryEnum == RakeCategory.EMU_3PHASE_12CAR }
    val convEmu = DefaultRakeFormations.all.first { it.categoryEnum == RakeCategory.EMU_CONV_9CAR }
    val vb16 = RakeFormation(
      id = "vb_16car",
      rakeName = "VB 16-Car",
      category = RakeCategory.VANDE_BHARAT.name,
      coaches = RakeFormationEngine.buildTemplateCoaches(RakeCategory.VANDE_BHARAT, 16)
    )
    val vb20 = RakeFormation(
      id = "vb_20car",
      rakeName = "VB 20-Car",
      category = RakeCategory.VANDE_BHARAT.name,
      coaches = RakeFormationEngine.buildTemplateCoaches(RakeCategory.VANDE_BHARAT, 20)
    )
    val oversized25 = RakeFormation(
      id = "oversized_25car",
      rakeName = "Invalid 25-Car",
      category = RakeCategory.VANDE_BHARAT.name,
      coaches = (1..25).map { pos ->
        RakeCoach(position = pos.toLong(), coachNumber = "2500$pos", coachType = CoachRole.TC.name)
      }
    )

    assertTrue(RakeScheduleEngine.isEligibleForRoad(emu3p))
    assertTrue(RakeScheduleEngine.isEligibleForRoad(convEmu))
    assertTrue(RakeScheduleEngine.isEligibleForRoad(vb16))
    assertTrue(RakeScheduleEngine.isEligibleForRoad(vb20))
    assertFalse(RakeScheduleEngine.isEligibleForRoad(oversized25))

    val currentSelections = mapOf(
      MaintenanceRoad.ROAD_1 to RakeScheduleEngine.createEntryForRake(MaintenanceRoad.ROAD_1, emu3p)
    )
    val road2Options = RakeScheduleEngine.availableRakesForRoad(
      road = MaintenanceRoad.ROAD_2,
      allRakes = listOf(emu3p, convEmu, vb16, oversized25),
      currentRoadSelections = currentSelections
    )
    assertEquals(setOf(convEmu.id, vb16.id), road2Options.map { it.id }.toSet())
  }

  @Test
  fun sanitizeAndDeduplicate_enforcesCategoryScheduleTypesAndUniqueRoads_andWhiteboardShareText() {
    val emu3p = DefaultRakeFormations.all.first { it.categoryEnum == RakeCategory.EMU_3PHASE_12CAR }
    val convEmu = DefaultRakeFormations.all.first { it.categoryEnum == RakeCategory.EMU_CONV_9CAR }
    val vb16 = RakeFormation(
      id = "vb_kcg_16",
      rakeName = "KCG VB",
      category = RakeCategory.VANDE_BHARAT.name,
      coaches = RakeFormationEngine.buildTemplateCoaches(RakeCategory.VANDE_BHARAT, 16)
    )

    val rawRoads = mapOf(
      MaintenanceRoad.ROAD_1 to RakeScheduleEngine.createEntryForRake(
        road = MaintenanceRoad.ROAD_1,
        rake = vb16,
        existingSchedules = mapOf("U_1" to "QUARTERLY", "U_2" to "WEEKLY", "U_3" to "MONTHLY", "U_4" to "TRIP")
      ),
      // Duplicate rake on Road 2 must be stripped
      MaintenanceRoad.ROAD_2 to RakeScheduleEngine.createEntryForRake(
        road = MaintenanceRoad.ROAD_2,
        rake = vb16
      ),
      MaintenanceRoad.ROAD_3 to RakeScheduleEngine.createEntryForRake(
        road = MaintenanceRoad.ROAD_3,
        rake = convEmu,
        existingSchedules = mapOf("C_1" to "Ia", "C_2" to "Trip", "C_8" to "IC2", "C_9" to "Ic", "C_3" to "WEEKLY")
      )
    )

    val cleaned = RakeScheduleEngine.sanitizeAndDeduplicate(rawRoads, listOf(emu3p, convEmu, vb16))
    assertEquals(setOf("ROAD_1", "ROAD_3"), cleaned.keys)
    // U_4 TRIP on Vande Bharat must be stripped
    assertEquals(
      mapOf("U_1" to "QUARTERLY", "U_2" to "WEEKLY", "U_3" to "MONTHLY"),
      cleaned["ROAD_1"]?.itemSchedules
    )
    assertEquals(ScheduleGranularity.BASIC_UNIT_WISE.name, cleaned["ROAD_1"]?.granularity)
    assertEquals(
      mapOf("C_1" to "IA", "C_2" to "TRIP", "C_8" to "IC2", "C_9" to "IC"),
      cleaned["ROAD_3"]?.itemSchedules
    )
    assertEquals(ScheduleGranularity.COACH_WISE.name, cleaned["ROAD_3"]?.granularity)

    val shareText = RakeScheduleEngine.formatShareText(
      date = LocalDate.of(2026, 11, 25),
      roads = mapOf(
        MaintenanceRoad.ROAD_1 to cleaned["ROAD_1"]!!,
        MaintenanceRoad.ROAD_3 to cleaned["ROAD_3"]!!
      ),
      allRakes = listOf(emu3p, convEmu, vb16),
      dayRemarks = "All roads ready by 17:00"
    )
    assertTrue(shareText.contains("TODAY'S SCHEDULE"))
    assertTrue(shareText.contains("R1 / Vande Bharat → KCG VB (16-Car · Basic Unit Wise)"))
    assertTrue(shareText.contains("R2 (Road 2): — Open —"))
    assertTrue(shareText.contains("R3 / EMU Conv → ${convEmu.rakeName} (9-Car · Coach Wise)"))
    assertTrue(shareText.contains("⇒  Quarterly"))
    assertTrue(shareText.contains("⇒  Weekly"))
    assertTrue(shareText.contains("⇒  Monthly"))
    assertTrue(shareText.contains("⇒  Trip"))
    assertTrue(shareText.contains("⇒  IA"))
    assertTrue(shareText.contains("⇒  IC"))
    assertTrue(shareText.contains("⇒  IC₂"))
  }

  @Test
  fun computeLastMaintenanceDates_mergesStoredRakeDatesWithDailyScheduleHistory() {
    val baseRake = DefaultRakeFormations.all.first { it.categoryEnum == RakeCategory.EMU_3PHASE_12CAR }.copy(
      lastIaDate = "2026-10-10",
      lastIcDate = "2026-11-28",
      lastPohDate = "2025-08-15"
    )

    val schedules = listOf(
      DailyRakeScheduleRecord(
        id = "2026-11-12",
        date = "2026-11-12",
        roads = mapOf(
          "ROAD_1" to RoadScheduleEntry(
            road = "ROAD_1",
            rakeId = baseRake.id,
            rakeName = baseRake.rakeName,
            rakeCategory = baseRake.category,
            coachCount = baseRake.carCount.toLong(),
            granularity = ScheduleGranularity.BASIC_UNIT_WISE.name,
            itemSchedules = mapOf("U_1" to "Ia", "U_2" to "TRIP")
          )
        )
      ),
      DailyRakeScheduleRecord(
        id = "2026-11-20",
        date = "2026-11-20",
        roads = mapOf(
          "ROAD_2" to RoadScheduleEntry(
            road = "ROAD_2",
            rakeId = "",
            rakeName = baseRake.rakeName,
            rakeCategory = baseRake.category,
            coachCount = baseRake.carCount.toLong(),
            granularity = ScheduleGranularity.BASIC_UNIT_WISE.name,
            itemSchedules = mapOf("U_1" to "IC", "U_3" to "POH")
          )
        )
      ),
      DailyRakeScheduleRecord(
        id = "2026-11-29",
        date = "2026-11-29",
        roads = mapOf(
          "ROAD_1" to RoadScheduleEntry(
            road = "ROAD_1",
            rakeId = baseRake.id,
            rakeName = baseRake.rakeName,
            rakeCategory = baseRake.category,
            coachCount = baseRake.carCount.toLong(),
            granularity = ScheduleGranularity.BASIC_UNIT_WISE.name,
            itemSchedules = mapOf("U_1" to "IA")
          )
        )
      )
    )

    val merged = RakeScheduleEngine.computeLastMaintenanceDates(baseRake, schedules)
    // Latest IA comes from 2026-11-29 schedule (newer than 2026-10-10 & 2026-11-12)
    assertEquals("2026-11-29", merged.lastIaDate)
    // Latest IC stays 2026-11-28 from stored rake field (newer than 2026-11-20 schedule)
    assertEquals("2026-11-28", merged.lastIcDate)
    // Latest POH comes from 2026-11-20 schedule (newer than 2025-08-15 stored field)
    assertEquals("2026-11-20", merged.lastPohDate)

    assertEquals("29 Nov 2026", RakeScheduleEngine.formatMaintenanceDate(merged.lastIaDate))
    assertEquals("", RakeScheduleEngine.normalizeIsoDate("29-11-2026"))

    val shareText = RakeFormationEngine.formatRakeShareText(baseRake, merged)
    assertTrue(shareText.contains("Last Done — IA: 29 Nov 2026 | IC: 28 Nov 2026 | POH: 20 Nov 2026"))
  }

  @Test
  fun computeLastMaintenanceDates_countsIc2ScheduleAsLastIcDate() {
    val memu = DefaultRakeFormations.all.first { it.categoryEnum == RakeCategory.MEMU_3PHASE_12CAR }.copy(
      lastIcDate = "2026-10-01"
    )
    val schedule = DailyRakeScheduleRecord(
      id = "2026-11-30",
      date = "2026-11-30",
      roads = mapOf(
        "ROAD_2" to RoadScheduleEntry(
          road = "ROAD_2",
          rakeId = memu.id,
          rakeName = memu.rakeName,
          rakeCategory = memu.category,
          coachCount = memu.carCount.toLong(),
          granularity = ScheduleGranularity.BASIC_UNIT_WISE.name,
          itemSchedules = mapOf("U_1" to "IC2", "U_2" to "TRIP")
        )
      )
    )
    val merged = RakeScheduleEngine.computeLastMaintenanceDates(memu, listOf(schedule))
    assertEquals("2026-11-30", merged.lastIcDate)
  }

  @Test
  fun moveOrSwapRoad_preservesSchedulesAndUpdatesRoadKeys_andRoleAccessRestrictedToSiSseAdmin() {
    assertTrue(RakeScheduleEngine.canChangeScheduleRoads(UserRole.SHIFT_INCHARGE))
    assertTrue(RakeScheduleEngine.canChangeScheduleRoads(UserRole.SSE))
    assertTrue(RakeScheduleEngine.canChangeScheduleRoads(UserRole.ADMIN))
    assertFalse(RakeScheduleEngine.canChangeScheduleRoads(UserRole.SUPERVISOR))
    assertFalse(RakeScheduleEngine.canChangeScheduleRoads(UserRole.JE))
    assertFalse(RakeScheduleEngine.canChangeScheduleRoads(UserRole.STOREMATE))
    assertFalse(RakeScheduleEngine.canChangeScheduleRoads(UserRole.TECHNICIAN))

    val today = LocalDate.of(2026, 12, 4)
    val yesterday = today.minusDays(1)
    val tomorrow = today.plusDays(1)

    // Current & future dates follow RAKES edit/full control and road reassignment role rules; past dates lock ALL non-Admins
    UserRole.entries.forEach { role ->
      val access = RoleAccessPolicy.resolve(role)
      if (role == UserRole.ADMIN) {
        assertFalse(RakeScheduleEngine.isPastDateLocked(yesterday, role, today = today))
        assertTrue(RakeScheduleEngine.canEditScheduleForDate(yesterday, access, today = today))
        assertTrue(RakeScheduleEngine.canChangeScheduleRoadsForDate(yesterday, role, today = today))
      } else {
        assertTrue("$role should be locked on past schedule", RakeScheduleEngine.isPastDateLocked(yesterday, role, today = today))
        assertFalse("$role cannot edit past schedule", RakeScheduleEngine.canEditScheduleForDate(yesterday, access, today = today))
        assertFalse("$role cannot change roads on past schedule", RakeScheduleEngine.canChangeScheduleRoadsForDate(yesterday, role, today = today))
      }
    }
    assertTrue(RakeScheduleEngine.canEditScheduleForDate(today, RoleAccessPolicy.resolve(UserRole.SUPERVISOR), today = today))
    assertTrue(RakeScheduleEngine.canEditScheduleForDate(tomorrow, RoleAccessPolicy.resolve(UserRole.SHIFT_INCHARGE), today = today))
    assertFalse(RakeScheduleEngine.canEditScheduleForDate(today, RoleAccessPolicy.resolve(UserRole.TECHNICIAN), today = today))
    assertTrue(RakeScheduleEngine.canChangeScheduleRoadsForDate(today, UserRole.SHIFT_INCHARGE, today = today))
    assertTrue(RakeScheduleEngine.canChangeScheduleRoadsForDate(tomorrow, UserRole.SSE, today = today))
    assertFalse(RakeScheduleEngine.canChangeScheduleRoadsForDate(today, UserRole.SUPERVISOR, today = today))

    val emu3p = DefaultRakeFormations.all.first { it.categoryEnum == RakeCategory.EMU_3PHASE_12CAR }
    val convEmu = DefaultRakeFormations.all.first { it.categoryEnum == RakeCategory.EMU_CONV_9CAR }

    val r1Entry = RakeScheduleEngine.createEntryForRake(
      road = MaintenanceRoad.ROAD_1,
      rake = emu3p,
      existingSchedules = mapOf("U_1" to "IA", "U_2" to "IC2"),
      remarks = "Pit 1 pantograph check"
    )
    val r2Entry = RakeScheduleEngine.createEntryForRake(
      road = MaintenanceRoad.ROAD_2,
      rake = convEmu,
      existingSchedules = mapOf("C_1" to "IC", "C_2" to "TRIP"),
      remarks = "Brake inspection"
    )
    val initial = mapOf(
      MaintenanceRoad.ROAD_1 to r1Entry,
      MaintenanceRoad.ROAD_2 to r2Entry
    )

    // Swap Road 1 <-> Road 2
    val swapped = RakeScheduleEngine.moveOrSwapRoad(initial, MaintenanceRoad.ROAD_1, MaintenanceRoad.ROAD_2)
    assertEquals(convEmu.id, swapped[MaintenanceRoad.ROAD_1]?.rakeId)
    assertEquals("ROAD_1", swapped[MaintenanceRoad.ROAD_1]?.road)
    assertEquals(mapOf("C_1" to "IC", "C_2" to "TRIP"), swapped[MaintenanceRoad.ROAD_1]?.itemSchedules)
    assertEquals("Brake inspection", swapped[MaintenanceRoad.ROAD_1]?.remarks)

    assertEquals(emu3p.id, swapped[MaintenanceRoad.ROAD_2]?.rakeId)
    assertEquals("ROAD_2", swapped[MaintenanceRoad.ROAD_2]?.road)
    assertEquals(mapOf("U_1" to "IA", "U_2" to "IC2"), swapped[MaintenanceRoad.ROAD_2]?.itemSchedules)
    assertEquals("Pit 1 pantograph check", swapped[MaintenanceRoad.ROAD_2]?.remarks)

    // Move Road 2 -> open Road 3
    val movedToOpen = RakeScheduleEngine.moveOrSwapRoad(swapped, MaintenanceRoad.ROAD_2, MaintenanceRoad.ROAD_3)
    assertEquals(null, movedToOpen[MaintenanceRoad.ROAD_2])
    assertEquals(emu3p.id, movedToOpen[MaintenanceRoad.ROAD_3]?.rakeId)
    assertEquals("ROAD_3", movedToOpen[MaintenanceRoad.ROAD_3]?.road)
    assertEquals(mapOf("U_1" to "IA", "U_2" to "IC2"), movedToOpen[MaintenanceRoad.ROAD_3]?.itemSchedules)
  }

  @Test
  fun tomorrowSchedulesSheet_omitsRoadLabels_preservesDirectionsPitNotesAndNewScheduleTypes() {
    val memu = DefaultRakeFormations.all.first { it.categoryEnum == RakeCategory.MEMU_3PHASE_12CAR }
    val convEmu = DefaultRakeFormations.all.first { it.categoryEnum == RakeCategory.EMU_CONV_9CAR }

    val roads = mapOf(
      MaintenanceRoad.ROAD_1 to RakeScheduleEngine.createEntryForRake(
        road = MaintenanceRoad.ROAD_1,
        rake = memu,
        existingSchedules = mapOf("U_1" to "APOH", "U_2" to "SPECIAL_ATTENTION", "U_3" to "TRIP"),
        startEnd = "KZJ",
        finishEnd = "SC"
      ),
      MaintenanceRoad.ROAD_2 to RakeScheduleEngine.createEntryForRake(
        road = MaintenanceRoad.ROAD_2,
        rake = convEmu,
        existingSchedules = mapOf("C_1" to "SPECIAL_ATTENTION"),
        startEnd = "SC",
        finishEnd = "KZJ"
      )
    )

    val sanitized = RakeScheduleEngine.sanitizeAndDeduplicate(roads, listOf(memu, convEmu))
    assertEquals("KZJ", sanitized["ROAD_1"]?.startEnd)
    assertEquals("SC", sanitized["ROAD_1"]?.finishEnd)
    assertEquals("APOH", sanitized["ROAD_1"]?.itemSchedules?.get("U_1"))
    assertEquals("SPECIAL_ATTENTION", sanitized["ROAD_1"]?.itemSchedules?.get("U_2"))

    val sheet = com.example.share.RakeScheduleExporter.buildSheetData(
      date = LocalDate.of(2026, 12, 2),
      roads = roads,
      allRakes = listOf(memu, convEmu),
      dayRemarks = "Check SC end coupler",
      unitPitNotes = mapOf("ROAD_1:U_2" to "2nd Half in pit")
    )
    assertEquals("Tomorrow's Schedules", sheet.bannerTitle)
    assertEquals("02/12/26", sheet.dateText)
    assertTrue(sheet.headingText.startsWith("Tomorrow's Schedules"))
    assertTrue(sheet.headingText.contains("02/12/26"))
    assertEquals(2, sheet.sections.size)
    assertEquals("3Ph MEMU 12 Car", sheet.sections[0].headerTitle)
    assertEquals("KZJ ⇄ SC", sheet.sections[0].directionSummary)
    assertTrue(sheet.sections[0].blocks[0].expression.contains("-"))
    assertFalse(sheet.sections[0].blocks[0].expression.contains("+"))
    assertEquals("2nd Half in pit", sheet.sections[0].blocks[1].pitNote)
    assertEquals("SC ⇄ KZJ", sheet.sections[1].directionSummary)
    assertEquals("(KZJ End)", com.example.share.RakeScheduleExporter.formatEndTagDisplay("KZJ"))
    assertEquals("(SC End)", com.example.share.RakeScheduleExporter.formatEndTagDisplay("SC"))

    val summary = com.example.share.RakeScheduleExporter.buildPlainTextSummary(sheet)
    assertTrue(summary.contains("Tomorrow's Schedules"))
    assertTrue(summary.contains("KZJ ⇄ SC"))
    assertTrue(summary.contains("A/POH"))
    assertTrue(summary.contains("Special attention"))
    assertTrue(summary.contains("(2nd Half in pit)"))
    assertFalse(summary.contains("Road 1"))
    assertFalse(summary.contains("Road 2"))
  }

  @Test
  fun vandeBharatMaintenanceDates_tracksMonthlyQuarterlyNinthMonthlyAndSs1_andMatchesVbSearch() {
    val vbRake = RakeFormation(
      id = "vb_test_16",
      rakeName = "20833-20834",
      category = RakeCategory.VANDE_BHARAT.name,
      coaches = RakeFormationEngine.buildTemplateCoaches(RakeCategory.VANDE_BHARAT, 16),
      lastMonthlyDate = "2026-10-15",
      lastQuarterlyDate = "2026-09-01",
      lastNinthMonthlyDate = "2026-06-10",
      lastSs1Date = "2025-12-20"
    )
    assertTrue(RakeFormationEngine.matchesQuery(vbRake, "VB"))
    assertTrue(RakeFormationEngine.matchesQuery(vbRake, "SS1"))

    val schedules = listOf(
      DailyRakeScheduleRecord(
        id = "2026-11-18",
        date = "2026-11-18",
        roads = mapOf(
          "ROAD_1" to RoadScheduleEntry(
            road = "ROAD_1",
            rakeId = vbRake.id,
            rakeName = vbRake.rakeName,
            rakeCategory = vbRake.category,
            coachCount = 16L,
            granularity = ScheduleGranularity.BASIC_UNIT_WISE.name,
            itemSchedules = mapOf("U_1" to "MONTHLY", "U_2" to "QUARTERLY")
          )
        )
      ),
      DailyRakeScheduleRecord(
        id = "2026-12-01",
        date = "2026-12-01",
        roads = mapOf(
          "ROAD_2" to RoadScheduleEntry(
            road = "ROAD_2",
            rakeId = vbRake.id,
            rakeName = vbRake.rakeName,
            rakeCategory = vbRake.category,
            coachCount = 16L,
            granularity = ScheduleGranularity.BASIC_UNIT_WISE.name,
            itemSchedules = mapOf("U_1" to "NINTH_MONTHLY", "U_2" to "WEEKLY")
          )
        )
      )
    )

    val merged = RakeScheduleEngine.computeLastMaintenanceDates(vbRake, schedules)
    assertEquals("2026-11-18", merged.lastMonthlyDate)
    assertEquals("2026-11-18", merged.lastQuarterlyDate)
    assertEquals("2026-12-01", merged.lastNinthMonthlyDate)
    assertEquals("2025-12-20", merged.lastSs1Date)

    val shareText = RakeFormationEngine.formatRakeShareText(vbRake, merged)
    assertTrue(
      shareText.contains(
        "Last Done — Monthly: 18 Nov 2026 | Quarterly: 18 Nov 2026 | Nine-Monthly: 01 Dec 2026 | SS1: 20 Dec 2025"
      )
    )
    assertFalse(shareText.contains("IA:"))
    assertFalse(shareText.contains("POH:"))
  }

  @Test
  fun computeAllLastMaintenanceDates_matchesSingleRakeComputation_andHandlesMalformedDataSafely() {
    val emuRake = RakeFormation(
      id = "rake_emu_1",
      rakeName = "188396-188397",
      category = RakeCategory.EMU_3PHASE_12CAR.name,
      lastIaDate = "2026-10-01",
      lastPohDate = "2025-05-12"
    )
    val vbRake = RakeFormation(
      id = "rake_vb_1",
      rakeName = "20833-20834",
      category = RakeCategory.VANDE_BHARAT.name,
      lastMonthlyDate = "2026-10-10",
      lastSs1Date = "2025-11-30"
    )
    val blankIdRake = RakeFormation(
      id = "",
      rakeName = "LEGACY-NAME-RAKE",
      category = RakeCategory.MEMU_3PHASE_12CAR.name,
      coaches = emptyList()
    )

    val schedules = listOf(
      DailyRakeScheduleRecord(
        id = "invalid-date-doc",
        date = "not-a-date",
        roads = mapOf(
          "ROAD_1" to RoadScheduleEntry(
            road = "ROAD_1",
            rakeId = emuRake.id,
            rakeName = emuRake.rakeName,
            itemSchedules = mapOf("U_1" to "IA")
          )
        )
      ),
      DailyRakeScheduleRecord(
        id = "2026-11-20",
        date = "",
        roads = mapOf(
          "ROAD_1" to RoadScheduleEntry(
            road = "ROAD_1",
            rakeId = emuRake.id,
            rakeName = emuRake.rakeName,
            itemSchedules = mapOf("U_1" to "IA", "U_2" to "IC2", "U_3" to "BRAKE_SCHEDULE")
          ),
          "ROAD_2" to RoadScheduleEntry(
            road = "ROAD_2",
            rakeId = "",
            rakeName = "legacy-name-rake",
            itemSchedules = mapOf("U_1" to "IC")
          ),
          "ROAD_3" to RoadScheduleEntry(
            road = "ROAD_3",
            rakeId = vbRake.id,
            rakeName = vbRake.rakeName,
            itemSchedules = mapOf("U_1" to "MONTHLY", "U_2" to "QUARTERLY", "U_3" to "NINTH_MONTHLY")
          )
        )
      )
    )

    val allRakes = listOf(emuRake, vbRake, blankIdRake)
    val batchResult = RakeScheduleEngine.computeAllLastMaintenanceDates(allRakes, schedules)

    allRakes.forEach { rake ->
      val key = rake.id.ifBlank { rake.rakeName }
      assertEquals(
        RakeScheduleEngine.computeLastMaintenanceDates(rake, schedules),
        batchResult[key]
      )
    }

    assertEquals("2026-11-20", batchResult[emuRake.id]?.lastIaDate)
    assertEquals("2026-11-20", batchResult[emuRake.id]?.lastIcDate)
    assertEquals("2025-05-12", batchResult[emuRake.id]?.lastPohDate)
    assertEquals("2026-11-20", batchResult[vbRake.id]?.lastMonthlyDate)
    assertEquals("2026-11-20", batchResult[vbRake.id]?.lastQuarterlyDate)
    assertEquals("2026-11-20", batchResult[vbRake.id]?.lastNinthMonthlyDate)
    assertEquals("2025-11-30", batchResult[vbRake.id]?.lastSs1Date)
    assertEquals("2026-11-20", batchResult[blankIdRake.rakeName]?.lastIcDate)
  }

  @Test
  fun extensionRoad_ordersUnderParentRoad_neverDisplaysRoad4_andDeduplicatesAcross4Roads() {
    val r1 = RakeFormation(
      id = "r1",
      rakeName = "188396-188397",
      category = RakeCategory.EMU_3PHASE_12CAR.name,
      coaches = RakeFormationEngine.buildTemplateCoaches(RakeCategory.EMU_3PHASE_12CAR, 12)
    )
    val r2 = RakeFormation(
      id = "r2",
      rakeName = "109049B-109050B",
      category = RakeCategory.EMU_CONV_9CAR.name,
      coaches = RakeFormationEngine.buildTemplateCoaches(RakeCategory.EMU_CONV_9CAR, 9)
    )
    val r3 = RakeFormation(
      id = "r3",
      rakeName = "218091-218092",
      category = RakeCategory.MEMU_3PHASE_12CAR.name,
      coaches = RakeFormationEngine.buildTemplateCoaches(RakeCategory.MEMU_3PHASE_12CAR, 12)
    )
    val r4 = RakeFormation(
      id = "r4",
      rakeName = "218095-218096",
      category = RakeCategory.MEMU_3PHASE_12CAR.name,
      coaches = RakeFormationEngine.buildTemplateCoaches(RakeCategory.MEMU_3PHASE_12CAR, 12)
    )
    val allRakes = listOf(r1, r2, r3, r4)

    val rawRoads = mapOf(
      MaintenanceRoad.ROAD_1 to RakeScheduleEngine.createEntryForRake(
        road = MaintenanceRoad.ROAD_1,
        rake = r1,
        existingSchedules = mapOf("U_1" to "IA")
      ),
      MaintenanceRoad.ROAD_2 to RakeScheduleEngine.createEntryForRake(
        road = MaintenanceRoad.ROAD_2,
        rake = r2,
        existingSchedules = mapOf("C_1" to "IC")
      ),
      MaintenanceRoad.ROAD_3 to RakeScheduleEngine.createEntryForRake(
        road = MaintenanceRoad.ROAD_3,
        rake = r3,
        existingSchedules = mapOf("U_1" to "TRIP")
      ),
      MaintenanceRoad.ROAD_4 to RakeScheduleEngine.createEntryForRake(
        road = MaintenanceRoad.ROAD_4,
        rake = r4,
        existingSchedules = mapOf("U_1" to "APOH"),
        extensionOf = MaintenanceRoad.ROAD_2.name
      )
    )

    val cleaned = RakeScheduleEngine.sanitizeAndDeduplicate(rawRoads, allRakes)
    assertEquals(setOf("ROAD_1", "ROAD_2", "ROAD_3", "ROAD_4"), cleaned.keys)
    assertEquals("", cleaned["ROAD_1"]?.extensionOf)
    assertEquals("ROAD_2", cleaned["ROAD_4"]?.extensionOf)
    assertEquals("Road 2 Ext", cleaned["ROAD_4"]?.displayLabel(MaintenanceRoad.ROAD_4))
    assertEquals("R2 Ext", cleaned["ROAD_4"]?.displayShortLabel(MaintenanceRoad.ROAD_4))

    val ordered = MaintenanceRoad.orderedForDisplay(rawRoads)
    assertEquals(
      listOf(MaintenanceRoad.ROAD_1, MaintenanceRoad.ROAD_2, MaintenanceRoad.ROAD_4, MaintenanceRoad.ROAD_3),
      ordered
    )

    val shareText = RakeScheduleEngine.formatShareText(LocalDate.of(2026, 12, 5), rawRoads, allRakes)
    assertTrue(shareText.contains("R2 Ext /"))
    assertFalse(shareText.contains("Road 4"))
    assertFalse(shareText.contains("R4"))

    // Moving ROAD_4 -> ROAD_1 clears extensionOf on ROAD_1 and sets extensionOf on swapped ROAD_4
    val swapped = RakeScheduleEngine.moveOrSwapRoad(rawRoads, MaintenanceRoad.ROAD_4, MaintenanceRoad.ROAD_1)
    assertEquals(r4.id, swapped[MaintenanceRoad.ROAD_1]?.rakeId)
    assertEquals("", swapped[MaintenanceRoad.ROAD_1]?.extensionOf)
    assertEquals(r1.id, swapped[MaintenanceRoad.ROAD_4]?.rakeId)
    assertEquals("ROAD_2", swapped[MaintenanceRoad.ROAD_4]?.extensionOf)
  }
}


