package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.CandidateEvaluation
import com.example.domain.ShiftSchedulerEngine
import com.example.model.ReferenceSlotEntry
import com.example.model.ReferenceSlotSpec
import com.example.model.ReferenceWeekDay
import com.example.model.ShiftType
import com.example.model.StaffMember
import com.example.ui.theme.GlassPopupSurface
import com.example.ui.theme.GlassRimHighlight
import com.example.ui.theme.GlassSurfaceSoft
import com.example.ui.theme.SafetyAmber
import com.example.ui.theme.SafetyAmberContainer
import com.example.ui.theme.SafetyAmberOnContainer
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonContainer
import com.example.ui.theme.SignalCrimsonOnContainer
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldContainer
import com.example.ui.theme.SignalEmeraldOnContainer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

@Composable
fun ReferenceShiftEditorDialog(
  dayOfWeek: DayOfWeek,
  shiftType: ShiftType,
  referenceDays: List<ReferenceWeekDay>,
  staffList: List<StaffMember>,
  canEdit: Boolean,
  showShunter: Boolean,
  isBusy: Boolean,
  onAssignSlot: (ReferenceSlotSpec, StaffMember) -> Unit,
  onClearSlot: (DayOfWeek, String) -> Unit,
  onDismiss: () -> Unit
) {
  val dayTitle = remember(dayOfWeek) {
    dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
  }
  val currentDay = remember(referenceDays, dayOfWeek) {
    referenceDays.firstOrNull { it.dayOfWeekEnum == dayOfWeek }
  }
  val slotEntryById: Map<String, ReferenceSlotEntry> = remember(currentDay) {
    currentDay?.slots.orEmpty().associateBy { it.slotId }
  }
  var addedGeneralIndices by remember(dayOfWeek, shiftType) { mutableStateOf<List<Int>>(emptyList()) }
  val specs = remember(dayOfWeek, shiftType, showShunter, currentDay, addedGeneralIndices) {
    val existingExtra = if (shiftType.isGeneralShift) {
      currentDay?.slots.orEmpty()
        .filter {
          it.shiftTypeEnum == ShiftType.SHIFT_08_17 &&
            ShiftSchedulerEngine.isGeneralStaffSlotIndex(it.slotIndex.toInt()) &&
            it.slotIndex.toInt() >= ShiftSchedulerEngine.DEFAULT_GENERAL_STAFF_SLOTS
        }
        .map { it.slotIndex.toInt() }
    } else {
      emptyList()
    }
    val all = ShiftSchedulerEngine.buildReferenceSlotsForShift(
      dayOfWeek = dayOfWeek,
      shift = shiftType,
      extraGeneralSlotIndices = (existingExtra + addedGeneralIndices).distinct().sorted()
    )
    if (showShunter) all else all.filter { it.roleType != com.example.model.SlotRoleType.SHUNTER }
  }
  val staffById = remember(staffList) { staffList.associateBy { it.id } }

  var pickingForSpec by remember { mutableStateOf<ReferenceSlotSpec?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = GlassPopupSurface,
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Reference · $dayTitle · ${shiftType.code} ${shiftType.displayName}",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
        Text(
          text = if (canEdit) {
            "Tap any slot to assign fixed master staff (unaffected by leaves or daily edits)."
          } else {
            "Fixed reference template slots (${shiftType.timeWindow})."
          },
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 420.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        specs.forEach { spec ->
          val assigned = slotEntryById[spec.slotId]
          val member = assigned?.let { staffById[it.staffId] }
          val hasConflict = if (member != null) {
            ShiftSchedulerEngine.evaluateCandidatesForReferenceSlot(spec, staffList, referenceDays)
              .firstOrNull { it.staff.id == member.id }
              ?.isFullyEligible == false
          } else {
            false
          }

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = when {
              hasConflict -> SafetyAmberContainer.copy(alpha = 0.55f)
              assigned != null -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f)
              else -> GlassSurfaceSoft
            },
            border = BorderStroke(
              1.dp,
              if (hasConflict) SafetyAmber else GlassRimHighlight
            ),
            modifier = Modifier
              .fillMaxWidth()
              .clickable(enabled = canEdit && !isBusy) {
                pickingForSpec = spec
              }
              .testTag("ref_slot_${spec.slotId}")
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = spec.label + if (!spec.isRequired) " (Optional)" else "",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (assigned != null) {
                  val desig = member?.designationEnum?.label?.let { " ($it)" }.orEmpty()
                  Text(
                    text = "${assigned.staffName}$desig",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (hasConflict) SafetyAmberOnContainer else MaterialTheme.colorScheme.onSurface
                  )
                } else {
                  Text(
                    text = if (canEdit) "Tap to assign" else "Unassigned",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                  )
                }
              }

              if (canEdit) {
                if (assigned != null) {
                  IconButton(
                    onClick = { onClearSlot(dayOfWeek, spec.slotId) },
                    enabled = !isBusy,
                    modifier = Modifier.testTag("clear_ref_slot_${spec.slotId}")
                  ) {
                    Icon(
                      imageVector = Icons.Default.Close,
                      contentDescription = "Clear reference slot",
                      tint = SignalCrimson
                    )
                  }
                } else {
                  if (shiftType.isGeneralShift &&
                    spec.roleType == com.example.model.SlotRoleType.GENERAL_DUTY &&
                    spec.slotIndex >= ShiftSchedulerEngine.DEFAULT_GENERAL_STAFF_SLOTS &&
                    spec.slotIndex in addedGeneralIndices
                  ) {
                    IconButton(
                      onClick = { addedGeneralIndices = addedGeneralIndices.filterNot { it == spec.slotIndex } },
                      enabled = !isBusy,
                      modifier = Modifier.testTag("remove_ref_extra_general_${spec.slotIndex}")
                    ) {
                      Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Remove empty general field",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                      )
                    }
                  }
                  Icon(
                    imageVector = Icons.Default.PersonAdd,
                    contentDescription = "Assign staff",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                  )
                }
              }
            }
          }
        }
        if (canEdit && shiftType.isGeneralShift) {
          val generalSlotsCount = specs.count { it.roleType == com.example.model.SlotRoleType.GENERAL_DUTY }
          OutlinedButton(
            onClick = {
              val existingIndices = specs
                .filter { it.roleType == com.example.model.SlotRoleType.GENERAL_DUTY }
                .map { it.slotIndex }
              ShiftSchedulerEngine.nextGeneralStaffSlotIndex(existingIndices)?.let { nextIdx ->
                addedGeneralIndices = (addedGeneralIndices + nextIdx).distinct().sorted()
              }
            },
            enabled = !isBusy && generalSlotsCount < ShiftSchedulerEngine.MAX_GENERAL_STAFF_SLOTS,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("add_ref_general_shift_field_button")
          ) {
            Icon(
              imageVector = Icons.Default.Add,
              contentDescription = null,
              modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add General Staff Field ($generalSlotsCount/${ShiftSchedulerEngine.MAX_GENERAL_STAFF_SLOTS})")
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp)
      ) {
        Text("Done")
      }
    }
  )

  pickingForSpec?.let { spec ->
    ReferenceCandidatePickerDialog(
      spec = spec,
      staffList = staffList,
      referenceDays = referenceDays,
      onPickStaff = { staff ->
        onAssignSlot(spec, staff)
        pickingForSpec = null
      },
      onDismiss = { pickingForSpec = null }
    )
  }
}

