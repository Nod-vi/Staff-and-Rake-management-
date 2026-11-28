package com.example.model

import com.example.data.DefaultRakeFormations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RakePositionEngineTest {

  private val rakes = DefaultRakeFormations.all

  @Test
  fun emuTagsR1ToR12_onlyPopulate3PhaseAndConvEmuRakes() {
    assertEquals(12, RakePositionTag.emuTags.size)
    assertEquals((1..12).map { "R$it" }, RakePositionTag.emuTags.map { it.label })

    RakePositionTag.emuTags.forEach { tag ->
      val options = RakePositionEngine.availableRakesForTag(tag, rakes, emptyMap())
      assertTrue("Expected EMU rakes for ${tag.label}", options.isNotEmpty())
      assertTrue(
        "Only 3-Phase EMU and Conv EMU allowed in ${tag.label}",
        options.all {
          it.categoryEnum == RakeCategory.EMU_3PHASE_12CAR ||
            it.categoryEnum == RakeCategory.EMU_CONV_9CAR
        }
      )
      assertTrue(options.any { it.categoryEnum == RakeCategory.EMU_3PHASE_12CAR })
      assertTrue(options.any { it.categoryEnum == RakeCategory.EMU_CONV_9CAR })
      assertFalse(options.any { it.categoryEnum == RakeCategory.MEMU_3PHASE_12CAR || it.categoryEnum == RakeCategory.MEMU_BHEL })
      assertFalse(options.any { it.categoryEnum == RakeCategory.VANDE_BHARAT || it.categoryEnum == RakeCategory.SPARE_UNIT })
    }
  }

  @Test
  fun memuTags_onlyPopulate3PhaseAndBhelMemuRakes() {
    assertEquals(
      listOf("67785", "17694", "67776", "SC MEMU", "DKJ MEMU", "BPQ MEMU"),
      RakePositionTag.memuTags.map { it.label }
    )

    RakePositionTag.memuTags.forEach { tag ->
      val options = RakePositionEngine.availableRakesForTag(tag, rakes, emptyMap())
      assertTrue("Expected MEMU rakes for ${tag.label}", options.isNotEmpty())
      assertTrue(
        "Only 3-Phase MEMU and BHEL MEMU allowed in ${tag.label}",
        options.all {
          it.categoryEnum == RakeCategory.MEMU_3PHASE_12CAR ||
            it.categoryEnum == RakeCategory.MEMU_BHEL
        }
      )
      assertTrue(options.any { it.categoryEnum == RakeCategory.MEMU_3PHASE_12CAR })
      assertTrue(options.any { it.categoryEnum == RakeCategory.MEMU_BHEL })
      assertFalse(options.any { it.categoryEnum == RakeCategory.EMU_3PHASE_12CAR || it.categoryEnum == RakeCategory.EMU_CONV_9CAR })
      assertFalse(options.any { it.categoryEnum == RakeCategory.VANDE_BHARAT || it.categoryEnum == RakeCategory.SPARE_UNIT })
    }
  }

  @Test
  fun alreadySelectedRake_isHiddenFromAllOtherDropdownsAndRestoredWhenCleared() {
    val firstEmu = rakes.first { it.categoryEnum == RakeCategory.EMU_3PHASE_12CAR }
    val firstMemu = rakes.first { it.categoryEnum == RakeCategory.MEMU_3PHASE_12CAR }

    val selections = mapOf(
      RakePositionTag.R1.name to firstEmu.id,
      RakePositionTag.TRAIN_67785.name to firstMemu.id
    )

    // Selected EMU remains visible for R1 itself, hidden from R2..R12
    assertTrue(
      RakePositionEngine.availableRakesForTag(RakePositionTag.R1, rakes, selections)
        .any { it.id == firstEmu.id }
    )
    RakePositionTag.emuTags.filter { it != RakePositionTag.R1 }.forEach { otherTag ->
      assertFalse(
        "${firstEmu.rakeName} must be hidden from ${otherTag.label}",
        RakePositionEngine.availableRakesForTag(otherTag, rakes, selections)
          .any { it.id == firstEmu.id }
      )
    }

    // Selected MEMU remains visible for 67785 itself, hidden from all other MEMU tags
    assertTrue(
      RakePositionEngine.availableRakesForTag(RakePositionTag.TRAIN_67785, rakes, selections)
        .any { it.id == firstMemu.id }
    )
    RakePositionTag.memuTags.filter { it != RakePositionTag.TRAIN_67785 }.forEach { otherTag ->
      assertFalse(
        "${firstMemu.rakeName} must be hidden from ${otherTag.label}",
        RakePositionEngine.availableRakesForTag(otherTag, rakes, selections)
          .any { it.id == firstMemu.id }
      )
    }

    // Clearing R1 restores firstEmu to R2 options
    val afterClear = selections - RakePositionTag.R1.name
    assertTrue(
      RakePositionEngine.availableRakesForTag(RakePositionTag.R2, rakes, afterClear)
        .any { it.id == firstEmu.id }
    )
  }

  @Test
  fun sanitizeAndDeduplicate_dropsDuplicatesAndCategoryMismatches() {
    val emu1 = rakes.first { it.categoryEnum == RakeCategory.EMU_3PHASE_12CAR }
    val memu1 = rakes.first { it.categoryEnum == RakeCategory.MEMU_3PHASE_12CAR }

    val raw = mapOf(
      RakePositionTag.R1.name to emu1.id,
      RakePositionTag.R2.name to emu1.id, // Duplicate EMU -> must be dropped
      RakePositionTag.R3.name to memu1.id, // MEMU in EMU tag -> must be dropped
      RakePositionTag.TRAIN_67785.name to memu1.id,
      RakePositionTag.SC_MEMU.name to memu1.id, // Duplicate MEMU -> must be dropped
      RakePositionTag.BPQ_MEMU.name to emu1.id // EMU in MEMU tag -> must be dropped
    )

    val (cleanPositions, cleanLabels) = RakePositionEngine.sanitizeAndDeduplicate(raw, rakes)
    assertEquals(mapOf(RakePositionTag.R1.name to emu1.id, RakePositionTag.TRAIN_67785.name to memu1.id), cleanPositions)
    assertEquals(mapOf(RakePositionTag.R1.name to emu1.rakeName, RakePositionTag.TRAIN_67785.name to memu1.rakeName), cleanLabels)
  }

  @Test
  fun formatShareText_includesSessionHeaderAllTagsAndRemarks() {
    val emu1 = rakes.first { it.categoryEnum == RakeCategory.EMU_3PHASE_12CAR }
    val memu1 = rakes.first { it.categoryEnum == RakeCategory.MEMU_BHEL }
    val text = RakePositionEngine.formatShareText(
      date = LocalDate.of(2026, 11, 28),
      session = RakePositionSession.MORNING,
      positions = mapOf(RakePositionTag.R1.name to emu1.id, RakePositionTag.SC_MEMU.name to memu1.id),
      positionLabels = mapOf(RakePositionTag.R1.name to emu1.rakeName, RakePositionTag.SC_MEMU.name to memu1.rakeName),
      allRakes = rakes,
      remarks = "All links checked at 07:30"
    )

    assertTrue(text.contains("PPIO RAKE POSITION — MORNING"))
    assertTrue(text.contains("R1"))
    assertTrue(text.contains("R12"))
    assertTrue(text.contains("67785"))
    assertTrue(text.contains("17694"))
    assertTrue(text.contains("67776"))
    assertTrue(text.contains("SC MEMU"))
    assertTrue(text.contains("DKJ MEMU"))
    assertTrue(text.contains("BPQ MEMU"))
    assertTrue(text.contains(emu1.rakeName))
    assertTrue(text.contains(memu1.rakeName))
    assertTrue(text.contains("All links checked at 07:30"))
  }

  @Test
  fun eveningSession_allowsOnlyR1ToR12AndStripsMemuTags() {
    assertEquals(18, RakePositionEngine.tagsForSession(RakePositionSession.MORNING).size)
    assertEquals(12, RakePositionEngine.tagsForSession(RakePositionSession.EVENING).size)
    assertEquals((1..12).map { "R$it" }, RakePositionEngine.tagsForSession(RakePositionSession.EVENING).map { it.label })

    val emu1 = rakes.first { it.categoryEnum == RakeCategory.EMU_3PHASE_12CAR }
    val memu1 = rakes.first { it.categoryEnum == RakeCategory.MEMU_3PHASE_12CAR }
    val raw = mapOf(
      RakePositionTag.R1.name to emu1.id,
      RakePositionTag.TRAIN_67785.name to memu1.id,
      RakePositionTag.SC_MEMU.name to memu1.id
    )

    val (cleanEvening, cleanEveningLabels) = RakePositionEngine.sanitizeAndDeduplicate(
      rawSelections = raw,
      allRakes = rakes,
      session = RakePositionSession.EVENING
    )
    assertEquals(mapOf(RakePositionTag.R1.name to emu1.id), cleanEvening)
    assertEquals(mapOf(RakePositionTag.R1.name to emu1.rakeName), cleanEveningLabels)

    val shareText = RakePositionEngine.formatShareText(
      date = LocalDate.of(2026, 11, 28),
      session = RakePositionSession.EVENING,
      positions = cleanEvening,
      positionLabels = cleanEveningLabels,
      allRakes = rakes
    )
    assertTrue(shareText.contains("PPIO RAKE POSITION — EVENING"))
    assertTrue(shareText.contains("R1"))
    assertTrue(shareText.contains("R12"))
    assertFalse(shareText.contains("MEMU TRAINS & LINKS"))
    assertFalse(shareText.contains("67785"))
    assertFalse(shareText.contains("SC MEMU"))
  }
}
