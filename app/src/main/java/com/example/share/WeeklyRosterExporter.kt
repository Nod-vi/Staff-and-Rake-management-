package com.example.share

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.DutyArea
import com.example.model.LeaveRecord
import com.example.model.ShiftSlotAssignment
import com.example.model.ShiftType
import com.example.model.SlotRoleType
import com.example.model.StaffMember
import com.example.model.isMedDutyActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class WeeklyRosterShiftColumn(
  val shedStaff: List<String>,
  val stationStaff: List<String>,
  val medStaff: String? = null,
  val showMedActive: Boolean = false,
  val pointsmanName: String? = null,
  val shunterName: String? = null
)

data class WeeklyRosterDayBlock(
  val date: LocalDate,
  val dayName: String,
  val dateLabel: String,
  val morning: WeeklyRosterShiftColumn,
  val afternoon: WeeklyRosterShiftColumn,
  val night: WeeklyRosterShiftColumn,
  val spareGeneralStaff: List<String>,
  val restStaff: List<String>,
  val onLeaveStaff: List<String>
)

data class WeeklyRosterSheetData(
  val weekStartDate: LocalDate,
  val weekEndDate: LocalDate,
  val includeShunter: Boolean,
  val days: List<WeeklyRosterDayBlock>,
  val totalAssignedSlots: Int,
  val totalRestEntries: Int,
  val totalLeaveEntries: Int
)

data class WeeklyRosterDownloadResult(
  val fileName: String,
  val savedUri: Uri,
  val savedToPublicDownloads: Boolean,
  val cacheFile: File
)

object WeeklyRosterExporter {

