@file:OptIn(ExperimentalLayoutApi::class)

package com.fodorico.turnos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.fodorico.turnos.domain.BookingStatus
import com.fodorico.turnos.domain.Business
import com.fodorico.turnos.domain.HistoryEntry
import com.fodorico.turnos.domain.Money
import com.fodorico.turnos.domain.MyBooking
import com.fodorico.turnos.domain.OrderLineInput
import com.fodorico.turnos.domain.PollOptionInput
import com.fodorico.turnos.domain.PublicBusiness
import com.fodorico.turnos.domain.StockReason
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

/** A day and an hour typed by the team, as an instant in the business's zone. */
internal fun typedInstant(day: String, hour: String, zone: ZoneId): Instant? {
    val d = runCatching { LocalDate.parse(day.trim()) }.getOrNull() ?: return null
    val t = runCatching { LocalTime.parse(hour.trim().let { if (it.length == 4) "0$it" else it }) }.getOrNull() ?: return null
    return d.atTime(t).atZone(zone).toInstant()
}

private fun stockReasonLabel(reason: String): Int = when (reason) {
    "loss" -> R.string.stock_reason_loss
    "breakage" -> R.string.stock_reason_breakage
    "internal" -> R.string.stock_reason_internal
    "count" -> R.string.stock_reason_count
    "sale" -> R.string.stock_reason_sale
    "undo" -> R.string.stock_reason_undo
    "use" -> R.string.stock_reason_use
    "order" -> R.string.stock_reason_order
    "import" -> R.string.stock_reason_import
    else -> R.string.stock_reason_other
}

private fun historyLabel(what: String): Int? = when (what) {
    "booking_created" -> R.string.history_created
    "status_changed" -> R.string.history_status
    "booking_moved" -> R.string.history_moved
    "staff_note" -> R.string.history_note
    "refund_part" -> R.string.history_refund
    "booking_restored" -> R.string.history_restored
    "payment_taken" -> R.string.history_payment
    else -> null
}

