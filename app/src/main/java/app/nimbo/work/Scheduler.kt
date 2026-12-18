package app.nimbo.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import app.nimbo.data.Graph
import java.util.concurrent.TimeUnit

object Scheduler {
    const val UNIQUE_UPLOAD = "nimbo_upload"
    const val UNIQUE_AUTO = "nimbo_auto"

    private fun constraints(wifiOnly: Boolean) = Constraints.Builder()
        .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
        .build()

    fun enqueueSelected(ctx: Context, ids: LongArray) {
        val wm = WorkManager.getInstance(ctx)
        // o limite de dados do WorkManager é ~10 KB, então enviamos em blocos
        ids.toList().chunked(800).forEach { chunk ->
            val data = workDataOf(
                UploadWorker.KEY_MODE to UploadWorker.MODE_SELECTED,
                UploadWorker.KEY_IDS to chunk.toLongArray()
            )
            val req = OneTimeWorkRequestBuilder<UploadWorker>()
                .setInputData(data)
                .setConstraints(constraints(false))
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            wm.enqueueUniqueWork(UNIQUE_UPLOAD, ExistingWorkPolicy.APPEND_OR_REPLACE, req)
        }
    }

    fun enqueueAll(ctx: Context) {
        val req = OneTimeWorkRequestBuilder<UploadWorker>()
            .setInputData(workDataOf(UploadWorker.KEY_MODE to UploadWorker.MODE_ALL))
            .setConstraints(constraints(Graph.prefs.current.wifiOnly))
            .build()
        WorkManager.getInstance(ctx)
            .enqueueUniqueWork(UNIQUE_UPLOAD, ExistingWorkPolicy.APPEND_OR_REPLACE, req)
    }

    fun applyAuto(ctx: Context) {
        val wm = WorkManager.getInstance(ctx)
        val s = Graph.prefs.current
        if (s.autoBackup && s.configured) {
            val req = PeriodicWorkRequestBuilder<UploadWorker>(15, TimeUnit.MINUTES)
                .setInputData(workDataOf(UploadWorker.KEY_MODE to UploadWorker.MODE_AUTO))
                .setConstraints(constraints(s.wifiOnly))
                .build()
            wm.enqueueUniquePeriodicWork(UNIQUE_AUTO, ExistingPeriodicWorkPolicy.UPDATE, req)
        } else {
            wm.cancelUniqueWork(UNIQUE_AUTO)
        }
    }
}
