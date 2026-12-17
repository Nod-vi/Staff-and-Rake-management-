package com.example.share

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.JobCardEngine
import com.example.model.JobCardRepairLine
import com.example.model.JobCardSheetDocument
import com.example.model.JobCardSlipData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class JobCardDownloadResult(
  val fileName: String,
  val savedUri: Uri,
  val savedToPublicDownloads: Boolean,
  val cacheFile: File
)

object JobCardPdfExporter {

  fun buildFileName(doc: JobCardSheetDocument): String {
    val rakeSlug = doc.compactRakeNumber
      .ifBlank { doc.rakeName }
      .ifBlank { "Blank_Template" }
      .replace(Regex("[^A-Za-z0-9_+\\-]"), "_")
      .take(36)
    return "PPIO_JobCard_${doc.scheduleDate}_${rakeSlug}.pdf"
  }

  fun buildPlainTextSummary(doc: JobCardSheetDocument): String = buildString {
    appendLine(JobCardEngine.HEADER_TITLE)
    if (doc.hasSelectedSchedule) {
      val firstSlip = doc.slips.firstOrNull()
      appendLine("Date: ${firstSlip?.dateDisplay.orEmpty()} | Rake No: ${doc.compactRakeNumber}")
      val sectionList = doc.slips.map { it.sectionName }.filter { it.isNotBlank() }.joinToString(", ")
      appendLine("Job Cards (${doc.slips.size}): $sectionList")
      firstSlip?.repairLines?.firstOrNull()?.let { first ->
        if (first.repairText.isNotBlank()) {
          appendLine("Schedule: ${first.repairText}")
        }
      }
    } else {
      appendLine("Blank Printed Job-Card Template (2 slips per A4 landscape sheet)")
    }
  }.trimEnd()

  suspend fun createPdfFile(
    context: Context,
    doc: JobCardSheetDocument
  ): File = withContext(Dispatchers.IO) {
    val dir = File(context.cacheDir, "shared_duties").apply { mkdirs() }
    val outFile = File(dir, buildFileName(doc))

    // A4 Landscape vector canvas (144 DPI equivalent) holding 2 Job-Card slips per page,
    // generating 1–4 pages automatically for all applicable sections (5, 6, or 7 cards).
    val pageWidth = 1684
    val pageHeight = 1190
    val slipPairs = doc.slips.chunked(2).ifEmpty { emptyList() }

    val pdf = PdfDocument()
    try {
      slipPairs.forEachIndexed { pageIdx, pair ->
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create()
        val page = pdf.startPage(pageInfo)
        drawJobCardSheetPage(
          canvas = page.canvas,
          pageWidth = pageWidth.toFloat(),
          pageHeight = pageHeight.toFloat(),
          topSlip = pair[0],
          bottomSlip = pair.getOrNull(1)
        )
        pdf.finishPage(page)
      }

      FileOutputStream(outFile).use { fos ->
        pdf.writeTo(fos)
      }
    } finally {
      pdf.close()
    }
    outFile
  }

