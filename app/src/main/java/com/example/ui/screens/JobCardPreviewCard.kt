package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.JobCardCoachCell
import com.example.model.JobCardEngine
import com.example.model.JobCardRepairLine
import com.example.model.JobCardSlipData
import com.example.ui.theme.NavyInk
import com.example.ui.theme.RailwayCobalt

/**
 * Live reference-style visual preview of a single South Central Railway / EMU Car Shed / MLY Job-Card slip.
 * Printed template labels render in crisp black serif typography while schedule-driven entries render
 * in contrasting blue pen-ink styling so users immediately distinguish printed vs filled text.
 */
@Composable
fun JobCardSlipPreviewCard(
  slip: JobCardSlipData,
  slipBadge: String,
  modifier: Modifier = Modifier
) {
  val paperWhite = Color.White
  val printedInk = NavyInk
  val handFillInk = RailwayCobalt
  val scrollState = rememberScrollState()

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Text(
        text = slipBadge,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = "Swipe horizontally to inspect full width",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
        .background(paperWhite)
        .horizontalScroll(scrollState)
        .padding(12.dp)
    ) {
      Column(
        modifier = Modifier.width(740.dp)
      ) {
        // Printed Header Title
        Text(
          text = JobCardEngine.HEADER_TITLE,
          fontFamily = FontFamily.Serif,
          fontWeight = FontWeight.Bold,
          fontSize = 13.sp,
          color = printedInk,
          textAlign = TextAlign.Center,
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
        )

        // Outer printed card rectangle
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .border(1.2.dp, printedInk)
        ) {
          // 1. Top Metadata + 16-column Coach & Schedule Strip
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .height(IntrinsicSize.Min)
          ) {
            // Left metadata block (38%)
            Column(
              modifier = Modifier
                .weight(0.38f)
                .padding(horizontal = 6.dp, vertical = 4.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(modifier = Modifier.weight(0.45f), verticalAlignment = Alignment.CenterVertically) {
                  Text(
                    text = "Date: ",
                    fontFamily = FontFamily.Serif,
                    fontSize = 10.sp,
                    color = printedInk
                  )
                  Text(
                    text = slip.dateDisplay,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    fontSize = 10.5.sp,
                    color = handFillInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                Row(modifier = Modifier.weight(0.55f), verticalAlignment = Alignment.CenterVertically) {
                  Text(
                    text = "Rake no: ",
                    fontFamily = FontFamily.Serif,
                    fontSize = 10.sp,
                    color = printedInk
                  )
                  Text(
                    text = slip.rakeNumberDisplay,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    fontSize = 10.5.sp,
                    color = handFillInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }

              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = "Section: ",
                  fontFamily = FontFamily.Serif,
                  fontSize = 10.sp,
                  color = printedInk
                )
                Text(
                  text = slip.sectionName,
                  fontWeight = FontWeight.Bold,
                  fontStyle = FontStyle.Italic,
                  fontSize = 10.5.sp,
                  color = handFillInk,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(
                  modifier = Modifier.weight(1f),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = "Issued time: ",
                    fontFamily = FontFamily.Serif,
                    fontSize = 10.sp,
                    color = printedInk,
                    maxLines = 1,
                    softWrap = false
                  )
                  Text(
                    text = slip.issuedTime,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    fontSize = 10.sp,
                    color = handFillInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                Text(
                  text = "Type of schedule:-",
                  fontFamily = FontFamily.Serif,
                  fontSize = 10.sp,
                  color = printedInk,
                  maxLines = 1,
                  softWrap = false
                )
              }
            }

            VerticalDivider(thickness = 1.dp, color = printedInk)

            // Right Coach + Unit-Grouped Schedule Grid (62%)
            val cells = slip.coachCells.ifEmpty {
              List(JobCardEngine.DEFAULT_GRID_COLUMNS) { idx ->
                JobCardCoachCell(idx + 1, "", "", null)
              }
            }
            val spans = slip.scheduleSpans.ifEmpty {
              cells.mapIndexed { idx, cell ->
                com.example.model.JobCardScheduleSpan(
                  startCol = idx,
                  colSpan = 1,
                  scheduleCode = cell.scheduleCode,
                  isUnitGroup = false
                )
              }
            }
            Column(
              modifier = Modifier
                .weight(0.62f)
                .fillMaxHeight()
            ) {
              // Coach numbers row (grouped visually by unit boundary)
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .weight(0.54f)
              ) {
                cells.forEachIndexed { idx, cell ->
                  if (idx > 0) {
                    val prev = cells[idx - 1]
                    val isUnitBoundary = (cell.unitIndex != prev.unitIndex) &&
                      (cell.unitIndex != null || prev.unitIndex != null)
                    VerticalDivider(
                      thickness = if (isUnitBoundary) 1.5.dp else 0.75.dp,
                      color = printedInk
                    )
                  }
                  Box(
                    modifier = Modifier
                      .weight(1f)
                      .fillMaxHeight()
                      .padding(horizontal = 1.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                  ) {
                    Text(
                      text = cell.coachNumberDisplay,
                      fontSize = if (cell.coachNumberDisplay.length >= 5) 6.5.sp else 7.5.sp,
                      fontWeight = FontWeight.Bold,
                      color = handFillInk,
                      maxLines = 1,
                      softWrap = false,
                      overflow = TextOverflow.Clip,
                      textAlign = TextAlign.Center
                    )
                  }
                }
              }

              HorizontalDivider(thickness = 0.75.dp, color = printedInk)

              // Schedule code row (merged per basic unit except Conventional EMU)
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .weight(0.46f)
              ) {
                spans.forEachIndexed { idx, span ->
                  if (idx > 0) {
                    val prevSpan = spans[idx - 1]
                    val isBoldBoundary = span.isUnitGroup || prevSpan.isUnitGroup
                    VerticalDivider(
                      thickness = if (isBoldBoundary) 1.5.dp else 0.75.dp,
                      color = printedInk
                    )
                  }
                  Box(
                    modifier = Modifier
                      .weight(span.colSpan.coerceAtLeast(1).toFloat())
                      .fillMaxHeight()
                      .padding(horizontal = 2.dp),
                    contentAlignment = Alignment.Center
                  ) {
                    Text(
                      text = span.scheduleCode,
                      fontSize = 8.5.sp,
                      fontWeight = FontWeight.Bold,
                      fontStyle = FontStyle.Italic,
                      color = handFillInk,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      textAlign = TextAlign.Center
                    )
                  }
                }
              }
            }
          }

          HorizontalDivider(thickness = 1.dp, color = printedInk)

          // 2. Main Repairs Table Header
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .height(IntrinsicSize.Min)
          ) {
            TableHeaderCell("Sl no.", printedInk, Modifier.weight(0.06f))
            VerticalDivider(thickness = 0.75.dp, color = printedInk)
            TableHeaderCell("Coach no", printedInk, Modifier.weight(0.14f))
            VerticalDivider(thickness = 0.75.dp, color = printedInk)
            TableHeaderCell("Repairs", printedInk, Modifier.weight(0.48f))
            VerticalDivider(thickness = 0.75.dp, color = printedInk)
            TableHeaderCell("Attention paid", printedInk, Modifier.weight(0.32f))
          }

          HorizontalDivider(thickness = 1.dp, color = printedInk)

          // 3. Main Repairs Table Body
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 112.dp)
              .height(IntrinsicSize.Min)
          ) {
            // Sl no. column
            Column(
              modifier = Modifier
                .weight(0.06f)
                .fillMaxHeight()
                .padding(vertical = 6.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              slip.repairLines.forEach { line ->
                Text(
                  text = line.slNo,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  fontStyle = FontStyle.Italic,
                  color = handFillInk
                )
              }
            }

            VerticalDivider(thickness = 0.75.dp, color = printedInk)

            // Coach no column
            Column(
              modifier = Modifier
                .weight(0.14f)
                .fillMaxHeight()
                .padding(horizontal = 4.dp, vertical = 6.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              slip.repairLines.forEach { line ->
                PreviewCoachCell(line = line, inkColor = handFillInk)
              }
            }

            VerticalDivider(thickness = 0.75.dp, color = printedInk)

            // Repairs column
            Column(
              modifier = Modifier
                .weight(0.48f)
                .fillMaxHeight()
                .padding(horizontal = 8.dp, vertical = 6.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              slip.repairLines.forEach { line ->
                Text(
                  text = line.repairText,
                  fontSize = 10.5.sp,
                  fontWeight = FontWeight.Bold,
                  fontStyle = FontStyle.Italic,
                  color = handFillInk,
                  lineHeight = 14.sp
                )
              }
            }

            VerticalDivider(thickness = 0.75.dp, color = printedInk)

            // Attention paid column
            Column(
              modifier = Modifier
                .weight(0.32f)
                .fillMaxHeight()
                .padding(horizontal = 8.dp, vertical = 6.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              slip.repairLines.forEach { line ->
                Text(
                  text = line.attentionPaid,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.SemiBold,
                  fontStyle = FontStyle.Italic,
                  color = handFillInk,
                  lineHeight = 14.sp
                )
              }
            }
          }

          HorizontalDivider(thickness = 1.dp, color = printedInk)

          // 4. Bottom Signature Footer
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = if (slip.issuedByName.isNotBlank()) {
                "Issued sign of in charge (${slip.issuedByName})"
              } else {
                "Issued sign of in charge"
              },
              fontFamily = FontFamily.Serif,
              fontSize = 9.5.sp,
              color = printedInk
            )
            Text(
              text = "Attended sign of supervisor",
              fontFamily = FontFamily.Serif,
              fontSize = 9.5.sp,
              color = printedInk
            )
            Text(
              text = "Verified sign of PPO shift in-charge",
              fontFamily = FontFamily.Serif,
              fontSize = 9.5.sp,
              color = printedInk
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TableHeaderCell(
  text: String,
  textColor: Color,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier.padding(vertical = 3.dp, horizontal = 4.dp),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = text,
      fontFamily = FontFamily.Serif,
      fontSize = 10.sp,
      color = textColor,
      textAlign = TextAlign.Center,
      maxLines = 1
    )
  }
}

@Composable
private fun PreviewCoachCell(
  line: JobCardRepairLine,
  inkColor: Color
) {
  val coaches = line.coachNumbers.filter { it.isNotBlank() }
  if (coaches.isEmpty()) {
    Spacer(modifier = Modifier.height(14.dp))
    return
  }
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(3.dp)
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      coaches.forEach { num ->
        Text(
          text = num,
          fontSize = 9.5.sp,
          fontWeight = FontWeight.Bold,
          fontStyle = FontStyle.Italic,
          color = inkColor,
          lineHeight = 12.sp
        )
      }
    }
    if (coaches.size >= 2) {
      Text(
        text = "}",
        fontSize = 18.sp,
        fontWeight = FontWeight.Light,
        color = inkColor
      )
    }
  }
}
