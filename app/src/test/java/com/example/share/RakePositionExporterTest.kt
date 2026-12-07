package com.example.share

import com.example.data.DefaultRakeFormations
import com.example.model.DutyArea
import com.example.model.RakePositionEngine
import com.example.model.RakePositionSession
import com.example.model.RakePositionTag
import com.example.model.ShiftSlotAssignment
import com.example.model.ShiftType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RakePositionExporterTest {

  @Test
  fun wrapTextWithoutSplittingTokens_neverCutsCoachNumbersAcrossLines() {
    val samples = listOf(
      "56B(12B)-81B(1B)-10B(20B)",
      "51B-109026(21B)-31B",
      "118732B-48B-109047B",
      "62B-038147B-84B",
      "258061-258069-258070",
      "253538-253540-253539",
      "248627-248629-248630",
      "56B(12B)-81B(1B)-10B(20B)-109026(21B)"
    )

    // Test at narrow width where wrapping MUST occur (maxWidth = 17 chars)
    samples.forEach { coachChain ->
      val expectedCoachUnits = coachChain.split('-')
      val wrapped = RakePositionExporter.wrapTextWithoutSplittingTokens(
        text = coachChain,
        maxWidth = 17f,
        measureWidth = { it.length.toFloat() }
      )
      assertTrue("Expected non-empty lines for $coachChain", wrapped.isNotEmpty())
      // Re-joining wrapped lines must preserve exact string with single '-' only
      assertEquals(coachChain, wrapped.joinToString(""))
      assertFalse("Must never contain double hyphens", wrapped.any { it.contains("--") })
      // Every individual coach unit must appear 100% intact on one single line
      expectedCoachUnits.forEach { coachUnit ->
        assertTrue(
          "Coach number '$coachUnit' was split across lines: $wrapped",
          wrapped.any { line -> line.contains(coachUnit) }
        )
      }
    }

    // Specific balanced 2-line split verification
    assertEquals(
      listOf("56B(12B)-", "81B(1B)-10B(20B)"),
      RakePositionExporter.wrapTextWithoutSplittingTokens(
        text = "56B(12B)-81B(1B)-10B(20B)",
        maxWidth = 17f,
        measureWidth = { it.length.toFloat() }
      )
    )
    assertEquals(
      listOf("258061-", "258069-258070"),
      RakePositionExporter.wrapTextWithoutSplittingTokens(
        text = "258061-258069-258070",
        maxWidth = 15f,
        measureWidth = { it.length.toFloat() }
      )
    )
  }

  @Test
  fun wrapTextWithoutSplittingTokens_allDefaultFormationsFitCleanlyOnOneLineAtWideColumn() {
    DefaultRakeFormations.all.forEach { formation ->
      val formatted = RakePositionEngine.formatSheetRakeNumber(formation.rakeName)
      assertFalse("Unexpected '--' in $formatted", formatted.contains("--"))
      val wrapped = RakePositionExporter.wrapTextWithoutSplittingTokens(
        text = formatted,
        maxWidth = 26f,
        measureWidth = { it.length.toFloat() }
      )
      assertEquals("Expected 1 line for $formatted", 1, wrapped.size)
      assertEquals(formatted, wrapped.first())
    }
  }

  @Test
  fun buildSheetData_usesSingleHyphensAcrossHeaderStaffEmuAndMemuRows() {
    val date = LocalDate.of(2026, 12, 6)
    val rakes = DefaultRakeFormations.all

    val positions = mapOf(
      RakePositionTag.R1.name to "rake_emu3p_5",  // 198131-198132
      RakePositionTag.R2.name to "rake_emu3p_4",  // 198047-198048
      RakePositionTag.R3.name to "rake_emuc_4",   // 56B(12B)-81B(1B)-10B(20B)
      RakePositionTag.R4.name to "rake_emu3p_3",  // 188408-188409
      RakePositionTag.R5.name to RakePositionEngine.CANCELLED_VALUE,
      RakePositionTag.R6.name to "rake_emu3p_2",  // 188422-188423
      RakePositionTag.R7.name to "rake_emu3p_1",  // 188396-188397
      RakePositionTag.R8.name to "rake_emuc_1",   // 51B-109026(21B)-31B
      RakePositionTag.R9.name to "rake_emuc_9",   // 118732B-48B-109047B
      RakePositionTag.R10.name to "rake_emuc_10", // 14B-13B-12B
      RakePositionTag.R11.name to RakePositionEngine.CANCELLED_VALUE,
      RakePositionTag.R12.name to "rake_emuc_7",  // 62B-038147B-84B
      RakePositionTag.TRAIN_67785.name to "rake_bhel_2", // 258061-258069-258070
      RakePositionTag.TRAIN_17694.name to "rake_bhel_5", // 253538-253540-253539
      RakePositionTag.TRAIN_67776.name to "rake_bhel_3"  // 248627-248629-248630
    )

    val assignments = listOf(
      ShiftSlotAssignment(
        date = date.toString(),
        shiftType = ShiftType.SHIFT_06_14.name,
        dutyArea = DutyArea.STATION_SC.name,
        slotIndex = 0L,
        staffName = "Ritu Raj"
      ),
      ShiftSlotAssignment(
        date = date.toString(),
        shiftType = ShiftType.SHIFT_06_14.name,
        dutyArea = DutyArea.STATION_SC.name,
        slotIndex = 1L,
        staffName = "Asin"
      )
    )

    val sheet = RakePositionExporter.buildSheetData(
      date = date,
      session = RakePositionSession.MORNING,
      positions = positions,
      positionLabels = emptyMap(),
      trainNumbers = emptyMap(),
      tmrNumbers = mapOf(RakePositionTag.R1.name to "TMR-412"),
      allRakes = rakes,
      assignments = assignments,
      remarks = "All EMU and MEMU links verified on time",
      includeKzjRakes = false
    )

    assertEquals("MORNING RAKE POSITION", sheet.bannerTitle)
    assertEquals("DATE:-06-12-2026", sheet.dateText)
    assertEquals("DUTY:-06:00-14:00 hrs", sheet.dutyText)
    assertEquals(listOf("RITU RAJ-(SC)", "ASIN-(SC)"), sheet.onDutyStaffLines)

    val eveningSheet = RakePositionExporter.buildSheetData(
      date = date,
      session = RakePositionSession.EVENING,
      positions = positions,
      positionLabels = emptyMap(),
      trainNumbers = emptyMap(),
      tmrNumbers = emptyMap(),
      allRakes = rakes,
      assignments = assignments
    )
    assertEquals("EVENING RAKE POSITION", eveningSheet.bannerTitle)
    assertEquals("DUTY:-14:00-22:00 hrs", eveningSheet.dutyText)

    // Verify no double dashes anywhere in EMU or MEMU rows
    (sheet.emuRows + sheet.memuRows).forEach { row ->
      assertFalse("Double hyphen in link ${row.linkLabel}", row.linkLabel.contains("--"))
      assertFalse("Double hyphen in rake ${row.formattedRakeText}", row.formattedRakeText.contains("--"))
      assertFalse("Double hyphen in display lines ${row.rakeDisplayLines}", row.rakeDisplayLines.any { it.contains("--") })
    }

    assertEquals("56B(12B)-81B(1B)-10B(20B)", sheet.emuRows.first { it.tag == RakePositionTag.R3 }.formattedRakeText)
    assertEquals(listOf("56B(12B)-81B(1B)-10B(20B)"), sheet.emuRows.first { it.tag == RakePositionTag.R3 }.rakeDisplayLines)
    assertEquals("CANCELLED", sheet.emuRows.first { it.tag == RakePositionTag.R5 }.formattedRakeText)
    assertEquals(RakeSheetValueTone.CANCELLED_CRIMSON, sheet.emuRows.first { it.tag == RakePositionTag.R5 }.tone)
    assertEquals("67785-FM-WADI", sheet.memuRows.first { it.tag == RakePositionTag.TRAIN_67785 }.linkLabel)
    assertEquals("258061-258069-258070", sheet.memuRows.first { it.tag == RakePositionTag.TRAIN_67785 }.formattedRakeText)
  }
}
