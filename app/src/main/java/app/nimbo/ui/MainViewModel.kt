package app.nimbo.ui

import android.app.Application
import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.StringRes
import androidx.core.content.FileProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import app.nimbo.R
import app.nimbo.data.AlbumInfo
import app.nimbo.data.AppSettings
import app.nimbo.data.BackupItem
import app.nimbo.data.ChatCandidate
import app.nimbo.data.DeviceMedia
import app.nimbo.data.Graph
import app.nimbo.data.Perms
import app.nimbo.data.TelegramFiles
import app.nimbo.data.TgException
import app.nimbo.data.UploadUi
import app.nimbo.ui.components.DayGroup
import app.nimbo.ui.components.groupByDay
import app.nimbo.work.Scheduler
import app.nimbo.work.UploadWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class UiMessage(@StringRes val res: Int, val args: List<Any> = emptyList())

sealed interface ViewerState {
    val index: Int

    class Local(val items: List<DeviceMedia>, override val index: Int) : ViewerState
    class Cloud(val items: List<BackupItem>, override val index: Int) : ViewerState
}

class MainViewModel(private val app: Application) : AndroidViewModel(app) {
    private val dao = Graph.dao
    private val prefs = Graph.prefs

    val settings: StateFlow<AppSettings> = prefs.state

    private val _perm = MutableStateFlow(Perms.has(app))
    val hasPermission: StateFlow<Boolean> = _perm.asStateFlow()

    private val _device = MutableStateFlow<List<DeviceMedia>>(emptyList())
    val device: StateFlow<List<DeviceMedia>> = _device.asStateFlow()