@Composable
private fun ReferenceCandidatePickerDialog(
  spec: ReferenceSlotSpec,
  staffList: List<StaffMember>,
  referenceDays: List<ReferenceWeekDay>,
  onPickStaff: (StaffMember) -> Unit,
  onDismiss: () -> Unit
) {
  val candidates = remember(spec, staffList, referenceDays) {
    ShiftSchedulerEngine.evaluateCandidatesForReferenceSlot(spec, staffList, referenceDays)
  }
  var pendingWarningCandidate by remember { mutableStateOf<CandidateEvaluation?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = GlassPopupSurface,
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Select Staff · ${spec.label}",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
        Text(
          text = "${spec.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${spec.shiftType.code} · Leave rules do not apply here",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    },
    text = {
      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 380.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        items(candidates, key = { it.staff.id }) { candidate ->
          val eligible = candidate.isFullyEligible
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (eligible) {
              SignalEmeraldContainer.copy(alpha = 0.35f)
            } else {
              SafetyAmberContainer.copy(alpha = 0.35f)
            },
            border = BorderStroke(
              1.dp,
              if (eligible) SignalEmerald.copy(alpha = 0.45f) else SafetyAmber.copy(alpha = 0.55f)
            ),
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                if (eligible) {
                  onPickStaff(candidate.staff)
                } else {
                  pendingWarningCandidate = candidate
                }
              }
              .testTag("ref_candidate_${candidate.staff.id}")
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(
                imageVector = if (eligible) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (eligible) SignalEmerald else SafetyAmber,
                modifier = Modifier.size(18.dp)
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "${candidate.staff.serialNo}. ${candidate.staff.name} (${candidate.staff.designationEnum.label})",
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.SemiBold
                )
                if (!eligible) {
                  Text(
                    text = candidate.conflicts.joinToString(" · ") { it.label },
                    style = MaterialTheme.typography.labelSmall,
                    color = SafetyAmberOnContainer
                  )
                } else {
                  Text(
                    text = "Eligible · Rest: ${candidate.staff.restDayEnum.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalEmeraldOnContainer
                  )
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp)
      ) {
        Text("Cancel")
      }
    }
  )

  pendingWarningCandidate?.let { warningCandidate ->
    AlertDialog(
      onDismissRequest = { pendingWarningCandidate = null },
      containerColor = GlassPopupSurface,
      title = {
        Text(
          text = "Assign ${warningCandidate.staff.name} with Warning?",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Conflicts detected in Reference Week:",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
          )
          warningCandidate.conflicts.forEach { conflict ->
            Text(
              text = "• ${conflict.label}",
              style = MaterialTheme.typography.bodySmall,
              color = SafetyAmberOnContainer
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onPickStaff(warningCandidate.staff)
            pendingWarningCandidate = null
          },
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("Assign Anyway")
        }
      },
      dismissButton = {
        TextButton(
          onClick = { pendingWarningCandidate = null },
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("Back")
        }
      }
    )
  }
}

