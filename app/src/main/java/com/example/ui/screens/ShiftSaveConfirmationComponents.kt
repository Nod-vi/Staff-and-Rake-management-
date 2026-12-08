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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.domain.UnassignedStaffCheckResult
import com.example.model.StaffMember
import com.example.model.UnassignedStaffDisposition
import com.example.ui.theme.DepotTeal
import com.example.ui.theme.DepotTealContainer
import com.example.ui.theme.DepotTealOnContainer
import com.example.ui.theme.GlassIconOrb
import com.example.ui.theme.GlassPillBadge
import com.example.ui.theme.GlassPopupSurface
import com.example.ui.theme.GlassRimHighlight
import com.example.ui.theme.GlassSurfaceBright
import com.example.ui.theme.GlassSurfaceMid
import com.example.ui.theme.GlassSurfaceSoft
import com.example.ui.theme.RailwayCobalt
import com.example.ui.theme.SafetyAmber
import com.example.ui.theme.SafetyAmberContainer
import com.example.ui.theme.SafetyAmberOnContainer
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonContainer
import com.example.ui.theme.SignalCrimsonOnContainer
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldContainer
import com.example.ui.theme.SignalEmeraldOnContainer
import com.example.ui.theme.liquidGlassAccent
import com.example.ui.theme.liquidGlassSurface
import java.time.LocalDate

