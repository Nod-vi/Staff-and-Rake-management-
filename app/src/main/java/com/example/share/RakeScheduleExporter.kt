package com.example.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.MaintenanceRoad
import com.example.model.RakeCategory
import com.example.model.RakeFormation
import com.example.model.RakeScheduleEngine
import com.example.model.RakeScheduleType
import com.example.model.RoadScheduleEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ScheduleSheetTargetBlock(
  val key: String = "",
  val expression: String,
  val scheduleType: RakeScheduleType,
  val pitNote: String = ""
)

data class ScheduleSheetRakeSection(
  val road: MaintenanceRoad = MaintenanceRoad.ROAD_1,
  val headerTitle: String = "",
  val rakeName: String,
  val categoryLabel: String,
  val coachCount: Int,
  val startEnd: String,
  val finishEnd: String,
  val blocks: List<ScheduleSheetTargetBlock>,
  val remarks: String
) {
  val directionSummary: String
    get() {
      val s = startEnd.trim()
      val f = finishEnd.trim()
      return when {
        s.isNotBlank() && f.isNotBlank() -> "$s ⇄ $f"
        s.isNotBlank() -> s
        f.isNotBlank() -> f
        else -> ""
      }
    }
}

data class RakeScheduleSheetData(
  val date: LocalDate,
  val bannerTitle: String,
  val dateText: String,
  val headingText: String,
  val sections: List<ScheduleSheetRakeSection>,
  val dayRemarks: String
)

object RakeScheduleExporter {

  private val shortSheetDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd/MM/yy", Locale.ENGLISH)

  private val displayDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEEE, dd-MMM-yyyy", Locale.ENGLISH)

  fun formatDashChainExpression(rawExpression: String): String =
    rawExpression
      .replace(" + ", "-")
      .replace("+", "-")
      .replace(Regex("\\s*-\\s*"), "-")
      .trim()

  fun formatHeaderTitle(category: RakeCategory, coachCount: Int): String {
    val catPrefix = when (category) {
      RakeCategory.VANDE_BHARAT -> "VB"
      RakeCategory.MEMU_3PHASE_12CAR -> "3Ph MEMU"
      RakeCategory.MEMU_BHEL -> "BHEL MEMU"
      RakeCategory.EMU_3PHASE_12CAR -> "3Ph EMU"
      RakeCategory.EMU_CONV_9CAR -> "Conv EMU"
      RakeCategory.SPARE_UNIT -> "Spare"
    }
    return "$catPrefix $coachCount Car"
  }

  fun formatPitNoteDisplay(rawNote: String): String {
    val clean = rawNote.trim()
    if (clean.isBlank()) return ""
    return if (clean.startsWith("(") && clean.endsWith(")")) clean else "($clean)"
  }

  fun formatEndTagDisplay(rawEnd: String): String {
    val clean = rawEnd.trim()
    if (clean.isBlank()) return ""
    return if (clean.contains("End", ignoreCase = true)) {
      if (clean.startsWith("(") && clean.endsWith(")")) clean else "($clean)"
    } else {
      "($clean End)"
    }
  }