    val deviceGroups: StateFlow<List<DayGroup<DeviceMedia>>> = _device
        .map { list -> groupByDay(app, list) { it.date } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Pastas do aparelho (para escolher o que entra no backup). */
    val folders: StateFlow<List<AlbumInfo>> = _device
        .map { list ->
            list.groupBy { it.bucketId }
                .map { (id, l) -> AlbumInfo(id, l.first().bucketName, l.size, l.first()) }
                .sortedBy { it.name.lowercase() }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val backedUp: StateFlow<Set<Long>> = dao.observeLocalIds()
        .map { ids -> ids.toSet() }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    /** Quantos itens do aparelho ainda esperam backup. */
    val pendingCount: StateFlow<Int> = combine(_device, backedUp, prefs.state) { dev, backed, st ->
        dev.count { it.id !in backed && it.id !in st.skippedIds && it.bucketId !in st.excludedBuckets }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val cloud: StateFlow<List<BackupItem>> = dao.observeCloud()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val cloudGroups: StateFlow<List<DayGroup<BackupItem>>> = dao.observeCloud()
        .map { list -> groupByDay(app, list) { it.dateTaken } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val upload: StateFlow<UploadUi> = run {
        val wm = WorkManager.getInstance(app)
        combine(
            wm.getWorkInfosForUniqueWorkFlow(Scheduler.UNIQUE_UPLOAD),
            wm.getWorkInfosForUniqueWorkFlow(Scheduler.UNIQUE_AUTO)
        ) { manual, auto ->
            val running = (manual + auto).firstOrNull { it.state == WorkInfo.State.RUNNING }
            val waiting = manual.any {
                it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED
            }
            val failed = manual.firstOrNull { it.state == WorkInfo.State.FAILED }
            UploadUi(
                running = running != null,
                waiting = running == null && waiting,
                done = running?.progress?.getInt(UploadWorker.KEY_DONE, 0) ?: 0,
                total = running?.progress?.getInt(UploadWorker.KEY_TOTAL, 0) ?: 0,
                error = failed?.outputData?.getString(UploadWorker.KEY_ERROR)
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, UploadUi())
    }

    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 16)
    val messages: SharedFlow<UiMessage> = _messages.asSharedFlow()

    val busy = MutableStateFlow(false)
    val detected = MutableStateFlow<List<ChatCandidate>>(emptyList())

    var viewer by mutableStateOf<ViewerState?>(null)

    private var refreshJob: Job? = null
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            refreshJob?.cancel()
            refreshJob = viewModelScope.launch {
                delay(800)
                refresh()
            }
        }
    }

    init {
        app.contentResolver.registerContentObserver(MediaStore.Files.getContentUri("external"), true, observer)
        refresh()
        viewModelScope.launch(Dispatchers.IO) {
            // a lixeira foi removida: o que estava nela de versões antigas vai embora de vez
            val old = dao.expiredTrash(Long.MAX_VALUE)
            if (old.isNotEmpty()) removeItems(old)
        }
    }

    override fun onCleared() {
        app.contentResolver.unregisterContentObserver(observer)
    }

    private fun say(@StringRes res: Int, vararg args: Any) {
        _messages.tryEmit(UiMessage(res, args.toList()))
    }

    fun onPermissionChanged() {
        val p = Perms.has(app)
        _perm.value = p
        if (p) refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            if (Perms.has(app)) _device.value = Graph.media.load()
        }
    }

    // ---- visualizador ----
    fun openLocal(items: List<DeviceMedia>, index: Int) {
        viewer = ViewerState.Local(items, index)
    }

    fun openCloud(items: List<BackupItem>, index: Int) {
        viewer = ViewerState.Cloud(items, index)
    }

    // ---- envio ----
    /** Envia as fotos e vídeos escolhidos (também as de pastas desligadas ou removidas antes). */
    fun uploadSelected(ids: Set<Long>) {
        if (!prefs.current.configured) {
            say(R.string.msg_need_setup)
            return
        }
        prefs.update { it.copy(skippedIds = it.skippedIds - ids) }
        Scheduler.enqueueSelected(app, ids.toLongArray())
        say(R.string.msg_upload_queued, ids.size)
    }

    fun uploadAllPending() {
        if (!prefs.current.configured) {
            say(R.string.msg_need_setup)
            return
        }
        Scheduler.enqueueAll(app)
        say(R.string.msg_upload_all_queued)
    }

    fun dismissUploadError() {
        WorkManager.getInstance(app).pruneWork()
    }

    // ---- pastas do backup ----
    fun setFolderIncluded(id: Long, included: Boolean) {
        prefs.update {
            it.copy(excludedBuckets = if (included) it.excludedBuckets - id else it.excludedBuckets + id)
        }
    }

    // ---- nuvem ----
    /** Apaga do Telegram e do app. O item não volta a ser enviado, mesmo que a foto continue no aparelho. */
    fun removeFromCloud(ids: Set<Long>) {
        viewModelScope.launch(Dispatchers.IO) {
            val items = ids.toList().chunked(500).flatMap { dao.getByIds(it) }
            removeItems(items)
        }
    }

    private suspend fun removeItems(items: List<BackupItem>) {
        val token = prefs.current.botToken
        var tgFail = 0
        for (item in items) {
            val mids = item.partMessageIds?.split(",")?.mapNotNull { it.toLongOrNull() }
                ?: listOf(item.messageId)
            var allOk = token.isNotBlank()
            for (mid in mids) {
                val ok = try {
                    token.isNotBlank() && Graph.telegram.deleteMessage(token, item.chatId, mid)
                } catch (e: Exception) {
                    false
                }
                if (!ok) allOk = false
            }
            if (!allOk) tgFail++
        }
        val localIds = items.map { it.localId }.toSet()
        prefs.update { it.copy(skippedIds = it.skippedIds + localIds) }
        items.map { it.id }.chunked(500).forEach { dao.deleteByIds(it) }
        if (tgFail > 0) say(R.string.msg_remove_tg_failed, items.size, tgFail) else say(R.string.msg_removed, items.size)
    }

    fun saveToDevice(items: List<BackupItem>) {
        viewModelScope.launch {
            var ok = 0
            var fail = 0
            var tooBig = 0
            for (item in items) {
                if (!canDownload(item)) {
                    tooBig++
                    continue
                }
                val f = TelegramFiles.assemble(item)
                val saved = f != null && withContext(Dispatchers.IO) {
                    Graph.media.saveToDevice(f, item.name, item.mime, item.isVideo, item.dateTaken)
                }
                if (f != null && item.partFileIds != null) f.delete()
                if (saved) ok++ else fail++
            }
            refresh()
            if (ok > 0) say(R.string.msg_saved_device, ok)
            if (fail > 0) say(R.string.msg_save_failed, fail)
            if (tooBig > 0) say(R.string.msg_too_big, tooBig)
        }
    }

    /** O bot só baixa arquivos de até 20 MB (itens de versões antigas em partes também funcionam). */
    fun canDownload(item: BackupItem): Boolean = item.partFileIds != null || item.size <= DOWNLOAD_LIMIT

    fun openInTelegram(item: BackupItem) {
        val chat = item.chatId
        if (!chat.startsWith("-100")) {
            say(R.string.msg_open_telegram)
            return
        }
        try {
            val link = "tg://privatepost?channel=${chat.removePrefix("-100")}&post=${item.messageId}"
            app.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            say(R.string.msg_open_telegram)
        }
    }

    fun playCloud(item: BackupItem) {
        if (!canDownload(item)) {
            openInTelegram(item)
            return
        }
        viewModelScope.launch {
            say(R.string.msg_preparing)
            val f = TelegramFiles.assemble(item)
            if (f == null) {
                say(R.string.msg_play_failed)
                return@launch
            }
            try {
                val uri = FileProvider.getUriForFile(app, app.packageName + ".files", f)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, item.mime.ifBlank { "video/mp4" })
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                app.startActivity(intent)
            } catch (e: Exception) {
                say(R.string.msg_play_failed)
            }
        }
    }

