package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsRailway
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.domain.CoachMasterEngine
import com.example.model.CoachAttachmentInfo
import com.example.model.CoachMasterRecord
import com.example.model.CoachRole
import com.example.model.RakeCategory
import com.example.model.RakeFormation
import com.example.model.RakeLastMaintenanceDates
import com.example.model.RakeScheduleEngine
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private enum class CoachMasterStatusFilter(val label: String) {
  ALL("All"),
  IN_FORMATION("In Formation"),
  DETACHED("Detached / Spare"),
  POH_DUE("POH Due")
}

private enum class CoachDateField(val label: String) {
  LAST_POH("Last POH Date"),
  POH_DUE("POH Due Date"),
  LAST_IA("Last IA Date"),
  LAST_IC("Last IC Date")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoachMasterTabContent(
  coachMaster: List<CoachMasterRecord>,
  coachAttachments: Map<String, CoachAttachmentInfo>,
  rakes: List<RakeFormation>,
  maintenanceDatesByRakeKey: Map<String, RakeLastMaintenanceDates>,
  canEdit: Boolean,
  canDelete: Boolean,
  isBusy: Boolean,
  onSaveCoach: (CoachMasterRecord, Boolean) -> Unit,
  onDeleteCoach: (CoachMasterRecord) -> Unit,
  onSyncFromRakes: () -> Unit,
  modifier: Modifier = Modifier
) {
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var selectedCategoryName by rememberSaveable { mutableStateOf<String?>(null) }
  var selectedStatusName by rememberSaveable { mutableStateOf(CoachMasterStatusFilter.ALL.name) }
  var showCreateDialog by remember { mutableStateOf(false) }
  var editingCoach by remember { mutableStateOf<CoachMasterRecord?>(null) }
  var deletingCoach by remember { mutableStateOf<CoachMasterRecord?>(null) }

  val selectedCategory = remember(selectedCategoryName) {
    selectedCategoryName?.let { raw -> RakeCategory.entries.firstOrNull { it.name == raw } }
  }
  val selectedStatus = remember(selectedStatusName) {
    CoachMasterStatusFilter.entries.firstOrNull { it.name == selectedStatusName }
      ?: CoachMasterStatusFilter.ALL
  }

  val missingCount = remember(rakes, coachMaster, maintenanceDatesByRakeKey) {
    CoachMasterEngine.extractMissingCoachesFromRakes(
      rakes = rakes,
      existingCoaches = coachMaster,
      maintenanceByRakeKey = maintenanceDatesByRakeKey
    ).size
  }

  val inFormationCount = remember(coachMaster, coachAttachments) {
    coachMaster.count { coachAttachments.containsKey(it.id) }
  }
  val detachedCount = remember(coachMaster, inFormationCount) {
    (coachMaster.size - inFormationCount).coerceAtLeast(0)
  }
  val pohDueCount = remember(coachMaster) {
    coachMaster.count {
      val s = CoachMasterEngine.pohDueStatus(it.pohDueDate)
      s == CoachMasterEngine.PohDueStatus.OVERDUE || s == CoachMasterEngine.PohDueStatus.DUE_SOON
    }
  }
  val countByCategory = remember(coachMaster) {
    RakeCategory.entries.associateWith { cat -> coachMaster.count { it.rakeCategoryEnum == cat } }
  }

  val filteredCoaches = remember(coachMaster, coachAttachments, selectedCategory, selectedStatus, searchQuery) {
    coachMaster
      .filter { coach ->
        if (selectedCategory != null && coach.rakeCategoryEnum != selectedCategory) return@filter false
        val attachment = coachAttachments[coach.id]
        val statusMatch = when (selectedStatus) {
          CoachMasterStatusFilter.ALL -> true
          CoachMasterStatusFilter.IN_FORMATION -> attachment != null
          CoachMasterStatusFilter.DETACHED -> attachment == null
          CoachMasterStatusFilter.POH_DUE -> {
            val s = CoachMasterEngine.pohDueStatus(coach.pohDueDate)
            s == CoachMasterEngine.PohDueStatus.OVERDUE || s == CoachMasterEngine.PohDueStatus.DUE_SOON
          }
        }
        statusMatch && CoachMasterEngine.matchesQuery(coach, attachment, searchQuery)
      }
      .sortedWith(
        compareBy<CoachMasterRecord>(
          { if (coachAttachments.containsKey(it.id)) 1 else 0 },
          { it.rakeCategoryEnum.ordinal },
          { CoachMasterEngine.naturalSortKey(it.coachNumber) },
          { it.fullCoachNumber.uppercase() }
        )
      )
  }

  Box(
    modifier = modifier.fillMaxWidth(),
    contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
      modifier = Modifier
        .widthIn(max = 760.dp)
        .fillMaxSize()
        .testTag("coach_master_list"),
      contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // Summary Hero Card
      item(key = "coach_master_hero") {
        GlassTile(
          shape = RoundedCornerShape(24.dp),
          topColor = GlassSurfaceBright,
          bottomColor = GlassSurfaceMid,
          tintColor = DepotTeal.copy(alpha = 0.08f),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("coach_master_hero_card")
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
                  imageVector = Icons.Default.DirectionsRailway,
                  contentDescription = null,
                  tint = DepotTeal
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.coach_master_title),
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold,
                  maxLines = 2
                )
                Text(
                  text = stringResource(R.string.coach_master_subtitle),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2
                )
              }
            }

            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              GlassPillBadge(
                text = "${coachMaster.size} COACHES",
                tintColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                textColor = MaterialTheme.colorScheme.onPrimaryContainer,
                borderColor = RailwayCobalt
              )
              GlassPillBadge(
                text = "$inFormationCount IN FORMATION",
                tintColor = SignalEmeraldContainer.copy(alpha = 0.85f),
                textColor = SignalEmeraldOnContainer,
                borderColor = SignalEmerald
              )
              GlassPillBadge(
                text = "$detachedCount DETACHED",
                tintColor = SafetyAmberContainer.copy(alpha = 0.85f),
                textColor = SafetyAmberOnContainer,
                borderColor = SafetyAmber
              )
              if (pohDueCount > 0) {
                GlassPillBadge(
                  text = "$pohDueCount POH DUE",
                  tintColor = SignalCrimsonContainer.copy(alpha = 0.85f),
                  textColor = SignalCrimsonOnContainer,
                  borderColor = SignalCrimson
                )
              }
            }

            if (canEdit) {
              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Button(
                  onClick = { showCreateDialog = true },
                  enabled = !isBusy,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("coach_master_add_btn")
                ) {
                  Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.coach_master_add_button), fontWeight = FontWeight.Bold)
                }

                if (missingCount > 0) {
                  OutlinedButton(
                    onClick = onSyncFromRakes,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, DepotTeal.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DepotTealOnContainer),
                    modifier = Modifier
                      .heightIn(min = 48.dp)
                      .testTag("coach_master_sync_btn")
                  ) {
                    Icon(
                      imageVector = Icons.Default.Sync,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = stringResource(R.string.coach_master_sync_button, missingCount),
                      fontWeight = FontWeight.Bold
                    )
                  }
                }
              }
            }
          }
        }
      }

      // Search & Filters Card
      item(key = "coach_master_filters") {
        GlassTile(
          shape = RoundedCornerShape(22.dp),
          topColor = GlassSurfaceBright,
          bottomColor = GlassSurfaceMid,
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              placeholder = {
                Text(
                  text = stringResource(R.string.coach_master_search_placeholder),
                  maxLines = 2
                )
              },
              leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null) },
              trailingIcon = {
                if (searchQuery.isNotBlank()) {
                  IconButton(
                    onClick = { searchQuery = "" },
                    modifier = Modifier.size(48.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Default.Clear,
                      contentDescription = stringResource(R.string.coach_master_clear_search_cd)
                    )
                  }
                }
              },
              singleLine = true,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("coach_master_search_input")
            )

            // Status Filters
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              CoachMasterStatusFilter.entries.forEach { status ->
                val count = when (status) {
                  CoachMasterStatusFilter.ALL -> coachMaster.size
                  CoachMasterStatusFilter.IN_FORMATION -> inFormationCount
                  CoachMasterStatusFilter.DETACHED -> detachedCount
                  CoachMasterStatusFilter.POH_DUE -> pohDueCount
                }
                FilterChip(
                  selected = selectedStatus == status,
                  onClick = { selectedStatusName = status.name },
                  label = { Text("${status.label} ($count)", maxLines = 1) },
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("coach_master_status_${status.name.lowercase()}")
                )
              }
            }

            // Category Filters
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              FilterChip(
                selected = selectedCategory == null,
                onClick = { selectedCategoryName = null },
                label = { Text("All Types (${coachMaster.size})", maxLines = 1) },
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("coach_master_cat_all")
              )
              RakeCategory.entries.forEach { cat ->
                val count = countByCategory[cat] ?: 0
                FilterChip(
                  selected = selectedCategory == cat,
                  onClick = { selectedCategoryName = if (selectedCategory == cat) null else cat.name },
                  label = { Text("${cat.shortLabel} ($count)", maxLines = 1) },
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("coach_master_cat_${cat.name.lowercase()}")
                )
              }
            }
          }
        }
      }

      if (filteredCoaches.isEmpty()) {
        item(key = "coach_master_empty") {
          GlassTile(
            shape = RoundedCornerShape(22.dp),
            topColor = GlassSurfaceBright,
            bottomColor = GlassSurfaceMid,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("coach_master_empty_state")
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(
                imageVector = Icons.Default.DirectionsRailway,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp)
              )
              Text(
                text = stringResource(R.string.coach_master_empty_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
              )
              Text(
                text = stringResource(R.string.coach_master_empty_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
              )
            }
          }
        }
      } else {
        itemsIndexed(
          items = filteredCoaches,
          key = { index, coach -> "${coach.id.ifBlank { coach.coachNumber }}_$index" }
        ) { _, coach ->
          val attachment = coachAttachments[coach.id]
          CoachMasterCard(
            coach = coach,
            attachment = attachment,
            canEdit = canEdit,
            canDelete = canDelete,
            isBusy = isBusy,
            onEdit = { editingCoach = coach },
            onDelete = { deletingCoach = coach }
          )
        }
      }

      item(key = "coach_master_bottom_spacer") {
        Spacer(modifier = Modifier.height(24.dp))
      }
    }
  }

  if (showCreateDialog && canEdit) {
    CoachMasterEditorDialog(
      initialCoach = null,
      existingCoaches = coachMaster,
      isBusy = isBusy,
      onSave = { saved, isEdit ->
        onSaveCoach(saved, isEdit)
        showCreateDialog = false
      },
      onDismiss = { showCreateDialog = false }
    )
  }

  editingCoach?.takeIf { canEdit }?.let { target ->
    CoachMasterEditorDialog(
      initialCoach = target,
      existingCoaches = coachMaster,
      isBusy = isBusy,
      onSave = { saved, isEdit ->
        onSaveCoach(saved, isEdit)
        editingCoach = null
      },
      onDismiss = { editingCoach = null }
    )
  }

  deletingCoach?.takeIf { canDelete }?.let { target ->
    val attachment = coachAttachments[target.id]
    if (attachment != null) {
      AlertDialog(
        onDismissRequest = { deletingCoach = null },
        containerColor = GlassPopupSurface,
        icon = {
          Icon(
            imageVector = Icons.Default.WarningAmber,
            contentDescription = null,
            tint = SafetyAmber
          )
        },
        title = {
          Text(
            text = stringResource(R.string.coach_master_delete_blocked_title),
            fontWeight = FontWeight.Bold
          )
        },
        text = {
          Text(
            text = stringResource(
              R.string.coach_master_delete_blocked_message,
              target.displayTitle,
              attachment.rakeName,
              attachment.position
            ),
            style = MaterialTheme.typography.bodyMedium
          )
        },
        confirmButton = {
          Button(
            onClick = { deletingCoach = null },
            modifier = Modifier.heightIn(min = 48.dp)
          ) {
            Text("OK", fontWeight = FontWeight.Bold)
          }
        }
      )
    } else {
      AlertDialog(
        onDismissRequest = { deletingCoach = null },
        containerColor = GlassPopupSurface,
        title = {
          Text(
            text = stringResource(R.string.coach_master_delete_confirm_title),
            fontWeight = FontWeight.Bold
          )
        },
        text = {
          Text(
            text = stringResource(R.string.coach_master_delete_confirm_message, target.displayTitle),
            style = MaterialTheme.typography.bodyMedium
          )
        },
        confirmButton = {
          Button(
            onClick = {
              onDeleteCoach(target)
              deletingCoach = null
            },
            colors = ButtonDefaults.buttonColors(containerColor = SignalCrimson),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("coach_master_confirm_delete_btn")
          ) {
            Text(stringResource(R.string.rake_delete_action), fontWeight = FontWeight.Bold)
          }
        },
        dismissButton = {
          TextButton(
            onClick = { deletingCoach = null },
            modifier = Modifier.heightIn(min = 48.dp)
          ) {
            Text("Cancel")
          }
        }
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CoachMasterCard(
  coach: CoachMasterRecord,
  attachment: CoachAttachmentInfo?,
  canEdit: Boolean,
  canDelete: Boolean,
  isBusy: Boolean,
  onEdit: () -> Unit,
  onDelete: () -> Unit
) {
  val isDetached = attachment == null
  val pohStatus = remember(coach.pohDueDate) { CoachMasterEngine.pohDueStatus(coach.pohDueDate) }
  val accentColor = when {
    pohStatus == CoachMasterEngine.PohDueStatus.OVERDUE -> SignalCrimson
    isDetached -> SafetyAmber
    coach.coachRoleEnum.isDrivingCab -> RailwayCobalt
    coach.coachRoleEnum.isMotorized -> DepotTeal
    else -> MaterialTheme.colorScheme.outline
  }

  val lastPohText = remember(coach.lastPohDate, attachment?.effectiveLastPohDate) {
    val best = RakeScheduleEngine.maxIsoDate(coach.lastPohDate, attachment?.effectiveLastPohDate.orEmpty())
    RakeScheduleEngine.formatMaintenanceDate(best)
  }
  val pohDueText = remember(coach.pohDueDate) {
    RakeScheduleEngine.formatMaintenanceDate(coach.pohDueDate)
  }
  val lastIaText = remember(coach.lastIaDate) {
    RakeScheduleEngine.formatMaintenanceDate(coach.lastIaDate)
  }
  val lastIcText = remember(coach.lastIcDate) {
    RakeScheduleEngine.formatMaintenanceDate(coach.lastIcDate)
  }

  GlassTile(
    shape = RoundedCornerShape(20.dp),
    topColor = GlassSurfaceBright,
    bottomColor = GlassSurfaceMid,
    tintColor = accentColor.copy(alpha = 0.05f),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("coach_master_card_${coach.id}")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Text(
            text = coach.coachNumber,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            if (coach.fullCoachNumber.isNotBlank() && !coach.fullCoachNumber.equals(coach.coachNumber, ignoreCase = true)) {
              GlassPillBadge(
                text = "FULL: ${coach.fullCoachNumber}",
                tintColor = RailwayCobaltContainer.copy(alpha = 0.72f),
                textColor = RailwayCobaltOnContainer,
                borderColor = RailwayCobalt
              )
            }
            GlassPillBadge(
              text = coach.coachRoleEnum.code,
              tintColor = DepotTealContainer.copy(alpha = 0.78f),
              textColor = DepotTealOnContainer,
              borderColor = DepotTeal
            )
            GlassPillBadge(
              text = coach.rakeCategoryEnum.shortLabel.uppercase(),
              tintColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
              textColor = MaterialTheme.colorScheme.onSurfaceVariant,
              borderColor = MaterialTheme.colorScheme.outline
            )
            if (coach.altNumber.isNotBlank()) {
              GlassPillBadge(
                text = "ALT: ${coach.altNumber}",
                tintColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                borderColor = MaterialTheme.colorScheme.outlineVariant
              )
            }
            if (coach.make.isNotBlank()) {
              GlassPillBadge(
                text = coach.make.uppercase(),
                tintColor = DepotTealContainer.copy(alpha = 0.55f),
                textColor = DepotTealOnContainer,
                borderColor = DepotTeal.copy(alpha = 0.7f)
              )
            }
            if (coach.tcasFitted) {
              GlassPillBadge(
                text = "TCAS ✓",
                tintColor = SignalEmeraldContainer.copy(alpha = 0.88f),
                textColor = SignalEmeraldOnContainer,
                borderColor = SignalEmerald
              )
            }
            if (coach.endTag.isNotBlank()) {
              GlassPillBadge(
                text = "END: ${coach.endTag}",
                tintColor = SignalCrimsonContainer.copy(alpha = 0.55f),
                textColor = SignalCrimsonOnContainer,
                borderColor = SignalCrimson.copy(alpha = 0.7f)
              )
            }
          }
        }

        if (canEdit || canDelete) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            if (canEdit) {
              IconButton(
                onClick = onEdit,
                enabled = !isBusy,
                modifier = Modifier
                  .size(48.dp)
                  .testTag("coach_master_edit_btn_${coach.id}")
              ) {
                Icon(
                  imageVector = Icons.Default.Edit,
                  contentDescription = stringResource(R.string.coach_master_edit_cd, coach.coachNumber),
                  tint = RailwayCobalt,
                  modifier = Modifier.size(20.dp)
                )
              }
            }
            if (canDelete) {
              IconButton(
                onClick = onDelete,
                enabled = !isBusy,
                modifier = Modifier
                  .size(48.dp)
                  .testTag("coach_master_delete_btn_${coach.id}")
              ) {
                Icon(
                  imageVector = Icons.Default.Delete,
                  contentDescription = stringResource(R.string.coach_master_delete_cd, coach.coachNumber),
                  tint = if (isDetached) SignalCrimson else MaterialTheme.colorScheme.outline,
                  modifier = Modifier.size(20.dp)
                )
              }
            }
          }
        }
      }

      // Status Banner (Running in Rake vs Detached/Spare)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        if (attachment != null) {
          GlassPillBadge(
            text = "IN RAKE: ${attachment.rakeName} (#${attachment.position})",
            tintColor = SignalEmeraldContainer.copy(alpha = 0.85f),
            textColor = SignalEmeraldOnContainer,
            borderColor = SignalEmerald
          )
        } else {
          GlassPillBadge(
            text = stringResource(R.string.coach_master_detached_badge),
            tintColor = SafetyAmberContainer.copy(alpha = 0.90f),
            textColor = SafetyAmberOnContainer,
            borderColor = SafetyAmber
          )
        }

        if (pohStatus == CoachMasterEngine.PohDueStatus.OVERDUE) {
          GlassPillBadge(
            text = stringResource(R.string.coach_master_poh_overdue_badge),
            tintColor = SignalCrimsonContainer.copy(alpha = 0.90f),
            textColor = SignalCrimsonOnContainer,
            borderColor = SignalCrimson
          )
        } else if (pohStatus == CoachMasterEngine.PohDueStatus.DUE_SOON) {
          GlassPillBadge(
            text = stringResource(R.string.coach_master_poh_due_soon_badge),
            tintColor = SafetyAmberContainer.copy(alpha = 0.90f),
            textColor = SafetyAmberOnContainer,
            borderColor = SafetyAmber
          )
        }
      }

      // POH Dates Strip (Always visible)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        CoachDateMetricTile(
          label = stringResource(R.string.coach_master_last_poh_label),
          formattedDate = lastPohText,
          bgColor = RailwayCobaltContainer.copy(alpha = 0.45f),
          inkColor = RailwayCobaltOnContainer,
          borderColor = RailwayCobalt.copy(alpha = 0.45f),
          modifier = Modifier.weight(1f)
        )
        val dueBg = when (pohStatus) {
          CoachMasterEngine.PohDueStatus.OVERDUE -> SignalCrimsonContainer.copy(alpha = 0.72f)
          CoachMasterEngine.PohDueStatus.DUE_SOON -> SafetyAmberContainer.copy(alpha = 0.72f)
          else -> DepotTealContainer.copy(alpha = 0.45f)
        }
        val dueInk = when (pohStatus) {
          CoachMasterEngine.PohDueStatus.OVERDUE -> SignalCrimsonOnContainer
          CoachMasterEngine.PohDueStatus.DUE_SOON -> SafetyAmberOnContainer
          else -> DepotTealOnContainer
        }
        val dueBorder = when (pohStatus) {
          CoachMasterEngine.PohDueStatus.OVERDUE -> SignalCrimson
          CoachMasterEngine.PohDueStatus.DUE_SOON -> SafetyAmber
          else -> DepotTeal.copy(alpha = 0.45f)
        }
        CoachDateMetricTile(
          label = stringResource(R.string.coach_master_poh_due_label),
          formattedDate = pohDueText,
          bgColor = dueBg,
          inkColor = dueInk,
          borderColor = dueBorder,
          modifier = Modifier.weight(1f)
        )
      }

      // Detached Coach: Prominently show Last IA & Last IC dates
      if (isDetached) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = SafetyAmberContainer.copy(alpha = 0.35f),
          border = BorderStroke(1.dp, SafetyAmber.copy(alpha = 0.50f)),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("coach_master_detached_dates_${coach.id}")
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Text(
              text = stringResource(R.string.coach_master_detached_maint_title),
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = SafetyAmberOnContainer
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              CoachDateMetricTile(
                label = stringResource(R.string.coach_master_last_ia_label),
                formattedDate = lastIaText,
                bgColor = RailwayCobaltContainer.copy(alpha = 0.55f),
                inkColor = RailwayCobaltOnContainer,
                borderColor = RailwayCobalt.copy(alpha = 0.50f),
                modifier = Modifier.weight(1f)
              )
              CoachDateMetricTile(
                label = stringResource(R.string.coach_master_last_ic_label),
                formattedDate = lastIcText,
                bgColor = SignalEmeraldContainer.copy(alpha = 0.55f),
                inkColor = SignalEmeraldOnContainer,
                borderColor = SignalEmerald.copy(alpha = 0.50f),
                modifier = Modifier.weight(1f)
              )
            }
          }
        }
      }

      if (coach.remarks.isNotBlank()) {
        Text(
          text = coach.remarks,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }
  }
}

