package com.example.data

import com.example.model.DraftSlotEntry
import com.example.model.DutyArea
import com.example.model.EmergencyOverrideLog
import com.example.model.ShiftType
import com.example.model.SlotRoleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.time.LocalDate

class StagedShiftDraftStoreTest {

  @Test
  fun saveAndReload_retainsPartialShiftAssignmentsAndOverridesAcrossRestart() {
    val tempDir = Files.createTempDirectory("staged_drafts_test").toFile()
    try {
      val file = File(tempDir, "staged_shift_drafts_test.json")
      val storage1 = FileStagedShiftDraftStorage(file)

      val partialSlot = DraftSlotEntry(
        slotId = "2026-12-07_SHIFT_06_14_SHED_GENERAL_DUTY_0",
        date = "2026-12-07",
        shiftType = ShiftType.SHIFT_06_14.name,
        dutyArea = DutyArea.SHED.name,
        roleType = SlotRoleType.GENERAL_DUTY.name,
        slotIndex = 0L,
        staffId = "staff_1",
        staffName = "R. Kumar \"Sr\"",
        isEmergencyOverride = true,
        overrideReason = "Urgent relief\nline 2"
      )
      val secondDateSlot = DraftSlotEntry(
        slotId = "2026-12-08_SHIFT_14_22_SC_GENERAL_DUTY_0",
        date = "2026-12-08",
        shiftType = ShiftType.SHIFT_14_22.name,
        dutyArea = DutyArea.STATION_SC.name,
        roleType = SlotRoleType.GENERAL_DUTY.name,
        slotIndex = 0L,
        staffId = "staff_2",
        staffName = "S. Rao",
        isEmergencyOverride = false,
        overrideReason = ""
      )
      val overrideLog = EmergencyOverrideLog(
        id = "",
        userId = "depot_main",
        date = "2026-12-07",
        shiftType = ShiftType.SHIFT_06_14.name,
        dutyArea = DutyArea.SHED.name,
        staffId = "staff_1",
        staffName = "R. Kumar \"Sr\"",
        conflictSummary = "Weekly rest day",
        reason = "Urgent relief\nline 2"
      )

      val snapshot = StagedShiftDraftSnapshot(
        draftsByDate = mapOf(
          "2026-12-07" to listOf(partialSlot),
          "2026-12-08" to listOf(secondDateSlot)
        ),
        overridesByDate = mapOf(
          "2026-12-07" to listOf(overrideLog)
        )
      )

      storage1.save(snapshot)
      assertTrue(file.exists())

      // Simulate app restart with a fresh storage instance reading the same file
      val storage2 = FileStagedShiftDraftStorage(file)
      val restored = storage2.load()

      assertEquals(snapshot, restored)
      assertEquals(1, restored.draftsByDate["2026-12-07"]?.size)
      assertEquals("R. Kumar \"Sr\"", restored.draftsByDate["2026-12-07"]?.first()?.staffName)
      assertEquals("Urgent relief\nline 2", restored.draftsByDate["2026-12-07"]?.first()?.overrideReason)
      assertEquals(1, restored.overridesByDate["2026-12-07"]?.size)
    } finally {
      tempDir.deleteRecursively()
    }
  }

  @Test
  fun saveEmptyDateList_preservesExplicitStagedClearUntilSavedOrDiscarded() {
    val tempDir = Files.createTempDirectory("staged_drafts_empty_list").toFile()
    try {
      val file = File(tempDir, "staged_shift_drafts_clear.json")
      val storage = FileStagedShiftDraftStorage(file)

      val clearedDaySnapshot = StagedShiftDraftSnapshot(
        draftsByDate = mapOf("2026-12-07" to emptyList()),
        overridesByDate = emptyMap()
      )
      storage.save(clearedDaySnapshot)
      assertTrue(file.exists())

      val restored = FileStagedShiftDraftStorage(file).load()
      assertTrue(restored.draftsByDate.containsKey("2026-12-07"))
      assertTrue(restored.draftsByDate["2026-12-07"].orEmpty().isEmpty())

      // Saving an empty snapshot (after user taps Save Shifts or Discard) removes the file cleanly
      storage.save(StagedShiftDraftSnapshot())
      assertFalse(file.exists())
      assertTrue(storage.load().isEmpty)
    } finally {
      tempDir.deleteRecursively()
    }
  }

  @Test
  fun pruneOlderThan_dropsOldDraftsAndKeepsRecentAndFutureDrafts() {
    val slot = DraftSlotEntry(slotId = "s1", date = "2026-12-07", staffId = "st1", staffName = "A")
    val snapshot = StagedShiftDraftSnapshot(
      draftsByDate = mapOf(
        "2026-10-01" to listOf(slot),
        "2026-12-06" to listOf(slot),
        "2026-12-08" to listOf(slot)
      )
    )
    val pruned = FileStagedShiftDraftStorage.pruneOlderThan(
      snapshot = snapshot,
      cutoffDate = LocalDate.of(2026, 11, 7)
    )

    assertFalse(pruned.draftsByDate.containsKey("2026-10-01"))
    assertTrue(pruned.draftsByDate.containsKey("2026-12-06"))
    assertTrue(pruned.draftsByDate.containsKey("2026-12-08"))
  }

  @Test
  fun corruptFile_recoversGracefullyToEmptySnapshot() {
    val tempDir = Files.createTempDirectory("staged_drafts_corrupt").toFile()
    try {
      val file = File(tempDir, "staged_shift_drafts_corrupt.json")
      file.writeText("{not valid json")
      val restored = FileStagedShiftDraftStorage(file).load()
      assertTrue(restored.isEmpty)
    } finally {
      tempDir.deleteRecursively()
    }
  }
}
