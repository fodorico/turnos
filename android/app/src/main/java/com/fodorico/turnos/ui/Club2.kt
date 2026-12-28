package com.fodorico.turnos.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fodorico.turnos.R
import com.fodorico.turnos.data.Panel
import com.fodorico.turnos.domain.Business
import com.fodorico.turnos.domain.Money
import com.fodorico.turnos.domain.NoShowsBy
import com.fodorico.turnos.domain.QueueAction
import com.fodorico.turnos.domain.QueueTool
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

@Composable
private fun Dialog2(title: String, tag: String, onDismiss: () -> Unit, content: @Composable (run: (suspend () -> Unit) -> Unit) -> Unit) {
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val run: (suspend () -> Unit) -> Unit = { block ->
        scope.launch {
            try {
                block()
            } catch (e: Exception) {
                snackbar.showSnackbar(errorMessage(context, e))
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).testTag(tag), verticalArrangement = Arrangement.spacedBy(8.dp)) { content(run) }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun Line2(label: String, value: String, strong: Boolean = false, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.weight(1f), fontWeight = if (strong) FontWeight.Bold else null)
        Text(value, fontWeight = if (strong) FontWeight.Bold else null)
    }
}

private fun oneDecimal(value: Double): String = "%.1f".format(value)

/** More reports: regulars at risk, no-shows, money by hour, low demand, free hours, team, month and year. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClubReportsDialog(deps: AppDeps, panel: Panel, business: Business, today: LocalDate, onDismiss: () -> Unit) {
    var page by remember { mutableStateOf("outlook") }
    var by by remember { mutableStateOf(NoShowsBy.SERVICE) }
    val month = YearMonth.from(today)
    val cur = business.currency
    val pages = listOf(
        "outlook" to R.string.outlook_title,
        "at_risk" to R.string.at_risk_title,
        "no_shows" to R.string.no_shows_title,
        "by_hour" to R.string.by_hour_title,
        "low_demand" to R.string.low_demand_title,
        "free_hours" to R.string.free_hours_title,
        "team_pay" to R.string.team_pay_title,
        "year" to R.string.year_title,
        "tips" to R.string.tips_split_title,
        "line" to R.string.queue_report_title,
        "more" to R.string.more_reports_title,
        "growth" to R.string.growth_reports_title,
    )
    Dialog2(stringResource(R.string.club_reports_title), "club_reports", onDismiss) { _ ->
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pages.forEach { (key, label) -> FilterChip(page == key, { page = key }, label = { Text(stringResource(label)) }, modifier = Modifier.testTag("report_page_$key")) }
        }
        HorizontalDivider()
        when (page) {
            "more" -> MoreReportsPage(panel, business, today)
            "growth" -> GrowthReportsPage(panel, business)
            "outlook" -> Loading(rememberLoad(month) { panel.outlook(month) }) { o ->
                Line2(stringResource(R.string.outlook_earned), Money.format(o.earnedMinor, cur))
                Line2(stringResource(R.string.outlook_ahead), Money.format(o.bookedAheadMinor, cur))
                Line2(stringResource(R.string.outlook_projected), Money.format(o.projectedMinor, cur), strong = true, modifier = Modifier.testTag("outlook_projected"))
                Line2(stringResource(R.string.outlook_expenses), Money.format(o.expensesMinor, cur))
                if (o.fixedExpensesMinor > 0) Line2(stringResource(R.string.outlook_fixed), Money.format(o.fixedExpensesMinor, cur))
                Text(
                    if (o.toBreakEvenMinor > 0) stringResource(R.string.outlook_to_break_even, Money.format(o.toBreakEvenMinor, cur)) else stringResource(R.string.outlook_broke_even),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (o.members > 0) Text(stringResource(R.string.outlook_members, o.members, Money.format(o.membersMonthlyMinor, cur)), style = MaterialTheme.typography.bodySmall)
            }
            "at_risk" -> Loading(rememberLoad("risk") { panel.atRisk() }) { risk ->
                Text(stringResource(R.string.at_risk_note, Money.format(risk.revenueAtRiskMinor, cur)), style = MaterialTheme.typography.bodySmall)
                if (risk.customers.isEmpty()) Text(stringResource(R.string.at_risk_empty), style = MaterialTheme.typography.bodySmall)
                risk.customers.forEach { c ->
                    BorderCard(modifier = Modifier.testTag("at_risk_${c.customerId}")) {
                        Text(c.name, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.at_risk_line, c.daysSince, c.usualDays, c.visits, Money.format(c.averageMinor, cur)), style = MaterialTheme.typography.bodySmall)
                        if (c.phone.isNotBlank()) {
                            val hello = stringResource(R.string.at_risk_hello, c.name.substringBefore(' '), business.name)
                            TextButton(onClick = {
                                deps.onOpenUrl("https://wa.me/${c.phone.filter(Char::isDigit)}?text=${java.net.URLEncoder.encode(hello, Charsets.UTF_8)}")
                            }) { Text(stringResource(R.string.at_risk_write)) }
                        }
                    }
                }
            }
            "no_shows" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(by == NoShowsBy.SERVICE, { by = NoShowsBy.SERVICE }, label = { Text(stringResource(R.string.no_shows_by_service)) })
                    FilterChip(by == NoShowsBy.HOUR, { by = NoShowsBy.HOUR }, label = { Text(stringResource(R.string.no_shows_by_hour)) })
                }
                Loading(rememberLoad(by) { panel.noShowRates(by) }) { rows ->
                    if (rows.isEmpty()) Text(stringResource(R.string.report_empty_90), style = MaterialTheme.typography.bodySmall)
                    rows.forEach { Line2(it.label, stringResource(R.string.no_shows_line, it.missed, it.total, Math.round(it.rate * 100).toInt())) }
                }
            }
            "by_hour" -> Loading(rememberLoad("hour") { panel.revenueByHour() }) { rows ->
                if (rows.isEmpty()) Text(stringResource(R.string.report_empty_90), style = MaterialTheme.typography.bodySmall)
                val top = rows.maxOfOrNull { it.amountMinor } ?: 0
                rows.forEach { Line2("%02d:00 · %d".format(it.hour, it.count), Money.format(it.amountMinor, cur), strong = it.amountMinor == top && top > 0) }
            }
            "low_demand" -> Loading(rememberLoad("low") { panel.lowDemand() }) { rows ->
                Text(stringResource(R.string.low_demand_note), style = MaterialTheme.typography.bodySmall)
                rows.forEach { Line2(it.name, stringResource(R.string.low_demand_line, it.count)) }
            }
            "free_hours" -> Loading(rememberLoad("free") { panel.freeHours() }) { rows ->
                Text(stringResource(R.string.free_hours_note), style = MaterialTheme.typography.bodySmall)
                rows.filter { it.freeHours > 0 || it.bookedHours > 0 }.sortedByDescending { it.freeHours }.forEach {
                    Line2(weekdayName(it.weekday), stringResource(R.string.free_hours_line, oneDecimal(it.freeHours), oneDecimal(it.bookedHours)))
                }
            }
            "team_pay" -> Loading(rememberLoad(month, "team") { panel.teamPay(month) }) { rows ->
                rows.forEach { r ->
                    BorderCard {
                        Text(r.name, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.team_pay_line, oneDecimal(r.hoursWorked), Money.format(r.revenueMinor, cur)), style = MaterialTheme.typography.bodySmall)
                        r.revenuePerHourMinor?.let { Text(stringResource(R.string.team_pay_per_hour, Money.format(it, cur)), style = MaterialTheme.typography.bodySmall) }
                        if (r.hourlyPayMinor > 0) Text(stringResource(R.string.team_pay_hourly, Money.format(r.hourlyPayMinor, cur)), style = MaterialTheme.typography.bodySmall)
                        if (r.chairRentMinor > 0) Text(stringResource(R.string.team_pay_rent, Money.format(r.chairRentMinor, cur)), style = MaterialTheme.typography.bodySmall)
                        if (r.feesMinor > 0) Text(stringResource(R.string.team_pay_fees, Money.format(r.feesMinor, cur)), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            "year" -> Loading(rememberLoad(today.year) { panel.yearReport(today.year) }) { year ->
                year.months.filter { it.bookings > 0 || it.expensesMinor > 0 }.forEach { m ->
                    Line2("${m.month} · ${m.completed}/${m.bookings}", Money.format(m.revenueMinor - m.expensesMinor, cur))
                }
                Line2(stringResource(R.string.year_total), Money.format(year.months.sumOf { it.revenueMinor }, cur), strong = true, modifier = Modifier.testTag("year_total"))
            }
            "tips" -> Loading(rememberLoad(today, "tips") { panel.tipsSplit(today) }) { rows ->
                if (rows.isEmpty()) Text(stringResource(R.string.tips_split_empty), style = MaterialTheme.typography.bodySmall)
                rows.forEach { Line2(it.name, Money.format(it.amountMinor, cur)) }
            }
            "line" -> Loading(rememberLoad("line") { panel.queueReport() }) { q ->
                Line2(stringResource(R.string.queue_report_joined), "${q.joined}")
                Line2(stringResource(R.string.queue_report_attended), "${q.attended}")
                Line2(stringResource(R.string.queue_report_left), "${q.left}")
                Line2(stringResource(R.string.queue_report_preferential), "${q.preferential}")
                q.averageWaitMinutes?.let { Line2(stringResource(R.string.queue_report_wait), "${Math.round(it)} min") }
            }
        }
    }
}

/** Today's walk-in line with every tool: call, done, left, move, add by hand, close and open. */
@Composable
fun LineDialog(panel: Panel, business: Business, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var preferential by remember { mutableStateOf(false) }
    val loaded = rememberLoad(version) { panel.queueToday() to panel.freeNow() }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    Dialog2(stringResource(R.string.line_title), "line_dialog", onDismiss) { run ->
        Loading(loaded) { (entries, free) ->
            if (free.isNotEmpty()) {
                GroupLabel(stringResource(R.string.free_now_title))
                free.forEach { f -> Text(f.nextAt?.let { stringResource(R.string.free_now_until, f.name, time(it, business.timezone)) } ?: stringResource(R.string.free_now_all_day, f.name), style = MaterialTheme.typography.bodySmall) }
                HorizontalDivider()
            }
            if (entries.isEmpty()) Text(stringResource(R.string.line_empty), style = MaterialTheme.typography.bodySmall)
            entries.forEach { e ->
                BorderCard(modifier = Modifier.testTag("line_entry_${e.id}")) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${e.number}. ${e.name}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (e.preferential) Tag(stringResource(R.string.queue_preferential_tag), Tone.BRAND)
                        if (e.status == "called") Tag(stringResource(R.string.queue_called_tag), Tone.OK)
                    }
                    Row {
                        if (e.status == "waiting") {
                            TextButton(onClick = { run { panel.queueAction(e.id, QueueAction.CALL); version++ } }, modifier = Modifier.testTag("line_call_${e.id}")) { Text(stringResource(R.string.line_call)) }
                            TextButton(onClick = { run { panel.queueAction(e.id, QueueAction.UP); version++ } }) { Text("↑") }
                            TextButton(onClick = { run { panel.queueAction(e.id, QueueAction.DOWN); version++ } }) { Text("↓") }
                        }
                        TextButton(onClick = { run { panel.queueAction(e.id, QueueAction.DONE); version++ } }, modifier = Modifier.testTag("line_done_${e.id}")) { Text(stringResource(R.string.line_done)) }
                        TextButton(onClick = { run { panel.queueAction(e.id, QueueAction.LEFT); version++ } }) { Text(stringResource(R.string.line_left)) }
                    }
                }
            }
        }
        HorizontalDivider()
        GroupLabel(stringResource(R.string.line_add))
        OutlinedTextField(name, { name = it.take(120) }, label = { Text(stringResource(R.string.queue_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("line_add_name"))
        OutlinedTextField(phone, { phone = it.take(40) }, label = { Text(stringResource(R.string.quote_phone)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        PreferentialBox(preferential) { preferential = it }
        Button(
            onClick = { run { panel.addToQueue(name.trim(), phone.trim(), preferential); name = ""; phone = ""; preferential = false; version++ } },
            enabled = name.isNotBlank(),
            modifier = Modifier.fillMaxWidth().testTag("line_add_button"),
        ) { Text(stringResource(R.string.add)) }
        HorizontalDivider()
        Row {
            TextButton(onClick = { run { val sent = panel.queueTool(QueueTool.CLOSE); snackbar.showSnackbar(context.getString(R.string.line_closed_sent, sent)); version++ } }, modifier = Modifier.testTag("line_close")) {
                Text(stringResource(R.string.line_close))
            }
            TextButton(onClick = { run { panel.queueTool(QueueTool.OPEN); snackbar.showSnackbar(context.getString(R.string.line_opened)); version++ } }) {
                Text(stringResource(R.string.line_open))
            }
        }
    }
}

/** Day tools: the next free times, close the rest of today, write to a professional's customers. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayHelpDialog(panel: Panel, business: Business, onDismiss: () -> Unit) {
    var serviceId by remember { mutableStateOf<Int?>(null) }
    var resourceId by remember { mutableStateOf<Int?>(null) }
    var reason by remember { mutableStateOf("") }
    var confirmClose by remember { mutableStateOf(false) }
    var noticeResource by remember { mutableStateOf<Int?>(null) }
    var notice by remember { mutableStateOf("") }
    val base = rememberLoad("base") { panel.services().filter { it.active } to panel.resources().filter { it.active } }
    val found = rememberLoad(serviceId, resourceId) { serviceId?.let { panel.findSlots(it, resourceId, 8) }.orEmpty() }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    Dialog2(stringResource(R.string.day_help_title), "day_help", onDismiss) { run ->
        Loading(base) { (services, resources) ->
            GroupLabel(stringResource(R.string.find_slots_title))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                services.forEach { s -> FilterChip(serviceId == s.id, { serviceId = s.id }, label = { Text(s.name) }, modifier = Modifier.testTag("find_service_${s.id}")) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(resourceId == null, { resourceId = null }, label = { Text(stringResource(R.string.any_pro_label)) })
                resources.forEach { r -> FilterChip(resourceId == r.id, { resourceId = r.id }, label = { Text(r.name) }) }
            }
            if (serviceId != null) {
                Loading(found) { slots ->
                    if (slots.isEmpty()) Text(stringResource(R.string.find_slots_none), style = MaterialTheme.typography.bodySmall)
                    slots.forEach { Text("${dayAndTime(it.startsAt, business.timezone)} · ${it.resourceName}", modifier = Modifier.testTag("found_slot")) }
                }
            }
            HorizontalDivider()
            GroupLabel(stringResource(R.string.close_rest_title))
            Text(stringResource(R.string.close_rest_note), style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(reason, { reason = it.take(200) }, label = { Text(stringResource(R.string.close_rest_reason)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("close_rest_reason"))
            Button(onClick = { confirmClose = true }, enabled = reason.isNotBlank(), modifier = Modifier.fillMaxWidth().testTag("close_rest")) { Text(stringResource(R.string.close_rest_button)) }
            HorizontalDivider()
            GroupLabel(stringResource(R.string.notify_pro_title))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                resources.forEach { r -> FilterChip(noticeResource == r.id, { noticeResource = r.id }, label = { Text(r.name) }, modifier = Modifier.testTag("notify_pro_${r.id}")) }
            }
            OutlinedTextField(notice, { notice = it.take(500) }, label = { Text(stringResource(R.string.notify_pro_body)) }, modifier = Modifier.fillMaxWidth().testTag("notify_pro_body"))
            Button(
                onClick = {
                    val target = noticeResource ?: return@Button
                    run {
                        val sent = panel.notifyResourceCustomers(target, notice.trim())
                        snackbar.showSnackbar(context.getString(R.string.notify_pro_sent, sent))
                        notice = ""
                    }
                },
                enabled = noticeResource != null && notice.isNotBlank(),
                modifier = Modifier.fillMaxWidth().testTag("notify_pro_send"),
            ) { Text(stringResource(R.string.notify_pro_send)) }
        }
        if (confirmClose) {
            AlertDialog(
                onDismissRequest = { confirmClose = false },
                title = { Text(stringResource(R.string.close_rest_title)) },
                text = { Text(stringResource(R.string.close_rest_confirm)) },
                confirmButton = {
                    TextButton(onClick = {
                        confirmClose = false
                        run {
                            val sent = panel.closeRestOfDay(reason.trim())
                            snackbar.showSnackbar(context.getString(R.string.close_rest_done, sent))
                            reason = ""
                        }
                    }, modifier = Modifier.testTag("close_rest_yes")) { Text(stringResource(R.string.close_rest_button)) }
                },
                dismissButton = { TextButton(onClick = { confirmClose = false }) { Text(stringResource(R.string.cancel)) } },
            )
        }
    }
}

private fun readPicked(context: android.content.Context, uri: Uri): Triple<String, String, ByteArray>? {
    val resolver = context.contentResolver
    val type = resolver.getType(uri) ?: return null
    var name = "archivo"
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) name = cursor.getString(0) ?: name
    }
    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    return Triple(name, type, bytes)
}

/** On the customer's card: their plan, what they owe, formulas and files. */
@Composable
fun CustomerClubCard(panel: Panel, business: Business, customerId: Int) {
    var version by remember { mutableIntStateOf(0) }
    var formula by remember { mutableStateOf("") }
    val loaded = rememberLoad(customerId, version) { panel.customerClub(customerId) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val cur = business.currency
    fun run(block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
                version++
            } catch (e: Exception) {
                snackbar.showSnackbar(errorMessage(context, e))
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            run {
                val picked = readPicked(context, uri) ?: throw IllegalArgumentException("unreadable")
                panel.addCustomerFile(customerId, picked.first, picked.second, picked.third)
            }
        }
    }
    Loading(loaded) { club ->
        Column(Modifier.testTag("customer_club"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            club.membership?.let { m ->
                Tag(stringResource(R.string.customer_club_plan, m.planName, day(m.renewsOn)), Tone.BRAND, modifier = Modifier.testTag("customer_club_plan"))
            }
            if (club.debtMinor > 0) Tag(stringResource(R.string.customer_club_debt, Money.format(club.debtMinor, cur)), Tone.WARN, modifier = Modifier.testTag("customer_club_debt"))
            Text(stringResource(R.string.formulas_title), style = MaterialTheme.typography.titleSmall)
            club.formulas.forEach { f ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(f.text, style = MaterialTheme.typography.bodyMedium)
                        Text(shortDateTime(f.createdAt, business.timezone), style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { run { panel.deleteFormula(f.id) } }) { Text(stringResource(R.string.block_delete)) }
                }
            }
            OutlinedTextField(formula, { formula = it.take(1000) }, label = { Text(stringResource(R.string.formula_new)) }, modifier = Modifier.fillMaxWidth().testTag("formula_text"))
            TextButton(onClick = { run { panel.addFormula(customerId, formula.trim()); formula = "" } }, enabled = formula.isNotBlank(), modifier = Modifier.testTag("formula_add")) {
                Text(stringResource(R.string.add))
            }
            Text(stringResource(R.string.files_title), style = MaterialTheme.typography.titleSmall)
            if (club.files.isEmpty()) Text(stringResource(R.string.files_empty), style = MaterialTheme.typography.bodySmall)
            club.files.forEach { file ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${file.name} · ${shortDateTime(file.createdAt, business.timezone)}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { run { panel.deleteCustomerFile(file.id) } }) { Text(stringResource(R.string.block_delete)) }
                }
            }
            TextButton(onClick = { picker.launch("*/*") }, modifier = Modifier.padding(0.dp).testTag("file_add")) { Text(stringResource(R.string.file_add)) }
        }
    }
}
