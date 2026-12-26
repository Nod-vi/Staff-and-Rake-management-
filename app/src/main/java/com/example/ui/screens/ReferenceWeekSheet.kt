package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DutyArea
import com.example.model.REFERENCE_WEEK_DAYS
import com.example.model.ReferenceSlotEntry
import com.example.model.ReferenceSlotSpec
import com.example.model.ReferenceWeekDay
import com.example.model.ResolvedRoleAccess
import com.example.model.RoleAccessPolicy
import com.example.model.ShiftType
import com.example.model.SlotRoleType
import com.example.model.StaffMember
import com.example.model.UserRole
import com.example.model.isMedDutyActive
import com.example.ui.theme.DepotTeal
import com.example.ui.theme.DutySheetBorder
import com.example.ui.theme.DutySheetNavy
import com.example.ui.theme.DutySheetNavyBright
import com.example.ui.theme.DutySheetPointsmanBg
import com.example.ui.theme.DutySheetPointsmanInk
import com.example.ui.theme.DutySheetShunterBg
import com.example.ui.theme.DutySheetShunterInk
import com.example.ui.theme.DutySheetSubHeaderBg
import com.example.ui.theme.GlassRimHighlight
import com.example.ui.theme.GlassSurfaceBright
import com.example.ui.theme.GlassSurfaceMid
import com.example.ui.theme.GlassSurfaceSoft
import com.example.ui.theme.GlassTile
import com.example.ui.theme.NavyInk
import com.example.ui.theme.RailwayCobalt
import com.example.ui.theme.RailwayCobaltContainer
import com.example.ui.theme.RailwayCobaltOnContainer
import com.example.ui.theme.SafetyAmber
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldContainer
import com.example.ui.theme.SignalEmeraldOnContainer
import com.example.ui.theme.SignalIndigoContainer
import com.example.ui.theme.SignalIndigoOnContainer
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.SignalOrangeContainer
import com.example.ui.theme.SignalOrangeOnContainer
import com.example.ui.theme.liquidGlassAccent
import com.example.ui.theme.liquidGlassSurface
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val REF_ALL_SHIFTS = listOf(
  ShiftType.SHIFT_06_14,
  ShiftType.SHIFT_14_22,
  ShiftType.SHIFT_22_06,
  ShiftType.SHIFT_08_17
)

private val REF_DAY_COL_WIDTH = 96.dp
private val REF_SHIFT_COL_WIDTH = 170.dp
private val REF_REST_COL_WIDTH = 156.dp

private enum class ReferenceGridMode(val label: String) {
  FULL_ROSTER("Full Roster"),
  WIDE_SHEET("Wide Sheet")
}

private data class RefShiftGroups(
  val shed: List<ReferenceSlotEntry>,
  val shunter: List<ReferenceSlotEntry>,
  val scStation: List<ReferenceSlotEntry>,
  val urStation: List<ReferenceSlotEntry>,
  val med: List<ReferenceSlotEntry>,
  val pointsman: List<ReferenceSlotEntry>
)

private fun groupRefSlots(slots: List<ReferenceSlotEntry>): RefShiftGroups {
  val shed = mutableListOf<ReferenceSlotEntry>()
  val shunter = mutableListOf<ReferenceSlotEntry>()
  val scStation = mutableListOf<ReferenceSlotEntry>()
  val urStation = mutableListOf<ReferenceSlotEntry>()
  val med = mutableListOf<ReferenceSlotEntry>()
  val pointsman = mutableListOf<ReferenceSlotEntry>()
  slots.forEach { slot ->
    when {
      slot.roleTypeEnum == SlotRoleType.POINTSMAN -> pointsman.add(slot)
      slot.roleTypeEnum == SlotRoleType.SHUNTER -> shunter.add(slot)
      slot.dutyAreaEnum == DutyArea.STATION_SC -> scStation.add(slot)
      slot.dutyAreaEnum == DutyArea.STATION_UR -> urStation.add(slot)
      slot.dutyAreaEnum == DutyArea.STATION_MED -> med.add(slot)
      else -> shed.add(slot)
    }
  }
  return RefShiftGroups(shed, shunter, scStation, urStation, med, pointsman)
}

private data class ReferenceDaySummaryModel(
  val dayOfWeek: DayOfWeek,
  val slotsByShift: Map<ShiftType, List<ReferenceSlotEntry>>,
  val weeklyRestStaff: List<StaffMember>
) {
  val totalAssigned: Int get() = slotsByShift.values.sumOf { it.size }
}

