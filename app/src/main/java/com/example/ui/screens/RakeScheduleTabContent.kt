package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Train
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.domain.RakeFormationEngine
import com.example.model.CoachRole
import com.example.model.DailyRakeScheduleRecord
import com.example.model.MaintenanceRoad
import com.example.model.RakeCategory
import com.example.model.RakeCoach
import com.example.model.RakeFormation
import com.example.model.RakeScheduleEngine
import com.example.model.RakeScheduleType
import com.example.model.RoadScheduleEntry
import com.example.model.ScheduleGranularity
import com.example.model.ScheduleTargetItem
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
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val RakeSchedDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy")
private val RakeSchedDayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RakeScheduleTabContent(
  rakes: List<RakeFormation>,
  rakeSchedules: List<DailyRakeScheduleRecord>,
  canEdit: Boolean,
  isBusy: Boolean,
  onSaveSchedule: (LocalDate, Map<MaintenanceRoad, RoadScheduleEntry>, String) -> Unit,
  onNotifyMessage: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val today = remember { LocalDate.now() }
  var activeDateIso by rememberSaveable { mutableStateOf(today.toString()) }
  val activeDate = remember(activeDateIso) {
    runCatching { LocalDate.parse(activeDateIso) }.getOrDefault(today)
  }

  val activeDocId = remember(activeDate) { RakeScheduleEngine.documentId(activeDate) }
  val savedRecord = remember(rakeSchedules, activeDocId) {
    rakeSchedules.firstOrNull { it.id == activeDocId || it.date == activeDocId }
  }
  val rakesById = remember(rakes) { rakes.associateBy { it.id.trim() } }

  var draftRoads by remember { mutableStateOf<Map<MaintenanceRoad, RoadScheduleEntry>>(emptyMap()) }
  var draftRemarks by remember { mutableStateOf("") }
  var pickingRoad by remember { mutableStateOf<MaintenanceRoad?>(null) }
  var showClearConfirm by remember { mutableStateOf(false) }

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

  LaunchedEffect(activeDocId, savedRecord?.updatedAt?.seconds, savedRoadsMap, savedRecord?.remarks) {
    draftRoads = savedRoadsMap
    draftRemarks = savedRecord?.remarks.orEmpty()
  }

  val hasUnsavedChanges = remember(draftRoads, draftRemarks, savedRoadsMap, savedRecord) {
    val savedRem = savedRecord?.remarks.orEmpty()
    if (draftRemarks.trim() != savedRem.trim()) return@remember true
    MaintenanceRoad.entries.any { road ->
      val d = draftRoads[road]
      val s = savedRoadsMap[road]
      d?.rakeId != s?.rakeId ||
        d?.itemSchedules != s?.itemSchedules ||
        d?.remarks?.trim().orEmpty() != s?.remarks?.trim().orEmpty()
    }
  }

  val occupiedRoadsCount = remember(draftRoads) {
    MaintenanceRoad.entries.count { draftRoads[it]?.rakeId?.isNotBlank() == true }
  }
  val totalCoachesOnRoads = remember(draftRoads, rakesById) {
    MaintenanceRoad.entries.sumOf { road ->
      val entry = draftRoads[road] ?: return@sumOf 0
      if (entry.rakeId.isBlank()) 0
      else rakesById[entry.rakeId.trim()]?.carCount ?: entry.coachCount.toInt()
    }
  }
  val totalScheduledItems = remember(draftRoads) {
    draftRoads.values.sumOf { it.scheduledItemCount }
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .widthIn(max = 760.dp)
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
                modifier = Modifier.weight(1f)
              ) {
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

          // KPI Badges
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            GlassPillBadge(
              text = "$occupiedRoadsCount / 3 ROADS",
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
            if (!canEdit) {
              GlassPillBadge(
                text = stringResource(R.string.rake_read_only_badge).uppercase(),
                tintColor = SafetyAmberContainer.copy(alpha = 0.85f),
                textColor = SafetyAmberOnContainer,
                borderColor = SafetyAmber
              )
            } else if (hasUnsavedChanges) {
              GlassPillBadge(
                text = "UNSAVED CHANGES",
                tintColor = SafetyAmberContainer.copy(alpha = 0.90f),
                textColor = SafetyAmberOnContainer,
                borderColor = SafetyAmber
              )
            }
          }

          // Action Row
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            if (canEdit) {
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
            }

            OutlinedButton(
              onClick = {
                val shareText = RakeScheduleEngine.formatShareText(
                  date = activeDate,
                  roads = draftRoads,
                  allRakes = rakes,
                  dayRemarks = draftRemarks
                )
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_SUBJECT, "Today's Rake Maintenance Schedule — ${activeDate.format(RakeSchedDateFormatter)}")
                  putExtra(Intent.EXTRA_TEXT, shareText)
                }
                runCatching {
                  context.startActivity(Intent.createChooser(sendIntent, "Share Today's Rake Schedule"))
                }.onFailure {
                  onNotifyMessage("Unable to open share sheet.")
                }
              },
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

            if (canEdit && (draftRoads.isNotEmpty() || draftRemarks.isNotBlank())) {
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

    // Live Depot Whiteboard Preview (mirrors physical shed "TODAY'S SCHEDULE" board)
    if (occupiedRoadsCount > 0) {
      item(key = "rake_schedule_whiteboard") {
        TodayScheduleWhiteboardCard(
          date = activeDate,
          roads = draftRoads,
          rakesById = rakesById,
          dayRemarks = draftRemarks
        )
      }
    }

    // Three Road Cards (Road 1, Road 2, Road 3 — Complete Rakes on 12-Coach Standard Shed Pits)
    MaintenanceRoad.entries.forEach { road ->
      item(key = "maintenance_road_${road.name}") {
        val entry = draftRoads[road]
        val liveRake = entry?.rakeId?.trim()?.let { rakesById[it] }
        MaintenanceRoadCard(
          road = road,
          entry = entry,
          liveRake = liveRake,
          canEdit = canEdit,
          isBusy = isBusy,
          onOpenRakePicker = { pickingRoad = road },
          onClearRoad = {
            draftRoads = draftRoads - road
          },
          onSetItemSchedule = { targetKey, selectedType ->
            val current = draftRoads[road] ?: return@MaintenanceRoadCard
            val updatedSchedules = current.itemSchedules.toMutableMap()
            if (selectedType == RakeScheduleType.NONE) {
              updatedSchedules.remove(targetKey)
            } else {
              updatedSchedules[targetKey] = selectedType.name
            }
            draftRoads = draftRoads + (road to current.copy(itemSchedules = updatedSchedules))
          },
          onApplyAll = { targetKeys, scheduleType ->
            val current = draftRoads[road] ?: return@MaintenanceRoadCard
            val updatedSchedules = if (scheduleType == RakeScheduleType.NONE) {
              emptyMap()
            } else {
              targetKeys.associateWith { scheduleType.name }
            }
            draftRoads = draftRoads + (road to current.copy(itemSchedules = updatedSchedules))
          },
          onRoadRemarksChange = { newNote ->
            val current = draftRoads[road] ?: return@MaintenanceRoadCard
            draftRoads = draftRoads + (road to current.copy(remarks = newNote.take(200)))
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
          if (canEdit) {
            OutlinedTextField(
              value = draftRemarks,
              onValueChange = { draftRemarks = it.take(300) },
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
              text = draftRemarks.ifBlank { "No depot schedule remarks recorded." },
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

  // Searchable Rake Picker Modal for the tapped Road
  pickingRoad?.let { road ->
    val availableRakes = remember(road, rakes, draftRoads) {
      RakeScheduleEngine.availableRakesForRoad(road, rakes, draftRoads)
    }
    val currentlySelectedId = draftRoads[road]?.rakeId?.trim().orEmpty()
    RoadRakePickerDialog(
      road = road,
      availableRakes = availableRakes,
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
        val newEntry = RakeScheduleEngine.createEntryForRake(
          road = road,
          rake = chosenRake,
          existingSchedules = preservedSchedules,
          remarks = preservedRemarks
        )
        draftRoads = draftRoads + (road to newEntry)
        pickingRoad = null
      },
      onClearSelection = {
        draftRoads = draftRoads - road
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
          text = "This clears Road 1, Road 2, and Road 3 selections from your current draft. Tap Save Schedule afterwards to update the shared depot board.",
          style = MaterialTheme.typography.bodyMedium
        )
      },
      confirmButton = {
        Button(
          onClick = {
            draftRoads = emptyMap()
            draftRemarks = ""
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MaintenanceRoadCard(
  road: MaintenanceRoad,
  entry: RoadScheduleEntry?,
  liveRake: RakeFormation?,
  canEdit: Boolean,
  isBusy: Boolean,
  onOpenRakePicker: () -> Unit,
  onClearRoad: () -> Unit,
  onSetItemSchedule: (String, RakeScheduleType) -> Unit,
  onApplyAll: (List<String>, RakeScheduleType) -> Unit,
  onRoadRemarksChange: (String) -> Unit
) {
  val (roadAccent, roadTint, roadInk) = when (road) {
    MaintenanceRoad.ROAD_1 -> Triple(RailwayCobalt, RailwayCobaltContainer.copy(alpha = 0.78f), RailwayCobaltOnContainer)
    MaintenanceRoad.ROAD_2 -> Triple(DepotTeal, DepotTealContainer.copy(alpha = 0.78f), DepotTealOnContainer)
    MaintenanceRoad.ROAD_3 -> Triple(SignalEmerald, SignalEmeraldContainer.copy(alpha = 0.82f), SignalEmeraldOnContainer)
  }

  val isAssigned = entry != null && entry.rakeId.isNotBlank()
  val displayRakeName = liveRake?.rakeName?.takeIf { it.isNotBlank() } ?: entry?.rakeName.orEmpty()
  val category = liveRake?.categoryEnum ?: entry?.categoryEnum ?: RakeCategory.EMU_3PHASE_12CAR
  val granularity = RakeScheduleEngine.granularityFor(category)
  val coachCount = if (!isAssigned) 0 else (liveRake?.carCount ?: entry?.coachCount?.toInt() ?: 0)
  val capacityFraction = (coachCount.toFloat() / road.standardPitCoaches.toFloat()).coerceIn(0f, 1f)
  val scheduleOptions = remember(category) { RakeScheduleEngine.scheduleOptionsFor(category) }

  val targets: List<ScheduleTargetItem> = remember(liveRake, entry, isAssigned) {
    if (!isAssigned) {
      emptyList()
    } else if (liveRake != null) {
      RakeScheduleEngine.buildTargets(liveRake)
    } else {
      val keys = (entry!!.itemLabels.keys + entry.itemSchedules.keys).distinct()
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
            text = road.label.uppercase(),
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
        if (isAssigned) {
          val scheduledCount = entry!!.scheduledItemCount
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
              text = if (isAssigned) displayRakeName else stringResource(R.string.rake_schedule_select_rake_placeholder, road.label),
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
                  contentDescription = stringResource(R.string.rake_schedule_clear_road_cd, road.label),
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
            val currentType = RakeScheduleType.fromRaw(entry!!.itemSchedules[target.key])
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
        if (canEdit) {
          OutlinedTextField(
            value = entry!!.remarks,
            onValueChange = onRoadRemarksChange,
            label = { Text("${road.label} Note (Optional)") },
            placeholder = { Text("e.g. Pit inspection, wheel turning, pantograph check") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("rake_schedule_road_remarks_${road.name.lowercase()}")
          )
        } else if (entry!!.remarks.isNotBlank()) {
          Text(
            text = "${road.label} Note: ${entry.remarks}",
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
                      .padding(horizontal = 8.dp, vertical = 10.dp),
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
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                      color = if (isSelected) ink else MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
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
  availableRakes: List<RakeFormation>,
  selectedRakeId: String,
  onSelectRake: (RakeFormation) -> Unit,
  onClearSelection: () -> Unit,
  onDismiss: () -> Unit
) {
  var query by remember { mutableStateOf("") }
  val filtered = remember(availableRakes, query) {
    if (query.isBlank()) availableRakes
    else availableRakes.filter { RakeFormationEngine.matchesQuery(it, query) }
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
              text = "Select Rake for ${road.label}",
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
              text = "No eligible complete rakes available.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            items(filtered, key = { it.id }) { rake ->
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
                }
              }
            }
          }
        }
      }
    }
  }
}
