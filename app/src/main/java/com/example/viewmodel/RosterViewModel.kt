package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.auth.DepotRoleManager
import com.example.data.DefaultRakeFormations
import com.example.data.FileStagedShiftDraftStorage
import com.example.data.FirestoreCacheSnapshotState
import com.example.data.LocalRosterRepository
import com.example.data.RosterRepository
import com.example.data.StagedRakeScheduleDraft
import com.example.data.StagedShiftDraftSnapshot
import com.example.data.StagedShiftDraftStorage
import com.example.domain.CoachMasterEngine
import com.example.domain.LeaveBalanceEngine
import com.example.domain.RakeFormationEngine
import com.example.domain.ShiftSchedulerEngine
import com.example.domain.VacatedLeaveSlotInfo
import com.example.model.AppReleaseConfig
import com.example.model.AppUpdateEvaluation
import com.example.model.AppUpdateEvaluator
import com.example.model.CoachAttachmentInfo
import com.example.model.CoachMasterRecord
import com.example.model.Competency
import com.example.model.DepotMenuItem
import com.example.model.DepotSettings
import com.example.model.DepotUserProfile
import com.example.model.Designation
import com.example.model.DraftSlotEntry
import com.example.model.DutyArea
import com.example.model.DutyApprovalRequest
import com.example.model.DutyDateLock
import com.example.model.DutyDraftStatus
import com.example.model.DutyPermissionRecord
import com.example.model.EmergencyOverrideLog
import com.example.model.IMPORTANT_DEPOT_CONTACTS
import com.example.model.ImportantContact
import com.example.model.JobCardSection
import com.example.model.LapUpdateStatus
import com.example.model.DefectSeverity
import com.example.model.DefectStatus
import com.example.model.LeaveRecord
import com.example.model.LeaveStatus
import com.example.model.LeaveType
import com.example.model.MenuAccessLevel
import com.example.model.DailyRakeScheduleRecord
import com.example.model.MaintenanceRoad
import com.example.model.OnlineDefectEngine
import com.example.model.OnlineDefectRecord
import com.example.model.PermissionReliefType
import com.example.model.RakeCoach
import com.example.model.RakeFormation
import com.example.model.RakePositionEngine
import com.example.model.RakePositionRecord
import com.example.model.RakePositionSession
import com.example.model.RakeScheduleApprovalRequest
import com.example.model.RakeScheduleEngine
import com.example.model.REFERENCE_WEEK_DAYS
import com.example.model.ReferenceSlotEntry
import com.example.model.ReferenceSlotSpec
import com.example.model.ReferenceWeekDay
import com.example.model.RoadScheduleEntry
import com.example.model.ResolvedRoleAccess
import com.example.model.RoleAccessPolicy
import com.example.model.ShiftHandoverEngine
import com.example.model.ShiftHandoverRecord
import com.example.model.ShiftNotePriority
import com.example.model.ShiftSlotAssignment
import com.example.model.ShiftSlotSpec
import com.example.model.ShiftType
import com.example.model.ShuntingInstructionRecord
import com.example.model.SlotRoleType
import com.example.model.StaffLeaveAccount
import com.example.model.StaffMember
import com.example.model.UnassignedStaffDisposition
import com.example.model.UnassignedStaffDispositionEntry
import com.example.model.UserRole
import com.example.model.WeeklyRestDay
import com.example.model.isMedDutyActive
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

