package com.example.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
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
import kotlin.math.abs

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
  val tmrNumber: String,
  val formattedRakeText: String = rakeDisplayLines.joinToString("")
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

private data class WrappedToken(
  val text: String,
  val prefixBefore: String
)

private data class FittedCellText(
  val lines: List<String>,
  val paint: Paint
)

object RakePositionExporter {

  private val sheetDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.ENGLISH)
  private val multiDashRegex = Regex("\\s*[-–—]{2,}\\s*")
  private val unicodeDashRegex = Regex("[–—]")

  private fun normalizeSingleDashLabel(raw: String): String =
    raw.trim()
      .replace(multiDashRegex, "-")
      .replace(unicodeDashRegex, "-")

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
      ?.map { normalizeSingleDashLabel(it) }
      ?.filter { it.isNotBlank() }
      ?.takeIf { it.isNotEmpty() }
      ?: RakePositionEngine.resolveOnDutyStaffLines(date, session, assignments)
        .map { normalizeSingleDashLabel(it) }

    fun buildRow(tag: RakePositionTag): RakePositionSheetRow {
      val rawId = RakePositionEngine.resolveTagEntry(positions, tag)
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
        RakePositionEngine.resolveTagEntry(trainNumbers, tag)
      }
      val linkText = normalizeSingleDashLabel(
        if (tag.group == RakePositionTag.R1.group || effectiveTrainNo.isBlank()) {
          tag.sheetLinkLabel
        } else {
          effectiveTrainNo
        }
      )
      // Pre-compute token-safe display lines (never splitting a coach number mid-token)
      val lines = wrapTextWithoutSplittingTokens(
        text = formattedRake,
        maxWidth = 26f,
        measureWidth = { it.length.toFloat() }
      )
      return RakePositionSheetRow(
        tag = tag,
        linkLabel = linkText,
        trainNumber = effectiveTrainNo,
        rakeDisplayLines = lines,
        tone = tone,
        tmrNumber = RakePositionEngine.resolveTagEntry(tmrNumbers, tag),
        formattedRakeText = formattedRake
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
      dateText = "DATE:-${date.format(sheetDateFormatter)}",
      dutyText = "DUTY:-${RakePositionEngine.dutyHoursLabel(session)}",
      onDutyStaffLines = staffLines,
      emuRows = emuRows,
      memuRows = memuRows,
      remarks = remarks.trim()
    )
  }

  /**
   * Wraps [text] cleanly to fit within [maxWidth] (using [measureWidth]) WITHOUT ever splitting
   * an individual coach number or alphanumeric token across lines.
   *
   * Wrapping occurs strictly at `-` coach boundaries (keeping the trailing `-` cleanly attached
   * to the preceding coach unit) or whitespace word boundaries. When 2 lines suffice, chooses the
   * most visually balanced split.
   */
  internal fun wrapTextWithoutSplittingTokens(
    text: String,
    maxWidth: Float,
    measureWidth: (String) -> Float
  ): List<String> {
    val clean = text.trim()
    if (clean.isBlank()) return emptyList()
    if (maxWidth <= 0f || measureWidth(clean) <= maxWidth) return listOf(clean)

    val tokens = tokenizePreservingCoachUnits(clean, maxWidth, measureWidth)
    if (tokens.size <= 1) return listOf(clean)

    fun joinTokens(slice: List<WrappedToken>): String {
      if (slice.isEmpty()) return ""
      val sb = StringBuilder(slice.first().text)
      for (i in 1 until slice.size) {
        sb.append(slice[i].prefixBefore).append(slice[i].text)
      }
      return sb.toString()
    }

    // Prefer the most visually balanced 2-line split when the text fits on 2 lines
    var bestTwoLine: Pair<String, String>? = null
    var bestBalanceDelta = Float.MAX_VALUE
    for (splitIdx in 1 until tokens.size) {
      val line1 = joinTokens(tokens.subList(0, splitIdx))
      val line2 = joinTokens(tokens.subList(splitIdx, tokens.size))
      val w1 = measureWidth(line1)
      val w2 = measureWidth(line2)
      if (w1 <= maxWidth && w2 <= maxWidth) {
        val delta = abs(w1 - w2)
        if (delta < bestBalanceDelta) {
          bestBalanceDelta = delta
          bestTwoLine = line1 to line2
        }
      }
    }
    if (bestTwoLine != null) {
      return listOf(bestTwoLine.first, bestTwoLine.second)
    }

    // Fallback: greedy whole-token packing (still NEVER splits inside a coach number or word)
    val lines = mutableListOf<String>()
    var current = StringBuilder()
    tokens.forEach { token ->
      val candidate = if (current.isEmpty()) {
        token.text
      } else {
        "${current}${token.prefixBefore}${token.text}"
      }
      if (current.isNotEmpty() && measureWidth(candidate) > maxWidth) {
        lines.add(current.toString())
        current = StringBuilder(token.text)
      } else {
        if (current.isNotEmpty()) current.append(token.prefixBefore)
        current.append(token.text)
      }
    }
    if (current.isNotEmpty()) lines.add(current.toString())
    return lines
  }

  private fun tokenizePreservingCoachUnits(
    text: String,
    maxWidth: Float,
    measureWidth: (String) -> Float
  ): List<WrappedToken> {
    val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
    val result = mutableListOf<WrappedToken>()
    words.forEachIndexed { wordIdx, word ->
      val prefixBeforeWord = if (wordIdx == 0) "" else " "
      // Keep hyphenated coach chains splittable strictly at '-' boundaries when needed
      if (word.contains('-') && (words.size == 1 || measureWidth(word) > maxWidth)) {
        val segments = word.split('-').filter { it.isNotBlank() }
        if (segments.size >= 2) {
          segments.forEachIndexed { segIdx, seg ->
            val withTrailingDash = if (segIdx < segments.lastIndex) "$seg-" else seg
            result.add(
              WrappedToken(
                text = withTrailingDash,
                prefixBefore = if (segIdx == 0) prefixBeforeWord else ""
              )
            )
          }
          return@forEachIndexed
        }
      }
      result.add(WrappedToken(text = word, prefixBefore = prefixBeforeWord))
    }
    return result
  }

  private fun fitCellText(
    text: String,
    maxWidth: Float,
    basePaint: Paint,
    minTextSize: Float = 18f,
    preferSingleLineMinSize: Float? = null
  ): FittedCellText {
    val clean = text.trim()
    if (clean.isBlank()) return FittedCellText(emptyList(), Paint(basePaint))

    // If single-line preference is set (e.g. concise route label), try scaling gently down first
    if (preferSingleLineMinSize != null) {
      val singlePaint = Paint(basePaint)
      var sizePx = basePaint.textSize
      while (sizePx > preferSingleLineMinSize && singlePaint.measureText(clean) > maxWidth) {
        sizePx -= 0.75f
        singlePaint.textSize = sizePx
      }
      if (singlePaint.measureText(clean) <= maxWidth) {
        return FittedCellText(listOf(clean), singlePaint)
      }
    }

    val paint = Paint(basePaint)
    var sizePx = basePaint.textSize
    var lines = wrapTextWithoutSplittingTokens(clean, maxWidth) { paint.measureText(it) }
    while (sizePx > minTextSize && lines.any { paint.measureText(it) > maxWidth }) {
      sizePx -= 1f
      paint.textSize = sizePx
      lines = wrapTextWithoutSplittingTokens(clean, maxWidth) { paint.measureText(it) }
    }
    return FittedCellText(lines, paint)
  }

  private fun fitSingleLinePaint(
    text: String,
    maxWidth: Float,
    basePaint: Paint,
    minTextSize: Float = 16f
  ): Paint {
    val paint = Paint(basePaint)
    var sizePx = basePaint.textSize
    while (sizePx > minTextSize && paint.measureText(text) > maxWidth) {
      sizePx -= 0.75f
      paint.textSize = sizePx
    }
    return paint
  }

  private data class LaidOutRow(
    val row: RakePositionSheetRow,
    val linkFit: FittedCellText,
    val rakeFit: FittedCellText,
    val tmrFit: FittedCellText,
    val height: Float
  )

  fun renderSheetBitmap(sheet: RakePositionSheetData): Bitmap {
    val width = 1200
    val margin = 24f
    val contentW = width - margin * 2f // 1152f
    val left = margin
    val right = width - margin
    val cardRadius = 18f
    val cardGap = 10f
    val sectionGap = 16f

    // Balanced column proportions maximizing coach-number horizontal space:
    // Col 1 (S NO / RAKE LINK): 12.5% (144px)
    // Col 2 (TRAIN NUMBER):     15.5% (178.5px)  -> MEMU merged Col 1+2 = 28.0% (322.5px)
    // Col 3 (EMU / MEMU RAKES): 50.0% (576px)
    // Col 4 (TMR NUMBER):       22.0% (253.5px)
    val col1Right = left + contentW * 0.125f
    val col2Right = col1Right + contentW * 0.155f
    val col3Right = col2Right + contentW * 0.500f
    val memuLeftRight = col2Right
    val midX = left + contentW * 0.48f

    val col3UsableW = (col3Right - col2Right) - 28f
    val col4UsableW = (right - col3Right) - 24f
    val memuLinkUsableW = (memuLeftRight - left) - 34f

    // Base Paints
    val navyTextColor = Color.parseColor("#072146")
    val greenTextColor = Color.parseColor("#0E7A34")
    val crimsonTextColor = Color.parseColor("#C61A1A")
    val borderNavyColor = Color.parseColor("#123C73")
    val gridNavyColor = Color.parseColor("#1B4D89")

    val bannerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = 40f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
      letterSpacing = 0.02f
    }
    val subMetaLeftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = navyTextColor
      textSize = 27f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      textAlign = Paint.Align.LEFT
    }
    val subStaffPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = navyTextColor
      textSize = 25.5f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val tableHdrSmallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = 24f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val tableHdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = 25.5f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val memuBannerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = 33f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
      letterSpacing = 0.02f
    }
    val memuBannerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = 26f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
      letterSpacing = 0.02f
    }
    val emuLinkCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = navyTextColor
      textSize = 27f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val trainCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#0A264D")
      textSize = 26f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
      textAlign = Paint.Align.CENTER
    }
    val memuLinkCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = navyTextColor
      textSize = 26f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      textAlign = Paint.Align.LEFT
    }
    val rakeDarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = navyTextColor
      textSize = 29f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val rakeGreenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = greenTextColor
      textSize = 29f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val rakeCrimsonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = crimsonTextColor
      textSize = 29f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val tmrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = navyTextColor
      textSize = 25f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val remarksLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = navyTextColor
      textSize = 22f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      textAlign = Paint.Align.LEFT
    }
    val remarksBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#1E3A5F")
      textSize = 22f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
      textAlign = Paint.Align.LEFT
    }

    fun basePaintForTone(tone: RakeSheetValueTone): Paint = when (tone) {
      RakeSheetValueTone.THREE_PHASE_GREEN -> rakeGreenPaint
      RakeSheetValueTone.CANCELLED_CRIMSON -> rakeCrimsonPaint
      RakeSheetValueTone.CONVENTIONAL_DARK,
      RakeSheetValueTone.CUSTOM_DARK -> rakeDarkPaint
    }

    fun computeRowHeight(maxLines: Int, singleLineHeight: Float): Float = when {
      maxLines <= 1 -> singleLineHeight
      maxLines == 2 -> singleLineHeight + 30f
      else -> 28f + maxLines * 32f
    }

    // Pre-layout EMU rows with exact pixel-measured token-safe wrapping
    val laidOutEmuRows = sheet.emuRows.map { row ->
      val rakeFit = fitCellText(
        text = row.formattedRakeText,
        maxWidth = col3UsableW,
        basePaint = basePaintForTone(row.tone),
        minTextSize = 19f
      )
      val tmrFit = fitCellText(
        text = row.tmrNumber,
        maxWidth = col4UsableW,
        basePaint = tmrPaint,
        minTextSize = 18f
      )
      val maxLines = maxOf(1, rakeFit.lines.size, tmrFit.lines.size)
      LaidOutRow(
        row = row,
        linkFit = FittedCellText(listOf(row.linkLabel), emuLinkCellPaint),
        rakeFit = rakeFit,
        tmrFit = tmrFit,
        height = computeRowHeight(maxLines, singleLineHeight = 56f)
      )
    }

    // Pre-layout MEMU rows with exact pixel-measured token-safe wrapping
    val laidOutMemuRows = sheet.memuRows.map { row ->
      val linkFit = fitCellText(
        text = row.linkLabel,
        maxWidth = memuLinkUsableW,
        basePaint = memuLinkCellPaint,
        minTextSize = 18f,
        preferSingleLineMinSize = 21.5f
      )
      val rakeFit = fitCellText(
        text = row.formattedRakeText,
        maxWidth = col3UsableW,
        basePaint = basePaintForTone(row.tone),
        minTextSize = 19f
      )
      val tmrFit = fitCellText(
        text = row.tmrNumber,
        maxWidth = col4UsableW,
        basePaint = tmrPaint,
        minTextSize = 18f
      )
      val maxLines = maxOf(1, linkFit.lines.size, rakeFit.lines.size, tmrFit.lines.size)
      LaidOutRow(
        row = row,
        linkFit = linkFit,
        rakeFit = rakeFit,
        tmrFit = tmrFit,
        height = computeRowHeight(maxLines, singleLineHeight = 62f)
      )
    }

    val staffLinesToDraw = if (sheet.onDutyStaffLines.isEmpty()) {
      listOf("UNASSIGNED")
    } else {
      sheet.onDutyStaffLines
    }
    val staffLineStep = 33f
    val bannerH = 76f
    val subHeaderH = maxOf(114f, 22f + (1 + staffLinesToDraw.size) * staffLineStep + 20f)
    val headerCardH = bannerH + subHeaderH

    val tableHeaderH = 112f
    val emuRowsH = laidOutEmuRows.sumOf { it.height.toDouble() }.toFloat()
    val emuCardH = tableHeaderH + emuRowsH

    val memuHeaderH = 86f
    val memuRowsH = laidOutMemuRows.sumOf { it.height.toDouble() }.toFloat()
    val memuCardH = if (laidOutMemuRows.isNotEmpty()) memuHeaderH + memuRowsH else 0f

    val remarksLines = if (sheet.remarks.isNotBlank()) {
      wrapTextWithoutSplittingTokens(
        text = "REMARKS: ${sheet.remarks}",
        maxWidth = contentW - 40f,
        measureWidth = { remarksBodyPaint.measureText(it) }
      )
    } else {
      emptyList()
    }
    val remarksCardH = if (remarksLines.isNotEmpty()) {
      maxOf(60f, 24f + remarksLines.size * 30f + 16f)
    } else {
      0f
    }

    val totalHeight = (
      margin +
        headerCardH +
        cardGap +
        emuCardH +
        (if (memuCardH > 0f) sectionGap + memuCardH else 0f) +
        (if (remarksCardH > 0f) 14f + remarksCardH else 0f) +
        margin + 6f
      ).toInt().coerceAtLeast(480)

    val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)

    // Surface / Stroke Paints
    val subHeaderBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBE7FF") }
    val evenRowBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#C9E4FE") }
    val whiteBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    val cancelledRowBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FADCE0") }
    val remarksBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EFF6FF") }

    val gridLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = gridNavyColor
      style = Paint.Style.STROKE
      strokeWidth = 1.6f
    }
    val headerWhiteDividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(175, 255, 255, 255)
      style = Paint.Style.STROKE
      strokeWidth = 1.8f
    }
    val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = borderNavyColor
      style = Paint.Style.STROKE
      strokeWidth = 3.0f
    }
    val shadowOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(18, 6, 27, 58)
      style = Paint.Style.FILL
    }
    val shadowInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(30, 6, 27, 58)
      style = Paint.Style.FILL
    }

    fun navyGradientPaint(topY: Float, bottomY: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = LinearGradient(
        0f,
        topY,
        0f,
        bottomY,
        intArrayOf(
          Color.parseColor("#0E458A"),
          Color.parseColor("#072E61"),
          Color.parseColor("#041D42")
        ),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP
      )
    }

    fun drawCardShadow(rect: RectF, radius: Float) {
      canvas.drawRoundRect(
        RectF(rect.left - 2f, rect.top + 3f, rect.right + 2f, rect.bottom + 7f),
        radius + 2f,
        radius + 2f,
        shadowOuterPaint
      )
      canvas.drawRoundRect(
        RectF(rect.left, rect.top + 2f, rect.right, rect.bottom + 4f),
        radius,
        radius,
        shadowInnerPaint
      )
    }

    fun textBaseline(top: Float, h: Float, p: Paint): Float {
      val fm = p.fontMetrics
      return top + (h - (fm.descent - fm.ascent)) / 2f - fm.ascent
    }

    fun drawMultilineInBox(
      lines: List<String>,
      x: Float,
      top: Float,
      h: Float,
      p: Paint,
      lineStep: Float = p.textSize * 1.18f
    ) {
      if (lines.isEmpty()) return
      val fm = p.fontMetrics
      val singleLineH = fm.descent - fm.ascent
      val totalBlockH = (lines.size - 1) * lineStep + singleLineH
      var baselineY = top + (h - totalBlockH) / 2f - fm.ascent
      lines.forEach { line ->
        canvas.drawText(line, x, baselineY, p)
        baselineY += lineStep
      }
    }

    fun rowBgPaintFor(row: RakePositionSheetRow, index: Int): Paint = when {
      row.tone == RakeSheetValueTone.CANCELLED_CRIMSON -> cancelledRowBgPaint
      index % 2 == 1 -> evenRowBgPaint
      else -> whiteBgPaint
    }

    var y = margin

    // =========================================================================
    // CARD 1: TOP BANNER + DATE / DUTY / ON DUTY STAFF
    // =========================================================================
    val headerCardRect = RectF(left, y, right, y + headerCardH)
    drawCardShadow(headerCardRect, cardRadius)
    val headerClipPath = Path().apply {
      addRoundRect(headerCardRect, cardRadius, cardRadius, Path.Direction.CW)
    }
    canvas.save()
    canvas.clipPath(headerClipPath)

    // Navy gradient top banner
    canvas.drawRect(left, y, right, y + bannerH, navyGradientPaint(y, y + bannerH))
    val fittedBannerPaint = fitSingleLinePaint(
      text = sheet.bannerTitle,
      maxWidth = contentW - 40f,
      basePaint = bannerTextPaint,
      minTextSize = 26f
    )
    canvas.drawText(
      sheet.bannerTitle,
      (left + right) / 2f,
      textBaseline(y, bannerH, fittedBannerPaint),
      fittedBannerPaint
    )
    y += bannerH

    // Sky-blue sub-header bar
    canvas.drawRect(left, y, right, y + subHeaderH, subHeaderBgPaint)
    canvas.drawLine(left, y, right, y, gridLinePaint)

    // Left cell: DATE & DUTY
    val metaMaxW = (midX - left) - 36f
    val fittedDatePaint = fitSingleLinePaint(sheet.dateText, metaMaxW, subMetaLeftPaint, minTextSize = 20f)
    val fittedDutyPaint = fitSingleLinePaint(sheet.dutyText, metaMaxW, subMetaLeftPaint, minTextSize = 20f)
    val metaLineStep = 36f
    val metaFm = subMetaLeftPaint.fontMetrics
    val metaBlockH = metaLineStep + (metaFm.descent - metaFm.ascent)
    val metaStartY = y + (subHeaderH - metaBlockH) / 2f - metaFm.ascent
    canvas.drawText(sheet.dateText, left + 22f, metaStartY, fittedDatePaint)
    canvas.drawText(sheet.dutyText, left + 22f, metaStartY + metaLineStep, fittedDutyPaint)

    // Vertical divider
    canvas.drawLine(midX, y, midX, y + subHeaderH, gridLinePaint)

    // Right cell: ON DUTY STAFF
    val staffCenterX = (midX + right) / 2f
    val staffMaxW = (right - midX) - 28f
    val staffFm = subStaffPaint.fontMetrics
    val staffTotalLines = 1 + staffLinesToDraw.size
    val staffBlockH = (staffTotalLines - 1) * staffLineStep + (staffFm.descent - staffFm.ascent)
    var staffY = y + (subHeaderH - staffBlockH) / 2f - staffFm.ascent
    canvas.drawText("ON DUTY STAFF", staffCenterX, staffY, subStaffPaint)
    staffY += staffLineStep
    staffLinesToDraw.forEach { staffLine ->
      val linePaint = fitSingleLinePaint(staffLine, staffMaxW, subStaffPaint, minTextSize = 18f)
      canvas.drawText(staffLine, staffCenterX, staffY, linePaint)
      staffY += staffLineStep
    }

    canvas.restore()
    canvas.drawRoundRect(headerCardRect, cardRadius, cardRadius, cardBorderPaint)
    y = headerCardRect.bottom + cardGap

    // =========================================================================
    // CARD 2: EMU TABLE (HEADER + R-1 .. R-12)
    // =========================================================================
    val emuCardRect = RectF(left, y, right, y + emuCardH)
    drawCardShadow(emuCardRect, cardRadius)
    val emuClipPath = Path().apply {
      addRoundRect(emuCardRect, cardRadius, cardRadius, Path.Direction.CW)
    }
    canvas.save()
    canvas.clipPath(emuClipPath)

    // EMU Navy Column Header Band
    canvas.drawRect(left, y, right, y + tableHeaderH, navyGradientPaint(y, y + tableHeaderH))
    drawMultilineInBox(
      lines = listOf("S NO", "RAKE", "LINK"),
      x = (left + col1Right) / 2f,
      top = y,
      h = tableHeaderH,
      p = tableHdrSmallPaint,
      lineStep = 30f
    )
    drawMultilineInBox(
      lines = listOf("TRAIN", "NUMBER"),
      x = (col1Right + col2Right) / 2f,
      top = y,
      h = tableHeaderH,
      p = tableHdrPaint,
      lineStep = 32f
    )
    drawMultilineInBox(
      lines = listOf("EMU RAKES", "CONVENTION", "3 PHASE RAKE"),
      x = (col2Right + col3Right) / 2f,
      top = y,
      h = tableHeaderH,
      p = tableHdrPaint,
      lineStep = 31f
    )
    drawMultilineInBox(
      lines = listOf("TMR NUMBER"),
      x = (col3Right + right) / 2f,
      top = y,
      h = tableHeaderH,
      p = tableHdrPaint
    )
    canvas.drawLine(col1Right, y, col1Right, y + tableHeaderH, headerWhiteDividerPaint)
    canvas.drawLine(col2Right, y, col2Right, y + tableHeaderH, headerWhiteDividerPaint)
    canvas.drawLine(col3Right, y, col3Right, y + tableHeaderH, headerWhiteDividerPaint)
    y += tableHeaderH
    canvas.drawLine(left, y, right, y, gridLinePaint)

    // EMU Rows
    laidOutEmuRows.forEachIndexed { idx, laid ->
      val row = laid.row
      val h = laid.height
      canvas.drawRect(left, y, right, y + h, rowBgPaintFor(row, idx))

      // Col 1: R-1 .. R-12 (centered)
      val fittedLinkPaint = fitSingleLinePaint(
        text = row.linkLabel,
        maxWidth = (col1Right - left) - 16f,
        basePaint = emuLinkCellPaint,
        minTextSize = 19f
      )
      canvas.drawText(
        row.linkLabel,
        (left + col1Right) / 2f,
        textBaseline(y, h, fittedLinkPaint),
        fittedLinkPaint
      )

      // Col 2: Train Number (centered)
      if (row.trainNumber.isNotBlank()) {
        val fittedTrainPaint = fitSingleLinePaint(
          text = row.trainNumber,
          maxWidth = (col2Right - col1Right) - 16f,
          basePaint = trainCellPaint,
          minTextSize = 18f
        )
        canvas.drawText(
          row.trainNumber,
          (col1Right + col2Right) / 2f,
          textBaseline(y, h, fittedTrainPaint),
          fittedTrainPaint
        )
      }

      // Col 3: EMU Rake Number / CANCELLED (centered, token-safe wrapped)
      drawMultilineInBox(
        lines = laid.rakeFit.lines,
        x = (col2Right + col3Right) / 2f,
        top = y,
        h = h,
        p = laid.rakeFit.paint,
        lineStep = laid.rakeFit.paint.textSize * 1.16f
      )

      // Col 4: TMR Number (centered)
      if (laid.tmrFit.lines.isNotEmpty()) {
        drawMultilineInBox(
          lines = laid.tmrFit.lines,
          x = (col3Right + right) / 2f,
          top = y,
          h = h,
          p = laid.tmrFit.paint,
          lineStep = laid.tmrFit.paint.textSize * 1.16f
        )
      }

      // Cell dividers
      canvas.drawLine(col1Right, y, col1Right, y + h, gridLinePaint)
      canvas.drawLine(col2Right, y, col2Right, y + h, gridLinePaint)
      canvas.drawLine(col3Right, y, col3Right, y + h, gridLinePaint)
      if (idx < laidOutEmuRows.lastIndex) {
        canvas.drawLine(left, y + h, right, y + h, gridLinePaint)
      }
      y += h
    }

    canvas.restore()
    canvas.drawRoundRect(emuCardRect, cardRadius, cardRadius, cardBorderPaint)
    y = emuCardRect.bottom

    // =========================================================================
    // CARD 3: MEMU RAKES SECTION (Morning session)
    // =========================================================================
    if (laidOutMemuRows.isNotEmpty()) {
      y += sectionGap
      val memuCardRect = RectF(left, y, right, y + memuCardH)
      drawCardShadow(memuCardRect, cardRadius)
      val memuClipPath = Path().apply {
        addRoundRect(memuCardRect, cardRadius, cardRadius, Path.Direction.CW)
      }
      canvas.save()
      canvas.clipPath(memuClipPath)

      // MEMU Deep Navy Gradient Banner
      canvas.drawRect(left, y, right, y + memuHeaderH, navyGradientPaint(y, y + memuHeaderH))
      val memuCenterX = (left + right) / 2f
      val fmTitle = memuBannerTitlePaint.fontMetrics
      val fmSub = memuBannerSubPaint.fontMetrics
      val titleH = fmTitle.descent - fmTitle.ascent
      val subH = fmSub.descent - fmSub.ascent
      val gapBetween = 6f
      val combinedH = titleH + gapBetween + subH
      val titleBaseline = y + (memuHeaderH - combinedH) / 2f - fmTitle.ascent
      val subBaseline = titleBaseline + fmTitle.descent + gapBetween - fmSub.ascent
      canvas.drawText("MEMU RAKES", memuCenterX, titleBaseline, memuBannerTitlePaint)
      canvas.drawText("3 PHASE", memuCenterX, subBaseline, memuBannerSubPaint)
      y += memuHeaderH
      canvas.drawLine(left, y, right, y, gridLinePaint)

      // MEMU Rows
      laidOutMemuRows.forEachIndexed { idx, laid ->
        val row = laid.row
        val h = laid.height
        canvas.drawRect(left, y, right, y + h, rowBgPaintFor(row, idx))

        // Col 1 (merged left width): Route/Train label (left-aligned)
        drawMultilineInBox(
          lines = laid.linkFit.lines,
          x = left + 20f,
          top = y,
          h = h,
          p = laid.linkFit.paint,
          lineStep = laid.linkFit.paint.textSize * 1.16f
        )

        // Col 2 (aligned with EMU Rakes column): MEMU Coach numbers (centered)
        drawMultilineInBox(
          lines = laid.rakeFit.lines,
          x = (memuLeftRight + col3Right) / 2f,
          top = y,
          h = h,
          p = laid.rakeFit.paint,
          lineStep = laid.rakeFit.paint.textSize * 1.16f
        )

        // Col 3 (aligned with EMU TMR column): TMR number (centered)
        if (laid.tmrFit.lines.isNotEmpty()) {
          drawMultilineInBox(
            lines = laid.tmrFit.lines,
            x = (col3Right + right) / 2f,
            top = y,
            h = h,
            p = laid.tmrFit.paint,
            lineStep = laid.tmrFit.paint.textSize * 1.16f
          )
        }

        canvas.drawLine(memuLeftRight, y, memuLeftRight, y + h, gridLinePaint)
        canvas.drawLine(col3Right, y, col3Right, y + h, gridLinePaint)
        if (idx < laidOutMemuRows.lastIndex) {
          canvas.drawLine(left, y + h, right, y + h, gridLinePaint)
        }
        y += h
      }

      canvas.restore()
      canvas.drawRoundRect(memuCardRect, cardRadius, cardRadius, cardBorderPaint)
      y = memuCardRect.bottom
    }

    // =========================================================================
    // CARD 4 (OPTIONAL): REMARKS FOOTER
    // =========================================================================
    if (remarksLines.isNotEmpty()) {
      y += 14f
      val remarksRect = RectF(left, y, right, y + remarksCardH)
      val remarksRadius = 14f
      drawCardShadow(remarksRect, remarksRadius)
      canvas.drawRoundRect(remarksRect, remarksRadius, remarksRadius, remarksBgPaint)
      val remFm = remarksBodyPaint.fontMetrics
      val remLineStep = 30f
      val remBlockH = (remarksLines.size - 1) * remLineStep + (remFm.descent - remFm.ascent)
      var remY = y + (remarksCardH - remBlockH) / 2f - remFm.ascent
      remarksLines.forEachIndexed { lineIdx, line ->
        if (lineIdx == 0 && line.startsWith("REMARKS: ")) {
          val prefix = "REMARKS: "
          val rest = line.removePrefix(prefix)
          canvas.drawText(prefix, left + 20f, remY, remarksLabelPaint)
          canvas.drawText(rest, left + 20f + remarksLabelPaint.measureText(prefix), remY, remarksBodyPaint)
        } else {
          canvas.drawText(line, left + 20f, remY, remarksBodyPaint)
        }
        remY += remLineStep
      }
      val remarksBorderPaint = Paint(cardBorderPaint).apply { strokeWidth = 2.2f }
      canvas.drawRoundRect(remarksRect, remarksRadius, remarksRadius, remarksBorderPaint)
    }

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