@Composable
fun ReferenceWeekSheet(
  selectedDate: LocalDate,
  staffList: List<StaffMember>,
  referenceDays: List<ReferenceWeekDay>,
  userRole: UserRole = UserRole.SUPERVISOR,
  roleAccess: ResolvedRoleAccess = RoleAccessPolicy.resolve(userRole, emptyMap()),
  showShunterForTechnicians: Boolean = false,
  isBusy: Boolean = false,
  onFillReferenceDayFromDaily: (LocalDate) -> Unit,
  onFillReferenceWeekFromDaily: (LocalDate) -> Unit,
  onAssignReferenceSlot: (ReferenceSlotSpec, StaffMember) -> Unit,
  onClearReferenceSlot: (DayOfWeek, String) -> Unit,
  onClearReferenceWeekday: (DayOfWeek) -> Unit,
  onClearAllReferenceWeek: () -> Unit,
  onCopyToWeeklyCalendar: (LocalDate) -> Unit,
  modifier: Modifier = Modifier
) {
  val showShunter = userRole != UserRole.TECHNICIAN || showShunterForTechnicians
  val canEdit = roleAccess.canDirectEditDuties
  var gridMode by rememberSaveable { mutableStateOf(ReferenceGridMode.FULL_ROSTER) }
  var spotlightShift by rememberSaveable { mutableStateOf<ShiftType?>(null) }
  var editingTarget by remember { mutableStateOf<Pair<DayOfWeek, ShiftType>?>(null) }
  var showFillDialog by rememberSaveable { mutableStateOf(false) }
  var showCopyToWeeklyDialog by rememberSaveable { mutableStateOf(false) }
  var clearConfirmWeekday by remember { mutableStateOf<Pair<Boolean, DayOfWeek?>>(false to null) }
  val sheetScrollState = rememberScrollState()

  val activeDutyStaff = remember(staffList) {
    staffList.filter { !it.isSupervisory }
  }
  val refByDay = remember(referenceDays) {
    referenceDays.associateBy { it.dayOfWeekEnum }
  }
  val dayModels = remember(refByDay, activeDutyStaff, showShunter) {
    REFERENCE_WEEK_DAYS.map { dow ->
      val rawSlots = refByDay[dow]?.slots.orEmpty().filter {
        showShunter || it.roleTypeEnum != SlotRoleType.SHUNTER
      }
      val byShift = REF_ALL_SHIFTS.associateWith { shift ->
        rawSlots.filter { it.shiftTypeEnum == shift }.sortedBy { it.slotIndex }
      }
      val restStaff = activeDutyStaff
        .filter { it.restDayEnum.dayOfWeek == dow }
        .sortedWith(compareBy<StaffMember> { it.serialNo }.thenBy { it.name })
      ReferenceDaySummaryModel(
        dayOfWeek = dow,
        slotsByShift = byShift,
        weeklyRestStaff = restStaff
      )
    }
  }
  val totalTemplateSlots = remember(dayModels) { dayModels.sumOf { it.totalAssigned } }
  val shiftsToShow = remember(spotlightShift) {
    if (spotlightShift != null) listOf(spotlightShift!!) else REF_ALL_SHIFTS
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 980.dp)
        .testTag("reference_week_list"),
      contentPadding = PaddingValues(12.dp),
      verticalArrangement = Arrangement.spacedBy(if (gridMode == ReferenceGridMode.WIDE_SHEET) 0.dp else 12.dp)
    ) {
      item(key = "reference_week_header", contentType = "header") {
        Column {
          ReferenceWeekHeaderCard(
            totalSlots = totalTemplateSlots,
            gridMode = gridMode,
            spotlightShift = spotlightShift,
            canEdit = canEdit,
            isBusy = isBusy,
            onToggleGridMode = { gridMode = it },
            onSelectSpotlightShift = { spotlightShift = it },
            onOpenFillDialog = { showFillDialog = true },
            onOpenCopyToWeekly = { showCopyToWeeklyDialog = true },
            onOpenClearAll = { clearConfirmWeekday = true to null }
          )
          if (gridMode == ReferenceGridMode.WIDE_SHEET) {
            Spacer(modifier = Modifier.height(10.dp))
          }
        }
      }

      if (gridMode == ReferenceGridMode.FULL_ROSTER) {
        items(
          items = dayModels,
          key = { "ref_day_${it.dayOfWeek.name}" },
          contentType = { "ref_day_card" }
        ) { dayModel ->
          ReferenceFullDayCard(
            dayModel = dayModel,
            shiftsToShow = shiftsToShow,
            showShunter = showShunter,
            canEdit = canEdit,
            onInspectShift = { shift -> editingTarget = dayModel.dayOfWeek to shift },
            onClearDay = { clearConfirmWeekday = true to dayModel.dayOfWeek }
          )
        }
      } else {
        item(key = "ref_wide_header", contentType = "sheet_header") {
          ReferenceWideSheetHeader(
            shiftsToShow = shiftsToShow,
            scrollState = sheetScrollState
          )
        }
        items(
          items = dayModels,
          key = { "ref_sheet_row_${it.dayOfWeek.name}" },
          contentType = { "sheet_row" }
        ) { dayModel ->
          ReferenceWideSheetRow(
            dayModel = dayModel,
            shiftsToShow = shiftsToShow,
            showShunter = showShunter,
            scrollState = sheetScrollState,
            onInspectShift = { shift -> editingTarget = dayModel.dayOfWeek to shift }
          )
        }
      }

      item(key = "ref_legend", contentType = "legend") {
        Column {
          if (gridMode == ReferenceGridMode.WIDE_SHEET) {
            Spacer(modifier = Modifier.height(10.dp))
          }
          ReferenceLegendTile(showShunter = showShunter, canEdit = canEdit)
          Spacer(modifier = Modifier.height(16.dp))
        }
      }
    }
  }

  editingTarget?.let { (dow, shift) ->
    ReferenceShiftEditorDialog(
      dayOfWeek = dow,
      shiftType = shift,
      referenceDays = referenceDays,
      staffList = staffList,
      canEdit = canEdit,
      showShunter = showShunter,
      isBusy = isBusy,
      onAssignSlot = onAssignReferenceSlot,
      onClearSlot = onClearReferenceSlot,
      onDismiss = { editingTarget = null }
    )
  }

  if (showFillDialog) {
    FillReferenceFromDailyDialog(
      selectedDate = selectedDate,
      isBusy = isBusy,
      onFillSelectedDayCycle = onFillReferenceDayFromDaily,
      onFillSunSatWeek = onFillReferenceWeekFromDaily,
      onDismiss = { showFillDialog = false }
    )
  }

  if (showCopyToWeeklyDialog) {
    CopyReferenceToWeeklyDialog(
      initialSelectedDate = selectedDate,
      isBusy = isBusy,
      onCopyToWeek = onCopyToWeeklyCalendar,
      onDismiss = { showCopyToWeeklyDialog = false }
    )
  }

  if (clearConfirmWeekday.first) {
    val dow = clearConfirmWeekday.second
    ClearReferenceConfirmDialog(
      targetWeekday = dow,
      onConfirm = {
        if (dow == null) onClearAllReferenceWeek() else onClearReferenceWeekday(dow)
      },
      onDismiss = { clearConfirmWeekday = false to null }
    )
  }
}

