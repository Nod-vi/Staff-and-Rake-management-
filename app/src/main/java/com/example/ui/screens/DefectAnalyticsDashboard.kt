package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DefectChartBreakdownMode
import com.example.model.DefectFrequencyDashboardData
import com.example.model.DefectTimeWindow
import com.example.model.OnlineDefectEngine
import com.example.model.OnlineDefectRecord
import com.example.model.RakeCategory
import com.example.model.RakeFormation
import com.example.model.RakeTypeDefectStat
import com.example.model.RecurrentIssueHotspot
import com.example.ui.theme.DepotTeal
import com.example.ui.theme.DepotTealContainer
import com.example.ui.theme.DepotTealOnContainer
import com.example.ui.theme.GlassIconOrb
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
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.SignalOrangeContainer
import com.example.ui.theme.SignalOrangeOnContainer
import java.util.Locale
import kotlin.math.ceil

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DefectAnalyticsDashboardCard(
  defects: List<OnlineDefectRecord>,
  rakes: List<RakeFormation>,
  activeCategoryFilter: RakeCategory?,
  onToggleCategoryFilter: (RakeCategory?) -> Unit,
  onSelectHotspot: (RecurrentIssueHotspot) -> Unit,
  modifier: Modifier = Modifier
) {
  var expanded by rememberSaveable { mutableStateOf(true) }
  var selectedWindowName by rememberSaveable { mutableStateOf(DefectTimeWindow.ALL_TIME.name) }
  var breakdownModeName by rememberSaveable { mutableStateOf(DefectChartBreakdownMode.SEVERITY.name) }
  var inspectedCategoryName by rememberSaveable { mutableStateOf<String?>(null) }

  val timeWindow = DefectTimeWindow.entries.firstOrNull { it.name == selectedWindowName }
    ?: DefectTimeWindow.ALL_TIME
  val breakdownMode = DefectChartBreakdownMode.entries.firstOrNull { it.name == breakdownModeName }
    ?: DefectChartBreakdownMode.SEVERITY

  val dashboard = remember(defects, rakes, timeWindow) {
    OnlineDefectEngine.buildFrequencyDashboard(
      defects = defects,
      rakes = rakes,
      window = timeWindow
    )
  }

  val inspectedStat = remember(dashboard, inspectedCategoryName, activeCategoryFilter) {
    val explicit = inspectedCategoryName?.let { name ->
      dashboard.byRakeType.firstOrNull { it.category.name == name }
    }
    explicit
      ?: activeCategoryFilter?.let { cat -> dashboard.byRakeType.firstOrNull { it.category == cat } }
      ?: dashboard.highestFrequencyType
  }

  GlassTile(
    shape = RoundedCornerShape(22.dp),
    topColor = GlassSurfaceBright,
    bottomColor = GlassSurfaceMid,
    tintColor = RailwayCobalt.copy(alpha = 0.05f),
    modifier = modifier
      .fillMaxWidth()
      .testTag("defect_analytics_dashboard_card")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // Header Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        GlassIconOrb(
          shape = RoundedCornerShape(14.dp),
          tintColor = RailwayCobalt.copy(alpha = 0.14f),
          modifier = Modifier.size(40.dp)
        ) {
          Icon(
            imageVector = Icons.Filled.BarChart,
            contentDescription = null,
            tint = RailwayCobalt,
            modifier = Modifier.size(22.dp)
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.defect_analytics_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = stringResource(R.string.defect_analytics_subtitle),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )
        }
        IconButton(
          onClick = { expanded = !expanded },
          modifier = Modifier
            .size(48.dp)
            .testTag("defect_analytics_toggle_btn")
        ) {
          Icon(
            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = stringResource(
              if (expanded) R.string.defect_analytics_collapse_cd else R.string.defect_analytics_expand_cd
            ),
            tint = RailwayCobalt
          )
        }
      }

      AnimatedVisibility(visible = expanded) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          // Time Window & Breakdown Controls
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            DefectTimeWindow.entries.forEach { window ->
              val isSelected = timeWindow == window
              FilterChip(
                selected = isSelected,
                onClick = { selectedWindowName = window.name },
                label = {
                  Text(
                    text = window.label,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                  )
                },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = RailwayCobalt.copy(alpha = 0.16f),
                  selectedLabelColor = RailwayCobalt
                ),
                border = FilterChipDefaults.filterChipBorder(
                  enabled = true,
                  selected = isSelected,
                  selectedBorderColor = RailwayCobalt
                ),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("defect_analytics_window_${window.name}")
              )
            }

            Spacer(modifier = Modifier.width(4.dp))

            DefectChartBreakdownMode.entries.forEach { mode ->
              val isSelected = breakdownMode == mode
              FilterChip(
                selected = isSelected,
                onClick = { breakdownModeName = mode.name },
                label = {
                  Text(
                    text = mode.label,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                  )
                },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = DepotTealContainer.copy(alpha = 0.85f),
                  selectedLabelColor = DepotTealOnContainer
                ),
                border = FilterChipDefaults.filterChipBorder(
                  enabled = true,
                  selected = isSelected,
                  selectedBorderColor = DepotTeal
                ),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("defect_analytics_mode_${mode.name}")
              )
            }
          }

          // Summary KPI Strip
          DefectAnalyticsKpiStrip(dashboard = dashboard)

          if (dashboard.totalDefects == 0) {
            // Empty Analytics State
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = GlassSurfaceSoft,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("defect_analytics_empty_state")
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(
                  imageVector = Icons.Filled.BarChart,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                  modifier = Modifier.size(30.dp)
                )
                Text(
                  text = stringResource(R.string.defect_analytics_empty_title),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  textAlign = TextAlign.Center
                )
                Text(
                  text = stringResource(R.string.defect_analytics_empty_subtitle),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center
                )
              }
            }
          } else {
            // Recharts-style Interactive Stacked Bar Chart
            RakeTypeFrequencyBarChart(
              stats = dashboard.byRakeType,
              breakdownMode = breakdownMode,
              selectedCategory = inspectedStat?.category,
              activeFilterCategory = activeCategoryFilter,
              onSelectCategory = { cat -> inspectedCategoryName = cat.name }
            )

            // Legend Row
            ChartLegendRow(breakdownMode = breakdownMode)

            // Interactive Tooltip Detail Panel for Selected Rake Type
            inspectedStat?.let { stat ->
              RakeTypeTooltipCard(
                stat = stat,
                isFiltered = activeCategoryFilter == stat.category,
                onToggleFilter = {
                  onToggleCategoryFilter(
                    if (activeCategoryFilter == stat.category) null else stat.category
                  )
                }
              )
            }

            // Recurrent Maintenance Hotspots Section
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            RecurrentHotspotsSection(
              hotspots = dashboard.recurrentHotspots,
              onSelectHotspot = onSelectHotspot
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DefectAnalyticsKpiStrip(dashboard: DefectFrequencyDashboardData) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    val topType = dashboard.highestFrequencyType
    AnalyticsKpiTile(
      label = "Top Rake Type",
      value = topType?.category?.shortLabel ?: "—",
      subValue = if (topType != null) "${topType.totalCount} (${topType.sharePercent}%)" else "No defects",
      accentColor = RailwayCobalt,
      modifier = Modifier.weight(1.25f)
    )
    AnalyticsKpiTile(
      label = "Open / Shed",
      value = "${dashboard.openDefects}",
      subValue = "${dashboard.criticalDefects} Need Shed",
      accentColor = if (dashboard.criticalDefects > 0 || dashboard.openDefects > 0) SignalCrimson else SignalEmerald,
      modifier = Modifier.weight(0.95f)
    )
    AnalyticsKpiTile(
      label = "Recurrent",
      value = "${dashboard.recurrentHotspots.size}",
      subValue = if (dashboard.recurrentHotspots.size == 1) "Repeat unit" else "Repeat units",
      accentColor = if (dashboard.recurrentHotspots.isNotEmpty()) SafetyAmber else DepotTeal,
      modifier = Modifier.weight(0.95f)
    )
  }
}

