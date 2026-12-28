package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.StagedRakeScheduleDraft
import com.example.model.DailyRakeScheduleRecord
import com.example.model.DutyDraftStatus
import com.example.model.MaintenanceRoad
import com.example.model.OnlineDefectEngine
import com.example.model.OnlineDefectRecord
import com.example.model.RakeCategory
import com.example.model.RakeFormation
import com.example.model.RakeScheduleApprovalRequest
import com.example.model.RakeScheduleEngine
import com.example.model.RakeScheduleType
import com.example.model.RoadScheduleEntry
import com.example.model.ScheduleGranularity
import com.example.model.ScheduleTargetItem
import com.example.ui.theme.DepotTeal
import com.example.ui.theme.DepotTealContainer
import com.example.ui.theme.DepotTealOnContainer
import com.example.ui.theme.GlassPillBadge
import com.example.ui.theme.GlassSurfaceSoft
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
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.SignalOrangeContainer
import com.example.ui.theme.SignalOrangeOnContainer
import com.example.ui.theme.SignalRose
import com.example.ui.theme.SignalRoseContainer
import com.example.ui.theme.SignalRoseOnContainer
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val BoardDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val BoardDayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE")

internal fun rakeScheduleTypeColors(type: RakeScheduleType): Triple<Color, Color, Color> = when (type) {
  RakeScheduleType.TRIP -> Triple(
    DepotTealContainer.copy(alpha = 0.88f),
    DepotTealOnContainer,
    DepotTeal
  )
  RakeScheduleType.IA -> Triple(
    RailwayCobaltContainer.copy(alpha = 0.88f),
    RailwayCobaltOnContainer,
    RailwayCobalt
  )
  RakeScheduleType.IC -> Triple(
    SafetyAmberContainer.copy(alpha = 0.90f),
    SafetyAmberOnContainer,
    SafetyAmber
  )
  RakeScheduleType.IC2 -> Triple(
    SignalOrangeContainer.copy(alpha = 0.90f),
    SignalOrangeOnContainer,
    SignalOrange
  )
  RakeScheduleType.BRAKE_SCHEDULE,
  RakeScheduleType.POH -> Triple(
    SignalCrimsonContainer.copy(alpha = 0.88f),
    SignalCrimsonOnContainer,
    SignalCrimson
  )
  RakeScheduleType.APOH -> Triple(
    SignalIndigoContainer.copy(alpha = 0.90f),
    SignalIndigoOnContainer,
    SignalIndigo
  )
  RakeScheduleType.SPECIAL_ATTENTION -> Triple(
    SignalRoseContainer.copy(alpha = 0.90f),
    SignalRoseOnContainer,
    SignalRose
  )
  RakeScheduleType.WEEKLY -> Triple(
    RailwayCobaltContainer.copy(alpha = 0.88f),
    RailwayCobaltOnContainer,
    RailwayCobalt
  )
  RakeScheduleType.MONTHLY -> Triple(
    SignalEmeraldContainer.copy(alpha = 0.90f),
    SignalEmeraldOnContainer,
    SignalEmerald
  )
  RakeScheduleType.QUARTERLY -> Triple(
    SignalCrimsonContainer.copy(alpha = 0.90f),
    SignalCrimsonOnContainer,
    SignalCrimson
  )
  RakeScheduleType.NINTH_MONTHLY -> Triple(
    SignalIndigoContainer.copy(alpha = 0.90f),
    SignalIndigoOnContainer,
    SignalIndigo
  )
  RakeScheduleType.NONE -> Triple(
    GlassSurfaceSoft,
    RailwayCobalt,
    RailwayCobalt
  )
}

/**
 * Shared Dashboard card displaying today's saved shed maintenance schedule for all depot roles.
 * Tapping any scheduled rake opens its logged active online defects with checkboxes and
 * an "Added to Job Card" button to archive attended remarks under "Attended in Shed".
 */
