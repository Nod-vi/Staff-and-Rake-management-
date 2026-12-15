package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.LeaveRecord
import com.example.model.ShiftSlotAssignment
import com.example.model.StaffMember
import com.example.share.WeeklyRosterDownloadResult
import com.example.share.WeeklyRosterExporter
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dialogWeekRangeFormatter = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH)
private val dialogWeekEndFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)

@Composable
fun WeeklyRosterDownloadDialog(
  initialReferenceDate: LocalDate,
  staffList: List<StaffMember>,
  assignments: List<ShiftSlotAssignment>,
  leaves: List<LeaveRecord>,
  includeShunter: Boolean,
  canSharePdf: Boolean,
  onNotifyMessage: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  val currentWeekMonday = remember { WeeklyRosterExporter.mondayOfWeek(LocalDate.now()) }
  var selectedMondayEpoch by rememberSaveable(initialReferenceDate) {
    mutableStateOf(WeeklyRosterExporter.mondayOfWeek(initialReferenceDate).toEpochDay())
  }
  val selectedMonday = remember(selectedMondayEpoch) { LocalDate.ofEpochDay(selectedMondayEpoch) }

  var isGenerating by remember { mutableStateOf(false) }
  var lastDownloadResult by remember { mutableStateOf<WeeklyRosterDownloadResult?>(null) }

  val weeklyData = remember(selectedMonday, staffList, assignments, leaves, includeShunter) {
    WeeklyRosterExporter.buildWeeklyRosterData(
      weekStartDate = selectedMonday,
      staffList = staffList,
      assignments = assignments,
      leaves = leaves,
      includeShunter = includeShunter
    )
  }

  val rangeLabel = remember(weeklyData.weekStartMonday, weeklyData.weekEndSunday) {
    "${weeklyData.weekStartMonday.format(dialogWeekRangeFormatter)} – ${weeklyData.weekEndSunday.format(dialogWeekEndFormatter)}"
  }

  AlertDialog(
    onDismissRequest = { if (!isGenerating) onDismiss() },
    modifier = Modifier.testTag("weekly_roster_download_dialog"),
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Weekly Roster PDF",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold
        )
        Text(
          text = "Single-page schedule (Mon–Sun) with SC, UR, MED, Pointsman, Rest & Leave columns.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Week picker strip
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            IconButton(
              onClick = {
                selectedMondayEpoch -= 7L
                lastDownloadResult = null
              },
              enabled = !isGenerating,
              modifier = Modifier
                .size(48.dp)
                .testTag("weekly_roster_prev_week")
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Previous week"
              )
            }

            Column(
              modifier = Modifier.weight(1f),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Text(
                text = rangeLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = "Start Date: ${weeklyData.weekStartMonday}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }

            IconButton(
              onClick = {
                selectedMondayEpoch += 7L
                lastDownloadResult = null
              },
              enabled = !isGenerating,
              modifier = Modifier
                .size(48.dp)
                .testTag("weekly_roster_next_week")
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Next week"
              )
            }
          }
        }

        if (selectedMonday != currentWeekMonday) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
          ) {
            TextButton(
              onClick = {
                selectedMondayEpoch = currentWeekMonday.toEpochDay()
                lastDownloadResult = null
              },
              enabled = !isGenerating,
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("weekly_roster_current_week")
            ) {
              Text("Jump to Current Week ($currentWeekMonday)")
            }
          }
        }

        // Compact week metrics
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          WeeklyRosterMetricTile(
            label = "Assigned",
            value = weeklyData.totalAssignedSlots.toString(),
            modifier = Modifier.weight(1f)
          )
          WeeklyRosterMetricTile(
            label = "Rest",
            value = weeklyData.totalRestEntries.toString(),
            modifier = Modifier.weight(1f)
          )
          WeeklyRosterMetricTile(
            label = "On Leave",
            value = weeklyData.totalLeaveEntries.toString(),
            modifier = Modifier.weight(1f)
          )
        }

        // Download confirmation banner with instant Open PDF action
        val downloaded = lastDownloadResult
        if (downloaded != null) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Icon(
                  imageVector = Icons.Default.CheckCircle,
                  contentDescription = "Download complete",
                  tint = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.size(18.dp)
                )
                Text(
                  text = if (downloaded.savedToPublicDownloads) {
                    "Saved to Downloads: ${downloaded.fileName}"
                  } else {
                    "Saved PDF: ${downloaded.fileName}"
                  },
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSecondaryContainer
                )
              }

              OutlinedButton(
                onClick = {
                  val opened = WeeklyRosterExporter.openPdf(context, downloaded.savedUri)
                  if (!opened) {
                    onNotifyMessage("No PDF viewer app found. File saved as ${downloaded.fileName}.")
                  }
                },
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("open_downloaded_weekly_roster_pdf"),
                shape = RoundedCornerShape(12.dp)
              ) {
                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open PDF")
              }
            }
          }
        }

        // Primary Download & optional Share actions
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Button(
            onClick = {
              coroutineScope.launch {
                isGenerating = true
                try {
                  val result = WeeklyRosterExporter.downloadPdfToDevice(context, weeklyData)
                  lastDownloadResult = result
                  val locationLabel = if (result.savedToPublicDownloads) "Downloads" else "app storage"
                  onNotifyMessage("Weekly Roster saved to $locationLabel: ${result.fileName}")
                } catch (e: Exception) {
                  onNotifyMessage("Download failed: ${e.localizedMessage ?: "Unable to save PDF"}")
                } finally {
                  isGenerating = false
                }
              }
            },
            enabled = !isGenerating,
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("confirm_download_weekly_roster_pdf"),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            shape = RoundedCornerShape(14.dp)
          ) {
            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = if (isGenerating) "Saving..." else "Download PDF",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }

          if (canSharePdf) {
            OutlinedButton(
              onClick = {
                coroutineScope.launch {
                  isGenerating = true
                  try {
                    val file = lastDownloadResult?.cacheFile
                      ?: WeeklyRosterExporter.createPdfFile(context, weeklyData)
                    WeeklyRosterExporter.sharePdf(context, file, weeklyData)
                  } catch (e: Exception) {
                    onNotifyMessage("Share failed: ${e.localizedMessage ?: "Unable to share PDF"}")
                  } finally {
                    isGenerating = false
                  }
                }
              },
              enabled = !isGenerating,
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("confirm_share_weekly_roster_pdf"),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
              shape = RoundedCornerShape(14.dp)
            ) {
              Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Share")
            }
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        enabled = !isGenerating,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("close_weekly_roster_dialog")
      ) {
        Text("Close")
      }
    }
  )
}

@Composable
private fun WeeklyRosterMetricTile(
  label: String,
  value: String,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(12.dp))
      .background(MaterialTheme.colorScheme.surfaceContainerLow)
      .padding(horizontal = 8.dp, vertical = 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp)
  ) {
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.primary
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}
