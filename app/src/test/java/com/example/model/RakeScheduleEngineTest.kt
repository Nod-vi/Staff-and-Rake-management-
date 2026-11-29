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
  fun scheduleOptionsMatchCategory_emuMemuTripIaIc_vbWeeklyMonthlyQuarterly() {
    val emuMemuExpected = listOf(RakeScheduleType.TRIP, RakeScheduleType.IA, RakeScheduleType.IC)
    assertEquals(emuMemuExpected, RakeScheduleEngine.scheduleOptionsFor(RakeCategory.EMU_3PHASE_12CAR))
    assertEquals(emuMemuExpected, RakeScheduleEngine.scheduleOptionsFor(RakeCategory.EMU_CONV_9CAR))
    assertEquals(emuMemuExpected, RakeScheduleEngine.scheduleOptionsFor(RakeCategory.MEMU_3PHASE_12CAR))
    assertEquals(emuMemuExpected, RakeScheduleEngine.scheduleOptionsFor(RakeCategory.MEMU_BHEL))
    assertEquals(emuMemuExpected, RakeScheduleEngine.scheduleOptionsFor(RakeCategory.SPARE_UNIT))

    assertEquals(
      listOf(
        RakeScheduleType.TRIP,
        RakeScheduleType.WEEKLY,
        RakeScheduleType.MONTHLY,
        RakeScheduleType.QUARTERLY
      ),
      RakeScheduleEngine.scheduleOptionsFor(RakeCategory.VANDE_BHARAT)
    )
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
        existingSchedules = mapOf("U_1" to "QUARTERLY", "U_2" to "WEEKLY", "U_3" to "MONTHLY", "U_4" to "IA")
      ),
      // Duplicate rake on Road 2 must be stripped
      MaintenanceRoad.ROAD_2 to RakeScheduleEngine.createEntryForRake(
        road = MaintenanceRoad.ROAD_2,
        rake = vb16
      ),
      MaintenanceRoad.ROAD_3 to RakeScheduleEngine.createEntryForRake(
        road = MaintenanceRoad.ROAD_3,
        rake = convEmu,
        existingSchedules = mapOf("C_1" to "Ia", "C_2" to "Trip", "C_9" to "Ic", "C_3" to "WEEKLY")
      )
    )

    val cleaned = RakeScheduleEngine.sanitizeAndDeduplicate(rawRoads, listOf(emu3p, convEmu, vb16))
    assertEquals(setOf("ROAD_1", "ROAD_3"), cleaned.keys)
    assertEquals(
      mapOf("U_1" to "QUARTERLY", "U_2" to "WEEKLY", "U_3" to "MONTHLY"),
      cleaned["ROAD_1"]?.itemSchedules
    )
    assertEquals(ScheduleGranularity.BASIC_UNIT_WISE.name, cleaned["ROAD_1"]?.granularity)
    assertEquals(mapOf("C_1" to "IA", "C_2" to "TRIP", "C_9" to "IC"), cleaned["ROAD_3"]?.itemSchedules)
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
    assertTrue(shareText.contains("⇒  Ia"))
    assertTrue(shareText.contains("⇒  Ic"))
  }
}
