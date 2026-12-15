package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.VacatedLeaveSlotInfo
import com.example.model.LeaveRecord
import com.example.ui.theme.GlassPopupSurface
import com.example.ui.theme.GlassSurfaceBright
import com.example.ui.theme.GlassSurfaceSoft
import com.example.ui.theme.GlassTile
import com.example.ui.theme.SafetyAmber
import com.example.ui.theme.SafetyAmberContainer
import com.example.ui.theme.SafetyAmberOnContainer
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonContainer
import com.example.ui.theme.SignalCrimsonOnContainer
import com.example.ui.theme.liquidGlassAccent
import java.time.LocalDate

data class LeaveDutyConflictItem(
  val dutyDate: String,
  val shiftCode: String,
  val dutyAreaLabel: String,
  val slotNumber: Long,
  val isDraft: Boolean = false
)

/**
 * Inline banner on the Shifts screen listing all slots on the currently viewed date
 * that were vacated because the staff member is on approved leave.
 */
@Composable
fun VacatedLeaveSlotsBanner(
  vacatedSlots: List<VacatedLeaveSlotInfo>,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier
) {
  if (vacatedSlots.isEmpty()) return

  GlassTile(
    shape = RoundedCornerShape(20.dp),
    topColor = GlassSurfaceBright,
    bottomColor = GlassSurfaceSoft,
    tintColor = SafetyAmberContainer.copy(alpha = 0.52f),
    modifier = modifier
      .fillMaxWidth()
      .testTag("copy_vacated_leave_banner")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
          imageVector = Icons.Default.EventBusy,
          contentDescription = null,
          tint = SignalCrimson,
          modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${vacatedSlots.size} Place${if (vacatedSlots.size == 1) "" else "s"} Vacated — Staff on Leave",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = SafetyAmberOnContainer
          )
          Text(
            text = "Highlighted slots below were left vacant. Tap any vacated slot to assign a replacement.",
            style = MaterialTheme.typography.labelSmall,
            color = SafetyAmberOnContainer.copy(alpha = 0.88f)
          )
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier
            .size(40.dp)
            .testTag("dismiss_vacated_leave_banner_button")
        ) {
          Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "Dismiss vacated slots notice",
            tint = SafetyAmberOnContainer
          )
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        vacatedSlots.forEach { info ->
          Surface(
            color = GlassSurfaceBright.copy(alpha = 0.72f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, SafetyAmber.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = "${info.shiftType.code} · ${info.slotLabel}: ${info.staffName} on ${info.leaveTypeCode} (${info.leaveRange})",
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
          }
        }
      }
    }
  }
}

/**
 * Summary dialog shown right after Copy from Last Week when one or more staff members
 * from last week are on approved leave this week and their slots were vacated.
 */
