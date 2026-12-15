package com.example.myexpenseapp.ui.screens

import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.RectF
import androidx.camera.core.ImageProxy
import androidx.camera.view.PreviewView
import androidx.compose.ui.geometry.Offset
import kotlin.math.ceil
import kotlin.math.floor

/** Frozen at shutter time; CameraX matrices preserve rotation and FIT_CENTER letterboxing. */
internal class ReceiptCaptureFraming(val scale: Float, val sensorRect: RectF?, val sensorCorners: FloatArray? = null)

/** Calculate the camera area used for this receipt. */
internal fun receiptCaptureFraming(preview: PreviewView, scale: Float, outline: List<Offset>? = null): ReceiptCaptureFraming {
    if (scale <= 1.001f && outline == null) return ReceiptCaptureFraming(1f, null)
    val inverse = Matrix()
    val rect = RectF(
        preview.width * (1f - 1f / scale) / 2, preview.height * (1f - 1f / scale) / 2,
        preview.width * (1f + 1f / scale) / 2, preview.height * (1f + 1f / scale) / 2
    )
    val transformReady = preview.sensorToViewTransform?.invert(inverse) == true
    val sensor = if (transformReady) RectF(rect).also { inverse.mapRect(it) } else null
    val corners = if (transformReady && outline?.size == 4) FloatArray(8) { index ->
        val point = outline[index / 2]
        val coordinate = if (index % 2 == 0) point.x else point.y
        val extent = if (index % 2 == 0) preview.width else preview.height
        extent * (.5f + (coordinate - .5f) / scale)
    }.also(inverse::mapPoints) else null
    return ReceiptCaptureFraming(scale, sensor, corners)
}

/** Convert the detected receipt corners into image coordinates. */
internal fun ReceiptCaptureFraming.corners(image: ImageProxy): FloatArray? =
    sensorCorners?.copyOf()?.also(image.imageInfo.sensorToBufferTransformMatrix::mapPoints)

/** Rotate receipt corners to match the saved photo. */
internal fun uprightReceiptCorners(points: FloatArray?, width: Int, height: Int, rotation: Int, crop: Rect? = null): FloatArray? {
    if (points?.size != 8) return null
    val rect = crop ?: Rect(0, 0, width, height)
    val result = points.copyOf()
    result.indices.forEach { result[it] -= if (it % 2 == 0) rect.left else rect.top }
    val transform = Matrix().apply { setRotate(rotation.toFloat()) }
    val rotated = RectF(0f, 0f, rect.width().toFloat(), rect.height().toFloat())
    transform.mapRect(rotated)
    transform.postTranslate(-rotated.left, -rotated.top)
    transform.mapPoints(result)
    result.indices.forEach { index ->
        result[index] /= if (index % 2 == 0) rotated.width() else rotated.height()
        if (result[index] !in -.02f..1.02f) return null
        result[index] = result[index].coerceIn(0f, 1f)
    }
    return result
}

/** Find the captured receipt area in the camera image. */
internal fun ReceiptCaptureFraming.crop(image: ImageProxy): Rect? =
    receiptDigitalCrop(image.width, image.height, image.cropRect, scale, sensorRect, image.imageInfo.sensorToBufferTransformMatrix)

/** Crop the receipt at the selected digital zoom. */
internal fun receiptDigitalCrop(
    width: Int, height: Int, bounds: Rect, scale: Float, sensorRect: RectF?, sensorToBuffer: Matrix
): Rect? {
    if (scale <= 1.001f) return null
    val rect = sensorRect?.let { RectF(it).also(sensorToBuffer::mapRect) } ?: RectF(
        width * (1f - 1f / scale) / 2, height * (1f - 1f / scale) / 2,
        width * (1f + 1f / scale) / 2, height * (1f + 1f / scale) / 2
    )
    if (!rect.intersect(RectF(bounds)) || !rect.intersect(0f, 0f, width.toFloat(), height.toFloat())) return null
    if (rect.width() < 1 || rect.height() < 1) return null
    return Rect(floor(rect.left).toInt(), floor(rect.top).toInt(), ceil(rect.right).toInt(), ceil(rect.bottom).toInt())
}
