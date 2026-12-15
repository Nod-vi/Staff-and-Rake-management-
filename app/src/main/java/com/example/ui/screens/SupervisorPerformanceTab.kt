package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.SupervisorAnalyticsEngine
import com.example.model.DutyPermissionRecord
import com.example.model.EmergencyOverrideLog
import com.example.model.LeaveRecord
import com.example.model.ShiftSlotAssignment
import com.example.model.StaffMember
import com.example.ui.theme.GlassPopupSurface
import com.example.ui.theme.GlassSurfaceBright
import com.example.ui.theme.GlassSurfaceMid
import com.example.ui.theme.GlassSurfaceSoft
import com.example.ui.theme.GlassTile
import com.example.ui.theme.RailwayCobalt
import com.example.ui.theme.liquidGlassAccent
import com.example.ui.theme.liquidGlassSurface
import java.time.LocalDate
import java.time.YearMonth

private enum class PerformancePeriod(val label: String) {
  THIS_MONTH("This Month"),
  LAST_30_DAYS("Last 30 Days"),
  THIS_YEAR("This Year")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupervisorPerformanceTab(
  selectedDate: LocalDate,
  staffList: List<StaffMember>,
  assignments: List<ShiftSlotAssignment>,
  leaves: List<LeaveRecord>,
  overrides: List<EmergencyOverrideLog>,
  permissions: List<DutyPermissionRecord>,
  modifier: Modifier = Modifier
) {
  var period by rememberSaveable { mutableStateOf(PerformancePeriod.THIS_MONTH) }
  var selectedStaffId by rememberSaveable { mutableStateOf("") }
  var dropdownExpanded by remember { mutableStateOf(false) }

  val (rangeStart, rangeEnd) = remember(period, selectedDate) {
    when (period) {
      PerformancePeriod.THIS_MONTH -> {
        val ym = YearMonth.from(selectedDate)
        ym.atDay(1) to ym.atEndOfMonth()
      }
      PerformancePeriod.LAST_30_DAYS -> {
        selectedDate.minusDays(29) to selectedDate
      }
      PerformancePeriod.THIS_YEAR -> {
        LocalDate.of(selectedDate.year, 1, 1) to LocalDate.of(selectedDate.year, 12, 31)
      }
    }
  }

  val allRows = remember(staffList, assignments, leaves, overrides, permissions, rangeStart, rangeEnd) {
    SupervisorAnalyticsEngine.computeStaffPerformanceMetrics(
      staffList = staffList,
      assignments = assignments,
      leaves = leaves,
      overrides = overrides,
      permissions = permissions,
      startDate = rangeStart,
      endDate = rangeEnd
    )
  }

  val sortedDropdownRows = remember(allRows) {
    allRows.sortedWith(compareBy({ it.staff.serialNo }, { it.staff.name }))
  }

  val selectedStaffRow = remember(sortedDropdownRows, selectedStaffId) {
    if (selectedStaffId.isBlank()) null
    else sortedDropdownRows.firstOrNull { it.staff.id == selectedStaffId }
  }

  val rangeAssignments = remember(assignments, rangeStart, rangeEnd) {
    val startStr = rangeStart.toString()
    val endStr = rangeEnd.toString()
    assignments.filter { it.dutyDateStr in startStr..endStr && it.staffId.isNotBlank() }
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 780.dp),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      item(key = "perf_controls", contentType = "controls") {
        GlassTile(
          shape = RoundedCornerShape(24.dp),
          topColor = GlassSurfaceBright,
          bottomColor = GlassSurfaceMid,
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Staff Performance Monitor",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
              )
              Text(
                text = "Period: $rangeStart to $rangeEnd · ${allRows.size} PPIO staff",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }

            // Period Switcher
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              PerformancePeriod.entries.forEach { p ->
                val active = period == p
                Box(
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .let { base ->
                      if (active) {
                        base.liquidGlassAccent(shape = RoundedCornerShape(12.dp))
                      } else {
                        base.liquidGlassSurface(
                          shape = RoundedCornerShape(12.dp),
                          topColor = GlassSurfaceBright,
                          bottomColor = GlassSurfaceSoft,
                          borderWidth = 1.dp
                        )
                      }
                    }
                    .clickable { period = p }
                    .padding(horizontal = 6.dp, vertical = 8.dp)
                    .testTag("perf_period_${p.name.lowercase()}"),
                  contentAlignment = Alignment.Center
                ) {
                  Text(
                    text = p.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                  )
                }
              }
            }

            // Graphical Depot Performance Overview (Donut + Shift Bars + Workforce Split)
            DepotPerformanceGraphicalOverview(allRows = allRows)

            // PPIO Staff Dropdown Selector
            ExposedDropdownMenuBox(
              expanded = dropdownExpanded,
              onExpandedChange = { dropdownExpanded = !dropdownExpanded },
              modifier = Modifier
                .fillMaxWidth()
                .testTag("perf_staff_dropdown")
            ) {
              val fieldLabel = selectedStaffRow?.let {
                "#${it.staff.serialNo} ${it.staff.name} (${it.staff.designationEnum.label})"
              } ?: ""

              OutlinedTextField(
                value = fieldLabel,
                onValueChange = {},
                readOnly = true,
                label = { Text("Select PPIO Staff Member") },
                placeholder = { Text("Choose a staff name to view pictorial details...") },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Default.PersonSearch,
                    contentDescription = null,
                    tint = RailwayCobalt
                  )
                },
                trailingIcon = {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedStaffRow != null) {
                      IconButton(
                        onClick = {
                          selectedStaffId = ""
                          dropdownExpanded = false
                        },
                        modifier = Modifier.testTag("perf_clear_selected_staff_button")
                      ) {
                        Icon(
                          imageVector = Icons.Default.Clear,
                          contentDescription = "Clear selected staff"
                        )
                      }
                    }
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded)
                  }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                  .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                  .fillMaxWidth()
                  .testTag("perf_staff_dropdown_field")
              )

              ExposedDropdownMenu(
                expanded = dropdownExpanded,
                onDismissRequest = { dropdownExpanded = false },
                modifier = Modifier
                  .background(GlassPopupSurface)
                  .heightIn(max = 360.dp)
              ) {
                if (sortedDropdownRows.isEmpty()) {
                  DropdownMenuItem(
                    text = { Text("No PPIO staff found") },
                    onClick = { dropdownExpanded = false }
                  )
                } else {
                  sortedDropdownRows.forEach { row ->
                    val (_, _, statusAccent) = performanceTagColors(row.performanceTag)
                    DropdownMenuItem(
                      text = {
                        Row(
                          modifier = Modifier.fillMaxWidth(),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                          Box(
                            modifier = Modifier
                              .size(9.dp)
                              .clip(CircleShape)
                              .background(statusAccent)
                          )
                          Column(modifier = Modifier.weight(1f)) {
                            Text(
                              text = "#${row.staff.serialNo} ${row.staff.name}",
                              style = MaterialTheme.typography.bodyMedium,
                              fontWeight = if (row.staff.id == selectedStaffId) FontWeight.Bold else FontWeight.Medium,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis
                            )
                            Text(
                              text = buildString {
                                append(row.staff.designationEnum.label)
                                if (row.staff.isPointsman) append(" · Pointsman")
                                append(" · ${row.totalDuties} duties")
                              },
                              style = MaterialTheme.typography.labelSmall,
                              color = MaterialTheme.colorScheme.onSurfaceVariant,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis
                            )
                          }
                        }
                      },
                      onClick = {
                        selectedStaffId = row.staff.id
                        dropdownExpanded = false
                      },
                      modifier = Modifier.testTag("perf_dropdown_item_${row.staff.id}")
                    )
                  }
                }
              }
            }
          }
        }
      }

      if (selectedStaffRow != null) {
        item(key = "perf_selected_staff_${selectedStaffRow.staff.id}", contentType = "selected_staff_pictorial") {
          SelectedStaffPictorialProfileCard(
            row = selectedStaffRow,
            allRows = allRows,
            rangeAssignments = rangeAssignments,
            periodLabel = period.label
          )
        }
      } else {
        item(key = "perf_select_staff_prompt", contentType = "empty_prompt") {
          GlassTile(
            shape = RoundedCornerShape(22.dp),
            topColor = GlassSurfaceBright,
            bottomColor = GlassSurfaceMid,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("perf_select_staff_prompt")
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(48.dp)
                  .clip(CircleShape)
                  .background(RailwayCobalt.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = Icons.Default.BarChart,
                  contentDescription = null,
                  tint = RailwayCobalt,
                  modifier = Modifier.size(26.dp)
                )
              }
              Text(
                text = "Select a PPIO Staff Member",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
              )
              Text(
                text = "Choose any name from the PPIO staff dropdown above to view their pictorial shift mix, duty postings, workload, leave breakdown, and relief gauges.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
              )
            }
          }
        }
      }

      item(key = "perf_bottom_spacer") {
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }
}
