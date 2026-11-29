package app.nimbo.work

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.nimbo.R
import app.nimbo.data.AppSettings
import app.nimbo.data.BackupItem
import app.nimbo.data.DeviceMedia
import app.nimbo.data.Graph
import app.nimbo.data.SentFile
import app.nimbo.data.TgException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.InputStream

object UploadLock {
    val mutex = Mutex()
}

class UploadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    companion object {
        const val KEY_MODE = "mode"
        const val KEY_IDS = "ids"
        const val MODE_SELECTED = "selected"
        const val MODE_ALL = "all"
        const val MODE_AUTO = "auto"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        const val KEY_ERROR = "error"
        const val MAX_UPLOAD_BYTES = 4L * 1024 * 1024 * 1024
        const val PART_SIZE = 19L * 1024 * 1024
        const val COMPRESS_MIN_BYTES = 10L * 1024 * 1024
        const val NOTIF_PROGRESS = 1001
        const val NOTIF_DONE = 1002
    }

    private enum class Outcome { OK, SKIPPED, FAILED, NETWORK }

    private class Fatal(message: String) : Exception(message)

    override suspend fun doWork(): Result {
        val settings = Graph.prefs.current
        if (!settings.configured) {
            return Result.failure(
                workDataOf(KEY_ERROR to applicationContext.getString(R.string.msg_need_setup))
            )
        }
        return UploadLock.mutex.withLock { process(settings) }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = foregroundInfo(0, 0)

    private fun foregroundInfo(done: Int, total: Int): ForegroundInfo {
        val n = NotificationCompat.Builder(applicationContext, Notifications.CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_nimbo)
            .setContentTitle(applicationContext.getString(R.string.notif_title))
            .setContentText(if (total > 0) "$done/$total" else "")
            .setProgress(total, done, total == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
        return ForegroundInfo(NOTIF_PROGRESS, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    private suspend fun setForegroundSafe(done: Int, total: Int) {
        try {
            setForeground(foregroundInfo(done, total))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // sem permissão para serviço em primeiro plano agora: segue sem notificação
        }
    }

    private suspend fun process(settings: AppSettings): Result {
        val mode = inputData.getString(KEY_MODE) ?: MODE_ALL
        val ids: Set<Long> = inputData.getLongArray(KEY_IDS)?.toHashSet() ?: emptySet()
        val all = Graph.media.load()
        val backed = Graph.dao.allLocalIds().toHashSet()
        val pending = all.filter {
            it.id !in backed && when (mode) {
                MODE_SELECTED -> it.id in ids
                MODE_AUTO -> it.dateAddedMs >= settings.autoSince
                else -> true
            }
        }
        if (pending.isEmpty()) return Result.success()

        var done = 0
        var skipped = 0
        var failed = 0
        val isGroup = settings.chatId.startsWith("-")
        for (m in pending) {
            setProgress(workDataOf(KEY_DONE to done, KEY_TOTAL to pending.size))
            setForegroundSafe(done, pending.size)
            val outcome = try {
                upload(m, settings)
            } catch (f: Fatal) {
                return Result.failure(workDataOf(KEY_ERROR to (f.message ?: "Erro")))
            }
            when (outcome) {
                Outcome.OK -> {
                    done++
                    // limite do Telegram: ~20 mensagens por minuto em grupos
                    delay(if (isGroup) 3100L else 700L)
                }
                Outcome.SKIPPED -> skipped++
                Outcome.FAILED -> failed++
                Outcome.NETWORK -> {
                    return if (runAttemptCount >= 4) {
                        Result.failure(workDataOf(KEY_ERROR to "Sem conexão com o Telegram"))
                    } else {
                        Result.retry()
                    }
                }
            }
        }
        notifyDone(done, skipped + failed)
        return Result.success(workDataOf(KEY_DONE to done, KEY_TOTAL to pending.size))
    }

    private suspend fun upload(m: DeviceMedia, s: AppSettings): Outcome {
        if (Graph.dao.countLocal(m.id) > 0) return Outcome.OK
        val resolver = applicationContext.contentResolver
        val length = try {
            resolver.openAssetFileDescriptor(m.uri, "r")?.use { it.length } ?: -1L
        } catch (e: Exception) {
            return Outcome.FAILED
        }
        val origSize = if (length > 0) length else m.size
        if (origSize <= 0L || origSize > MAX_UPLOAD_BYTES) return Outcome.SKIPPED

        var tmp: File? = null
        try {
            if (s.compressVideos && m.isVideo && origSize > COMPRESS_MIN_BYTES) {
                val c = VideoCompressor.compress(applicationContext, m.uri, s.compressLevel)
                if (c != null && c.length() > 0 && c.length() < origSize) tmp = c else c?.delete()
            }
            val src = tmp
            val size = src?.length() ?: origSize
            val baseName = if (src != null) m.name.substringBeforeLast('.', m.name) + ".mp4" else m.name
            val baseMime = if (src != null) "video/mp4" else m.mime
            val open: () -> InputStream = if (src != null) {
                { src.inputStream() }
            } else {
                { resolver.openInputStream(m.uri) ?: throw IllegalStateException("open") }
            }
            return sendAll(m, s, size, baseName, baseMime, open)
        } finally {
            tmp?.delete()
        }
    }

    private suspend fun sendAll(
        m: DeviceMedia, s: AppSettings, size: Long,
        baseName: String, baseMime: String, open: () -> InputStream
    ): Outcome {
        val thumb = Graph.media.thumbnailJpeg(m.uri)

        // Acima de 19 MB o arquivo vai em partes, para poder ser baixado de volta (limite de 20 MB do bot)
        val parts = if (size > PART_SIZE) ((size + PART_SIZE - 1) / PART_SIZE).toInt() else 1
        val isGroup = s.chatId.startsWith("-")
        val sent = ArrayList<SentFile>()
        try {
            for (i in 0 until parts) {
                val offset = i * PART_SIZE
                val count = if (parts == 1) size else minOf(PART_SIZE, size - offset)
                val name = if (parts == 1) baseName else baseName + ".part%03d".format(i + 1)
                val mime = if (parts == 1) baseMime else "application/octet-stream"
                val (file, outcome) = sendPart(s, name, mime, count, offset, open, if (i == 0) thumb else null)
                if (file == null) {
                    cleanup(sent, s)
                    return outcome
                }
                sent.add(file)
                if (i < parts - 1 && isGroup) delay(3100L)
            }
        } catch (f: Fatal) {
            cleanup(sent, s)
            throw f
        }

        val first = sent.first()
        Graph.dao.insert(
            BackupItem(
                localId = m.id,
                name = baseName,
                mime = baseMime,
                size = size,
                dateTaken = m.date,
                isVideo = m.isVideo,
                fileId = first.fileId,
                thumbFileId = first.thumbFileId,
                messageId = first.messageId,
                chatId = s.chatId,
                uploadedAt = System.currentTimeMillis(),
                partFileIds = if (parts > 1) sent.joinToString(",") { it.fileId } else null,
                partMessageIds = if (parts > 1) sent.joinToString(",") { it.messageId.toString() } else null
            )
        )
        return Outcome.OK
    }

    private suspend fun sendPart(
        s: AppSettings, name: String, mime: String,
        count: Long, offset: Long, open: () -> InputStream, thumb: ByteArray?
    ): Pair<SentFile?, Outcome> {
        repeat(3) {
            try {
                val sent = Graph.telegram.sendDocument(
                    s.botToken, s.chatId, name, mime, count, open, thumb, offset
                )
                return Pair(sent, Outcome.OK)
            } catch (e: TgException) {
                when {
                    e.network -> return Pair(null, Outcome.NETWORK)
                    e.code == 429 -> delay((maxOf(e.retryAfter, 1) + 1) * 1000L)
                    e.code == 401 || e.code == 403 || e.code == 404 ->
                        throw Fatal(e.message ?: "Erro")
                    e.code == 400 && e.message?.contains("chat", ignoreCase = true) == true ->
                        throw Fatal(e.message ?: "Erro")
                    e.code == 413 -> return Pair(null, Outcome.SKIPPED)
                    else -> return Pair(null, Outcome.FAILED)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return Pair(null, Outcome.FAILED)
            }
        }
        return Pair(null, Outcome.FAILED)
    }

    /** Se uma parte falhar, apaga as já enviadas para não deixar lixo no chat. */
    private suspend fun cleanup(sent: List<SentFile>, s: AppSettings) {
        for (f in sent) {
            try {
                Graph.telegram.deleteMessage(s.botToken, s.chatId, f.messageId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
            }
        }
    }

    private fun notifyDone(done: Int, problems: Int) {
        try {
            val ctx = applicationContext
            if (done == 0 && problems == 0) return
            val granted = ContextCompat.checkSelfPermission(
                ctx, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
            val n = NotificationCompat.Builder(ctx, Notifications.CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_nimbo)
                .setContentTitle(ctx.getString(R.string.notif_done, done, problems))
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(ctx).notify(NOTIF_DONE, n)
        } catch (e: Exception) {
        }
    }
}
