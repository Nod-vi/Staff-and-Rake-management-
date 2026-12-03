package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.share.DefectPhotoCodec
import com.example.ui.theme.DepotTeal
import com.example.ui.theme.DepotTealContainer
import com.example.ui.theme.DepotTealOnContainer
import com.example.ui.theme.GlassPillBadge
import com.example.ui.theme.GlassSurfaceSoft
import com.example.ui.theme.RailwayCobalt
import com.example.ui.theme.SignalCrimson

@Composable
fun DefectPhotoAttachmentSection(
  photos: List<String>,
  isProcessing: Boolean,
  enabled: Boolean,
  onCaptureCamera: () -> Unit,
  onPickGallery: () -> Unit,
  onRemovePhoto: (Int) -> Unit,
  onPreviewPhoto: (Int) -> Unit,
  modifier: Modifier = Modifier
) {
  val canAddMore = enabled && !isProcessing && photos.size < DefectPhotoCodec.MAX_DEFECT_PHOTOS

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = GlassSurfaceSoft,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    modifier = modifier.fillMaxWidth()
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.defect_attach_photos_title),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = stringResource(
              R.string.defect_attach_photos_subtitle,
              DefectPhotoCodec.MAX_DEFECT_PHOTOS,
              photos.size
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        if (photos.isNotEmpty()) {
          GlassPillBadge(
            text = "${photos.size}/${DefectPhotoCodec.MAX_DEFECT_PHOTOS}",
            tintColor = DepotTealContainer.copy(alpha = 0.85f),
            textColor = DepotTealOnContainer,
            borderColor = DepotTeal
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedButton(
          onClick = onCaptureCamera,
          enabled = canAddMore,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, if (canAddMore) RailwayCobalt else MaterialTheme.colorScheme.outlineVariant),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("defect_attach_camera_btn")
        ) {
          Icon(
            imageVector = Icons.Filled.PhotoCamera,
            contentDescription = null,
            tint = if (canAddMore) RailwayCobalt else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.defect_attach_camera_button),
            fontWeight = FontWeight.SemiBold,
            color = if (canAddMore) RailwayCobalt else MaterialTheme.colorScheme.onSurfaceVariant
          )
        }

        OutlinedButton(
          onClick = onPickGallery,
          enabled = canAddMore,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, if (canAddMore) DepotTeal else MaterialTheme.colorScheme.outlineVariant),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("defect_attach_gallery_btn")
        ) {
          Icon(
            imageVector = Icons.Filled.PhotoLibrary,
            contentDescription = null,
            tint = if (canAddMore) DepotTeal else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.defect_attach_gallery_button),
            fontWeight = FontWeight.SemiBold,
            color = if (canAddMore) DepotTeal else MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      if (isProcessing) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = RailwayCobalt
          )
          Text(
            text = stringResource(R.string.defect_attach_processing),
            style = MaterialTheme.typography.labelSmall,
            color = RailwayCobalt
          )
        }
      }

      if (photos.isNotEmpty()) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          photos.forEachIndexed { index, base64 ->
            DefectPhotoThumbnail(
              base64 = base64,
              index = index,
              sizeDp = 86,
              removable = enabled && !isProcessing,
              onClick = { onPreviewPhoto(index) },
              onRemove = { onRemovePhoto(index) }
            )
          }
        }
      }
    }
  }
}

@Composable
fun DefectCardPhotoStrip(
  photos: List<String>,
  onPreviewPhoto: (Int) -> Unit,
  modifier: Modifier = Modifier
) {
  if (photos.isEmpty()) return
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Text(
      text = if (photos.size == 1) "Attached Photo (1)" else "Attached Photos (${photos.size})",
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      photos.forEachIndexed { index, base64 ->
        DefectPhotoThumbnail(
          base64 = base64,
          index = index,
          sizeDp = 74,
          removable = false,
          onClick = { onPreviewPhoto(index) },
          onRemove = {}
        )
      }
    }
  }
}

