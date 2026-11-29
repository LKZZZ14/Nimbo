package app.nimbo.data

import android.app.Application
import androidx.room.Room

object Graph {
    lateinit var app: Application
        private set

    fun init(a: Application) {
        app = a
    }

    val db: NimboDb by lazy { Room.databaseBuilder(app, NimboDb::class.java, "nimbo.db")
            .addMigrations(MIGRATION_1_2)
            .build() }
    val dao: BackupDao get() = db.dao()
    val prefs: Prefs by lazy { Prefs(app) }
    val media: MediaRepository by lazy { MediaRepository(app) }
    val telegram: TelegramApi by lazy { TelegramApi() }
}
