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
        /** Limite de envio do bot do Telegram (50 MB) com folga. */
        const val UPLOAD_LIMIT = 49_000_000L
        /** Tamanho-alvo ao compactar um vídeo que passa do limite. */
        const val COMPRESS_TARGET = 44_000_000L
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
        val chosen: Set<Long> = inputData.getLongArray(KEY_IDS)?.toHashSet() ?: emptySet()
        val all = Graph.media.load()
        val backed = Graph.dao.allLocalIds().toHashSet()
        val pending = all.filter {
            it.id !in backed && when (mode) {
                MODE_SELECTED -> it.id in chosen // escolha manual: vale mesmo em pasta desligada
                MODE_AUTO -> it.id !in settings.skippedIds && it.bucketId !in settings.excludedBuckets &&
                    it.dateAddedMs >= settings.autoSince
                else -> it.id !in settings.skippedIds && it.bucketId !in settings.excludedBuckets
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
                Outcome.SKIPPED -> {
                    skipped++
                    // não tenta de novo: não cabe no limite do Telegram
                    Graph.prefs.update { it.copy(skippedIds = it.skippedIds + m.id) }
                }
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
        if (origSize <= 0L) return Outcome.SKIPPED

        var tmp: File? = null
        try {
            if (origSize > UPLOAD_LIMIT) {
                // Só vídeo pode ser compactado; foto acima do limite fica de fora
                if (!m.isVideo) return Outcome.SKIPPED
                val c = VideoCompressor.compress(applicationContext, m.uri, COMPRESS_TARGET)
                if (c == null || c.length() <= 0L || c.length() > UPLOAD_LIMIT) {
                    c?.delete()
                    return Outcome.SKIPPED
                }
                tmp = c
            }
            val src = tmp
            val size = src?.length() ?: origSize
            val name = if (src != null) m.name.substringBeforeLast('.', m.name) + ".mp4" else m.name
            val mime = if (src != null) "video/mp4" else m.mime
            val open: () -> InputStream = if (src != null) {
                { src.inputStream() }
            } else {
                { resolver.openInputStream(m.uri) ?: throw IllegalStateException("open") }
            }
            val thumb = Graph.media.thumbnailJpeg(m.uri)
            val (sent, outcome) = sendPart(s, name, mime, size, 0L, open, thumb)
            if (sent == null) return outcome
            Graph.dao.insert(
                BackupItem(
                    localId = m.id,
                    name = name,
                    mime = mime,
                    size = size,
                    dateTaken = m.date,
                    isVideo = m.isVideo,
                    fileId = sent.fileId,
                    thumbFileId = sent.thumbFileId,
                    messageId = sent.messageId,
                    chatId = s.chatId,
                    uploadedAt = System.currentTimeMillis()
                )
            )
            return Outcome.OK
        } finally {
            tmp?.delete()
        }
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