  fun buildSheetData(
    date: LocalDate,
    roads: Map<MaintenanceRoad, RoadScheduleEntry>,
    allRakes: List<RakeFormation>,
    dayRemarks: String = "",
    unitPitNotes: Map<String, String> = emptyMap()
  ): RakeScheduleSheetData {
    val rakesById = allRakes.associateBy { it.id.trim() }
    val sections = MaintenanceRoad.orderedForDisplay(roads).mapNotNull { road ->
      val entry = roads[road] ?: return@mapNotNull null
      if (entry.rakeId.isBlank()) return@mapNotNull null

      val liveRake = rakesById[entry.rakeId.trim()]
      val rakeName = liveRake?.rakeName?.takeIf { it.isNotBlank() } ?: entry.rakeName
      val category = liveRake?.categoryEnum ?: entry.categoryEnum
      val coachCount = liveRake?.carCount ?: entry.coachCount.toInt()

      val resolvedStartEnd = entry.startEnd.trim().ifBlank { liveRake?.startEnd.orEmpty().trim() }
      val resolvedFinishEnd = entry.finishEnd.trim().ifBlank { liveRake?.finishEnd.orEmpty().trim() }

      val blocks = if (liveRake != null) {
        RakeScheduleEngine.buildTargets(liveRake).map { target ->
          val noteKey = "${road.name}:${target.key}"
          ScheduleSheetTargetBlock(
            key = target.key,
            expression = formatDashChainExpression(target.boardExpression),
            scheduleType = RakeScheduleType.fromRaw(entry.itemSchedules[target.key]),
            pitNote = unitPitNotes[noteKey].orEmpty().trim()
          )
        }
      } else {
        val keys = (entry.itemLabels.keys + entry.itemSchedules.keys).distinct()
        keys.map { key ->
          val expr = entry.itemLabels[key]?.ifBlank { key } ?: key
          val noteKey = "${road.name}:$key"
          ScheduleSheetTargetBlock(
            key = key,
            expression = formatDashChainExpression(expr),
            scheduleType = RakeScheduleType.fromRaw(entry.itemSchedules[key]),
            pitNote = unitPitNotes[noteKey].orEmpty().trim()
          )
        }
      }

      ScheduleSheetRakeSection(
        road = road,
        headerTitle = formatHeaderTitle(category, coachCount),
        rakeName = rakeName.trim(),
        categoryLabel = category.shortLabel,
        coachCount = coachCount,
        startEnd = resolvedStartEnd,
        finishEnd = resolvedFinishEnd,
        blocks = blocks,
        remarks = entry.remarks.trim()
      )
    }

    val shortDate = date.format(shortSheetDateFormatter)
    val bannerTitle = "Tomorrow's Schedules"
    return RakeScheduleSheetData(
      date = date,
      bannerTitle = bannerTitle,
      dateText = shortDate,
      headingText = "$bannerTitle  $shortDate",
      sections = sections,
      dayRemarks = dayRemarks.trim()
    )
  }

  fun buildPlainTextSummary(sheet: RakeScheduleSheetData): String = buildString {
    appendLine("*${sheet.bannerTitle} — ${sheet.date.format(displayDateFormatter)}*")
    appendLine()
    if (sheet.sections.isEmpty()) {
      appendLine("No rakes scheduled.")
    } else {
      sheet.sections.forEach { sec ->
        val dirSuffix = sec.directionSummary.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        appendLine("*${sec.headerTitle}* · ${sec.rakeName}$dirSuffix")
        sec.blocks.forEach { block ->
          val pitSuffix = formatPitNoteDisplay(block.pitNote).takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
          appendLine("  • ${block.expression}  ⇒  ${block.scheduleType.shareSheetLabel}$pitSuffix")
        }
        if (sec.remarks.isNotBlank()) {
          appendLine("  Note: ${sec.remarks}")
        }
        appendLine()
      }
    }
    if (sheet.dayRemarks.isNotBlank()) {
      appendLine("Remarks: ${sheet.dayRemarks}")
    }
  }.trimEnd()

  private data class LaidOutUnitBlock(
    val block: ScheduleSheetTargetBlock,
    val width: Float,
    val showLeftEnd: Boolean,
    val showRightEnd: Boolean
  )

  private data class LaidOutChainRow(
    val items: List<LaidOutUnitBlock>,
    val rowWidth: Float,
    val hasTrailingDash: Boolean,
    val rowHeight: Float
  )

  private data class LaidOutPaperSection(
    val section: ScheduleSheetRakeSection,
    val rows: List<LaidOutChainRow>,
    val totalHeight: Float
  )

  private fun resolveHandwrittenTypeface(context: Context?): Typeface {
    if (context != null) {
      val font = runCatching { ResourcesCompat.getFont(context, R.font.patrick_hand) }.getOrNull()
      if (font != null) return font
    }
    return Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
  }