/** The switch on a new booking that keeps it in pencil until someone confirms it. */
@Composable
fun PencilSwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Switch(on, onChange, modifier = Modifier.testTag("booking_pencil"))
        Column(Modifier.padding(start = 8.dp)) {
            Text(stringResource(R.string.pencil_booking))
            Text(stringResource(R.string.pencil_booking_note), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Tags on an agenda card: in pencil, over a taken time. */
@Composable
fun BookingToolboxTags(booking: Booking) {
    if (booking.tentativeUntil != null && booking.status.active) {
        Tag(stringResource(R.string.agenda_pencil), Tone.WARN, modifier = Modifier.padding(end = 6.dp).testTag("booking_pencil_${booking.id}"))
    }
    if (booking.overbooked) Tag(stringResource(R.string.agenda_overbooked), Tone.WARN, modifier = Modifier.padding(end = 6.dp).testTag("booking_overbooked_${booking.id}"))
}

/** In a booking's actions: confirm the pencil, restore a cancelled one, give part back, its history. */
@Composable
fun BookingToolboxRow(deps: AppDeps, panel: Panel, booking: Booking, business: Business, onChanged: () -> Unit) {
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var refund by remember(booking.id) { mutableStateOf("") }
    var history by remember(booking.id) { mutableStateOf<List<HistoryEntry>?>(null) }
    val cur = booking.currency
    fun run(block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
            } catch (e: Exception) {
                snackbar.showSnackbar(errorMessage(context, e))
            }
        }
    }
    val pencil = booking.tentativeUntil
    if (pencil != null && booking.status.active) {
        Text(stringResource(R.string.pencil_until, dayAndTime(pencil, business.timezone)), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("pencil_until"))
        Button(onClick = { run { panel.confirmPencil(booking.id); onChanged() } }, modifier = Modifier.testTag("pencil_confirm")) {
            Text(stringResource(R.string.pencil_confirm))
        }
    }
    if (booking.status == BookingStatus.CANCELLED && booking.startsAt > deps.clock.instant()) {
        OutlinedButton(onClick = { run { panel.restoreBooking(booking.id); onChanged() } }, modifier = Modifier.testTag("booking_restore")) {
            Text(stringResource(R.string.booking_restore))
        }
    }
    val left = if (booking.depositPaid) booking.depositMinor - booking.refundedMinor else 0
    if (booking.refundedMinor > 0) {
        Text(stringResource(R.string.refunded_line, Money.format(booking.refundedMinor, cur)), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("refunded_line"))
    }
    if (left > 0) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                refund,
                { refund = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(12) },
                label = { Text(stringResource(R.string.refund_part_amount)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f).testTag("refund_part_amount"),
            )
            val amount = Money.parse(refund, cur)
            TextButton(
                onClick = { amount?.let { a -> run { panel.refundPart(booking.id, a); refund = ""; onChanged() } } },
                enabled = amount != null && amount in 1..left,
                modifier = Modifier.testTag("refund_part"),
            ) { Text(stringResource(R.string.refund_part)) }
        }
    }
    TextButton(onClick = { run { history = panel.bookingHistory(booking.id) } }, modifier = Modifier.testTag("booking_history")) {
        Text(stringResource(R.string.booking_history))
    }
    history?.let { entries ->
        Column(Modifier.testTag("booking_history_list")) {
            entries.forEach { h ->
                val what = historyLabel(h.what)?.let { stringResource(it) } ?: h.what
                Text("${dayAndTime(h.at, business.timezone)} · $what${if (h.who.isNotBlank()) " · ${h.who}" else ""}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Time polls: the team offers a few times, people answer by a link and the team picks one. */
@Composable
fun PollsDialog(deps: AppDeps, panel: Panel, business: Business, today: LocalDate, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val days = remember { mutableStateListOf(today.plusDays(1).toString(), today.plusDays(1).toString()) }
    val hours = remember { mutableStateListOf("10:00", "18:00") }
    var minutes by remember { mutableStateOf("60") }
    val loaded = rememberLoad(version) { panel.polls() }
    val zone = business.timezone
    val snackbar = LocalSnackbar.current
    val context = LocalContext.current
    ToolDialog(stringResource(R.string.polls_title), onDismiss, "polls") { run ->
        Text(stringResource(R.string.polls_note), style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(title, { title = it.take(120) }, label = { Text(stringResource(R.string.poll_title)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("poll_title"))
        OutlinedTextField(note, { note = it.take(500) }, label = { Text(stringResource(R.string.poll_note)) }, modifier = Modifier.fillMaxWidth())
        days.indices.forEach { i ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(days[i], { days[i] = it.take(10) }, label = { Text(stringResource(R.string.poll_day)) }, singleLine = true, modifier = Modifier.weight(1.4f).testTag("poll_day_$i"))
                OutlinedTextField(hours[i], { hours[i] = it.take(5) }, label = { Text(stringResource(R.string.poll_hour)) }, singleLine = true, modifier = Modifier.weight(1f).testTag("poll_hour_$i"))
                if (days.size > 2) TextButton(onClick = { days.removeAt(i); hours.removeAt(i) }) { Text("×") }
            }
        }
        if (days.size < 10) {
            TextButton(onClick = { days += days.last(); hours += hours.last() }, modifier = Modifier.testTag("poll_add_option")) { Text(stringResource(R.string.poll_add_option)) }
        }
        OutlinedTextField(
            minutes,
            { minutes = it.filter(Char::isDigit).take(3) },
            label = { Text(stringResource(R.string.poll_minutes)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        val options = days.indices.map { typedInstant(days[it], hours[it], zone) }
        val length = minutes.toIntOrNull()
        Button(
            onClick = {
                run {
                    val made = panel.createPoll(title.trim(), note.trim(), options.filterNotNull().map { PollOptionInput(it, length ?: 60) }, null, null)
                    deps.onShare(made.shareText)
                    title = ""
                    note = ""
                    version++
                }
            },
            enabled = title.isNotBlank() && options.all { it != null } && length != null && length in 5..720,
            modifier = Modifier.fillMaxWidth().testTag("poll_create"),
        ) { Text(stringResource(R.string.poll_create)) }
        HorizontalDivider()
        Loading(loaded) { polls ->
            if (polls.isEmpty()) Text(stringResource(R.string.polls_empty), style = MaterialTheme.typography.bodySmall)
            polls.forEach { poll ->
                BorderCard(modifier = Modifier.testTag("poll_${poll.id}")) {
                    Text(poll.title, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.poll_votes, poll.votes, poll.noneFit), style = MaterialTheme.typography.bodySmall)
                    poll.options.forEachIndexed { i, o ->
                        val chosen = poll.chosen == i
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    dayAndTime(o.startsAt, zone) + if (i == poll.leader && !poll.closed) " ★" else "",
                                    fontWeight = if (chosen) FontWeight.Bold else null,
                                )
                                Text(stringResource(R.string.poll_option_line, o.yes, o.maybe) + if (o.names.isNotEmpty()) " · ${o.names.joinToString(", ")}" else "", style = MaterialTheme.typography.bodySmall)
                            }
                            if (!poll.closed) {
                                TextButton(
                                    onClick = {
                                        run {
                                            val closed = panel.closePoll(poll.id, i, block = true, tell = true)
                                            snackbar.showSnackbar(context.getString(R.string.poll_closed_told, closed.told))
                                            version++
                                        }
                                    },
                                    modifier = Modifier.testTag("poll_choose_${poll.id}_$i"),
                                ) { Text(stringResource(R.string.poll_choose)) }
                            } else if (chosen) {
                                Tag(stringResource(R.string.poll_chosen), Tone.OK)
                            }
                        }
                    }
                    Row {
                        if (!poll.closed) TextButton(onClick = { deps.onShare(poll.shareText) }) { Text(stringResource(R.string.share)) }
                        TextButton(onClick = { run { panel.deletePoll(poll.id); version++ } }, modifier = Modifier.testTag("poll_delete_${poll.id}")) {
                            Text(stringResource(R.string.block_delete))
                        }
                    }
                }
            }
        }
    }
}

/** Stock: adjust with a reason, the moves of each product, orders to suppliers and the report. */
@Composable
fun StockDialog(deps: AppDeps, panel: Panel, business: Business, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    var page by remember { mutableStateOf("products") }
    var productId by remember { mutableStateOf<Int?>(null) }
    var amount by remember { mutableStateOf("") }
    var counted by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf(StockReason.LOSS) }
    var note by remember { mutableStateOf("") }
    var supplier by remember { mutableStateOf("") }
    var orderQty by remember { mutableStateOf("1") }
    val cur = business.currency
    ToolDialog(stringResource(R.string.stock_title), onDismiss, "stock") { run ->
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("products" to R.string.stock_products, "orders" to R.string.stock_orders, "report" to R.string.stock_report).forEach { (key, label) ->
                FilterChip(page == key, { page = key }, label = { Text(stringResource(label)) }, modifier = Modifier.testTag("stock_page_$key"))
            }
        }
        HorizontalDivider()
        when (page) {
            "products" -> Loading(rememberLoad(version) { panel.products().filter { it.active && it.stock != null } }) { products ->
                if (products.isEmpty()) Text(stringResource(R.string.stock_none), style = MaterialTheme.typography.bodySmall)
                products.forEach { p ->
                    FilterChip(productId == p.id, { productId = p.id }, label = { Text(stringResource(R.string.stock_product_line, p.name, p.stock ?: 0)) }, modifier = Modifier.testTag("stock_product_${p.id}"))
                }
                val picked = products.firstOrNull { it.id == productId }
                if (picked != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(counted, { counted = it }, modifier = Modifier.testTag("stock_counted"))
                        Text(stringResource(R.string.stock_counted), modifier = Modifier.padding(start = 8.dp))
                    }
                    OutlinedTextField(
                        amount,
                        { amount = it.filter { c -> c.isDigit() || c == '-' }.take(7) },
                        label = { Text(stringResource(if (counted) R.string.stock_counted_amount else R.string.stock_change)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("stock_amount"),
                    )
                    if (!counted) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StockReason.entries.filter { it != StockReason.COUNT }.forEach { r ->
                                FilterChip(reason == r, { reason = r }, label = { Text(stringResource(stockReasonLabel(r.wire))) }, modifier = Modifier.testTag("stock_reason_${r.wire}"))
                            }
                        }
                    }
                    OutlinedTextField(note, { note = it.take(200) }, label = { Text(stringResource(R.string.stock_note)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    val number = amount.toIntOrNull()
                    Button(
                        onClick = {
                            run {
                                panel.adjustStock(picked.id, if (counted) null else number, if (counted) number else null, if (counted) StockReason.COUNT else reason, note.trim())
                                amount = ""
                                note = ""
                                version++
                            }
                        },
                        enabled = number != null && (counted && number >= 0 || !counted && number != 0),
                        modifier = Modifier.fillMaxWidth().testTag("stock_save"),
                    ) { Text(stringResource(R.string.save)) }
                    Text(stringResource(R.string.stock_moves), style = MaterialTheme.typography.titleSmall)
                    Loading(rememberLoad(picked.id, version) { panel.stockMoves(picked.id) }) { moves ->
                        if (moves.isEmpty()) Text(stringResource(R.string.stock_moves_empty), style = MaterialTheme.typography.bodySmall)
                        moves.take(20).forEach { m ->
                            val sign = if (m.change > 0) "+${m.change}" else m.change.toString()
                            Text(
                                "${shortDateTime(m.createdAt, business.timezone)} · $sign · ${stringResource(stockReasonLabel(m.reason))}${if (m.note.isNotBlank()) " · ${m.note}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.testTag("stock_move_${m.id}"),
                            )
                        }
                    }
                }
            }
            "orders" -> Loading(rememberLoad(version) { panel.purchaseOrders() to panel.products().filter { it.active && it.stock != null } }) { (orders, products) ->
                OutlinedButton(onClick = { run { panel.ordersFromShoppingList(); version++ } }, modifier = Modifier.fillMaxWidth().testTag("orders_from_list")) {
                    Text(stringResource(R.string.orders_from_list))
                }
                if (products.isNotEmpty()) {
                    OutlinedTextField(supplier, { supplier = it.take(120) }, label = { Text(stringResource(R.string.order_supplier)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("order_supplier"))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        products.forEach { p -> FilterChip(productId == p.id, { productId = p.id }, label = { Text(p.name) }, modifier = Modifier.testTag("order_product_${p.id}")) }
                    }
                    OutlinedTextField(
                        orderQty,
                        { orderQty = it.filter(Char::isDigit).take(5) },
                        label = { Text(stringResource(R.string.order_quantity)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.testTag("order_quantity"),
                    )
                    val qty = orderQty.toIntOrNull()
                    val pid = productId?.takeIf { id -> products.any { it.id == id } }
                    Button(
                        onClick = { run { panel.createOrder(supplier.trim(), "", "", listOf(OrderLineInput(pid!!, qty!!))); version++ } },
                        enabled = pid != null && qty != null && qty > 0,
                        modifier = Modifier.fillMaxWidth().testTag("order_create"),
                    ) { Text(stringResource(R.string.order_create)) }
                }
                HorizontalDivider()
                if (orders.isEmpty()) Text(stringResource(R.string.orders_empty), style = MaterialTheme.typography.bodySmall)
                orders.forEach { o ->
                    BorderCard(modifier = Modifier.testTag("order_${o.id}")) {
                        Text(o.supplier.ifBlank { stringResource(R.string.order_no_supplier) }, fontWeight = FontWeight.Bold)
                        o.lines.forEach { Text("${it.quantity} × ${it.productName}", style = MaterialTheme.typography.bodySmall) }
                        if (o.totalMinor > 0) Text(Money.format(o.totalMinor, cur), style = MaterialTheme.typography.bodySmall)
                        when {
                            o.receivedAt != null -> Tag(stringResource(R.string.order_received), Tone.OK)
                            o.late -> Tag(stringResource(R.string.order_late), Tone.DANGER)
                            o.sentAt != null -> Tag(stringResource(R.string.order_sent), Tone.BRAND)
                        }
                        Row {
                            if (o.receivedAt == null) {
                                TextButton(onClick = {
                                    run {
                                        val sent = panel.sendOrder(o.id)
                                        val phone = sent.supplierPhone.filter(Char::isDigit)
                                        if (phone.length >= 6) deps.onOpenUrl("https://wa.me/$phone?text=${java.net.URLEncoder.encode(sent.message, Charsets.UTF_8)}") else deps.onShare(sent.message)
                                        version++
                                    }
                                }, modifier = Modifier.testTag("order_send_${o.id}")) { Text(stringResource(R.string.order_send)) }
                                TextButton(onClick = { run { panel.receiveOrder(o.id); version++ } }, modifier = Modifier.testTag("order_receive_${o.id}")) {
                                    Text(stringResource(R.string.order_receive))
                                }
                            }
                            TextButton(onClick = { run { panel.deleteOrder(o.id); version++ } }, modifier = Modifier.testTag("order_delete_${o.id}")) {
                                Text(stringResource(R.string.block_delete))
                            }
                        }
                    }
                }
            }
            "report" -> Loading(rememberLoad(version, "report") { panel.stockReport() }) { r ->
                ReportLine(stringResource(R.string.stock_units), r.units.toString())
                ReportLine(stringResource(R.string.stock_value_cost), Money.format(r.valueCostMinor, cur), tag = "stock_value_cost")
                ReportLine(stringResource(R.string.stock_value_sale), Money.format(r.valueSaleMinor, cur))
                ReportLine(stringResource(R.string.stock_losses), Money.format(r.lossesMinor, cur), tag = "stock_losses")
                if (r.lateOrders > 0) Text(stringResource(R.string.stock_late_orders, r.lateOrders), color = MaterialTheme.colorScheme.error)
                if (r.idle.isNotEmpty()) Text(stringResource(R.string.stock_idle, r.idle.joinToString(", ")), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ReportLine(label: String, value: String, strong: Boolean = false, tag: String? = null) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.weight(1f), fontWeight = if (strong) FontWeight.Bold else null)
        Text(value, fontWeight = if (strong) FontWeight.Bold else null, modifier = if (tag != null) Modifier.testTag(tag) else Modifier)
    }
}

/** Links to charge something that isn't a booking: a product, a debt, a class pack. */
@Composable
fun PayLinksDialog(deps: AppDeps, panel: Panel, business: Business, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    var concept by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var expires by remember { mutableStateOf("") }
    val cur = business.currency
    val loaded = rememberLoad(version) { panel.payLinks() }
    ToolDialog(stringResource(R.string.pay_links_title), onDismiss, "pay_links") { run ->
        Text(stringResource(R.string.pay_links_note), style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(concept, { concept = it.take(120) }, label = { Text(stringResource(R.string.pay_link_concept)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("pay_link_concept"))
        OutlinedTextField(
            amount,
            { amount = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(12) },
            label = { Text(stringResource(R.string.pay_link_amount)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("pay_link_amount"),
        )
        OutlinedTextField(expires, { expires = it.take(10) }, label = { Text(stringResource(R.string.pay_link_expires)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        val value = Money.parse(amount, cur)
        val until = expires.trim().takeIf { it.isNotEmpty() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        Button(
            onClick = {
                run {
                    val made = panel.createPayLink(concept.trim(), value!!, null, until)
                    deps.onShare(made.shareText)
                    concept = ""
                    amount = ""
                    expires = ""
                    version++
                }
            },
            enabled = concept.isNotBlank() && value != null && value >= 100 && (expires.isBlank() || until != null),
            modifier = Modifier.fillMaxWidth().testTag("pay_link_create"),
        ) { Text(stringResource(R.string.pay_link_create)) }
        HorizontalDivider()
        Loading(loaded) { links ->
            if (links.isEmpty()) Text(stringResource(R.string.pay_links_empty), style = MaterialTheme.typography.bodySmall)
            val open = links.filter { it.status == "open" }
            if (open.isNotEmpty()) Text(stringResource(R.string.pay_links_open_total, Money.format(open.sumOf { it.amountMinor }, cur)), style = MaterialTheme.typography.bodySmall)
            links.forEach { link ->
                BorderCard(modifier = Modifier.testTag("pay_link_${link.id}")) {
                    Text("${link.concept} · ${Money.format(link.amountMinor, link.currency)}", fontWeight = FontWeight.Bold)
                    if (link.customerName.isNotBlank()) Text(link.customerName, style = MaterialTheme.typography.bodySmall)
                    when (link.status) {
                        "paid" -> Tag(stringResource(R.string.pay_link_paid, link.paidBy), Tone.OK, modifier = Modifier.testTag("pay_link_paid_${link.id}"))
                        "expired" -> Tag(stringResource(R.string.pay_link_expired), Tone.DANGER)
                        else -> Row {
                            TextButton(onClick = { deps.onShare(link.shareText) }) { Text(stringResource(R.string.share)) }
                            TextButton(onClick = { run { panel.deletePayLink(link.id); version++ } }, modifier = Modifier.testTag("pay_link_delete_${link.id}")) {
                                Text(stringResource(R.string.block_delete))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** What to do to open and to close the place, ticked day by day. */
@Composable
fun ChecklistDialog(panel: Panel, today: LocalDate, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    var text by remember { mutableStateOf("") }
    var part by remember { mutableStateOf("open") }
    val loaded = rememberLoad(version) { panel.checklist(today) to panel.checklistHistory(7) }
    ToolDialog(stringResource(R.string.checklist_title), onDismiss, "checklist") { run ->
        Loading(loaded) { (items, history) ->
            val done = items.count { it.done }
            Text(stringResource(R.string.checklist_today, done, items.size), fontWeight = FontWeight.Bold, modifier = Modifier.testTag("checklist_count"))
            listOf("open" to R.string.checklist_open, "close" to R.string.checklist_close).forEach { (key, label) ->
                val mine = items.filter { it.part == key }
                if (mine.isNotEmpty()) {
                    Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
                    mine.forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(item.done, { on -> run { panel.tickChecklist(item.id, today, on); version++ } }, modifier = Modifier.testTag("checklist_tick_${item.id}"))
                            Column(Modifier.weight(1f)) {
                                Text(item.text)
                                if (item.done && item.by.isNotBlank()) Text(item.by, style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { run { panel.deleteChecklistItem(item.id); version++ } }) { Text("×") }
                        }
                    }
                }
            }
            HorizontalDivider()
            OutlinedTextField(text, { text = it.take(120) }, label = { Text(stringResource(R.string.checklist_new)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("checklist_text"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(part == "open", { part = "open" }, label = { Text(stringResource(R.string.checklist_open)) })
                FilterChip(part == "close", { part = "close" }, label = { Text(stringResource(R.string.checklist_close)) })
            }
            Button(onClick = { run { panel.addChecklistItem(text.trim(), part); text = ""; version++ } }, enabled = text.isNotBlank(), modifier = Modifier.fillMaxWidth().testTag("checklist_add")) {
                Text(stringResource(R.string.checklist_add))
            }
            HorizontalDivider()
            Text(stringResource(R.string.checklist_week), style = MaterialTheme.typography.titleSmall)
            history.forEach { d -> Text("${shortDay(d.day)} · ${d.done}/${d.total}", style = MaterialTheme.typography.bodySmall) }
        }
    }
}

/** One search over customers, bookings, services, products and the team. */
@Composable
fun PanelSearchDialog(panel: Panel, business: Business, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    val loaded = rememberLoad(q) { if (q.length >= 2) panel.search(q) else emptyList() }
    ToolDialog(stringResource(R.string.search_title), onDismiss, "panel_search") { _ ->
        OutlinedTextField(query, { query = it.take(60) }, label = { Text(stringResource(R.string.search_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("panel_search_query"))
        if (q.length >= 2) {
            Loading(loaded) { hits ->
                if (hits.isEmpty()) Text(stringResource(R.string.search_empty), style = MaterialTheme.typography.bodySmall)
                hits.forEach { hit ->
                    val kind = when (hit.kind) {
                        "customer" -> R.string.search_kind_customer
                        "booking" -> R.string.search_kind_booking
                        "service" -> R.string.search_kind_service
                        "product" -> R.string.search_kind_product
                        else -> R.string.search_kind_resource
                    }
                    BorderCard(modifier = Modifier.testTag("search_hit_${hit.kind}_${hit.id}")) {
                        Text(hit.title, fontWeight = FontWeight.Bold)
                        val parts = listOfNotNull(stringResource(kind), hit.detail.takeIf { it.isNotBlank() }, hit.at?.let { dayAndTime(it, business.timezone) })
                        Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

/** On the customer's card: their level, who looks after them, their own prices and lengths. */
@Composable
fun CustomerToolboxCard(panel: Panel, business: Business, customerId: Int, onChanged: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    var who by remember { mutableStateOf("") }
    var serviceId by remember { mutableStateOf<Int?>(null) }
    var minutes by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val cur = business.currency
    val loaded = rememberLoad(customerId, version) { panel.customerExtras(customerId) to panel.services().filter { it.active } }
    val matches = rememberLoad(who.trim()) { if (who.trim().length >= 2) panel.customers(who.trim()).filter { it.id != customerId }.take(5) else emptyList() }
    fun run(block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
                version++
                onChanged()
            } catch (e: Exception) {
                snackbar.showSnackbar(errorMessage(context, e))
            }
        }
    }
    Loading(loaded) { (extras, services) ->
        Column(Modifier.testTag("customer_toolbox"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (extras.tier.isNotBlank()) {
                val label = stringResource(if (extras.tier == "gold") R.string.tier_gold else R.string.tier_silver)
                Tag(stringResource(R.string.tier_tag, label, extras.tierPercent), Tone.BRAND, modifier = Modifier.testTag("customer_tier"))
            }
            Text(stringResource(R.string.year_spent, Money.format(extras.yearSpentMinor, cur)), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.family_title), style = MaterialTheme.typography.titleSmall)
            val lead = extras.familyOf
            if (lead != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.family_of, lead.fullName), modifier = Modifier.weight(1f).testTag("customer_family_of"))
                    TextButton(onClick = { run { panel.setFamily(customerId, null) } }, modifier = Modifier.testTag("family_unlink")) { Text(stringResource(R.string.family_unlink)) }
                }
            } else {
                OutlinedTextField(who, { who = it.take(60) }, label = { Text(stringResource(R.string.family_search)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("family_search"))
                Loading(matches) { found ->
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        found.forEach { c ->
                            FilterChip(false, { run { panel.setFamily(customerId, c.id); who = "" } }, label = { Text(c.fullName) }, modifier = Modifier.testTag("family_pick_${c.id}"))
                        }
                    }
                }
            }
            if (extras.family.isNotEmpty()) Text(stringResource(R.string.family_cares, extras.family.joinToString(", ") { it.fullName }), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.prefs_title), style = MaterialTheme.typography.titleSmall)
            extras.prefs.forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val parts = listOfNotNull(p.durationMinutes?.let { stringResource(R.string.minutes_short, it) }, p.priceMinor?.let { Money.format(it, cur) })
                    Text("${p.serviceName}: ${parts.joinToString(" · ")}", modifier = Modifier.weight(1f).testTag("pref_${p.serviceId}"), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { run { panel.setServicePref(customerId, p.serviceId, null, null, "") } }) { Text("×") }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                services.forEach { s -> FilterChip(serviceId == s.id, { serviceId = s.id }, label = { Text(s.name) }, modifier = Modifier.testTag("pref_service_${s.id}")) }
            }
            if (serviceId != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        minutes,
                        { minutes = it.filter(Char::isDigit).take(3) },
                        label = { Text(stringResource(R.string.pref_minutes)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("pref_minutes"),
                    )
                    OutlinedTextField(
                        price,
                        { price = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(12) },
                        label = { Text(stringResource(R.string.pref_price)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("pref_price"),
                    )
                }
                val m = minutes.toIntOrNull()
                val p = price.trim().takeIf { it.isNotEmpty() }?.let { Money.parse(it, cur) }
                TextButton(
                    onClick = { run { panel.setServicePref(customerId, serviceId!!, m, p, ""); minutes = ""; price = "" } },
                    enabled = (m != null && m in 5..720) || p != null,
                    modifier = Modifier.testTag("pref_save"),
                ) { Text(stringResource(R.string.pref_save)) }
            }
            if (extras.payLinks.isNotEmpty()) {
                Text(stringResource(R.string.customer_pay_links, extras.payLinks.count { it.status == "open" }), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** The reports added with the polls: gift card balance, new against returning, team, NPS. */
@Composable
fun MoreReportsPage(panel: Panel, business: Business, today: LocalDate) {
    val cur = business.currency
    Loading(rememberLoad(today, "more") { panel.moreReports(today.withDayOfMonth(1), today) }) { r ->
        ReportLine(stringResource(R.string.more_gift_balance), Money.format(r.giftCardBalanceMinor, cur), tag = "more_gift_balance")
        Text(stringResource(R.string.more_gift_open, r.giftCardsOpen), style = MaterialTheme.typography.bodySmall)
        r.ticketNewMinor?.let { ReportLine(stringResource(R.string.more_ticket_new), Money.format(it, cur)) }
        r.ticketReturningMinor?.let { ReportLine(stringResource(R.string.more_ticket_returning), Money.format(it, cur)) }
        ReportLine(stringResource(R.string.more_nps), r.nps.score?.toString() ?: "–", strong = true, tag = "more_nps")
        if (r.nps.answers > 0) Text(stringResource(R.string.more_nps_line, r.nps.promoters, r.nps.passives, r.nps.detractors), style = MaterialTheme.typography.bodySmall)
        if (r.team.isNotEmpty()) {
            Text(stringResource(R.string.more_team), style = MaterialTheme.typography.titleSmall)
            r.team.forEach { t ->
                val rating = t.rating?.let { " · ★ %.1f".format(it) }.orEmpty()
                Text("${t.name}: ${Money.format(t.revenueMinor, cur)} · ${t.bookings}$rating", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (r.cancelReasons.isNotEmpty()) {
            Text(stringResource(R.string.more_cancel_reasons), style = MaterialTheme.typography.titleSmall)
            r.cancelReasons.forEach { (reason, count) -> Text("$reason: $count", style = MaterialTheme.typography.bodySmall) }
        }
        if (r.incompleteCustomers > 0) Text(stringResource(R.string.more_incomplete, r.incompleteCustomers), style = MaterialTheme.typography.bodySmall)
    }
}

/** Each expense category's budget for this month against what was spent. */
@Composable
fun BudgetBlock(panel: Panel, business: Business, today: LocalDate) {
    var version by remember { mutableIntStateOf(0) }
    var category by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val cur = business.currency
    val loaded = rememberLoad(version) { panel.budget(YearMonth.from(today)) }
    Text(stringResource(R.string.budget_title), style = MaterialTheme.typography.titleSmall)
    Loading(loaded) { lines ->
        lines.forEach { l ->
            Text(
                stringResource(R.string.budget_line, l.category, Money.format(l.spentMinor, cur), Money.format(l.budgetMinor, cur)),
                color = if (l.over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("budget_${l.category}"),
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(category, { category = it.take(40) }, label = { Text(stringResource(R.string.budget_category)) }, singleLine = true, modifier = Modifier.weight(1f).testTag("budget_category"))
        OutlinedTextField(
            amount,
            { amount = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(12) },
            label = { Text(stringResource(R.string.budget_amount)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).testTag("budget_amount"),
        )
    }
    val value = Money.parse(amount, cur)
    TextButton(
        onClick = {
            scope.launch {
                try {
                    panel.setBudget(category.trim(), value ?: 0)
                    category = ""
                    amount = ""
                    version++
                } catch (e: Exception) {
                    snackbar.showSnackbar(errorMessage(context, e))
                }
            }
        },
        enabled = category.isNotBlank() && value != null,
        modifier = Modifier.testTag("budget_save"),
    ) { Text(stringResource(R.string.budget_save)) }
}

/** On the customer's booking page: their level's discount and what was given back. */
@Composable
fun MyBookingToolbox(booking: MyBooking) {
    if (booking.tier.isNotBlank() && booking.tierPercent > 0) {
        val label = stringResource(if (booking.tier == "gold") R.string.tier_gold else R.string.tier_silver)
        Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().testTag("my_tier")) {
            Text(stringResource(R.string.my_tier_note, label, booking.tierPercent), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
        }
    }
    if (booking.refundedMinor > 0) {
        Text(stringResource(R.string.refunded_line, Money.format(booking.refundedMinor, booking.currency)), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("my_refunded"))
    }
}

/** On the business page, while it's away. */
@Composable
fun AwayNote(business: PublicBusiness) {
    if (business.awayMessage.isBlank()) return
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().testTag("business_away")) {
        Text(business.awayMessage, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
    }
}

/** From 0 to 10, how likely they'd recommend the business; null is no answer yet. */
@Composable
fun NpsPicker(value: Int?, onPick: (Int) -> Unit) {
    Text(stringResource(R.string.nps_ask), style = MaterialTheme.typography.bodyMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        (0..10).forEach { n -> FilterChip(value == n, { onPick(n) }, label = { Text(n.toString()) }, modifier = Modifier.testTag("nps_$n")) }
    }
}

/** For the waiting list: any hour, mornings or afternoons. */
internal val WAIT_PARTS: List<Pair<Int?, Int?>> = listOf(null to null, 8 to 13, 13 to 21)

@Composable
fun WaitHoursChips(selected: Int, onSelect: (Int) -> Unit) {
    val labels = listOf(R.string.wait_any_hour, R.string.wait_mornings, R.string.wait_afternoons)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label -> FilterChip(selected == i, { onSelect(i) }, label = { Text(stringResource(label)) }, modifier = Modifier.testTag("wait_part_$i")) }
    }
}
