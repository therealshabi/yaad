package com.technolifestyle.yaad

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

suspend fun loadPhoto(context: Context, uri: Uri, maxSide: Int = 1536): Bitmap =
	withContext(Dispatchers.IO) {
		val source = ImageDecoder.createSource(context.contentResolver, uri)
		ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
			decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
			val w = info.size.width
			val h = info.size.height
			val scale = maxSide.toFloat() / maxOf(w, h)
			if (scale < 1f) decoder.setTargetSize((w * scale).toInt(), (h * scale).toInt())
		}
	}

// The picker's link stops working later, so keep your own small copy.
suspend fun savePhoto(context: Context, photo: Bitmap): String = withContext(Dispatchers.IO) {
	val file = File(context.filesDir, "photo-${System.currentTimeMillis()}.jpg")
	file.outputStream().use { photo.compress(Bitmap.CompressFormat.JPEG, 85, it) }
	file.absolutePath
}