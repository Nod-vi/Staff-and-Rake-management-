package com.example.domain

import com.example.model.LeaveRecord
import com.example.model.LeaveStatus
import com.example.model.LeaveType
import com.example.model.ResolvedRoleAccess
import com.example.model.UserRole
import java.time.LocalDate

enum class LeaveTimelineBucket {
  UPCOMING,
  IN_PROGRESS,
  COMPLETED
}

/**
 * Pure domain policy governing leave record archiving, chronological search ordering,
 * staff self-cancellation of unsanctioned/upcoming leaves, and SSE/Admin-only
 * modification or cancellation of back-dated leaves.
 */
object LeaveRecordPolicy {

  fun isCompleted(leave: LeaveRecord, today: LocalDate = LocalDate.now()): Boolean {
    val todayStr = today.toString()
    return leave.endDate.isNotBlank() && leave.endDate < todayStr
  }

  fun isBackDated(leave: LeaveRecord, today: LocalDate = LocalDate.now()): Boolean {
    val todayStr = today.toString()
    return leave.startDate.isNotBlank() && leave.startDate < todayStr
  }

  fun isUpcoming(leave: LeaveRecord, today: LocalDate = LocalDate.now()): Boolean {
    val todayStr = today.toString()
    return leave.startDate.isNotBlank() && leave.startDate > todayStr
  }

  fun isInProgress(leave: LeaveRecord, today: LocalDate = LocalDate.now()): Boolean {
    val todayStr = today.toString()
    return leave.startDate.isNotBlank() &&
      leave.endDate.isNotBlank() &&
      leave.startDate <= todayStr &&
      leave.endDate >= todayStr
  }

  fun timelineBucket(leave: LeaveRecord, today: LocalDate = LocalDate.now()): LeaveTimelineBucket = when {
    isCompleted(leave, today) -> LeaveTimelineBucket.COMPLETED
    isUpcoming(leave, today) -> LeaveTimelineBucket.UPCOMING
    else -> LeaveTimelineBucket.IN_PROGRESS
  }

  fun canManageBackDatedLeaves(role: UserRole, roleAccess: ResolvedRoleAccess): Boolean =
    !roleAccess.isReadOnlyLeave &&
      roleAccess.canManageLeaves &&
      (role == UserRole.ADMIN || role == UserRole.SSE)

  fun isOwnLeave(
    leave: LeaveRecord,
    actorUid: String,
    linkedStaffId: String
  ): Boolean {
    val cleanUid = actorUid.trim()
    val cleanStaffId = linkedStaffId.trim()
    return (cleanUid.isNotBlank() && leave.appliedByUid == cleanUid) ||
      (cleanStaffId.isNotBlank() && leave.staffId == cleanStaffId)
  }

  /**
   * Modifying (editing dates/type/status, approving, or rejecting) a leave:
   * - Back-dated leaves (existing startDate < today, or proposed startDate < today) can ONLY be
   *   modified by SSE or Admin with full Leave control.
   * - Today/upcoming leaves can be modified by roles with full Leave control.
   */
  fun canModifyLeave(
    leave: LeaveRecord,
    role: UserRole,
    roleAccess: ResolvedRoleAccess,
    today: LocalDate = LocalDate.now(),
    proposedStartDate: LocalDate? = null
  ): Boolean {
    if (roleAccess.isReadOnlyLeave || !roleAccess.canManageLeaves) return false
    val touchesBackDate = isBackDated(leave, today) ||
      (proposedStartDate != null && proposedStartDate.isBefore(today))
    return if (touchesBackDate) {
      canManageBackDatedLeaves(role, roleAccess)
    } else {
      true
    }
  }

  /**
   * Staff self-editing of their own leave request while still under PENDING status:
   * - Requires LEAVE access with EDIT_WITH_APPROVAL (`canApplyLeaveOnly`) and not READ_ONLY.
   * - Must belong to the current user (`appliedByUid == actorUid` or `staffId == linkedStaffId`).
   * - Current leave status MUST be `PENDING` (editing closes once approved, rejected, or cancelled).
   * - Neither existing `startDate` nor `proposedStartDate` may be back-dated (`< today`).
   */
  fun canEditOwnPendingLeave(
    leave: LeaveRecord,
    roleAccess: ResolvedRoleAccess,
    actorUid: String,
    linkedStaffId: String,
    today: LocalDate = LocalDate.now(),
    proposedStartDate: LocalDate? = null
  ): Boolean {
    if (roleAccess.isReadOnlyLeave || !roleAccess.canApplyLeaveOnly) return false
    if (!isOwnLeave(leave, actorUid, linkedStaffId)) return false
    if (leave.statusEnum != LeaveStatus.PENDING) return false
    if (isBackDated(leave, today)) return false
    if (proposedStartDate != null && proposedStartDate.isBefore(today)) return false
    return true
  }