  private val shortDateFormatter = DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.ENGLISH)
  private val dayOfWeekFormatter = DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH)

  fun mondayOfWeek(date: LocalDate): LocalDate =
    date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

  fun buildWeeklyRosterData(
    weekStartDate: LocalDate,
    staffList: List<StaffMember>,
    assignments: List<ShiftSlotAssignment>,
    leaves: List<LeaveRecord>,
    includeShunter: Boolean = false
  ): WeeklyRosterSheetData {
    val startDate = weekStartDate
    val endDate = startDate.plusDays(6)
    val staffById = staffList.associateBy { it.id }

    val activeDutyStaff = staffList
      .filter { !it.isSupervisory && (includeShunter || !it.isShunter) }
      .sortedWith(compareBy<StaffMember> { it.serialNo }.thenBy { it.name })

    var totalAssignedSlots = 0
    var totalRestEntries = 0
    var totalLeaveEntries = 0

    val days = (0L..6L).map { offset ->
      val date = startDate.plusDays(offset)
      val dateStr = date.toString()
      val dayAssignments = assignments.filter { it.date == dateStr }

      fun extractShift(shiftType: ShiftType): WeeklyRosterShiftColumn {
        val items = dayAssignments.filter { it.shiftType == shiftType.name }

        val shedNames = items
          .filter {
            it.dutyArea == DutyArea.SHED.name &&
              it.roleType != SlotRoleType.POINTSMAN.name &&
              it.roleType != SlotRoleType.SHUNTER.name
          }
          .sortedBy { it.slotIndex }
          .map { it.staffName.trim() }
          .filter { it.isNotBlank() }

        val stationArea = shiftType.stationArea
        val stationNames = if (stationArea != null) {
          items
            .filter { it.dutyArea == stationArea.name }
            .sortedBy { it.slotIndex }
            .map { it.staffName.trim() }
            .filter { it.isNotBlank() }
        } else {
          emptyList()
        }

        val showMed = shiftType == ShiftType.SHIFT_22_06 && date.isMedDutyActive()
        val medName = if (showMed) {
          items
            .firstOrNull { it.dutyArea == DutyArea.STATION_MED.name }
            ?.staffName
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        } else {
          null
        }

        val pointsman = items
          .firstOrNull { it.dutyArea == DutyArea.SHED.name && it.roleType == SlotRoleType.POINTSMAN.name }
          ?.staffName
          ?.trim()
          ?.takeIf { it.isNotBlank() }

        val shunter = if (includeShunter) {
          items
            .firstOrNull { it.dutyArea == DutyArea.SHED.name && it.roleType == SlotRoleType.SHUNTER.name }
            ?.staffName
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        } else {
          null
        }

        totalAssignedSlots += shedNames.size + stationNames.size +
          (if (medName != null) 1 else 0) +
          (if (pointsman != null) 1 else 0) +
          (if (shunter != null) 1 else 0)

        return WeeklyRosterShiftColumn(
          shedStaff = shedNames,
          stationStaff = stationNames,
          medStaff = medName,
          showMedActive = showMed,
          pointsmanName = pointsman,
          shunterName = shunter
        )
      }

      val morning = extractShift(ShiftType.SHIFT_06_14)
      val afternoon = extractShift(ShiftType.SHIFT_14_22)
      val night = extractShift(ShiftType.SHIFT_22_06)

      val generalItems = dayAssignments
        .filter { it.shiftType == ShiftType.SHIFT_08_17.name }
        .filter { includeShunter || it.roleType != SlotRoleType.SHUNTER.name }
        .sortedBy { it.slotIndex }

      val spareGeneral = generalItems
        .map { assignment ->
          val cleanName = assignment.staffName.trim()
          if (assignment.roleType == SlotRoleType.SHUNTER.name) "$cleanName (SH)" else cleanName
        }
        .filter { it.isNotBlank() }
      totalAssignedSlots += spareGeneral.size

      val approvedLeavesForDay = leaves
        .filter { it.isBlockingDate(dateStr) }
        .filter { leave ->
          val member = staffById[leave.staffId]
          member == null || (!member.isSupervisory && (includeShunter || !member.isShunter))
        }
        .distinctBy { it.staffId.ifBlank { it.staffName } }
        .sortedWith(
          compareBy<LeaveRecord> { staffById[it.staffId]?.serialNo ?: Long.MAX_VALUE }
            .thenBy { it.staffName }
        )

      val onLeaveStaffIds = approvedLeavesForDay.mapNotNull { it.staffId.takeIf(String::isNotBlank) }.toSet()
      val onLeaveNames = approvedLeavesForDay.map { leave ->
        val displayName = staffById[leave.staffId]?.name?.takeIf { it.isNotBlank() } ?: leave.staffName.trim()
        val typeCode = leave.leaveTypeEnum.code
        if (typeCode.isNotBlank()) "$displayName ($typeCode)" else displayName
      }.filter { it.isNotBlank() }

      val restNames = activeDutyStaff
        .filter { staff ->
          staff.restDayEnum.dayOfWeek == date.dayOfWeek && staff.id !in onLeaveStaffIds
        }
        .map { it.name.trim() }
        .filter { it.isNotBlank() }

      totalRestEntries += restNames.size
      totalLeaveEntries += onLeaveNames.size

      WeeklyRosterDayBlock(
        date = date,
        dayName = date.format(dayOfWeekFormatter).uppercase(Locale.ENGLISH),
        dateLabel = date.format(shortDateFormatter),
        morning = morning,
        afternoon = afternoon,
        night = night,
        spareGeneralStaff = spareGeneral,
        restStaff = restNames,
        onLeaveStaff = onLeaveNames
      )
    }

    return WeeklyRosterSheetData(
      weekStartDate = startDate,
      weekEndDate = endDate,
      includeShunter = includeShunter,
      days = days,
      totalAssignedSlots = totalAssignedSlots,
      totalRestEntries = totalRestEntries,
      totalLeaveEntries = totalLeaveEntries
    )
  }

  fun buildFileName(data: WeeklyRosterSheetData): String =
    "PPIO_Weekly_Roster_${data.weekStartDate}_to_${data.weekEndDate}.pdf"

  fun buildImageFileName(data: WeeklyRosterSheetData): String =
    "PPIO_Weekly_Roster_${data.weekStartDate}_to_${data.weekEndDate}.png"

  fun buildPlainTextSummary(data: WeeklyRosterSheetData): String = buildString {
    appendLine("*WEEKLY SHIFT ROSTER & DUTY SCHEDULE*")
    appendLine(
      "Period: ${data.weekStartDate.format(shortDateFormatter)} to ${data.weekEndDate.format(shortDateFormatter)}"
    )
    appendLine(
      "Assigned Slots: ${data.totalAssignedSlots} | Rest Entries: ${data.totalRestEntries} | On Leave: ${data.totalLeaveEntries}"
    )
  }

  suspend fun createPdfFile(context: Context, data: WeeklyRosterSheetData): File = withContext(Dispatchers.IO) {
    val dir = File(context.cacheDir, "shared_duties").apply { mkdirs() }
    val outFile = File(dir, buildFileName(data))

    // Single-page A4 portrait vector canvas (144 DPI equivalent for crisp typography and borders)
    val pageWidth = 1190
    val pageHeight = 1684

    val pdf = PdfDocument()
    try {
      val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
      val page = pdf.startPage(pageInfo)
      drawRosterPage(
        canvas = page.canvas,
        pageWidth = pageWidth.toFloat(),
        pageHeight = pageHeight.toFloat(),
        data = data,
        daysOnPage = data.days
      )
      pdf.finishPage(page)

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
    data: WeeklyRosterSheetData
  ): WeeklyRosterDownloadResult = withContext(Dispatchers.IO) {
    val cacheFile = createPdfFile(context, data)
    val fileName = cacheFile.name

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val resolver = context.contentResolver
      val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
        put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        put(MediaStore.Downloads.IS_PENDING, 1)
      }
      val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
      val uri = resolver.insert(collection, values)
      if (uri != null) {
        try {
          resolver.openOutputStream(uri)?.use { out ->
            cacheFile.inputStream().use { input ->
              input.copyTo(out)
            }
          } ?: error("Unable to open Downloads output stream")
          val completeValues = ContentValues().apply {
            put(MediaStore.Downloads.IS_PENDING, 0)
          }
          resolver.update(uri, completeValues, null, null)
          return@withContext WeeklyRosterDownloadResult(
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

    // Fallback for API < 29 or if MediaStore insert returned null: save to app-specific Downloads folder (zero permissions)
    val appDownloads = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
    val destFile = File(appDownloads, fileName)
    cacheFile.copyTo(destFile, overwrite = true)
    val fallbackUri = getShareUri(context, cacheFile)
    WeeklyRosterDownloadResult(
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
      clipData = ClipData.newRawUri("Weekly Roster PDF", pdfUri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return try {
      context.startActivity(Intent.createChooser(viewIntent, "Open Weekly Roster PDF"))
      true
    } catch (_: ActivityNotFoundException) {
      false
    }
  }

  suspend fun createImageFile(context: Context, data: WeeklyRosterSheetData): File = withContext(Dispatchers.IO) {
    val dir = File(context.cacheDir, "shared_duties").apply { mkdirs() }
    val outFile = File(dir, buildImageFileName(data))

    // Render 1.5x A4 canvas (1785 x 2526) for sharp text & borders when shared on WhatsApp/gallery
    val pageWidth = 1190f
    val pageHeight = 1684f
    val scale = 1.5f
    val bitmap = Bitmap.createBitmap(
      (pageWidth * scale).toInt(),
      (pageHeight * scale).toInt(),
      Bitmap.Config.ARGB_8888
    )
    try {
      val canvas = Canvas(bitmap)
      canvas.scale(scale, scale)
      drawRosterPage(
        canvas = canvas,
        pageWidth = pageWidth,
        pageHeight = pageHeight,
        data = data,
        daysOnPage = data.days
      )
      FileOutputStream(outFile).use { fos ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
      }
    } finally {
      bitmap.recycle()
    }
    outFile
  }

  fun sharePdf(context: Context, file: File, data: WeeklyRosterSheetData) {
    val uri = getShareUri(context, file)
    launchWeeklyShare(
      context = context,
      fileUri = uri,
      mimeType = "application/pdf",
      captionText = buildPlainTextSummary(data),
      chooserTitle = "Share Weekly Roster PDF",
      clipLabel = "Weekly Roster PDF"
    )
  }

  fun shareImage(context: Context, file: File, data: WeeklyRosterSheetData) {
    val uri = getShareUri(context, file)
    launchWeeklyShare(
      context = context,
      fileUri = uri,
      mimeType = "image/png",
      captionText = buildPlainTextSummary(data),
      chooserTitle = "Share Weekly Roster Image",
      clipLabel = "Weekly Roster Image"
    )
  }

  private fun launchWeeklyShare(
    context: Context,
    fileUri: Uri,
    mimeType: String,
    captionText: String,
    chooserTitle: String,
    clipLabel: String
  ) {
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = mimeType
      putExtra(Intent.EXTRA_STREAM, fileUri)
      putExtra(Intent.EXTRA_TEXT, captionText)
      clipData = ClipData.newRawUri(clipLabel, fileUri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
  }

  private data class DayRowGeometry(
    val shedRows: Int,
    val stationRows: Int,
    val medRowIndex: Int,
    val pointsmanRowIndex: Int,
    val shunterRowIndex: Int?,
    val totalRows: Int
  )

  private fun computeDayGeometry(day: WeeklyRosterDayBlock, includeShunter: Boolean): DayRowGeometry {
    val shedRows = maxOf(
      4,
      day.morning.shedStaff.size,
      day.afternoon.shedStaff.size,
      day.night.shedStaff.size
    )
    val stationRows = maxOf(
      2,
      day.morning.stationStaff.size,
      day.afternoon.stationStaff.size,
      day.night.stationStaff.size
    )
    val medRowIndex = shedRows + stationRows
    val pointsmanRowIndex = medRowIndex + 1
    val shunterRowIndex = if (includeShunter) pointsmanRowIndex + 1 else null
    val shiftGridRows = (shunterRowIndex ?: pointsmanRowIndex) + 1
    val totalRows = maxOf(
      shiftGridRows,
      day.spareGeneralStaff.size,
      day.restStaff.size,
      day.onLeaveStaff.size
    )
    return DayRowGeometry(
      shedRows = shedRows,
      stationRows = stationRows,
      medRowIndex = medRowIndex,
      pointsmanRowIndex = pointsmanRowIndex,
      shunterRowIndex = shunterRowIndex,
      totalRows = totalRows
    )
  }

  private fun drawRosterPage(
    canvas: Canvas,
    pageWidth: Float,
    pageHeight: Float,
    data: WeeklyRosterSheetData,
    daysOnPage: List<WeeklyRosterDayBlock>
  ) {
    val marginX = 24f
    val marginTop = 22f
    val marginBottom = 18f
    val footerH = 22f
    val left = marginX
    val right = pageWidth - marginX
    val tableW = right - left

    // Column fractions totaling 1.00
    val colFractions = floatArrayOf(0.115f, 0.155f, 0.155f, 0.155f, 0.14f, 0.14f, 0.14f)
    val colX = FloatArray(colFractions.size + 1)
    colX[0] = left
    for (i in colFractions.indices) {
      colX[i + 1] = colX[i] + tableW * colFractions[i]
    }
    colX[colX.lastIndex] = right

    // Paints
    val whiteFill = Paint().apply { color = Color.WHITE; style = Paint.Style.FILL }
    val navyBannerFill = Paint().apply { color = Color.parseColor("#1E3A63"); style = Paint.Style.FILL }
    val colHeaderFill = Paint().apply { color = Color.parseColor("#2B4C7E"); style = Paint.Style.FILL }
    val subHeaderFill = Paint().apply { color = Color.parseColor("#E8EEF7"); style = Paint.Style.FILL }
    val metaLabelFill = Paint().apply { color = Color.parseColor("#D9E2F3"); style = Paint.Style.FILL }
    val dayColFill = Paint().apply { color = Color.parseColor("#EDF2FA"); style = Paint.Style.FILL }
    val neutralBlankFill = Paint().apply { color = Color.parseColor("#F8FAFC"); style = Paint.Style.FILL }

    val scFill = Paint().apply { color = Color.parseColor("#E0F2FE"); style = Paint.Style.FILL }
    val urFill = Paint().apply { color = Color.parseColor("#EDE9FE"); style = Paint.Style.FILL }
    val medFill = Paint().apply { color = Color.parseColor("#DCFCE7"); style = Paint.Style.FILL }
    val pointsmanFill = Paint().apply { color = Color.parseColor("#FEF08A"); style = Paint.Style.FILL }
    val shunterFill = Paint().apply { color = Color.parseColor("#DBEAFE"); style = Paint.Style.FILL }
    val leaveRowFill = Paint().apply { color = Color.parseColor("#FFF1F2"); style = Paint.Style.FILL }
    val restRowFill = Paint().apply { color = Color.parseColor("#F8FAFC"); style = Paint.Style.FILL }

    val outerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#1E3A63")
      style = Paint.Style.STROKE
      strokeWidth = 2.2f
    }
    val dayDividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#475569")
      style = Paint.Style.STROKE
      strokeWidth = 1.6f
    }
    val innerGridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#CBD5E1")
      style = Paint.Style.STROKE
      strokeWidth = 0.9f
    }

    val titleTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = 23f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val colHdrTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = 12.5f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val subHdrBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#1E3A63")
      textSize = 11f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val subHdrRegularPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#334155")
      textSize = 10f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
      textAlign = Paint.Align.CENTER
    }
    val metaLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#1E3A63")
      textSize = 11.5f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.LEFT
    }
    val metaDatePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#0F172A")
      textSize = 13.5f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val legendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      textSize = 12f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val dayNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#1E3A63")
      textSize = 13.5f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val dayDatePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#334155")
      textSize = 11.5f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#475569")
      textSize = 11f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }

    // White page background
    canvas.drawRect(0f, 0f, pageWidth, pageHeight, whiteFill)

    var y = marginTop

    // 1. Top Navy Title Banner
    val titleH = 38f
    canvas.drawRect(left, y, right, y + titleH, navyBannerFill)
    canvas.drawText(
      "WEEKLY SHIFT ROSTER & DUTY SCHEDULE",
      pageWidth / 2f,
      textBaseline(y, titleH, titleTextPaint),
      titleTextPaint
    )
    canvas.drawRect(left, y, right, y + titleH, outerBorderPaint)
    y += titleH

    // 2. Metadata & Color Legend Row
    val metaH = 28f
    val metaLabelRight = colX[1] + (colX[2] - colX[1]) * 0.55f
    val metaDateRight = colX[3]
    canvas.drawRect(left, y, metaLabelRight, y + metaH, metaLabelFill)
    drawFittedText(
      canvas = canvas,
      text = "WEEK START DATE:",
      x = left + 10f,
      baselineY = textBaseline(y, metaH, metaLabelPaint),
      maxWidth = (metaLabelRight - left) - 18f,
      basePaint = metaLabelPaint,
      alignCenter = false
    )

    canvas.drawRect(metaLabelRight, y, metaDateRight, y + metaH, whiteFill)
    canvas.drawText(
      data.weekStartDate.toString(),
      (metaLabelRight + metaDateRight) / 2f,
      textBaseline(y, metaH, metaDatePaint),
      metaDatePaint
    )

    data class LegendItem(val label: String, val fill: Paint, val textColor: Int)
    val legendItems = buildList {
      add(LegendItem("MED", medFill, Color.parseColor("#166534")))
      add(LegendItem("UR", urFill, Color.parseColor("#5B21B6")))
      add(LegendItem("SC", scFill, Color.parseColor("#075985")))
      add(LegendItem("PointsMAN", pointsmanFill, Color.parseColor("#713F12")))
      if (data.includeShunter) {
        add(LegendItem("SHUNTER", shunterFill, Color.parseColor("#1E40AF")))
      }
    }
    val legendSpanW = (right - metaDateRight) / legendItems.size.toFloat()
    legendItems.forEachIndexed { idx, item ->
      val lx1 = metaDateRight + idx * legendSpanW
      val lx2 = if (idx == legendItems.lastIndex) right else lx1 + legendSpanW
      canvas.drawRect(lx1, y, lx2, y + metaH, item.fill)
      legendPaint.color = item.textColor
      canvas.drawText(item.label, (lx1 + lx2) / 2f, textBaseline(y, metaH, legendPaint), legendPaint)
      canvas.drawLine(lx1, y, lx1, y + metaH, innerGridPaint)
    }
    canvas.drawLine(metaLabelRight, y, metaLabelRight, y + metaH, innerGridPaint)
    canvas.drawRect(left, y, right, y + metaH, outerBorderPaint)
    y += metaH

    // 3. Operational Coverage Sub-Header Row
    val subHdrH = 32f
    canvas.drawRect(left, y, right, y + subHdrH, subHeaderFill)
    drawTwoLineCellText(
      canvas = canvas,
      line1 = "OPERATIONAL COVERAGE",
      line2 = "24/7 Coverage • 3 Shifts",
      xCenter = (colX[0] + colX[1]) / 2f,
      top = y,
      height = subHdrH,
      maxWidth = (colX[1] - colX[0]) - 8f,
      paint1 = subHdrBoldPaint,
      paint2 = subHdrRegularPaint
    )
    drawTwoLineCellText(
      canvas = canvas,
      line1 = "SHIFT 1 (MORNING)",
      line2 = "06:00 – 14:00",
      xCenter = (colX[1] + colX[2]) / 2f,
      top = y,
      height = subHdrH,
      maxWidth = (colX[2] - colX[1]) - 8f,
      paint1 = subHdrBoldPaint,
      paint2 = subHdrRegularPaint
    )
    drawTwoLineCellText(
      canvas = canvas,
      line1 = "SHIFT 2 (AFTERNOON)",
      line2 = "14:00 – 22:00",
      xCenter = (colX[2] + colX[3]) / 2f,
      top = y,
      height = subHdrH,
      maxWidth = (colX[3] - colX[2]) - 8f,
      paint1 = subHdrBoldPaint,
      paint2 = subHdrRegularPaint
    )
    drawTwoLineCellText(
      canvas = canvas,
      line1 = "SHIFT 3 (NIGHT)",
      line2 = "22:00 – 06:00",
      xCenter = (colX[3] + colX[4]) / 2f,
      top = y,
      height = subHdrH,
      maxWidth = (colX[4] - colX[3]) - 8f,
      paint1 = subHdrBoldPaint,
      paint2 = subHdrRegularPaint
    )
    canvas.drawText(
      "SUPPORT & OFFSITE ROLES",
      (colX[4] + colX[7]) / 2f,
      textBaseline(y, subHdrH, subHdrBoldPaint),
      subHdrBoldPaint
    )
    for (i in 1..4) {
      canvas.drawLine(colX[i], y, colX[i], y + subHdrH, innerGridPaint)
    }
    canvas.drawRect(left, y, right, y + subHdrH, outerBorderPaint)
    y += subHdrH

    // 4. Dark Navy Column Header Row
    val colHdrH = 34f
    canvas.drawRect(left, y, right, y + colHdrH, colHeaderFill)
    canvas.drawText("DAY", (colX[0] + colX[1]) / 2f, textBaseline(y, colHdrH, colHdrTextPaint), colHdrTextPaint)
    drawTwoLineCellText(
      canvas = canvas,
      line1 = "06:00 – 14:00",
      line2 = "(MORNING)",
      xCenter = (colX[1] + colX[2]) / 2f,
      top = y,
      height = colHdrH,
      maxWidth = (colX[2] - colX[1]) - 8f,
      paint1 = colHdrTextPaint,
      paint2 = colHdrTextPaint
    )
    drawTwoLineCellText(
      canvas = canvas,
      line1 = "14:00 – 22:00",
      line2 = "(AFTERNOON)",
      xCenter = (colX[2] + colX[3]) / 2f,
      top = y,
      height = colHdrH,
      maxWidth = (colX[3] - colX[2]) - 8f,
      paint1 = colHdrTextPaint,
      paint2 = colHdrTextPaint
    )
    drawTwoLineCellText(
      canvas = canvas,
      line1 = "22:00 – 06:00",
      line2 = "(NIGHT)",
      xCenter = (colX[3] + colX[4]) / 2f,
      top = y,
      height = colHdrH,
      maxWidth = (colX[4] - colX[3]) - 8f,
      paint1 = colHdrTextPaint,
      paint2 = colHdrTextPaint
    )
    canvas.drawText(
      "SPARE / GENERAL",
      (colX[4] + colX[5]) / 2f,
      textBaseline(y, colHdrH, colHdrTextPaint),
      colHdrTextPaint
    )
    canvas.drawText(
      "REST",
      (colX[5] + colX[6]) / 2f,
      textBaseline(y, colHdrH, colHdrTextPaint),
      colHdrTextPaint
    )
    canvas.drawText(
      "ON LEAVE",
      (colX[6] + colX[7]) / 2f,
      textBaseline(y, colHdrH, colHdrTextPaint),
      colHdrTextPaint
    )
    for (i in 1 until colX.lastIndex) {
      canvas.drawLine(colX[i], y, colX[i], y + colHdrH, innerGridPaint)
    }
    canvas.drawRect(left, y, right, y + colHdrH, outerBorderPaint)
    y += colHdrH

    // 5. Compute dynamic row height so all 7 days fit cleanly on one single A4 page
    val geometries = daysOnPage.map { computeDayGeometry(it, data.includeShunter) }
    val totalRowsOnPage = geometries.sumOf { it.totalRows }.coerceAtLeast(1)
    val availableBodyH = (pageHeight - marginBottom - footerH - 4f) - y
    val rowH = (availableBodyH / totalRowsOnPage.toFloat()).coerceIn(13f, 28f)

    val cellTextSize = (rowH * 0.48f).coerceIn(8.5f, 12.5f)
    val normalCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#0F172A")
      textSize = cellTextSize
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
      textAlign = Paint.Align.CENTER
    }
    val scCellPaint = Paint(normalCellPaint).apply {
      color = Color.parseColor("#075985")
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val urCellPaint = Paint(normalCellPaint).apply {
      color = Color.parseColor("#5B21B6")
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val medCellPaint = Paint(normalCellPaint).apply {
      color = Color.parseColor("#166534")
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val pointsmanCellPaint = Paint(normalCellPaint).apply {
      color = Color.parseColor("#713F12")
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val shunterCellPaint = Paint(normalCellPaint).apply {
      color = Color.parseColor("#1E40AF")
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val leaveCellPaint = Paint(normalCellPaint).apply {
      color = Color.parseColor("#9F1239")
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val restCellPaint = Paint(normalCellPaint).apply {
      color = Color.parseColor("#334155")
    }

    val bodyTop = y

    daysOnPage.forEachIndexed { dayIndex, day ->
      val geom = geometries[dayIndex]
      val dayTop = y
      val dayHeight = geom.totalRows * rowH
      val dayBottom = dayTop + dayHeight

      // Merged DAY cell on the left
      canvas.drawRect(colX[0], dayTop, colX[1], dayBottom, dayColFill)
      val dayCenterX = (colX[0] + colX[1]) / 2f
      val dayMidY = dayTop + dayHeight / 2f
      drawFittedText(
        canvas = canvas,
        text = day.dayName,
        x = dayCenterX,
        baselineY = dayMidY - 4f,
        maxWidth = (colX[1] - colX[0]) - 10f,
        basePaint = dayNamePaint,
        alignCenter = true
      )
      drawFittedText(
        canvas = canvas,
        text = day.dateLabel,
        x = dayCenterX,
        baselineY = dayMidY + 15f,
        maxWidth = (colX[1] - colX[0]) - 10f,
        basePaint = dayDatePaint,
        alignCenter = true
      )

      // Draw each row inside the day block
      for (r in 0 until geom.totalRows) {
        val rowTop = dayTop + r * rowH
        val rowBottom = rowTop + rowH

        fun drawCell(colIdx: Int, fill: Paint, text: String?, textPaint: Paint) {
          val x1 = colX[colIdx]
          val x2 = colX[colIdx + 1]
          canvas.drawRect(x1, rowTop, x2, rowBottom, fill)
          if (!text.isNullOrBlank()) {
            drawFittedText(
              canvas = canvas,
              text = text,
              x = (x1 + x2) / 2f,
              baselineY = textBaseline(rowTop, rowH, textPaint),
              maxWidth = (x2 - x1) - 10f,
              basePaint = textPaint,
              alignCenter = true
            )
          }
        }

        when {
          r < geom.shedRows -> {
            drawCell(1, whiteFill, day.morning.shedStaff.getOrNull(r), normalCellPaint)
            drawCell(2, whiteFill, day.afternoon.shedStaff.getOrNull(r), normalCellPaint)
            drawCell(3, whiteFill, day.night.shedStaff.getOrNull(r), normalCellPaint)
          }
          r < geom.medRowIndex -> {
            val stIdx = r - geom.shedRows
            drawCell(1, scFill, day.morning.stationStaff.getOrNull(stIdx), scCellPaint)
            drawCell(2, scFill, day.afternoon.stationStaff.getOrNull(stIdx), scCellPaint)
            drawCell(3, urFill, day.night.stationStaff.getOrNull(stIdx), urCellPaint)
          }
          r == geom.medRowIndex -> {
            drawCell(1, neutralBlankFill, null, normalCellPaint)
            drawCell(2, neutralBlankFill, null, normalCellPaint)
            if (day.night.showMedActive) {
              drawCell(3, medFill, day.night.medStaff ?: "MED (Vacant)", medCellPaint)
            } else {
              drawCell(3, neutralBlankFill, null, normalCellPaint)
            }
          }
          r == geom.pointsmanRowIndex -> {
            drawCell(1, pointsmanFill, day.morning.pointsmanName, pointsmanCellPaint)
            drawCell(2, pointsmanFill, day.afternoon.pointsmanName, pointsmanCellPaint)
            drawCell(3, pointsmanFill, day.night.pointsmanName, pointsmanCellPaint)
          }
          geom.shunterRowIndex != null && r == geom.shunterRowIndex -> {
            drawCell(1, shunterFill, day.morning.shunterName, shunterCellPaint)
            drawCell(2, shunterFill, day.afternoon.shunterName, shunterCellPaint)
            drawCell(3, shunterFill, day.night.shunterName, shunterCellPaint)
          }
          else -> {
            drawCell(1, whiteFill, null, normalCellPaint)
            drawCell(2, whiteFill, null, normalCellPaint)
            drawCell(3, whiteFill, null, normalCellPaint)
          }
        }

        // Col 5: SPARE / GENERAL
        val spareName = day.spareGeneralStaff.getOrNull(r)
        drawCell(4, whiteFill, spareName, normalCellPaint)

        // Col 6: REST
        val restName = day.restStaff.getOrNull(r)
        drawCell(5, if (restName != null) restRowFill else whiteFill, restName, restCellPaint)

        // Col 7: ON LEAVE
        val leaveName = day.onLeaveStaff.getOrNull(r)
        drawCell(6, if (leaveName != null) leaveRowFill else whiteFill, leaveName, leaveCellPaint)

        // Subtle horizontal row divider across cols 2..7
        if (r < geom.totalRows - 1) {
          canvas.drawLine(colX[1], rowBottom, right, rowBottom, innerGridPaint)
        }
      }

      // Vertical column gridlines for this day block
      for (i in 1 until colX.lastIndex) {
        canvas.drawLine(colX[i], dayTop, colX[i], dayBottom, innerGridPaint)
      }

      // Bold divider separating day blocks
      canvas.drawLine(left, dayBottom, right, dayBottom, dayDividerPaint)
      y = dayBottom
    }

    // Crisp outer border around the full 7-day body
    canvas.drawRect(left, bodyTop, right, y, outerBorderPaint)

    // Compact single-page footer with week range & totals
    val footerY = pageHeight - marginBottom - 4f
    footerPaint.textAlign = Paint.Align.LEFT
    canvas.drawText(
      "PPIO Depot Weekly Roster • ${data.weekStartDate.format(shortDateFormatter)} – ${data.weekEndDate.format(shortDateFormatter)}",
      left,
      footerY,
      footerPaint
    )
    footerPaint.textAlign = Paint.Align.RIGHT
    canvas.drawText(
      "Assigned: ${data.totalAssignedSlots}  •  Rest: ${data.totalRestEntries}  •  On Leave: ${data.totalLeaveEntries}",
      right,
      footerY,
      footerPaint
    )
  }

  private fun textBaseline(top: Float, height: Float, paint: Paint): Float {
    val fm = paint.fontMetrics
    return top + (height - (fm.descent - fm.ascent)) / 2f - fm.ascent
  }

  private fun drawTwoLineCellText(
    canvas: Canvas,
    line1: String,
    line2: String,
    xCenter: Float,
    top: Float,
    height: Float,
    maxWidth: Float,
    paint1: Paint,
    paint2: Paint
  ) {
    val halfH = height / 2f
    drawFittedText(
      canvas = canvas,
      text = line1,
      x = xCenter,
      baselineY = textBaseline(top + 2f, halfH, paint1),
      maxWidth = maxWidth,
      basePaint = paint1,
      alignCenter = true
    )
    drawFittedText(
      canvas = canvas,
      text = line2,
      x = xCenter,
      baselineY = textBaseline(top + halfH - 2f, halfH, paint2),
      maxWidth = maxWidth,
      basePaint = paint2,
      alignCenter = true
    )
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
    if (display.isEmpty()) return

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
