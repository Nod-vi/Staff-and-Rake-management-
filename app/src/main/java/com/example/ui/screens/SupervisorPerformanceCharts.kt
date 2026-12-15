package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.StaffPerformanceRow
import com.example.domain.SupervisorAnalyticsEngine
import com.example.model.DutyArea
import com.example.model.ShiftSlotAssignment
import com.example.ui.theme.DepotTeal
import com.example.ui.theme.DepotTealContainer
import com.example.ui.theme.DepotTealOnContainer
import com.example.ui.theme.GlassPillBadge
import com.example.ui.theme.GlassSurfaceBright
import com.example.ui.theme.GlassSurfaceMid
import com.example.ui.theme.GlassSurfaceSoft
import com.example.ui.theme.GlassTile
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
import com.example.ui.theme.SignalIndigo
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.SignalRose
import kotlin.math.max
import kotlin.math.roundToInt

private data class ChartSegment(
  val label: String,
  val value: Float,
  val displayValue: String,
  val color: Color
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DepotPerformanceGraphicalOverview(
  allRows: List<StaffPerformanceRow>,
  modifier: Modifier = Modifier
) {
  val totalDuties = remember(allRows) { allRows.sumOf { it.totalDuties } }
  val totalNight = remember(allRows) { allRows.sumOf { it.nightDuties } }
  val totalMorning = remember(allRows) { allRows.sumOf { it.morningDuties } }
  val totalAfternoon = remember(allRows) { allRows.sumOf { it.afternoonDuties } }
  val totalGeneral = remember(allRows) { allRows.sumOf { it.generalDuties } }
  val totalSpecialCredits = remember(allRows) { allRows.sumOf { it.specialLeaveCreditsEarned } }
  val totalLeaveDays = remember(allRows) { allRows.sumOf { it.approvedLeaveDays } }
  val totalReliefHours = remember(allRows) { allRows.sumOf { it.totalPermissionHours } }
  val activeDutyCount = remember(allRows) { allRows.count { it.totalDuties > 0 } }

  val topCount = remember(allRows) { allRows.count { it.performanceTag == "Top Performer" } }
  val balancedCount = remember(allRows) { allRows.count { it.performanceTag == "Balanced" } }
  val highAbsenceCount = remember(allRows) { allRows.count { it.performanceTag == "High Absence / Relief" } }
  val noDutyCount = remember(allRows) { allRows.count { it.performanceTag == "No Duties Logged" } }

  val activitySegments = remember(totalDuties, totalSpecialCredits, totalLeaveDays, totalReliefHours) {
    listOf(
      ChartSegment("Duties Logged", totalDuties.toFloat(), "$totalDuties", RailwayCobalt),
      ChartSegment("Special CR", totalSpecialCredits.toFloat(), "+$totalSpecialCredits", SignalEmerald),
      ChartSegment("Leave Days", totalLeaveDays.toFloat(), "${totalLeaveDays}d", SignalCrimson),
      ChartSegment(
        "Relief Hrs",
        totalReliefHours.toFloat(),
        SupervisorAnalyticsEngine.formatHours(totalReliefHours),
        DepotTeal
      )
    )
  }

  val shiftSegments = remember(totalNight, totalMorning, totalAfternoon, totalGeneral) {
    listOf(
      ChartSegment("22/06 Night", totalNight.toFloat(), "$totalNight", SignalIndigo),
      ChartSegment("06/14 Morning", totalMorning.toFloat(), "$totalMorning", RailwayCobalt),
      ChartSegment("14/22 Afternoon", totalAfternoon.toFloat(), "$totalAfternoon", SafetyAmber),
      ChartSegment("08/17 General", totalGeneral.toFloat(), "$totalGeneral", DepotTeal)
    )
  }

  val tierSegments = remember(topCount, balancedCount, highAbsenceCount, noDutyCount) {
    listOf(
      ChartSegment("Top Performer", topCount.toFloat(), "$topCount", SignalEmerald),
      ChartSegment("Balanced", balancedCount.toFloat(), "$balancedCount", DepotTeal),
      ChartSegment("High Absence", highAbsenceCount.toFloat(), "$highAbsenceCount", SignalCrimson),
      ChartSegment("No Duties", noDutyCount.toFloat(), "$noDutyCount", SafetyAmber)
    )
  }

  val participationPct = if (allRows.isNotEmpty()) {
    ((activeDutyCount.toFloat() / allRows.size.toFloat()) * 100f).roundToInt()
  } else 0

  Column(
    modifier = modifier
      .fillMaxWidth()
      .testTag("depot_performance_graphical_overview"),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    // 1. Depot Activity Donut Chart + Metric Visual Bars
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = GlassSurfaceSoft,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Text(
          text = "Depot Activity Breakdown",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          DonutRingChart(
            segments = activitySegments,
            centerPrimary = "$totalDuties",
            centerSecondary = "$participationPct% active",
            size = 114.dp,
            strokeWidth = 14.dp
          )

          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            val maxMetric = max(1f, activitySegments.maxOfOrNull { it.value } ?: 1f)
            activitySegments.forEach { seg ->
              MetricMiniBarRow(
                label = seg.label,
                valueText = seg.displayValue,
                fraction = (seg.value / maxMetric).coerceIn(0f, 1f),
                color = seg.color
              )
            }
          }
        }
      }
    }

    // 2. Shift Distribution Horizontal Bar Chart
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = GlassSurfaceSoft,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Shift Distribution",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
          )
          Text(
            text = "$totalDuties shifts",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }

        val shiftMax = max(1f, shiftSegments.maxOfOrNull { it.value } ?: 1f)
        shiftSegments.forEach { seg ->
          val pct = if (totalDuties > 0) ((seg.value / totalDuties.toFloat()) * 100f).roundToInt() else 0
          HorizontalBarRow(
            label = seg.label,
            trailingText = "${seg.displayValue} ($pct%)",
            fraction = (seg.value / shiftMax).coerceIn(0f, 1f),
            color = seg.color
          )
        }
      }
    }

    // 3. Workforce Performance Tier Stacked Bar
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = GlassSurfaceSoft,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Workforce Status Split",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
          )
          Text(
            text = "${allRows.size} staff",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }

        StackedHorizontalBar(
          segments = tierSegments,
          height = 14.dp
        )

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          tierSegments.forEach { seg ->
            LegendDotChip(
              label = "${seg.label}: ${seg.displayValue}",
              color = seg.color
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SelectedStaffPictorialProfileCard(
  row: StaffPerformanceRow,
  allRows: List<StaffPerformanceRow>,
  rangeAssignments: List<ShiftSlotAssignment>,
  periodLabel: String,
  modifier: Modifier = Modifier
) {
  val (tagBg, tagFg, tagBorder) = performanceTagColors(row.performanceTag)

  val depotAvgDuties = remember(allRows) {
    if (allRows.isEmpty()) 0f else allRows.sumOf { it.totalDuties }.toFloat() / allRows.size.toFloat()
  }
  val depotMaxDuties = remember(allRows) {
    max(1, allRows.maxOfOrNull { it.totalDuties } ?: 1)
  }

  val staffRangeAssignments = remember(rangeAssignments, row.staff.id) {
    rangeAssignments.filter { it.staffId == row.staff.id }
  }

  val dutyAreaSegments = remember(staffRangeAssignments) {
    val shed = staffRangeAssignments.count { it.dutyAreaEnum == DutyArea.SHED }
    val sc = staffRangeAssignments.count { it.dutyAreaEnum == DutyArea.STATION_SC }
    val ur = staffRangeAssignments.count { it.dutyAreaEnum == DutyArea.STATION_UR }
    val med = staffRangeAssignments.count { it.dutyAreaEnum == DutyArea.STATION_MED }
    listOf(
      ChartSegment(DutyArea.SHED.label, shed.toFloat(), "$shed", RailwayCobalt),
      ChartSegment(DutyArea.STATION_SC.label, sc.toFloat(), "$sc", SignalEmerald),
      ChartSegment(DutyArea.STATION_UR.label, ur.toFloat(), "$ur", DepotTeal),
      ChartSegment(DutyArea.STATION_MED.label, med.toFloat(), "$med", SignalOrange)
    )
  }

  val shiftSegments = remember(row) {
    listOf(
      ChartSegment("22/06 Night", row.nightDuties.toFloat(), "${row.nightDuties}", SignalIndigo),
      ChartSegment("06/14 Morning", row.morningDuties.toFloat(), "${row.morningDuties}", RailwayCobalt),
      ChartSegment("14/22 Afternoon", row.afternoonDuties.toFloat(), "${row.afternoonDuties}", SafetyAmber),
      ChartSegment("08/17 General", row.generalDuties.toFloat(), "${row.generalDuties}", DepotTeal)
    )
  }

  val leaveSegments = remember(row) {
    listOf(
      ChartSegment("CL", row.approvedClDays.toFloat(), "${row.approvedClDays}d", SafetyAmber),
      ChartSegment("LAP", row.approvedLapDays.toFloat(), "${row.approvedLapDays}d", SignalCrimson),
      ChartSegment("LHAP", row.approvedLhapDays.toFloat(), "${row.approvedLhapDays}d", SignalRose),
      ChartSegment("Special", row.approvedSpecialDays.toFloat(), "${row.approvedSpecialDays}d", SignalEmerald),
      ChartSegment("Training", row.approvedTrainingDays.toFloat(), "${row.approvedTrainingDays}d", SignalIndigo)
    )
  }

  val workloadRatio = (row.totalDuties.toFloat() / depotMaxDuties.toFloat()).coerceIn(0f, 1f)
  val vsAvgDelta = row.totalDuties - depotAvgDuties
  val vsAvgLabel = if (depotAvgDuties <= 0f) {
    "No depot baseline"
  } else {
    val pct = ((vsAvgDelta / depotAvgDuties) * 100f).roundToInt()
    if (pct >= 0) "+$pct% vs depot avg" else "$pct% vs depot avg"
  }

  GlassTile(
    shape = RoundedCornerShape(24.dp),
    topColor = GlassSurfaceBright,
    bottomColor = GlassSurfaceMid,
    modifier = modifier
      .fillMaxWidth()
      .testTag("perf_selected_staff_pictorial_card")
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // 1. Staff Identity + Circular Duty Index Gauge
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Text(
            text = "#${row.staff.serialNo} ${row.staff.name}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2
          )
          Text(
            text = buildString {
              append(row.staff.designationEnum.label)
              if (row.staff.isPointsman) append(" · Pointsman")
              if (row.staff.isShunter) append(" · Shunter")
              append(" · Rest: ${row.staff.restDayEnum.label}")
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            GlassPillBadge(
              text = row.performanceTag.uppercase(),
              tintColor = tagBg.copy(alpha = 0.80f),
              textColor = tagFg,
              borderColor = tagBorder
            )
            GlassPillBadge(
              text = periodLabel.uppercase(),
              tintColor = GlassSurfaceSoft,
              textColor = MaterialTheme.colorScheme.onSurfaceVariant,
              borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            )
          }
        }

        SingleMetricRingGauge(
          valueText = "${row.totalDuties}",
          subLabel = "Duties",
          fraction = workloadRatio,
          accent = tagBorder,
          size = 84.dp
        )
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

      // 2. Shift Mix Pictorial Chart (Donut + Horizontal Bars)
      PictorialSectionHeader(
        icon = Icons.Default.Schedule,
        title = "Shift Pattern Breakdown",
        subtitle = if (row.totalDuties > 0) "${row.totalDuties} duties logged" else "No shifts logged",
        accent = RailwayCobalt
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        DonutRingChart(
          segments = shiftSegments,
          centerPrimary = "${row.totalDuties}",
          centerSecondary = "shifts",
          size = 104.dp,
          strokeWidth = 13.dp
        )

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
          val maxShift = max(1f, shiftSegments.maxOfOrNull { it.value } ?: 1f)
          shiftSegments.forEach { seg ->
            val pct = if (row.totalDuties > 0) ((seg.value / row.totalDuties.toFloat()) * 100f).roundToInt() else 0
            MetricMiniBarRow(
              label = seg.label,
              valueText = "${seg.displayValue} ($pct%)",
              fraction = (seg.value / maxShift).coerceIn(0f, 1f),
              color = seg.color
            )
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

      // 3. Duty Area Pictorial Breakdown
      PictorialSectionHeader(
        icon = Icons.Default.Place,
        title = "Duty Area Posting",
        subtitle = if (staffRangeAssignments.isNotEmpty()) "${staffRangeAssignments.size} postings" else "None in period",
        accent = DepotTeal
      )

      Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        val maxArea = max(1f, dutyAreaSegments.maxOfOrNull { it.value } ?: 1f)
        val totalArea = max(1, staffRangeAssignments.size)
        dutyAreaSegments.forEach { seg ->
          val pct = if (staffRangeAssignments.isNotEmpty()) ((seg.value / totalArea.toFloat()) * 100f).roundToInt() else 0
          HorizontalBarRow(
            label = seg.label,
            trailingText = "${seg.displayValue} ($pct%)",
            fraction = (seg.value / maxArea).coerceIn(0f, 1f),
            color = seg.color
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

      // 4. Workload Benchmark & Extra Effort Credits
      PictorialSectionHeader(
        icon = Icons.Default.WorkspacePremium,
        title = "Workload & Special Credits",
        subtitle = vsAvgLabel,
        accent = SignalEmerald
      )

      Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        HorizontalBarRow(
          label = row.staff.name,
          trailingText = "${row.totalDuties} duties",
          fraction = (row.totalDuties.toFloat() / depotMaxDuties.toFloat()).coerceIn(0f, 1f),
          color = RailwayCobalt
        )
        HorizontalBarRow(
          label = "Depot Average",
          trailingText = String.format("%.1f duties", depotAvgDuties),
          fraction = (depotAvgDuties / depotMaxDuties.toFloat()).coerceIn(0f, 1f),
          color = DepotTeal
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        PictorialEffortGaugeTile(
          label = "Rest-Day",
          valueText = "${row.restDayDuties}",
          fraction = (row.restDayDuties / 5f).coerceIn(0f, 1f),
          accent = SafetyAmber,
          modifier = Modifier.weight(1f)
        )
        PictorialEffortGaugeTile(
          label = "2× Double",
          valueText = "${row.doubleDutyDays}",
          fraction = (row.doubleDutyDays / 5f).coerceIn(0f, 1f),
          accent = SignalIndigo,
          modifier = Modifier.weight(1f)
        )
        PictorialEffortGaugeTile(
          label = "Special CR",
          valueText = "+${row.specialLeaveCreditsEarned}",
          fraction = (row.specialLeaveCreditsEarned / 6f).coerceIn(0f, 1f),
          accent = SignalEmerald,
          modifier = Modifier.weight(1f)
        )
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

      // 5. Leave & Training Pictorial Stacked Chart
      val totalLeaveAndTrg = row.approvedLeaveDays + row.approvedTrainingDays
      PictorialSectionHeader(
        icon = Icons.Default.EventAvailable,
        title = "Leave & Training Profile",
        subtitle = if (totalLeaveAndTrg == 0) "100% present" else "${row.approvedLeaveDays}d leave · ${row.approvedTrainingDays}d training",
        accent = if (row.approvedLeaveDays == 0) SignalEmerald else SignalCrimson
      )

      if (totalLeaveAndTrg == 0) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = SignalEmeraldContainer.copy(alpha = 0.65f),
          border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            StackedHorizontalBar(
              segments = listOf(ChartSegment("Present", 1f, "100%", SignalEmerald)),
              height = 10.dp
            )
            Text(
              text = "Zero approved leaves or training absences in this period",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = SignalEmeraldOnContainer
            )
          }
        }
      } else {
        StackedHorizontalBar(
          segments = leaveSegments,
          height = 14.dp
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          leaveSegments.forEach { seg ->
            LegendDotChip(
              label = "${seg.label}: ${seg.displayValue}",
              color = seg.color
            )
          }
        }
      }

      if (row.pendingLeaveCount > 0) {
        GlassPillBadge(
          text = "${row.pendingLeaveCount} PENDING LEAVE REQUEST${if (row.pendingLeaveCount > 1) "S" else ""}",
          tintColor = SafetyAmberContainer.copy(alpha = 0.8f),
          textColor = SafetyAmberOnContainer,
          borderColor = SafetyAmber
        )
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

      // 6. Relief Permissions & Safety Overrides Dual Pictorial Gauges
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        DualArcGaugeCard(
          icon = Icons.Default.AccessTime,
          title = "Relief Permissions",
          primaryValue = SupervisorAnalyticsEngine.formatHours(row.totalPermissionHours),
          secondaryValue = "${row.permissionCount} ${if (row.permissionCount == 1) "entry" else "entries"}",
          fraction = (row.totalPermissionHours / 12.0).toFloat().coerceIn(0f, 1f),
          accent = if (row.totalPermissionHours >= 6.0) SafetyAmber else DepotTeal,
          modifier = Modifier.weight(1f)
        )

        DualArcGaugeCard(
          icon = Icons.Default.Shield,
          title = "Rule Overrides",
          primaryValue = "${row.emergencyOverridesCount}",
          secondaryValue = if (row.emergencyOverridesCount == 0) "Clean compliance" else "Override logged",
          fraction = if (row.emergencyOverridesCount == 0) 1f else (row.emergencyOverridesCount / 5f).coerceIn(0.2f, 1f),
          accent = if (row.emergencyOverridesCount == 0) SignalEmerald else SignalCrimson,
          modifier = Modifier.weight(1f)
        )
      }
    }
  }
}

fun performanceTagColors(tag: String): Triple<Color, Color, Color> = when (tag) {
  "Top Performer" -> Triple(SignalEmeraldContainer, SignalEmeraldOnContainer, SignalEmerald)
  "High Absence / Relief" -> Triple(SignalCrimsonContainer, SignalCrimsonOnContainer, SignalCrimson)
  "No Duties Logged" -> Triple(SafetyAmberContainer, SafetyAmberOnContainer, SafetyAmber)
  else -> Triple(DepotTealContainer, DepotTealOnContainer, DepotTeal)
}

@Composable
private fun PictorialSectionHeader(
  icon: ImageVector,
  title: String,
  subtitle: String,
  accent: Color
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Box(
      modifier = Modifier
        .size(28.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(accent.copy(alpha = 0.14f)),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(16.dp)
      )
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}

@Composable
private fun DonutRingChart(
  segments: List<ChartSegment>,
  centerPrimary: String,
  centerSecondary: String,
  size: Dp,
  strokeWidth: Dp
) {
  val total = segments.sumOf { it.value.toDouble() }.toFloat()
  val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)

  Box(
    modifier = Modifier.size(size),
    contentAlignment = Alignment.Center
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val strokePx = strokeWidth.toPx()
      val inset = strokePx / 2f
      val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
      val topLeft = Offset(inset, inset)

      drawArc(
        color = trackColor,
        startAngle = 0f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokePx, cap = StrokeCap.Butt)
      )

      if (total > 0f) {
        val nonZero = segments.filter { it.value > 0f }
        val gapDegrees = if (nonZero.size > 1) 3f else 0f
        var startAngle = -90f
        nonZero.forEach { seg ->
          val rawSweep = (seg.value / total) * 360f
          val sweep = (rawSweep - gapDegrees).coerceAtLeast(2f)
          drawArc(
            color = seg.color,
            startAngle = startAngle,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
          )
          startAngle += rawSweep
        }
      }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = centerPrimary,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1
      )
      Text(
        text = centerSecondary,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1
      )
    }
  }
}

