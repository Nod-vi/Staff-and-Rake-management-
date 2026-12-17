package com.example.share

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.FeaturePresentationCatalog
import com.example.model.PresentationSlideCard
import com.example.model.PresentationSlideSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class FeaturePptDownloadResult(
  val fileName: String,
  val savedUri: Uri,
  val savedToPublicDownloads: Boolean,
  val cacheFile: File
)

/**
 * Generates an executive 16:9 PowerPoint (.pptx) presentation directly from [FeaturePresentationCatalog]
 * and supports downloading to Downloads, opening in PowerPoint/Slides viewers, and sharing.
 */
object FeaturePresentationExporter {

  const val PPTX_MIME_TYPE =
    "application/vnd.openxmlformats-officedocument.presentationml.presentation"

  private const val SLIDE_W = 12192000L // 13.333 in (16:9 widescreen)
  private const val SLIDE_H = 6858000L  // 7.5 in
  private const val INCH = 914400.0

  private const val NAVY_DARK = "0F172A"
  private const val NAVY_PRIMARY = "1E3A8A"
  private const val COBALT = "2563EB"
  private const val AMBER = "D97706"
  private const val BG_LIGHT = "F8FAFC"
  private const val CARD_WHITE = "FFFFFF"
  private const val CARD_TINT_BLUE = "EFF6FF"
  private const val CARD_TINT_EMERALD = "ECFDF5"
  private const val BORDER_SLATE = "CBD5E1"
  private const val TEXT_DARK = "0F172A"
  private const val TEXT_BODY = "334155"
  private const val TEXT_MUTED = "64748B"
  private const val WHITE = "FFFFFF"
  private const val LIGHT_BLUE_TEXT = "BFDBFE"
  private const val FOOTER_BG = "E2E8F0"

  suspend fun createPptFile(
    context: Context,
    appVersionLabel: String = ""
  ): File = withContext(Dispatchers.IO) {
    val dir = File(context.cacheDir, "shared_duties").apply { mkdirs() }
    val outFile = File(dir, FeaturePresentationCatalog.FILE_NAME)
    val bytes = buildPptxBytes(appVersionLabel)
    FileOutputStream(outFile).use { fos ->
      fos.write(bytes)
    }
    outFile
  }

