package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

  @Test
  fun buildSheetDocument_withScheduledRake_fillsReferenceStyleFieldsAndFirstLine() {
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

    val options = JobCardEngine.scheduledOptionsForDate(
      date = date,
      rakes = listOf(rake),
      rakeSchedules = listOf(scheduleRecord)
    )
    assertEquals(1, options.size)

    val doc = JobCardEngine.buildSheetDocument(
      scheduleDate = date,
      option = options.first()
    )

    assertTrue(doc.hasSelectedSchedule)
    assertEquals("198870+866+869", doc.compactRakeNumber)
    assertEquals("16/12/26", doc.topSlip.dateDisplay)
    assertEquals("Electrical", doc.topSlip.sectionName)
    assertEquals("Pneumatic", doc.bottomSlip.sectionName)

    // 16 columns total: 12 populated coaches + 4 blank trailing columns
    assertEquals(16, doc.topSlip.coachCells.size)
    assertEquals("198870", doc.topSlip.coachCells[0].coachNumberDisplay)
    assertEquals("T", doc.topSlip.coachCells[0].scheduleCode)
    assertEquals("868", doc.topSlip.coachCells[1].coachNumberDisplay)
    assertEquals("T", doc.topSlip.coachCells[1].scheduleCode)
    assertEquals("866", doc.topSlip.coachCells[4].coachNumberDisplay)
    assertEquals("DMC", doc.topSlip.coachCells[4].coachRoleTag)
    assertEquals("IA", doc.topSlip.coachCells[4].scheduleCode)
    assertEquals("198869", doc.topSlip.coachCells[11].coachNumberDisplay)
    assertEquals("T", doc.topSlip.coachCells[11].scheduleCode)
    assertEquals("", doc.topSlip.coachCells[12].coachNumberDisplay)
    assertEquals("", doc.topSlip.coachCells[12].scheduleCode)

    // Auto-populated first line matching reference image
    assertEquals(1, doc.topSlip.repairLines.size)
    val firstLine = doc.topSlip.repairLines.first()
    assertEquals(listOf("198870", "198866", "198869"), firstLine.coachNumbers)
    assertEquals("Trip / IA Schedule to be carried out →", firstLine.repairText)
    assertEquals(firstLine.repairText, doc.bottomSlip.repairLines.first().repairText)
  }

  @Test
  fun buildSheetDocument_withNoScheduleSelected_rendersPrintedTemplateOnly() {
    val date = LocalDate.of(2026, 12, 16)
    val doc = JobCardEngine.buildSheetDocument(
      scheduleDate = date,
      option = null
    )

    assertFalse(doc.hasSelectedSchedule)
    assertEquals("", doc.topSlip.dateDisplay)
    assertEquals("", doc.topSlip.rakeNumberDisplay)
    assertEquals("", doc.topSlip.sectionName)
    assertEquals("", doc.bottomSlip.sectionName)
    assertEquals(16, doc.topSlip.coachCells.size)
    assertTrue(doc.topSlip.coachCells.all { it.coachNumberDisplay.isEmpty() && it.scheduleCode.isEmpty() })
    assertTrue(doc.topSlip.repairLines.isEmpty())
    assertTrue(doc.bottomSlip.repairLines.isEmpty())
  }
}
