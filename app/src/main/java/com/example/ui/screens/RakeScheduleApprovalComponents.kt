package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.RakeScheduleApprovalRequest
import com.example.ui.theme.DepotTeal
import com.example.ui.theme.DepotTealContainer
import com.example.ui.theme.DepotTealOnContainer
import com.example.ui.theme.GlassIconOrb
import com.example.ui.theme.GlassPillBadge
import com.example.ui.theme.GlassSurfaceBright
import com.example.ui.theme.GlassSurfaceMid
import com.example.ui.theme.GlassTile
import com.example.ui.theme.RailwayCobalt
import com.example.ui.theme.SafetyAmber
import com.example.ui.theme.SafetyAmberContainer
import com.example.ui.theme.SafetyAmberOnContainer
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonContainer
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldContainer
import com.example.ui.theme.SignalEmeraldOnContainer
import com.example.ui.theme.liquidGlassAccent
import com.example.ui.theme.liquidGlassSurface
import java.time.LocalDate

/**
 * Approval workflow banner for Edit-with-Approval roles (e.g., Storemate) in Rake Manager > Today's Schedule.
 * Mirrors the Shifts tab's StoremateDraftStatusCard so Storemate has the exact same staged/pending/returned
 * status visibility and Send for Supervisor Approval action.
 */
