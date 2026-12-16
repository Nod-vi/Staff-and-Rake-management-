package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoleAccessPolicyTest {

  @Test
  fun sseRoleDefaultsMatchFullOperationalSupervision() {
    val access = RoleAccessPolicy.resolve(UserRole.SSE, emptyMap())
    assertEquals(UserRole.SSE, access.role)
    assertFalse(access.isAdmin)
    assertFalse(access.canAccessRolesManager)
    assertEquals(MenuAccessLevel.FULL_CONTROL, access.accessFor(DepotMenuItem.DASHBOARD))
    assertEquals(MenuAccessLevel.FULL_CONTROL, access.accessFor(DepotMenuItem.SCHEDULE))
    assertEquals(MenuAccessLevel.FULL_CONTROL, access.accessFor(DepotMenuItem.DUTIES))
    assertEquals(MenuAccessLevel.FULL_CONTROL, access.accessFor(DepotMenuItem.LEAVE))
    assertEquals(MenuAccessLevel.FULL_CONTROL, access.accessFor(DepotMenuItem.PERMISSIONS))
    assertEquals(MenuAccessLevel.FULL_CONTROL, access.accessFor(DepotMenuItem.RAKES))
    assertEquals(MenuAccessLevel.FULL_CONTROL, access.accessFor(DepotMenuItem.JOB_CARDS))
    assertEquals(MenuAccessLevel.EDIT_WITH_APPROVAL, access.accessFor(DepotMenuItem.STAFF))
    assertEquals(MenuAccessLevel.NONE, access.accessFor(DepotMenuItem.USERS))
    assertEquals(MenuAccessLevel.FULL_CONTROL, access.accessFor(DepotMenuItem.AI))

    assertTrue(access.canDirectEditDuties)
    assertTrue(access.canApproveDuties)
    assertTrue(access.canApproveLeaves)
    assertTrue(access.canManageRestDays)
    assertTrue(access.canGrantPermissions)
    assertTrue(access.canDeletePermissions)
    assertTrue(access.canEditRakes)
    assertTrue(access.canDeleteRakes)
    assertTrue(access.canManageTrainingDue)
    assertFalse(access.canManageStaff)
    assertFalse(access.canViewUsers)
  }

  @Test
  fun jeRoleDefaultsUseDraftWithApprovalForScheduleAndLeave() {
    val access = RoleAccessPolicy.resolve(UserRole.JE, emptyMap())
    assertEquals(UserRole.JE, access.role)
    assertFalse(access.isAdmin)
    assertFalse(access.canAccessRolesManager)
    assertEquals(MenuAccessLevel.EDIT_WITH_APPROVAL, access.accessFor(DepotMenuItem.SCHEDULE))
    assertEquals(MenuAccessLevel.EDIT_WITH_APPROVAL, access.accessFor(DepotMenuItem.LEAVE))
    assertEquals(MenuAccessLevel.EDIT_WITH_APPROVAL, access.accessFor(DepotMenuItem.PERMISSIONS))
    assertEquals(MenuAccessLevel.FULL_CONTROL, access.accessFor(DepotMenuItem.RAKES))
    assertEquals(MenuAccessLevel.FULL_CONTROL, access.accessFor(DepotMenuItem.JOB_CARDS))
    assertEquals(MenuAccessLevel.READ_ONLY, access.accessFor(DepotMenuItem.STAFF))
    assertEquals(MenuAccessLevel.NONE, access.accessFor(DepotMenuItem.USERS))

    assertTrue(access.canDraftDuties)
    assertFalse(access.canDirectEditDuties)
    assertFalse(access.canApproveDuties)
    assertTrue(access.canApplyLeaveOnly)
    assertFalse(access.canApproveLeaves)
    assertTrue(access.canGrantPermissions)
    assertFalse(access.canDeletePermissions)
    assertTrue(access.canEditRakes)
    assertTrue(access.canDeleteRakes)
  }

  @Test
  fun adminAlwaysRetainsFullControlEvenWhenOverridesAttemptToRestrictAdmin() {
    val tampered = mapOf(
      UserRole.ADMIN.name to mapOf(
        DepotMenuItem.SCHEDULE.name to MenuAccessLevel.NONE.name,
        DepotMenuItem.USERS.name to MenuAccessLevel.READ_ONLY.name
      )
    )
    val sanitized = RoleAccessPolicy.sanitizeRoleAccessMap(tampered)
    assertFalse(sanitized.containsKey(UserRole.ADMIN.name))

    val adminAccess = RoleAccessPolicy.resolve(UserRole.ADMIN, tampered)
    assertTrue(adminAccess.isAdmin)
    assertTrue(adminAccess.canAccessRolesManager)
    DepotMenuItem.entries.forEach { menu ->
      assertEquals(MenuAccessLevel.FULL_CONTROL, adminAccess.accessFor(menu))
    }
  }

  @Test
  fun customOverridesGrantAndRestrictMenuLevelsDynamically() {
    val jeCustom = RoleAccessPolicy.defaultMatrixForRole(UserRole.JE).toMutableMap().apply {
      this[DepotMenuItem.SCHEDULE] = MenuAccessLevel.FULL_CONTROL
      this[DepotMenuItem.RAKES] = MenuAccessLevel.EDIT_WITH_APPROVAL
      this[DepotMenuItem.AI] = MenuAccessLevel.NONE
      this[DepotMenuItem.USERS] = MenuAccessLevel.READ_ONLY
    }
    val overrides = RoleAccessPolicy.withRoleOverride(emptyMap(), UserRole.JE, jeCustom)
    val resolved = RoleAccessPolicy.resolve(UserRole.JE, overrides)

    assertTrue(resolved.canDirectEditDuties)
    assertTrue(resolved.canApproveDuties)
    assertFalse(resolved.canDraftDuties)
    assertTrue(resolved.canEditRakes)
    assertFalse(resolved.canDeleteRakes)
    assertFalse(resolved.canUseAi)
    assertTrue(resolved.canViewUsers)
    assertFalse(resolved.canManageUserRoles)

    // Resetting restores defaults
    val resetMap = RoleAccessPolicy.withoutRoleOverride(overrides, UserRole.JE)
    val afterReset = RoleAccessPolicy.resolve(UserRole.JE, resetMap)
    assertTrue(afterReset.canDraftDuties)
    assertFalse(afterReset.canDirectEditDuties)
    assertTrue(afterReset.canUseAi)
    assertFalse(afterReset.canViewUsers)
  }

  @Test
  fun sanitizeDropsUnknownRolesMenusAndLevels() {
    val dirty = mapOf(
      "BOGUS_ROLE" to mapOf("SCHEDULE" to "FULL_CONTROL"),
      "ADMIN" to mapOf("SCHEDULE" to "NONE"),
      "SSE" to mapOf(
        "SCHEDULE" to "READ_ONLY",
        "UNKNOWN_MENU" to "FULL_CONTROL",
        "RAKES" to "SUPER_POWER"
      )
    )
    val clean = RoleAccessPolicy.sanitizeRoleAccessMap(dirty)
    assertEquals(setOf("SSE"), clean.keys)
    assertEquals(mapOf("SCHEDULE" to "READ_ONLY"), clean["SSE"])
  }

  @Test
  fun roleJobCardAccess_defaultsOverridesAdminLockAndReset() {
    assertTrue(RoleAccessPolicy.resolve(UserRole.ADMIN).canManageDefectJobCard)
    assertTrue(RoleAccessPolicy.resolve(UserRole.SUPERVISOR).canManageDefectJobCard)
    assertTrue(RoleAccessPolicy.resolve(UserRole.SSE).canManageDefectJobCard)
    assertTrue(RoleAccessPolicy.resolve(UserRole.JE).canManageDefectJobCard)
    assertTrue(RoleAccessPolicy.resolve(UserRole.SHIFT_INCHARGE).canManageDefectJobCard)
    assertFalse(RoleAccessPolicy.resolve(UserRole.STOREMATE).canManageDefectJobCard)
    assertFalse(RoleAccessPolicy.resolve(UserRole.TECHNICIAN).canManageDefectJobCard)

    // Admin cannot be disabled even if tampered map includes ADMIN -> false
    val tampered = mapOf(
      UserRole.ADMIN.name to false,
      "BOGUS_ROLE" to true,
      UserRole.JE.name to false,
      UserRole.TECHNICIAN.name to true
    )
    val sanitized = RoleAccessPolicy.sanitizeJobCardAccessMap(tampered)
    assertEquals(mapOf(UserRole.JE.name to false, UserRole.TECHNICIAN.name to true), sanitized)
    assertTrue(RoleAccessPolicy.resolve(UserRole.ADMIN, emptyMap(), tampered).canManageDefectJobCard)
    assertFalse(RoleAccessPolicy.resolve(UserRole.JE, emptyMap(), sanitized).canManageDefectJobCard)
    assertTrue(RoleAccessPolicy.resolve(UserRole.TECHNICIAN, emptyMap(), sanitized).canManageDefectJobCard)

    // Resetting JE removes custom override and restores default (true)
    val afterReset = RoleAccessPolicy.withoutJobCardOverride(sanitized, UserRole.JE)
    assertTrue(RoleAccessPolicy.resolve(UserRole.JE, emptyMap(), afterReset).canManageDefectJobCard)
    assertTrue(RoleAccessPolicy.resolve(UserRole.TECHNICIAN, emptyMap(), afterReset).canManageDefectJobCard)
  }

  @Test
  fun storemateDefaultsGrantEditWithApprovalForRakesAndDraftScheduleOnly() {
    val storeAccess = RoleAccessPolicy.resolve(UserRole.STOREMATE, emptyMap())
    assertEquals(MenuAccessLevel.EDIT_WITH_APPROVAL, storeAccess.accessFor(DepotMenuItem.RAKES))
    assertTrue(storeAccess.canViewRakes)
    assertTrue(storeAccess.canEditRakes)
    assertFalse(storeAccess.canDeleteRakes)
    assertTrue(storeAccess.canDraftRakeSchedules)
    assertFalse(storeAccess.canDirectEditRakeSchedules)
    assertFalse(storeAccess.canApproveRakeDrafts)

    val supAccess = RoleAccessPolicy.resolve(UserRole.SUPERVISOR, emptyMap())
    assertTrue(supAccess.canDirectEditRakeSchedules)
    assertTrue(supAccess.canApproveRakeDrafts)
    assertFalse(supAccess.canDraftRakeSchedules)

    val techAccess = RoleAccessPolicy.resolve(UserRole.TECHNICIAN, emptyMap())
    assertEquals(MenuAccessLevel.READ_ONLY, techAccess.accessFor(DepotMenuItem.RAKES))
    assertFalse(techAccess.canEditRakes)
    assertFalse(techAccess.canDraftRakeSchedules)
    assertFalse(techAccess.canDirectEditRakeSchedules)
    assertFalse(techAccess.canApproveRakeDrafts)
  }

  @Test
  fun storemateAlwaysHasDutiesShareAccessEvenWithReadOnlyDutiesDefault() {
    val storeDefault = RoleAccessPolicy.resolve(UserRole.STOREMATE, emptyMap())
    assertEquals(MenuAccessLevel.READ_ONLY, storeDefault.accessFor(DepotMenuItem.DUTIES))
    assertTrue(storeDefault.canViewDuties)
    assertTrue(storeDefault.canExportDuties)

    val hiddenDutiesOverride = RoleAccessPolicy.withRoleOverride(
      current = emptyMap(),
      role = UserRole.STOREMATE,
      menuLevels = mapOf(DepotMenuItem.DUTIES to MenuAccessLevel.NONE)
    )
    val storeHiddenDuties = RoleAccessPolicy.resolve(UserRole.STOREMATE, hiddenDutiesOverride)
    assertFalse(storeHiddenDuties.canViewDuties)
    assertFalse(storeHiddenDuties.canExportDuties)

    val techDefault = RoleAccessPolicy.resolve(UserRole.TECHNICIAN, emptyMap())
    assertEquals(MenuAccessLevel.READ_ONLY, techDefault.accessFor(DepotMenuItem.DUTIES))
    assertFalse(techDefault.canExportDuties)
  }

  @Test
  fun jobCardsMenuAccess_defaultsAndOverridesControlVisibilityAndEditing() {
    assertTrue(RoleAccessPolicy.resolve(UserRole.ADMIN).canViewJobCards)
    assertTrue(RoleAccessPolicy.resolve(UserRole.ADMIN).canEditJobCards)

    val supAccess = RoleAccessPolicy.resolve(UserRole.SUPERVISOR)
    assertEquals(MenuAccessLevel.FULL_CONTROL, supAccess.jobCardsAccess)
    assertTrue(supAccess.canViewJobCards)
    assertTrue(supAccess.canEditJobCards)
    assertTrue(supAccess.hasFullJobCardsControl)

    val siAccess = RoleAccessPolicy.resolve(UserRole.SHIFT_INCHARGE)
    assertEquals(MenuAccessLevel.FULL_CONTROL, siAccess.jobCardsAccess)
    assertTrue(siAccess.canViewJobCards)
    assertTrue(siAccess.canEditJobCards)

    val storeAccess = RoleAccessPolicy.resolve(UserRole.STOREMATE)
    assertEquals(MenuAccessLevel.EDIT_WITH_APPROVAL, storeAccess.jobCardsAccess)
    assertTrue(storeAccess.canViewJobCards)
    assertTrue(storeAccess.canEditJobCards)
    assertFalse(storeAccess.hasFullJobCardsControl)

    val techAccess = RoleAccessPolicy.resolve(UserRole.TECHNICIAN)
    assertEquals(MenuAccessLevel.READ_ONLY, techAccess.jobCardsAccess)
    assertTrue(techAccess.canViewJobCards)
    assertFalse(techAccess.canEditJobCards)

    // Admin hides Job Cards for Technician and grants Full Control to Storemate
    var overrides = RoleAccessPolicy.withRoleOverride(
      current = emptyMap(),
      role = UserRole.TECHNICIAN,
      menuLevels = mapOf(DepotMenuItem.JOB_CARDS to MenuAccessLevel.NONE)
    )
    overrides = RoleAccessPolicy.withRoleOverride(
      current = overrides,
      role = UserRole.STOREMATE,
      menuLevels = mapOf(DepotMenuItem.JOB_CARDS to MenuAccessLevel.FULL_CONTROL)
    )

    val hiddenTech = RoleAccessPolicy.resolve(UserRole.TECHNICIAN, overrides)
    assertFalse(hiddenTech.canViewJobCards)
    assertFalse(hiddenTech.canEditJobCards)

    val fullStore = RoleAccessPolicy.resolve(UserRole.STOREMATE, overrides)
    assertTrue(fullStore.canViewJobCards)
    assertTrue(fullStore.canEditJobCards)
    assertTrue(fullStore.hasFullJobCardsControl)
  }
}