@Composable
fun FillReferenceFromDailyDialog(
  selectedDate: LocalDate,
  isBusy: Boolean,
  onFillSelectedDayCycle: (LocalDate) -> Unit,
  onFillSunSatWeek: (LocalDate) -> Unit,
  onDismiss: () -> Unit
) {
  val shortFormatter = remember { DateTimeFormatter.ofPattern("dd MMM") }
  val sundayStart = remember(selectedDate) {
    selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
  }
  val saturdayEnd = remember(sundayStart) { sundayStart.plusDays(6) }
  val prevDate = remember(selectedDate) { selectedDate.minusDays(1) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = GlassPopupSurface,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
          imageVector = Icons.Default.Download,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary
        )
        Text(
          text = "Fill Reference from Daily Shifts",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Reference Week stores fixed Sun–Sat master assignments. Once filled, it stays unchanged when leaves or daily shifts change.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedButton(
          onClick = {
            onFillSelectedDayCycle(selectedDate)
            onDismiss()
          },
          enabled = !isBusy,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag("fill_ref_selected_day_button")
        ) {
          Column(modifier = Modifier.fillMaxWidth()) {
            Text(
              text = "Selected Daily Cycle (${selectedDate.format(shortFormatter)})",
              fontWeight = FontWeight.Bold
            )
            Text(
              text = "${prevDate.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())} 22/06 + ${selectedDate.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())} Day shifts",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }

        Button(
          onClick = {
            onFillSunSatWeek(sundayStart)
            onDismiss()
          },
          enabled = !isBusy,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag("fill_ref_full_week_button")
        ) {
          Column(modifier = Modifier.fillMaxWidth()) {
            Text(
              text = "Full Sun–Sat Week from Daily Shifts",
              fontWeight = FontWeight.Bold
            )
            Text(
              text = "Sun ${sundayStart.format(shortFormatter)} – Sat ${saturdayEnd.format(shortFormatter)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
            )
          }
        }
      }
    },
    confirmButton = {},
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

@Composable
fun CopyReferenceToWeeklyDialog(
  initialSelectedDate: LocalDate,
  isBusy: Boolean,
  onCopyToWeek: (LocalDate) -> Unit,
  onDismiss: () -> Unit
) {
  var targetWeekStart by remember(initialSelectedDate) {
    mutableStateOf(initialSelectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)))
  }
  val rangeFormatter = remember { DateTimeFormatter.ofPattern("dd MMM") }
  val yearFormatter = remember { DateTimeFormatter.ofPattern("dd MMM yyyy") }
  val weekEnd = remember(targetWeekStart) { targetWeekStart.plusDays(6) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = GlassPopupSurface,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
          imageVector = Icons.Default.ContentCopy,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary
        )
        Text(
          text = "Copy to Weekly Calendar",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Copies Sun–Sat Reference Week duties into empty Weekly Calendar slots using the same rules as Copy from Last Week (vacating slots where staff are on leave).",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = GlassSurfaceSoft,
          border = BorderStroke(1.dp, GlassRimHighlight),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            IconButton(
              onClick = { targetWeekStart = targetWeekStart.minusWeeks(1) },
              modifier = Modifier.testTag("copy_ref_target_prev_week")
            ) {
              Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous week")
            }
            Column(
              modifier = Modifier.weight(1f),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Icon(
                  imageVector = Icons.Default.CalendarMonth,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(16.dp)
                )
                Text(
                  text = "Target Week",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              Text(
                text = "Sun ${targetWeekStart.format(rangeFormatter)} – Sat ${weekEnd.format(yearFormatter)}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
              )
            }
            IconButton(
              onClick = { targetWeekStart = targetWeekStart.plusWeeks(1) },
              modifier = Modifier.testTag("copy_ref_target_next_week")
            ) {
              Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next week")
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onCopyToWeek(targetWeekStart)
          onDismiss()
        },
        enabled = !isBusy,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("confirm_copy_ref_to_weekly_button")
      ) {
        Text("Copy to Week")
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

@Composable
fun ClearReferenceConfirmDialog(
  targetWeekday: DayOfWeek?,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit
) {
  val title = if (targetWeekday == null) {
    "Clear Entire Reference Week?"
  } else {
    "Clear ${targetWeekday.getDisplayName(TextStyle.FULL, Locale.getDefault())}?"
  }
  val message = if (targetWeekday == null) {
    "This removes all assignments from the fixed Sun–Sat Reference Week sheet. Daily shifts and Weekly Calendar duties will not be affected."
  } else {
    "This removes Reference Week slots for ${targetWeekday.getDisplayName(TextStyle.FULL, Locale.getDefault())} only."
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = GlassPopupSurface,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = SignalCrimson)
        Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      }
    },
    text = {
      Text(text = message, style = MaterialTheme.typography.bodySmall)
    },
    confirmButton = {
      Button(
        onClick = {
          onConfirm()
          onDismiss()
        },
        colors = ButtonDefaults.buttonColors(
          containerColor = SignalCrimsonContainer,
          contentColor = SignalCrimsonOnContainer
        ),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("confirm_clear_ref_button")
      ) {
        Text("Clear", fontWeight = FontWeight.Bold)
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