@Composable
private fun ReferenceWeekHeaderCard(
  totalSlots: Int,
  gridMode: ReferenceGridMode,
  spotlightShift: ShiftType?,
  canEdit: Boolean,
  isBusy: Boolean,
  onToggleGridMode: (ReferenceGridMode) -> Unit,
  onSelectSpotlightShift: (ShiftType?) -> Unit,
  onOpenFillDialog: () -> Unit,
  onOpenCopyToWeekly: () -> Unit,
  onOpenClearAll: () -> Unit
) {
  GlassTile(
    shape = RoundedCornerShape(24.dp),
    topColor = GlassSurfaceBright,
    bottomColor = GlassSurfaceMid
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Icon(
              imageVector = Icons.Default.CalendarViewWeek,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp)
            )
            Text(
              text = "Reference Week Sheet",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold
            )
          }
          Text(
            text = "Fixed Sun – Sat · Unaffected by leaves or daily edits ($totalSlots slots)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        if (canEdit && totalSlots > 0) {
          OutlinedButton(
            onClick = onOpenClearAll,
            enabled = !isBusy,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = SignalCrimson),
            border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.45f)),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("ref_clear_all_button")
          ) {
            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Clear", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        ReferenceGridMode.entries.forEach { mode ->
          val selected = gridMode == mode
          val icon = if (mode == ReferenceGridMode.FULL_ROSTER) {
            Icons.Default.ViewAgenda
          } else {
            Icons.Default.TableChart
          }
          Box(
            modifier = (if (selected) {
              Modifier.liquidGlassAccent(shape = RoundedCornerShape(14.dp))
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
              .clickable { onToggleGridMode(mode) }
              .padding(horizontal = 10.dp, vertical = 8.dp)
              .testTag("ref_grid_mode_${mode.name.lowercase()}"),
            contentAlignment = Alignment.Center
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp)
              )
              Text(
                text = mode.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
              )
            }
          }
        }
      }

      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        item(key = "ref_filter_all") {
          RefFilterChip(
            label = "All Shifts",
            selected = spotlightShift == null,
            accent = RailwayCobalt,
            onClick = { onSelectSpotlightShift(null) },
            testTag = "ref_filter_all"
          )
        }
        items(REF_ALL_SHIFTS, key = { it.name }) { shift ->
          RefFilterChip(
            label = "${shift.code} ${shift.displayName.removeSuffix(" Shift")}",
            selected = spotlightShift == shift,
            accent = refShiftAccentColor(shift),
            onClick = {
              onSelectSpotlightShift(if (spotlightShift == shift) null else shift)
            },
            testTag = "ref_filter_${shift.name.lowercase()}"
          )
        }
      }

      if (canEdit) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          OutlinedButton(
            onClick = onOpenFillDialog,
            enabled = !isBusy,
            colors = ButtonDefaults.outlinedButtonColors(containerColor = GlassSurfaceSoft),
            border = BorderStroke(1.dp, GlassRimHighlight),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("ref_fill_from_daily_button")
          ) {
            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Fill from Daily Shifts",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              textAlign = TextAlign.Center,
              maxLines = 2
            )
          }

          Button(
            onClick = onOpenCopyToWeekly,
            enabled = !isBusy && totalSlots > 0,
            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = if (!isBusy && totalSlots > 0) Color.Transparent else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
              contentColor = Color.White
            ),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .let { mod -> if (!isBusy && totalSlots > 0) mod.liquidGlassAccent(shape = RoundedCornerShape(14.dp)) else mod }
              .testTag("ref_copy_to_weekly_button")
          ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Copy to Weekly Cal",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              textAlign = TextAlign.Center,
              maxLines = 2
            )
          }
        }
      }
    }
  }
}