@Composable
fun CopyVacatedLeaveSummaryDialog(
  vacatedSlots: List<VacatedLeaveSlotInfo>,
  canOpenShiftsTab: Boolean,
  onViewInShifts: (LocalDate) -> Unit,
  onDismiss: () -> Unit
) {
  if (vacatedSlots.isEmpty()) return
  val groupedByDate = vacatedSlots.groupBy { it.dutyDate }.toSortedMap()
  val firstDutyDate = runCatching { LocalDate.parse(groupedByDate.firstKey()) }.getOrNull()

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = GlassPopupSurface,
    icon = {
      Icon(
        imageVector = Icons.Default.EventBusy,
        contentDescription = null,
        tint = SignalCrimson
      )
    },
    title = {
      Text(
        text = "${vacatedSlots.size} Place${if (vacatedSlots.size == 1) "" else "s"} Vacated (Staff on Leave)",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
      )
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 320.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text(
          text = "While copying duties from last week, the following staff are on approved leave this week. Their places have been vacated so you can assign replacements:",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        groupedByDate.forEach { (dutyDate, entries) ->
          Surface(
            color = SafetyAmberContainer.copy(alpha = 0.55f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, SafetyAmber.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier.padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Text(
                text = "Duty Date: $dutyDate",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = SafetyAmberOnContainer
              )
              entries.forEach { info ->
                Text(
                  text = "• ${info.shiftType.code} · ${info.slotLabel} — ${info.staffName} (${info.leaveTypeCode}: ${info.leaveRange})",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurface
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      if (canOpenShiftsTab && firstDutyDate != null) {
        Button(
          onClick = {
            onViewInShifts(firstDutyDate)
            onDismiss()
          },
          elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.White),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .liquidGlassAccent(shape = RoundedCornerShape(14.dp))
            .testTag("copy_vacated_view_shifts_button")
        ) {
          Text("View Vacated Slots")
        }
      } else {
        TextButton(
          onClick = onDismiss,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("copy_vacated_ok_button")
        ) {
          Text("OK")
        }
      }
    },
    dismissButton = {
      if (canOpenShiftsTab && firstDutyDate != null) {
        TextButton(
          onClick = onDismiss,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("copy_vacated_dismiss_button")
        ) {
          Text("OK")
        }
      }
    },
    modifier = Modifier.testTag("copy_vacated_leave_summary_dialog")
  )
}

/**
 * Prompt shown when a supervisor taps Approve on a pending leave for a staff member
 * who is already assigned duty on one or more of those leave dates.
 */
@Composable
fun ApproveLeaveVacateDialog(
  leave: LeaveRecord,
  conflicts: List<LeaveDutyConflictItem>,
  isBusy: Boolean,
  onApproveAndVacate: () -> Unit,
  onApproveKeepDuty: () -> Unit,
  onDismiss: () -> Unit
) {
  val dateRangeText = if (leave.startDate == leave.endDate || leave.endDate.isBlank()) {
    leave.startDate
  } else {
    "${leave.startDate} to ${leave.endDate}"
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = GlassPopupSurface,
    icon = {
      Icon(
        imageVector = Icons.Default.Warning,
        contentDescription = null,
        tint = SignalCrimson
      )
    },
    title = {
      Text(
        text = "Duty Assigned on Leave Day${if (conflicts.size == 1) "" else "s"}",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
      )
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 320.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Text(
          text = "${leave.staffName} is already assigned to ${conflicts.size} duty slot${if (conflicts.size == 1) "" else "s"} during this ${leave.leaveTypeEnum.code} leave ($dateRangeText):",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface
        )

        Surface(
          color = SignalCrimsonContainer.copy(alpha = 0.55f),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            conflicts.forEach { conflict ->
              val draftSuffix = if (conflict.isDraft) " (Draft)" else ""
              Text(
                text = "• ${conflict.dutyDate} · ${conflict.shiftCode} · ${conflict.dutyAreaLabel} #${conflict.slotNumber}$draftSuffix",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = SignalCrimsonOnContainer
              )
            }
          }
        }

        Text(
          text = "Do you want to vacate the assigned duty place${if (conflicts.size == 1) "" else "s"} while approving this leave?",
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.Medium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Button(
            onClick = onApproveAndVacate,
            enabled = !isBusy,
            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = if (!isBusy) Color.Transparent else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
              contentColor = Color.White
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .let { mod -> if (!isBusy) mod.liquidGlassAccent(shape = RoundedCornerShape(14.dp)) else mod }
              .testTag("confirm_approve_and_vacate_button")
          ) {
            Icon(
              imageVector = Icons.Default.EventBusy,
              contentDescription = null,
              modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Approve & Vacate Place")
          }

          OutlinedButton(
            onClick = onApproveKeepDuty,
            enabled = !isBusy,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("confirm_approve_keep_duty_button")
          ) {
            Text("Approve & Keep Duty")
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("cancel_approve_leave_dialog_button")
      ) {
        Text("Cancel")
      }
    },
    modifier = Modifier.testTag("approve_leave_vacate_dialog")
  )
}
