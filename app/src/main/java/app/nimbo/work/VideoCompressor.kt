@file:OptIn(UnstableApi::class)

package app.nimbo.work

import android.content.Context
import android.media.MediaCodecList
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

/** Compactação automática de vídeos grandes para caberem no limite de envio do Telegram. */
object VideoCompressor {

    private data class Size2(val w: Int, val h: Int)

    private fun displaySize(ctx: Context, uri: Uri): Size2? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(ctx, uri)
            val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return null
            val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return null
            val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot == 90 || rot == 270) Size2(h, w) else Size2(w, h)
        } catch (e: Exception) {
            null
        } finally {
            r.release()
        }
    }

    private fun hevcSupported(): Boolean = try {
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
            info.isEncoder && info.supportedTypes.any { it.equals("video/hevc", ignoreCase = true) }
        }
    } catch (e: Exception) {
        false
    }

    private fun durationMs(ctx: Context, uri: Uri): Long {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(ctx, uri)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (e: Exception) {
            0L
        } finally {
            r.release()
        }
    }

    private const val AUDIO_BPS = 192_000L
    private const val MIN_VIDEO_BPS = 150_000L

    /**
     * Recodifica o vídeo para caber em [targetBytes] (taxa calculada pela duração).
     * Usa H.265 quando o aparelho suporta, senão H.264. Devolve null se não der para caber.
     */
    suspend fun compress(ctx: Context, uri: Uri, targetBytes: Long): File? {
        val size = withContext(Dispatchers.IO) { displaySize(ctx, uri) } ?: return null
        val durMs = withContext(Dispatchers.IO) { durationMs(ctx, uri) }
        if (durMs <= 0L) return null
        val hevc = hevcSupported()
        val portrait = size.h >= size.w
        val videoBps = targetBytes * 8L * 1000L / durMs - AUDIO_BPS
        if (videoBps < MIN_VIDEO_BPS) return null
        val maxBps = if (hevc) 4_000_000L else 7_000_000L
        val bitrate = minOf(videoBps, maxBps).toInt()
        val maxShort = when {
            bitrate >= 2_500_000 -> 1080
            bitrate >= 1_000_000 -> 720
            else -> 480
        }
        val targetH = if (portrait) (size.h.toLong() * maxShort / size.w).toInt() else maxShort
        val videoEffects: List<Effect> =
            if (minOf(size.w, size.h) > maxShort) {
                listOf(Presentation.createForHeight(targetH))
            } else {
                emptyList()
            }
        val out = File(ctx.cacheDir, "cmp_${System.nanoTime()}.mp4")
        val app = ctx.applicationContext

        val ok = try {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine<Boolean> { cont ->
                    val transformer = Transformer.Builder(app)
                        .setVideoMimeType(if (hevc) MimeTypes.VIDEO_H265 else MimeTypes.VIDEO_H264)
                        .setEncoderFactory(
                            DefaultEncoderFactory.Builder(app)
                                .setRequestedVideoEncoderSettings(
                                    VideoEncoderSettings.Builder().setBitrate(bitrate).build()
                                )
                                .build()
                        )
                        .addListener(object : Transformer.Listener {
                            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                if (cont.isActive) cont.resume(true)
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException
                            ) {
                                if (cont.isActive) cont.resume(false)
                            }
                        })
                        .build()
                    val item = EditedMediaItem.Builder(MediaItem.fromUri(uri))
                        .setEffects(Effects(emptyList(), videoEffects))
                        .build()
                    transformer.start(item, out.absolutePath)
                    cont.invokeOnCancellation {
                        Handler(Looper.getMainLooper()).post { transformer.cancel() }
                    }
                }
            }
        } catch (e: CancellationException) {
            out.delete()
            throw e
        } catch (e: Exception) {
            false
        }
        return if (ok && out.length() > 0) out else {
            out.delete()
            null
        }
    }
}