@Composable
fun DashboardTodayScheduleCard(
  rakeSchedules: List<DailyRakeScheduleRecord>,
  rakes: List<RakeFormation>,
  onlineDefects: List<OnlineDefectRecord> = emptyList(),
  rakeDrafts: List<RakeScheduleApprovalRequest> = emptyList(),
  stagedRakeSchedulesByDate: Map<String, StagedRakeScheduleDraft> = emptyMap(),
  currentActorUid: String = "",
  date: LocalDate = LocalDate.now(),
  canEditSchedule: Boolean = false,
  canDraftSchedule: Boolean = false,
  canChangeRoadNumbers: Boolean = false,
  canArchiveDefectsToJobCard: Boolean = false,
  isBusy: Boolean = false,
  onArchiveDefectsToJobCard: (List<OnlineDefectRecord>, LocalDate, com.example.model.JobCardSection) -> Unit = { _, _, _ -> },
  onReassignScheduleRoads: ((LocalDate, Map<MaintenanceRoad, RoadScheduleEntry>) -> Unit)? = null,
  onOpenScheduleTab: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val docId = remember(date) { RakeScheduleEngine.documentId(date) }
  val savedRecord = remember(rakeSchedules, docId) {
    rakeSchedules.firstOrNull { it.id == docId || it.date == docId }
  }
  val rakesById = remember(rakes) { rakes.associateBy { it.id.trim() } }
  val savedRoads = remember(savedRecord) {
    buildMap<MaintenanceRoad, RoadScheduleEntry> {
      MaintenanceRoad.entries.forEach { road ->
        val entry = savedRecord?.roads?.get(road.name)
        if (entry != null && entry.rakeId.isNotBlank()) {
          put(road, entry)
        }
      }
    }
  }
  val pendingDraft = remember(rakeDrafts, docId, canDraftSchedule, canEditSchedule, currentActorUid) {
    if (!canDraftSchedule && !canEditSchedule) {
      null
    } else {
      val pendingForDate = rakeDrafts
        .filter {
          RakeScheduleEngine.normalizeIsoDate(it.scheduleDate) == docId &&
            it.statusEnum == DutyDraftStatus.PENDING
        }
        .sortedByDescending { (it.updatedAt ?: it.createdAt)?.seconds ?: 0L }
      if (canDraftSchedule && currentActorUid.isNotBlank()) {
        pendingForDate.firstOrNull { it.submittedByUid == currentActorUid } ?: pendingForDate.firstOrNull()
      } else {
        pendingForDate.firstOrNull()
      }
    }
  }
  val pendingDraftRoads = remember(pendingDraft) {
    buildMap<MaintenanceRoad, RoadScheduleEntry> {
      MaintenanceRoad.entries.forEach { road ->
        val entry = pendingDraft?.roads?.get(road.name)
        if (entry != null && entry.rakeId.isNotBlank()) {
          put(road, entry)
        }
      }
    }
  }
  val stagedDraft = remember(stagedRakeSchedulesByDate, docId, canDraftSchedule) {
    if (!canDraftSchedule) null
    else stagedRakeSchedulesByDate[docId]?.takeIf { it.assignedRoadCount > 0 }
  }
  val stagedDraftRoads = remember(stagedDraft) {
    buildMap<MaintenanceRoad, RoadScheduleEntry> {
      MaintenanceRoad.entries.forEach { road ->
        val entry = stagedDraft?.roads?.get(road.name)
        if (entry != null && entry.rakeId.isNotBlank()) {
          put(road, entry)
        }
      }
    }
  }
  val updatedFooter = remember(savedRecord?.updatedAt, savedRecord?.updatedByName, pendingDraft, stagedDraft) {
    val rec = savedRecord ?: return@remember null
    val ts = rec.updatedAt?.toDate()?.let {
      SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(it)
    }
    val by = rec.updatedByName.ifBlank { "Depot Control" }
    val base = if (ts != null) "Saved by $by · $ts" else "Saved by $by"
    when {
      pendingDraft != null -> "$base · Pending draft awaiting approval"
      stagedDraft != null -> "$base · Local draft staged"
      else -> base
    }
  }
  val pendingDraftFooter = remember(pendingDraft?.updatedAt, pendingDraft?.createdAt, pendingDraft?.submittedByName) {
    val draft = pendingDraft ?: return@remember null
    val ts = (draft.updatedAt ?: draft.createdAt)?.toDate()?.let {
      SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(it)
    }
    val by = draft.submittedByName.ifBlank { "Storemate" }
    if (ts != null) "PENDING APPROVAL · Sent by $by · $ts" else "PENDING APPROVAL · Sent by $by"
  }

  var inspectingRakeTarget by remember { mutableStateOf<ScheduledRakeDialogTarget?>(null) }
  var showChangeRoadsDialog by remember { mutableStateOf(false) }

  if (savedRoads.isNotEmpty()) {
    TodayScheduleWhiteboardCard(
      date = date,
      roads = savedRoads,
      rakesById = rakesById,
      dayRemarks = savedRecord?.remarks.orEmpty(),
      onlineDefects = onlineDefects,
      onClickScheduledRake = { target -> inspectingRakeTarget = target },
      footerUpdatedText = updatedFooter,
      secondaryActionLabel = if (canChangeRoadNumbers && onReassignScheduleRoads != null) {
        "Change Roads"
      } else {
        null
      },
      onSecondaryActionClick = if (canChangeRoadNumbers && onReassignScheduleRoads != null) {
        { showChangeRoadsDialog = true }
      } else {
        null
      },
      actionLabel = when {
        onOpenScheduleTab == null -> null
        canEditSchedule && pendingDraft != null -> "Review Draft"
        canEditSchedule -> "Edit Schedule"
        canDraftSchedule && (pendingDraft != null || stagedDraft != null) -> "Update Draft"
        canDraftSchedule -> "Draft Schedule"
        else -> "Open Schedule"
      },
      onActionClick = onOpenScheduleTab,
      modifier = modifier.testTag("dashboard_today_schedule_card")
    )
  } else if (pendingDraftRoads.isNotEmpty()) {
    TodayScheduleWhiteboardCard(
      date = date,
      roads = pendingDraftRoads,
      rakesById = rakesById,
      dayRemarks = pendingDraft?.remarks.orEmpty(),
      onlineDefects = onlineDefects,
      onClickScheduledRake = { target -> inspectingRakeTarget = target },
      footerUpdatedText = pendingDraftFooter,
      secondaryActionLabel = null,
      onSecondaryActionClick = null,
      actionLabel = when {
        onOpenScheduleTab == null -> null
        canEditSchedule -> "Review Draft"
        else -> "Update Draft"
      },
      onActionClick = onOpenScheduleTab,
      modifier = modifier.testTag("dashboard_today_schedule_pending_draft_card")
    )
  } else if (stagedDraftRoads.isNotEmpty()) {
    TodayScheduleWhiteboardCard(
      date = date,
      roads = stagedDraftRoads,
      rakesById = rakesById,
      dayRemarks = stagedDraft?.remarks.orEmpty(),
      onlineDefects = onlineDefects,
      onClickScheduledRake = { target -> inspectingRakeTarget = target },
      footerUpdatedText = "LOCAL DRAFT STAGED · Open Rake Manager to Send for Approval",
      secondaryActionLabel = null,
      onSecondaryActionClick = null,
      actionLabel = if (onOpenScheduleTab != null) "Send for Approval" else null,
      onActionClick = onOpenScheduleTab,
      modifier = modifier.testTag("dashboard_today_schedule_staged_draft_card")
    )
  } else {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = MaterialTheme.colorScheme.surfaceContainerLowest,
      border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.40f)),
      tonalElevation = 1.dp,
      modifier = modifier
        .fillMaxWidth()
        .testTag("dashboard_today_schedule_empty_card")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        WhiteboardHeaderBar(date = date, subtitle = "Shed Maintenance Board")
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          val emptyDateLabel = remember(date) {
            val today = LocalDate.now()
            when (date) {
              today -> "today"
              today.plusDays(1) -> "tomorrow"
              today.minusDays(1) -> "yesterday"
              else -> date.format(BoardDateFormatter)
            }
          }
          Text(
            text = "No rake schedule saved for $emptyDateLabel yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
          )
          if (onOpenScheduleTab != null) {
            TextButton(
              onClick = onOpenScheduleTab,
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("dashboard_today_schedule_open_btn")
            ) {
              Text(
                text = when {
                  canEditSchedule -> "Set Schedule"
                  canDraftSchedule -> "Draft Schedule"
                  else -> "View Rakes"
                },
                fontWeight = FontWeight.Bold
              )
            }
          }
        }
      }
    }
  }

  inspectingRakeTarget?.let { target ->
    ScheduledRakeDefectsDialog(
      target = target,
      scheduleDate = date,
      allDefects = onlineDefects,
      canArchiveToJobCard = canArchiveDefectsToJobCard,
      isBusy = isBusy,
      onArchiveSelectedToJobCard = onArchiveDefectsToJobCard,
      onDismiss = { inspectingRakeTarget = null }
    )
  }

  if (showChangeRoadsDialog && canChangeRoadNumbers && onReassignScheduleRoads != null && savedRoads.isNotEmpty()) {
    ChangeScheduleRoadsDialog(
      date = date,
      initialRoads = savedRoads,
      rakesById = rakesById,
      isBusy = isBusy,
      onSaveRoads = { updatedRoads ->
        onReassignScheduleRoads(date, updatedRoads)
        showChangeRoadsDialog = false
      },
      onDismiss = { showChangeRoadsDialog = false }
    )
  }
}

