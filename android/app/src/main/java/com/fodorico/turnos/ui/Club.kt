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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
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
import com.fodorico.turnos.domain.Business
import com.fodorico.turnos.domain.ChargeKind
import com.fodorico.turnos.domain.CounterMethod
import com.fodorico.turnos.domain.MembershipAction
import com.fodorico.turnos.domain.Money
import com.fodorico.turnos.domain.Plan
import com.fodorico.turnos.domain.PlanInput
import com.fodorico.turnos.domain.PriceQuoteInput
import com.fodorico.turnos.domain.QuoteLine
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth

/** A dialog with a scrolling column, a close button and a helper that runs a change and reloads. */
@Composable
internal fun ToolDialog(title: String, onDismiss: () -> Unit, tag: String, content: @Composable (run: (suspend () -> Unit) -> Unit) -> Unit) {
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
            Column(Modifier.verticalScroll(rememberScrollState()).testTag(tag), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                content(run)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun AmountLine(label: String, value: String, strong: Boolean = false, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.weight(1f), fontWeight = if (strong) FontWeight.Bold else null)
        Text(value, fontWeight = if (strong) FontWeight.Bold else null)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MethodChips(selected: CounterMethod?, allowNone: Boolean, onSelect: (CounterMethod?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (allowNone) FilterChip(selected == null, { onSelect(null) }, label = { Text(stringResource(R.string.club_not_charged)) })
        CounterMethod.entries.forEach { option ->
            FilterChip(selected == option, { onSelect(option) }, label = { Text(stringResource(methodLabel(option))) }, modifier = Modifier.testTag("method_${option.api}"))
        }
    }
}

/** Plans: what each costs and gives; the memberships sold, to pause or end; and selling one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MembershipsDialog(panel: Panel, business: Business, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    val loaded = rememberLoad(version) { panel.plans() to panel.memberships() }
    var editing by remember { mutableStateOf<Plan?>(null) }
    var creating by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var customerId by remember { mutableStateOf<Int?>(null) }
    var planId by remember { mutableStateOf<Int?>(null) }
    var method by remember { mutableStateOf<CounterMethod?>(CounterMethod.CASH) }
    val found = rememberLoad(query.trim()) { if (query.trim().length >= 2) panel.customers(query.trim()).take(5) else emptyList() }
    val cur = business.currency
    ToolDialog(stringResource(R.string.memberships_title), onDismiss, "memberships") { run ->
        Text(stringResource(R.string.memberships_note), style = MaterialTheme.typography.bodySmall)
        Loading(loaded) { (plans, memberships) ->
            GroupLabel(stringResource(R.string.plans_label))
            if (plans.isEmpty()) Text(stringResource(R.string.plans_empty), style = MaterialTheme.typography.bodySmall)
            plans.forEach { plan ->
                BorderCard(onClick = { editing = plan }, modifier = Modifier.testTag("plan_row_${plan.id}")) {
                    Text(plan.name, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.plan_line, Money.format(plan.priceMinor, cur), plan.discountPercent, plan.includedPerMonth), style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (plan.online) Tag(stringResource(R.string.plan_online), Tone.BRAND)
                        if (!plan.active) Tag(stringResource(R.string.plan_inactive))
                    }
                }
            }
            TextButton(onClick = { creating = true }, modifier = Modifier.testTag("plan_new")) { Text(stringResource(R.string.plan_new)) }
            HorizontalDivider()
            GroupLabel(stringResource(R.string.memberships_label))
            if (memberships.isEmpty()) Text(stringResource(R.string.memberships_empty), style = MaterialTheme.typography.bodySmall)
            memberships.forEach { m ->
                BorderCard(modifier = Modifier.testTag("membership_${m.id}")) {
                    Text("${m.customerName} · ${m.planName}", fontWeight = FontWeight.Bold)
                    Text(
                        if (m.paused) stringResource(R.string.membership_paused) else stringResource(R.string.membership_line, day(m.renewsOn), m.includedLeft),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row {
                        if (m.paused) {
                            TextButton(onClick = { run { panel.changeMembership(m.id, MembershipAction.RESUME); version++ } }) { Text(stringResource(R.string.membership_resume)) }
                        } else {
                            TextButton(onClick = { run { panel.changeMembership(m.id, MembershipAction.PAUSE); version++ } }, modifier = Modifier.testTag("membership_pause_${m.id}")) {
                                Text(stringResource(R.string.membership_pause))
                            }
                        }
                        TextButton(onClick = { run { panel.changeMembership(m.id, MembershipAction.END); version++ } }) { Text(stringResource(R.string.membership_end)) }
                    }
                }
            }
            HorizontalDivider()
            GroupLabel(stringResource(R.string.membership_sell))
            OutlinedTextField(
                query,
                { query = it.take(60); customerId = null },
                label = { Text(stringResource(R.string.customers_search)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("membership_customer"),
            )
            Loading(found) { list ->
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    list.forEach { c -> FilterChip(customerId == c.id, { customerId = c.id }, label = { Text(c.fullName) }, modifier = Modifier.testTag("membership_pick_${c.id}")) }
                }
            }
            val sellable = plans.filter { it.active }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                sellable.forEach { p -> FilterChip(planId == p.id, { planId = p.id }, label = { Text(p.name) }, modifier = Modifier.testTag("membership_plan_${p.id}")) }
            }
            MethodChips(method, allowNone = true) { method = it }
            Button(
                onClick = {
                    val who = customerId ?: return@Button
                    val which = planId ?: return@Button
                    run {
                        panel.sellMembership(who, which, method)
                        query = ""; customerId = null
                        version++
                    }
                },
                enabled = customerId != null && planId != null,
                modifier = Modifier.fillMaxWidth().testTag("membership_sell"),
            ) { Text(stringResource(R.string.membership_sell)) }
        }
    }
    if (creating || editing != null) {
        PlanDialog(editing, cur, onDismiss = { creating = false; editing = null }) { input ->
            val target = editing
            creating = false; editing = null
            if (target == null) panel.createPlan(input) else panel.updatePlan(target.id, input)
            version++
        }
    }
}

@Composable
private fun PlanDialog(plan: Plan?, currency: String, onDismiss: () -> Unit, onSave: suspend (PlanInput) -> Unit) {
    var name by remember { mutableStateOf(plan?.name.orEmpty()) }
    var description by remember { mutableStateOf(plan?.description.orEmpty()) }
    var price by remember { mutableStateOf(plan?.let { Money.format(it.priceMinor, currency).filter { c -> c.isDigit() || c == ',' } }.orEmpty()) }
    var discount by remember { mutableStateOf(plan?.discountPercent?.toString() ?: "10") }
    var included by remember { mutableStateOf(plan?.includedPerMonth?.toString() ?: "0") }
    var online by remember { mutableStateOf(plan?.online ?: true) }
    var active by remember { mutableStateOf(plan?.active ?: true) }
    val priceMinor = Money.parse(price, currency)?.takeIf { it >= 0 }
    val discountValue = discount.toIntOrNull()?.takeIf { it in 0..100 }
    val includedValue = included.toIntOrNull()?.takeIf { it in 0..100 }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (plan == null) R.string.plan_new else R.string.plan_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(80) }, label = { Text(stringResource(R.string.plan_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("plan_name_field"))
                OutlinedTextField(description, { description = it.take(300) }, label = { Text(stringResource(R.string.plan_description)) }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    price, { price = it }, label = { Text(stringResource(R.string.plan_price)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth().testTag("plan_price_field"),
                )
                OutlinedTextField(
                    discount, { discount = it.filter(Char::isDigit).take(3) }, label = { Text(stringResource(R.string.plan_discount_field)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    included, { included = it.filter(Char::isDigit).take(3) }, label = { Text(stringResource(R.string.plan_included_field)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(online, { online = it })
                    Text(stringResource(R.string.plan_online_switch), modifier = Modifier.padding(start = 8.dp))
                }
                if (plan != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(active, { active = it })
                        Text(stringResource(R.string.plan_active_switch), modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val minor = priceMinor ?: return@TextButton
                    scope.launch {
                        try {
                            onSave(PlanInput(name.trim(), description.trim(), minor, discountValue ?: 0, includedValue ?: 0, online, active))
                        } catch (e: Exception) {
                            snackbar.showSnackbar(errorMessage(context, e))
                        }
                    }
                },
                enabled = name.isNotBlank() && priceMinor != null && discountValue != null && includedValue != null,
                modifier = Modifier.testTag("plan_save"),
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Fees for cancelling late or not coming: what's owed, to charge or forgive, and the month. */
@Composable
fun ChargesDialog(panel: Panel, business: Business, today: LocalDate, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    var all by remember { mutableStateOf(false) }
    var paying by remember { mutableStateOf<Int?>(null) }
    var method by remember { mutableStateOf<CounterMethod?>(CounterMethod.CASH) }
    val month = YearMonth.from(today)
    val loaded = rememberLoad(version, all) { panel.charges(pending = !all) to panel.chargeReport(month) }
    val cur = business.currency
    ToolDialog(stringResource(R.string.charges_title), onDismiss, "charges") { run ->
        Text(stringResource(R.string.charges_note), style = MaterialTheme.typography.bodySmall)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(all, { all = it })
            Text(stringResource(R.string.charges_all), modifier = Modifier.padding(start = 8.dp))
        }
        Loading(loaded) { (charges, report) ->
            if (charges.isEmpty()) Text(stringResource(R.string.charges_empty), style = MaterialTheme.typography.bodySmall)
            charges.forEach { charge ->
                BorderCard(modifier = Modifier.testTag("charge_${charge.id}")) {
                    Text("${charge.customerName} · ${Money.format(charge.amountMinor, cur)}", fontWeight = FontWeight.Bold)
                    Text(
                        stringResource(if (charge.kind == ChargeKind.LATE_CANCEL) R.string.charge_late_cancel else R.string.charge_no_show) +
                            " · " + shortDateTime(charge.createdAt, business.timezone),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    when {
                        charge.paidAt != null -> Tag(stringResource(R.string.charge_paid), Tone.OK)
                        charge.waivedAt != null -> Tag(stringResource(R.string.charge_waived))
                        paying == charge.id -> {
                            MethodChips(method, allowNone = false) { method = it }
                            Button(
                                onClick = { run { panel.payCharge(charge.id, method ?: CounterMethod.CASH); paying = null; version++ } },
                                modifier = Modifier.testTag("charge_pay_confirm"),
                            ) { Text(stringResource(R.string.charge_pay_confirm, Money.format(charge.amountMinor, cur))) }
                        }
                        else -> Row {
                            TextButton(onClick = { paying = charge.id }, modifier = Modifier.testTag("charge_pay_${charge.id}")) { Text(stringResource(R.string.charge_pay)) }
                            TextButton(onClick = { run { panel.waiveCharge(charge.id); version++ } }, modifier = Modifier.testTag("charge_waive_${charge.id}")) {
                                Text(stringResource(R.string.charge_waive))
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
            GroupLabel(stringResource(R.string.charges_month))
            AmountLine(stringResource(R.string.charges_generated), Money.format(report.generatedMinor, cur))
            AmountLine(stringResource(R.string.charges_paid), Money.format(report.paidMinor, cur))
            AmountLine(stringResource(R.string.charges_pending), Money.format(report.pendingMinor, cur), strong = true, modifier = Modifier.testTag("charges_pending"))
            AmountLine(stringResource(R.string.charges_waived), Money.format(report.waivedMinor, cur))
            report.staff.forEach { AmountLine(it.name, Money.format(it.amountMinor, cur)) }
        }
    }
}

/** Booking links that work once: make one, send it, see if it was used. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OneUseLinksDialog(deps: AppDeps, panel: Panel, business: Business, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    var label by remember { mutableStateOf("") }
    var serviceId by remember { mutableStateOf<Int?>(null) }
    val loaded = rememberLoad(version) { panel.links() to panel.services().filter { it.active } }
    val base = deps.serverUrl?.takeIf { !deps.demo }?.trimEnd('/')
    fun url(code: String, service: Int?): String =
        if (base == null) code else "$base/${business.slug}${service?.let { "/reservar/$it" }.orEmpty()}?link=$code"
    ToolDialog(stringResource(R.string.links_title), onDismiss, "one_use_links") { run ->
        Text(stringResource(R.string.links_note), style = MaterialTheme.typography.bodySmall)
        Loading(loaded) { (links, services) ->
            OutlinedTextField(label, { label = it.take(80) }, label = { Text(stringResource(R.string.link_label)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("link_label"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(serviceId == null, { serviceId = null }, label = { Text(stringResource(R.string.link_any_service)) })
                services.forEach { s -> FilterChip(serviceId == s.id, { serviceId = s.id }, label = { Text(s.name) }) }
            }
            Button(
                onClick = {
                    run {
                        val made = panel.createLink(label.trim(), serviceId)
                        deps.onShare(url(made.code, made.serviceId))
                        label = ""
                        version++
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("link_create"),
            ) { Text(stringResource(R.string.link_create)) }
            HorizontalDivider()
            if (links.isEmpty()) Text(stringResource(R.string.links_empty), style = MaterialTheme.typography.bodySmall)
            links.forEach { link ->
                BorderCard(modifier = Modifier.testTag("link_row_${link.id}")) {
                    Text(link.label.ifBlank { link.code }, fontWeight = FontWeight.Bold)
                    val service = services.firstOrNull { it.id == link.serviceId }?.name ?: stringResource(R.string.link_any_service)
                    Text("${link.code} · $service", style = MaterialTheme.typography.bodySmall)
                    if (link.usedAt != null) {
                        Tag(stringResource(R.string.link_used, shortDateTime(link.usedAt, business.timezone)), Tone.OK)
                    } else {
                        Row {
                            TextButton(onClick = { deps.onShare(url(link.code, link.serviceId)) }) { Text(stringResource(R.string.share)) }
                            TextButton(onClick = { run { panel.deleteLink(link.id); version++ } }, modifier = Modifier.testTag("link_delete_${link.id}")) {
                                Text(stringResource(R.string.block_delete))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** What each service uses up, its margin, what was used this month and what to buy. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SuppliesDialog(deps: AppDeps, panel: Panel, business: Business, today: LocalDate, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    var serviceId by remember { mutableStateOf<Int?>(null) }
    val quantities = remember { mutableStateMapOf<Int, Int>() }
    val base = rememberLoad(version) {
        Triple(panel.services().filter { it.active }, panel.products().filter { it.active }, panel.margins())
    }
    val extra = rememberLoad(version) { panel.suppliesUsed(YearMonth.from(today)) to panel.shoppingList() }
    val current = rememberLoad(serviceId, version) { serviceId?.let { panel.supplies(it) }.orEmpty() }
    val cur = business.currency
    ToolDialog(stringResource(R.string.supplies_title), onDismiss, "supplies") { run ->
        Text(stringResource(R.string.supplies_note), style = MaterialTheme.typography.bodySmall)
        Loading(base) { (services, products, margins) ->
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                services.forEach { s -> FilterChip(serviceId == s.id, { serviceId = s.id }, label = { Text(s.name) }, modifier = Modifier.testTag("supplies_service_${s.id}")) }
            }
            if (serviceId != null) {
                Loading(current) { used ->
                    LaunchedEffect(used) {
                        quantities.clear()
                        used.forEach { quantities[it.productId] = it.quantity }
                    }
                    if (products.isEmpty()) Text(stringResource(R.string.supplies_no_products), style = MaterialTheme.typography.bodySmall)
                    products.forEach { product ->
                        val qty = quantities[product.id] ?: 0
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(product.name, modifier = Modifier.weight(1f))
                            TextButton(onClick = { if (qty > 0) quantities[product.id] = qty - 1 }, enabled = qty > 0) { Text("−") }
                            Text("$qty", modifier = Modifier.testTag("supply_qty_${product.id}"))
                            TextButton(onClick = { quantities[product.id] = minOf(100, qty + 1) }, modifier = Modifier.testTag("supply_more_${product.id}")) { Text("+") }
                        }
                    }
                    Button(
                        onClick = {
                            val target = serviceId ?: return@Button
                            run {
                                panel.setSupplies(target, quantities.filter { it.value > 0 }.map { it.key to it.value })
                                version++
                            }
                        },
                        enabled = products.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().testTag("supplies_save"),
                    ) { Text(stringResource(R.string.save)) }
                }
            }
            HorizontalDivider()
            GroupLabel(stringResource(R.string.margins_title))
            margins.forEach { m ->
                AmountLine(
                    "${m.name} · ${Money.format(m.priceMinor, cur)} − ${Money.format(m.suppliesMinor, cur)}",
                    Money.format(m.marginMinor, cur),
                    modifier = Modifier.testTag("margin_${m.serviceId}"),
                )
            }
        }
        Loading(extra) { (used, shopping) ->
            HorizontalDivider()
            GroupLabel(stringResource(R.string.supplies_used_title))
            if (used.isEmpty()) Text(stringResource(R.string.supplies_used_empty), style = MaterialTheme.typography.bodySmall)
            used.forEach { AmountLine("${it.name} × ${it.count}", Money.format(it.amountMinor, cur)) }
            HorizontalDivider()
            GroupLabel(stringResource(R.string.shopping_title))
            if (shopping.isEmpty()) Text(stringResource(R.string.shopping_empty), style = MaterialTheme.typography.bodySmall)
            shopping.forEach { item ->
                BorderCard(modifier = Modifier.testTag("shopping_${item.productId}")) {
                    Text(stringResource(R.string.shopping_line, item.name, item.suggested), fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.shopping_stock, item.stock, item.lowStockAt), style = MaterialTheme.typography.bodySmall)
                    if (item.supplier.isNotBlank()) Text(item.supplier, style = MaterialTheme.typography.bodySmall)
                }
            }
            val phones = shopping.filter { it.supplierPhone.isNotBlank() }.groupBy { it.supplierPhone }
            val orderText = stringResource(R.string.shopping_order)
            phones.forEach { (phone, items) ->
                TextButton(onClick = {
                    val text = orderText + "\n" + items.joinToString("\n") { "- ${it.name}: ${it.suggested}" }
                    deps.onOpenUrl("https://wa.me/${phone.filter(Char::isDigit)}?text=${java.net.URLEncoder.encode(text, Charsets.UTF_8)}")
                }) { Text(stringResource(R.string.shopping_whatsapp, items.first().supplier.ifBlank { phone })) }
            }
            if (shopping.isNotEmpty()) {
                TextButton(onClick = { deps.onShare(orderText + "\n" + shopping.joinToString("\n") { "- ${it.name}: ${it.suggested}" }) }, modifier = Modifier.testTag("shopping_share")) {
                    Text(stringResource(R.string.shopping_share))
                }
            }
        }
    }
}

/** Written quotes: the lines, the total and a link for the customer. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PriceQuotesDialog(deps: AppDeps, panel: Panel, business: Business, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var until by remember { mutableStateOf("") }
    var extraName by remember { mutableStateOf("") }
    var extraPrice by remember { mutableStateOf("") }
    val lines = remember { mutableStateListOf<QuoteLine>() }
    val loaded = rememberLoad(version) { panel.priceQuotes() to panel.services().filter { it.active } }
    val cur = business.currency
    val base = deps.serverUrl?.takeIf { !deps.demo }?.trimEnd('/')
    fun url(code: String) = if (base == null) code else "$base/presupuesto/$code"
    val validUntil = until.trim().takeIf { it.isNotEmpty() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val untilOk = until.isBlank() || validUntil != null
    ToolDialog(stringResource(R.string.quotes_title), onDismiss, "price_quotes") { run ->
        Loading(loaded) { (quotes, services) ->
            OutlinedTextField(name, { name = it.take(120) }, label = { Text(stringResource(R.string.quote_customer)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("quote_customer"))
            OutlinedTextField(phone, { phone = it.take(40) }, label = { Text(stringResource(R.string.quote_phone)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.quote_add_service), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                services.forEach { s ->
                    FilterChip(false, { lines += QuoteLine(s.id, s.name, s.priceMinor) }, label = { Text(s.name) }, modifier = Modifier.testTag("quote_service_${s.id}"))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(extraName, { extraName = it.take(80) }, label = { Text(stringResource(R.string.quote_other)) }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(
                    extraPrice, { extraPrice = it }, label = { Text(stringResource(R.string.take_payment_amount)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f),
                )
            }
            val extraMinor = Money.parse(extraPrice, cur)?.takeIf { it >= 0 }
            TextButton(onClick = { lines += QuoteLine(null, extraName.trim(), extraMinor ?: 0); extraName = ""; extraPrice = "" }, enabled = extraName.isNotBlank() && extraMinor != null) {
                Text(stringResource(R.string.add))
            }
            lines.forEachIndexed { index, line ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${line.name} · ${Money.format(line.priceMinor, cur)}", modifier = Modifier.weight(1f))
                    TextButton(onClick = { lines.removeAt(index) }) { Text(stringResource(R.string.block_delete)) }
                }
            }
            if (lines.isNotEmpty()) AmountLine(stringResource(R.string.quote_total_label), Money.format(lines.sumOf { it.priceMinor }, cur), strong = true, modifier = Modifier.testTag("quote_total"))
            OutlinedTextField(note, { note = it.take(500) }, label = { Text(stringResource(R.string.quote_note)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                until, { until = it }, label = { Text(stringResource(R.string.quote_until)) }, supportingText = { Text(stringResource(R.string.block_dates_hint)) },
                isError = !untilOk, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    run {
                        val made = panel.createPriceQuote(PriceQuoteInput(name.trim(), phone.trim(), lines.toList(), note.trim(), validUntil))
                        deps.onShare(url(made.code))
                        name = ""; phone = ""; note = ""; until = ""
                        lines.clear()
                        version++
                    }
                },
                enabled = name.isNotBlank() && lines.isNotEmpty() && untilOk,
                modifier = Modifier.fillMaxWidth().testTag("quote_create"),
            ) { Text(stringResource(R.string.quote_create)) }
            HorizontalDivider()
            if (quotes.isEmpty()) Text(stringResource(R.string.quotes_empty), style = MaterialTheme.typography.bodySmall)
            quotes.forEach { q ->
                BorderCard(modifier = Modifier.testTag("quote_row_${q.id}")) {
                    Text("${q.customerName} · ${Money.format(q.totalMinor, cur)}", fontWeight = FontWeight.Bold)
                    Text(q.items.joinToString(", ") { it.name }, style = MaterialTheme.typography.bodySmall)
                    q.validUntil?.let { Text(stringResource(R.string.quote_valid_until, day(it)), style = MaterialTheme.typography.bodySmall) }
                    Row {
                        TextButton(onClick = { deps.onShare(url(q.code)) }) { Text(stringResource(R.string.share)) }
                        TextButton(onClick = { run { panel.deletePriceQuote(q.id); version++ } }, modifier = Modifier.testTag("quote_delete_${q.id}")) { Text(stringResource(R.string.block_delete)) }
                    }
                }
            }
        }
    }
}

private fun hours(minutes: Int): String = "%d:%02d".format(minutes / 60, minutes % 60)

/** The time clock: start or end a shift, and each person's hours this month. */
@Composable
fun ClockDialog(panel: Panel, business: Business, today: LocalDate, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    val month = YearMonth.from(today)
    val loaded = rememberLoad(version) { panel.clockMonth(month) }
    ToolDialog(stringResource(R.string.clock_title), onDismiss, "time_clock") { run ->
        Text(stringResource(R.string.clock_note), style = MaterialTheme.typography.bodySmall)
        Loading(loaded) { data ->
            val working = data.entries.any { it.outAt == null }
            Button(onClick = { run { panel.clockInOut(); version++ } }, modifier = Modifier.fillMaxWidth().testTag("clock_toggle")) {
                Text(stringResource(if (working) R.string.clock_out else R.string.clock_in))
            }
            GroupLabel(stringResource(R.string.clock_month))
            data.people.forEach { person ->
                AmountLine(
                    person.fullName + if (person.working) " · " + stringResource(R.string.clock_working) else "",
                    hours(person.minutes),
                    modifier = Modifier.testTag("clock_person_${person.userId}"),
                )
            }
            if (data.entries.isNotEmpty()) HorizontalDivider()
            data.entries.take(30).forEach { entry ->
                val name = data.people.firstOrNull { it.userId == entry.userId }?.fullName.orEmpty()
                val span = entry.outAt?.let { hours(Duration.between(entry.inAt, it).toMinutes().toInt()) } ?: stringResource(R.string.clock_working)
                Text("${shortDateTime(entry.inAt, business.timezone)} · $name · $span", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** The team's to-do list, with a day if it has one. */
@Composable
fun TodosDialog(panel: Panel, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    var text by remember { mutableStateOf("") }
    var due by remember { mutableStateOf("") }
    val loaded = rememberLoad(version) { panel.todos() }
    val dueOn = due.trim().takeIf { it.isNotEmpty() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val dueOk = due.isBlank() || dueOn != null
    ToolDialog(stringResource(R.string.todos_title), onDismiss, "todos") { run ->
        OutlinedTextField(text, { text = it.take(300) }, label = { Text(stringResource(R.string.todo_text)) }, modifier = Modifier.fillMaxWidth().testTag("todo_text"))
        OutlinedTextField(
            due, { due = it }, label = { Text(stringResource(R.string.todo_due)) }, supportingText = { Text(stringResource(R.string.block_dates_hint)) },
            isError = !dueOk, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { run { panel.createTodo(text.trim(), dueOn, null); text = ""; due = ""; version++ } },
            enabled = text.isNotBlank() && dueOk,
            modifier = Modifier.fillMaxWidth().testTag("todo_add"),
        ) { Text(stringResource(R.string.add)) }
        Loading(loaded) { todos ->
            if (todos.isEmpty()) Text(stringResource(R.string.todos_empty), style = MaterialTheme.typography.bodySmall)
            todos.forEach { todo ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(todo.doneAt != null, { done -> run { panel.setTodoDone(todo.id, done); version++ } }, modifier = Modifier.testTag("todo_done_${todo.id}"))
                    Column(Modifier.weight(1f)) {
                        Text(todo.text)
                        todo.dueOn?.let { Text(day(it), style = MaterialTheme.typography.bodySmall) }
                    }
                    TextButton(onClick = { run { panel.deleteTodo(todo.id); version++ } }) { Text(stringResource(R.string.block_delete)) }
                }
            }
        }
    }
}
