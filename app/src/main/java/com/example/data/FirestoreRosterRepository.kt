package com.example.data

import android.content.Context
import com.example.R
import com.example.auth.DepotRoleManager
import com.example.model.AppReleaseConfig
import com.example.model.DepotSettings
import com.example.model.DepotUserProfile
import com.example.model.DutyApprovalRequest
import com.example.model.DutyDateLock
import com.example.model.DutyDraftStatus
import com.example.model.DutyPermissionRecord
import com.example.model.EmergencyOverrideLog
import com.example.model.IMPORTANT_DEPOT_CONTACTS
import com.example.model.ImportantContact
import com.example.model.JobCardSection
import com.example.domain.RakeFormationEngine
import com.example.model.CoachRole
import com.example.model.DefectSeverity
import com.example.model.DefectStatus
import com.example.model.DailyRakeScheduleRecord
import com.example.model.LeaveRecord
import com.example.model.LeaveStatus
import com.example.model.LeaveType
import com.example.model.MaintenanceRoad
import com.example.model.OnlineDefectRecord
import com.example.model.RakeCategory
import com.example.model.RakeCoach
import com.example.model.RakeFormation
import com.example.model.RakePositionRecord
import com.example.model.RakePositionSession
import com.example.model.RakeScheduleApprovalRequest
import com.example.model.REFERENCE_WEEK_DAYS
import com.example.model.ReferenceSlotEntry
import com.example.model.ReferenceWeekDay
import com.example.model.RoadScheduleEntry
import com.example.model.RoleAccessPolicy
import com.example.model.RoleInvite
import com.example.model.ScheduleGranularity
import com.example.model.ShiftHandoverRecord
import com.example.model.ShiftNotePriority
import com.example.model.ShiftSlotAssignment
import com.example.model.ShuntingInstructionRecord
import com.example.model.StaffLeaveAccount
import com.example.model.StaffMember
import com.example.model.UserRole
import com.example.model.WeeklyRestDay
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

class FirestoreRosterRepository(private val db: FirebaseFirestore) : RosterRepository {

  constructor(context: Context) : this(FirestoreProvider.getInstance(context))

  private val auth = Firebase.auth
  private val depotId = DepotRoleManager.SHARED_DEPOT_ID
  private fun depotDoc() = db.collection("depots").document(depotId)

  private fun requireAuthUid(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing shared depot Firestore.")
  }

  /**
   * Reads a single document with a short timeout, seamlessly falling back to the on-disk
   * Firestore persistent cache when offline or experiencing a poor/intermittent connection.
   */
  private suspend fun DocumentReference.getOfflineAware(timeoutMs: Long = 2_500L): DocumentSnapshot? {
    val defaultSnap = try {
      withTimeoutOrNull(timeoutMs) {
        get(Source.DEFAULT).await()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
        throw e
      }
      null
    }
    if (defaultSnap != null) return defaultSnap
    return runCatching { get(Source.CACHE).await() }.getOrNull()
  }

  private suspend fun DocumentReference.existsOfflineAware(): Boolean =
    getOfflineAware()?.exists() == true

  /**
   * Firestore offline persistence commits mutations into the local persistent disk queue
   * immediately (updating all active UI snapshot listeners within milliseconds), while the
   * returned Task only completes once the remote server acknowledges the write.
   *
   * Waiting briefly allows fast server confirmation and immediate permission/validation feedback
   * when online, while returning cleanly without freezing the UI when offline or on a poor link.
   * Any delayed server rejection upon reconnection is logged via [handleFirestoreError].
   */
  private suspend fun Task<Void>.awaitLocalOrServer(
    operationType: OperationType,
    path: String,
    timeoutMs: Long = 2_500L
  ) {
    addOnFailureListener { error ->
      if (auth.currentUser != null) {
        handleFirestoreError(error, operationType, path)
      }
    }
    withTimeoutOrNull(timeoutMs) {
      await()
    }
  }