@Composable
private fun SingleMetricRingGauge(
  valueText: String,
  subLabel: String,
  fraction: Float,
  accent: Color,
  size: Dp
) {
  val trackColor = accent.copy(alpha = 0.16f)
  Box(
    modifier = Modifier.size(size),
    contentAlignment = Alignment.Center
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val strokePx = 9.dp.toPx()
      val inset = strokePx / 2f
      val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
      val topLeft = Offset(inset, inset)

      drawArc(
        color = trackColor,
        startAngle = -90f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokePx, cap = StrokeCap.Round)
      )
      if (fraction > 0f) {
        drawArc(
          color = accent,
          startAngle = -90f,
          sweepAngle = (fraction.coerceIn(0f, 1f) * 360f).coerceAtLeast(12f),
          useCenter = false,
          topLeft = topLeft,
          size = arcSize,
          style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
      }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = valueText,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.ExtraBold,
        color = accent,
        maxLines = 1
      )
      Text(
        text = subLabel,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1
      )
    }
  }
}

@Composable
private fun MetricMiniBarRow(
  label: String,
  valueText: String,
  fraction: Float,
  color: Color
) {
  val trackColor = color.copy(alpha = 0.14f)
  Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.weight(1f)
      ) {
        Box(
          modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color)
        )
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      Text(
        text = valueText,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = color
      )
    }

    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(6.dp)
    ) {
      val radius = CornerRadius(this.size.height / 2f, this.size.height / 2f)
      drawRoundRect(color = trackColor, cornerRadius = radius)
      val fillW = this.size.width * fraction.coerceIn(0f, 1f)
      if (fillW > 0f) {
        drawRoundRect(
          color = color,
          size = Size(fillW.coerceAtLeast(this.size.height), this.size.height),
          cornerRadius = radius
        )
      }
    }
  }
}

