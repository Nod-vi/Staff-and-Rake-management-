package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import com.example.data.StagedRakeScheduleDraft
import com.example.model.DailyRakeScheduleRecord
import com.example.model.JobCardEngine
import com.example.model.JobCardRepairLine
import com.example.model.OnlineDefectEngine
import com.example.model.OnlineDefectRecord
import com.example.model.RakeFormation
import com.example.model.RakeScheduleApprovalRequest
import com.example.model.RakeScheduleEngine
import com.example.share.JobCardDownloadResult
import com.example.share.JobCardPdfExporter
import com.example.ui.theme.GlassPillBadge
import com.example.ui.theme.GlassRimHighlight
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
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldContainer
import com.example.ui.theme.SignalEmeraldOnContainer
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

private val jobCardHeaderDateFormatter: DateTimeFormatter =
  DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH)

private const val BLANK_TEMPLATE_OPTION_ID = "__BLANK_TEMPLATE__"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobCardsScreen(
  rakes: List<RakeFormation>,
  rakeSchedules: List<DailyRakeScheduleRecord>,
  rakeDrafts: List<RakeScheduleApprovalRequest> = emptyList(),
  stagedRakeSchedulesByDate: Map<String, StagedRakeScheduleDraft> = emptyMap(),
  onlineDefects: List<OnlineDefectRecord> = emptyList(),
  defaultIssuedByName: String = "",
  onNotifyMessage: (String) -> Unit
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  var selectedDateEpoch by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
  val selectedDate = remember(selectedDateEpoch) { LocalDate.ofEpochDay(selectedDateEpoch) }
  val selectedDateId = remember(selectedDate) { RakeScheduleEngine.documentId(selectedDate) }

  val stagedRoads = remember(stagedRakeSchedulesByDate, selectedDateId) {
    stagedRakeSchedulesByDate[selectedDateId]?.roads
  }

  val scheduledOptions = remember(selectedDate, rakes, rakeSchedules, rakeDrafts, stagedRoads) {
    JobCardEngine.scheduledOptionsForDate(
      date = selectedDate,
      rakes = rakes,
      rakeSchedules = rakeSchedules,
      rakeDrafts = rakeDrafts,
      stagedRoadsForDate = stagedRoads
    )
  }

  // Track user selection: defaults automatically to the first scheduled rake as soon as a schedule exists,
  // or falls back to BLANK_TEMPLATE_OPTION_ID (printed template only) when no schedule is added.
  var selectedOptionId by rememberSaveable { mutableStateOf<String?>(null) }
  var userExplicitlyChoseBlank by rememberSaveable { mutableStateOf(false) }

  LaunchedEffect(selectedDateId, scheduledOptions) {
    val validIds = scheduledOptions.map { it.optionId }.toSet()
    when {
      scheduledOptions.isEmpty() -> {
        selectedOptionId = BLANK_TEMPLATE_OPTION_ID
      }
      userExplicitlyChoseBlank && selectedOptionId == BLANK_TEMPLATE_OPTION_ID -> {
        // Keep blank form only while user intentionally chose blank on the same date
      }
      selectedOptionId == null || selectedOptionId !in validIds -> {
        selectedOptionId = scheduledOptions.first().optionId
        userExplicitlyChoseBlank = false
      }
    }
  }

  val selectedOption = remember(selectedOptionId, scheduledOptions) {
    if (selectedOptionId == BLANK_TEMPLATE_OPTION_ID) {
      null
    } else {
      scheduledOptions.firstOrNull { it.optionId == selectedOptionId }
    }
  }

  // Editable Job Card preparation fields (reset cleanly when switching scheduled rake)
  var topSectionName by rememberSaveable { mutableStateOf(JobCardEngine.DEFAULT_TOP_SECTION) }
  var bottomSectionName by rememberSaveable { mutableStateOf(JobCardEngine.DEFAULT_BOTTOM_SECTION) }
  var issuedTime by rememberSaveable { mutableStateOf("") }
  var issuedByName by rememberSaveable { mutableStateOf(defaultIssuedByName) }
  var customFirstLineText by remember(selectedOption?.optionId, selectedOption?.scheduleSummary) {
    mutableStateOf(JobCardEngine.buildAutoFirstLine(selectedOption)?.repairText.orEmpty())
  }
  var topExtraLines by remember(selectedOption?.optionId) {
    mutableStateOf<List<JobCardRepairLine>>(emptyList())
  }
  var bottomExtraLines by remember(selectedOption?.optionId) {
    mutableStateOf<List<JobCardRepairLine>>(emptyList())
  }

  var editingTopCard by rememberSaveable { mutableStateOf(true) }
  var rakeDropdownExpanded by remember { mutableStateOf(false) }
  var showAddRepairDialog by remember { mutableStateOf(false) }
  var isExporting by remember { mutableStateOf(false) }
  var lastDownload by remember(selectedOption?.optionId, selectedDateId) {
    mutableStateOf<JobCardDownloadResult?>(null)
  }

  val activeDefectsForSelectedRake = remember(onlineDefects, selectedOption) {
    if (selectedOption == null) {
      emptyList()
    } else {
      OnlineDefectEngine.activeDefectsForRake(
        defects = onlineDefects,
        rakeId = selectedOption.entry.rakeId,
        rakeName = selectedOption.rakeName
      )
    }
  }

  val sheetDocument = remember(
    selectedDate,
    selectedOption,
    topSectionName,
    bottomSectionName,
    issuedTime,
    issuedByName,
    customFirstLineText,
    topExtraLines,
    bottomExtraLines
  ) {
    JobCardEngine.buildSheetDocument(
      scheduleDate = selectedDate,
      option = selectedOption,
      topSectionName = topSectionName,
      bottomSectionName = bottomSectionName,
      issuedTime = issuedTime,
      issuedByName = issuedByName,
      customFirstLineText = customFirstLineText,
      topExtraLines = topExtraLines,
      bottomExtraLines = bottomExtraLines
    )
  }

  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 820.dp),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // 1. Header & Schedule Rake Selector Card
      item(key = "job_cards_controls") {
        GlassTile(
          shape = RoundedCornerShape(24.dp),
          topColor = GlassSurfaceBright,
          bottomColor = GlassSurfaceMid
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            // Date Stepper
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              IconButton(
                onClick = {
                  selectedDateEpoch -= 1L
                  userExplicitlyChoseBlank = false
                },
                modifier = Modifier
                  .size(48.dp)
                  .testTag("job_card_prev_day")
              ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous schedule date")
              }

              Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
              ) {
                Text(
                  text = "Job Cards Preparation",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                  text = selectedDate.format(jobCardHeaderDateFormatter),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center
                )
              }

              IconButton(
                onClick = {
                  selectedDateEpoch += 1L
                  userExplicitlyChoseBlank = false
                },
                modifier = Modifier
                  .size(48.dp)
                  .testTag("job_card_next_day")
              ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next schedule date")
              }
            }

            if (selectedDate != LocalDate.now()) {
              Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(
                  onClick = {
                    selectedDateEpoch = LocalDate.now().toEpochDay()
                    userExplicitlyChoseBlank = false
                  },
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("job_card_jump_today")
                ) {
                  Text("Jump to Today (${LocalDate.now()})")
                }
              }
            }

            // Scheduled Rake Dropdown
            ExposedDropdownMenuBox(
              expanded = rakeDropdownExpanded,
              onExpandedChange = { rakeDropdownExpanded = !rakeDropdownExpanded },
              modifier = Modifier.fillMaxWidth()
            ) {
              val dropdownText = selectedOption?.dropdownLabel
                ?: if (scheduledOptions.isEmpty()) {
                  "No schedule added — Printed Template"
                } else {
                  "Blank Form (Printed Template Only)"
                }

              OutlinedTextField(
                value = dropdownText,
                onValueChange = {},
                readOnly = true,
                label = { Text("Select Scheduled Rake for Job Card") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = rakeDropdownExpanded) },
                singleLine = true,
                modifier = Modifier
                  .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                  .fillMaxWidth()
                  .testTag("job_card_rake_dropdown")
              )

              ExposedDropdownMenu(
                expanded = rakeDropdownExpanded,
                onDismissRequest = { rakeDropdownExpanded = false }
              ) {
                scheduledOptions.forEach { option ->
                  DropdownMenuItem(
                    text = {
                      Column {
                        Text(
                          text = option.dropdownLabel,
                          style = MaterialTheme.typography.bodyMedium,
                          fontWeight = FontWeight.SemiBold
                        )
                        Text(
                          text = "${option.roadDisplayLabel} · ${option.entry.categoryEnum.shortLabel}",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                      }
                    },
                    onClick = {
                      selectedOptionId = option.optionId
                      userExplicitlyChoseBlank = false
                      rakeDropdownExpanded = false
                    },
                    modifier = Modifier.testTag("job_card_option_${option.road.name}")
                  )
                }

                if (scheduledOptions.isNotEmpty()) {
                  HorizontalDivider()
                }

                DropdownMenuItem(
                  text = {
                    Column {
                      Text(
                        text = "Blank Form (Printed Template Only)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                      )
                      Text(
                        text = "Shows only printed text & empty boxes without schedule data",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                      )
                    }
                  },
                  onClick = {
                    selectedOptionId = BLANK_TEMPLATE_OPTION_ID
                    userExplicitlyChoseBlank = true
                    rakeDropdownExpanded = false
                  },
                  modifier = Modifier.testTag("job_card_option_blank")
                )
              }
            }

            // Status pill showing whether schedule auto-fill is active
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              if (selectedOption != null) {
                GlassPillBadge(
                  text = "AUTO-FILLED · ${selectedOption.roadShortLabel} · ${selectedOption.scheduleSummary.uppercase()}",
                  tintColor = SignalEmeraldContainer.copy(alpha = 0.72f),
                  textColor = SignalEmeraldOnContainer,
                  borderColor = SignalEmerald
                )
              } else {
                GlassPillBadge(
                  text = if (scheduledOptions.isEmpty()) {
                    "NO SCHEDULE ON THIS DATE · PRINTED TEMPLATE"
                  } else {
                    "BLANK PRINTED TEMPLATE MODE"
                  },
                  tintColor = SafetyAmberContainer.copy(alpha = 0.72f),
                  textColor = SafetyAmberOnContainer,
                  borderColor = SafetyAmber
                )
              }
            }

            // Download & Share PDF Action Row
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Button(
                onClick = {
                  coroutineScope.launch {
                    isExporting = true
                    try {
                      val result = JobCardPdfExporter.downloadPdfToDevice(context, sheetDocument)
                      lastDownload = result
                      val where = if (result.savedToPublicDownloads) "Downloads" else "app storage"
                      onNotifyMessage("Job Card PDF saved to $where: ${result.fileName}")
                    } catch (e: Exception) {
                      onNotifyMessage("PDF download failed: ${e.localizedMessage ?: "Error"}")
                    } finally {
                      isExporting = false
                    }
                  }
                },
                enabled = !isExporting,
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag("job_card_download_pdf_button"),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                shape = RoundedCornerShape(16.dp)
              ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = if (isExporting) "Generating PDF..." else "Download Job Card PDF",
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }

              OutlinedButton(
                onClick = {
                  coroutineScope.launch {
                    isExporting = true
                    try {
                      val file = lastDownload?.cacheFile
                        ?: JobCardPdfExporter.createPdfFile(context, sheetDocument)
                      JobCardPdfExporter.sharePdf(context, file, sheetDocument)
                    } catch (e: Exception) {
                      onNotifyMessage("Share failed: ${e.localizedMessage ?: "Error"}")
                    } finally {
                      isExporting = false
                    }
                  }
                },
                enabled = !isExporting,
                colors = ButtonDefaults.outlinedButtonColors(containerColor = GlassSurfaceSoft),
                border = BorderStroke(1.dp, GlassRimHighlight),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("job_card_share_pdf_button"),
                shape = RoundedCornerShape(16.dp)
              ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share")
              }
            }

            // Instant Open PDF confirmation strip after downloading
            val downloaded = lastDownload
            if (downloaded != null) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "PDF Saved",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp)
                  )
                  Text(
                    text = downloaded.fileName,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                  )
                  TextButton(
                    onClick = {
                      val opened = JobCardPdfExporter.openPdf(context, downloaded.savedUri)
                      if (!opened) {
                        onNotifyMessage("No PDF viewer found. Saved in Downloads as ${downloaded.fileName}.")
                      }
                    },
                    modifier = Modifier
                      .heightIn(min = 48.dp)
                      .testTag("job_card_open_pdf_button")
                  ) {
                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Open PDF")
                  }
                }
              }
            }
          }
        }
      }

      // 2. Job Card Preparation Editor (when a schedule is selected)
      if (selectedOption != null) {
        item(key = "job_cards_editor") {
          GlassTile(
            shape = RoundedCornerShape(22.dp),
            topColor = GlassSurfaceBright,
            bottomColor = GlassSurfaceMid
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Text(
                text = "Job Card Details & Repairs",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
              )

              // Slip selector (Top: Electrical / Bottom: Pneumatic)
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                FilterChip(
                  selected = editingTopCard,
                  onClick = { editingTopCard = true },
                  label = { Text("Top Card: ${topSectionName.ifBlank { "Card 1" }}") },
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("job_card_edit_top_chip")
                )
                FilterChip(
                  selected = !editingTopCard,
                  onClick = { editingTopCard = false },
                  label = { Text("Bottom Card: ${bottomSectionName.ifBlank { "Card 2" }}") },
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("job_card_edit_bottom_chip")
                )
              }

              // Section Name + Issued Time row
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                OutlinedTextField(
                  value = if (editingTopCard) topSectionName else bottomSectionName,
                  onValueChange = { value ->
                    if (editingTopCard) topSectionName = value else bottomSectionName = value
                    lastDownload = null
                  },
                  label = { Text("Section") },
                  singleLine = true,
                  modifier = Modifier
                    .weight(1f)
                    .testTag("job_card_section_input")
                )
                OutlinedTextField(
                  value = issuedTime,
                  onValueChange = {
                    issuedTime = it
                    lastDownload = null
                  },
                  label = { Text("Issued Time") },
                  placeholder = { Text("e.g. 08:30") },
                  singleLine = true,
                  modifier = Modifier
                    .weight(0.8f)
                    .testTag("job_card_issued_time_input")
                )
              }

              // First Line Schedule Text (auto-populated from schedule, editable)
              OutlinedTextField(
                value = customFirstLineText,
                onValueChange = {
                  customFirstLineText = it
                  lastDownload = null
                },
                label = { Text("First Line (Auto-filled from Schedule)") },
                singleLine = true,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("job_card_first_line_input")
              )

              // Issued By In-Charge (optional)
              OutlinedTextField(
                value = issuedByName,
                onValueChange = {
                  issuedByName = it
                  lastDownload = null
                },
                label = { Text("Issued In-Charge Name (Optional)") },
                singleLine = true,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("job_card_issued_by_input")
              )

              // Additional repair lines for active slip
              val activeExtraLines = if (editingTopCard) topExtraLines else bottomExtraLines
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                OutlinedButton(
                  onClick = { showAddRepairDialog = true },
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("job_card_add_repair_button"),
                  shape = RoundedCornerShape(14.dp)
                ) {
                  Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Add Repair Line", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                if (activeDefectsForSelectedRake.isNotEmpty()) {
                  OutlinedButton(
                    onClick = {
                      val existingKeys = activeExtraLines.map { "${it.coachNumbers.joinToString(",")}|${it.repairText}" }.toSet()
                      val imported = activeDefectsForSelectedRake.mapNotNull { defect ->
                        val coachNum = defect.coachNumber.trim()
                        val desc = defect.defectDescription.trim()
                        val key = "$coachNum|$desc"
                        if (desc.isBlank() || key in existingKeys) {
                          null
                        } else {
                          JobCardRepairLine(
                            id = "defect_${defect.id}_${UUID.randomUUID()}",
                            slNo = "",
                            coachNumbers = listOfNotNull(coachNum.takeIf { it.isNotBlank() }),
                            repairText = desc,
                            attentionPaid = ""
                          )
                        }
                      }
                      if (imported.isEmpty()) {
                        onNotifyMessage("All open defects for ${selectedOption.rakeName} are already added.")
                      } else {
                        val merged = renumberExtraLines(activeExtraLines + imported)
                        if (editingTopCard) topExtraLines = merged else bottomExtraLines = merged
                        lastDownload = null
                        onNotifyMessage("Imported ${imported.size} open defect(s) into ${if (editingTopCard) topSectionName else bottomSectionName} card.")
                      }
                    },
                    colors = ButtonDefaults.outlinedButtonColors(
                      containerColor = RailwayCobaltContainer.copy(alpha = 0.55f),
                      contentColor = RailwayCobaltOnContainer
                    ),
                    border = BorderStroke(1.dp, RailwayCobalt.copy(alpha = 0.4f)),
                    modifier = Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp)
                      .testTag("job_card_import_defects_button"),
                    shape = RoundedCornerShape(14.dp)
                  ) {
                    Icon(Icons.Default.ReportProblem, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = "Import Defects (${activeDefectsForSelectedRake.size})",
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
              }

              if (activeExtraLines.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  activeExtraLines.forEach { line ->
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GlassSurfaceSoft)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = buildString {
                            if (line.slNo.isNotBlank()) append("#${line.slNo} · ")
                            val c = line.coachNumbers.joinToString(", ")
                            if (c.isNotBlank()) append("Coach $c") else append("General")
                          },
                          style = MaterialTheme.typography.labelMedium,
                          fontWeight = FontWeight.Bold,
                          color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                          text = line.repairText,
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurface
                        )
                        if (line.attentionPaid.isNotBlank()) {
                          Text(
                            text = "Attention: ${line.attentionPaid}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                          )
                        }
                      }
                      IconButton(
                        onClick = {
                          val updated = renumberExtraLines(activeExtraLines.filterNot { it.id == line.id })
                          if (editingTopCard) topExtraLines = updated else bottomExtraLines = updated
                          lastDownload = null
                        },
                        modifier = Modifier
                          .size(48.dp)
                          .testTag("job_card_remove_line_${line.id}")
                      ) {
                        Icon(
                          imageVector = Icons.Default.Delete,
                          contentDescription = "Remove repair line",
                          tint = MaterialTheme.colorScheme.error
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

      // 3. Live Reference-Style Sheet Preview (Top Card + Bottom Card)
      item(key = "job_card_preview_top") {
        GlassTile(
          shape = RoundedCornerShape(22.dp),
          topColor = GlassSurfaceBright,
          bottomColor = GlassSurfaceMid
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            JobCardSlipPreviewCard(
              slip = sheetDocument.topSlip,
              slipBadge = if (sheetDocument.hasSelectedSchedule) {
                "SHEET TOP HALF · ${sheetDocument.topSlip.sectionName.uppercase()}"
              } else {
                "SHEET TOP HALF · PRINTED TEMPLATE"
              }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            JobCardSlipPreviewCard(
              slip = sheetDocument.bottomSlip,
              slipBadge = if (sheetDocument.hasSelectedSchedule) {
                "SHEET BOTTOM HALF · ${sheetDocument.bottomSlip.sectionName.uppercase()}"
              } else {
                "SHEET BOTTOM HALF · PRINTED TEMPLATE"
              }
            )
          }
        }
      }

      item(key = "job_cards_bottom_spacer") {
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }

  if (showAddRepairDialog) {
    AddJobCardRepairDialog(
      sectionLabel = if (editingTopCard) topSectionName else bottomSectionName,
      availableCoaches = selectedOption?.liveRake?.sortedCoaches?.map { it.coachNumber.trim() }
        ?.filter { it.isNotBlank() }.orEmpty(),
      onAddLine = { coachNo, repairText, attentionPaid, applyToBoth ->
        val newLine = JobCardRepairLine(
          id = UUID.randomUUID().toString(),
          slNo = "",
          coachNumbers = listOfNotNull(coachNo.trim().takeIf { it.isNotBlank() }),
          repairText = repairText.trim(),
          attentionPaid = attentionPaid.trim()
        )
        if (applyToBoth) {
          topExtraLines = renumberExtraLines(topExtraLines + newLine)
          bottomExtraLines = renumberExtraLines(bottomExtraLines + newLine.copy(id = UUID.randomUUID().toString()))
        } else if (editingTopCard) {
          topExtraLines = renumberExtraLines(topExtraLines + newLine)
        } else {
          bottomExtraLines = renumberExtraLines(bottomExtraLines + newLine)
        }
        lastDownload = null
        showAddRepairDialog = false
      },
      onDismiss = { showAddRepairDialog = false }
    )
  }
}

private fun renumberExtraLines(lines: List<JobCardRepairLine>): List<JobCardRepairLine> =
  lines.mapIndexed { idx, line -> line.copy(slNo = (idx + 2).toString()) }

@Composable
private fun AddJobCardRepairDialog(
  sectionLabel: String,
  availableCoaches: List<String>,
  onAddLine: (coachNo: String, repairText: String, attentionPaid: String, applyToBoth: Boolean) -> Unit,
  onDismiss: () -> Unit
) {
  var coachNo by remember { mutableStateOf("") }
  var repairText by remember { mutableStateOf("") }
  var attentionPaid by remember { mutableStateOf("") }
  var applyToBoth by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("add_job_card_repair_dialog"),
    title = {
      Text(
        text = "Add Repair Line (${sectionLabel.ifBlank { "Job Card" }})",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = coachNo,
          onValueChange = { coachNo = it },
          label = { Text("Coach No") },
          placeholder = {
            Text(availableCoaches.firstOrNull()?.let { "e.g. $it" } ?: "e.g. 198866")
          },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("repair_dialog_coach_input")
        )
        OutlinedTextField(
          value = repairText,
          onValueChange = { repairText = it },
          label = { Text("Repairs / Work to be Carried Out") },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("repair_dialog_text_input")
        )
        OutlinedTextField(
          value = attentionPaid,
          onValueChange = { attentionPaid = it },
          label = { Text("Attention Paid (Optional)") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("repair_dialog_attention_input")
        )
        FilterChip(
          selected = applyToBoth,
          onClick = { applyToBoth = !applyToBoth },
          label = { Text("Add to both Electrical & Pneumatic cards") },
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("repair_dialog_both_cards_chip")
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onAddLine(coachNo, repairText, attentionPaid, applyToBoth) },
        enabled = repairText.isNotBlank(),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("repair_dialog_confirm_button")
      ) {
        Text("Add Line")
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp)
      ) {
        Text("Cancel")
      }
    }
  )
}
