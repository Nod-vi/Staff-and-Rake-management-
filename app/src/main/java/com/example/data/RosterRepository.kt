package com.example.data

import com.example.model.AppReleaseConfig
import com.example.model.DepotSettings
import com.example.model.DepotUserProfile
import com.example.model.DutyApprovalRequest
import com.example.model.DutyDateLock
import com.example.model.DutyPermissionRecord
import com.example.model.EmergencyOverrideLog
import com.example.model.ImportantContact
import com.example.model.DefectSeverity
import com.example.model.DefectStatus
import com.example.model.LeaveRecord
import com.example.model.LeaveStatus
import com.example.model.LeaveType
import com.example.model.CoachMasterRecord
import com.example.model.DailyRakeScheduleRecord
import com.example.model.OnlineDefectRecord
import com.example.model.RakeFormation
import com.example.model.RakePositionRecord
import com.example.model.RakeScheduleApprovalRequest
import com.example.model.ReferenceWeekDay
import com.example.model.ShiftHandoverRecord
import com.example.model.ShiftSlotAssignment
import com.example.model.ShuntingInstructionRecord
import com.example.model.StaffLeaveAccount
import com.example.model.StaffMember
import com.example.model.UserRole
import com.example.model.WeeklyRestDay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface RosterRepository {
  fun observeSyncMetadata(depotId: String): Flow<FirestoreCacheSnapshotState> =
    flowOf(FirestoreCacheSnapshotState())

  suspend fun waitForPendingSync() {}

  fun observeStaff(depotId: String): Flow<List<StaffMember>>
  fun observeAssignments(depotId: String): Flow<List<ShiftSlotAssignment>>
  fun observeLeaves(depotId: String): Flow<List<LeaveRecord>>
  fun observeOverrides(depotId: String): Flow<List<EmergencyOverrideLog>>
  fun observeDutyDrafts(depotId: String): Flow<List<DutyApprovalRequest>>
  fun observeDutyLocks(depotId: String): Flow<List<DutyDateLock>>
  fun observeUserProfile(uid: String): Flow<DepotUserProfile?>
  fun observeAllUserProfiles(): Flow<List<DepotUserProfile>>
  fun observeDepotSettings(depotId: String): Flow<DepotSettings>
  suspend fun updateAllowTechnicianShare(allowed: Boolean, updatedByUid: String)
  suspend fun updateShunterSettings(
    showForTechnicians: Boolean,
    includeInExport: Boolean,
    updatedByUid: String
  )
  suspend fun updateRoleMenuAccess(
    roleMenuAccess: Map<String, Map<String, String>>,
    roleJobCardAccess: Map<String, Boolean> = emptyMap(),
    updatedByUid: String
  )
  suspend fun updateShiftInchargeSelectorEnabled(enabled: Boolean, updatedByUid: String)
  suspend fun updateShiftHandoverAndShuntingEnabled(enabled: Boolean, updatedByUid: String)
  suspend fun updateShowKzjRakesInPositionShare(enabled: Boolean, updatedByUid: String)
  suspend fun updateActiveShiftIncharge(
    shiftKey: String,
    staffId: String,
    staffName: String,
    designation: String,
    updatedByUid: String
  )
  fun observeAppRelease(depotId: String): Flow<AppReleaseConfig>
  suspend fun publishAppRelease(release: AppReleaseConfig)
  suspend fun clearAppRelease(updatedByUid: String, updatedByName: String)
  fun observeLeaveAccounts(depotId: String): Flow<List<StaffLeaveAccount>>
  suspend fun saveLeaveAccount(account: StaffLeaveAccount, isTechnicianCorrectionRequest: Boolean = false)
  fun observeDutyPermissions(depotId: String): Flow<List<DutyPermissionRecord>>
  suspend fun saveDutyPermission(record: DutyPermissionRecord, existingDocPresent: Boolean = false): String
  suspend fun deleteDutyPermission(permissionId: String)
  fun observeImportantContacts(depotId: String): Flow<List<ImportantContact>>
  suspend fun seedDefaultImportantContactsIfNeeded(updatedByUid: String): Boolean
  suspend fun addImportantContact(
    label: String,
    phoneNumber: String,
    category: String,
    sortOrder: Long,
    updatedByUid: String
  ): String
  suspend fun deleteImportantContact(contactId: String, updatedByUid: String)

  fun observeRakes(depotId: String): Flow<List<RakeFormation>>
  suspend fun seedDefaultRakesIfNeeded(updatedByUid: String, updatedByName: String): Boolean
  suspend fun saveRakeFormation(
    rake: RakeFormation,
    existingDocPresent: Boolean,
    updatedByUid: String,
    updatedByName: String
  ): String
  suspend fun deleteRakeFormation(rakeId: String, updatedByUid: String, updatedByName: String)

  fun observeCoachMaster(depotId: String): Flow<List<CoachMasterRecord>> = flowOf(emptyList())
  suspend fun seedCoachMasterIfNeeded(
    rakes: List<RakeFormation>,
    updatedByUid: String,
    updatedByName: String
  ): Int = 0
  suspend fun saveCoachMaster(
    coach: CoachMasterRecord,
    existingDocPresent: Boolean,
    updatedByUid: String,
    updatedByName: String
  ): String = coach.id
  suspend fun batchSaveCoachMaster(
    coaches: List<CoachMasterRecord>,
    existingIds: Set<String>,
    updatedByUid: String,
    updatedByName: String
  ) {}
  suspend fun deleteCoachMaster(coachId: String, updatedByUid: String, updatedByName: String) {}

  fun observeRakePositions(depotId: String): Flow<List<RakePositionRecord>>
  suspend fun saveRakePosition(
    record: RakePositionRecord,
    existingDocPresent: Boolean,
    updatedByUid: String,
    updatedByName: String
  ): String

  fun observeRakeSchedules(depotId: String): Flow<List<DailyRakeScheduleRecord>>
  suspend fun saveDailyRakeSchedule(
    record: DailyRakeScheduleRecord,
    existingDocPresent: Boolean,
    updatedByUid: String,
    updatedByName: String
  ): String

  fun observeRakeDrafts(depotId: String): Flow<List<RakeScheduleApprovalRequest>>
  suspend fun submitRakeDraft(draft: RakeScheduleApprovalRequest): String
  suspend fun approveRakeDraft(
    draft: RakeScheduleApprovalRequest,
    reviewerUid: String,
    reviewerName: String,
    existingScheduleDocPresent: Boolean
  )
  suspend fun rejectRakeDraft(
    draftId: String,
    reviewerUid: String,
    reviewerName: String,
    notes: String
  )

  fun observeOnlineDefects(depotId: String): Flow<List<OnlineDefectRecord>>
  suspend fun addOnlineDefect(defect: OnlineDefectRecord): String
  suspend fun updateOnlineDefect(
    defectId: String,
    defectDescription: String,
    severity: DefectSeverity,
    status: DefectStatus,
    resolvedByUid: String,
    resolvedByName: String,
    resolutionNotes: String,
    attendedScheduleDate: String = "",
    attendedJobCardSection: String = ""
  )
  suspend fun deleteOnlineDefect(defectId: String)

  fun observeShiftHandovers(depotId: String): Flow<List<ShiftHandoverRecord>>
  suspend fun addShiftHandover(record: ShiftHandoverRecord): String
  suspend fun acknowledgeShiftHandover(handoverId: String, ackByUid: String, ackByName: String)
  suspend fun forwardShiftHandover(
    handoverId: String,
    targetDate: String,
    targetShift: String,
    forwardedByUid: String,
    forwardedByName: String
  )
  suspend fun deleteShiftHandover(handoverId: String)

  fun observeShuntingInstructions(depotId: String): Flow<List<ShuntingInstructionRecord>>
  suspend fun saveShuntingInstruction(
    record: ShuntingInstructionRecord,
    existingDocPresent: Boolean = false
  ): String
  suspend fun setShuntingInstructionCompleted(
    instructionId: String,
    completedByUid: String,
    completedByName: String
  )
  suspend fun forwardShuntingInstruction(
    instructionId: String,
    targetDate: String,
    targetShift: String,
    forwardedByUid: String,
    forwardedByName: String
  )
  suspend fun deleteShuntingInstruction(instructionId: String)

  suspend fun ensureUserProfile(uid: String, email: String, displayName: String): DepotUserProfile
  suspend fun updateUserRole(targetUid: String, role: UserRole, staffId: String, updatedByUid: String)
  suspend fun authenticateLocalUser(username: String, password: String): DepotUserProfile?
  suspend fun createUserAccount(
    username: String,
    password: String,
    displayName: String,
    email: String,
    role: UserRole,
    staffId: String,
    createdByUid: String
  ): DepotUserProfile
  suspend fun updateUserAccount(
    targetUid: String,
    username: String,
    displayName: String,
    email: String,
    role: UserRole,
    staffId: String,
    newPassword: String?,
    updatedByUid: String
  )
  suspend fun deleteUserAccount(targetUid: String)
  suspend fun changeUserPassword(targetUid: String, currentPassword: String, newPassword: String): Boolean

  suspend fun seedDefaultRosterIfEmpty(): Boolean
  suspend fun addStaffMember(member: StaffMember): String
  suspend fun updateStaffMember(member: StaffMember)
  suspend fun deleteStaffMember(staffId: String)
  suspend fun updateStaffRestDay(staffId: String, restDay: WeeklyRestDay)
  suspend fun updateStaffTrainingDue(staffId: String, trainingDueDate: String, trainingCourse: String)
  suspend fun batchUpdateRestDays(updates: Map<String, WeeklyRestDay>)
  suspend fun saveSlotAssignment(assignment: ShiftSlotAssignment, existingDocPresent: Boolean)
  suspend fun batchSaveAssignments(assignments: List<ShiftSlotAssignment>, existingIds: Set<String>)
  suspend fun clearSlotAssignment(assignmentId: String)
  suspend fun batchClearAssignments(assignmentIds: List<String>)

  suspend fun submitDutyDraft(draft: DutyApprovalRequest): String
  suspend fun approveDutyDraft(
    draft: DutyApprovalRequest,
    reviewerUid: String,
    reviewerName: String,
    cycleAssignmentIdsToClear: List<String>,
    existingAssignmentIds: Set<String>
  )
  suspend fun rejectDutyDraft(
    draftId: String,
    reviewerUid: String,
    reviewerName: String,
    notes: String
  )

  fun observeReferenceWeek(depotId: String): Flow<List<ReferenceWeekDay>> = flowOf(emptyList())
  suspend fun saveReferenceWeekDays(
    days: List<ReferenceWeekDay>,
    existingIds: Set<String>,
    updatedByUid: String,
    updatedByName: String
  ) {}
  suspend fun clearReferenceWeekDays(dayIds: List<String>) {}

  suspend fun addLeaveRecord(leave: LeaveRecord): String
  suspend fun updateLeaveRecord(
    leaveId: String,
    leaveType: LeaveType,
    startDate: String,
    endDate: String,
    status: LeaveStatus,
    notes: String,
    reviewedByName: String = "",
    isSelfPendingEdit: Boolean = false
  )
  suspend fun deleteLeaveRecord(leaveId: String)
  suspend fun logEmergencyOverride(log: EmergencyOverrideLog): String
}