internal enum class ShiftSaveAction {
  DIRECT_SAVE,
  SEND_FOR_APPROVAL
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ShiftSaveActionBar(
  isApprovalWorkflow: Boolean,
  hasPendingDraft: Boolean,
  hasUnsavedEdits: Boolean,
  isSaved: Boolean,
  assignedSlotCount: Int,
  unassignedCount: Int,
  isBusy: Boolean,
  onPrimaryAction: () -> Unit,
  onDiscard: () -> Unit,
  modifier: Modifier = Modifier
) {
  val isConfirmedSaved = !hasUnsavedEdits && (
    (!isApprovalWorkflow && isSaved) ||
      (isApprovalWorkflow && hasPendingDraft)
    )
  val primaryEnabled = !isBusy && !isConfirmedSaved && (!isApprovalWorkflow || assignedSlotCount > 0)
  val primaryLabel = when {
    !isApprovalWorkflow && isConfirmedSaved -> stringResource(R.string.shifts_saved_button)
    !isApprovalWorkflow -> stringResource(R.string.shifts_save_button)
    isConfirmedSaved -> stringResource(R.string.shifts_sent_for_approval_button)
    hasPendingDraft && hasUnsavedEdits -> stringResource(R.string.shifts_update_resend_button)
    else -> stringResource(R.string.shifts_send_for_approval_button)
  }
  val primaryIcon = when {
    isConfirmedSaved -> Icons.Default.CheckCircle
    isApprovalWorkflow -> Icons.AutoMirrored.Filled.Send
    else -> Icons.Default.Save
  }
  val primaryAccentColor = if (isApprovalWorkflow) SignalEmerald else RailwayCobalt
  val primaryTestTag = if (isApprovalWorkflow) "bottom_submit_duty_draft_button" else "save_shifts_button"
  val discardTestTag = if (isApprovalWorkflow) "bottom_discard_duty_draft_button" else "discard_shifts_button"

  Box(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp, vertical = 6.dp),
    contentAlignment = Alignment.Center
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 780.dp)
        .liquidGlassSurface(
          shape = RoundedCornerShape(22.dp),
          topColor = GlassSurfaceBright,
          bottomColor = GlassSurfaceMid,
          elevation = 8.dp
        )
        .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Text(
          text = "Assigned: $assignedSlotCount slots",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.align(Alignment.CenterVertically)
        )
        when {
          hasUnsavedEdits -> {
            GlassPillBadge(
              text = "UNSAVED",
              tintColor = SafetyAmberContainer.copy(alpha = 0.8f),
              textColor = SafetyAmberOnContainer,
              borderColor = SafetyAmber,
              modifier = Modifier.align(Alignment.CenterVertically)
            )
          }
          !isApprovalWorkflow && isSaved -> {
            GlassPillBadge(
              text = stringResource(R.string.shifts_saved_badge),
              tintColor = SignalEmeraldContainer.copy(alpha = 0.8f),
              textColor = SignalEmeraldOnContainer,
              borderColor = SignalEmerald,
              modifier = Modifier.align(Alignment.CenterVertically)
            )
          }
          isApprovalWorkflow && hasPendingDraft -> {
            GlassPillBadge(
              text = stringResource(R.string.shifts_sent_badge),
              tintColor = DepotTealContainer.copy(alpha = 0.8f),
              textColor = DepotTealOnContainer,
              borderColor = DepotTeal,
              modifier = Modifier.align(Alignment.CenterVertically)
            )
          }
        }
        GlassPillBadge(
          text = if (unassignedCount == 0) {
            stringResource(R.string.shifts_all_staff_accounted)
          } else {
            stringResource(R.string.shifts_unassigned_staff_count, unassignedCount)
          },
          tintColor = if (unassignedCount == 0) {
            SignalEmeraldContainer.copy(alpha = 0.72f)
          } else {
            SafetyAmberContainer.copy(alpha = 0.78f)
          },
          textColor = if (unassignedCount == 0) SignalEmeraldOnContainer else SafetyAmberOnContainer,
          borderColor = if (unassignedCount == 0) SignalEmerald else SafetyAmber,
          modifier = Modifier.align(Alignment.CenterVertically)
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Button(
          onClick = onPrimaryAction,
          enabled = primaryEnabled,
          elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
          border = if (isConfirmedSaved) BorderStroke(1.2.dp, SignalEmerald) else null,
          colors = ButtonDefaults.buttonColors(
            containerColor = if (primaryEnabled) Color.Transparent else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
            contentColor = Color.White,
            disabledContainerColor = if (isConfirmedSaved) {
              SignalEmeraldContainer.copy(alpha = 0.85f)
            } else {
              MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            },
            disabledContentColor = if (isConfirmedSaved) {
              SignalEmeraldOnContainer
            } else {
              Color.White.copy(alpha = 0.85f)
            }
          ),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .let { mod ->
              if (primaryEnabled) {
                mod.liquidGlassAccent(shape = RoundedCornerShape(16.dp), baseColor = primaryAccentColor)
              } else {
                mod
              }
            }
            .testTag(primaryTestTag)
        ) {
          Icon(
            imageVector = primaryIcon,
            contentDescription = null,
            tint = if (isConfirmedSaved) SignalEmerald else Color.White,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = primaryLabel,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        if (hasUnsavedEdits) {
          OutlinedButton(
            onClick = onDiscard,
            enabled = !isBusy,
            colors = ButtonDefaults.outlinedButtonColors(containerColor = GlassSurfaceSoft),
            border = BorderStroke(1.dp, GlassRimHighlight),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag(discardTestTag)
          ) {
            Text(stringResource(R.string.shifts_discard_button))
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UnassignedStaffConfirmationDialog(
  dutyDate: LocalDate,
  action: ShiftSaveAction,
  checkResult: UnassignedStaffCheckResult,
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onConfirm: (Map<String, UnassignedStaffDisposition>) -> Unit
) {
  val dateStr = dutyDate.toString()
  val unassignedStaff = checkResult.unassignedStaff
  var selections by remember(dutyDate, unassignedStaff) {
    mutableStateOf<Map<String, UnassignedStaffDisposition>>(emptyMap())
  }
  val allSelected = unassignedStaff.isNotEmpty() && selections.size == unassignedStaff.size
  val isApproval = action == ShiftSaveAction.SEND_FOR_APPROVAL

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 24.dp),
      contentAlignment = Alignment.Center
    ) {
      androidx.compose.material3.Surface(
        shape = RoundedCornerShape(26.dp),
        color = GlassPopupSurface,
        border = BorderStroke(1.dp, GlassRimHighlight),
        shadowElevation = 12.dp,
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 560.dp)
          .heightIn(max = 680.dp)
          .testTag("unassigned_staff_confirmation_dialog")
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = SafetyAmber
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.shifts_unassigned_dialog_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = "$dateStr · ${unassignedStaff.size} unassigned operational staff",
                style = MaterialTheme.typography.labelMedium,
                color = SafetyAmberOnContainer
              )
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier
                .size(48.dp)
                .testTag("close_unassigned_dialog_button")
            ) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close unassigned staff confirmation"
              )
            }
          }