@Composable
internal fun StoremateRakeDraftStatusCard(
  activeDate: LocalDate,
  hasUnsentLocalStaged: Boolean,
  isPendingDraftSentUnchanged: Boolean,
  pendingDraft: RakeScheduleApprovalRequest?,
  rejectedDraft: RakeScheduleApprovalRequest?,
  occupiedRoadsCount: Int,
  hasDraftContent: Boolean,
  isBusy: Boolean,
  onSubmitForApproval: () -> Unit,
  onDiscardLocal: () -> Unit
) {
  val dateStr = activeDate.toString()
  val (title, subtitle, tint) = when {
    hasUnsentLocalStaged -> Triple(
      "Storemate Schedule Draft ($occupiedRoadsCount roads staged)",
      "Saved locally until sent for Supervisor approval. Live schedule updates only after approval.",
      SafetyAmberContainer.copy(alpha = 0.45f)
    )
    pendingDraft != null -> Triple(
      "Sent for Supervisor Approval (${pendingDraft.roadCountSummary} roads)",
      "Synced to server · awaiting Supervisor review before updating Today's Schedule.",
      DepotTealContainer.copy(alpha = 0.45f)
    )
    rejectedDraft != null -> Triple(
      "Draft Returned by ${rejectedDraft.reviewedByName.ifBlank { "Supervisor" }}",
      rejectedDraft.reviewNotes.ifBlank { "Please adjust the rake schedule and resend for approval." },
      SignalCrimsonContainer.copy(alpha = 0.35f)
    )
    else -> Triple(
      "Storemate Schedule Draft ($dateStr)",
      "Assign roads, rakes & schedules below, then send for Supervisor approval.",
      Color.Transparent
    )
  }

  GlassTile(
    shape = RoundedCornerShape(22.dp),
    topColor = GlassSurfaceBright,
    bottomColor = GlassSurfaceMid,
    tintColor = tint,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("storemate_rake_draft_status_card")
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        GlassIconOrb(
          shape = RoundedCornerShape(12.dp),
          tintColor = if (isPendingDraftSentUnchanged) {
            SignalEmeraldContainer.copy(alpha = 0.72f)
          } else {
            SafetyAmberContainer.copy(alpha = 0.72f)
          },
          modifier = Modifier.size(40.dp)
        ) {
          Icon(
            imageVector = if (isPendingDraftSentUnchanged) {
              Icons.Default.CheckCircle
            } else {
              Icons.AutoMirrored.Filled.Send
            },
            contentDescription = null,
            tint = if (isPendingDraftSentUnchanged) SignalEmerald else SafetyAmber
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        val cardSubmitEnabled = !isBusy && !isPendingDraftSentUnchanged && hasDraftContent
        Button(
          onClick = onSubmitForApproval,
          enabled = cardSubmitEnabled,
          elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
          border = if (isPendingDraftSentUnchanged) BorderStroke(1.2.dp, SignalEmerald) else null,
          colors = ButtonDefaults.buttonColors(
            containerColor = if (cardSubmitEnabled) Color.Transparent else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
            contentColor = Color.White,
            disabledContainerColor = if (isPendingDraftSentUnchanged) {
              SignalEmeraldContainer.copy(alpha = 0.85f)
            } else {
              MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            },
            disabledContentColor = if (isPendingDraftSentUnchanged) {
              SignalEmeraldOnContainer
            } else {
              Color.White.copy(alpha = 0.85f)
            }
          ),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .let { mod ->
              if (cardSubmitEnabled) {
                mod.liquidGlassAccent(shape = RoundedCornerShape(14.dp), baseColor = SignalEmerald)
              } else {
                mod
              }
            }
            .testTag("submit_rake_draft_card_button"),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          shape = RoundedCornerShape(14.dp)
        ) {
          Icon(
            imageVector = if (isPendingDraftSentUnchanged) Icons.Default.CheckCircle else Icons.AutoMirrored.Filled.Send,
            contentDescription = null,
            tint = if (isPendingDraftSentUnchanged) SignalEmerald else Color.White,
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = when {
              isPendingDraftSentUnchanged -> stringResource(R.string.rake_schedule_draft_sent_button)
              pendingDraft != null -> stringResource(R.string.rake_schedule_draft_update_button)
              else -> stringResource(R.string.rake_schedule_send_supervisor_approval_btn)
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.Bold
          )
        }

        if (hasUnsentLocalStaged) {
          OutlinedButton(
            onClick = onDiscardLocal,
            enabled = !isBusy,
            border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.5f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = SignalCrimson),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("discard_rake_draft_card_button"),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            shape = RoundedCornerShape(14.dp)
          ) {
            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.rake_schedule_discard_draft_btn), fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

/**
 * Sticky bottom Save / Send for Approval action bar for Rake Manager > Today's Schedule.
 * Matches Shifts tab's ShiftSaveActionBar so Storemate and Supervisors can submit or save
 * without scrolling back to the top after filling Road 1, Road 2, Road 3, or Road Ext.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RakeScheduleActionBar(
  isApprovalWorkflow: Boolean,
  hasPendingDraft: Boolean,
  isPendingDraftSentUnchanged: Boolean,
  hasUnsavedEdits: Boolean,
  isSaved: Boolean,
  occupiedRoadsCount: Int,
  scheduledItemsCount: Int,
  hasDraftContent: Boolean,
  isBusy: Boolean,
  onPrimaryAction: () -> Unit,
  onDiscard: () -> Unit,
  modifier: Modifier = Modifier
) {
  val isConfirmedSaved = when {
    isApprovalWorkflow -> isPendingDraftSentUnchanged
    else -> !hasUnsavedEdits && isSaved
  }
  val primaryEnabled = !isBusy && !isConfirmedSaved && (!isApprovalWorkflow || hasDraftContent)
  val primaryLabel = when {
    !isApprovalWorkflow && isConfirmedSaved -> stringResource(R.string.rake_schedule_saved_button)
    !isApprovalWorkflow -> stringResource(R.string.rake_schedule_save_button)
    isConfirmedSaved -> stringResource(R.string.rake_schedule_draft_sent_button)
    hasPendingDraft -> stringResource(R.string.rake_schedule_draft_update_button)
    else -> stringResource(R.string.rake_schedule_draft_button)
  }
  val primaryIcon = when {
    isConfirmedSaved -> Icons.Default.CheckCircle
    isApprovalWorkflow -> Icons.AutoMirrored.Filled.Send
    else -> Icons.Default.Save
  }
  val primaryAccentColor = if (isApprovalWorkflow) SignalEmerald else RailwayCobalt
  val primaryTestTag = if (isApprovalWorkflow) {
    "bottom_submit_rake_draft_button"
  } else {
    "bottom_save_rake_schedule_button"
  }
  val discardTestTag = if (isApprovalWorkflow) {
    "bottom_discard_rake_draft_button"
  } else {
    "bottom_discard_rake_schedule_button"
  }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp, vertical = 6.dp),
    contentAlignment = Alignment.Center
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 760.dp)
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
          text = "Roads: $occupiedRoadsCount · $scheduledItemsCount scheduled",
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
              text = if (isApprovalWorkflow) "STAGED" else "UNSAVED",
              tintColor = SafetyAmberContainer.copy(alpha = 0.8f),
              textColor = SafetyAmberOnContainer,
              borderColor = SafetyAmber,
              modifier = Modifier.align(Alignment.CenterVertically)
            )
          }
          !isApprovalWorkflow && isSaved -> {
            GlassPillBadge(
              text = stringResource(R.string.rake_schedule_saved_badge),
              tintColor = SignalEmeraldContainer.copy(alpha = 0.8f),
              textColor = SignalEmeraldOnContainer,
              borderColor = SignalEmerald,
              modifier = Modifier.align(Alignment.CenterVertically)
            )
          }
          isApprovalWorkflow && isPendingDraftSentUnchanged -> {
            GlassPillBadge(
              text = stringResource(R.string.shifts_sent_badge),
              tintColor = DepotTealContainer.copy(alpha = 0.8f),
              textColor = DepotTealOnContainer,
              borderColor = DepotTeal,
              modifier = Modifier.align(Alignment.CenterVertically)
            )
          }
        }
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
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .let { mod ->
              if (primaryEnabled) {
                mod.liquidGlassAccent(shape = RoundedCornerShape(14.dp), baseColor = primaryAccentColor)
              } else {
                mod
              }
            }
            .testTag(primaryTestTag),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          shape = RoundedCornerShape(14.dp)
        ) {
          Icon(
            imageVector = primaryIcon,
            contentDescription = null,
            tint = if (isConfirmedSaved) SignalEmerald else Color.White,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = primaryLabel,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        if (hasUnsavedEdits) {
          OutlinedButton(
            onClick = onDiscard,
            enabled = !isBusy,
            border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.55f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = SignalCrimson),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag(discardTestTag),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            shape = RoundedCornerShape(14.dp)
          ) {
            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.rake_schedule_discard_draft_btn), fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}