@Composable
private fun CoachDateMetricTile(
  label: String,
  formattedDate: String,
  bgColor: Color,
  inkColor: Color,
  borderColor: Color,
  modifier: Modifier = Modifier
) {
  val hasDate = formattedDate.isNotBlank()
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = if (hasDate) bgColor else GlassSurfaceSoft,
    border = BorderStroke(
      1.dp,
      if (hasDate) borderColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    ),
    modifier = modifier
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Text(
        text = label.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.ExtraBold,
        color = if (hasDate) inkColor else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1
      )
      Text(
        text = if (hasDate) formattedDate else stringResource(R.string.rake_maintenance_not_recorded),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = if (hasDate) FontWeight.Bold else FontWeight.Normal,
        color = if (hasDate) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 1
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CoachMasterEditorDialog(
  initialCoach: CoachMasterRecord?,
  existingCoaches: List<CoachMasterRecord>,
  isBusy: Boolean,
  onSave: (CoachMasterRecord, Boolean) -> Unit,
  onDismiss: () -> Unit
) {
  val isEdit = initialCoach != null
  var coachNumber by remember(initialCoach) { mutableStateOf(initialCoach?.coachNumber.orEmpty()) }
  var fullCoachNumber by remember(initialCoach) { mutableStateOf(initialCoach?.fullCoachNumber.orEmpty()) }
  var selectedCategory by remember(initialCoach) {
    mutableStateOf(initialCoach?.rakeCategoryEnum ?: RakeCategory.EMU_3PHASE_12CAR)
  }
  var selectedRole by remember(initialCoach) {
    mutableStateOf(initialCoach?.coachRoleEnum ?: CoachRole.TC)
  }
  var altNumber by remember(initialCoach) { mutableStateOf(initialCoach?.altNumber.orEmpty()) }
  var make by remember(initialCoach) { mutableStateOf(initialCoach?.make.orEmpty()) }
  var tcasFitted by remember(initialCoach) { mutableStateOf(initialCoach?.tcasFitted ?: false) }
  var endTag by remember(initialCoach) { mutableStateOf(initialCoach?.endTag.orEmpty()) }
  var lastPohDate by remember(initialCoach) { mutableStateOf(RakeScheduleEngine.normalizeIsoDate(initialCoach?.lastPohDate)) }
  var pohDueDate by remember(initialCoach) { mutableStateOf(RakeScheduleEngine.normalizeIsoDate(initialCoach?.pohDueDate)) }
  var lastIaDate by remember(initialCoach) { mutableStateOf(RakeScheduleEngine.normalizeIsoDate(initialCoach?.lastIaDate)) }
  var lastIcDate by remember(initialCoach) { mutableStateOf(RakeScheduleEngine.normalizeIsoDate(initialCoach?.lastIcDate)) }
  var remarks by remember(initialCoach) { mutableStateOf(initialCoach?.remarks.orEmpty()) }
  var roleExpanded by remember { mutableStateOf(false) }
  var endExpanded by remember { mutableStateOf(false) }
  var pickingField by remember { mutableStateOf<CoachDateField?>(null) }

  val duplicateMatch = remember(coachNumber, fullCoachNumber, existingCoaches, initialCoach) {
    val candidate = CoachMasterRecord(
      id = initialCoach?.id.orEmpty(),
      coachNumber = coachNumber.trim(),
      fullCoachNumber = fullCoachNumber.trim()
    )
    CoachMasterEngine.findDuplicate(
      candidate = candidate,
      existingCoaches = existingCoaches,
      ignoreId = initialCoach?.id.orEmpty()
    )
  }

  val canSubmit = coachNumber.trim().isNotBlank() && duplicateMatch == null && !isBusy

  Dialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      decorFitsSystemWindows = true
    )
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 14.dp, vertical = 20.dp),
      contentAlignment = Alignment.Center
    ) {
      val maxDialogHeight = (maxHeight * 0.84f).coerceAtLeast(320.dp)
      Surface(
        shape = RoundedCornerShape(26.dp),
        color = GlassPopupSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        tonalElevation = 8.dp,
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 640.dp)
          .heightIn(max = maxDialogHeight)
          .testTag("coach_master_editor_dialog")
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Text(
              text = stringResource(
                if (isEdit) R.string.coach_master_edit_title else R.string.coach_master_create_title
              ),
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold
            )
            Text(
              text = "If short number repeats (e.g. 26B), enter the Full Coach No. (e.g. 401026B vs 104626B).",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          HorizontalDivider()

          Column(
            modifier = Modifier
              .weight(1f, fill = false)
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            if (duplicateMatch != null) {
              Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("coach_master_duplicate_warning")
              ) {
                Text(
                  text = "Duplicate detected: matches existing coach ${duplicateMatch.displayTitle} (${duplicateMatch.rakeCategoryEnum.shortLabel}). Enter a unique Full Coach Number to differentiate.",
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.padding(12.dp)
                )
              }
            }

            OutlinedTextField(
              value = coachNumber,
              onValueChange = { coachNumber = it.take(24) },
              label = { Text("Coach Number * (Short / Display)", maxLines = 1) },
              placeholder = { Text("e.g. 26B, 61B, 188396") },
              isError = duplicateMatch != null,
              singleLine = true,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("coach_master_input_number")
            )

            OutlinedTextField(
              value = fullCoachNumber,
              onValueChange = { fullCoachNumber = it.take(32) },
              label = { Text("Full Coach Number (Unique Key)", maxLines = 1) },
              placeholder = { Text("e.g. 401026B, 104626B, 038161") },
              supportingText = {
                Text("Required when two coaches share the same short number (e.g. 26B).")
              },
              isError = duplicateMatch != null,
              singleLine = true,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("coach_master_input_full_number")
            )

            Text(
              text = "Rake Type / Category",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              RakeCategory.entries.forEach { cat ->
                FilterChip(
                  selected = selectedCategory == cat,
                  onClick = { selectedCategory = cat },
                  label = { Text(cat.label, maxLines = 1) },
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("coach_master_editor_cat_${cat.name.lowercase()}")
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              ExposedDropdownMenuBox(
                expanded = roleExpanded,
                onExpandedChange = { roleExpanded = it },
                modifier = Modifier.weight(1f)
              ) {
                OutlinedTextField(
                  value = "${selectedRole.code} — ${selectedRole.label}",
                  onValueChange = {},
                  readOnly = true,
                  label = { Text("Coach Role", maxLines = 1) },
                  trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleExpanded) },
                  singleLine = true,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .testTag("coach_master_input_role")
                )
                ExposedDropdownMenu(
                  expanded = roleExpanded,
                  onDismissRequest = { roleExpanded = false },
                  containerColor = GlassPopupSurface
                ) {
                  CoachRole.entries.forEach { role ->
                    DropdownMenuItem(
                      text = { Text("${role.code} — ${role.label}") },
                      onClick = {
                        selectedRole = role
                        roleExpanded = false
                      }
                    )
                  }
                }
              }

              ExposedDropdownMenuBox(
                expanded = endExpanded,
                onExpandedChange = { endExpanded = it },
                modifier = Modifier.weight(0.7f)
              ) {
                OutlinedTextField(
                  value = endTag,
                  onValueChange = {},
                  readOnly = true,
                  label = { Text("End Tag", maxLines = 1) },
                  placeholder = { Text("None") },
                  trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = endExpanded) },
                  singleLine = true,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .testTag("coach_master_input_end")
                )
                ExposedDropdownMenu(
                  expanded = endExpanded,
                  onDismissRequest = { endExpanded = false },
                  containerColor = GlassPopupSurface
                ) {
                  listOf("", "KZJ", "SC").forEach { option ->
                    DropdownMenuItem(
                      text = { Text(option.ifBlank { "None" }) },
                      onClick = {
                        endTag = option
                        endExpanded = false
                      }
                    )
                  }
                }
              }
            }

            OutlinedTextField(
              value = altNumber,
              onValueChange = { altNumber = it.take(24) },
              label = { Text("Alt / Old No. (Optional)", maxLines = 1) },
              placeholder = { Text("e.g. 4B, 13B") },
              singleLine = true,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("coach_master_input_alt")
            )

            Text(
              text = "Coach Make (Optional)",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              listOf("" to "None", "ICF" to "ICF", "RCF" to "RCF", "MCF" to "MCF").forEach { (value, label) ->
                FilterChip(
                  selected = make.equals(value, ignoreCase = true),
                  onClick = { make = value },
                  label = { Text(label, maxLines = 1) },
                  modifier = Modifier.heightIn(min = 48.dp)
                )
              }
            }

            Surface(
              shape = RoundedCornerShape(14.dp),
              color = GlassSurfaceSoft,
              border = BorderStroke(
                1.dp,
                if (tcasFitted) SignalEmerald.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
              ),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "TCAS / Kavach Fitted",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                  )
                  Text(
                    text = "Auto-applies when this coach is selected in a formation",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                Switch(
                  checked = tcasFitted,
                  onCheckedChange = { tcasFitted = it },
                  modifier = Modifier.testTag("coach_master_input_tcas")
                )
              }
            }

            // POH & Maintenance Dates Section
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = GlassSurfaceSoft,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Text(
                  text = "POH & Maintenance Dates",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold
                )
                CoachDatePickerRow(
                  label = stringResource(R.string.coach_master_last_poh_label),
                  isoDate = lastPohDate,
                  accentColor = RailwayCobalt,
                  testTag = "coach_master_last_poh_btn",
                  onPick = { pickingField = CoachDateField.LAST_POH },
                  onClear = { lastPohDate = "" }
                )
                CoachDatePickerRow(
                  label = stringResource(R.string.coach_master_poh_due_label),
                  isoDate = pohDueDate,
                  accentColor = SignalCrimson,
                  testTag = "coach_master_poh_due_btn",
                  onPick = { pickingField = CoachDateField.POH_DUE },
                  onClear = { pohDueDate = "" }
                )
                CoachDatePickerRow(
                  label = stringResource(R.string.coach_master_last_ia_label),
                  isoDate = lastIaDate,
                  accentColor = DepotTeal,
                  testTag = "coach_master_last_ia_btn",
                  onPick = { pickingField = CoachDateField.LAST_IA },
                  onClear = { lastIaDate = "" }
                )
                CoachDatePickerRow(
                  label = stringResource(R.string.coach_master_last_ic_label),
                  isoDate = lastIcDate,
                  accentColor = SafetyAmber,
                  testTag = "coach_master_last_ic_btn",
                  onPick = { pickingField = CoachDateField.LAST_IC },
                  onClear = { lastIcDate = "" }
                )
              }
            }

            OutlinedTextField(
              value = remarks,
              onValueChange = { remarks = it.take(300) },
              label = { Text("Remarks (Optional)") },
              maxLines = 3,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("coach_master_input_remarks")
            )
          }

          HorizontalDivider()
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
          ) {
            TextButton(
              onClick = onDismiss,
              enabled = !isBusy,
              modifier = Modifier.heightIn(min = 48.dp)
            ) {
              Text("Cancel")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
              onClick = {
                val record = CoachMasterRecord(
                  id = initialCoach?.id.orEmpty(),
                  userId = initialCoach?.userId.orEmpty(),
                  coachNumber = coachNumber.trim(),
                  fullCoachNumber = fullCoachNumber.trim(),
                  coachType = selectedRole.name,
                  rakeCategory = selectedCategory.name,
                  altNumber = altNumber.trim(),
                  make = make.trim(),
                  tcasFitted = tcasFitted,
                  endTag = endTag.trim(),
                  lastPohDate = RakeScheduleEngine.normalizeIsoDate(lastPohDate),
                  pohDueDate = RakeScheduleEngine.normalizeIsoDate(pohDueDate),
                  lastIaDate = RakeScheduleEngine.normalizeIsoDate(lastIaDate),
                  lastIcDate = RakeScheduleEngine.normalizeIsoDate(lastIcDate),
                  remarks = remarks.trim()
                )
                onSave(record, isEdit)
              },
              enabled = canSubmit,
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("coach_master_save_btn")
            ) {
              Text(stringResource(R.string.coach_master_save_button), fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }

  pickingField?.let { field ->
    val currentIso = when (field) {
      CoachDateField.LAST_POH -> lastPohDate
      CoachDateField.POH_DUE -> pohDueDate
      CoachDateField.LAST_IA -> lastIaDate
      CoachDateField.LAST_IC -> lastIcDate
    }
    val initialDate = runCatching { LocalDate.parse(currentIso) }.getOrElse { LocalDate.now() }
    val initialMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
      onDismissRequest = { pickingField = null },
      confirmButton = {
        TextButton(
          onClick = {
            datePickerState.selectedDateMillis?.let { millis ->
              val pickedIso = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()
              when (field) {
                CoachDateField.LAST_POH -> lastPohDate = pickedIso
                CoachDateField.POH_DUE -> pohDueDate = pickedIso
                CoachDateField.LAST_IA -> lastIaDate = pickedIso
                CoachDateField.LAST_IC -> lastIcDate = pickedIso
              }
            }
            pickingField = null
          },
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("OK", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { pickingField = null },
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("Cancel")
        }
      }
    ) {
      DatePicker(state = datePickerState)
    }
  }
}

@Composable
private fun CoachDatePickerRow(
  label: String,
  isoDate: String,
  accentColor: Color,
  testTag: String,
  onPick: () -> Unit,
  onClear: () -> Unit
) {
  val displayText = remember(isoDate) { RakeScheduleEngine.formatMaintenanceDate(isoDate) }
  val hasDate = displayText.isNotBlank()
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(
      1.dp,
      if (hasDate) accentColor.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
    ),
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .clickable(onClick = onPick)
      .testTag(testTag)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Icon(
        imageVector = Icons.Default.CalendarMonth,
        contentDescription = null,
        tint = if (hasDate) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp)
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = if (hasDate) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
          text = if (hasDate) displayText else stringResource(R.string.rake_editor_select_date_placeholder),
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = if (hasDate) FontWeight.SemiBold else FontWeight.Normal,
          color = if (hasDate) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
      if (hasDate) {
        IconButton(
          onClick = onClear,
          modifier = Modifier.size(48.dp)
        ) {
          Icon(
            imageVector = Icons.Default.Clear,
            contentDescription = stringResource(R.string.rake_editor_clear_date_cd, label),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
          )
        }
      }
    }
  }
}
