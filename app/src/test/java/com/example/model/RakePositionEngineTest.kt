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
      listOf("67785", "17693", "67776", "67764 (KZJ-SC)", "67765 (KZJ-DKJ)", "17003 (Ramagiri MEMU)"),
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
      remarks = "All links checked at 07:30",
      includeKzjRakes = true
    )

    assertTrue(text.contains("PPIO RAKE POSITION — MORNING"))
    assertTrue(text.contains("R1"))
    assertTrue(text.contains("R12"))
    assertTrue(text.contains("67785"))
    assertTrue(text.contains("17693"))
    assertTrue(text.contains("67776"))
    assertTrue(text.contains("67764 (KZJ-SC)"))
    assertTrue(text.contains("67765 (KZJ-DKJ)"))
    assertTrue(text.contains("17003 (Ramagiri MEMU)"))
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
    assertFalse(shareText.contains("67764 (KZJ-SC)"))
  }

  @Test
  fun canEditRakePosition_enforcesStationShiftMappingAndShiftInchargeFullAccess() {
    val date = LocalDate.of(2026, 11, 29)
    val otherDate = LocalDate.of(2026, 11, 30)
    val assignments = listOf(
      ShiftSlotAssignment(
        id = "${date}_SHIFT_06_14_STATION_SC_0",
        date = date.toString(),
        shiftType = ShiftType.SHIFT_06_14.name,
        dutyArea = DutyArea.STATION_SC.name,
        slotIndex = 0L,
        staffId = "staff_morn_stn"
      ),
      ShiftSlotAssignment(
        id = "${date}_SHIFT_14_22_STATION_SC_1",
        date = date.toString(),
        shiftType = ShiftType.SHIFT_14_22.name,
        dutyArea = DutyArea.STATION_SC.name,
        slotIndex = 1L,
        staffId = "staff_eve_stn"
      ),
      ShiftSlotAssignment(
        id = "${date}_SHIFT_06_14_SHED_1",
        date = date.toString(),
        shiftType = ShiftType.SHIFT_06_14.name,
        dutyArea = DutyArea.SHED.name,
        slotIndex = 1L,
        staffId = "staff_shed_morn"
      ),
      ShiftSlotAssignment(
        id = "${date}_SHIFT_22_06_STATION_UR_0",
        date = date.toString(),
        shiftType = ShiftType.SHIFT_22_06.name,
        dutyArea = DutyArea.STATION_UR.name,
        slotIndex = 0L,
        staffId = "staff_night_stn"
      )
    )

    val techAccess = RoleAccessPolicy.resolve(UserRole.TECHNICIAN)
    val storeAccess = RoleAccessPolicy.resolve(UserRole.STOREMATE)

    // 06/14 Station staff -> Morning ONLY on assigned date
    assertTrue(RakePositionEngine.canEditRakePosition(date, RakePositionSession.MORNING, techAccess, "staff_morn_stn", assignments, today = date))
    assertFalse(RakePositionEngine.canEditRakePosition(date, RakePositionSession.EVENING, techAccess, "staff_morn_stn", assignments, today = date))
    assertFalse(RakePositionEngine.canEditRakePosition(otherDate, RakePositionSession.MORNING, techAccess, "staff_morn_stn", assignments, today = date))

    // 14/22 Station staff -> Evening ONLY on assigned date
    assertTrue(RakePositionEngine.canEditRakePosition(date, RakePositionSession.EVENING, techAccess, "staff_eve_stn", assignments, today = date))
    assertFalse(RakePositionEngine.canEditRakePosition(date, RakePositionSession.MORNING, techAccess, "staff_eve_stn", assignments, today = date))
    assertFalse(RakePositionEngine.canEditRakePosition(otherDate, RakePositionSession.EVENING, techAccess, "staff_eve_stn", assignments, today = date))

    // Shed-only staff, Night 22/06 staff, and unlinked staff -> Denied
    assertFalse(RakePositionEngine.canEditRakePosition(date, RakePositionSession.MORNING, techAccess, "staff_shed_morn", assignments, today = date))
    assertFalse(RakePositionEngine.canEditRakePosition(date, RakePositionSession.EVENING, techAccess, "staff_shed_morn", assignments, today = date))
    assertFalse(RakePositionEngine.canEditRakePosition(date, RakePositionSession.MORNING, techAccess, "staff_night_stn", assignments, today = date))
    assertFalse(RakePositionEngine.canEditRakePosition(date, RakePositionSession.EVENING, techAccess, "staff_night_stn", assignments, today = date))
    assertFalse(RakePositionEngine.canEditRakePosition(date, RakePositionSession.MORNING, storeAccess, "", assignments, today = date))

    // ShiftIncharge and above -> Full access across current & future dates & both sessions even without staff assignment
    listOf(UserRole.SHIFT_INCHARGE, UserRole.JE, UserRole.SSE, UserRole.SUPERVISOR, UserRole.ADMIN).forEach { role ->
      val access = RoleAccessPolicy.resolve(role)
      assertTrue("$role should edit Morning", RakePositionEngine.canEditRakePosition(date, RakePositionSession.MORNING, access, "", emptyList(), today = date))
      assertTrue("$role should edit Evening", RakePositionEngine.canEditRakePosition(date, RakePositionSession.EVENING, access, "", emptyList(), today = date))
      assertTrue("$role should edit other date", RakePositionEngine.canEditRakePosition(otherDate, RakePositionSession.MORNING, access, "", emptyList(), today = date))
    }
  }

  @Test
  fun canEditRakePosition_locksPastDatesForAllNonAdmins_allowingOnlyAdmin() {
    val today = LocalDate.of(2026, 12, 4)
    val yesterday = today.minusDays(1)
    val tomorrow = today.plusDays(1)
    val assignments = listOf(
      ShiftSlotAssignment(
        id = "${yesterday}_SHIFT_06_14_STATION_SC_0",
        date = yesterday.toString(),
        shiftType = ShiftType.SHIFT_06_14.name,
        dutyArea = DutyArea.STATION_SC.name,
        slotIndex = 0L,
        staffId = "staff_morn_stn"
      ),
      ShiftSlotAssignment(
        id = "${today}_SHIFT_06_14_STATION_SC_0",
        date = today.toString(),
        shiftType = ShiftType.SHIFT_06_14.name,
        dutyArea = DutyArea.STATION_SC.name,
        slotIndex = 0L,
        staffId = "staff_morn_stn"
      )
    )

    // Station staff can edit on today, NOT on yesterday even though assigned
    val techAccess = RoleAccessPolicy.resolve(UserRole.TECHNICIAN)
    assertTrue(RakePositionEngine.canEditRakePosition(today, RakePositionSession.MORNING, techAccess, "staff_morn_stn", assignments, today = today))
    assertFalse(RakePositionEngine.canEditRakePosition(yesterday, RakePositionSession.MORNING, techAccess, "staff_morn_stn", assignments, today = today))

    // All non-Admin supervisory roles are locked on past dates, unlocked on today & tomorrow
    listOf(
      UserRole.STOREMATE,
      UserRole.TECHNICIAN,
      UserRole.SHIFT_INCHARGE,
      UserRole.JE,
      UserRole.SSE,
      UserRole.SUPERVISOR
    ).forEach { role ->
      val access = RoleAccessPolicy.resolve(role)
      assertTrue("$role should be past-date locked", RakePositionEngine.isPastDateLocked(yesterday, role, today = today))
      assertFalse("$role should not be locked today", RakePositionEngine.isPastDateLocked(today, role, today = today))
      assertFalse("$role cannot edit past Morning", RakePositionEngine.canEditRakePosition(yesterday, RakePositionSession.MORNING, access, "staff_morn_stn", assignments, today = today))
      assertFalse("$role cannot edit past Evening", RakePositionEngine.canEditRakePosition(yesterday, RakePositionSession.EVENING, access, "", assignments, today = today))
    }

    // ShiftIncharge+ can edit today & tomorrow
    listOf(UserRole.SHIFT_INCHARGE, UserRole.JE, UserRole.SSE, UserRole.SUPERVISOR).forEach { role ->
      val access = RoleAccessPolicy.resolve(role)
      assertTrue(RakePositionEngine.canEditRakePosition(today, RakePositionSession.MORNING, access, "", emptyList(), today = today))
      assertTrue(RakePositionEngine.canEditRakePosition(tomorrow, RakePositionSession.EVENING, access, "", emptyList(), today = today))
    }

    // Admin retains full edit authority on past, today, and future dates
    val adminAccess = RoleAccessPolicy.resolve(UserRole.ADMIN)
    assertFalse(RakePositionEngine.isPastDateLocked(yesterday, UserRole.ADMIN, today = today))
    assertTrue(RakePositionEngine.canEditRakePosition(yesterday, RakePositionSession.MORNING, adminAccess, "", emptyList(), today = today))
    assertTrue(RakePositionEngine.canEditRakePosition(yesterday, RakePositionSession.EVENING, adminAccess, "", emptyList(), today = today))
    assertTrue(RakePositionEngine.canEditRakePosition(today, RakePositionSession.MORNING, adminAccess, "", emptyList(), today = today))
  }

  @Test
  fun cancelledAndCustomTextSelections_workAcrossMultipleEmuAndMemuTagsWithoutDeduplicationConflicts() {
    val emu1 = rakes.first { it.categoryEnum == RakeCategory.EMU_3PHASE_12CAR }
    val memu1 = rakes.first { it.categoryEnum == RakeCategory.MEMU_3PHASE_12CAR }
    val customEmu = RakePositionEngine.encodeCustomText("EMU-901 Spare at SC")
    val customMemu = RakePositionEngine.encodeCustomText("67785 Diverted via KZJ")

    val raw = mapOf(
      RakePositionTag.R1.name to RakePositionEngine.CANCELLED_VALUE,
      RakePositionTag.R2.name to RakePositionEngine.CANCELLED_VALUE,
      RakePositionTag.R3.name to customEmu,
      RakePositionTag.R4.name to emu1.id,
      RakePositionTag.TRAIN_67785.name to RakePositionEngine.CANCELLED_VALUE,
      RakePositionTag.TRAIN_17693.name to customMemu,
      RakePositionTag.SC_MEMU.name to memu1.id,
      RakePositionTag.DKJ_MEMU.name to customMemu
    )

    val (cleanPositions, cleanLabels) = RakePositionEngine.sanitizeAndDeduplicate(
      rawSelections = raw,
      allRakes = rakes,
      session = RakePositionSession.MORNING
    )

    // Both EMU and MEMU cancelled tags and repeated custom texts are preserved
    assertEquals(RakePositionEngine.CANCELLED_VALUE, cleanPositions[RakePositionTag.R1.name])
    assertEquals(RakePositionEngine.CANCELLED_VALUE, cleanPositions[RakePositionTag.R2.name])
    assertEquals(RakePositionEngine.CANCELLED_LABEL, cleanLabels[RakePositionTag.R1.name])
    assertEquals(RakePositionEngine.CANCELLED_LABEL, cleanLabels[RakePositionTag.R2.name])
    assertEquals(customEmu, cleanPositions[RakePositionTag.R3.name])
    assertEquals("EMU-901 Spare at SC", cleanLabels[RakePositionTag.R3.name])
    assertEquals(emu1.id, cleanPositions[RakePositionTag.R4.name])

    assertEquals(RakePositionEngine.CANCELLED_VALUE, cleanPositions[RakePositionTag.TRAIN_67785.name])
    assertEquals(RakePositionEngine.CANCELLED_LABEL, cleanLabels[RakePositionTag.TRAIN_67785.name])
    assertEquals(customMemu, cleanPositions[RakePositionTag.TRAIN_17693.name])
    assertEquals("67785 Diverted via KZJ", cleanLabels[RakePositionTag.TRAIN_17693.name])
    assertEquals(memu1.id, cleanPositions[RakePositionTag.SC_MEMU.name])
    assertEquals(customMemu, cleanPositions[RakePositionTag.DKJ_MEMU.name])

    // Special selections never hide real eligible rakes from other tags
    val availableForR5 = RakePositionEngine.availableRakesForTag(RakePositionTag.R5, rakes, cleanPositions)
    assertFalse(availableForR5.any { it.id == emu1.id })
    assertTrue(availableForR5.isNotEmpty())

    val availableForBpq = RakePositionEngine.availableRakesForTag(RakePositionTag.BPQ_MEMU, rakes, cleanPositions)
    assertFalse(availableForBpq.any { it.id == memu1.id })
    assertTrue(availableForBpq.isNotEmpty())

    // Display labels & Share text resolve cleanly
    val rakesById = rakes.associateBy { it.id.trim() }
    assertEquals(
      "CANCELLED",
      RakePositionEngine.resolveDisplayLabel(RakePositionTag.R1, cleanPositions, cleanLabels, rakesById)
    )
    assertEquals(
      "67785 Diverted via KZJ",
      RakePositionEngine.resolveDisplayLabel(RakePositionTag.TRAIN_17693, cleanPositions, cleanLabels, rakesById)
    )

    val shareText = RakePositionEngine.formatShareText(
      date = LocalDate.of(2026, 11, 30),
      session = RakePositionSession.MORNING,
      positions = cleanPositions,
      positionLabels = cleanLabels,
      allRakes = rakes
    )
    assertTrue(shareText.contains("R1   : CANCELLED"))
    assertTrue(shareText.contains("R3   : EMU-901 Spare at SC"))
    assertTrue(shareText.contains("67785     : CANCELLED"))
    assertTrue(shareText.contains("17693     : 67785 Diverted via KZJ"))
  }

  @Test
  fun sheetFormattingHelpers_resolveDutyStaffTrainNumbersAndSingleDashRakes() {
    val date = LocalDate.of(2026, 11, 27)
    assertEquals("06:00-14:00 hrs", RakePositionEngine.dutyHoursLabel(RakePositionSession.MORNING))
    assertEquals("14:00-22:00 hrs", RakePositionEngine.dutyHoursLabel(RakePositionSession.EVENING))
    assertEquals("06:00-14:00 hrs", RakePositionEngine.dutyHoursLabel(ShiftType.SHIFT_06_14))
    assertEquals("14:00-22:00 hrs", RakePositionEngine.dutyHoursLabel(ShiftType.SHIFT_14_22))
    assertEquals("22:00-06:00 hrs", RakePositionEngine.dutyHoursLabel(ShiftType.SHIFT_22_06))
    assertEquals("08:00-17:00 hrs", RakePositionEngine.dutyHoursLabel(ShiftType.SHIFT_08_17))

    assertEquals(
      "47101",
      RakePositionEngine.effectiveTrainNumber(RakePositionTag.R1, RakePositionSession.MORNING, emptyMap())
    )
    assertEquals(
      "47999",
      RakePositionEngine.effectiveTrainNumber(
        RakePositionTag.R1,
        RakePositionSession.EVENING,
        mapOf(RakePositionTag.R1.name to "47999")
      )
    )
    assertEquals("188456-188457", RakePositionEngine.formatSheetRakeNumber("188456-188457"))
    assertEquals("188456-188457", RakePositionEngine.formatSheetRakeNumber("188456--188457"))
    assertEquals("048210-028181-038156", RakePositionEngine.formatSheetRakeNumber("048210 - 028181 -- 038156"))
    assertEquals("56B(12B)-81B(1B)-10B(20B)", RakePositionEngine.formatSheetRakeNumber("56B(12B)--81B(1B)–10B(20B)"))
    assertEquals("CANCELLED", RakePositionEngine.formatSheetRakeNumber(RakePositionEngine.CANCELLED_VALUE))

    val assignments = listOf(
      ShiftSlotAssignment(
        date = date.toString(),
        shiftType = ShiftType.SHIFT_06_14.name,
        dutyArea = DutyArea.STATION_SC.name,
        slotIndex = 1L,
        staffName = "K Daniel Raj"
      ),
      ShiftSlotAssignment(
        date = date.toString(),
        shiftType = ShiftType.SHIFT_06_14.name,
        dutyArea = DutyArea.STATION_SC.name,
        slotIndex = 0L,
        staffName = "P Ram Kumar"
      ),
      ShiftSlotAssignment(
        date = date.toString(),
        shiftType = ShiftType.SHIFT_06_14.name,
        dutyArea = DutyArea.SHED.name,
        slotIndex = 0L,
        staffName = "Shed Staff"
      )
    )
    assertEquals(
      listOf("P RAM KUMAR-(SC)", "K DANIEL RAJ-(SC)"),
      RakePositionEngine.resolveOnDutyStaffLines(date, RakePositionSession.MORNING, assignments)
    )
  }

  @Test
  fun shareKzjRakesToggle_hidesBelow67776ByDefaultAndIncludesWhenEnabled() {
    val date = LocalDate.of(2026, 12, 3)
    val rakes = DefaultRakeFormations.all
    val memuRakes = rakes.filter { RakePositionEngine.isEligibleForGroup(it, RakePositionGroup.MEMU) }
    assertTrue(memuRakes.size >= 6)

    val positions = mapOf(
      RakePositionTag.TRAIN_67785.name to memuRakes[0].id,
      RakePositionTag.TRAIN_17693.name to memuRakes[1].id,
      RakePositionTag.TRAIN_67776.name to memuRakes[2].id,
      RakePositionTag.SC_MEMU.name to memuRakes[3].id,
      RakePositionTag.DKJ_MEMU.name to memuRakes[4].id,
      RakePositionTag.BPQ_MEMU.name to memuRakes[5].id
    )

    // Default (hidden): only up to 67776
    assertEquals(
      listOf(RakePositionTag.TRAIN_67785, RakePositionTag.TRAIN_17693, RakePositionTag.TRAIN_67776),
      RakePositionTag.memuTagsForShare(includeKzjRakes = false)
    )
    val hiddenSheet = com.example.share.RakePositionExporter.buildSheetData(
      date = date,
      session = RakePositionSession.MORNING,
      positions = positions,
      positionLabels = emptyMap(),
      trainNumbers = emptyMap(),
      tmrNumbers = emptyMap(),
      allRakes = rakes,
      assignments = emptyList(),
      includeKzjRakes = false
    )
    assertEquals(
      listOf(RakePositionTag.TRAIN_67785, RakePositionTag.TRAIN_17693, RakePositionTag.TRAIN_67776),
      hiddenSheet.memuRows.map { it.tag }
    )
    val hiddenText = RakePositionEngine.formatShareText(
      date = date,
      session = RakePositionSession.MORNING,
      positions = positions,
      positionLabels = emptyMap(),
      allRakes = rakes,
      includeKzjRakes = false
    )
    assertTrue(hiddenText.contains("67776"))
    assertFalse(hiddenText.contains("67764 (KZJ-SC)"))
    assertFalse(hiddenText.contains("67765 (KZJ-DKJ)"))
    assertFalse(hiddenText.contains("17003 (Ramagiri MEMU)"))

    // Enabled by Admin: all 6 MEMU rakes included
    assertEquals(RakePositionTag.memuTags, RakePositionTag.memuTagsForShare(includeKzjRakes = true))
    val shownSheet = com.example.share.RakePositionExporter.buildSheetData(
      date = date,
      session = RakePositionSession.MORNING,
      positions = positions,
      positionLabels = emptyMap(),
      trainNumbers = emptyMap(),
      tmrNumbers = emptyMap(),
      allRakes = rakes,
      assignments = emptyList(),
      includeKzjRakes = true
    )
    assertEquals(RakePositionTag.memuTags, shownSheet.memuRows.map { it.tag })
    val shownText = RakePositionEngine.formatShareText(
      date = date,
      session = RakePositionSession.MORNING,
      positions = positions,
      positionLabels = emptyMap(),
      allRakes = rakes,
      includeKzjRakes = true
    )
    assertTrue(shownText.contains("67776"))
    assertTrue(shownText.contains("67764 (KZJ-SC)"))
    assertTrue(shownText.contains("67765 (KZJ-DKJ)"))
    assertTrue(shownText.contains("17003 (Ramagiri MEMU)"))
  }

  @Test
  fun train17693Rename_preservesBackwardCompatibilityWithLegacyTrain17694Keys() {
    assertEquals(RakePositionTag.TRAIN_17693, RakePositionTag.fromKey("TRAIN_17693"))
    assertEquals(RakePositionTag.TRAIN_17693, RakePositionTag.fromKey("17693"))
    assertEquals(RakePositionTag.TRAIN_17693, RakePositionTag.fromKey("TRAIN_17694"))
    assertEquals(RakePositionTag.TRAIN_17693, RakePositionTag.fromKey("17694"))

    val memuRake = rakes.first { RakePositionEngine.isEligibleForGroup(it, RakePositionGroup.MEMU) }
    val legacyPositions = mapOf("TRAIN_17694" to memuRake.id)
    val legacyTrains = mapOf("TRAIN_17694" to "17693")
    val legacyTmrs = mapOf("TRAIN_17694" to "9988776655")

    val normalized = RakePositionEngine.normalizeTagMapKeys(legacyPositions)
    assertEquals(mapOf("TRAIN_17693" to memuRake.id), normalized)

    val (cleanPositions, cleanLabels) = RakePositionEngine.sanitizeAndDeduplicate(
      rawSelections = legacyPositions,
      allRakes = rakes,
      session = RakePositionSession.MORNING
    )
    assertEquals(mapOf("TRAIN_17693" to memuRake.id), cleanPositions)
    assertEquals(mapOf("TRAIN_17693" to memuRake.rakeName), cleanLabels)
    assertEquals(
      mapOf("TRAIN_17693" to "17693"),
      RakePositionEngine.sanitizeTagTextMap(legacyTrains, RakePositionSession.MORNING)
    )
    assertEquals(
      mapOf("TRAIN_17693" to "9988776655"),
      RakePositionEngine.sanitizeTagTextMap(legacyTmrs, RakePositionSession.MORNING)
    )

    val rakesById = rakes.associateBy { it.id.trim() }
    assertEquals(
      memuRake.rakeName,
      RakePositionEngine.resolveDisplayLabel(RakePositionTag.TRAIN_17693, legacyPositions, emptyMap(), rakesById)
    )
  }
}
