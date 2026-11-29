package app.nimbo.data

import android.net.Uri
import androidx.compose.runtime.Immutable

@Immutable
data class DeviceMedia(
    val id: Long,
    val uri: Uri,
    val name: String,
    val mime: String,
    val size: Long,
    val date: Long,
    val dateAddedMs: Long,
    val isVideo: Boolean,
    val bucketId: Long,
    val bucketName: String,
    val durationMs: Long
)

@Immutable
data class AlbumInfo(val id: Long, val name: String, val count: Int, val cover: DeviceMedia)

@Immutable
data class AppSettings(
    val botToken: String = "",
    val chatId: String = "",
    val autoBackup: Boolean = false,
    val wifiOnly: Boolean = true,
    val autoSince: Long = 0L,
    val themeMode: String = "system",
    val dynamicColor: Boolean = true,
    val columns: Int = 4,
    val compressVideos: Boolean = false,
    val compressLevel: String = "medium"
) {
    val configured: Boolean get() = botToken.isNotBlank() && chatId.isNotBlank()
}

@Immutable
data class UploadUi(
    val running: Boolean = false,
    val waiting: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val error: String? = null
)

data class ChatCandidate(val id: String, val title: String)
