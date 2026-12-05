package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Train
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.MaintenanceRoad
import com.example.model.RakeFormation
import com.example.model.RakeScheduleEngine
import com.example.model.RoadScheduleEntry
import com.example.ui.theme.DepotTeal
import com.example.ui.theme.DepotTealContainer
import com.example.ui.theme.DepotTealOnContainer
import com.example.ui.theme.GlassIconOrb
import com.example.ui.theme.GlassPillBadge
import com.example.ui.theme.GlassPopupSurface
import com.example.ui.theme.GlassSurfaceSoft
import com.example.ui.theme.RailwayCobalt
import com.example.ui.theme.RailwayCobaltContainer
import com.example.ui.theme.RailwayCobaltOnContainer
import com.example.ui.theme.SafetyAmber
import com.example.ui.theme.SafetyAmberContainer
import com.example.ui.theme.SafetyAmberOnContainer
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldContainer
import com.example.ui.theme.SignalEmeraldOnContainer
import com.example.ui.theme.SignalIndigo
import com.example.ui.theme.SignalIndigoContainer
import com.example.ui.theme.SignalIndigoOnContainer
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val ChangeRoadsDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy · EEEE")

/**
 * Dedicated modal dialog for ShiftIncharge, SSE, and Admin to quickly change or swap
 * road numbers (Road 1 / Road 2 / Road 3) of scheduled rakes when morning pit placement
 * differs from the previous day's schedule plan.
 */
