package app.nimbo.ui.components

import android.content.Context
import android.text.format.DateUtils
import androidx.compose.runtime.Immutable
import app.nimbo.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Immutable
class DayGroup<T>(val date: LocalDate, val label: String, val items: List<T>)

/** Agrupa itens (já ordenados do mais novo para o mais antigo) por dia. */
fun <T> groupByDay(context: Context, items: List<T>, dateOf: (T) -> Long): List<DayGroup<T>> {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val map = LinkedHashMap<LocalDate, MutableList<T>>()
    for (item in items) {
        val d = Instant.ofEpochMilli(dateOf(item)).atZone(zone).toLocalDate()
        map.getOrPut(d) { ArrayList() }.add(item)
    }
    return map.map { (date, list) ->
        val label = when (date) {
            today -> context.getString(R.string.today)
            today.minusDays(1) -> context.getString(R.string.yesterday)
            else -> {
                var flags = DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_ALL
                if (date.year != today.year) flags = flags or DateUtils.FORMAT_SHOW_YEAR
                DateUtils.formatDateTime(
                    context,
                    date.atStartOfDay(zone).toInstant().toEpochMilli(),
                    flags
                )
            }
        }
        DayGroup(date, label, list)
    }
}