  suspend fun downloadPdfToDevice(
    context: Context,
    doc: JobCardSheetDocument
  ): JobCardDownloadResult = withContext(Dispatchers.IO) {
    val cacheFile = createPdfFile(context, doc)
    val fileName = cacheFile.name

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val resolver = context.contentResolver
      val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
        put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        put(MediaStore.Downloads.IS_PENDING, 1)
      }
      val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
      if (uri != null) {
        try {
          resolver.openOutputStream(uri)?.use { out ->
            cacheFile.inputStream().use { input -> input.copyTo(out) }
          } ?: error("Unable to open Downloads output stream")
          val completeValues = ContentValues().apply {
            put(MediaStore.Downloads.IS_PENDING, 0)
          }
          resolver.update(uri, completeValues, null, null)
          return@withContext JobCardDownloadResult(
            fileName = fileName,
            savedUri = uri,
            savedToPublicDownloads = true,
            cacheFile = cacheFile
          )
        } catch (e: Exception) {
          runCatching { resolver.delete(uri, null, null) }
          throw e
        }
      }
    }

    val appDownloads = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
    val destFile = File(appDownloads, fileName)
    cacheFile.copyTo(destFile, overwrite = true)
    val fallbackUri = getShareUri(context, cacheFile)
    JobCardDownloadResult(
      fileName = fileName,
      savedUri = fallbackUri,
      savedToPublicDownloads = false,
      cacheFile = cacheFile
    )
  }

  fun getShareUri(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

  fun openPdf(context: Context, pdfUri: Uri): Boolean {
    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(pdfUri, "application/pdf")
      clipData = ClipData.newRawUri("Job Card PDF", pdfUri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return try {
      context.startActivity(Intent.createChooser(viewIntent, "Open Job Card PDF"))
      true
    } catch (_: ActivityNotFoundException) {
      false
    }
  }

  fun sharePdf(context: Context, file: File, doc: JobCardSheetDocument) {
    val uri = getShareUri(context, file)
    DailyDutiesExporter.launchFileShare(
      context = context,
      fileUri = uri,
      mimeType = "application/pdf",
      captionText = buildPlainTextSummary(doc),
      chooserTitle = "Share Job Card PDF"
    )
  }

  private fun drawJobCardSheetPage(
    canvas: Canvas,
    pageWidth: Float,
    pageHeight: Float,
    topSlip: JobCardSlipData,
    bottomSlip: JobCardSlipData?
  ) {
    val whiteFill = Paint().apply { color = Color.WHITE; style = Paint.Style.FILL }
    canvas.drawRect(0f, 0f, pageWidth, pageHeight, whiteFill)

    val marginX = 48f
    val marginY = 34f
    val midGap = 36f
    val cardHeight = (pageHeight - marginY * 2f - midGap) / 2f

    // Top half slip
    drawSingleJobCardSlip(
      canvas = canvas,
      left = marginX,
      top = marginY,
      right = pageWidth - marginX,
      bottom = marginY + cardHeight,
      slip = topSlip
    )

    // Subtle dashed cut line between top and bottom halves
    val cutY = marginY + cardHeight + midGap / 2f
    val cutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#CBD5E1")
      style = Paint.Style.STROKE
      strokeWidth = 1.2f
      pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
    }
    canvas.drawLine(marginX, cutY, pageWidth - marginX, cutY, cutPaint)

    // Bottom half slip (present when this page has 2 cards; left blank on odd final page so card size stays identical)
    if (bottomSlip != null) {
      val bottomTop = marginY + cardHeight + midGap
      drawSingleJobCardSlip(
        canvas = canvas,
        left = marginX,
        top = bottomTop,
        right = pageWidth - marginX,
        bottom = bottomTop + cardHeight,
        slip = bottomSlip
      )
    }
  }

  private fun drawSingleJobCardSlip(
    canvas: Canvas,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    slip: JobCardSlipData
  ) {
    val width = right - left

    // Crisp printed form paints (black ink + classic serif typography matching reference photo)
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#111827")
      style = Paint.Style.STROKE
      strokeWidth = 1.6f
    }
    val thinLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#1F2937")
      style = Paint.Style.STROKE
      strokeWidth = 1.0f
    }
    val faintRowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#E5E7EB")
      style = Paint.Style.STROKE
      strokeWidth = 0.8f
    }

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#111827")
      textSize = 24f
      typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#111827")
      textSize = 17.5f
      typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
      textAlign = Paint.Align.LEFT
    }
    val colHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#111827")
      textSize = 17.5f
      typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val sigLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#111827")
      textSize = 16.5f
      typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
      textAlign = Paint.Align.CENTER
    }

    // Dynamic "handwritten-fill" blue-navy ink paints (contrasts clearly against printed black text)
    val fillInkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#1E3A8A")
      textSize = 18.5f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
      textAlign = Paint.Align.LEFT
    }
    val gridCoachInkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#1E3A8A")
      textSize = 17f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val gridScheduleInkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#1E3A8A")
      textSize = 16.5f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
      textAlign = Paint.Align.CENTER
    }
    val baseTableInkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#1E3A8A")
      textSize = 24f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
      textAlign = Paint.Align.LEFT
    }
    val bracePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#1E3A8A")
      style = Paint.Style.STROKE
      strokeWidth = 2.0f
    }

    // 1. Printed Form Title above outer rectangle
    val titleH = 30f
    canvas.drawText(
      JobCardEngine.HEADER_TITLE,
      (left + right) / 2f,
      textBaseline(top, titleH, titlePaint),
      titlePaint
    )

    val boxTop = top + titleH + 4f
    val boxBottom = bottom
    val sigH = 30f
    val headerBandH = 82f
    val colHdrH = 26f

    // Outer rectangle
    canvas.drawRect(left, boxTop, right, boxBottom, borderPaint)

    // 2. Top Metadata & 16-Column Coach/Schedule Strip (32.5% metadata / 67.5% coach grid matching original)
    val headerBottom = boxTop + headerBandH
    val metaRight = left + width * 0.325f
    canvas.drawLine(left, headerBottom, right, headerBottom, borderPaint)
    canvas.drawLine(metaRight, boxTop, metaRight, headerBottom, borderPaint)

    // Left Metadata block (3 clean rows)
    val metaRowH = headerBandH / 3f
    val dateRowTop = boxTop
    val sectionRowTop = boxTop + metaRowH
    val issuedRowTop = boxTop + metaRowH * 2f
    val rakeLabelX = left + (metaRight - left) * 0.40f

    // Row 1: Date: ___   Rake no: ___
    val dateLabel = "Date: "
    val dateBaseY = textBaseline(dateRowTop, metaRowH, labelPaint)
    canvas.drawText(dateLabel, left + 10f, dateBaseY, labelPaint)
    if (slip.dateDisplay.isNotBlank()) {
      val dateValX = left + 10f + labelPaint.measureText(dateLabel) + 2f
      drawFittedText(
        canvas = canvas,
        text = slip.dateDisplay,
        x = dateValX,
        baselineY = dateBaseY,
        maxWidth = (rakeLabelX - dateValX) - 8f,
        basePaint = fillInkPaint,
        alignCenter = false
      )
    }

    val rakeLabel = "Rake no: "
    canvas.drawText(rakeLabel, rakeLabelX, dateBaseY, labelPaint)
    if (slip.rakeNumberDisplay.isNotBlank()) {
      val rakeValX = rakeLabelX + labelPaint.measureText(rakeLabel) + 2f
      drawFittedText(
        canvas = canvas,
        text = slip.rakeNumberDisplay,
        x = rakeValX,
        baselineY = dateBaseY,
        maxWidth = (metaRight - rakeValX) - 8f,
        basePaint = fillInkPaint,
        alignCenter = false
      )
    }

    // Row 2: Section: ___
    val secLabel = "Section: "
    val secBaseY = textBaseline(sectionRowTop, metaRowH, labelPaint)
    canvas.drawText(secLabel, left + 10f, secBaseY, labelPaint)
    if (slip.sectionName.isNotBlank()) {
      val secValX = left + 10f + labelPaint.measureText(secLabel) + 2f
      drawFittedText(
        canvas = canvas,
        text = slip.sectionName,
        x = secValX,
        baselineY = secBaseY,
        maxWidth = (metaRight - secValX) - 10f,
        basePaint = fillInkPaint,
        alignCenter = false
      )
    }

    // Row 3: Issued time: ___    Type of schedule:-
    val issuedLabel = "Issued time: "
    val issuedBaseY = textBaseline(issuedRowTop, metaRowH, labelPaint)
    canvas.drawText(issuedLabel, left + 10f, issuedBaseY, labelPaint)
    val typeSchedLabel = "Type of schedule:-"
    val typeSchedW = labelPaint.measureText(typeSchedLabel)
    val typeSchedX = metaRight - typeSchedW - 8f
    canvas.drawText(typeSchedLabel, typeSchedX, issuedBaseY, labelPaint)
    if (slip.issuedTime.isNotBlank()) {
      val timeValX = left + 10f + labelPaint.measureText(issuedLabel) + 2f
      val maxTimeW = (typeSchedX - timeValX) - 8f
      if (maxTimeW > 20f) {
        drawFittedText(
          canvas = canvas,
          text = slip.issuedTime,
          x = timeValX,
          baselineY = issuedBaseY,
          maxWidth = maxTimeW,
          basePaint = fillInkPaint,
          alignCenter = false
        )
      }
    }

    // Right 16+ Column Coach & Unit-Grouped Schedule Grid (2 stacked rows)
    val cells = slip.coachCells.ifEmpty {
      List(JobCardEngine.DEFAULT_GRID_COLUMNS) { idx ->
        com.example.model.JobCardCoachCell(idx + 1, "", "", null)
      }
    }
    val colCount = cells.size.coerceAtLeast(JobCardEngine.DEFAULT_GRID_COLUMNS)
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
    val gridW = right - metaRight
    val cellW = gridW / colCount.toFloat()
    val gridMidY = boxTop + headerBandH * 0.54f

    canvas.drawLine(metaRight, gridMidY, right, gridMidY, thinLinePaint)

    // Top row: individual coach numbers (with bold vertical boundary between basic units)
    for (i in 0 until colCount) {
      val cx1 = metaRight + i * cellW
      val cx2 = if (i == colCount - 1) right else cx1 + cellW
      val cell = cells.getOrNull(i)
      val prevCell = if (i > 0) cells.getOrNull(i - 1) else null
      if (i > 0) {
        val isUnitBoundary = (cell?.unitIndex != prevCell?.unitIndex) &&
          (cell?.unitIndex != null || prevCell?.unitIndex != null)
        canvas.drawLine(
          cx1,
          boxTop,
          cx1,
          gridMidY,
          if (isUnitBoundary) borderPaint else thinLinePaint
        )
      }
      if (cell != null && cell.coachNumberDisplay.isNotBlank()) {
        drawFittedText(
          canvas = canvas,
          text = cell.coachNumberDisplay,
          x = (cx1 + cx2) / 2f,
          baselineY = textBaseline(boxTop, gridMidY - boxTop, gridCoachInkPaint),
          maxWidth = cellW - 4f,
          basePaint = gridCoachInkPaint,
          alignCenter = true
        )
      }
    }

    // Bottom row: unit-merged schedule spans (or individual coach cells for Conventional EMU / blank form)
    spans.forEachIndexed { idx, span ->
      val sx1 = metaRight + span.startCol * cellW
      val endCol = (span.startCol + span.colSpan).coerceAtMost(colCount)
      val sx2 = if (endCol >= colCount) right else metaRight + endCol * cellW
      if (idx > 0 && span.startCol > 0) {
        val prevSpan = spans.getOrNull(idx - 1)
        val useBoldBoundary = span.isUnitGroup || (prevSpan?.isUnitGroup == true)
        canvas.drawLine(
          sx1,
          gridMidY,
          sx1,
          headerBottom,
          if (useBoldBoundary) borderPaint else thinLinePaint
        )
      }
      if (span.scheduleCode.isNotBlank()) {
        drawFittedText(
          canvas = canvas,
          text = span.scheduleCode,
          x = (sx1 + sx2) / 2f,
          baselineY = textBaseline(gridMidY, headerBottom - gridMidY, gridScheduleInkPaint),
          maxWidth = (sx2 - sx1) - 6f,
          basePaint = gridScheduleInkPaint,
          alignCenter = true
        )
      }
    }

    // 3. Main Repairs Table Header & Vertical Dividers (matching original form column proportions)
    val colHdrTop = headerBottom
    val colHdrBottom = colHdrTop + colHdrH
    val bodyTop = colHdrBottom
    val sigTop = boxBottom - sigH

    val col1X = left + width * 0.050f // Sl no. (5%)
    val col2X = left + width * 0.140f // Coach no (9%)
    val col3X = left + width * 0.560f // Repairs (42%) | Attention paid (44%)

    canvas.drawLine(left, colHdrBottom, right, colHdrBottom, borderPaint)
    // Vertical column dividers start below the column header bar, matching original printed form
    canvas.drawLine(col1X, colHdrBottom, col1X, sigTop, thinLinePaint)
    canvas.drawLine(col2X, colHdrBottom, col2X, sigTop, thinLinePaint)
    canvas.drawLine(col3X, colHdrBottom, col3X, sigTop, thinLinePaint)

    val hdrBaseY = textBaseline(colHdrTop, colHdrH, colHeaderPaint)
    canvas.drawText("Sl no.", (left + col1X) / 2f, hdrBaseY, colHeaderPaint)
    canvas.drawText("Coach no", (col1X + col2X) / 2f, hdrBaseY, colHeaderPaint)
    canvas.drawText("Repairs", (col2X + col3X) / 2f, hdrBaseY, colHeaderPaint)
    canvas.drawText("Attention paid", (col3X + right) / 2f, hdrBaseY, colHeaderPaint)

    // 4. Repairs Table Rows (all repair lines share one uniform font size adjusted to the Repairs box)
    var rowY = bodyTop + 10f
    val maxBodyY = sigTop - 8f
    val repairsMaxW = (col3X - col2X) - 28f
    val attnMaxW = (right - col3X) - 24f
    val availableBodyH = (maxBodyY - rowY).coerceAtLeast(80f)
    val uniformFontSize = resolveUniformPdfRepairFontSize(
      repairLines = slip.repairLines,
      basePaint = baseTableInkPaint,
      repairsMaxW = repairsMaxW,
      attnMaxW = attnMaxW,
      availableBodyH = availableBodyH
    )
    val uniformTableInkPaint = Paint(baseTableInkPaint).apply {
      textSize = uniformFontSize
    }

    slip.repairLines.forEachIndexed { idx, line ->
      if (rowY >= maxBodyY - 12f) return@forEachIndexed
      rowY = drawRepairLine(
        canvas = canvas,
        line = line,
        index = idx,
        startY = rowY,
        maxY = maxBodyY,
        left = left,
        col1X = col1X,
        col2X = col2X,
        col3X = col3X,
        right = right,
        textPaint = uniformTableInkPaint,
        bracePaint = bracePaint,
        dividerPaint = faintRowPaint
      )
    }

    // 5. Bottom Signature Band (aligned under Repairs / Attention paid like reference original)
    canvas.drawLine(left, sigTop, right, sigTop, borderPaint)
    val sigBaseY = textBaseline(sigTop, sigH, sigLabelPaint)

    canvas.drawText("Issued sign of in charge", left + width * 0.140f, sigBaseY, sigLabelPaint)
    canvas.drawText("Attended sign of supervisor", left + width * 0.405f, sigBaseY, sigLabelPaint)
    canvas.drawText("Verified sign of PPO shift in-charge", left + width * 0.760f, sigBaseY, sigLabelPaint)

    // Optional issued-by name neatly placed above "Issued sign of in charge"
    if (slip.issuedByName.isNotBlank()) {
      val signerPaint = Paint(fillInkPaint).apply {
        textSize = 14.5f
        textAlign = Paint.Align.CENTER
      }
      drawFittedText(
        canvas = canvas,
        text = slip.issuedByName,
        x = left + width * 0.140f,
        baselineY = sigTop - 8f,
        maxWidth = width * 0.24f,
        basePaint = signerPaint,
        alignCenter = true
      )
    }
  }

  private fun resolveUniformPdfRepairFontSize(
    repairLines: List<JobCardRepairLine>,
    basePaint: Paint,
    repairsMaxW: Float,
    attnMaxW: Float,
    availableBodyH: Float
  ): Float {
    if (repairLines.isEmpty()) return 26f
    var candidate = 26f
    val minSize = 12.5f
    while (candidate >= minSize) {
      val probePaint = Paint(basePaint).apply { textSize = candidate }
      val lineStep = candidate * 1.32f
      var totalH = 0f
      repairLines.forEachIndexed { idx, line ->
        val wrappedRepairs = wrapText(line.repairText, probePaint, repairsMaxW)
        val wrappedAttn = wrapText(line.attentionPaid, probePaint, attnMaxW)
        val coachRows = line.coachNumbers.filter { it.isNotBlank() }
        val contentLines = maxOf(1, coachRows.size, wrappedRepairs.size, wrappedAttn.size)
        totalH += contentLines * lineStep + 14f
        if (idx > 0) totalH += 6f
      }
      if (totalH <= availableBodyH) {
        return candidate
      }
      candidate -= 0.5f
    }
    return minSize
  }

  private fun drawRepairLine(
    canvas: Canvas,
    line: JobCardRepairLine,
    index: Int,
    startY: Float,
    maxY: Float,
    left: Float,
    col1X: Float,
    col2X: Float,
    col3X: Float,
    right: Float,
    textPaint: Paint,
    bracePaint: Paint,
    dividerPaint: Paint
  ): Float {
    val lineStep = textPaint.textSize * 1.32f
    val baselineOffset = (-textPaint.fontMetrics.ascent + 2f).coerceAtLeast(textPaint.textSize * 0.95f)
    val repairsMaxW = (col3X - col2X) - 28f
    val attnMaxW = (right - col3X) - 24f

    val wrappedRepairs = wrapText(line.repairText, textPaint, repairsMaxW)
    val wrappedAttn = wrapText(line.attentionPaid, textPaint, attnMaxW)
    val coachRows = line.coachNumbers.filter { it.isNotBlank() }

    val contentLineCount = maxOf(
      1,
      coachRows.size,
      wrappedRepairs.size,
      wrappedAttn.size
    )
    val blockHeight = contentLineCount * lineStep + 14f
    val blockBottom = (startY + blockHeight).coerceAtMost(maxY)

    // Sl no. (same uniform font size and style)
    if (line.slNo.isNotBlank()) {
      val slPaint = Paint(textPaint).apply { textAlign = Paint.Align.CENTER }
      canvas.drawText(line.slNo, (left + col1X) / 2f, startY + baselineOffset, slPaint)
    }

    // Coach no (stacked vertically with a right-pointing brace when multiple unit coaches like reference photo)
    val hasBrace = coachRows.size >= 2
    val coachTextRight = if (hasBrace) col2X - 22f else col2X - 8f
    val coachMaxW = (coachTextRight - col1X) - 6f
    val coachPaint = Paint(textPaint).apply {
      textSize = if (hasBrace) textPaint.textSize.coerceAtMost(20f) else textPaint.textSize.coerceAtMost(22f)
      textAlign = Paint.Align.CENTER
    }
    val coachCenterX = (col1X + coachTextRight) / 2f
    coachRows.forEachIndexed { cIdx, cNum ->
      val cy = startY + baselineOffset + cIdx * lineStep
      if (cy <= maxY) {
        drawFittedText(
          canvas = canvas,
          text = cNum,
          x = coachCenterX,
          baselineY = cy,
          maxWidth = coachMaxW,
          basePaint = coachPaint,
          alignCenter = true
        )
      }
    }

    if (hasBrace) {
      val braceTop = startY + 6f
      val braceBottom = (startY + coachRows.size * lineStep).coerceAtMost(maxY)
      val braceMidY = (braceTop + braceBottom) / 2f
      val bx = col2X - 18f
      val tipX = col2X - 6f
      val path = Path().apply {
        moveTo(bx, braceTop)
        quadTo(bx + 7f, braceTop, bx + 6f, braceMidY - 6f)
        lineTo(tipX, braceMidY)
        lineTo(bx + 6f, braceMidY + 6f)
        quadTo(bx + 7f, braceBottom, bx, braceBottom)
      }
      canvas.drawPath(path, bracePaint)
    }

    // Repairs column (vertically centered against stacked coaches on auto line 1, top-aligned on normal lines)
    val repairStartOffset = if (line.isAutoScheduleLine && coachRows.size > wrappedRepairs.size) {
      ((coachRows.size - wrappedRepairs.size) * lineStep) / 2f
    } else {
      0f
    }
    wrappedRepairs.forEachIndexed { rIdx, textLine ->
      val ry = startY + baselineOffset + repairStartOffset + rIdx * lineStep
      if (ry <= maxY) {
        canvas.drawText(textLine, col2X + 14f, ry, textPaint)
      }
    }

    // Attention paid column (same uniform font)
    wrappedAttn.forEachIndexed { aIdx, textLine ->
      val ay = startY + baselineOffset + aIdx * lineStep
      if (ay <= maxY) {
        canvas.drawText(textLine, col3X + 12f, ay, textPaint)
      }
    }

    // Subtle horizontal separator below each entry
    if (blockBottom < maxY - 4f) {
      canvas.drawLine(left + 2f, blockBottom, right - 2f, blockBottom, dividerPaint)
    }

    return blockBottom + 6f
  }

  private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
    val clean = text.trim()
    if (clean.isEmpty()) return emptyList()
    val result = mutableListOf<String>()
    clean.split("\n").forEach { paragraph ->
      val words = paragraph.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
      if (words.isEmpty()) return@forEach
      var current = words.first()
      for (i in 1 until words.size) {
        val candidate = "$current ${words[i]}"
        if (paint.measureText(candidate) <= maxWidth) {
          current = candidate
        } else {
          result.add(current)
          current = words[i]
        }
      }
      result.add(current)
    }
    return result
  }

  private fun textBaseline(top: Float, height: Float, paint: Paint): Float {
    val fm = paint.fontMetrics
    return top + (height - (fm.descent - fm.ascent)) / 2f - fm.ascent
  }

  private fun drawFittedText(
    canvas: Canvas,
    text: String,
    x: Float,
    baselineY: Float,
    maxWidth: Float,
    basePaint: Paint,
    alignCenter: Boolean
  ) {
    val paint = Paint(basePaint).apply {
      textAlign = if (alignCenter) Paint.Align.CENTER else Paint.Align.LEFT
    }
    var display = text.trim()
    if (display.isEmpty() || maxWidth <= 4f) return

    var size = basePaint.textSize
    val minSize = 8.5f
    while (paint.measureText(display) > maxWidth && size > minSize) {
      size -= 0.5f
      paint.textSize = size
    }
    if (paint.measureText(display) > maxWidth) {
      val ellipsis = "…"
      while (display.length > 1 && paint.measureText("$display$ellipsis") > maxWidth) {
        display = display.dropLast(1)
      }
      display = "$display$ellipsis"
    }
    canvas.drawText(display, x, baselineY, paint)
  }
}
