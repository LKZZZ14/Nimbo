package app.nimbo.data

import android.app.Application
import android.content.ContentUris
import android.content.ContentValues
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

class MediaRepository(private val app: Application) {

    private val filesUri: Uri = MediaStore.Files.getContentUri("external")

    suspend fun load(): List<DeviceMedia> = withContext(Dispatchers.IO) {
        val out = ArrayList<DeviceMedia>()
        try {
            val proj = arrayOf(
                MediaStore.Files.FileColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DATE_TAKEN,
                MediaStore.MediaColumns.DATE_ADDED,
                MediaStore.Files.FileColumns.MEDIA_TYPE,
                MediaStore.MediaColumns.BUCKET_ID,
                MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
                MediaStore.MediaColumns.DURATION
            )
            val selection = "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (?, ?)"
            val args = arrayOf(
                MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
                MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
            )
            app.contentResolver.query(
                filesUri, proj, selection, args,
                "${MediaStore.MediaColumns.DATE_ADDED} DESC"
            )?.use { c ->
                val iId = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val iName = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val iMime = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val iSize = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val iTaken = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_TAKEN)
                val iAdded = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                val iType = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
                val iBucket = c.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_ID)
                val iBucketName = c.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
                val iDur = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DURATION)
                while (c.moveToNext()) {
                    val name = c.getString(iName) ?: continue
                    val id = c.getLong(iId)
                    val isVideo = c.getInt(iType) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                    val base = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    val added = c.getLong(iAdded) * 1000L
                    val taken = c.getLong(iTaken)
                    out.add(
                        DeviceMedia(
                            id = id,
                            uri = ContentUris.withAppendedId(base, id),
                            name = name,
                            mime = c.getString(iMime) ?: "",
                            size = c.getLong(iSize),
                            date = if (taken > 0) taken else added,
                            dateAddedMs = added,
                            isVideo = isVideo,
                            bucketId = c.getLong(iBucket),
                            bucketName = c.getString(iBucketName) ?: "",
                            durationMs = c.getLong(iDur)
                        )
                    )
                }
            }
        } catch (e: Exception) {
            // sem permissão ou erro de leitura: devolve o que houver
        }
        out.sortByDescending { it.date }
        out
    }

    /** Miniatura JPEG (até 320px, < 200 KB) enviada junto ao arquivo para a nuvem ter prévia. */
    fun thumbnailJpeg(uri: Uri): ByteArray? {
        return try {
            val bmp = app.contentResolver.loadThumbnail(uri, Size(320, 320), null)
            var quality = 80
            val out = ByteArrayOutputStream()
            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, out)
            while (out.size() > 190_000 && quality > 30) {
                quality -= 15
                out.reset()
                bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, out)
            }
            out.toByteArray()
        } catch (e: Exception) {
            null
        }
    }

    fun saveToDevice(file: File, name: String, mime: String, isVideo: Boolean, dateMs: Long): Boolean {
        try {
            val collection = if (isVideo) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val folder = (if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES) + "/Nimbo"
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime.ifBlank { if (isVideo) "video/mp4" else "image/jpeg" })
                put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
                put(MediaStore.MediaColumns.DATE_TAKEN, dateMs)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = app.contentResolver
            val uri = resolver.insert(collection, values) ?: return false
            val ok = resolver.openOutputStream(uri)?.use { o ->
                file.inputStream().use { it.copyTo(o) }
                true
            } ?: false
            if (!ok) {
                resolver.delete(uri, null, null)
                return false
            }
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            return true
        } catch (e: Exception) {
            return false
        }
    }
}
