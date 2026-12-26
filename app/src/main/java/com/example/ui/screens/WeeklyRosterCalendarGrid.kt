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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.ShiftCoverageSummary
import com.example.domain.ShiftSchedulerEngine
import com.example.model.DutyArea
import com.example.model.DutyDateLock
import com.example.model.LeaveRecord
import com.example.model.ResolvedRoleAccess
import com.example.model.RoleAccessPolicy
import com.example.model.ShiftSlotAssignment
import com.example.model.ShiftType
import com.example.model.SlotRoleType
import com.example.model.StaffMember
import com.example.model.UserRole
import com.example.share.WeeklyRosterExporter
import com.example.ui.theme.DepotTeal
import com.example.ui.theme.DutySheetBorder
import com.example.ui.theme.DutySheetNavy
import com.example.ui.theme.DutySheetNavyBright
import com.example.ui.theme.DutySheetPointsmanBg
import com.example.ui.theme.DutySheetPointsmanInk
import com.example.ui.theme.DutySheetShunterBg
import com.example.ui.theme.DutySheetShunterInk
import com.example.ui.theme.DutySheetSubHeaderBg
import com.example.ui.theme.GlassPillBadge
import com.example.ui.theme.GlassPopupSurface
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
import com.example.ui.theme.SafetyAmberContainer
import com.example.ui.theme.SafetyAmberOnContainer
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonContainer
import com.example.ui.theme.SignalCrimsonOnContainer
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
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val ALL_ROSTER_SHIFTS = listOf(
  ShiftType.SHIFT_06_14,
  ShiftType.SHIFT_14_22,
  ShiftType.SHIFT_22_06,
  ShiftType.SHIFT_08_17
)

private val SHEET_DAY_COL_WIDTH = 98.dp
private val SHEET_SHIFT_COL_WIDTH = 172.dp
private val SHEET_REST_LEAVE_COL_WIDTH = 168.dp

private enum class CalendarGridMode(val label: String) {
  FULL_ROSTER("Full Roster"),
  WIDE_SHEET("Wide Sheet")
}

private data class DayLeaveDisplayItem(
  val staff: StaffMember,
  val leaveTypeCode: String
)

private data class DayShiftCellModel(
  val dutyDate: LocalDate,
  val shiftType: ShiftType,
  val summary: ShiftCoverageSummary,
  val assignments: List<ShiftSlotAssignment>
)

private data class DayRosterSummaryModel(
  val dutyDate: LocalDate,
  val isLocked: Boolean,
  val shiftCells: Map<ShiftType, DayShiftCellModel>,
  val onLeaveStaff: List<StaffMember>,
  val onLeaveItems: List<DayLeaveDisplayItem>,
  val onRestStaff: List<StaffMember>
)

private data class ShiftRoleGroups(
  val shed: List<ShiftSlotAssignment>,
  val shunter: List<ShiftSlotAssignment>,
  val scStation: List<ShiftSlotAssignment>,
  val urStation: List<ShiftSlotAssignment>,
  val med: List<ShiftSlotAssignment>,
  val pointsman: List<ShiftSlotAssignment>
)

private fun groupShiftAssignments(assignments: List<ShiftSlotAssignment>): ShiftRoleGroups {
  val shed = mutableListOf<ShiftSlotAssignment>()
  val shunter = mutableListOf<ShiftSlotAssignment>()
  val scStation = mutableListOf<ShiftSlotAssignment>()
  val urStation = mutableListOf<ShiftSlotAssignment>()
  val med = mutableListOf<ShiftSlotAssignment>()
  val pointsman = mutableListOf<ShiftSlotAssignment>()

  assignments.forEach { a ->
    when {
      a.roleType == SlotRoleType.POINTSMAN.name -> pointsman.add(a)
      a.roleType == SlotRoleType.SHUNTER.name -> shunter.add(a)
      a.dutyArea == DutyArea.STATION_SC.name -> scStation.add(a)
      a.dutyArea == DutyArea.STATION_UR.name -> urStation.add(a)
      a.dutyArea == DutyArea.STATION_MED.name -> med.add(a)
      else -> shed.add(a)
    }
  }

  return ShiftRoleGroups(
    shed = shed,
    shunter = shunter,
    scStation = scStation,
    urStation = urStation,
    med = med,
    pointsman = pointsman
  )
}

