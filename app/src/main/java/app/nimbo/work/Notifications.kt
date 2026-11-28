package app.nimbo.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import app.nimbo.R

object Notifications {
    const val CHANNEL = "nimbo_backup"

    fun createChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, ctx.getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW)
        )
    }
}