@Composable
private fun RefFilterChip(
  label: String,
  selected: Boolean,
  accent: Color,
  onClick: () -> Unit,
  testTag: String
) {
  Box(
    modifier = (if (selected) {
      Modifier.liquidGlassAccent(
        shape = RoundedCornerShape(50),
        baseColor = accent,
        highlightColor = accent.copy(alpha = 0.85f)
      )
    } else {
      Modifier.liquidGlassSurface(
        shape = RoundedCornerShape(50),
        topColor = GlassSurfaceBright,
        bottomColor = GlassSurfaceSoft,
        borderWidth = 1.dp
      )
    })
      .heightIn(min = 48.dp)
      .clickable(onClick = onClick)
      .padding(horizontal = 14.dp, vertical = 8.dp)
      .testTag(testTag),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
    )
  }
}

@Composable
private fun ReferenceFullDayCard(
  dayModel: ReferenceDaySummaryModel,
  shiftsToShow: List<ShiftType>,
  showShunter: Boolean,
  canEdit: Boolean,
  onInspectShift: (ShiftType) -> Unit,
  onClearDay: () -> Unit
) {
  val dayName = remember(dayModel.dayOfWeek) {
    dayModel.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()).uppercase()
  }
  val hasMed = dayModel.dayOfWeek.isMedDutyActive()

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("ref_day_card_${dayModel.dayOfWeek.name}"),
    shape = RoundedCornerShape(18.dp),
    color = Color.White.copy(alpha = 0.94f),
    border = BorderStroke(1.dp, DutySheetBorder.copy(alpha = 0.65f)),
    tonalElevation = 0.dp
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(DutySheetNavy)
          .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Text(
              text = dayName,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.ExtraBold,
              color = Color.White,
              letterSpacing = 0.5.sp
            )
            Text(
              text = if (hasMed) "· MED Night Active" else "· Standard",
              style = MaterialTheme.typography.labelSmall,
              color = Color.White.copy(alpha = 0.8f)
            )
          }
          Text(
            text = "Template Slots: ${dayModel.totalAssigned} · Scheduled Rest: ${dayModel.weeklyRestStaff.size}",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.78f)
          )
        }
        if (canEdit && dayModel.totalAssigned > 0) {
          TextButton(
            onClick = onClearDay,
            colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("ref_clear_day_${dayModel.dayOfWeek.name}")
          ) {
            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Clear", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          }
        }
      }

      BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val showSideRest = (shiftsToShow.size == 1 && maxWidth >= 420.dp) ||
          (shiftsToShow.size > 1 && maxWidth >= 600.dp)
        if (showSideRest) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .height(IntrinsicSize.Min)
          ) {
            shiftsToShow.forEachIndexed { colIndex, shift ->
              if (colIndex > 0) {
                VerticalDivider(thickness = 1.dp, color = DutySheetBorder.copy(alpha = 0.55f))
              }
              ReferenceShiftColumn(
                dayOfWeek = dayModel.dayOfWeek,
                shiftType = shift,
                slots = dayModel.slotsByShift[shift].orEmpty(),
                showShunter = showShunter,
                isWideSingle = shiftsToShow.size == 1,
                canEdit = canEdit,
                onClick = { onInspectShift(shift) },
                modifier = Modifier
                  .weight(1f)
                  .fillMaxHeight()
              )
            }
            VerticalDivider(thickness = 1.dp, color = DutySheetBorder.copy(alpha = 0.65f))
            ReferenceRestColumn(
              dayModel = dayModel,
              isWideSingle = shiftsToShow.size == 1,
              modifier = Modifier
                .weight(0.85f)
                .fillMaxHeight()
            )
          }
        } else {
          val columnCount = if (shiftsToShow.size == 1) 1 else 2
          val rows = shiftsToShow.chunked(columnCount)
          Column(modifier = Modifier.fillMaxWidth()) {
            rows.forEachIndexed { rowIndex, rowShifts ->
              if (rowIndex > 0) {
                HorizontalDivider(thickness = 1.5.dp, color = DutySheetBorder.copy(alpha = 0.75f))
              }
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(IntrinsicSize.Min)
              ) {
                rowShifts.forEachIndexed { colIndex, shift ->
                  if (colIndex > 0) {
                    VerticalDivider(thickness = 1.dp, color = DutySheetBorder.copy(alpha = 0.55f))
                  }
                  ReferenceShiftColumn(
                    dayOfWeek = dayModel.dayOfWeek,
                    shiftType = shift,
                    slots = dayModel.slotsByShift[shift].orEmpty(),
                    showShunter = showShunter,
                    isWideSingle = shiftsToShow.size == 1,
                    canEdit = canEdit,
                    onClick = { onInspectShift(shift) },
                    modifier = Modifier
                      .weight(1f)
                      .fillMaxHeight()
                  )
                }
                repeat(columnCount - rowShifts.size) {
                  VerticalDivider(thickness = 1.dp, color = DutySheetBorder.copy(alpha = 0.55f))
                  Spacer(modifier = Modifier.weight(1f))
                }
              }
            }
            HorizontalDivider(thickness = 1.5.dp, color = DutySheetBorder.copy(alpha = 0.75f))
            ReferenceRestColumn(
              dayModel = dayModel,
              isWideSingle = true,
              modifier = Modifier.fillMaxWidth()
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ReferenceShiftColumn(
  dayOfWeek: DayOfWeek,
  shiftType: ShiftType,
  slots: List<ReferenceSlotEntry>,
  showShunter: Boolean,
  isWideSingle: Boolean,
  canEdit: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val groups = remember(slots) { groupRefSlots(slots) }
  val titleLabel = when (shiftType) {
    ShiftType.SHIFT_06_14 -> "MORNING"
    ShiftType.SHIFT_14_22 -> "AFTERNOON"
    ShiftType.SHIFT_22_06 -> "NIGHT"
    ShiftType.SHIFT_08_17 -> "SPARE / GEN"
  }
  val accent = refShiftAccentColor(shiftType)

  Column(
    modifier = modifier
      .clickable(onClick = onClick)
      .testTag("ref_cell_${dayOfWeek.name}_${shiftType.name}"),
    verticalArrangement = Arrangement.SpaceBetween
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(DutySheetSubHeaderBg)
          .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp),
          modifier = Modifier.weight(1f)
        ) {
          Icon(
            imageVector = refShiftIcon(shiftType),
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(12.dp)
          )
          Text(
            text = "${shiftType.code} $titleLabel",
            style = MaterialTheme.typography.labelSmall.copy(
              fontSize = if (isWideSingle) 12.sp else 9.5.sp,
              lineHeight = if (isWideSingle) 15.sp else 12.sp
            ),
            fontWeight = FontWeight.ExtraBold,
            color = DutySheetNavy,
            maxLines = 1
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          if (canEdit) {
            Icon(
              imageVector = Icons.Default.EditCalendar,
              contentDescription = "Edit slots",
              tint = DutySheetNavy.copy(alpha = 0.7f),
              modifier = Modifier.size(11.dp)
            )
          }
          Text(
            text = "${slots.size}",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = if (isWideSingle) 11.sp else 9.sp),
            fontWeight = FontWeight.Bold,
            color = DutySheetNavy,
            modifier = Modifier
              .background(Color.White.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
              .padding(horizontal = 4.dp, vertical = 1.dp)
          )
        }
      }
      HorizontalDivider(thickness = 0.75.dp, color = DutySheetBorder.copy(alpha = 0.55f))
      ReferenceShiftBandRows(groups = groups, shiftType = shiftType, showShunter = showShunter, isWideSingle = isWideSingle)
    }

    if (groups.pointsman.isNotEmpty()) {
      Column(modifier = Modifier.fillMaxWidth()) {
        groups.pointsman.forEach { slot ->
          HorizontalDivider(thickness = 0.75.dp, color = DutySheetBorder.copy(alpha = 0.45f))
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .background(DutySheetPointsmanBg)
              .padding(horizontal = 6.dp, vertical = if (isWideSingle) 7.dp else 5.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = slot.staffName.trim(),
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = if (isWideSingle) 12.5.sp else 10.5.sp,
                lineHeight = if (isWideSingle) 16.sp else 13.sp
              ),
              fontWeight = FontWeight.Bold,
              color = DutySheetPointsmanInk,
              textAlign = TextAlign.Center
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ReferenceShiftBandRows(
  groups: RefShiftGroups,
  shiftType: ShiftType,
  showShunter: Boolean,
  isWideSingle: Boolean
) {
  val hasAny = groups.shed.isNotEmpty() ||
    (showShunter && groups.shunter.isNotEmpty()) ||
    groups.scStation.isNotEmpty() ||
    groups.urStation.isNotEmpty() ||
    groups.med.isNotEmpty() ||
    groups.pointsman.isNotEmpty()

  if (!hasAny) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 6.dp, vertical = 14.dp),
      contentAlignment = Alignment.Center
    ) {
      Text(
        text = if (shiftType.isGeneralShift) "—" else "Tap to assign",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        textAlign = TextAlign.Center
      )
    }
    return
  }

  Column(modifier = Modifier.fillMaxWidth()) {
    groups.shed.forEachIndexed { idx, slot ->
      if (idx > 0) HorizontalDivider(thickness = 0.5.dp, color = DutySheetBorder.copy(alpha = 0.30f))
      RefNameRow(slot.staffName, Color.White, NavyInk, FontWeight.Medium, isWideSingle)
    }
    if (showShunter) {
      groups.shunter.forEach { slot ->
        HorizontalDivider(thickness = 0.5.dp, color = DutySheetBorder.copy(alpha = 0.35f))
        RefNameRow("${slot.staffName.trim()} (SH)", DutySheetShunterBg, DutySheetShunterInk, FontWeight.SemiBold, isWideSingle)
      }
    }
    groups.scStation.forEach { slot ->
      HorizontalDivider(thickness = 0.5.dp, color = DutySheetBorder.copy(alpha = 0.35f))
      RefNameRow(slot.staffName, RailwayCobaltContainer.copy(alpha = 0.85f), RailwayCobaltOnContainer, FontWeight.Bold, isWideSingle)
    }
    groups.urStation.forEach { slot ->
      HorizontalDivider(thickness = 0.5.dp, color = DutySheetBorder.copy(alpha = 0.35f))
      RefNameRow(slot.staffName, SignalIndigoContainer.copy(alpha = 0.85f), SignalIndigoOnContainer, FontWeight.Bold, isWideSingle)
    }
    groups.med.forEach { slot ->
      HorizontalDivider(thickness = 0.5.dp, color = DutySheetBorder.copy(alpha = 0.35f))
      RefNameRow(slot.staffName, SignalEmeraldContainer.copy(alpha = 0.92f), SignalEmeraldOnContainer, FontWeight.Bold, isWideSingle)
    }
  }
}

@Composable
private fun RefNameRow(
  name: String,
  background: Color,
  textColor: Color,
  fontWeight: FontWeight,
  isWideSingle: Boolean
) {
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .background(background)
      .padding(
        horizontal = if (isWideSingle) 10.dp else 6.dp,
        vertical = if (isWideSingle) 6.dp else 4.dp
      ),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = name.trim(),
      style = MaterialTheme.typography.labelSmall.copy(
        fontSize = if (isWideSingle) 12.5.sp else 10.5.sp,
        lineHeight = if (isWideSingle) 16.sp else 13.sp
      ),
      fontWeight = fontWeight,
      color = textColor,
      textAlign = TextAlign.Center
    )
  }
}

