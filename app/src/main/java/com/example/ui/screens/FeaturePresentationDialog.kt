package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.FeaturePresentationCatalog
import com.example.model.PresentationSlideSpec
import com.example.share.FeaturePptDownloadResult
import com.example.share.FeaturePresentationExporter
import com.example.ui.theme.DepotTeal
import com.example.ui.theme.GlassIconOrb
import com.example.ui.theme.GlassPillBadge
import com.example.ui.theme.GlassPopupSurface
import com.example.ui.theme.GlassRimHighlight
import com.example.ui.theme.GlassSurfaceBright
import com.example.ui.theme.GlassSurfaceMid
import com.example.ui.theme.GlassSurfaceSoft
import com.example.ui.theme.GlassTile
import com.example.ui.theme.NavyInk
import com.example.ui.theme.RailwayCobalt
import com.example.ui.theme.RailwayCobaltContainer
import com.example.ui.theme.RailwayCobaltOnContainer
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldContainer
import com.example.ui.theme.SignalEmeraldOnContainer
import com.example.ui.theme.liquidGlassAccent
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeaturePresentationDialog(
  appVersionLabel: String = "",
  onNotifyMessage: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val slides = remember(appVersionLabel) { FeaturePresentationCatalog.buildSlides(appVersionLabel) }

  var isExporting by remember { mutableStateOf(false) }
  var lastDownload by remember { mutableStateOf<FeaturePptDownloadResult?>(null) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = GlassPopupSurface,
      border = BorderStroke(1.dp, GlassRimHighlight),
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 12.dp, vertical = 20.dp)
        .widthIn(max = 820.dp)
        .testTag("feature_presentation_dialog")
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Header bar
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(GlassSurfaceBright)
            .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          GlassIconOrb(
            shape = RoundedCornerShape(14.dp),
            tintColor = RailwayCobaltContainer,
            modifier = Modifier.size(42.dp)
          ) {
            Icon(
              imageVector = Icons.Default.Slideshow,
              contentDescription = null,
              tint = RailwayCobalt
            )
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.ppt_dialog_title),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = stringResource(R.string.ppt_dialog_subtitle, slides.size),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .size(48.dp)
              .testTag("feature_ppt_close_btn")
          ) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = stringResource(R.string.ppt_close_cd)
            )
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Interactive Slide Deck Preview
        LazyColumn(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
          contentPadding = PaddingValues(14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          items(slides, key = { it.number }) { slide ->
            PresentationSlidePreviewCard(slide = slide, totalSlides = slides.size)
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Download / Open / Share Action Footer
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .background(GlassSurfaceBright)
            .padding(horizontal = 14.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          val downloaded = lastDownload
          if (downloaded != null) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = SignalEmeraldContainer.copy(alpha = 0.72f),
              border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.55f))
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Icon(
                  imageVector = Icons.Default.CheckCircle,
                  contentDescription = "PPT Downloaded",
                  tint = SignalEmeraldOnContainer,
                  modifier = Modifier.size(18.dp)
                )
                Text(
                  text = downloaded.fileName,
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.SemiBold,
                  color = SignalEmeraldOnContainer,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f)
                )
                TextButton(
                  onClick = {
                    val opened = FeaturePresentationExporter.openPpt(context, downloaded.savedUri)
                    if (!opened) {
                      onNotifyMessage("No PPT viewer app found. File saved in Downloads as ${downloaded.fileName}.")
                    }
                  },
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("feature_ppt_open_saved_btn")
                ) {
                  Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Open PPT", maxLines = 1, softWrap = false)
                }
              }
            }
          }

          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Button(
              onClick = {
                coroutineScope.launch {
                  isExporting = true
                  try {
                    val result = FeaturePresentationExporter.downloadPptToDevice(context, appVersionLabel)
                    lastDownload = result
                    val where = if (result.savedToPublicDownloads) "Downloads" else "app storage"
                    onNotifyMessage("Saved presentation to $where: ${result.fileName}")
                  } catch (e: Exception) {
                    onNotifyMessage("PPT download failed: ${e.localizedMessage ?: "Error"}")
                  } finally {
                    isExporting = false
                  }
                }
              },
              enabled = !isExporting,
              elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
              colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.White),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .weight(1.2f)
                .heightIn(min = 48.dp)
                .liquidGlassAccent(shape = RoundedCornerShape(14.dp))
                .testTag("feature_ppt_download_btn")
            ) {
              Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = if (isExporting) "Preparing…" else stringResource(R.string.ppt_download_button),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
              )
            }

            OutlinedButton(
              onClick = {
                coroutineScope.launch {
                  isExporting = true
                  try {
                    val (opened, file) = FeaturePresentationExporter.openPptDirect(context, appVersionLabel)
                    if (!opened) {
                      val dl = FeaturePresentationExporter.downloadPptToDevice(context, appVersionLabel)
                      lastDownload = dl
                      onNotifyMessage("No PowerPoint viewer app installed. Saved ${file.name} to Downloads.")
                    }
                  } catch (e: Exception) {
                    onNotifyMessage("Unable to open PPT: ${e.localizedMessage ?: "Error"}")
                  } finally {
                    isExporting = false
                  }
                }
              },
              enabled = !isExporting,
              colors = ButtonDefaults.outlinedButtonColors(containerColor = GlassSurfaceSoft),
              border = BorderStroke(1.dp, RailwayCobalt.copy(alpha = 0.5f)),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("feature_ppt_open_btn")
            ) {
              Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.ppt_open_button), maxLines = 1, softWrap = false)
            }

            OutlinedButton(
              onClick = {
                coroutineScope.launch {
                  isExporting = true
                  try {
                    val file = lastDownload?.cacheFile
                      ?: FeaturePresentationExporter.createPptFile(context, appVersionLabel)
                    FeaturePresentationExporter.sharePpt(context, file)
                  } catch (e: Exception) {
                    onNotifyMessage("Share failed: ${e.localizedMessage ?: "Error"}")
                  } finally {
                    isExporting = false
                  }
                }
              },
              enabled = !isExporting,
              colors = ButtonDefaults.outlinedButtonColors(containerColor = GlassSurfaceSoft),
              border = BorderStroke(1.dp, DepotTeal.copy(alpha = 0.5f)),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("feature_ppt_share_btn")
            ) {
              Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.ppt_share_button), maxLines = 1, softWrap = false)
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresentationSlidePreviewCard(
  slide: PresentationSlideSpec,
  totalSlides: Int
) {
  GlassTile(
    shape = RoundedCornerShape(18.dp),
    topColor = if (slide.isHeroTitleSlide) RailwayCobaltContainer.copy(alpha = 0.85f) else GlassSurfaceBright,
    bottomColor = GlassSurfaceMid
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        GlassPillBadge(
          text = slide.sectionTag.uppercase(),
          tintColor = RailwayCobaltContainer.copy(alpha = 0.72f),
          textColor = RailwayCobaltOnContainer,
          borderColor = RailwayCobalt
        )
        Text(
          text = "Slide ${slide.number}/$totalSlides",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = NavyInk
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = slide.title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface
        )
        Text(
          text = slide.subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      if (slide.heroSummary.isNotBlank()) {
        Text(
          text = slide.heroSummary,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface
        )
      }

      if (slide.kpis.isNotEmpty()) {
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          slide.kpis.forEach { kpi ->
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = GlassSurfaceSoft,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
              Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                Text(
                  text = kpi.value,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = RailwayCobalt
                )
                Text(
                  text = kpi.label,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }
      }

      slide.cards.forEach { card ->
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(GlassSurfaceSoft)
            .padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Text(
            text = card.title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = RailwayCobalt
          )
          card.bullets.forEach { (lead, body) ->
            Text(
              text = buildAnnotatedString {
                append("• ")
                if (lead.isNotBlank()) {
                  withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = NavyInk)) {
                    append("$lead ")
                  }
                }
                append(body)
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface
            )
          }
        }
      }

      if (slide.steps.isNotEmpty()) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SignalEmeraldContainer.copy(alpha = 0.40f))
            .padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          if (slide.stepsTitle.isNotBlank()) {
            Text(
              text = slide.stepsTitle,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = SignalEmeraldOnContainer
            )
          }
          slide.steps.forEach { step ->
            Text(
              text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = SignalEmeraldOnContainer)) {
                  append("${step.title}: ")
                }
                append(step.description)
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface
            )
          }
        }
      }
    }
  }
}