@Composable
private fun AnalyticsKpiTile(
  label: String,
  value: String,
  subValue: String,
  accentColor: Color,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = GlassSurfaceBright.copy(alpha = 0.78f),
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
    modifier = modifier
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Text(
        text = label.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = value,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = accentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = subValue,
        style = MaterialTheme.typography.labelSmall,
        fontSize = 11.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun RakeTypeFrequencyBarChart(
  stats: List<RakeTypeDefectStat>,
  breakdownMode: DefectChartBreakdownMode,
  selectedCategory: RakeCategory?,
  activeFilterCategory: RakeCategory?,
  onSelectCategory: (RakeCategory) -> Unit
) {
  val rawMax = remember(stats) { (stats.maxOfOrNull { it.totalCount } ?: 0).coerceAtLeast(1) }
  // Round Y-axis ceiling up to a clean tick multiple so grid lines stay even
  val yAxisMax = remember(rawMax) {
    when {
      rawMax <= 4 -> 4
      rawMax <= 10 -> ((rawMax + 1) / 2) * 2
      else -> (ceil(rawMax / 4.0).toInt() * 4).coerceAtLeast(4)
    }
  }

  val animatedFractions = stats.map { stat ->
    val target = stat.totalCount.toFloat() / yAxisMax.toFloat()
    animateFloatAsState(
      targetValue = target,
      animationSpec = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
      ),
      label = "bar_height_${stat.category.name}"
    ).value
  }

  val textMeasurer = rememberTextMeasurer()
  val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
  val axisTextColor = MaterialTheme.colorScheme.onSurfaceVariant
  val valueTextColor = MaterialTheme.colorScheme.onSurface
  val activeColumnBackdrop = RailwayCobalt.copy(alpha = 0.08f)
  val emptyTrackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
  val tickLabelStyle = MaterialTheme.typography.labelSmall.copy(
    fontSize = 10.sp,
    color = axisTextColor
  )
  val countLabelStyle = MaterialTheme.typography.labelSmall.copy(
    fontSize = 11.sp,
    fontWeight = FontWeight.Bold,
    color = valueTextColor
  )

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = GlassSurfaceBright.copy(alpha = 0.72f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("defect_frequency_bar_chart")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 8.dp, end = 10.dp, top = 12.dp, bottom = 8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      val leftAxisWidthDp = 28.dp
      Canvas(
        modifier = Modifier
          .fillMaxWidth()
          .height(178.dp)
          .pointerInput(stats) {
            detectTapGestures { tapOffset ->
              val leftPx = leftAxisWidthDp.toPx()
              val plotWidth = (size.width - leftPx).coerceAtLeast(1f)
              if (tapOffset.x >= leftPx && stats.isNotEmpty()) {
                val colWidth = plotWidth / stats.size.toFloat()
                val idx = ((tapOffset.x - leftPx) / colWidth).toInt().coerceIn(0, stats.lastIndex)
                onSelectCategory(stats[idx].category)
              }
            }
          }
      ) {
        val leftPx = leftAxisWidthDp.toPx()
        val topPad = 20.dp.toPx()
        val bottomPad = 6.dp.toPx()
        val plotWidth = (size.width - leftPx).coerceAtLeast(1f)
        val plotHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        val baselineY = topPad + plotHeight

        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        val tickValues = listOf(0, yAxisMax / 2, yAxisMax)
        tickValues.forEach { tick ->
          val y = baselineY - (tick.toFloat() / yAxisMax.toFloat()) * plotHeight
          drawLine(
            color = gridLineColor,
            start = Offset(leftPx, y),
            end = Offset(size.width, y),
            strokeWidth = if (tick == 0) 1.5f else 1f,
            pathEffect = if (tick == 0) null else dashEffect
          )
          val measured = textMeasurer.measure(text = "$tick", style = tickLabelStyle)
          drawText(
            textLayoutResult = measured,
            topLeft = Offset(
              x = (leftPx - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f),
              y = (y - measured.size.height / 2f).coerceIn(0f, size.height - measured.size.height)
            )
          )
        }

        if (stats.isNotEmpty()) {
          val colWidth = plotWidth / stats.size.toFloat()
          val barWidth = (colWidth * 0.56f).coerceIn(14.dp.toPx(), 42.dp.toPx())
          val cornerPx = 6.dp.toPx()

          stats.forEachIndexed { index, stat ->
            val colLeft = leftPx + index * colWidth
            val barLeft = colLeft + (colWidth - barWidth) / 2f
            val isSelected = stat.category == selectedCategory

            if (isSelected) {
              drawRoundRect(
                color = activeColumnBackdrop,
                topLeft = Offset(colLeft + 2.dp.toPx(), topPad - 4.dp.toPx()),
                size = Size((colWidth - 4.dp.toPx()).coerceAtLeast(1f), plotHeight + 6.dp.toPx()),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
              )
            }

            // Subtle track slot behind every bar
            drawRoundRect(
              color = emptyTrackColor,
              topLeft = Offset(barLeft, topPad),
              size = Size(barWidth, plotHeight),
              cornerRadius = CornerRadius(cornerPx, cornerPx)
            )

            val totalBarHeight = (animatedFractions[index] * plotHeight).coerceAtLeast(0f)
            if (stat.totalCount > 0 && totalBarHeight > 0.5f) {
              val segments: List<Pair<Int, Color>> = when (breakdownMode) {
                DefectChartBreakdownMode.SEVERITY -> listOf(
                  stat.minorCount to SignalEmerald,
                  stat.majorCount to SignalOrange,
                  stat.criticalCount to SignalCrimson
                )
                DefectChartBreakdownMode.STATUS -> listOf(
                  stat.resolvedCount to SignalEmerald,
                  stat.openCount to SignalCrimson
                )
              }.filter { it.first > 0 }

              var cursorBottomY = baselineY
              segments.forEachIndexed { segIdx, (count, color) ->
                val segHeight = (count.toFloat() / stat.totalCount.toFloat()) * totalBarHeight
                val segTopY = (cursorBottomY - segHeight).coerceAtLeast(topPad)
                val isTopSegment = segIdx == segments.lastIndex
                drawRoundRect(
                  color = color,
                  topLeft = Offset(barLeft, segTopY),
                  size = Size(barWidth, (cursorBottomY - segTopY).coerceAtLeast(1f)),
                  cornerRadius = if (isTopSegment) CornerRadius(cornerPx, cornerPx) else CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
                cursorBottomY = segTopY
              }

              // Crisp numeric frequency label directly above the stacked bar
              val countResult = textMeasurer.measure(
                text = "${stat.totalCount}",
                style = countLabelStyle
              )
              val labelX = barLeft + (barWidth - countResult.size.width) / 2f
              val labelY = (baselineY - totalBarHeight - countResult.size.height - 3.dp.toPx()).coerceAtLeast(0f)
              drawText(
                textLayoutResult = countResult,
                topLeft = Offset(labelX, labelY)
              )
            }
          }
        }
      }

      // Interactive X-axis Category Labels aligned directly under each bar column
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = leftAxisWidthDp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        stats.forEach { stat ->
          val isSelected = stat.category == selectedCategory
          val isFiltered = stat.category == activeFilterCategory
          Box(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(
                when {
                  isFiltered -> RailwayCobalt.copy(alpha = 0.16f)
                  isSelected -> RailwayCobalt.copy(alpha = 0.09f)
                  else -> Color.Transparent
                }
              )
              .clickable { onSelectCategory(stat.category) }
              .padding(horizontal = 2.dp, vertical = 4.dp)
              .testTag("defect_chart_axis_${stat.category.name}"),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = stat.category.shortLabel,
              style = MaterialTheme.typography.labelSmall,
              fontSize = 10.sp,
              lineHeight = 12.sp,
              fontWeight = if (isSelected || isFiltered) FontWeight.Bold else FontWeight.Medium,
              color = if (isSelected || isFiltered) RailwayCobalt else MaterialTheme.colorScheme.onSurfaceVariant,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChartLegendRow(breakdownMode: DefectChartBreakdownMode) {
  val items = when (breakdownMode) {
    DefectChartBreakdownMode.SEVERITY -> listOf(
      "Need Shed Attention" to SignalCrimson,
      "Temp. Attended" to SignalOrange,
      "Attended" to SignalEmerald
    )
    DefectChartBreakdownMode.STATUS -> listOf(
      "Open" to SignalCrimson,
      "Resolved" to SignalEmerald
    )
  }
  FlowRow(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    items.forEach { (label, color) ->
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Box(
          modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(color)
        )
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Medium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }
    Text(
      text = "Tap any bar to inspect",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RakeTypeTooltipCard(
  stat: RakeTypeDefectStat,
  isFiltered: Boolean,
  onToggleFilter: () -> Unit
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = GlassSurfaceBright.copy(alpha = 0.92f),
    border = BorderStroke(1.2.dp, RailwayCobalt.copy(alpha = 0.45f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("defect_analytics_tooltip_card")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stat.category.label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = RailwayCobalt
          )
          val fleetSubtitle = buildString {
            append("${stat.totalCount} total (${stat.sharePercent}% of window)")
            if (stat.fleetCount > 0) {
              val rate = String.format(Locale.US, "%.1f", stat.defectsPerRake)
              append(" · ${stat.fleetCount} rakes ($rate/rake)")
            }
          }
          Text(
            text = fleetSubtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        TextButton(
          onClick = onToggleFilter,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("defect_analytics_filter_by_type_btn")
        ) {
          Icon(
            imageVector = Icons.Filled.FilterAlt,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = stringResource(
              if (isFiltered) R.string.defect_analytics_clear_filter else R.string.defect_analytics_filter_logs
            ),
            fontWeight = FontWeight.Bold
          )
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        GlassPillBadge(
          text = "${stat.openCount} OPEN",
          tintColor = if (stat.openCount > 0) SignalCrimsonContainer.copy(alpha = 0.85f) else GlassSurfaceSoft,
          textColor = if (stat.openCount > 0) SignalCrimsonOnContainer else MaterialTheme.colorScheme.onSurfaceVariant,
          borderColor = if (stat.openCount > 0) SignalCrimson else MaterialTheme.colorScheme.outlineVariant
        )
        GlassPillBadge(
          text = "${stat.resolvedCount} RESOLVED",
          tintColor = SignalEmeraldContainer.copy(alpha = 0.78f),
          textColor = SignalEmeraldOnContainer,
          borderColor = SignalEmerald
        )
        if (stat.criticalCount > 0) {
          GlassPillBadge(
            text = "${stat.criticalCount} NEED SHED",
            tintColor = SignalCrimsonContainer.copy(alpha = 0.90f),
            textColor = SignalCrimsonOnContainer,
            borderColor = SignalCrimson
          )
        }
        if (stat.majorCount > 0) {
          GlassPillBadge(
            text = "${stat.majorCount} TEMP. ATTENDED",
            tintColor = SignalOrangeContainer.copy(alpha = 0.90f),
            textColor = SignalOrangeOnContainer,
            borderColor = SignalOrange
          )
        }
        if (stat.minorCount > 0) {
          GlassPillBadge(
            text = "${stat.minorCount} ATTENDED",
            tintColor = SignalEmeraldContainer.copy(alpha = 0.88f),
            textColor = SignalEmeraldOnContainer,
            borderColor = SignalEmerald
          )
        }
      }

      if (stat.topRakeName != null) {
        val hotspotSummary = buildString {
          append("Most affected rake: ${stat.topRakeName} (${stat.topRakeCount})")
          if (stat.topCoachNumber != null && stat.topCoachCount > 0) {
            append(" · Top coach: ${stat.topCoachNumber} (${stat.topCoachCount})")
          }
        }
        Text(
          text = hotspotSummary,
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.Medium,
          color = MaterialTheme.colorScheme.onSurface
        )
      }
    }
  }
}

@Composable
private fun RecurrentHotspotsSection(
  hotspots: List<RecurrentIssueHotspot>,
  onSelectHotspot: (RecurrentIssueHotspot) -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("defect_recurrent_hotspots_section"),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Icon(
        imageVector = Icons.Filled.WarningAmber,
        contentDescription = null,
        tint = SafetyAmber,
        modifier = Modifier.size(18.dp)
      )
      Text(
        text = stringResource(R.string.defect_analytics_recurrent_title),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold
      )
    }

    if (hotspots.isEmpty()) {
      Text(
        text = stringResource(R.string.defect_analytics_no_recurrent),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    } else {
      hotspots.forEach { hotspot ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = if (hotspot.openCount > 0) {
            SafetyAmberContainer.copy(alpha = 0.42f)
          } else {
            GlassSurfaceSoft
          },
          border = BorderStroke(
            width = 1.dp,
            color = if (hotspot.criticalCount > 0) SignalCrimson.copy(alpha = 0.55f) else SafetyAmber.copy(alpha = 0.50f)
          ),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onSelectHotspot(hotspot) }
            .testTag("defect_hotspot_${hotspot.rakeId}_${hotspot.coachNumber}")
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
              Text(
                text = "${hotspot.rakeName} · Coach ${hotspot.coachNumber}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = "${hotspot.rakeCategory.label} · Latest: ${hotspot.latestDescription}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
              )
            }
            Column(
              horizontalAlignment = Alignment.End,
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              GlassPillBadge(
                text = "${hotspot.totalCount}x",
                tintColor = if (hotspot.criticalCount > 0) SignalCrimsonContainer.copy(alpha = 0.90f) else SafetyAmberContainer.copy(alpha = 0.90f),
                textColor = if (hotspot.criticalCount > 0) SignalCrimsonOnContainer else SafetyAmberOnContainer,
                borderColor = if (hotspot.criticalCount > 0) SignalCrimson else SafetyAmber
              )
              if (hotspot.openCount > 0) {
                Text(
                  text = "${hotspot.openCount} open",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = SignalCrimsonOnContainer
                )
              }
            }
          }
        }
      }
    }
  }
}
