package com.enoogo.bmg.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import kotlin.math.max

/**
 * Decodes a picked image into a software bitmap.
 *
 * Animated files (GIF, animated WebP) contribute their first frame, exactly like the
 * desktop version. Very large pictures are downscaled to keep the GIF canvas and the
 * memory footprint sane on a phone.
 */
object ImageLoader {

    const val MAX_SIDE = 2048

    class InvisibleImageException(message: String) : Exception(message)

    fun load(context: Context, uri: Uri): Bitmap {
        val modern = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
        val decoded = try {
            if (modern) decodeModern(context, uri) else decodeWithBitmapFactory(context, uri, rotate = true)
        } catch (error: OutOfMemoryError) {
            throw InvisibleImageException("图片太大，无法载入。")
        } catch (error: InvisibleImageException) {
            throw error
        } catch (error: Exception) {
            // A file that confuses ImageDecoder often works with BitmapFactory, so that
            // one is tried as a last resort. ImageDecoder does not exist before API 28.
            if (!modern) throw InvisibleImageException("无法读取这张图片。")
            try {
                decodeWithBitmapFactory(context, uri, rotate = true)
            } catch (nested: Exception) {
                throw InvisibleImageException("无法读取这张图片。")
            }
        }
        val bitmap = downscale(decoded)
        if (!hasVisibleContent(bitmap)) {
            throw InvisibleImageException("这张图片没有可见内容。")
        }
        return bitmap
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun decodeModern(context: Context, uri: Uri): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSampleSize(sampleSize(info.size.width, info.size.height, MAX_SIDE))
        }
    }

    private fun decodeWithBitmapFactory(context: Context, uri: Uri, rotate: Boolean): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw InvisibleImageException("无法读取这张图片。")
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, MAX_SIDE)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: throw InvisibleImageException("无法读取这张图片。")
        return if (rotate) applyExifRotation(context, uri, bitmap) else bitmap
    }

    private fun applyExifRotation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = try {
            context.contentResolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (error: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private fun downscale(bitmap: Bitmap): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= MAX_SIDE) return bitmap
        val scale = MAX_SIDE.toFloat() / longest
        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            max(1, (bitmap.width * scale).toInt()),
            max(1, (bitmap.height * scale).toInt()),
            true,
        )
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    private fun sampleSize(width: Int, height: Int, target: Int): Int {
        var sample = 1
        var longest = max(width, height)
        while (longest / 2 >= target) {
            longest /= 2
            sample *= 2
        }
        return sample
    }

    private fun hasVisibleContent(bitmap: Bitmap): Boolean {
        val probe = Bitmap.createScaledBitmap(bitmap, 64, 64, true)
        val pixels = IntArray(64 * 64)
        probe.getPixels(pixels, 0, 64, 0, 0, 64, 64)
        if (probe !== bitmap) probe.recycle()
        return pixels.any { (it ushr 24) >= 128 }
    }
}
