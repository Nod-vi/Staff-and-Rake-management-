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
import com.example.model.RakeCategory
import com.example.model.RakeFormation
import com.example.model.RakePositionEngine
import com.example.model.RakePositionSession
import com.example.model.RakePositionTag
import com.example.model.ShiftSlotAssignment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class RakeSheetValueTone {
  THREE_PHASE_GREEN,
  CONVENTIONAL_DARK,
  CANCELLED_CRIMSON,
  CUSTOM_DARK
}

data class RakePositionSheetRow(
  val tag: RakePositionTag,
  val linkLabel: String,
  val trainNumber: String,
  val rakeDisplayLines: List<String>,
  val tone: RakeSheetValueTone,
  val tmrNumber: String
)

data class RakePositionSheetData(
  val date: LocalDate,
  val session: RakePositionSession,
  val bannerTitle: String,
  val dateText: String,
  val dutyText: String,
  val onDutyStaffLines: List<String>,
  val emuRows: List<RakePositionSheetRow>,
  val memuRows: List<RakePositionSheetRow>,
  val remarks: String
)

object RakePositionExporter {

  private val sheetDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.ENGLISH)

  fun buildSheetData(
    date: LocalDate,
    session: RakePositionSession,
    positions: Map<String, String>,
    positionLabels: Map<String, String>,
    trainNumbers: Map<String, String>,
    tmrNumbers: Map<String, String>,
    allRakes: List<RakeFormation>,
    assignments: List<ShiftSlotAssignment>,
    customStaffLines: List<String>? = null,
    remarks: String = "",
    includeKzjRakes: Boolean = false
  ): RakePositionSheetData {
    val rakesById = allRakes.associateBy { it.id.trim() }
    val staffLines = customStaffLines
      ?.map { it.trim() }
      ?.filter { it.isNotBlank() }
      ?.takeIf { it.isNotEmpty() }
      ?: RakePositionEngine.resolveOnDutyStaffLines(date, session, assignments)

    fun buildRow(tag: RakePositionTag): RakePositionSheetRow {
      val rawId = positions[tag.name]?.trim().orEmpty()
      val isCancelled = RakePositionEngine.isCancelledSelection(rawId)
      val isCustom = RakePositionEngine.isCustomTextSelection(rawId)
      val rake = rakesById[rawId]
      val rawLabel = RakePositionEngine.resolveDisplayLabel(
        tag = tag,
        positions = positions,
        positionLabels = positionLabels,
        rakesById = rakesById
      )
      val formattedRake = RakePositionEngine.formatSheetRakeNumber(
        rawDisplay = rawLabel,
        isCustomText = isCustom
      )
      val tone = when {
        isCancelled -> RakeSheetValueTone.CANCELLED_CRIMSON
        isCustom -> RakeSheetValueTone.CUSTOM_DARK
        rake?.categoryEnum == RakeCategory.EMU_3PHASE_12CAR ||
          rake?.categoryEnum == RakeCategory.MEMU_3PHASE_12CAR -> RakeSheetValueTone.THREE_PHASE_GREEN
        else -> RakeSheetValueTone.CONVENTIONAL_DARK
      }
      val effectiveTrainNo = if (tag.group == RakePositionTag.R1.group) {
        RakePositionEngine.effectiveTrainNumber(tag, session, trainNumbers)
      } else {
        trainNumbers[tag.name]?.trim().orEmpty()
      }
      val linkText = if (tag.group == RakePositionTag.R1.group || effectiveTrainNo.isBlank()) {
        tag.sheetLinkLabel
      } else {
        effectiveTrainNo
      }
      val lines = wrapSheetRakeLines(formattedRake, isMemu = tag.group != RakePositionTag.R1.group)
      return RakePositionSheetRow(
        tag = tag,
        linkLabel = linkText,
        trainNumber = effectiveTrainNo,
        rakeDisplayLines = lines,
        tone = tone,
        tmrNumber = tmrNumbers[tag.name]?.trim().orEmpty()
      )
    }

    val emuRows = RakePositionTag.emuTags.map { buildRow(it) }
    val memuRows = if (session == RakePositionSession.MORNING) {
      RakePositionTag.memuTagsForShare(includeKzjRakes).map { buildRow(it) }
    } else {
      emptyList()
    }

    return RakePositionSheetData(
      date = date,
      session = session,
      bannerTitle = "${session.label.uppercase(Locale.ENGLISH)} RAKE POSITION",
      dateText = "DATE:--${date.format(sheetDateFormatter)}",
      dutyText = "DUTY:--${RakePositionEngine.dutyHoursLabel(session)}",
      onDutyStaffLines = staffLines,
      emuRows = emuRows,
      memuRows = memuRows,
      remarks = remarks.trim()
    )
  }

  private fun wrapSheetRakeLines(text: String, isMemu: Boolean): List<String> {
    if (text.isBlank()) return emptyList()
    val maxCharsPerLine = if (isMemu) 17 else 18
    if (text.length <= maxCharsPerLine) return listOf(text)

    if (text.contains("--")) {
      val parts = text.split("--").filter { it.isNotBlank() }
      if (parts.size >= 2) {
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        parts.forEachIndexed { idx, part ->
          val withSep = if (idx < parts.lastIndex) "$part--" else part
          if (current.isNotEmpty() && current.length + withSep.length > maxCharsPerLine) {
            lines.add(current.toString())
            current = StringBuilder(withSep)
          } else {
            current.append(withSep)
          }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        if (lines.isNotEmpty()) return lines
      }
    }

    val words = text.split(" ")
    if (words.size > 1) {
      val lines = mutableListOf<String>()
      var current = StringBuilder()
      words.forEach { word ->
        val sep = if (current.isEmpty()) "" else " "
        if (current.isNotEmpty() && current.length + sep.length + word.length > maxCharsPerLine) {
          lines.add(current.toString())
          current = StringBuilder(word)
        } else {
          current.append(sep).append(word)
        }
      }
      if (current.isNotEmpty()) lines.add(current.toString())
      if (lines.isNotEmpty()) return lines
    }

    return text.chunked(maxCharsPerLine)
  }

  fun renderSheetBitmap(sheet: RakePositionSheetData): Bitmap {
    val width = 1080
    val margin = 28f
    val contentW = width - margin * 2f
    val bannerH = 58f
    val lineH = 30f
    val staffLinesToDraw = if (sheet.onDutyStaffLines.isEmpty()) {
      listOf("UNASSIGNED")
    } else {
      sheet.onDutyStaffLines
    }
    val subHeaderH = maxOf(88f, 36f + staffLinesToDraw.size * 30f + 16f)
    val tableHeaderH = 98f
    val spacerRowH = 32f
    val memuHeaderH = 74f

    fun rowHeight(row: RakePositionSheetRow): Float =
      if (row.rakeDisplayLines.size >= 2) 72f else 48f

    val remarksH = if (sheet.remarks.isNotBlank()) 64f else 0f

    val memuSectionH = if (sheet.memuRows.isNotEmpty()) {
      spacerRowH + memuHeaderH + sheet.memuRows.sumOf { rowHeight(it).toDouble() }.toFloat()
    } else {
      0f
    }

    val totalHeight = (
      margin +
        bannerH +
        subHeaderH +
        tableHeaderH +
        sheet.emuRows.sumOf { rowHeight(it).toDouble() }.toFloat() +
        memuSectionH +
        remarksH +
        margin
      ).toInt().coerceAtLeast(400)

    val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)

    val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0094D8") }
    val subHeaderBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBEBFA") }
    val evenRowBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#BBE7FA") }
    val whiteBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    val remarksBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F5F9") }

    val gridLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#73C2E6")
      style = Paint.Style.STROKE
      strokeWidth = 1.6f
    }
    val outerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#3BA5D8")
      style = Paint.Style.STROKE
      strokeWidth = 2.4f
    }

    val bannerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#0B192C")
      textSize = 31f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val subMetaLeftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#0B192C")
      textSize = 23f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.LEFT
    }
    val subStaffPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#0B192C")
      textSize = 22f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val colHdrLeftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#0B192C")
      textSize = 22f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.LEFT
    }
    val colHdrCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#0B192C")
      textSize = 24f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val linkCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#0B192C")
      textSize = 23f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.LEFT
    }
    val trainCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#0B192C")
      textSize = 22f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
      textAlign = Paint.Align.LEFT
    }
    val rakeDarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#0B192C")
      textSize = 23f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val rakeGreenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#00994D")
      textSize = 23f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val rakeCrimsonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#DC2626")
      textSize = 23f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val tmrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#0B192C")
      textSize = 22f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
      textAlign = Paint.Align.LEFT
    }
    val remarksTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#1E293B")
      textSize = 20f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
      textAlign = Paint.Align.LEFT
    }

    fun textBaseline(top: Float, h: Float, p: Paint): Float {
      val fm = p.fontMetrics
      return top + (h - (fm.descent - fm.ascent)) / 2f - fm.ascent
    }

    fun drawMultilineInBox(
      lines: List<String>,
      centerX: Float,
      top: Float,
      h: Float,
      p: Paint
    ) {
      if (lines.isEmpty()) return
      val step = 28f
      val totalBlockH = (lines.size - 1) * step + (p.fontMetrics.descent - p.fontMetrics.ascent)
      var baselineY = top + (h - totalBlockH) / 2f - p.fontMetrics.ascent
      lines.forEach { line ->
        canvas.drawText(line, centerX, baselineY, p)
        baselineY += step
      }
    }

    val left = margin
    val right = width - margin
    val midX = left + contentW * 0.50f

    // EMU 4-column boundaries
    val col1Right = left + contentW * 0.145f
    val col2Right = col1Right + contentW * 0.195f
    val col3Right = col2Right + contentW * 0.405f
    // MEMU merged left column boundary (~34% matches col2Right)
    val memuLeftRight = col2Right

    var y = margin
    val tableTop = y

    // 1. Top Banner
    canvas.drawRect(left, y, right, y + bannerH, bannerPaint)
    canvas.drawText(
      sheet.bannerTitle,
      (left + right) / 2f,
      textBaseline(y, bannerH, bannerTextPaint),
      bannerTextPaint
    )
    canvas.drawLine(left, y + bannerH, right, y + bannerH, gridLinePaint)
    y += bannerH

    // 2. Sub-header Bar (DATE / DUTY + ON DUTY STAFF)
    canvas.drawRect(left, y, right, y + subHeaderH, subHeaderBgPaint)
    val leftTextTop = y + (subHeaderH - 58f) / 2f - subMetaLeftPaint.fontMetrics.ascent
    canvas.drawText(sheet.dateText, left + 16f, leftTextTop, subMetaLeftPaint)
    canvas.drawText(sheet.dutyText, left + 16f, leftTextTop + 32f, subMetaLeftPaint)

    canvas.drawLine(midX, y, midX, y + subHeaderH, gridLinePaint)
    val staffCenterX = (midX + right) / 2f
    val staffTotalLines = 1 + staffLinesToDraw.size
    val staffBlockH = (staffTotalLines - 1) * lineH +
      (subStaffPaint.fontMetrics.descent - subStaffPaint.fontMetrics.ascent)
    var staffY = y + (subHeaderH - staffBlockH) / 2f - subStaffPaint.fontMetrics.ascent
    canvas.drawText("ON DUTY STAFF", staffCenterX, staffY, subStaffPaint)
    staffY += lineH
    staffLinesToDraw.forEach { line ->
      canvas.drawText(line, staffCenterX, staffY, subStaffPaint)
      staffY += lineH
    }
    canvas.drawLine(left, y + subHeaderH, right, y + subHeaderH, gridLinePaint)
    y += subHeaderH

    // 3. EMU Column Headers
    canvas.drawRect(left, y, right, y + tableHeaderH, whiteBgPaint)
    val hdrStartY = y + 26f
    canvas.drawText("S NO", left + 12f, hdrStartY, colHdrLeftPaint)
    canvas.drawText("RAKE", left + 12f, hdrStartY + 28f, colHdrLeftPaint)
    canvas.drawText("LINK", left + 12f, hdrStartY + 56f, colHdrLeftPaint)

    canvas.drawText("TRAIN", col1Right + 12f, hdrStartY, colHdrLeftPaint)
    canvas.drawText("NUMBER", col1Right + 12f, hdrStartY + 28f, colHdrLeftPaint)

    canvas.drawText("EMU RAKES", col2Right + 12f, hdrStartY, colHdrLeftPaint)
    canvas.drawText("CONVENTION", col2Right + 12f, hdrStartY + 28f, colHdrLeftPaint)
    canvas.drawText("3 PHASE RAKE", col2Right + 12f, hdrStartY + 56f, colHdrLeftPaint)

    canvas.drawText("TMR NUMBER", col3Right + 12f, hdrStartY, colHdrLeftPaint)

    canvas.drawLine(col1Right, y, col1Right, y + tableHeaderH, gridLinePaint)
    canvas.drawLine(col2Right, y, col2Right, y + tableHeaderH, gridLinePaint)
    canvas.drawLine(col3Right, y, col3Right, y + tableHeaderH, gridLinePaint)
    canvas.drawLine(left, y + tableHeaderH, right, y + tableHeaderH, gridLinePaint)
    y += tableHeaderH

    // 4. EMU Rows (R-1 to R-12)
    sheet.emuRows.forEachIndexed { idx, row ->
      val h = rowHeight(row)
      val bg = if (idx % 2 == 1) evenRowBgPaint else whiteBgPaint
      canvas.drawRect(left, y, right, y + h, bg)

      canvas.drawText(row.linkLabel, left + 12f, textBaseline(y, h, linkCellPaint), linkCellPaint)
      if (row.trainNumber.isNotBlank()) {
        canvas.drawText(row.trainNumber, col1Right + 12f, textBaseline(y, h, trainCellPaint), trainCellPaint)
      }

      val rakePaint = when (row.tone) {
        RakeSheetValueTone.THREE_PHASE_GREEN -> rakeGreenPaint
        RakeSheetValueTone.CANCELLED_CRIMSON -> rakeCrimsonPaint
        RakeSheetValueTone.CONVENTIONAL_DARK,
        RakeSheetValueTone.CUSTOM_DARK -> rakeDarkPaint
      }
      drawMultilineInBox(
        lines = row.rakeDisplayLines,
        centerX = (col2Right + col3Right) / 2f,
        top = y,
        h = h,
        p = rakePaint
      )

      if (row.tmrNumber.isNotBlank()) {
        canvas.drawText(row.tmrNumber, col3Right + 12f, textBaseline(y, h, tmrPaint), tmrPaint)
      }

      canvas.drawLine(col1Right, y, col1Right, y + h, gridLinePaint)
      canvas.drawLine(col2Right, y, col2Right, y + h, gridLinePaint)
      canvas.drawLine(col3Right, y, col3Right, y + h, gridLinePaint)
      canvas.drawLine(left, y + h, right, y + h, gridLinePaint)
      y += h
    }

    // 5. MEMU Section (Morning session)
    if (sheet.memuRows.isNotEmpty()) {
      // Spacer band
      canvas.drawRect(left, y, right, y + spacerRowH, evenRowBgPaint)
      canvas.drawLine(col1Right, y, col1Right, y + spacerRowH, gridLinePaint)
      canvas.drawLine(col3Right, y, col3Right, y + spacerRowH, gridLinePaint)
      canvas.drawLine(left, y + spacerRowH, right, y + spacerRowH, gridLinePaint)
      y += spacerRowH

      // MEMU Header
      canvas.drawRect(left, y, right, y + memuHeaderH, whiteBgPaint)
      drawMultilineInBox(
        lines = listOf("MEMU RAKES", "3 PHASE"),
        centerX = (col1Right + col3Right) / 2f,
        top = y,
        h = memuHeaderH,
        p = colHdrCenterPaint
      )
      canvas.drawLine(col1Right, y, col1Right, y + memuHeaderH, gridLinePaint)
      canvas.drawLine(col3Right, y, col3Right, y + memuHeaderH, gridLinePaint)
      canvas.drawLine(left, y + memuHeaderH, right, y + memuHeaderH, gridLinePaint)
      y += memuHeaderH

      // MEMU Rows
      sheet.memuRows.forEachIndexed { idx, row ->
        val h = rowHeight(row)
        val bg = if (idx % 2 == 1) evenRowBgPaint else whiteBgPaint
        canvas.drawRect(left, y, right, y + h, bg)

        val memuLinkMaxW = (memuLeftRight - left - 22f).coerceAtLeast(120f)
        val memuLinkPaint = Paint(linkCellPaint).apply {
          var sizePx = linkCellPaint.textSize
          while (sizePx > 15f && measureText(row.linkLabel) > memuLinkMaxW) {
            sizePx -= 1f
            textSize = sizePx
          }
        }
        canvas.drawText(row.linkLabel, left + 12f, textBaseline(y, h, memuLinkPaint), memuLinkPaint)

        val rakePaint = when (row.tone) {
          RakeSheetValueTone.THREE_PHASE_GREEN -> rakeGreenPaint
          RakeSheetValueTone.CANCELLED_CRIMSON -> rakeCrimsonPaint
          RakeSheetValueTone.CONVENTIONAL_DARK,
          RakeSheetValueTone.CUSTOM_DARK -> rakeDarkPaint
        }
        drawMultilineInBox(
          lines = row.rakeDisplayLines,
          centerX = (memuLeftRight + col3Right) / 2f,
          top = y,
          h = h,
          p = rakePaint
        )

        if (row.tmrNumber.isNotBlank()) {
          canvas.drawText(row.tmrNumber, col3Right + 12f, textBaseline(y, h, tmrPaint), tmrPaint)
        }

        canvas.drawLine(memuLeftRight, y, memuLeftRight, y + h, gridLinePaint)
        canvas.drawLine(col3Right, y, col3Right, y + h, gridLinePaint)
        canvas.drawLine(left, y + h, right, y + h, gridLinePaint)
        y += h
      }
    }

    // 6. Optional Remarks Footer
    if (sheet.remarks.isNotBlank()) {
      canvas.drawRect(left, y, right, y + remarksH, remarksBgPaint)
      val prefixText = "Remarks: ${sheet.remarks}"
      val clipped = if (prefixText.length > 78) prefixText.take(75) + "..." else prefixText
      canvas.drawText(clipped, left + 14f, textBaseline(y, remarksH, remarksTextPaint), remarksTextPaint)
      canvas.drawLine(left, y + remarksH, right, y + remarksH, gridLinePaint)
      y += remarksH
    }

    canvas.drawRect(left, tableTop, right, y, outerBorderPaint)
    return bitmap
  }

  suspend fun createPngFile(context: Context, sheet: RakePositionSheetData): File = withContext(Dispatchers.IO) {
    val bitmap = renderSheetBitmap(sheet)
    val dir = File(context.cacheDir, "shared_duties").apply { mkdirs() }
    val outFile = File(dir, "PPIO_Rake_Position_${sheet.date}_${sheet.session.name}.png")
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
      clipData = ClipData.newRawUri("Rake Position Sheet", imageUri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
  }
}
