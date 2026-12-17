package com.example.share

import com.example.model.FeaturePresentationCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

class FeaturePresentationExporterTest {

  @Test
  fun catalogContainsAllCoreSlidesAndVersionLabel() {
    val slides = FeaturePresentationCatalog.buildSlides("2.5")
    assertTrue("Expected at least 10 slides", slides.size >= 10)
    assertEquals(1, slides.first().number)
    assertTrue(slides.first().subtitle.contains("v2.5"))
    slides.forEachIndexed { index, slide ->
      assertEquals(index + 1, slide.number)
      assertTrue("Slide ${slide.number} title must not be blank", slide.title.isNotBlank())
      assertTrue("Slide ${slide.number} subtitle must not be blank", slide.subtitle.isNotBlank())
    }
    val allText = slides.joinToString("\n") { s ->
      buildString {
        appendLine(s.title)
        appendLine(s.subtitle)
        appendLine(s.heroSummary)
        s.cards.forEach { card ->
          appendLine(card.title)
          card.bullets.forEach { (lead, body) -> appendLine("$lead $body") }
        }
        s.steps.forEach { step -> appendLine("${step.title} ${step.description}") }
      }
    }
    assertTrue(allText.contains("Job Cards"))
    assertTrue(allText.contains("Online Defect"))
    assertTrue(allText.contains("Rake"))
    assertTrue(allText.contains("PPT"))
  }

  @Test
  fun generatedPptxArchiveHasValidStructureAndWellFormedXml() {
    val bytes = FeaturePresentationExporter.buildPptxBytes("2.5")
    assertTrue("Generated PPTX should be non-empty", bytes.size > 4096)

    val entries = linkedMapOf<String, ByteArray>()
    ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        if (!entry.isDirectory) {
          entries[entry.name] = zis.readBytes()
        }
        zis.closeEntry()
        entry = zis.nextEntry
      }
    }

    val expectedSlides = FeaturePresentationCatalog.buildSlides("2.5").size
    assertTrue(entries.containsKey("[Content_Types].xml"))
    assertTrue(entries.containsKey("_rels/.rels"))
    assertTrue(entries.containsKey("ppt/presentation.xml"))
    assertTrue(entries.containsKey("ppt/_rels/presentation.xml.rels"))
    assertTrue(entries.containsKey("ppt/slideMasters/slideMaster1.xml"))
    assertTrue(entries.containsKey("ppt/slideLayouts/slideLayout1.xml"))
    for (i in 1..expectedSlides) {
      assertTrue("Missing slide$i.xml", entries.containsKey("ppt/slides/slide$i.xml"))
      assertTrue("Missing slide$i.xml.rels", entries.containsKey("ppt/slides/_rels/slide$i.xml.rels"))
    }

    val factory = DocumentBuilderFactory.newInstance().apply {
      isNamespaceAware = true
    }
    val builder = factory.newDocumentBuilder()
    entries.forEach { (name, content) ->
      if (name.endsWith(".xml") || name.endsWith(".rels")) {
        val doc = builder.parse(ByteArrayInputStream(content))
        assertTrue("Expected root element in $name", doc.documentElement != null)
      }
    }

    val slide1Xml = entries.getValue("ppt/slides/slide1.xml").toString(Charsets.UTF_8)
    assertTrue(slide1Xml.contains("PPIO Roster"))
    assertTrue(slide1Xml.contains("v2.5"))
  }
}
