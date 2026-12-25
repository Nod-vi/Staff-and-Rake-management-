package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dialogStartDateFormatter = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH)
private val dialogRangeStartFormatter = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH)
private val dialogRangeEndFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)

@OptIn(ExperimentalMaterial3Api::class)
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

  var selectedStartDateEpoch by rememberSaveable(initialReferenceDate) {
    mutableStateOf(initialReferenceDate.toEpochDay())
  }
  val selectedStartDate = remember(selectedStartDateEpoch) { LocalDate.ofEpochDay(selectedStartDateEpoch) }

  var showStartDatePicker by remember { mutableStateOf(false) }
  var showShareFormatDialog by remember { mutableStateOf(false) }
  var isGenerating by remember { mutableStateOf(false) }
  var lastDownloadResult by remember { mutableStateOf<WeeklyRosterDownloadResult?>(null) }

  val weeklyData = remember(selectedStartDate, staffList, assignments, leaves, includeShunter) {
    WeeklyRosterExporter.buildWeeklyRosterData(
      weekStartDate = selectedStartDate,
      staffList = staffList,
      assignments = assignments,
      leaves = leaves,
      includeShunter = includeShunter
    )
  }

  val rangeLabel = remember(weeklyData.weekStartDate, weeklyData.weekEndDate) {
    "${weeklyData.weekStartDate.format(dialogRangeStartFormatter)} – ${weeklyData.weekEndDate.format(dialogRangeEndFormatter)}"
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
          text = "Select the week start date to download 7 days of roster data in a single-page PDF.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Week Start Date selector card (tap center for calendar picker, or step day-by-day)
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Text(
              text = "WEEK START DATE",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              IconButton(
                onClick = {
                  selectedStartDateEpoch -= 1L
                  lastDownloadResult = null
                },
                enabled = !isGenerating,
                modifier = Modifier
                  .size(48.dp)
                  .testTag("weekly_roster_prev_day")
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                  contentDescription = "Previous start date"
                )
              }

              Row(
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .clickable(enabled = !isGenerating) { showStartDatePicker = true }
                  .padding(horizontal = 8.dp, vertical = 6.dp)
                  .testTag("weekly_roster_pick_start_date"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
              ) {
                Icon(
                  imageVector = Icons.Default.CalendarMonth,
                  contentDescription = "Choose week start date",
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  Text(
                    text = selectedStartDate.format(dialogStartDateFormatter),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = "Covers: $rangeLabel (7 days)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }

              IconButton(
                onClick = {
                  selectedStartDateEpoch += 1L
                  lastDownloadResult = null
                },
                enabled = !isGenerating,
                modifier = Modifier
                  .size(48.dp)
                  .testTag("weekly_roster_next_day")
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                  contentDescription = "Next start date"
                )
              }
            }

            Text(
              text = "Tap date to pick from calendar",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }

        if (selectedStartDate != initialReferenceDate) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
          ) {
            TextButton(
              onClick = {
                selectedStartDateEpoch = initialReferenceDate.toEpochDay()
                lastDownloadResult = null
              },
              enabled = !isGenerating,
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("weekly_roster_reset_start_date")
            ) {
              Text("Reset to ${initialReferenceDate.format(dialogRangeEndFormatter)}")
            }
          }
        }

        // Compact 7-day metrics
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
                Text("Open PDF", maxLines = 1, softWrap = false)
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
              softWrap = false,
              overflow = TextOverflow.Ellipsis
            )
          }

          if (canSharePdf) {
            OutlinedButton(
              onClick = { showShareFormatDialog = true },
              enabled = !isGenerating,
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("confirm_share_weekly_roster_pdf"),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
              shape = RoundedCornerShape(14.dp)
            ) {
              Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Share", maxLines = 1, softWrap = false)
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

  if (showStartDatePicker) {
    val initialMillis = selectedStartDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
      onDismissRequest = { showStartDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            datePickerState.selectedDateMillis?.let { millis ->
              val pickedDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
              selectedStartDateEpoch = pickedDate.toEpochDay()
              lastDownloadResult = null
            }
            showStartDatePicker = false
          },
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("Select", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showStartDatePicker = false },
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("Cancel")
        }
      }
    ) {
      DatePicker(state = datePickerState)
    }
  }

  if (showShareFormatDialog) {
    WeeklyRosterShareFormatDialog(
      weeklyData = weeklyData,
      cachedPdfFile = lastDownloadResult?.cacheFile,
      onNotifyMessage = onNotifyMessage,
      onDismiss = { showShareFormatDialog = false }
    )
  }
}

