package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineDefectJobCardArchiveTest {

  private val sampleOpen = OnlineDefectRecord(
    id = "def_1",
    date = "2026-11-28",
    rakeId = "rake_emu3p_1",
    rakeName = "188396-188397",
    rakeCategory = RakeCategory.EMU_3PHASE_12CAR.name,
    coachNumber = "188396",
    coachRole = "DTC",
    coachPosition = 1L,
    defectDescription = "Cab wiper motor noisy",
    severity = DefectSeverity.ATTENDED.name,
    status = DefectStatus.OPEN.name
  )

  private val sampleAttended = OnlineDefectRecord(
    id = "def_2",
    date = "2026-11-27",
    rakeId = "rake_emu3p_1",
    rakeName = "188396-188397",
    rakeCategory = RakeCategory.EMU_3PHASE_12CAR.name,
    coachNumber = "388",
    coachRole = "MC",
    coachPosition = 2L,
    defectDescription = "Traction blower tripped",
    severity = DefectSeverity.NEED_SHED_ATTENTION.name,
    status = DefectStatus.ATTENDED_IN_SHED.name,
    resolvedByName = "Shift Incharge",
    resolutionNotes = "Added to ELECTRICAL Job Card (Schedule 29/11/2026)",
    attendedScheduleDate = "2026-11-29",
    attendedJobCardSection = JobCardSection.ELECTRICAL.name
  )

  private val sampleResolved = OnlineDefectRecord(
    id = "def_3",
    date = "2026-11-26",
    rakeId = "rake_emu3p_1",
    rakeName = "188396-188397",
    rakeCategory = RakeCategory.EMU_3PHASE_12CAR.name,
    coachNumber = "389",
    coachRole = "TC",
    coachPosition = 3L,
    defectDescription = "Door lock adjusted",
    severity = DefectSeverity.TEMPORARILY_ATTENDED.name,
    status = DefectStatus.RESOLVED.name
  )

  @Test
  fun archivedInShedDefects_areHiddenFromActiveMenuAndActiveRakeList() {
    assertTrue(sampleOpen.isOpen)
    assertTrue(sampleOpen.isActiveInDefectsMenu)
    assertFalse(sampleOpen.isArchivedInShed)

    assertFalse(sampleAttended.isOpen)
    assertTrue(sampleAttended.isArchivedInShed)
    assertFalse(sampleAttended.isActiveInDefectsMenu)
    assertEquals(JobCardSection.ELECTRICAL, sampleAttended.attendedJobCardSectionEnum)

    assertFalse(sampleResolved.isOpen)
    assertFalse(sampleResolved.isArchivedInShed)
    assertTrue(sampleResolved.isActiveInDefectsMenu)

    val all = listOf(sampleOpen, sampleAttended, sampleResolved)
    val activeForRake = OnlineDefectEngine.activeDefectsForRake(all, "rake_emu3p_1", "188396-188397")
    assertEquals(listOf("def_1"), activeForRake.map { it.id })

    val attendedOnDate = OnlineDefectEngine.attendedDefectsForRakeOnDate(
      defects = all,
      rakeId = "rake_emu3p_1",
      rakeName = "188396-188397",
      scheduleDateIso = "2026-11-29"
    )
    assertEquals(listOf("def_2"), attendedOnDate.map { it.id })
  }

  @Test
  fun searchQuery_matchesRakeNameCoachSectionAndScheduleDateForAttendedInShedRemarks() {
    assertTrue(OnlineDefectEngine.matchesSearchQuery(sampleAttended, "188396"))
    assertTrue(OnlineDefectEngine.matchesSearchQuery(sampleAttended, "388 blower"))
    assertTrue(OnlineDefectEngine.matchesSearchQuery(sampleAttended, "2026-11-29"))
    assertTrue(OnlineDefectEngine.matchesSearchQuery(sampleAttended, "ELECTRICAL"))
    assertTrue(OnlineDefectEngine.matchesSearchQuery(sampleAttended, "Attended in Shed"))
    assertFalse(OnlineDefectEngine.matchesSearchQuery(sampleAttended, "218091"))

    val shared = OnlineDefectEngine.formatShareText(listOf(sampleAttended))
    assertTrue(shared.contains("ELECTRICAL Job Card"))
  }

  @Test
  fun canArchiveToJobCard_honorsDefaultsAndAdminRoleOverrides() {
    val siAccess = RoleAccessPolicy.resolve(UserRole.SHIFT_INCHARGE, emptyMap())
    val jeAccess = RoleAccessPolicy.resolve(UserRole.JE, emptyMap())
    val techAccess = RoleAccessPolicy.resolve(UserRole.TECHNICIAN, emptyMap())
    val storeAccess = RoleAccessPolicy.resolve(UserRole.STOREMATE, emptyMap())

    assertTrue(OnlineDefectEngine.canArchiveToJobCard(siAccess))
    assertTrue(OnlineDefectEngine.canArchiveToJobCard(jeAccess))
    assertFalse(OnlineDefectEngine.canArchiveToJobCard(techAccess))
    assertFalse(OnlineDefectEngine.canArchiveToJobCard(storeAccess))

    val customJobCard = mapOf(
      UserRole.SHIFT_INCHARGE.name to false,
      UserRole.TECHNICIAN.name to true,
      UserRole.STOREMATE.name to true
    )
    assertFalse(OnlineDefectEngine.canArchiveToJobCard(RoleAccessPolicy.resolve(UserRole.SHIFT_INCHARGE, emptyMap(), customJobCard)))
    assertTrue(OnlineDefectEngine.canArchiveToJobCard(RoleAccessPolicy.resolve(UserRole.TECHNICIAN, emptyMap(), customJobCard)))
    assertTrue(OnlineDefectEngine.canArchiveToJobCard(RoleAccessPolicy.resolve(UserRole.STOREMATE, emptyMap(), customJobCard)))
  }
}
