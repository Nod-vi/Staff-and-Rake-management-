package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Train
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.StagedRakeScheduleDraft
import com.example.domain.RakeFormationEngine
import com.example.model.CoachRole
import com.example.model.DailyRakeScheduleRecord
import com.example.model.DutyDraftStatus
import com.example.model.MaintenanceRoad
import com.example.model.RakeCategory
import com.example.model.RakeCoach
import com.example.model.RakeFormation
import com.example.model.RakeScheduleApprovalRequest
import com.example.model.RakeScheduleEngine
import com.example.model.RakeScheduleType
import com.example.model.RoadScheduleEntry
import com.example.model.ScheduleGranularity
import com.example.model.ScheduleTargetItem
import com.example.share.RakeScheduleExporter
import com.example.ui.theme.DepotTeal
import com.example.ui.theme.DepotTealContainer
import com.example.ui.theme.DepotTealOnContainer
import com.example.ui.theme.GlassIconOrb
import com.example.ui.theme.GlassPillBadge
import com.example.ui.theme.GlassPopupSurface
import com.example.ui.theme.GlassSurfaceBright
import com.example.ui.theme.GlassSurfaceMid
import com.example.ui.theme.GlassSurfaceSoft
import com.example.ui.theme.GlassTile
import com.example.ui.theme.RailwayCobalt
import com.example.ui.theme.RailwayCobaltContainer
import com.example.ui.theme.RailwayCobaltOnContainer
import com.example.ui.theme.SafetyAmber
import com.example.ui.theme.SafetyAmberContainer
import com.example.ui.theme.SafetyAmberOnContainer
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonContainer
import com.example.ui.theme.SignalCrimsonOnContainer
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldContainer
import com.example.ui.theme.SignalEmeraldOnContainer
import com.example.ui.theme.SignalIndigo
import com.example.ui.theme.SignalIndigoContainer
import com.example.ui.theme.SignalIndigoOnContainer
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val RakeSchedDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy")
private val RakeSchedChipDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM")
private val RakeSchedDayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE")

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RakeScheduleTabContent(
  rakes: List<RakeFormation>,
  rakeSchedules: List<DailyRakeScheduleRecord>,
  rakeDrafts: List<RakeScheduleApprovalRequest> = emptyList(),
  stagedRakeSchedulesByDate: Map<String, StagedRakeScheduleDraft> = emptyMap(),
  canEdit: Boolean,
  canDirectEditSchedule: Boolean = canEdit,
  canDraftSchedule: Boolean = false,
  canApproveRakeDrafts: Boolean = canEdit,
  canChangeRoadNumbers: Boolean = false,
  isAdmin: Boolean = false,
  currentActorUid: String = "",
  isBusy: Boolean,
  onStageRakeSchedule: ((LocalDate, Map<MaintenanceRoad, RoadScheduleEntry>, String) -> Unit)? = null,
  onDiscardStagedRakeSchedule: ((LocalDate) -> Unit)? = null,
  onSaveSchedule: (LocalDate, Map<MaintenanceRoad, RoadScheduleEntry>, String) -> Unit,
  onSubmitRakeDraft: ((LocalDate, Map<MaintenanceRoad, RoadScheduleEntry>, String) -> Unit)? = null,
  onApproveRakeDraft: ((RakeScheduleApprovalRequest) -> Unit)? = null,
  onRejectRakeDraft: ((RakeScheduleApprovalRequest, String) -> Unit)? = null,
  onReassignScheduleRoads: ((LocalDate, Map<MaintenanceRoad, RoadScheduleEntry>, String?) -> Unit)? = null,
  onNotifyMessage: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val today = remember { LocalDate.now() }
  var activeDateIso by rememberSaveable { mutableStateOf(today.toString()) }
  val activeDate = remember(activeDateIso) {
    runCatching { LocalDate.parse(activeDateIso) }.getOrDefault(today)
  }
  val isPastDate = remember(activeDate, today) { activeDate.isBefore(today) }
  val isPastDateLockedForUser = isPastDate && !isAdmin
  val effectiveCanDirectEdit = canDirectEditSchedule && !isPastDateLockedForUser
  val effectiveCanDraft = canDraftSchedule && !canDirectEditSchedule && !isPastDateLockedForUser
  val effectiveCanEdit = effectiveCanDirectEdit || effectiveCanDraft
  val effectiveCanChangeRoadNumbers = canChangeRoadNumbers && !isPastDateLockedForUser

  val activeDocId = remember(activeDate) { RakeScheduleEngine.documentId(activeDate) }
  val savedRecord = remember(rakeSchedules, activeDocId) {
    rakeSchedules.firstOrNull { it.id == activeDocId || it.date == activeDocId }
  }
  val rakesById = remember(rakes) { rakes.associateBy { it.id.trim() } }

  val pendingRakeDrafts = remember(rakeDrafts) {
    rakeDrafts
      .filter { it.statusEnum == DutyDraftStatus.PENDING }
      .sortedBy { RakeScheduleEngine.normalizeIsoDate(it.scheduleDate).ifBlank { it.scheduleDate } }
  }
  val myPendingDraftForDate = remember(rakeDrafts, activeDocId, currentActorUid) {
    rakeDrafts.firstOrNull {
      RakeScheduleEngine.normalizeIsoDate(it.scheduleDate) == activeDocId &&
        it.statusEnum == DutyDraftStatus.PENDING &&
        (currentActorUid.isBlank() || it.submittedByUid == currentActorUid)
    } ?: rakeDrafts.firstOrNull {
      RakeScheduleEngine.normalizeIsoDate(it.scheduleDate) == activeDocId &&
        it.statusEnum == DutyDraftStatus.PENDING
    }
  }
  val myLatestDraftForDate = remember(rakeDrafts, activeDocId, currentActorUid) {
    rakeDrafts
      .filter {
        RakeScheduleEngine.normalizeIsoDate(it.scheduleDate) == activeDocId &&
          (currentActorUid.isBlank() || it.submittedByUid == currentActorUid)
      }
      .maxByOrNull { it.updatedAt?.seconds ?: 0L }
  }
  val activeStoremateDraft = remember(effectiveCanDraft, myPendingDraftForDate, myLatestDraftForDate, savedRecord) {
    if (!effectiveCanDraft) {
      null
    } else if (myPendingDraftForDate != null) {
      myPendingDraftForDate
    } else {
      val latest = myLatestDraftForDate
      if (
        latest != null &&
        latest.statusEnum == DutyDraftStatus.REJECTED &&
        (savedRecord == null || (latest.updatedAt?.seconds ?: 0L) >= (savedRecord.updatedAt?.seconds ?: 0L))
      ) {
        latest
      } else {
        null
      }
    }
  }

  var draftRoads by remember { mutableStateOf<Map<MaintenanceRoad, RoadScheduleEntry>>(emptyMap()) }
  var draftRemarks by remember { mutableStateOf("") }
  var pendingExtensionParent by remember { mutableStateOf(MaintenanceRoad.ROAD_1) }
  var pickingRoad by remember { mutableStateOf<MaintenanceRoad?>(null) }
  var showClearConfirm by remember { mutableStateOf(false) }
  var showDatePicker by remember { mutableStateOf(false) }
  var showChangeRoadsDialog by remember { mutableStateOf(false) }
  var showShareDialog by remember { mutableStateOf(false) }
  var previewingDraftId by remember { mutableStateOf<String?>(null) }
  var rejectingDraft by remember { mutableStateOf<RakeScheduleApprovalRequest?>(null) }
  var rejectNotesText by remember { mutableStateOf("") }

  val previewingDraft = remember(pendingRakeDrafts, previewingDraftId, activeDocId) {
    previewingDraftId?.let { pid ->
      pendingRakeDrafts.firstOrNull {
        it.id == pid && RakeScheduleEngine.normalizeIsoDate(it.scheduleDate) == activeDocId
      }
    }
  }

  val savedScheduleDates = remember(rakeSchedules, rakeDrafts, stagedRakeSchedulesByDate, effectiveCanDraft, canApproveRakeDrafts) {
    val entriesByIso = LinkedHashMap<String, String>()
    rakeSchedules
      .filter { it.assignedRoadCount > 0 || it.remarks.isNotBlank() }
      .forEach { rec ->
        val iso = RakeScheduleEngine.normalizeIsoDate(rec.date.ifBlank { rec.id })
        if (iso.isNotBlank()) {
          entriesByIso[iso] = rec.roadCountSummary
        }
      }
    if (effectiveCanDraft || canApproveRakeDrafts) {
      rakeDrafts
        .filter { it.statusEnum == DutyDraftStatus.PENDING && (it.assignedRoadCount > 0 || it.remarks.isNotBlank()) }
        .forEach { draft ->
          val iso = RakeScheduleEngine.normalizeIsoDate(draft.scheduleDate)
          if (iso.isNotBlank()) {
            entriesByIso[iso] = "${draft.roadCountSummary} · Pending"
          }
        }
    }
    stagedRakeSchedulesByDate.forEach { (rawIso, staged) ->
      val iso = RakeScheduleEngine.normalizeIsoDate(staged.scheduleDate.ifBlank { rawIso })
      if (iso.isNotBlank() && (staged.assignedRoadCount > 0 || staged.remarks.isNotBlank())) {
        entriesByIso[iso] = "${staged.roadCountSummary} · Draft"
      }
    }
    entriesByIso.entries
      .map { it.key to it.value }
      .sortedByDescending { it.first }
  }

  val savedRoadsMap = remember(savedRecord) {
    buildMap<MaintenanceRoad, RoadScheduleEntry> {
      MaintenanceRoad.entries.forEach { road ->
        val entry = savedRecord?.roads?.get(road.name)
        if (entry != null && entry.rakeId.isNotBlank()) {
          put(road, entry)
        }
      }
    }
  }

  val baselineRoadsMap = remember(savedRoadsMap, activeStoremateDraft) {
    if (activeStoremateDraft != null) {
      buildMap<MaintenanceRoad, RoadScheduleEntry> {
        MaintenanceRoad.entries.forEach { road ->
          val entry = activeStoremateDraft.roads[road.name]
          if (entry != null && entry.rakeId.isNotBlank()) {
            put(road, entry)
          }
        }
      }
    } else {
      savedRoadsMap
    }
  }
  val baselineRemarks = remember(savedRecord?.remarks, activeStoremateDraft) {
    activeStoremateDraft?.remarks ?: savedRecord?.remarks.orEmpty()
  }

  val stagedForDate = stagedRakeSchedulesByDate[activeDocId]
  val stagedRoadsMap = remember(stagedForDate) {
    if (stagedForDate == null) {
      emptyMap()
    } else {
      buildMap<MaintenanceRoad, RoadScheduleEntry> {
        MaintenanceRoad.entries.forEach { road ->
          val entry = stagedForDate.roads[road.name]
          if (entry != null && entry.rakeId.isNotBlank()) {
            put(road, entry)
          }
        }
      }
    }
  }

  LaunchedEffect(
    activeDocId,
    stagedForDate,
    savedRecord?.updatedAt?.seconds,
    activeStoremateDraft?.id,
    activeStoremateDraft?.status,
    activeStoremateDraft?.updatedAt?.seconds,
    baselineRoadsMap,
    baselineRemarks
  ) {
    if (stagedForDate != null) {
      draftRoads = stagedRoadsMap
      draftRemarks = stagedForDate.remarks
      pendingExtensionParent = stagedRoadsMap[MaintenanceRoad.ROAD_4]?.extensionOfRoad ?: MaintenanceRoad.ROAD_1
    } else {
      draftRoads = baselineRoadsMap
      draftRemarks = baselineRemarks
      pendingExtensionParent = baselineRoadsMap[MaintenanceRoad.ROAD_4]?.extensionOfRoad ?: MaintenanceRoad.ROAD_1
    }
  }

  fun commitDraftChange(
    newRoads: Map<MaintenanceRoad, RoadScheduleEntry>,
    newRemarks: String = draftRemarks
  ) {
    draftRoads = newRoads
    draftRemarks = newRemarks
    if (effectiveCanEdit) {
      onStageRakeSchedule?.invoke(activeDate, newRoads, newRemarks)
    }
  }

  fun roadsMatch(a: Map<MaintenanceRoad, RoadScheduleEntry>, b: Map<MaintenanceRoad, RoadScheduleEntry>): Boolean =
    MaintenanceRoad.entries.none { road ->
      val da = a[road]
      val db = b[road]
      da?.rakeId != db?.rakeId ||
        da?.itemSchedules != db?.itemSchedules ||
        da?.startEnd?.trim().orEmpty() != db?.startEnd?.trim().orEmpty() ||
        da?.finishEnd?.trim().orEmpty() != db?.finishEnd?.trim().orEmpty() ||
        da?.remarks?.trim().orEmpty() != db?.remarks?.trim().orEmpty() ||
        da?.extensionOf?.trim().orEmpty() != db?.extensionOf?.trim().orEmpty()
    }

  val hasUnsavedChanges = remember(draftRoads, draftRemarks, savedRoadsMap, savedRecord) {
    val savedRem = savedRecord?.remarks.orEmpty()
    draftRemarks.trim() != savedRem.trim() || !roadsMatch(draftRoads, savedRoadsMap)
  }

  val hasUnsentLocalStaged = remember(stagedForDate, draftRoads, draftRemarks, baselineRoadsMap, baselineRemarks) {
    stagedForDate != null && (draftRemarks.trim() != baselineRemarks.trim() || !roadsMatch(draftRoads, baselineRoadsMap))
  }

  val pendingDraftRoadsMap = remember(myPendingDraftForDate) {
    buildMap<MaintenanceRoad, RoadScheduleEntry> {
      MaintenanceRoad.entries.forEach { road ->
        val entry = myPendingDraftForDate?.roads?.get(road.name)
        if (entry != null && entry.rakeId.isNotBlank()) {
          put(road, entry)
        }
      }
    }
  }
  val isPendingDraftSentUnchanged = remember(
    effectiveCanDraft,
    myPendingDraftForDate,
    draftRoads,
    draftRemarks,
    pendingDraftRoadsMap
  ) {
    effectiveCanDraft &&
      myPendingDraftForDate != null &&
      draftRemarks.trim() == myPendingDraftForDate.remarks.trim() &&
      roadsMatch(draftRoads, pendingDraftRoadsMap)
  }

  val effectiveDisplayRoads = remember(previewingDraft, draftRoads) {
    if (previewingDraft != null) {
      buildMap<MaintenanceRoad, RoadScheduleEntry> {
        MaintenanceRoad.entries.forEach { road ->
          val entry = previewingDraft.roads[road.name]
          if (entry != null && entry.rakeId.isNotBlank()) {
            put(road, entry)
          }
        }
      }
    } else {
      draftRoads
    }
  }
  val effectiveDisplayRemarks = previewingDraft?.remarks ?: draftRemarks
  val allowBoardEditing = effectiveCanEdit && previewingDraft == null

  val occupiedRoadsCount = remember(effectiveDisplayRoads) {
    MaintenanceRoad.entries.count { effectiveDisplayRoads[it]?.rakeId?.isNotBlank() == true }
  }
  val occupiedPrimaryRoadsCount = remember(effectiveDisplayRoads) {
    MaintenanceRoad.primaryRoads.count { effectiveDisplayRoads[it]?.rakeId?.isNotBlank() == true }
  }
  val assignedExtensionEntry = remember(effectiveDisplayRoads) {
    effectiveDisplayRoads[MaintenanceRoad.ROAD_4]?.takeIf { it.rakeId.isNotBlank() }
  }
  val totalCoachesOnRoads = remember(effectiveDisplayRoads, rakesById) {
    MaintenanceRoad.entries.sumOf { road ->
      val entry = effectiveDisplayRoads[road] ?: return@sumOf 0
      if (entry.rakeId.isBlank()) 0
      else rakesById[entry.rakeId.trim()]?.carCount ?: entry.coachCount.toInt()
    }
  }
  val totalScheduledItems = remember(effectiveDisplayRoads) {
    effectiveDisplayRoads.values.sumOf { it.scheduledItemCount }
  }
  val hasDraftContent = draftRoads.isNotEmpty() || draftRemarks.isNotBlank()
  val rejectedDraftForDate = remember(myLatestDraftForDate, myPendingDraftForDate) {
    myLatestDraftForDate?.takeIf {
      it.statusEnum == DutyDraftStatus.REJECTED && myPendingDraftForDate == null
    }
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      contentAlignment = Alignment.TopCenter
    ) {
      LazyColumn(
        modifier = Modifier
          .widthIn(max = 760.dp)
          .fillMaxSize()
          .testTag("rake_schedule_list"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
    // Hero Date, Road Capacity Summary & Actions Card
    item(key = "rake_schedule_hero") {
      GlassTile(
        shape = RoundedCornerShape(24.dp),
        topColor = GlassSurfaceBright,
        bottomColor = GlassSurfaceMid,
        tintColor = DepotTeal.copy(alpha = 0.08f),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("rake_schedule_hero_card")
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            GlassIconOrb(
              shape = RoundedCornerShape(15.dp),
              tintColor = DepotTeal.copy(alpha = 0.16f),
              modifier = Modifier.size(48.dp)
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.EventNote,
                contentDescription = null,
                tint = DepotTeal
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.rake_schedule_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2
              )
              Text(
                text = stringResource(R.string.rake_schedule_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
              )
            }
          }

          // Date Stepper Row
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = GlassSurfaceSoft,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              IconButton(
                onClick = { activeDateIso = activeDate.minusDays(1).toString() },
                modifier = Modifier
                  .size(48.dp)
                  .testTag("rake_schedule_prev_date_btn")
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                  contentDescription = stringResource(R.string.rake_schedule_prev_date_cd)
                )
              }

              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { showDatePicker = true }
                  .padding(vertical = 4.dp)
                  .testTag("rake_schedule_date_picker_btn")
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = stringResource(R.string.rake_schedule_pick_date_cd),
                    tint = DepotTeal,
                    modifier = Modifier.size(16.dp)
                  )
                  Text(
                    text = buildString {
                      if (activeDate == today) append("Today · ")
                      append(activeDate.format(RakeSchedDateFormatter))
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                Text(
                  text = activeDate.format(RakeSchedDayFormatter),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }

              IconButton(
                onClick = { activeDateIso = activeDate.plusDays(1).toString() },
                modifier = Modifier
                  .size(48.dp)
                  .testTag("rake_schedule_next_date_btn")
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                  contentDescription = stringResource(R.string.rake_schedule_next_date_cd)
                )
              }
            }
          }

          if (activeDate != today) {
            OutlinedButton(
              onClick = { activeDateIso = today.toString() },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("rake_schedule_jump_today_btn")
            ) {
              Text("Jump to Today", fontWeight = FontWeight.SemiBold)
            }
          }

          // Saved Daily Schedule Archive Strip (1-tap jump to any archived day)
          if (savedScheduleDates.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
              ) {
                Icon(
                  imageVector = Icons.Default.History,
                  contentDescription = null,
                  tint = DepotTeal,
                  modifier = Modifier.size(15.dp)
                )
                Text(
                  text = stringResource(R.string.rake_schedule_saved_history_title, savedScheduleDates.size),
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                savedScheduleDates.take(15).forEach { (iso, roadSummary) ->
                  val parsedDate = runCatching { LocalDate.parse(iso) }.getOrNull()
                  val label = if (parsedDate != null) {
                    "${parsedDate.format(RakeSchedChipDateFormatter)} ($roadSummary)"
                  } else {
                    "$iso ($roadSummary)"
                  }
                  FilterChip(
                    selected = iso == activeDocId,
                    onClick = { activeDateIso = iso },
                    label = { Text(label, maxLines = 1) },
                    modifier = Modifier
                      .heightIn(min = 40.dp)
                      .testTag("rake_schedule_history_chip_$iso")
                  )
                }
              }
            }
          }

          // KPI Badges
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            GlassPillBadge(
              text = if (assignedExtensionEntry != null) {
                "$occupiedPrimaryRoadsCount/3 + ${assignedExtensionEntry.displayShortLabel(MaintenanceRoad.ROAD_4).uppercase()}"
              } else {
                "$occupiedPrimaryRoadsCount / 3 ROADS"
              },
              tintColor = RailwayCobaltContainer.copy(alpha = 0.78f),
              textColor = RailwayCobaltOnContainer,
              borderColor = RailwayCobalt
            )
            GlassPillBadge(
              text = "$totalCoachesOnRoads COACHES (PIT ${RakeScheduleEngine.TOTAL_STANDARD_PIT_CAPACITY})",
              tintColor = DepotTealContainer.copy(alpha = 0.80f),
              textColor = DepotTealOnContainer,
              borderColor = DepotTeal
            )
            GlassPillBadge(
              text = "$totalScheduledItems SCHEDULED",
              tintColor = SignalEmeraldContainer.copy(alpha = 0.86f),
              textColor = SignalEmeraldOnContainer,
              borderColor = SignalEmerald
            )
            if (isPastDateLockedForUser) {
              GlassPillBadge(
                text = stringResource(R.string.past_date_locked_badge).uppercase(),
                tintColor = SignalCrimsonContainer.copy(alpha = 0.90f),
                textColor = SignalCrimsonOnContainer,
                borderColor = SignalCrimson
              )
            } else if (!effectiveCanEdit) {
              GlassPillBadge(
                text = stringResource(R.string.rake_read_only_badge).uppercase(),
                tintColor = SafetyAmberContainer.copy(alpha = 0.85f),
                textColor = SafetyAmberOnContainer,
                borderColor = SafetyAmber
              )
            } else if (effectiveCanDraft) {
              GlassPillBadge(
                text = stringResource(R.string.rake_schedule_draft_mode_badge).uppercase(),
                tintColor = DepotTealContainer.copy(alpha = 0.85f),
                textColor = DepotTealOnContainer,
                borderColor = DepotTeal
              )
              if (isPendingDraftSentUnchanged) {
                GlassPillBadge(
                  text = stringResource(R.string.rake_schedule_draft_pending_badge).uppercase(),
                  tintColor = SignalEmeraldContainer.copy(alpha = 0.90f),
                  textColor = SignalEmeraldOnContainer,
                  borderColor = SignalEmerald
                )
              } else if (myLatestDraftForDate?.statusEnum == DutyDraftStatus.REJECTED && myPendingDraftForDate == null) {
                GlassPillBadge(
                  text = stringResource(R.string.rake_schedule_draft_returned_badge).uppercase(),
                  tintColor = SignalCrimsonContainer.copy(alpha = 0.90f),
                  textColor = SignalCrimsonOnContainer,
                  borderColor = SignalCrimson
                )
              } else if (myPendingDraftForDate != null || hasUnsavedChanges) {
                GlassPillBadge(
                  text = "DRAFT READY TO SEND",
                  tintColor = SafetyAmberContainer.copy(alpha = 0.90f),
                  textColor = SafetyAmberOnContainer,
                  borderColor = SafetyAmber
                )
              } else if (savedRecord != null) {
                GlassPillBadge(
                  text = stringResource(R.string.rake_schedule_saved_badge),
                  tintColor = SignalEmeraldContainer.copy(alpha = 0.90f),
                  textColor = SignalEmeraldOnContainer,
                  borderColor = SignalEmerald
                )
              }
            } else if (hasUnsavedChanges) {
              GlassPillBadge(
                text = "UNSAVED CHANGES",
                tintColor = SafetyAmberContainer.copy(alpha = 0.90f),
                textColor = SafetyAmberOnContainer,
                borderColor = SafetyAmber
              )
            } else if (savedRecord != null) {
              GlassPillBadge(
                text = stringResource(R.string.rake_schedule_saved_badge),
                tintColor = SignalEmeraldContainer.copy(alpha = 0.90f),
                textColor = SignalEmeraldOnContainer,
                borderColor = SignalEmerald
              )
            }
          }

          if (isPastDateLockedForUser) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = SignalCrimsonContainer.copy(alpha = 0.55f),
              border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.35f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("rake_schedule_past_date_locked_notice")
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Icon(
                  imageVector = Icons.Default.Lock,
                  contentDescription = null,
                  tint = SignalCrimson,
                  modifier = Modifier.size(18.dp)
                )
                Text(
                  text = stringResource(
                    R.string.rake_schedule_past_date_locked_notice,
                    activeDate.format(RakeSchedDateFormatter)
                  ),
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.Medium,
                  color = SignalCrimsonOnContainer,
                  modifier = Modifier.weight(1f)
                )
              }
            }
          } else if (effectiveCanDraft) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = DepotTealContainer.copy(alpha = 0.48f),
              border = BorderStroke(1.dp, DepotTeal.copy(alpha = 0.35f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("rake_schedule_draft_mode_notice")
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Text(
                  text = stringResource(R.string.rake_schedule_draft_mode_notice),
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.Medium,
                  color = DepotTealOnContainer
                )
                val rejectedDraft = myLatestDraftForDate?.takeIf {
                  it.statusEnum == DutyDraftStatus.REJECTED && myPendingDraftForDate == null
                }
                if (rejectedDraft != null && rejectedDraft.reviewNotes.isNotBlank()) {
                  Text(
                    text = "Returned by ${rejectedDraft.reviewedByName.ifBlank { "Supervisor" }}: ${rejectedDraft.reviewNotes}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = SignalCrimson
                  )
                }
              }
            }
          }

          // Action Row
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            if (effectiveCanDirectEdit && previewingDraft == null) {
              Button(
                onClick = { onSaveSchedule(activeDate, draftRoads, draftRemarks) },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("rake_schedule_save_btn")
              ) {
                Icon(
                  imageVector = Icons.Default.Save,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.rake_schedule_save_button),
                  fontWeight = FontWeight.Bold
                )
              }
            } else if (effectiveCanDraft) {
              val hasDraftContent = draftRoads.isNotEmpty() || draftRemarks.isNotBlank()
              Button(
                onClick = {
                  onSubmitRakeDraft?.invoke(activeDate, draftRoads, draftRemarks)
                    ?: onSaveSchedule(activeDate, draftRoads, draftRemarks)
                },
                enabled = !isBusy && !isPendingDraftSentUnchanged && hasDraftContent,
                colors = if (isPendingDraftSentUnchanged) {
                  ButtonDefaults.buttonColors(
                    containerColor = SignalEmeraldContainer,
                    contentColor = SignalEmeraldOnContainer,
                    disabledContainerColor = SignalEmeraldContainer.copy(alpha = 0.88f),
                    disabledContentColor = SignalEmeraldOnContainer
                  )
                } else {
                  ButtonDefaults.buttonColors()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("rake_schedule_send_approval_btn")
              ) {
                Icon(
                  imageVector = if (isPendingDraftSentUnchanged) Icons.Default.CheckCircle else Icons.AutoMirrored.Filled.Send,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = when {
                    isPendingDraftSentUnchanged -> stringResource(R.string.rake_schedule_draft_sent_button)
                    myPendingDraftForDate != null -> stringResource(R.string.rake_schedule_draft_update_button)
                    else -> stringResource(R.string.rake_schedule_draft_button)
                  },
                  fontWeight = FontWeight.Bold
                )
              }
            } else if (effectiveCanChangeRoadNumbers && hasUnsavedChanges && previewingDraft == null) {
              Button(
                onClick = {
                  onReassignScheduleRoads?.invoke(activeDate, draftRoads, draftRemarks)
                    ?: onSaveSchedule(activeDate, draftRoads, draftRemarks)
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("rake_schedule_save_roads_btn")
              ) {
                Icon(
                  imageVector = Icons.Default.Save,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.rake_schedule_save_roads_button),
                  fontWeight = FontWeight.Bold
                )
              }
            }

            if (effectiveCanChangeRoadNumbers && occupiedRoadsCount > 0 && previewingDraft == null) {
              OutlinedButton(
                onClick = { showChangeRoadsDialog = true },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, DepotTeal.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DepotTeal),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("rake_schedule_change_roads_btn")
              ) {
                Icon(
                  imageVector = Icons.Default.SwapHoriz,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.rake_schedule_change_roads_button),
                  fontWeight = FontWeight.Bold
                )
              }
            }

            OutlinedButton(
              onClick = { showShareDialog = true },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("rake_schedule_share_btn")
            ) {
              Icon(
                imageVector = Icons.Default.Share,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.rake_schedule_share_button))
            }

            if (allowBoardEditing && (draftRoads.isNotEmpty() || draftRemarks.isNotBlank())) {
              OutlinedButton(
                onClick = { showClearConfirm = true },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SignalCrimson),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("rake_schedule_clear_btn")
              ) {
                Icon(
                  imageVector = Icons.Default.DeleteSweep,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.rake_schedule_clear_button))
              }
            }
          }
        }
      }
    }

    // Dedicated Storemate Draft Status Card (matches Shifts tab's StoremateDraftStatusCard)
    if (effectiveCanDraft) {
      item(key = "storemate_rake_draft_status_banner") {
        StoremateRakeDraftStatusCard(
          activeDate = activeDate,
          hasUnsentLocalStaged = hasUnsentLocalStaged,
          isPendingDraftSentUnchanged = isPendingDraftSentUnchanged,
          pendingDraft = myPendingDraftForDate,
          rejectedDraft = rejectedDraftForDate,
          occupiedRoadsCount = occupiedRoadsCount,
          hasDraftContent = hasDraftContent,
          isBusy = isBusy,
          onSubmitForApproval = {
            onSubmitRakeDraft?.invoke(activeDate, draftRoads, draftRemarks)
              ?: onSaveSchedule(activeDate, draftRoads, draftRemarks)
          },
          onDiscardLocal = {
            if (onDiscardStagedRakeSchedule != null) {
              onDiscardStagedRakeSchedule(activeDate)
            } else {
              draftRoads = baselineRoadsMap
              draftRemarks = baselineRemarks
            }
          }
        )
      }
    }

    // Pending Storemate Rake Schedule Drafts Panel (visible to Full-Control Approvers)
    if (canApproveRakeDrafts && pendingRakeDrafts.isNotEmpty()) {
      item(key = "rake_schedule_pending_drafts_panel") {
        PendingRakeDraftsApprovalPanel(
          pendingDrafts = pendingRakeDrafts,
          activeDocId = activeDocId,
          previewingDraftId = previewingDraftId,
          isAdmin = isAdmin,
          isBusy = isBusy,
          onOpenDate = { iso ->
            if (iso.isNotBlank()) activeDateIso = iso
          },
          onTogglePreview = { draft ->
            val draftDate = RakeScheduleEngine.normalizeIsoDate(draft.scheduleDate).ifBlank { draft.scheduleDate }
            if (previewingDraftId == draft.id) {
              previewingDraftId = null
            } else {
              if (draftDate.isNotBlank()) activeDateIso = draftDate
              previewingDraftId = draft.id
            }
          },
          onApproveDraft = { draft ->
            if (previewingDraftId == draft.id) previewingDraftId = null
            onApproveRakeDraft?.invoke(draft)
          },
          onRequestReturnDraft = { draft ->
            rejectingDraft = draft
            rejectNotesText = ""
          }
        )
      }
    }

    // Preview Mode Banner when Supervisor/Approver is inspecting a Storemate draft
    if (previewingDraft != null) {
      item(key = "rake_schedule_preview_banner") {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = RailwayCobaltContainer.copy(alpha = 0.85f),
          border = BorderStroke(1.dp, RailwayCobalt.copy(alpha = 0.55f)),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("rake_schedule_preview_banner")
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Default.NotificationsActive,
              contentDescription = null,
              tint = RailwayCobalt,
              modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Previewing ${previewingDraft.submittedByName.ifBlank { "Storemate" }}'s Draft",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = RailwayCobaltOnContainer
              )
              Text(
                text = "Board below shows the pending submission (${previewingDraft.roadCountSummary}). Tap Exit Preview to resume live editing.",
                style = MaterialTheme.typography.bodySmall,
                color = RailwayCobaltOnContainer
              )
            }
            TextButton(
              onClick = { previewingDraftId = null },
              modifier = Modifier.heightIn(min = 48.dp)
            ) {
              Text(stringResource(R.string.rake_schedule_exit_preview_btn), fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }

    // Live Depot Whiteboard Preview (mirrors physical shed "TODAY'S SCHEDULE" board)
    if (occupiedRoadsCount > 0) {
      item(key = "rake_schedule_whiteboard") {
        TodayScheduleWhiteboardCard(
          date = activeDate,
          roads = effectiveDisplayRoads,
          rakesById = rakesById,
          dayRemarks = effectiveDisplayRemarks
        )
      }
    }

    // Four Road Cards (Road 1, Road 2, Road 3, plus optional Road Extension of Road 1/2/3)
    MaintenanceRoad.entries.forEach { road ->
      item(key = "maintenance_road_${road.name}") {
        val entry = effectiveDisplayRoads[road]
        val liveRake = entry?.rakeId?.trim()?.let { rakesById[it] }
        val activeExtensionParent = if (road.isExtension) {
          entry?.extensionOfRoad ?: pendingExtensionParent
        } else {
          null
        }
        MaintenanceRoadCard(
          road = road,
          entry = entry,
          liveRake = liveRake,
          allDraftRoads = effectiveDisplayRoads,
          extensionParent = activeExtensionParent,
          canEdit = allowBoardEditing,
          canChangeRoadNumbers = effectiveCanChangeRoadNumbers && previewingDraft == null,
          isBusy = isBusy,
          onSelectExtensionParent = { chosenParent ->
            pendingExtensionParent = chosenParent
            val current = draftRoads[road]
            if (current != null && current.rakeId.isNotBlank()) {
              val updated = draftRoads + (road to current.copy(extensionOf = chosenParent.name))
              commitDraftChange(updated)
              if (!effectiveCanEdit && effectiveCanChangeRoadNumbers) {
                onReassignScheduleRoads?.invoke(activeDate, updated, draftRemarks)
              }
            }
          },
          onOpenRakePicker = { pickingRoad = road },
          onClearRoad = {
            commitDraftChange(draftRoads - road)
          },
          onMoveOrSwapRoad = { targetRoad ->
            val updated = RakeScheduleEngine.moveOrSwapRoad(draftRoads, road, targetRoad)
            commitDraftChange(updated)
            updated[MaintenanceRoad.ROAD_4]?.takeIf { it.rakeId.isNotBlank() }?.let { ext ->
              pendingExtensionParent = ext.extensionOfRoad
            }
            if (!effectiveCanEdit) {
              onReassignScheduleRoads?.invoke(activeDate, updated, draftRemarks)
            } else {
              val swapped = updated[road]?.rakeId?.isNotBlank() == true
              val fromLabel = entry?.displayLabel(road) ?: road.label
              val toLabel = updated[targetRoad]?.displayLabel(targetRoad) ?: targetRoad.label
              val actionHint = if (effectiveCanDraft) {
                "Tap Send for Approval to submit."
              } else {
                "Tap Save Schedule to publish."
              }
              val msg = if (swapped) {
                "Swapped $fromLabel ↔ $toLabel. $actionHint"
              } else {
                "Moved rake to $toLabel. $actionHint"
              }
              onNotifyMessage(msg)
            }
          },
          onSetItemSchedule = { targetKey, selectedType ->
            val current = draftRoads[road] ?: return@MaintenanceRoadCard
            val updatedSchedules = current.itemSchedules.toMutableMap()
            if (selectedType == RakeScheduleType.NONE) {
              updatedSchedules.remove(targetKey)
            } else {
              updatedSchedules[targetKey] = selectedType.name
            }
            commitDraftChange(draftRoads + (road to current.copy(itemSchedules = updatedSchedules)))
          },
          onApplyAll = { targetKeys, scheduleType ->
            val current = draftRoads[road] ?: return@MaintenanceRoadCard
            val updatedSchedules = if (scheduleType == RakeScheduleType.NONE) {
              emptyMap()
            } else {
              targetKeys.associateWith { scheduleType.name }
            }
            commitDraftChange(draftRoads + (road to current.copy(itemSchedules = updatedSchedules)))
          },
          onDirectionChange = { startEnd, finishEnd ->
            val current = draftRoads[road] ?: return@MaintenanceRoadCard
            commitDraftChange(
              draftRoads + (
                road to current.copy(
                  startEnd = startEnd.trim().take(20),
                  finishEnd = finishEnd.trim().take(20)
                )
              )
            )
          },
          onRoadRemarksChange = { newNote ->
            val current = draftRoads[road] ?: return@MaintenanceRoadCard
            commitDraftChange(draftRoads + (road to current.copy(remarks = newNote.take(200))))
          }
        )
      }
    }

    // Overall Day Remarks + Last Saved Attribution
    item(key = "rake_schedule_remarks") {
      GlassTile(
        shape = RoundedCornerShape(22.dp),
        topColor = GlassSurfaceBright,
        bottomColor = GlassSurfaceMid,
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(
            text = stringResource(R.string.rake_schedule_day_remarks_label),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
          )
          if (allowBoardEditing) {
            OutlinedTextField(
              value = draftRemarks,
              onValueChange = { commitDraftChange(draftRoads, it.take(300)) },
              placeholder = {
                Text(stringResource(R.string.rake_schedule_day_remarks_placeholder))
              },
              minLines = 2,
              maxLines = 4,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("rake_schedule_day_remarks_input")
            )
          } else {
            Text(
              text = effectiveDisplayRemarks.ifBlank { "No depot schedule remarks recorded." },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }

          savedRecord?.let { saved ->
            val updatedLabel = remember(saved.updatedAt, saved.updatedByName) {
              val ts = saved.updatedAt?.toDate()?.let {
                SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(it)
              }
              val by = saved.updatedByName.ifBlank { "Depot Control" }
              if (ts != null) "Last saved by $by · $ts" else "Last saved by $by"
            }
            Text(
              text = updatedLabel,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    }

    item(key = "rake_schedule_bottom_spacer") {
      Spacer(modifier = Modifier.height(24.dp))
    }
      }
    }

    if (allowBoardEditing) {
      RakeScheduleActionBar(
        isApprovalWorkflow = effectiveCanDraft,
        hasPendingDraft = myPendingDraftForDate != null,
        isPendingDraftSentUnchanged = isPendingDraftSentUnchanged,
        hasUnsavedEdits = if (effectiveCanDraft) hasUnsentLocalStaged else (hasUnsavedChanges || hasUnsentLocalStaged),
        isSaved = savedRecord != null && !hasUnsavedChanges,
        occupiedRoadsCount = occupiedRoadsCount,
        scheduledItemsCount = totalScheduledItems,
        hasDraftContent = hasDraftContent,
        isBusy = isBusy,
        onPrimaryAction = {
          if (effectiveCanDraft) {
            onSubmitRakeDraft?.invoke(activeDate, draftRoads, draftRemarks)
              ?: onSaveSchedule(activeDate, draftRoads, draftRemarks)
          } else {
            onSaveSchedule(activeDate, draftRoads, draftRemarks)
          }
        },
        onDiscard = {
          if (onDiscardStagedRakeSchedule != null && stagedForDate != null) {
            onDiscardStagedRakeSchedule(activeDate)
          } else {
            draftRoads = baselineRoadsMap
            draftRemarks = baselineRemarks
          }
        }
      )
    }
  }

  // Searchable Rake Picker Modal for the tapped Road
  pickingRoad?.let { road ->
    val availableRakes = remember(road, rakes, draftRoads) {
      RakeScheduleEngine.availableRakesForRoad(road, rakes, draftRoads)
    }
    val existingRoadEntry = draftRoads[road]
    val currentlySelectedId = existingRoadEntry?.rakeId?.trim().orEmpty()
    val pickerRoadLabel = if (road.isExtension) {
      "${(existingRoadEntry?.extensionOfRoad ?: pendingExtensionParent).label} Ext"
    } else {
      road.label
    }
    RoadRakePickerDialog(
      road = road,
      roadDisplayLabel = pickerRoadLabel,
      availableRakes = availableRakes,
      rakeSchedules = rakeSchedules,
      selectedRakeId = currentlySelectedId,
      onSelectRake = { chosenRake ->
        val existingEntry = draftRoads[road]
        val preservedSchedules = if (existingEntry?.rakeId?.trim() == chosenRake.id.trim()) {
          existingEntry.itemSchedules
        } else {
          emptyMap()
        }
        val preservedRemarks = if (existingEntry?.rakeId?.trim() == chosenRake.id.trim()) {
          existingEntry.remarks
        } else {
          ""
        }
        val preservedStartEnd = if (existingEntry?.rakeId?.trim() == chosenRake.id.trim()) {
          existingEntry.startEnd
        } else {
          chosenRake.startEnd
        }
        val preservedFinishEnd = if (existingEntry?.rakeId?.trim() == chosenRake.id.trim()) {
          existingEntry.finishEnd
        } else {
          chosenRake.finishEnd
        }
        val preservedExtensionOf = if (road.isExtension) {
          existingEntry?.extensionOf?.takeIf { it.isNotBlank() } ?: pendingExtensionParent.name
        } else {
          ""
        }
        val newEntry = RakeScheduleEngine.createEntryForRake(
          road = road,
          rake = chosenRake,
          existingSchedules = preservedSchedules,
          remarks = preservedRemarks,
          startEnd = preservedStartEnd,
          finishEnd = preservedFinishEnd,
          extensionOf = preservedExtensionOf
        )
        commitDraftChange(draftRoads + (road to newEntry))
        pickingRoad = null
      },
      onClearSelection = {
        commitDraftChange(draftRoads - road)
        pickingRoad = null
      },
      onDismiss = { pickingRoad = null }
    )
  }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      containerColor = GlassPopupSurface,
      title = {
        Text(
          text = "Clear ${activeDate.format(RakeSchedDateFormatter)} Schedule?",
          fontWeight = FontWeight.Bold
        )
      },
      text = {
        Text(
          text = if (effectiveCanDraft) {
            "This clears all scheduled roads from your local draft. Add roads and tap Send for Approval when ready."
          } else {
            "This clears all scheduled roads (including any road extension) from your current draft. Tap Save Schedule afterwards to update the shared depot board."
          },
          style = MaterialTheme.typography.bodyMedium
        )
      },
      confirmButton = {
        Button(
          onClick = {
            commitDraftChange(emptyMap(), "")
            showClearConfirm = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = SignalCrimson),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("rake_schedule_confirm_clear_btn")
        ) {
          Text("Clear Draft", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showClearConfirm = false },
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("Cancel")
        }
      }
    )
  }

  if (showDatePicker) {
    val initialMillis = activeDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            pickerState.selectedDateMillis?.let { millis ->
              activeDateIso = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()
            }
            showDatePicker = false
          },
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("OK", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showDatePicker = false },
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("Cancel")
        }
      }
    ) {
      DatePicker(state = pickerState)
    }
  }

  if (showChangeRoadsDialog && effectiveCanChangeRoadNumbers && occupiedRoadsCount > 0 && previewingDraft == null) {
    ChangeScheduleRoadsDialog(
      date = activeDate,
      initialRoads = draftRoads,
      rakesById = rakesById,
      isBusy = isBusy,
      onSaveRoads = { updatedRoads ->
        draftRoads = updatedRoads
        showChangeRoadsDialog = false
        onReassignScheduleRoads?.invoke(activeDate, updatedRoads, draftRemarks)
          ?: onSaveSchedule(activeDate, updatedRoads, draftRemarks)
      },
      onDismiss = { showChangeRoadsDialog = false }
    )
  }

  if (showShareDialog) {
    RakeScheduleShareDialog(
      activeDate = activeDate,
      draftRoads = effectiveDisplayRoads,
      rakes = rakes,
      draftRemarks = effectiveDisplayRemarks,
      canEdit = allowBoardEditing,
      onUpdateRoadDirection = { road, newStart, newFinish ->
        val current = draftRoads[road] ?: return@RakeScheduleShareDialog
        commitDraftChange(
          draftRoads + (
            road to current.copy(
              startEnd = newStart.trim().take(20),
              finishEnd = newFinish.trim().take(20)
            )
          )
        )
      },
      onNotifyError = onNotifyMessage,
      onDismiss = { showShareDialog = false }
    )
  }

  rejectingDraft?.let { targetDraft ->
    val targetDate = RakeScheduleEngine.normalizeIsoDate(targetDraft.scheduleDate).ifBlank { targetDraft.scheduleDate }
    AlertDialog(
      onDismissRequest = { rejectingDraft = null },
      containerColor = GlassPopupSurface,
      title = {
        Text(
          text = "Return $targetDate Schedule Draft?",
          fontWeight = FontWeight.Bold
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Optional feedback for ${targetDraft.submittedByName.ifBlank { "Storemate" }}:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          OutlinedTextField(
            value = rejectNotesText,
            onValueChange = { rejectNotesText = it.take(300) },
            placeholder = { Text("e.g. Swap Road 1 and Road 2 rakes") },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("rake_draft_reject_notes_input")
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (previewingDraftId == targetDraft.id) previewingDraftId = null
            onRejectRakeDraft?.invoke(targetDraft, rejectNotesText)
            rejectingDraft = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = SignalCrimson),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("rake_draft_confirm_reject_btn")
        ) {
          Text("Return Draft", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { rejectingDraft = null },
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("Cancel")
        }
      }
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PendingRakeDraftsApprovalPanel(
  pendingDrafts: List<RakeScheduleApprovalRequest>,
  activeDocId: String,
  previewingDraftId: String?,
  isAdmin: Boolean,
  isBusy: Boolean,
  onOpenDate: (String) -> Unit,
  onTogglePreview: (RakeScheduleApprovalRequest) -> Unit,
  onApproveDraft: (RakeScheduleApprovalRequest) -> Unit,
  onRequestReturnDraft: (RakeScheduleApprovalRequest) -> Unit
) {
  val today = remember { LocalDate.now() }
  GlassTile(
    shape = RoundedCornerShape(22.dp),
    topColor = GlassSurfaceBright,
    bottomColor = GlassSurfaceMid,
    tintColor = SafetyAmberContainer.copy(alpha = 0.25f),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("rake_schedule_pending_drafts_panel")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
          imageVector = Icons.Default.NotificationsActive,
          contentDescription = null,
          tint = SafetyAmber,
          modifier = Modifier.size(20.dp)
        )
        Text(
          text = stringResource(R.string.rake_schedule_pending_panel_title, pendingDrafts.size),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = SafetyAmberOnContainer
        )
      }

      pendingDrafts.forEach { draft ->
        val draftDate = RakeScheduleEngine.normalizeIsoDate(draft.scheduleDate).ifBlank { draft.scheduleDate }
        val parsedDate = remember(draftDate) { runCatching { LocalDate.parse(draftDate) }.getOrNull() }
        val isPastDraftLocked = parsedDate != null && parsedDate.isBefore(today) && !isAdmin
        val isPreviewingThis = previewingDraftId == draft.id && draftDate == activeDocId
        val roadSummaryLine = remember(draft.roads) {
          MaintenanceRoad.entries.mapNotNull { road ->
            draft.roads[road.name]?.takeIf { it.rakeId.isNotBlank() }?.let { entry ->
              "${entry.displayShortLabel(road)}: ${entry.rakeName}"
            }
          }.joinToString(" · ").ifBlank { "No roads assigned" }
        }
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = GlassSurfaceBright,
          border = BorderStroke(
            width = if (isPreviewingThis) 1.5.dp else 1.dp,
            color = if (isPreviewingThis) RailwayCobalt else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("rake_draft_card_${draft.id}")
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Schedule Date: $draftDate",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold
                )
                Text(
                  text = "From ${draft.submittedByName.ifBlank { "Storemate" }} · ${draft.roadCountSummary} (${draft.totalScheduledItems} scheduled)",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                  onClick = { onTogglePreview(draft) },
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("rake_draft_preview_btn_${draft.id}")
                ) {
                  Text(
                    text = if (isPreviewingThis) {
                      stringResource(R.string.rake_schedule_exit_preview_btn)
                    } else {
                      stringResource(R.string.rake_schedule_preview_draft_btn)
                    }
                  )
                }
                if (draftDate != activeDocId) {
                  TextButton(
                    onClick = { onOpenDate(draftDate) },
                    modifier = Modifier.heightIn(min = 48.dp)
                  ) {
                    Text(stringResource(R.string.rake_schedule_open_draft_date_btn))
                  }
                }
              }
            }

            Text(
              text = roadSummaryLine,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface
            )

            if (draft.remarks.isNotBlank()) {
              Text(
                text = "Note: ${draft.remarks}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }

            if (isPastDraftLocked) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(
                  imageVector = Icons.Default.Lock,
                  contentDescription = null,
                  tint = SignalCrimson,
                  modifier = Modifier.size(16.dp)
                )
                Text(
                  text = "Past-date draft can only be approved by Admin.",
                  style = MaterialTheme.typography.labelSmall,
                  color = SignalCrimson
                )
              }
            }

            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Button(
                onClick = { onApproveDraft(draft) },
                enabled = !isBusy && !isPastDraftLocked,
                colors = ButtonDefaults.buttonColors(
                  containerColor = SignalEmerald,
                  contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("rake_draft_approve_btn_${draft.id}")
              ) {
                Icon(
                  imageVector = Icons.Default.Check,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.rake_schedule_approve_draft_btn),
                  fontWeight = FontWeight.Bold
                )
              }

              OutlinedButton(
                onClick = { onRequestReturnDraft(draft) },
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SignalCrimson),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("rake_draft_reject_btn_${draft.id}")
              ) {
                Icon(
                  imageVector = Icons.Default.Close,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.rake_schedule_return_draft_btn))
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MaintenanceRoadCard(
  road: MaintenanceRoad,
  entry: RoadScheduleEntry?,
  liveRake: RakeFormation?,
  allDraftRoads: Map<MaintenanceRoad, RoadScheduleEntry>,
  extensionParent: MaintenanceRoad?,
  canEdit: Boolean,
  canChangeRoadNumbers: Boolean,
  isBusy: Boolean,
  onSelectExtensionParent: (MaintenanceRoad) -> Unit,
  onOpenRakePicker: () -> Unit,
  onClearRoad: () -> Unit,
  onMoveOrSwapRoad: (MaintenanceRoad) -> Unit,
  onSetItemSchedule: (String, RakeScheduleType) -> Unit,
  onApplyAll: (List<String>, RakeScheduleType) -> Unit,
  onDirectionChange: (String, String) -> Unit,
  onRoadRemarksChange: (String) -> Unit
) {
  val (roadAccent, roadTint, roadInk) = when (road) {
    MaintenanceRoad.ROAD_1 -> Triple(RailwayCobalt, RailwayCobaltContainer.copy(alpha = 0.78f), RailwayCobaltOnContainer)
    MaintenanceRoad.ROAD_2 -> Triple(DepotTeal, DepotTealContainer.copy(alpha = 0.78f), DepotTealOnContainer)
    MaintenanceRoad.ROAD_3 -> Triple(SignalEmerald, SignalEmeraldContainer.copy(alpha = 0.82f), SignalEmeraldOnContainer)
    MaintenanceRoad.ROAD_4 -> Triple(SignalIndigo, SignalIndigoContainer.copy(alpha = 0.80f), SignalIndigoOnContainer)
  }

  val assignedEntry = entry?.takeIf { it.rakeId.isNotBlank() }
  val isAssigned = assignedEntry != null
  val resolvedExtensionParent = extensionParent ?: assignedEntry?.extensionOfRoad ?: MaintenanceRoad.ROAD_1
  val effectiveRoadLabel = if (road.isExtension) "${resolvedExtensionParent.label} Ext" else road.label
  val effectiveRoadShortLabel = if (road.isExtension) "${resolvedExtensionParent.shortLabel} Ext" else road.shortLabel
  val displayRakeName = liveRake?.rakeName?.takeIf { it.isNotBlank() } ?: assignedEntry?.rakeName.orEmpty()
  val category = liveRake?.categoryEnum ?: assignedEntry?.categoryEnum ?: RakeCategory.EMU_3PHASE_12CAR
  val granularity = RakeScheduleEngine.granularityFor(category)
  val coachCount = if (!isAssigned) 0 else (liveRake?.carCount ?: assignedEntry?.coachCount?.toInt() ?: 0)
  val capacityFraction = (coachCount.toFloat() / road.standardPitCoaches.toFloat()).coerceIn(0f, 1f)
  val scheduleOptions = remember(category) { RakeScheduleEngine.scheduleOptionsFor(category) }

  val targets: List<ScheduleTargetItem> = remember(liveRake, assignedEntry) {
    if (assignedEntry == null) {
      emptyList()
    } else if (liveRake != null) {
      RakeScheduleEngine.buildTargets(liveRake)
    } else {
      val keys = (assignedEntry.itemLabels.keys + assignedEntry.itemSchedules.keys).distinct()
      keys.map { key ->
        val lbl = assignedEntry.itemLabels[key]?.ifBlank { key } ?: key
        ScheduleTargetItem(
          key = key,
          title = lbl,
          subtitle = granularity.label,
          boardExpression = lbl,
          coaches = emptyList()
        )
      }
    }
  }

  GlassTile(
    shape = RoundedCornerShape(22.dp),
    topColor = GlassSurfaceBright,
    bottomColor = GlassSurfaceMid,
    tintColor = roadAccent.copy(alpha = 0.06f),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("rake_schedule_card_${road.name.lowercase()}")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      // Road Header & Capacity Bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          GlassPillBadge(
            text = effectiveRoadLabel.uppercase(),
            tintColor = roadTint,
            textColor = roadInk,
            borderColor = roadAccent
          )
          GlassPillBadge(
            text = if (coachCount > road.standardPitCoaches) {
              "$coachCount-CAR FULL RAKE"
            } else {
              "$coachCount / ${road.standardPitCoaches} PIT"
            },
            tintColor = if (coachCount > 0) roadAccent.copy(alpha = 0.14f) else GlassSurfaceSoft,
            textColor = if (coachCount > 0) roadAccent else MaterialTheme.colorScheme.onSurfaceVariant,
            borderColor = if (coachCount > 0) roadAccent else MaterialTheme.colorScheme.outlineVariant
          )
        }
        if (assignedEntry != null) {
          val scheduledCount = assignedEntry.scheduledItemCount
          GlassPillBadge(
            text = "$scheduledCount/${targets.size} SET",
            tintColor = if (scheduledCount > 0) SignalEmeraldContainer.copy(alpha = 0.85f) else SafetyAmberContainer.copy(alpha = 0.72f),
            textColor = if (scheduledCount > 0) SignalEmeraldOnContainer else SafetyAmberOnContainer,
            borderColor = if (scheduledCount > 0) SignalEmerald else SafetyAmber
          )
        }
      }

      LinearProgressIndicator(
        progress = { capacityFraction },
        color = roadAccent,
        trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f),
        modifier = Modifier
          .fillMaxWidth()
          .height(6.dp)
          .clip(RoundedCornerShape(999.dp))
      )

      if (road.isExtension) {
        val canSwitchExtensionParent = (canEdit || canChangeRoadNumbers) && !isBusy
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = roadTint.copy(alpha = 0.30f),
          border = BorderStroke(1.dp, roadAccent.copy(alpha = 0.38f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Text(
                text = stringResource(R.string.rake_schedule_extension_of_label),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = roadInk
              )
              MaintenanceRoad.primaryRoads.forEach { parent ->
                val selected = resolvedExtensionParent == parent
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = if (selected) roadAccent else GlassSurfaceBright,
                  border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) roadAccent else roadAccent.copy(alpha = 0.45f)
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = canSwitchExtensionParent) {
                      onSelectExtensionParent(parent)
                    }
                    .testTag("rake_schedule_ext_parent_${parent.name.lowercase()}")
                ) {
                  Box(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                  ) {
                    Text(
                      text = "${parent.shortLabel} Ext",
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.ExtraBold,
                      color = if (selected) Color.White else roadInk,
                      maxLines = 1,
                      softWrap = false
                    )
                  }
                }
              }
            }
            Text(
              text = stringResource(R.string.rake_schedule_extension_hint, effectiveRoadShortLabel),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }

      // Rake Picker Dropdown Field
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = GlassSurfaceSoft,
        border = BorderStroke(
          width = if (isAssigned) 1.5.dp else 1.dp,
          color = if (isAssigned) roadAccent.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 52.dp)
          .clickable(enabled = canEdit && !isBusy, onClick = onOpenRakePicker)
          .testTag("rake_schedule_road_picker_${road.name.lowercase()}")
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Default.Train,
            contentDescription = null,
            tint = if (isAssigned) roadAccent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (isAssigned) displayRakeName else stringResource(R.string.rake_schedule_select_rake_placeholder, effectiveRoadLabel),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = if (isAssigned) FontWeight.Bold else FontWeight.Medium,
              color = if (isAssigned) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )
            if (isAssigned) {
              Text(
                text = "${category.label} · $coachCount-Car · ${granularity.label}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            } else {
              Text(
                text = stringResource(R.string.rake_schedule_road_capacity_hint, road.standardPitCoaches),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
          if (canEdit) {
            if (isAssigned) {
              IconButton(
                onClick = onClearRoad,
                enabled = !isBusy,
                modifier = Modifier
                  .size(48.dp)
                  .testTag("rake_schedule_clear_${road.name.lowercase()}")
              ) {
                Icon(
                  imageVector = Icons.Default.Clear,
                  contentDescription = stringResource(R.string.rake_schedule_clear_road_cd, effectiveRoadLabel),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
            Icon(
              imageVector = Icons.Default.ArrowDropDown,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(end = 6.dp)
            )
          }
        }
      }

      if (isAssigned && canChangeRoadNumbers) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Icon(
              imageVector = Icons.Default.SwapHoriz,
              contentDescription = null,
              tint = DepotTeal,
              modifier = Modifier.size(16.dp)
            )
            Text(
              text = stringResource(R.string.rake_schedule_move_road_label),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            MaintenanceRoad.entries.forEach { targetRoad ->
              val isCurrent = targetRoad == road
              val targetEntry = allDraftRoads[targetRoad]?.takeIf { it.rakeId.isNotBlank() }
              val isTargetOccupied = targetEntry != null
              val targetShort = if (targetRoad.isExtension) {
                targetEntry?.displayShortLabel(targetRoad) ?: effectiveRoadShortLabel.takeIf { road.isExtension } ?: "Ext"
              } else {
                targetRoad.shortLabel
              }
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isCurrent) roadAccent else GlassSurfaceSoft,
                border = BorderStroke(
                  width = if (isCurrent) 1.5.dp else 1.dp,
                  color = if (isCurrent) roadAccent else DepotTeal.copy(alpha = 0.50f)
                ),
                modifier = Modifier
                  .heightIn(min = 40.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .clickable(enabled = !isCurrent && !isBusy) { onMoveOrSwapRoad(targetRoad) }
                  .testTag("rake_schedule_quick_move_${road.name.lowercase()}_to_${targetRoad.name.lowercase()}")
              ) {
                Box(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  contentAlignment = Alignment.Center
                ) {
                  Text(
                    text = when {
                      isCurrent -> targetShort
                      isTargetOccupied -> "⇄ $targetShort"
                      else -> "→ $targetShort"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isCurrent) Color.White else DepotTealOnContainer
                  )
                }
              }
            }
          }
        }
      }

      if (isAssigned) {
        RoadDirectionSelectorSection(
          road = road,
          startEnd = entry?.startEnd.orEmpty(),
          finishEnd = entry?.finishEnd.orEmpty(),
          canEdit = canEdit && !isBusy,
          onDirectionChange = onDirectionChange
        )
      }

      if (isAssigned && targets.isNotEmpty()) {
        // Schedule Granularity Banner + Quick Apply-All Controls
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = if (granularity == ScheduleGranularity.COACH_WISE) {
            SafetyAmberContainer.copy(alpha = 0.42f)
          } else {
            roadTint.copy(alpha = 0.40f)
          },
          border = BorderStroke(
            1.dp,
            if (granularity == ScheduleGranularity.COACH_WISE) SafetyAmber.copy(alpha = 0.45f)
            else roadAccent.copy(alpha = 0.35f)
          ),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                imageVector = Icons.Default.Build,
                contentDescription = null,
                tint = if (granularity == ScheduleGranularity.COACH_WISE) SafetyAmberOnContainer else roadInk,
                modifier = Modifier.size(16.dp)
              )
              Text(
                text = if (granularity == ScheduleGranularity.COACH_WISE) {
                  "Coach-Wise Schedule (${targets.size} coaches · Conventional EMU)"
                } else {
                  val unitSize = RakeScheduleEngine.basicUnitSizeFor(category)
                  "Basic-Unit-Wise Schedule (${targets.size} units · ${unitSize}-Car units)"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (granularity == ScheduleGranularity.COACH_WISE) SafetyAmberOnContainer else roadInk
              )
            }

            if (canEdit) {
              val allTargetKeys = remember(targets) { targets.map { it.key } }
              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                scheduleOptions.forEach { schedType ->
                  QuickApplyScheduleChip(
                    label = "All ${schedType.code}",
                    scheduleType = schedType,
                    enabled = !isBusy,
                    onClick = { onApplyAll(allTargetKeys, schedType) },
                    testTag = "rake_schedule_all_${road.name.lowercase()}_${schedType.name.lowercase()}"
                  )
                }
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = GlassSurfaceBright,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  modifier = Modifier
                    .heightIn(min = 36.dp)
                    .clickable(enabled = !isBusy) { onApplyAll(allTargetKeys, RakeScheduleType.NONE) }
                    .testTag("rake_schedule_all_${road.name.lowercase()}_clear")
                ) {
                  Box(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                  ) {
                    Text(
                      text = "Reset",
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.SemiBold,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                }
              }
            }
          }
        }

        // Unit-Wise or Coach-Wise Schedule Selector List
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          targets.forEach { target ->
            val currentType = RakeScheduleType.fromRaw(assignedEntry?.itemSchedules?.get(target.key))
            ScheduleTargetRow(
              road = road,
              target = target,
              granularity = granularity,
              scheduleOptions = scheduleOptions,
              selectedType = currentType,
              canEdit = canEdit && !isBusy,
              onSelectType = { chosen ->
                val next = if (chosen == currentType) RakeScheduleType.NONE else chosen
                onSetItemSchedule(target.key, next)
              }
            )
          }
        }

        // Per-Road Remarks
        val roadRemarks = assignedEntry?.remarks.orEmpty()
        if (canEdit) {
          OutlinedTextField(
            value = roadRemarks,
            onValueChange = onRoadRemarksChange,
            label = { Text("${road.label} Note (Optional)") },
            placeholder = { Text("e.g. Pit inspection, wheel turning, pantograph check") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("rake_schedule_road_remarks_${road.name.lowercase()}")
          )
        } else if (roadRemarks.isNotBlank()) {
          Text(
            text = "${road.label} Note: $roadRemarks",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleTargetRow(
  road: MaintenanceRoad,
  target: ScheduleTargetItem,
  granularity: ScheduleGranularity,
  scheduleOptions: List<RakeScheduleType>,
  selectedType: RakeScheduleType,
  canEdit: Boolean,
  onSelectType: (RakeScheduleType) -> Unit
) {
  val (selectedBg, selectedInk, selectedBorder) = rakeScheduleTypeColors(selectedType)

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = if (selectedType != RakeScheduleType.NONE) selectedBg.copy(alpha = 0.28f) else GlassSurfaceSoft,
    border = BorderStroke(
      width = if (selectedType != RakeScheduleType.NONE) 1.5.dp else 1.dp,
      color = if (selectedType != RakeScheduleType.NONE) selectedBorder.copy(alpha = 0.65f)
      else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.50f)
    ),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("rake_schedule_item_${road.name.lowercase()}_${target.key.lowercase()}")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = target.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = target.subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        if (selectedType != RakeScheduleType.NONE) {
          Spacer(modifier = Modifier.width(8.dp))
          GlassPillBadge(
            text = selectedType.code.uppercase(),
            tintColor = selectedBg,
            textColor = selectedInk,
            borderColor = selectedBorder
          )
        }
      }

      // Show whiteboard coach-chain expression + member coaches inside each Basic Unit
      if (granularity == ScheduleGranularity.BASIC_UNIT_WISE && target.boardExpression.isNotBlank()) {
        Surface(
          shape = RoundedCornerShape(9.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        ) {
          Text(
            text = target.boardExpression,
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
          )
        }
      }
      if (granularity == ScheduleGranularity.BASIC_UNIT_WISE && target.coaches.isNotEmpty()) {
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
          target.coaches.forEach { coach ->
            MiniUnitCoachBadge(coach = coach)
          }
        }
      }

      // Direct one-tap schedule selector pills (tapping active option clears to None)
      if (canEdit) {
        val optionRows = remember(scheduleOptions) {
          if (scheduleOptions.size <= 3) listOf(scheduleOptions) else scheduleOptions.chunked(2)
        }
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          optionRows.forEach { rowOptions ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              rowOptions.forEach { option ->
                val isSelected = selectedType == option
                val (bg, ink, border) = rakeScheduleTypeColors(option)
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = if (isSelected) bg else GlassSurfaceBright,
                  border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) border else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clickable { onSelectType(option) }
                    .testTag("rake_schedule_opt_${road.name.lowercase()}_${target.key.lowercase()}_${option.name.lowercase()}")
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                  ) {
                    if (isSelected) {
                      Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = ink,
                        modifier = Modifier.size(16.dp)
                      )
                      Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                      text = option.code,
                      style = if (option.code.length > 10) {
                        MaterialTheme.typography.labelMedium.copy(lineHeight = 15.sp)
                      } else {
                        MaterialTheme.typography.labelLarge
                      },
                      fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                      color = if (isSelected) ink else MaterialTheme.colorScheme.onSurfaceVariant,
                      textAlign = TextAlign.Center,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
              }
            }
          }
        }
      } else if (selectedType == RakeScheduleType.NONE) {
        Text(
          text = "No schedule assigned",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }
  }
}

