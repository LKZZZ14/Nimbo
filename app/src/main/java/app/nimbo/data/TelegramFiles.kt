package app.nimbo.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** Baixa arquivos do Telegram sob demanda e guarda em cache (miniaturas e fotos abertas). */
object TelegramFiles {
    private val dir: File by lazy { File(Graph.app.cacheDir, "tg").apply { mkdirs() } }
    private val gate = Semaphore(4)
    private val locks = ConcurrentHashMap<String, Mutex>()

    private fun cacheFile(fileId: String) = File(dir, fileId.replace(Regex("[^A-Za-z0-9_-]"), "_"))

    suspend fun get(fileId: String): File? = withContext(Dispatchers.IO) {
        val dest = cacheFile(fileId)
        if (dest.exists() && dest.length() > 0) {
            dest
        } else {
            val token = Graph.prefs.current.botToken
            if (token.isBlank()) {
                null
            } else {
                val lock = locks.getOrPut(fileId) { Mutex() }
                lock.withLock {
                    if (dest.exists() && dest.length() > 0) {
                        dest
                    } else {
                        gate.withPermit {
                            try {
                                val path = Graph.telegram.getFilePath(token, fileId)
                                val tmp = File(dir, dest.name + ".part")
                                Graph.telegram.download(token, path, tmp)
                                if (tmp.renameTo(dest)) dest else null
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                null
                            }
                        }
                    }
                }
            }
        }
    }

    fun trimCache() {
        try {
            val files = dir.listFiles() ?: return
            var total = files.sumOf { it.length() }
            if (total <= 300L * 1024 * 1024) return
            for (f in files.sortedBy { it.lastModified() }) {
                if (total <= 200L * 1024 * 1024) break
                total -= f.length()
                f.delete()
            }
        } catch (e: Exception) {
        }
    }
}