  suspend fun downloadPptToDevice(
    context: Context,
    appVersionLabel: String = ""
  ): FeaturePptDownloadResult = withContext(Dispatchers.IO) {
    val cacheFile = createPptFile(context, appVersionLabel)
    val fileName = cacheFile.name

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val resolver = context.contentResolver
      val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
        put(MediaStore.Downloads.MIME_TYPE, PPTX_MIME_TYPE)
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
          return@withContext FeaturePptDownloadResult(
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
    FeaturePptDownloadResult(
      fileName = fileName,
      savedUri = fallbackUri,
      savedToPublicDownloads = false,
      cacheFile = cacheFile
    )
  }

  fun getShareUri(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

  fun openPpt(context: Context, pptUri: Uri): Boolean {
    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(pptUri, PPTX_MIME_TYPE)
      clipData = ClipData.newRawUri("PPIO Roster Features Presentation", pptUri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return try {
      context.startActivity(Intent.createChooser(viewIntent, "Open PowerPoint Presentation"))
      true
    } catch (_: ActivityNotFoundException) {
      false
    }
  }

  suspend fun openPptDirect(
    context: Context,
    appVersionLabel: String = ""
  ): Pair<Boolean, File> {
    val cacheFile = createPptFile(context, appVersionLabel)
    val uri = getShareUri(context, cacheFile)
    return openPpt(context, uri) to cacheFile
  }

  fun sharePpt(context: Context, file: File) {
    val uri = getShareUri(context, file)
    DailyDutiesExporter.launchFileShare(
      context = context,
      fileUri = uri,
      mimeType = PPTX_MIME_TYPE,
      captionText = "PPIO Roster — Official Executive Features Presentation (${FeaturePresentationCatalog.buildSlides().size} slides)",
      chooserTitle = "Share PPIO Roster Presentation (.pptx)"
    )
  }

  fun buildPptxBytes(appVersionLabel: String = ""): ByteArray {
    val slides = FeaturePresentationCatalog.buildSlides(appVersionLabel)
    val slideXmls = slides.map { spec -> buildSlideXml(spec, slides.size) }

    val entries = linkedMapOf<String, String>()
    entries["[Content_Types].xml"] = buildContentTypesXml(slides.size)
    entries["_rels/.rels"] = ROOT_RELS_XML
    entries["ppt/presentation.xml"] = buildPresentationXml(slides.size)
    entries["ppt/_rels/presentation.xml.rels"] = buildPresentationRelsXml(slides.size)
    entries["ppt/slideMasters/slideMaster1.xml"] = SLIDE_MASTER_XML
    entries["ppt/slideMasters/_rels/slideMaster1.xml.rels"] = SLIDE_MASTER_RELS_XML
    entries["ppt/slideLayouts/slideLayout1.xml"] = SLIDE_LAYOUT_XML
    entries["ppt/slideLayouts/_rels/slideLayout1.xml.rels"] = SLIDE_LAYOUT_RELS_XML
    entries["ppt/theme/theme1.xml"] = THEME_XML
    entries["ppt/presProps.xml"] = PRES_PROPS_XML
    entries["ppt/viewProps.xml"] = VIEW_PROPS_XML
    entries["ppt/tableStyles.xml"] = TABLE_STYLES_XML

    slideXmls.forEachIndexed { idx, xml ->
      entries["ppt/slides/slide${idx + 1}.xml"] = xml
      entries["ppt/slides/_rels/slide${idx + 1}.xml.rels"] = SLIDE_ITEM_RELS_XML
    }

    val baos = ByteArrayOutputStream()
    ZipOutputStream(baos).use { zos ->
      entries.forEach { (path, xml) ->
        zos.putNextEntry(ZipEntry(path))
        zos.write(xml.toByteArray(StandardCharsets.UTF_8))
        zos.closeEntry()
      }
    }
    return baos.toByteArray()
  }

  private fun buildSlideXml(spec: PresentationSlideSpec, totalSlides: Int): String {
    val b = OoxmlSlideBuilder(if (spec.isHeroTitleSlide) NAVY_DARK else BG_LIGHT)

    if (spec.isHeroTitleSlide) {
      b.addRect(0.0, 0.0, 0.28, 7.5, fill = COBALT)
      b.addRect(0.28, 0.0, 0.08, 7.5, fill = AMBER)
      b.addTextBox(
        0.95, 1.05, 8.8, 0.42,
        listOf(OoxmlPara(spec.sectionTag, sizePt = 12.5, bold = true, color = LIGHT_BLUE_TEXT, spaceAfterPt = 0)),
        anchor = "ctr", fill = NAVY_PRIMARY, lineColor = COBALT, linePt = 1.0, rounded = true, radius = 50000
      )
      b.addTextBox(
        0.95, 1.80, 11.4, 1.45,
        listOf(
          OoxmlPara(spec.title, sizePt = 46.0, bold = true, color = WHITE, spaceAfterPt = 6),
          OoxmlPara(spec.subtitle, sizePt = 23.0, bold = true, color = LIGHT_BLUE_TEXT, spaceAfterPt = 0)
        ),
        anchor = "t", marginLrIn = 0.0, marginTbIn = 0.0
      )
      b.addTextBox(
        0.95, 3.45, 11.2, 0.85,
        listOf(OoxmlPara(spec.heroSummary, sizePt = 15.0, color = "CBD5E1", lineSpcPct = 125)),
        anchor = "t", marginLrIn = 0.0, marginTbIn = 0.0
      )
      spec.cards.take(4).forEachIndexed { idx, card ->
        val hx = 0.95 + idx * 2.95
        b.addRect(hx, 4.75, 2.75, 1.45, fill = "1E293B", lineColor = card.accentHex, linePt = 1.5, rounded = true, radius = 35000)
        b.addRect(hx, 4.75, 2.75, 0.10, fill = card.accentHex)
        val desc = card.bullets.firstOrNull()?.second.orEmpty()
        b.addTextBox(
          hx + 0.12, 4.95, 2.51, 1.15,
          listOf(
            OoxmlPara(card.title, sizePt = 14.0, bold = true, color = WHITE, spaceAfterPt = 6),
            OoxmlPara(desc, sizePt = 11.5, color = "CBD5E1", lineSpcPct = 120)
          ),
          anchor = "t", marginLrIn = 0.04, marginTbIn = 0.02
        )
      }
      b.addTextBox(
        0.95, 6.68, 11.4, 0.40,
        listOf(OoxmlPara("Prepared for Presentation to Higher Railway Officials  |  Real-Time Firebase Cloud Backend  |  Android Jetpack Compose", sizePt = 11.5, color = "94A3B8")),
        anchor = "ctr", marginLrIn = 0.0, marginTbIn = 0.0
      )
      return b.toXml()
    }

    // Standard Content Slide Header & Footer
    b.addHeaderFooter(spec.number, totalSlides, spec.sectionTag, spec.title, spec.subtitle)

    var contentTop = 1.42
    if (spec.kpis.isNotEmpty()) {
      val count = spec.kpis.size.coerceAtLeast(1)
      val gap = 0.20
      val totalW = 12.23
      val cardW = (totalW - gap * (count - 1)) / count
      spec.kpis.forEachIndexed { idx, kpi ->
        val kx = 0.55 + idx * (cardW + gap)
        b.addRect(kx, contentTop, cardW, 1.38, fill = CARD_WHITE, lineColor = BORDER_SLATE, linePt = 1.0, rounded = true, radius = 30000)
        b.addRect(kx, contentTop, cardW, 0.08, fill = kpi.accentHex)
        b.addTextBox(
          kx + 0.12, contentTop + 0.14, cardW - 0.24, 1.15,
          listOf(
            OoxmlPara(kpi.value, sizePt = 22.0, bold = true, color = kpi.accentHex, spaceAfterPt = 4),
            OoxmlPara(kpi.label, sizePt = 11.0, color = TEXT_BODY, lineSpcPct = 115)
          ),
          anchor = "t", marginLrIn = 0.04, marginTbIn = 0.02
        )
      }
      contentTop += 1.63
    }

    val footerTop = 6.90
    val hasSteps = spec.steps.isNotEmpty()
    val stepsAreaH = if (hasSteps) 2.52 else 0.0
    val cardsBottom = if (hasSteps) footerTop - stepsAreaH - 0.16 else footerTop
    val cardsAvailH = (cardsBottom - contentTop).coerceAtLeast(1.8)

    when (spec.cards.size) {
      1 -> {
        addCard(b, 0.55, contentTop, 12.23, cardsAvailH, spec.cards[0])
      }
      2 -> {
        addCard(b, 0.55, contentTop, 5.98, cardsAvailH, spec.cards[0])
        addCard(b, 6.75, contentTop, 6.03, cardsAvailH, spec.cards[1])
      }
      3 -> {
        val w = 3.92
        val gap = 0.23
        spec.cards.forEachIndexed { idx, c ->
          addCard(b, 0.55 + idx * (w + gap), contentTop, w, cardsAvailH, c)
        }
      }
      else -> {
        val cards = spec.cards
        val gapY = 0.18
        val rowH = (cardsAvailH - gapY) / 2.0
        val colW = 6.00
        val gapX = 0.23
        cards.take(4).forEachIndexed { idx, c ->
          val col = idx % 2
          val row = idx / 2
          addCard(b, 0.55 + col * (colW + gapX), contentTop + row * (rowH + gapY), colW, rowH, c)
        }
      }
    }

    if (hasSteps) {
      val sy = cardsBottom + 0.16
      val sh = footerTop - sy
      val boxFill = if (spec.stepsHighlightTint) CARD_TINT_EMERALD else CARD_TINT_BLUE
      val boxBorder = if (spec.stepsHighlightTint) "059669" else COBALT
      val titleColor = if (spec.stepsHighlightTint) "065F46" else NAVY_PRIMARY
      b.addRect(0.55, sy, 12.23, sh, fill = boxFill, lineColor = boxBorder, linePt = 1.2, rounded = true, radius = 30000)
      if (spec.stepsTitle.isNotBlank()) {
        b.addTextBox(
          0.76, sy + 0.10, 11.8, 0.36,
          listOf(OoxmlPara(spec.stepsTitle, sizePt = 14.0, bold = true, color = titleColor)),
          anchor = "ctr", marginLrIn = 0.0, marginTbIn = 0.0
        )
      }
      val stepCount = spec.steps.size.coerceAtLeast(1)
      val stepGap = 0.16
      val innerW = 11.80
      val stepW = (innerW - stepGap * (stepCount - 1)) / stepCount
      val stepY = sy + 0.56
      val stepH = (sh - 0.72).coerceAtLeast(1.1)
      spec.steps.forEachIndexed { idx, st ->
        val sx = 0.76 + idx * (stepW + stepGap)
        b.addRect(sx, stepY, stepW, stepH, fill = CARD_WHITE, lineColor = st.accentHex, linePt = 1.2, rounded = true, radius = 25000)
        b.addRect(sx, stepY, stepW, 0.08, fill = st.accentHex)
        val alignCenter = st.description.length <= 28
        b.addTextBox(
          sx + 0.06, stepY + 0.14, stepW - 0.12, stepH - 0.22,
          listOf(
            OoxmlPara(st.title, sizePt = 12.0, bold = true, color = st.accentHex, align = if (alignCenter) "ctr" else "l", spaceAfterPt = 6),
            OoxmlPara(st.description, sizePt = 10.8, color = TEXT_BODY, align = if (alignCenter) "ctr" else "l", lineSpcPct = 116)
          ),
          anchor = if (alignCenter) "ctr" else "t", marginLrIn = 0.04, marginTbIn = 0.02
        )
      }
    }

    return b.toXml()
  }

  private fun addCard(
    b: OoxmlSlideBuilder,
    x: Double,
    y: Double,
    w: Double,
    h: Double,
    card: PresentationSlideCard
  ) {
    b.addRect(x, y, w, h, fill = CARD_WHITE, lineColor = BORDER_SLATE, linePt = 1.0, rounded = true, radius = 30000)
    b.addRect(x, y, 0.09, h, fill = card.accentHex)
    val paras = buildList {
      add(OoxmlPara(card.title, sizePt = 14.5, bold = true, color = NAVY_DARK, spaceAfterPt = 6))
      card.bullets.forEach { (lead, rest) ->
        if (lead.isNotBlank()) {
          add(
            OoxmlPara(
              text = "",
              runs = listOf(
                OoxmlRun("$lead ", sizePt = 11.6, bold = true, color = TEXT_DARK),
                OoxmlRun(rest, sizePt = 11.6, bold = false, color = TEXT_BODY)
              ),
              bullet = true,
              spaceAfterPt = 5,
              lineSpcPct = 115
            )
          )
        } else {
          add(OoxmlPara(rest, sizePt = 11.6, color = TEXT_BODY, bullet = true, spaceAfterPt = 5, lineSpcPct = 115))
        }
      }
    }
    b.addTextBox(x + 0.16, y + 0.10, w - 0.24, h - 0.18, paras, anchor = "t", marginLrIn = 0.08, marginTbIn = 0.04)
  }

  private data class OoxmlRun(
    val text: String,
    val sizePt: Double = 14.0,
    val bold: Boolean = false,
    val color: String = TEXT_BODY
  )

  private data class OoxmlPara(
    val text: String,
    val sizePt: Double = 14.0,
    val bold: Boolean = false,
    val color: String = TEXT_BODY,
    val align: String = "l",
    val spaceAfterPt: Int = 4,
    val bullet: Boolean = false,
    val lineSpcPct: Int = 118,
    val runs: List<OoxmlRun>? = null
  )

  private class OoxmlSlideBuilder(private val bgColor: String) {
    private val shapes = mutableListOf<String>()
    private var nextId = 2

    private fun emu(inches: Double): Long = kotlin.math.round(inches * INCH).toLong()

    fun addRect(
      x: Double,
      y: Double,
      w: Double,
      h: Double,
      fill: String? = null,
      lineColor: String? = null,
      linePt: Double = 1.0,
      rounded: Boolean = false,
      radius: Int = 45000
    ) {
      val sid = nextId++
      val prst = if (rounded) "roundRect" else "rect"
      val avLst = if (rounded) """<a:avLst><a:gd name="adj" fmla="val $radius"/></a:avLst>""" else "<a:avLst/>"
      val fillXml = if (fill != null) """<a:solidFill><a:srgbClr val="$fill"/></a:solidFill>""" else "<a:noFill/>"
      val lnXml = if (lineColor != null) {
        """<a:ln w="${(linePt * 12700).toInt()}"><a:solidFill><a:srgbClr val="$lineColor"/></a:solidFill></a:ln>"""
      } else {
        "<a:ln><a:noFill/></a:ln>"
      }
      shapes.add(
        """
        <p:sp>
          <p:nvSpPr>
            <p:cNvPr id="$sid" name="Shape$sid"/>
            <p:cNvSpPr/>
            <p:nvPr/>
          </p:nvSpPr>
          <p:spPr>
            <a:xfrm><a:off x="${emu(x)}" y="${emu(y)}"/><a:ext cx="${emu(w)}" cy="${emu(h)}"/></a:xfrm>
            <a:prstGeom prst="$prst">$avLst</a:prstGeom>
            $fillXml
            $lnXml
          </p:spPr>
          <p:txBody><a:bodyPr/><a:lstStyle/><a:p><a:endParaRPr lang="en-US"/></a:p></p:txBody>
        </p:sp>
        """.trimIndent()
      )
    }

    fun addTextBox(
      x: Double,
      y: Double,
      w: Double,
      h: Double,
      paragraphs: List<OoxmlPara>,
      anchor: String = "t",
      marginLrIn: Double = 0.08,
      marginTbIn: Double = 0.04,
      fill: String? = null,
      lineColor: String? = null,
      linePt: Double = 1.0,
      rounded: Boolean = false,
      radius: Int = 40000
    ) {
      val sid = nextId++
      val prst = if (rounded) "roundRect" else "rect"
      val avLst = if (rounded) """<a:avLst><a:gd name="adj" fmla="val $radius"/></a:avLst>""" else "<a:avLst/>"
      val fillXml = if (fill != null) """<a:solidFill><a:srgbClr val="$fill"/></a:solidFill>""" else "<a:noFill/>"
      val lnXml = if (lineColor != null) {
        """<a:ln w="${(linePt * 12700).toInt()}"><a:solidFill><a:srgbClr val="$lineColor"/></a:solidFill></a:ln>"""
      } else {
        "<a:ln><a:noFill/></a:ln>"
      }

      val parasXml = paragraphs.joinToString("") { p ->
        val buXml = if (p.bullet) """<a:buChar char="•"/>""" else "<a:buNone/>"
        val marL = if (p.bullet) """ marL="228600" indent="-171450"""" else ""
        val pPr =
          """<a:pPr algn="${p.align}"$marL><a:lnSpc><a:spcPct val="${p.lineSpcPct * 1000}"/></a:lnSpc><a:spcAft><a:spcPts val="${p.spaceAfterPt * 100}"/></a:spcAft>$buXml</a:pPr>"""
        val runs = p.runs ?: listOf(OoxmlRun(p.text, p.sizePt, p.bold, p.color))
        val runsXml = runs.joinToString("") { r ->
          val sz = (r.sizePt * 100).toInt()
          val b = if (r.bold) "1" else "0"
          """<a:r><a:rPr lang="en-US" sz="$sz" b="$b" dirty="0"><a:solidFill><a:srgbClr val="${r.color}"/></a:solidFill><a:latin typeface="Calibri"/><a:ea typeface="Calibri"/><a:cs typeface="Calibri"/></a:rPr><a:t>${escapeXml(r.text)}</a:t></a:r>"""
        }
        "<a:p>$pPr$runsXml</a:p>"
      }

      val bodyPr =
        """<a:bodyPr wrap="square" lIns="${emu(marginLrIn)}" rIns="${emu(marginLrIn)}" tIns="${emu(marginTbIn)}" bIns="${emu(marginTbIn)}" anchor="$anchor"/>"""

      shapes.add(
        """
        <p:sp>
          <p:nvSpPr>
            <p:cNvPr id="$sid" name="TextBox$sid"/>
            <p:cNvSpPr txBox="1"/>
            <p:nvPr/>
          </p:nvSpPr>
          <p:spPr>
            <a:xfrm><a:off x="${emu(x)}" y="${emu(y)}"/><a:ext cx="${emu(w)}" cy="${emu(h)}"/></a:xfrm>
            <a:prstGeom prst="$prst">$avLst</a:prstGeom>
            $fillXml
            $lnXml
          </p:spPr>
          <p:txBody>
            $bodyPr
            <a:lstStyle/>
            $parasXml
          </p:txBody>
        </p:sp>
        """.trimIndent()
      )
    }

    fun addHeaderFooter(slideNum: Int, totalSlides: Int, sectionTag: String, title: String, subtitle: String) {
      addRect(0.0, 0.0, 13.333, 1.15, fill = NAVY_DARK)
      addRect(0.0, 1.15, 13.333, 0.05, fill = COBALT)
      addTextBox(
        0.55, 0.14, 4.0, 0.28,
        listOf(OoxmlPara(sectionTag.uppercase(), sizePt = 9.5, bold = true, color = LIGHT_BLUE_TEXT, spaceAfterPt = 0)),
        anchor = "ctr", marginLrIn = 0.0, marginTbIn = 0.0
      )
      addTextBox(
        0.55, 0.36, 11.0, 0.45,
        listOf(OoxmlPara(title, sizePt = 23.0, bold = true, color = WHITE, spaceAfterPt = 0)),
        anchor = "ctr", marginLrIn = 0.0, marginTbIn = 0.0
      )
      addTextBox(
        0.55, 0.80, 11.8, 0.30,
        listOf(OoxmlPara(subtitle, sizePt = 12.0, color = LIGHT_BLUE_TEXT, spaceAfterPt = 0)),
        anchor = "ctr", marginLrIn = 0.0, marginTbIn = 0.0
      )
      addTextBox(
        10.65, 0.20, 2.15, 0.36,
        listOf(OoxmlPara("PPIO ROSTER APP", sizePt = 10.0, bold = true, color = WHITE, align = "ctr", spaceAfterPt = 0)),
        anchor = "ctr", fill = NAVY_PRIMARY, lineColor = COBALT, linePt = 1.0, rounded = true, radius = 50000
      )
      addRect(0.0, 7.12, 13.333, 0.38, fill = FOOTER_BG)
      addTextBox(
        0.55, 7.14, 9.5, 0.32,
        listOf(OoxmlPara(FeaturePresentationCatalog.FOOTER_TEXT, sizePt = 10.0, color = TEXT_MUTED, spaceAfterPt = 0)),
        anchor = "ctr", marginLrIn = 0.0, marginTbIn = 0.0
      )
      addTextBox(
        11.2, 7.14, 1.58, 0.32,
        listOf(OoxmlPara("Slide $slideNum of $totalSlides", sizePt = 10.0, bold = true, color = NAVY_PRIMARY, align = "r", spaceAfterPt = 0)),
        anchor = "ctr", marginLrIn = 0.0, marginTbIn = 0.0
      )
    }

    fun toXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
       xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
       xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld>
    <p:bg>
      <p:bgPr>
        <a:solidFill><a:srgbClr val="$bgColor"/></a:solidFill>
        <a:effectLst/>
      </p:bgPr>
    </p:bg>
    <p:spTree>
      <p:nvGrpSpPr>
        <p:cNvPr id="1" name=""/>
        <p:cNvGrpSpPr/>
        <p:nvPr/>
      </p:nvGrpSpPr>
      <p:grpSpPr>
        <a:xfrm>
          <a:off x="0" y="0"/><a:ext cx="0" cy="0"/>
          <a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/>
        </a:xfrm>
      </p:grpSpPr>
      ${shapes.joinToString("\n")}
    </p:spTree>
  </p:cSld>
  <p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr>
</p:sld>"""
  }

  private fun escapeXml(input: String): String = buildString(input.length) {
    input.forEach { ch ->
      when (ch) {
        '&' -> append("&amp;")
        '<' -> append("&lt;")
        '>' -> append("&gt;")
        '"' -> append("&quot;")
        '\'' -> append("&apos;")
        else -> append(ch)
      }
    }
  }

  private fun buildContentTypesXml(slideCount: Int): String {
    val overrides = (1..slideCount).joinToString("\n") { i ->
      """  <Override PartName="/ppt/slides/slide$i.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>"""
    }
    return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-officedocument.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
  <Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/>
  <Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/>
  <Override PartName="/ppt/theme/theme1.xml" ContentType="application/vnd.openxmlformats-officedocument.theme+xml"/>
  <Override PartName="/ppt/presProps.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presProps+xml"/>
  <Override PartName="/ppt/viewProps.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.viewProps+xml"/>
  <Override PartName="/ppt/tableStyles.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.tableStyles+xml"/>
$overrides
</Types>"""
  }

  private fun buildPresentationXml(slideCount: Int): String {
    val sldIds = (1..slideCount).joinToString("\n") { i ->
      """    <p:sldId id="${255 + i}" r:id="rId${i + 1}"/>"""
    }
    return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
                xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                saveSubsetFonts="1">
  <p:sldMasterIdLst>
    <p:sldMasterId id="2147483648" r:id="rId1"/>
  </p:sldMasterIdLst>
  <p:sldIdLst>
$sldIds
  </p:sldIdLst>
  <p:sldSz cx="$SLIDE_W" cy="$SLIDE_H"/>
  <p:notesSz cx="$SLIDE_H" cy="$SLIDE_W"/>
</p:presentation>"""
  }

  private fun buildPresentationRelsXml(slideCount: Int): String {
    val slideRels = (1..slideCount).joinToString("\n") { i ->
      """  <Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide$i.xml"/>"""
    }
    return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/>
$slideRels
  <Relationship Id="rId${slideCount + 2}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/presProps" Target="presProps.xml"/>
  <Relationship Id="rId${slideCount + 3}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/viewProps" Target="viewProps.xml"/>
  <Relationship Id="rId${slideCount + 4}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/tableStyles" Target="tableStyles.xml"/>
</Relationships>"""
  }

  private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""

  private const val SLIDE_MASTER_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldMaster xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
             xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
             xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld>
    <p:bg><p:bgRef idx="1001"><a:schemeClr val="bg1"/></p:bgRef></p:bg>
    <p:spTree>
      <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
      <p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr>
    </p:spTree>
  </p:cSld>
  <p:clrMap bg1="lt1" tx1="dk1" bg2="lt2" tx2="dk2" accent1="accent1" accent2="accent2" accent3="accent3" accent4="accent4" accent5="accent5" accent6="accent6" hlink="hlink" folHlink="folHlink"/>
  <p:sldLayoutIdLst>
    <p:sldLayoutId id="2147483649" r:id="rId1"/>
  </p:sldLayoutIdLst>
</p:sldMaster>"""

  private const val SLIDE_MASTER_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="../theme/theme1.xml"/>
</Relationships>"""

  private const val SLIDE_LAYOUT_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldLayout xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
             xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
             xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
             type="blank" preserve="1">
  <p:cSld name="Blank">
    <p:spTree>
      <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
      <p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr>
    </p:spTree>
  </p:cSld>
  <p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr>
</p:sldLayout>"""

  private const val SLIDE_LAYOUT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/>
</Relationships>"""

  private const val SLIDE_ITEM_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
</Relationships>"""

  private const val THEME_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" name="RailwayExecutiveTheme">
  <a:themeElements>
    <a:clrScheme name="Railway">
      <a:dk1><a:srgbClr val="0F172A"/></a:dk1>
      <a:lt1><a:srgbClr val="FFFFFF"/></a:lt1>
      <a:dk2><a:srgbClr val="1E3A8A"/></a:dk2>
      <a:lt2><a:srgbClr val="F8FAFC"/></a:lt2>
      <a:accent1><a:srgbClr val="2563EB"/></a:accent1>
      <a:accent2><a:srgbClr val="0D9488"/></a:accent2>
      <a:accent3><a:srgbClr val="059669"/></a:accent3>
      <a:accent4><a:srgbClr val="D97706"/></a:accent4>
      <a:accent5><a:srgbClr val="DC2626"/></a:accent5>
      <a:accent6><a:srgbClr val="475569"/></a:accent6>
      <a:hlink><a:srgbClr val="2563EB"/></a:hlink>
      <a:folHlink><a:srgbClr val="1E3A8A"/></a:folHlink>
    </a:clrScheme>
    <a:fontScheme name="Calibri">
      <a:majorFont><a:latin typeface="Calibri"/><a:ea typeface=""/><a:cs typeface=""/></a:majorFont>
      <a:minorFont><a:latin typeface="Calibri"/><a:ea typeface=""/><a:cs typeface=""/></a:minorFont>
    </a:fontScheme>
    <a:fmtScheme name="Office">
      <a:fillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill><a:solidFill><a:schemeClr val="phClr"/></a:solidFill><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:fillStyleLst>
      <a:lnStyleLst><a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln><a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln><a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln></a:lnStyleLst>
      <a:effectStyleLst><a:effectStyle><a:effectLst/></a:effectStyle><a:effectStyle><a:effectLst/></a:effectStyle><a:effectStyle><a:effectLst/></a:effectStyle></a:effectStyleLst>
      <a:bgFillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill><a:solidFill><a:schemeClr val="phClr"/></a:solidFill><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:bgFillStyleLst>
    </a:fmtScheme>
  </a:themeElements>
</a:theme>"""

  private const val PRES_PROPS_XML =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><p:presProps xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"/>"""

  private const val VIEW_PROPS_XML =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><p:viewProps xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"/>"""

  private const val TABLE_STYLES_XML =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><a:tblStyleLst xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" def="{5C22544A-7EE6-4342-B048-85BDC9FD1C3A}"/>"""
}
