package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DirectionsSubway
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Train
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldContainer
import com.example.ui.theme.SignalEmeraldOnContainer
import com.example.ui.theme.liquidGlassAccent
import com.example.ui.theme.liquidGlassSurface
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
  onSaveRakePosition: (LocalDate, RakePositionSession, Map<String, String>, String) -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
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
  val canEdit = hasFullAccess || isAssignedStationForActiveSession

  val activeDocId = remember(activeDate, activeSession) {
    RakePositionEngine.documentId(activeDate, activeSession)
  }
  val savedRecord = remember(rakePositions, activeDocId, activeDate, activeSession) {
    rakePositions.firstOrNull {
      it.id == activeDocId || (it.date == activeDate.toString() && it.sessionEnum == activeSession)
    }
  }

  val (prevDate, prevSession) = remember(activeDate, activeSession) {
    RakePositionEngine.previousSession(activeDate, activeSession)
  }
  val prevDocId = remember(prevDate, prevSession) {
    RakePositionEngine.documentId(prevDate, prevSession)
  }
  val previousRecord = remember(rakePositions, prevDocId, prevDate, prevSession) {
    rakePositions.firstOrNull {
      it.id == prevDocId || (it.date == prevDate.toString() && it.sessionEnum == prevSession)
    }
  }
  val prevMorningDate = remember(activeDate) { activeDate.minusDays(1) }
  val prevMorningRecord = remember(rakePositions, prevMorningDate) {
    val id = RakePositionEngine.documentId(prevMorningDate, RakePositionSession.MORNING)
    rakePositions.firstOrNull {
      it.id == id || (it.date == prevMorningDate.toString() && it.sessionEnum == RakePositionSession.MORNING)
    }
  }

  val isMorningSession = activeSession == RakePositionSession.MORNING
  val allowedSessionKeys = remember(activeSession) {
    RakePositionEngine.tagsForSession(activeSession).mapTo(HashSet()) { it.name }
  }

  var draftSelections by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
  var draftRemarks by remember { mutableStateOf("") }
  var activePickerTag by remember { mutableStateOf<RakePositionTag?>(null) }
  var showClearConfirm by remember { mutableStateOf(false) }

  LaunchedEffect(activeDocId, savedRecord?.positions, savedRecord?.remarks, allowedSessionKeys) {
    draftSelections = (savedRecord?.positions ?: emptyMap()).filterKeys { it in allowedSessionKeys }
    draftRemarks = savedRecord?.remarks.orEmpty()
  }

  val rakesById = remember(rakes) { rakes.associateBy { it.id.trim() } }
  val emuAssignedCount = remember(draftSelections) {
    RakePositionTag.emuTags.count { !draftSelections[it.name].isNullOrBlank() }
  }
  val memuAssignedCount = remember(draftSelections, isMorningSession) {
    if (!isMorningSession) 0 else RakePositionTag.memuTags.count { !draftSelections[it.name].isNullOrBlank() }
  }
  val hasUnsavedChanges = remember(draftSelections, draftRemarks, savedRecord, allowedSessionKeys) {
    val savedPositions = (savedRecord?.positions ?: emptyMap()).filterKeys { it in allowedSessionKeys }
    val savedRemarks = savedRecord?.remarks.orEmpty()
    draftSelections != savedPositions || draftRemarks.trim() != savedRemarks.trim()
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
            if (!canEdit) {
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

          if (!canEdit) {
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
                  onSaveRakePosition(activeDate, activeSession, draftSelections, draftRemarks)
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

              val copyLabel = if (activeSession == RakePositionSession.EVENING) {
                stringResource(R.string.rake_position_copy_prev_morning)
              } else {
                stringResource(R.string.rake_position_copy_prev_evening)
              }
              val canCopyPrev = if (isMorningSession) {
                (previousRecord != null && previousRecord.positions.isNotEmpty()) ||
                  (prevMorningRecord != null && prevMorningRecord.positions.isNotEmpty())
              } else {
                previousRecord != null && previousRecord.positions.keys.any { it in allowedSessionKeys }
              }
              OutlinedButton(
                onClick = {
                  val mergedRaw = LinkedHashMap<String, String>()
                  val mergedLabels = LinkedHashMap<String, String>()
                  if (isMorningSession) {
                    // Carry over yesterday's Morning MEMU links first, then overlay yesterday's Evening R1–R12
                    prevMorningRecord?.let { pm ->
                      pm.positions.forEach { (k, v) -> mergedRaw[k] = v }
                      pm.positionLabels.forEach { (k, v) -> mergedLabels[k] = v }
                    }
                    previousRecord?.let { pe ->
                      pe.positions.forEach { (k, v) -> mergedRaw[k] = v }
                      pe.positionLabels.forEach { (k, v) -> mergedLabels[k] = v }
                    }
                  } else {
                    previousRecord?.let { morning ->
                      morning.positions.forEach { (k, v) -> mergedRaw[k] = v }
                      morning.positionLabels.forEach { (k, v) -> mergedLabels[k] = v }
                    }
                  }
                  val (sanitized, _) = RakePositionEngine.sanitizeAndDeduplicate(
                    rawSelections = mergedRaw,
                    allRakes = rakes,
                    existingLabels = mergedLabels,
                    session = activeSession
                  )
                  draftSelections = sanitized
                },
                enabled = !isBusy && canCopyPrev,
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("rake_pos_copy_prev_button")
              ) {
                Icon(
                  imageVector = Icons.Filled.ContentCopy,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(text = copyLabel)
              }

              OutlinedButton(
                onClick = { showClearConfirm = true },
                enabled = !isBusy && (draftSelections.isNotEmpty() || draftRemarks.isNotBlank()),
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
              onClick = {
                val shareBody = RakePositionEngine.formatShareText(
                  date = activeDate,
                  session = activeSession,
                  positions = draftSelections,
                  positionLabels = savedRecord?.positionLabels ?: emptyMap(),
                  allRakes = rakes,
                  remarks = draftRemarks
                )
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(
                    Intent.EXTRA_SUBJECT,
                    "Rake Position — $activeDate (${activeSession.label})"
                  )
                  putExtra(Intent.EXTRA_TEXT, shareBody)
                }
                context.startActivity(
                  Intent.createChooser(sendIntent, "Share Rake Position")
                )
              },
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
        tags = RakePositionTag.emuTags,
        assignedCount = emuAssignedCount,
        tagBadgeWidth = 64.dp,
        accentColor = RailwayCobalt,
        accentContainer = RailwayCobaltContainer,
        accentOnContainer = RailwayCobaltOnContainer,
        placeholderText = stringResource(R.string.rake_position_select_emu),
        unassignedText = stringResource(R.string.rake_position_unassigned),
        draftSelections = draftSelections,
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
          tags = RakePositionTag.memuTags,
          assignedCount = memuAssignedCount,
          tagBadgeWidth = 96.dp,
          accentColor = DepotTeal,
          accentContainer = DepotTealContainer,
          accentOnContainer = DepotTealOnContainer,
          placeholderText = stringResource(R.string.rake_position_select_memu),
          unassignedText = stringResource(R.string.rake_position_unassigned),
          draftSelections = draftSelections,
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
              text = "67785, 17694, 67776, SC MEMU, DKJ MEMU & BPQ MEMU are updated in the Morning session only.",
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
                  onSaveRakePosition(activeDate, activeSession, draftSelections, draftRemarks)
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
      title = { Text("Clear ${activeSession.label} Position?") },
      text = {
        Text(
          "This will clear all selected rakes in the current draft for $activeDate (${activeSession.label}). Tap Save Position afterwards to publish the cleared board."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            draftSelections = emptyMap()
            draftRemarks = ""
            showClearConfirm = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = SignalCrimson),
          modifier = Modifier.testTag("rake_pos_clear_confirm_button")
        ) {
          Text("Clear All")
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) {
          Text("Cancel")
        }
      }
    )
  }
}

