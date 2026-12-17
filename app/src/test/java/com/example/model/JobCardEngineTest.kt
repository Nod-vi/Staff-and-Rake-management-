package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class JobCardEngineTest {

  private fun buildMemu12CarRake(category: RakeCategory = RakeCategory.MEMU_3PHASE_12CAR): RakeFormation {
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
      id = "rake_${category.name}",
      rakeName = "198870-198866-198869",
      category = category.name,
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
  fun buildSheetDocument_threePhaseMemu_generates6SectionJobCardsWithUnitSpansAndShortPrefix() {
    val date = LocalDate.of(2026, 12, 16)
    val rake = buildMemu12CarRake(RakeCategory.MEMU_3PHASE_12CAR)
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

    // 3-Phase MEMU gets first 6 sections (3 PDF pages of 2 slips each)
    assertEquals(
      listOf("ELECTRICAL", "PNEUMATIC", "MECHANICAL", "ROTARY", "BODY", "MEDHA"),
      doc.slips.map { it.sectionName }
    )
    assertEquals(3, doc.pageCount)

    val firstSlip = doc.slips.first()
    assertEquals("16/12/26", firstSlip.dateDisplay)
    assertEquals(16, firstSlip.coachCells.size)
    assertEquals("198870", firstSlip.coachCells[0].coachNumberDisplay)
    assertEquals("868", firstSlip.coachCells[1].coachNumberDisplay)
    assertEquals("867", firstSlip.coachCells[2].coachNumberDisplay)
    assertEquals("866", firstSlip.coachCells[3].coachNumberDisplay)
    assertEquals("198866", firstSlip.coachCells[4].coachNumberDisplay)
    assertEquals("876", firstSlip.coachCells[5].coachNumberDisplay)
    assertEquals("198869", firstSlip.coachCells[11].coachNumberDisplay)
    assertEquals(0, firstSlip.coachCells[0].unitIndex)
    assertEquals(1, firstSlip.coachCells[4].unitIndex)
    assertEquals(2, firstSlip.coachCells[8].unitIndex)
    assertNull(firstSlip.coachCells[12].unitIndex)

    assertEquals(7, firstSlip.scheduleSpans.size)
    assertEquals(JobCardScheduleSpan(0, 4, "Trip", true), firstSlip.scheduleSpans[0])
    assertEquals(JobCardScheduleSpan(4, 4, "IA", true), firstSlip.scheduleSpans[1])
    assertEquals(JobCardScheduleSpan(8, 4, "Trip", true), firstSlip.scheduleSpans[2])

    val firstLine = firstSlip.repairLines.first()
    assertEquals(listOf("198870", "198866", "198869"), firstLine.coachNumbers)
    assertEquals("T/IA/T Schedule to be carried out →", firstLine.repairText)
  }

  @Test
  fun buildSheetDocument_bhelMemu_excludesMedhaSectionAndKeepsMiddleDmcFull() {
    val date = LocalDate.of(2026, 12, 16)
    val rake = buildMemu12CarRake(RakeCategory.MEMU_BHEL)
    val entry = RakeScheduleEngine.createEntryForRake(
      road = MaintenanceRoad.ROAD_1,
      rake = rake,
      existingSchedules = mapOf(
        "U_1" to RakeScheduleType.TRIP.name,
        "U_2" to RakeScheduleType.TRIP.name,
        "U_3" to RakeScheduleType.IA.name
      )
    )
    val record = DailyRakeScheduleRecord(
      id = date.toString(),
      date = date.toString(),
      roads = mapOf(MaintenanceRoad.ROAD_1.name to entry)
    )
    val option = JobCardEngine.scheduledOptionsForDate(date, listOf(rake), listOf(record)).first()
    val doc = JobCardEngine.buildSheetDocument(date, option)

    assertEquals(
      listOf("ELECTRICAL", "PNEUMATIC", "MECHANICAL", "ROTARY", "BODY"),
      doc.slips.map { it.sectionName }
    )
    assertFalse(doc.slips.any { it.section == JobCardSection.MEDHA })
    assertEquals(3, doc.pageCount)

    val firstSlip = doc.slips.first()
    assertEquals("198870", firstSlip.coachCells[0].coachNumberDisplay)
    assertEquals("868", firstSlip.coachCells[1].coachNumberDisplay)
    assertEquals("198866", firstSlip.coachCells[4].coachNumberDisplay)
    assertEquals("876", firstSlip.coachCells[5].coachNumberDisplay)
    assertEquals("198869", firstSlip.coachCells[11].coachNumberDisplay)
    assertEquals(listOf("198870", "198866", "198869"), firstSlip.repairLines.first().coachNumbers)
  }

  @Test
  fun buildSheetDocument_vandeBharat20Car_generates5CardsExcludingBodyWithFull2DtcNumbers() {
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

    // Vande Bharat gets 5 sections EXCEPT BODY (5 cards -> 3 PDF pages)
    assertEquals(
      listOf("ELECTRICAL", "PNEUMATIC", "MECHANICAL", "ROTARY", "MEDHA"),
      doc.slips.map { it.sectionName }
    )
    assertFalse(doc.slips.any { it.section == JobCardSection.BODY })
    assertEquals(3, doc.pageCount)

    val firstSlip = doc.slips.first()
    assertEquals("240101+240120", doc.compactRakeNumber)
    assertEquals("240101", firstSlip.coachCells.first().coachNumberDisplay)
    assertEquals("240120", firstSlip.coachCells.last().coachNumberDisplay)
    assertEquals("102", firstSlip.coachCells[1].coachNumberDisplay)

    assertEquals(5, firstSlip.scheduleSpans.size)
    assertEquals(
      listOf("Weekly", "Weekly", "Weekly", "Monthly", "Weekly"),
      firstSlip.scheduleSpans.map { it.scheduleCode }
    )
    assertTrue(firstSlip.scheduleSpans.all { it.colSpan == 4 && it.isUnitGroup })

    val firstLine = firstSlip.repairLines.first()
    assertEquals(listOf("240101", "240120"), firstLine.coachNumbers)
    assertEquals("W/W/W/M/W Schedule to be carried out →", firstLine.repairText)
  }

  @Test
  fun buildSheetDocument_threePhaseEmu_generates6CardsWithFull2DtcNumbersAnd4UnitSpans() {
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

    assertEquals(
      listOf("ELECTRICAL", "PNEUMATIC", "MECHANICAL", "ROTARY", "BODY", "MEDHA"),
      doc.slips.map { it.sectionName }
    )
    assertEquals(3, doc.pageCount)

    val firstSlip = doc.slips.first()
    assertEquals("188390+188401", doc.compactRakeNumber)
    assertEquals("188390", firstSlip.coachCells[0].coachNumberDisplay)
    assertEquals("188401", firstSlip.coachCells[11].coachNumberDisplay)
    assertEquals(listOf("188390", "188401"), firstSlip.repairLines.first().coachNumbers)
    assertEquals("T/T/IA/IC Schedule to be carried out →", firstSlip.repairLines.first().repairText)

    assertEquals(JobCardScheduleSpan(0, 3, "Trip", true), firstSlip.scheduleSpans[0])
    assertEquals(JobCardScheduleSpan(3, 3, "Trip", true), firstSlip.scheduleSpans[1])
    assertEquals(JobCardScheduleSpan(6, 3, "IA", true), firstSlip.scheduleSpans[2])
    assertEquals(JobCardScheduleSpan(9, 3, "IC", true), firstSlip.scheduleSpans[3])
  }

  @Test
  fun buildSheetDocument_conventionalEmu_generates5CardsExcludingMedhaAndCoachWiseUnmergedSpans() {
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

    assertEquals(
      listOf("ELECTRICAL", "PNEUMATIC", "MECHANICAL", "ROTARY", "BODY"),
      doc.slips.map { it.sectionName }
    )
    assertFalse(doc.slips.any { it.section == JobCardSection.MEDHA })

    val firstSlip = doc.slips.first()
    assertEquals("109049B+052B+057B", doc.compactRakeNumber)
    assertEquals(listOf("109049B", "109052B", "109057B"), firstSlip.repairLines.first().coachNumbers)
    assertEquals("T/IA Schedule to be carried out →", firstSlip.repairLines.first().repairText)

    assertEquals(16, firstSlip.scheduleSpans.size)
    assertTrue(firstSlip.scheduleSpans.all { it.colSpan == 1 && !it.isUnitGroup })
    assertEquals("Trip", firstSlip.scheduleSpans[0].scheduleCode)
    assertEquals("Trip", firstSlip.scheduleSpans[1].scheduleCode)
    assertEquals("IA", firstSlip.scheduleSpans[3].scheduleCode)
  }

  @Test
  fun buildSheetDocument_withNoScheduleSelected_renders2BlankPrintedTemplateSlips() {
    val date = LocalDate.of(2026, 12, 16)
    val doc = JobCardEngine.buildSheetDocument(date, null)

    assertFalse(doc.hasSelectedSchedule)
    assertEquals(2, doc.slips.size)
    assertEquals(1, doc.pageCount)
    doc.slips.forEach { slip ->
      assertEquals("", slip.dateDisplay)
      assertEquals("", slip.rakeNumberDisplay)
      assertEquals("", slip.sectionName)
      assertEquals(16, slip.coachCells.size)
      assertEquals(16, slip.scheduleSpans.size)
      assertTrue(slip.coachCells.all { it.coachNumberDisplay.isEmpty() && it.scheduleCode.isEmpty() })
      assertTrue(slip.repairLines.isEmpty())
    }
  }

  @Test
  fun buildSheetDocument_routesDashboardArchivedDefectsIntoSelectedSectionWithContinuousSlNo() {
    val date = LocalDate.of(2026, 12, 16)
    val rake = build3PhaseEmu12CarRake()
    val entry = RakeScheduleEngine.createEntryForRake(
      road = MaintenanceRoad.ROAD_1,
      rake = rake,
      existingSchedules = mapOf(
        "U_1" to RakeScheduleType.TRIP.name,
        "U_2" to RakeScheduleType.TRIP.name,
        "U_3" to RakeScheduleType.IA.name,
        "U_4" to RakeScheduleType.TRIP.name
      )
    )
    val record = DailyRakeScheduleRecord(
      id = date.toString(),
      date = date.toString(),
      roads = mapOf(MaintenanceRoad.ROAD_1.name to entry)
    )
    val option = JobCardEngine.scheduledOptionsForDate(date, listOf(rake), listOf(record)).first()

    val defects = listOf(
      OnlineDefectRecord(
        id = "d_elec",
        date = "2026-12-15",
        rakeId = rake.id,
        rakeName = rake.rakeName,
        coachNumber = "188391",
        defectDescription = "Panto pressure low",
        status = DefectStatus.ATTENDED_IN_SHED.name,
        attendedScheduleDate = date.toString(),
        attendedJobCardSection = JobCardSection.ELECTRICAL.name
      ),
      OnlineDefectRecord(
        id = "d_medha",
        date = "2026-12-15",
        rakeId = rake.id,
        rakeName = rake.rakeName,
        coachNumber = "188390",
        defectDescription = "Medha speedo display blank",
        status = DefectStatus.ATTENDED_IN_SHED.name,
        attendedScheduleDate = date.toString(),
        attendedJobCardSection = JobCardSection.MEDHA.name
      ),
      OnlineDefectRecord(
        id = "d_other_date",
        date = "2026-12-14",
        rakeId = rake.id,
        rakeName = rake.rakeName,
        coachNumber = "188395",
        defectDescription = "Old date defect",
        status = DefectStatus.ATTENDED_IN_SHED.name,
        attendedScheduleDate = date.minusDays(1).toString(),
        attendedJobCardSection = JobCardSection.ELECTRICAL.name
      )
    )

    val manualElecLine = JobCardRepairLine(
      id = "manual_1",
      slNo = "2",
      coachNumbers = listOf("188392"),
      repairText = "Manual check fuse",
      attentionPaid = ""
    )

    val doc = JobCardEngine.buildSheetDocument(
      scheduleDate = date,
      option = option,
      extraLinesBySection = mapOf(JobCardSection.ELECTRICAL to listOf(manualElecLine)),
      archivedDefects = defects
    )

    val elecSlip = doc.slips.first { it.section == JobCardSection.ELECTRICAL }
    assertEquals(3, elecSlip.repairLines.size)
    assertEquals("", elecSlip.repairLines[0].slNo)
    assertEquals("2", elecSlip.repairLines[1].slNo)
    assertEquals(listOf("188391"), elecSlip.repairLines[1].coachNumbers)
    assertEquals("Panto pressure low", elecSlip.repairLines[1].repairText)
    assertEquals("3", elecSlip.repairLines[2].slNo)
    assertEquals("Manual check fuse", elecSlip.repairLines[2].repairText)

    val medhaSlip = doc.slips.first { it.section == JobCardSection.MEDHA }
    assertEquals(2, medhaSlip.repairLines.size)
    assertEquals("2", medhaSlip.repairLines[1].slNo)
    assertEquals("Medha speedo display blank", medhaSlip.repairLines[1].repairText)

    val pneuSlip = doc.slips.first { it.section == JobCardSection.PNEUMATIC }
    assertEquals(1, pneuSlip.repairLines.size)
  }

  @Test
  fun buildArchivedDefectLinesBySection_filtersOutInapplicableSectionForCategory() {
    val date = LocalDate.of(2026, 12, 16)
    val vbRake = buildVandeBharat20CarRake()
    val entry = RakeScheduleEngine.createEntryForRake(
      road = MaintenanceRoad.ROAD_1,
      rake = vbRake,
      existingSchedules = mapOf("U_1" to RakeScheduleType.WEEKLY.name)
    )
    val record = DailyRakeScheduleRecord(
      id = date.toString(),
      date = date.toString(),
      roads = mapOf(MaintenanceRoad.ROAD_1.name to entry)
    )
    val option = JobCardEngine.scheduledOptionsForDate(date, listOf(vbRake), listOf(record)).first()

    val defects = listOf(
      OnlineDefectRecord(
        id = "d_vb_body",
        date = "2026-12-15",
        rakeId = vbRake.id,
        rakeName = vbRake.rakeName,
        coachNumber = "240101",
        defectDescription = "Body scratch",
        status = DefectStatus.ATTENDED_IN_SHED.name,
        attendedScheduleDate = date.toString(),
        attendedJobCardSection = JobCardSection.BODY.name
      ),
      OnlineDefectRecord(
        id = "d_vb_mech",
        date = "2026-12-15",
        rakeId = vbRake.id,
        rakeName = vbRake.rakeName,
        coachNumber = "240105",
        defectDescription = "Coupler inspection",
        status = DefectStatus.ATTENDED_IN_SHED.name,
        attendedScheduleDate = date.toString(),
        attendedJobCardSection = JobCardSection.MECHANICAL.name
      )
    )

    val grouped = JobCardEngine.buildArchivedDefectLinesBySection(option, defects)
    assertFalse(grouped.containsKey(JobCardSection.BODY))
    assertEquals(1, grouped[JobCardSection.MECHANICAL]?.size)
    assertEquals("Coupler inspection", grouped[JobCardSection.MECHANICAL]?.first()?.repairText)
  }

  @Test
  fun resolveUniformRepairFontSizeSp_usesLargerFontForSparseRepairsAndShrinksUniformlyWhenFull() {
    val singleLine = listOf(
      JobCardRepairLine(
        id = "1",
        slNo = "",
        coachNumbers = listOf("198662", "198868", "198661"),
        repairText = "T/T/T Schedule to be carried out →",
        attentionPaid = "",
        isAutoScheduleLine = true
      )
    )
    val manyLines = singleLine + (2..9).map { idx ->
      JobCardRepairLine(
        id = "line_$idx",
        slNo = idx.toString(),
        coachNumbers = listOf("19866$idx"),
        repairText = "Check door relay and brake cylinder leakage on coach #$idx",
        attentionPaid = ""
      )
    }

    val sparseSize = JobCardEngine.resolveUniformRepairFontSizeSp(singleLine)
    val denseSize = JobCardEngine.resolveUniformRepairFontSizeSp(manyLines)

    assertTrue("Sparse repairs should expand to a larger uniform font ($sparseSize)", sparseSize >= 14.0f)
    assertTrue("Dense repairs must shrink uniformly to stay inside Repairs box ($denseSize < $sparseSize)", denseSize < sparseSize)
    assertTrue("Uniform font stays readable (>= min 8.5f)", denseSize >= 8.5f)
  }
}
