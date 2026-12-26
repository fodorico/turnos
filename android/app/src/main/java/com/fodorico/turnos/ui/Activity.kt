package com.fodorico.turnos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fodorico.turnos.R
import com.fodorico.turnos.data.Panel
import com.fodorico.turnos.domain.ActivityEntry
import com.fodorico.turnos.domain.BookingStatus
import com.fodorico.turnos.domain.Business
import com.fodorico.turnos.domain.Money
import java.time.LocalDate

/** Who in the team did what in the panel, one day at a time. */
@Composable
fun ActivityDialog(deps: AppDeps, panel: Panel, business: Business, onDismiss: () -> Unit) {
    var date by remember { mutableStateOf(LocalDate.now(deps.clock.withZone(business.timezone))) }
    val loaded = rememberLoad(date) { panel.activity(date, date) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.activity_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DayBar(date, { date = it })
                Loading(loaded) { entries ->
                    if (entries.isEmpty()) Text(stringResource(R.string.activity_empty), style = MaterialTheme.typography.bodySmall)
                    entries.forEachIndexed { index, entry ->
                        if (index > 0) HorizontalDivider()
                        Column(Modifier.testTag("activity_${entry.id}")) {
                            Text(
                                "${time(entry.at, business.timezone)} · ${entry.userName.ifBlank { stringResource(R.string.activity_someone) }}",
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Text(activityText(entry, business), style = MaterialTheme.typography.bodyMedium)
                            if (entry.customerName.isNotBlank()) {
                                val start = entry.bookingStartsAt?.let { "${day(it.atZone(business.timezone).toLocalDate())} ${time(it, business.timezone)}" }
                                Text(listOfNotNull(entry.customerName, entry.serviceName.ifBlank { null }, start).joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun activityText(entry: ActivityEntry, business: Business): String {
    val count = (entry.amountMinor ?: 0).toInt()
    val money = Money.format(entry.amountMinor ?: 0, business.currency)
    return when (entry.action) {
        "booking_created" -> stringResource(R.string.activity_booking_created)
        "series_created" -> stringResource(R.string.activity_series_created, count)
        "series_cancelled" -> stringResource(R.string.activity_series_cancelled, count)
        "status_changed" -> stringResource(
            R.string.activity_status_changed,
            BookingStatus.entries.firstOrNull { it.api == entry.status }?.let { statusLabel(it) } ?: entry.status,
        )
        "booking_moved" -> stringResource(
            R.string.activity_booking_moved,
            entry.movedTo?.let { "${day(it.atZone(business.timezone).toLocalDate())} ${time(it, business.timezone)}" }.orEmpty(),
        )
        "staff_note" -> stringResource(R.string.activity_staff_note)
        "payment_taken" -> stringResource(R.string.activity_payment_taken, money)
        "payment_undone" -> stringResource(R.string.activity_payment_undone, money)
        else -> entry.action
    }
}
