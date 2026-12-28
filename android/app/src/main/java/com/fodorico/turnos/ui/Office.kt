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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fodorico.turnos.R
import com.fodorico.turnos.data.Panel
import com.fodorico.turnos.domain.Booking
import com.fodorico.turnos.domain.Business
import com.fodorico.turnos.domain.CouponKind
import com.fodorico.turnos.domain.Money
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** Runs a change, shows its error, then calls [after]. */
@Composable
private fun rememberRun(after: () -> Unit = {}): (suspend () -> Unit) -> Unit {
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    return { block ->
        scope.launch {
            try {
                block()
                after()
            } catch (e: Exception) {
                snackbar.showSnackbar(errorMessage(context, e))
            }
        }
    }
}

@Composable
private fun OfficeDialog(title: String, tag: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()).testTag(tag), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() } },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

/** Asks before something that can't be undone. */
@Composable
private fun Confirm(text: String, action: String, tag: String, onDismiss: () -> Unit, onYes: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(text) },
        confirmButton = { TextButton(onClick = { onDismiss(); onYes() }, modifier = Modifier.testTag(tag)) { Text(action) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun parseDay(text: String): LocalDate? = text.trim().takeIf { it.isNotEmpty() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

private fun parseTime(text: String): LocalTime? = text.trim().takeIf { it.isNotEmpty() }?.let { runCatching { LocalTime.parse(it) }.getOrNull() }

/** On a booking: its marks and labels, and a button to the rest of the fixes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookingOfficeRow(panel: Panel, booking: Booking, business: Business, onChanged: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    if (booking.flagged || booking.labels.isNotEmpty() || booking.proposedStartsAt != null) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (booking.flagged) Tag(stringResource(R.string.booking_flagged), Tone.WARN, modifier = Modifier.testTag("booking_flagged"))
            booking.labels.forEach { Tag(it) }
            booking.proposedStartsAt?.let { Tag(stringResource(R.string.booking_proposed, dayAndTime(it, business.timezone)), Tone.BRAND) }
        }
    }
    TextButton(onClick = { open = true }, modifier = Modifier.testTag("booking_more")) { Text(stringResource(R.string.booking_more)) }
    if (open) BookingMoreDialog(panel, booking, business, onDismiss = { open = false }, onChanged = onChanged)
}

@Composable
private fun BookingMoreDialog(panel: Panel, booking: Booking, business: Business, onDismiss: () -> Unit, onChanged: () -> Unit) {
    val cur = business.currency
    val snackbar = LocalSnackbar.current
    var price by remember { mutableStateOf(Money.format(booking.priceMinor, cur).filter { it.isDigit() || it == ',' }) }
    var priceReason by remember { mutableStateOf("") }
    val minutesNow = java.time.Duration.between(booking.startsAt, booking.endsAt).toMinutes().toInt()
    var minutes by remember { mutableStateOf(minutesNow.toString()) }
    var proposeDay by remember { mutableStateOf("") }
    var proposeTime by remember { mutableStateOf("") }
    var labels by remember { mutableStateOf(booking.labels.joinToString(", ")) }
    val run = rememberRun { onChanged(); onDismiss() }
    val sentText = stringResource(R.string.booking_resent)
    OfficeDialog(stringResource(R.string.booking_more), "booking_more_dialog", onDismiss) {
        Text("${booking.customer.fullName} · ${booking.serviceName}", fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(booking.flagged, { flag -> run { panel.setFlag(booking.id, flag) } }, modifier = Modifier.testTag("booking_flag_switch"))
            Text(stringResource(R.string.booking_flag), modifier = Modifier.padding(start = 8.dp))
        }
        if (booking.status.active) {
            TextButton(onClick = { run { panel.resendConfirmation(booking.id); snackbar.showSnackbar(sentText) } }, modifier = Modifier.testTag("booking_resend")) {
                Text(stringResource(R.string.booking_resend))
            }
        }
        HorizontalDivider()
        OutlinedTextField(labels, { labels = it.take(160) }, label = { Text(stringResource(R.string.booking_labels)) }, supportingText = { Text(stringResource(R.string.booking_labels_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("booking_labels"))
        TextButton(onClick = { run { panel.setLabels(booking.id, labels.split(',').map { it.trim() }.filter { it.isNotEmpty() }) } }, modifier = Modifier.testTag("booking_labels_save")) {
            Text(stringResource(R.string.save))
        }
        HorizontalDivider()
        val priceMinor = Money.parse(price, cur)?.takeIf { it >= 0 }
        OutlinedTextField(price, { price = it }, label = { Text(stringResource(R.string.booking_price_field)) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth().testTag("booking_price"))
        OutlinedTextField(priceReason, { priceReason = it.take(200) }, label = { Text(stringResource(R.string.booking_price_reason)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        TextButton(onClick = { val minor = priceMinor ?: return@TextButton; run { panel.changePrice(booking.id, minor, priceReason.trim()) } }, enabled = priceMinor != null && priceMinor != booking.priceMinor, modifier = Modifier.testTag("booking_price_save")) {
            Text(stringResource(R.string.booking_price_save))
        }
        val minutesValue = minutes.toIntOrNull()?.takeIf { it in 5..720 }
        OutlinedTextField(minutes, { minutes = it.filter(Char::isDigit).take(3) }, label = { Text(stringResource(R.string.booking_minutes)) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth().testTag("booking_minutes"))
        TextButton(onClick = { val m = minutesValue ?: return@TextButton; run { panel.changeDuration(booking.id, m) } }, enabled = minutesValue != null && minutesValue != minutesNow, modifier = Modifier.testTag("booking_minutes_save")) {
            Text(stringResource(R.string.booking_minutes_save))
        }
        if (booking.status.active) {
            HorizontalDivider()
            Text(stringResource(R.string.booking_propose_note), style = MaterialTheme.typography.bodySmall)
            val day = parseDay(proposeDay)
            val at = parseTime(proposeTime)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(proposeDay, { proposeDay = it }, label = { Text(stringResource(R.string.special_day)) }, placeholder = { Text("2027-03-24") }, singleLine = true, modifier = Modifier.weight(1f).testTag("propose_day"))
                OutlinedTextField(proposeTime, { proposeTime = it }, label = { Text(stringResource(R.string.booking_time)) }, placeholder = { Text("15:30") }, singleLine = true, modifier = Modifier.weight(1f).testTag("propose_time"))
            }
            TextButton(
                onClick = {
                    val d = day ?: return@TextButton
                    val t = at ?: return@TextButton
                    run { panel.proposeTime(booking.id, d.atTime(t).atZone(business.timezone).toInstant()) }
                },
                enabled = day != null && at != null,
                modifier = Modifier.testTag("propose_send"),
            ) { Text(stringResource(R.string.booking_propose)) }
        }
        Text(stringResource(R.string.simulated_messages), style = MaterialTheme.typography.bodySmall)
    }
}

/** On the customer's card: credit, cancel what's coming, erase their data. */
@Composable
fun CustomerOfficeActions(panel: Panel, business: Business, customerId: Int, onChanged: () -> Unit) {
    val cur = business.currency
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    var amount by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var asking by remember { mutableStateOf("") }
    val run = rememberRun(onChanged)
    val minor = Money.parse(amount.removePrefix("-"), cur)?.takeIf { it > 0 }?.let { if (amount.trim().startsWith("-")) -it else it }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("customer_office")) {
        Text(stringResource(R.string.credit_title), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(amount, { amount = it }, label = { Text(stringResource(R.string.credit_amount)) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text), modifier = Modifier.weight(1f).testTag("credit_amount"))
            OutlinedTextField(reason, { reason = it.take(120) }, label = { Text(stringResource(R.string.close_rest_reason)) }, singleLine = true, modifier = Modifier.weight(1f))
        }
        TextButton(
            onClick = {
                val value = minor ?: return@TextButton
                run {
                    val after = panel.changeCredit(customerId, value, reason.trim())
                    snackbar.showSnackbar(context.getString(R.string.credit_after, Money.format(after, cur)))
                    amount = ""; reason = ""
                }
            },
            enabled = minor != null,
            modifier = Modifier.testTag("credit_save"),
        ) { Text(stringResource(R.string.credit_save)) }
        Row {
            TextButton(onClick = { asking = "cancel" }, modifier = Modifier.testTag("customer_cancel_upcoming")) { Text(stringResource(R.string.cancel_upcoming)) }
            TextButton(onClick = { asking = "erase" }, modifier = Modifier.testTag("customer_erase")) { Text(stringResource(R.string.erase_customer), color = MaterialTheme.colorScheme.error) }
        }
    }
    when (asking) {
        "cancel" -> Confirm(stringResource(R.string.cancel_upcoming_confirm), stringResource(R.string.cancel_upcoming), "customer_cancel_yes", { asking = "" }) {
            run { val n = panel.cancelUpcoming(customerId, ""); snackbar.showSnackbar(context.getString(R.string.cancelled_count, n)) }
        }
        "erase" -> Confirm(stringResource(R.string.erase_customer_confirm), stringResource(R.string.erase_customer), "customer_erase_yes", { asking = "" }) {
            run { panel.eraseCustomer(customerId) }
        }
    }
}

/** Customers in bulk: tags, look-alikes, import, export and erasing those long gone. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomersToolsDialog(deps: AppDeps, panel: Panel, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    var renaming by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var bulkTag by remember { mutableStateOf("") }
    val picked = remember { mutableStateListOf<Int>() }
    var csv by remember { mutableStateOf("") }
    var months by remember { mutableIntStateOf(24) }
    var eraseAsk by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val run = rememberRun { version++ }
    val loaded = rememberLoad(version) { panel.customerTags() to panel.duplicates() }
    val found = rememberLoad(query.trim(), version) { if (query.trim().length >= 2) panel.customers(query.trim()).take(8) else emptyList() }
    OfficeDialog(stringResource(R.string.customer_tools_title), "customer_tools", onDismiss) {
        Loading(loaded) { (tags, pairs) ->
            GroupLabel(stringResource(R.string.tags_title))
            if (tags.isEmpty()) Text(stringResource(R.string.tags_empty), style = MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.forEach { t -> FilterChip(renaming == t.tag, { renaming = t.tag; newName = t.tag }, label = { Text("${t.tag} (${t.count})") }, modifier = Modifier.testTag("tag_${t.tag}")) }
            }
            renaming?.let { tag ->
                OutlinedTextField(newName, { newName = it.take(30) }, label = { Text(stringResource(R.string.tag_rename)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("tag_rename_field"))
                TextButton(onClick = { run { panel.renameTag(tag, newName.trim()); renaming = null } }, enabled = newName.isNotBlank() && newName.trim() != tag, modifier = Modifier.testTag("tag_rename_save")) {
                    Text(stringResource(R.string.save))
                }
            }
            HorizontalDivider()
            GroupLabel(stringResource(R.string.bulk_tag_title))
            OutlinedTextField(query, { query = it.take(60) }, label = { Text(stringResource(R.string.customers_search)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("bulk_tag_search"))
            Loading(found) { list ->
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    list.forEach { c ->
                        FilterChip(c.id in picked, { if (c.id in picked) picked.remove(c.id) else picked.add(c.id) }, label = { Text(c.fullName) }, modifier = Modifier.testTag("bulk_pick_${c.id}"))
                    }
                }
            }
            OutlinedTextField(bulkTag, { bulkTag = it.take(30) }, label = { Text(stringResource(R.string.bulk_tag_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("bulk_tag_name"))
            Button(
                onClick = { run { val n = panel.tagCustomers(picked.toList(), bulkTag.trim()); snackbar.showSnackbar(context.getString(R.string.bulk_tag_done, n)); picked.clear(); bulkTag = "" } },
                enabled = picked.isNotEmpty() && bulkTag.isNotBlank(),
                modifier = Modifier.fillMaxWidth().testTag("bulk_tag_save"),
            ) { Text(stringResource(R.string.bulk_tag_save, picked.size)) }
            HorizontalDivider()
            GroupLabel(stringResource(R.string.duplicates_title))
            if (pairs.isEmpty()) Text(stringResource(R.string.duplicates_empty), style = MaterialTheme.typography.bodySmall)
            pairs.forEach { p ->
                BorderCard(modifier = Modifier.testTag("duplicate_${p.otherId}")) {
                    Text("${p.keepName} · ${p.otherName}", fontWeight = FontWeight.Bold)
                    Text(stringResource(if (p.reason == "phone") R.string.duplicate_phone else R.string.duplicate_name), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { run { panel.mergeCustomers(p.otherId, p.keepId) } }, modifier = Modifier.testTag("merge_${p.otherId}")) {
                        Text(stringResource(R.string.merge_into, p.keepName))
                    }
                }
            }
        }
        HorizontalDivider()
        GroupLabel(stringResource(R.string.import_customers_title))
        Text(stringResource(R.string.import_customers_note), style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(csv, { csv = it.take(100_000) }, label = { Text("CSV") }, minLines = 3, modifier = Modifier.fillMaxWidth().testTag("import_csv"))
        Button(
            onClick = {
                run {
                    val result = panel.importCustomers(csv)
                    snackbar.showSnackbar(context.getString(R.string.import_customers_done, result.created, result.updated, result.skipped.size))
                    csv = ""
                }
            },
            enabled = csv.lines().count { it.isNotBlank() } >= 2,
            modifier = Modifier.fillMaxWidth().testTag("import_customers"),
        ) { Text(stringResource(R.string.import_button)) }
        TextButton(onClick = { run { deps.onShare(panel.exportContacts()) } }, modifier = Modifier.testTag("export_contacts")) { Text(stringResource(R.string.export_contacts)) }
        HorizontalDivider()
        GroupLabel(stringResource(R.string.erase_inactive_title))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(12, 24, 36).forEach { m -> FilterChip(months == m, { months = m }, label = { Text(stringResource(R.string.months_count, m)) }) }
        }
        TextButton(onClick = { eraseAsk = true }, modifier = Modifier.testTag("erase_inactive")) { Text(stringResource(R.string.erase_inactive_button), color = MaterialTheme.colorScheme.error) }
    }
    if (eraseAsk) {
        Confirm(stringResource(R.string.erase_inactive_confirm, months), stringResource(R.string.erase_inactive_button), "erase_inactive_yes", { eraseAsk = false }) {
            run { val n = panel.eraseInactive(months); snackbar.showSnackbar(context.getString(R.string.erased_count, n)) }
        }
    }
}

/** The back office: money still to take, whole days, prices, the team, promotions and the account. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackOfficeDialog(deps: AppDeps, panel: Panel, business: Business, today: LocalDate, onDismiss: () -> Unit) {
    var page by remember { mutableStateOf("unpaid") }
    var version by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val run = rememberRun { version++ }
    val cur = business.currency
    val pages = listOf(
        "unpaid" to R.string.unpaid_title,
        "days" to R.string.whole_day_title,
        "prices" to R.string.prices_tools_title,
        "team" to R.string.team_tools_title,
        "promos" to R.string.promo_tools_title,
        "account" to R.string.account_tools_title,
    )
    OfficeDialog(stringResource(R.string.back_office_title), "back_office", onDismiss) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pages.forEach { (key, label) -> FilterChip(page == key, { page = key }, label = { Text(stringResource(label)) }, modifier = Modifier.testTag("office_page_$key")) }
        }
        HorizontalDivider()
        when (page) {
            "unpaid" -> {
                Button(onClick = { run { val n = panel.completePast(); snackbar.showSnackbar(context.resources.getQuantityString(R.plurals.complete_past_done, n, n)) } }, modifier = Modifier.fillMaxWidth().testTag("complete_past")) {
                    Text(stringResource(R.string.complete_past))
                }
                Loading(rememberLoad(version, "unpaid") { panel.unpaid() }) { list ->
                    if (list.isEmpty()) Text(stringResource(R.string.unpaid_empty), style = MaterialTheme.typography.bodySmall)
                    list.forEach { u ->
                        BorderCard(modifier = Modifier.testTag("unpaid_${u.bookingId}")) {
                            Text("${u.customerName} · ${Money.format(u.dueMinor, cur)}", fontWeight = FontWeight.Bold)
                            Text("${shortDateTime(u.startsAt, business.timezone)} · ${u.serviceName}", style = MaterialTheme.typography.bodySmall)
                            if (u.customerPhone.isNotBlank()) TextButton(onClick = { deps.onDial(u.customerPhone) }) { Text(u.customerPhone) }
                        }
                    }
                }
            }
            "days" -> WholeDayTools(panel, business, today, run)
            "prices" -> PriceTools(deps, panel, run)
            "team" -> TeamTools(panel, business, version, run)
            "promos" -> PromoTools(deps, panel, business, today, version, run)
            "account" -> AccountTools(deps, panel, business, today, version, run)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WholeDayTools(panel: Panel, business: Business, today: LocalDate, run: (suspend () -> Unit) -> Unit) {
    var dayText by remember { mutableStateOf(today.toString()) }
    var reason by remember { mutableStateOf("") }
    var close by remember { mutableStateOf(true) }
    var asking by remember { mutableStateOf(false) }
    var from by remember { mutableStateOf<Int?>(null) }
    var to by remember { mutableStateOf<Int?>(null) }
    var notify by remember { mutableStateOf(true) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val chosen = parseDay(dayText)
    val resources = rememberLoad("res") { panel.resources().filter { it.active } }
    OutlinedTextField(dayText, { dayText = it }, label = { Text(stringResource(R.string.special_day)) }, supportingText = { Text(stringResource(R.string.block_dates_hint)) }, isError = chosen == null, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("whole_day"))
    GroupLabel(stringResource(R.string.cancel_day_title))
    OutlinedTextField(reason, { reason = it.take(200) }, label = { Text(stringResource(R.string.close_rest_reason)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("cancel_day_reason"))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Switch(close, { close = it })
        Text(stringResource(R.string.cancel_day_close), modifier = Modifier.padding(start = 8.dp))
    }
    Button(onClick = { asking = true }, enabled = chosen != null && reason.isNotBlank(), modifier = Modifier.fillMaxWidth().testTag("cancel_day")) { Text(stringResource(R.string.cancel_day_button)) }
    HorizontalDivider()
    GroupLabel(stringResource(R.string.reassign_day_title))
    Loading(resources) { list ->
        Text(stringResource(R.string.reassign_from), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { list.forEach { r -> FilterChip(from == r.id, { from = r.id }, label = { Text(r.name) }, modifier = Modifier.testTag("reassign_from_${r.id}")) } }
        Text(stringResource(R.string.reassign_to), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { list.filter { it.id != from }.forEach { r -> FilterChip(to == r.id, { to = r.id }, label = { Text(r.name) }, modifier = Modifier.testTag("reassign_to_${r.id}")) } }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Switch(notify, { notify = it })
        Text(stringResource(R.string.reassign_notify), modifier = Modifier.padding(start = 8.dp))
    }
    Button(
        onClick = {
            val d = chosen ?: return@Button
            val a = from ?: return@Button
            val b = to ?: return@Button
            run {
                val result = panel.reassignDay(d, a, b, notify)
                snackbar.showSnackbar(context.getString(R.string.reassign_done, result.moved, result.kept))
            }
        },
        enabled = chosen != null && from != null && to != null && from != to,
        modifier = Modifier.fillMaxWidth().testTag("reassign_day"),
    ) { Text(stringResource(R.string.reassign_button)) }
    if (asking) {
        Confirm(stringResource(R.string.cancel_day_confirm, chosen?.let { day(it) }.orEmpty()), stringResource(R.string.cancel_day_button), "cancel_day_yes", { asking = false }) {
            val d = chosen ?: return@Confirm
            run {
                val result = panel.cancelDay(d, reason.trim(), close)
                snackbar.showSnackbar(context.getString(R.string.cancel_day_done, result.cancelled))
                reason = ""
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PriceTools(deps: AppDeps, panel: Panel, run: (suspend () -> Unit) -> Unit) {
    var percent by remember { mutableStateOf("10") }
    var category by remember { mutableStateOf("") }
    var roundTo by remember { mutableIntStateOf(100) }
    var applyOn by remember { mutableStateOf("") }
    var pros by remember { mutableStateOf(true) }
    var csv by remember { mutableStateOf("") }
    var version by remember { mutableIntStateOf(0) }
    val order = remember { mutableStateListOf<Int>() }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val services = rememberLoad(version) { panel.services() }
    val value = percent.replace(',', '.').toDoubleOrNull()?.takeIf { it in -90.0..500.0 && it != 0.0 }
    OutlinedButton(
        onClick = {
            run {
                val business = panel.business()
                val link = deps.serverUrl?.takeIf { !deps.demo }?.trimEnd('/')?.let { "$it/${business.slug}" }
                deps.onShare(com.fodorico.turnos.domain.PriceList.text(business.name, panel.services(), business.currency, link))
            }
        },
        modifier = Modifier.fillMaxWidth().testTag("share_price_list"),
    ) { Text(stringResource(R.string.price_list_share)) }
    GroupLabel(stringResource(R.string.bulk_prices_title))
    OutlinedTextField(percent, { percent = it.take(6) }, label = { Text(stringResource(R.string.bulk_prices_percent)) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth().testTag("bulk_percent"))
    OutlinedTextField(category, { category = it.take(40) }, label = { Text(stringResource(R.string.bulk_prices_category)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Text(stringResource(R.string.bulk_prices_round), style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(1, 100, 500, 1000).forEach { r -> FilterChip(roundTo == r, { roundTo = r }, label = { Text(if (r == 1) stringResource(R.string.bulk_prices_no_round) else Money.format(r * 100L, "ARS")) }) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Switch(pros, { pros = it })
        Text(stringResource(R.string.bulk_prices_pros), modifier = Modifier.padding(start = 8.dp))
    }
    OutlinedTextField(
        applyOn,
        { applyOn = it.take(10) },
        label = { Text(stringResource(R.string.bulk_prices_when)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("bulk_when"),
    )
    val day = applyOn.trim().takeIf { it.isNotEmpty() }?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() }
    Button(
        onClick = {
            val p = value ?: return@Button
            run {
                if (day != null) {
                    panel.schedulePrices(p, category.trim(), roundTo, pros, day)
                    snackbar.showSnackbar(context.getString(R.string.bulk_prices_scheduled))
                    applyOn = ""
                } else {
                    val r = panel.bulkPrices(p, category.trim(), roundTo, pros)
                    snackbar.showSnackbar(context.getString(R.string.bulk_prices_done, r.services, r.professionalPrices))
                }
                version++
            }
        },
        enabled = value != null && (applyOn.isBlank() || day != null),
        modifier = Modifier.fillMaxWidth().testTag("bulk_prices"),
    ) { Text(stringResource(R.string.bulk_prices_button)) }
    Loading(rememberLoad(version) { panel.priceSchedules().filter { it.appliedAt == null } }) { pending ->
        pending.forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("price_schedule_${s.id}")) {
                Text(stringResource(R.string.bulk_prices_pending, s.percent, s.applyOn.toString()), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { run { panel.deletePriceSchedule(s.id); version++ } }) { Text(stringResource(R.string.service_question_remove)) }
            }
        }
    }
    HorizontalDivider()
    ComboTools(panel, run) { version++ }
    HorizontalDivider()
    GroupLabel(stringResource(R.string.order_services_title))
    Loading(services) { list ->
        if (order.isEmpty() || order.toSet() != list.map { it.id }.toSet()) {
            order.clear(); order.addAll(list.map { it.id })
        }
        order.forEachIndexed { index, id ->
            val s = list.firstOrNull { it.id == id } ?: return@forEachIndexed
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${index + 1}. ${s.name}", modifier = Modifier.weight(1f))
                TextButton(onClick = { if (index > 0) { order.removeAt(index); order.add(index - 1, id) } }, enabled = index > 0, modifier = Modifier.testTag("order_up_$id")) { Text("↑") }
                TextButton(onClick = { if (index < order.size - 1) { order.removeAt(index); order.add(index + 1, id) } }, enabled = index < order.size - 1) { Text("↓") }
            }
        }
        TextButton(onClick = { run { panel.reorderServices(order.toList()); version++ } }, modifier = Modifier.testTag("order_save")) { Text(stringResource(R.string.save)) }
    }
    HorizontalDivider()
    GroupLabel(stringResource(R.string.import_services_title))
    Text(stringResource(R.string.import_services_note), style = MaterialTheme.typography.bodySmall)
    OutlinedTextField(csv, { csv = it.take(50_000) }, label = { Text("CSV") }, minLines = 3, modifier = Modifier.fillMaxWidth().testTag("import_services_csv"))
    Button(
        onClick = { run { val r = panel.importServices(csv); snackbar.showSnackbar(context.getString(R.string.import_services_done, r.created, r.skipped)); csv = ""; version++ } },
        enabled = csv.lines().count { it.isNotBlank() } >= 2,
        modifier = Modifier.fillMaxWidth().testTag("import_services"),
    ) { Text(stringResource(R.string.import_button)) }
}

@Composable
private fun TeamTools(panel: Panel, business: Business, version: Int, run: (suspend () -> Unit) -> Unit) {
    val pending = rememberLoad(version, "pending") {
        panel.resources().flatMap { r -> panel.timeOff(r.id).filter { it.pending }.map { r to it } }
    }
    val messages = rememberLoad(version, "staff") { panel.staffMessages() }
    GroupLabel(stringResource(R.string.time_off_pending_title))
    Loading(pending) { list ->
        if (list.isEmpty()) Text(stringResource(R.string.time_off_pending_empty), style = MaterialTheme.typography.bodySmall)
        list.forEach { (resource, block) ->
            BorderCard(modifier = Modifier.testTag("time_off_${block.id}")) {
                Text(resource.name, fontWeight = FontWeight.Bold)
                Text("${shortDateTime(block.startsAt, business.timezone)} – ${shortDateTime(block.endsAt, business.timezone)} · ${block.reason}", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { run { panel.approveTimeOff(resource.id, block.id) } }, modifier = Modifier.testTag("time_off_approve_${block.id}")) { Text(stringResource(R.string.time_off_approve)) }
            }
        }
    }
    HorizontalDivider()
    GroupLabel(stringResource(R.string.staff_messages_title))
    Loading(messages) { list ->
        if (list.isEmpty()) Text(stringResource(R.string.staff_messages_empty), style = MaterialTheme.typography.bodySmall)
        list.forEach { m ->
            Text("${shortDateTime(m.createdAt, business.timezone)} · ${m.to}", style = MaterialTheme.typography.labelMedium)
            Text(m.body, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PromoTools(deps: AppDeps, panel: Panel, business: Business, today: LocalDate, version: Int, run: (suspend () -> Unit) -> Unit) {
    var prefix by remember { mutableStateOf("PROMO") }
    var count by remember { mutableStateOf("10") }
    var kind by remember { mutableStateOf(CouponKind.PERCENT) }
    var value by remember { mutableStateOf("10") }
    var until by remember { mutableStateOf("") }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val cur = business.currency
    val anniversaries = rememberLoad(version, "ann") { panel.anniversaries() }
    val expiring = rememberLoad(version, "exp") { panel.expiringPackages() }
    GroupLabel(stringResource(R.string.anniversaries_title))
    Loading(anniversaries) { list ->
        if (list.isEmpty()) Text(stringResource(R.string.anniversaries_empty), style = MaterialTheme.typography.bodySmall)
        list.forEach { Text("${it.fullName} · ${day(it.firstVisit)}", style = MaterialTheme.typography.bodySmall) }
        if (list.any { it.acceptsMarketing }) {
            TextButton(onClick = { run { val n = panel.sendAnniversaries(); snackbar.showSnackbar(context.getString(R.string.notify_pro_sent, n)) } }) { Text(stringResource(R.string.anniversaries_send)) }
        }
    }
    HorizontalDivider()
    GroupLabel(stringResource(R.string.expiring_title))
    Loading(expiring) { list ->
        if (list.isEmpty()) Text(stringResource(R.string.expiring_empty), style = MaterialTheme.typography.bodySmall)
        list.forEach { p ->
            Text(stringResource(R.string.expiring_line, p.customerName, p.packageName, p.sessionsLeft, shortDateTime(p.expiresAt, business.timezone)), style = MaterialTheme.typography.bodySmall)
        }
    }
    HorizontalDivider()
    GroupLabel(stringResource(R.string.coupon_batch_title))
    val countValue = count.toIntOrNull()?.takeIf { it in 1..200 }
    val amount = if (kind == CouponKind.PERCENT) value.toLongOrNull()?.takeIf { it in 1..100 } else Money.parse(value, cur)?.takeIf { it > 0 }
    val untilDay = parseDay(until)
    OutlinedTextField(prefix, { prefix = it.uppercase().filter(Char::isLetterOrDigit).take(12) }, label = { Text(stringResource(R.string.coupon_batch_prefix)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("batch_prefix"))
    OutlinedTextField(count, { count = it.filter(Char::isDigit).take(3) }, label = { Text(stringResource(R.string.coupon_batch_count)) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth().testTag("batch_count"))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(kind == CouponKind.PERCENT, { kind = CouponKind.PERCENT }, label = { Text("%") })
        FilterChip(kind == CouponKind.FIXED, { kind = CouponKind.FIXED }, label = { Text(stringResource(R.string.coupon_batch_fixed)) })
    }
    OutlinedTextField(value, { value = it }, label = { Text(stringResource(R.string.coupon_batch_value)) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
    OutlinedTextField(until, { until = it }, label = { Text(stringResource(R.string.quote_until)) }, supportingText = { Text(stringResource(R.string.block_dates_hint)) }, isError = until.isNotBlank() && untilDay == null, singleLine = true, modifier = Modifier.fillMaxWidth())
    Button(
        onClick = {
            val n = countValue ?: return@Button
            val v = amount ?: return@Button
            run {
                val made = panel.couponBatch(prefix, n, kind, v, untilDay)
                deps.onShare(made.joinToString("\n") { it.code })
            }
        },
        enabled = prefix.length >= 2 && countValue != null && amount != null && (until.isBlank() || untilDay != null),
        modifier = Modifier.fillMaxWidth().testTag("batch_create"),
    ) { Text(stringResource(R.string.coupon_batch_button)) }
    HorizontalDivider()
    GroupLabel(stringResource(R.string.copy_fixed_title))
    Text(stringResource(R.string.copy_fixed_note), style = MaterialTheme.typography.bodySmall)
    TextButton(onClick = { run { val r = panel.copyFixedExpenses(YearMonth.from(today)); snackbar.showSnackbar(context.getString(R.string.copy_fixed_done, r.copied, r.skipped)) } }, modifier = Modifier.testTag("copy_fixed")) {
        Text(stringResource(R.string.copy_fixed_button))
    }
}

@Composable
private fun AccountTools(deps: AppDeps, panel: Panel, business: Business, today: LocalDate, version: Int, run: (suspend () -> Unit) -> Unit) {
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val sessions = rememberLoad(version, "sessions") { panel.sessions() }
    GroupLabel(stringResource(R.string.password_title))
    OutlinedTextField(current, { current = it }, label = { Text(stringResource(R.string.password_current)) }, singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
    OutlinedTextField(new, { new = it }, label = { Text(stringResource(R.string.password_new)) }, supportingText = { Text(stringResource(R.string.password_hint)) }, singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
    Button(
        onClick = { run { panel.changePassword(current, new); current = ""; new = ""; snackbar.showSnackbar(context.getString(R.string.password_changed)) } },
        enabled = current.isNotEmpty() && new.length >= 10,
        modifier = Modifier.fillMaxWidth(),
    ) { Text(stringResource(R.string.password_change)) }
    HorizontalDivider()
    GroupLabel(stringResource(R.string.sessions_title))
    Loading(sessions) { list ->
        list.forEach { s ->
            Text(
                "${s.device.ifBlank { stringResource(R.string.sessions_unknown) }} · ${shortDateTime(s.createdAt, business.timezone)}" + if (s.current) " · " + stringResource(R.string.sessions_this) else "",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (list.count { !it.current } > 0) {
            TextButton(onClick = { run { val n = panel.closeOtherSessions(); snackbar.showSnackbar(context.getString(R.string.sessions_closed, n)) } }) { Text(stringResource(R.string.sessions_close_others)) }
        }
    }
    HorizontalDivider()
    GroupLabel(stringResource(R.string.exports_title))
    TextButton(onClick = { run { deps.onShare(panel.exportBookings(today.minusDays(30), today)) } }, modifier = Modifier.testTag("export_bookings")) { Text(stringResource(R.string.export_bookings)) }
    TextButton(onClick = { run { deps.onShare(panel.exportReviews()) } }) { Text(stringResource(R.string.export_reviews)) }
    TextButton(onClick = { run { deps.onShare(panel.exportBusiness()) } }) { Text(stringResource(R.string.export_business)) }
}

/** Gives a counter payment to another professional. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReassignPaymentButton(panel: Panel, paymentId: Int, onDone: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val run = rememberRun { open = false; onDone() }
    TextButton(onClick = { open = true }, modifier = Modifier.testTag("payment_reassign_$paymentId")) { Text(stringResource(R.string.payment_reassign)) }
    if (open) {
        val resources = rememberLoad(paymentId) { panel.resources().filter { it.active } }
        OfficeDialog(stringResource(R.string.payment_reassign), "payment_reassign", { open = false }) {
            Loading(resources) { list ->
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    list.forEach { r -> FilterChip(false, { run { panel.reassignPayment(paymentId, r.id) } }, label = { Text(r.name) }) }
                }
            }
        }
    }
}