@Composable
internal fun ChangeScheduleRoadsDialog(
  date: LocalDate,
  initialRoads: Map<MaintenanceRoad, RoadScheduleEntry>,
  rakesById: Map<String, RakeFormation>,
  isBusy: Boolean,
  onSaveRoads: (Map<MaintenanceRoad, RoadScheduleEntry>) -> Unit,
  onDismiss: () -> Unit
) {
  val originalRoadByRakeId = remember(initialRoads) {
    buildMap<String, MaintenanceRoad> {
      MaintenanceRoad.entries.forEach { road ->
        val id = initialRoads[road]?.rakeId?.trim().orEmpty()
        if (id.isNotBlank()) put(id, road)
      }
    }
  }

  val originalRoadLabelByRakeId = remember(initialRoads) {
    buildMap<String, String> {
      MaintenanceRoad.entries.forEach { road ->
        val entry = initialRoads[road]
        val id = entry?.rakeId?.trim().orEmpty()
        if (id.isNotBlank() && entry != null) put(id, entry.displayShortLabel(road))
      }
    }
  }

  var workingRoads by remember(initialRoads) { mutableStateOf(initialRoads) }

  val hasChanges = remember(workingRoads, initialRoads) {
    MaintenanceRoad.entries.any { road ->
      val w = workingRoads[road]
      val i = initialRoads[road]
      w?.rakeId?.trim().orEmpty() != i?.rakeId?.trim().orEmpty() ||
        w?.extensionOf?.trim().orEmpty() != i?.extensionOf?.trim().orEmpty()
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(26.dp),
      color = GlassPopupSurface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
      tonalElevation = 6.dp,
      modifier = Modifier
        .fillMaxWidth(0.94f)
        .testTag("change_roads_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          GlassIconOrb(
            shape = RoundedCornerShape(14.dp),
            tintColor = DepotTeal.copy(alpha = 0.16f),
            modifier = Modifier.size(44.dp)
          ) {
            Icon(
              imageVector = Icons.Default.SwapHoriz,
              contentDescription = null,
              tint = DepotTeal
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.rake_schedule_change_roads_title),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold
            )
            Text(
              text = date.format(ChangeRoadsDateFormatter),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .size(48.dp)
              .testTag("change_roads_close_btn")
          ) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = "Close change road numbers dialog"
            )
          }
        }

        Text(
          text = stringResource(R.string.rake_schedule_change_roads_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

        // Road Slots List
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          MaintenanceRoad.entries.forEach { road ->
            val (roadAccent, roadTint, roadInk) = roadPalette(road)
            val entry = workingRoads[road]?.takeIf { it.rakeId.isNotBlank() }
            val liveRake = entry?.rakeId?.trim()?.let { rakesById[it] }
            val rakeName = liveRake?.rakeName?.takeIf { it.isNotBlank() } ?: entry?.rakeName.orEmpty()
            val category = liveRake?.categoryEnum ?: entry?.categoryEnum
            val coachCount = liveRake?.carCount ?: entry?.coachCount?.toInt() ?: 0
            val originalRoad = entry?.rakeId?.trim()?.let { originalRoadByRakeId[it] }
            val originalRoadLabel = entry?.rakeId?.trim()?.let { originalRoadLabelByRakeId[it] }
            val movedFromAnotherRoad = originalRoad != null && originalRoad != road
            val rowBadgeText = when {
              entry != null -> entry.displayLabel(road).uppercase()
              road.isExtension -> "ROAD EXTENSION"
              else -> road.label.uppercase()
            }

            Surface(
              shape = RoundedCornerShape(16.dp),
              color = if (entry != null) GlassSurfaceSoft else MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.45f),
              border = BorderStroke(
                width = if (movedFromAnotherRoad) 1.5.dp else 1.dp,
                color = when {
                  movedFromAnotherRoad -> SafetyAmber.copy(alpha = 0.75f)
                  entry != null -> roadAccent.copy(alpha = 0.50f)
                  else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                }
              ),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("change_roads_row_${road.name.lowercase()}")
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  GlassPillBadge(
                    text = rowBadgeText,
                    tintColor = roadTint,
                    textColor = roadInk,
                    borderColor = roadAccent
                  )
                  if (movedFromAnotherRoad) {
                    GlassPillBadge(
                      text = "FROM ${originalRoadLabel ?: originalRoad.shortLabel}",
                      tintColor = SafetyAmberContainer.copy(alpha = 0.90f),
                      textColor = SafetyAmberOnContainer,
                      borderColor = SafetyAmber
                    )
                  }
                  Spacer(modifier = Modifier.weight(1f))
                  if (entry != null) {
                    Text(
                      text = "${entry.scheduledItemCount} sch.",
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = roadInk
                    )
                  }
                }

                if (entry != null) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Default.Train,
                      contentDescription = null,
                      tint = roadAccent,
                      modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = rakeName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                      if (category != null) {
                        Text(
                          text = "${category.shortLabel} · $coachCount-Car",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis
                        )
                      }
                    }
                  }

                  if (road.isExtension) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                      Text(
                        text = stringResource(R.string.rake_schedule_extension_of_label),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                      )
                      MaintenanceRoad.primaryRoads.forEach { parent ->
                        val isParentSelected = entry.extensionOfRoad == parent
                        val (pAccent, pTint, pInk) = roadPalette(parent)
                        Surface(
                          shape = RoundedCornerShape(9.dp),
                          color = if (isParentSelected) pAccent else pTint.copy(alpha = 0.40f),
                          border = BorderStroke(
                            width = if (isParentSelected) 1.5.dp else 1.dp,
                            color = if (isParentSelected) pAccent else pAccent.copy(alpha = 0.45f)
                          ),
                          modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable(enabled = !isBusy) {
                              workingRoads = workingRoads + (road to entry.copy(extensionOf = parent.name))
                            }
                            .testTag("change_roads_ext_parent_${parent.name.lowercase()}")
                        ) {
                          Box(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                          ) {
                            Text(
                              text = "${parent.shortLabel} Ext",
                              style = MaterialTheme.typography.labelSmall,
                              fontWeight = FontWeight.ExtraBold,
                              color = if (isParentSelected) Color.White else pInk,
                              maxLines = 1,
                              softWrap = false
                            )
                          }
                        }
                      }
                    }
                  }

                  // Quick R1 / R2 / R3 / Ext segmented switcher
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    MaintenanceRoad.entries.forEach { targetRoad ->
                      val isCurrent = targetRoad == road
                      val targetEntry = workingRoads[targetRoad]?.takeIf { it.rakeId.isNotBlank() }
                      val targetOccupied = targetEntry != null
                      val (tAccent, tTint, tInk) = roadPalette(targetRoad)
                      val targetLabel = if (targetRoad.isExtension) {
                        targetEntry?.displayShortLabel(targetRoad) ?: "Ext"
                      } else {
                        targetRoad.shortLabel
                      }
                      Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isCurrent) tAccent else tTint.copy(alpha = 0.45f),
                        border = BorderStroke(
                          width = if (isCurrent) 1.5.dp else 1.dp,
                          color = if (isCurrent) tAccent else tAccent.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                          .weight(1f)
                          .heightIn(min = 48.dp)
                          .clip(RoundedCornerShape(10.dp))
                          .clickable(enabled = !isCurrent && !isBusy) {
                            workingRoads = RakeScheduleEngine.moveOrSwapRoad(
                              roads = workingRoads,
                              fromRoad = road,
                              toRoad = targetRoad
                            )
                          }
                          .testTag("change_roads_${road.name.lowercase()}_to_${targetRoad.name.lowercase()}")
                      ) {
                        Box(
                          modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                          contentAlignment = Alignment.Center
                        ) {
                          Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                              text = targetLabel,
                              style = MaterialTheme.typography.labelSmall,
                              fontWeight = FontWeight.ExtraBold,
                              color = if (isCurrent) Color.White else tInk,
                              maxLines = 1,
                              softWrap = false
                            )
                            Text(
                              text = when {
                                isCurrent -> "Current"
                                targetOccupied -> "Swap"
                                else -> "Move"
                              },
                              style = MaterialTheme.typography.labelSmall,
                              color = if (isCurrent) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant,
                              maxLines = 1,
                              softWrap = false
                            )
                          }
                        }
                      }
                    }
                  }
                } else {
                  Text(
                    text = stringResource(R.string.rake_schedule_road_open_label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically
        ) {
          TextButton(
            onClick = onDismiss,
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("change_roads_cancel_btn")
          ) {
            Text("Cancel")
          }
          Spacer(modifier = Modifier.width(8.dp))
          Button(
            onClick = { onSaveRoads(workingRoads) },
            enabled = hasChanges && !isBusy,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("change_roads_save_btn")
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
      }
    }
  }
}

private fun roadPalette(road: MaintenanceRoad): Triple<Color, Color, Color> = when (road) {
  MaintenanceRoad.ROAD_1 -> Triple(RailwayCobalt, RailwayCobaltContainer.copy(alpha = 0.78f), RailwayCobaltOnContainer)
  MaintenanceRoad.ROAD_2 -> Triple(DepotTeal, DepotTealContainer.copy(alpha = 0.78f), DepotTealOnContainer)
  MaintenanceRoad.ROAD_3 -> Triple(SignalEmerald, SignalEmeraldContainer.copy(alpha = 0.82f), SignalEmeraldOnContainer)
  MaintenanceRoad.ROAD_4 -> Triple(SignalIndigo, SignalIndigoContainer.copy(alpha = 0.80f), SignalIndigoOnContainer)
}