          Text(
            text = stringResource(
              if (isApproval) {
                R.string.shifts_unassigned_dialog_approval_desc
              } else {
                R.string.shifts_unassigned_dialog_save_desc
              },
              dateStr
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            GlassPillBadge(
              text = "Assigned: ${checkResult.assignedStaffCount}",
              tintColor = SignalEmeraldContainer.copy(alpha = 0.65f),
              textColor = SignalEmeraldOnContainer,
              borderColor = SignalEmerald
            )
            if (checkResult.alreadyOnLeaveCount > 0) {
              GlassPillBadge(
                text = "Already Leave: ${checkResult.alreadyOnLeaveCount}",
                tintColor = SignalCrimsonContainer.copy(alpha = 0.55f),
                textColor = SignalCrimsonOnContainer,
                borderColor = SignalCrimson
              )
            }
            if (checkResult.alreadyOnRestCount > 0) {
              GlassPillBadge(
                text = "Scheduled Rest: ${checkResult.alreadyOnRestCount}",
                tintColor = DepotTealContainer.copy(alpha = 0.6f),
                textColor = DepotTealOnContainer,
                borderColor = DepotTeal
              )
            }
          }

          if (unassignedStaff.size > 1) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              OutlinedButton(
                onClick = {
                  selections = unassignedStaff.associate { it.id to UnassignedStaffDisposition.LEAVE }
                },
                colors = ButtonDefaults.outlinedButtonColors(
                  containerColor = SignalCrimsonContainer.copy(alpha = 0.28f),
                  contentColor = SignalCrimsonOnContainer
                ),
                border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.45f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag("unassigned_mark_all_leave")
              ) {
                Text(
                  text = stringResource(R.string.shifts_unassigned_mark_all_leave),
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
              OutlinedButton(
                onClick = {
                  selections = unassignedStaff.associate { it.id to UnassignedStaffDisposition.REST }
                },
                colors = ButtonDefaults.outlinedButtonColors(
                  containerColor = DepotTealContainer.copy(alpha = 0.32f),
                  contentColor = DepotTealOnContainer
                ),
                border = BorderStroke(1.dp, DepotTeal.copy(alpha = 0.5f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag("unassigned_mark_all_rest")
              ) {
                Text(
                  text = stringResource(R.string.shifts_unassigned_mark_all_rest),
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            items(unassignedStaff, key = { it.id }) { member ->
              UnassignedStaffRow(
                member = member,
                selectedDisposition = selections[member.id],
                onSelectDisposition = { disposition ->
                  selections = selections + (member.id to disposition)
                }
              )
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              text = "Confirmed: ${selections.size} / ${unassignedStaff.size}",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = if (allSelected) SignalEmeraldOnContainer else SafetyAmberOnContainer
            )
            if (selections.isNotEmpty()) {
              val leaveSelected = selections.values.count { it == UnassignedStaffDisposition.LEAVE }
              val restSelected = selections.values.count { it == UnassignedStaffDisposition.REST }
              Text(
                text = "Leave: $leaveSelected · Rest: $restSelected",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            OutlinedButton(
              onClick = onDismiss,
              enabled = !isBusy,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("cancel_unassigned_dialog_button")
            ) {
              Text("Cancel")
            }

            val confirmEnabled = !isBusy && allSelected
            val confirmLabel = when {
              !allSelected -> stringResource(
                R.string.shifts_unassigned_select_remaining,
                selections.size,
                unassignedStaff.size
              )
              isApproval -> stringResource(R.string.shifts_unassigned_confirm_approval)
              else -> stringResource(R.string.shifts_unassigned_confirm_save)
            }
            Button(
              onClick = { onConfirm(selections) },
              enabled = confirmEnabled,
              elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = if (confirmEnabled) Color.Transparent else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                contentColor = Color.White,
                disabledContentColor = Color.White.copy(alpha = 0.85f)
              ),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .let { mod ->
                  if (confirmEnabled) {
                    mod.liquidGlassAccent(
                      shape = RoundedCornerShape(14.dp),
                      baseColor = if (isApproval) SignalEmerald else RailwayCobalt
                    )
                  } else {
                    mod
                  }
                }
                .testTag("confirm_unassigned_dispositions_button")
            ) {
              Text(
                text = confirmLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun UnassignedStaffRow(
  member: StaffMember,
  selectedDisposition: UnassignedStaffDisposition?,
  onSelectDisposition: (UnassignedStaffDisposition) -> Unit
) {
  val rowTint = when (selectedDisposition) {
    UnassignedStaffDisposition.LEAVE -> SignalCrimsonContainer.copy(alpha = 0.25f)
    UnassignedStaffDisposition.REST -> DepotTealContainer.copy(alpha = 0.28f)
    null -> Color.Transparent
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .liquidGlassSurface(
        shape = RoundedCornerShape(16.dp),
        topColor = GlassSurfaceBright,
        bottomColor = GlassSurfaceSoft,
        tintColor = rowTint,
        borderWidth = 1.dp
      )
      .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Text(
        text = member.name,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = "${member.designationEnum.label} · Rest: ${member.restDayEnum.label}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }

    Row(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      DispositionToggleButton(
        label = stringResource(R.string.shifts_unassigned_mark_leave),
        selected = selectedDisposition == UnassignedStaffDisposition.LEAVE,
        activeColor = SignalCrimson,
        inactiveTint = SignalCrimsonContainer.copy(alpha = 0.28f),
        inactiveTextColor = SignalCrimsonOnContainer,
        onClick = { onSelectDisposition(UnassignedStaffDisposition.LEAVE) },
        testTag = "unassigned_leave_${member.id}"
      )
      DispositionToggleButton(
        label = stringResource(R.string.shifts_unassigned_mark_rest),
        selected = selectedDisposition == UnassignedStaffDisposition.REST,
        activeColor = DepotTeal,
        inactiveTint = DepotTealContainer.copy(alpha = 0.32f),
        inactiveTextColor = DepotTealOnContainer,
        onClick = { onSelectDisposition(UnassignedStaffDisposition.REST) },
        testTag = "unassigned_rest_${member.id}"
      )
    }
  }
}

@Composable
private fun DispositionToggleButton(
  label: String,
  selected: Boolean,
  activeColor: Color,
  inactiveTint: Color,
  inactiveTextColor: Color,
  onClick: () -> Unit,
  testTag: String
) {
  val shape = RoundedCornerShape(12.dp)
  val boxModifier = if (selected) {
    Modifier.liquidGlassAccent(shape = shape, baseColor = activeColor)
  } else {
    Modifier.liquidGlassSurface(
      shape = shape,
      topColor = GlassSurfaceBright,
      bottomColor = GlassSurfaceSoft,
      tintColor = inactiveTint,
      borderWidth = 1.dp
    )
  }

  Box(
    modifier = boxModifier
      .heightIn(min = 48.dp)
      .widthIn(min = 68.dp)
      .clip(shape)
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 8.dp)
      .testTag(testTag),
    contentAlignment = Alignment.Center
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      if (selected) {
        Icon(
          imageVector = Icons.Default.Check,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(15.dp)
        )
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = if (selected) Color.White else inactiveTextColor,
        maxLines = 1
      )
    }
  }
}