    // ---- ajustes ----
    fun saveAndTest(token: String, chat: String) {
        val t = token.trim()
        val c = chat.trim()
        prefs.update { it.copy(botToken = t, chatId = c) }
        if (t.isEmpty() || c.isEmpty()) {
            say(R.string.msg_need_both)
            return
        }
        viewModelScope.launch {
            busy.value = true
            try {
                val name = Graph.telegram.getMe(t)
                Graph.telegram.sendMessage(t, c, app.getString(R.string.test_message))
                say(R.string.msg_conn_ok, name)
                Scheduler.applyAuto(app)
            } catch (e: TgException) {
                say(R.string.msg_conn_fail, e.message ?: "")
            } finally {
                busy.value = false
            }
        }
    }

    fun detectChats(token: String) {
        val t = token.trim()
        if (t.isEmpty()) {
            say(R.string.msg_need_both)
            return
        }
        viewModelScope.launch {
            busy.value = true
            try {
                val list = Graph.telegram.detectChats(t)
                detected.value = list
                if (list.isEmpty()) say(R.string.msg_no_chats)
            } catch (e: TgException) {
                say(R.string.msg_conn_fail, e.message ?: "")
            } finally {
                busy.value = false
            }
        }
    }

    fun setAutoBackup(enabled: Boolean) {
        if (enabled && !prefs.current.configured) {
            say(R.string.msg_need_setup)
            return
        }
        prefs.update {
            it.copy(
                autoBackup = enabled,
                autoSince = if (enabled && !it.autoBackup) System.currentTimeMillis() else it.autoSince
            )
        }
        Scheduler.applyAuto(app)
    }

    fun setWifiOnly(value: Boolean) {
        prefs.update { it.copy(wifiOnly = value) }
        Scheduler.applyAuto(app)
    }

    fun setThemeMode(mode: String) = prefs.update { it.copy(themeMode = mode) }
    fun setColumns(n: Int) = prefs.update { it.copy(columns = n) }

    companion object {
        const val DOWNLOAD_LIMIT = 20_000_000L
    }
}