@OptIn(ExperimentalCoroutinesApi::class)
class RosterViewModel(
  private val repository: RosterRepository,
  private val depotId: String = DepotRoleManager.SHARED_DEPOT_ID,
  initialActorUid: String = depotId,
  initialActorName: String = DepotRoleManager.ADMIN_DISPLAY_NAME,
  private val actorEmail: String = "",
  private val isCloudMode: Boolean = false,
  initialRole: UserRole = UserRole.SUPERVISOR,
  private val localCacheRepository: LocalRosterRepository? = null,
  private val stagedDraftStorage: StagedShiftDraftStorage? = null
) : ViewModel() {

  private val _actorUid = MutableStateFlow(initialActorUid)
  private val _actorName = MutableStateFlow(initialActorName)

  private val _userRole = MutableStateFlow(initialRole)
  val userRole: StateFlow<UserRole> = _userRole.asStateFlow()

  private val _selectedDate = MutableStateFlow(LocalDate.now())
  val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

  private val _actionStatus = MutableStateFlow<String?>(null)
  val actionStatus: StateFlow<String?> = _actionStatus.asStateFlow()

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _syncRetryTrigger = MutableStateFlow(0)

  private val initialPersistedStagedSnapshot: StagedShiftDraftSnapshot = run {
    val raw = stagedDraftStorage?.load() ?: StagedShiftDraftSnapshot()
    if (raw.isEmpty) {
      raw
    } else {
      val pruned = FileStagedShiftDraftStorage.pruneOlderThan(raw, LocalDate.now().minusDays(30))
      if (pruned != raw) {
        stagedDraftStorage?.save(pruned)
      }
      pruned
    }
  }

  // Unsaved / locally staged shift assignments keyed by dutyDate (YYYY-MM-DD), persisted locally across restarts
  private val _stagedDraftsByDate = MutableStateFlow(initialPersistedStagedSnapshot.draftsByDate)
  val stagedDraftsByDate: StateFlow<Map<String, List<DraftSlotEntry>>> = _stagedDraftsByDate.asStateFlow()

  // Unsaved emergency override audit logs keyed by dutyDate (YYYY-MM-DD), persisted locally across restarts
  private val _stagedOverridesByDate = MutableStateFlow(initialPersistedStagedSnapshot.overridesByDate)

  // Unsaved / locally staged rake schedule edits keyed by scheduleDate (YYYY-MM-DD), persisted locally across restarts
  private val _stagedRakeSchedulesByDate = MutableStateFlow(initialPersistedStagedSnapshot.rakeSchedulesByDate)
  val stagedRakeSchedulesByDate: StateFlow<Map<String, StagedRakeScheduleDraft>> = _stagedRakeSchedulesByDate.asStateFlow()

  // Duty dates explicitly saved during this session (cleared immediately when any new edit is staged)
  private val _recentlySavedShiftDates = MutableStateFlow<Set<String>>(emptySet())
  val recentlySavedShiftDates: StateFlow<Set<String>> = _recentlySavedShiftDates.asStateFlow()

  // Slots vacated because the staff member is on approved leave (shown inline on Shifts screen)
  private val _vacatedLeaveSlotsBySlotId = MutableStateFlow<Map<String, VacatedLeaveSlotInfo>>(emptyMap())
  val vacatedLeaveSlotsBySlotId: StateFlow<Map<String, VacatedLeaveSlotInfo>> = _vacatedLeaveSlotsBySlotId.asStateFlow()

  // Modal summary notice triggered when Copy from Last Week vacates slots due to staff on leave
  private val _copyVacatedSummaryNotice = MutableStateFlow<List<VacatedLeaveSlotInfo>>(emptyList())
  val copyVacatedSummaryNotice: StateFlow<List<VacatedLeaveSlotInfo>> = _copyVacatedSummaryNotice.asStateFlow()

  fun dismissCopyVacatedSummaryNotice() {
    _copyVacatedSummaryNotice.value = emptyList()
  }

  fun dismissVacatedLeaveIndicatorsForDate(dutyDateStr: String) {
    _vacatedLeaveSlotsBySlotId.value = _vacatedLeaveSlotsBySlotId.value.filterValues { it.dutyDate != dutyDateStr }
  }

  private fun updateStagedState(
    drafts: Map<String, List<DraftSlotEntry>> = _stagedDraftsByDate.value,
    overrides: Map<String, List<EmergencyOverrideLog>> = _stagedOverridesByDate.value,
    rakeSchedules: Map<String, StagedRakeScheduleDraft> = _stagedRakeSchedulesByDate.value
  ) {
    _stagedDraftsByDate.value = drafts
    _stagedOverridesByDate.value = overrides
    _stagedRakeSchedulesByDate.value = rakeSchedules
    val storage = stagedDraftStorage ?: return
    viewModelScope.launch(Dispatchers.IO + NonCancellable) {
      storage.save(
        StagedShiftDraftSnapshot(
          draftsByDate = _stagedDraftsByDate.value,
          overridesByDate = _stagedOverridesByDate.value,
          rakeSchedulesByDate = _stagedRakeSchedulesByDate.value
        )
      )
    }
  }

  fun retrySync() {
    _syncRetryTrigger.value += 1
  }

  fun syncPendingChanges(showToast: Boolean = false) {
    if (!isCloudMode) return
    viewModelScope.launch {
      try {
        repository.waitForPendingSync()
        if (showToast) {
          _actionStatus.value = "Depot roster synced with cloud."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w(TAG, "Pending sync flush deferred", e)
        if (showToast) {
          _actionStatus.value = "Still offline — local changes will sync automatically when connected."
        }
      }
    }
  }

  val cacheSyncState: StateFlow<FirestoreCacheSnapshotState> = _syncRetryTrigger
    .flatMapLatest {
      repository.observeSyncMetadata(depotId)
        .catch { error ->
          Log.w(TAG, "Error observing sync metadata", unwrapFirestoreError(error))
          emit(FirestoreCacheSnapshotState(isFromCache = true))
        }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, FirestoreCacheSnapshotState())

  fun updateUserRole(role: UserRole) {
    _userRole.value = role
  }

  /**
   * Switches the active role purely in memory for local offline test sessions.
   * Never mutates Firestore, local cache, or any other user's account.
   */
  fun switchOfflineTestRole(role: UserRole) {
    if (isCloudMode) return
    if (_userRole.value == role) return
    _userRole.value = role
    _actionStatus.value = "Offline test role switched to ${role.label} (local only)."
  }

  fun updateSessionActor(uid: String, displayName: String, role: UserRole) {
    _actorUid.value = uid
    _actorName.value = displayName
    _userRole.value = role
  }

  val staffState: StateFlow<UiState<List<StaffMember>>> = _syncRetryTrigger
    .flatMapLatest {
      repository.observeStaff(depotId)
        .map<List<StaffMember>, UiState<List<StaffMember>>> { UiState.Success(it) }
        .catch { error ->
          val root = unwrapFirestoreError(error)
          Log.w(TAG, "Error observing staff", root)
          emit(UiState.Error(root.message ?: "Failed to load PPIO staff roster"))
        }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)

  val assignmentsState: StateFlow<UiState<List<ShiftSlotAssignment>>> = _syncRetryTrigger
    .flatMapLatest {
      repository.observeAssignments(depotId)
        .map<List<ShiftSlotAssignment>, UiState<List<ShiftSlotAssignment>>> { UiState.Success(it) }
        .catch { error ->
          val root = unwrapFirestoreError(error)
          Log.w(TAG, "Error observing assignments", root)
          emit(UiState.Error(root.message ?: "Failed to load shift assignments"))
        }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)

  val leavesState: StateFlow<UiState<List<LeaveRecord>>> = _syncRetryTrigger
    .flatMapLatest {
      repository.observeLeaves(depotId)
        .map<List<LeaveRecord>, UiState<List<LeaveRecord>>> { UiState.Success(it) }
        .catch { error ->
          val root = unwrapFirestoreError(error)
          Log.w(TAG, "Error observing leaves", root)
          emit(UiState.Error(root.message ?: "Failed to load leave records"))
        }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)

  val overridesState: StateFlow<UiState<List<EmergencyOverrideLog>>> = _syncRetryTrigger
    .flatMapLatest {
      repository.observeOverrides(depotId)
        .map<List<EmergencyOverrideLog>, UiState<List<EmergencyOverrideLog>>> { UiState.Success(it) }
        .catch { error ->
          val root = unwrapFirestoreError(error)
          Log.w(TAG, "Error observing override logs", root)
          emit(UiState.Error(root.message ?: "Failed to load override logs"))
        }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)

  val dutyDraftsState: StateFlow<List<DutyApprovalRequest>> = _syncRetryTrigger
    .flatMapLatest {
      repository.observeDutyDrafts(depotId)
        .catch { error ->
          Log.w(TAG, "Error observing duty drafts", unwrapFirestoreError(error))
          emit(emptyList())
        }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val dutyLocksState: StateFlow<List<DutyDateLock>> = _syncRetryTrigger
    .flatMapLatest {
      repository.observeDutyLocks(depotId)
        .catch { error ->
          Log.w(TAG, "Error observing duty locks", unwrapFirestoreError(error))
          emit(emptyList())
        }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val referenceWeekState: StateFlow<List<ReferenceWeekDay>> = _syncRetryTrigger
    .flatMapLatest {
      repository.observeReferenceWeek(depotId)
        .catch { error ->
          Log.w(TAG, "Error observing reference week", unwrapFirestoreError(error))
          emit(emptyList())
        }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val depotSettingsState: StateFlow<DepotSettings> = _syncRetryTrigger
    .flatMapLatest {
      repository.observeDepotSettings(depotId)
        .catch { error ->
          Log.w(TAG, "Error observing depot settings", unwrapFirestoreError(error))
          emit(DepotSettings())
        }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, DepotSettings())

  val appReleaseState: StateFlow<AppReleaseConfig> = _syncRetryTrigger
    .flatMapLatest {
      repository.observeAppRelease(depotId)
        .catch { error ->
          Log.w(TAG, "Error observing app release config", unwrapFirestoreError(error))
          emit(AppReleaseConfig())
        }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, AppReleaseConfig())

  val appUpdateEvaluationState: StateFlow<AppUpdateEvaluation> = appReleaseState
    .map { release ->
      AppUpdateEvaluator.evaluate(
        installedVersionCode = BuildConfig.VERSION_CODE,
        installedVersionName = BuildConfig.VERSION_NAME,
        release = release
      )
    }
    .stateIn(
      viewModelScope,
      SharingStarted.Eagerly,
      AppUpdateEvaluator.evaluate(
        installedVersionCode = BuildConfig.VERSION_CODE,
        installedVersionName = BuildConfig.VERSION_NAME,
        release = AppReleaseConfig()
      )
    )

  val resolvedRoleAccessState: StateFlow<ResolvedRoleAccess> = combine(
    _userRole,
    depotSettingsState
  ) { role, settings ->
    RoleAccessPolicy.resolve(role, settings.roleMenuAccess, settings.roleJobCardAccess)
  }.stateIn(
    viewModelScope,
    SharingStarted.Eagerly,
    RoleAccessPolicy.resolve(initialRole, emptyMap(), emptyMap())
  )

  private fun currentAccess(): ResolvedRoleAccess =
    RoleAccessPolicy.resolve(
      _userRole.value,
      depotSettingsState.value.roleMenuAccess,
      depotSettingsState.value.roleJobCardAccess
    )

  val leaveAccountsState: StateFlow<List<StaffLeaveAccount>> = _syncRetryTrigger
    .flatMapLatest {
      repository.observeLeaveAccounts(depotId)
        .catch { error ->
          Log.w(TAG, "Error observing leave accounts", unwrapFirestoreError(error))
          emit(emptyList())
        }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val currentUserProfile: StateFlow<DepotUserProfile?> = combine(_actorUid, _syncRetryTrigger) { uid, _ -> uid }
    .flatMapLatest { uid ->
      if (uid.isBlank() || (isCloudMode && uid == depotId)) {
        flowOf(null)
      } else {
        repository.observeUserProfile(uid)
          .catch { error ->
            Log.w(TAG, "Error observing own profile", unwrapFirestoreError(error))
            emit(null)
          }
      }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, null)

  val allUserProfilesState: StateFlow<List<DepotUserProfile>> = combine(
    resolvedRoleAccessState,
    _syncRetryTrigger
  ) { access, _ -> access.canViewUsers }
    .flatMapLatest { canViewUsers ->
      if (canViewUsers) {
        repository.observeAllUserProfiles()
          .catch { error ->
            Log.w(TAG, "Error observing user roles list", unwrapFirestoreError(error))
            emit(emptyList())
          }
      } else {
        flowOf(emptyList())
      }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val dutyPermissionsState: StateFlow<List<DutyPermissionRecord>> = combine(
    resolvedRoleAccessState,
    _syncRetryTrigger
  ) { access, _ -> access.canViewPermissions }
    .flatMapLatest { canViewPermissions ->
      if (canViewPermissions) {
        repository.observeDutyPermissions(depotId)
          .catch { error ->
            Log.w(TAG, "Error observing duty permissions", unwrapFirestoreError(error))
            emit(emptyList())
          }
      } else {
        flowOf(emptyList())
      }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  // Shift Handover notes — strictly observed ONLY for ShiftIncharge, SSE, and Admin when enabled by Admin
  val shiftHandoversState: StateFlow<List<ShiftHandoverRecord>> = combine(
    _userRole,
    depotSettingsState,
    _syncRetryTrigger
  ) { role, settings, _ ->
    ShiftHandoverEngine.canAccessShiftHandover(role) && settings.shiftHandoverAndShuntingEnabled
  }
    .flatMapLatest { canAccess ->
      if (canAccess) {
        repository.observeShiftHandovers(depotId)
          .catch { error ->
            Log.w(TAG, "Error observing shift handovers", unwrapFirestoreError(error))
            emit(emptyList())
          }
      } else {
        flowOf(emptyList())
      }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  // SSE Shunting Instructions — strictly observed ONLY for ShiftIncharge, SSE, and Admin when enabled by Admin
  val shuntingInstructionsState: StateFlow<List<ShuntingInstructionRecord>> = combine(
    _userRole,
    depotSettingsState,
    _syncRetryTrigger
  ) { role, settings, _ ->
    ShiftHandoverEngine.canAccessShiftHandover(role) && settings.shiftHandoverAndShuntingEnabled
  }
    .flatMapLatest { canAccess ->
      if (canAccess) {
        repository.observeShuntingInstructions(depotId)
          .catch { error ->
            Log.w(TAG, "Error observing shunting instructions", unwrapFirestoreError(error))
            emit(emptyList())
          }
      } else {
        flowOf(emptyList())
      }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val importantContactsState: StateFlow<List<ImportantContact>> = combine(
    resolvedRoleAccessState,
    _syncRetryTrigger
  ) { access, _ -> access.canViewImportantContacts }
    .flatMapLatest { canViewContacts ->
      if (canViewContacts) {
        combine(
          repository.observeImportantContacts(depotId)
            .catch { error ->
              Log.w(TAG, "Error observing important contacts", unwrapFirestoreError(error))
              emit(emptyList())
            },
          depotSettingsState
        ) { storedContacts, settings ->
          if (storedContacts.isEmpty() && !settings.importantContactsInitialized) {
            IMPORTANT_DEPOT_CONTACTS
          } else {
            storedContacts
          }
        }
      } else {
        flowOf(emptyList())
      }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, IMPORTANT_DEPOT_CONTACTS)

  // Shared EMU, MEMU, Spare Unit, and Vande Bharat rake formations visible to all depot staff
  val rakesState: StateFlow<List<RakeFormation>> = _syncRetryTrigger
    .flatMapLatest {
      combine(
        repository.observeRakes(depotId)
          .catch { error ->
            Log.w(TAG, "Error observing rake formations", unwrapFirestoreError(error))
            emit(emptyList())
          },
        depotSettingsState
      ) { storedRakes, settings ->
        if (storedRakes.isEmpty() && !settings.rakesInitialized) {
          DefaultRakeFormations.all
        } else {
          storedRakes
        }
      }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, DefaultRakeFormations.all)

  // Centralized Coach Master registry (unique by fullCoachNumber when short coachNumber collides)
  val coachMasterState: StateFlow<List<CoachMasterRecord>> = _syncRetryTrigger
    .flatMapLatest {
      combine(
        repository.observeCoachMaster(depotId)
          .catch { error ->
            Log.w(TAG, "Error observing coach master", unwrapFirestoreError(error))
            emit(emptyList())
          },
        rakesState
      ) { storedCoaches, rakes ->
        storedCoaches.ifEmpty {
          CoachMasterEngine.extractMissingCoachesFromRakes(
            rakes = rakes,
            existingCoaches = emptyList(),
            userId = depotId
          )
        }
      }
    }
    .stateIn(
      viewModelScope,
      SharingStarted.Eagerly,
      CoachMasterEngine.extractMissingCoachesFromRakes(
        rakes = DefaultRakeFormations.all,
        existingCoaches = emptyList(),
        userId = depotId
      )
    )

  // Daily Morning & Evening Rake Position records visible to all signed-in depot staff
  val rakePositionsState: StateFlow<List<RakePositionRecord>> = _syncRetryTrigger
    .flatMapLatest {
      repository.observeRakePositions(depotId)
        .catch { error ->
          Log.w(TAG, "Error observing rake positions", unwrapFirestoreError(error))
          emit(emptyList())
        }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  // Daily Road 1 / Road 2 / Road 3 Rake Maintenance Schedules visible to all signed-in depot staff
  val rakeSchedulesState: StateFlow<List<DailyRakeScheduleRecord>> = _syncRetryTrigger
    .flatMapLatest {
      repository.observeRakeSchedules(depotId)
        .catch { error ->
          Log.w(TAG, "Error observing rake schedules", unwrapFirestoreError(error))
          emit(emptyList())
        }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  // Tracks which rake formation each Coach Master record is currently running in (absent = Detached / Spare)
  val coachAttachmentsState: StateFlow<Map<String, CoachAttachmentInfo>> =
    combine(coachMasterState, rakesState, rakeSchedulesState) { coaches, rakes, schedules ->
      val maintByKey = RakeScheduleEngine.computeAllLastMaintenanceDates(rakes, schedules)
      CoachMasterEngine.buildAttachmentMap(coaches, rakes, maintByKey)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

  // Storemate rake schedule approval drafts awaiting Supervisor/Full-Control approval
  val rakeDraftsState: StateFlow<List<RakeScheduleApprovalRequest>> = _syncRetryTrigger
    .flatMapLatest {
      repository.observeRakeDrafts(depotId)
        .catch { error ->
          Log.w(TAG, "Error observing rake schedule drafts", unwrapFirestoreError(error))
          emit(emptyList())
        }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  // Online Rake/Coach Defect Logs visible to signed-in depot staff; logged by Station Duty Staff & Shift Incharge+
  val onlineDefectsState: StateFlow<List<OnlineDefectRecord>> = _syncRetryTrigger
    .flatMapLatest {
      repository.observeOnlineDefects(depotId)
        .catch { error ->
          Log.w(TAG, "Error observing online defects", unwrapFirestoreError(error))
          emit(emptyList())
        }
    }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  init {
    viewModelScope.launch {
      try {
        var resolvedRole = _userRole.value
        val uid = _actorUid.value
        if (uid.isNotBlank() && (!isCloudMode || uid != depotId)) {
          val ensured = repository.ensureUserProfile(uid, actorEmail, _actorName.value)
          resolvedRole = if (DepotRoleManager.isBootstrapAdminEmail(actorEmail, _actorName.value)) {
            UserRole.ADMIN
          } else if (isCloudMode) {
            ensured.roleEnum
          } else {
            _userRole.value
          }
          if (isCloudMode && resolvedRole != _userRole.value) {
            _userRole.value = resolvedRole
          }
        }
        if (!isCloudMode || resolvedRole.canManageStaff) {
          val seeded = repository.seedDefaultRosterIfEmpty()
          if (seeded) {
            _actionStatus.value = "Loaded 35 PPIO depot staff into shared roster."
          }
          runCatching { repository.seedDefaultImportantContactsIfNeeded(uid) }
        }
        if (!isCloudMode || resolvedRole.canManageRakes) {
          runCatching { repository.seedDefaultRakesIfNeeded(uid, _actorName.value) }
          runCatching {
            repository.seedCoachMasterIfNeeded(
              rakes = rakesState.value,
              updatedByUid = uid,
              updatedByName = _actorName.value
            )
          }
        }
        if (isCloudMode && localCacheRepository != null) {
          syncPendingLocalChangesToCloud(resolvedRole)
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Failed initialization / seeding PPIO roster", e)
        _actionStatus.value = "Roster sync warning: ${e.localizedMessage ?: "Check connection"}"
      }
    }

    if (isCloudMode) {
      viewModelScope.launch {
        currentUserProfile.collect { profile ->
          if (profile != null) {
            val nextRole = if (
              DepotRoleManager.isBootstrapAdminEmail(
                actorEmail.ifBlank { profile.email },
                _actorName.value.ifBlank { profile.displayName }
              )
            ) {
              UserRole.ADMIN
            } else {
              profile.roleEnum
            }
            if (_userRole.value != nextRole) {
              _userRole.value = nextRole
            }
            if (nextRole.canManageStaff && (staffState.value as? UiState.Success)?.data?.isEmpty() == true) {
              runCatching { repository.seedDefaultRosterIfEmpty() }
            }
            if (localCacheRepository != null) {
              runCatching { syncPendingLocalChangesToCloud(nextRole) }
            }
          }
        }
      }

      if (localCacheRepository != null) {
        viewModelScope.launch {
          staffState.collect { state ->
            if (state is UiState.Success) {
              localCacheRepository.mirrorCloudSnapshot(staff = state.data)
            }
          }
        }
        viewModelScope.launch {
          assignmentsState.collect { state ->
            if (state is UiState.Success) {
              localCacheRepository.mirrorCloudSnapshot(assignments = state.data)
            }
          }
        }
        viewModelScope.launch {
          leavesState.collect { state ->
            if (state is UiState.Success) {
              localCacheRepository.mirrorCloudSnapshot(leaves = state.data)
            }
          }
        }
        viewModelScope.launch {
          overridesState.collect { state ->
            if (state is UiState.Success) {
              localCacheRepository.mirrorCloudSnapshot(overrides = state.data)
            }
          }
        }
        viewModelScope.launch {
          dutyDraftsState.collect { drafts ->
            localCacheRepository.mirrorCloudSnapshot(dutyDrafts = drafts)
          }
        }
        viewModelScope.launch {
          dutyLocksState.collect { locks ->
            localCacheRepository.mirrorCloudSnapshot(dutyLocks = locks)
          }
        }
        viewModelScope.launch {
          leaveAccountsState.collect { accounts ->
            localCacheRepository.mirrorCloudSnapshot(leaveAccounts = accounts)
          }
        }
        viewModelScope.launch {
          dutyPermissionsState.collect { permissions ->
            if (currentAccess().canViewPermissions) {
              localCacheRepository.mirrorCloudSnapshot(dutyPermissions = permissions)
            }
          }
        }
        viewModelScope.launch {
          rakesState.collect { rakes ->
            localCacheRepository.mirrorCloudSnapshot(rakes = rakes)
          }
        }
        viewModelScope.launch {
          coachMasterState.collect { coaches ->
            localCacheRepository.mirrorCloudSnapshot(coachMaster = coaches)
          }
        }
        viewModelScope.launch {
          rakeSchedulesState.collect { schedules ->
            localCacheRepository.mirrorCloudSnapshot(rakeSchedules = schedules)
          }
        }
        viewModelScope.launch {
          rakeDraftsState.collect { rakeDrafts ->
            localCacheRepository.mirrorCloudSnapshot(rakeDrafts = rakeDrafts)
          }
        }
        viewModelScope.launch {
          referenceWeekState.collect { referenceWeek ->
            localCacheRepository.mirrorCloudSnapshot(referenceWeek = referenceWeek)
          }
        }
      }
    }
  }

  private suspend fun syncPendingLocalChangesToCloud(role: UserRole) {
    val cache = localCacheRepository ?: return
    val pending = cache.snapshotPendingLocalChanges()
    if (!pending.hasChanges) return
    val access = RoleAccessPolicy.resolve(role, depotSettingsState.value.roleMenuAccess)

    val syncedStaffIds = mutableSetOf<String>()
    val syncedDeletedStaffIds = mutableSetOf<String>()
    val syncedAssignmentIds = mutableSetOf<String>()
    val syncedDeletedAssignmentIds = mutableSetOf<String>()
    val syncedLeaveIds = mutableSetOf<String>()
    val syncedDeletedLeaveIds = mutableSetOf<String>()

    withContext(NonCancellable) {
      if (access.canManageStaff) {
        pending.dirtyStaff.forEach { member ->
          runCatching { repository.addStaffMember(member) }
            .onSuccess { syncedStaffIds.add(member.id) }
            .onFailure { Log.w(TAG, "Deferred staff sync failed for ${member.id}", it) }
        }
        pending.deletedStaffIds.forEach { staffId ->
          runCatching { repository.deleteStaffMember(staffId) }
            .onSuccess { syncedDeletedStaffIds.add(staffId) }
            .onFailure { Log.w(TAG, "Deferred staff delete failed for $staffId", it) }
        }
      } else if (access.canManageRestDays && pending.dirtyStaff.isNotEmpty()) {
        val restUpdates = pending.dirtyStaff.associate { it.id to it.restDayEnum }
        runCatching { repository.batchUpdateRestDays(restUpdates) }
          .onSuccess { syncedStaffIds.addAll(restUpdates.keys) }
          .onFailure { Log.w(TAG, "Deferred rest-day sync failed", it) }
      }

      if (access.canDirectEditDuties) {
        if (pending.dirtyAssignments.isNotEmpty()) {
          val existingIds = ((assignmentsState.value as? UiState.Success)?.data ?: emptyList())
            .mapTo(HashSet()) { it.id }
          runCatching { repository.batchSaveAssignments(pending.dirtyAssignments, existingIds) }
            .onSuccess { syncedAssignmentIds.addAll(pending.dirtyAssignments.map { it.id }) }
            .onFailure { Log.w(TAG, "Deferred assignments sync failed", it) }
        }
        if (pending.deletedAssignmentIds.isNotEmpty()) {
          runCatching { repository.batchClearAssignments(pending.deletedAssignmentIds.toList()) }
            .onSuccess { syncedDeletedAssignmentIds.addAll(pending.deletedAssignmentIds) }
            .onFailure { Log.w(TAG, "Deferred assignment clears failed", it) }
        }
      }

      if (access.canManageLeaves) {
        pending.dirtyLeaves.forEach { leave ->
          runCatching { repository.addLeaveRecord(leave) }
            .onSuccess { syncedLeaveIds.add(leave.id) }
            .onFailure { Log.w(TAG, "Deferred leave sync failed for ${leave.id}", it) }
        }
        pending.deletedLeaveIds.forEach { leaveId ->
          runCatching { repository.deleteLeaveRecord(leaveId) }
            .onSuccess { syncedDeletedLeaveIds.add(leaveId) }
            .onFailure { Log.w(TAG, "Deferred leave delete failed for $leaveId", it) }
        }
      }

      cache.markLocalChangesSynced(
        syncedStaffIds = syncedStaffIds,
        syncedDeletedStaffIds = syncedDeletedStaffIds,
        syncedAssignmentIds = syncedAssignmentIds,
        syncedDeletedAssignmentIds = syncedDeletedAssignmentIds,
        syncedLeaveIds = syncedLeaveIds,
        syncedDeletedLeaveIds = syncedDeletedLeaveIds
      )
    }

    val totalSynced = syncedAssignmentIds.size + syncedLeaveIds.size + syncedStaffIds.size
    if (totalSynced > 0) {
      _actionStatus.value = "Synced $totalSynced saved depot record(s) to cloud."
    }
  }

  fun selectDate(date: LocalDate) {
    _selectedDate.value = date
  }

  fun previousDay() {
    _selectedDate.value = _selectedDate.value.minusDays(1)
  }

  fun nextDay() {
    _selectedDate.value = _selectedDate.value.plusDays(1)
  }

  fun postStatusMessage(message: String) {
    _actionStatus.value = message
  }

  fun clearStatusMessage() {
    _actionStatus.value = null
  }

  fun isDutyDateLocked(dutyDate: LocalDate): Boolean {
    val dutyDateStr = dutyDate.toString()
    if (dutyLocksState.value.any { it.dutyDate == dutyDateStr }) return true
    val assignments = (assignmentsState.value as? UiState.Success)?.data ?: return false
    val cycleIds = ShiftSchedulerEngine.buildDutyDaySlots(dutyDate).mapTo(HashSet()) { it.documentId }
    return assignments.any { it.id in cycleIds && it.approvedLocked }
  }

  fun assignStaffToSlot(
    slot: ShiftSlotSpec,
    staff: StaffMember,
    isEmergencyOverride: Boolean,
    overrideReason: String,
    conflictSummary: String
  ) {
    val role = _userRole.value
    val access = currentAccess()
    if (!access.canDirectEditDuties && !access.canDraftDuties) {
      _actionStatus.value = "${role.label} has read-only access to shift duties."
      return
    }

    val slotStartDate = LocalDate.parse(slot.date)
    if (staff.isShunter && slot.roleType != SlotRoleType.SHUNTER) {
      _actionStatus.value = "Shunter staff can only be assigned to Shunter slots (not Shed or Station)."
      return
    }
    if (slot.roleType == SlotRoleType.SHUNTER && !staff.isShunter) {
      _actionStatus.value = "Only staff with Shunter designation can be assigned to Shunter slots."
      return
    }
    if (slot.dutyArea == DutyArea.STATION_MED &&
      (slot.shiftType != ShiftType.SHIFT_22_06 || !slotStartDate.isMedDutyActive())
    ) {
      _actionStatus.value = "Medchal (MED) duty operates only from Monday night to Thursday night (22/06)."
      return
    }

    val dutyDate = slot.shiftType.dutyDateForStartDate(slotStartDate)
    val dutyDateStr = dutyDate.toString()

    val activeLeaves = (leavesState.value as? UiState.Success)?.data ?: emptyList()
    if (activeLeaves.any { it.staffId == staff.id && it.isBlockingDate(dutyDateStr) }) {
      _actionStatus.value = "${staff.name} is on approved leave for duty date $dutyDateStr and cannot be assigned."
      return
    }

    if (access.canDraftDuties && isDutyDateLocked(dutyDate)) {
      _actionStatus.value = "Duties for $dutyDateStr are approved & locked by Supervisor."
      return
    }

    val baseEntries = currentWorkingDraftForDutyDate(dutyDate)
      .filterNot { it.slotId == slot.documentId }
    val newEntry = DraftSlotEntry(
      slotId = slot.documentId,
      date = slot.date,
      shiftType = slot.shiftType.name,
      dutyArea = slot.dutyArea.name,
      roleType = slot.roleType.name,
      slotIndex = slot.slotIndex.toLong(),
      staffId = staff.id,
      staffName = staff.name,
      isEmergencyOverride = isEmergencyOverride,
      overrideReason = if (isEmergencyOverride) overrideReason.trim() else ""
    )
    val updatedDrafts = _stagedDraftsByDate.value + (dutyDateStr to (baseEntries + newEntry))
    val updatedOverrides = if (isEmergencyOverride && access.canDirectEditDuties) {
      val overrideLog = EmergencyOverrideLog(
        userId = depotId,
        date = slot.date,
        shiftType = slot.shiftType.name,
        dutyArea = slot.dutyArea.name,
        staffId = staff.id,
        staffName = staff.name,
        conflictSummary = conflictSummary,
        reason = overrideReason.trim().ifBlank { "Emergency operational requirement" }
      )
      val existingLogs = _stagedOverridesByDate.value[dutyDateStr].orEmpty()
        .filterNot { it.date == slot.date && it.shiftType == slot.shiftType.name && it.staffId == staff.id }
      _stagedOverridesByDate.value + (dutyDateStr to (existingLogs + overrideLog))
    } else {
      _stagedOverridesByDate.value
    }
    _recentlySavedShiftDates.value = _recentlySavedShiftDates.value - dutyDateStr
    _vacatedLeaveSlotsBySlotId.value = _vacatedLeaveSlotsBySlotId.value - slot.documentId
    updateStagedState(drafts = updatedDrafts, overrides = updatedOverrides)

    _actionStatus.value = if (access.canDraftDuties) {
      "Staged ${staff.name} in ${slot.label}. Tap Send for Approval once all staff are accounted for."
    } else if (isEmergencyOverride) {
      "Staged emergency override for ${staff.name} (${slot.shiftType.code}). Tap Save Shifts to publish."
    } else {
      "Staged ${staff.name} in ${slot.label}. Tap Save Shifts to publish to Duties."
    }
  }

  fun clearSlot(slotId: String) {
    val role = _userRole.value
    val access = currentAccess()
    if (!access.canDirectEditDuties && !access.canDraftDuties) {
      _actionStatus.value = "${role.label} cannot alter shift duties."
      return
    }

    val dutyDate = _selectedDate.value
    val dutyDateStr = dutyDate.toString()
    if (access.canDraftDuties && isDutyDateLocked(dutyDate)) {
      _actionStatus.value = "Duties for $dutyDateStr are approved & locked by Supervisor."
      return
    }
    val updated = currentWorkingDraftForDutyDate(dutyDate)
      .filterNot { it.slotId == slotId }
    _recentlySavedShiftDates.value = _recentlySavedShiftDates.value - dutyDateStr
    updateStagedState(drafts = _stagedDraftsByDate.value + (dutyDateStr to updated))
    _actionStatus.value = if (access.canDraftDuties) {
      "Removed slot from draft. Tap Send for Approval to submit."
    } else {
      "Removed slot from draft. Tap Save Shifts to publish."
    }
  }

  fun autoAssignSelectedDay(overwriteExisting: Boolean = false) {
    val role = _userRole.value
    val access = currentAccess()
    if (access.canDraftDuties || access.canDirectEditDuties) {
      autoStageDutyDayDraft(_selectedDate.value, overwriteExisting, isApprovalWorkflow = access.canDraftDuties)
    } else {
      _actionStatus.value = "${role.label} cannot assign shift duties."
    }
  }

  fun autoAssignCurrentWeek(overwriteExisting: Boolean = false) {
    if (!currentAccess().canDirectEditDuties) {
      _actionStatus.value = "Full Control on Shifts is required for full-week direct scheduling."
      return
    }
    val start = _selectedDate.value.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val dates = (0L..6L).map { start.plusDays(it) }
    autoAssignDutyDates(dates, overwriteExisting, "week")
  }

  fun autoAssignTomorrowsDuties(baseToday: LocalDate) {
    if (!currentAccess().canDirectEditDuties) {
      _actionStatus.value = "Full Control on Shifts is required to publish Tomorrow's Duties."
      return
    }
    val tomorrowDutyDate = baseToday.plusDays(1)
    autoAssignDutyDates(listOf(tomorrowDutyDate), overwriteExisting = false, scopeLabel = "Today 22/06 & Tomorrow")
  }

  fun copySelectedDayFromLastWeek() {
    val role = _userRole.value
    val access = currentAccess()
    if (access.canDraftDuties || access.canDirectEditDuties) {
      copyStageDutyDayFromLastWeek(_selectedDate.value, isApprovalWorkflow = access.canDraftDuties)
    } else {
      _actionStatus.value = "${role.label} cannot copy shift duties."
    }
  }

  fun copyCurrentWeekFromLastWeek() {
    if (!currentAccess().canDirectEditDuties) {
      _actionStatus.value = "Full Control on Shifts is required to copy full-week shifts."
      return
    }
    val start = _selectedDate.value.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
    val dates = (0L..6L).map { start.plusDays(it) }
    copyDutyDatesFromLastWeek(dates, scopeLabel = "week ($start to ${start.plusDays(6)})")
  }

  fun copyTomorrowsDutiesFromLastWeek(baseToday: LocalDate) {
    if (!currentAccess().canDirectEditDuties) {
      _actionStatus.value = "Full Control on Shifts is required to copy Tomorrow's Duties."
      return
    }
    val tomorrowDutyDate = baseToday.plusDays(1)
    copyDutyDatesFromLastWeek(listOf(tomorrowDutyDate), scopeLabel = "Today 22/06 & Tomorrow")
  }

  fun copySelectedDayFromReferenceWeek() {
    val role = _userRole.value
    val access = currentAccess()
    if (access.canDraftDuties || access.canDirectEditDuties) {
      copyStageDutyDayFromReferenceWeek(_selectedDate.value, isApprovalWorkflow = access.canDraftDuties)
    } else {
      _actionStatus.value = "${role.label} cannot copy shift duties."
    }
  }

  fun copyWeekFromReferenceWeek(
    weekStartSunday: LocalDate = _selectedDate.value.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)),
    overwriteExisting: Boolean = false
  ) {
    if (!currentAccess().canDirectEditDuties) {
      _actionStatus.value = "Full Control on Shifts is required to copy Reference Week to Weekly Calendar."
      return
    }
    val staff = (staffState.value as? UiState.Success)?.data ?: return
    val assignments = (assignmentsState.value as? UiState.Success)?.data ?: emptyList()
    val leaves = (leavesState.value as? UiState.Success)?.data ?: emptyList()
    val referenceDays = referenceWeekState.value
    if (referenceDays.all { it.slots.isEmpty() }) {
      _actionStatus.value = "Reference Week is empty. Fill from Daily Shifts or assign Reference Week slots first."
      return
    }
    val sundayStart = weekStartSunday.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
    val dates = (0L..6L).map { sundayStart.plusDays(it) }
    val scopeLabel = "week ($sundayStart to ${sundayStart.plusDays(6)})"

    viewModelScope.launch {
      _isBusy.value = true
      try {
        val copyResult = withContext(Dispatchers.Default) {
          ShiftSchedulerEngine.copyAssignmentsFromReferenceWeek(
            userId = depotId,
            targetDates = dates,
            isCalendarWeekMode = true,
            staffList = staff,
            existingAssignments = assignments,
            referenceDays = referenceDays,
            leaves = leaves,
            overwriteExisting = overwriteExisting
          )
        }
        val copied = copyResult.assignments.map {
          it.copy(approvedLocked = true, approvedByName = _actorName.value)
        }
        val vacatedList = copyResult.vacatedDueToLeave
        val updatedVacatedMap = _vacatedLeaveSlotsBySlotId.value.toMutableMap()
        copied.forEach { updatedVacatedMap.remove(it.id) }
        vacatedList.forEach { updatedVacatedMap[it.slotId] = it }
        _vacatedLeaveSlotsBySlotId.value = updatedVacatedMap
        if (vacatedList.isNotEmpty()) {
          _copyVacatedSummaryNotice.value = vacatedList
        }

        if (copyResult.sourceFoundCount == 0 && copyResult.slotIdsToVacate.isEmpty()) {
          _actionStatus.value = "No Reference Week slots available to copy for $scopeLabel."
        } else if (copied.isEmpty() && copyResult.slotIdsToVacate.isEmpty()) {
          val reasons = buildList {
            if (vacatedList.isNotEmpty()) add("${vacatedList.size} vacated on leave")
            if (copyResult.skippedAlreadyFilledCount > 0) add("${copyResult.skippedAlreadyFilledCount} already filled")
            if (copyResult.skippedDuplicateStaffCount > 0) add("${copyResult.skippedDuplicateStaffCount} already assigned")
          }.joinToString(", ")
          _actionStatus.value = if (reasons.isNotBlank()) {
            "No new slots copied from Reference Week ($reasons)."
          } else {
            "All eligible slots for $scopeLabel are already filled."
          }
        } else {
          val existingIds = assignments.map { it.id }.toSet()
          withContext(NonCancellable) {
            if (copyResult.slotIdsToVacate.isNotEmpty()) {
              repository.batchClearAssignments(copyResult.slotIdsToVacate)
            }
            if (copied.isNotEmpty()) {
              repository.batchSaveAssignments(copied, existingIds)
            }
          }
          val affectedDutyDates = buildSet {
            dates.forEach { d ->
              add(d.toString())
              add(d.plusDays(1).toString())
            }
          }
          updateStagedState(
            drafts = _stagedDraftsByDate.value - affectedDutyDates,
            overrides = _stagedOverridesByDate.value - affectedDutyDates
          )
          _recentlySavedShiftDates.value = _recentlySavedShiftDates.value + dates.map { it.toString() }
          val leaveNote = if (vacatedList.isNotEmpty()) {
            " · ${vacatedList.size} slot(s) vacated (on leave)"
          } else ""
          _actionStatus.value = "Copied ${copied.size} shift slot(s) from Reference Week to $scopeLabel$leaveNote."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Copy from Reference Week failed", e)
        _actionStatus.value = "Copy from Reference Week error: ${e.localizedMessage ?: "Failed"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  private fun copyStageDutyDayFromReferenceWeek(
    dutyDate: LocalDate,
    isApprovalWorkflow: Boolean
  ) {
    val dutyDateStr = dutyDate.toString()
    if (isApprovalWorkflow && isDutyDateLocked(dutyDate)) {
      _actionStatus.value = "Duties for $dutyDateStr are approved & locked by Supervisor."
      return
    }
    val staff = (staffState.value as? UiState.Success)?.data ?: return
    val publishedAssignments = (assignmentsState.value as? UiState.Success)?.data ?: emptyList()
    val leaves = (leavesState.value as? UiState.Success)?.data ?: emptyList()
    val referenceDays = referenceWeekState.value
    if (referenceDays.all { it.slots.isEmpty() }) {
      _actionStatus.value = "Reference Week is empty. Fill Reference Week first."
      return
    }

    val cycleIds = ShiftSchedulerEngine.buildDutyDaySlots(dutyDate).mapTo(HashSet()) { it.documentId }
    val currentDraftAsAssignments = currentWorkingDraftForDutyDate(dutyDate).map {
      it.toAssignment(depotId, "").copy(approvedLocked = false)
    }
    val mergedBaseline = publishedAssignments.filterNot { it.id in cycleIds } + currentDraftAsAssignments

    viewModelScope.launch {
      _isBusy.value = true
      try {
        val copyResult = withContext(Dispatchers.Default) {
          ShiftSchedulerEngine.copyAssignmentsFromReferenceWeek(
            userId = depotId,
            targetDates = listOf(dutyDate),
            isCalendarWeekMode = false,
            staffList = staff,
            existingAssignments = mergedBaseline,
            referenceDays = referenceDays,
            leaves = leaves,
            overwriteExisting = false
          )
        }
        val vacatedList = copyResult.vacatedDueToLeave
        val updatedVacatedMap = _vacatedLeaveSlotsBySlotId.value.toMutableMap()
        copyResult.assignments.forEach { updatedVacatedMap.remove(it.id) }
        vacatedList.forEach { updatedVacatedMap[it.slotId] = it }
        _vacatedLeaveSlotsBySlotId.value = updatedVacatedMap
        if (vacatedList.isNotEmpty()) {
          _copyVacatedSummaryNotice.value = vacatedList
        }

        val actionHint = if (isApprovalWorkflow) {
          "Tap Send for Approval to submit to Supervisor."
        } else {
          "Tap Save Shifts to publish to Duties."
        }
        val hasDraftChanges = copyResult.assignments.isNotEmpty() || copyResult.slotIdsToVacate.isNotEmpty()
        if (copyResult.sourceFoundCount == 0 && copyResult.slotIdsToVacate.isEmpty()) {
          _actionStatus.value = "No matching Reference Week slots found for $dutyDateStr cycle."
        } else if (!hasDraftChanges) {
          val reasons = buildList {
            if (vacatedList.isNotEmpty()) add("${vacatedList.size} vacated on leave")
            if (copyResult.skippedAlreadyFilledCount > 0) add("${copyResult.skippedAlreadyFilledCount} already filled")
            if (copyResult.skippedDuplicateStaffCount > 0) add("${copyResult.skippedDuplicateStaffCount} already assigned")
          }.joinToString(", ")
          _actionStatus.value = if (reasons.isNotBlank()) {
            "No new slots copied from Reference Week ($reasons)."
          } else {
            "All slots for $dutyDateStr are already filled."
          }
        } else {
          val baseEntries = currentWorkingDraftForDutyDate(dutyDate)
          val vacateSet = copyResult.slotIdsToVacate.toSet()
          val combinedBySlot = LinkedHashMap<String, DraftSlotEntry>()
          baseEntries.forEach { entry ->
            if (entry.slotId !in vacateSet) {
              combinedBySlot[entry.slotId] = entry
            }
          }
          copyResult.assignments.forEach { a ->
            combinedBySlot[a.id] = DraftSlotEntry(
              slotId = a.id,
              date = a.date,
              shiftType = a.shiftType,
              dutyArea = a.dutyArea,
              roleType = a.roleType,
              slotIndex = a.slotIndex,
              staffId = a.staffId,
              staffName = a.staffName,
              isEmergencyOverride = false,
              overrideReason = ""
            )
          }
          _recentlySavedShiftDates.value = _recentlySavedShiftDates.value - dutyDateStr
          updateStagedState(drafts = _stagedDraftsByDate.value + (dutyDateStr to combinedBySlot.values.toList()))
          val leaveNote = if (vacatedList.isNotEmpty()) {
            " · ${vacatedList.size} slot(s) vacated (on leave)"
          } else ""
          _actionStatus.value = "Copied ${copyResult.assignments.size} slot(s) from Reference Week for $dutyDateStr$leaveNote. $actionHint"
        }
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun fillReferenceWeekDayFromDaily(dutyDate: LocalDate = _selectedDate.value) {
    if (!currentAccess().canDirectEditDuties) {
      _actionStatus.value = "Full Control on Shifts is required to update Reference Week."
      return
    }
    val workingEntries = currentWorkingDraftForDutyDate(dutyDate)
    if (workingEntries.isEmpty()) {
      _actionStatus.value = "No daily shift assignments found for $dutyDate to copy into Reference Week."
      return
    }
    val nightDate = dutyDate.minusDays(1)
    val nightDayOfWeek = nightDate.dayOfWeek
    val dayOfWeek = dutyDate.dayOfWeek
    val staffById = ((staffState.value as? UiState.Success)?.data ?: emptyList()).associateBy { it.id }
    val existingRefByDay = referenceWeekState.value.associateBy { it.dayOfWeekEnum }

    val incomingNightSlots = workingEntries
      .filter { it.shiftTypeEnum == ShiftType.SHIFT_22_06 }
      .filter { !(it.dutyAreaEnum == DutyArea.STATION_MED && !nightDayOfWeek.isMedDutyActive()) }
      .map { entry ->
        ReferenceSlotEntry(
          slotId = "${nightDayOfWeek.name}_${ShiftType.SHIFT_22_06.name}_${entry.dutyAreaEnum.name}_${entry.slotIndex}",
          dayOfWeek = nightDayOfWeek.name,
          shiftType = ShiftType.SHIFT_22_06.name,
          dutyArea = entry.dutyAreaEnum.name,
          roleType = entry.roleTypeEnum.name,
          slotIndex = entry.slotIndex,
          staffId = entry.staffId,
          staffName = staffById[entry.staffId]?.name ?: entry.staffName
        )
      }

    val incomingDaytimeSlots = workingEntries
      .filter { it.shiftTypeEnum != ShiftType.SHIFT_22_06 }
      .map { entry ->
        ReferenceSlotEntry(
          slotId = "${dayOfWeek.name}_${entry.shiftTypeEnum.name}_${entry.dutyAreaEnum.name}_${entry.slotIndex}",
          dayOfWeek = dayOfWeek.name,
          shiftType = entry.shiftTypeEnum.name,
          dutyArea = entry.dutyAreaEnum.name,
          roleType = entry.roleTypeEnum.name,
          slotIndex = entry.slotIndex,
          staffId = entry.staffId,
          staffName = staffById[entry.staffId]?.name ?: entry.staffName
        )
      }

    val updatedDays = mutableListOf<ReferenceWeekDay>()
    if (nightDayOfWeek == dayOfWeek) {
      updatedDays += ReferenceWeekDay(
        id = dayOfWeek.name,
        depotId = depotId,
        dayOfWeek = dayOfWeek.name,
        slots = incomingNightSlots + incomingDaytimeSlots
      )
    } else {
      val prevNightOtherSlots = existingRefByDay[nightDayOfWeek]?.slots.orEmpty()
        .filter { it.shiftTypeEnum != ShiftType.SHIFT_22_06 }
      updatedDays += ReferenceWeekDay(
        id = nightDayOfWeek.name,
        depotId = depotId,
        dayOfWeek = nightDayOfWeek.name,
        slots = prevNightOtherSlots + incomingNightSlots
      )
      val prevDayNightSlots = existingRefByDay[dayOfWeek]?.slots.orEmpty()
        .filter { it.shiftTypeEnum == ShiftType.SHIFT_22_06 }
      updatedDays += ReferenceWeekDay(
        id = dayOfWeek.name,
        depotId = depotId,
        dayOfWeek = dayOfWeek.name,
        slots = prevDayNightSlots + incomingDaytimeSlots
      )
    }

    val existingIds = existingRefByDay.keys.mapTo(HashSet()) { it.name }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.saveReferenceWeekDays(
            days = updatedDays,
            existingIds = existingIds,
            updatedByUid = _actorUid.value,
            updatedByName = _actorName.value
          )
        }
        val totalUpdated = incomingNightSlots.size + incomingDaytimeSlots.size
        _actionStatus.value = "Filled Reference Week (${nightDayOfWeek.name.take(3)} 22/06 + ${dayOfWeek.name.take(3)} Day) with $totalUpdated slot(s) from $dutyDate."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Fill reference week day failed", e)
        _actionStatus.value = "Failed to fill Reference Week: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun fillReferenceWeekFullFromDaily(
    weekStartSunday: LocalDate = _selectedDate.value.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
  ) {
    if (!currentAccess().canDirectEditDuties) {
      _actionStatus.value = "Full Control on Shifts is required to update Reference Week."
      return
    }
    val published = (assignmentsState.value as? UiState.Success)?.data ?: emptyList()
    val sundayStart = weekStartSunday.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
    val weekDates = (0L..6L).map { sundayStart.plusDays(it) }
    val weekDateStrs = weekDates.mapTo(HashSet()) { it.toString() }

    // Merge published assignments with any unsaved staged daily drafts covering those dates
    val workingBySlotId = LinkedHashMap<String, ShiftSlotAssignment>()
    published.filter { it.date in weekDateStrs }.forEach { workingBySlotId[it.id] = it }
    val cycleOverlayDates = buildList {
      addAll(weekDates)
      add(sundayStart.plusDays(7))
    }
    cycleOverlayDates.forEach { dutyDate ->
      val staged = _stagedDraftsByDate.value[dutyDate.toString()] ?: return@forEach
      val cycleIds = ShiftSchedulerEngine.buildDutyDaySlots(dutyDate).mapTo(HashSet()) { it.documentId }
      cycleIds.forEach { id ->
        if (published.none { it.id == id } || staged.any { it.slotId == id }) {
          workingBySlotId.remove(id)
        }
      }
      staged.filter { it.date in weekDateStrs }.forEach { entry ->
        workingBySlotId[entry.slotId] = entry.toAssignment(depotId, _actorName.value)
      }
    }

    val staffById = ((staffState.value as? UiState.Success)?.data ?: emptyList()).associateBy { it.id }
    val existingIds = referenceWeekState.value.mapTo(HashSet()) { it.dayOfWeekEnum.name }

    val updatedDays = weekDates.map { calDate ->
      val dayOfWeek = calDate.dayOfWeek
      val calDateStr = calDate.toString()
      val daySlots = workingBySlotId.values
        .filter { it.date == calDateStr }
        .filter { !(it.dutyAreaEnum == DutyArea.STATION_MED && (it.shiftTypeEnum != ShiftType.SHIFT_22_06 || !dayOfWeek.isMedDutyActive())) }
        .sortedWith(compareBy({ it.shiftTypeEnum.ordinal }, { it.dutyAreaEnum.ordinal }, { it.slotIndex }))
        .map { a ->
          ReferenceSlotEntry(
            slotId = "${dayOfWeek.name}_${a.shiftTypeEnum.name}_${a.dutyAreaEnum.name}_${a.slotIndex}",
            dayOfWeek = dayOfWeek.name,
            shiftType = a.shiftTypeEnum.name,
            dutyArea = a.dutyAreaEnum.name,
            roleType = a.roleTypeEnum.name,
            slotIndex = a.slotIndex,
            staffId = a.staffId,
            staffName = staffById[a.staffId]?.name ?: a.staffName
          )
        }
      ReferenceWeekDay(
        id = dayOfWeek.name,
        depotId = depotId,
        dayOfWeek = dayOfWeek.name,
        slots = daySlots
      )
    }

    val totalSlots = updatedDays.sumOf { it.slots.size }
    if (totalSlots == 0) {
      _actionStatus.value = "No daily shift assignments found in week ($sundayStart to ${sundayStart.plusDays(6)}) to fill Reference Week."
      return
    }

    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.saveReferenceWeekDays(
            days = updatedDays,
            existingIds = existingIds,
            updatedByUid = _actorUid.value,
            updatedByName = _actorName.value
          )
        }
        _actionStatus.value = "Filled Reference Week (Sun–Sat) with $totalSlots slot(s) from $sundayStart."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Fill full reference week failed", e)
        _actionStatus.value = "Failed to fill Reference Week: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun assignStaffToReferenceSlot(slot: ReferenceSlotSpec, staff: StaffMember) {
    if (!currentAccess().canDirectEditDuties) {
      _actionStatus.value = "Full Control on Shifts is required to edit Reference Week."
      return
    }
    if (staff.isShunter && slot.roleType != SlotRoleType.SHUNTER) {
      _actionStatus.value = "Shunter staff can only be assigned to Shunter slots."
      return
    }
    if (slot.roleType == SlotRoleType.SHUNTER && !staff.isShunter) {
      _actionStatus.value = "Only staff with Shunter designation can be assigned to Shunter slots."
      return
    }
    if (slot.dutyArea == DutyArea.STATION_MED &&
      (slot.shiftType != ShiftType.SHIFT_22_06 || !slot.dayOfWeek.isMedDutyActive())
    ) {
      _actionStatus.value = "Medchal (MED) duty operates only from Monday night to Thursday night (22/06)."
      return
    }

    val existingDays = referenceWeekState.value
    val existingIds = existingDays.mapTo(HashSet()) { it.dayOfWeekEnum.name }
    val currentDay = existingDays.firstOrNull { it.dayOfWeekEnum == slot.dayOfWeek }
      ?: ReferenceWeekDay(id = slot.dayOfWeek.name, depotId = depotId, dayOfWeek = slot.dayOfWeek.name)
    val newEntry = ReferenceSlotEntry(
      slotId = slot.slotId,
      dayOfWeek = slot.dayOfWeek.name,
      shiftType = slot.shiftType.name,
      dutyArea = slot.dutyArea.name,
      roleType = slot.roleType.name,
      slotIndex = slot.slotIndex.toLong(),
      staffId = staff.id,
      staffName = staff.name
    )
    val updatedDay = currentDay.copy(
      slots = currentDay.slots.filterNot { it.slotId == slot.slotId } + newEntry
    )

    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.saveReferenceWeekDays(
            days = listOf(updatedDay),
            existingIds = existingIds,
            updatedByUid = _actorUid.value,
            updatedByName = _actorName.value
          )
        }
        _actionStatus.value = "Updated Reference Week: ${staff.name} in ${slot.dayOfWeek.name.take(3)} ${slot.label}."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Assign reference slot failed", e)
        _actionStatus.value = "Failed to save Reference Week slot: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun clearReferenceSlot(dayOfWeek: DayOfWeek, slotId: String) {
    if (!currentAccess().canDirectEditDuties) {
      _actionStatus.value = "Full Control on Shifts is required to edit Reference Week."
      return
    }
    val existingDays = referenceWeekState.value
    val currentDay = existingDays.firstOrNull { it.dayOfWeekEnum == dayOfWeek } ?: return
    val existingIds = existingDays.mapTo(HashSet()) { it.dayOfWeekEnum.name }
    val updatedDay = currentDay.copy(
      slots = currentDay.slots.filterNot { it.slotId == slotId }
    )
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.saveReferenceWeekDays(
            days = listOf(updatedDay),
            existingIds = existingIds,
            updatedByUid = _actorUid.value,
            updatedByName = _actorName.value
          )
        }
        _actionStatus.value = "Cleared Reference Week slot for ${dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }}."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Clear reference slot failed", e)
        _actionStatus.value = "Failed to clear Reference Week slot: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun clearReferenceWeekday(dayOfWeek: DayOfWeek) {
    if (!currentAccess().canDirectEditDuties) {
      _actionStatus.value = "Full Control on Shifts is required to clear Reference Week."
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.clearReferenceWeekDays(listOf(dayOfWeek.name))
        }
        _actionStatus.value = "Cleared Reference Week duties for ${dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }}."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Clear reference weekday failed", e)
        _actionStatus.value = "Failed to clear weekday: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun clearAllReferenceWeek() {
    if (!currentAccess().canDirectEditDuties) {
      _actionStatus.value = "Full Control on Shifts is required to clear Reference Week."
      return
    }
    val existingIds = referenceWeekState.value.map { it.dayOfWeekEnum.name }
    if (existingIds.isEmpty()) return
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.clearReferenceWeekDays(existingIds)
        }
        _actionStatus.value = "Cleared entire Reference Week sheet."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Clear all reference week failed", e)
        _actionStatus.value = "Failed to clear Reference Week: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  private fun copyStageDutyDayFromLastWeek(
    dutyDate: LocalDate,
    isApprovalWorkflow: Boolean
  ) {
    val dutyDateStr = dutyDate.toString()
    val sourceDateStr = dutyDate.minusDays(7).toString()
    if (isApprovalWorkflow && isDutyDateLocked(dutyDate)) {
      _actionStatus.value = "Duties for $dutyDateStr are approved & locked by Supervisor."
      return
    }
    val staff = (staffState.value as? UiState.Success)?.data ?: return
    val publishedAssignments = (assignmentsState.value as? UiState.Success)?.data ?: emptyList()
    val leaves = (leavesState.value as? UiState.Success)?.data ?: emptyList()

    val cycleIds = ShiftSchedulerEngine.buildDutyDaySlots(dutyDate).mapTo(HashSet()) { it.documentId }
    val currentDraftAsAssignments = currentWorkingDraftForDutyDate(dutyDate).map {
      it.toAssignment(depotId, "").copy(approvedLocked = false)
    }
    val mergedBaseline = publishedAssignments.filterNot { it.id in cycleIds } + currentDraftAsAssignments

    viewModelScope.launch {
      _isBusy.value = true
      try {
        val copyResult = withContext(Dispatchers.Default) {
          ShiftSchedulerEngine.copyAssignmentsFromLastWeek(
            userId = depotId,
            dutyDates = listOf(dutyDate),
            staffList = staff,
            existingAssignments = mergedBaseline,
            leaves = leaves,
            overwriteExisting = false
          )
        }
        val vacatedList = copyResult.vacatedDueToLeave
        val updatedVacatedMap = _vacatedLeaveSlotsBySlotId.value.toMutableMap()
        // Clear stale vacated flags for slots that now got filled
        copyResult.assignments.forEach { updatedVacatedMap.remove(it.id) }
        vacatedList.forEach { updatedVacatedMap[it.slotId] = it }
        _vacatedLeaveSlotsBySlotId.value = updatedVacatedMap
        if (vacatedList.isNotEmpty()) {
          _copyVacatedSummaryNotice.value = vacatedList
        }

        val actionHint = if (isApprovalWorkflow) {
          "Tap Send for Approval to submit to Supervisor."
        } else {
          "Tap Save Shifts to publish to Duties."
        }
        val hasDraftChanges = copyResult.assignments.isNotEmpty() || copyResult.slotIdsToVacate.isNotEmpty()
        if (copyResult.sourceFoundCount == 0 && copyResult.slotIdsToVacate.isEmpty()) {
          _actionStatus.value = "No saved shifts found for last week ($sourceDateStr) to copy."
        } else if (!hasDraftChanges) {
          val reasons = buildList {
            if (vacatedList.isNotEmpty()) add("${vacatedList.size} vacated on leave")
            if (copyResult.skippedAlreadyFilledCount > 0) add("${copyResult.skippedAlreadyFilledCount} already filled")
            if (copyResult.skippedDuplicateStaffCount > 0) add("${copyResult.skippedDuplicateStaffCount} already assigned")
          }.joinToString(", ")
          _actionStatus.value = if (reasons.isNotBlank()) {
            "No new slots copied from $sourceDateStr ($reasons)."
          } else {
            "All slots from $sourceDateStr are already filled."
          }
        } else {
          val baseEntries = currentWorkingDraftForDutyDate(dutyDate)
          val vacateSet = copyResult.slotIdsToVacate.toSet()
          val combinedBySlot = LinkedHashMap<String, DraftSlotEntry>()
          baseEntries.forEach { entry ->
            if (entry.slotId !in vacateSet) {
              combinedBySlot[entry.slotId] = entry
            }
          }
          copyResult.assignments.forEach { a ->
            combinedBySlot[a.id] = DraftSlotEntry(
              slotId = a.id,
              date = a.date,
              shiftType = a.shiftType,
              dutyArea = a.dutyArea,
              roleType = a.roleType,
              slotIndex = a.slotIndex,
              staffId = a.staffId,
              staffName = a.staffName,
              isEmergencyOverride = false,
              overrideReason = ""
            )
          }
          _recentlySavedShiftDates.value = _recentlySavedShiftDates.value - dutyDateStr
          updateStagedState(drafts = _stagedDraftsByDate.value + (dutyDateStr to combinedBySlot.values.toList()))
          val leaveNote = if (vacatedList.isNotEmpty()) {
            " · ${vacatedList.size} slot(s) vacated (on leave)"
          } else ""
          _actionStatus.value = "Copied ${copyResult.assignments.size} slot(s) from last week ($sourceDateStr)$leaveNote. $actionHint"
        }
      } finally {
        _isBusy.value = false
      }
    }
  }

  private fun copyDutyDatesFromLastWeek(dutyDates: List<LocalDate>, scopeLabel: String) {
    if (!currentAccess().canDirectEditDuties) {
      _actionStatus.value = "Full Control on Shifts is required to save shift duties directly."
      return
    }
    val staff = (staffState.value as? UiState.Success)?.data ?: return
    val assignments = (assignmentsState.value as? UiState.Success)?.data ?: emptyList()
    val leaves = (leavesState.value as? UiState.Success)?.data ?: emptyList()

    viewModelScope.launch {
      _isBusy.value = true
      try {
        val copyResult = withContext(Dispatchers.Default) {
          ShiftSchedulerEngine.copyAssignmentsFromLastWeek(
            userId = depotId,
            dutyDates = dutyDates,
            staffList = staff,
            existingAssignments = assignments,
            leaves = leaves,
            overwriteExisting = false
          )
        }
        val copied = copyResult.assignments.map {
          it.copy(approvedLocked = true, approvedByName = _actorName.value)
        }
        val vacatedList = copyResult.vacatedDueToLeave
        val updatedVacatedMap = _vacatedLeaveSlotsBySlotId.value.toMutableMap()
        copied.forEach { updatedVacatedMap.remove(it.id) }
        vacatedList.forEach { updatedVacatedMap[it.slotId] = it }
        _vacatedLeaveSlotsBySlotId.value = updatedVacatedMap
        if (vacatedList.isNotEmpty()) {
          _copyVacatedSummaryNotice.value = vacatedList
        }

        if (copyResult.sourceFoundCount == 0 && copyResult.slotIdsToVacate.isEmpty()) {
          _actionStatus.value = "No saved shifts found in last week to copy for $scopeLabel."
        } else if (copied.isEmpty() && copyResult.slotIdsToVacate.isEmpty()) {
          val reasons = buildList {
            if (vacatedList.isNotEmpty()) add("${vacatedList.size} vacated on leave")
            if (copyResult.skippedAlreadyFilledCount > 0) add("${copyResult.skippedAlreadyFilledCount} already filled")
          }.joinToString(", ")
          _actionStatus.value = if (reasons.isNotBlank()) {
            "No new slots copied from last week ($reasons)."
          } else {
            "All eligible slots for $scopeLabel are already filled."
          }
        } else {
          val existingIds = assignments.map { it.id }.toSet()
          withContext(NonCancellable) {
            if (copyResult.slotIdsToVacate.isNotEmpty()) {
              repository.batchClearAssignments(copyResult.slotIdsToVacate)
            }
            if (copied.isNotEmpty()) {
              repository.batchSaveAssignments(copied, existingIds)
            }
          }
          val savedDateKeys = dutyDates.mapTo(HashSet()) { it.toString() }
          updateStagedState(
            drafts = _stagedDraftsByDate.value - savedDateKeys,
            overrides = _stagedOverridesByDate.value - savedDateKeys
          )
          _recentlySavedShiftDates.value = _recentlySavedShiftDates.value + savedDateKeys
          val leaveNote = if (vacatedList.isNotEmpty()) {
            " · ${vacatedList.size} slot(s) vacated (on leave)"
          } else ""
          _actionStatus.value = "Copied ${copied.size} shift slot(s) from last week for $scopeLabel$leaveNote."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Copy from last week failed", e)
        _actionStatus.value = "Copy from last week error: ${e.localizedMessage ?: "Failed"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  private fun autoStageDutyDayDraft(
    dutyDate: LocalDate,
    overwriteExisting: Boolean,
    isApprovalWorkflow: Boolean
  ) {
    val dutyDateStr = dutyDate.toString()
    if (isApprovalWorkflow && isDutyDateLocked(dutyDate)) {
      _actionStatus.value = "Duties for $dutyDateStr are approved & locked by Supervisor."
      return
    }
    val staff = (staffState.value as? UiState.Success)?.data ?: return
    val publishedAssignments = (assignmentsState.value as? UiState.Success)?.data ?: emptyList()
    val leaves = (leavesState.value as? UiState.Success)?.data ?: emptyList()

    val cycleIds = ShiftSchedulerEngine.buildDutyDaySlots(dutyDate).mapTo(HashSet()) { it.documentId }
    val currentDraftAsAssignments = currentWorkingDraftForDutyDate(dutyDate).map {
      it.toAssignment(depotId, "").copy(approvedLocked = false)
    }
    val mergedBaseline = publishedAssignments.filterNot { it.id in cycleIds } + currentDraftAsAssignments

    viewModelScope.launch {
      _isBusy.value = true
      try {
        val generated = withContext(Dispatchers.Default) {
          ShiftSchedulerEngine.generateAssignmentsForDutyDates(
            userId = depotId,
            dutyDates = listOf(dutyDate),
            staffList = staff,
            existingAssignments = mergedBaseline,
            leaves = leaves,
            overwriteNonOverrides = overwriteExisting
          )
        }
        val baseEntries = if (overwriteExisting) emptyList() else currentWorkingDraftForDutyDate(dutyDate)
        val combinedBySlot = LinkedHashMap<String, DraftSlotEntry>()
        baseEntries.forEach { combinedBySlot[it.slotId] = it }
        generated.forEach { a ->
          combinedBySlot[a.id] = DraftSlotEntry(
            slotId = a.id,
            date = a.date,
            shiftType = a.shiftType,
            dutyArea = a.dutyArea,
            roleType = a.roleType,
            slotIndex = a.slotIndex,
            staffId = a.staffId,
            staffName = a.staffName,
            isEmergencyOverride = a.isEmergencyOverride,
            overrideReason = a.overrideReason
          )
        }
        _recentlySavedShiftDates.value = _recentlySavedShiftDates.value - dutyDateStr
        updateStagedState(drafts = _stagedDraftsByDate.value + (dutyDateStr to combinedBySlot.values.toList()))
        val actionHint = if (isApprovalWorkflow) "Tap Send for Approval to submit to Supervisor." else "Tap Save Shifts to publish to Duties."
        _actionStatus.value = if (generated.isEmpty()) {
          "All eligible slots are filled. $actionHint"
        } else {
          "Staged ${generated.size} shift slots for $dutyDateStr. $actionHint"
        }
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun discardStagedDraft(dutyDate: LocalDate) {
    val dutyDateStr = dutyDate.toString()
    updateStagedState(
      drafts = _stagedDraftsByDate.value - dutyDateStr,
      overrides = _stagedOverridesByDate.value - dutyDateStr
    )
    _actionStatus.value = "Discarded unsaved shift edits for $dutyDateStr."
  }

  fun saveStagedShifts(
    dutyDate: LocalDate,
    unassignedDispositions: Map<String, UnassignedStaffDisposition> = emptyMap()
  ) {
    if (!currentAccess().canDirectEditDuties) {
      _actionStatus.value = "Full Control on Shifts is required to save shift duties directly."
      return
    }
    val staff = (staffState.value as? UiState.Success)?.data ?: return
    val publishedAssignments = (assignmentsState.value as? UiState.Success)?.data ?: emptyList()
    val leaves = (leavesState.value as? UiState.Success)?.data ?: emptyList()
    val dutyDateStr = dutyDate.toString()
    val workingEntries = currentWorkingDraftForDutyDate(dutyDate)
    val workingAssignments = workingEntries.map { it.toAssignment(depotId, _actorName.value) }

    val unassignedCheck = ShiftSchedulerEngine.findUnassignedDutyStaffForDate(
      dutyDate = dutyDate,
      staffList = staff,
      workingAssignments = workingAssignments,
      leaves = leaves
    )
    val missingDispositions = unassignedCheck.unassignedStaff.filter { !unassignedDispositions.containsKey(it.id) }
    if (missingDispositions.isNotEmpty()) {
      _actionStatus.value = "Mark Leave or Rest for all ${missingDispositions.size} unassigned staff before saving."
      return
    }

    val staffById = staff.associateBy { it.id }
    val dispositionEntries = unassignedCheck.unassignedStaff.mapNotNull { member ->
      val disp = unassignedDispositions[member.id] ?: return@mapNotNull null
      UnassignedStaffDispositionEntry(
        staffId = member.id,
        staffName = staffById[member.id]?.name ?: member.name,
        disposition = disp.name
      )
    }

    val cycleIds = ShiftSchedulerEngine.buildDutyDaySlots(dutyDate).mapTo(HashSet()) { it.documentId }
    val existingIds = publishedAssignments.mapTo(HashSet()) { it.id }
    val proposedIds = workingEntries.mapTo(HashSet()) { it.slotId }
    val idsToClear = publishedAssignments
      .filter { it.id in cycleIds && it.id !in proposedIds }
      .map { it.id }
    val pendingOverrides = _stagedOverridesByDate.value[dutyDateStr].orEmpty()

    viewModelScope.launch {
      _isBusy.value = true
      try {
        val (leaveAppliedCount, restAppliedCount) = withContext(NonCancellable) {
          if (idsToClear.isNotEmpty()) {
            repository.batchClearAssignments(idsToClear)
          }
          if (workingAssignments.isNotEmpty()) {
            repository.batchSaveAssignments(workingAssignments, existingIds)
          }
          pendingOverrides.forEach { overrideLog ->
            repository.logEmergencyOverride(overrideLog)
          }
          applyUnassignedStaffDispositions(
            dutyDate = dutyDate,
            staffById = staffById,
            existingLeaves = leaves,
            dispositions = dispositionEntries
          )
        }
        updateStagedState(
          drafts = _stagedDraftsByDate.value - dutyDateStr,
          overrides = _stagedOverridesByDate.value - dutyDateStr
        )
        _recentlySavedShiftDates.value = _recentlySavedShiftDates.value + dutyDateStr
        val notes = buildList {
          if (leaveAppliedCount > 0) add("$leaveAppliedCount marked Leave")
          if (restAppliedCount > 0) add("$restAppliedCount marked Rest")
        }.joinToString(", ")
        val suffix = if (notes.isNotBlank()) " ($notes)" else ""
        _actionStatus.value = "Saved ${workingAssignments.size} shift slots for $dutyDateStr$suffix. Duties updated."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Failed to save staged shifts", e)
        _actionStatus.value = "Failed to save shifts: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun submitStagedDraftForApproval(
    dutyDate: LocalDate,
    unassignedDispositions: Map<String, UnassignedStaffDisposition> = emptyMap()
  ) {
    if (!currentAccess().canDraftDuties) {
      _actionStatus.value = "Current role is not configured for approval-based shift drafts."
      return
    }
    val dutyDateStr = dutyDate.toString()
    if (isDutyDateLocked(dutyDate)) {
      _actionStatus.value = "Duties for $dutyDateStr are already approved and locked."
      return
    }
    val staff = (staffState.value as? UiState.Success)?.data ?: return
    val leaves = (leavesState.value as? UiState.Success)?.data ?: emptyList()

    val proposedSlots = currentWorkingDraftForDutyDate(dutyDate)

    if (proposedSlots.isEmpty()) {
      _actionStatus.value = "Assign shift duties before sending for Supervisor approval."
      return
    }

    val workingAssignments = proposedSlots.map { it.toAssignment(depotId, "").copy(approvedLocked = false) }
    val unassignedCheck = ShiftSchedulerEngine.findUnassignedDutyStaffForDate(
      dutyDate = dutyDate,
      staffList = staff,
      workingAssignments = workingAssignments,
      leaves = leaves
    )
    val missingDispositions = unassignedCheck.unassignedStaff.filter { !unassignedDispositions.containsKey(it.id) }
    if (missingDispositions.isNotEmpty()) {
      _actionStatus.value = "Mark Leave or Rest for all ${missingDispositions.size} unassigned staff before sending for Supervisor approval."
      return
    }

    val staffById = staff.associateBy { it.id }
    val dispositionEntries = unassignedCheck.unassignedStaff.mapNotNull { member ->
      val disp = unassignedDispositions[member.id] ?: return@mapNotNull null
      UnassignedStaffDispositionEntry(
        staffId = member.id,
        staffName = staffById[member.id]?.name ?: member.name,
        disposition = disp.name
      )
    }

    val existingPendingId = dutyDraftsState.value.firstOrNull {
      it.dutyDate == dutyDateStr &&
        it.statusEnum == DutyDraftStatus.PENDING &&
        it.submittedByUid == _actorUid.value
    }?.id.orEmpty()

    val draft = DutyApprovalRequest(
      id = existingPendingId,
      depotId = depotId,
      dutyDate = dutyDateStr,
      status = DutyDraftStatus.PENDING.name,
      submittedByUid = _actorUid.value,
      submittedByName = _actorName.value,
      proposedSlots = proposedSlots,
      unassignedDispositions = dispositionEntries
    )

    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.submitDutyDraft(draft)
        }
        updateStagedState(
          drafts = _stagedDraftsByDate.value - dutyDateStr,
          overrides = _stagedOverridesByDate.value - dutyDateStr
        )
        _actionStatus.value = "Sent $dutyDateStr (${proposedSlots.size} slots) for Supervisor approval. Duties will update after approval."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to send draft: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun approveDutyDraft(draft: DutyApprovalRequest) {
    if (!currentAccess().canApproveDuties) {
      _actionStatus.value = "Full Control on Shifts is required to approve shift duties."
      return
    }
    val dutyDate = runCatching { LocalDate.parse(draft.dutyDate) }.getOrNull() ?: return
    val staff = (staffState.value as? UiState.Success)?.data ?: emptyList()
    val staffById = staff.associateBy { it.id }
    val existingLeaves = (leavesState.value as? UiState.Success)?.data ?: emptyList()
    val allAssignments = (assignmentsState.value as? UiState.Success)?.data ?: emptyList()
    val existingIds = allAssignments.map { it.id }.toSet()
    val cycleIds = ShiftSchedulerEngine.buildDutyDaySlots(dutyDate).mapTo(HashSet()) { it.documentId }
    val cycleAssignmentIdsToClear = allAssignments.filter { it.id in cycleIds }.map { it.id }

    viewModelScope.launch {
      _isBusy.value = true
      try {
        val (leaveAppliedCount, restAppliedCount) = withContext(NonCancellable) {
          repository.approveDutyDraft(
            draft = draft,
            reviewerUid = _actorUid.value,
            reviewerName = _actorName.value,
            cycleAssignmentIdsToClear = cycleAssignmentIdsToClear,
            existingAssignmentIds = existingIds
          )
          applyUnassignedStaffDispositions(
            dutyDate = dutyDate,
            staffById = staffById,
            existingLeaves = existingLeaves,
            dispositions = draft.unassignedDispositions
          )
        }
        updateStagedState(
          drafts = _stagedDraftsByDate.value - draft.dutyDate,
          overrides = _stagedOverridesByDate.value - draft.dutyDate
        )
        _recentlySavedShiftDates.value = _recentlySavedShiftDates.value + draft.dutyDate
        val dispSummary = buildList {
          if (leaveAppliedCount > 0) add("$leaveAppliedCount marked Leave")
          if (restAppliedCount > 0) add("$restAppliedCount marked Rest")
        }.joinToString(", ")
        val suffix = if (dispSummary.isNotBlank()) " ($dispSummary)" else ""
        _actionStatus.value = "Approved & locked ${draft.proposedSlots.size} duties for ${draft.dutyDate}$suffix. Now visible in Duties, Dashboard & Technician apps."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to approve draft: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  private suspend fun applyUnassignedStaffDispositions(
    dutyDate: LocalDate,
    staffById: Map<String, StaffMember>,
    existingLeaves: List<LeaveRecord>,
    dispositions: List<UnassignedStaffDispositionEntry>
  ): Pair<Int, Int> {
    if (dispositions.isEmpty()) return 0 to 0
    val dutyDateStr = dutyDate.toString()
    val restDayForDate = WeeklyRestDay.fromDayOfWeek(dutyDate.dayOfWeek)
    val restUpdates = LinkedHashMap<String, WeeklyRestDay>()
    var leaveCount = 0

    dispositions.forEach { entry ->
      val staffId = entry.staffId.trim()
      if (staffId.isBlank()) return@forEach
      val staffName = staffById[staffId]?.name?.ifBlank { entry.staffName } ?: entry.staffName
      when (entry.dispositionEnum) {
        UnassignedStaffDisposition.LEAVE -> {
          val alreadyCovered = existingLeaves.any { existing ->
            existing.staffId == staffId &&
              existing.statusEnum != LeaveStatus.REJECTED &&
              existing.statusEnum != LeaveStatus.CANCELLED &&
              existing.startDate <= dutyDateStr &&
              existing.endDate >= dutyDateStr
          }
          if (!alreadyCovered) {
            repository.addLeaveRecord(
              LeaveRecord(
                userId = depotId,
                staffId = staffId,
                staffName = staffName.ifBlank { staffId },
                leaveType = LeaveType.CL.name,
                startDate = dutyDateStr,
                endDate = dutyDateStr,
                status = LeaveStatus.APPROVED.name,
                appliedByUid = _actorUid.value,
                appliedByName = _actorName.value,
                reviewedByName = _actorName.value,
                notes = "Marked on Leave during shift save"
              )
            )
            leaveCount++
          }
        }
        UnassignedStaffDisposition.REST -> {
          if (restDayForDate != WeeklyRestDay.NONE && staffById[staffId]?.restDayEnum != restDayForDate) {
            restUpdates[staffId] = restDayForDate
          }
        }
      }
    }

    if (restUpdates.isNotEmpty()) {
      repository.batchUpdateRestDays(restUpdates)
    }
    return leaveCount to restUpdates.size
  }

  fun rejectDutyDraft(draft: DutyApprovalRequest, notes: String = "Returned for revision") {
    if (!currentAccess().canApproveDuties) {
      _actionStatus.value = "Full Control on Shifts is required to reject drafts."
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.rejectDutyDraft(
            draftId = draft.id,
            reviewerUid = _actorUid.value,
            reviewerName = _actorName.value,
            notes = notes.ifBlank { "Returned by Supervisor" }
          )
        }
        _actionStatus.value = "Returned duty draft for ${draft.dutyDate} to ${draft.submittedByName}."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to reject draft: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  private fun currentWorkingDraftForDutyDate(dutyDate: LocalDate): List<DraftSlotEntry> {
    val dutyDateStr = dutyDate.toString()
    _stagedDraftsByDate.value[dutyDateStr]?.let { return it }

    if (currentAccess().canDraftDuties) {
      val pendingDraft = dutyDraftsState.value.firstOrNull {
        it.dutyDate == dutyDateStr && it.statusEnum == DutyDraftStatus.PENDING
      }
      if (pendingDraft != null) return pendingDraft.proposedSlots
    }

    val cycleIds = ShiftSchedulerEngine.buildDutyDaySlots(dutyDate).mapTo(HashSet()) { it.documentId }
    val published = (assignmentsState.value as? UiState.Success)?.data ?: emptyList()
    return published.filter { it.id in cycleIds }.map { a ->
      DraftSlotEntry(
        slotId = a.id,
        date = a.date,
        shiftType = a.shiftType,
        dutyArea = a.dutyArea,
        roleType = a.roleType,
        slotIndex = a.slotIndex,
        staffId = a.staffId,
        staffName = a.staffName,
        isEmergencyOverride = a.isEmergencyOverride,
        overrideReason = a.overrideReason
      )
    }
  }

  private fun autoAssignDutyDates(dutyDates: List<LocalDate>, overwriteExisting: Boolean, scopeLabel: String) {
    if (!currentAccess().canDirectEditDuties) {
      _actionStatus.value = "Full Control on Shifts is required to save shift duties directly."
      return
    }
    val staff = (staffState.value as? UiState.Success)?.data ?: return
    val assignments = (assignmentsState.value as? UiState.Success)?.data ?: emptyList()
    val leaves = (leavesState.value as? UiState.Success)?.data ?: emptyList()

    viewModelScope.launch {
      _isBusy.value = true
      try {
        val generated = withContext(Dispatchers.Default) {
          ShiftSchedulerEngine.generateAssignmentsForDutyDates(
            userId = depotId,
            dutyDates = dutyDates,
            staffList = staff,
            existingAssignments = assignments,
            leaves = leaves,
            overwriteNonOverrides = overwriteExisting
          )
        }.map { it.copy(approvedLocked = true, approvedByName = _actorName.value) }
        if (generated.isEmpty()) {
          _actionStatus.value = "All eligible slots for this $scopeLabel are already filled."
        } else {
          val existingIds = assignments.map { it.id }.toSet()
          withContext(NonCancellable) {
            repository.batchSaveAssignments(generated, existingIds)
          }
          val savedDateKeys = dutyDates.mapTo(HashSet()) { it.toString() }
          updateStagedState(
            drafts = _stagedDraftsByDate.value - savedDateKeys,
            overrides = _stagedOverridesByDate.value - savedDateKeys
          )
          _recentlySavedShiftDates.value = _recentlySavedShiftDates.value + savedDateKeys
          _actionStatus.value = "Saved ${generated.size} shift slots for $scopeLabel."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Auto-assign failed", e)
        _actionStatus.value = "Auto-assign error: ${e.localizedMessage ?: "Failed"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun distributeBalancedRestDays() {
    val access = currentAccess()
    if (!access.canManageRestDays && !access.canManageStaff) {
      _actionStatus.value = "Full Control on Leave & Rest is required to update weekly rest days."
      return
    }
    val staff = (staffState.value as? UiState.Success)?.data ?: return

    viewModelScope.launch {
      _isBusy.value = true
      try {
        val distribution = withContext(Dispatchers.Default) {
          ShiftSchedulerEngine.computeBalancedRestDays(staff)
        }
        if (distribution.isEmpty()) return@launch
        withContext(NonCancellable) {
          repository.batchUpdateRestDays(distribution)
        }
        _actionStatus.value = "Distributed staggered weekly rest days across ${distribution.size} active staff."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to distribute rest days: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun addStaffMember(
    serialNo: Long,
    name: String,
    designation: Designation,
    competency: Competency,
    stationDuty: Boolean,
    shedDuty: Boolean,
    weeklyRestDay: WeeklyRestDay,
    trainingDueDate: String = "",
    trainingCourse: String = "",
    phoneNumber: String = "",
    secondaryPhoneNumber: String = ""
  ) {
    if (!currentAccess().canManageStaff) {
      _actionStatus.value = "Full Control on Staff Directory is required to add staff."
      return
    }
    val trimmedName = name.trim()
    if (trimmedName.isBlank()) {
      _actionStatus.value = "Staff name cannot be blank."
      return
    }
    if (serialNo !in 1L..9999L) {
      _actionStatus.value = "Serial number must be between 1 and 9999."
      return
    }
    val cleanDueDate = trainingDueDate.trim()
    if (cleanDueDate.isNotBlank() && runCatching { LocalDate.parse(cleanDueDate) }.isFailure) {
      _actionStatus.value = "Training due date must be a valid YYYY-MM-DD date."
      return
    }
    val cleanCourse = if (cleanDueDate.isBlank()) "" else trainingCourse.trim().take(100)
    val cleanPhone = phoneNumber.trim().take(20)
    val cleanSecondaryPhone = secondaryPhoneNumber.trim().take(20)

    val isShunterDesig = designation == Designation.SHUNTER
    val effectiveCompetency = if (isShunterDesig) Competency.NONE else competency
    val effectiveStationDuty = if (isShunterDesig) false else stationDuty
    val effectiveShedDuty = if (isShunterDesig) false else shedDuty

    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.addStaffMember(
            StaffMember(
              userId = depotId,
              serialNo = serialNo,
              name = trimmedName.uppercase(),
              designation = designation.name,
              competency = effectiveCompetency.name,
              stationDuty = effectiveStationDuty,
              shedDuty = effectiveShedDuty,
              weeklyRestDay = weeklyRestDay.name,
              trainingDueDate = cleanDueDate,
              trainingCourse = cleanCourse,
              phoneNumber = cleanPhone,
              secondaryPhoneNumber = cleanSecondaryPhone
            )
          )
        }
        _actionStatus.value = "Added staff #$serialNo ${trimmedName.uppercase()}."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to add staff: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun updateStaffMember(member: StaffMember) {
    if (!currentAccess().canManageStaff) {
      _actionStatus.value = "Full Control on Staff Directory is required to edit staff."
      return
    }
    val trimmedName = member.name.trim()
    if (trimmedName.isBlank()) {
      _actionStatus.value = "Staff name cannot be blank."
      return
    }
    if (member.serialNo !in 1L..9999L) {
      _actionStatus.value = "Serial number must be between 1 and 9999."
      return
    }

    val isShunterDesig = member.isShunter
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.updateStaffMember(
            member.copy(
              name = trimmedName.uppercase(),
              competency = if (isShunterDesig) Competency.NONE.name else member.competency,
              stationDuty = if (isShunterDesig) false else member.stationDuty,
              shedDuty = if (isShunterDesig) false else member.shedDuty,
              phoneNumber = member.phoneNumber.trim().take(20),
              secondaryPhoneNumber = member.secondaryPhoneNumber.trim().take(20)
            )
          )
        }
        _actionStatus.value = "Updated staff profile for ${trimmedName.uppercase()}."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to update staff: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun deleteStaffMember(staffId: String, staffName: String) {
    if (!currentAccess().canManageStaff) {
      _actionStatus.value = "Full Control on Staff Directory is required to remove staff."
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        val orphanedAssignments = ((assignmentsState.value as? UiState.Success)?.data ?: emptyList())
          .filter { it.staffId == staffId }
          .map { it.id }
        withContext(NonCancellable) {
          repository.deleteStaffMember(staffId)
          if (orphanedAssignments.isNotEmpty()) {
            repository.batchClearAssignments(orphanedAssignments)
          }
        }
        _actionStatus.value = "Removed $staffName from depot staff list."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to remove staff: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  private fun isProtectedAdminProfile(profile: DepotUserProfile): Boolean =
    profile.uid == _actorUid.value ||
      profile.uid == DepotRoleManager.ADMIN_ACCOUNT_ID ||
      profile.email.equals(DepotRoleManager.ADMIN_EMAIL, ignoreCase = true) ||
      profile.username.equals(DepotRoleManager.ADMIN_USERNAME, ignoreCase = true)

  fun assignUserRole(profile: DepotUserProfile, newRole: UserRole, staffId: String = profile.staffId) {
    val access = currentAccess()
    if (!access.canManageUserRoles) {
      _actionStatus.value = "Full Control on Users is required to assign or change user roles."
      return
    }
    if (!access.isAdmin && (newRole == UserRole.ADMIN || profile.roleEnum == UserRole.ADMIN)) {
      _actionStatus.value = "Only Admin can assign or modify Admin accounts."
      return
    }
    if (isProtectedAdminProfile(profile) && newRole != UserRole.ADMIN) {
      _actionStatus.value = "Primary Admin cannot remove Admin role."
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        repository.updateUserRole(
          targetUid = profile.uid,
          role = newRole,
          staffId = staffId,
          updatedByUid = _actorUid.value
        )
        _actionStatus.value = "Updated ${profile.displayName} role to ${newRole.label}."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to update user role: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun setTechnicianShareEnabled(enabled: Boolean) {
    if (!currentAccess().isAdmin) {
      _actionStatus.value = "Only Admin can change Technician share options."
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.updateAllowTechnicianShare(enabled, _actorUid.value)
        }
        _actionStatus.value = if (enabled) {
          "Share options enabled for Technicians."
        } else {
          "Share options hidden for Technicians."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to update share setting: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun setShiftInchargeSelectorEnabled(enabled: Boolean) {
    if (!currentAccess().isAdmin) {
      _actionStatus.value = "Only Admin can toggle the On-Duty ShiftIncharge selector feature."
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.updateShiftInchargeSelectorEnabled(enabled, _actorUid.value)
        }
        _actionStatus.value = if (enabled) {
          "On-Duty ShiftIncharge dropdown & Technician call banner enabled."
        } else {
          "On-Duty ShiftIncharge dropdown & Technician call banner hidden."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to update ShiftIncharge feature setting: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun setShiftHandoverAndShuntingEnabled(enabled: Boolean) {
    if (!currentAccess().isAdmin) {
      _actionStatus.value = "Only Admin can toggle the Shift Handover & Shunting Instructions feature."
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.updateShiftHandoverAndShuntingEnabled(enabled, _actorUid.value)
        }
        _actionStatus.value = if (enabled) {
          "Shift Handover Log & SSE Shunting Instructions enabled."
        } else {
          "Shift Handover Log & SSE Shunting Instructions disabled."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to update Shift Handover feature setting: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun setShowKzjRakesInPositionShare(enabled: Boolean) {
    if (!currentAccess().isAdmin) {
      _actionStatus.value = "Only Admin can show or hide KZJ rakes in Rake Position share."
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.updateShowKzjRakesInPositionShare(enabled, _actorUid.value)
        }
        _actionStatus.value = if (enabled) {
          "KZJ rakes (67764, 67765 & 17003) will be shown when sharing Rake Position."
        } else {
          "KZJ rakes hidden when sharing Rake Position (sharing up to 67776 only)."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to update KZJ share setting: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun selectActiveShiftIncharge(shiftKey: String, staff: StaffMember?) {
    val role = _userRole.value
    val allowedRoles = setOf(
      UserRole.SHIFT_INCHARGE,
      UserRole.JE,
      UserRole.SSE,
      UserRole.SUPERVISOR,
      UserRole.ADMIN
    )
    if (role !in allowedRoles) {
      _actionStatus.value = "Only ShiftIncharge, JE, SSE, Supervisor, or Admin can select the on-duty ShiftIncharge."
      return
    }
    if (!depotSettingsState.value.shiftInchargeSelectorEnabled) {
      _actionStatus.value = "On-Duty ShiftIncharge selector is currently disabled by Admin in Roles Manager."
      return
    }
    if (staff != null && staff.designationEnum != Designation.SSE && staff.designationEnum != Designation.JE) {
      _actionStatus.value = "Only SSE or JE officers can be selected as On-Duty ShiftIncharge."
      return
    }
    val cleanShiftKey = shiftKey.trim()
    if (staff != null && cleanShiftKey.isBlank()) {
      _actionStatus.value = "Unable to resolve current shift window."
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          if (staff == null) {
            repository.updateActiveShiftIncharge(
              shiftKey = "",
              staffId = "",
              staffName = "",
              designation = "",
              updatedByUid = _actorUid.value
            )
          } else {
            repository.updateActiveShiftIncharge(
              shiftKey = cleanShiftKey,
              staffId = staff.id,
              staffName = staff.name,
              designation = staff.designationEnum.name,
              updatedByUid = _actorUid.value
            )
          }
        }
        _actionStatus.value = if (staff == null) {
          "Cleared On-Duty ShiftIncharge selection for this shift."
        } else {
          "On-Duty ShiftIncharge set to ${staff.designationEnum.name} ${staff.name}."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to save On-Duty ShiftIncharge: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun setShowShunterForTechnicians(enabled: Boolean) {
    if (!currentAccess().canApproveDuties) {
      _actionStatus.value = "Full Control on Shifts is required to change Shunter visibility."
      return
    }
    val current = depotSettingsState.value
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.updateShunterSettings(
            showForTechnicians = enabled,
            includeInExport = current.includeShunterInExport,
            updatedByUid = _actorUid.value
          )
        }
        _actionStatus.value = if (enabled) {
          "Shunter is now visible to Technicians."
        } else {
          "Shunter hidden from Technicians."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to update Shunter visibility: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun setIncludeShunterInExport(enabled: Boolean) {
    if (!currentAccess().canApproveDuties) {
      _actionStatus.value = "Full Control on Shifts is required to change Shunter export setting."
      return
    }
    val current = depotSettingsState.value
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.updateShunterSettings(
            showForTechnicians = current.showShunterForTechnicians,
            includeInExport = enabled,
            updatedByUid = _actorUid.value
          )
        }
        _actionStatus.value = if (enabled) {
          "Shunter will be included in WhatsApp & PDF exports."
        } else {
          "Shunter excluded from WhatsApp & PDF exports."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to update Shunter export setting: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun updateRoleMenuAccess(
    targetRole: UserRole,
    menuLevels: Map<DepotMenuItem, MenuAccessLevel>,
    canManageDefectJobCard: Boolean
  ) {
    if (!currentAccess().canAccessRolesManager) {
      _actionStatus.value = "Only Admin can configure role menu access."
      return
    }
    if (targetRole == UserRole.ADMIN) {
      _actionStatus.value = "Admin always retains Full Control on all menu items."
      return
    }
    val updatedMatrix = RoleAccessPolicy.withRoleOverride(
      current = depotSettingsState.value.roleMenuAccess,
      role = targetRole,
      menuLevels = menuLevels
    )
    val updatedJobCard = RoleAccessPolicy.withJobCardOverride(
      current = depotSettingsState.value.roleJobCardAccess,
      role = targetRole,
      allowed = canManageDefectJobCard
    )
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.updateRoleMenuAccess(
            roleMenuAccess = updatedMatrix,
            roleJobCardAccess = updatedJobCard,
            updatedByUid = _actorUid.value
          )
        }
        _actionStatus.value = "Saved access & Job Card rules for ${targetRole.label}."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to save role access: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun resetRoleMenuAccess(targetRole: UserRole) {
    if (!currentAccess().canAccessRolesManager) {
      _actionStatus.value = "Only Admin can reset role menu access."
      return
    }
    if (targetRole == UserRole.ADMIN) {
      _actionStatus.value = "Admin already has default Full Control."
      return
    }
    val updatedMatrix = RoleAccessPolicy.withoutRoleOverride(
      current = depotSettingsState.value.roleMenuAccess,
      role = targetRole
    )
    val updatedJobCard = RoleAccessPolicy.withoutJobCardOverride(
      current = depotSettingsState.value.roleJobCardAccess,
      role = targetRole
    )
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.updateRoleMenuAccess(
            roleMenuAccess = updatedMatrix,
            roleJobCardAccess = updatedJobCard,
            updatedByUid = _actorUid.value
          )
        }
        _actionStatus.value = "Reset ${targetRole.label} access to defaults."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to reset role access: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun publishAppRelease(
    latestVersionCode: Int,
    latestVersionName: String,
    minSupportedVersionCode: Int,
    mandatory: Boolean,
    downloadUrl: String,
    releaseNotes: String,
    sha256Checksum: String,
    onResult: (Boolean, String) -> Unit = { _, _ -> }
  ) {
    if (!currentAccess().isAdmin) {
      val msg = "Only Admin can publish app updates."
      _actionStatus.value = msg
      onResult(false, msg)
      return
    }
    val validationError = AppUpdateEvaluator.validatePublishInput(
      latestVersionCode = latestVersionCode,
      latestVersionName = latestVersionName,
      minSupportedVersionCode = minSupportedVersionCode,
      downloadUrl = downloadUrl,
      releaseNotes = releaseNotes,
      sha256Checksum = sha256Checksum
    )
    if (validationError != null) {
      _actionStatus.value = validationError
      onResult(false, validationError)
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        val release = AppReleaseConfig(
          id = AppReleaseConfig.LATEST_DOC_ID,
          latestVersionCode = latestVersionCode,
          latestVersionName = latestVersionName.trim(),
          minSupportedVersionCode = minSupportedVersionCode,
          mandatory = mandatory,
          downloadUrl = downloadUrl.trim(),
          releaseNotes = releaseNotes.trim(),
          sha256Checksum = sha256Checksum.trim(),
          publishedByUid = _actorUid.value,
          publishedByName = _actorName.value.ifBlank { DepotRoleManager.ADMIN_DISPLAY_NAME }
        )
        withContext(NonCancellable) {
          repository.publishAppRelease(release)
        }
        val modeLabel = if (mandatory) "mandatory" else "optional"
        val successMsg = "Published v${release.latestVersionName} ($modeLabel update) to all depot users."
        _actionStatus.value = successMsg
        onResult(true, successMsg)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        val errMsg = "Failed to publish update: ${e.localizedMessage ?: "Permission or network error"}"
        _actionStatus.value = errMsg
        onResult(false, errMsg)
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun clearAppRelease(onResult: (Boolean, String) -> Unit = { _, _ -> }) {
    if (!currentAccess().isAdmin) {
      val msg = "Only Admin can pause or clear update notices."
      _actionStatus.value = msg
      onResult(false, msg)
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.clearAppRelease(
            updatedByUid = _actorUid.value,
            updatedByName = _actorName.value.ifBlank { DepotRoleManager.ADMIN_DISPLAY_NAME }
          )
        }
        val msg = "App update notice paused for all users."
        _actionStatus.value = msg
        onResult(true, msg)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        val errMsg = "Failed to pause update notice: ${e.localizedMessage ?: "Error"}"
        _actionStatus.value = errMsg
        onResult(false, errMsg)
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun createUserAccount(
    username: String,
    password: String,
    displayName: String,
    email: String,
    role: UserRole,
    staffId: String = ""
  ) {
    val access = currentAccess()
    if (!access.canManageUserRoles) {
      _actionStatus.value = "Full Control on Users is required to create user accounts."
      return
    }
    if (!access.isAdmin && role == UserRole.ADMIN) {
      _actionStatus.value = "Only Admin can create Admin accounts."
      return
    }
    val cleanEmail = email.trim().lowercase()
    val cleanUsername = username.trim().ifBlank {
      if (isCloudMode && cleanEmail.contains("@")) {
        cleanEmail.substringBefore("@").replace(Regex("[^a-zA-Z0-9._-]"), "")
      } else {
        ""
      }
    }
    val cleanName = displayName.trim()
    if (cleanName.isBlank()) {
      _actionStatus.value = "User full name is required."
      return
    }
    if (isCloudMode) {
      if (!cleanEmail.contains("@") || !cleanEmail.contains(".") || cleanEmail.contains(" ")) {
        _actionStatus.value = "Enter a valid Google Email so the user can sign in on another phone."
        return
      }
    } else {
      if (cleanUsername.length < 2 || cleanUsername.contains(" ")) {
        _actionStatus.value = "Username must be at least 2 characters without spaces."
        return
      }
      if (password.length < 4) {
        _actionStatus.value = "Password must be at least 4 characters."
        return
      }
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        val created = withContext(NonCancellable) {
          repository.createUserAccount(
            username = cleanUsername,
            password = password,
            displayName = cleanName,
            email = cleanEmail,
            role = role,
            staffId = staffId,
            createdByUid = _actorUid.value
          )
        }
        _actionStatus.value = when {
          isCloudMode && created.isPendingCloudInvite ->
            "Created account for ${created.email} (${created.roleEnum.label}) with default password ${DepotRoleManager.DEFAULT_USER_PASSWORD}. They will be asked to change it on first sign-in."
          isCloudMode ->
            "Updated ${created.email} (${created.displayName}) to ${created.roleEnum.label} live across devices."
          else ->
            "Created local ${created.roleEnum.label} user @${created.username} (${created.displayName}) on this phone."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = e.message ?: "Failed to create user."
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun updateUserAccount(
    profile: DepotUserProfile,
    username: String,
    displayName: String,
    email: String,
    role: UserRole,
    staffId: String = profile.staffId,
    newPassword: String? = null
  ) {
    val access = currentAccess()
    if (!access.canManageUserRoles) {
      _actionStatus.value = "Full Control on Users is required to edit user accounts."
      return
    }
    if (!access.isAdmin && (role == UserRole.ADMIN || profile.roleEnum == UserRole.ADMIN)) {
      _actionStatus.value = "Only Admin can assign or edit Admin accounts."
      return
    }
    val cleanEmail = email.trim().lowercase()
    val cleanUsername = username.trim().ifBlank {
      if (isCloudMode && cleanEmail.contains("@")) {
        cleanEmail.substringBefore("@").replace(Regex("[^a-zA-Z0-9._-]"), "")
      } else {
        ""
      }
    }
    val cleanName = displayName.trim()
    if (cleanName.isBlank()) {
      _actionStatus.value = "User full name is required."
      return
    }
    if (!isCloudMode && (cleanUsername.length < 2 || cleanUsername.contains(" "))) {
      _actionStatus.value = "Username must be at least 2 characters without spaces."
      return
    }
    if (isCloudMode && profile.isPendingCloudInvite && (!cleanEmail.contains("@") || !cleanEmail.contains("."))) {
      _actionStatus.value = "Enter a valid Google Email for this invited user."
      return
    }
    if (!newPassword.isNullOrBlank() && newPassword.length < 4) {
      _actionStatus.value = "New password must be at least 4 characters."
      return
    }
    if (isProtectedAdminProfile(profile) && role != UserRole.ADMIN) {
      _actionStatus.value = "Primary Admin cannot remove Admin role."
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.updateUserAccount(
            targetUid = profile.uid,
            username = cleanUsername,
            displayName = cleanName,
            email = cleanEmail,
            role = role,
            staffId = staffId,
            newPassword = newPassword?.takeIf { it.isNotBlank() },
            updatedByUid = _actorUid.value
          )
        }
        if (profile.uid == _actorUid.value) {
          _actorName.value = cleanName
        }
        _actionStatus.value = "Updated user ${cleanName} (${role.label})."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = e.message ?: "Failed to update user."
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun deleteUserAccount(profile: DepotUserProfile) {
    val access = currentAccess()
    if (!access.canManageUserRoles) {
      _actionStatus.value = "Full Control on Users is required to remove user accounts."
      return
    }
    if (!access.isAdmin && profile.roleEnum == UserRole.ADMIN) {
      _actionStatus.value = "Only Admin can remove Admin accounts."
      return
    }
    if (isProtectedAdminProfile(profile)) {
      _actionStatus.value = "Primary Admin account cannot be removed."
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        repository.deleteUserAccount(profile.uid)
        _actionStatus.value = "Removed user ${profile.displayName} (@${profile.username.ifBlank { profile.uid }})."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = e.message ?: "Failed to remove user."
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun changeCurrentUserPassword(
    currentPassword: String,
    newPassword: String,
    confirmPassword: String,
    onResult: (Boolean, String) -> Unit = { _, _ -> }
  ) {
    if (newPassword.length < 6) {
      val msg = "New password must be at least 6 characters."
      onResult(false, msg)
      return
    }
    if (newPassword == DepotRoleManager.DEFAULT_USER_PASSWORD) {
      val msg = "New password cannot be the default password (${DepotRoleManager.DEFAULT_USER_PASSWORD})."
      onResult(false, msg)
      return
    }
    if (newPassword != confirmPassword) {
      val msg = "New password and confirmation do not match."
      onResult(false, msg)
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        val ok = repository.changeUserPassword(_actorUid.value, currentPassword, newPassword)
        if (ok) {
          val msg = "Password updated successfully."
          _actionStatus.value = msg
          onResult(true, msg)
        } else {
          val msg = "Current password is incorrect."
          onResult(false, msg)
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        val msg = e.localizedMessage ?: "Failed to change password."
        onResult(false, msg)
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun updateStaffRestDay(staffId: String, restDay: WeeklyRestDay) {
    val access = currentAccess()
    if (!access.canManageRestDays && !access.canManageStaff) {
      _actionStatus.value = "Full Control on Leave & Rest is required to update weekly rest days."
      return
    }
    viewModelScope.launch {
      try {
        withContext(NonCancellable) {
          repository.updateStaffRestDay(staffId, restDay)
        }
        _actionStatus.value = "Updated weekly rest day to ${restDay.label}."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to update rest day: ${e.localizedMessage ?: "Error"}"
      }
    }
  }

  fun updateStaffTrainingDue(
    staffId: String,
    staffName: String,
    trainingDueDate: String,
    trainingCourse: String
  ) {
    if (!currentAccess().canManageTrainingDue) {
      _actionStatus.value = "Edit access on Staff Directory is required to update training due dates."
      return
    }
    val cleanDueDate = trainingDueDate.trim()
    if (cleanDueDate.isNotBlank() && runCatching { LocalDate.parse(cleanDueDate) }.isFailure) {
      _actionStatus.value = "Training due date must be a valid YYYY-MM-DD date."
      return
    }
    val cleanCourse = if (cleanDueDate.isBlank()) "" else trainingCourse.trim().take(100)
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.updateStaffTrainingDue(staffId, cleanDueDate, cleanCourse)
        }
        _actionStatus.value = if (cleanDueDate.isBlank()) {
          "Cleared training due date for $staffName."
        } else {
          val courseSuffix = if (cleanCourse.isNotBlank()) " ($cleanCourse)" else ""
          "Training due set for $staffName on $cleanDueDate$courseSuffix."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to update training due: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun addLeave(
    staff: StaffMember,
    leaveType: LeaveType,
    startDate: LocalDate,
    endDate: LocalDate,
    notes: String,
    autoClearConflictingShifts: Boolean = true,
    leaveStatus: LeaveStatus = LeaveStatus.APPROVED,
    forwardedToSupervisor: StaffMember? = null
  ) {
    if (endDate.isBefore(startDate)) {
      _actionStatus.value = "Leave end date cannot be before start date."
      return
    }
    val role = _userRole.value
    val access = currentAccess()
    if (!access.canViewLeave || access.isReadOnlyLeave) {
      _actionStatus.value = "${role.label} has read-only access to leave records."
      return
    }
    val isSelfApplicantOnly = !access.canApproveLeaves
    if (isSelfApplicantOnly) {
      val linkedStaffId = currentUserProfile.value?.staffId?.trim().orEmpty()
      if (linkedStaffId.isBlank()) {
        _actionStatus.value = "Only linked staff can apply for leave. Ask Admin to link your account in the Users tab."
        return
      }
      if (staff.id != linkedStaffId) {
        _actionStatus.value = "You can only apply leave for your own linked staff profile."
        return
      }
      if (forwardedToSupervisor == null || forwardedToSupervisor.designationEnum != Designation.SSE) {
        _actionStatus.value = "Select an SSE Supervisor to forward this leave request."
        return
      }
    }

    val effectiveStatus = if (isSelfApplicantOnly) LeaveStatus.PENDING else leaveStatus
    val startStr = startDate.toString()
    val endStr = endDate.toString()
    val existingLeaves = (leavesState.value as? UiState.Success)?.data ?: emptyList()
    val hasOverlap = existingLeaves.any { existing ->
      existing.staffId == staff.id &&
        existing.statusEnum != LeaveStatus.REJECTED &&
        existing.statusEnum != LeaveStatus.CANCELLED &&
        existing.startDate <= endStr &&
        existing.endDate >= startStr
    }
    if (hasOverlap) {
      _actionStatus.value = "${staff.name} already has a leave record overlapping $startStr to $endStr."
      return
    }

    viewModelScope.launch {
      _isBusy.value = true
      try {
        val existingAssignments = (assignmentsState.value as? UiState.Success)?.data ?: emptyList()
        val impactedIds = if (!isSelfApplicantOnly && effectiveStatus.blocksShiftDuty) {
          existingAssignments
            .filter { it.staffId == staff.id && it.dutyDateStr in startStr..endStr }
            .map { it.id }
        } else {
          emptyList()
        }

        withContext(NonCancellable) {
          repository.addLeaveRecord(
            LeaveRecord(
              userId = depotId,
              staffId = staff.id,
              staffName = staff.name,
              leaveType = leaveType.name,
              startDate = startStr,
              endDate = endStr,
              status = effectiveStatus.name,
              appliedByUid = _actorUid.value,
              appliedByName = _actorName.value,
              forwardedToStaffId = forwardedToSupervisor?.id.orEmpty(),
              forwardedToName = forwardedToSupervisor?.name.orEmpty(),
              reviewedByName = if (effectiveStatus != LeaveStatus.PENDING && access.canApproveLeaves) _actorName.value else "",
              notes = notes.trim()
            )
          )
          if (!isSelfApplicantOnly && impactedIds.isNotEmpty() && autoClearConflictingShifts) {
            repository.batchClearAssignments(impactedIds)
          }
        }

        if (isSelfApplicantOnly) {
          _actionStatus.value = "Leave applied & forwarded to SSE ${forwardedToSupervisor?.name} for ${staff.name}."
        } else if (impactedIds.isNotEmpty() && autoClearConflictingShifts) {
          _actionStatus.value =
            "Leave applied (${effectiveStatus.label}) for ${staff.name} ($startStr to $endStr). Vacated ${impactedIds.size} overlapping shift slot(s)."
        } else if (impactedIds.isNotEmpty()) {
          _actionStatus.value =
            "Leave applied (${effectiveStatus.label}) for ${staff.name}. Note: ${impactedIds.size} existing shift assignment(s) remain scheduled."
        } else {
          _actionStatus.value = "Leave applied (${effectiveStatus.label}) for ${staff.name} ($startStr to $endStr)."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to save leave: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun updateLeavePeriodAndStatus(
    leave: LeaveRecord,
    leaveType: LeaveType,
    startDate: LocalDate,
    endDate: LocalDate,
    status: LeaveStatus,
    notes: String,
    autoClearConflictingShifts: Boolean = true
  ) {
    val access = currentAccess()
    val role = _userRole.value
    val linkedStaffId = currentUserProfile.value?.staffId?.trim().orEmpty()
    val today = LocalDate.now()
    val isFullControlManager = access.canManageLeaves
    val isSelfPendingEdit = !isFullControlManager

    if (isFullControlManager) {
      if (!com.example.domain.LeaveRecordPolicy.canModifyLeave(
          leave = leave,
          role = role,
          roleAccess = access,
          today = today,
          proposedStartDate = startDate
        )
      ) {
        _actionStatus.value = "Only SSE or Admin can modify leaves in back dates."
        return
      }
    } else {
      val canEditOwnPending = com.example.domain.LeaveRecordPolicy.canEditOwnPendingLeave(
        leave = leave,
        roleAccess = access,
        actorUid = _actorUid.value,
        linkedStaffId = linkedStaffId,
        today = today,
        proposedStartDate = startDate
      )
      if (!canEditOwnPending) {
        val isOwn = com.example.domain.LeaveRecordPolicy.isOwnLeave(leave, _actorUid.value, linkedStaffId)
        _actionStatus.value = when {
          isOwn && leave.statusEnum != LeaveStatus.PENDING ->
            "Leave applications can only be edited while under Pending status."
          isOwn && (com.example.domain.LeaveRecordPolicy.isBackDated(leave, today) || startDate.isBefore(today)) ->
            "Start date cannot be in a back date for pending leave edits."
          else ->
            "Full Control on Leave & Rest is required to approve or update leave records."
        }
        return
      }
    }

    if (endDate.isBefore(startDate)) {
      _actionStatus.value = "Leave end date cannot be before start date."
      return
    }
    val effectiveStatus = if (isSelfPendingEdit) LeaveStatus.PENDING else status
    val startStr = startDate.toString()
    val endStr = endDate.toString()
    if (effectiveStatus == LeaveStatus.APPROVED || effectiveStatus == LeaveStatus.PENDING) {
      val existingLeaves = (leavesState.value as? UiState.Success)?.data ?: emptyList()
      val hasOverlap = existingLeaves.any { existing ->
        existing.id != leave.id &&
          existing.staffId == leave.staffId &&
          existing.statusEnum != LeaveStatus.REJECTED &&
          existing.statusEnum != LeaveStatus.CANCELLED &&
          existing.startDate <= endStr &&
          existing.endDate >= startStr
      }
      if (hasOverlap) {
        _actionStatus.value = "Updated dates overlap another active leave for ${leave.staffName}."
        return
      }
    }

    viewModelScope.launch {
      _isBusy.value = true
      try {
        val existingAssignments = (assignmentsState.value as? UiState.Success)?.data ?: emptyList()
        val impactedAssignments = if (!isSelfPendingEdit && effectiveStatus.blocksShiftDuty) {
          existingAssignments.filter { it.staffId == leave.staffId && it.dutyDateStr in startStr..endStr }
        } else {
          emptyList()
        }
        val impactedIds = impactedAssignments.map { it.id }

        withContext(NonCancellable) {
          repository.updateLeaveRecord(
            leaveId = leave.id,
            leaveType = leaveType,
            startDate = startStr,
            endDate = endStr,
            status = effectiveStatus,
            notes = notes.trim(),
            reviewedByName = if (isSelfPendingEdit) leave.reviewedByName else _actorName.value,
            isSelfPendingEdit = isSelfPendingEdit
          )
          if (impactedIds.isNotEmpty() && autoClearConflictingShifts) {
            repository.batchClearAssignments(impactedIds)
          }
        }

        // Also vacate any unsaved staged draft slots for this staff member in [startStr..endStr]
        // and record inline vacated-on-leave notices for the Shifts tab.
        var vacatedStagedCount = 0
        if (!isSelfPendingEdit && effectiveStatus.blocksShiftDuty && autoClearConflictingShifts) {
          val updatedDrafts = _stagedDraftsByDate.value.toMutableMap()
          val rangeText = if (startStr == endStr) startStr else "$startStr to $endStr"
          val updatedVacatedMap = _vacatedLeaveSlotsBySlotId.value.toMutableMap()
          impactedAssignments.forEach { assignment ->
            updatedVacatedMap[assignment.id] = VacatedLeaveSlotInfo(
              slotId = assignment.id,
              dutyDate = assignment.dutyDateStr,
              slotDate = assignment.date,
              shiftType = assignment.shiftTypeEnum,
              dutyArea = assignment.dutyAreaEnum,
              slotLabel = "${assignment.dutyAreaEnum.label} #${assignment.slotIndex + 1}",
              staffId = leave.staffId,
              staffName = leave.staffName,
              leaveTypeCode = leaveType.code,
              leaveRange = rangeText
            )
          }
          _stagedDraftsByDate.value.forEach { (draftDutyDate, entries) ->
            if (draftDutyDate in startStr..endStr) {
              val kept = entries.filterNot { it.staffId == leave.staffId }
              val removed = entries.filter { it.staffId == leave.staffId }
              if (removed.isNotEmpty()) {
                vacatedStagedCount += removed.size
                updatedDrafts[draftDutyDate] = kept
                removed.forEach { entry ->
                  updatedVacatedMap[entry.slotId] = VacatedLeaveSlotInfo(
                    slotId = entry.slotId,
                    dutyDate = draftDutyDate,
                    slotDate = entry.date,
                    shiftType = ShiftType.fromRaw(entry.shiftType),
                    dutyArea = DutyArea.fromRaw(entry.dutyArea),
                    slotLabel = "${DutyArea.fromRaw(entry.dutyArea).label} #${entry.slotIndex + 1}",
                    staffId = leave.staffId,
                    staffName = leave.staffName,
                    leaveTypeCode = leaveType.code,
                    leaveRange = rangeText
                  )
                }
              }
            }
          }
          if (vacatedStagedCount > 0) {
            updateStagedState(drafts = updatedDrafts)
          }
          if (updatedVacatedMap != _vacatedLeaveSlotsBySlotId.value) {
            _vacatedLeaveSlotsBySlotId.value = updatedVacatedMap
          }
        }

        val totalVacated = impactedIds.size + vacatedStagedCount
        if (isSelfPendingEdit) {
          _actionStatus.value =
            "Updated your pending ${leaveType.code} application ($startStr to $endStr)."
        } else if (totalVacated > 0 && autoClearConflictingShifts) {
          _actionStatus.value =
            "Updated ${leave.staffName} (${effectiveStatus.label}: $startStr to $endStr). Vacated $totalVacated overlapping shift slot(s)."
        } else if (impactedIds.isNotEmpty() && !autoClearConflictingShifts) {
          _actionStatus.value =
            "Approved ${leave.staffName} (${effectiveStatus.label}: $startStr to $endStr). Kept ${impactedIds.size} assigned duty slot(s) for manual reassignment."
        } else if (!effectiveStatus.blocksShiftDuty) {
          _actionStatus.value =
            "Updated ${leave.staffName} to ${effectiveStatus.label} ($startStr to $endStr) — staff available for shift duty."
        } else {
          _actionStatus.value =
            "Updated leave for ${leave.staffName} (${effectiveStatus.label}: $startStr to $endStr)."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to update leave: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun approvePendingLeave(leave: LeaveRecord, vacateAssignedDuties: Boolean = true) {
    updateLeavePeriodAndStatus(
      leave = leave,
      leaveType = leave.leaveTypeEnum,
      startDate = LocalDate.parse(leave.startDate),
      endDate = LocalDate.parse(leave.endDate),
      status = LeaveStatus.APPROVED,
      notes = leave.notes,
      autoClearConflictingShifts = vacateAssignedDuties
    )
  }

  fun rejectPendingLeave(leave: LeaveRecord) {
    updateLeavePeriodAndStatus(
      leave = leave,
      leaveType = leave.leaveTypeEnum,
      startDate = LocalDate.parse(leave.startDate),
      endDate = LocalDate.parse(leave.endDate),
      status = LeaveStatus.REJECTED,
      notes = leave.notes,
      autoClearConflictingShifts = false
    )
  }

  fun deleteLeave(leaveId: String) {
    val existing = ((leavesState.value as? UiState.Success)?.data ?: emptyList())
      .firstOrNull { it.id == leaveId }
    if (existing == null) {
      _actionStatus.value = "Leave record not found."
      return
    }
    val access = currentAccess()
    val role = _userRole.value
    val linkedStaffId = currentUserProfile.value?.staffId?.trim().orEmpty()
    val today = LocalDate.now()
    val canDelete = com.example.domain.LeaveRecordPolicy.canDeleteOrCancelLeave(
      leave = existing,
      role = role,
      roleAccess = access,
      actorUid = _actorUid.value,
      linkedStaffId = linkedStaffId,
      today = today
    )
    if (!canDelete) {
      _actionStatus.value = if (com.example.domain.LeaveRecordPolicy.isBackDated(existing, today)) {
        "Only SSE or Admin can modify or cancel leaves in back dates."
      } else {
        "You can only delete your own unsanctioned or upcoming leave requests."
      }
      return
    }
    viewModelScope.launch {
      try {
        withContext(NonCancellable) {
          repository.deleteLeaveRecord(leaveId)
        }
        _actionStatus.value = "Leave record removed."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to delete leave: ${e.localizedMessage ?: "Error"}"
      }
    }
  }

  /**
   * Updates a staff member's LAP and LHAP remaining leave balances for [targetYear]:
   * - Full Control on Leave: updates both balances directly (and clears any pending request).
   * - Editable with Approval on Leave (linked own profile only):
   *   - First update (`lapSelfUpdated == false`): updates both LAP and LHAP directly and marks `lapSelfUpdated = true`.
   *   - Subsequent updates (`lapSelfUpdated == true`): submits a PENDING correction request
   *     requiring approval.
   */
  fun updateLapBalance(
    staff: StaffMember,
    enteredRemainingLap: Int,
    enteredRemainingLhap: Int,
    reason: String = "",
    targetYear: Int = LocalDate.now().year
  ) {
    if (enteredRemainingLap !in 0..999 || enteredRemainingLhap !in 0..999) {
      _actionStatus.value = "LAP and LHAP balances must be between 0 and 999 days."
      return
    }
    val role = _userRole.value
    val access = currentAccess()
    if (!access.canViewLeave || access.isReadOnlyLeave) {
      _actionStatus.value = "${role.label} has read-only access to leave records."
      return
    }
    val isApprover = access.canApproveLeaves
    if (!isApprover) {
      val linkedStaffId = currentUserProfile.value?.staffId?.trim().orEmpty()
      if (linkedStaffId.isBlank() || linkedStaffId != staff.id) {
        _actionStatus.value = "You can only update leave balance for your own linked staff profile."
        return
      }
    }

    val allLeaves = (leavesState.value as? UiState.Success)?.data ?: emptyList()
    val existing = leaveAccountsState.value.firstOrNull { it.staffId == staff.id || it.id == staff.id }
    val availedLapInYear = LeaveBalanceEngine.approvedDaysInYear(
      staffId = staff.id,
      leaveType = LeaveType.LAP,
      year = targetYear,
      allLeaves = allLeaves
    )
    val availedLhapInYear = LeaveBalanceEngine.approvedDaysInYear(
      staffId = staff.id,
      leaveType = LeaveType.LHAP,
      year = targetYear,
      allLeaves = allLeaves
    )
    val newLapOpening = LeaveBalanceEngine.computeOpeningBalanceForEnteredRemaining(
      enteredRemaining = enteredRemainingLap,
      availedInYear = availedLapInYear
    )
    val newLhapOpening = LeaveBalanceEngine.computeOpeningBalanceForEnteredRemaining(
      enteredRemaining = enteredRemainingLhap,
      availedInYear = availedLhapInYear
    )

    // Non-approver who already used their one-time self-update MUST submit a correction request
    if (!isApprover && existing?.lapSelfUpdated == true) {
      val cleanReason = reason.trim()
      if (cleanReason.isBlank()) {
        _actionStatus.value = "Please enter a brief reason for Supervisor/Admin leave balance approval."
        return
      }
      val correctionAccount = existing.copy(
        staffName = staff.name,
        pendingLapBalance = enteredRemainingLap,
        pendingLhapBalance = enteredRemainingLhap,
        pendingLapYear = targetYear,
        pendingLapReason = cleanReason.take(300),
        pendingLapStatus = LapUpdateStatus.PENDING.name,
        pendingLapRequestedByUid = _actorUid.value
      )
      viewModelScope.launch {
        _isBusy.value = true
        try {
          withContext(NonCancellable) {
            repository.saveLeaveAccount(correctionAccount, isTechnicianCorrectionRequest = true)
          }
          _actionStatus.value =
            "Leave balance update request (LAP: $enteredRemainingLap · LHAP: $enteredRemainingLhap) submitted for Supervisor / Admin approval."
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          _actionStatus.value = "Failed to request leave balance update: ${e.localizedMessage ?: "Error"}"
        } finally {
          _isBusy.value = false
        }
      }
      return
    }

    val nextAccount = if (isApprover) {
      StaffLeaveAccount(
        id = staff.id,
        staffId = staff.id,
        staffName = staff.name,
        baseYear = targetYear,
        lapOpeningBalance = newLapOpening,
        lhapOpeningBalance = newLhapOpening,
        lapSelfUpdated = existing?.lapSelfUpdated ?: false,
        pendingLapBalance = 0,
        pendingLhapBalance = 0,
        pendingLapYear = 0,
        pendingLapReason = "",
        pendingLapStatus = if (existing?.pendingLapStatusEnum == LapUpdateStatus.PENDING) {
          LapUpdateStatus.APPROVED.name
        } else {
          LapUpdateStatus.NONE.name
        },
        pendingLapRequestedByUid = "",
        pendingLapReviewedByName = _actorName.value
      )
    } else {
      // One-time self-update for both LAP & LHAP
      StaffLeaveAccount(
        id = staff.id,
        staffId = staff.id,
        staffName = staff.name,
        baseYear = targetYear,
        lapOpeningBalance = newLapOpening,
        lhapOpeningBalance = newLhapOpening,
        lapSelfUpdated = true,
        pendingLapBalance = 0,
        pendingLhapBalance = 0,
        pendingLapYear = 0,
        pendingLapReason = "",
        pendingLapStatus = LapUpdateStatus.NONE.name,
        pendingLapRequestedByUid = "",
        pendingLapReviewedByName = ""
      )
    }

    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.saveLeaveAccount(nextAccount, isTechnicianCorrectionRequest = false)
        }
        _actionStatus.value = if (isApprover) {
          "Updated leave balance for ${staff.name} (LAP: $enteredRemainingLap · LHAP: $enteredRemainingLhap)."
        } else {
          "Leave balance updated (LAP: $enteredRemainingLap · LHAP: $enteredRemainingLhap). Future changes require Supervisor or Admin approval."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to update leave balance: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun approveLapCorrectionRequest(account: StaffLeaveAccount) {
    if (!currentAccess().canApproveLeaves) {
      _actionStatus.value = "Full Control on Leave & Rest is required to approve leave balance updates."
      return
    }
    val targetYear = account.pendingLapYear.takeIf { it in 2020..2100 } ?: LocalDate.now().year
    val allLeaves = (leavesState.value as? UiState.Success)?.data ?: emptyList()
    val availedLapInYear = LeaveBalanceEngine.approvedDaysInYear(
      staffId = account.staffId,
      leaveType = LeaveType.LAP,
      year = targetYear,
      allLeaves = allLeaves
    )
    val newLapOpening = LeaveBalanceEngine.computeOpeningBalanceForEnteredRemaining(
      enteredRemaining = account.pendingLapBalance,
      availedInYear = availedLapInYear
    )
    val newLhapOpening = if (account.pendingLhapBalance >= 0) {
      val availedLhapInYear = LeaveBalanceEngine.approvedDaysInYear(
        staffId = account.staffId,
        leaveType = LeaveType.LHAP,
        year = targetYear,
        allLeaves = allLeaves
      )
      LeaveBalanceEngine.computeOpeningBalanceForEnteredRemaining(
        enteredRemaining = account.pendingLhapBalance,
        availedInYear = availedLhapInYear
      )
    } else {
      LeaveBalanceEngine.computeCarryForwardOpeningForYear(
        staffId = account.staffId,
        leaveType = LeaveType.LHAP,
        targetYear = targetYear,
        annualCredit = LeaveBalanceEngine.ANNUAL_LHAP,
        accountBaseYear = account.baseYear,
        accountBaseOpening = account.lhapOpeningBalance,
        allLeaves = allLeaves
      )
    }
    val approved = account.copy(
      baseYear = targetYear,
      lapOpeningBalance = newLapOpening,
      lhapOpeningBalance = newLhapOpening,
      lapSelfUpdated = true,
      pendingLapStatus = LapUpdateStatus.APPROVED.name,
      pendingLapReviewedByName = _actorName.value
    )
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.saveLeaveAccount(approved, isTechnicianCorrectionRequest = false)
        }
        val lhapSummary = if (account.pendingLhapBalance >= 0) " · LHAP: ${account.pendingLhapBalance}" else ""
        _actionStatus.value =
          "Approved leave balance update for ${account.staffName} (LAP: ${account.pendingLapBalance}$lhapSummary)."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to approve leave balance update: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun rejectLapCorrectionRequest(account: StaffLeaveAccount) {
    if (!currentAccess().canApproveLeaves) {
      _actionStatus.value = "Full Control on Leave & Rest is required to reject leave balance updates."
      return
    }
    val rejected = account.copy(
      pendingLapStatus = LapUpdateStatus.REJECTED.name,
      pendingLapReviewedByName = _actorName.value
    )
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.saveLeaveAccount(rejected, isTechnicianCorrectionRequest = false)
        }
        _actionStatus.value = "Rejected leave balance update request for ${account.staffName}."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to reject leave balance update: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun grantDutyPermission(
    staff: StaffMember,
    date: LocalDate,
    shiftType: ShiftType,
    hours: Double,
    reliefType: PermissionReliefType,
    reason: String,
    editingPermissionId: String = ""
  ) {
    if (!currentAccess().canGrantPermissions) {
      _actionStatus.value = "Edit or Full Control on Permissions is required to grant duty relief."
      return
    }
    if (_userRole.value == UserRole.SHIFT_INCHARGE) {
      val currentStaffList = (staffState.value as? UiState.Success)?.data ?: emptyList()
      val currentAssignments = (assignmentsState.value as? UiState.Success)?.data ?: emptyList()
      val currentLeaves = (leavesState.value as? UiState.Success)?.data ?: emptyList()
      val liveSnapshot = com.example.domain.SupervisorAnalyticsEngine.resolveLiveShiftSnapshot(
        now = java.time.LocalDateTime.now(),
        staffList = currentStaffList,
        assignments = currentAssignments,
        leaves = currentLeaves
      )
      val currentShiftStaffIds = liveSnapshot.currentShiftStaffMembers.mapTo(HashSet()) { it.id }
      if (!currentShiftStaffIds.contains(staff.id)) {
        _actionStatus.value = "ShiftIncharge can grant relief permission only to staff currently on duty (${liveSnapshot.activeShift.code})."
        return
      }
    }
    if (hours <= 0.0 || hours > 12.0) {
      _actionStatus.value = "Permission hours must be between 0.5 and 12 hours."
      return
    }
    val roundedHours = kotlin.math.round(hours * 2.0) / 2.0
    val isEditing = editingPermissionId.isNotBlank()
    val record = DutyPermissionRecord(
      id = editingPermissionId,
      userId = depotId,
      staffId = staff.id,
      staffName = staff.name,
      date = date.toString(),
      shiftType = shiftType.name,
      hours = roundedHours,
      reliefType = reliefType.name,
      reason = reason.trim().take(300),
      grantedByUid = _actorUid.value,
      grantedByName = _actorName.value.ifBlank { _userRole.value.label }
    )
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.saveDutyPermission(record, existingDocPresent = isEditing)
        }
        val hrsText = com.example.domain.SupervisorAnalyticsEngine.formatHours(roundedHours)
        _actionStatus.value = if (isEditing) {
          "Updated duty permission for ${staff.name} ($hrsText · ${reliefType.label})."
        } else {
          "Granted $hrsText ${reliefType.label.lowercase()} permission to ${staff.name} on $date."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to save duty permission: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun deleteDutyPermission(permissionId: String) {
    if (!currentAccess().canDeletePermissions) {
      _actionStatus.value = "Full Control on Permissions is required to remove duty permissions."
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.deleteDutyPermission(permissionId)
        }
        _actionStatus.value = "Duty permission record removed."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to remove duty permission: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun addImportantContact(label: String, phoneNumber: String, category: String) {
    if (!currentAccess().isAdmin) {
      _actionStatus.value = "Only Admin can add or remove Important Phone Numbers."
      return
    }
    val cleanLabel = label.trim().uppercase()
    val cleanPhone = phoneNumber.trim()
    val digitsOnly = cleanPhone.filter { it.isDigit() }
    if (cleanLabel.isBlank()) {
      _actionStatus.value = "Contact name cannot be blank."
      return
    }
    if (digitsOnly.length < 3 || cleanPhone.length > 20) {
      _actionStatus.value = "Enter a valid phone number (3–20 characters)."
      return
    }
    val cleanCategory = category.trim().ifBlank { "Control" }.take(40)
    val nextOrder = (importantContactsState.value.maxOfOrNull { it.sortOrder } ?: 0L) + 1L

    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.addImportantContact(
            label = cleanLabel,
            phoneNumber = cleanPhone,
            category = cleanCategory,
            sortOrder = nextOrder,
            updatedByUid = _actorUid.value
          )
        }
        _actionStatus.value = "Added $cleanLabel to Important Phone Numbers."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to add contact: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun deleteImportantContact(contact: ImportantContact) {
    if (!currentAccess().isAdmin) {
      _actionStatus.value = "Only Admin can add or remove Important Phone Numbers."
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.deleteImportantContact(
            contactId = contact.id,
            updatedByUid = _actorUid.value
          )
        }
        _actionStatus.value = "Removed ${contact.label} from Important Phone Numbers."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to remove contact: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun saveRakeFormation(rake: RakeFormation, isEdit: Boolean) {
    if (!currentAccess().canEditRakes) {
      _actionStatus.value = "Edit or Full Control on Rake Manager is required to modify rake formations."
      return
    }
    val cleanName = rake.rakeName.trim().take(80)
    if (cleanName.isBlank()) {
      _actionStatus.value = "Rake name cannot be blank."
      return
    }
    val cleanedCoaches = RakeFormationEngine.reindexCoaches(
      rake.sortedCoaches.map { c ->
        c.copy(
          coachNumber = c.coachNumber.trim().take(24),
          altNumber = c.altNumber.trim().take(24),
          endTag = c.endTag.trim().take(16)
        )
      }
    )
    if (cleanedCoaches.isEmpty()) {
      _actionStatus.value = "Add at least one coach to the rake formation."
      return
    }
    if (cleanedCoaches.any { it.coachNumber.isBlank() }) {
      _actionStatus.value = "Every coach in the formation must have a coach number."
      return
    }
    val existingRakes = rakesState.value
    val prevRake = if (isEdit && rake.id.isNotBlank()) {
      existingRakes.firstOrNull { it.id == rake.id }
    } else null
    val nextSortOrder = if (isEdit && rake.sortOrder > 0L) {
      rake.sortOrder
    } else {
      val categoryBase = (rake.categoryEnum.ordinal + 1) * 100L
      val maxInCategory = existingRakes
        .filter { it.categoryEnum == rake.categoryEnum }
        .maxOfOrNull { it.sortOrder } ?: categoryBase
      (maxInCategory + 1L).coerceIn(1L, 999999L)
    }

    val normalized = rake.copy(
      rakeName = cleanName,
      make = rake.make.trim().take(30),
      startEnd = rake.startEnd.trim().take(20),
      finishEnd = rake.finishEnd.trim().take(20),
      remarks = rake.remarks.trim().take(300),
      sortOrder = nextSortOrder,
      coaches = cleanedCoaches,
      lastIaDate = RakeScheduleEngine.normalizeIsoDate(rake.lastIaDate),
      lastIcDate = RakeScheduleEngine.normalizeIsoDate(rake.lastIcDate),
      lastPohDate = RakeScheduleEngine.normalizeIsoDate(rake.lastPohDate),
      lastMonthlyDate = RakeScheduleEngine.normalizeIsoDate(rake.lastMonthlyDate),
      lastQuarterlyDate = RakeScheduleEngine.normalizeIsoDate(rake.lastQuarterlyDate),
      lastNinthMonthlyDate = RakeScheduleEngine.normalizeIsoDate(rake.lastNinthMonthlyDate),
      lastSs1Date = RakeScheduleEngine.normalizeIsoDate(rake.lastSs1Date)
    )

    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.saveRakeFormation(
            rake = normalized,
            existingDocPresent = isEdit && normalized.id.isNotBlank(),
            updatedByUid = _actorUid.value,
            updatedByName = _actorName.value
          )
          // Snapshot Last IA, Last IC & Last POH dates onto any coaches detached from this rake
          if (prevRake != null) {
            snapshotMaintenanceOnDetachedCoaches(prevRake, normalized.coaches)
          }
        }
        _actionStatus.value = if (isEdit) {
          "Updated $cleanName (${cleanedCoaches.size}-Car)."
        } else {
          "Created $cleanName (${cleanedCoaches.size}-Car)."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to save rake: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  private suspend fun snapshotMaintenanceOnDetachedCoaches(
    oldRake: RakeFormation,
    newCoaches: List<com.example.model.RakeCoach>
  ) {
    val allMaster = coachMasterState.value
    if (allMaster.isEmpty()) return
    val detachedMasterRecords = oldRake.sortedCoaches.mapNotNull { oldCoach ->
      val stillInRake = newCoaches.any { nc ->
        CoachMasterEngine.areSameCoach(
          oldCoach.coachNumber, oldCoach.fullCoachNumber,
          nc.coachNumber, nc.fullCoachNumber
        ) && (oldCoach.altNumber.isBlank() || nc.altNumber.isBlank() ||
          CoachMasterEngine.normalizeToken(oldCoach.altNumber) == CoachMasterEngine.normalizeToken(nc.altNumber))
      }
      if (stillInRake) return@mapNotNull null
      allMaster.firstOrNull { CoachMasterEngine.matchesRakeCoach(it, oldCoach) }
    }.distinctBy { it.id }

    if (detachedMasterRecords.isEmpty()) return
    val maintByKey = RakeScheduleEngine.computeAllLastMaintenanceDates(listOf(oldRake), rakeSchedulesState.value)
    val maint = maintByKey[oldRake.id.ifBlank { oldRake.rakeName }] ?: com.example.model.RakeLastMaintenanceDates()
    val effIa = RakeScheduleEngine.maxIsoDate(oldRake.lastIaDate, maint.lastIaDate)
    val effIc = RakeScheduleEngine.maxIsoDate(oldRake.lastIcDate, maint.lastIcDate)
    val effPoh = RakeScheduleEngine.maxIsoDate(oldRake.lastPohDate, maint.lastPohDate)

    val updates = detachedMasterRecords.mapNotNull { master ->
      val nextIa = RakeScheduleEngine.maxIsoDate(master.lastIaDate, effIa)
      val nextIc = RakeScheduleEngine.maxIsoDate(master.lastIcDate, effIc)
      val nextPoh = RakeScheduleEngine.maxIsoDate(master.lastPohDate, effPoh)
      if (nextIa != master.lastIaDate || nextIc != master.lastIcDate || nextPoh != master.lastPohDate) {
        master.copy(lastIaDate = nextIa, lastIcDate = nextIc, lastPohDate = nextPoh)
      } else null
    }
    if (updates.isNotEmpty()) {
      runCatching {
        repository.batchSaveCoachMaster(
          coaches = updates,
          existingIds = updates.map { it.id }.toSet(),
          updatedByUid = _actorUid.value,
          updatedByName = _actorName.value
        )
      }.onFailure { err ->
        Log.w(TAG, "Non-fatal maintenance snapshot failed for detached coaches", err)
      }
    }
  }

  fun saveCoachMaster(coach: CoachMasterRecord, isEdit: Boolean) {
    if (!currentAccess().canEditRakes) {
      _actionStatus.value = "Edit or Full Control on Rake Manager is required to modify Coach Master."
      return
    }
    val cleanNum = coach.coachNumber.trim().take(24)
    val cleanFull = coach.fullCoachNumber.trim().take(32)
    if (cleanNum.isBlank()) {
      _actionStatus.value = "Coach number is required."
      return
    }
    val normalized = coach.copy(
      coachNumber = cleanNum,
      fullCoachNumber = cleanFull,
      coachType = coach.coachRoleEnum.name,
      rakeCategory = coach.rakeCategoryEnum.name,
      altNumber = coach.altNumber.trim().take(24),
      make = coach.make.trim().take(30),
      endTag = coach.endTag.trim().take(16),
      lastPohDate = RakeScheduleEngine.normalizeIsoDate(coach.lastPohDate),
      pohDueDate = RakeScheduleEngine.normalizeIsoDate(coach.pohDueDate),
      lastIaDate = RakeScheduleEngine.normalizeIsoDate(coach.lastIaDate),
      lastIcDate = RakeScheduleEngine.normalizeIsoDate(coach.lastIcDate),
      remarks = coach.remarks.trim().take(300)
    )
    val duplicate = CoachMasterEngine.findDuplicate(
      candidate = normalized,
      existingCoaches = coachMasterState.value,
      ignoreId = if (isEdit) normalized.id else ""
    )
    if (duplicate != null) {
      _actionStatus.value = if (CoachMasterEngine.normalizeToken(duplicate.coachNumber) == CoachMasterEngine.normalizeToken(cleanNum) &&
        cleanFull.isBlank()
      ) {
        "Coach $cleanNum already exists. Enter a unique Full Coach Number to differentiate."
      } else {
        "Duplicate coach detected: matches ${duplicate.displayTitle} in Coach Master."
      }
      return
    }

    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.saveCoachMaster(
            coach = normalized,
            existingDocPresent = isEdit && normalized.id.isNotBlank(),
            updatedByUid = _actorUid.value,
            updatedByName = _actorName.value
          )
        }
        _actionStatus.value = if (isEdit) {
          "Updated coach ${normalized.displayTitle} in Coach Master."
        } else {
          "Added coach ${normalized.displayTitle} to Coach Master."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to save coach: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun deleteCoachMaster(coach: CoachMasterRecord) {
    if (!currentAccess().canDeleteRakes) {
      _actionStatus.value = "Full Control on Rake Manager is required to delete coaches."
      return
    }
    if (coach.id.isBlank()) return
    val attachment = coachAttachmentsState.value[coach.id]
    if (attachment != null) {
      _actionStatus.value = "Cannot delete ${coach.displayTitle} while running in ${attachment.rakeName}. Detach it first."
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.deleteCoachMaster(
            coachId = coach.id,
            updatedByUid = _actorUid.value,
            updatedByName = _actorName.value
          )
        }
        _actionStatus.value = "Deleted coach ${coach.displayTitle} from Coach Master."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to delete coach: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun syncMissingCoachesFromRakes() {
    if (!currentAccess().canEditRakes) {
      _actionStatus.value = "Edit or Full Control on Rake Manager is required to sync Coach Master."
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        val addedCount = withContext(NonCancellable) {
          repository.seedCoachMasterIfNeeded(
            rakes = rakesState.value,
            updatedByUid = _actorUid.value,
            updatedByName = _actorName.value
          )
        }
        _actionStatus.value = if (addedCount > 0) {
          "Synced $addedCount coach${if (addedCount == 1) "" else "es"} from formations into Coach Master."
        } else {
          "All formation coaches are already present in Coach Master."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Coach Master sync failed: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun reverseRakeFormation(rake: RakeFormation) {
    if (!currentAccess().canEditRakes) {
      _actionStatus.value = "Edit or Full Control on Rake Manager is required to reverse rake formations."
      return
    }
    val reversed = RakeFormationEngine.reverseFormation(rake)
    saveRakeFormation(reversed, isEdit = true)
  }

  fun deleteRakeFormation(rake: RakeFormation) {
    if (!currentAccess().canDeleteRakes) {
      _actionStatus.value = "Full Control on Rake Manager is required to delete rake formations."
      return
    }
    if (rake.id.isBlank()) return
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          snapshotMaintenanceOnDetachedCoaches(rake, emptyList())
          repository.deleteRakeFormation(
            rakeId = rake.id,
            updatedByUid = _actorUid.value,
            updatedByName = _actorName.value
          )
        }
        _actionStatus.value = "Deleted ${rake.rakeName}. Coaches detached to Coach Master."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to delete rake: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun saveRakePosition(
    date: LocalDate,
    session: RakePositionSession,
    selections: Map<String, String>,
    remarks: String,
    trainNumbers: Map<String, String> = emptyMap(),
    tmrNumbers: Map<String, String> = emptyMap()
  ) {
    val linkedStaffId = currentUserProfile.value?.staffId?.trim().orEmpty()
    val currentAssignments = (assignmentsState.value as? UiState.Success)?.data ?: emptyList()
    val access = currentAccess()
    if (RakePositionEngine.isPastDateLocked(date, access.role)) {
      _actionStatus.value = "Past date rake positions are locked. Only Admin can edit or clear past dates."
      return
    }
    val canEdit = RakePositionEngine.canEditRakePosition(
      date = date,
      session = session,
      roleAccess = access,
      linkedStaffId = linkedStaffId,
      assignments = currentAssignments
    )
    if (!canEdit) {
      val shiftCode = RakePositionEngine.requiredStationShiftForSession(session).code
      _actionStatus.value =
        "Only $shiftCode Station assigned staff for $date or ShiftIncharge & above can update the ${session.label} Rake Position."
      return
    }
    val dateStr = date.toString()
    val docId = RakePositionEngine.documentId(date, session)
    val existingRecord = rakePositionsState.value.firstOrNull {
      it.id == docId || (it.date == dateStr && it.sessionEnum == session)
    }
    val (cleanPositions, cleanLabels) = RakePositionEngine.sanitizeAndDeduplicate(
      rawSelections = selections,
      allRakes = rakesState.value,
      existingLabels = existingRecord?.positionLabels ?: emptyMap(),
      session = session
    )
    val cleanTrainNumbers = RakePositionEngine.sanitizeTagTextMap(trainNumbers, session, maxLength = 32)
    val cleanTmrNumbers = RakePositionEngine.sanitizeTagTextMap(tmrNumbers, session, maxLength = 32)
    val cleanRemarks = remarks.trim().take(300)
    val record = RakePositionRecord(
      id = docId,
      userId = depotId,
      date = dateStr,
      session = session.name,
      positions = cleanPositions,
      positionLabels = cleanLabels,
      trainNumbers = cleanTrainNumbers,
      tmrNumbers = cleanTmrNumbers,
      remarks = cleanRemarks
    )
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.saveRakePosition(
            record = record,
            existingDocPresent = existingRecord != null,
            updatedByUid = _actorUid.value,
            updatedByName = _actorName.value
          )
        }
        _actionStatus.value = "Saved ${session.label} Rake Position for $dateStr (${cleanPositions.size} assigned)."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to save rake position: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun stageRakeScheduleEdit(
    date: LocalDate,
    roads: Map<MaintenanceRoad, RoadScheduleEntry>,
    remarks: String
  ) {
    val access = currentAccess()
    if (RakeScheduleEngine.isPastDateLocked(date, access.role)) return
    if (!access.canDirectEditRakeSchedules && !access.canDraftRakeSchedules) return
    val dateStr = RakeScheduleEngine.documentId(date)
    val cleanRoads = RakeScheduleEngine.sanitizeAndDeduplicate(
      rawRoads = roads,
      allRakes = rakesState.value
    )
    val cleanRemarks = remarks.take(300)
    val staged = StagedRakeScheduleDraft(
      scheduleDate = dateStr,
      roads = cleanRoads,
      remarks = cleanRemarks
    )
    updateStagedState(
      rakeSchedules = _stagedRakeSchedulesByDate.value + (dateStr to staged)
    )
  }

  fun discardStagedRakeSchedule(date: LocalDate) {
    val dateStr = RakeScheduleEngine.documentId(date)
    if (!_stagedRakeSchedulesByDate.value.containsKey(dateStr)) return
    updateStagedState(
      rakeSchedules = _stagedRakeSchedulesByDate.value - dateStr
    )
    _actionStatus.value = "Discarded local rake schedule draft for $dateStr."
  }

  fun saveDailyRakeSchedule(
    date: LocalDate,
    roads: Map<MaintenanceRoad, RoadScheduleEntry>,
    remarks: String
  ) {
    val access = currentAccess()
    if (RakeScheduleEngine.isPastDateLocked(date, access.role)) {
      _actionStatus.value = "Past date schedules are locked. Only Admin can edit or clear past dates."
      return
    }
    if (!access.canDirectEditRakeSchedules) {
      if (access.canDraftRakeSchedules) {
        submitRakeDraftForApproval(date, roads, remarks)
      } else {
        _actionStatus.value = "Full Control on Rake Manager is required to save Today's Schedule directly."
      }
      return
    }
    val dateStr = RakeScheduleEngine.documentId(date)
    val existingRecord = rakeSchedulesState.value.firstOrNull {
      it.id == dateStr || it.date == dateStr
    }
    val cleanRoads = RakeScheduleEngine.sanitizeAndDeduplicate(
      rawRoads = roads,
      allRakes = rakesState.value
    )
    val cleanRemarks = remarks.trim().take(300)
    val record = DailyRakeScheduleRecord(
      id = dateStr,
      userId = depotId,
      date = dateStr,
      roads = cleanRoads,
      remarks = cleanRemarks
    )
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.saveDailyRakeSchedule(
            record = record,
            existingDocPresent = existingRecord != null,
            updatedByUid = _actorUid.value,
            updatedByName = _actorName.value
          )
          syncAffectedRakeLastMaintenanceDates(
            dateStr = dateStr,
            cleanRoads = cleanRoads,
            existingRecord = existingRecord
          )
        }
        updateStagedState(
          rakeSchedules = _stagedRakeSchedulesByDate.value - dateStr
        )
        val primaryCount = MaintenanceRoad.primaryRoads.count { cleanRoads.containsKey(it.name) }
        val extEntry = cleanRoads[MaintenanceRoad.ROAD_4.name]
        val roadsLabel = if (extEntry != null) {
          "$primaryCount/3 + ${extEntry.displayShortLabel(MaintenanceRoad.ROAD_4)}"
        } else {
          "$primaryCount/3 roads"
        }
        val scheduledItems = cleanRoads.values.sumOf { it.scheduledItemCount }
        _actionStatus.value = "Saved Rake Schedule for $dateStr ($roadsLabel · $scheduledItems scheduled)."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to save rake schedule: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun submitRakeDraftForApproval(
    date: LocalDate,
    roads: Map<MaintenanceRoad, RoadScheduleEntry>,
    remarks: String
  ) {
    val access = currentAccess()
    if (RakeScheduleEngine.isPastDateLocked(date, access.role)) {
      _actionStatus.value = "Past date schedules are locked. Only Admin can submit or edit past dates."
      return
    }
    if (!access.canEditRakes) {
      _actionStatus.value = "Edit permission on Rake Manager is required to draft Today's Schedule."
      return
    }
    val dateStr = RakeScheduleEngine.documentId(date)
    val cleanRoads = RakeScheduleEngine.sanitizeAndDeduplicate(
      rawRoads = roads,
      allRakes = rakesState.value
    )
    val cleanRemarks = remarks.trim().take(300)
    if (cleanRoads.isEmpty() && cleanRemarks.isBlank()) {
      _actionStatus.value = "Assign at least one road or add schedule remarks before sending for approval."
      return
    }
    val existingPendingId = rakeDraftsState.value.firstOrNull {
      RakeScheduleEngine.normalizeIsoDate(it.scheduleDate) == dateStr &&
        it.statusEnum == DutyDraftStatus.PENDING &&
        it.submittedByUid == _actorUid.value
    }?.id.orEmpty()

    val draft = RakeScheduleApprovalRequest(
      id = existingPendingId,
      depotId = depotId,
      scheduleDate = dateStr,
      status = DutyDraftStatus.PENDING.name,
      roads = cleanRoads,
      remarks = cleanRemarks,
      submittedByUid = _actorUid.value,
      submittedByName = _actorName.value
    )
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.submitRakeDraft(draft)
        }
        updateStagedState(
          rakeSchedules = _stagedRakeSchedulesByDate.value - dateStr
        )
        val primaryCount = MaintenanceRoad.primaryRoads.count { cleanRoads.containsKey(it.name) }
        val extEntry = cleanRoads[MaintenanceRoad.ROAD_4.name]
        val roadsLabel = if (extEntry != null) {
          "$primaryCount/3 + ${extEntry.displayShortLabel(MaintenanceRoad.ROAD_4)}"
        } else {
          "$primaryCount/3 roads"
        }
        _actionStatus.value = "Sent $dateStr Rake Schedule ($roadsLabel) for Supervisor approval. Synced to server; live schedule updates after approval."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to send rake schedule draft: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun approveRakeDraft(draft: RakeScheduleApprovalRequest) {
    val access = currentAccess()
    if (!access.canApproveRakeDrafts) {
      _actionStatus.value = "Full Control on Rake Manager is required to approve rake schedule drafts."
      return
    }
    val dateStr = RakeScheduleEngine.normalizeIsoDate(draft.scheduleDate)
    val date = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return
    if (RakeScheduleEngine.isPastDateLocked(date, access.role)) {
      _actionStatus.value = "Past date schedules are locked. Only Admin can approve past-date schedule drafts."
      return
    }
    val enumRoads = buildMap<MaintenanceRoad, RoadScheduleEntry> {
      draft.roads.forEach { (k, entry) ->
        val road = MaintenanceRoad.fromKey(k) ?: MaintenanceRoad.fromKey(entry.road) ?: return@forEach
        if (entry.rakeId.isNotBlank()) put(road, entry)
      }
    }
    val cleanRoads = RakeScheduleEngine.sanitizeAndDeduplicate(
      rawRoads = enumRoads,
      allRakes = rakesState.value
    )
    val existingSchedule = rakeSchedulesState.value.firstOrNull {
      it.id == dateStr || it.date == dateStr
    }
    val cleanDraft = draft.copy(
      scheduleDate = dateStr,
      roads = cleanRoads,
      remarks = draft.remarks.trim().take(300)
    )
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.approveRakeDraft(
            draft = cleanDraft,
            reviewerUid = _actorUid.value,
            reviewerName = _actorName.value,
            existingScheduleDocPresent = existingSchedule != null
          )
          syncAffectedRakeLastMaintenanceDates(
            dateStr = dateStr,
            cleanRoads = cleanRoads,
            existingRecord = existingSchedule
          )
        }
        updateStagedState(
          rakeSchedules = _stagedRakeSchedulesByDate.value - dateStr
        )
        val primaryCount = MaintenanceRoad.primaryRoads.count { cleanRoads.containsKey(it.name) }
        val extEntry = cleanRoads[MaintenanceRoad.ROAD_4.name]
        val roadsLabel = if (extEntry != null) {
          "$primaryCount/3 + ${extEntry.displayShortLabel(MaintenanceRoad.ROAD_4)}"
        } else {
          "$primaryCount/3 roads"
        }
        _actionStatus.value = "Approved & published Rake Schedule for $dateStr ($roadsLabel)."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to approve rake schedule draft: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun rejectRakeDraft(draft: RakeScheduleApprovalRequest, notes: String = "Returned for revision") {
    if (!currentAccess().canApproveRakeDrafts) {
      _actionStatus.value = "Full Control on Rake Manager is required to return rake schedule drafts."
      return
    }
    val cleanNotes = notes.trim().ifBlank { "Returned for revision" }.take(300)
    val dateStr = RakeScheduleEngine.normalizeIsoDate(draft.scheduleDate).ifBlank { draft.scheduleDate }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.rejectRakeDraft(
            draftId = draft.id,
            reviewerUid = _actorUid.value,
            reviewerName = _actorName.value,
            notes = cleanNotes
          )
        }
        _actionStatus.value = "Returned $dateStr Rake Schedule draft to ${draft.submittedByName.ifBlank { "Storemate" }}."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to return rake schedule draft: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  private suspend fun syncAffectedRakeLastMaintenanceDates(
    dateStr: String,
    cleanRoads: Map<String, RoadScheduleEntry>,
    existingRecord: DailyRakeScheduleRecord?
  ) {
    val savedRecord = DailyRakeScheduleRecord(
      id = dateStr,
      userId = depotId,
      date = dateStr,
      roads = cleanRoads,
      remarks = existingRecord?.remarks.orEmpty()
    )
    val allSchedulesAfterSave = rakeSchedulesState.value
      .filterNot { it.id == dateStr || it.date == dateStr } + savedRecord
    val affectedRakeIds = buildSet {
      cleanRoads.values.forEach { if (it.rakeId.isNotBlank()) add(it.rakeId.trim()) }
      existingRecord?.roads?.values?.forEach { if (it.rakeId.isNotBlank()) add(it.rakeId.trim()) }
    }
    val rakesById = rakesState.value.associateBy { it.id.trim() }
    affectedRakeIds.forEach { rakeId ->
      val liveRake = rakesById[rakeId] ?: return@forEach
      val newEntry = cleanRoads.values.firstOrNull { it.rakeId.trim() == rakeId }
      val newTypes = newEntry?.itemSchedules?.values
        ?.map { com.example.model.RakeScheduleType.fromRaw(it) }
        ?.toSet()
        ?: emptySet()
      val otherSchedules = allSchedulesAfterSave.filterNot { it.id == dateStr || it.date == dateStr }
      val recomputedWithoutDate = RakeScheduleEngine.computeLastMaintenanceDates(
        rake = liveRake.copy(
          lastIaDate = if (liveRake.lastIaDate == dateStr) "" else liveRake.lastIaDate,
          lastIcDate = if (liveRake.lastIcDate == dateStr) "" else liveRake.lastIcDate,
          lastPohDate = if (liveRake.lastPohDate == dateStr) "" else liveRake.lastPohDate,
          lastMonthlyDate = if (liveRake.lastMonthlyDate == dateStr) "" else liveRake.lastMonthlyDate,
          lastQuarterlyDate = if (liveRake.lastQuarterlyDate == dateStr) "" else liveRake.lastQuarterlyDate,
          lastNinthMonthlyDate = if (liveRake.lastNinthMonthlyDate == dateStr) "" else liveRake.lastNinthMonthlyDate
        ),
        schedules = otherSchedules
      )
      val nextIa = if (com.example.model.RakeScheduleType.IA in newTypes) {
        RakeScheduleEngine.maxIsoDate(recomputedWithoutDate.lastIaDate, dateStr)
      } else if (liveRake.lastIaDate == dateStr) {
        recomputedWithoutDate.lastIaDate
      } else {
        RakeScheduleEngine.normalizeIsoDate(liveRake.lastIaDate)
      }
      val hasIcSchedule = com.example.model.RakeScheduleType.IC in newTypes ||
        com.example.model.RakeScheduleType.IC2 in newTypes
      val nextIc = if (hasIcSchedule) {
        RakeScheduleEngine.maxIsoDate(recomputedWithoutDate.lastIcDate, dateStr)
      } else if (liveRake.lastIcDate == dateStr) {
        recomputedWithoutDate.lastIcDate
      } else {
        RakeScheduleEngine.normalizeIsoDate(liveRake.lastIcDate)
      }
      val nextPoh = if (com.example.model.RakeScheduleType.POH in newTypes) {
        RakeScheduleEngine.maxIsoDate(recomputedWithoutDate.lastPohDate, dateStr)
      } else if (liveRake.lastPohDate == dateStr) {
        recomputedWithoutDate.lastPohDate
      } else {
        RakeScheduleEngine.normalizeIsoDate(liveRake.lastPohDate)
      }
      val nextMonthly = if (com.example.model.RakeScheduleType.MONTHLY in newTypes) {
        RakeScheduleEngine.maxIsoDate(recomputedWithoutDate.lastMonthlyDate, dateStr)
      } else if (liveRake.lastMonthlyDate == dateStr) {
        recomputedWithoutDate.lastMonthlyDate
      } else {
        RakeScheduleEngine.normalizeIsoDate(liveRake.lastMonthlyDate)
      }
      val nextQuarterly = if (com.example.model.RakeScheduleType.QUARTERLY in newTypes) {
        RakeScheduleEngine.maxIsoDate(recomputedWithoutDate.lastQuarterlyDate, dateStr)
      } else if (liveRake.lastQuarterlyDate == dateStr) {
        recomputedWithoutDate.lastQuarterlyDate
      } else {
        RakeScheduleEngine.normalizeIsoDate(liveRake.lastQuarterlyDate)
      }
      val nextNinthMonthly = if (com.example.model.RakeScheduleType.NINTH_MONTHLY in newTypes) {
        RakeScheduleEngine.maxIsoDate(recomputedWithoutDate.lastNinthMonthlyDate, dateStr)
      } else if (liveRake.lastNinthMonthlyDate == dateStr) {
        recomputedWithoutDate.lastNinthMonthlyDate
      } else {
        RakeScheduleEngine.normalizeIsoDate(liveRake.lastNinthMonthlyDate)
      }
      if (nextIa != liveRake.lastIaDate ||
        nextIc != liveRake.lastIcDate ||
        nextPoh != liveRake.lastPohDate ||
        nextMonthly != liveRake.lastMonthlyDate ||
        nextQuarterly != liveRake.lastQuarterlyDate ||
        nextNinthMonthly != liveRake.lastNinthMonthlyDate
      ) {
        runCatching {
          repository.saveRakeFormation(
            rake = liveRake.copy(
              lastIaDate = nextIa,
              lastIcDate = nextIc,
              lastPohDate = nextPoh,
              lastMonthlyDate = nextMonthly,
              lastQuarterlyDate = nextQuarterly,
              lastNinthMonthlyDate = nextNinthMonthly
            ),
            existingDocPresent = true,
            updatedByUid = _actorUid.value,
            updatedByName = _actorName.value
          )
        }.onFailure { err ->
          Log.w(TAG, "Non-fatal sync of last maintenance dates on rake $rakeId", err)
        }
      }
    }
  }

  /**
   * Reassigns road numbers (Road 1 / Road 2 / Road 3) of scheduled rakes for [date] when
   * morning shed placement differs from the prior day's plan. Strictly allowed for
   * ShiftIncharge, SSE, and Admin roles.
   */
  fun reassignDailyRakeScheduleRoads(
    date: LocalDate,
    updatedRoads: Map<MaintenanceRoad, RoadScheduleEntry>,
    remarksOverride: String? = null
  ) {
    val activeRole = currentAccess().role
    if (RakeScheduleEngine.isPastDateLocked(date, activeRole)) {
      _actionStatus.value = "Past date schedules are locked. Only Admin can modify past dates."
      return
    }
    if (!RakeScheduleEngine.canChangeScheduleRoads(activeRole)) {
      _actionStatus.value = "Only ShiftIncharge, SSE, or Admin can change road numbers of scheduled rakes."
      return
    }
    val dateStr = RakeScheduleEngine.documentId(date)
    val existingRecord = rakeSchedulesState.value.firstOrNull {
      it.id == dateStr || it.date == dateStr
    }
    val cleanRoads = RakeScheduleEngine.sanitizeAndDeduplicate(
      rawRoads = updatedRoads,
      allRakes = rakesState.value
    )
    val finalRemarks = (remarksOverride ?: existingRecord?.remarks.orEmpty()).trim().take(300)
    val record = DailyRakeScheduleRecord(
      id = dateStr,
      userId = depotId,
      date = dateStr,
      roads = cleanRoads,
      remarks = finalRemarks
    )
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.saveDailyRakeSchedule(
            record = record,
            existingDocPresent = existingRecord != null,
            updatedByUid = _actorUid.value,
            updatedByName = _actorName.value
          )
        }
        val cleanRoadsByEnum = buildMap<MaintenanceRoad, RoadScheduleEntry> {
          MaintenanceRoad.entries.forEach { road ->
            cleanRoads[road.name]?.let { put(road, it) }
          }
        }
        val summary = MaintenanceRoad.orderedForDisplay(cleanRoadsByEnum).mapNotNull { road ->
          cleanRoads[road.name]?.takeIf { it.rakeName.isNotBlank() }?.let { entry ->
            "${entry.displayShortLabel(road)}: ${entry.rakeName}"
          }
        }.joinToString(" · ").ifBlank { "No roads assigned" }
        _actionStatus.value = "Updated road numbers for $dateStr ($summary)."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to update road numbers: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  private fun currentLinkedStaff(): StaffMember? {
    val linkedId = currentUserProfile.value?.staffId?.trim().orEmpty()
    if (linkedId.isBlank()) return null
    val staff = (staffState.value as? UiState.Success)?.data ?: return null
    return staff.firstOrNull { it.id == linkedId }
  }

  fun logOnlineDefect(
    rake: RakeFormation,
    coach: RakeCoach,
    description: String,
    severity: DefectSeverity,
    photoBase64List: List<String> = emptyList()
  ) {
    val access = currentAccess()
    val linkedStaff = currentLinkedStaff()
    val currentAssignments = (assignmentsState.value as? UiState.Success)?.data ?: emptyList()
    if (!OnlineDefectEngine.canLogOnlineDefects(access, linkedStaff, currentAssignments)) {
      _actionStatus.value = "Only current Station Duty staff, Storemate, JE, SSE, ShiftIncharge, or Admin can log online defects."
      return
    }
    val cleanDescription = description.trim()
    if (cleanDescription.length < 2) {
      _actionStatus.value = "Please enter at least 2 characters describing the defect."
      return
    }
    val cleanPhotos = com.example.share.DefectPhotoCodec.sanitizePhotoBase64List(photoBase64List)
    val todayStr = LocalDate.now().toString()
    val reporterName = _actorName.value.trim().ifBlank {
      linkedStaff?.name ?: _userRole.value.label
    }
    val reporterRole = if (access.canLogDefects) {
      _userRole.value.label
    } else {
      "Station Duty Staff"
    }
    val record = OnlineDefectRecord(
      userId = depotId,
      date = todayStr,
      rakeId = rake.id.ifBlank { rake.rakeName },
      rakeName = rake.rakeName.trim().take(80),
      rakeCategory = rake.categoryEnum.name,
      coachNumber = coach.coachNumber.trim().take(24),
      coachRole = coach.coachRoleEnum.code,
      coachPosition = coach.position.coerceIn(1L, 32L),
      coachEndTag = coach.endTag.trim().take(16),
      defectDescription = cleanDescription.take(600),
      severity = severity.name,
      status = DefectStatus.OPEN.name,
      reportedByUid = _actorUid.value,
      reportedByName = reporterName.take(100),
      reportedByRole = reporterRole.take(40),
      photoBase64List = cleanPhotos
    )
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.addOnlineDefect(record)
        }
        val photoNote = when (cleanPhotos.size) {
          0 -> ""
          1 -> " with 1 photo"
          else -> " with ${cleanPhotos.size} photos"
        }
        _actionStatus.value = "Logged ${severity.label.lowercase()} defect on ${rake.rakeName} · Coach ${coach.coachNumber}$photoNote."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to log defect: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun resolveOrReopenOnlineDefect(
    defect: OnlineDefectRecord,
    resolve: Boolean,
    resolutionNotes: String = ""
  ) {
    val access = currentAccess()
    val linkedStaff = currentLinkedStaff()
    if (!OnlineDefectEngine.canUpdateDefect(defect, _actorUid.value, access, linkedStaff)) {
      _actionStatus.value = "Admin role permission for Job Card & closing defects is required."
      return
    }
    val nextStatus = if (resolve) DefectStatus.RESOLVED else DefectStatus.OPEN
    val resolverName = _actorName.value.trim().ifBlank { _userRole.value.label }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.updateOnlineDefect(
            defectId = defect.id,
            defectDescription = defect.defectDescription,
            severity = defect.severityEnum,
            status = nextStatus,
            resolvedByUid = if (resolve) _actorUid.value else "",
            resolvedByName = if (resolve) resolverName else "",
            resolutionNotes = if (resolve) resolutionNotes.trim().take(400) else ""
          )
        }
        _actionStatus.value = if (resolve) {
          "Marked defect on Coach ${defect.coachNumber} as Resolved."
        } else {
          "Reopened defect on Coach ${defect.coachNumber}."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to update defect: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun archiveOnlineDefectsToJobCard(
    defects: List<OnlineDefectRecord>,
    scheduleDate: LocalDate,
    section: JobCardSection
  ) {
    val access = currentAccess()
    if (!OnlineDefectEngine.canArchiveToJobCard(access)) {
      _actionStatus.value = "Your role is not permitted to add online defects to Job Card. Ask Admin to enable it in Roles Manager."
      return
    }
    val targets = defects.filter { it.id.isNotBlank() && it.isOpen }
    if (targets.isEmpty()) {
      _actionStatus.value = "Select at least one active remark to add to Job Card."
      return
    }
    val scheduleDateIso = scheduleDate.toString()
    val displayDate = scheduleDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    val actorName = _actorName.value.trim().ifBlank { _userRole.value.label }
    val note = "Added to ${section.label} Job Card (Schedule $displayDate)"
    viewModelScope.launch {
      _isBusy.value = true
      try {
        var archivedCount = 0
        withContext(NonCancellable) {
          targets.forEach { defect ->
            repository.updateOnlineDefect(
              defectId = defect.id,
              defectDescription = defect.defectDescription,
              severity = defect.severityEnum,
              status = DefectStatus.ATTENDED_IN_SHED,
              resolvedByUid = _actorUid.value,
              resolvedByName = actorName,
              resolutionNotes = note,
              attendedScheduleDate = scheduleDateIso,
              attendedJobCardSection = section.name
            )
            archivedCount += 1
          }
        }
        val label = if (archivedCount == 1) "remark" else "remarks"
        _actionStatus.value = "Added $archivedCount $label to ${section.label} Job Card ($displayDate)."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to archive remarks to Job Card: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun deleteOnlineDefect(defect: OnlineDefectRecord) {
    if (!OnlineDefectEngine.canDeleteDefect(currentAccess())) {
      _actionStatus.value = "Shift Incharge or above Full Control is required to delete defect records."
      return
    }
    if (defect.id.isBlank()) return
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.deleteOnlineDefect(defect.id)
        }
        _actionStatus.value = "Deleted defect record on Coach ${defect.coachNumber}."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to delete defect: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun buildAiContextSummary(): String {
    val date = _selectedDate.value
    val prevDate = date.minusDays(1)
    val today = LocalDate.now()
    val dateStr = date.toString()
    val prevDateStr = prevDate.toString()
    val staff = (staffState.value as? UiState.Success)?.data ?: emptyList()
    val assignments = (assignmentsState.value as? UiState.Success)?.data ?: emptyList()
    val leaves = (leavesState.value as? UiState.Success)?.data ?: emptyList()
    val rakes = rakesState.value
    val role = _userRole.value
    val actorName = _actorName.value
    val profile = currentUserProfile.value

    val coverage = ShiftSchedulerEngine.computeDutyDayCoverage(date, assignments)
    val onLeaveToday = leaves.filter { it.isBlockingDate(dateStr) }
      .distinctBy { it.staffId }
      .map { "${it.staffName} (${it.leaveType})" }
    val onRestToday = staff.filter { it.restDayEnum.dayOfWeek == date.dayOfWeek }.map { it.name }
    val dutyAssignments = assignments.filter {
      val sType = ShiftType.fromRaw(it.shiftType)
      it.date == sType.startDateForDutyDate(date).toString()
    }
    val pendingLeaves = leaves.count { it.statusEnum == LeaveStatus.PENDING }
    val pendingDrafts = dutyDraftsState.value.count { it.statusEnum == DutyDraftStatus.PENDING }
    val pendingBalances = leaveAccountsState.value.count { it.pendingLapStatusEnum == LapUpdateStatus.PENDING }
    val trainingDueCount = staff.count { it.hasTrainingDue }

    return buildString {
      appendLine("Signed-in User: $actorName (Role: ${role.label})")
      appendLine("Selected Duty Date: $dateStr (${date.dayOfWeek}) — Cycle: $prevDateStr 22/06 + $dateStr 06/14, 14/22, 08/17")
      appendLine("Total Staff: ${staff.size} (${staff.count { !it.isSupervisory }} duty staff, ${staff.count { it.isPointsman }} Pointsmen, $trainingDueCount with Training Due date)")
      appendLine("Depot Rake Fleet: ${rakes.size} rakes (${rakes.count { it.tcasFitted }} TCAS fitted)")
      appendLine("Pending Approvals: Leaves=$pendingLeaves, DutyDrafts=$pendingDrafts, BalanceUpdates=$pendingBalances")
      appendLine("Shift Coverage:")
      coverage.forEach { c ->
        if (c.shiftType.isGeneralShift) {
          appendLine("- ${c.shiftType.code} General Shift: ${c.shedFilled}/0-3")
        } else {
          val stLabel = c.shiftType.stationArea?.label ?: "Station"
          appendLine("- ${c.shiftType.code}: PM ${c.pointsmanFilled}/1, Shed ${c.shedFilled}/3-5, $stLabel ${c.stationFilled}/2" +
            if (c.medActive) ", MED ${c.medFilled}/1" else "")
        }
      }
      appendLine("On Leave (Duty Cycle): ${if (onLeaveToday.isEmpty()) "None" else onLeaveToday.joinToString(", ")}")
      appendLine("Weekly Rest Today: ${if (onRestToday.isEmpty()) "None" else onRestToday.joinToString(", ")}")
      appendLine("Assigned Slots in Duty Cycle (${dutyAssignments.size}): " +
        dutyAssignments.joinToString("; ") { "${it.date}/${it.shiftType}/${it.dutyArea}:${it.staffName}${if (it.isEmergencyOverride) "[OVR]" else ""}" })

      val linkedId = profile?.staffId?.trim().orEmpty()
      if (role == UserRole.TECHNICIAN && linkedId.isNotBlank()) {
        val linkedStaff = staff.firstOrNull { it.id == linkedId }
        if (linkedStaff != null) {
          val account = leaveAccountsState.value.firstOrNull { it.staffId == linkedId || it.id == linkedId }
          val balance = LeaveBalanceEngine.computeBalanceSummary(
            staff = linkedStaff,
            year = today.year,
            account = account,
            allLeaves = leaves,
            allAssignments = assignments
          )
          val upcoming = LeaveBalanceEngine.buildUpcomingDutiesForStaff(
            staff = linkedStaff,
            baseToday = today,
            allAssignments = assignments,
            allLeaves = leaves
          )
          appendLine("Personal Staff Profile: #${linkedStaff.serialNo} ${linkedStaff.name} (${linkedStaff.designationEnum.label}, Rest=${linkedStaff.restDayEnum.label})")
          appendLine("Personal Leave Balances (${today.year}): CL Remaining=${balance.clRemaining}/${balance.clEntitlement}, LAP Balance=${balance.lapRemaining}, LHAP Balance=${balance.lhapRemaining}, Special CR=${balance.specialRemaining}")
          appendLine("Personal Tomorrow's Duties (${upcoming.tomorrowDutyDate}): " +
            if (upcoming.tomorrowDuties.isEmpty()) "None assigned"
            else upcoming.tomorrowDuties.joinToString("; ") { "${it.shiftType.code} ${it.dutyArea.label} (${it.assignment.date})" })
        }
      }
    }
  }

  fun addShiftHandoverNote(
    date: LocalDate,
    fromShift: ShiftType,
    priority: ShiftNotePriority,
    note: String,
    authorNameOverride: String = ""
  ) {
    val role = _userRole.value
    if (!ShiftHandoverEngine.canAccessShiftHandover(role)) {
      _actionStatus.value = "Shift Handover notes are restricted to ShiftIncharge, SSE, and Admin."
      return
    }
    if (!depotSettingsState.value.shiftHandoverAndShuntingEnabled) {
      _actionStatus.value = "Shift Handover & Shunting Log is currently disabled by Admin in Roles Manager."
      return
    }
    val cleanNote = note.trim()
    if (cleanNote.isBlank()) {
      _actionStatus.value = "Please enter shift handover notes before saving."
      return
    }
    val safeFrom = if (fromShift in ShiftHandoverEngine.OPERATIONAL_SHIFTS) fromShift else ShiftType.SHIFT_06_14
    val toShift = ShiftHandoverEngine.nextShift(safeFrom)
    val authorName = authorNameOverride.trim().ifBlank { _actorName.value.trim() }.ifBlank { role.label }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.addShiftHandover(
            ShiftHandoverRecord(
              userId = depotId,
              date = date.toString(),
              fromShift = safeFrom.name,
              toShift = toShift.name,
              priority = priority.name,
              note = cleanNote.take(1000),
              createdByUid = _actorUid.value,
              createdByName = authorName.take(100)
            )
          )
        }
        _actionStatus.value = "Shift handover note posted (${safeFrom.code} → ${toShift.code})."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to save handover note: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun acknowledgeShiftHandover(
    record: ShiftHandoverRecord,
    acknowledgerNameOverride: String = ""
  ) {
    val role = _userRole.value
    if (!ShiftHandoverEngine.canAccessShiftHandover(role)) {
      _actionStatus.value = "Only ShiftIncharge, SSE, or Admin can acknowledge shift handovers."
      return
    }
    if (!depotSettingsState.value.shiftHandoverAndShuntingEnabled) {
      _actionStatus.value = "Shift Handover & Shunting Log is currently disabled by Admin in Roles Manager."
      return
    }
    val nextUid = if (record.isAcknowledged) "" else _actorUid.value
    val nextName = if (record.isAcknowledged) {
      ""
    } else {
      acknowledgerNameOverride.trim().ifBlank { _actorName.value.trim() }.ifBlank { role.label }
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.acknowledgeShiftHandover(
            handoverId = record.id,
            ackByUid = nextUid,
            ackByName = nextName
          )
        }
        _actionStatus.value = if (nextUid.isBlank()) {
          "Shift handover acknowledgment cleared."
        } else {
          "Shift handover acknowledged by $nextName."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to update handover status: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun deleteShiftHandover(handoverId: String) {
    val role = _userRole.value
    if (!ShiftHandoverEngine.canAccessShiftHandover(role)) {
      _actionStatus.value = "Only ShiftIncharge, SSE, or Admin can delete handover notes."
      return
    }
    if (!depotSettingsState.value.shiftHandoverAndShuntingEnabled) {
      _actionStatus.value = "Shift Handover & Shunting Log is currently disabled by Admin in Roles Manager."
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.deleteShiftHandover(handoverId)
        }
        _actionStatus.value = "Shift handover note deleted."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to delete handover note: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun saveShuntingInstruction(
    date: LocalDate,
    shiftType: ShiftType,
    priority: ShiftNotePriority,
    instructions: String,
    existingId: String = ""
  ) {
    val role = _userRole.value
    if (!ShiftHandoverEngine.canManageShuntingInstructions(role)) {
      _actionStatus.value = "Only SSE and Admin can add or edit shunting instructions."
      return
    }
    if (!depotSettingsState.value.shiftHandoverAndShuntingEnabled) {
      _actionStatus.value = "Shift Handover & Shunting Log is currently disabled by Admin in Roles Manager."
      return
    }
    val cleanText = instructions.trim()
    if (cleanText.isBlank()) {
      _actionStatus.value = "Please enter shunting instructions before saving."
      return
    }
    val safeShift = if (shiftType in ShiftHandoverEngine.OPERATIONAL_SHIFTS) shiftType else ShiftType.SHIFT_06_14
    val authorName = _actorName.value.trim().ifBlank { role.label }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.saveShuntingInstruction(
            record = ShuntingInstructionRecord(
              id = existingId.trim(),
              userId = depotId,
              date = date.toString(),
              shiftType = safeShift.name,
              priority = priority.name,
              instructions = cleanText.take(1200),
              createdByUid = _actorUid.value,
              createdByName = authorName.take(100),
              createdByRole = role.name
            ),
            existingDocPresent = existingId.isNotBlank()
          )
        }
        _actionStatus.value = if (existingId.isBlank()) {
          "Shunting instruction posted for $date (${safeShift.code} shift)."
        } else {
          "Shunting instruction updated for $date (${safeShift.code} shift)."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to save shunting instruction: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun toggleShuntingInstructionCompleted(
    record: ShuntingInstructionRecord,
    completerNameOverride: String = ""
  ) {
    val role = _userRole.value
    if (!ShiftHandoverEngine.canAccessShiftHandover(role)) {
      _actionStatus.value = "Only ShiftIncharge, SSE, or Admin can update shunting status."
      return
    }
    if (!depotSettingsState.value.shiftHandoverAndShuntingEnabled) {
      _actionStatus.value = "Shift Handover & Shunting Log is currently disabled by Admin in Roles Manager."
      return
    }
    val nextUid = if (record.isCompleted) "" else _actorUid.value
    val nextName = if (record.isCompleted) {
      ""
    } else {
      completerNameOverride.trim().ifBlank { _actorName.value.trim() }.ifBlank { role.label }
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.setShuntingInstructionCompleted(
            instructionId = record.id,
            completedByUid = nextUid,
            completedByName = nextName
          )
        }
        _actionStatus.value = if (nextUid.isBlank()) {
          "Shunting instruction reopened."
        } else {
          "Shunting instruction marked done by $nextName."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to update shunting status: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun deleteShuntingInstruction(instructionId: String) {
    val role = _userRole.value
    if (!ShiftHandoverEngine.canManageShuntingInstructions(role)) {
      _actionStatus.value = "Only SSE and Admin can delete shunting instructions."
      return
    }
    if (!depotSettingsState.value.shiftHandoverAndShuntingEnabled) {
      _actionStatus.value = "Shift Handover & Shunting Log is currently disabled by Admin in Roles Manager."
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.deleteShuntingInstruction(instructionId)
        }
        _actionStatus.value = "Shunting instruction deleted."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to delete shunting instruction: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun forwardShiftHandoverToNextShift(
    record: ShiftHandoverRecord,
    activeShiftDate: LocalDate,
    activeShift: ShiftType,
    forwarderNameOverride: String = ""
  ) {
    val role = _userRole.value
    if (!ShiftHandoverEngine.canAccessShiftHandover(role)) {
      _actionStatus.value = "Only ShiftIncharge, SSE, or Admin can forward shift handover notes."
      return
    }
    if (!depotSettingsState.value.shiftHandoverAndShuntingEnabled) {
      _actionStatus.value = "Shift Handover & Shunting Log is currently disabled by Admin in Roles Manager."
      return
    }
    val (nextDate, nextShift) = ShiftHandoverEngine.nextShiftDateAndType(activeShiftDate, activeShift)
    val forwarderName = forwarderNameOverride.trim().ifBlank { _actorName.value.trim() }.ifBlank { role.label }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.forwardShiftHandover(
            handoverId = record.id,
            targetDate = nextDate.toString(),
            targetShift = nextShift.name,
            forwardedByUid = _actorUid.value,
            forwardedByName = forwarderName.take(100)
          )
        }
        _actionStatus.value = "Handover forwarded to ${nextShift.code} shift ($nextDate)."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to forward handover note: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun forwardShuntingInstructionToNextShift(
    record: ShuntingInstructionRecord,
    activeShiftDate: LocalDate,
    activeShift: ShiftType,
    forwarderNameOverride: String = ""
  ) {
    val role = _userRole.value
    if (!ShiftHandoverEngine.canAccessShiftHandover(role)) {
      _actionStatus.value = "Only ShiftIncharge, SSE, or Admin can forward shunting instructions."
      return
    }
    if (!depotSettingsState.value.shiftHandoverAndShuntingEnabled) {
      _actionStatus.value = "Shift Handover & Shunting Log is currently disabled by Admin in Roles Manager."
      return
    }
    val (nextDate, nextShift) = ShiftHandoverEngine.nextShiftDateAndType(activeShiftDate, activeShift)
    val forwarderName = forwarderNameOverride.trim().ifBlank { _actorName.value.trim() }.ifBlank { role.label }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        withContext(NonCancellable) {
          repository.forwardShuntingInstruction(
            instructionId = record.id,
            targetDate = nextDate.toString(),
            targetShift = nextShift.name,
            forwardedByUid = _actorUid.value,
            forwardedByName = forwarderName.take(100)
          )
        }
        _actionStatus.value = "Shunting instruction forwarded to ${nextShift.code} shift ($nextDate)."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _actionStatus.value = "Failed to forward shunting instruction: ${e.localizedMessage ?: "Error"}"
      } finally {
        _isBusy.value = false
      }
    }
  }

  private fun unwrapFirestoreError(error: Throwable): Throwable {
    val firestoreError = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    return firestoreError ?: error
  }

  private companion object {
    const val TAG = "RosterViewModel"
  }
}
