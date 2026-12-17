@file:OptIn(ExperimentalMaterial3Api::class)

package dev.tuner.ui

import android.content.Context
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Which days the feed shows. Presets are worked out when used, so "Today" stays right after
 * midnight. A custom range holds whole local dates, [start] to [end] inclusive.
 */
@Immutable
internal data class DateRange(val kind: Kind, val start: LocalDate? = null, val end: LocalDate? = null) {
    enum class Kind(val label: String) { ANY("Any time"), TODAY("Today"), YESTERDAY("Yesterday"), WEEK("Last 7 days"), MONTH("Last 30 days"), CUSTOM("Pick dates") }

    /** Millisecond bounds [from, to) for the database; null means open-ended. */
    fun bounds(): Pair<Long?, Long?> {
        val today = LocalDate.now()
        return when (kind) {
            Kind.ANY -> null to null
            Kind.TODAY -> today.millis() to null
            Kind.YESTERDAY -> today.minusDays(1).millis() to today.millis()
            Kind.WEEK -> today.minusDays(6).millis() to null
            Kind.MONTH -> today.minusDays(29).millis() to null
            Kind.CUSTOM -> start?.millis() to end?.plusDays(1)?.millis()
        }
    }

    /** Short label: the preset name, or the picked dates in the phone's own date style. */
    fun label(context: Context): String =
        if (kind != Kind.CUSTOM || start == null) kind.label else rangeText(context, start, end ?: start)

    companion object {
        val ANY = DateRange(Kind.ANY)
        private val PRESETS = listOf(Kind.ANY, Kind.TODAY, Kind.YESTERDAY, Kind.WEEK, Kind.MONTH)

        val Saver = listSaver<DateRange, Any>(
            save = { listOf(it.kind.name, it.start?.toEpochDay() ?: Long.MIN_VALUE, it.end?.toEpochDay() ?: Long.MIN_VALUE) },
            restore = { l ->
                fun day(v: Any) = (v as Long).takeIf { it != Long.MIN_VALUE }?.let(LocalDate::ofEpochDay)
                DateRange(Kind.valueOf(l[0] as String), day(l[1]), day(l[2]))
            },
        )

        fun presets() = PRESETS.map { DateRange(it) }
    }
}

private fun LocalDate.millis() = atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
/** "Dec 1 – 10", "1–10 Dec", "Nov 28 – Dec 3, 2025"… whatever the locale says. */
internal fun rangeText(context: Context, start: LocalDate, end: LocalDate): String {
    val thisYear = start.year == LocalDate.now().year && end.year == start.year
    var flags = DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH
    flags = flags or if (thisYear) DateUtils.FORMAT_NO_YEAR else DateUtils.FORMAT_SHOW_YEAR
    // Noon on the last day, so the range is read as inclusive of that day.
    return DateUtils.formatDateRange(context, start.millis(), end.millis() + 12 * 3_600_000L, flags)
}

/** The picker works in UTC midnights; turn them into local calendar dates and back. */
private fun Long.utcDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
private fun LocalDate.utcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

/**
 * One row of filter chips: quick presets, then a chip that opens a calendar. A picked range
 * replaces the calendar chip's label; the dialog can clear it.
 */
@Composable
internal fun DateChips(selected: DateRange, oldest: Long?, onSelect: (DateRange) -> Unit) {
    val context = LocalContext.current
    var picking by remember { mutableStateOf(false) }
    val custom = selected.kind == DateRange.Kind.CUSTOM
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 4.dp)) {
        items(DateRange.presets(), key = { it.kind }) { r ->
            val on = selected.kind == r.kind
            FilterChip(
                selected = on, onClick = { onSelect(r) },
                label = { Text(r.kind.label) },
                leadingIcon = if (on) { { Icon(Icons.Rounded.Check, null, Modifier.size(FilterChipDefaults.IconSize)) } } else null,
            )
        }
        item(key = "custom") {
            FilterChip(
                selected = custom, onClick = { picking = true },
                label = { Text(if (custom) selected.label(context) else DateRange.Kind.CUSTOM.label) },
                leadingIcon = { Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(FilterChipDefaults.IconSize)) },
            )
        }
    }
    if (picking) RangeDialog(selected, oldest, onDismiss = { picking = false }) { picking = false; onSelect(it) }
}

@Composable
private fun RangeDialog(current: DateRange, oldest: Long?, onDismiss: () -> Unit, onPick: (DateRange) -> Unit) {
    val context = LocalContext.current
    val today = LocalDate.now()
    val first = oldest?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() } ?: today
    val custom = current.kind == DateRange.Kind.CUSTOM
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = if (custom) current.start?.utcMillis() else null,
        initialSelectedEndDateMillis = if (custom) current.end?.utcMillis() else null,
        yearRange = first.year..today.year,
        selectableDates = object : SelectableDates {
            // Only days that can have anything saved: from the oldest entry up to today.
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis.utcDate().let { it in first..today }
            override fun isSelectableYear(year: Int) = year in first.year..today.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = state.selectedStartDateMillis != null,
                onClick = {
                    val s = state.selectedStartDateMillis!!.utcDate()
                    val e = state.selectedEndDateMillis?.utcDate() ?: s
                    onPick(DateRange(DateRange.Kind.CUSTOM, s, e))
                },
            ) { Text("Show") }
        },
        dismissButton = {
            if (custom) TextButton(onClick = { onPick(DateRange.ANY) }) { Text("Clear") }
            else TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    ) {
        DateRangePicker(
            state,
            title = { Text("Show notifications from", Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)) },
            // The default headline uses the display font, which wraps; a smaller one fits on a line.
            headline = {
                val s = state.selectedStartDateMillis?.utcDate()
                val e = state.selectedEndDateMillis?.utcDate()
                Text(
                    when {
                        s == null -> "Choose a day or range"
                        e == null -> "${rangeText(context, s, s)} – …"
                        else -> rangeText(context, s, e)
                    },
                    Modifier.padding(start = 24.dp, end = 12.dp, bottom = 12.dp),
                    style = MaterialTheme.typography.headlineSmall, maxLines = 1,
                )
            },
        )
    }
}
