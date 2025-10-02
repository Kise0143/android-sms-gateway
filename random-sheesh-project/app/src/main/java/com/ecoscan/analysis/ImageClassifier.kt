package com.ecoscan.analysis

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.WorkerThread
import com.ecoscan.model.Category
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object ImageClassifier {

	@WorkerThread
	fun classify(context: Context, uri: Uri): Category {
		val bitmap = decodeBitmap(context, uri) ?: return Category.Unclassified
		return analyze(bitmap)
	}

	private fun decodeBitmap(context: Context, uri: Uri): Bitmap? {
		return try {
			if (Build.VERSION.SDK_INT >= 28) {
				ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
			} else {
				@Suppress("DEPRECATION")
				MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
			}
		} catch (_: Throwable) {
			null
		}
	}

	private fun analyze(src: Bitmap): Category {
		val targetW = 224
		val scale = max(1, src.width / targetW)
		val bmp = Bitmap.createScaledBitmap(src, src.width / scale, src.height / scale, true)

		var count = 0
		var yellow = 0
		var gray = 0
		var black = 0
		var colorVarSum = 0.0

		var edgeMagSum = 0.0
		val w = bmp.width
		val h = bmp.height
		val get = { x: Int, y: Int -> bmp.getPixel(min(max(x,0),w-1), min(max(y,0),h-1)) }

		for (y in 0 until h) {
			for (x in 0 until w) {
				val p = bmp.getPixel(x, y)
				val r = (p shr 16 and 0xFF).toDouble()
				val g = (p shr 8 and 0xFF).toDouble()
				val b = (p and 0xFF).toDouble()
				val maxc = max(r, max(g, b))
				val minc = min(r, min(g, b))
				val v = maxc
				val s = if (v == 0.0) 0.0 else (v - minc) / v
				val hDeg = when {
					maxc == r -> 60 * ((g - b) / max(1.0, (maxc - minc))) % 360
					maxc == g -> 60 * ((b - r) / max(1.0, (maxc - minc))) + 120
					else -> 60 * ((r - g) / max(1.0, (maxc - minc))) + 240
				}.let { if (it < 0) it + 360 else it }

				if (hDeg in 35.0..70.0 && s > 0.35 && v > 90) yellow++
				if (s < 0.15 && v > 110) gray++
				if (v < 40) black++

				colorVarSum += (abs(r - g) + abs(g - b) + abs(b - r)) / 3.0
				count++

				val px = (
					lum(get(x+1,y-1)) + 2*lum(get(x+1,y)) + lum(get(x+1,y+1)) -
					(lum(get(x-1,y-1)) + 2*lum(get(x-1,y)) + lum(get(x-1,y+1)))
				)
				val py = (
					lum(get(x-1,y+1)) + 2*lum(get(x,y+1)) + lum(get(x+1,y+1)) -
					(lum(get(x-1,y-1)) + 2*lum(get(x,y-1)) + lum(get(x+1,y-1)))
				)
				edgeMagSum += sqrt(px*px + py*py)
			}
		}

		val yellowRatio = yellow.toDouble() / count
		val grayRatio = gray.toDouble() / count
		val blackRatio = black.toDouble() / count
		val edgeDensity = edgeMagSum / (count * 255.0)
		val colorVar = colorVarSum / count

		if (yellowRatio > 0.35 && blackRatio > 0.04 && edgeDensity > 0.25) {
			return Category.Hazardous
		}
		if (grayRatio > 0.40 && edgeDensity > 0.22) {
			return Category.Recyclable
		}
		if (yellowRatio > 0.25 && blackRatio < 0.03 && edgeDensity < 0.24 && colorVar > 12) {
			return Category.Biodegradable
		}
		return Category.Unclassified
	}

	private fun lum(pixel: Int): Double {
		val r = (pixel shr 16 and 0xFF)
		val g = (pixel shr 8 and 0xFF)
		val b = (pixel and 0xFF)
		return 0.299*r + 0.587*g + 0.114*b
	}
}

