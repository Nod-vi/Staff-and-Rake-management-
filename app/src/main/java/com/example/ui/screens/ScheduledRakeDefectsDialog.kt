package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.DefectSeverity
import com.example.model.JobCardEngine
import com.example.model.JobCardSection
import com.example.model.MaintenanceRoad
import com.example.model.OnlineDefectEngine
import com.example.model.OnlineDefectRecord
import com.example.model.RakeCategory
import com.example.ui.theme.DepotTeal
import com.example.ui.theme.DepotTealContainer
import com.example.ui.theme.DepotTealOnContainer
import com.example.ui.theme.GlassPillBadge
import com.example.ui.theme.GlassPopupSurface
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
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.SignalOrangeContainer
import com.example.ui.theme.SignalOrangeOnContainer
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val JobCardDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

internal data class ScheduledRakeDialogTarget(
  val road: MaintenanceRoad,
  val rakeId: String,
  val rakeName: String,
  val categoryShortLabel: String,
  val roadDisplayShortLabel: String = road.shortLabel,
  val category: RakeCategory = RakeCategory.EMU_3PHASE_12CAR
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScheduledRakeDefectsDialog(
  target: ScheduledRakeDialogTarget,
  scheduleDate: LocalDate,
  allDefects: List<OnlineDefectRecord>,
  canArchiveToJobCard: Boolean,
  isBusy: Boolean,
  onArchiveSelectedToJobCard: (List<OnlineDefectRecord>, LocalDate, JobCardSection) -> Unit,
  onDismiss: () -> Unit
) {
  val scheduleDateIso = remember(scheduleDate) { scheduleDate.toString() }
  val scheduleDateDisplay = remember(scheduleDate) { scheduleDate.format(JobCardDateFormatter) }

  val activeDefects = remember(allDefects, target) {
    OnlineDefectEngine.activeDefectsForRake(
      defects = allDefects,
      rakeId = target.rakeId,
      rakeName = target.rakeName
    )
  }
  val attendedTodayDefects = remember(allDefects, target, scheduleDateIso) {
    OnlineDefectEngine.attendedDefectsForRakeOnDate(
      defects = allDefects,
      rakeId = target.rakeId,
      rakeName = target.rakeName,
      scheduleDateIso = scheduleDateIso
    )
  }

  var selectedIds by remember(target.rakeId) { mutableStateOf<Set<String>>(emptySet()) }
  var pendingSectionDefects by remember(target.rakeId) {
    mutableStateOf<List<OnlineDefectRecord>?>(null)
  }
  var selectedSectionForJobCard by remember(target.rakeId) {
    mutableStateOf<JobCardSection?>(null)
  }

  val applicableSections = remember(target.category) {
    JobCardEngine.sectionsForCategory(target.category)
  }

  // Prune any selected IDs that are no longer active (e.g. just archived)
  LaunchedEffect(activeDefects) {
    val activeIdSet = activeDefects.map { it.id }.toSet()
    selectedIds = selectedIds.intersect(activeIdSet)
  }

  val allSelected = activeDefects.isNotEmpty() && selectedIds.size == activeDefects.size

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = GlassPopupSurface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
      modifier = Modifier
        .fillMaxWidth(0.94f)
        .widthIn(max = 580.dp)
        .heightIn(max = 660.dp)
        .testTag("scheduled_rake_defects_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              GlassPillBadge(
                text = "${target.roadDisplayShortLabel} / ${target.categoryShortLabel}",
                tintColor = SignalCrimsonContainer.copy(alpha = 0.78f),
                textColor = SignalCrimsonOnContainer,
                borderColor = SignalCrimson
              )
              GlassPillBadge(
                text = "SCH $scheduleDateDisplay",
                tintColor = DepotTealContainer.copy(alpha = 0.78f),
                textColor = DepotTealOnContainer,
                borderColor = DepotTeal
              )
            }
            Text(
              text = target.rakeName,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = "Active Online Defects (${activeDefects.size})",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }

          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .size(48.dp)
              .testTag("scheduled_rake_defects_close_btn")
          ) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = "Close online defects dialog"
            )
          }
        }

        // Action Bar: Select All + Small "Added to Job Card" button
        if (activeDefects.isNotEmpty() && canArchiveToJobCard) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            TextButton(
              onClick = {
                selectedIds = if (allSelected) emptySet() else activeDefects.map { it.id }.toSet()
              },
              enabled = !isBusy,
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("scheduled_rake_defects_select_all_btn")
            ) {
              Text(
                text = if (allSelected) "Clear Selection" else "Select All (${activeDefects.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
              )
            }

            Button(
              onClick = {
                val chosen = activeDefects.filter { selectedIds.contains(it.id) }
                if (chosen.isNotEmpty()) {
                  selectedSectionForJobCard = null
                  pendingSectionDefects = chosen
                }
              },
              enabled = selectedIds.isNotEmpty() && !isBusy,
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = DepotTeal,
                contentColor = Color.White
              ),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("scheduled_rake_add_to_job_card_btn")
            ) {
              Icon(
                imageVector = Icons.Default.AssignmentTurnedIn,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = if (selectedIds.isNotEmpty()) {
                  "Added to Job Card (${selectedIds.size})"
                } else {
                  "Added to Job Card"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
              )
            }
          }
        } else if (activeDefects.isNotEmpty()) {
          Text(
            text = "View-only access. Ask Admin to enable 'Job Card & Close Defects' for your role in Roles Manager.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        LazyColumn(
          modifier = Modifier.weight(1f, fill = false),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          if (activeDefects.isEmpty()) {
            item(key = "no_active_defects") {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = GlassSurfaceSoft,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = SignalEmerald,
                    modifier = Modifier.size(30.dp)
                  )
                  Text(
                    text = "No active online defects logged",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                  )
                  Text(
                    text = "All active online remarks for ${target.rakeName} are clear.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
            }
          } else {
            items(activeDefects, key = { it.id }) { defect ->
              val isChecked = selectedIds.contains(defect.id)
              val (sevTint, sevInk, sevBorder) = when (defect.severityEnum) {
                DefectSeverity.NEED_SHED_ATTENTION -> Triple(
                  SignalCrimsonContainer.copy(alpha = 0.88f),
                  SignalCrimsonOnContainer,
                  SignalCrimson
                )
                DefectSeverity.TEMPORARILY_ATTENDED -> Triple(
                  SignalOrangeContainer.copy(alpha = 0.90f),
                  SignalOrangeOnContainer,
                  SignalOrange
                )
                DefectSeverity.ATTENDED -> Triple(
                  SignalEmeraldContainer.copy(alpha = 0.88f),
                  SignalEmeraldOnContainer,
                  SignalEmerald
                )
              }

              Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isChecked) DepotTealContainer.copy(alpha = 0.35f) else GlassSurfaceSoft,
                border = BorderStroke(
                  width = if (isChecked) 1.5.dp else 1.dp,
                  color = if (isChecked) DepotTeal else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable(enabled = canArchiveToJobCard && !isBusy) {
                    selectedIds = if (isChecked) selectedIds - defect.id else selectedIds + defect.id
                  }
                  .testTag("scheduled_rake_defect_row_${defect.id}")
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                  verticalAlignment = Alignment.Top,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                  ) {
                    Checkbox(
                      checked = isChecked,
                      enabled = canArchiveToJobCard && !isBusy,
                      onCheckedChange = { checked ->
                        selectedIds = if (checked) selectedIds + defect.id else selectedIds - defect.id
                      },
                      colors = CheckboxDefaults.colors(checkedColor = DepotTeal),
                      modifier = Modifier.testTag("scheduled_rake_defect_checkbox_${defect.id}")
                    )
                  }

                  Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                  ) {
                    FlowRow(
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                      verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                      GlassPillBadge(
                        text = "COACH ${defect.coachNumber}" +
                          if (defect.coachPosition > 0L && defect.coachRole.isNotBlank()) " · ${defect.coachPosition}.${defect.coachRole}" else "",
                        tintColor = RailwayCobaltContainer.copy(alpha = 0.75f),
                        textColor = RailwayCobaltOnContainer,
                        borderColor = RailwayCobalt
                      )
                      GlassPillBadge(
                        text = defect.severityEnum.label.uppercase(),
                        tintColor = sevTint,
                        textColor = sevInk,
                        borderColor = sevBorder
                      )
                      if (defect.date.isNotBlank()) {
                        GlassPillBadge(
                          text = defect.date,
                          tintColor = GlassSurfaceSoft,
                          textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                          borderColor = MaterialTheme.colorScheme.outlineVariant
                        )
                      }
                    }

                    Text(
                      text = defect.defectDescription,
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.Medium,
                      color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                      text = buildString {
                        append("Logged by ")
                        append(defect.reportedByName.ifBlank { "Depot Staff" })
                        if (defect.reportedByRole.isNotBlank()) append(" (${defect.reportedByRole})")
                      },
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                }
              }
            }
          }

          if (attendedTodayDefects.isNotEmpty()) {
            item(key = "attended_today_header") {
              Column(
                modifier = Modifier.padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                Text(
                  text = "Added to Job Card · Attended in Shed (${attendedTodayDefects.size})",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = SignalEmeraldOnContainer
                )
              }
            }

            items(attendedTodayDefects, key = { "attended_${it.id}" }) { archived ->
              val (archTint, archInk, archBorder) = when (archived.severityEnum) {
                DefectSeverity.NEED_SHED_ATTENTION -> Triple(
                  SignalCrimsonContainer.copy(alpha = 0.85f),
                  SignalCrimsonOnContainer,
                  SignalCrimson
                )
                DefectSeverity.TEMPORARILY_ATTENDED -> Triple(
                  SignalOrangeContainer.copy(alpha = 0.88f),
                  SignalOrangeOnContainer,
                  SignalOrange
                )
                DefectSeverity.ATTENDED -> Triple(
                  SignalEmeraldContainer.copy(alpha = 0.88f),
                  SignalEmeraldOnContainer,
                  SignalEmerald
                )
              }
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = SignalEmeraldContainer.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.45f)),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("scheduled_rake_attended_row_${archived.id}")
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                  ) {
                    Text(
                      text = "Coach ${archived.coachNumber}",
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                      color = SignalEmeraldOnContainer
                    )
                    GlassPillBadge(
                      text = archived.severityEnum.label.uppercase(),
                      tintColor = archTint,
                      textColor = archInk,
                      borderColor = archBorder
                    )
                    archived.attendedJobCardSectionEnum?.let { section ->
                      GlassPillBadge(
                        text = section.label,
                        tintColor = RailwayCobaltContainer.copy(alpha = 0.78f),
                        textColor = RailwayCobaltOnContainer,
                        borderColor = RailwayCobalt
                      )
                    }
                    Text(
                      text = "• Attended in Shed ($scheduleDateDisplay)",
                      style = MaterialTheme.typography.labelSmall,
                      color = SignalEmeraldOnContainer
                    )
                  }
                  Text(
                    text = archived.defectDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  val defectsToAssignSection = pendingSectionDefects
  if (defectsToAssignSection != null) {
    AlertDialog(
      onDismissRequest = { pendingSectionDefects = null },
      containerColor = GlassPopupSurface,
      modifier = Modifier.testTag("select_job_card_section_dialog"),
      title = {
        Text(
          text = "Select Job Card Section",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          val count = defectsToAssignSection.size
          val remarkLabel = if (count == 1) "remark" else "remarks"
          Text(
            text = "Choose which section Job Card should receive $count selected $remarkLabel for ${target.rakeName} ($scheduleDateDisplay):",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          applicableSections.forEach { section ->
            val isChosen = selectedSectionForJobCard == section
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = if (isChosen) DepotTealContainer.copy(alpha = 0.55f) else GlassSurfaceSoft,
              border = BorderStroke(
                width = if (isChosen) 1.5.dp else 1.dp,
                color = if (isChosen) DepotTeal else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
              ),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(enabled = !isBusy) { selectedSectionForJobCard = section }
                .testTag("job_card_section_option_${section.name}")
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                RadioButton(
                  selected = isChosen,
                  onClick = { selectedSectionForJobCard = section },
                  enabled = !isBusy
                )
                Text(
                  text = section.label,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Medium,
                  color = if (isChosen) DepotTealOnContainer else MaterialTheme.colorScheme.onSurface
                )
              }
            }
          }
        }
      },
      confirmButton = {
        val chosenSection = selectedSectionForJobCard
        Button(
          onClick = {
            if (chosenSection != null) {
              pendingSectionDefects = null
              onArchiveSelectedToJobCard(defectsToAssignSection, scheduleDate, chosenSection)
            }
          },
          enabled = chosenSection != null && !isBusy,
          colors = ButtonDefaults.buttonColors(
            containerColor = DepotTeal,
            contentColor = Color.White
          ),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("confirm_job_card_section_btn")
        ) {
          Text(
            text = chosenSection?.let { "Add to ${it.label}" } ?: "Add to Job Card",
            maxLines = 1,
            softWrap = false
          )
        }
      },
      dismissButton = {
        TextButton(
          onClick = { pendingSectionDefects = null },
          enabled = !isBusy,
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("Cancel")
        }
      }
    )
  }
}