@Composable
fun WeeklyRosterCalendarGrid(
  selectedDate: LocalDate,
  staffList: List<StaffMember>,
  assignments: List<ShiftSlotAssignment>,
  leaves: List<LeaveRecord>,
  dutyLocks: List<DutyDateLock> = emptyList(),
  userRole: UserRole = UserRole.SUPERVISOR,
  roleAccess: ResolvedRoleAccess = RoleAccessPolicy.resolve(userRole, emptyMap()),
  showShunterForTechnicians: Boolean = false,
  includeShunterInExport: Boolean = false,
  canSharePdf: Boolean = true,
  isBusy: Boolean = false,
  onSelectDate: (LocalDate) -> Unit,
  onOpenDayShiftBoard: ((LocalDate) -> Unit)? = null,
  onAutoAssignWeek: (() -> Unit)? = null,
  onCopyWeekFromReference: ((LocalDate) -> Unit)? = null,
  onNotifyMessage: (String) -> Unit = {},
  modifier: Modifier = Modifier
) {
  val showShunter = userRole != UserRole.TECHNICIAN || showShunterForTechnicians
  val effectiveExportShunter = showShunter && includeShunterInExport
  val visibleAssignments = remember(assignments, showShunter) {
    if (showShunter) assignments else assignments.filter { it.roleType != SlotRoleType.SHUNTER.name }
  }
  var gridMode by rememberSaveable { mutableStateOf(CalendarGridMode.FULL_ROSTER) }
  var spotlightShift by rememberSaveable { mutableStateOf<ShiftType?>(null) }
  var inspectedCell by remember { mutableStateOf<Pair<DayRosterSummaryModel, ShiftType>?>(null) }
  var showWeeklyRosterDialog by rememberSaveable { mutableStateOf(false) }
  var showShareFormatDialog by rememberSaveable { mutableStateOf(false) }
  val sheetScrollState = rememberScrollState()

  val weekStart = remember(selectedDate) {
    selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
  }
  val weekDays = remember(weekStart) {
    (0L..6L).map { weekStart.plusDays(it) }
  }
  val activeDutyStaff = remember(staffList) {
    staffList.filter { !it.isSupervisory }
  }
  val lockDateSet = remember(dutyLocks) {
    dutyLocks.mapTo(HashSet()) { it.dutyDate }
  }

  val daySummaries = remember(weekDays, visibleAssignments, leaves, activeDutyStaff, lockDateSet) {
    weekDays.map { dutyDate ->
      val dutyDateStr = dutyDate.toString()
      val dayAssignments = visibleAssignments.filter { it.date == dutyDateStr }
      val coverageByShift = ShiftSchedulerEngine.computeShiftCoverage(dutyDate, dayAssignments)
        .associateBy { it.shiftType }

      val shiftCells = ALL_ROSTER_SHIFTS.associateWith { shiftType ->
        val shiftAssignments = dayAssignments
          .filter { it.shiftType == shiftType.name }
          .sortedBy { it.slotIndex }
        DayShiftCellModel(
          dutyDate = dutyDate,
          shiftType = shiftType,
          summary = coverageByShift.getValue(shiftType),
          assignments = shiftAssignments
        )
      }
      val isLocked = dutyDateStr in lockDateSet ||
        shiftCells.values.any { cell -> cell.assignments.any { it.approvedLocked } }

      val onLeaveItems = activeDutyStaff.mapNotNull { member ->
        val matchingLeave = leaves.firstOrNull { it.staffId == member.id && it.isBlockingDate(dutyDateStr) }
          ?: return@mapNotNull null
        DayLeaveDisplayItem(
          staff = member,
          leaveTypeCode = matchingLeave.leaveTypeEnum.code
        )
      }.sortedWith(compareBy<DayLeaveDisplayItem> { it.staff.serialNo }.thenBy { it.staff.name })
      val onLeave = onLeaveItems.map { it.staff }
      val onLeaveIds = onLeave.mapTo(HashSet()) { it.id }
      val onRest = activeDutyStaff
        .filter { member ->
          member.restDayEnum.dayOfWeek == dutyDate.dayOfWeek && member.id !in onLeaveIds
        }
        .sortedWith(compareBy<StaffMember> { it.serialNo }.thenBy { it.name })

      DayRosterSummaryModel(
        dutyDate = dutyDate,
        isLocked = isLocked,
        shiftCells = shiftCells,
        onLeaveStaff = onLeave,
        onLeaveItems = onLeaveItems,
        onRestStaff = onRest
      )
    }
  }

  val shiftsToShow = remember(spotlightShift) {
    if (spotlightShift != null) listOf(spotlightShift!!) else ALL_ROSTER_SHIFTS
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 980.dp)
        .testTag("weekly_roster_calendar_list"),
      contentPadding = PaddingValues(12.dp),
      verticalArrangement = Arrangement.spacedBy(if (gridMode == CalendarGridMode.WIDE_SHEET) 0.dp else 12.dp)
    ) {
      item(
        key = "weekly_calendar_header",
        contentType = "header"
      ) {
        Column {
          WeeklyCalendarHeaderCard(
            weekStart = weekStart,
            selectedDate = selectedDate,
            gridMode = gridMode,
            spotlightShift = spotlightShift,
            roleAccess = roleAccess,
            canShareRoster = canSharePdf,
            isBusy = isBusy,
            onPrevWeek = { onSelectDate(selectedDate.minusWeeks(1)) },
            onNextWeek = { onSelectDate(selectedDate.plusWeeks(1)) },
            onJumpToday = { onSelectDate(LocalDate.now()) },
            onToggleGridMode = { gridMode = it },
            onSelectSpotlightShift = { spotlightShift = it },
            onAutoAssignWeek = onAutoAssignWeek,
            onCopyWeekFromReference = onCopyWeekFromReference?.let { cb -> { cb(weekStart) } },
            onDownloadWeeklyRoster = { showWeeklyRosterDialog = true },
            onShareWeeklyRoster = { showShareFormatDialog = true }
          )
          if (gridMode == CalendarGridMode.WIDE_SHEET) {
            Spacer(modifier = Modifier.height(10.dp))
          }
        }
      }

      if (gridMode == CalendarGridMode.FULL_ROSTER) {
        items(
          items = daySummaries,
          key = { "day_roster_card_${it.dutyDate}" },
          contentType = { "day_roster_card" }
        ) { dayModel ->
          FullRosterDayCard(
            dayModel = dayModel,
            isSelected = dayModel.dutyDate == selectedDate,
            shiftsToShow = shiftsToShow,
            showShunter = showShunter,
            onSelectDay = {
              onSelectDate(dayModel.dutyDate)
              onOpenDayShiftBoard?.invoke(dayModel.dutyDate)
            },
            onInspectShift = { shiftType ->
              onSelectDate(dayModel.dutyDate)
              inspectedCell = dayModel to shiftType
            }
          )
        }
      } else {
        item(
          key = "wide_sheet_header",
          contentType = "sheet_header"
        ) {
          WideRosterSheetHeader(
            weekStart = weekStart,
            shiftsToShow = shiftsToShow,
            scrollState = sheetScrollState
          )
        }

        items(
          items = daySummaries,
          key = { "sheet_row_${it.dutyDate}" },
          contentType = { "sheet_row" }
        ) { dayModel ->
          WideRosterSheetDayRow(
            dayModel = dayModel,
            isSelected = dayModel.dutyDate == selectedDate,
            shiftsToShow = shiftsToShow,
            showShunter = showShunter,
            scrollState = sheetScrollState,
            onSelectDay = {
              onSelectDate(dayModel.dutyDate)
              onOpenDayShiftBoard?.invoke(dayModel.dutyDate)
            },
            onInspectShift = { shiftType ->
              onSelectDate(dayModel.dutyDate)
              inspectedCell = dayModel to shiftType
            }
          )
        }
      }

      item(
        key = "weekly_grid_legend",
        contentType = "legend"
      ) {
        Column {
          if (gridMode == CalendarGridMode.WIDE_SHEET) {
            Spacer(modifier = Modifier.height(10.dp))
          }
          WeeklyGridLegendTile(showShunter = showShunter)
          Spacer(modifier = Modifier.height(16.dp))
        }
      }
    }
  }

  inspectedCell?.let { (dayModel, shiftType) ->
    WeeklyShiftCellDetailDialog(
      dayModel = dayModel,
      shiftType = shiftType,
      staffById = remember(staffList) { staffList.associateBy { it.id } },
      onDismiss = { inspectedCell = null },
      onOpenDayShiftBoard = onOpenDayShiftBoard?.let { callback ->
        {
          val targetDutyDate = shiftType.dutyDateForStartDate(dayModel.dutyDate)
          inspectedCell = null
          onSelectDate(targetDutyDate)
          callback(targetDutyDate)
        }
      }
    )
  }

  if (showWeeklyRosterDialog) {
    WeeklyRosterDownloadDialog(
      initialReferenceDate = weekStart,
      staffList = staffList,
      assignments = assignments,
      leaves = leaves,
      includeShunter = effectiveExportShunter,
      canSharePdf = canSharePdf,
      onNotifyMessage = onNotifyMessage,
      onDismiss = { showWeeklyRosterDialog = false }
    )
  }

  if (showShareFormatDialog) {
    val shareWeeklyData = remember(weekStart, staffList, assignments, leaves, effectiveExportShunter) {
      WeeklyRosterExporter.buildWeeklyRosterData(
        weekStartDate = weekStart,
        staffList = staffList,
        assignments = assignments,
        leaves = leaves,
        includeShunter = effectiveExportShunter
      )
    }
    WeeklyRosterShareFormatDialog(
      weeklyData = shareWeeklyData,
      onNotifyMessage = onNotifyMessage,
      onDismiss = { showShareFormatDialog = false }
    )
  }
}

