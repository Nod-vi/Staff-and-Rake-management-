package com.example.domain

import com.example.model.LeaveRecord
import com.example.model.LeaveStatus
import com.example.model.LeaveType
import com.example.model.RoleAccessPolicy
import com.example.model.UserRole
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LeaveRecordPolicyTest {

  private val today = LocalDate.of(2026, 11, 28)

  private fun sampleLeave(
    id: String,
    staffId: String = "staff_7",
    staffName: String = "P. RAM KUMAR",
    startDate: String,
    endDate: String,
    status: LeaveStatus = LeaveStatus.APPROVED,
    appliedByUid: String = "uid_tech_7",
    leaveType: LeaveType = LeaveType.CL
  ) = LeaveRecord(
    id = id,
    userId = "ppio_main",
    staffId = staffId,
    staffName = staffName,
    leaveType = leaveType.name,
    startDate = startDate,
    endDate = endDate,
    status = status.name,
    appliedByUid = appliedByUid
  )

  @Test
  fun filterAndSortForRecordsList_hidesCompletedByDefaultAndShowsChronologicallyOnSearch() {
    val upcomingLater = sampleLeave(id = "l_up2", startDate = "2026-12-10", endDate = "2026-12-12")
    val upcomingSooner = sampleLeave(id = "l_up1", startDate = "2026-12-01", endDate = "2026-12-03")
    val inProgress = sampleLeave(id = "l_now", startDate = "2026-11-27", endDate = "2026-11-29")
    val completedRecent = sampleLeave(id = "l_done1", startDate = "2026-11-20", endDate = "2026-11-22")
    val completedOld = sampleLeave(id = "l_done2", startDate = "2026-10-05", endDate = "2026-10-07")

    val all = listOf(completedOld, inProgress, completedRecent, upcomingSooner, upcomingLater)

    // Default (unsearched): only in-progress & upcoming; completed leaves are archived
    val activeOnly = LeaveRecordPolicy.filterAndSortForRecordsList(all, rawQuery = "", today = today)
    assertEquals(listOf("l_up2", "l_up1", "l_now"), activeOnly.map { it.id })

    // Searched: includes BOTH active & archived in chronological order (upcoming/latest first, completed last)
    val searched = LeaveRecordPolicy.filterAndSortForRecordsList(all, rawQuery = "RAM KUMAR", today = today)
    assertEquals(
      listOf("l_up2", "l_up1", "l_now", "l_done1", "l_done2"),
      searched.map { it.id }
    )
  }

  @Test
  fun staffMember_canDeleteOwnUnsanctionedOrUpcomingLeaveOnly_neverBackDatedOrActiveSanctioned() {
    val techAccess = RoleAccessPolicy.resolve(UserRole.TECHNICIAN)

    val ownPendingToday = sampleLeave(
      id = "p_today",
      startDate = "2026-11-28",
      endDate = "2026-11-29",
      status = LeaveStatus.PENDING
    )
    val ownApprovedUpcoming = sampleLeave(
      id = "a_upcoming",
      startDate = "2026-12-02",
      endDate = "2026-12-03",
      status = LeaveStatus.APPROVED
    )
    val ownApprovedToday = sampleLeave(
      id = "a_today",
      startDate = "2026-11-28",
      endDate = "2026-11-29",
      status = LeaveStatus.APPROVED
    )
    val ownPendingBackDated = sampleLeave(
      id = "p_back",
      startDate = "2026-11-26",
      endDate = "2026-11-29",
      status = LeaveStatus.PENDING
    )
    val ownApprovedBackDated = sampleLeave(
      id = "a_back",
      startDate = "2026-11-20",
      endDate = "2026-11-22",
      status = LeaveStatus.APPROVED
    )
    val otherStaffUpcoming = sampleLeave(
      id = "other_up",
      staffId = "staff_9",
      staffName = "R. YADAGIRI",
      startDate = "2026-12-05",
      endDate = "2026-12-06",
      status = LeaveStatus.PENDING,
      appliedByUid = "uid_other"
    )

    // Allowed: own unsanctioned (today) & own upcoming (even if approved)
    assertTrue(
      LeaveRecordPolicy.canDeleteOrCancelLeave(
        leave = ownPendingToday,
        role = UserRole.TECHNICIAN,
        roleAccess = techAccess,
        actorUid = "uid_tech_7",
        linkedStaffId = "staff_7",
        today = today
      )
    )
    assertTrue(
      LeaveRecordPolicy.canDeleteOrCancelLeave(
        leave = ownApprovedUpcoming,
        role = UserRole.TECHNICIAN,
        roleAccess = techAccess,
        actorUid = "uid_tech_7",
        linkedStaffId = "staff_7",
        today = today
      )
    )

    // Blocked: already sanctioned starting today, back-dated (pending or approved), or another staff's leave
    assertFalse(
      LeaveRecordPolicy.canDeleteOrCancelLeave(
        leave = ownApprovedToday,
        role = UserRole.TECHNICIAN,
        roleAccess = techAccess,
        actorUid = "uid_tech_7",
        linkedStaffId = "staff_7",
        today = today
      )
    )
    assertFalse(
      LeaveRecordPolicy.canDeleteOrCancelLeave(
        leave = ownPendingBackDated,
        role = UserRole.TECHNICIAN,
        roleAccess = techAccess,
        actorUid = "uid_tech_7",
        linkedStaffId = "staff_7",
        today = today
      )
    )
    assertFalse(
      LeaveRecordPolicy.canDeleteOrCancelLeave(
        leave = ownApprovedBackDated,
        role = UserRole.TECHNICIAN,
        roleAccess = techAccess,
        actorUid = "uid_tech_7",
        linkedStaffId = "staff_7",
        today = today
      )
    )
    assertFalse(
      LeaveRecordPolicy.canDeleteOrCancelLeave(
        leave = otherStaffUpcoming,
        role = UserRole.TECHNICIAN,
        roleAccess = techAccess,
        actorUid = "uid_tech_7",
        linkedStaffId = "staff_7",
        today = today
      )
    )
  }

  @Test
  fun backDatedLeaves_canOnlyBeModifiedOrCancelledBySseOrAdmin() {
    val backDated = sampleLeave(
      id = "back_1",
      startDate = "2026-11-24",
      endDate = "2026-11-26",
      status = LeaveStatus.APPROVED
    )
    val upcoming = sampleLeave(
      id = "up_1",
      startDate = "2026-12-03",
      endDate = "2026-12-04",
      status = LeaveStatus.APPROVED
    )

    val adminAccess = RoleAccessPolicy.resolve(UserRole.ADMIN)
    val sseAccess = RoleAccessPolicy.resolve(UserRole.SSE)
    val supAccess = RoleAccessPolicy.resolve(UserRole.SUPERVISOR)
    val jeAccess = RoleAccessPolicy.resolve(UserRole.JE)

    // SSE & Admin CAN modify and cancel back-dated leaves
    assertTrue(LeaveRecordPolicy.canModifyLeave(backDated, UserRole.ADMIN, adminAccess, today))
    assertTrue(LeaveRecordPolicy.canDeleteOrCancelLeave(backDated, UserRole.ADMIN, adminAccess, "uid_admin", "", today))
    assertTrue(LeaveRecordPolicy.canModifyLeave(backDated, UserRole.SSE, sseAccess, today))
    assertTrue(LeaveRecordPolicy.canDeleteOrCancelLeave(backDated, UserRole.SSE, sseAccess, "uid_sse", "", today))

    // Supervisor & JE CANNOT modify or cancel back-dated leaves, nor move an upcoming leave into back dates
    assertFalse(LeaveRecordPolicy.canModifyLeave(backDated, UserRole.SUPERVISOR, supAccess, today))
    assertFalse(LeaveRecordPolicy.canDeleteOrCancelLeave(backDated, UserRole.SUPERVISOR, supAccess, "uid_sup", "", today))
    assertFalse(
      LeaveRecordPolicy.canModifyLeave(
        leave = upcoming,
        role = UserRole.SUPERVISOR,
        roleAccess = supAccess,
        today = today,
        proposedStartDate = LocalDate.of(2026, 11, 20)
      )
    )
    assertFalse(LeaveRecordPolicy.canModifyLeave(backDated, UserRole.JE, jeAccess, today))
    assertFalse(LeaveRecordPolicy.canDeleteOrCancelLeave(backDated, UserRole.JE, jeAccess, "uid_je", "", today))

    // Supervisor CAN still modify upcoming leaves when keeping startDate >= today
    assertTrue(LeaveRecordPolicy.canModifyLeave(upcoming, UserRole.SUPERVISOR, supAccess, today, LocalDate.of(2026, 12, 4)))
  }

  @Test
  fun staffMember_canEditOwnPendingLeaveOnly_lockedOnceApprovedRejectedOrBackDated() {
    val techAccess = RoleAccessPolicy.resolve(UserRole.TECHNICIAN)
    val storeAccess = RoleAccessPolicy.resolve(UserRole.STOREMATE)
    val siAccess = RoleAccessPolicy.resolve(UserRole.SHIFT_INCHARGE) // READ_ONLY on LEAVE

    val ownPendingToday = sampleLeave(
      id = "own_p_today",
      startDate = "2026-11-28",
      endDate = "2026-11-29",
      status = LeaveStatus.PENDING
    )
    val ownPendingUpcoming = sampleLeave(
      id = "own_p_up",
      startDate = "2026-12-03",
      endDate = "2026-12-05",
      status = LeaveStatus.PENDING
    )
    val ownApprovedUpcoming = sampleLeave(
      id = "own_a_up",
      startDate = "2026-12-03",
      endDate = "2026-12-05",
      status = LeaveStatus.APPROVED
    )
    val ownRejectedUpcoming = sampleLeave(
      id = "own_r_up",
      startDate = "2026-12-03",
      endDate = "2026-12-05",
      status = LeaveStatus.REJECTED
    )
    val ownPendingBackDated = sampleLeave(
      id = "own_p_back",
      startDate = "2026-11-26",
      endDate = "2026-11-29",
      status = LeaveStatus.PENDING
    )
    val otherPendingUpcoming = sampleLeave(
      id = "other_p_up",
      staffId = "staff_9",
      staffName = "R. YADAGIRI",
      startDate = "2026-12-03",
      endDate = "2026-12-04",
      status = LeaveStatus.PENDING,
      appliedByUid = "uid_other"
    )

    // Technician & Storemate CAN edit their own non-backdated PENDING leave (today or upcoming)
    assertTrue(LeaveRecordPolicy.canEditOwnPendingLeave(ownPendingToday, techAccess, "uid_tech_7", "staff_7", today))
    assertTrue(
      LeaveRecordPolicy.canEditOwnPendingLeave(
        leave = ownPendingUpcoming,
        roleAccess = techAccess,
        actorUid = "uid_tech_7",
        linkedStaffId = "staff_7",
        today = today,
        proposedStartDate = LocalDate.of(2026, 12, 4)
      )
    )
    assertTrue(LeaveRecordPolicy.canEditOwnPendingLeave(ownPendingUpcoming, storeAccess, "uid_tech_7", "staff_7", today))

    // Blocked: APPROVED, REJECTED, back-dated existing, proposed back-date, another staff's leave, or READ_ONLY role
    assertFalse(LeaveRecordPolicy.canEditOwnPendingLeave(ownApprovedUpcoming, techAccess, "uid_tech_7", "staff_7", today))
    assertFalse(LeaveRecordPolicy.canEditOwnPendingLeave(ownRejectedUpcoming, techAccess, "uid_tech_7", "staff_7", today))
    assertFalse(LeaveRecordPolicy.canEditOwnPendingLeave(ownPendingBackDated, techAccess, "uid_tech_7", "staff_7", today))
    assertFalse(
      LeaveRecordPolicy.canEditOwnPendingLeave(
        leave = ownPendingUpcoming,
        roleAccess = techAccess,
        actorUid = "uid_tech_7",
        linkedStaffId = "staff_7",
        today = today,
        proposedStartDate = LocalDate.of(2026, 11, 25)
      )
    )
    assertFalse(LeaveRecordPolicy.canEditOwnPendingLeave(otherPendingUpcoming, techAccess, "uid_tech_7", "staff_7", today))
    assertFalse(LeaveRecordPolicy.canEditOwnPendingLeave(ownPendingUpcoming, siAccess, "uid_tech_7", "staff_7", today))
  }
}