@Composable
private fun MiniUnitCoachBadge(coach: RakeCoach) {
  val role = coach.coachRoleEnum
  val border = when {
    role.isDrivingCab -> RailwayCobalt.copy(alpha = 0.60f)
    role.isMotorized -> SafetyAmber.copy(alpha = 0.70f)
    else -> MaterialTheme.colorScheme.outlineVariant
  }
  val bg = when {
    role.isDrivingCab -> RailwayCobaltContainer.copy(alpha = 0.45f)
    role.isMotorized -> SafetyAmberContainer.copy(alpha = 0.45f)
    else -> GlassSurfaceBright
  }
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = bg,
    border = BorderStroke(1.dp, border)
  ) {
    Text(
      text = "${coach.position}.${role.code} ${coach.coachNumber}",
      style = MaterialTheme.typography.labelSmall,
      fontWeight = if (role.isDrivingCab || role.isMotorized) FontWeight.Bold else FontWeight.Medium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
    )
  }
}

@Composable
private fun QuickApplyScheduleChip(
  label: String,
  scheduleType: RakeScheduleType,
  enabled: Boolean,
  onClick: () -> Unit,
  testTag: String
) {
  val (bg, ink, border) = rakeScheduleTypeColors(scheduleType)
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = bg.copy(alpha = 0.85f),
    border = BorderStroke(1.dp, border),
    modifier = Modifier
      .heightIn(min = 36.dp)
      .clickable(enabled = enabled, onClick = onClick)
      .testTag(testTag)
  ) {
    Box(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      contentAlignment = Alignment.Center
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = ink
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoadRakePickerDialog(
  road: MaintenanceRoad,
  roadDisplayLabel: String,
  availableRakes: List<RakeFormation>,
  rakeSchedules: List<DailyRakeScheduleRecord>,
  selectedRakeId: String,
  onSelectRake: (RakeFormation) -> Unit,
  onClearSelection: () -> Unit,
  onDismiss: () -> Unit
) {
  var query by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf<RakeCategory?>(null) }
  val filtered = remember(availableRakes, query, selectedCategory) {
    availableRakes.filter { rake ->
      val catMatch = selectedCategory == null || rake.categoryEnum == selectedCategory
      val queryMatch = query.isBlank() || RakeFormationEngine.matchesQuery(rake, query)
      catMatch && queryMatch
    }
  }
  val maintenanceByRakeKey = remember(availableRakes, rakeSchedules) {
    RakeScheduleEngine.computeAllLastMaintenanceDates(availableRakes, rakeSchedules)
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = GlassPopupSurface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
      modifier = Modifier
        .fillMaxWidth(0.94f)
        .widthIn(max = 560.dp)
        .heightIn(max = 620.dp)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Select Rake for $roadDisplayLabel",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold
            )
            Text(
              text = "Showing complete rakes not assigned to other roads",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .size(48.dp)
              .testTag("rake_schedule_picker_close_btn")
          ) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = stringResource(R.string.rake_schedule_close_picker_cd)
            )
          }
        }

        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text(stringResource(R.string.rake_schedule_search_rake_placeholder)) },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          trailingIcon = {
            if (query.isNotBlank()) {
              IconButton(onClick = { query = "" }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Clear, contentDescription = "Clear search")
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("rake_schedule_picker_search")
        )

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          FilterChip(
            selected = selectedCategory == null,
            onClick = { selectedCategory = null },
            label = { Text("All (${availableRakes.size})") },
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("rake_schedule_picker_filter_all")
          )
          RakeCategory.entries.forEach { cat ->
            FilterChip(
              selected = selectedCategory == cat,
              onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
              label = { Text(cat.shortLabel) },
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("rake_schedule_picker_filter_${cat.name.lowercase()}")
            )
          }
        }

        if (selectedRakeId.isNotBlank()) {
          OutlinedButton(
            onClick = onClearSelection,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.55f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = SignalCrimson),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("rake_schedule_picker_clear_btn")
          ) {
            Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Unassign ${road.label}", fontWeight = FontWeight.SemiBold)
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        if (filtered.isEmpty()) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 28.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = if (availableRakes.isEmpty()) {
                "No eligible complete rakes available."
              } else {
                "No matching complete rakes found."
              },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            itemsIndexed(
              items = filtered,
              key = { index, rake -> "${rake.id.ifBlank { rake.rakeName }}_$index" }
            ) { _, rake ->
              val isCurrent = rake.id.trim() == selectedRakeId
              val granularity = RakeScheduleEngine.granularityFor(rake.categoryEnum)
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isCurrent) RailwayCobaltContainer.copy(alpha = 0.55f) else GlassSurfaceSoft,
                border = BorderStroke(
                  width = if (isCurrent) 1.5.dp else 1.dp,
                  color = if (isCurrent) RailwayCobalt else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 56.dp)
                  .clickable { onSelectRake(rake) }
                  .testTag("rake_schedule_pick_item_${rake.id}")
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Text(
                      text = rake.rakeName,
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.Bold,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f)
                    )
                    if (isCurrent) {
                      Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = RailwayCobalt,
                        modifier = Modifier.size(18.dp)
                      )
                    }
                  }
                  FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                  ) {
                    GlassPillBadge(
                      text = rake.categoryEnum.shortLabel.uppercase(),
                      tintColor = RailwayCobaltContainer.copy(alpha = 0.65f),
                      textColor = RailwayCobaltOnContainer,
                      borderColor = RailwayCobalt
                    )
                    GlassPillBadge(
                      text = "${rake.carCount}-CAR",
                      tintColor = DepotTealContainer.copy(alpha = 0.72f),
                      textColor = DepotTealOnContainer,
                      borderColor = DepotTeal
                    )
                    GlassPillBadge(
                      text = granularity.shortLabel.uppercase(),
                      tintColor = if (granularity == ScheduleGranularity.COACH_WISE) {
                        SafetyAmberContainer.copy(alpha = 0.80f)
                      } else {
                        SignalEmeraldContainer.copy(alpha = 0.80f)
                      },
                      textColor = if (granularity == ScheduleGranularity.COACH_WISE) {
                        SafetyAmberOnContainer
                      } else {
                        SignalEmeraldOnContainer
                      },
                      borderColor = if (granularity == ScheduleGranularity.COACH_WISE) SafetyAmber else SignalEmerald
                    )
                  }
                  val maint = maintenanceByRakeKey[rake.id.ifBlank { rake.rakeName }]
                  if (rake.categoryEnum == RakeCategory.VANDE_BHARAT) {
                    val monthlyText = RakeScheduleEngine.formatMaintenanceDate(maint?.lastMonthlyDate.orEmpty()).ifBlank { "—" }
                    val quarterlyText = RakeScheduleEngine.formatMaintenanceDate(maint?.lastQuarterlyDate.orEmpty()).ifBlank { "—" }
                    val ninthMonthlyText = RakeScheduleEngine.formatMaintenanceDate(maint?.lastNinthMonthlyDate.orEmpty()).ifBlank { "—" }
                    val ss1Text = RakeScheduleEngine.formatMaintenanceDate(maint?.lastSs1Date.orEmpty()).ifBlank { "—" }
                    Text(
                      text = "Monthly: $monthlyText  ·  Quarterly: $quarterlyText\nNine-Monthly: $ninthMonthlyText  ·  SS1: $ss1Text",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis
                    )
                  } else {
                    val iaText = RakeScheduleEngine.formatMaintenanceDate(maint?.lastIaDate.orEmpty()).ifBlank { "—" }
                    val icText = RakeScheduleEngine.formatMaintenanceDate(maint?.lastIcDate.orEmpty()).ifBlank { "—" }
                    val pohText = RakeScheduleEngine.formatMaintenanceDate(maint?.lastPohDate.orEmpty()).ifBlank { "—" }
                    Text(
                      text = "IA: $iaText  ·  IC: $icText  ·  POH: $pohText",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoadDirectionSelectorSection(
  road: MaintenanceRoad,
  startEnd: String,
  finishEnd: String,
  canEdit: Boolean,
  onDirectionChange: (String, String) -> Unit
) {
  val cleanStart = startEnd.trim()
  val cleanFinish = finishEnd.trim()
  val isKzjSc = cleanStart.equals("KZJ", true) && cleanFinish.equals("SC", true)
  val isScKzj = cleanStart.equals("SC", true) && cleanFinish.equals("KZJ", true)
  val isTwoWayPreset = isKzjSc || isScKzj
  val isEmptyDir = cleanStart.isBlank() && cleanFinish.isBlank()
  var showMoreOptions by remember(road, cleanStart, cleanFinish) {
    mutableStateOf(!isTwoWayPreset && !isEmptyDir)
  }

  if (!canEdit) {
    if (cleanStart.isNotBlank() || cleanFinish.isNotBlank()) {
      val dirDisplay = when {
        cleanStart.isNotBlank() && cleanFinish.isNotBlank() -> "$cleanStart End ⇄ $cleanFinish End"
        cleanStart.isNotBlank() -> "$cleanStart End"
        else -> "$cleanFinish End"
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Text(
          text = "Direction:",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        GlassPillBadge(
          text = dirDisplay,
          tintColor = DepotTealContainer.copy(alpha = 0.72f),
          textColor = DepotTealOnContainer,
          borderColor = DepotTeal
        )
      }
    }
    return
  }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = GlassSurfaceSoft,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = stringResource(R.string.rake_schedule_direction_label),
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          TextButton(
            onClick = { showMoreOptions = !showMoreOptions },
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("rake_schedule_dir_custom_toggle_${road.name.lowercase()}")
          ) {
            Text(if (showMoreOptions) "Less" else "Custom", style = MaterialTheme.typography.labelMedium)
          }
          if (cleanStart.isNotBlank() || cleanFinish.isNotBlank()) {
            TextButton(
              onClick = {
                showMoreOptions = false
                onDirectionChange("", "")
              },
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("rake_schedule_dir_clear_${road.name.lowercase()}")
            ) {
              Text("Clear", style = MaterialTheme.typography.labelMedium)
            }
          }
        }
      }

      // Primary 2-way Per-Rake Toggle: KZJ-SC vs SC-KZJ
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (isKzjSc) DepotTealContainer else GlassSurfaceBright,
          border = BorderStroke(
            width = if (isKzjSc) 1.5.dp else 1.dp,
            color = if (isKzjSc) DepotTeal else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
          ),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onDirectionChange("KZJ", "SC") }
            .testTag("rake_schedule_dir_kzj_sc_${road.name.lowercase()}")
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
          ) {
            if (isKzjSc) {
              Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = DepotTealOnContainer,
                modifier = Modifier.size(16.dp)
              )
              Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
              text = "KZJ ⇄ SC",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = if (isKzjSc) FontWeight.ExtraBold else FontWeight.SemiBold,
              color = if (isKzjSc) DepotTealOnContainer else MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (isScKzj) DepotTealContainer else GlassSurfaceBright,
          border = BorderStroke(
            width = if (isScKzj) 1.5.dp else 1.dp,
            color = if (isScKzj) DepotTeal else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
          ),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onDirectionChange("SC", "KZJ") }
            .testTag("rake_schedule_dir_sc_kzj_${road.name.lowercase()}")
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
          ) {
            if (isScKzj) {
              Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = DepotTealOnContainer,
                modifier = Modifier.size(16.dp)
              )
              Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
              text = "SC ⇄ KZJ",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = if (isScKzj) FontWeight.ExtraBold else FontWeight.SemiBold,
              color = if (isScKzj) DepotTealOnContainer else MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1
            )
          }
        }
      }

      if (showMoreOptions) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          val isScOnly = cleanStart.equals("SC", true) && cleanFinish.isBlank()
          val isKzjOnly = cleanStart.equals("KZJ", true) && cleanFinish.isBlank()

          FilterChip(
            selected = isScOnly,
            onClick = { if (isScOnly) onDirectionChange("", "") else onDirectionChange("SC", "") },
            label = { Text("SC End Only", fontWeight = FontWeight.SemiBold) },
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("rake_schedule_dir_sc_${road.name.lowercase()}")
          )
          FilterChip(
            selected = isKzjOnly,
            onClick = { if (isKzjOnly) onDirectionChange("", "") else onDirectionChange("KZJ", "") },
            label = { Text("KZJ End Only", fontWeight = FontWeight.SemiBold) },
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("rake_schedule_dir_kzj_${road.name.lowercase()}")
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedTextField(
            value = startEnd,
            onValueChange = { onDirectionChange(it.take(20), finishEnd) },
            label = { Text("Left End") },
            placeholder = { Text("e.g. KZJ") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(1f)
              .testTag("rake_schedule_dir_start_input_${road.name.lowercase()}")
          )
          OutlinedTextField(
            value = finishEnd,
            onValueChange = { onDirectionChange(startEnd, it.take(20)) },
            label = { Text("Right End") },
            placeholder = { Text("e.g. SC") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(1f)
              .testTag("rake_schedule_dir_finish_input_${road.name.lowercase()}")
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RakeScheduleShareDialog(
  activeDate: LocalDate,
  draftRoads: Map<MaintenanceRoad, RoadScheduleEntry>,
  rakes: List<RakeFormation>,
  draftRemarks: String,
  canEdit: Boolean,
  onUpdateRoadDirection: (MaintenanceRoad, String, String) -> Unit,
  onNotifyError: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var sheetDateIso by rememberSaveable(activeDate) { mutableStateOf(activeDate.toString()) }
  val sheetDate = remember(sheetDateIso) {
    runCatching { LocalDate.parse(sheetDateIso) }.getOrDefault(activeDate)
  }
  var showDetailsEditor by remember { mutableStateOf(false) }
  var isExporting by remember { mutableStateOf(false) }
  var exportError by remember { mutableStateOf<String?>(null) }

  // Local preview directions initialized from saved/draft entries so any user can toggle KZJ-SC / SC-KZJ in Share Preview
  var previewDirections by remember(draftRoads) {
    mutableStateOf(
      MaintenanceRoad.entries.mapNotNull { road ->
        val entry = draftRoads[road] ?: return@mapNotNull null
        if (entry.rakeId.isBlank()) null else road to (entry.startEnd to entry.finishEnd)
      }.toMap()
    )
  }

  // Per-unit / per-coach optional pit notes (e.g. "1st Half in pit", "2nd Half in pit") keyed by "ROAD_x:U_y"
  var unitPitNotes by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

  val effectiveRoads = remember(draftRoads, previewDirections) {
    draftRoads.mapValues { (road, entry) ->
      val override = previewDirections[road]
      if (override != null) {
        entry.copy(startEnd = override.first, finishEnd = override.second)
      } else {
        entry
      }
    }
  }

  val sheetData = remember(sheetDate, effectiveRoads, rakes, draftRemarks, unitPitNotes) {
    RakeScheduleExporter.buildSheetData(
      date = sheetDate,
      roads = effectiveRoads,
      allRakes = rakes,
      dayRemarks = draftRemarks,
      unitPitNotes = unitPitNotes
    )
  }

  val previewBitmap: Bitmap = remember(sheetData) {
    RakeScheduleExporter.renderSheetBitmap(sheetData, context)
  }
  DisposableEffect(previewBitmap) {
    onDispose {
      if (!previewBitmap.isRecycled) {
        previewBitmap.recycle()
      }
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = GlassPopupSurface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .widthIn(max = 580.dp)
        .heightIn(max = 700.dp)
        .testTag("rake_schedule_share_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.rake_schedule_share_preview_title),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold
            )
            Text(
              text = sheetData.headingText,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .size(48.dp)
              .testTag("rake_schedule_share_close")
          ) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = stringResource(R.string.rake_schedule_share_close_cd)
            )
          }
        }

        OutlinedButton(
          onClick = { showDetailsEditor = !showDetailsEditor },
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("rake_schedule_share_toggle_edit")
        ) {
          Icon(
            imageVector = Icons.Default.Edit,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = if (showDetailsEditor) {
              stringResource(R.string.rake_schedule_share_hide_details)
            } else {
              stringResource(R.string.rake_schedule_share_edit_details)
            },
            fontWeight = FontWeight.SemiBold
          )
        }

        if (showDetailsEditor) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f, fill = false)
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              FilterChip(
                selected = sheetDate == activeDate,
                onClick = { sheetDateIso = activeDate.toString() },
                label = { Text("Selected (${activeDate.format(RakeSchedChipDateFormatter)})") },
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag("rake_schedule_share_date_selected")
              )
              FilterChip(
                selected = sheetDate == activeDate.plusDays(1),
                onClick = { sheetDateIso = activeDate.plusDays(1).toString() },
                label = { Text("Next Day (${activeDate.plusDays(1).format(RakeSchedChipDateFormatter)})") },
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag("rake_schedule_share_date_next")
              )
            }

            if (sheetData.sections.isEmpty()) {
              Text(
                text = "No rakes assigned on this schedule yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            } else {
              sheetData.sections.forEach { section ->
                val road = section.road
                val dirPair = previewDirections[road] ?: (section.startEnd to section.finishEnd)
                Surface(
                  shape = RoundedCornerShape(16.dp),
                  color = GlassSurfaceSoft,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Column(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                  ) {
                    Text(
                      text = "${section.headerTitle} · ${section.rakeName}",
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.Bold
                    )

                    RoadDirectionSelectorSection(
                      road = road,
                      startEnd = dirPair.first,
                      finishEnd = dirPair.second,
                      canEdit = true,
                      onDirectionChange = { s, f ->
                        previewDirections = previewDirections + (road to (s.trim().take(20) to f.trim().take(20)))
                        if (canEdit) {
                          onUpdateRoadDirection(road, s, f)
                        }
                      }
                    )

                    if (section.blocks.isNotEmpty()) {
                      Text(
                        text = stringResource(R.string.rake_schedule_share_pit_notes_title),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                      )

                      section.blocks.forEach { block ->
                        val noteKey = "${road.name}:${block.key}"
                        val currentNote = unitPitNotes[noteKey].orEmpty()
                        Surface(
                          shape = RoundedCornerShape(12.dp),
                          color = GlassSurfaceBright,
                          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                          modifier = Modifier.fillMaxWidth()
                        ) {
                          Column(
                            modifier = Modifier
                              .fillMaxWidth()
                              .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                          ) {
                            Text(
                              text = "${block.expression}  ·  ${block.scheduleType.shareSheetLabel}",
                              style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                              fontWeight = FontWeight.Bold,
                              color = RailwayCobaltOnContainer
                            )
                            FlowRow(
                              horizontalArrangement = Arrangement.spacedBy(6.dp),
                              verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                              val presets = listOf("", "1st Half in pit", "2nd Half in pit")
                              presets.forEach { preset ->
                                val selected = currentNote.equals(preset, ignoreCase = true)
                                val label = if (preset.isEmpty()) "None" else preset
                                FilterChip(
                                  selected = selected,
                                  onClick = {
                                    unitPitNotes = if (preset.isEmpty()) {
                                      unitPitNotes - noteKey
                                    } else {
                                      unitPitNotes + (noteKey to preset)
                                    }
                                  },
                                  label = { Text(label, maxLines = 1) },
                                  modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag(
                                      "rake_schedule_pit_${road.name.lowercase()}_${block.key.lowercase()}_${preset.ifEmpty { "none" }.replace(" ", "_").lowercase()}"
                                    )
                                )
                              }
                            }
                            OutlinedTextField(
                              value = currentNote,
                              onValueChange = { updated ->
                                val clean = updated.take(48)
                                unitPitNotes = if (clean.isBlank()) {
                                  unitPitNotes - noteKey
                                } else {
                                  unitPitNotes + (noteKey to clean)
                                }
                              },
                              placeholder = {
                                Text(stringResource(R.string.rake_schedule_share_pit_note_custom_hint))
                              },
                              singleLine = true,
                              shape = RoundedCornerShape(10.dp),
                              modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rake_schedule_pit_input_${road.name.lowercase()}_${block.key.lowercase()}")
                            )
                          }
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        } else {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f, fill = false)
              .clip(RoundedCornerShape(14.dp))
              .verticalScroll(rememberScrollState())
          ) {
            Image(
              bitmap = previewBitmap.asImageBitmap(),
              contentDescription = "Formatted Tomorrow's Schedules Sheet Preview",
              contentScale = ContentScale.FillWidth,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("rake_schedule_share_preview_image")
            )
          }
        }

        if (!exportError.isNullOrBlank()) {
          Text(
            text = exportError.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = SignalCrimson
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedButton(
            onClick = {
              val shareBody = RakeScheduleExporter.buildPlainTextSummary(sheetData)
              val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(
                  Intent.EXTRA_SUBJECT,
                  "Tomorrow's Schedules — ${sheetDate.format(RakeSchedDateFormatter)}"
                )
                putExtra(Intent.EXTRA_TEXT, shareBody)
              }
              runCatching {
                context.startActivity(Intent.createChooser(sendIntent, "Share Tomorrow's Schedules"))
                onDismiss()
              }.onFailure {
                onNotifyError("Unable to open share sheet.")
              }
            },
            enabled = !isExporting,
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("rake_schedule_share_text_button")
          ) {
            Icon(
              imageVector = Icons.Default.Share,
              contentDescription = null,
              modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(text = stringResource(R.string.rake_schedule_share_text_button))
          }

          Button(
            onClick = {
              exportError = null
              isExporting = true
              scope.launch {
                try {
                  val pngFile = RakeScheduleExporter.createPngFile(context, sheetData)
                  val uri = RakeScheduleExporter.getShareUri(context, pngFile)
                  RakeScheduleExporter.launchImageShare(
                    context = context,
                    imageUri = uri,
                    captionText = sheetData.headingText,
                    chooserTitle = "Share Tomorrow's Schedules"
                  )
                  onDismiss()
                } catch (e: Exception) {
                  exportError = e.localizedMessage ?: "Failed to export schedule image."
                } finally {
                  isExporting = false
                }
              }
            },
            enabled = !isExporting,
            colors = ButtonDefaults.buttonColors(containerColor = RailwayCobalt),
            modifier = Modifier
              .weight(1.3f)
              .heightIn(min = 48.dp)
              .testTag("rake_schedule_share_image_button")
          ) {
            if (isExporting) {
              CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp)
              )
            } else {
              Icon(
                imageVector = Icons.Default.Image,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
              )
            }
            Spacer(Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.rake_schedule_share_image_button),
              fontWeight = FontWeight.Bold
            )
          }
        }
      }
    }
  }
}