@Composable
private fun WeeklyCalendarHeaderCard(
  weekStart: LocalDate,
  selectedDate: LocalDate,
  gridMode: CalendarGridMode,
  spotlightShift: ShiftType?,
  roleAccess: ResolvedRoleAccess,
  canShareRoster: Boolean,
  isBusy: Boolean,
  onPrevWeek: () -> Unit,
  onNextWeek: () -> Unit,
  onJumpToday: () -> Unit,
  onToggleGridMode: (CalendarGridMode) -> Unit,
  onSelectSpotlightShift: (ShiftType?) -> Unit,
  onAutoAssignWeek: (() -> Unit)?,
  onCopyWeekFromReference: (() -> Unit)?,
  onDownloadWeeklyRoster: () -> Unit,
  onShareWeeklyRoster: () -> Unit
) {
  val rangeFormatter = remember { DateTimeFormatter.ofPattern("dd MMM") }
  val yearFormatter = remember { DateTimeFormatter.ofPattern("dd MMM yyyy") }
  val weekEnd = remember(weekStart) { weekStart.plusDays(6) }
  val rangeText = remember(weekStart, weekEnd) {
    "${weekStart.format(rangeFormatter)} – ${weekEnd.format(yearFormatter)}"
  }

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
        IconButton(
          onClick = onPrevWeek,
          modifier = Modifier
            .size(48.dp)
            .testTag("weekly_prev_week_button")
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = "Previous week"
          )
        }

        Column(
          modifier = Modifier.weight(1f),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Icon(
              imageVector = Icons.Default.CalendarMonth,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp)
            )
            Text(
              text = "Weekly Roster Calendar",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold
            )
          }
          Text(
            text = "Sun $rangeText",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }

        IconButton(
          onClick = onNextWeek,
          modifier = Modifier
            .size(48.dp)
            .testTag("weekly_next_week_button")
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Next week"
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        CalendarGridMode.entries.forEach { mode ->
          val selected = gridMode == mode
          val icon = if (mode == CalendarGridMode.FULL_ROSTER) {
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
              .testTag("weekly_grid_mode_${mode.name.lowercase()}"),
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
                textAlign = TextAlign.Center,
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
        item(key = "filter_all_shifts") {
          ShiftFilterChip(
            label = "All Shifts",
            selected = spotlightShift == null,
            accent = RailwayCobalt,
            onClick = { onSelectSpotlightShift(null) },
            testTag = "weekly_filter_all"
          )
        }
        items(ALL_ROSTER_SHIFTS, key = { it.name }) { shift ->
          ShiftFilterChip(
            label = "${shift.code} ${shift.displayName.removeSuffix(" Shift")}",
            selected = spotlightShift == shift,
            accent = shiftAccentColor(shift),
            onClick = {
              onSelectSpotlightShift(if (spotlightShift == shift) null else shift)
            },
            testTag = "weekly_filter_${shift.name.lowercase()}"
          )
        }
      }

      if (selectedDate != LocalDate.now()) {
        OutlinedButton(
          onClick = onJumpToday,
          colors = ButtonDefaults.outlinedButtonColors(containerColor = GlassSurfaceSoft),
          border = BorderStroke(1.dp, GlassRimHighlight),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("weekly_jump_today_button")
        ) {
          Text("Jump to This Week")
        }
      }

      if (roleAccess.canDirectEditDuties && (onAutoAssignWeek != null || onCopyWeekFromReference != null)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          if (onAutoAssignWeek != null) {
            Button(
              onClick = onAutoAssignWeek,
              enabled = !isBusy,
              elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = if (!isBusy) Color.Transparent else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                contentColor = Color.White
              ),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .let { mod -> if (!isBusy) mod.liquidGlassAccent(shape = RoundedCornerShape(14.dp)) else mod }
                .testTag("weekly_calendar_copy_last_week_button")
            ) {
              Icon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Copy Last Week",
                maxLines = 2,
                textAlign = TextAlign.Center
              )
            }
          }

          if (onCopyWeekFromReference != null) {
            OutlinedButton(
              onClick = onCopyWeekFromReference,
              enabled = !isBusy,
              colors = ButtonDefaults.outlinedButtonColors(
                containerColor = GlassSurfaceSoft,
                contentColor = MaterialTheme.colorScheme.primary
              ),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("weekly_calendar_copy_reference_button")
            ) {
              Icon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Copy Reference",
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                textAlign = TextAlign.Center
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        OutlinedButton(
          onClick = onDownloadWeeklyRoster,
          enabled = !isBusy,
          colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
          ),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("download_weekly_roster_button"),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
          shape = RoundedCornerShape(14.dp)
        ) {
          Icon(
            imageVector = Icons.Default.Download,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (canShareRoster) "Download PDF" else "Download Weekly Roster (PDF)",
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        if (canShareRoster) {
          OutlinedButton(
            onClick = onShareWeeklyRoster,
            enabled = !isBusy,
            colors = ButtonDefaults.outlinedButtonColors(
              containerColor = GlassSurfaceSoft,
              contentColor = MaterialTheme.colorScheme.primary
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("share_weekly_roster_button"),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            shape = RoundedCornerShape(14.dp)
          ) {
            Icon(
              imageVector = Icons.Default.Share,
              contentDescription = null,
              modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Share",
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              softWrap = false
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ShiftFilterChip(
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
private fun FullRosterDayCard(
  dayModel: DayRosterSummaryModel,
  isSelected: Boolean,
  shiftsToShow: List<ShiftType>,
  showShunter: Boolean,
  onSelectDay: () -> Unit,
  onInspectShift: (ShiftType) -> Unit
) {
  val dayName = remember(dayModel.dutyDate) {
    dayModel.dutyDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()).uppercase()
  }
  val dateStr = remember(dayModel.dutyDate) {
    dayModel.dutyDate.format(DateTimeFormatter.ofPattern("dd-MMM-yyyy"))
  }
  val headerBg = if (isSelected) DutySheetNavyBright else DutySheetNavy
  val cardShape = RoundedCornerShape(18.dp)
  val borderColor = if (isSelected) RailwayCobalt else DutySheetBorder.copy(alpha = 0.65f)

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("weekly_day_card_${dayModel.dutyDate}"),
    shape = cardShape,
    color = Color.White.copy(alpha = 0.94f),
    border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
    tonalElevation = 0.dp
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Crisp navy day banner matching the reference sheet
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(headerBg)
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
              text = dateStr,
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.Medium,
              color = Color.White.copy(alpha = 0.88f)
            )
            if (dayModel.isLocked) {
              Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Locked",
                tint = SignalEmeraldContainer,
                modifier = Modifier.size(14.dp)
              )
            }
          }
          Text(
            text = "Leave: ${dayModel.onLeaveStaff.size} · Rest: ${dayModel.onRestStaff.size}",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.78f)
          )
        }

        TextButton(
          onClick = onSelectDay,
          colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("weekly_open_day_${dayModel.dutyDate}")
        ) {
          Icon(
            imageVector = Icons.Default.EditCalendar,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = "Slots",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
          )
        }
      }

      BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val showSideRestLeave = (shiftsToShow.size == 1 && maxWidth >= 420.dp) ||
          (shiftsToShow.size > 1 && maxWidth >= 600.dp)
        if (showSideRestLeave) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .height(IntrinsicSize.Min)
          ) {
            shiftsToShow.forEachIndexed { colIndex, shiftType ->
              if (colIndex > 0) {
                VerticalDivider(
                  thickness = 1.dp,
                  color = DutySheetBorder.copy(alpha = 0.55f)
                )
              }
              val cell = dayModel.shiftCells.getValue(shiftType)
              ShiftRosterColumn(
                cell = cell,
                showShunter = showShunter,
                isWideSingle = shiftsToShow.size == 1,
                onClick = { onInspectShift(shiftType) },
                modifier = Modifier
                  .weight(1f)
                  .fillMaxHeight()
              )
            }
            VerticalDivider(
              thickness = 1.dp,
              color = DutySheetBorder.copy(alpha = 0.65f)
            )
            RestLeaveColumn(
              dayModel = dayModel,
              isWideSingle = shiftsToShow.size == 1,
              modifier = Modifier
                .weight(if (shiftsToShow.size == 1) 0.9f else 0.95f)
                .fillMaxHeight()
            )
          }
        } else {
          val columnCount = if (shiftsToShow.size == 1) 1 else 2
          val rows = shiftsToShow.chunked(columnCount)
          Column(modifier = Modifier.fillMaxWidth()) {
            rows.forEachIndexed { rowIndex, rowShifts ->
              if (rowIndex > 0) {
                HorizontalDivider(
                  thickness = 1.5.dp,
                  color = DutySheetBorder.copy(alpha = 0.75f)
                )
              }
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(IntrinsicSize.Min)
              ) {
                rowShifts.forEachIndexed { colIndex, shiftType ->
                  if (colIndex > 0) {
                    VerticalDivider(
                      thickness = 1.dp,
                      color = DutySheetBorder.copy(alpha = 0.55f)
                    )
                  }
                  val cell = dayModel.shiftCells.getValue(shiftType)
                  ShiftRosterColumn(
                    cell = cell,
                    showShunter = showShunter,
                    isWideSingle = shiftsToShow.size == 1,
                    onClick = { onInspectShift(shiftType) },
                    modifier = Modifier
                      .weight(1f)
                      .fillMaxHeight()
                  )
                }
                repeat(columnCount - rowShifts.size) {
                  VerticalDivider(
                    thickness = 1.dp,
                    color = DutySheetBorder.copy(alpha = 0.55f)
                  )
                  Spacer(modifier = Modifier.weight(1f))
                }
              }
            }
            HorizontalDivider(
              thickness = 1.5.dp,
              color = DutySheetBorder.copy(alpha = 0.75f)
            )
            RestLeaveColumn(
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
private fun ShiftRosterColumn(
  cell: DayShiftCellModel,
  showShunter: Boolean,
  isWideSingle: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val shiftType = cell.shiftType
  val groups = remember(cell.assignments) { groupShiftAssignments(cell.assignments) }
  val accent = shiftAccentColor(shiftType)
  val sum = cell.summary
  val isGeneral = shiftType.isGeneralShift
  val requiredCount = if (isGeneral) {
    sum.shedMaxTarget
  } else {
    sum.pointsmanTarget + sum.shedMinTarget + sum.stationTarget + sum.medTarget
  }
  val titleLabel = when (shiftType) {
    ShiftType.SHIFT_06_14 -> "MORNING"
    ShiftType.SHIFT_14_22 -> "AFTERNOON"
    ShiftType.SHIFT_22_06 -> "NIGHT"
    ShiftType.SHIFT_08_17 -> "SPARE / GEN"
  }
  val countLabel = if (isGeneral) "${cell.assignments.size}" else "${cell.assignments.size}/$requiredCount"
  val countColor = when {
    isGeneral && cell.assignments.isNotEmpty() -> SignalEmeraldOnContainer
    isGeneral -> MaterialTheme.colorScheme.onSurfaceVariant
    sum.isFullyCompliant -> SignalEmeraldOnContainer
    cell.assignments.isNotEmpty() -> SafetyAmberOnContainer
    else -> MaterialTheme.colorScheme.onSurfaceVariant
  }

  Column(
    modifier = modifier
      .clickable(onClick = onClick)
      .testTag("weekly_cell_${cell.dutyDate}_${shiftType.name}"),
    verticalArrangement = Arrangement.SpaceBetween
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Shift subheader band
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
            imageVector = shiftIcon(shiftType),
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
        Text(
          text = countLabel,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = if (isWideSingle) 11.sp else 9.sp),
          fontWeight = FontWeight.Bold,
          color = countColor,
          modifier = Modifier
            .background(Color.White.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp)
        )
      }
      HorizontalDivider(thickness = 0.75.dp, color = DutySheetBorder.copy(alpha = 0.55f))

      ShiftStaffBandRows(
        groups = groups,
        shiftType = shiftType,
        showShunter = showShunter,
        isWideSingle = isWideSingle
      )
    }

    // Pointsman bar anchored cleanly at the bottom of the shift cell (just like reference sheet)
    if (groups.pointsman.isNotEmpty()) {
      Column(modifier = Modifier.fillMaxWidth()) {
        groups.pointsman.forEach { assignment ->
          HorizontalDivider(thickness = 0.75.dp, color = DutySheetBorder.copy(alpha = 0.45f))
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .background(DutySheetPointsmanBg)
              .padding(horizontal = 6.dp, vertical = if (isWideSingle) 7.dp else 5.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = assignment.staffName.trim(),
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
private fun ShiftStaffBandRows(
  groups: ShiftRoleGroups,
  shiftType: ShiftType,
  showShunter: Boolean,
  isWideSingle: Boolean
) {
  val hasAnyRows = groups.shed.isNotEmpty() ||
    (showShunter && groups.shunter.isNotEmpty()) ||
    groups.scStation.isNotEmpty() ||
    groups.urStation.isNotEmpty() ||
    groups.med.isNotEmpty() ||
    groups.pointsman.isNotEmpty()

  if (!hasAnyRows) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 6.dp, vertical = 14.dp),
      contentAlignment = Alignment.Center
    ) {
      Text(
        text = if (shiftType.isGeneralShift) "—" else "No staff assigned",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        textAlign = TextAlign.Center
      )
    }
    return
  }

  Column(modifier = Modifier.fillMaxWidth()) {
    // Shed staff — crisp white rows
    groups.shed.forEachIndexed { idx, assignment ->
      if (idx > 0) {
        HorizontalDivider(thickness = 0.5.dp, color = DutySheetBorder.copy(alpha = 0.30f))
      }
      RosterNameRow(
        name = assignment.staffName,
        background = Color.White,
        textColor = NavyInk,
        fontWeight = FontWeight.Medium,
        isWideSingle = isWideSingle
      )
    }

    // Optional Shunter — soft sky blue
    if (showShunter && groups.shunter.isNotEmpty()) {
      groups.shunter.forEach { assignment ->
        HorizontalDivider(thickness = 0.5.dp, color = DutySheetBorder.copy(alpha = 0.35f))
        RosterNameRow(
          name = "${assignment.staffName.trim()} (SH)",
          background = DutySheetShunterBg,
          textColor = DutySheetShunterInk,
          fontWeight = FontWeight.SemiBold,
          isWideSingle = isWideSingle
        )
      }
    }

    // SC Station — soft blue (06/14, 14/22)
    groups.scStation.forEach { assignment ->
      HorizontalDivider(thickness = 0.5.dp, color = DutySheetBorder.copy(alpha = 0.35f))
      RosterNameRow(
        name = assignment.staffName,
        background = RailwayCobaltContainer.copy(alpha = 0.85f),
        textColor = RailwayCobaltOnContainer,
        fontWeight = FontWeight.Bold,
        isWideSingle = isWideSingle
      )
    }

    // UR Station — soft lavender/purple (22/06)
    groups.urStation.forEach { assignment ->
      HorizontalDivider(thickness = 0.5.dp, color = DutySheetBorder.copy(alpha = 0.35f))
      RosterNameRow(
        name = assignment.staffName,
        background = SignalIndigoContainer.copy(alpha = 0.85f),
        textColor = SignalIndigoOnContainer,
        fontWeight = FontWeight.Bold,
        isWideSingle = isWideSingle
      )
    }

    // Medchal (MED) — soft green (22/06 Mon–Thu night)
    groups.med.forEach { assignment ->
      HorizontalDivider(thickness = 0.5.dp, color = DutySheetBorder.copy(alpha = 0.35f))
      RosterNameRow(
        name = assignment.staffName,
        background = SignalEmeraldContainer.copy(alpha = 0.92f),
        textColor = SignalEmeraldOnContainer,
        fontWeight = FontWeight.Bold,
        isWideSingle = isWideSingle
      )
    }
  }
}

@Composable
private fun RosterNameRow(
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
private fun RestLeaveColumn(
  dayModel: DayRosterSummaryModel,
  isWideSingle: Boolean,
  modifier: Modifier = Modifier
) {
  val totalCount = dayModel.onLeaveItems.size + dayModel.onRestStaff.size
  Column(
    modifier = modifier
      .background(Color.White)
      .testTag("weekly_rest_leave_col_${dayModel.dutyDate}")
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
        text = "REST / LEAVE",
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
        text = "L:${dayModel.onLeaveItems.size} · R:${dayModel.onRestStaff.size}",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = if (isWideSingle) 10.5.sp else 9.sp),
        fontWeight = FontWeight.Bold,
        color = when {
          totalCount == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
          dayModel.onLeaveItems.isNotEmpty() -> SignalCrimsonOnContainer
          else -> SignalOrangeOnContainer
        },
        modifier = Modifier
          .background(Color.White.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
          .padding(horizontal = 4.dp, vertical = 1.dp)
      )
    }
    HorizontalDivider(thickness = 0.75.dp, color = DutySheetBorder.copy(alpha = 0.55f))
    RestLeaveBandRows(
      dayModel = dayModel,
      isWideSingle = isWideSingle
    )
  }
}

@Composable
private fun RestLeaveBandRows(
  dayModel: DayRosterSummaryModel,
  isWideSingle: Boolean
) {
  if (dayModel.onLeaveItems.isEmpty() && dayModel.onRestStaff.isEmpty()) {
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
    // Leave staff — crimson tint + crisp red left indicator bar
    dayModel.onLeaveItems.forEachIndexed { idx, item ->
      if (idx > 0) {
        HorizontalDivider(thickness = 0.5.dp, color = DutySheetBorder.copy(alpha = 0.35f))
      }
      val label = if (item.leaveTypeCode.isNotBlank()) {
        "${item.staff.name.trim()} (${item.leaveTypeCode})"
      } else {
        "${item.staff.name.trim()} (Leave)"
      }
      TintedStatusNameRow(
        label = label,
        background = SignalCrimsonContainer.copy(alpha = 0.92f),
        accentBarColor = SignalCrimson,
        textColor = SignalCrimsonOnContainer,
        isWideSingle = isWideSingle
      )
    }

    // Weekly Rest staff — warm orange tint + crisp orange left indicator bar
    dayModel.onRestStaff.forEachIndexed { idx, member ->
      if (idx > 0 || dayModel.onLeaveItems.isNotEmpty()) {
        HorizontalDivider(thickness = 0.5.dp, color = DutySheetBorder.copy(alpha = 0.35f))
      }
      TintedStatusNameRow(
        label = "${member.name.trim()} (Rest)",
        background = SignalOrangeContainer.copy(alpha = 0.92f),
        accentBarColor = SignalOrange,
        textColor = SignalOrangeOnContainer,
        isWideSingle = isWideSingle
      )
    }
  }
}

@Composable
private fun TintedStatusNameRow(
  label: String,
  background: Color,
  accentBarColor: Color,
  textColor: Color,
  isWideSingle: Boolean
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(IntrinsicSize.Min)
      .background(background),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Box(
      modifier = Modifier
        .width(3.dp)
        .fillMaxHeight()
        .background(accentBarColor)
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
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(
          fontSize = if (isWideSingle) 12.sp else 10.5.sp,
          lineHeight = if (isWideSingle) 15.sp else 13.sp
        ),
        fontWeight = FontWeight.Bold,
        color = textColor,
        textAlign = TextAlign.Center
      )
    }
  }
}