@Composable
private fun ReferenceRestColumn(
  dayModel: ReferenceDaySummaryModel,
  isWideSingle: Boolean,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier
      .background(Color.White)
      .testTag("ref_rest_col_${dayModel.dayOfWeek.name}")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(DutySheetSubHeaderBg)
        .padding(horizontal = 6.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text(
        text = "WEEKLY REST",
        style = MaterialTheme.typography.labelSmall.copy(
          fontSize = if (isWideSingle) 11.5.sp else 9.5.sp,
          lineHeight = if (isWideSingle) 14.sp else 12.sp
        ),
        fontWeight = FontWeight.ExtraBold,
        color = DutySheetNavy,
        maxLines = 1,
        modifier = Modifier.weight(1f)
      )
      Text(
        text = "${dayModel.weeklyRestStaff.size}",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = if (isWideSingle) 10.5.sp else 9.sp),
        fontWeight = FontWeight.Bold,
        color = if (dayModel.weeklyRestStaff.isNotEmpty()) SignalOrangeOnContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
          .background(Color.White.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
          .padding(horizontal = 4.dp, vertical = 1.dp)
      )
    }
    HorizontalDivider(thickness = 0.75.dp, color = DutySheetBorder.copy(alpha = 0.55f))
    ReferenceRestRows(dayModel.weeklyRestStaff, isWideSingle)
  }
}

