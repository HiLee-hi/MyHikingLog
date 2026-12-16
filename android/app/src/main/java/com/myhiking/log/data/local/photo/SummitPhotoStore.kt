package com.myhiking.log.data.local.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import kotlin.math.max

// photo files on this device, one jpeg per photo id
interface SummitPhotoStore {
    // file uri, null when the file isn't here
    fun uri(id: String): String?

    suspend fun read(id: String): ByteArray?

    suspend fun write(id: String, bytes: ByteArray)

    suspend fun delete(id: String)

    suspend fun deleteAll()

    // id -> last modified millis, every file here
    suspend fun list(): Map<String, Long>

    // content / file uri -> new id, resized jpeg written
    suspend fun import(source: String): String
}

class FileSummitPhotoStore @Inject constructor(
    @ApplicationContext private val context: Context
) : SummitPhotoStore {

    private val dir: File get() = File(context.filesDir, DIR).apply { mkdirs() }

    private fun file(id: String) = File(dir, "$id.jpg")

    override fun uri(id: String): String? = file(id).takeIf { it.exists() }?.let { Uri.fromFile(it).toString() }

    override suspend fun read(id: String): ByteArray? = withContext(Dispatchers.IO) {
        file(id).takeIf { it.exists() }?.readBytes()
    }

    // tmp + rename -> a half-written file never shows
    override suspend fun write(id: String, bytes: ByteArray) = withContext(Dispatchers.IO) {
        val tmp = File(dir, "$id.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(file(id))) throw IOException("rename failed: $id")
    }

    override suspend fun delete(id: String) {
        withContext(Dispatchers.IO) { file(id).delete() }
    }

    override suspend fun deleteAll() {
        withContext(Dispatchers.IO) { dir.deleteRecursively() }
    }

    override suspend fun list(): Map<String, Long> = withContext(Dispatchers.IO) {
        dir.listFiles { f -> f.name.endsWith(".jpg") }.orEmpty().associate { it.nameWithoutExtension to it.lastModified() }
    }

    override suspend fun import(source: String): String = withContext(Dispatchers.IO) {
        val uri = Uri.parse(source)
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // bounds-only decode returns null -> check the stream, not the result
        val stream = resolver.openInputStream(uri) ?: throw IOException("can't open $source")
        stream.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("not an image: $source")

        // power of 2 down to >= 2x target, then exact scale below
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE * 2) sample *= 2
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: throw IOException("decode failed: $source")

        // camera jpegs are stored sideways + exif rotation
        val orientation = resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
        val bitmap = fit(decoded, orientation)

        // re-encode drops exif (gps etc.)
        val id = UUID.randomUUID().toString()
        val tmp = File(dir, "$id.tmp")
        tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
        if (bitmap !== decoded) bitmap.recycle()
        decoded.recycle()
        if (!tmp.renameTo(file(id))) throw IOException("rename failed: $id")
        id
    }

    private fun fit(source: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.postScale(-1f, 1f) }
        }
        val longSide = max(source.width, source.height)
        if (longSide > MAX_SIDE) {
            val scale = MAX_SIDE.toFloat() / longSide
            matrix.postScale(scale, scale)
        }
        if (matrix.isIdentity) return source
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    companion object {
        private const val DIR = "summit_photos"
        const val MAX_SIDE = 1600
        private const val QUALITY = 85
    }
}
