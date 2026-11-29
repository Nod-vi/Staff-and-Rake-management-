package com.example.ui.components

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RailwayAlert
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Train
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ShiftHandoverEngine
import com.example.model.ShiftHandoverRecord
import com.example.model.ShiftNotePriority
import com.example.model.ShiftType
import com.example.model.ShuntingInstructionRecord
import com.example.model.UserRole
import com.example.ui.theme.DepotTeal
import com.example.ui.theme.DepotTealContainer
import com.example.ui.theme.DepotTealOnContainer
import com.example.ui.theme.GlassIconOrb
import com.example.ui.theme.GlassPillBadge
import com.example.ui.theme.GlassSurfaceBright
import com.example.ui.theme.GlassSurfaceMid
import com.example.ui.theme.GlassSurfaceSoft
import com.example.ui.theme.GlassTile
import com.example.ui.theme.NavyInk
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
import com.example.ui.theme.SteelSecondaryInk
import com.google.firebase.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val HANDOVER_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy")
private val HANDOVER_SHORT_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM")
private val HANDOVER_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a")

private enum class HandoverFilterTab(val label: String) {
  INCOMING("For This Shift"),
  OUTGOING("Outgoing"),
  RECENT("Recent Log")
}

private enum class ShiftInchargeShuntingTab(val label: String) {
  THIS_SHIFT("This Shift"),
  NEXT_SHIFT("Next Shift"),
  UPCOMING("All Today / Upcoming")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShiftHandoverLogCard(
  handovers: List<ShiftHandoverRecord>,
  activeShiftDate: LocalDate,
  activeShift: ShiftType,
  userRole: UserRole,
  currentActorUid: String,
  activeShiftInchargeName: String = "",
  isBusy: Boolean = false,
  onAddHandover: (LocalDate, ShiftType, ShiftNotePriority, String, String) -> Unit,
  onAcknowledgeHandover: (ShiftHandoverRecord, String) -> Unit,
  onForwardHandover: (ShiftHandoverRecord, LocalDate, ShiftType, String) -> Unit = { _, _, _, _ -> },
  onDeleteHandover: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  val canManageAll = userRole == UserRole.SSE || userRole == UserRole.ADMIN
  val outgoingPair = remember(activeShiftDate, activeShift) {
    ShiftHandoverEngine.previousShiftDateAndType(activeShiftDate, activeShift)
  }
  val nextShiftType = remember(activeShift) { ShiftHandoverEngine.nextShift(activeShift) }

  val incomingNotes = remember(handovers, activeShiftDate, activeShift) {
    handovers.filter {
      ShiftHandoverEngine.isHandoverActiveForShift(it, activeShiftDate, activeShift)
    }.sortedWith(
      compareBy<ShiftHandoverRecord> { it.isCompleted }
        .thenByDescending { it.createdAt?.seconds ?: 0L }
    )
  }
  val outgoingNotes = remember(handovers, activeShiftDate, activeShift) {
    handovers.filter {
      ShiftHandoverEngine.isHandoverOutgoingForShift(it, activeShiftDate, activeShift)
    }
  }
  val pendingIncomingCount = remember(incomingNotes) { incomingNotes.count { !it.isCompleted } }
  val autoCarriedCount = remember(incomingNotes, activeShiftDate, activeShift) {
    incomingNotes.count { ShiftHandoverEngine.isHandoverAutoCarriedForward(it, activeShiftDate, activeShift) }
  }

  var selectedTab by rememberSaveable {
    mutableStateOf(if (canManageAll) HandoverFilterTab.RECENT else HandoverFilterTab.INCOMING)
  }
  var showComposeDialog by remember { mutableStateOf(false) }

  val visibleNotes = remember(selectedTab, incomingNotes, outgoingNotes, handovers) {
    when (selectedTab) {
      HandoverFilterTab.INCOMING -> incomingNotes
      HandoverFilterTab.OUTGOING -> outgoingNotes
      HandoverFilterTab.RECENT -> handovers.take(20)
    }
  }

  GlassTile(
    shape = RoundedCornerShape(24.dp),
    topColor = GlassSurfaceBright,
    bottomColor = GlassSurfaceMid,
    tintColor = RailwayCobaltContainer.copy(alpha = 0.16f),
    modifier = modifier
      .fillMaxWidth()
      .testTag("shift_handover_card")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // Header Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        GlassIconOrb(
          shape = RoundedCornerShape(14.dp),
          tintColor = RailwayCobaltContainer.copy(alpha = 0.72f),
          modifier = Modifier.size(44.dp)
        ) {
          Icon(
            imageVector = Icons.Default.SwapHoriz,
            contentDescription = null,
            tint = RailwayCobaltOnContainer,
            modifier = Modifier.size(24.dp)
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.handover_card_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = NavyInk
          )
          Text(
            text = stringResource(R.string.handover_card_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = SteelSecondaryInk
          )
        }
        Button(
          onClick = { showComposeDialog = true },
          enabled = !isBusy,
          shape = RoundedCornerShape(14.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          colors = ButtonDefaults.buttonColors(containerColor = RailwayCobalt),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("shift_handover_add_button")
        ) {
          Icon(
            imageVector = Icons.Default.Add,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
          )
          Spacer(Modifier.width(4.dp))
          Text(
            text = stringResource(R.string.handover_add_button),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
          )
        }
      }

      // Live Handover Direction Badges
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        GlassPillBadge(
          text = "Current: ${activeShift.code} → ${nextShiftType.code}",
          tintColor = DepotTealContainer.copy(alpha = 0.75f),
          textColor = DepotTealOnContainer
        )
        if (pendingIncomingCount > 0) {
          GlassPillBadge(
            text = if (autoCarriedCount > 0) {
              "$pendingIncomingCount Pending ($autoCarriedCount Carried Forward)"
            } else {
              "$pendingIncomingCount Pending from ${outgoingPair.second.code}"
            },
            tintColor = SafetyAmberContainer.copy(alpha = 0.9f),
            textColor = SafetyAmberOnContainer,
            borderColor = SafetyAmber
          )
        } else if (incomingNotes.isNotEmpty()) {
          GlassPillBadge(
            text = "${incomingNotes.size} Completed",
            tintColor = SignalEmeraldContainer.copy(alpha = 0.85f),
            textColor = SignalEmeraldOnContainer
          )
        }
      }

      // Filter Chips
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        HandoverFilterTab.entries.forEach { tab ->
          val count = when (tab) {
            HandoverFilterTab.INCOMING -> incomingNotes.size
            HandoverFilterTab.OUTGOING -> outgoingNotes.size
            HandoverFilterTab.RECENT -> handovers.size
          }
          FilterChip(
            selected = selectedTab == tab,
            onClick = { selectedTab = tab },
            label = {
              Text(
                text = "${tab.label} ($count)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Medium
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = RailwayCobalt,
              selectedLabelColor = Color.White
            ),
            modifier = Modifier
              .heightIn(min = 40.dp)
              .testTag("shift_handover_tab_${tab.name.lowercase()}")
          )
        }
      }

      // Notes List or Empty State
      if (visibleNotes.isEmpty()) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = GlassSurfaceSoft,
          border = BorderStroke(1.dp, RailwayCobalt.copy(alpha = 0.14f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = when (selectedTab) {
              HandoverFilterTab.INCOMING -> stringResource(R.string.handover_empty_incoming, activeShift.code)
              HandoverFilterTab.OUTGOING -> stringResource(R.string.handover_empty_outgoing, activeShift.code)
              HandoverFilterTab.RECENT -> stringResource(R.string.handover_empty_all)
            },
            style = MaterialTheme.typography.bodySmall,
            color = SteelSecondaryInk,
            modifier = Modifier.padding(14.dp)
          )
        }
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          visibleNotes.forEach { record ->
            ShiftHandoverItemRow(
              record = record,
              isAutoCarriedForward = ShiftHandoverEngine.isHandoverAutoCarriedForward(
                record = record,
                activeShiftDate = activeShiftDate,
                activeShift = activeShift
              ),
              canForward = ShiftHandoverEngine.canForwardHandover(
                record = record,
                activeShiftDate = activeShiftDate,
                activeShift = activeShift
              ),
              nextShiftCode = nextShiftType.code,
              canDelete = canManageAll || (currentActorUid.isNotBlank() && record.createdByUid == currentActorUid),
              isBusy = isBusy,
              onAcknowledge = { onAcknowledgeHandover(record, activeShiftInchargeName) },
              onForward = { onForwardHandover(record, activeShiftDate, activeShift, activeShiftInchargeName) },
              onDelete = { onDeleteHandover(record.id) }
            )
          }
        }
      }
    }
  }

  if (showComposeDialog) {
    ShiftHandoverComposeDialog(
      defaultDate = activeShiftDate,
      defaultFromShift = activeShift,
      allowDateShiftPick = canManageAll,
      activeShiftInchargeName = activeShiftInchargeName,
      onDismiss = { showComposeDialog = false },
      onSave = { date, fromShift, priority, note ->
        showComposeDialog = false
        onAddHandover(date, fromShift, priority, note, activeShiftInchargeName)
      }
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShiftHandoverItemRow(
  record: ShiftHandoverRecord,
  isAutoCarriedForward: Boolean,
  canForward: Boolean,
  nextShiftCode: String,
  canDelete: Boolean,
  isBusy: Boolean,
  onAcknowledge: () -> Unit,
  onForward: () -> Unit,
  onDelete: () -> Unit
) {
  val (priorityBg, priorityFg, priorityBorder) = priorityPalette(record.priorityEnum)
  val formattedDate = remember(record.date) { formatIsoDateShort(record.date) }
  val formattedFwdDate = remember(record.forwardedToDate) {
    if (record.forwardedToDate.isNotBlank()) formatIsoDateShort(record.forwardedToDate) else ""
  }
  val formattedTime = remember(record.createdAt) { formatTimestampTime(record.createdAt) }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = if (record.isCompleted) {
      SignalEmeraldContainer.copy(alpha = 0.24f)
    } else {
      Color.White.copy(alpha = 0.84f)
    },
    border = BorderStroke(
      width = if ((record.priorityEnum == ShiftNotePriority.URGENT || isAutoCarriedForward) && !record.isCompleted) 1.5.dp else 1.dp,
      color = when {
        record.isCompleted -> SignalEmerald.copy(alpha = 0.5f)
        record.priorityEnum == ShiftNotePriority.URGENT -> SignalCrimson.copy(alpha = 0.65f)
        isAutoCarriedForward -> SafetyAmber.copy(alpha = 0.75f)
        else -> RailwayCobalt.copy(alpha = 0.16f)
      }
    ),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("shift_handover_item_${record.id}")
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
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier.weight(1f)
        ) {
          GlassPillBadge(
            text = "${record.fromShiftEnum.code} → ${record.toShiftEnum.code}",
            tintColor = RailwayCobaltContainer.copy(alpha = 0.78f),
            textColor = RailwayCobaltOnContainer
          )
          GlassPillBadge(
            text = formattedDate,
            tintColor = GlassSurfaceSoft,
            textColor = NavyInk
          )
          if (record.priorityEnum != ShiftNotePriority.NORMAL) {
            GlassPillBadge(
              text = record.priorityEnum.label.uppercase(),
              tintColor = priorityBg,
              textColor = priorityFg,
              borderColor = priorityBorder
            )
          }
          if (isAutoCarriedForward) {
            GlassPillBadge(
              text = stringResource(R.string.handover_auto_carried_badge),
              tintColor = SafetyAmberContainer.copy(alpha = 0.92f),
              textColor = SafetyAmberOnContainer,
              borderColor = SafetyAmber
            )
          }
          if (record.isExplicitlyForwarded) {
            val fwdShiftCode = record.forwardedToShiftEnum?.code.orEmpty()
            GlassPillBadge(
              text = "Forwarded → $formattedFwdDate ($fwdShiftCode)",
              tintColor = DepotTealContainer.copy(alpha = 0.85f),
              textColor = DepotTealOnContainer,
              borderColor = DepotTeal
            )
          }
        }
        if (canDelete) {
          IconButton(
            onClick = onDelete,
            enabled = !isBusy,
            modifier = Modifier
              .size(48.dp)
              .testTag("shift_handover_delete_${record.id}")
          ) {
            Icon(
              imageVector = Icons.Default.DeleteOutline,
              contentDescription = stringResource(R.string.handover_delete_cd),
              tint = SignalCrimson,
              modifier = Modifier.size(20.dp)
            )
          }
        }
      }

      Text(
        text = record.note,
        style = MaterialTheme.typography.bodyMedium,
        color = NavyInk
      )

      HorizontalDivider(color = RailwayCobalt.copy(alpha = 0.1f))

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "From: ${record.createdByName}" + if (formattedTime.isNotBlank()) " · $formattedTime" else "",
            style = MaterialTheme.typography.labelSmall,
            color = SteelSecondaryInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          if (record.isExplicitlyForwarded && record.forwardedByName.isNotBlank()) {
            Text(
              text = "Forwarded by ${record.forwardedByName}",
              style = MaterialTheme.typography.labelSmall,
              color = DepotTealOnContainer
            )
          }
          if (record.isCompleted) {
            Text(
              text = "Completed by ${record.acknowledgedByName.ifBlank { "Shift Incharge" }}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = SignalEmeraldOnContainer
            )
          }
        }

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedButton(
            onClick = onAcknowledge,
            enabled = !isBusy,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            border = BorderStroke(
              1.dp,
              if (record.isCompleted) SteelSecondaryInk.copy(alpha = 0.4f) else SignalEmerald
            ),
            colors = ButtonDefaults.outlinedButtonColors(
              contentColor = if (record.isCompleted) SteelSecondaryInk else SignalEmeraldOnContainer
            ),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("shift_handover_ack_${record.id}")
          ) {
            Icon(
              imageVector = if (record.isCompleted) Icons.AutoMirrored.Filled.Assignment else Icons.Default.CheckCircle,
              contentDescription = null,
              tint = if (record.isCompleted) SteelSecondaryInk else SignalEmerald,
              modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
              text = stringResource(if (record.isCompleted) R.string.handover_reopen_button else R.string.handover_ack_button),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold
            )
          }

          if (canForward) {
            OutlinedButton(
              onClick = onForward,
              enabled = !isBusy,
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
              border = BorderStroke(1.dp, RailwayCobalt),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = RailwayCobaltOnContainer),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("shift_handover_forward_${record.id}")
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = RailwayCobalt,
                modifier = Modifier.size(16.dp)
              )
              Spacer(Modifier.width(4.dp))
              Text(
                text = stringResource(R.string.handover_forward_button, nextShiftCode),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ShiftHandoverComposeDialog(
  defaultDate: LocalDate,
  defaultFromShift: ShiftType,
  allowDateShiftPick: Boolean,
  activeShiftInchargeName: String,
  onDismiss: () -> Unit,
  onSave: (LocalDate, ShiftType, ShiftNotePriority, String) -> Unit
) {
  var selectedDate by remember { mutableStateOf(defaultDate) }
  var selectedFromShift by remember {
    mutableStateOf(
      if (defaultFromShift in ShiftHandoverEngine.OPERATIONAL_SHIFTS) defaultFromShift else ShiftType.SHIFT_06_14
    )
  }
  var selectedPriority by remember { mutableStateOf(ShiftNotePriority.NORMAL) }
  var noteText by remember { mutableStateOf("") }
  var showDatePicker by remember { mutableStateOf(false) }

  val targetToShift = ShiftHandoverEngine.nextShift(selectedFromShift)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = stringResource(R.string.handover_dialog_title),
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold
        )
        Text(
          text = "${selectedDate.format(HANDOVER_DATE_FMT)} · ${selectedFromShift.code} → ${targetToShift.code} Shift",
          style = MaterialTheme.typography.bodySmall,
          color = RailwayCobalt,
          fontWeight = FontWeight.SemiBold
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (activeShiftInchargeName.isNotBlank()) {
          GlassPillBadge(
            text = "Posting as: $activeShiftInchargeName",
            tintColor = DepotTealContainer.copy(alpha = 0.78f),
            textColor = DepotTealOnContainer
          )
        }

        if (allowDateShiftPick) {
          DateQuickSelectorRow(
            date = selectedDate,
            onDateChange = { selectedDate = it },
            onOpenCalendar = { showDatePicker = true }
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            ShiftHandoverEngine.OPERATIONAL_SHIFTS.forEach { shift ->
              FilterChip(
                selected = selectedFromShift == shift,
                onClick = { selectedFromShift = shift },
                label = { Text("${shift.code} → ${ShiftHandoverEngine.nextShift(shift).code}") }
              )
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Priority",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = SteelSecondaryInk
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            ShiftNotePriority.entries.forEach { priority ->
              val (bg, fg, _) = priorityPalette(priority)
              FilterChip(
                selected = selectedPriority == priority,
                onClick = { selectedPriority = priority },
                label = { Text(priority.label) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = bg,
                  selectedLabelColor = fg
                ),
                modifier = Modifier.testTag("shift_handover_priority_${priority.name.lowercase()}")
              )
            }
          }
        }

        OutlinedTextField(
          value = noteText,
          onValueChange = { if (it.length <= 1000) noteText = it },
          label = { Text(stringResource(R.string.handover_note_label)) },
          placeholder = { Text(stringResource(R.string.handover_note_placeholder)) },
          minLines = 4,
          maxLines = 7,
          supportingText = { Text("${noteText.length}/1000") },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("shift_handover_note_input")
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(selectedDate, selectedFromShift, selectedPriority, noteText.trim()) },
        enabled = noteText.trim().isNotEmpty(),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("shift_handover_save_button")
      ) {
        Text(stringResource(R.string.handover_save_button))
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

  if (showDatePicker) {
    LocalDatePickerDialog(
      initialDate = selectedDate,
      onDismiss = { showDatePicker = false },
      onConfirm = { picked ->
        selectedDate = picked
        showDatePicker = false
      }
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShuntingInstructionsCard(
  instructions: List<ShuntingInstructionRecord>,
  activeShiftDate: LocalDate,
  activeShift: ShiftType,
  canManageInstructions: Boolean,
  activeShiftInchargeName: String = "",
  isBusy: Boolean = false,
  onSaveInstruction: (LocalDate, ShiftType, ShiftNotePriority, String, String) -> Unit = { _, _, _, _, _ -> },
  onToggleCompleted: (ShuntingInstructionRecord, String) -> Unit = { _, _ -> },
  onForwardInstruction: (ShuntingInstructionRecord, LocalDate, ShiftType, String) -> Unit = { _, _, _, _ -> },
  onDeleteInstruction: (String) -> Unit = {},
  modifier: Modifier = Modifier
) {
  val nextPair = remember(activeShiftDate, activeShift) {
    ShiftHandoverEngine.nextShiftDateAndType(activeShiftDate, activeShift)
  }

  // SSE / Admin Date + Shift filter state
  var filterDate by remember { mutableStateOf(activeShiftDate) }
  var filterShift by remember { mutableStateOf<ShiftType?>(null) } // null = all 3 shifts on filterDate
  var showFilterCalendar by remember { mutableStateOf(false) }

  // ShiftIncharge quick tab state
  var siTab by rememberSaveable { mutableStateOf(ShiftInchargeShuntingTab.THIS_SHIFT) }

  // Editor dialog state (SSE / Admin)
  var editorTarget by remember { mutableStateOf<ShuntingInstructionRecord?>(null) }
  var showEditorDialog by remember { mutableStateOf(false) }

  val filteredInstructions = remember(
    canManageInstructions,
    instructions,
    filterDate,
    filterShift,
    siTab,
    activeShiftDate,
    activeShift,
    nextPair
  ) {
    if (canManageInstructions) {
      val dateStr = filterDate.toString()
      instructions.filter { rec ->
        val eff = ShiftHandoverEngine.effectiveTarget(rec)
        val matchesOriginal = rec.date == dateStr && (filterShift == null || rec.shiftTypeEnum == filterShift)
        val matchesForwarded = rec.isExplicitlyForwarded &&
          eff != null &&
          eff.first.toString() == dateStr &&
          (filterShift == null || eff.second == filterShift)
        val matchesAutoCarryToday = filterDate == activeShiftDate &&
          (filterShift == null || filterShift == activeShift) &&
          ShiftHandoverEngine.isShuntingAutoCarriedForward(rec, activeShiftDate, activeShift)
        matchesOriginal || matchesForwarded || matchesAutoCarryToday
      }.sortedWith(
        compareBy<ShuntingInstructionRecord> { it.isCompleted }
          .thenBy {
            ShiftHandoverEngine.OPERATIONAL_SHIFTS.indexOf(it.shiftTypeEnum).let { idx -> if (idx < 0) 9 else idx }
          }
          .thenByDescending { it.createdAt?.seconds ?: 0L }
      )
    } else {
      val activeDateStr = activeShiftDate.toString()
      val todayStr = LocalDate.now().toString()
      when (siTab) {
        ShiftInchargeShuntingTab.THIS_SHIFT -> instructions.filter {
          ShiftHandoverEngine.isShuntingActiveForShift(it, activeShiftDate, activeShift)
        }.sortedWith(
          compareBy<ShuntingInstructionRecord> { it.isCompleted }
            .thenByDescending { it.createdAt?.seconds ?: 0L }
        )
        ShiftInchargeShuntingTab.NEXT_SHIFT -> instructions.filter {
          ShiftHandoverEngine.isShuntingForNextShift(it, activeShiftDate, activeShift)
        }.sortedWith(
          compareBy<ShuntingInstructionRecord> { it.isCompleted }
            .thenByDescending { it.createdAt?.seconds ?: 0L }
        )
        ShiftInchargeShuntingTab.UPCOMING -> instructions.filter { rec ->
          val effDateStr = ShiftHandoverEngine.effectiveTarget(rec)?.first?.toString() ?: rec.date
          ShiftHandoverEngine.isShuntingActiveForShift(rec, activeShiftDate, activeShift) ||
            effDateStr >= minOf(activeDateStr, todayStr)
        }.sortedWith(
          compareBy<ShuntingInstructionRecord> { it.isCompleted }
            .thenBy { ShiftHandoverEngine.effectiveTarget(it)?.first?.toString() ?: it.date }
            .thenBy {
              val effShift = ShiftHandoverEngine.effectiveTarget(it)?.second ?: it.shiftTypeEnum
              ShiftHandoverEngine.OPERATIONAL_SHIFTS.indexOf(effShift).let { idx -> if (idx < 0) 9 else idx }
            }
        )
      }
    }
  }

  val pendingCurrentShiftCount = remember(instructions, activeShiftDate, activeShift) {
    instructions.count {
      ShiftHandoverEngine.isShuntingActiveForShift(it, activeShiftDate, activeShift) && !it.isCompleted
    }
  }
  val autoCarriedShuntingCount = remember(instructions, activeShiftDate, activeShift) {
    instructions.count {
      ShiftHandoverEngine.isShuntingAutoCarriedForward(it, activeShiftDate, activeShift)
    }
  }

  GlassTile(
    shape = RoundedCornerShape(24.dp),
    topColor = GlassSurfaceBright,
    bottomColor = GlassSurfaceMid,
    tintColor = SafetyAmberContainer.copy(alpha = 0.22f),
    modifier = modifier
      .fillMaxWidth()
      .testTag("shunting_instructions_card")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // Header Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        GlassIconOrb(
          shape = RoundedCornerShape(14.dp),
          tintColor = SafetyAmberContainer.copy(alpha = 0.8f),
          modifier = Modifier.size(44.dp)
        ) {
          Icon(
            imageVector = Icons.Default.Train,
            contentDescription = null,
            tint = SafetyAmberOnContainer,
            modifier = Modifier.size(24.dp)
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.shunting_card_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = NavyInk
          )
          Text(
            text = stringResource(
              if (canManageInstructions) R.string.shunting_card_subtitle_sse else R.string.shunting_card_subtitle_si
            ),
            style = MaterialTheme.typography.bodySmall,
            color = SteelSecondaryInk
          )
        }
        if (canManageInstructions) {
          Button(
            onClick = {
              editorTarget = null
              showEditorDialog = true
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = DepotTeal),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("shunting_add_button")
          ) {
            Icon(
              imageVector = Icons.Default.Add,
              contentDescription = null,
              modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
              text = stringResource(R.string.shunting_add_button),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold
            )
          }
        }
      }

      // Filter Controls
      if (canManageInstructions) {
        DateQuickSelectorRow(
          date = filterDate,
          onDateChange = { filterDate = it },
          onOpenCalendar = { showFilterCalendar = true }
        )

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          val dateStr = filterDate.toString()
          val allCount = instructions.count { it.date == dateStr }
          FilterChip(
            selected = filterShift == null,
            onClick = { filterShift = null },
            label = { Text("All Shifts ($allCount)") },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = DepotTeal,
              selectedLabelColor = Color.White
            ),
            modifier = Modifier.testTag("shunting_shift_filter_all")
          )
          ShiftHandoverEngine.OPERATIONAL_SHIFTS.forEach { shift ->
            val count = instructions.count { it.date == dateStr && it.shiftTypeEnum == shift }
            FilterChip(
              selected = filterShift == shift,
              onClick = { filterShift = shift },
              label = { Text("${shift.code} ($count)") },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = DepotTeal,
                selectedLabelColor = Color.White
              ),
              modifier = Modifier.testTag("shunting_shift_filter_${shift.name.lowercase()}")
            )
          }
        }
      } else {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          if (pendingCurrentShiftCount > 0) {
            GlassPillBadge(
              text = if (autoCarriedShuntingCount > 0) {
                "$pendingCurrentShiftCount Active ($autoCarriedShuntingCount Carried Forward)"
              } else {
                "$pendingCurrentShiftCount Active for ${activeShift.code} Shift"
              },
              tintColor = SignalCrimsonContainer.copy(alpha = 0.85f),
              textColor = SignalCrimsonOnContainer,
              borderColor = SignalCrimson
            )
          }
          ShiftInchargeShuntingTab.entries.forEach { tab ->
            val count = when (tab) {
              ShiftInchargeShuntingTab.THIS_SHIFT -> instructions.count {
                ShiftHandoverEngine.isShuntingActiveForShift(it, activeShiftDate, activeShift)
              }
              ShiftInchargeShuntingTab.NEXT_SHIFT -> instructions.count {
                ShiftHandoverEngine.isShuntingForNextShift(it, activeShiftDate, activeShift)
              }
              ShiftInchargeShuntingTab.UPCOMING -> instructions.count { rec ->
                val effDateStr = ShiftHandoverEngine.effectiveTarget(rec)?.first?.toString() ?: rec.date
                ShiftHandoverEngine.isShuntingActiveForShift(rec, activeShiftDate, activeShift) ||
                  effDateStr >= minOf(activeShiftDate.toString(), LocalDate.now().toString())
              }
            }
            FilterChip(
              selected = siTab == tab,
              onClick = { siTab = tab },
              label = { Text("${tab.label} ($count)") },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = DepotTeal,
                selectedLabelColor = Color.White
              ),
              modifier = Modifier.testTag("shunting_si_tab_${tab.name.lowercase()}")
            )
          }
        }
      }

      // Instructions List or Empty State
      if (filteredInstructions.isEmpty()) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = GlassSurfaceSoft,
          border = BorderStroke(1.dp, SafetyAmber.copy(alpha = 0.25f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = if (canManageInstructions && filterShift != null) {
              stringResource(
                R.string.shunting_empty_shift,
                filterDate.format(HANDOVER_SHORT_DATE_FMT),
                filterShift!!.code
              )
            } else if (!canManageInstructions && siTab == ShiftInchargeShuntingTab.THIS_SHIFT) {
              stringResource(
                R.string.shunting_empty_shift,
                activeShiftDate.format(HANDOVER_SHORT_DATE_FMT),
                activeShift.code
              )
            } else {
              stringResource(R.string.shunting_empty_all)
            },
            style = MaterialTheme.typography.bodySmall,
            color = SteelSecondaryInk,
            modifier = Modifier.padding(14.dp)
          )
        }
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          filteredInstructions.forEach { rec ->
            ShuntingInstructionItemRow(
              record = rec,
              isAutoCarriedForward = ShiftHandoverEngine.isShuntingAutoCarriedForward(
                record = rec,
                activeShiftDate = activeShiftDate,
                activeShift = activeShift
              ),
              canForward = ShiftHandoverEngine.canForwardShunting(
                record = rec,
                activeShiftDate = activeShiftDate,
                activeShift = activeShift
              ),
              nextShiftCode = nextPair.second.code,
              canManage = canManageInstructions,
              isBusy = isBusy,
              onToggleCompleted = { onToggleCompleted(rec, activeShiftInchargeName) },
              onForward = { onForwardInstruction(rec, activeShiftDate, activeShift, activeShiftInchargeName) },
              onEdit = {
                editorTarget = rec
                showEditorDialog = true
              },
              onDelete = { onDeleteInstruction(rec.id) }
            )
          }
        }
      }
    }
  }

  if (showFilterCalendar) {
    LocalDatePickerDialog(
      initialDate = filterDate,
      onDismiss = { showFilterCalendar = false },
      onConfirm = { picked ->
        filterDate = picked
        showFilterCalendar = false
      }
    )
  }

  if (showEditorDialog && canManageInstructions) {
    val initialDate = editorTarget?.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: filterDate
    val initialShift = editorTarget?.shiftTypeEnum ?: (filterShift ?: activeShift)
    ShuntingInstructionEditorDialog(
      existing = editorTarget,
      defaultDate = initialDate,
      defaultShift = initialShift,
      onDismiss = {
        showEditorDialog = false
        editorTarget = null
      },
      onSave = { date, shift, priority, text ->
        val editId = editorTarget?.id.orEmpty()
        showEditorDialog = false
        editorTarget = null
        filterDate = date
        onSaveInstruction(date, shift, priority, text, editId)
      }
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShuntingInstructionItemRow(
  record: ShuntingInstructionRecord,
  isAutoCarriedForward: Boolean,
  canForward: Boolean,
  nextShiftCode: String,
  canManage: Boolean,
  isBusy: Boolean,
  onToggleCompleted: () -> Unit,
  onForward: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit
) {
  val (priorityBg, priorityFg, priorityBorder) = priorityPalette(record.priorityEnum)
  val formattedDate = remember(record.date) { formatIsoDateShort(record.date) }
  val formattedFwdDate = remember(record.forwardedToDate) {
    if (record.forwardedToDate.isNotBlank()) formatIsoDateShort(record.forwardedToDate) else ""
  }
  val formattedTime = remember(record.createdAt) { formatTimestampTime(record.createdAt) }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = if (record.isCompleted) {
      SignalEmeraldContainer.copy(alpha = 0.28f)
    } else {
      Color.White.copy(alpha = 0.88f)
    },
    border = BorderStroke(
      width = if ((record.priorityEnum == ShiftNotePriority.URGENT || isAutoCarriedForward) && !record.isCompleted) 1.5.dp else 1.dp,
      color = when {
        record.isCompleted -> SignalEmerald.copy(alpha = 0.5f)
        record.priorityEnum == ShiftNotePriority.URGENT -> SignalCrimson.copy(alpha = 0.7f)
        isAutoCarriedForward -> SafetyAmber.copy(alpha = 0.8f)
        else -> SafetyAmber.copy(alpha = 0.35f)
      }
    ),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("shunting_item_${record.id}")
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
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier.weight(1f)
        ) {
          GlassPillBadge(
            text = "$formattedDate · ${record.shiftTypeEnum.code} SHIFT",
            tintColor = DepotTealContainer.copy(alpha = 0.85f),
            textColor = DepotTealOnContainer
          )
          GlassPillBadge(
            text = record.priorityEnum.label.uppercase(),
            tintColor = priorityBg,
            textColor = priorityFg,
            borderColor = priorityBorder
          )
          if (isAutoCarriedForward) {
            GlassPillBadge(
              text = stringResource(R.string.handover_auto_carried_badge),
              tintColor = SafetyAmberContainer.copy(alpha = 0.92f),
              textColor = SafetyAmberOnContainer,
              borderColor = SafetyAmber
            )
          }
          if (record.isExplicitlyForwarded) {
            val fwdShiftCode = record.forwardedToShiftEnum?.code.orEmpty()
            GlassPillBadge(
              text = "Forwarded → $formattedFwdDate ($fwdShiftCode)",
              tintColor = RailwayCobaltContainer.copy(alpha = 0.82f),
              textColor = RailwayCobaltOnContainer,
              borderColor = RailwayCobalt
            )
          }
        }
        if (canManage) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = onEdit,
              enabled = !isBusy,
              modifier = Modifier
                .size(48.dp)
                .testTag("shunting_edit_${record.id}")
            ) {
              Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = stringResource(R.string.shunting_edit_cd),
                tint = RailwayCobalt,
                modifier = Modifier.size(20.dp)
              )
            }
            IconButton(
              onClick = onDelete,
              enabled = !isBusy,
              modifier = Modifier
                .size(48.dp)
                .testTag("shunting_delete_${record.id}")
            ) {
              Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = stringResource(R.string.shunting_delete_cd),
                tint = SignalCrimson,
                modifier = Modifier.size(20.dp)
              )
            }
          }
        }
      }

      Text(
        text = record.instructions,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        color = NavyInk
      )

      HorizontalDivider(color = SafetyAmber.copy(alpha = 0.16f))

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "Issued by ${record.createdByRole} ${record.createdByName}" +
              if (formattedTime.isNotBlank()) " · $formattedTime" else "",
            style = MaterialTheme.typography.labelSmall,
            color = SteelSecondaryInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          if (record.isExplicitlyForwarded && record.forwardedByName.isNotBlank()) {
            Text(
              text = "Forwarded by ${record.forwardedByName}",
              style = MaterialTheme.typography.labelSmall,
              color = RailwayCobaltOnContainer
            )
          }
          if (record.isCompleted) {
            Text(
              text = "Completed by ${record.completedByName.ifBlank { "Shift Incharge" }}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = SignalEmeraldOnContainer
            )
          }
        }

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedButton(
            onClick = onToggleCompleted,
            enabled = !isBusy,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            border = BorderStroke(1.dp, if (record.isCompleted) SteelSecondaryInk.copy(alpha = 0.4f) else SignalEmerald),
            colors = ButtonDefaults.outlinedButtonColors(
              contentColor = if (record.isCompleted) SteelSecondaryInk else SignalEmeraldOnContainer
            ),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("shunting_complete_${record.id}")
          ) {
            Icon(
              imageVector = if (record.isCompleted) Icons.AutoMirrored.Filled.Assignment else Icons.Default.CheckCircle,
              contentDescription = null,
              tint = if (record.isCompleted) SteelSecondaryInk else SignalEmerald,
              modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
              text = stringResource(if (record.isCompleted) R.string.shunting_undo_done else R.string.shunting_mark_done),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold
            )
          }

          if (canForward) {
            OutlinedButton(
              onClick = onForward,
              enabled = !isBusy,
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
              border = BorderStroke(1.dp, RailwayCobalt),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = RailwayCobaltOnContainer),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("shunting_forward_${record.id}")
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = RailwayCobalt,
                modifier = Modifier.size(16.dp)
              )
              Spacer(Modifier.width(4.dp))
              Text(
                text = stringResource(R.string.shunting_forward_button, nextShiftCode),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShuntingInstructionEditorDialog(
  existing: ShuntingInstructionRecord?,
  defaultDate: LocalDate,
  defaultShift: ShiftType,
  onDismiss: () -> Unit,
  onSave: (LocalDate, ShiftType, ShiftNotePriority, String) -> Unit
) {
  var selectedDate by remember { mutableStateOf(defaultDate) }
  var selectedShift by remember {
    mutableStateOf(
      if (defaultShift in ShiftHandoverEngine.OPERATIONAL_SHIFTS) defaultShift else ShiftType.SHIFT_06_14
    )
  }
  var selectedPriority by remember { mutableStateOf(existing?.priorityEnum ?: ShiftNotePriority.NORMAL) }
  var instructionsText by remember { mutableStateOf(existing?.instructions.orEmpty()) }
  var showCalendar by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
          imageVector = Icons.Default.RailwayAlert,
          contentDescription = null,
          tint = DepotTeal
        )
        Text(
          text = stringResource(
            if (existing == null) R.string.shunting_dialog_create_title else R.string.shunting_dialog_edit_title
          ),
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Step 1: Select Date
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "1. Select Date",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = NavyInk
          )
          DateQuickSelectorRow(
            date = selectedDate,
            onDateChange = { selectedDate = it },
            onOpenCalendar = { showCalendar = true }
          )
        }

        // Step 2: Select Shift
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "2. Select Shift",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = NavyInk
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            ShiftHandoverEngine.OPERATIONAL_SHIFTS.forEach { shift ->
              FilterChip(
                selected = selectedShift == shift,
                onClick = { selectedShift = shift },
                label = { Text("${shift.code} ${shift.displayName.substringBefore(" ")}") },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = DepotTeal,
                  selectedLabelColor = Color.White
                ),
                modifier = Modifier.testTag("shunting_dialog_shift_${shift.name.lowercase()}")
              )
            }
          }
        }

        // Step 3: Priority
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "3. Priority",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = NavyInk
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            ShiftNotePriority.entries.forEach { priority ->
              val (bg, fg, _) = priorityPalette(priority)
              FilterChip(
                selected = selectedPriority == priority,
                onClick = { selectedPriority = priority },
                label = { Text(priority.label) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = bg,
                  selectedLabelColor = fg
                ),
                modifier = Modifier.testTag("shunting_dialog_priority_${priority.name.lowercase()}")
              )
            }
          }
        }

        // Step 4: Shunting Instructions Text
        OutlinedTextField(
          value = instructionsText,
          onValueChange = { if (it.length <= 1200) instructionsText = it },
          label = { Text(stringResource(R.string.shunting_input_label)) },
          placeholder = { Text(stringResource(R.string.shunting_input_placeholder)) },
          minLines = 4,
          maxLines = 7,
          supportingText = { Text("${instructionsText.length}/1200") },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("shunting_instructions_input")
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(selectedDate, selectedShift, selectedPriority, instructionsText.trim()) },
        enabled = instructionsText.trim().isNotEmpty(),
        colors = ButtonDefaults.buttonColors(containerColor = DepotTeal),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("shunting_save_button")
      ) {
        Text(stringResource(R.string.shunting_save_button))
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

  if (showCalendar) {
    LocalDatePickerDialog(
      initialDate = selectedDate,
      onDismiss = { showCalendar = false },
      onConfirm = { picked ->
        selectedDate = picked
        showCalendar = false
      }
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DateQuickSelectorRow(
  date: LocalDate,
  onDateChange: (LocalDate) -> Unit,
  onOpenCalendar: () -> Unit
) {
  val today = remember { LocalDate.now() }
  val tomorrow = remember(today) { today.plusDays(1) }

  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      IconButton(
        onClick = { onDateChange(date.minusDays(1)) },
        modifier = Modifier.size(48.dp)
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
          contentDescription = "Previous date",
          tint = NavyInk
        )
      }
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, RailwayCobalt.copy(alpha = 0.28f)),
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 48.dp)
          .clickable { onOpenCalendar() }
          .testTag("shunting_date_picker_btn")
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center
        ) {
          Icon(
            imageVector = Icons.Default.CalendarMonth,
            contentDescription = null,
            tint = RailwayCobalt,
            modifier = Modifier.size(18.dp)
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = "${date.format(HANDOVER_DATE_FMT)} (${date.dayOfWeek.name.take(3)})",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = NavyInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
      IconButton(
        onClick = { onDateChange(date.plusDays(1)) },
        modifier = Modifier.size(48.dp)
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
          contentDescription = "Next date",
          tint = NavyInk
        )
      }
    }
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      FilterChip(
        selected = date == today,
        onClick = { onDateChange(today) },
        label = { Text("Today") }
      )
      FilterChip(
        selected = date == tomorrow,
        onClick = { onDateChange(tomorrow) },
        label = { Text("Tomorrow") }
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocalDatePickerDialog(
  initialDate: LocalDate,
  onDismiss: () -> Unit,
  onConfirm: (LocalDate) -> Unit
) {
  val initialMillis = remember(initialDate) {
    initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
  }
  val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
  DatePickerDialog(
    onDismissRequest = onDismiss,
    confirmButton = {
      TextButton(
        onClick = {
          val millis = state.selectedDateMillis
          val picked = if (millis != null) {
            Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
          } else {
            initialDate
          }
          onConfirm(picked)
        }
      ) {
        Text("Select")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    }
  ) {
    DatePicker(state = state)
  }
}

private fun priorityPalette(priority: ShiftNotePriority): Triple<Color, Color, Color> = when (priority) {
  ShiftNotePriority.URGENT -> Triple(
    SignalCrimsonContainer.copy(alpha = 0.88f),
    SignalCrimsonOnContainer,
    SignalCrimson
  )
  ShiftNotePriority.IMPORTANT -> Triple(
    SafetyAmberContainer.copy(alpha = 0.88f),
    SafetyAmberOnContainer,
    SafetyAmber
  )
  ShiftNotePriority.NORMAL -> Triple(
    DepotTealContainer.copy(alpha = 0.78f),
    DepotTealOnContainer,
    DepotTeal
  )
}

private fun formatIsoDateShort(isoDate: String): String =
  runCatching { LocalDate.parse(isoDate).format(HANDOVER_SHORT_DATE_FMT) }.getOrDefault(isoDate)

private fun formatTimestampTime(timestamp: Timestamp?): String {
  if (timestamp == null) return ""
  return runCatching {
    Instant.ofEpochSecond(timestamp.seconds, timestamp.nanoseconds.toLong())
      .atZone(ZoneId.systemDefault())
      .toLocalTime()
      .format(HANDOVER_TIME_FMT)
  }.getOrDefault("")
}