@Composable
private fun ReferenceRestRows(
  restStaff: List<StaffMember>,
  isWideSingle: Boolean
) {
  if (restStaff.isEmpty()) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 6.dp, vertical = 14.dp),
      contentAlignment = Alignment.Center
    ) {
      Text(
        text = "—",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        textAlign = TextAlign.Center
      )
    }
    return
  }
  Column(modifier = Modifier.fillMaxWidth()) {
    restStaff.forEachIndexed { idx, member ->
      if (idx > 0) {
        HorizontalDivider(thickness = 0.5.dp, color = DutySheetBorder.copy(alpha = 0.35f))
      }
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(IntrinsicSize.Min)
          .background(SignalOrangeContainer.copy(alpha = 0.92f)),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          modifier = Modifier
            .width(3.dp)
            .fillMaxHeight()
            .background(SignalOrange)
        )
        Box(
          modifier = Modifier
            .weight(1f)
            .padding(
              horizontal = if (isWideSingle) 10.dp else 6.dp,
              vertical = if (isWideSingle) 6.dp else 4.dp
            ),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = "${member.name.trim()} (Rest)",
            style = MaterialTheme.typography.labelSmall.copy(
              fontSize = if (isWideSingle) 12.sp else 10.5.sp,
              lineHeight = if (isWideSingle) 15.sp else 13.sp
            ),
            fontWeight = FontWeight.Bold,
            color = SignalOrangeOnContainer,
            textAlign = TextAlign.Center
          )
        }
      }
    }
  }
}

