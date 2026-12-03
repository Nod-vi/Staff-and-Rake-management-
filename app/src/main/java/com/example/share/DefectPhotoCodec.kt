package com.example.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

/**
 * Utility for capturing, downsampling, compressing, and decoding defect photos.
 * Keeps each encoded image compact (~60-110 KB Base64 JPEG) so up to 3 attached
 * photos sync cleanly inside a single Firestore OnlineDefectRecord document.
 */
object DefectPhotoCodec {
  const val MAX_DEFECT_PHOTOS = 3
  const val MAX_BASE64_LENGTH = 150_000
  const val MAX_STORED_BASE64_LENGTH = 175_000
  private const val TARGET_MAX_DIMENSION_PX = 720

  fun sanitizePhotoBase64List(raw: List<String>): List<String> =
    raw.map { it.trim() }
      .filter { it.isNotEmpty() && it.length <= MAX_STORED_BASE64_LENGTH }
      .take(MAX_DEFECT_PHOTOS)

  fun createCameraCaptureUri(context: Context): Pair<Uri, File> {
    val dir = File(context.cacheDir, "defect_photos").apply { mkdirs() }
    val file = File(dir, "defect_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg")
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    return uri to file
  }

  fun encodeUriToBase64Jpeg(context: Context, uri: Uri): String? = runCatching {
    val resolver = context.contentResolver

    // 1. Read bounds without loading full bitmap into memory
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, boundsOpts)
    }
    val rawW = boundsOpts.outWidth
    val rawH = boundsOpts.outHeight
    if (rawW <= 0 || rawH <= 0) return@runCatching null

    // 2. Compute power-of-2 subsampling factor
    var sampleSize = 1
    val maxRaw = maxOf(rawW, rawH)
    while (maxRaw / (sampleSize * 2) >= TARGET_MAX_DIMENSION_PX) {
      sampleSize *= 2
    }

    val decodeOpts = BitmapFactory.Options().apply {
      inSampleSize = sampleSize
      inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    var bitmap = resolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, decodeOpts)
    } ?: return@runCatching null

    // 3. Apply EXIF orientation if present so portrait camera shots stay upright
    val rotationDegrees = readExifRotationDegrees(context, uri)
    if (rotationDegrees != 0f) {
      val matrix = Matrix().apply { postRotate(rotationDegrees) }
      val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
      if (rotated !== bitmap) {
        bitmap.recycle()
        bitmap = rotated
      }
    }

    // 4. Scale down cleanly to TARGET_MAX_DIMENSION_PX on the longest edge
    val longest = maxOf(bitmap.width, bitmap.height)
    if (longest > TARGET_MAX_DIMENSION_PX) {
      val scale = TARGET_MAX_DIMENSION_PX.toFloat() / longest.toFloat()
      val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
      val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
      val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
      if (scaled !== bitmap) {
        bitmap.recycle()
        bitmap = scaled
      }
    }

    // 5. Compress iteratively so Base64 stays well within Firestore size budgets
    val qualitySteps = intArrayOf(74, 62, 50, 38, 28)
    var encoded: String? = null
    for (quality in qualitySteps) {
      val out = ByteArrayOutputStream()
      bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
      val candidate = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
      encoded = candidate
      if (candidate.length <= MAX_BASE64_LENGTH) {
        break
      }
    }
    bitmap.recycle()
    encoded?.takeIf { it.length <= MAX_STORED_BASE64_LENGTH }
  }.getOrNull()

  fun decodeBase64ToBitmap(base64: String): Bitmap? = runCatching {
    val clean = base64.trim()
    if (clean.isEmpty()) return@runCatching null
    val bytes = Base64.decode(clean, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
  }.getOrNull()

  private fun readExifRotationDegrees(context: Context, uri: Uri): Float = runCatching {
    context.contentResolver.openInputStream(uri)?.use { stream ->
      when (ExifInterface(stream).getAttributeInt(
        ExifInterface.TAG_ORIENTATION,
        ExifInterface.ORIENTATION_NORMAL
      )) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
      }
    } ?: 0f
  }.getOrDefault(0f)
}
