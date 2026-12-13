package com.conreo.couchytv.ui.home.statusbar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.os.ConfigurationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.conreo.couchytv.data.DATE_FORMATS
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.delay

@Immutable
internal data class ClockText(val time: String, val date: String)

@Composable
internal fun rememberClock(h24: Boolean, dateFormat: Int): ClockText {
    val resumes = rememberResumeCount()
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current).get(0) ?: Locale.getDefault()
    val time = minuteText(if (h24) "HH:mm" else "h:mm a", locale, resumes)
    val date = minuteText(DATE_FORMATS.getOrElse(dateFormat) { "" }, locale, resumes)
    return ClockText(time, date)
}

@Composable
private fun rememberResumeCount(): Int {
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumes by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumes++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return resumes
}

@Composable
private fun minuteText(pattern: String, locale: Locale, refresh: Int): String {
    val text by produceState(initialValue = "", pattern, locale, refresh) {
        if (pattern.isEmpty()) { value = ""; return@produceState }
        val fmt = SimpleDateFormat(pattern, locale)
        while (true) {
            value = fmt.format(Date())
            delay(untilNextMinute())
        }
    }
    return text
}

private fun untilNextMinute(): Duration =
    1.minutes - (System.currentTimeMillis() % 60_000).milliseconds + 50.milliseconds