  fun renderSheetBitmap(sheet: RakeScheduleSheetData, context: Context? = null): Bitmap {
    val width = 1280
    val marginX = 58f
    val topMargin = 48f
    val bottomMargin = 54f
    val contentW = width - marginX * 2f

    val handwrittenTypeface = resolveHandwrittenTypeface(context)

    // Colors matching Reference Image 2 (Duties: royal ballpoint blue ink on clean paper + red title double underline)
    val paperColor = Color.parseColor("#FAFBFD")
    val blueInk = Color.parseColor("#133090")
    val subtleBlueInk = Color.parseColor("#2A49A8")
    val redUnderline = Color.parseColor("#C62828")

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = blueInk
      textSize = 52f
      typeface = handwrittenTypeface
      textAlign = Paint.Align.CENTER
    }
    val redLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = redUnderline
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
      strokeWidth = 3.2f
    }
    val rakeHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = blueInk
      textSize = 38f
      typeface = handwrittenTypeface
      textAlign = Paint.Align.LEFT
    }
    val rakeHeaderSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = subtleBlueInk
      textSize = 27f
      typeface = handwrittenTypeface
      textAlign = Paint.Align.LEFT
    }
    val headerUnderlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = blueInk
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
      strokeWidth = 2.6f
    }
    val coachPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = blueInk
      textSize = 31f
      typeface = handwrittenTypeface
      textAlign = Paint.Align.CENTER
    }
    val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = blueInk
      textSize = 31f
      typeface = handwrittenTypeface
      textAlign = Paint.Align.CENTER
    }
    val bracketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = blueInk
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
      strokeJoin = Paint.Join.ROUND
      strokeWidth = 2.6f
    }
    val schedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = blueInk
      textSize = 30f
      typeface = handwrittenTypeface
      textAlign = Paint.Align.CENTER
    }
    val pitNotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = blueInk
      textSize = 26f
      typeface = handwrittenTypeface
      textAlign = Paint.Align.CENTER
    }
    val endLeftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = blueInk
      textSize = 26f
      typeface = handwrittenTypeface
      textAlign = Paint.Align.LEFT
    }
    val endRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = blueInk
      textSize = 26f
      typeface = handwrittenTypeface
      textAlign = Paint.Align.RIGHT
    }
    val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = subtleBlueInk
      textSize = 26f
      typeface = handwrittenTypeface
      textAlign = Paint.Align.LEFT
    }
    val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = subtleBlueInk
      textSize = 34f
      typeface = handwrittenTypeface
      textAlign = Paint.Align.CENTER
    }

    val dashGapW = 14f
    val headerBlockH = 54f
    val sectionGap = 38f
    val topHeadingBlockH = 92f
    val remarksRowH = 38f

    val laidOutSections = sheet.sections.map { section ->
      val leftEndText = formatEndTagDisplay(section.startEnd)
      val rightEndText = formatEndTagDisplay(section.finishEnd)
      val totalBlocks = section.blocks.size

      val measuredBlocks = section.blocks.mapIndexed { idx, block ->
        val exprW = coachPaint.measureText(block.expression)
        val schedW = schedPaint.measureText(block.scheduleType.shareSheetLabel)
        val pitText = formatPitNoteDisplay(block.pitNote)
        val pitW = if (pitText.isNotBlank()) pitNotePaint.measureText(pitText) else 0f
        val endMinW = when {
          idx == 0 && leftEndText.isNotBlank() -> endLeftPaint.measureText(leftEndText) + 10f
          idx == totalBlocks - 1 && rightEndText.isNotBlank() -> endRightPaint.measureText(rightEndText) + 10f
          else -> 0f
        }
        val minBlockW = if (block.expression.length <= 9) 92f else 124f
        val blockW = maxOf(exprW + 18f, schedW + 18f, pitW + 14f, endMinW, minBlockW)
          .coerceAtMost(contentW - 24f)
        Triple(idx, block, blockW)
      }

      // Pack blocks into horizontal lines breaking strictly at unit boundaries (matching Reference Image 1)
      val rawRows = mutableListOf<List<Triple<Int, ScheduleSheetTargetBlock, Float>>>()
      var currentRow = mutableListOf<Triple<Int, ScheduleSheetTargetBlock, Float>>()
      var currentW = 0f

      measuredBlocks.forEach { item ->
        val w = item.third
        val addW = if (currentRow.isEmpty()) w else dashGapW + w
        if (currentRow.isNotEmpty() && currentW + addW > contentW - 24f) {
          rawRows.add(currentRow)
          currentRow = mutableListOf(item)
          currentW = w
        } else {
          currentRow.add(item)
          currentW += addW
        }
      }
      if (currentRow.isNotEmpty()) {
        rawRows.add(currentRow)
      }

      val laidOutRows = rawRows.mapIndexed { rowIdx, rowItems ->
        val hasTrailingDash = rowIdx < rawRows.lastIndex
        val itemsWidth = rowItems.sumOf { it.third.toDouble() }.toFloat() +
          ((rowItems.size - 1).coerceAtLeast(0) * dashGapW)
        val rowW = itemsWidth + if (hasTrailingDash) dashGapW else 0f
        val hasPitNoteInRow = rowItems.any { it.second.pitNote.isNotBlank() }
        val hasEndInRow = rowItems.any { (idx, _, _) ->
          (idx == 0 && leftEndText.isNotBlank()) ||
            (idx == totalBlocks - 1 && rightEndText.isNotBlank())
        }
        // Row geometry: numbers + bracket + schedule + optional pit note + optional end label
        val rowH = 114f +
          (if (hasPitNoteInRow) 34f else 0f) +
          (if (hasEndInRow) 34f else 0f) +
          14f

        LaidOutChainRow(
          items = rowItems.map { (idx, blk, w) ->
            LaidOutUnitBlock(
              block = blk,
              width = w,
              showLeftEnd = idx == 0 && leftEndText.isNotBlank(),
              showRightEnd = idx == totalBlocks - 1 && rightEndText.isNotBlank()
            )
          },
          rowWidth = rowW,
          hasTrailingDash = hasTrailingDash,
          rowHeight = rowH
        )
      }

      val bodyH = if (laidOutRows.isEmpty()) 88f else laidOutRows.sumOf { it.rowHeight.toDouble() }.toFloat()
      val remH = if (section.remarks.isNotBlank()) remarksRowH else 0f
      LaidOutPaperSection(
        section = section,
        rows = laidOutRows,
        totalHeight = headerBlockH + bodyH + remH
      )
    }

    val emptyStateH = 120f
    val sectionsH = if (laidOutSections.isEmpty()) {
      emptyStateH
    } else {
      laidOutSections.sumOf { it.totalHeight.toDouble() }.toFloat() +
        ((laidOutSections.size - 1).coerceAtLeast(0) * sectionGap)
    }
    val dayRemarksH = if (sheet.dayRemarks.isNotBlank()) 24f + remarksRowH else 0f

    val totalHeight = (
      topMargin +
        topHeadingBlockH +
        sectionsH +
        dayRemarksH +
        bottomMargin
      ).toInt().coerceAtLeast(420)

    val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(paperColor)

    var y = topMargin

    // 1. TOP Heading ("Tomorrow's Schedules  02/12/26") + Crimson-Red Double Underline (Reference Image 2)
    val headingCenterX = width / 2f
    val headingBaseline = y + 48f
    canvas.drawText(sheet.headingText, headingCenterX, headingBaseline, titlePaint)
    val headingHalfW = (titlePaint.measureText(sheet.headingText) / 2f) + 20f
    val redLine1Y = headingBaseline + 11f
    val redLine2Y = headingBaseline + 18f
    canvas.drawLine(headingCenterX - headingHalfW, redLine1Y, headingCenterX + headingHalfW, redLine1Y, redLinePaint)
    canvas.drawLine(headingCenterX - headingHalfW, redLine2Y, headingCenterX + headingHalfW, redLine2Y, redLinePaint)
    y += topHeadingBlockH

    // 2. Scheduled Rake Sections (NO Road 1 / Road 2 / Road 3 labels)
    if (laidOutSections.isEmpty()) {
      canvas.drawText(
        "No rakes scheduled for ${sheet.dateText}",
        headingCenterX,
        y + 56f,
        emptyPaint
      )
      y += emptyStateH
    } else {
      laidOutSections.forEachIndexed { secIdx, laidSection ->
        val sec = laidSection.section
        val leftEndText = formatEndTagDisplay(sec.startEnd)
        val rightEndText = formatEndTagDisplay(sec.finishEnd)

        // Underlined Header on Left (e.g. "VB 20 Car", "3Ph MEMU 12 Car")
        val hdrBaseline = y + 36f
        canvas.drawText(sec.headerTitle, marginX, hdrBaseline, rakeHeaderPaint)
        val hdrW = rakeHeaderPaint.measureText(sec.headerTitle)
        canvas.drawLine(marginX - 2f, hdrBaseline + 7f, marginX + hdrW + 6f, hdrBaseline + 7f, headerUnderlinePaint)

        // Show rake name subtly beside header only when no individual coach numbers were recorded
        if (sec.blocks.isEmpty() && sec.rakeName.isNotBlank()) {
          canvas.drawText("(${sec.rakeName})", marginX + hdrW + 18f, hdrBaseline - 2f, rakeHeaderSubPaint)
        }
        y += headerBlockH

        if (laidSection.rows.isEmpty()) {
          canvas.drawText(
            "${sec.rakeName} — No schedule assigned",
            marginX + 16f,
            y + 42f,
            notePaint
          )
          y += 88f
        } else {
          laidSection.rows.forEach { row ->
            var cursorX = marginX
            val coachBaseline = y + 32f
            val bracketTopY = y + 40f
            val bracketBarY = y + 51f
            val schedBaseline = y + 84f

            row.items.forEachIndexed { itemIdx, unit ->
              val centerX = cursorX + unit.width / 2f

              // Fit coach chain nicely inside allocated unit width
              val fittedCoachPaint = Paint(coachPaint).apply {
                val measured = measureText(unit.block.expression)
                if (measured > unit.width - 6f && measured > 0f) {
                  textSize = (textSize * ((unit.width - 6f) / measured)).coerceAtLeast(21f)
                }
              }
              canvas.drawText(unit.block.expression, centerX, coachBaseline, fittedCoachPaint)

              // Handwritten U-bracket under unit's coach numbers (|_______|)
              val bLeft = cursorX + 5f
              val bRight = cursorX + unit.width - 5f
              canvas.drawLine(bLeft, bracketTopY, bLeft, bracketBarY, bracketPaint)
              canvas.drawLine(bLeft, bracketBarY, bRight, bracketBarY, bracketPaint)
              canvas.drawLine(bRight, bracketBarY, bRight, bracketTopY, bracketPaint)

              // Schedule label centered below bracket
              val schedLabel = unit.block.scheduleType.shareSheetLabel
              val fittedSchedPaint = Paint(schedPaint).apply {
                val measured = measureText(schedLabel)
                if (measured > unit.width - 6f && measured > 0f) {
                  textSize = (textSize * ((unit.width - 6f) / measured)).coerceAtLeast(20f)
                }
              }
              canvas.drawText(schedLabel, centerX, schedBaseline, fittedSchedPaint)

              // Optional pit note centered below schedule label (e.g. "(2nd Half in pit)")
              var nextBaselineY = schedBaseline + 34f
              val pitDisplay = formatPitNoteDisplay(unit.block.pitNote)
              if (pitDisplay.isNotBlank()) {
                val fittedPitPaint = Paint(pitNotePaint).apply {
                  val measured = measureText(pitDisplay)
                  if (measured > unit.width - 4f && measured > 0f) {
                    textSize = (textSize * ((unit.width - 4f) / measured)).coerceAtLeast(18f)
                  }
                }
                canvas.drawText(pitDisplay, centerX, nextBaselineY, fittedPitPaint)
                nextBaselineY += 32f
              }

              // Left & Right End tags tucked beneath first & last unit (Reference Image 1)
              if (unit.showLeftEnd) {
                canvas.drawText(leftEndText, bLeft, nextBaselineY, endLeftPaint)
              }
              if (unit.showRightEnd) {
                canvas.drawText(rightEndText, bRight, nextBaselineY, endRightPaint)
              }

              cursorX += unit.width
              if (itemIdx < row.items.lastIndex) {
                canvas.drawText("-", cursorX + dashGapW / 2f, coachBaseline, dashPaint)
                cursorX += dashGapW
              }
            }

            if (row.hasTrailingDash) {
              canvas.drawText("-", cursorX + dashGapW / 2f, coachBaseline, dashPaint)
            }

            y += row.rowHeight
          }
        }

        if (sec.remarks.isNotBlank()) {
          val noteLine = "Note: ${sec.remarks}".let {
            if (it.length > 84) it.take(81) + "..." else it
          }
          canvas.drawText(noteLine, marginX + 6f, y + 24f, notePaint)
          y += remarksRowH
        }

        if (secIdx < laidOutSections.lastIndex) {
          y += sectionGap
        }
      }
    }

    if (sheet.dayRemarks.isNotBlank()) {
      y += 24f
      val footerText = "Remarks: ${sheet.dayRemarks}".let {
        if (it.length > 86) it.take(83) + "..." else it
      }
      canvas.drawText(footerText, marginX, y + 26f, notePaint)
    }

    return bitmap
  }

  suspend fun createPngFile(context: Context, sheet: RakeScheduleSheetData): File = withContext(Dispatchers.IO) {
    val bitmap = renderSheetBitmap(sheet, context)
    val dir = File(context.cacheDir, "shared_duties").apply { mkdirs() }
    val outFile = File(dir, "PPIO_Tomorrows_Schedules_${sheet.date}.png")
    FileOutputStream(outFile).use { fos ->
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
    }
    bitmap.recycle()
    outFile
  }

  fun getShareUri(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

  fun launchImageShare(
    context: Context,
    imageUri: Uri,
    captionText: String,
    chooserTitle: String
  ) {
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "image/png"
      putExtra(Intent.EXTRA_STREAM, imageUri)
      putExtra(Intent.EXTRA_TEXT, captionText)
      clipData = ClipData.newRawUri("Tomorrow's Schedules Sheet", imageUri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
  }
}