@Composable
private fun DefectPhotoThumbnail(
  base64: String,
  index: Int,
  sizeDp: Int,
  removable: Boolean,
  onClick: () -> Unit,
  onRemove: () -> Unit
) {
  val imageBitmap = remember(base64) {
    DefectPhotoCodec.decodeBase64ToBitmap(base64)?.asImageBitmap()
  }

  Box(
    modifier = Modifier
      .size(sizeDp.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(MaterialTheme.colorScheme.surfaceVariant)
      .clickable(onClick = onClick)
      .testTag("defect_photo_thumb_$index")
  ) {
    if (imageBitmap != null) {
      Image(
        bitmap = imageBitmap,
        contentDescription = stringResource(R.string.defect_photo_preview_cd, index + 1),
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
      )
    } else {
      Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Filled.PhotoLibrary,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }

    if (removable) {
      Surface(
        shape = CircleShape,
        color = SignalCrimson.copy(alpha = 0.92f),
        shadowElevation = 2.dp,
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(4.dp)
          .size(26.dp)
          .clip(CircleShape)
          .clickable(onClick = onRemove)
          .testTag("defect_photo_remove_$index")
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.defect_photo_remove_cd),
            tint = Color.White,
            modifier = Modifier.size(16.dp)
          )
        }
      }
    }
  }
}

@Composable
fun DefectPhotoViewerDialog(
  photos: List<String>,
  initialIndex: Int,
  onDismiss: () -> Unit
) {
  if (photos.isEmpty()) return
  var currentIndex by remember(photos, initialIndex) {
    mutableIntStateOf(initialIndex.coerceIn(0, photos.lastIndex))
  }
  val currentBase64 = photos[currentIndex]
  val currentBitmap = remember(currentBase64) {
    DefectPhotoCodec.decodeBase64ToBitmap(currentBase64)?.asImageBitmap()
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      color = Color.Black.copy(alpha = 0.94f),
      modifier = Modifier
        .fillMaxSize()
        .testTag("defect_photo_viewer_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = "Photo ${currentIndex + 1} of ${photos.size}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .size(48.dp)
              .testTag("defect_photo_viewer_close")
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = stringResource(R.string.defect_photo_close_cd),
              tint = Color.White
            )
          }
        }

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
          contentAlignment = Alignment.Center
        ) {
          if (currentBitmap != null) {
            Image(
              bitmap = currentBitmap,
              contentDescription = stringResource(R.string.defect_photo_preview_cd, currentIndex + 1),
              contentScale = ContentScale.Fit,
              modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp))
            )
          } else {
            Text(
              text = stringResource(R.string.defect_photo_load_failed),
              color = Color.White.copy(alpha = 0.8f),
              style = MaterialTheme.typography.bodyMedium
            )
          }
        }

        if (photos.size > 1) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
          ) {
            IconButton(
              onClick = { if (currentIndex > 0) currentIndex -= 1 },
              enabled = currentIndex > 0,
              modifier = Modifier.size(48.dp)
            ) {
              Icon(
                imageVector = Icons.Filled.ChevronLeft,
                contentDescription = "Previous photo",
                tint = if (currentIndex > 0) Color.White else Color.White.copy(alpha = 0.35f)
              )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Text(
              text = "${currentIndex + 1} / ${photos.size}",
              style = MaterialTheme.typography.labelLarge,
              color = Color.White
            )
            Spacer(modifier = Modifier.width(16.dp))
            IconButton(
              onClick = { if (currentIndex < photos.lastIndex) currentIndex += 1 },
              enabled = currentIndex < photos.lastIndex,
              modifier = Modifier.size(48.dp)
            ) {
              Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = "Next photo",
                tint = if (currentIndex < photos.lastIndex) Color.White else Color.White.copy(alpha = 0.35f)
              )
            }
          }
        } else {
          Spacer(modifier = Modifier.height(12.dp))
        }
      }
    }
  }
}
