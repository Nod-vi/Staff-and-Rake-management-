package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DirectionsSubway
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Train
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.RakeCategory
import com.example.model.RakeFormation
import com.example.model.RakePositionEngine
import com.example.model.RakePositionGroup
import com.example.model.RakePositionRecord
import com.example.model.RakePositionSession
import com.example.model.RakePositionTag
import com.example.model.ResolvedRoleAccess
import com.example.model.ShiftSlotAssignment
import com.example.model.UserRole
import com.example.share.RakePositionExporter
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
import com.example.ui.theme.liquidGlassAccent
import com.example.ui.theme.liquidGlassSurface
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val RakePosDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy")
private val RakePosDayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RakePositionTabContent(
  rakes: List<RakeFormation>,
  rakePositions: List<RakePositionRecord>,
  roleAccess: ResolvedRoleAccess,
  linkedStaffId: String,
  assignments: List<ShiftSlotAssignment>,
  isBusy: Boolean,
  onSaveRakePosition: (LocalDate, RakePositionSession, Map<String, String>, String, Map<String, String>, Map<String, String>) -> Unit,
  showKzjRakesInShare: Boolean = false,
  onToggleShowKzjRakesInShare: (Boolean) -> Unit = {},
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val isAdmin = roleAccess.role == UserRole.ADMIN
  val today = remember { LocalDate.now() }
  var activeDateIso by rememberSaveable { mutableStateOf(today.toString()) }
  val activeDate = remember(activeDateIso) {
    runCatching { LocalDate.parse(activeDateIso) }.getOrDefault(today)
  }
  var activeSessionName by rememberSaveable {
    mutableStateOf(RakePositionEngine.defaultSessionForHour(LocalTime.now().hour).name)
  }
  val activeSession = remember(activeSessionName) {
    RakePositionSession.fromRaw(activeSessionName)
  }

  val isPastDate = remember(activeDate, today) { activeDate.isBefore(today) }
  val isPastDateLockedForUser = isPastDate && !isAdmin
  val hasFullAccess = remember(roleAccess) {
    RakePositionEngine.hasFullRakePositionAccess(roleAccess)
  }
  val isAssignedStationForActiveSession = remember(activeDate, activeSession, linkedStaffId, assignments) {
    RakePositionEngine.isAssignedStationStaffForSession(
      date = activeDate,
      session = activeSession,
      linkedStaffId = linkedStaffId,
      assignments = assignments
    )
  }
  val otherSession = if (activeSession == RakePositionSession.MORNING) {
    RakePositionSession.EVENING
  } else {
    RakePositionSession.MORNING
  }
  val isAssignedStationForOtherSession = remember(activeDate, otherSession, linkedStaffId, assignments) {
    RakePositionEngine.isAssignedStationStaffForSession(
      date = activeDate,
      session = otherSession,
      linkedStaffId = linkedStaffId,
      assignments = assignments
    )
  }
  val canEdit = !isPastDateLockedForUser && (hasFullAccess || isAssignedStationForActiveSession)

  val activeDocId = remember(activeDate, activeSession) {
    RakePositionEngine.documentId(activeDate, activeSession)
  }
  val savedRecord = remember(rakePositions, activeDocId, activeDate, activeSession) {
    rakePositions.firstOrNull {
      it.id == activeDocId || (it.date == activeDate.toString() && it.sessionEnum == activeSession)
    }
  }

  val isMorningSession = activeSession == RakePositionSession.MORNING
  val allowedSessionKeys = remember(activeSession) {
    RakePositionEngine.tagsForSession(activeSession).mapTo(HashSet()) { it.name }
  }

  var draftSelections by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
  var draftTrainNumbers by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
  var draftTmrNumbers by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
  var draftRemarks by remember { mutableStateOf("") }
  var activePickerTag by remember { mutableStateOf<RakePositionTag?>(null) }
  var showClearConfirm by remember { mutableStateOf(false) }
  var showShareDialog by remember { mutableStateOf(false) }

  LaunchedEffect(
    activeDocId,
    savedRecord?.positions,
    savedRecord?.trainNumbers,
    savedRecord?.tmrNumbers,
    savedRecord?.remarks,
    allowedSessionKeys
  ) {
    draftSelections = RakePositionEngine.normalizeTagMapKeys(savedRecord?.positions ?: emptyMap())
      .filterKeys { it in allowedSessionKeys }
    draftTrainNumbers = RakePositionEngine.normalizeTagMapKeys(savedRecord?.trainNumbers ?: emptyMap())
      .filterKeys { it in allowedSessionKeys }
    draftTmrNumbers = RakePositionEngine.normalizeTagMapKeys(savedRecord?.tmrNumbers ?: emptyMap())
      .filterKeys { it in allowedSessionKeys }
    draftRemarks = savedRecord?.remarks.orEmpty()
  }

  val rakesById = remember(rakes) { rakes.associateBy { it.id.trim() } }
  val emuAssignedCount = remember(draftSelections) {
    RakePositionTag.emuTags.count { !draftSelections[it.name].isNullOrBlank() }
  }
  val memuAssignedCount = remember(draftSelections, isMorningSession) {
    if (!isMorningSession) 0 else RakePositionTag.memuTags.count { !draftSelections[it.name].isNullOrBlank() }
  }
  val hasUnsavedChanges = remember(
    draftSelections,
    draftTrainNumbers,
    draftTmrNumbers,
    draftRemarks,
    savedRecord,
    allowedSessionKeys
  ) {
    val savedPositions = RakePositionEngine.normalizeTagMapKeys(savedRecord?.positions ?: emptyMap())
      .filterKeys { it in allowedSessionKeys }
    val savedTrains = RakePositionEngine.normalizeTagMapKeys(savedRecord?.trainNumbers ?: emptyMap())
      .filterKeys { it in allowedSessionKeys }
    val savedTmrs = RakePositionEngine.normalizeTagMapKeys(savedRecord?.tmrNumbers ?: emptyMap())
      .filterKeys { it in allowedSessionKeys }
    val savedRemarks = savedRecord?.remarks.orEmpty()
    draftSelections != savedPositions ||
      draftTrainNumbers != savedTrains ||
      draftTmrNumbers != savedTmrs ||
      draftRemarks.trim() != savedRemarks.trim()
  }

  val savedTimestampLabel = remember(savedRecord?.updatedAt) {
    val dateObj = savedRecord?.updatedAt?.toDate() ?: return@remember ""
    SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(dateObj)
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("rake_position_list"),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    // 0. Admin-only Top Toggle: Show or Hide KZJ Rakes (SC, DKJ, BPQ MEMU) in Shared Image
    if (isAdmin) {
      item(key = "admin_kzj_share_toggle") {
        GlassTile(
          modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 780.dp)
            .testTag("rake_pos_kzj_share_toggle"),
          shape = RoundedCornerShape(18.dp),
          topColor = GlassSurfaceBright,
          bottomColor = GlassSurfaceMid
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable(enabled = !isBusy) {
                onToggleShowKzjRakesInShare(!showKzjRakesInShare)
              }
              .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            GlassIconOrb(
              modifier = Modifier.size(38.dp),
              tintColor = if (showKzjRakesInShare) SignalEmeraldContainer else SafetyAmberContainer
            ) {
              Icon(
                imageVector = if (showKzjRakesInShare) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                contentDescription = stringResource(R.string.rake_position_kzj_share_toggle_title),
                tint = if (showKzjRakesInShare) SignalEmerald else SafetyAmber,
                modifier = Modifier.size(20.dp)
              )
            }
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Text(
                  text = stringResource(R.string.rake_position_kzj_share_toggle_title),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.align(Alignment.CenterVertically)
                )
                GlassPillBadge(
                  text = stringResource(R.string.rake_position_admin_only_badge),
                  tintColor = RailwayCobaltContainer,
                  textColor = RailwayCobaltOnContainer,
                  maxLines = 1,
                  modifier = Modifier.align(Alignment.CenterVertically)
                )
              }
              Text(
                text = stringResource(
                  if (showKzjRakesInShare) {
                    R.string.rake_position_kzj_share_shown_subtitle
                  } else {
                    R.string.rake_position_kzj_share_hidden_subtitle
                  }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Switch(
              checked = showKzjRakesInShare,
              onCheckedChange = { onToggleShowKzjRakesInShare(it) },
              enabled = !isBusy,
              colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = SignalEmerald,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
              ),
              modifier = Modifier.testTag("rake_pos_kzj_share_switch")
            )
          }
        }
      }
    }

    // 1. Date, Morning/Evening Session, Summary & Actions Header Card
    item(key = "header_controls") {
      GlassTile(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 780.dp),
        shape = RoundedCornerShape(22.dp),
        topColor = GlassSurfaceBright,
        bottomColor = GlassSurfaceMid
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          // Date Navigation Bar
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            IconButton(
              onClick = { activeDateIso = activeDate.minusDays(1).toString() },
              modifier = Modifier
                .size(48.dp)
                .testTag("rake_pos_prev_date")
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.rake_position_prev_date_cd),
                tint = MaterialTheme.colorScheme.onSurface
              )
            }

            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier.weight(1f)
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Text(
                  text = activeDate.format(RakePosDateFormatter),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface
                )
                if (activeDate != today) {
                  GlassPillBadge(
                    text = "Today",
                    tintColor = RailwayCobaltContainer,
                    textColor = RailwayCobaltOnContainer,
                    modifier = Modifier
                      .clickable { activeDateIso = today.toString() }
                      .testTag("rake_pos_today_button")
                  )
                }
              }
              Text(
                text = activeDate.format(RakePosDayFormatter),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }

            IconButton(
              onClick = { activeDateIso = activeDate.plusDays(1).toString() },
              modifier = Modifier
                .size(48.dp)
                .testTag("rake_pos_next_date")
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.rake_position_next_date_cd),
                tint = MaterialTheme.colorScheme.onSurface
              )
            }
          }

          // Morning / Evening Segmented Toggle
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            RakePositionSession.entries.forEach { session ->
              val selected = activeSession == session
              val icon = if (session == RakePositionSession.MORNING) {
                Icons.Filled.WbSunny
              } else {
                Icons.Filled.NightsStay
              }
              val labelRes = if (session == RakePositionSession.MORNING) {
                R.string.rake_position_morning
              } else {
                R.string.rake_position_evening
              }
              Box(
                modifier = (if (selected) {
                  Modifier.liquidGlassAccent(
                    shape = RoundedCornerShape(14.dp),
                    baseColor = if (session == RakePositionSession.MORNING) RailwayCobalt else DepotTeal,
                    highlightColor = if (session == RakePositionSession.MORNING) RailwayCobalt else DepotTeal
                  )
                } else {
                  Modifier.liquidGlassSurface(
                    shape = RoundedCornerShape(14.dp),
                    topColor = GlassSurfaceBright,
                    bottomColor = GlassSurfaceSoft,
                    borderWidth = 1.dp
                  )
                })
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .clickable { activeSessionName = session.name }
                  .padding(horizontal = 12.dp, vertical = 10.dp)
                  .testTag("rake_pos_session_${session.name}"),
                contentAlignment = Alignment.Center
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                  )
                  Text(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                  )
                }
              }
            }
          }

          // Live Completion & Status Badges
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            GlassPillBadge(
              text = "EMU $emuAssignedCount/${RakePositionTag.emuTags.size}",
              tintColor = RailwayCobaltContainer,
              textColor = RailwayCobaltOnContainer
            )
            if (isMorningSession) {
              GlassPillBadge(
                text = "MEMU $memuAssignedCount/${RakePositionTag.memuTags.size}",
                tintColor = DepotTealContainer,
                textColor = DepotTealOnContainer
              )
            } else {
              GlassPillBadge(
                text = "R1–R12 Only",
                tintColor = DepotTealContainer,
                textColor = DepotTealOnContainer
              )
            }
            if (isPastDateLockedForUser) {
              GlassPillBadge(
                text = stringResource(R.string.past_date_locked_badge),
                tintColor = SignalCrimsonContainer,
                textColor = SignalCrimsonOnContainer,
                borderColor = SignalCrimson
              )
            } else if (!canEdit) {
              GlassPillBadge(
                text = stringResource(R.string.rake_position_view_only),
                tintColor = GlassSurfaceSoft,
                textColor = MaterialTheme.colorScheme.onSurfaceVariant
              )
            } else {
              if (!hasFullAccess && isAssignedStationForActiveSession) {
                val shiftCode = RakePositionEngine.requiredStationShiftForSession(activeSession).code
                GlassPillBadge(
                  text = "$shiftCode Station · Edit Enabled",
                  tintColor = SignalEmeraldContainer,
                  textColor = SignalEmeraldOnContainer
                )
              }
              if (hasUnsavedChanges) {
                GlassPillBadge(
                  text = "Unsaved Changes",
                  tintColor = SafetyAmberContainer,
                  textColor = SafetyAmberOnContainer
                )
              } else if (savedRecord != null) {
                GlassPillBadge(
                  text = "Saved",
                  tintColor = SignalEmeraldContainer,
                  textColor = SignalEmeraldOnContainer
                )
              }
            }
          }

          if (isPastDateLockedForUser) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = SignalCrimsonContainer.copy(alpha = 0.55f),
              border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.35f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("rake_pos_past_date_locked_notice")
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Icon(
                  imageVector = Icons.Filled.Lock,
                  contentDescription = null,
                  tint = SignalCrimson,
                  modifier = Modifier.size(18.dp)
                )
                Text(
                  text = stringResource(
                    R.string.rake_position_past_date_locked_notice,
                    activeDate.format(RakePosDateFormatter)
                  ),
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.Medium,
                  color = SignalCrimsonOnContainer,
                  modifier = Modifier.weight(1f)
                )
              }
            }
          } else if (!canEdit) {
            val requiredShiftCode = RakePositionEngine.requiredStationShiftForSession(activeSession).code
            val otherShiftCode = RakePositionEngine.requiredStationShiftForSession(otherSession).code
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = GlassSurfaceSoft,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("rake_pos_station_shift_notice")
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Text(
                  text = if (isAssignedStationForOtherSession) {
                    "You are assigned to $otherShiftCode Station on $activeDate. Switch to ${otherSession.label} to update."
                  } else {
                    "${activeSession.label} position is updated by $requiredShiftCode Station assigned staff or ShiftIncharge & above."
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.weight(1f)
                )
                if (isAssignedStationForOtherSession) {
                  TextButton(
                    onClick = { activeSessionName = otherSession.name },
                    modifier = Modifier
                      .heightIn(min = 48.dp)
                      .testTag("rake_pos_switch_assigned_session")
                  ) {
                    Text(
                      text = otherSession.label,
                      fontWeight = FontWeight.Bold
                    )
                  }
                }
              }
            }
          }

          // Action Buttons
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            if (canEdit) {
              Button(
                onClick = {
                  onSaveRakePosition(
                    activeDate,
                    activeSession,
                    draftSelections,
                    draftRemarks,
                    draftTrainNumbers,
                    draftTmrNumbers
                  )
                },
                enabled = !isBusy,
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("rake_pos_save_button"),
                colors = ButtonDefaults.buttonColors(containerColor = RailwayCobalt)
              ) {
                Icon(
                  imageVector = Icons.Filled.Save,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.rake_position_save_button),
                  fontWeight = FontWeight.SemiBold
                )
              }

              OutlinedButton(
                onClick = { showClearConfirm = true },
                enabled = !isBusy && (
                  draftSelections.isNotEmpty() ||
                    draftTrainNumbers.isNotEmpty() ||
                    draftTmrNumbers.isNotEmpty() ||
                    draftRemarks.isNotBlank()
                  ),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("rake_pos_clear_button")
              ) {
                Icon(
                  imageVector = Icons.Filled.DeleteSweep,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                  tint = SignalCrimson
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.rake_position_clear_button),
                  color = SignalCrimson
                )
              }
            }

            FilledTonalButton(
              onClick = { showShareDialog = true },
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("rake_pos_share_button")
            ) {
              Icon(
                imageVector = Icons.Filled.Share,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
              )
              Spacer(Modifier.width(6.dp))
              Text(text = stringResource(R.string.rake_position_share_button))
            }
          }
        }
      }
    }

    // 2. EMU Links Card (R1 – R12: 3-Phase & Conventional EMUs ONLY)
    item(key = "emu_section") {
      RakePositionGroupCard(
        group = RakePositionGroup.EMU,
        session = activeSession,
        tags = RakePositionTag.emuTags,
        assignedCount = emuAssignedCount,
        tagBadgeWidth = 68.dp,
        accentColor = RailwayCobalt,
        accentContainer = RailwayCobaltContainer,
        accentOnContainer = RailwayCobaltOnContainer,
        placeholderText = stringResource(R.string.rake_position_select_emu),
        unassignedText = stringResource(R.string.rake_position_unassigned),
        draftSelections = draftSelections,
        draftTrainNumbers = draftTrainNumbers,
        draftTmrNumbers = draftTmrNumbers,
        savedLabels = savedRecord?.positionLabels ?: emptyMap(),
        rakesById = rakesById,
        canEdit = canEdit,
        onTagClick = { tag ->
          if (canEdit) activePickerTag = tag
        }
      )
    }

    // 3. MEMU Links & Trains Card (Morning session ONLY)
    if (isMorningSession) {
      item(key = "memu_section") {
        RakePositionGroupCard(
          group = RakePositionGroup.MEMU,
          session = activeSession,
          tags = RakePositionTag.memuTags,
          assignedCount = memuAssignedCount,
          tagBadgeWidth = 128.dp,
          accentColor = DepotTeal,
          accentContainer = DepotTealContainer,
          accentOnContainer = DepotTealOnContainer,
          placeholderText = stringResource(R.string.rake_position_select_memu),
          unassignedText = stringResource(R.string.rake_position_unassigned),
          draftSelections = draftSelections,
          draftTrainNumbers = draftTrainNumbers,
          draftTmrNumbers = draftTmrNumbers,
          savedLabels = savedRecord?.positionLabels ?: emptyMap(),
          rakesById = rakesById,
          canEdit = canEdit,
          onTagClick = { tag ->
            if (canEdit) activePickerTag = tag
          }
        )
      }
    } else {
      item(key = "evening_memu_info") {
        GlassTile(
          modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 780.dp)
            .testTag("rake_pos_evening_memu_notice"),
          shape = RoundedCornerShape(20.dp),
          topColor = GlassSurfaceBright,
          bottomColor = GlassSurfaceSoft,
          tintColor = DepotTeal.copy(alpha = 0.05f)
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(
              imageVector = Icons.Filled.WbSunny,
              contentDescription = null,
              tint = DepotTeal,
              modifier = Modifier.size(20.dp)
            )
            Text(
              text = "67785, 17693, 67776, 67764 (KZJ-SC), 67765 (KZJ-DKJ) & 17003 (Ramagiri MEMU) are updated in the Morning session only.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(1f)
            )
            TextButton(
              onClick = { activeSessionName = RakePositionSession.MORNING.name },
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("rake_pos_switch_morning_button")
            ) {
              Text("Morning", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }

    // 4. Remarks & Metadata Footer Card
    item(key = "remarks_footer") {
      GlassTile(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 780.dp),
        shape = RoundedCornerShape(22.dp),
        topColor = GlassSurfaceBright,
        bottomColor = GlassSurfaceMid
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          if (canEdit) {
            OutlinedTextField(
              value = draftRemarks,
              onValueChange = { draftRemarks = it.take(300) },
              label = { Text(stringResource(R.string.rake_position_remarks_label)) },
              placeholder = { Text(stringResource(R.string.rake_position_remarks_placeholder)) },
              minLines = 2,
              maxLines = 4,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("rake_pos_remarks_input")
            )
            if (hasUnsavedChanges) {
              Button(
                onClick = {
                  onSaveRakePosition(
                    activeDate,
                    activeSession,
                    draftSelections,
                    draftRemarks,
                    draftTrainNumbers,
                    draftTmrNumbers
                  )
                },
                enabled = !isBusy,
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("rake_pos_save_bottom_button"),
                colors = ButtonDefaults.buttonColors(containerColor = RailwayCobalt)
              ) {
                Icon(
                  imageVector = Icons.Filled.Save,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = "${stringResource(R.string.rake_position_save_button)} (${activeSession.label})",
                  fontWeight = FontWeight.Bold
                )
              }
            }
          } else if (draftRemarks.isNotBlank()) {
            Text(
              text = stringResource(R.string.rake_position_remarks_label),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
              text = draftRemarks,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface
            )
          }

          if (savedRecord != null) {
            val updater = savedRecord.updatedByName.ifBlank { "Depot Control" }
            val metaText = if (savedTimestampLabel.isNotBlank()) {
              "Last updated by $updater · $savedTimestampLabel"
            } else {
              "Last updated by $updater"
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                imageVector = if (canEdit) Icons.Filled.CheckCircle else Icons.Filled.Visibility,
                contentDescription = null,
                tint = if (canEdit) SignalEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
              )
              Text(
                text = metaText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          } else {
            Text(
              text = if (canEdit) {
                "No ${activeSession.label.lowercase()} position saved for $activeDate yet. Select rakes above and tap Save Position."
              } else {
                "No ${activeSession.label.lowercase()} rake position has been published for $activeDate yet."
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    }
  }

  // Searchable Rake Picker Dialog (enforces EMU/MEMU category + hides already-selected rakes)
  val pickerTag = activePickerTag
  if (pickerTag != null) {
    RakeTagPickerDialog(
      tag = pickerTag,
      allRakes = rakes,
      currentSelections = draftSelections,
      onDismiss = { activePickerTag = null },
      onSelectRake = { rakeId ->
        val updated = LinkedHashMap(draftSelections)
        if (rakeId.isNullOrBlank()) {
          updated.remove(pickerTag.name)
        } else {
          updated[pickerTag.name] = rakeId
        }
        draftSelections = updated
        activePickerTag = null
      }
    )
  }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      title = {
        Text(
          text = stringResource(R.string.rake_position_clear_confirm_title, activeSession.label),
          fontWeight = FontWeight.Bold
        )
      },
      text = {
        Text(
          text = stringResource(
            R.string.rake_position_clear_confirm_body,
            draftSelections.count { it.value.isNotBlank() },
            activeDate,
            activeSession.label
          )
        )
      },
      confirmButton = {
        Button(
          onClick = {
            draftSelections = emptyMap()
            draftTrainNumbers = emptyMap()
            draftTmrNumbers = emptyMap()
            draftRemarks = ""
            showClearConfirm = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = SignalCrimson),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("rake_pos_clear_confirm_button")
        ) {
          Text("Clear All")
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showClearConfirm = false },
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("Cancel")
        }
      }
    )
  }

  if (showShareDialog) {
    RakePositionShareDialog(
      date = activeDate,
      session = activeSession,
      allRakes = rakes,
      assignments = assignments,
      draftSelections = draftSelections,
      savedLabels = savedRecord?.positionLabels ?: emptyMap(),
      draftTrainNumbers = draftTrainNumbers,
      draftTmrNumbers = draftTmrNumbers,
      remarks = draftRemarks,
      canEdit = canEdit,
      includeKzjRakes = showKzjRakesInShare,
      onUpdateSheetMetadata = { updatedTrains, updatedTmrs ->
        draftTrainNumbers = updatedTrains
        draftTmrNumbers = updatedTmrs
      },
      onShareText = {
        val shareBody = RakePositionEngine.formatShareText(
          date = activeDate,
          session = activeSession,
          positions = draftSelections,
          positionLabels = savedRecord?.positionLabels ?: emptyMap(),
          allRakes = rakes,
          remarks = draftRemarks,
          includeKzjRakes = showKzjRakesInShare
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(
            Intent.EXTRA_SUBJECT,
            "Rake Position — $activeDate (${activeSession.label})"
          )
          putExtra(Intent.EXTRA_TEXT, shareBody)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share Rake Position"))
      },
      onDismiss = { showShareDialog = false }
    )
  }
}

@Composable
private fun RakePositionGroupCard(
  group: RakePositionGroup,
  session: RakePositionSession,
  tags: List<RakePositionTag>,
  assignedCount: Int,
  tagBadgeWidth: Dp,
  accentColor: Color,
  accentContainer: Color,
  accentOnContainer: Color,
  placeholderText: String,
  unassignedText: String,
  draftSelections: Map<String, String>,
  draftTrainNumbers: Map<String, String>,
  draftTmrNumbers: Map<String, String>,
  savedLabels: Map<String, String>,
  rakesById: Map<String, RakeFormation>,
  canEdit: Boolean,
  onTagClick: (RakePositionTag) -> Unit
) {
  GlassTile(
    modifier = Modifier
      .fillMaxWidth()
      .widthIn(max = 780.dp),
    shape = RoundedCornerShape(22.dp),
    topColor = GlassSurfaceBright,
    bottomColor = GlassSurfaceMid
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
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        GlassIconOrb(
          modifier = Modifier.size(40.dp),
          tintColor = accentContainer
        ) {
          Icon(
            imageVector = if (group == RakePositionGroup.EMU) {
              Icons.Filled.DirectionsSubway
            } else {
              Icons.Filled.Train
            },
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(22.dp)
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = group.label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = group.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        GlassPillBadge(
          text = "$assignedCount/${tags.size}",
          tintColor = accentContainer,
          textColor = accentOnContainer
        )
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

      tags.forEach { tag ->
        val selectedId = draftSelections[tag.name]?.trim().orEmpty()
        val selectedRake = rakesById[selectedId]
        val isCancelled = RakePositionEngine.isCancelledSelection(selectedId)
        val isCustomText = RakePositionEngine.isCustomTextSelection(selectedId)
        val displayLabel = RakePositionEngine.resolveDisplayLabel(
          tag = tag,
          positions = draftSelections,
          positionLabels = savedLabels,
          rakesById = rakesById
        )
        val isFilled = displayLabel.isNotBlank()
        val effectiveTrainNo = RakePositionEngine.effectiveTrainNumber(
          tag = tag,
          session = session,
          savedTrainNumbers = draftTrainNumbers
        )
        val tmrNo = RakePositionEngine.resolveTagEntry(draftTmrNumbers, tag)

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          // Tag Label Badge (R1..R12 with Train No. or 67785, 17693, 67776, SC MEMU, DKJ MEMU, BPQ MEMU)
          Column(
            modifier = Modifier
              .width(tagBadgeWidth)
              .heightIn(min = 48.dp)
              .liquidGlassSurface(
                shape = RoundedCornerShape(14.dp),
                topColor = GlassSurfaceBright,
                bottomColor = GlassSurfaceSoft,
                tintColor = when {
                  isCancelled -> SignalCrimsonContainer
                  isFilled -> accentContainer
                  else -> Color.Transparent
                },
                borderWidth = 1.dp
              )
              .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
          ) {
            Text(
              text = tag.label,
              style = if (tag.label.length > 10) {
                MaterialTheme.typography.labelMedium
              } else {
                MaterialTheme.typography.labelLarge
              },
              fontWeight = FontWeight.ExtraBold,
              color = when {
                isCancelled -> SignalCrimsonOnContainer
                isFilled -> accentOnContainer
                else -> MaterialTheme.colorScheme.onSurface
              },
              textAlign = TextAlign.Center,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )
            if (effectiveTrainNo.isNotBlank()) {
              Text(
                text = effectiveTrainNo,
                style = MaterialTheme.typography.labelSmall,
                color = when {
                  isCancelled -> SignalCrimsonOnContainer.copy(alpha = 0.85f)
                  isFilled -> accentOnContainer.copy(alpha = 0.82f)
                  else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }

          // Dropdown Selector Field
          val dropdownModifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .liquidGlassSurface(
              shape = RoundedCornerShape(14.dp),
              topColor = if (isFilled) GlassSurfaceBright else GlassSurfaceMid,
              bottomColor = GlassSurfaceSoft,
              tintColor = if (isCancelled) SignalCrimsonContainer.copy(alpha = 0.35f) else Color.Transparent,
              borderWidth = 1.dp
            )
            .let { base ->
              if (canEdit) {
                base.clickable { onTagClick(tag) }
              } else {
                base
              }
            }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("rake_pos_tag_${tag.name}")

          Row(
            modifier = dropdownModifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.Center
            ) {
              Text(
                text = if (isFilled) {
                  displayLabel
                } else if (canEdit) {
                  placeholderText
                } else {
                  unassignedText
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isFilled) FontWeight.Bold else FontWeight.Normal,
                color = when {
                  isCancelled -> SignalCrimson
                  isFilled -> MaterialTheme.colorScheme.onSurface
                  else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              when {
                isCancelled -> {
                  val cancelMeta = if (tmrNo.isNotBlank()) {
                    "${stringResource(R.string.rake_position_cancelled_subtitle)} · TMR: $tmrNo"
                  } else {
                    stringResource(R.string.rake_position_cancelled_subtitle)
                  }
                  Text(
                    text = cancelMeta,
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalCrimson.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                isCustomText -> {
                  val customMeta = if (tmrNo.isNotBlank()) {
                    "${stringResource(R.string.rake_position_custom_subtitle)} · TMR: $tmrNo"
                  } else {
                    stringResource(R.string.rake_position_custom_subtitle)
                  }
                  Text(
                    text = customMeta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                selectedRake != null -> {
                  val metaParts = buildList {
                    add(shortRakeCategoryLabel(selectedRake.categoryEnum))
                    if (selectedRake.coaches.isNotEmpty()) add("${selectedRake.coaches.size}-Car")
                    if (selectedRake.tcasFitted) add("TCAS")
                    if (tmrNo.isNotBlank()) add("TMR: $tmrNo")
                  }
                  Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                tmrNo.isNotBlank() -> {
                  Text(
                    text = "TMR: $tmrNo",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
            }

            if (canEdit) {
              Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = "Choose rake for ${tag.label}",
                tint = when {
                  isCancelled -> SignalCrimson
                  isFilled -> accentColor
                  else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(24.dp)
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun RakeTagPickerDialog(
  tag: RakePositionTag,
  allRakes: List<RakeFormation>,
  currentSelections: Map<String, String>,
  onDismiss: () -> Unit,
  onSelectRake: (String?) -> Unit
) {
  var searchQuery by remember { mutableStateOf("") }
  val currentSelectedId = currentSelections[tag.name]?.trim().orEmpty()
  var customTextInput by remember(tag.name, currentSelectedId) {
    mutableStateOf(RakePositionEngine.decodeCustomText(currentSelectedId))
  }
  val isCancelledSelected = RakePositionEngine.isCancelledSelection(currentSelectedId)
  val isCustomSelected = RakePositionEngine.isCustomTextSelection(currentSelectedId)

  val totalEligibleCount = remember(allRakes, tag.group) {
    allRakes.count { RakePositionEngine.isEligibleForGroup(it, tag.group) }
  }
  val availableRakes = remember(tag, allRakes, currentSelections) {
    RakePositionEngine.availableRakesForTag(
      tag = tag,
      allRakes = allRakes,
      currentSelections = currentSelections
    )
  }
  val usedElsewhereCount = (totalEligibleCount - availableRakes.size).coerceAtLeast(0)

  val filteredRakes = remember(availableRakes, searchQuery) {
    val q = searchQuery.trim()
    if (q.isBlank()) {
      availableRakes
    } else {
      availableRakes.filter { rake ->
        rake.rakeName.contains(q, ignoreCase = true) ||
          rake.make.contains(q, ignoreCase = true) ||
          shortRakeCategoryLabel(rake.categoryEnum).contains(q, ignoreCase = true)
      }
    }
  }

  val submitCustomText = {
    val encoded = RakePositionEngine.encodeCustomText(customTextInput)
    if (encoded.isNotBlank()) {
      onSelectRake(encoded)
    }
  }

  var showPickerClearConfirm by remember { mutableStateOf(false) }

  val accent = if (tag.group == RakePositionGroup.EMU) RailwayCobalt else DepotTeal
  val selectedTint = if (tag.group == RakePositionGroup.EMU) RailwayCobaltContainer else DepotTealContainer

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth(0.92f)
        .widthIn(max = 520.dp)
        .heightIn(max = 640.dp),
      shape = RoundedCornerShape(24.dp),
      color = GlassPopupSurface,
      tonalElevation = 6.dp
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
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Select Rake for ${tag.label}",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface
            )
            Text(
              text = "${availableRakes.size} available · $usedElsewhereCount assigned elsewhere",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .size(48.dp)
              .testTag("rake_pos_picker_close")
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = stringResource(R.string.rake_position_close_picker_cd)
            )
          }
        }

        // Category scope chip
        GlassPillBadge(
          text = tag.group.subtitle,
          tintColor = if (tag.group == RakePositionGroup.EMU) RailwayCobaltContainer else DepotTealContainer,
          textColor = if (tag.group == RakePositionGroup.EMU) RailwayCobaltOnContainer else DepotTealOnContainer
        )

        // Search input
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          singleLine = true,
          placeholder = { Text(stringResource(R.string.rake_position_search_placeholder)) },
          leadingIcon = {
            Icon(imageVector = Icons.Filled.Search, contentDescription = null)
          },
          trailingIcon = if (searchQuery.isNotBlank()) {
            {
              IconButton(onClick = { searchQuery = "" }) {
                Icon(imageVector = Icons.Filled.Clear, contentDescription = "Clear search")
              }
            }
          } else {
            null
          },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("rake_pos_picker_search")
        )

        // Clear existing selection option
        if (currentSelectedId.isNotBlank()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .liquidGlassSurface(
                shape = RoundedCornerShape(14.dp),
                topColor = GlassSurfaceBright,
                bottomColor = GlassSurfaceSoft,
                tintColor = SafetyAmberContainer.copy(alpha = 0.55f),
                borderWidth = 1.dp
              )
              .clickable { showPickerClearConfirm = true }
              .padding(horizontal = 12.dp, vertical = 10.dp)
              .testTag("rake_pos_picker_clear"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Filled.Clear,
              contentDescription = null,
              tint = SignalCrimson,
              modifier = Modifier.size(18.dp)
            )
            Text(
              text = stringResource(R.string.rake_position_clear_selection),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = SignalCrimson
            )
          }
        }

        // Top Options (CANCELLED + Custom Text) & Available Rakes List
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          // 1. CANCELLED option pinned at top for both EMU and MEMU
          item(key = "option_cancelled") {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .liquidGlassSurface(
                  shape = RoundedCornerShape(14.dp),
                  topColor = GlassSurfaceBright,
                  bottomColor = GlassSurfaceSoft,
                  tintColor = if (isCancelledSelected) {
                    SignalCrimsonContainer
                  } else {
                    SignalCrimsonContainer.copy(alpha = 0.45f)
                  },
                  borderWidth = 1.dp
                )
                .clickable { onSelectRake(RakePositionEngine.CANCELLED_VALUE) }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("rake_pos_option_cancelled"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Icon(
                imageVector = Icons.Filled.Cancel,
                contentDescription = null,
                tint = SignalCrimson,
                modifier = Modifier.size(20.dp)
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.rake_position_cancelled_label),
                  style = MaterialTheme.typography.bodyLarge,
                  fontWeight = FontWeight.ExtraBold,
                  color = SignalCrimsonOnContainer
                )
                Text(
                  text = stringResource(R.string.rake_position_cancelled_picker_subtitle),
                  style = MaterialTheme.typography.labelSmall,
                  color = SignalCrimsonOnContainer.copy(alpha = 0.85f)
                )
              }
              if (isCancelledSelected) {
                Icon(
                  imageVector = Icons.Filled.CheckCircle,
                  contentDescription = "Selected",
                  tint = SignalCrimson,
                  modifier = Modifier.size(22.dp)
                )
              }
            }
          }

          // 2. Custom Text input box alongside rake names for both EMU and MEMU
          item(key = "option_custom_text") {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(
                  shape = RoundedCornerShape(14.dp),
                  topColor = GlassSurfaceBright,
                  bottomColor = GlassSurfaceSoft,
                  tintColor = if (isCustomSelected) selectedTint.copy(alpha = 0.55f) else Color.Transparent,
                  borderWidth = 1.dp
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Icon(
                    imageVector = Icons.Filled.EditNote,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                  )
                  Text(
                    text = stringResource(R.string.rake_position_custom_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                  )
                }
                if (isCustomSelected) {
                  Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Selected",
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                OutlinedTextField(
                  value = customTextInput,
                  onValueChange = { updated ->
                    if (updated.length <= RakePositionEngine.MAX_CUSTOM_TEXT_LENGTH) {
                      customTextInput = updated
                    }
                  },
                  singleLine = true,
                  placeholder = {
                    Text(
                      text = stringResource(R.string.rake_position_custom_placeholder),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  },
                  keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                  keyboardActions = KeyboardActions(onDone = { submitCustomText() }),
                  trailingIcon = if (customTextInput.isNotBlank()) {
                    {
                      IconButton(onClick = { customTextInput = "" }) {
                        Icon(
                          imageVector = Icons.Filled.Clear,
                          contentDescription = "Clear custom text"
                        )
                      }
                    }
                  } else {
                    null
                  },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("rake_pos_picker_custom_input")
                )

                Button(
                  onClick = submitCustomText,
                  enabled = customTextInput.isNotBlank(),
                  colors = ButtonDefaults.buttonColors(containerColor = accent),
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("rake_pos_picker_custom_apply")
                ) {
                  Text(
                    text = stringResource(R.string.rake_position_custom_apply),
                    fontWeight = FontWeight.Bold
                  )
                }
              }
            }
          }

          if (filteredRakes.isEmpty()) {
            item(key = "rakes_empty") {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = if (availableRakes.isEmpty()) {
                    val groupName = if (tag.group == RakePositionGroup.EMU) "EMU" else "MEMU"
                    "All eligible $groupName rakes are already assigned to other tags."
                  } else {
                    "No available rakes match \"$searchQuery\"."
                  },
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center
                )
              }
            }
          } else {
            item(key = "rakes_section_header") {
              Text(
                text = if (tag.group == RakePositionGroup.EMU) {
                  stringResource(R.string.rake_position_available_emu_header)
                } else {
                  stringResource(R.string.rake_position_available_memu_header)
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
              )
            }

            itemsIndexed(
              items = filteredRakes,
              key = { index, rake -> "${rake.id.ifBlank { rake.rakeName }}_$index" }
            ) { _, rake ->
              val isSelected = rake.id.trim() == currentSelectedId
              val tint = if (isSelected) selectedTint else Color.Transparent

              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 52.dp)
                  .liquidGlassSurface(
                    shape = RoundedCornerShape(14.dp),
                    topColor = GlassSurfaceBright,
                    bottomColor = GlassSurfaceSoft,
                    tintColor = tint,
                    borderWidth = 1.dp
                  )
                  .clickable { onSelectRake(rake.id.trim()) }
                  .padding(horizontal = 12.dp, vertical = 10.dp)
                  .testTag("rake_pos_option_${rake.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = rake.rakeName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                  )
                  val details = buildList {
                    add(shortRakeCategoryLabel(rake.categoryEnum))
                    if (rake.coaches.isNotEmpty()) add("${rake.coaches.size}-Car")
                    if (rake.make.isNotBlank()) add(rake.make)
                    if (rake.tcasFitted) add("TCAS")
                  }
                  Text(
                    text = details.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }

                if (isSelected) {
                  Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Selected",
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  if (showPickerClearConfirm) {
    AlertDialog(
      onDismissRequest = { showPickerClearConfirm = false },
      title = {
        Text(
          text = stringResource(R.string.rake_position_clear_row_confirm_title, tag.label),
          fontWeight = FontWeight.Bold
        )
      },
      text = {
        Text(
          text = stringResource(R.string.rake_position_clear_row_confirm_body, tag.label)
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showPickerClearConfirm = false
            onSelectRake(null)
          },
          colors = ButtonDefaults.buttonColors(containerColor = SignalCrimson),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("rake_pos_picker_clear_confirm_button")
        ) {
          Text("Clear")
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showPickerClearConfirm = false },
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("Cancel")
        }
      }
    )
  }
}

@Composable
private fun RakePositionShareDialog(
  date: LocalDate,
  session: RakePositionSession,
  allRakes: List<RakeFormation>,
  assignments: List<ShiftSlotAssignment>,
  draftSelections: Map<String, String>,
  savedLabels: Map<String, String>,
  draftTrainNumbers: Map<String, String>,
  draftTmrNumbers: Map<String, String>,
  remarks: String,
  canEdit: Boolean,
  includeKzjRakes: Boolean = false,
  onUpdateSheetMetadata: (Map<String, String>, Map<String, String>) -> Unit,
  onShareText: () -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val allSessionTags = remember(session) { RakePositionEngine.tagsForSession(session) }
  val shareSessionTags = remember(session, includeKzjRakes) {
    RakePositionEngine.tagsForSessionShare(session, includeKzjRakes)
  }
  val defaultStaffText = remember(date, session, assignments) {
    RakePositionEngine.resolveOnDutyStaffLines(date, session, assignments).joinToString("\n")
  }
  var staffText by remember(date, session, defaultStaffText) { mutableStateOf(defaultStaffText) }
  var trainMap by remember(date, session, draftTrainNumbers) {
    mutableStateOf(
      allSessionTags.associate { tag ->
        tag.name to RakePositionEngine.effectiveTrainNumber(tag, session, draftTrainNumbers)
      }
    )
  }
  var tmrMap by remember(date, session, draftTmrNumbers) {
    mutableStateOf(
      allSessionTags.associate { tag ->
        tag.name to RakePositionEngine.resolveTagEntry(draftTmrNumbers, tag)
      }
    )
  }
  var showDetailsEditor by remember { mutableStateOf(false) }
  var isExporting by remember { mutableStateOf(false) }
  var exportError by remember { mutableStateOf<String?>(null) }

  val sheetData = remember(
    date,
    session,
    draftSelections,
    savedLabels,
    trainMap,
    tmrMap,
    allRakes,
    assignments,
    staffText,
    remarks,
    includeKzjRakes
  ) {
    val customStaff = staffText
      .lines()
      .map { it.trim() }
      .filter { it.isNotBlank() }
    RakePositionExporter.buildSheetData(
      date = date,
      session = session,
      positions = draftSelections,
      positionLabels = savedLabels,
      trainNumbers = trainMap,
      tmrNumbers = tmrMap,
      allRakes = allRakes,
      assignments = assignments,
      customStaffLines = customStaff,
      remarks = remarks,
      includeKzjRakes = includeKzjRakes
    )
  }

  val previewBitmap: Bitmap = remember(sheetData) {
    RakePositionExporter.renderSheetBitmap(sheetData)
  }
  DisposableEffect(previewBitmap) {
    onDispose {
      if (!previewBitmap.isRecycled) {
        previewBitmap.recycle()
      }
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = GlassPopupSurface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .widthIn(max = 580.dp)
        .heightIn(max = 680.dp)
        .testTag("rake_pos_share_dialog")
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
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.rake_position_share_preview_title),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold
            )
            Text(
              text = "${sheetData.dateText} · ${sheetData.dutyText}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (session == RakePositionSession.MORNING) {
              Text(
                text = stringResource(
                  if (includeKzjRakes) {
                    R.string.rake_position_share_kzj_included_note
                  } else {
                    R.string.rake_position_share_kzj_hidden_note
                  }
                ),
                style = MaterialTheme.typography.labelSmall,
                color = if (includeKzjRakes) SignalEmerald else SafetyAmber,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("rake_pos_share_kzj_status")
              )
            }
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .size(48.dp)
              .testTag("rake_pos_share_close")
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = stringResource(R.string.rake_position_close_picker_cd)
            )
          }
        }

        // Toggle Edit Staff / Train No. / TMR
        OutlinedButton(
          onClick = { showDetailsEditor = !showDetailsEditor },
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("rake_pos_share_toggle_edit")
        ) {
          Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = if (showDetailsEditor) {
              stringResource(R.string.rake_position_hide_sheet_details)
            } else {
              stringResource(R.string.rake_position_edit_sheet_details)
            },
            fontWeight = FontWeight.SemiBold
          )
        }

        if (showDetailsEditor) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f, fill = false)
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedTextField(
              value = staffText,
              onValueChange = { staffText = it.take(300) },
              label = { Text(stringResource(R.string.rake_position_on_duty_staff_label)) },
              placeholder = { Text("P RAM KUMAR-(SC)\nK DANIEL RAJ-(SC)") },
              minLines = 2,
              maxLines = 4,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("rake_pos_share_staff_input")
            )

            shareSessionTags.forEach { tag ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Text(
                  text = tag.sheetLinkLabel,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.width(104.dp),
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis
                )
                OutlinedTextField(
                  value = trainMap[tag.name].orEmpty(),
                  onValueChange = { value ->
                    val updated = trainMap.toMutableMap().apply {
                      put(tag.name, value.take(24))
                    }
                    trainMap = updated
                    if (canEdit) {
                      onUpdateSheetMetadata(updated, tmrMap)
                    }
                  },
                  singleLine = true,
                  label = { Text("Train No.") },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("rake_pos_share_train_${tag.name}")
                )
                OutlinedTextField(
                  value = tmrMap[tag.name].orEmpty(),
                  onValueChange = { value ->
                    val updated = tmrMap.toMutableMap().apply {
                      put(tag.name, value.take(20))
                    }
                    tmrMap = updated
                    if (canEdit) {
                      onUpdateSheetMetadata(trainMap, updated)
                    }
                  },
                  singleLine = true,
                  label = { Text("TMR No.") },
                  modifier = Modifier
                    .weight(1.2f)
                    .testTag("rake_pos_share_tmr_${tag.name}")
                )
              }
            }
          }
        } else {
          // Scrollable live preview of the formatted Rake Position Sheet image
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f, fill = false)
              .clip(RoundedCornerShape(14.dp))
              .verticalScroll(rememberScrollState())
          ) {
            Image(
              bitmap = previewBitmap.asImageBitmap(),
              contentDescription = "Formatted ${session.label} Rake Position Sheet Preview",
              contentScale = ContentScale.FillWidth,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("rake_pos_share_preview_image")
            )
          }
        }

        if (!exportError.isNullOrBlank()) {
          Text(
            text = exportError.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = SignalCrimson
          )
        }

        // Action Buttons
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedButton(
            onClick = {
              onShareText()
              onDismiss()
            },
            enabled = !isExporting,
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("rake_pos_share_text_button")
          ) {
            Icon(
              imageVector = Icons.Filled.Share,
              contentDescription = null,
              modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(text = stringResource(R.string.rake_position_share_text_button))
          }

          Button(
            onClick = {
              exportError = null
              isExporting = true
              scope.launch {
                try {
                  val pngFile = RakePositionExporter.createPngFile(context, sheetData)
                  val uri = RakePositionExporter.getShareUri(context, pngFile)
                  RakePositionExporter.launchImageShare(
                    context = context,
                    imageUri = uri,
                    captionText = "${sheetData.bannerTitle} · ${sheetData.dateText}",
                    chooserTitle = "Share ${session.label} Rake Position"
                  )
                  onDismiss()
                } catch (e: Exception) {
                  exportError = e.localizedMessage ?: "Failed to export rake position image."
                } finally {
                  isExporting = false
                }
              }
            },
            enabled = !isExporting,
            colors = ButtonDefaults.buttonColors(containerColor = RailwayCobalt),
            modifier = Modifier
              .weight(1.3f)
              .heightIn(min = 48.dp)
              .testTag("rake_pos_share_image_button")
          ) {
            if (isExporting) {
              CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp)
              )
            } else {
              Icon(
                imageVector = Icons.Filled.Image,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
              )
            }
            Spacer(Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.rake_position_share_image_button),
              fontWeight = FontWeight.Bold
            )
          }
        }
      }
    }
  }
}

private fun shortRakeCategoryLabel(category: RakeCategory): String = when (category) {
  RakeCategory.EMU_3PHASE_12CAR -> "3-Phase EMU"
  RakeCategory.EMU_CONV_9CAR -> "Conv EMU"
  RakeCategory.MEMU_3PHASE_12CAR -> "3-Phase MEMU"
  RakeCategory.MEMU_BHEL -> "BHEL MEMU"
  RakeCategory.SPARE_UNIT -> "Spare Unit"
  RakeCategory.VANDE_BHARAT -> "Vande Bharat"
}