@Composable
fun WeeklyRosterShareFormatDialog(
  weeklyData: com.example.share.WeeklyRosterSheetData,
  cachedPdfFile: java.io.File? = null,
  onNotifyMessage: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  var sharingMode by remember { mutableStateOf<String?>(null) }

  val rangeLabel = remember(weeklyData.weekStartDate, weeklyData.weekEndDate) {
    "${weeklyData.weekStartDate.format(dialogRangeStartFormatter)} – ${weeklyData.weekEndDate.format(dialogRangeEndFormatter)}"
  }

  AlertDialog(
    onDismissRequest = { if (sharingMode == null) onDismiss() },
    modifier = Modifier.testTag("weekly_roster_share_format_dialog"),
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Share Weekly Roster",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold
        )
        Text(
          text = "Choose format for $rangeLabel (7 days):",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        WeeklyShareFormatOptionCard(
          title = "Share PDF",
          subtitle = "Single-page printable A4 PDF document",
          icon = Icons.Default.PictureAsPdf,
          isLoading = sharingMode == "PDF",
          enabled = sharingMode == null,
          testTag = "weekly_share_as_pdf_option",
          onClick = {
            coroutineScope.launch {
              sharingMode = "PDF"
              try {
                val pdfFile = cachedPdfFile?.takeIf { it.exists() }
                  ?: WeeklyRosterExporter.createPdfFile(context, weeklyData)
                WeeklyRosterExporter.sharePdf(context, pdfFile, weeklyData)
                onDismiss()
              } catch (e: Exception) {
                onNotifyMessage("Share failed: ${e.localizedMessage ?: "Unable to share PDF"}")
              } finally {
                sharingMode = null
              }
            }
          }
        )

        WeeklyShareFormatOptionCard(
          title = "Share Image",
          subtitle = "High-resolution PNG sheet for WhatsApp & chat",
          icon = Icons.Default.Image,
          isLoading = sharingMode == "IMAGE",
          enabled = sharingMode == null,
          testTag = "weekly_share_as_image_option",
          onClick = {
            coroutineScope.launch {
              sharingMode = "IMAGE"
              try {
                val imageFile = WeeklyRosterExporter.createImageFile(context, weeklyData)
                WeeklyRosterExporter.shareImage(context, imageFile, weeklyData)
                onDismiss()
              } catch (e: Exception) {
                onNotifyMessage("Share failed: ${e.localizedMessage ?: "Unable to share image"}")
              } finally {
                sharingMode = null
              }
            }
          }
        )
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        enabled = sharingMode == null,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("weekly_share_format_cancel")
      ) {
        Text("Cancel")
      }
    }
  )
}

@Composable
private fun WeeklyShareFormatOptionCard(
  title: String,
  subtitle: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  isLoading: Boolean,
  enabled: Boolean,
  testTag: String,
  onClick: () -> Unit
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 56.dp)
      .clip(RoundedCornerShape(16.dp))
      .clickable(enabled = enabled, onClick = onClick)
      .testTag(testTag)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(40.dp)
      ) {
        Box(contentAlignment = Alignment.Center) {
          if (isLoading) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimaryContainer
            )
          } else {
            Icon(
              imageVector = icon,
              contentDescription = title,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(22.dp)
            )
          }
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        Text(
          text = if (isLoading) "Preparing $title..." else title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }
  }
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
