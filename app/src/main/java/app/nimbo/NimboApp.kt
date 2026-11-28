package app.nimbo

import android.app.Application
import app.nimbo.data.Graph
import app.nimbo.data.TelegramFiles
import app.nimbo.work.Notifications
import app.nimbo.work.Scheduler
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import kotlin.concurrent.thread

class NimboApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        Graph.init(this)
        Notifications.createChannel(this)
        Scheduler.applyAuto(this)
        thread { TelegramFiles.trimCache() }
    }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .components { add(VideoFrameDecoder.Factory()) }
            .crossfade(false)
            .build()
}
