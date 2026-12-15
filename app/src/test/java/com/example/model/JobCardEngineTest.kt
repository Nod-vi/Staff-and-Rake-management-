package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class JobCardEngineTest {

  private fun buildMemu12CarRake(): RakeFormation {
    val coaches = listOf(
      RakeCoach(1, "198870", CoachRole.DMC.name),
      RakeCoach(2, "198868", CoachRole.TC1.name),
      RakeCoach(3, "198867", CoachRole.TC2.name),
      RakeCoach(4, "198866", CoachRole.TC3.name),
      RakeCoach(5, "198866", CoachRole.DMC.name),
      RakeCoach(6, "198876", CoachRole.TC1.name),
      RakeCoach(7, "198875", CoachRole.TC2.name),
      RakeCoach(8, "198874", CoachRole.TC3.name),
      RakeCoach(9, "198875", CoachRole.TC3.name),
      RakeCoach(10, "198874", CoachRole.TC2.name),
      RakeCoach(11, "198873", CoachRole.TC1.name),
      RakeCoach(12, "198869", CoachRole.DMC.name)
    )
    return RakeFormation(
      id = "rake_memu_1",
      rakeName = "198870-198866-198869",
      category = RakeCategory.MEMU_3PHASE_12CAR.name,
      coaches = coaches
    )
  }

  private fun buildVandeBharat20CarRake(): RakeFormation {
    val coaches = (1..20).map { pos ->
      val role = when (pos) {
        1, 20 -> CoachRole.DTC
        2, 6, 10, 14, 18 -> CoachRole.MC1
        4, 8, 12, 16 -> CoachRole.MC2
        else -> CoachRole.TC
      }
      RakeCoach(pos.toLong(), "240${100 + pos}", role.name)
    }
    return RakeFormation(
      id = "rake_vb_20",
      rakeName = "240101-240120",
      category = RakeCategory.VANDE_BHARAT.name,
      coaches = coaches
    )
  }

  private fun build3PhaseEmu12CarRake(): RakeFormation {
    val roles = listOf(
      CoachRole.DTC, CoachRole.MC, CoachRole.TC,
      CoachRole.NDTC, CoachRole.MC, CoachRole.TC,
      CoachRole.NDTC, CoachRole.MC, CoachRole.TC,
      CoachRole.TC, CoachRole.MC, CoachRole.DTC
    )
    val coaches = roles.mapIndexed { idx, role ->
      RakeCoach((idx + 1).toLong(), "188${390 + idx}", role.name)
    }
    return RakeFormation(
      id = "rake_3ph_emu",
      rakeName = "188390-188401",
      category = RakeCategory.EMU_3PHASE_12CAR.name,
      coaches = coaches
    )
  }

  private fun buildConvEmu9CarRake(): RakeFormation {
    val roles = listOf(
      CoachRole.MC, CoachRole.TC, CoachRole.TC,
      CoachRole.MC, CoachRole.TC, CoachRole.TC,
      CoachRole.TC, CoachRole.TC, CoachRole.MC
    )
    val coaches = roles.mapIndexed { idx, role ->
      RakeCoach((idx + 1).toLong(), "1090${49 + idx}B", role.name)
    }
    return RakeFormation(
      id = "rake_conv_emu",
      rakeName = "109049B-109052B-109057B",
      category = RakeCategory.EMU_CONV_9CAR.name,
      coaches = coaches
    )
  }

  @Test
  fun buildSheetDocument_memu_usesDmcNumbersUnitSpansAndPerUnitShortCodes() {
    val date = LocalDate.of(2026, 12, 16)
    val rake = buildMemu12CarRake()
    val entry = RakeScheduleEngine.createEntryForRake(
      road = MaintenanceRoad.ROAD_1,
      rake = rake,
      existingSchedules = mapOf(
        "U_1" to RakeScheduleType.TRIP.name,
        "U_2" to RakeScheduleType.IA.name,
        "U_3" to RakeScheduleType.TRIP.name
      )
    )
    val scheduleRecord = DailyRakeScheduleRecord(
      id = date.toString(),
      date = date.toString(),
      roads = mapOf(MaintenanceRoad.ROAD_1.name to entry)
    )

    val options = JobCardEngine.scheduledOptionsForDate(date, listOf(rake), listOf(scheduleRecord))
    assertEquals(1, options.size)

    val doc = JobCardEngine.buildSheetDocument(date, options.first())
    assertTrue(doc.hasSelectedSchedule)
    assertEquals("198870+866+869", doc.compactRakeNumber)
    assertEquals("16/12/26", doc.topSlip.dateDisplay)
    assertEquals("Electrical", doc.topSlip.sectionName)
    assertEquals("Pneumatic", doc.bottomSlip.sectionName)

    // 16 coach cells, grouped into 3 units of 4 + 4 blank trailing cols
    assertEquals(16, doc.topSlip.coachCells.size)
    assertEquals(0, doc.topSlip.coachCells[0].unitIndex)
    assertEquals(1, doc.topSlip.coachCells[4].unitIndex)
    assertEquals(2, doc.topSlip.coachCells[8].unitIndex)
    assertNull(doc.topSlip.coachCells[12].unitIndex)

    // Schedule spans: 3 merged 4-col unit spans with full schedule type (Trip, IA, Trip) + 4 blank trailing spans
    assertEquals(7, doc.topSlip.scheduleSpans.size)
    assertEquals(JobCardScheduleSpan(0, 4, "Trip", true), doc.topSlip.scheduleSpans[0])
    assertEquals(JobCardScheduleSpan(4, 4, "IA", true), doc.topSlip.scheduleSpans[1])
    assertEquals(JobCardScheduleSpan(8, 4, "Trip", true), doc.topSlip.scheduleSpans[2])

    // First line: DMC numbers under Coach no + per-unit short codes before Schedule text
    val firstLine = doc.topSlip.repairLines.first()
    assertEquals(listOf("198870", "198866", "198869"), firstLine.coachNumbers)
    assertEquals("T/IA/T Schedule to be carried out →", firstLine.repairText)
  }

  @Test
  fun buildSheetDocument_vandeBharat20Car_usesFull2DtcNumbersAndWWWMWSpanPrefix() {
    val date = LocalDate.of(2026, 12, 16)
    val rake = buildVandeBharat20CarRake()
    val entry = RakeScheduleEngine.createEntryForRake(
      road = MaintenanceRoad.ROAD_1,
      rake = rake,
      existingSchedules = mapOf(
        "U_1" to RakeScheduleType.WEEKLY.name,
        "U_2" to RakeScheduleType.WEEKLY.name,
        "U_3" to RakeScheduleType.WEEKLY.name,
        "U_4" to RakeScheduleType.MONTHLY.name,
        "U_5" to RakeScheduleType.WEEKLY.name
      )
    )
    val record = DailyRakeScheduleRecord(
      id = date.toString(),
      date = date.toString(),
      roads = mapOf(MaintenanceRoad.ROAD_1.name to entry)
    )

    val option = JobCardEngine.scheduledOptionsForDate(date, listOf(rake), listOf(record)).first()
    val doc = JobCardEngine.buildSheetDocument(date, option)

    // Full 2 DTC numbers in Rake no and under Coach no
    assertEquals("240101+240120", doc.compactRakeNumber)
    assertEquals("240101", doc.topSlip.coachCells.first().coachNumberDisplay)
    assertEquals("240120", doc.topSlip.coachCells.last().coachNumberDisplay)
    assertEquals("102", doc.topSlip.coachCells[1].coachNumberDisplay)

    // 5 merged 4-car unit spans with full schedule type (Weekly, Weekly, Weekly, Monthly, Weekly)
    assertEquals(5, doc.topSlip.scheduleSpans.size)
    assertEquals(
      listOf("Weekly", "Weekly", "Weekly", "Monthly", "Weekly"),
      doc.topSlip.scheduleSpans.map { it.scheduleCode }
    )
    assertTrue(doc.topSlip.scheduleSpans.all { it.colSpan == 4 && it.isUnitGroup })

    val firstLine = doc.topSlip.repairLines.first()
    assertEquals(listOf("240101", "240120"), firstLine.coachNumbers)
    assertEquals("W/W/W/M/W Schedule to be carried out →", firstLine.repairText)
  }

  @Test
  fun buildSheetDocument_threePhaseEmu_usesFull2DtcNumbersAnd4UnitSpans() {
    val date = LocalDate.of(2026, 12, 16)
    val rake = build3PhaseEmu12CarRake()
    val entry = RakeScheduleEngine.createEntryForRake(
      road = MaintenanceRoad.ROAD_2,
      rake = rake,
      existingSchedules = mapOf(
        "U_1" to RakeScheduleType.TRIP.name,
        "U_2" to RakeScheduleType.TRIP.name,
        "U_3" to RakeScheduleType.IA.name,
        "U_4" to RakeScheduleType.IC.name
      )
    )
    val record = DailyRakeScheduleRecord(
      id = date.toString(),
      date = date.toString(),
      roads = mapOf(MaintenanceRoad.ROAD_2.name to entry)
    )

    val option = JobCardEngine.scheduledOptionsForDate(date, listOf(rake), listOf(record)).first()
    val doc = JobCardEngine.buildSheetDocument(date, option)

    assertEquals("188390+188401", doc.compactRakeNumber)
    assertEquals("188390", doc.topSlip.coachCells[0].coachNumberDisplay)
    assertEquals("188401", doc.topSlip.coachCells[11].coachNumberDisplay)
    assertEquals(listOf("188390", "188401"), doc.topSlip.repairLines.first().coachNumbers)
    assertEquals("T/T/IA/IC Schedule to be carried out →", doc.topSlip.repairLines.first().repairText)

    // First 4 spans are 3-car basic units with full schedule type
    assertEquals(JobCardScheduleSpan(0, 3, "Trip", true), doc.topSlip.scheduleSpans[0])
    assertEquals(JobCardScheduleSpan(3, 3, "Trip", true), doc.topSlip.scheduleSpans[1])
    assertEquals(JobCardScheduleSpan(6, 3, "IA", true), doc.topSlip.scheduleSpans[2])
    assertEquals(JobCardScheduleSpan(9, 3, "IC", true), doc.topSlip.scheduleSpans[3])
  }

  @Test
  fun buildSheetDocument_conventionalEmu_usesMcNumbersAndCoachWiseUnmergedSpans() {
    val date = LocalDate.of(2026, 12, 16)
    val rake = buildConvEmu9CarRake()
    val entry = RakeScheduleEngine.createEntryForRake(
      road = MaintenanceRoad.ROAD_3,
      rake = rake,
      existingSchedules = mapOf(
        "C_1" to RakeScheduleType.TRIP.name,
        "C_2" to RakeScheduleType.TRIP.name,
        "C_4" to RakeScheduleType.IA.name
      )
    )
    val record = DailyRakeScheduleRecord(
      id = date.toString(),
      date = date.toString(),
      roads = mapOf(MaintenanceRoad.ROAD_3.name to entry)
    )

    val option = JobCardEngine.scheduledOptionsForDate(date, listOf(rake), listOf(record)).first()
    val doc = JobCardEngine.buildSheetDocument(date, option)

    assertEquals("109049B+052B+057B", doc.compactRakeNumber)
    assertEquals(listOf("109049B", "109052B", "109057B"), doc.topSlip.repairLines.first().coachNumbers)
    assertEquals("T/IA Schedule to be carried out →", doc.topSlip.repairLines.first().repairText)

    // Conventional EMU must NOT merge coaches into unit spans
    assertEquals(16, doc.topSlip.scheduleSpans.size)
    assertTrue(doc.topSlip.scheduleSpans.all { it.colSpan == 1 && !it.isUnitGroup })
    assertEquals("Trip", doc.topSlip.scheduleSpans[0].scheduleCode)
    assertEquals("Trip", doc.topSlip.scheduleSpans[1].scheduleCode)
    assertEquals("IA", doc.topSlip.scheduleSpans[3].scheduleCode)
  }

  @Test
  fun buildSheetDocument_withNoScheduleSelected_rendersPrintedTemplateOnly() {
    val date = LocalDate.of(2026, 12, 16)
    val doc = JobCardEngine.buildSheetDocument(date, null)

    assertFalse(doc.hasSelectedSchedule)
    assertEquals("", doc.topSlip.dateDisplay)
    assertEquals("", doc.topSlip.rakeNumberDisplay)
    assertEquals("", doc.topSlip.sectionName)
    assertEquals("", doc.bottomSlip.sectionName)
    assertEquals(16, doc.topSlip.coachCells.size)
    assertEquals(16, doc.topSlip.scheduleSpans.size)
    assertTrue(doc.topSlip.coachCells.all { it.coachNumberDisplay.isEmpty() && it.scheduleCode.isEmpty() })
    assertTrue(doc.topSlip.repairLines.isEmpty())
    assertTrue(doc.bottomSlip.repairLines.isEmpty())
  }
}