@Composable
private fun ReferenceWideSheetHeader(
  shiftsToShow: List<ShiftType>,
  scrollState: ScrollState
) {
  val totalWidth = REF_DAY_COL_WIDTH + (REF_SHIFT_COL_WIDTH * shiftsToShow.size) + REF_REST_COL_WIDTH
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
      .horizontalScroll(scrollState)
      .width(totalWidth)
      .border(1.dp, DutySheetBorder, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(DutySheetNavy)
        .padding(horizontal = 12.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = "FIXED REFERENCE WEEK SHEET (SUN – SAT)",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.ExtraBold,
        color = Color.White,
        letterSpacing = 0.6.sp
      )
      Text(
        text = "Master Template",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = Color.White.copy(alpha = 0.9f)
      )
    }
    HorizontalDivider(thickness = 1.dp, color = DutySheetBorder)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(DutySheetNavyBright)
        .height(IntrinsicSize.Min),
      verticalAlignment = Alignment.CenterVertically
    ) {
      RefHeaderCell("DAY", "Sun–Sat", REF_DAY_COL_WIDTH)
      shiftsToShow.forEach { shift ->
        VerticalDivider(thickness = 1.dp, color = DutySheetBorder.copy(alpha = 0.7f))
        val (title, subtitle) = when (shift) {
          ShiftType.SHIFT_06_14 -> "06:00 – 14:00" to "(MORNING)"
          ShiftType.SHIFT_14_22 -> "14:00 – 22:00" to "(AFTERNOON)"
          ShiftType.SHIFT_22_06 -> "22:00 – 06:00" to "(NIGHT)"
          ShiftType.SHIFT_08_17 -> "SPARE / GENERAL" to "08:00 – 17:00"
        }
        RefHeaderCell(title, subtitle, REF_SHIFT_COL_WIDTH)
      }
      VerticalDivider(thickness = 1.dp, color = DutySheetBorder.copy(alpha = 0.7f))
      RefHeaderCell("WEEKLY REST", "Fixed Rest Day", REF_REST_COL_WIDTH)
    }
  }
}

@Composable
private fun RefHeaderCell(title: String, subtitle: String, width: androidx.compose.ui.unit.Dp) {
  Column(
    modifier = Modifier
      .width(width)
      .padding(horizontal = 6.dp, vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
      fontWeight = FontWeight.ExtraBold,
      color = Color.White,
      textAlign = TextAlign.Center
    )
    Text(
      text = subtitle,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
      color = Color.White.copy(alpha = 0.85f),
      textAlign = TextAlign.Center
    )
  }
}

