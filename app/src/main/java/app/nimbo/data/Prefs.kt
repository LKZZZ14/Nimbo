package app.nimbo.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("nimbo", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<AppSettings> = _state.asStateFlow()
    val current: AppSettings get() = _state.value

    private fun read() = AppSettings(
        botToken = sp.getString("token", "") ?: "",
        chatId = sp.getString("chat", "") ?: "",
        autoBackup = sp.getBoolean("auto", false),
        wifiOnly = sp.getBoolean("wifi", true),
        autoSince = sp.getLong("auto_since", 0L),
        themeMode = sp.getString("theme", "system") ?: "system",
        dynamicColor = sp.getBoolean("dynamic", true),
        columns = sp.getInt("cols", 4),
        compressVideos = sp.getBoolean("cmp", false),
        compressLevel = sp.getString("cmp_level", "medium") ?: "medium"
    )

    fun update(block: (AppSettings) -> AppSettings) {
        val n = block(_state.value)
        sp.edit()
            .putString("token", n.botToken)
            .putString("chat", n.chatId)
            .putBoolean("auto", n.autoBackup)
            .putBoolean("wifi", n.wifiOnly)
            .putLong("auto_since", n.autoSince)
            .putString("theme", n.themeMode)
            .putBoolean("dynamic", n.dynamicColor)
            .putInt("cols", n.columns)
            .putBoolean("cmp", n.compressVideos)
            .putString("cmp_level", n.compressLevel)
            .apply()
        _state.value = n
    }
}