@Composable
private fun WideRosterSheetHeader(
  weekStart: LocalDate,
  shiftsToShow: List<ShiftType>,
  scrollState: ScrollState
) {
  val totalWidth = SHEET_DAY_COL_WIDTH + (SHEET_SHIFT_COL_WIDTH * shiftsToShow.size) + SHEET_REST_LEAVE_COL_WIDTH
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
      .horizontalScroll(scrollState)
      .width(totalWidth)
      .border(1.dp, DutySheetBorder, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
  ) {
    // Top title band matching the exported roster sheet
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(DutySheetNavy)
        .padding(horizontal = 12.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = "WEEKLY SHIFT ROSTER & DUTY SCHEDULE",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.ExtraBold,
        color = Color.White,
        letterSpacing = 0.6.sp
      )
      Text(
        text = "Week: $weekStart",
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
      SheetHeaderCell(
        title = "DAY",
        subtitle = "Date",
        width = SHEET_DAY_COL_WIDTH
      )
      shiftsToShow.forEach { shiftType ->
        VerticalDivider(thickness = 1.dp, color = DutySheetBorder.copy(alpha = 0.7f))
        val (title, subtitle) = when (shiftType) {
          ShiftType.SHIFT_06_14 -> "06:00 – 14:00" to "(MORNING)"
          ShiftType.SHIFT_14_22 -> "14:00 – 22:00" to "(AFTERNOON)"
          ShiftType.SHIFT_22_06 -> "22:00 – 06:00" to "(NIGHT)"
          ShiftType.SHIFT_08_17 -> "SPARE / GENERAL" to "08:00 – 17:00"
        }
        SheetHeaderCell(
          title = title,
          subtitle = subtitle,
          width = SHEET_SHIFT_COL_WIDTH
        )
      }
      VerticalDivider(thickness = 1.dp, color = DutySheetBorder.copy(alpha = 0.7f))
      SheetHeaderCell(
        title = "REST / LEAVE",
        subtitle = "Weekly Rest · Leave",
        width = SHEET_REST_LEAVE_COL_WIDTH
      )
    }
  }
}