@Composable
private fun ReferenceWideSheetRow(
  dayModel: ReferenceDaySummaryModel,
  shiftsToShow: List<ShiftType>,
  showShunter: Boolean,
  scrollState: ScrollState,
  onInspectShift: (ShiftType) -> Unit
) {
  val totalWidth = REF_DAY_COL_WIDTH + (REF_SHIFT_COL_WIDTH * shiftsToShow.size) + REF_REST_COL_WIDTH
  val dayName = remember(dayModel.dayOfWeek) {
    dayModel.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()).uppercase()
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(scrollState)
      .width(totalWidth)
      .border(width = 0.75.dp, color = DutySheetBorder)
      .testTag("ref_sheet_row_${dayModel.dayOfWeek.name}")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(IntrinsicSize.Min)
    ) {
      Column(
        modifier = Modifier
          .width(REF_DAY_COL_WIDTH)
          .fillMaxHeight()
          .background(DutySheetSubHeaderBg)
          .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
      ) {
        Text(
          text = dayName,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
          fontWeight = FontWeight.ExtraBold,
          color = DutySheetNavy,
          textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "Slots: ${dayModel.totalAssigned}",
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center
        )
      }

      shiftsToShow.forEach { shift ->
        VerticalDivider(thickness = 1.dp, color = DutySheetBorder)
        val slots = dayModel.slotsByShift[shift].orEmpty()
        val groups = remember(slots) { groupRefSlots(slots) }
        Column(
          modifier = Modifier
            .width(REF_SHIFT_COL_WIDTH)
            .fillMaxHeight()
            .background(Color.White)
            .clickable { onInspectShift(shift) }
            .testTag("ref_sheet_cell_${dayModel.dayOfWeek.name}_${shift.name}"),
          verticalArrangement = Arrangement.SpaceBetween
        ) {
          ReferenceShiftBandRows(groups = groups, shiftType = shift, showShunter = showShunter, isWideSingle = false)
          if (groups.pointsman.isNotEmpty()) {
            Column(modifier = Modifier.fillMaxWidth()) {
              groups.pointsman.forEach { slot ->
                HorizontalDivider(thickness = 0.75.dp, color = DutySheetBorder.copy(alpha = 0.45f))
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .background(DutySheetPointsmanBg)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                  contentAlignment = Alignment.Center
                ) {
                  Text(
                    text = slot.staffName.trim(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, lineHeight = 13.sp),
                    fontWeight = FontWeight.Bold,
                    color = DutySheetPointsmanInk,
                    textAlign = TextAlign.Center
                  )
                }
              }
            }
          }
        }
      }

      VerticalDivider(thickness = 1.dp, color = DutySheetBorder)
      Column(
        modifier = Modifier
          .width(REF_REST_COL_WIDTH)
          .fillMaxHeight()
          .background(Color.White)
      ) {
        ReferenceRestRows(restStaff = dayModel.weeklyRestStaff, isWideSingle = false)
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReferenceLegendTile(showShunter: Boolean, canEdit: Boolean) {
  GlassTile(
    shape = RoundedCornerShape(18.dp),
    topColor = GlassSurfaceBright,
    bottomColor = GlassSurfaceSoft
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        RefLegendChip("Shed", Color.White, NavyInk)
        RefLegendChip("SC Station", RailwayCobaltContainer, RailwayCobaltOnContainer)
        RefLegendChip("UR Station", SignalIndigoContainer, SignalIndigoOnContainer)
        RefLegendChip("MED Night", SignalEmeraldContainer, SignalEmeraldOnContainer)
        RefLegendChip("Pointsman", DutySheetPointsmanBg, DutySheetPointsmanInk)
        if (showShunter) {
          RefLegendChip("Shunter", DutySheetShunterBg, DutySheetShunterInk)
        }
        RefLegendChip("Weekly Rest", SignalOrangeContainer, SignalOrangeOnContainer)
      }
      Text(
        text = if (canEdit) {
          "Tap any shift block to edit Reference Week slots · Unaffected by leave or daily shift edits"
        } else {
          "Fixed Sun – Sat master sheet · Tap any shift block to view template slots"
        },
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
      )
    }
  }
}

@Composable
private fun RefLegendChip(label: String, bgColor: Color, inkColor: Color) {
  Box(
    modifier = Modifier
      .background(bgColor, RoundedCornerShape(8.dp))
      .border(0.75.dp, DutySheetBorder.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
      .padding(horizontal = 8.dp, vertical = 4.dp)
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
      fontWeight = FontWeight.Bold,
      color = inkColor
    )
  }
}

private fun refShiftAccentColor(shiftType: ShiftType): Color = when (shiftType) {
  ShiftType.SHIFT_22_06 -> RailwayCobalt
  ShiftType.SHIFT_06_14 -> DepotTeal
  ShiftType.SHIFT_14_22 -> SafetyAmber
  ShiftType.SHIFT_08_17 -> SignalEmerald
}

private fun refShiftIcon(shiftType: ShiftType): ImageVector = when (shiftType) {
  ShiftType.SHIFT_22_06 -> Icons.Default.NightlightRound
  ShiftType.SHIFT_06_14 -> Icons.Default.WbSunny
  ShiftType.SHIFT_14_22 -> Icons.Default.WbTwilight
  ShiftType.SHIFT_08_17 -> Icons.Default.Schedule
}