@Composable
private fun HorizontalBarRow(
  label: String,
  trailingText: String,
  fraction: Float,
  color: Color
) {
  val trackColor = color.copy(alpha = 0.14f)
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f)
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = trailingText,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = color
      )
    }

    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(9.dp)
    ) {
      val radius = CornerRadius(this.size.height / 2f, this.size.height / 2f)
      drawRoundRect(color = trackColor, cornerRadius = radius)
      val fillW = this.size.width * fraction.coerceIn(0f, 1f)
      if (fillW > 0f) {
        drawRoundRect(
          color = color,
          size = Size(fillW.coerceAtLeast(this.size.height), this.size.height),
          cornerRadius = radius
        )
      }
    }
  }
}

@Composable
private fun StackedHorizontalBar(
  segments: List<ChartSegment>,
  height: Dp
) {
  val total = segments.sumOf { it.value.toDouble() }.toFloat()
  val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)

  Canvas(
    modifier = Modifier
      .fillMaxWidth()
      .height(height)
      .clip(RoundedCornerShape(height / 2))
  ) {
    drawRect(color = trackColor)
    if (total > 0f) {
      var x = 0f
      val nonZero = segments.filter { it.value > 0f }
      nonZero.forEachIndexed { idx, seg ->
        val w = if (idx == nonZero.lastIndex) {
          (this.size.width - x).coerceAtLeast(0f)
        } else {
          (seg.value / total) * this.size.width
        }
        drawRect(
          color = seg.color,
          topLeft = Offset(x, 0f),
          size = Size(w, this.size.height)
        )
        x += w
      }
    }
  }
}