@Composable
private fun RakePositionGroupCard(
  group: RakePositionGroup,
  tags: List<RakePositionTag>,
  assignedCount: Int,
  tagBadgeWidth: Dp,
  accentColor: Color,
  accentContainer: Color,
  accentOnContainer: Color,
  placeholderText: String,
  unassignedText: String,
  draftSelections: Map<String, String>,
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
        val displayLabel = RakePositionEngine.resolveDisplayLabel(
          tag = tag,
          positions = draftSelections,
          positionLabels = savedLabels,
          rakesById = rakesById
        )
        val isFilled = displayLabel.isNotBlank()

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          // Tag Label Badge (R1..R12 or 67785, 17694, 67776, SC MEMU, DKJ MEMU, BPQ MEMU)
          Box(
            modifier = Modifier
              .width(tagBadgeWidth)
              .heightIn(min = 48.dp)
              .liquidGlassSurface(
                shape = RoundedCornerShape(14.dp),
                topColor = GlassSurfaceBright,
                bottomColor = GlassSurfaceSoft,
                tintColor = if (isFilled) accentContainer else Color.Transparent,
                borderWidth = 1.dp
              )
              .padding(horizontal = 6.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = tag.label,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.ExtraBold,
              color = if (isFilled) accentOnContainer else MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.Center,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }

          // Dropdown Selector Field
          val dropdownModifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .liquidGlassSurface(
              shape = RoundedCornerShape(14.dp),
              topColor = if (isFilled) GlassSurfaceBright else GlassSurfaceMid,
              bottomColor = GlassSurfaceSoft,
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
                color = if (isFilled) {
                  MaterialTheme.colorScheme.onSurface
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              if (selectedRake != null) {
                val metaParts = buildList {
                  add(shortRakeCategoryLabel(selectedRake.categoryEnum))
                  if (selectedRake.coaches.isNotEmpty()) add("${selectedRake.coaches.size}-Car")
                  if (selectedRake.tcasFitted) add("TCAS")
                }
                Text(
                  text = metaParts.joinToString(" · "),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }

            if (canEdit) {
              Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = "Choose rake for ${tag.label}",
                tint = if (isFilled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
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

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth(0.92f)
        .widthIn(max = 520.dp)
        .heightIn(max = 620.dp),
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
              .clickable { onSelectRake(null) }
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

        // Available Rakes List
        if (filteredRakes.isEmpty()) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 24.dp),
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
        } else {
          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            items(filteredRakes, key = { it.id }) { rake ->
              val isSelected = rake.id.trim() == currentSelectedId
              val accent = if (tag.group == RakePositionGroup.EMU) RailwayCobalt else DepotTeal
              val tint = if (isSelected) {
                if (tag.group == RakePositionGroup.EMU) RailwayCobaltContainer else DepotTealContainer
              } else {
                Color.Transparent
              }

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
}

private fun shortRakeCategoryLabel(category: RakeCategory): String = when (category) {
  RakeCategory.EMU_3PHASE_12CAR -> "3-Phase EMU"
  RakeCategory.EMU_CONV_9CAR -> "Conv EMU"
  RakeCategory.MEMU_3PHASE_12CAR -> "3-Phase MEMU"
  RakeCategory.MEMU_BHEL -> "BHEL MEMU"
  RakeCategory.SPARE_UNIT -> "Spare Unit"
  RakeCategory.VANDE_BHARAT -> "Vande Bharat"
}
