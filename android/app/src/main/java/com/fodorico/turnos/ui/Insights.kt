package com.fodorico.turnos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.fodorico.turnos.R
import com.fodorico.turnos.data.Panel
import com.fodorico.turnos.domain.Business
import com.fodorico.turnos.domain.Money
import com.fodorico.turnos.domain.Report
import com.fodorico.turnos.domain.Review
import com.fodorico.turnos.domain.Stars
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

private enum class Period(val label: Int) { WEEK(R.string.period_week), MONTH(R.string.period_month), LAST_MONTH(R.string.period_last_month) }

private fun range(period: Period, today: LocalDate): Pair<LocalDate, LocalDate> = when (period) {
    Period.WEEK -> today.minusDays(6) to today
    Period.MONTH -> today.withDayOfMonth(1) to today
    Period.LAST_MONTH -> today.minusMonths(1).withDayOfMonth(1).let { it to it.plusMonths(1).minusDays(1) }
}

private fun percent(value: Double?): String = value?.let { "${(it * 100).roundToInt()} %" } ?: "–"

/** Bookings, revenue, no-shows and occupancy for a period. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportDialog(deps: AppDeps, panel: Panel, business: Business, onDismiss: () -> Unit) {
    var period by remember { mutableStateOf(Period.MONTH) }
    val today = LocalDate.now(deps.clock.withZone(business.timezone))
    val (from, to) = range(period, today)
    val loaded = rememberLoad(period) { panel.report(from, to) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reports_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Period.entries.forEach { item -> FilterChip(period == item, { period = item }, label = { Text(stringResource(item.label)) }) }
                }
                Text("$from – $to", style = MaterialTheme.typography.bodySmall)
                Loading(loaded) { report -> ReportBody(report) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun ReportBody(report: Report) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("report")) {
        Text(stringResource(R.string.report_revenue, Money.format(report.revenueMinor, report.currency)), style = MaterialTheme.typography.titleMedium)
        report.previous?.let { before ->
            val revenue = com.fodorico.turnos.domain.PeriodTotals.change(report.revenueMinor, before.revenueMinor)
            val count = com.fodorico.turnos.domain.PeriodTotals.change(report.bookings.toLong(), before.bookings.toLong())
            Text(
                stringResource(
                    R.string.report_previous,
                    Money.format(before.revenueMinor, report.currency),
                    before.bookings,
                    revenue?.let { signed(it) } ?: "–",
                    count?.let { signed(it) } ?: "–",
                ),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("report_previous"),
            )
        }
        report.monthGoal?.let { goal ->
            Text(
                stringResource(R.string.report_month_goal, Money.format(goal.revenueMinor, report.currency), Money.format(goal.goalMinor, report.currency), goal.percent),
                modifier = Modifier.testTag("report_month_goal"),
            )
            LinearProgressIndicator(progress = { (goal.percent / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
        }
        Text(stringResource(R.string.report_deposits, Money.format(report.depositsMinor, report.currency)))
        Text(stringResource(R.string.report_bookings, report.bookings, report.completed, report.noShows, report.cancelled))
        Text(stringResource(R.string.report_no_shows, percent(report.noShowRate)))
        Text(stringResource(R.string.report_occupancy, percent(report.occupancy)))
        Text(stringResource(R.string.report_new_customers, report.newCustomers))
        if (report.customersCame > 0) {
            Text(
                stringResource(R.string.report_returning, report.returningCustomers, report.customersCame, percent(report.returnRate)),
                modifier = Modifier.testTag("report_returning"),
            )
        }
        report.averageTicketMinor?.let {
            Text(stringResource(R.string.report_average_ticket, Money.format(it, report.currency)), modifier = Modifier.testTag("report_average_ticket"))
        }
        report.averageLeadHours?.let { hours ->
            Text(
                if (hours < 24) stringResource(R.string.report_lead_hours, Math.round(hours).toInt())
                else stringResource(R.string.report_lead_days, Math.round(hours / 24).toInt()),
                modifier = Modifier.testTag("report_lead"),
            )
        }
        if (report.cancelReasons.isNotEmpty()) {
            Text(stringResource(R.string.report_cancel_reasons), style = MaterialTheme.typography.titleSmall)
            report.cancelReasons.forEach {
                Text("${it.reason.ifBlank { stringResource(R.string.report_no_reason) }}: ${it.count}", style = MaterialTheme.typography.bodySmall)
            }
        }
        report.onlineShare?.let { share ->
            Text(
                stringResource(R.string.report_source, report.onlineBookings, report.panelBookings, percent(share)),
                modifier = Modifier.testTag("report_source"),
            )
        }
        report.ratingAverage?.let { Text(stringResource(R.string.report_rating, Stars.text(it), report.reviews)) }
        if (report.services.isNotEmpty()) {
            Text(stringResource(R.string.report_by_service), style = MaterialTheme.typography.titleSmall)
            report.services.forEach {
                Text("${it.name}: ${it.bookings} · ${Money.format(it.revenueMinor, report.currency)}", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (report.categories.isNotEmpty()) {
            Text(stringResource(R.string.report_by_category), style = MaterialTheme.typography.titleSmall)
            val none = stringResource(R.string.report_no_category)
            report.categories.forEach {
                Text(
                    "${it.category.ifBlank { none }}: ${it.bookings} · ${Money.format(it.revenueMinor, report.currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("report_category"),
                )
            }
        }
        if (report.topCustomers.isNotEmpty()) {
            Text(stringResource(R.string.report_top_customers), style = MaterialTheme.typography.titleSmall)
            report.topCustomers.take(5).forEach {
                Text(
                    stringResource(R.string.report_top_customer_line, it.name, it.visits, Money.format(it.spentMinor, report.currency)),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("report_top_${it.customerId}"),
                )
            }
        }
        if (report.busyHours.isNotEmpty()) {
            Text(stringResource(R.string.report_busy_hours), style = MaterialTheme.typography.titleSmall)
            report.busyHours.take(5).forEach {
                val weekday = java.time.DayOfWeek.of(it.weekday + 1).getDisplayName(java.time.format.TextStyle.FULL, appLocale())
                    .replaceFirstChar { c -> c.titlecase(appLocale()) }
                Text(
                    stringResource(R.string.report_busy_line, weekday, "%02d:00".format(it.hour), it.bookings),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("report_busy_${it.weekday}_${it.hour}"),
                )
            }
        }
        if (report.resources.isNotEmpty()) {
            Text(stringResource(R.string.report_by_resource), style = MaterialTheme.typography.titleSmall)
            report.resources.forEach {
                Text("${it.name}: ${it.bookings} · ${percent(it.occupancy)}", style = MaterialTheme.typography.bodySmall)
                if (it.commissionMinor > 0) {
                    Text(
                        stringResource(R.string.report_commission, it.name, Money.format(it.revenueMinor, report.currency), Money.format(it.commissionMinor, report.currency)),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("report_commission"),
                    )
                }
            }
        }
    }
}

/** Every review, with a switch to keep one off the booking page. */
@Composable
fun ReviewsDialog(panel: Panel, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    val loaded = rememberLoad(version) { panel.reviews() }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var replying by remember { mutableStateOf<Review?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reviews_title)) },
        text = {
            Loading(loaded) { reviews ->
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (reviews.isEmpty()) Text(stringResource(R.string.reviews_empty))
                    reviews.forEach { review ->
                        Column {
                            Text("${Stars.text(review.rating.toDouble())} · ${review.customerName} · ${review.serviceName}", style = MaterialTheme.typography.labelLarge)
                            if (review.comment.isNotBlank()) Text(review.comment, style = MaterialTheme.typography.bodySmall)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(!review.hidden, { shown ->
                                    scope.launch {
                                        try {
                                            panel.setReviewHidden(review.id, !shown)
                                            version++
                                        } catch (e: Exception) {
                                            snackbar.showSnackbar(errorMessage(context, e))
                                        }
                                    }
                                })
                                Text(stringResource(if (review.hidden) R.string.review_hidden else R.string.review_shown))
                            }
                            if (review.reply.isNotBlank()) {
                                Text(
                                    stringResource(R.string.review_reply_shown, review.reply),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(start = 12.dp).testTag("review_reply_${review.id}"),
                                )
                            }
                            TextButton(onClick = { replying = review }, modifier = Modifier.testTag("review_reply_button_${review.id}")) {
                                Text(stringResource(if (review.reply.isBlank()) R.string.review_reply else R.string.review_reply_edit))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
    replying?.let { review ->
        ReplyDialog(review, onDismiss = { replying = null }) { text ->
            scope.launch {
                try {
                    panel.replyToReview(review.id, text)
                    replying = null
                    version++
                } catch (e: Exception) {
                    snackbar.showSnackbar(errorMessage(context, e))
                }
            }
        }
    }
}

/** Write, change or take down the business's public answer to one review. */
@Composable
private fun ReplyDialog(review: Review, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(review.reply) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.review_reply_title, review.customerName)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (review.comment.isNotBlank()) Text(review.comment, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(500) },
                    label = { Text(stringResource(R.string.review_reply_label)) },
                    supportingText = { Text(stringResource(R.string.review_reply_hint)) },
                    modifier = Modifier.fillMaxWidth().testTag("review_reply_text"),
                )
                if (review.reply.isNotBlank()) {
                    TextButton(onClick = { onSave("") }, modifier = Modifier.testTag("review_reply_remove")) {
                        Text(stringResource(R.string.review_reply_remove))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text.trim()) }, enabled = text.isNotBlank(), modifier = Modifier.testTag("review_reply_save")) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** The team's accounts: add staff, turn their access off or on, and link each to its agenda. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeamDialog(panel: Panel, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    val loaded = rememberLoad(version) { panel.staff() }
    val resources = rememberLoad(Unit) { panel.resources().filter { it.active } }
    var email by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    fun run(action: suspend () -> Unit) {
        scope.launch {
            try {
                action()
                version++
            } catch (e: Exception) {
                snackbar.showSnackbar(errorMessage(context, e))
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.team_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.team_note), style = MaterialTheme.typography.bodySmall)
                Loading(loaded) { members ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        members.forEach { member ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(member.fullName, style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        member.email + " · " + stringResource(if (member.owner) R.string.team_owner else R.string.team_staff),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                if (!member.owner) Switch(member.active, { active -> run { panel.setStaffActive(member.id, active) } })
                            }
                            val choices = (resources.state as? Load.Ready)?.value.orEmpty()
                            if (choices.isNotEmpty()) {
                                Text(stringResource(R.string.team_agenda), style = MaterialTheme.typography.labelSmall)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(member.resourceId == null, { run { panel.linkStaff(member.id, null) } }, label = { Text(stringResource(R.string.team_no_agenda)) })
                                    choices.forEach { resource ->
                                        FilterChip(
                                            member.resourceId == resource.id,
                                            { run { panel.linkStaff(member.id, resource.id) } },
                                            label = { Text(resource.name) },
                                            modifier = Modifier.testTag("team_link_${member.id}_${resource.id}"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Text(stringResource(R.string.team_add), style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.full_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    email,
                    { email = it.trim() },
                    label = { Text(stringResource(R.string.email)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth().testTag("team_email"),
                )
                OutlinedTextField(
                    password,
                    { password = it },
                    label = { Text(stringResource(R.string.team_password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = {
                        run {
                            panel.addStaff(email, name.trim(), password)
                            email = ""
                            name = ""
                            password = ""
                        }
                    },
                    enabled = name.isNotBlank() && "@" in email && password.length >= 10,
                    modifier = Modifier.fillMaxWidth().testTag("team_add"),
                ) { Text(stringResource(R.string.team_add)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

/** The agenda as a calendar feed for Google Calendar or the phone. */
@Composable
fun CalendarDialog(deps: AppDeps, panel: Panel, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    var rotate by remember { mutableStateOf(false) }
    val loaded = rememberLoad(version) { if (rotate) panel.rotateCalendar() else panel.calendarUrl() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.calendar_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.calendar_note), style = MaterialTheme.typography.bodySmall)
                Loading(loaded) { url ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(url, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("calendar_url"))
                        OutlinedButton(onClick = { deps.onShare(url) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.calendar_share)) }
                        TextButton(onClick = {
                            rotate = true
                            version++
                        }) { Text(stringResource(R.string.calendar_rotate)) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}


/** A change in percent with its sign, like +12 % or −5 %. */
private fun signed(value: Int): String = if (value > 0) "+$value %" else if (value < 0) "−${-value} %" else "0 %"