@Composable
private fun SheetHeaderCell(
  title: String,
  subtitle: String,
  width: Dp
) {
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
private fun WideRosterSheetDayRow(
  dayModel: DayRosterSummaryModel,
  isSelected: Boolean,
  shiftsToShow: List<ShiftType>,
  showShunter: Boolean,
  scrollState: ScrollState,
  onSelectDay: () -> Unit,
  onInspectShift: (ShiftType) -> Unit
) {
  val totalWidth = SHEET_DAY_COL_WIDTH + (SHEET_SHIFT_COL_WIDTH * shiftsToShow.size) + SHEET_REST_LEAVE_COL_WIDTH
  val dayName = remember(dayModel.dutyDate) {
    dayModel.dutyDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()).uppercase()
  }
  val dateStr = remember(dayModel.dutyDate) {
    dayModel.dutyDate.format(DateTimeFormatter.ofPattern("dd-MMM-yyyy"))
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(scrollState)
      .width(totalWidth)
      .border(width = 0.75.dp, color = DutySheetBorder)
      .testTag("weekly_sheet_row_${dayModel.dutyDate}")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(IntrinsicSize.Min)
    ) {
      // Sticky-feel Day column
      Column(
        modifier = Modifier
          .width(SHEET_DAY_COL_WIDTH)
          .fillMaxHeight()
          .background(if (isSelected) RailwayCobaltContainer else DutySheetSubHeaderBg)
          .clickable(onClick = onSelectDay)
          .padding(horizontal = 6.dp, vertical = 10.dp)
          .testTag("weekly_day_cell_${dayModel.dutyDate}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
          Text(
            text = dayName,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            fontWeight = FontWeight.ExtraBold,
            color = DutySheetNavy,
            textAlign = TextAlign.Center
          )
          if (dayModel.isLocked) {
            Icon(
              imageVector = Icons.Default.Lock,
              contentDescription = "Locked",
              tint = SignalEmerald,
              modifier = Modifier.size(11.dp)
            )
          }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = dateStr,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
          color = NavyInk.copy(alpha = 0.8f),
          textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "L:${dayModel.onLeaveStaff.size} · R:${dayModel.onRestStaff.size}",
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center
        )
      }

      shiftsToShow.forEach { shiftType ->
        VerticalDivider(thickness = 1.dp, color = DutySheetBorder)
        val cell = dayModel.shiftCells.getValue(shiftType)
        val groups = remember(cell.assignments) { groupShiftAssignments(cell.assignments) }

        Column(
          modifier = Modifier
            .width(SHEET_SHIFT_COL_WIDTH)
            .fillMaxHeight()
            .background(Color.White)
            .clickable { onInspectShift(shiftType) }
            .testTag("weekly_cell_${cell.dutyDate}_${shiftType.name}"),
          verticalArrangement = Arrangement.SpaceBetween
        ) {
          ShiftStaffBandRows(
            groups = groups,
            shiftType = shiftType,
            showShunter = showShunter,
            isWideSingle = false
          )

          if (groups.pointsman.isNotEmpty()) {
            Column(modifier = Modifier.fillMaxWidth()) {
              groups.pointsman.forEach { assignment ->
                HorizontalDivider(thickness = 0.75.dp, color = DutySheetBorder.copy(alpha = 0.45f))
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .background(DutySheetPointsmanBg)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                  contentAlignment = Alignment.Center
                ) {
                  Text(
                    text = assignment.staffName.trim(),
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
          .width(SHEET_REST_LEAVE_COL_WIDTH)
          .fillMaxHeight()
          .background(Color.White)
          .testTag("weekly_sheet_rest_leave_${dayModel.dutyDate}")
      ) {
        RestLeaveBandRows(
          dayModel = dayModel,
          isWideSingle = false
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeeklyGridLegendTile(showShunter: Boolean) {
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
        LegendColorChip("Shed", Color.White, NavyInk)
        LegendColorChip("SC Station", RailwayCobaltContainer, RailwayCobaltOnContainer)
        LegendColorChip("UR Station", SignalIndigoContainer, SignalIndigoOnContainer)
        LegendColorChip("MED Night", SignalEmeraldContainer, SignalEmeraldOnContainer)
        LegendColorChip("Pointsman", DutySheetPointsmanBg, DutySheetPointsmanInk)
        if (showShunter) {
          LegendColorChip("Shunter", DutySheetShunterBg, DutySheetShunterInk)
        }
        LegendColorChip("Leave", SignalCrimsonContainer, SignalCrimsonOnContainer)
        LegendColorChip("Rest", SignalOrangeContainer, SignalOrangeOnContainer)
      }
      Text(
        text = "Tap any shift block to inspect details & open Day Slots",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
      )
    }
  }
}

@Composable
private fun LegendColorChip(
  label: String,
  bgColor: Color,
  inkColor: Color
) {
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

@Composable
private fun WeeklyShiftCellDetailDialog(
  dayModel: DayRosterSummaryModel,
  shiftType: ShiftType,
  staffById: Map<String, StaffMember>,
  onDismiss: () -> Unit,
  onOpenDayShiftBoard: (() -> Unit)?
) {
  val cell = dayModel.shiftCells.getValue(shiftType)
  val sum = cell.summary
  val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, dd MMM yyyy") }
  val startDate = dayModel.dutyDate

  val groups = remember(cell.assignments) { groupShiftAssignments(cell.assignments) }
  val stationList = remember(groups) {
    if (shiftType == ShiftType.SHIFT_22_06) groups.urStation else groups.scStation
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = GlassPopupSurface,
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "${shiftType.code} ${shiftType.displayName} · ${dayModel.dutyDate.format(dateFormatter)}",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
        Text(
          text = if (shiftType == ShiftType.SHIFT_22_06) {
            "Starts ${startDate.format(dateFormatter)} at 22:00 → ${startDate.plusDays(1).format(dateFormatter)} 06:00"
          } else {
            "${shiftType.timeWindow} (${startDate.format(dateFormatter)})"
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
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        val generalMaxTarget = maxOf(ShiftSchedulerEngine.DEFAULT_GENERAL_STAFF_SLOTS, sum.shedMaxTarget)
        GlassPillBadge(
          text = if (shiftType.isGeneralShift) {
            "GENERAL SHIFT (${sum.shedFilled}/0–$generalMaxTarget STAFF)"
          } else if (sum.isFullyCompliant) {
            "OPTIMAL COVERAGE"
          } else {
            "UNDERSTAFFED / NEEDS ATTENTION"
          },
          tintColor = if (sum.isFullyCompliant) SignalEmeraldContainer else SafetyAmberContainer,
          textColor = if (sum.isFullyCompliant) SignalEmeraldOnContainer else SafetyAmberOnContainer,
          borderColor = if (sum.isFullyCompliant) SignalEmerald else SafetyAmber
        )

        if (shiftType.isGeneralShift) {
          if (groups.shunter.isNotEmpty()) {
            ShiftAreaSection(
              title = "General Shift Shunter (${groups.shunter.size}/1)",
              assignments = groups.shunter,
              staffById = staffById
            )
          }
          ShiftAreaSection(
            title = "General Shift Shed Personnel (${sum.shedFilled}/0–$generalMaxTarget)",
            assignments = groups.shed,
            staffById = staffById
          )
        } else {
          ShiftAreaSection(
            title = "Pointsman (${sum.pointsmanFilled}/1)",
            assignments = groups.pointsman,
            staffById = staffById
          )
          if (groups.shunter.isNotEmpty()) {
            ShiftAreaSection(
              title = "Shunter (${groups.shunter.size}/1)",
              assignments = groups.shunter,
              staffById = staffById
            )
          }
          ShiftAreaSection(
            title = "Shed Duty (${sum.shedFilled}/3–5)",
            assignments = groups.shed,
            staffById = staffById
          )
          shiftType.stationArea?.let { stArea ->
            ShiftAreaSection(
              title = "${stArea.label} (${sum.stationFilled}/2)",
              assignments = stationList,
              staffById = staffById
            )
          }
          if (sum.medActive) {
            ShiftAreaSection(
              title = "Medchal (MED) Night Duty (${sum.medFilled}/1 · Mon–Thu Night)",
              assignments = groups.med,
              staffById = staffById
            )
          } else if (shiftType == ShiftType.SHIFT_22_06) {
            Text(
              text = "Medchal (MED): Inactive (operates Monday night to Thursday night only)",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }

        HorizontalDivider()
        Text(
          text = "Unavailable on ${dayModel.dutyDate}:",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold
        )
        Text(
          text = "On Leave (${dayModel.onLeaveStaff.size}): " +
            if (dayModel.onLeaveStaff.isEmpty()) "None" else dayModel.onLeaveStaff.joinToString(", ") { it.name },
          style = MaterialTheme.typography.bodySmall,
          color = SignalCrimsonOnContainer
        )
        Text(
          text = "Weekly Rest (${dayModel.onRestStaff.size}): " +
            if (dayModel.onRestStaff.isEmpty()) "None" else dayModel.onRestStaff.joinToString(", ") { it.name },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    },
    confirmButton = {
      if (onOpenDayShiftBoard != null) {
        Button(
          onClick = onOpenDayShiftBoard,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("weekly_dialog_open_day_slots_button")
        ) {
          Text("Open Day Shift Board")
        }
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp)
      ) {
        Text("Close")
      }
    }
  )
}

@Composable
private fun ShiftAreaSection(
  title: String,
  assignments: List<ShiftSlotAssignment>,
  staffById: Map<String, StaffMember>
) {
  Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.primary
    )
    if (assignments.isEmpty()) {
      Text(
        text = "• Unassigned",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    } else {
      assignments.forEach { a ->
        val member = staffById[a.staffId]
        val desig = member?.designationEnum?.label?.let { " ($it)" }.orEmpty()
        val ovr = if (a.isEmergencyOverride) " [OVERRIDE]" else ""
        Text(
          text = "• ${a.staffName}$desig$ovr",
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.Medium
        )
      }
    }
  }
}

private fun shiftAccentColor(shiftType: ShiftType): Color = when (shiftType) {
  ShiftType.SHIFT_22_06 -> RailwayCobalt
  ShiftType.SHIFT_06_14 -> DepotTeal
  ShiftType.SHIFT_14_22 -> SafetyAmber
  ShiftType.SHIFT_08_17 -> SignalEmerald
}

private fun shiftIcon(shiftType: ShiftType): ImageVector = when (shiftType) {
  ShiftType.SHIFT_22_06 -> Icons.Default.NightlightRound
  ShiftType.SHIFT_06_14 -> Icons.Default.WbSunny
  ShiftType.SHIFT_14_22 -> Icons.Default.WbTwilight
  ShiftType.SHIFT_08_17 -> Icons.Default.Schedule
}