@Composable
private fun WhiteboardHeaderBar(
  date: LocalDate,
  subtitle: String
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Box(modifier = Modifier.weight(1f)) {
        Column(
          modifier = Modifier.width(IntrinsicSize.Max),
          verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
          val scheduleHeading = remember(date) {
            val today = LocalDate.now()
            when (date) {
              today -> "TODAY'S SCHEDULE"
              today.plusDays(1) -> "TOMORROW'S SCHEDULE"
              today.minusDays(1) -> "YESTERDAY'S SCHEDULE"
              else -> "RAKE SCHEDULE"
            }
          }
          Text(
            text = scheduleHeading,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Black,
            color = SignalCrimson,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
          )
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(2.5.dp)
              .background(SignalCrimson, RoundedCornerShape(999.dp))
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
          horizontalAlignment = Alignment.End
        ) {
          Text(
            text = date.format(BoardDateFormatter),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
          )
          Text(
            text = date.format(BoardDayFormatter),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
          )
        }
      }
    }

    if (subtitle.isNotBlank()) {
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TodayScheduleWhiteboardCard(
  date: LocalDate,
  roads: Map<MaintenanceRoad, RoadScheduleEntry>,
  rakesById: Map<String, RakeFormation>,
  dayRemarks: String,
  onlineDefects: List<OnlineDefectRecord> = emptyList(),
  onClickScheduledRake: ((ScheduledRakeDialogTarget) -> Unit)? = null,
  footerUpdatedText: String? = null,
  secondaryActionLabel: String? = null,
  onSecondaryActionClick: (() -> Unit)? = null,
  actionLabel: String? = null,
  onActionClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val assignedRoads = remember(roads) {
    MaintenanceRoad.orderedForDisplay(roads).filter { road ->
      roads[road]?.rakeId?.isNotBlank() == true
    }
  }
  val openRoads = remember(roads) {
    MaintenanceRoad.primaryRoads.filter { road ->
      roads[road]?.rakeId.isNullOrBlank()
    }
  }

  Surface(
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    tonalElevation = 1.dp,
    modifier = modifier
      .fillMaxWidth()
      .testTag("rake_schedule_whiteboard_card")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      // Whiteboard Top Bar: "TODAY'S SCHEDULE" (red underlined) + Compact Date/Day Pill
      WhiteboardHeaderBar(
        date = date,
        subtitle = if (onClickScheduledRake != null) {
          "Tap any rake below to view online defects & add to Job Card"
        } else {
          "Shed Maintenance Board"
        }
      )

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))

      assignedRoads.forEachIndexed { roadIndex, road ->
        val entry = roads[road] ?: return@forEachIndexed
        val liveRake = rakesById[entry.rakeId.trim()]
        val rakeName = liveRake?.rakeName?.takeIf { it.isNotBlank() } ?: entry.rakeName
        val category = liveRake?.categoryEnum ?: entry.categoryEnum
        val granularity = RakeScheduleEngine.granularityFor(category)
        val coachCount = liveRake?.carCount ?: entry.coachCount.toInt()

        val targets = remember(liveRake, entry) {
          if (liveRake != null) {
            RakeScheduleEngine.buildTargets(liveRake)
          } else {
            val keys = (entry.itemLabels.keys + entry.itemSchedules.keys).distinct()
            keys.map { key ->
              val lbl = entry.itemLabels[key]?.ifBlank { key } ?: key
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

        val roadBoardTag = when (category) {
          RakeCategory.VANDE_BHARAT -> "VB"
          RakeCategory.MEMU_3PHASE_12CAR -> "MEMU"
          RakeCategory.MEMU_BHEL -> "BHEL"
          RakeCategory.EMU_3PHASE_12CAR -> "3-Ph EMU"
          RakeCategory.EMU_CONV_9CAR -> "Conv EMU"
          RakeCategory.SPARE_UNIT -> "Spare"
        }

        val activeDefectCount = remember(onlineDefects, entry.rakeId, rakeName, onClickScheduledRake) {
          if (onClickScheduledRake == null) 0
          else OnlineDefectEngine.activeDefectsForRake(
            defects = onlineDefects,
            rakeId = entry.rakeId,
            rakeName = rakeName
          ).size
        }

        val isInteractive = onClickScheduledRake != null

        val roadDisplayShort = entry.displayShortLabel(road)

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = if (isInteractive) {
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f)
          } else {
            Color.Transparent
          },
          border = if (isInteractive) {
            BorderStroke(
              width = 1.dp,
              color = if (activeDefectCount > 0) {
                SignalCrimson.copy(alpha = 0.35f)
              } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
              }
            )
          } else {
            null
          },
          modifier = Modifier
            .fillMaxWidth()
            .then(
              if (isInteractive) {
                Modifier
                  .clip(RoundedCornerShape(14.dp))
                  .clickable {
                    onClickScheduledRake(
                      ScheduledRakeDialogTarget(
                        road = road,
                        rakeId = entry.rakeId.trim(),
                        rakeName = rakeName,
                        categoryShortLabel = roadBoardTag,
                        roadDisplayShortLabel = roadDisplayShort,
                        category = category
                      )
                    )
                  }
              } else {
                Modifier
              }
            )
            .testTag("rake_schedule_board_${road.name.lowercase()}")
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = if (isInteractive) 10.dp else 0.dp, vertical = if (isInteractive) 10.dp else 2.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            // Line 1: Road & Type badge on left, Active Defects / Granularity badge on right
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = SignalCrimsonContainer.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.55f))
              ) {
                Text(
                  text = "$roadDisplayShort / $roadBoardTag →",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.ExtraBold,
                  color = SignalCrimsonOnContainer,
                  maxLines = 1,
                  softWrap = false,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
              }

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
              ) {
                if (isInteractive) {
                  GlassPillBadge(
                    text = if (activeDefectCount == 1) "1 DEFECT" else "$activeDefectCount DEFECTS",
                    tintColor = if (activeDefectCount > 0) {
                      SignalCrimsonContainer.copy(alpha = 0.88f)
                    } else {
                      SignalEmeraldContainer.copy(alpha = 0.72f)
                    },
                    textColor = if (activeDefectCount > 0) {
                      SignalCrimsonOnContainer
                    } else {
                      SignalEmeraldOnContainer
                    },
                    borderColor = if (activeDefectCount > 0) SignalCrimson else SignalEmerald,
                    modifier = Modifier.testTag("rake_schedule_board_defects_badge_${road.name.lowercase()}")
                  )
                  Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Open rake defects",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                  )
                } else {
                  GlassPillBadge(
                    text = granularity.shortLabel.uppercase(),
                    tintColor = if (granularity == ScheduleGranularity.COACH_WISE) {
                      SafetyAmberContainer.copy(alpha = 0.75f)
                    } else {
                      RailwayCobaltContainer.copy(alpha = 0.65f)
                    },
                    textColor = if (granularity == ScheduleGranularity.COACH_WISE) {
                      SafetyAmberOnContainer
                    } else {
                      RailwayCobaltOnContainer
                    },
                    borderColor = if (granularity == ScheduleGranularity.COACH_WISE) SafetyAmber else RailwayCobalt
                  )
                }
              }
            }

            // Line 2: Complete Rake Name + Car Count + Granularity + Direction (never squeezed)
            val resolvedDir = remember(entry.startEnd, entry.finishEnd, liveRake?.startEnd, liveRake?.finishEnd) {
              entry.directionLabel.ifBlank { liveRake?.directionLabel.orEmpty() }
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Text(
                text = rakeName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
              )
              Text(
                text = "· $coachCount-Car · ${granularity.shortLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
              )
              if (resolvedDir.isNotBlank()) {
                GlassPillBadge(
                  text = resolvedDir,
                  tintColor = DepotTealContainer.copy(alpha = 0.72f),
                  textColor = DepotTealOnContainer,
                  borderColor = DepotTeal
                )
              }
            }

            // Line 3: Whiteboard Coach-Chain Units / Coaches with Underline + Centered Schedule Below
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              targets.forEachIndexed { idx, target ->
                val schedType = RakeScheduleType.fromRaw(entry.itemSchedules[target.key])
                WhiteboardTargetBlock(
                  expression = target.boardExpression,
                  scheduleType = schedType
                )
                if (idx < targets.lastIndex) {
                  Text(
                    text = "+",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 1.dp)
                  )
                }
              }
            }

            if (entry.remarks.isNotBlank()) {
              Text(
                text = "Note: ${entry.remarks.trim()}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }

        if (!isInteractive && roadIndex < assignedRoads.lastIndex) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
      }

      if (openRoads.isNotEmpty() || dayRemarks.isNotBlank() || !footerUpdatedText.isNullOrBlank() ||
        (secondaryActionLabel != null && onSecondaryActionClick != null) ||
        (actionLabel != null && onActionClick != null)
      ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          if (openRoads.isNotEmpty()) {
            Text(
              text = "Open Roads: ${openRoads.joinToString(", ") { "${it.shortLabel} (${it.label})" }}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          if (dayRemarks.isNotBlank()) {
            Text(
              text = "Remarks: ${dayRemarks.trim()}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.onSurface
            )
          }
          if (!footerUpdatedText.isNullOrBlank()) {
            Text(
              text = footerUpdatedText,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          if ((secondaryActionLabel != null && onSecondaryActionClick != null) ||
            (actionLabel != null && onActionClick != null)
          ) {
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              if (secondaryActionLabel != null && onSecondaryActionClick != null) {
                OutlinedButton(
                  onClick = onSecondaryActionClick,
                  shape = RoundedCornerShape(12.dp),
                  border = BorderStroke(1.dp, DepotTeal.copy(alpha = 0.65f)),
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("dashboard_today_schedule_change_roads_btn")
                ) {
                  Icon(
                    imageVector = Icons.Default.SwapHoriz,
                    contentDescription = null,
                    tint = DepotTeal,
                    modifier = Modifier.size(18.dp)
                  )
                  Text(
                    text = " $secondaryActionLabel",
                    fontWeight = FontWeight.Bold,
                    color = DepotTeal
                  )
                }
              }
              if (actionLabel != null && onActionClick != null) {
                TextButton(
                  onClick = onActionClick,
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("dashboard_today_schedule_action_btn")
                ) {
                  Text(text = actionLabel, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun WhiteboardTargetBlock(
  expression: String,
  scheduleType: RakeScheduleType
) {
  val (_, inkColor, borderColor) = rakeScheduleTypeColors(scheduleType)
  val isAssigned = scheduleType != RakeScheduleType.NONE

  Column(
    modifier = Modifier.width(IntrinsicSize.Max),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp)
  ) {
    Text(
      text = expression,
      style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSurface,
      textAlign = TextAlign.Center,
      maxLines = 1,
      softWrap = false
    )
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(1.5.dp)
        .background(
          color = if (isAssigned) borderColor else MaterialTheme.colorScheme.outlineVariant,
          shape = RoundedCornerShape(999.dp)
        )
    )
    Text(
      text = scheduleType.boardLabel,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = if (isAssigned) FontWeight.ExtraBold else FontWeight.Medium,
      color = if (isAssigned) inkColor else MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      maxLines = 1,
      softWrap = false
    )
  }
}