  /**
   * Deleting / cancelling a leave record:
   * - Back-dated leaves (startDate < today): ONLY SSE or Admin with full Leave control.
   * - Non-back-dated leaves (startDate >= today):
   *   - Roles with full Leave control can cancel/delete.
   *   - A staff member can delete their own leave request ONLY if it is not sanctioned
   *     (status != APPROVED) OR it is upcoming (startDate > today).
   */
  fun canDeleteOrCancelLeave(
    leave: LeaveRecord,
    role: UserRole,
    roleAccess: ResolvedRoleAccess,
    actorUid: String,
    linkedStaffId: String,
    today: LocalDate = LocalDate.now()
  ): Boolean {
    if (roleAccess.isReadOnlyLeave) return false
    if (isBackDated(leave, today)) {
      return canManageBackDatedLeaves(role, roleAccess)
    }
    if (roleAccess.canManageLeaves) return true
    if (!roleAccess.canApplyLeaveOnly) return false
    if (!isOwnLeave(leave, actorUid, linkedStaffId)) return false
    val isNotSanctioned = leave.statusEnum != LeaveStatus.APPROVED
    return isNotSanctioned || isUpcoming(leave, today)
  }

  fun matchesSearchQuery(
    leave: LeaveRecord,
    rawQuery: String,
    today: LocalDate = LocalDate.now()
  ): Boolean {
    val q = rawQuery.trim()
    if (q.isEmpty()) return true
    return leave.staffName.contains(q, ignoreCase = true) ||
      leave.leaveTypeEnum.code.contains(q, ignoreCase = true) ||
      leave.leaveTypeEnum.label.contains(q, ignoreCase = true) ||
      leave.statusEnum.label.contains(q, ignoreCase = true) ||
      leave.startDate.contains(q, ignoreCase = true) ||
      leave.endDate.contains(q, ignoreCase = true) ||
      leave.notes.contains(q, ignoreCase = true) ||
      leave.forwardedToName.contains(q, ignoreCase = true) ||
      leave.appliedByName.contains(q, ignoreCase = true) ||
      leave.reviewedByName.contains(q, ignoreCase = true) ||
      (leave.leaveTypeEnum == LeaveType.SPECIAL && q.equals("CR", ignoreCase = true)) ||
      (isCompleted(leave, today) && (q.equals("archived", ignoreCase = true) || q.equals("completed", ignoreCase = true)))
  }

  /**
   * Filters and sorts leave records for the Leave Records list:
   * - Default (unsearched): shows ONLY current in-progress and upcoming leaves (`endDate >= today`);
   *   completed leaves (`endDate < today`) are archived unless [includeArchivedWhenUnsearched] is true.
   * - When searched: searches BOTH active and archived (completed) leaves.
   * - Always sorts chronologically with upcoming/in-progress (latest/upcoming first)
   *   above completed/archived leaves (most recently completed first, oldest last).
   */
  fun filterAndSortForRecordsList(
    leaves: List<LeaveRecord>,
    rawQuery: String,
    today: LocalDate = LocalDate.now(),
    includeArchivedWhenUnsearched: Boolean = false
  ): List<LeaveRecord> {
    val q = rawQuery.trim()
    val pool = when {
      q.isNotEmpty() -> leaves.filter { matchesSearchQuery(it, q, today) }
      includeArchivedWhenUnsearched -> leaves
      else -> leaves.filterNot { isCompleted(it, today) }
    }

    return pool.sortedWith(
      compareBy<LeaveRecord> { leave ->
        if (isCompleted(leave, today)) 1 else 0
      }
        .thenByDescending { it.startDate }
        .thenByDescending { it.endDate }
        .thenBy { it.staffName.uppercase() }
    )
  }
}