  override fun observeSyncMetadata(depotId: String): Flow<FirestoreCacheSnapshotState> = flow {
    requireAuthUid()
    val depotRef = db.collection("depots").document(depotId)
    val staffMetaFlow = depotRef.collection("staff")
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap -> snap.metadata.isFromCache to snap.metadata.hasPendingWrites() }
      .catch { emit(true to false) }
    val assignmentsMetaFlow = depotRef.collection("assignments")
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap -> snap.metadata.isFromCache to snap.metadata.hasPendingWrites() }
      .catch { emit(true to false) }
    val leavesMetaFlow = depotRef.collection("leaves")
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap -> snap.metadata.isFromCache to snap.metadata.hasPendingWrites() }
      .catch { emit(true to false) }
    val rakeDraftsMetaFlow = depotRef.collection("rakeDrafts")
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap -> snap.metadata.isFromCache to snap.metadata.hasPendingWrites() }
      .catch { emit(true to false) }
    val rakeSchedulesMetaFlow = depotRef.collection("rakeSchedules")
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap -> snap.metadata.isFromCache to snap.metadata.hasPendingWrites() }
      .catch { emit(true to false) }

    emitAll(
      combine(
        staffMetaFlow,
        assignmentsMetaFlow,
        leavesMetaFlow,
        rakeDraftsMetaFlow,
        rakeSchedulesMetaFlow
      ) { staffMeta, assignMeta, leaveMeta, rakeDraftMeta, rakeSchedMeta ->
        val isFromCache = staffMeta.first || assignMeta.first || leaveMeta.first || rakeDraftMeta.first || rakeSchedMeta.first
        val hasPendingWrites = staffMeta.second || assignMeta.second || leaveMeta.second || rakeDraftMeta.second || rakeSchedMeta.second
        FirestoreCacheSnapshotState(
          isFromCache = isFromCache,
          hasPendingWrites = hasPendingWrites,
          lastServerSyncEpochMs = if (!isFromCache && !hasPendingWrites) System.currentTimeMillis() else null
        )
      }
    )
  }

  override suspend fun waitForPendingSync() {
    if (auth.currentUser == null) return
    runCatching {
      withTimeoutOrNull(8_000L) {
        db.waitForPendingWrites().await()
      }
    }
  }

  override fun observeStaff(depotId: String): Flow<List<StaffMember>> = flow {
    requireAuthUid()
    val col = db.collection("depots").document(depotId).collection("staff")
    emitAll(
      col.snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            StaffMember::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
          ).sortedBy { it.serialNo }
        }
        .catch { error ->
          logStreamError(error, OperationType.LIST, col.path)
          throw error
        }
    )
  }

  override fun observeAssignments(depotId: String): Flow<List<ShiftSlotAssignment>> = flow {
    requireAuthUid()
    val col = db.collection("depots").document(depotId).collection("assignments")
    emitAll(
      col.snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            ShiftSlotAssignment::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
          )
        }
        .catch { error ->
          logStreamError(error, OperationType.LIST, col.path)
          throw error
        }
    )
  }

  override fun observeLeaves(depotId: String): Flow<List<LeaveRecord>> = flow {
    requireAuthUid()
    val col = db.collection("depots").document(depotId).collection("leaves")
    emitAll(
      col.snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            LeaveRecord::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
          ).sortedByDescending { it.startDate }
        }
        .catch { error ->
          logStreamError(error, OperationType.LIST, col.path)
          throw error
        }
    )
  }

  override fun observeOverrides(depotId: String): Flow<List<EmergencyOverrideLog>> = flow {
    requireAuthUid()
    val col = db.collection("depots").document(depotId).collection("overrides")
    emitAll(
      col.snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            EmergencyOverrideLog::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
          ).sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .catch { error ->
          logStreamError(error, OperationType.LIST, col.path)
          throw error
        }
    )
  }

  override fun observeDutyDrafts(depotId: String): Flow<List<DutyApprovalRequest>> = flow {
    requireAuthUid()
    val col = db.collection("depots").document(depotId).collection("dutyDrafts")
    emitAll(
      col.snapshots()
        .map { snapshot ->
          snapshot.documents.mapNotNull { doc ->
            runCatching { doc.toSafeDutyApprovalRequest() }
              .onFailure { android.util.Log.w("FirestoreRosterRepo", "Skipping malformed dutyDraft doc ${doc.id}", it) }
              .getOrNull()
          }.sortedWith(
            compareBy<DutyApprovalRequest>(
              { it.statusEnum != DutyDraftStatus.PENDING },
              { it.dutyDate }
            )
          )
        }
        .catch { error ->
          logStreamError(error, OperationType.LIST, col.path)
          throw error
        }
    )
  }

  override fun observeDutyLocks(depotId: String): Flow<List<DutyDateLock>> = flow {
    requireAuthUid()
    val col = db.collection("depots").document(depotId).collection("dutyLocks")
    emitAll(
      col.snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            DutyDateLock::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
          )
        }
        .catch { error ->
          logStreamError(error, OperationType.LIST, col.path)
          throw error
        }
    )
  }

  override fun observeReferenceWeek(depotId: String): Flow<List<ReferenceWeekDay>> = flow {
    requireAuthUid()
    val col = db.collection("depots").document(depotId).collection("referenceWeek")
    emitAll(
      col.snapshots()
        .map { snapshot ->
          snapshot.documents.mapNotNull { doc ->
            runCatching { doc.toSafeReferenceWeekDay() }
              .onFailure {
                android.util.Log.w("FirestoreRosterRepo", "Skipping malformed referenceWeek doc ${doc.id}", it)
              }
              .getOrNull()
          }.sortedBy { REFERENCE_WEEK_DAYS.indexOf(it.dayOfWeekEnum) }
        }
        .catch { error ->
          logStreamError(error, OperationType.LIST, col.path)
          throw error
        }
    )
  }

  override fun observeUserProfile(uid: String): Flow<DepotUserProfile?> = flow {
    requireAuthUid()
    val docRef = depotDoc().collection("userRoles").document(uid)
    emitAll(
      docRef.snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(
              DepotUserProfile::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
          } else {
            null
          }
        }
        .catch { error ->
          logStreamError(error, OperationType.GET, docRef.path)
          throw error
        }
    )
  }

  override fun observeDepotSettings(depotId: String): Flow<DepotSettings> = flow {
    requireAuthUid()
    val docRef = db.collection("depots").document(depotId).collection("settings").document("config")
    emitAll(
      docRef.snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            val base = runCatching {
              snapshot.toObject(
                DepotSettings::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
              )
            }.getOrNull() ?: DepotSettings(
              id = snapshot.id,
              allowTechnicianShare = snapshot.getBoolean("allowTechnicianShare") ?: true,
              showShunterForTechnicians = snapshot.getBoolean("showShunterForTechnicians") ?: false,
              includeShunterInExport = snapshot.getBoolean("includeShunterInExport") ?: false,
              importantContactsInitialized = snapshot.getBoolean("importantContactsInitialized") ?: false,
              rakesInitialized = snapshot.getBoolean("rakesInitialized") ?: false,
              rakesSchemaVersion = snapshot.getLong("rakesSchemaVersion") ?: 0L,
              shiftInchargeSelectorEnabled = snapshot.getBoolean("shiftInchargeSelectorEnabled") ?: true,
              shiftHandoverAndShuntingEnabled = snapshot.getBoolean("shiftHandoverAndShuntingEnabled") ?: true,
              showKzjRakesInPositionShare = snapshot.getBoolean("showKzjRakesInPositionShare") ?: false,
              activeShiftInchargeShiftKey = snapshot.getString("activeShiftInchargeShiftKey").orEmpty(),
              activeShiftInchargeStaffId = snapshot.getString("activeShiftInchargeStaffId").orEmpty(),
              activeShiftInchargeName = snapshot.getString("activeShiftInchargeName").orEmpty(),
              activeShiftInchargeDesignation = snapshot.getString("activeShiftInchargeDesignation").orEmpty(),
              updatedByUid = snapshot.getString("updatedByUid").orEmpty()
            )
            val parsedAccess = parseRoleMenuAccessFromSnapshot(snapshot.get("roleMenuAccess"))
            val parsedJobCard = parseRoleJobCardAccessFromSnapshot(snapshot.get("roleJobCardAccess"))
            val selectorEnabled = snapshot.getBoolean("shiftInchargeSelectorEnabled") ?: true
            val handoverEnabled = snapshot.getBoolean("shiftHandoverAndShuntingEnabled") ?: true
            val showKzjInShare = snapshot.getBoolean("showKzjRakesInPositionShare") ?: false
            base.copy(
              roleMenuAccess = parsedAccess,
              roleJobCardAccess = parsedJobCard,
              shiftInchargeSelectorEnabled = selectorEnabled,
              shiftHandoverAndShuntingEnabled = handoverEnabled,
              showKzjRakesInPositionShare = showKzjInShare
            )
          } else {
            DepotSettings()
          }
        }
        .catch { error ->
          logStreamError(error, OperationType.GET, docRef.path)
          throw error
        }
    )
  }

  private fun parseRoleMenuAccessFromSnapshot(raw: Any?): Map<String, Map<String, String>> {
    val outer = raw as? Map<*, *> ?: return emptyMap()
    val parsed = linkedMapOf<String, Map<String, String>>()
    outer.forEach { (roleKey, menuValue) ->
      val roleName = roleKey as? String ?: return@forEach
      val inner = menuValue as? Map<*, *> ?: return@forEach
      val menuMap = linkedMapOf<String, String>()
      inner.forEach { (menuKey, levelValue) ->
        val menuName = menuKey as? String ?: return@forEach
        val levelName = levelValue as? String ?: return@forEach
        menuMap[menuName] = levelName
      }
      if (menuMap.isNotEmpty()) {
        parsed[roleName] = menuMap
      }
    }
    return RoleAccessPolicy.sanitizeRoleAccessMap(parsed)
  }

  private fun parseRoleJobCardAccessFromSnapshot(raw: Any?): Map<String, Boolean> {
    val map = raw as? Map<*, *> ?: return emptyMap()
    val parsed = linkedMapOf<String, Boolean>()
    map.forEach { (roleKey, flagValue) ->
      val roleName = roleKey as? String ?: return@forEach
      val allowed = flagValue as? Boolean ?: return@forEach
      parsed[roleName] = allowed
    }
    return RoleAccessPolicy.sanitizeJobCardAccessMap(parsed)
  }

  override suspend fun updateAllowTechnicianShare(allowed: Boolean, updatedByUid: String) {
    requireAuthUid()
    val docRef = depotDoc().collection("settings").document("config")
    val actorUid = updatedByUid.trim().take(128).ifBlank { requireAuthUid() }
    try {
      val exists = docRef.existsOfflineAware()
      if (exists) {
        docRef.update(
          mapOf(
            "allowTechnicianShare" to allowed,
            "updatedByUid" to actorUid,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
      } else {
        docRef.set(
          mapOf(
            "allowTechnicianShare" to allowed,
            "showShunterForTechnicians" to false,
            "includeShunterInExport" to false,
            "updatedByUid" to actorUid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.CREATE, docRef.path)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      logStreamError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  override suspend fun updateShunterSettings(
    showForTechnicians: Boolean,
    includeInExport: Boolean,
    updatedByUid: String
  ) {
    requireAuthUid()
    val docRef = depotDoc().collection("settings").document("config")
    val actorUid = updatedByUid.trim().take(128).ifBlank { requireAuthUid() }
    try {
      val exists = docRef.existsOfflineAware()
      if (exists) {
        docRef.update(
          mapOf(
            "showShunterForTechnicians" to showForTechnicians,
            "includeShunterInExport" to includeInExport,
            "updatedByUid" to actorUid,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
      } else {
        docRef.set(
          mapOf(
            "allowTechnicianShare" to true,
            "showShunterForTechnicians" to showForTechnicians,
            "includeShunterInExport" to includeInExport,
            "updatedByUid" to actorUid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.CREATE, docRef.path)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      logStreamError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  override suspend fun updateRoleMenuAccess(
    roleMenuAccess: Map<String, Map<String, String>>,
    roleJobCardAccess: Map<String, Boolean>,
    updatedByUid: String
  ) {
    requireAuthUid()
    val docRef = depotDoc().collection("settings").document("config")
    val actorUid = updatedByUid.trim().take(128).ifBlank { requireAuthUid() }
    val cleanAccess = RoleAccessPolicy.sanitizeRoleAccessMap(roleMenuAccess)
    val cleanJobCard = RoleAccessPolicy.sanitizeJobCardAccessMap(roleJobCardAccess)
    try {
      val exists = docRef.existsOfflineAware()
      if (exists) {
        docRef.update(
          mapOf(
            "roleMenuAccess" to cleanAccess,
            "roleJobCardAccess" to cleanJobCard,
            "updatedByUid" to actorUid,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
      } else {
        docRef.set(
          mapOf(
            "allowTechnicianShare" to true,
            "showShunterForTechnicians" to false,
            "includeShunterInExport" to false,
            "roleMenuAccess" to cleanAccess,
            "roleJobCardAccess" to cleanJobCard,
            "updatedByUid" to actorUid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.CREATE, docRef.path)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  override suspend fun updateShiftInchargeSelectorEnabled(enabled: Boolean, updatedByUid: String) {
    requireAuthUid()
    val docRef = depotDoc().collection("settings").document("config")
    val actorUid = updatedByUid.trim().take(128).ifBlank { requireAuthUid() }
    try {
      val exists = docRef.existsOfflineAware()
      if (exists) {
        docRef.update(
          mapOf(
            "shiftInchargeSelectorEnabled" to enabled,
            "updatedByUid" to actorUid,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
      } else {
        docRef.set(
          mapOf(
            "allowTechnicianShare" to true,
            "showShunterForTechnicians" to false,
            "includeShunterInExport" to false,
            "shiftInchargeSelectorEnabled" to enabled,
            "updatedByUid" to actorUid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.CREATE, docRef.path)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  override suspend fun updateShiftHandoverAndShuntingEnabled(enabled: Boolean, updatedByUid: String) {
    requireAuthUid()
    val docRef = depotDoc().collection("settings").document("config")
    val actorUid = updatedByUid.trim().take(128).ifBlank { requireAuthUid() }
    try {
      val exists = docRef.existsOfflineAware()
      if (exists) {
        docRef.update(
          mapOf(
            "shiftHandoverAndShuntingEnabled" to enabled,
            "updatedByUid" to actorUid,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
      } else {
        docRef.set(
          mapOf(
            "allowTechnicianShare" to true,
            "showShunterForTechnicians" to false,
            "includeShunterInExport" to false,
            "shiftHandoverAndShuntingEnabled" to enabled,
            "updatedByUid" to actorUid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.CREATE, docRef.path)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  override suspend fun updateShowKzjRakesInPositionShare(enabled: Boolean, updatedByUid: String) {
    requireAuthUid()
    val docRef = depotDoc().collection("settings").document("config")
    val actorUid = updatedByUid.trim().take(128).ifBlank { requireAuthUid() }
    try {
      val exists = docRef.existsOfflineAware()
      if (exists) {
        docRef.update(
          mapOf(
            "showKzjRakesInPositionShare" to enabled,
            "updatedByUid" to actorUid,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
      } else {
        docRef.set(
          mapOf(
            "allowTechnicianShare" to true,
            "showShunterForTechnicians" to false,
            "includeShunterInExport" to false,
            "showKzjRakesInPositionShare" to enabled,
            "updatedByUid" to actorUid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.CREATE, docRef.path)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  override suspend fun updateActiveShiftIncharge(
    shiftKey: String,
    staffId: String,
    staffName: String,
    designation: String,
    updatedByUid: String
  ) {
    requireAuthUid()
    val docRef = depotDoc().collection("settings").document("config")
    val actorUid = updatedByUid.trim().take(128).ifBlank { requireAuthUid() }
    val cleanShiftKey = shiftKey.trim().take(32)
    val cleanStaffId = staffId.trim().take(128)
    val cleanStaffName = staffName.trim().take(100)
    val cleanDesignation = designation.trim().uppercase().takeIf { it == "SSE" || it == "JE" }.orEmpty()
    try {
      val exists = docRef.existsOfflineAware()
      if (exists) {
        docRef.update(
          mapOf(
            "activeShiftInchargeShiftKey" to cleanShiftKey,
            "activeShiftInchargeStaffId" to cleanStaffId,
            "activeShiftInchargeName" to cleanStaffName,
            "activeShiftInchargeDesignation" to cleanDesignation,
            "updatedByUid" to actorUid,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
      } else {
        docRef.set(
          mapOf(
            "allowTechnicianShare" to true,
            "activeShiftInchargeShiftKey" to cleanShiftKey,
            "activeShiftInchargeStaffId" to cleanStaffId,
            "activeShiftInchargeName" to cleanStaffName,
            "activeShiftInchargeDesignation" to cleanDesignation,
            "updatedByUid" to actorUid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.CREATE, docRef.path)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  override fun observeAppRelease(depotId: String): Flow<AppReleaseConfig> = flow {
    requireAuthUid()
    val docRef = db.collection("depots")
      .document(depotId)
      .collection("appRelease")
      .document(AppReleaseConfig.LATEST_DOC_ID)
    emitAll(
      docRef.snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            runCatching {
              snapshot.toObject(
                AppReleaseConfig::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
              )
            }.getOrNull() ?: AppReleaseConfig(
              id = snapshot.id,
              latestVersionCode = (snapshot.get("latestVersionCode") as? Number)?.toInt() ?: 0,
              latestVersionName = snapshot.getString("latestVersionName").orEmpty(),
              minSupportedVersionCode = (snapshot.get("minSupportedVersionCode") as? Number)?.toInt() ?: 0,
              mandatory = snapshot.getBoolean("mandatory") ?: false,
              downloadUrl = snapshot.getString("downloadUrl").orEmpty(),
              releaseNotes = snapshot.getString("releaseNotes").orEmpty(),
              sha256Checksum = snapshot.getString("sha256Checksum").orEmpty(),
              publishedByUid = snapshot.getString("publishedByUid").orEmpty(),
              publishedByName = snapshot.getString("publishedByName").orEmpty(),
              createdAt = snapshot.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
              updatedAt = snapshot.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
          } else {
            AppReleaseConfig()
          }
        }
        .catch { error ->
          logStreamError(error, OperationType.GET, docRef.path)
          throw error
        }
    )
  }

  override suspend fun publishAppRelease(release: AppReleaseConfig) {
    val authUid = requireAuthUid()
    val docRef = depotDoc().collection("appRelease").document(AppReleaseConfig.LATEST_DOC_ID)
    val actorUid = release.publishedByUid.trim().take(128).ifBlank { authUid }
    val actorName = release.publishedByName.trim().take(100).ifBlank { DepotRoleManager.ADMIN_DISPLAY_NAME }
    val cleanVersionCode = release.latestVersionCode.coerceIn(0, 999_999)
    val cleanMinCode = release.minSupportedVersionCode.coerceIn(0, cleanVersionCode)
    try {
      val exists = docRef.existsOfflineAware()
      val baseMap = mutableMapOf<String, Any>(
        "latestVersionCode" to cleanVersionCode,
        "latestVersionName" to release.latestVersionName.trim().take(40),
        "minSupportedVersionCode" to cleanMinCode,
        "mandatory" to release.mandatory,
        "downloadUrl" to release.downloadUrl.trim().take(500),
        "releaseNotes" to release.releaseNotes.trim().take(1500),
        "sha256Checksum" to release.sha256Checksum.trim().take(64),
        "publishedByUid" to actorUid,
        "publishedByName" to actorName,
        "updatedAt" to FieldValue.serverTimestamp()
      )
      if (exists) {
        docRef.update(baseMap).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
      } else {
        baseMap["createdAt"] = FieldValue.serverTimestamp()
        docRef.set(baseMap).awaitLocalOrServer(OperationType.CREATE, docRef.path)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  override suspend fun clearAppRelease(updatedByUid: String, updatedByName: String) {
    publishAppRelease(
      AppReleaseConfig(
        id = AppReleaseConfig.LATEST_DOC_ID,
        latestVersionCode = 0,
        latestVersionName = "",
        minSupportedVersionCode = 0,
        mandatory = false,
        downloadUrl = "",
        releaseNotes = "",
        sha256Checksum = "",
        publishedByUid = updatedByUid,
        publishedByName = updatedByName
      )
    )
  }

  override fun observeLeaveAccounts(depotId: String): Flow<List<StaffLeaveAccount>> = flow {
    requireAuthUid()
    val col = db.collection("depots").document(depotId).collection("leaveAccounts")
    emitAll(
      col.snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            StaffLeaveAccount::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
          )
        }
        .catch { error ->
          logStreamError(error, OperationType.LIST, col.path)
          throw error
        }
    )
  }

  override suspend fun saveLeaveAccount(
    account: StaffLeaveAccount,
    isTechnicianCorrectionRequest: Boolean
  ) {
    requireAuthUid()
    val staffId = account.staffId.ifBlank { account.id }.trim().take(128)
    require(staffId.isNotBlank()) { "Staff ID is required for leave account." }
    val docRef = depotDoc().collection("leaveAccounts").document(staffId)
    val cleanStaffName = account.staffName.trim().ifBlank { staffId }.take(100)
    val cleanReason = account.pendingLapReason.trim().take(300)
    val cleanReqUid = account.pendingLapRequestedByUid.trim().take(128)
    val cleanReviewer = account.pendingLapReviewedByName.trim().take(100)
    try {
      val cleanPendingLhap = account.pendingLhapBalance.coerceIn(0, 999)
      val exists = docRef.existsOfflineAware()
      if (isTechnicianCorrectionRequest && exists) {
        docRef.update(
          mapOf(
            "staffName" to cleanStaffName,
            "pendingLapBalance" to account.pendingLapBalance.coerceIn(0, 999),
            "pendingLhapBalance" to cleanPendingLhap,
            "pendingLapYear" to account.pendingLapYear,
            "pendingLapReason" to cleanReason,
            "pendingLapStatus" to account.pendingLapStatusEnum.name,
            "pendingLapRequestedByUid" to cleanReqUid,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
      } else if (exists) {
        docRef.update(
          mapOf(
            "staffName" to cleanStaffName,
            "baseYear" to account.baseYear,
            "lapOpeningBalance" to account.lapOpeningBalance.coerceIn(0, 999),
            "lhapOpeningBalance" to account.lhapOpeningBalance.coerceIn(0, 999),
            "lapSelfUpdated" to account.lapSelfUpdated,
            "pendingLapBalance" to account.pendingLapBalance.coerceIn(0, 999),
            "pendingLhapBalance" to cleanPendingLhap,
            "pendingLapYear" to account.pendingLapYear,
            "pendingLapReason" to cleanReason,
            "pendingLapStatus" to account.pendingLapStatusEnum.name,
            "pendingLapRequestedByUid" to cleanReqUid,
            "pendingLapReviewedByName" to cleanReviewer,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
      } else {
        docRef.set(
          mapOf(
            "staffId" to staffId,
            "staffName" to cleanStaffName,
            "baseYear" to account.baseYear,
            "lapOpeningBalance" to account.lapOpeningBalance.coerceIn(0, 999),
            "lhapOpeningBalance" to account.lhapOpeningBalance.coerceIn(0, 999),
            "lapSelfUpdated" to account.lapSelfUpdated,
            "pendingLapBalance" to account.pendingLapBalance.coerceIn(0, 999),
            "pendingLhapBalance" to cleanPendingLhap,
            "pendingLapYear" to account.pendingLapYear,
            "pendingLapReason" to cleanReason,
            "pendingLapStatus" to account.pendingLapStatusEnum.name,
            "pendingLapRequestedByUid" to cleanReqUid,
            "pendingLapReviewedByName" to cleanReviewer,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.CREATE, docRef.path)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  override fun observeDutyPermissions(depotId: String): Flow<List<DutyPermissionRecord>> = flow {
    requireAuthUid()
    val col = db.collection("depots").document(depotId).collection("dutyPermissions")
    emitAll(
      col.snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            DutyPermissionRecord::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
          ).sortedWith(
            compareByDescending<DutyPermissionRecord> { it.date }
              .thenByDescending { it.createdAt?.seconds ?: 0L }
          )
        }
        .catch { error ->
          logStreamError(error, OperationType.LIST, col.path)
          throw error
        }
    )
  }

  override suspend fun saveDutyPermission(
    record: DutyPermissionRecord,
    existingDocPresent: Boolean
  ): String {
    val authUid = requireAuthUid()
    val id = record.id.takeIf { it.isNotBlank() }
      ?: "perm_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val docRef = depotDoc().collection("dutyPermissions").document(id)
    val cleanStaffId = record.staffId.trim().take(128)
    val cleanStaffName = record.staffName.trim().ifBlank { cleanStaffId }.take(100)
    val cleanHours = record.hours.coerceIn(0.5, 12.0)
    val cleanReason = record.reason.trim().take(300)
    val cleanGrantedByUid = record.grantedByUid.trim().ifBlank { authUid }.take(128)
    val cleanGrantedByName = record.grantedByName.trim().ifBlank { "Supervisor" }.take(100)
    try {
      val shouldUpdate = existingDocPresent || docRef.existsOfflineAware()
      if (shouldUpdate) {
        docRef.update(
          mapOf(
            "staffId" to cleanStaffId,
            "staffName" to cleanStaffName,
            "date" to record.date,
            "shiftType" to record.shiftTypeEnum.name,
            "hours" to cleanHours,
            "reliefType" to record.reliefTypeEnum.name,
            "reason" to cleanReason,
            "grantedByUid" to cleanGrantedByUid,
            "grantedByName" to cleanGrantedByName,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
      } else {
        docRef.set(
          mapOf(
            "userId" to depotId,
            "staffId" to cleanStaffId,
            "staffName" to cleanStaffName,
            "date" to record.date,
            "shiftType" to record.shiftTypeEnum.name,
            "hours" to cleanHours,
            "reliefType" to record.reliefTypeEnum.name,
            "reason" to cleanReason,
            "grantedByUid" to cleanGrantedByUid,
            "grantedByName" to cleanGrantedByName,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.CREATE, docRef.path)
      }
      return id
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  override fun observeImportantContacts(depotId: String): Flow<List<ImportantContact>> = flow {
    requireAuthUid()
    val col = db.collection("depots").document(depotId).collection("importantContacts")
    emitAll(
      col.snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            ImportantContact::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
          ).sortedWith(
            compareBy<ImportantContact>({ it.sortOrder }, { it.label.uppercase() })
          )
        }
        .catch { error ->
          logStreamError(error, OperationType.LIST, col.path)
          throw error
        }
    )
  }

  override suspend fun seedDefaultImportantContactsIfNeeded(updatedByUid: String): Boolean {
    val authUid = requireAuthUid()
    val actorUid = updatedByUid.trim().take(128).ifBlank { authUid }
    val settingsRef = depotDoc().collection("settings").document("config")
    val col = depotDoc().collection("importantContacts")
    try {
      // Only seed default contacts when server state is verified (avoid duplicate offline seeding on empty cache)
      val settingsSnap = withTimeoutOrNull(4_000L) {
        runCatching { settingsRef.get(Source.SERVER).await() }.getOrNull()
      }
      val alreadyInitialized = settingsSnap?.getBoolean("importantContactsInitialized") == true
      if (alreadyInitialized) return false

      val existingDocs = withTimeoutOrNull(4_000L) {
        runCatching { col.limit(1).get(Source.SERVER).await() }.getOrNull()
      } ?: return false

      val batch = db.batch()
      val didSeedDefaults = existingDocs.isEmpty
      if (didSeedDefaults) {
        IMPORTANT_DEPOT_CONTACTS.forEach { contact ->
          val docRef = col.document(contact.id)
          batch.set(
            docRef,
            mapOf(
              "userId" to depotId,
              "label" to contact.label.trim().take(80),
              "phoneNumber" to contact.phoneNumber.trim().take(20),
              "category" to contact.category.trim().take(40),
              "sortOrder" to contact.sortOrder,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
        }
      }
      if (settingsSnap != null && settingsSnap.exists()) {
        batch.update(
          settingsRef,
          mapOf(
            "importantContactsInitialized" to true,
            "updatedByUid" to actorUid,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
      } else {
        batch.set(
          settingsRef,
          mapOf(
            "allowTechnicianShare" to true,
            "showShunterForTechnicians" to false,
            "includeShunterInExport" to false,
            "importantContactsInitialized" to true,
            "updatedByUid" to actorUid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
      }
      batch.commit().awaitLocalOrServer(OperationType.WRITE, col.path)
      return didSeedDefaults
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      logStreamError(e, OperationType.WRITE, col.path)
      throw e
    }
  }

  override suspend fun addImportantContact(
    label: String,
    phoneNumber: String,
    category: String,
    sortOrder: Long,
    updatedByUid: String
  ): String {
    requireAuthUid()
    seedDefaultImportantContactsIfNeeded(updatedByUid)
    val id = "contact_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val docRef = depotDoc().collection("importantContacts").document(id)
    val cleanLabel = label.trim().uppercase().take(80)
    val cleanPhone = phoneNumber.trim().take(20)
    val cleanCategory = category.trim().ifBlank { "Control" }.take(40)
    val cleanOrder = sortOrder.coerceIn(0L, 999999L)
    try {
      docRef.set(
        mapOf(
          "userId" to depotId,
          "label" to cleanLabel,
          "phoneNumber" to cleanPhone,
          "category" to cleanCategory,
          "sortOrder" to cleanOrder,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).awaitLocalOrServer(OperationType.CREATE, docRef.path)
      return id
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  override suspend fun deleteImportantContact(contactId: String, updatedByUid: String) {
    requireAuthUid()
    seedDefaultImportantContactsIfNeeded(updatedByUid)
    val cleanId = contactId.trim()
    if (cleanId.isBlank()) return
    val docRef = depotDoc().collection("importantContacts").document(cleanId)
    try {
      docRef.delete().awaitLocalOrServer(OperationType.DELETE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  override fun observeRakes(depotId: String): Flow<List<RakeFormation>> = flow {
    requireAuthUid()
    val col = db.collection("depots").document(depotId).collection("rakes")
    emitAll(
      col.snapshots()
        .map { snapshot ->
          snapshot.documents.mapNotNull { doc ->
            runCatching { doc.toSafeRakeFormation() }
              .onFailure { android.util.Log.w("FirestoreRosterRepo", "Skipping malformed rake doc ${doc.id}", it) }
              .getOrNull()
          }.sortedWith(compareBy<RakeFormation>({ it.sortOrder }, { it.rakeName.uppercase() }))
        }
        .catch { error ->
          logStreamError(error, OperationType.LIST, col.path)
          throw error
        }
    )
  }

  override suspend fun seedDefaultRakesIfNeeded(
    updatedByUid: String,
    updatedByName: String
  ): Boolean {
    val authUid = requireAuthUid()
    val actorUid = updatedByUid.trim().take(128).ifBlank { authUid }
    val actorName = updatedByName.trim().take(100).ifBlank { "Depot Control" }
    val settingsRef = depotDoc().collection("settings").document("config")
    val col = depotDoc().collection("rakes")
    try {
      val settingsSnap = withTimeoutOrNull(4_000L) {
        runCatching { settingsRef.get(Source.SERVER).await() }.getOrNull()
      }
      val alreadyInitialized = settingsSnap?.getBoolean("rakesInitialized") == true
      val currentSchemaVersion = settingsSnap?.getLong("rakesSchemaVersion") ?: 0L
      if (alreadyInitialized && currentSchemaVersion >= RakeFormationEngine.CURRENT_RAKES_SCHEMA_VERSION) {
        return false
      }

      if (alreadyInitialized) {
        val existingSnap = withTimeoutOrNull(5_000L) {
          runCatching { col.get(Source.SERVER).await() }.getOrNull()
        } ?: return false
        val batch = db.batch()
        var migratedAny = false
        existingSnap.documents.mapNotNull { doc ->
          runCatching { doc.toSafeRakeFormation() }.getOrNull()
        }.forEach { rake ->
          val migrated = RakeFormationEngine.migrateLegacyCoachRolesIfNeeded(rake)
          if (migrated != null && rake.id.isNotBlank()) {
            migratedAny = true
            batch.update(
              col.document(rake.id),
              mapOf(
                "rakeName" to migrated.rakeName.trim().take(80),
                "coaches" to RakeFormationEngine.reindexCoaches(migrated.sortedCoaches).map { it.toFirestoreMap() },
                "remarks" to migrated.remarks.trim().take(300),
                "updatedByUid" to actorUid,
                "updatedByName" to actorName,
                "updatedAt" to FieldValue.serverTimestamp()
              )
            )
          }
        }
        if (settingsSnap != null && settingsSnap.exists()) {
          batch.update(
            settingsRef,
            mapOf(
              "rakesSchemaVersion" to RakeFormationEngine.CURRENT_RAKES_SCHEMA_VERSION,
              "updatedByUid" to actorUid,
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
        }
        batch.commit().awaitLocalOrServer(OperationType.WRITE, col.path)
        return migratedAny
      }

      val existingDocs = withTimeoutOrNull(4_000L) {
        runCatching { col.limit(1).get(Source.SERVER).await() }.getOrNull()
      } ?: return false

      val batch = db.batch()
      val didSeedDefaults = existingDocs.isEmpty
      if (didSeedDefaults) {
        DefaultRakeFormations.all.forEach { rake ->
          val docRef = col.document(rake.id)
          val coaches = RakeFormationEngine.reindexCoaches(rake.sortedCoaches)
          batch.set(
            docRef,
            mapOf(
              "userId" to depotId,
              "rakeName" to rake.rakeName.trim().take(80),
              "category" to rake.categoryEnum.name,
              "make" to rake.make.trim().take(30),
              "tcasFitted" to rake.tcasFitted,
              "startEnd" to rake.startEnd.trim().take(20),
              "finishEnd" to rake.finishEnd.trim().take(20),
              "remarks" to rake.remarks.trim().take(300),
              "sortOrder" to rake.sortOrder.coerceIn(0L, 999999L),
              "coaches" to coaches.map { it.toFirestoreMap() },
              "updatedByUid" to actorUid,
              "updatedByName" to actorName,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
        }
      }
      if (settingsSnap != null && settingsSnap.exists()) {
        batch.update(
          settingsRef,
          mapOf(
            "rakesInitialized" to true,
            "rakesSchemaVersion" to RakeFormationEngine.CURRENT_RAKES_SCHEMA_VERSION,
            "updatedByUid" to actorUid,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
      } else {
        batch.set(
          settingsRef,
          mapOf(
            "allowTechnicianShare" to true,
            "showShunterForTechnicians" to false,
            "includeShunterInExport" to false,
            "rakesInitialized" to true,
            "rakesSchemaVersion" to RakeFormationEngine.CURRENT_RAKES_SCHEMA_VERSION,
            "updatedByUid" to actorUid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
      }
      batch.commit().awaitLocalOrServer(OperationType.WRITE, col.path)
      return didSeedDefaults
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      logStreamError(e, OperationType.WRITE, col.path)
      throw e
    }
  }

  override suspend fun saveRakeFormation(
    rake: RakeFormation,
    existingDocPresent: Boolean,
    updatedByUid: String,
    updatedByName: String
  ): String {
    val authUid = requireAuthUid()
    val actorUid = updatedByUid.trim().take(128).ifBlank { authUid }
    val actorName = updatedByName.trim().take(100).ifBlank { "Depot Control" }
    seedDefaultRakesIfNeeded(actorUid, actorName)
    val id = rake.id.trim().takeIf { it.isNotBlank() }
      ?: "rake_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val docRef = depotDoc().collection("rakes").document(id)
    val cleanName = rake.rakeName.trim().take(80)
    val cleanMake = rake.make.trim().take(30)
    val cleanStart = rake.startEnd.trim().take(20)
    val cleanFinish = rake.finishEnd.trim().take(20)
    val cleanRemarks = rake.remarks.trim().take(300)
    val cleanSortOrder = rake.sortOrder.coerceIn(0L, 999999L)
    val cleanLastIaDate = com.example.model.RakeScheduleEngine.normalizeIsoDate(rake.lastIaDate)
    val cleanLastIcDate = com.example.model.RakeScheduleEngine.normalizeIsoDate(rake.lastIcDate)
    val cleanLastPohDate = com.example.model.RakeScheduleEngine.normalizeIsoDate(rake.lastPohDate)
    val cleanLastMonthlyDate = com.example.model.RakeScheduleEngine.normalizeIsoDate(rake.lastMonthlyDate)
    val cleanLastQuarterlyDate = com.example.model.RakeScheduleEngine.normalizeIsoDate(rake.lastQuarterlyDate)
    val cleanLastNinthMonthlyDate = com.example.model.RakeScheduleEngine.normalizeIsoDate(rake.lastNinthMonthlyDate)
    val cleanLastSs1Date = com.example.model.RakeScheduleEngine.normalizeIsoDate(rake.lastSs1Date)
    val coaches = RakeFormationEngine.reindexCoaches(rake.sortedCoaches).map { it.toFirestoreMap() }
    try {
      val exists = existingDocPresent || docRef.existsOfflineAware()
      if (exists) {
        docRef.update(
          mapOf(
            "rakeName" to cleanName,
            "category" to rake.categoryEnum.name,
            "make" to cleanMake,
            "tcasFitted" to rake.tcasFitted,
            "startEnd" to cleanStart,
            "finishEnd" to cleanFinish,
            "remarks" to cleanRemarks,
            "sortOrder" to cleanSortOrder,
            "coaches" to coaches,
            "lastIaDate" to cleanLastIaDate,
            "lastIcDate" to cleanLastIcDate,
            "lastPohDate" to cleanLastPohDate,
            "lastMonthlyDate" to cleanLastMonthlyDate,
            "lastQuarterlyDate" to cleanLastQuarterlyDate,
            "lastNinthMonthlyDate" to cleanLastNinthMonthlyDate,
            "lastSs1Date" to cleanLastSs1Date,
            "updatedByUid" to actorUid,
            "updatedByName" to actorName,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
      } else {
        docRef.set(
          mapOf(
            "userId" to depotId,
            "rakeName" to cleanName,
            "category" to rake.categoryEnum.name,
            "make" to cleanMake,
            "tcasFitted" to rake.tcasFitted,
            "startEnd" to cleanStart,
            "finishEnd" to cleanFinish,
            "remarks" to cleanRemarks,
            "sortOrder" to cleanSortOrder,
            "coaches" to coaches,
            "lastIaDate" to cleanLastIaDate,
            "lastIcDate" to cleanLastIcDate,
            "lastPohDate" to cleanLastPohDate,
            "lastMonthlyDate" to cleanLastMonthlyDate,
            "lastQuarterlyDate" to cleanLastQuarterlyDate,
            "lastNinthMonthlyDate" to cleanLastNinthMonthlyDate,
            "lastSs1Date" to cleanLastSs1Date,
            "updatedByUid" to actorUid,
            "updatedByName" to actorName,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.CREATE, docRef.path)
      }
      return id
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  override suspend fun deleteRakeFormation(
    rakeId: String,
    updatedByUid: String,
    updatedByName: String
  ) {
    val authUid = requireAuthUid()
    val actorUid = updatedByUid.trim().take(128).ifBlank { authUid }
    val actorName = updatedByName.trim().take(100).ifBlank { "Depot Control" }
    seedDefaultRakesIfNeeded(actorUid, actorName)
    val cleanId = rakeId.trim()
    if (cleanId.isBlank()) return
    val docRef = depotDoc().collection("rakes").document(cleanId)
    try {
      docRef.delete().awaitLocalOrServer(OperationType.DELETE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  override fun observeCoachMaster(depotId: String): Flow<List<com.example.model.CoachMasterRecord>> = flow {
    requireAuthUid()
    val col = db.collection("depots").document(depotId).collection("coachMaster")
    emitAll(
      col.snapshots()
        .map { snapshot ->
          snapshot.documents.mapNotNull { doc ->
            runCatching { doc.toSafeCoachMaster() }
              .onFailure { android.util.Log.w("FirestoreRosterRepo", "Skipping malformed coachMaster doc ${doc.id}", it) }
              .getOrNull()
          }.sortedWith(
            compareBy(
              { it.rakeCategoryEnum.ordinal },
              { com.example.domain.CoachMasterEngine.naturalSortKey(it.coachNumber) },
              { it.fullCoachNumber.uppercase() }
            )
          )
        }
        .catch { error ->
          logStreamError(error, OperationType.LIST, col.path)
          throw error
        }
    )
  }

  override suspend fun seedCoachMasterIfNeeded(
    rakes: List<RakeFormation>,
    updatedByUid: String,
    updatedByName: String
  ): Int {
    val authUid = requireAuthUid()
    val actorUid = updatedByUid.trim().take(128).ifBlank { authUid }
    val actorName = updatedByName.trim().take(100).ifBlank { "Depot Control" }
    val col = depotDoc().collection("coachMaster")
    try {
      val existingSnap = withTimeoutOrNull(5_000L) {
        runCatching { col.get(Source.SERVER).await() }.getOrNull()
      } ?: return 0
      val existingRecords = existingSnap.documents.mapNotNull { doc ->
        runCatching { doc.toSafeCoachMaster() }.getOrNull()
      }
      val sourceRakes = if (rakes.isNotEmpty()) rakes else DefaultRakeFormations.all
      val missing = com.example.domain.CoachMasterEngine.extractMissingCoachesFromRakes(
        rakes = sourceRakes,
        existingCoaches = existingRecords,
        userId = depotId
      )
      if (missing.isEmpty()) return 0

      missing.chunked(400).forEach { chunk ->
        val batch = db.batch()
        chunk.forEach { coach ->
          val docRef = col.document(coach.id)
          batch.set(docRef, coach.toFirestoreCreateMap(depotId, actorUid, actorName))
        }
        batch.commit().awaitLocalOrServer(OperationType.WRITE, col.path)
      }
      return missing.size
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      logStreamError(e, OperationType.WRITE, col.path)
      throw e
    }
  }

  override suspend fun saveCoachMaster(
    coach: com.example.model.CoachMasterRecord,
    existingDocPresent: Boolean,
    updatedByUid: String,
    updatedByName: String
  ): String {
    val authUid = requireAuthUid()
    val actorUid = updatedByUid.trim().take(128).ifBlank { authUid }
    val actorName = updatedByName.trim().take(100).ifBlank { "Depot Control" }
    val id = coach.id.trim().takeIf { it.isNotBlank() }
      ?: com.example.domain.CoachMasterEngine.deterministicIdFor(
        category = coach.rakeCategoryEnum,
        coachNumber = coach.coachNumber,
        fullCoachNumber = coach.fullCoachNumber,
        altNumber = coach.altNumber
      )
    val docRef = depotDoc().collection("coachMaster").document(id)
    try {
      val exists = existingDocPresent || docRef.existsOfflineAware()
      if (exists) {
        docRef.update(coach.toFirestoreUpdateMap(actorUid, actorName))
          .awaitLocalOrServer(OperationType.UPDATE, docRef.path)
      } else {
        docRef.set(coach.toFirestoreCreateMap(depotId, actorUid, actorName))
          .awaitLocalOrServer(OperationType.CREATE, docRef.path)
      }
      return id
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  override suspend fun batchSaveCoachMaster(
    coaches: List<com.example.model.CoachMasterRecord>,
    existingIds: Set<String>,
    updatedByUid: String,
    updatedByName: String
  ) {
    if (coaches.isEmpty()) return
    val authUid = requireAuthUid()
    val actorUid = updatedByUid.trim().take(128).ifBlank { authUid }
    val actorName = updatedByName.trim().take(100).ifBlank { "Depot Control" }
    val col = depotDoc().collection("coachMaster")
    try {
      coaches.chunked(400).forEach { chunk ->
        val batch = db.batch()
        chunk.forEach { coach ->
          val id = coach.id.trim().takeIf { it.isNotBlank() }
            ?: com.example.domain.CoachMasterEngine.deterministicIdFor(
              category = coach.rakeCategoryEnum,
              coachNumber = coach.coachNumber,
              fullCoachNumber = coach.fullCoachNumber,
              altNumber = coach.altNumber
            )
          val docRef = col.document(id)
          if (id in existingIds) {
            batch.update(docRef, coach.toFirestoreUpdateMap(actorUid, actorName))
          } else {
            batch.set(docRef, coach.toFirestoreCreateMap(depotId, actorUid, actorName))
          }
        }
        batch.commit().awaitLocalOrServer(OperationType.WRITE, col.path)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, col.path)
      throw e
    }
  }

  override suspend fun deleteCoachMaster(
    coachId: String,
    updatedByUid: String,
    updatedByName: String
  ) {
    requireAuthUid()
    val cleanId = coachId.trim()
    if (cleanId.isBlank()) return
    val docRef = depotDoc().collection("coachMaster").document(cleanId)
    try {
      docRef.delete().awaitLocalOrServer(OperationType.DELETE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  private fun com.example.model.CoachMasterRecord.toFirestoreCreateMap(
    depotIdValue: String,
    actorUid: String,
    actorName: String
  ): Map<String, Any> = mapOf(
    "userId" to depotIdValue,
    "coachNumber" to coachNumber.trim().take(24),
    "fullCoachNumber" to fullCoachNumber.trim().take(32),
    "coachType" to coachRoleEnum.name,
    "rakeCategory" to rakeCategoryEnum.name,
    "altNumber" to altNumber.trim().take(24),
    "make" to make.trim().take(30),
    "tcasFitted" to tcasFitted,
    "endTag" to endTag.trim().take(16),
    "lastPohDate" to com.example.model.RakeScheduleEngine.normalizeIsoDate(lastPohDate),
    "pohDueDate" to com.example.model.RakeScheduleEngine.normalizeIsoDate(pohDueDate),
    "lastIaDate" to com.example.model.RakeScheduleEngine.normalizeIsoDate(lastIaDate),
    "lastIcDate" to com.example.model.RakeScheduleEngine.normalizeIsoDate(lastIcDate),
    "remarks" to remarks.trim().take(300),
    "updatedByUid" to actorUid,
    "updatedByName" to actorName,
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp()
  )

  private fun com.example.model.CoachMasterRecord.toFirestoreUpdateMap(
    actorUid: String,
    actorName: String
  ): Map<String, Any> = mapOf(
    "coachNumber" to coachNumber.trim().take(24),
    "fullCoachNumber" to fullCoachNumber.trim().take(32),
    "coachType" to coachRoleEnum.name,
    "rakeCategory" to rakeCategoryEnum.name,
    "altNumber" to altNumber.trim().take(24),
    "make" to make.trim().take(30),
    "tcasFitted" to tcasFitted,
    "endTag" to endTag.trim().take(16),
    "lastPohDate" to com.example.model.RakeScheduleEngine.normalizeIsoDate(lastPohDate),
    "pohDueDate" to com.example.model.RakeScheduleEngine.normalizeIsoDate(pohDueDate),
    "lastIaDate" to com.example.model.RakeScheduleEngine.normalizeIsoDate(lastIaDate),
    "lastIcDate" to com.example.model.RakeScheduleEngine.normalizeIsoDate(lastIcDate),
    "remarks" to remarks.trim().take(300),
    "updatedByUid" to actorUid,
    "updatedByName" to actorName,
    "updatedAt" to FieldValue.serverTimestamp()
  )

  override fun observeRakePositions(depotId: String): Flow<List<RakePositionRecord>> = flow {
    requireAuthUid()
    val col = db.collection("depots").document(depotId).collection("rakePositions")
    emitAll(
      col.snapshots()
        .map { snapshot ->
          snapshot.documents.mapNotNull { doc ->
            runCatching { doc.toSafeRakePositionRecord() }
              .onFailure { android.util.Log.w("FirestoreRosterRepo", "Skipping malformed rakePosition doc ${doc.id}", it) }
              .getOrNull()
          }.sortedWith(
            compareByDescending<RakePositionRecord> { it.date }
              .thenByDescending { it.sessionEnum.ordinal }
          )
        }
        .catch { error ->
          logStreamError(error, OperationType.LIST, col.path)
          throw error
        }
    )
  }

  override suspend fun saveRakePosition(
    record: RakePositionRecord,
    existingDocPresent: Boolean,
    updatedByUid: String,
    updatedByName: String
  ): String {
    val authUid = requireAuthUid()
    val actorUid = updatedByUid.trim().take(128).ifBlank { authUid }
    val actorName = updatedByName.trim().take(100).ifBlank { "Depot Control" }
    val cleanDate = record.date.trim().take(10)
    val session = record.sessionEnum
    val docId = "${cleanDate}_${session.name}"
    val docRef = depotDoc().collection("rakePositions").document(docId)
    val cleanPositions = record.positions.entries
      .filter { it.key.isNotBlank() && it.value.isNotBlank() }
      .associate { it.key.trim() to it.value.trim().take(128) }
    val cleanLabels = record.positionLabels.entries
      .filter { it.key.isNotBlank() && it.value.isNotBlank() }
      .associate { it.key.trim() to it.value.trim().take(80) }
    val cleanTrainNumbers = record.trainNumbers.entries
      .filter { it.key.isNotBlank() && it.value.isNotBlank() }
      .associate { it.key.trim() to it.value.trim().take(32) }
    val cleanTmrNumbers = record.tmrNumbers.entries
      .filter { it.key.isNotBlank() && it.value.isNotBlank() }
      .associate { it.key.trim() to it.value.trim().take(32) }
    val cleanRemarks = record.remarks.trim().take(300)
    val updateFields = mapOf(
      "userId" to depotId,
      "date" to cleanDate,
      "session" to session.name,
      "positions" to cleanPositions,
      "positionLabels" to cleanLabels,
      "trainNumbers" to cleanTrainNumbers,
      "tmrNumbers" to cleanTmrNumbers,
      "remarks" to cleanRemarks,
      "updatedByUid" to actorUid,
      "updatedByName" to actorName,
      "updatedAt" to FieldValue.serverTimestamp()
    )
    val createFields = updateFields + ("createdAt" to FieldValue.serverTimestamp())
    try {
      suspend fun executeWrite(forceServerCheck: Boolean = false) {
        val serverExists = if (forceServerCheck) {
          runCatching {
            withTimeoutOrNull(2_500L) { docRef.get(Source.SERVER).await().exists() }
          }.getOrNull()
        } else {
          null
        }
        val exists = serverExists ?: (existingDocPresent || docRef.existsOfflineAware())
        if (exists) {
          try {
            docRef.update(updateFields).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
          } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
              docRef.set(createFields).awaitLocalOrServer(OperationType.CREATE, docRef.path)
            } else {
              throw e
            }
          }
        } else {
          try {
            docRef.set(createFields).awaitLocalOrServer(OperationType.CREATE, docRef.path)
          } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
              val existsOnServer = runCatching {
                withTimeoutOrNull(2_500L) { docRef.get(Source.SERVER).await().exists() }
              }.getOrNull() == true
              if (existsOnServer) {
                docRef.update(updateFields).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
              } else {
                throw e
              }
            } else {
              throw e
            }
          }
        }
      }

      try {
        executeWrite()
      } catch (e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
          runCatching { auth.currentUser?.getIdToken(true)?.await() }
          executeWrite(forceServerCheck = true)
        } else {
          throw e
        }
      }
      return docId
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  override fun observeRakeSchedules(depotId: String): Flow<List<DailyRakeScheduleRecord>> = flow {
    requireAuthUid()
    val col = db.collection("depots").document(depotId).collection("rakeSchedules")
    emitAll(
      col.snapshots()
        .map { snapshot ->
          snapshot.documents.mapNotNull { doc ->
            runCatching { doc.toSafeDailyRakeScheduleRecord() }
              .onFailure { android.util.Log.w("FirestoreRosterRepo", "Skipping malformed rakeSchedule doc ${doc.id}", it) }
              .getOrNull()
          }.sortedByDescending { it.date }
        }
        .catch { error ->
          logStreamError(error, OperationType.LIST, col.path)
          throw error
        }
    )
  }

  override suspend fun saveDailyRakeSchedule(
    record: DailyRakeScheduleRecord,
    existingDocPresent: Boolean,
    updatedByUid: String,
    updatedByName: String
  ): String {
    val authUid = requireAuthUid()
    val actorUid = updatedByUid.trim().take(128).ifBlank { authUid }
    val actorName = updatedByName.trim().take(100).ifBlank { "Depot Control" }
    val cleanDate = record.date.trim().take(10)
    val docRef = depotDoc().collection("rakeSchedules").document(cleanDate)
    val serializedRoads = LinkedHashMap<String, Map<String, Any>>()
    MaintenanceRoad.entries.forEach { road ->
      val entry = record.roads[road.name] ?: return@forEach
      if (entry.rakeId.isNotBlank() && entry.rakeName.isNotBlank()) {
        serializedRoads[road.name] = entry.toFirestoreMap(road)
      }
    }
    val cleanRemarks = record.remarks.trim().take(300)
    val updateFields = mapOf(
      "userId" to depotId,
      "date" to cleanDate,
      "roads" to serializedRoads,
      "remarks" to cleanRemarks,
      "updatedByUid" to actorUid,
      "updatedByName" to actorName,
      "updatedAt" to FieldValue.serverTimestamp()
    )
    val createFields = updateFields + ("createdAt" to FieldValue.serverTimestamp())
    try {
      suspend fun executeWrite(forceServerCheck: Boolean = false) {
        val serverExists = if (forceServerCheck) {
          runCatching {
            withTimeoutOrNull(2_500L) { docRef.get(Source.SERVER).await().exists() }
          }.getOrNull()
        } else {
          null
        }
        val exists = serverExists ?: (existingDocPresent || docRef.existsOfflineAware())
        if (exists) {
          try {
            docRef.update(updateFields).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
          } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
              docRef.set(createFields).awaitLocalOrServer(OperationType.CREATE, docRef.path)
            } else {
              throw e
            }
          }
        } else {
          try {
            docRef.set(createFields).awaitLocalOrServer(OperationType.CREATE, docRef.path)
          } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
              val existsOnServer = runCatching {
                withTimeoutOrNull(2_500L) { docRef.get(Source.SERVER).await().exists() }
              }.getOrNull() == true
              if (existsOnServer) {
                docRef.update(updateFields).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
              } else {
                throw e
              }
            } else {
              throw e
            }
          }
        }
      }

      try {
        executeWrite()
      } catch (e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
          runCatching { auth.currentUser?.getIdToken(true)?.await() }
          executeWrite(forceServerCheck = true)
        } else {
          throw e
        }
      }
      return cleanDate
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  override fun observeRakeDrafts(depotId: String): Flow<List<RakeScheduleApprovalRequest>> = flow {
    requireAuthUid()
    val col = db.collection("depots").document(depotId).collection("rakeDrafts")
    emitAll(
      col.snapshots()
        .map { snapshot ->
          snapshot.documents.mapNotNull { doc ->
            runCatching { doc.toSafeRakeScheduleApprovalRequest() }
              .onFailure { android.util.Log.w("FirestoreRosterRepo", "Skipping malformed rakeDraft doc ${doc.id}", it) }
              .getOrNull()
          }.sortedWith(
            compareBy<RakeScheduleApprovalRequest>(
              { it.statusEnum != DutyDraftStatus.PENDING },
              { it.scheduleDate }
            )
          )
        }
        .catch { error ->
          logStreamError(error, OperationType.LIST, col.path)
          throw error
        }
    )
  }

  override suspend fun submitRakeDraft(draft: RakeScheduleApprovalRequest): String {
    val authUid = requireAuthUid()
    val cleanDate = draft.scheduleDate.trim().take(10)
    val cleanName = draft.submittedByName.trim().ifBlank { "Storemate" }.take(100)
    val cleanRemarks = draft.remarks.trim().take(300)
    val serializedRoads = LinkedHashMap<String, Map<String, Any>>()
    MaintenanceRoad.entries.forEach { road ->
      val entry = draft.roads[road.name] ?: return@forEach
      if (entry.rakeId.isNotBlank() && entry.rakeName.isNotBlank()) {
        serializedRoads[road.name] = entry.toFirestoreMap(road)
      }
    }
    fun buildCreatePayload(): Map<String, Any> = mapOf(
      "depotId" to depotId,
      "userId" to depotId,
      "scheduleDate" to cleanDate,
      "date" to cleanDate,
      "status" to DutyDraftStatus.PENDING.name,
      "roads" to serializedRoads,
      "remarks" to cleanRemarks,
      "submittedByUid" to authUid,
      "submittedByName" to cleanName,
      "reviewedByUid" to "",
      "reviewedByName" to "",
      "reviewNotes" to "",
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp()
    )
    fun buildUpdatePayload(): Map<String, Any> = mapOf(
      "status" to DutyDraftStatus.PENDING.name,
      "roads" to serializedRoads,
      "remarks" to cleanRemarks,
      "submittedByName" to cleanName,
      "reviewedByUid" to "",
      "reviewedByName" to "",
      "reviewNotes" to "",
      "updatedAt" to FieldValue.serverTimestamp()
    )
    fun newDraftId(): String = "rake_draft_${UUID.randomUUID().toString().replace("-", "").take(14)}"

    var activeId = draft.id.takeIf { it.isNotBlank() } ?: newDraftId()
    var docRef = depotDoc().collection("rakeDrafts").document(activeId)
    try {
      suspend fun executeSubmit(forceFreshDoc: Boolean = false): String {
        if (forceFreshDoc) {
          activeId = newDraftId()
          docRef = depotDoc().collection("rakeDrafts").document(activeId)
          docRef.set(buildCreatePayload())
            .awaitLocalOrServer(OperationType.CREATE, docRef.path, timeoutMs = 8_000L)
          return activeId
        }
        val exists = draft.id.isNotBlank() && docRef.existsOfflineAware()
        if (exists) {
          try {
            docRef.update(buildUpdatePayload())
              .awaitLocalOrServer(OperationType.UPDATE, docRef.path, timeoutMs = 8_000L)
            return activeId
          } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
              docRef.set(buildCreatePayload())
                .awaitLocalOrServer(OperationType.CREATE, docRef.path, timeoutMs = 8_000L)
              return activeId
            }
            throw e
          }
        } else {
          docRef.set(buildCreatePayload())
            .awaitLocalOrServer(OperationType.CREATE, docRef.path, timeoutMs = 8_000L)
          return activeId
        }
      }

      return try {
        executeSubmit(forceFreshDoc = false)
      } catch (e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
          runCatching { auth.currentUser?.getIdToken(true)?.await() }
          // If updating an existing doc failed (e.g., already approved or owned by another UID), create a clean pending draft
          executeSubmit(forceFreshDoc = draft.id.isNotBlank())
        } else {
          throw e
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  override suspend fun approveRakeDraft(
    draft: RakeScheduleApprovalRequest,
    reviewerUid: String,
    reviewerName: String,
    existingScheduleDocPresent: Boolean
  ) {
    val authUid = requireAuthUid()
    val effectiveReviewerUid = reviewerUid.trim().take(128).ifBlank { authUid }
    val cleanReviewerName = reviewerName.trim().ifBlank { "Supervisor" }.take(100)
    val cleanDate = draft.scheduleDate.trim().take(10)
    val scheduleRef = depotDoc().collection("rakeSchedules").document(cleanDate)
    val draftRef = depotDoc().collection("rakeDrafts").document(draft.id)

    val serializedRoads = LinkedHashMap<String, Map<String, Any>>()
    MaintenanceRoad.entries.forEach { road ->
      val entry = draft.roads[road.name] ?: return@forEach
      if (entry.rakeId.isNotBlank() && entry.rakeName.isNotBlank()) {
        serializedRoads[road.name] = entry.toFirestoreMap(road)
      }
    }
    val cleanRemarks = draft.remarks.trim().take(300)

    try {
      val serverExists = runCatching {
        withTimeoutOrNull(2_000L) { scheduleRef.get(Source.SERVER).await().exists() }
      }.getOrNull()
      val scheduleExists = serverExists ?: (existingScheduleDocPresent || scheduleRef.existsOfflineAware())
      val batch = db.batch()
      val scheduleUpdateFields = mapOf(
        "userId" to depotId,
        "date" to cleanDate,
        "roads" to serializedRoads,
        "remarks" to cleanRemarks,
        "updatedByUid" to effectiveReviewerUid,
        "updatedByName" to cleanReviewerName,
        "updatedAt" to FieldValue.serverTimestamp()
      )
      if (scheduleExists) {
        batch.update(scheduleRef, scheduleUpdateFields)
      } else {
        batch.set(scheduleRef, scheduleUpdateFields + ("createdAt" to FieldValue.serverTimestamp()))
      }
      batch.update(
        draftRef,
        mapOf(
          "status" to DutyDraftStatus.APPROVED.name,
          "reviewedByUid" to effectiveReviewerUid,
          "reviewedByName" to cleanReviewerName,
          "reviewNotes" to "Approved and published to Today's Schedule.",
          "updatedAt" to FieldValue.serverTimestamp()
        )
      )
      batch.commit().awaitLocalOrServer(OperationType.WRITE, draftRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, draftRef.path)
      throw e
    }
  }

  override suspend fun rejectRakeDraft(
    draftId: String,
    reviewerUid: String,
    reviewerName: String,
    notes: String
  ) {
    val authUid = requireAuthUid()
    val effectiveReviewerUid = reviewerUid.trim().take(128).ifBlank { authUid }
    val docRef = depotDoc().collection("rakeDrafts").document(draftId)
    try {
      docRef.update(
        mapOf(
          "status" to DutyDraftStatus.REJECTED.name,
          "reviewedByUid" to effectiveReviewerUid,
          "reviewedByName" to reviewerName.trim().ifBlank { "Supervisor" }.take(100),
          "reviewNotes" to notes.trim().take(300),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  override fun observeOnlineDefects(depotId: String): Flow<List<OnlineDefectRecord>> = flow {
    requireAuthUid()
    val col = db.collection("depots").document(depotId).collection("onlineDefects")
    emitAll(
      col.snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            OnlineDefectRecord::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
          ).sortedWith(
            compareByDescending<OnlineDefectRecord> { it.createdAt?.seconds ?: 0L }
              .thenByDescending { it.date }
          )
        }
        .catch { error ->
          logStreamError(error, OperationType.LIST, col.path)
          throw error
        }
    )
  }

  override suspend fun addOnlineDefect(defect: OnlineDefectRecord): String {
    val authUid = requireAuthUid()
    val docId = defect.id.trim().takeIf { it.isNotBlank() }
      ?: "defect_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val docRef = depotDoc().collection("onlineDefects").document(docId)
    val cleanDate = defect.date.trim().take(10)
    val cleanRakeId = defect.rakeId.trim().take(128)
    val cleanRakeName = defect.rakeName.trim().take(80)
    val cleanRakeCategory = defect.rakeCategory.trim().take(40)
    val cleanCoachNumber = defect.coachNumber.trim().take(24)
    val cleanCoachRole = defect.coachRole.trim().take(16)
    val cleanCoachPosition = defect.coachPosition.coerceIn(1L, 32L)
    val cleanCoachEndTag = defect.coachEndTag.trim().take(16)
    val cleanDescription = defect.defectDescription.trim().take(600)
    val cleanReporterName = defect.reportedByName.trim().ifBlank { "Depot Staff" }.take(100)
    val cleanReporterRole = defect.reportedByRole.trim().ifBlank { "Staff" }.take(40)
    val cleanPhotos = com.example.share.DefectPhotoCodec.sanitizePhotoBase64List(defect.photoBase64List)
    try {
      docRef.set(
        mapOf(
          "userId" to depotId,
          "date" to cleanDate,
          "rakeId" to cleanRakeId,
          "rakeName" to cleanRakeName,
          "rakeCategory" to cleanRakeCategory,
          "coachNumber" to cleanCoachNumber,
          "coachRole" to cleanCoachRole,
          "coachPosition" to cleanCoachPosition,
          "coachEndTag" to cleanCoachEndTag,
          "defectDescription" to cleanDescription,
          "severity" to defect.severityEnum.name,
          "status" to DefectStatus.OPEN.name,
          "reportedByUid" to authUid,
          "reportedByName" to cleanReporterName,
          "reportedByRole" to cleanReporterRole,
          "resolvedByUid" to "",
          "resolvedByName" to "",
          "resolutionNotes" to "",
          "attendedScheduleDate" to "",
          "attendedJobCardSection" to "",
          "photoBase64List" to cleanPhotos,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).awaitLocalOrServer(OperationType.CREATE, docRef.path)
      return docId
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      throw e
    }
  }

  override suspend fun updateOnlineDefect(
    defectId: String,
    defectDescription: String,
    severity: DefectSeverity,
    status: DefectStatus,
    resolvedByUid: String,
    resolvedByName: String,
    resolutionNotes: String,
    attendedScheduleDate: String,
    attendedJobCardSection: String
  ) {
    requireAuthUid()
    val cleanId = defectId.trim()
    if (cleanId.isBlank()) return
    val docRef = depotDoc().collection("onlineDefects").document(cleanId)
    val cleanDescription = defectDescription.trim().take(600)
    val isClosed = status == DefectStatus.RESOLVED || status == DefectStatus.ATTENDED_IN_SHED
    val cleanScheduleDate = if (status == DefectStatus.ATTENDED_IN_SHED) {
      attendedScheduleDate.trim().take(10)
    } else {
      ""
    }
    val cleanJobCardSection = if (status == DefectStatus.ATTENDED_IN_SHED) {
      JobCardSection.fromRaw(attendedJobCardSection)?.name.orEmpty()
    } else {
      ""
    }
    try {
      docRef.update(
        mapOf(
          "defectDescription" to cleanDescription,
          "severity" to severity.name,
          "status" to status.name,
          "resolvedByUid" to if (isClosed) resolvedByUid.trim().take(128) else "",
          "resolvedByName" to if (isClosed) resolvedByName.trim().take(100) else "",
          "resolutionNotes" to if (isClosed) resolutionNotes.trim().take(400) else "",
          "attendedScheduleDate" to cleanScheduleDate,
          "attendedJobCardSection" to cleanJobCardSection,
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  override suspend fun deleteOnlineDefect(defectId: String) {
    requireAuthUid()
    val cleanId = defectId.trim()
    if (cleanId.isBlank()) return
    val docRef = depotDoc().collection("onlineDefects").document(cleanId)
    try {
      docRef.delete().awaitLocalOrServer(OperationType.DELETE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  override suspend fun deleteDutyPermission(permissionId: String) {
    requireAuthUid()
    val docRef = depotDoc().collection("dutyPermissions").document(permissionId)
    try {
      docRef.delete().awaitLocalOrServer(OperationType.DELETE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  private fun normalizeEmailKey(email: String): String = email.trim().lowercase().take(200)

  private fun isValidEmailKey(emailKey: String): Boolean =
    emailKey.length in 3..200 && emailKey.matches(EMAIL_KEY_REGEX)

  private fun inviteDocRef(emailKey: String) =
    depotDoc().collection("roleInvites").document(emailKey)

  private suspend fun upsertRoleInvite(
    emailKey: String,
    username: String,
    displayName: String,
    role: UserRole,
    staffId: String,
    updatedByUid: String,
    mustChangePassword: Boolean? = null
  ) {
    if (!isValidEmailKey(emailKey)) return
    val ref = inviteDocRef(emailKey)
    val exists = runCatching { ref.get().await().exists() }.getOrDefault(false)
    if (exists) {
      val updateMap = mutableMapOf<String, Any>(
        "username" to username.take(64),
        "displayName" to displayName.take(100),
        "role" to role.name,
        "staffId" to staffId.take(128),
        "updatedByUid" to updatedByUid.take(128),
        "updatedAt" to FieldValue.serverTimestamp()
      )
      if (mustChangePassword != null) {
        updateMap["mustChangePassword"] = mustChangePassword
      }
      ref.update(updateMap).await()
    } else {
      ref.set(
        mapOf(
          "email" to emailKey,
          "username" to username.take(64),
          "displayName" to displayName.take(100),
          "role" to role.name,
          "staffId" to staffId.take(128),
          "mustChangePassword" to (mustChangePassword ?: true),
          "updatedByUid" to updatedByUid.take(128),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()
    }
  }

  override fun observeAllUserProfiles(): Flow<List<DepotUserProfile>> = flow {
    requireAuthUid()
    val rolesCol = depotDoc().collection("userRoles")
    val invitesCol = depotDoc().collection("roleInvites")
    val rolesFlow = rolesCol.snapshots()
      .map { snapshot ->
        snapshot.toObjects(
          DepotUserProfile::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        )
      }
      .catch { error ->
        logStreamError(error, OperationType.LIST, rolesCol.path)
        throw error
      }
    val invitesFlow = invitesCol.snapshots()
      .map { snapshot ->
        snapshot.toObjects(
          RoleInvite::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        )
      }
      .catch { error ->
        logStreamError(error, OperationType.LIST, invitesCol.path)
        emit(emptyList())
      }

    emitAll(
      combine(rolesFlow, invitesFlow) { activeProfiles, invites ->
        val registeredEmails = activeProfiles
          .mapNotNull { it.email.trim().lowercase().takeIf { e -> e.isNotBlank() } }
          .toHashSet()
        val pendingInvites = invites
          .filter { invite ->
            val key = normalizeEmailKey(invite.email.ifBlank { invite.id })
            key.isNotBlank() && key !in registeredEmails
          }
          .map { invite ->
            val key = normalizeEmailKey(invite.email.ifBlank { invite.id })
            val inviteUid = "${DepotUserProfile.CLOUD_INVITE_UID_PREFIX}$key"
            DepotUserProfile(
              id = inviteUid,
              uid = inviteUid,
              username = invite.username,
              email = key,
              displayName = invite.displayName.ifBlank { key },
              role = invite.role,
              staffId = invite.staffId,
              updatedByUid = invite.updatedByUid,
              createdAt = invite.createdAt,
              updatedAt = invite.updatedAt
            )
          }
        (activeProfiles + pendingInvites).sortedBy { it.displayName.uppercase() }
      }
    )
  }

  override suspend fun ensureUserProfile(
    uid: String,
    email: String,
    displayName: String
  ): DepotUserProfile {
    requireAuthUid()
    val docRef = depotDoc().collection("userRoles").document(uid)
    return try {
      val snapshot = docRef.getOfflineAware()
      val effectiveAuthEmail = email.trim().ifBlank { auth.currentUser?.email?.trim().orEmpty() }
      val cleanEmail = effectiveAuthEmail.take(200)
      val emailKey = normalizeEmailKey(cleanEmail)
      val cleanName = displayName.trim().ifBlank { cleanEmail.ifBlank { "Depot Member" } }.take(100)
      val isBootstrapAdmin = cleanEmail.equals(DepotRoleManager.ADMIN_EMAIL, ignoreCase = true)

      val matchingInvite = if (isValidEmailKey(emailKey)) {
        runCatching {
          val invSnap = inviteDocRef(emailKey).getOfflineAware(timeoutMs = 2_000L)
          if (invSnap != null && invSnap.exists()) {
            invSnap.toObject(RoleInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        }.getOrNull()
      } else {
        null
      }

      if (snapshot == null || !snapshot.exists()) {
        if (!isBootstrapAdmin && matchingInvite == null) {
          throw IllegalStateException("Account does not exist. Contact Admin for creation of account.")
        }
        val assignedRole = when {
          isBootstrapAdmin -> UserRole.ADMIN
          matchingInvite != null -> matchingInvite.roleEnum
          else -> throw IllegalStateException("Account does not exist. Contact Admin for creation of account.")
        }
        val assignedStaffId = matchingInvite?.staffId?.trim()?.take(128).orEmpty()
        val assignedUsername = matchingInvite?.username?.trim()?.lowercase()?.take(64).orEmpty()
        val assignedDisplayName = matchingInvite?.displayName?.trim()?.takeIf { it.isNotBlank() }?.take(100)
          ?: cleanName

        val createPayload = mutableMapOf<String, Any>(
          "uid" to uid,
          "email" to cleanEmail,
          "displayName" to assignedDisplayName,
          "role" to assignedRole.name,
          "staffId" to assignedStaffId,
          "updatedByUid" to uid,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
        if (assignedUsername.isNotBlank()) {
          createPayload["username"] = assignedUsername
        }
        docRef.set(createPayload).awaitLocalOrServer(OperationType.CREATE, docRef.path)
        DepotUserProfile(
          id = uid,
          uid = uid,
          username = assignedUsername,
          email = cleanEmail,
          displayName = assignedDisplayName,
          role = assignedRole.name,
          staffId = assignedStaffId,
          updatedByUid = uid
        )
      } else {
        val existing = snapshot.toObject(DepotUserProfile::class.java)
          ?: DepotUserProfile(id = uid, uid = uid, email = cleanEmail, displayName = cleanName)
        val effectiveIsAdmin = isBootstrapAdmin || existing.email.equals(DepotRoleManager.ADMIN_EMAIL, ignoreCase = true)
        val needsAdminUpgrade = effectiveIsAdmin && existing.roleEnum != UserRole.ADMIN
        val needsInviteSync = !effectiveIsAdmin && matchingInvite != null && (
          existing.roleEnum != matchingInvite.roleEnum ||
            existing.staffId != matchingInvite.staffId ||
            (matchingInvite.username.isNotBlank() && existing.username != matchingInvite.username)
          )
        val effectiveName = matchingInvite?.displayName?.trim()?.takeIf { it.isNotBlank() }?.take(100)
          ?: cleanName
        val needsMetadataUpdate = existing.displayName != effectiveName ||
          (cleanEmail.isNotBlank() && existing.email != cleanEmail)

        if (needsAdminUpgrade) {
          docRef.update(
            mapOf(
              "displayName" to cleanName,
              "email" to cleanEmail.ifBlank { existing.email },
              "role" to UserRole.ADMIN.name,
              "updatedByUid" to uid,
              "updatedAt" to FieldValue.serverTimestamp()
            )
          ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
          existing.copy(
            role = UserRole.ADMIN.name,
            displayName = cleanName,
            email = cleanEmail.ifBlank { existing.email },
            updatedByUid = uid
          )
        } else if (needsInviteSync) {
          val invite = checkNotNull(matchingInvite)
          val inviteUsername = invite.username.trim().lowercase().take(64)
          val inviteStaffId = invite.staffId.trim().take(128)
          val updates = mutableMapOf<String, Any>(
            "role" to invite.roleEnum.name,
            "staffId" to inviteStaffId,
            "displayName" to effectiveName,
            "email" to cleanEmail.ifBlank { existing.email },
            "updatedAt" to FieldValue.serverTimestamp()
          )
          if (inviteUsername.isNotBlank()) {
            updates["username"] = inviteUsername
          }
          docRef.update(updates).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
          existing.copy(
            role = invite.roleEnum.name,
            staffId = inviteStaffId,
            username = inviteUsername.ifBlank { existing.username },
            displayName = effectiveName,
            email = cleanEmail.ifBlank { existing.email }
          )
        } else if (needsMetadataUpdate) {
          docRef.update(
            mapOf(
              "displayName" to cleanName,
              "email" to cleanEmail.ifBlank { existing.email },
              "updatedAt" to FieldValue.serverTimestamp()
            )
          ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
          existing.copy(displayName = cleanName, email = cleanEmail.ifBlank { existing.email })
        } else {
          existing
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  override suspend fun updateUserRole(
    targetUid: String,
    role: UserRole,
    staffId: String,
    updatedByUid: String
  ) {
    val authUid = requireAuthUid()
    val cleanStaffId = staffId.trim().take(128)
    val actorUid = updatedByUid.ifBlank { authUid }.take(128)
    if (targetUid.startsWith(DepotUserProfile.CLOUD_INVITE_UID_PREFIX)) {
      val emailKey = normalizeEmailKey(targetUid.removePrefix(DepotUserProfile.CLOUD_INVITE_UID_PREFIX))
      val invRef = inviteDocRef(emailKey)
      try {
        invRef.update(
          mapOf(
            "role" to role.name,
            "staffId" to cleanStaffId,
            "updatedByUid" to actorUid,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, invRef.path)
        throw e
      }
      return
    }

    val docRef = depotDoc().collection("userRoles").document(targetUid)
    try {
      val currentSnap = runCatching { docRef.get().await() }.getOrNull()
      val existingProfile = currentSnap?.toObject(DepotUserProfile::class.java)
      docRef.update(
        mapOf(
          "role" to role.name,
          "staffId" to cleanStaffId,
          "updatedByUid" to actorUid,
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()
      val emailKey = normalizeEmailKey(existingProfile?.email.orEmpty())
      if (isValidEmailKey(emailKey)) {
        runCatching {
          upsertRoleInvite(
            emailKey = emailKey,
            username = existingProfile?.username.orEmpty(),
            displayName = existingProfile?.displayName?.ifBlank { emailKey } ?: emailKey,
            role = role,
            staffId = cleanStaffId,
            updatedByUid = actorUid
          )
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  override suspend fun authenticateLocalUser(username: String, password: String): DepotUserProfile? = null

  override suspend fun createUserAccount(
    username: String,
    password: String,
    displayName: String,
    email: String,
    role: UserRole,
    staffId: String,
    createdByUid: String
  ): DepotUserProfile {
    val authUid = requireAuthUid()
    val cleanEmail = normalizeEmailKey(email)
    require(isValidEmailKey(cleanEmail)) {
      "Enter the user's Google Email (e.g. name@gmail.com) so they can sign in on their phone."
    }
    val derivedUsername = username.trim().lowercase().ifBlank {
      cleanEmail.substringBefore("@").replace(Regex("[^a-z0-9._-]"), "")
    }.take(64)
    val cleanName = displayName.trim().take(100)
    require(cleanName.isNotBlank()) { "Full name is required." }

    val cleanStaffId = staffId.trim().take(128)
    val actorUid = createdByUid.ifBlank { authUid }.take(128)
    val effectiveRole = if (DepotRoleManager.isBootstrapAdminEmail(cleanEmail, cleanName)) {
      UserRole.ADMIN
    } else {
      role
    }

    try {
      // Save/update the verified email role invite with default password Test@123 (mustChangePassword = true).
      upsertRoleInvite(
        emailKey = cleanEmail,
        username = derivedUsername,
        displayName = cleanName,
        role = effectiveRole,
        staffId = cleanStaffId,
        updatedByUid = actorUid,
        mustChangePassword = true
      )

      // If this user has ALREADY signed in with Google on another phone, update their live userRoles doc too.
      val existingUserDoc = runCatching {
        depotDoc().collection("userRoles").get().await().documents.firstOrNull { doc ->
          doc.getString("email")?.trim()?.equals(cleanEmail, ignoreCase = true) == true
        }
      }.getOrNull()

      if (existingUserDoc != null) {
        existingUserDoc.reference.update(
          mapOf(
            "username" to derivedUsername,
            "displayName" to cleanName,
            "email" to cleanEmail,
            "role" to effectiveRole.name,
            "staffId" to cleanStaffId,
            "updatedByUid" to actorUid,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
        return DepotUserProfile(
          id = existingUserDoc.id,
          uid = existingUserDoc.id,
          username = derivedUsername,
          email = cleanEmail,
          displayName = cleanName,
          role = effectiveRole.name,
          staffId = cleanStaffId,
          updatedByUid = actorUid
        )
      }

      val inviteUid = "${DepotUserProfile.CLOUD_INVITE_UID_PREFIX}$cleanEmail"
      return DepotUserProfile(
        id = inviteUid,
        uid = inviteUid,
        username = derivedUsername,
        email = cleanEmail,
        displayName = cleanName,
        role = effectiveRole.name,
        staffId = cleanStaffId,
        updatedByUid = actorUid
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, inviteDocRef(cleanEmail).path)
      throw e
    }
  }

  override suspend fun updateUserAccount(
    targetUid: String,
    username: String,
    displayName: String,
    email: String,
    role: UserRole,
    staffId: String,
    newPassword: String?,
    updatedByUid: String
  ) {
    val authUid = requireAuthUid()
    val cleanEmail = normalizeEmailKey(email)
    val cleanUsername = username.trim().lowercase().take(64)
    val cleanName = displayName.trim().take(100)
    val cleanStaffId = staffId.trim().take(128)
    val actorUid = updatedByUid.ifBlank { authUid }.take(128)
    require(cleanName.isNotBlank()) { "Full name is required." }

    if (targetUid.startsWith(DepotUserProfile.CLOUD_INVITE_UID_PREFIX)) {
      val oldEmailKey = normalizeEmailKey(targetUid.removePrefix(DepotUserProfile.CLOUD_INVITE_UID_PREFIX))
      val targetEmailKey = if (isValidEmailKey(cleanEmail)) cleanEmail else oldEmailKey
      require(isValidEmailKey(targetEmailKey)) { "A valid Google Email is required." }
      try {
        upsertRoleInvite(
          emailKey = targetEmailKey,
          username = cleanUsername,
          displayName = cleanName,
          role = role,
          staffId = cleanStaffId,
          updatedByUid = actorUid
        )
        if (targetEmailKey != oldEmailKey && isValidEmailKey(oldEmailKey)) {
          runCatching { inviteDocRef(oldEmailKey).delete().await() }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, inviteDocRef(targetEmailKey).path)
        throw e
      }
      return
    }

    val docRef = depotDoc().collection("userRoles").document(targetUid)
    try {
      docRef.update(
        mapOf(
          "username" to cleanUsername,
          "displayName" to cleanName,
          "email" to cleanEmail,
          "role" to role.name,
          "staffId" to cleanStaffId,
          "updatedByUid" to actorUid,
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()
      if (isValidEmailKey(cleanEmail)) {
        runCatching {
          upsertRoleInvite(
            emailKey = cleanEmail,
            username = cleanUsername,
            displayName = cleanName,
            role = role,
            staffId = cleanStaffId,
            updatedByUid = actorUid
          )
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  override suspend fun deleteUserAccount(targetUid: String) {
    val authUid = requireAuthUid()
    require(targetUid != authUid) { "Cannot delete the currently signed-in account." }
    if (targetUid.startsWith(DepotUserProfile.CLOUD_INVITE_UID_PREFIX)) {
      val emailKey = normalizeEmailKey(targetUid.removePrefix(DepotUserProfile.CLOUD_INVITE_UID_PREFIX))
      val invRef = inviteDocRef(emailKey)
      try {
        invRef.delete().await()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, invRef.path)
        throw e
      }
      return
    }

    val docRef = depotDoc().collection("userRoles").document(targetUid)
    try {
      val existingSnap = runCatching { docRef.get().await() }.getOrNull()
      val existingEmail = existingSnap?.getString("email").orEmpty()
      val existingUsername = existingSnap?.getString("username")?.trim()?.lowercase().orEmpty()
      docRef.delete().await()
      val emailKey = normalizeEmailKey(existingEmail)
      if (isValidEmailKey(emailKey)) {
        runCatching { inviteDocRef(emailKey).delete().await() }
      }
      if (existingUsername.isNotBlank()) {
        runCatching { depotDoc().collection("usernames").document(existingUsername).delete().await() }
      }
      runCatching { depotDoc().collection("userCredentials").document(targetUid).delete().await() }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  override suspend fun changeUserPassword(
    targetUid: String,
    currentPassword: String,
    newPassword: String
  ): Boolean {
    val authUid = requireAuthUid()
    if (authUid != targetUid || newPassword.length < 6) return false
    val credRef = depotDoc().collection("userCredentials").document(authUid)
    val roleRef = depotDoc().collection("userRoles").document(authUid)
    return try {
      val credSnap = credRef.get().await()
      if (!credSnap.exists()) return false
      val roleSnap = runCatching { roleRef.get().await() }.getOrNull()
      val existingSalt = credSnap.getString("passwordSalt").orEmpty()
      val existingHash = credSnap.getString("passwordHash").orEmpty()
      val isPendingDefaultChange = (credSnap.getBoolean("mustChangePassword") == true) ||
        (credSnap.getBoolean("forcePasswordChange") == true) ||
        (credSnap.getBoolean("requirePasswordChange") == true) ||
        (roleSnap?.getBoolean("mustChangePassword") == true) ||
        (roleSnap?.getBoolean("forcePasswordChange") == true) ||
        (roleSnap?.getBoolean("requirePasswordChange") == true)

      val currentMatches = com.example.auth.PasswordHasher.verifyPassword(currentPassword, existingSalt, existingHash) ||
        (isPendingDefaultChange && currentPassword == DepotRoleManager.DEFAULT_USER_PASSWORD)
      if (!currentMatches) {
        return false
      }
      val (newSalt, newHash) = com.example.auth.PasswordHasher.hashPassword(newPassword)
      val credUpdate = mutableMapOf<String, Any>(
        "passwordSalt" to newSalt,
        "passwordHash" to newHash,
        "mustChangePassword" to false,
        "updatedAt" to FieldValue.serverTimestamp()
      )
      if (credSnap.contains("requirePasswordChange")) {
        credUpdate["requirePasswordChange"] = false
      }
      if (credSnap.contains("forcePasswordChange")) {
        credUpdate["forcePasswordChange"] = false
      }
      if (credSnap.contains("passwordChanged")) {
        credUpdate["passwordChanged"] = true
      }
      credRef.update(credUpdate).await()

      // Best-effort clear of mustChangePassword flag on userRoles/{authUid} and roleInvites/{email}
      // so PWA and Android stay 100% in sync with zero double prompts.
      runCatching {
        if (roleSnap?.exists() == true) {
          val roleUpdate = mutableMapOf<String, Any>(
            "mustChangePassword" to false,
            "updatedAt" to FieldValue.serverTimestamp()
          )
          if (roleSnap.contains("requirePasswordChange")) {
            roleUpdate["requirePasswordChange"] = false
          }
          if (roleSnap.contains("forcePasswordChange")) {
            roleUpdate["forcePasswordChange"] = false
          }
          if (roleSnap.contains("passwordChanged")) {
            roleUpdate["passwordChanged"] = true
          }
          roleRef.update(roleUpdate).await()
        }
      }
      val emailKey = normalizeEmailKey(
        credSnap.getString("email").orEmpty().ifBlank { auth.currentUser?.email.orEmpty() }
      )
      if (isValidEmailKey(emailKey)) {
        runCatching {
          val invRef = inviteDocRef(emailKey)
          val invSnap = invRef.get().await()
          if (invSnap.exists()) {
            val invUpdate = mutableMapOf<String, Any>(
              "mustChangePassword" to false,
              "updatedAt" to FieldValue.serverTimestamp()
            )
            if (invSnap.contains("requirePasswordChange")) {
              invUpdate["requirePasswordChange"] = false
            }
            if (invSnap.contains("forcePasswordChange")) {
              invUpdate["forcePasswordChange"] = false
            }
            if (invSnap.contains("passwordChanged")) {
              invUpdate["passwordChanged"] = true
            }
            invRef.update(invUpdate).await()
          }
        }
      }
      true
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, credRef.path)
      false
    }
  }

  override suspend fun seedDefaultRosterIfEmpty(): Boolean {
    requireAuthUid()
    val staffCol = depotDoc().collection("staff")
    return try {
      // Strictly verify emptiness against SERVER so an empty offline cache never queues duplicate seed writes
      val existing = withTimeoutOrNull(5_000L) {
        runCatching { staffCol.limit(1).get(Source.SERVER).await() }.getOrNull()
      } ?: return false
      if (!existing.isEmpty) return false

      val initial = DefaultPpioRoster.initialStaff(depotId)
      val batch = db.batch()
      for (member in initial) {
        val docRef = staffCol.document(member.id)
        batch.set(
          docRef,
          mapOf(
            "userId" to depotId,
            "serialNo" to member.serialNo,
            "name" to member.name,
            "designation" to member.designation,
            "competency" to member.competency,
            "stationDuty" to member.stationDuty,
            "shedDuty" to member.shedDuty,
            "weeklyRestDay" to member.weeklyRestDay,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
      }
      batch.commit().awaitLocalOrServer(OperationType.WRITE, staffCol.path)
      true
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, staffCol.path)
      throw e
    }
  }

  override suspend fun addStaffMember(member: StaffMember): String {
    requireAuthUid()
    val id = member.id.takeIf { it.isNotBlank() }
      ?: "staff_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    val docRef = depotDoc().collection("staff").document(id)
    val cleanDueDate = member.trainingDueDate.trim().take(10)
    val cleanCourse = if (cleanDueDate.isBlank()) "" else member.trainingCourse.trim().take(100)
    val cleanPhone = member.phoneNumber.trim().take(20)
    val cleanSecondaryPhone = member.secondaryPhoneNumber.trim().take(20)
    try {
      val exists = docRef.existsOfflineAware()
      if (exists) {
        docRef.update(
          mapOf(
            "serialNo" to member.serialNo.coerceIn(1L, 9999L),
            "name" to member.name.trim().take(100),
            "designation" to member.designation,
            "competency" to member.competency,
            "stationDuty" to member.stationDuty,
            "shedDuty" to member.shedDuty,
            "weeklyRestDay" to member.weeklyRestDay,
            "trainingDueDate" to cleanDueDate,
            "trainingCourse" to cleanCourse,
            "phoneNumber" to cleanPhone,
            "secondaryPhoneNumber" to cleanSecondaryPhone,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
      } else {
        docRef.set(
          mapOf(
            "userId" to depotId,
            "serialNo" to member.serialNo.coerceIn(1L, 9999L),
            "name" to member.name.trim().take(100),
            "designation" to member.designation,
            "competency" to member.competency,
            "stationDuty" to member.stationDuty,
            "shedDuty" to member.shedDuty,
            "weeklyRestDay" to member.weeklyRestDay,
            "trainingDueDate" to cleanDueDate,
            "trainingCourse" to cleanCourse,
            "phoneNumber" to cleanPhone,
            "secondaryPhoneNumber" to cleanSecondaryPhone,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.CREATE, docRef.path)
      }
      return id
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      throw e
    }
  }

  override suspend fun updateStaffMember(member: StaffMember) {
    requireAuthUid()
    val docRef = depotDoc().collection("staff").document(member.id)
    val cleanDueDate = member.trainingDueDate.trim().take(10)
    val cleanCourse = if (cleanDueDate.isBlank()) "" else member.trainingCourse.trim().take(100)
    val cleanPhone = member.phoneNumber.trim().take(20)
    val cleanSecondaryPhone = member.secondaryPhoneNumber.trim().take(20)
    try {
      docRef.update(
        mapOf(
          "serialNo" to member.serialNo.coerceIn(1L, 9999L),
          "name" to member.name.trim().take(100),
          "designation" to member.designation,
          "competency" to member.competency,
          "stationDuty" to member.stationDuty,
          "shedDuty" to member.shedDuty,
          "weeklyRestDay" to member.weeklyRestDay,
          "trainingDueDate" to cleanDueDate,
          "trainingCourse" to cleanCourse,
          "phoneNumber" to cleanPhone,
          "secondaryPhoneNumber" to cleanSecondaryPhone,
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  override suspend fun deleteStaffMember(staffId: String) {
    requireAuthUid()
    val docRef = depotDoc().collection("staff").document(staffId)
    try {
      docRef.delete().awaitLocalOrServer(OperationType.DELETE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  override suspend fun updateStaffRestDay(staffId: String, restDay: WeeklyRestDay) {
    requireAuthUid()
    val docRef = depotDoc().collection("staff").document(staffId)
    try {
      docRef.update(
        mapOf(
          "weeklyRestDay" to restDay.name,
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  override suspend fun updateStaffTrainingDue(
    staffId: String,
    trainingDueDate: String,
    trainingCourse: String
  ) {
    requireAuthUid()
    val docRef = depotDoc().collection("staff").document(staffId)
    val cleanDueDate = trainingDueDate.trim().take(10)
    val cleanCourse = if (cleanDueDate.isBlank()) "" else trainingCourse.trim().take(100)
    try {
      docRef.update(
        mapOf(
          "trainingDueDate" to cleanDueDate,
          "trainingCourse" to cleanCourse,
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  override suspend fun batchUpdateRestDays(updates: Map<String, WeeklyRestDay>) {
    requireAuthUid()
    val staffCol = depotDoc().collection("staff")
    try {
      val batch = db.batch()
      updates.forEach { (staffId, restDay) ->
        batch.update(
          staffCol.document(staffId),
          mapOf(
            "weeklyRestDay" to restDay.name,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
      }
      batch.commit().awaitLocalOrServer(OperationType.UPDATE, staffCol.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, staffCol.path)
      throw e
    }
  }

  override suspend fun saveSlotAssignment(assignment: ShiftSlotAssignment, existingDocPresent: Boolean) {
    requireAuthUid()
    val docId = assignment.id.ifBlank {
      "${assignment.date}_${assignment.shiftType}_${assignment.dutyArea}_${assignment.slotIndex}"
    }
    val docRef = depotDoc().collection("assignments").document(docId)
    try {
      val shouldUpdate = existingDocPresent || docRef.existsOfflineAware()
      if (shouldUpdate) {
        docRef.update(
          mapOf(
            "date" to assignment.date,
            "shiftType" to assignment.shiftType,
            "dutyArea" to assignment.dutyArea,
            "roleType" to assignment.roleType,
            "slotIndex" to assignment.slotIndex,
            "staffId" to assignment.staffId,
            "staffName" to assignment.staffName,
            "isEmergencyOverride" to assignment.isEmergencyOverride,
            "overrideReason" to assignment.overrideReason.take(300),
            "approvedLocked" to assignment.approvedLocked,
            "approvedByName" to assignment.approvedByName.take(100),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
      } else {
        docRef.set(
          mapOf(
            "userId" to depotId,
            "date" to assignment.date,
            "shiftType" to assignment.shiftType,
            "dutyArea" to assignment.dutyArea,
            "roleType" to assignment.roleType,
            "slotIndex" to assignment.slotIndex,
            "staffId" to assignment.staffId,
            "staffName" to assignment.staffName,
            "isEmergencyOverride" to assignment.isEmergencyOverride,
            "overrideReason" to assignment.overrideReason.take(300),
            "approvedLocked" to assignment.approvedLocked,
            "approvedByName" to assignment.approvedByName.take(100),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.CREATE, docRef.path)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  override suspend fun batchSaveAssignments(assignments: List<ShiftSlotAssignment>, existingIds: Set<String>) {
    requireAuthUid()
    val col = depotDoc().collection("assignments")
    try {
      val verifiedExistingIds = withTimeoutOrNull(2_500L) {
        runCatching { col.get(Source.DEFAULT).await().documents.mapTo(HashSet()) { it.id } }.getOrNull()
      } ?: runCatching {
        col.get(Source.CACHE).await().documents.mapTo(HashSet()) { it.id }
      }.getOrElse { existingIds }
      val chunks = assignments.chunked(400)
      for (chunk in chunks) {
        val batch = db.batch()
        for (assignment in chunk) {
          val docId = assignment.id.ifBlank {
            "${assignment.date}_${assignment.shiftType}_${assignment.dutyArea}_${assignment.slotIndex}"
          }
          val docRef = col.document(docId)
          if (verifiedExistingIds.contains(docId)) {
            batch.update(
              docRef,
              mapOf(
                "date" to assignment.date,
                "shiftType" to assignment.shiftType,
                "dutyArea" to assignment.dutyArea,
                "roleType" to assignment.roleType,
                "slotIndex" to assignment.slotIndex,
                "staffId" to assignment.staffId,
                "staffName" to assignment.staffName,
                "isEmergencyOverride" to assignment.isEmergencyOverride,
                "overrideReason" to assignment.overrideReason.take(300),
                "approvedLocked" to assignment.approvedLocked,
                "approvedByName" to assignment.approvedByName.take(100),
                "updatedAt" to FieldValue.serverTimestamp()
              )
            )
          } else {
            batch.set(
              docRef,
              mapOf(
                "userId" to depotId,
                "date" to assignment.date,
                "shiftType" to assignment.shiftType,
                "dutyArea" to assignment.dutyArea,
                "roleType" to assignment.roleType,
                "slotIndex" to assignment.slotIndex,
                "staffId" to assignment.staffId,
                "staffName" to assignment.staffName,
                "isEmergencyOverride" to assignment.isEmergencyOverride,
                "overrideReason" to assignment.overrideReason.take(300),
                "approvedLocked" to assignment.approvedLocked,
                "approvedByName" to assignment.approvedByName.take(100),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
              )
            )
          }
        }
        batch.commit().awaitLocalOrServer(OperationType.WRITE, col.path)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, col.path)
      throw e
    }
  }

  override suspend fun clearSlotAssignment(assignmentId: String) {
    requireAuthUid()
    val docRef = depotDoc().collection("assignments").document(assignmentId)
    try {
      docRef.delete().awaitLocalOrServer(OperationType.DELETE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  override suspend fun batchClearAssignments(assignmentIds: List<String>) {
    if (assignmentIds.isEmpty()) return
    requireAuthUid()
    val col = depotDoc().collection("assignments")
    try {
      for (chunk in assignmentIds.distinct().chunked(400)) {
        val batch = db.batch()
        for (id in chunk) {
          batch.delete(col.document(id))
        }
        batch.commit().awaitLocalOrServer(OperationType.DELETE, col.path)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, col.path)
      throw e
    }
  }

  override suspend fun submitDutyDraft(draft: DutyApprovalRequest): String {
    val uid = requireAuthUid()
    val serializedSlots = draft.proposedSlots.map { it.toFirestoreMap() }
    val serializedDispositions = draft.unassignedDispositions.map { it.toFirestoreMap() }
    val cleanName = draft.submittedByName.trim().ifBlank { "Storemate" }.take(100)
    fun buildCreatePayload(): Map<String, Any> = mapOf(
      "depotId" to depotId,
      "dutyDate" to draft.dutyDate,
      "status" to DutyDraftStatus.PENDING.name,
      "submittedByUid" to uid,
      "submittedByName" to cleanName,
      "reviewedByUid" to "",
      "reviewedByName" to "",
      "reviewNotes" to "",
      "proposedSlots" to serializedSlots,
      "unassignedDispositions" to serializedDispositions,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp()
    )
    fun buildUpdatePayload(): Map<String, Any> = mapOf(
      "proposedSlots" to serializedSlots,
      "unassignedDispositions" to serializedDispositions,
      "submittedByName" to cleanName,
      "updatedAt" to FieldValue.serverTimestamp()
    )
    fun newDraftId(): String = "draft_${UUID.randomUUID().toString().replace("-", "").take(14)}"

    var activeId = draft.id.takeIf { it.isNotBlank() } ?: newDraftId()
    var docRef = depotDoc().collection("dutyDrafts").document(activeId)
    try {
      suspend fun executeSubmit(forceFreshDoc: Boolean = false): String {
        if (forceFreshDoc) {
          activeId = newDraftId()
          docRef = depotDoc().collection("dutyDrafts").document(activeId)
          docRef.set(buildCreatePayload())
            .awaitLocalOrServer(OperationType.CREATE, docRef.path, timeoutMs = 8_000L)
          return activeId
        }
        val exists = draft.id.isNotBlank() && docRef.existsOfflineAware()
        if (exists) {
          try {
            docRef.update(buildUpdatePayload())
              .awaitLocalOrServer(OperationType.UPDATE, docRef.path, timeoutMs = 8_000L)
            return activeId
          } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
              docRef.set(buildCreatePayload())
                .awaitLocalOrServer(OperationType.CREATE, docRef.path, timeoutMs = 8_000L)
              return activeId
            }
            throw e
          }
        } else {
          docRef.set(buildCreatePayload())
            .awaitLocalOrServer(OperationType.CREATE, docRef.path, timeoutMs = 8_000L)
          return activeId
        }
      }

      return try {
        executeSubmit(forceFreshDoc = false)
      } catch (e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
          runCatching { auth.currentUser?.getIdToken(true)?.await() }
          executeSubmit(forceFreshDoc = draft.id.isNotBlank())
        } else {
          throw e
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  override suspend fun approveDutyDraft(
    draft: DutyApprovalRequest,
    reviewerUid: String,
    reviewerName: String,
    cycleAssignmentIdsToClear: List<String>,
    existingAssignmentIds: Set<String>
  ) {
    val uid = requireAuthUid()
    val effectiveReviewerUid = reviewerUid.ifBlank { uid }
    val cleanReviewerName = reviewerName.trim().ifBlank { "Supervisor" }.take(100)

    val assignmentsCol = depotDoc().collection("assignments")
    val draftRef = depotDoc().collection("dutyDrafts").document(draft.id)
    val lockRef = depotDoc().collection("dutyLocks").document(draft.dutyDate)

    try {
      val lockExists = lockRef.existsOfflineAware()
      val proposedIds = draft.proposedSlots.mapTo(HashSet()) { it.slotId }
      val batch = db.batch()

      // Remove existing cycle slots that are no longer in the approved draft
      cycleAssignmentIdsToClear
        .distinct()
        .filter { it !in proposedIds }
        .forEach { staleId ->
          batch.delete(assignmentsCol.document(staleId))
        }

      // Publish all proposed slots as approved & locked
      draft.proposedSlots.forEach { slotEntry ->
        val slotDocRef = assignmentsCol.document(slotEntry.slotId)
        if (slotEntry.slotId in existingAssignmentIds) {
          batch.update(
            slotDocRef,
            mapOf(
              "date" to slotEntry.date,
              "shiftType" to slotEntry.shiftType,
              "dutyArea" to slotEntry.dutyArea,
              "roleType" to slotEntry.roleType,
              "slotIndex" to slotEntry.slotIndex,
              "staffId" to slotEntry.staffId,
              "staffName" to slotEntry.staffName,
              "isEmergencyOverride" to slotEntry.isEmergencyOverride,
              "overrideReason" to slotEntry.overrideReason.take(300),
              "approvedLocked" to true,
              "approvedByName" to cleanReviewerName,
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
        } else {
          batch.set(
            slotDocRef,
            mapOf(
              "userId" to depotId,
              "date" to slotEntry.date,
              "shiftType" to slotEntry.shiftType,
              "dutyArea" to slotEntry.dutyArea,
              "roleType" to slotEntry.roleType,
              "slotIndex" to slotEntry.slotIndex,
              "staffId" to slotEntry.staffId,
              "staffName" to slotEntry.staffName,
              "isEmergencyOverride" to slotEntry.isEmergencyOverride,
              "overrideReason" to slotEntry.overrideReason.take(300),
              "approvedLocked" to true,
              "approvedByName" to cleanReviewerName,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
        }
      }

      // Lock dutyDate so Storemate cannot alter approved duties
      if (lockExists) {
        batch.update(
          lockRef,
          mapOf(
            "lockedByUid" to effectiveReviewerUid,
            "lockedByName" to cleanReviewerName,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
      } else {
        batch.set(
          lockRef,
          mapOf(
            "dutyDate" to draft.dutyDate,
            "lockedByUid" to effectiveReviewerUid,
            "lockedByName" to cleanReviewerName,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
      }

      // Mark draft as APPROVED
      batch.update(
        draftRef,
        mapOf(
          "status" to DutyDraftStatus.APPROVED.name,
          "reviewedByUid" to effectiveReviewerUid,
          "reviewedByName" to cleanReviewerName,
          "reviewNotes" to "Approved and published to shared depot roster.",
          "updatedAt" to FieldValue.serverTimestamp()
        )
      )

      batch.commit().awaitLocalOrServer(OperationType.WRITE, draftRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, draftRef.path)
      throw e
    }
  }

  override suspend fun rejectDutyDraft(
    draftId: String,
    reviewerUid: String,
    reviewerName: String,
    notes: String
  ) {
    val uid = requireAuthUid()
    val effectiveReviewerUid = reviewerUid.ifBlank { uid }
    val docRef = depotDoc().collection("dutyDrafts").document(draftId)
    try {
      docRef.update(
        mapOf(
          "status" to DutyDraftStatus.REJECTED.name,
          "reviewedByUid" to effectiveReviewerUid,
          "reviewedByName" to reviewerName.trim().ifBlank { "Supervisor" }.take(100),
          "reviewNotes" to notes.trim().take(300),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  override suspend fun saveReferenceWeekDays(
    days: List<ReferenceWeekDay>,
    existingIds: Set<String>,
    updatedByUid: String,
    updatedByName: String
  ) {
    if (days.isEmpty()) return
    val uid = requireAuthUid()
    val actorUid = updatedByUid.trim().take(128).ifBlank { uid }
    val actorName = updatedByName.trim().take(100).ifBlank { "Supervisor" }
    val col = depotDoc().collection("referenceWeek")
    try {
      val verifiedExistingIds = withTimeoutOrNull(2_500L) {
        runCatching { col.get(Source.DEFAULT).await().documents.mapTo(HashSet()) { it.id } }.getOrNull()
      } ?: runCatching {
        col.get(Source.CACHE).await().documents.mapTo(HashSet()) { it.id }
      }.getOrElse { existingIds }

      val batch = db.batch()
      for (day in days) {
        val docId = day.dayOfWeekEnum.name
        val docRef = col.document(docId)
        val serializedSlots = day.slots.take(45).map { slot ->
          slot.copy(
            dayOfWeek = docId,
            slotId = slot.slotId.ifBlank {
              "${docId}_${slot.shiftTypeEnum.name}_${slot.dutyAreaEnum.name}_${slot.slotIndex}"
            }
          ).toFirestoreMap()
        }
        if (verifiedExistingIds.contains(docId)) {
          batch.update(
            docRef,
            mapOf(
              "slots" to serializedSlots,
              "updatedByUid" to actorUid,
              "updatedByName" to actorName,
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
        } else {
          batch.set(
            docRef,
            mapOf(
              "depotId" to depotId,
              "dayOfWeek" to docId,
              "slots" to serializedSlots,
              "updatedByUid" to actorUid,
              "updatedByName" to actorName,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
        }
      }
      batch.commit().awaitLocalOrServer(OperationType.WRITE, col.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, col.path)
      throw e
    }
  }

  override suspend fun clearReferenceWeekDays(dayIds: List<String>) {
    if (dayIds.isEmpty()) return
    requireAuthUid()
    val col = depotDoc().collection("referenceWeek")
    try {
      val batch = db.batch()
      dayIds.distinct().forEach { id ->
        batch.delete(col.document(id))
      }
      batch.commit().awaitLocalOrServer(OperationType.DELETE, col.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, col.path)
      throw e
    }
  }

  override suspend fun addLeaveRecord(leave: LeaveRecord): String {
    val uid = requireAuthUid()
    val id = leave.id.takeIf { it.isNotBlank() }
      ?: "leave_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val docRef = depotDoc().collection("leaves").document(id)
    try {
      val exists = docRef.existsOfflineAware()
      if (exists) {
        docRef.update(
          mapOf(
            "staffId" to leave.staffId,
            "staffName" to leave.staffName,
            "leaveType" to leave.leaveType,
            "startDate" to leave.startDate,
            "endDate" to leave.endDate,
            "status" to leave.statusEnum.name,
            "forwardedToStaffId" to leave.forwardedToStaffId.trim().take(128),
            "forwardedToName" to leave.forwardedToName.trim().take(100),
            "reviewedByName" to leave.reviewedByName.trim().take(100),
            "notes" to leave.notes.trim().take(300),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
      } else {
        docRef.set(
          mapOf(
            "userId" to depotId,
            "staffId" to leave.staffId,
            "staffName" to leave.staffName,
            "leaveType" to leave.leaveType,
            "startDate" to leave.startDate,
            "endDate" to leave.endDate,
            "status" to leave.statusEnum.name,
            "appliedByUid" to leave.appliedByUid.ifBlank { uid },
            "appliedByName" to leave.appliedByName.trim().take(100),
            "forwardedToStaffId" to leave.forwardedToStaffId.trim().take(128),
            "forwardedToName" to leave.forwardedToName.trim().take(100),
            "reviewedByName" to leave.reviewedByName.trim().take(100),
            "notes" to leave.notes.trim().take(300),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.CREATE, docRef.path)
      }
      return id
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      throw e
    }
  }

  override suspend fun updateLeaveRecord(
    leaveId: String,
    leaveType: LeaveType,
    startDate: String,
    endDate: String,
    status: LeaveStatus,
    notes: String,
    reviewedByName: String,
    isSelfPendingEdit: Boolean
  ) {
    requireAuthUid()
    val docRef = depotDoc().collection("leaves").document(leaveId)
    try {
      val updates = if (isSelfPendingEdit) {
        mapOf(
          "leaveType" to leaveType.name,
          "startDate" to startDate,
          "endDate" to endDate,
          "notes" to notes.trim().take(300),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      } else {
        mapOf(
          "leaveType" to leaveType.name,
          "startDate" to startDate,
          "endDate" to endDate,
          "status" to status.name,
          "reviewedByName" to reviewedByName.trim().take(100),
          "notes" to notes.trim().take(300),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      }
      docRef.update(updates).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  override suspend fun deleteLeaveRecord(leaveId: String) {
    requireAuthUid()
    val docRef = depotDoc().collection("leaves").document(leaveId)
    try {
      docRef.delete().awaitLocalOrServer(OperationType.DELETE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  override suspend fun logEmergencyOverride(log: EmergencyOverrideLog): String {
    requireAuthUid()
    val id = "ovr_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val docRef = depotDoc().collection("overrides").document(id)
    try {
      docRef.set(
        mapOf(
          "userId" to depotId,
          "date" to log.date,
          "shiftType" to log.shiftType,
          "dutyArea" to log.dutyArea,
          "staffId" to log.staffId,
          "staffName" to log.staffName,
          "conflictSummary" to log.conflictSummary.take(300),
          "reason" to log.reason.trim().ifBlank { "Emergency operational override" }.take(300),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).awaitLocalOrServer(OperationType.CREATE, docRef.path)
      return id
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      throw e
    }
  }

  override fun observeShiftHandovers(depotId: String): Flow<List<ShiftHandoverRecord>> = flow {
    requireAuthUid()
    val collRef = db.collection("depots").document(depotId).collection("shiftHandovers")
    emitAll(
      collRef.snapshots()
        .map { snapshot ->
          snapshot.documents.mapNotNull { doc ->
            runCatching {
              doc.toObject(
                ShiftHandoverRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
              )
            }.getOrNull()
          }.sortedWith(
            compareByDescending<ShiftHandoverRecord> { it.createdAt?.seconds ?: 0L }
              .thenByDescending { it.date }
          )
        }
        .catch { error ->
          logStreamError(error, OperationType.LIST, collRef.path)
          throw error
        }
    )
  }

  override suspend fun addShiftHandover(record: ShiftHandoverRecord): String {
    val authUid = requireAuthUid()
    val docId = record.id.trim().ifBlank {
      "ho_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    }
    val docRef = depotDoc().collection("shiftHandovers").document(docId)
    val cleanNote = record.note.trim().take(1000)
    require(cleanNote.isNotBlank()) { "Handover note cannot be empty." }
    val cleanAuthor = record.createdByName.trim().ifBlank { "Shift Incharge" }.take(100)
    val payload = mapOf(
      "userId" to depotId,
      "date" to record.date.trim().take(10),
      "fromShift" to record.fromShiftEnum.name,
      "toShift" to record.toShiftEnum.name,
      "priority" to record.priorityEnum.name,
      "note" to cleanNote,
      "createdByUid" to authUid,
      "createdByName" to cleanAuthor,
      "acknowledgedByUid" to "",
      "acknowledgedByName" to "",
      "forwardedToDate" to "",
      "forwardedToShift" to "",
      "forwardedByUid" to "",
      "forwardedByName" to "",
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp()
    )
    try {
      docRef.set(payload).awaitLocalOrServer(OperationType.CREATE, docRef.path)
      return docId
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      throw e
    }
  }

  override suspend fun acknowledgeShiftHandover(
    handoverId: String,
    ackByUid: String,
    ackByName: String
  ) {
    val authUid = requireAuthUid()
    val docRef = depotDoc().collection("shiftHandovers").document(handoverId)
    val cleanUid = if (ackByUid.isBlank()) "" else authUid
    val cleanName = if (cleanUid.isBlank()) "" else ackByName.trim().ifBlank { "Shift Incharge" }.take(100)
    try {
      docRef.update(
        mapOf(
          "acknowledgedByUid" to cleanUid,
          "acknowledgedByName" to cleanName,
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  override suspend fun forwardShiftHandover(
    handoverId: String,
    targetDate: String,
    targetShift: String,
    forwardedByUid: String,
    forwardedByName: String
  ) {
    val authUid = requireAuthUid()
    val docRef = depotDoc().collection("shiftHandovers").document(handoverId)
    val cleanName = forwardedByName.trim().ifBlank { "Shift Incharge" }.take(100)
    try {
      docRef.update(
        mapOf(
          "forwardedToDate" to targetDate.trim().take(10),
          "forwardedToShift" to targetShift.trim().take(20),
          "forwardedByUid" to authUid,
          "forwardedByName" to cleanName,
          "acknowledgedByUid" to "",
          "acknowledgedByName" to "",
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  override suspend fun deleteShiftHandover(handoverId: String) {
    requireAuthUid()
    val docRef = depotDoc().collection("shiftHandovers").document(handoverId)
    try {
      docRef.delete().awaitLocalOrServer(OperationType.DELETE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  override fun observeShuntingInstructions(depotId: String): Flow<List<ShuntingInstructionRecord>> = flow {
    requireAuthUid()
    val collRef = db.collection("depots").document(depotId).collection("shuntingInstructions")
    emitAll(
      collRef.snapshots()
        .map { snapshot ->
          snapshot.documents.mapNotNull { doc ->
            runCatching {
              doc.toObject(
                ShuntingInstructionRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
              )
            }.getOrNull()
          }.sortedWith(
            compareByDescending<ShuntingInstructionRecord> { it.date }
              .thenByDescending { it.createdAt?.seconds ?: 0L }
          )
        }
        .catch { error ->
          logStreamError(error, OperationType.LIST, collRef.path)
          throw error
        }
    )
  }

  override suspend fun saveShuntingInstruction(
    record: ShuntingInstructionRecord,
    existingDocPresent: Boolean
  ): String {
    val authUid = requireAuthUid()
    val docId = record.id.trim().ifBlank {
      "shunt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    }
    val docRef = depotDoc().collection("shuntingInstructions").document(docId)
    val cleanInstructions = record.instructions.trim().take(1200)
    require(cleanInstructions.isNotBlank()) { "Shunting instructions cannot be empty." }
    val cleanAuthor = record.createdByName.trim().ifBlank { "SSE" }.take(100)
    val cleanRole = if (record.createdByRole.equals(UserRole.ADMIN.name, ignoreCase = true)) {
      UserRole.ADMIN.name
    } else {
      UserRole.SSE.name
    }
    try {
      val exists = existingDocPresent || (record.id.isNotBlank() && docRef.existsOfflineAware())
      if (exists) {
        docRef.update(
          mapOf(
            "date" to record.date.trim().take(10),
            "shiftType" to record.shiftTypeEnum.name,
            "priority" to record.priorityEnum.name,
            "instructions" to cleanInstructions,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
      } else {
        docRef.set(
          mapOf(
            "userId" to depotId,
            "date" to record.date.trim().take(10),
            "shiftType" to record.shiftTypeEnum.name,
            "priority" to record.priorityEnum.name,
            "instructions" to cleanInstructions,
            "createdByUid" to authUid,
            "createdByName" to cleanAuthor,
            "createdByRole" to cleanRole,
            "completedByUid" to "",
            "completedByName" to "",
            "forwardedToDate" to "",
            "forwardedToShift" to "",
            "forwardedByUid" to "",
            "forwardedByName" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitLocalOrServer(OperationType.CREATE, docRef.path)
      }
      return docId
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      throw e
    }
  }

  override suspend fun setShuntingInstructionCompleted(
    instructionId: String,
    completedByUid: String,
    completedByName: String
  ) {
    val authUid = requireAuthUid()
    val docRef = depotDoc().collection("shuntingInstructions").document(instructionId)
    val cleanUid = if (completedByUid.isBlank()) "" else authUid
    val cleanName = if (cleanUid.isBlank()) "" else completedByName.trim().ifBlank { "Shift Incharge" }.take(100)
    try {
      docRef.update(
        mapOf(
          "completedByUid" to cleanUid,
          "completedByName" to cleanName,
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  override suspend fun forwardShuntingInstruction(
    instructionId: String,
    targetDate: String,
    targetShift: String,
    forwardedByUid: String,
    forwardedByName: String
  ) {
    val authUid = requireAuthUid()
    val docRef = depotDoc().collection("shuntingInstructions").document(instructionId)
    val cleanName = forwardedByName.trim().ifBlank { "Shift Incharge" }.take(100)
    try {
      docRef.update(
        mapOf(
          "forwardedToDate" to targetDate.trim().take(10),
          "forwardedToShift" to targetShift.trim().take(20),
          "forwardedByUid" to authUid,
          "forwardedByName" to cleanName,
          "completedByUid" to "",
          "completedByName" to "",
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).awaitLocalOrServer(OperationType.UPDATE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  override suspend fun deleteShuntingInstruction(instructionId: String) {
    requireAuthUid()
    val docRef = depotDoc().collection("shuntingInstructions").document(instructionId)
    try {
      docRef.delete().awaitLocalOrServer(OperationType.DELETE, docRef.path)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  private fun logStreamError(
    error: Throwable,
    operationType: OperationType,
    path: String
  ) {
    val firestoreError = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    if (firestoreError == null && error is CancellationException) return
    val exceptionToLog = firestoreError ?: error
    if (auth.currentUser != null) {
      handleFirestoreError(exceptionToLog, operationType, path)
    }
  }

  private fun Any?.asSafeString(default: String = ""): String = when (this) {
    is String -> this
    is Number -> this.toString()
    is Boolean -> this.toString()
    else -> default
  }

  private fun Any?.asSafeLong(default: Long = 0L): Long = when (this) {
    is Number -> this.toLong()
    is String -> this.trim().toLongOrNull() ?: default
    else -> default
  }

  private fun Any?.asSafeBoolean(default: Boolean = false): Boolean = when (this) {
    is Boolean -> this
    is String -> this.equals("true", ignoreCase = true)
    is Number -> this.toLong() != 0L
    else -> default
  }

  private fun Any?.asSafeStringMap(): Map<String, String> {
    val raw = this as? Map<*, *> ?: return emptyMap()
    val result = LinkedHashMap<String, String>(raw.size)
    raw.forEach { (k, v) ->
      val key = k.asSafeString().trim()
      val value = v.asSafeString()
      if (key.isNotBlank() && value.isNotBlank()) {
        result[key] = value
      }
    }
    return result
  }

  private fun DocumentSnapshot.toSafeRakeFormation(): RakeFormation {
    val data = getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
    val rawCoaches = data["coaches"] as? List<*>
    val safeCoaches = rawCoaches.orEmpty().mapIndexedNotNull { idx, item ->
      val map = item as? Map<*, *> ?: return@mapIndexedNotNull null
      RakeCoach(
        position = map["position"].asSafeLong((idx + 1).toLong()),
        coachNumber = map["coachNumber"].asSafeString(),
        coachType = map["coachType"].asSafeString(CoachRole.TC.name),
        altNumber = map["altNumber"].asSafeString(),
        endTag = map["endTag"].asSafeString(),
        fullCoachNumber = map["fullCoachNumber"].asSafeString()
      )
    }
    return RakeFormation(
      id = id,
      userId = data["userId"].asSafeString(),
      rakeName = data["rakeName"].asSafeString(),
      category = data["category"].asSafeString(RakeCategory.EMU_3PHASE_12CAR.name),
      make = data["make"].asSafeString(),
      tcasFitted = data["tcasFitted"].asSafeBoolean(false),
      startEnd = data["startEnd"].asSafeString(),
      finishEnd = data["finishEnd"].asSafeString(),
      remarks = data["remarks"].asSafeString(),
      sortOrder = data["sortOrder"].asSafeLong(0L),
      coaches = safeCoaches,
      lastIaDate = data["lastIaDate"].asSafeString(),
      lastIcDate = data["lastIcDate"].asSafeString(),
      lastPohDate = data["lastPohDate"].asSafeString(),
      lastMonthlyDate = data["lastMonthlyDate"].asSafeString(),
      lastQuarterlyDate = data["lastQuarterlyDate"].asSafeString(),
      lastNinthMonthlyDate = data["lastNinthMonthlyDate"].asSafeString(),
      lastSs1Date = data["lastSs1Date"].asSafeString(),
      updatedByUid = data["updatedByUid"].asSafeString(),
      updatedByName = data["updatedByName"].asSafeString(),
      createdAt = runCatching { getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }.getOrNull(),
      updatedAt = runCatching { getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }.getOrNull()
    )
  }

  private fun DocumentSnapshot.toSafeCoachMaster(): com.example.model.CoachMasterRecord {
    val data = getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
    return com.example.model.CoachMasterRecord(
      id = id,
      userId = data["userId"].asSafeString(),
      coachNumber = data["coachNumber"].asSafeString(),
      fullCoachNumber = data["fullCoachNumber"].asSafeString(),
      coachType = data["coachType"].asSafeString(CoachRole.TC.name),
      rakeCategory = data["rakeCategory"].asSafeString(RakeCategory.EMU_3PHASE_12CAR.name),
      altNumber = data["altNumber"].asSafeString(),
      make = data["make"].asSafeString(),
      tcasFitted = data["tcasFitted"].asSafeBoolean(false),
      endTag = data["endTag"].asSafeString(),
      lastPohDate = data["lastPohDate"].asSafeString(),
      pohDueDate = data["pohDueDate"].asSafeString(),
      lastIaDate = data["lastIaDate"].asSafeString(),
      lastIcDate = data["lastIcDate"].asSafeString(),
      remarks = data["remarks"].asSafeString(),
      updatedByUid = data["updatedByUid"].asSafeString(),
      updatedByName = data["updatedByName"].asSafeString(),
      createdAt = runCatching { getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }.getOrNull(),
      updatedAt = runCatching { getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }.getOrNull()
    )
  }

  private fun DocumentSnapshot.toSafeRakePositionRecord(): RakePositionRecord {
    val data = getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
    return RakePositionRecord(
      id = id,
      userId = data["userId"].asSafeString(),
      date = data["date"].asSafeString(),
      session = data["session"].asSafeString(RakePositionSession.MORNING.name),
      positions = data["positions"].asSafeStringMap(),
      positionLabels = data["positionLabels"].asSafeStringMap(),
      trainNumbers = data["trainNumbers"].asSafeStringMap(),
      tmrNumbers = data["tmrNumbers"].asSafeStringMap(),
      remarks = data["remarks"].asSafeString(),
      updatedByUid = data["updatedByUid"].asSafeString(),
      updatedByName = data["updatedByName"].asSafeString(),
      createdAt = runCatching { getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }.getOrNull(),
      updatedAt = runCatching { getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }.getOrNull()
    )
  }

  private fun parseSafeRoadsMap(rawRoadsAny: Any?): Map<String, RoadScheduleEntry> {
    val safeRoads = LinkedHashMap<String, RoadScheduleEntry>()
    fun parseEntry(rawKey: String, roadMap: Map<*, *>) {
      val keyCandidate = rawKey.trim().ifBlank {
        roadMap["road"].asSafeString().trim()
          .ifBlank { roadMap["roadKey"].asSafeString().trim() }
          .ifBlank { roadMap["id"].asSafeString().trim() }
      }
      if (keyCandidate.isBlank()) return
      val resolvedRoad = MaintenanceRoad.fromKey(keyCandidate)
      val canonicalKey = resolvedRoad?.name ?: keyCandidate
      // Never let a legacy extension alias overwrite an already-parsed canonical ROAD_4 entry
      if (resolvedRoad == MaintenanceRoad.ROAD_4 &&
        !keyCandidate.equals(MaintenanceRoad.ROAD_4.name, ignoreCase = true) &&
        safeRoads.containsKey(MaintenanceRoad.ROAD_4.name)
      ) {
        return
      }
      val rawExtensionOf = sequenceOf(
        roadMap["extensionOf"].asSafeString(),
        roadMap["parentRoad"].asSafeString(),
        roadMap["extendedFrom"].asSafeString(),
        roadMap["extendedRoad"].asSafeString(),
        roadMap["extensionRoad"].asSafeString(),
        roadMap["baseRoad"].asSafeString()
      ).firstOrNull { it.isNotBlank() }
        ?: MaintenanceRoad.inferExtensionTargetFromKey(keyCandidate)?.name
        ?: MaintenanceRoad.inferExtensionTargetFromKey(roadMap["road"].asSafeString())?.name
        ?: ""
      val normalizedExtensionOf = if (resolvedRoad?.isExtension == true) {
        MaintenanceRoad.normalizeExtensionTarget(rawExtensionOf).name
      } else {
        ""
      }
      safeRoads[canonicalKey] = RoadScheduleEntry(
        road = canonicalKey,
        rakeId = roadMap["rakeId"].asSafeString(),
        rakeName = roadMap["rakeName"].asSafeString(),
        rakeCategory = roadMap["rakeCategory"].asSafeString(RakeCategory.EMU_3PHASE_12CAR.name),
        coachCount = roadMap["coachCount"].asSafeLong(0L),
        granularity = roadMap["granularity"].asSafeString(ScheduleGranularity.BASIC_UNIT_WISE.name),
        itemSchedules = roadMap["itemSchedules"].asSafeStringMap(),
        itemLabels = roadMap["itemLabels"].asSafeStringMap(),
        remarks = roadMap["remarks"].asSafeString(),
        startEnd = roadMap["startEnd"].asSafeString(),
        finishEnd = roadMap["finishEnd"].asSafeString(),
        extensionOf = normalizedExtensionOf
      )
    }

    when (rawRoadsAny) {
      is Map<*, *> -> {
        rawRoadsAny.forEach { (k, v) ->
          val roadMap = v as? Map<*, *> ?: return@forEach
          parseEntry(k.asSafeString(), roadMap)
        }
      }
      is List<*> -> {
        rawRoadsAny.forEachIndexed { idx, v ->
          val roadMap = v as? Map<*, *> ?: return@forEachIndexed
          val fallbackKey = MaintenanceRoad.entries.getOrNull(idx)?.name.orEmpty()
          parseEntry(roadMap["road"].asSafeString().ifBlank { fallbackKey }, roadMap)
        }
      }
      else -> return emptyMap()
    }
    return safeRoads
  }

  private fun DocumentSnapshot.toSafeDailyRakeScheduleRecord(): DailyRakeScheduleRecord {
    val data = getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
    return DailyRakeScheduleRecord(
      id = id,
      userId = data["userId"].asSafeString(),
      date = data["date"].asSafeString(id),
      roads = parseSafeRoadsMap(data["roads"]),
      remarks = data["remarks"].asSafeString(),
      updatedByUid = data["updatedByUid"].asSafeString(),
      updatedByName = data["updatedByName"].asSafeString(),
      createdAt = runCatching { getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }.getOrNull(),
      updatedAt = runCatching { getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }.getOrNull()
    )
  }

  private fun DocumentSnapshot.toSafeRakeScheduleApprovalRequest(): RakeScheduleApprovalRequest {
    val data = getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
    val resolvedDate = sequenceOf(
      data["scheduleDate"].asSafeString(),
      data["date"].asSafeString(),
      data["targetDate"].asSafeString(),
      data["dutyDate"].asSafeString()
    ).firstOrNull { it.isNotBlank() }.orEmpty()
    val resolvedDepot = data["depotId"].asSafeString().ifBlank { data["userId"].asSafeString(depotId) }
    val resolvedRemarks = sequenceOf(
      data["remarks"].asSafeString(),
      data["note"].asSafeString(),
      data["notes"].asSafeString()
    ).firstOrNull { it.isNotBlank() }.orEmpty()
    return RakeScheduleApprovalRequest(
      id = id,
      depotId = resolvedDepot,
      scheduleDate = resolvedDate,
      status = data["status"].asSafeString(DutyDraftStatus.PENDING.name),
      roads = parseSafeRoadsMap(data["roads"]),
      remarks = resolvedRemarks,
      submittedByUid = data["submittedByUid"].asSafeString(),
      submittedByName = data["submittedByName"].asSafeString(),
      reviewedByUid = data["reviewedByUid"].asSafeString(),
      reviewedByName = data["reviewedByName"].asSafeString(),
      reviewNotes = data["reviewNotes"].asSafeString(),
      createdAt = runCatching { getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }.getOrNull(),
      updatedAt = runCatching { getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }.getOrNull()
    )
  }

  private fun DocumentSnapshot.toSafeDutyApprovalRequest(): DutyApprovalRequest {
    val data = getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
    val rawSlots = data["proposedSlots"] as? List<*>
    val safeSlots = rawSlots.orEmpty().mapNotNull { entry ->
      val map = entry as? Map<*, *> ?: return@mapNotNull null
      val slotId = map["slotId"].asSafeString()
      val staffId = map["staffId"].asSafeString()
      if (slotId.isBlank() && staffId.isBlank()) return@mapNotNull null
      com.example.model.DraftSlotEntry(
        slotId = slotId,
        date = map["date"].asSafeString(),
        shiftType = map["shiftType"].asSafeString(com.example.model.ShiftType.SHIFT_06_14.name),
        dutyArea = map["dutyArea"].asSafeString(com.example.model.DutyArea.SHED.name),
        roleType = map["roleType"].asSafeString(com.example.model.SlotRoleType.GENERAL_DUTY.name),
        slotIndex = map["slotIndex"].asSafeLong(0L),
        staffId = staffId,
        staffName = map["staffName"].asSafeString(),
        isEmergencyOverride = map["isEmergencyOverride"].asSafeBoolean(
          map["emergencyOverride"].asSafeBoolean(false)
        ),
        overrideReason = map["overrideReason"].asSafeString()
      )
    }
    val rawDispositions = data["unassignedDispositions"] as? List<*>
    val safeDispositions = rawDispositions.orEmpty().mapNotNull { entry ->
      val map = entry as? Map<*, *> ?: return@mapNotNull null
      val staffId = map["staffId"].asSafeString()
      val staffName = map["staffName"].asSafeString()
      if (staffId.isBlank() && staffName.isBlank()) return@mapNotNull null
      com.example.model.UnassignedStaffDispositionEntry(
        staffId = staffId,
        staffName = staffName,
        disposition = map["disposition"].asSafeString(com.example.model.UnassignedStaffDisposition.REST.name)
      )
    }
    val resolvedDate = sequenceOf(
      data["dutyDate"].asSafeString(),
      data["date"].asSafeString(),
      data["scheduleDate"].asSafeString()
    ).firstOrNull { it.isNotBlank() }.orEmpty()
    return DutyApprovalRequest(
      id = id,
      depotId = data["depotId"].asSafeString(depotId),
      dutyDate = resolvedDate,
      status = data["status"].asSafeString(DutyDraftStatus.PENDING.name),
      submittedByUid = data["submittedByUid"].asSafeString(),
      submittedByName = data["submittedByName"].asSafeString(),
      reviewedByUid = data["reviewedByUid"].asSafeString(),
      reviewedByName = data["reviewedByName"].asSafeString(),
      reviewNotes = data["reviewNotes"].asSafeString(),
      proposedSlots = safeSlots,
      unassignedDispositions = safeDispositions,
      createdAt = runCatching { getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }.getOrNull(),
      updatedAt = runCatching { getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }.getOrNull()
    )
  }

  private fun DocumentSnapshot.toSafeReferenceWeekDay(): ReferenceWeekDay {
    val data = getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
    val resolvedDayRaw = data["dayOfWeek"].asSafeString(id)
    val resolvedDay = REFERENCE_WEEK_DAYS.firstOrNull {
      it.name.equals(resolvedDayRaw.trim(), ignoreCase = true)
    } ?: REFERENCE_WEEK_DAYS.first()
    val rawSlots = data["slots"] as? List<*>
    val safeSlots = rawSlots.orEmpty().mapNotNull { entry ->
      val map = entry as? Map<*, *> ?: return@mapNotNull null
      val staffId = map["staffId"].asSafeString()
      if (staffId.isBlank()) return@mapNotNull null
      val shiftRaw = map["shiftType"].asSafeString(com.example.model.ShiftType.SHIFT_06_14.name)
      val areaRaw = map["dutyArea"].asSafeString(com.example.model.DutyArea.SHED.name)
      val roleRaw = map["roleType"].asSafeString(com.example.model.SlotRoleType.GENERAL_DUTY.name)
      val slotIdx = map["slotIndex"].asSafeLong(0L)
      val slotId = map["slotId"].asSafeString().ifBlank {
        "${resolvedDay.name}_${shiftRaw}_${areaRaw}_${slotIdx}"
      }
      ReferenceSlotEntry(
        slotId = slotId,
        dayOfWeek = resolvedDay.name,
        shiftType = shiftRaw,
        dutyArea = areaRaw,
        roleType = roleRaw,
        slotIndex = slotIdx,
        staffId = staffId,
        staffName = map["staffName"].asSafeString()
      )
    }
    return ReferenceWeekDay(
      id = id,
      depotId = data["depotId"].asSafeString(depotId),
      dayOfWeek = resolvedDay.name,
      slots = safeSlots,
      updatedByUid = data["updatedByUid"].asSafeString(),
      updatedByName = data["updatedByName"].asSafeString(),
      createdAt = runCatching { getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }.getOrNull(),
      updatedAt = runCatching { getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }.getOrNull()
    )
  }

  companion object {
    private val EMAIL_KEY_REGEX = Regex("^[^/\\s@]+@[^/\\s@]+\\.[^/\\s@]+$")

    fun configureOfflinePersistence(db: FirebaseFirestore) {
      FirestoreProvider.applyOfflinePersistenceSettings(db)
    }
  }
}
