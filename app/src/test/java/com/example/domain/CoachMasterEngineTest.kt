package com.example.domain

import com.example.data.DefaultRakeFormations
import com.example.model.CoachMasterRecord
import com.example.model.CoachRole
import com.example.model.RakeCategory
import com.example.model.RakeCoach
import com.example.model.RakeFormation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CoachMasterEngineTest {

  @Test
  fun extractsAllDefaultRakeCoachesWithoutDuplicationAndPreservesBoth61B() {
    val allRakes = DefaultRakeFormations.all
    val totalCoachSlots = allRakes.sumOf { it.sortedCoaches.size }
    val seeded = CoachMasterEngine.extractMissingCoachesFromRakes(
      rakes = allRakes,
      existingCoaches = emptyList()
    )

    assertEquals("All $totalCoachSlots default coaches should be imported cleanly", totalCoachSlots, seeded.size)
    assertEquals("All seeded coach IDs must be unique", seeded.size, seeded.map { it.id }.toSet().size)

    val coaches61B = seeded.filter { it.coachNumber.equals("61B", ignoreCase = true) }
    assertEquals("Both 61B coaches must be preserved separately", 2, coaches61B.size)
    val fullNumbers61B = coaches61B.map { it.fullCoachNumber }.toSet()
    assertTrue("Expected full coach no. 038161", "038161" in fullNumbers61B)
    assertTrue("Expected full coach no. 028161", "028161" in fullNumbers61B)

    // Re-running extraction should find zero missing coaches
    val secondPass = CoachMasterEngine.extractMissingCoachesFromRakes(
      rakes = allRakes,
      existingCoaches = seeded
    )
    assertTrue("Second extraction pass should add zero duplicates", secondPass.isEmpty())
  }

  @Test
  fun duplicateDetectionComparesFullCoachNumberWhenShortNumberCollides() {
    val coachA = CoachMasterRecord(
      id = "cm_1",
      coachNumber = "26B",
      fullCoachNumber = "401026B",
      rakeCategory = RakeCategory.EMU_CONV_9CAR.name
    )
    val coachB = CoachMasterRecord(
      id = "cm_2",
      coachNumber = "26B",
      fullCoachNumber = "104626B",
      rakeCategory = RakeCategory.EMU_CONV_9CAR.name
    )
    val coachSameFull = CoachMasterRecord(
      id = "cm_3",
      coachNumber = "26B",
      fullCoachNumber = "401026b",
      rakeCategory = RakeCategory.EMU_CONV_9CAR.name
    )
    val coachNoFull = CoachMasterRecord(
      id = "cm_4",
      coachNumber = "26B",
      fullCoachNumber = "",
      rakeCategory = RakeCategory.EMU_CONV_9CAR.name
    )

    assertNull("Different full numbers for same short number 26B are NOT duplicates",
      CoachMasterEngine.findDuplicate(coachB, listOf(coachA)))
    assertNotNull("Same full number (case-insensitive) IS a duplicate",
      CoachMasterEngine.findDuplicate(coachSameFull, listOf(coachA)))
    assertNotNull("Blank full number colliding with same short number IS a duplicate",
      CoachMasterEngine.findDuplicate(coachNoFull, listOf(coachA)))
    assertNull("Editing the same record ID ignores itself",
      CoachMasterEngine.findDuplicate(coachA, listOf(coachA), ignoreId = coachA.id))
  }

  @Test
  fun availableCoachesForSlotStrictlyFiltersByCategoryAndAvailability() {
    val emu3Running = CoachMasterRecord(
      id = "cm_emu3_run",
      coachNumber = "1001",
      coachType = CoachRole.DTC.name,
      rakeCategory = RakeCategory.EMU_3PHASE_12CAR.name
    )
    val emu3InOtherSlot = CoachMasterRecord(
      id = "cm_emu3_slot",
      coachNumber = "1002",
      coachType = CoachRole.TC.name,
      rakeCategory = RakeCategory.EMU_3PHASE_12CAR.name
    )
    val emu3Free = CoachMasterRecord(
      id = "cm_emu3_free",
      coachNumber = "1003",
      coachType = CoachRole.TC.name,
      rakeCategory = RakeCategory.EMU_3PHASE_12CAR.name
    )
    val emu3Current = CoachMasterRecord(
      id = "cm_emu3_cur",
      coachNumber = "1004",
      coachType = CoachRole.TC.name,
      rakeCategory = RakeCategory.EMU_3PHASE_12CAR.name
    )
    val memuFree = CoachMasterRecord(
      id = "cm_memu_free",
      coachNumber = "2001",
      coachType = CoachRole.TC.name,
      rakeCategory = RakeCategory.MEMU_3PHASE_12CAR.name
    )

    val master = listOf(emu3Running, emu3InOtherSlot, emu3Free, emu3Current, memuFree)
    val rakes = listOf(
      RakeFormation(
        id = "rake_other",
        rakeName = "Other Rake",
        category = RakeCategory.EMU_3PHASE_12CAR.name,
        coaches = listOf(RakeCoach(position = 1, coachNumber = "1001", coachType = CoachRole.DTC.name))
      ),
      RakeFormation(
        id = "rake_editing",
        rakeName = "Editing Rake",
        category = RakeCategory.EMU_3PHASE_12CAR.name,
        coaches = listOf(RakeCoach(position = 1, coachNumber = "1004", coachType = CoachRole.TC.name))
      )
    )

    val available = CoachMasterEngine.availableCoachesForSlot(
      coachMaster = master,
      allRakes = rakes,
      category = RakeCategory.EMU_3PHASE_12CAR,
      slotRole = CoachRole.TC,
      editingRakeId = "rake_editing",
      currentSlotCoach = RakeCoach(position = 1, coachNumber = "1004", coachType = CoachRole.TC.name),
      otherSlotsInDialog = listOf(RakeCoach(position = 2, coachNumber = "1002", coachType = CoachRole.TC.name))
    )

    val ids = available.map { it.id }.toSet()
    assertTrue("Detached 3-Phase EMU coach must be included", emu3Free.id in ids)
    assertTrue("Current slot's own coach must stay selectable", emu3Current.id in ids)
    assertFalse("Coach running in another formation must be excluded", emu3Running.id in ids)
    assertFalse("Coach already picked in another slot of dialog must be excluded", emu3InOtherSlot.id in ids)
    assertFalse("Coach from different RakeCategory must be excluded", memuFree.id in ids)
  }

  @Test
  fun attachmentMapAndPohStatusWorkAccurately() {
    val attached = CoachMasterRecord(
      id = "cm_a",
      coachNumber = "61B",
      fullCoachNumber = "038161",
      altNumber = "13B",
      rakeCategory = RakeCategory.EMU_CONV_9CAR.name
    )
    val detached = CoachMasterRecord(
      id = "cm_d",
      coachNumber = "61B",
      fullCoachNumber = "028161",
      altNumber = "4B",
      rakeCategory = RakeCategory.EMU_CONV_9CAR.name,
      lastIaDate = "2026-10-10",
      lastIcDate = "2026-09-05"
    )
    val rake = RakeFormation(
      id = "rake_1",
      rakeName = "R1",
      category = RakeCategory.EMU_CONV_9CAR.name,
      remarks = "61B full coach no. 038161 (13B)",
      coaches = listOf(
        RakeCoach(position = 1, coachNumber = "61B", coachType = CoachRole.MC.name, altNumber = "13B")
      )
    )

    val map = CoachMasterEngine.buildAttachmentMap(listOf(attached, detached), listOf(rake))
    assertTrue("038161 should be marked attached", attached.id in map)
    assertFalse("028161 should remain detached", detached.id in map)
    assertEquals("R1", map[attached.id]?.rakeName)

    val today = LocalDate.of(2026, 12, 18)
    assertEquals(CoachMasterEngine.PohDueStatus.OVERDUE, CoachMasterEngine.pohDueStatus("2026-12-01", today))
    assertEquals(CoachMasterEngine.PohDueStatus.DUE_SOON, CoachMasterEngine.pohDueStatus("2027-01-10", today))
    assertEquals(CoachMasterEngine.PohDueStatus.OK, CoachMasterEngine.pohDueStatus("2027-06-01", today))
    assertEquals(CoachMasterEngine.PohDueStatus.NONE, CoachMasterEngine.pohDueStatus("", today))
  }
}
