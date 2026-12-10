package com.example.data

import com.example.model.DraftSlotEntry
import com.example.model.DutyArea
import com.example.model.EmergencyOverrideLog
import com.example.model.MaintenanceRoad
import com.example.model.RakeCategory
import com.example.model.RoadScheduleEntry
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

  @Test
  fun saveAndReload_retainsStagedRakeSchedulesAcrossRestartAndPrunesOldDates() {
    val tempDir = Files.createTempDirectory("staged_rake_drafts_test").toFile()
    try {
      val file = File(tempDir, "staged_shift_drafts_rake.json")
      val storage1 = FileStagedShiftDraftStorage(file)

      val road1Entry = RoadScheduleEntry(
        road = MaintenanceRoad.ROAD_1.name,
        rakeId = "rake_vb_1",
        rakeName = "VB-16",
        rakeCategory = RakeCategory.VANDE_BHARAT.name,
        coachCount = 16L,
        itemSchedules = mapOf("unit_1" to "TRIP", "unit_2" to "IA"),
        itemLabels = mapOf("unit_1" to "DTC1-MC1", "unit_2" to "TC1-MC2"),
        remarks = "Brake pad check\nRoad 1",
        startEnd = "HYB",
        finishEnd = "SC"
      )
      val extEntry = RoadScheduleEntry(
        road = MaintenanceRoad.ROAD_4.name,
        rakeId = "rake_memu_2",
        rakeName = "MEMU-12",
        rakeCategory = RakeCategory.MEMU_3PHASE_12CAR.name,
        coachCount = 12L,
        itemSchedules = mapOf("u1" to "IC"),
        itemLabels = mapOf("u1" to "12345-12346"),
        remarks = "Shunt before 08:00",
        startEnd = "SC",
        finishEnd = "KZJ",
        extensionOf = MaintenanceRoad.ROAD_1.name
      )
      val rakeDraftRecent = StagedRakeScheduleDraft(
        scheduleDate = "2026-12-08",
        roads = mapOf(
          MaintenanceRoad.ROAD_1.name to road1Entry,
          MaintenanceRoad.ROAD_4.name to extEntry
        ),
        remarks = "Night pit attention required"
      )
      val rakeDraftOld = StagedRakeScheduleDraft(
        scheduleDate = "2026-10-01",
        roads = mapOf(MaintenanceRoad.ROAD_2.name to road1Entry.copy(road = MaintenanceRoad.ROAD_2.name)),
        remarks = "Old draft"
      )
      val snapshot = StagedShiftDraftSnapshot(
        rakeSchedulesByDate = mapOf(
          "2026-12-08" to rakeDraftRecent,
          "2026-10-01" to rakeDraftOld
        )
      )

      storage1.save(snapshot)
      assertTrue(file.exists())

      val restored = FileStagedShiftDraftStorage(file).load()
      assertEquals(snapshot, restored)
      val restoredRecent = restored.rakeSchedulesByDate["2026-12-08"]
      assertEquals(2, restoredRecent?.assignedRoadCount)
      assertEquals(1, restoredRecent?.assignedPrimaryRoadCount)
      assertEquals(true, restoredRecent?.hasExtensionRoad)
      assertEquals(MaintenanceRoad.ROAD_1.name, restoredRecent?.roads?.get(MaintenanceRoad.ROAD_4.name)?.extensionOf)
      assertEquals("Brake pad check\nRoad 1", restoredRecent?.roads?.get(MaintenanceRoad.ROAD_1.name)?.remarks)

      val pruned = FileStagedShiftDraftStorage.pruneOlderThan(
        snapshot = restored,
        cutoffDate = LocalDate.of(2026, 11, 7)
      )
      assertFalse(pruned.rakeSchedulesByDate.containsKey("2026-10-01"))
      assertTrue(pruned.rakeSchedulesByDate.containsKey("2026-12-08"))
    } finally {
      tempDir.deleteRecursively()
    }
  }
}