@Composable
private fun LegendDotChip(
  label: String,
  color: Color
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp)
  ) {
    Box(
      modifier = Modifier
        .size(9.dp)
        .clip(CircleShape)
        .background(color)
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurface
    )
  }
}

@Composable
private fun PictorialEffortGaugeTile(
  label: String,
  valueText: String,
  fraction: Float,
  accent: Color,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = accent.copy(alpha = 0.09f),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
    modifier = modifier
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
      SingleMetricRingGauge(
        valueText = valueText,
        subLabel = "",
        fraction = fraction,
        accent = accent,
        size = 54.dp
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 1
      )
    }
  }
}

@Composable
private fun DualArcGaugeCard(
  icon: ImageVector,
  title: String,
  primaryValue: String,
  secondaryValue: String,
  fraction: Float,
  accent: Color,
  modifier: Modifier = Modifier
) {
  val trackColor = accent.copy(alpha = 0.16f)
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = accent.copy(alpha = 0.08f),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
    modifier = modifier
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(15.dp)
        )
        Text(
          text = title,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(58.dp),
        contentAlignment = Alignment.BottomCenter
      ) {
        Canvas(modifier = Modifier.size(width = 96.dp, height = 56.dp)) {
          val strokePx = 9.dp.toPx()
          val arcDiameter = this.size.width - strokePx
          val topLeft = Offset(strokePx / 2f, strokePx / 2f)
          val arcSize = Size(arcDiameter, arcDiameter)

          drawArc(
            color = trackColor,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
          )
          if (fraction > 0f) {
            drawArc(
              color = accent,
              startAngle = 180f,
              sweepAngle = (fraction.coerceIn(0f, 1f) * 180f).coerceAtLeast(10f),
              useCenter = false,
              topLeft = topLeft,
              size = arcSize,
              style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
          }
        }
        Text(
          text = primaryValue,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.ExtraBold,
          color = accent
        )
      }

      Text(
        text = secondaryValue,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}
