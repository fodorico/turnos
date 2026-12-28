@file:OptIn(ExperimentalLayoutApi::class)

package com.fodorico.turnos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.fodorico.turnos.domain.CounterMethod
import com.fodorico.turnos.domain.Money
import com.fodorico.turnos.domain.Product
import kotlinx.coroutines.launch
import java.time.LocalDate

fun methodLabel(method: CounterMethod): Int = when (method) {
    CounterMethod.CASH -> R.string.method_cash
    CounterMethod.TRANSFER -> R.string.method_transfer
    CounterMethod.CARD -> R.string.method_card
    CounterMethod.OTHER -> R.string.method_other
}

/** Take money at the business for a booking: what's left to pay, how, and any tip. */
@Composable
fun TakePaymentDialog(panel: Panel, booking: Booking, onDismiss: () -> Unit, onTaken: () -> Unit) {
    val receipt = rememberLoad(booking.id) { panel.receipt(booking.id) }
    var amount by remember { mutableStateOf("") }
    var tip by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(CounterMethod.CASH) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val due = (receipt.state as? Load.Ready)?.value?.dueMinor
    // Starts with what's left to pay, once the receipt says it.
    LaunchedEffect(due) {
        if (due != null && amount.isEmpty() && due > 0) amount = Money.format(due, booking.currency).filter { it.isDigit() || it == ',' }
    }
    val amountMinor = amount.ifBlank { "0" }.let { Money.parse(it, booking.currency) }?.takeIf { it >= 0 }
    val tipMinor = tip.ifBlank { "0" }.let { Money.parse(it, booking.currency) }?.takeIf { it >= 0 }
    val valid = amountMinor != null && tipMinor != null && amountMinor + tipMinor > 0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.take_payment_title, booking.customer.fullName)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                due?.let { Text(stringResource(R.string.take_payment_due, Money.format(it, booking.currency)), modifier = Modifier.testTag("take_payment_due")) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CounterMethod.entries.forEach { option ->
                        FilterChip(method == option, { method = option }, label = { Text(stringResource(methodLabel(option))) }, modifier = Modifier.testTag("method_${option.api}"))
                    }
                }
                OutlinedTextField(
                    amount,
                    { amount = it },
                    label = { Text(stringResource(R.string.take_payment_amount)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("take_payment_amount"),
                )
                OutlinedTextField(
                    tip,
                    { tip = it },
                    label = { Text(stringResource(R.string.take_payment_tip)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("take_payment_tip"),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val a = amountMinor ?: return@TextButton
                    val t = tipMinor ?: return@TextButton
                    scope.launch {
                        try {
                            panel.takePayment(booking.id, method, a, t)
                            snackbar.showSnackbar(context.getString(R.string.take_payment_done, Money.format(a + t, booking.currency)))
                            onTaken()
                        } catch (e: Exception) {
                            snackbar.showSnackbar(errorMessage(context, e))
                        }
                    }
                },
                enabled = valid,
                modifier = Modifier.testTag("take_payment_save"),
            ) { Text(stringResource(R.string.take_payment_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** What came in on a day: at the business by method and professional, tips and online. */
@Composable
fun CashDialog(deps: AppDeps, panel: Panel, business: Business, onDismiss: () -> Unit) {
    var date by remember { mutableStateOf(LocalDate.now(deps.clock.withZone(business.timezone))) }
    var version by remember { mutableIntStateOf(0) }
    val loaded = rememberLoad(date, version) { panel.cash(date) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cash_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DayBar(date, { date = it })
                Loading(loaded) { cash ->
                    val cur = cash.currency
                    @Composable
                    fun line(label: String, amount: Long, strong: Boolean = false, tag: String? = null) {
                        Row(Modifier.fillMaxWidth()) {
                            Text(label, modifier = Modifier.weight(1f), fontWeight = if (strong) FontWeight.Bold else null)
                            Text(Money.format(amount, cur), fontWeight = if (strong) FontWeight.Bold else null, modifier = if (tag != null) Modifier.testTag(tag) else Modifier)
                        }
                    }
                    if (cash.payments.isEmpty() && cash.onlineMinor == 0L && cash.sales.isEmpty()) Text(stringResource(R.string.cash_empty), style = MaterialTheme.typography.bodySmall)
                    cash.methods.forEach { line(stringResource(methodLabel(it.method)) + " (${it.count})", it.amountMinor) }
                    if (cash.tipsMinor > 0) line(stringResource(R.string.cash_tips), cash.tipsMinor)
                    if (cash.onlineMinor > 0) line(stringResource(R.string.cash_online), cash.onlineMinor)
                    if (cash.productsMinor > 0) line(stringResource(R.string.cash_products), cash.productsMinor, tag = "cash_products")
                    line(stringResource(R.string.cash_total), cash.totalMinor, strong = true, tag = "cash_total")
                    if (cash.expensesMinor > 0) {
                        line(stringResource(R.string.cash_expenses), -cash.expensesMinor)
                        line(stringResource(R.string.cash_net), cash.netMinor, strong = true, tag = "cash_net")
                    }
                    HorizontalDivider()
                    CashCountCard(panel, date, version) { version++ }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        fun export(from: LocalDate, to: LocalDate) {
                            scope.launch {
                                try {
                                    deps.onShare(panel.exportCash(from, to))
                                } catch (e: Exception) {
                                    snackbar.showSnackbar(errorMessage(context, e))
                                }
                            }
                        }
                        OutlinedButton(onClick = { export(date, date) }, modifier = Modifier.testTag("cash_export_day")) { Text(stringResource(R.string.cash_export_day)) }
                        OutlinedButton(
                            onClick = { export(date.withDayOfMonth(1), date.withDayOfMonth(date.lengthOfMonth())) },
                            modifier = Modifier.testTag("cash_export_month"),
                        ) { Text(stringResource(R.string.cash_export_month)) }
                    }
                    if (cash.resources.isNotEmpty()) {
                        HorizontalDivider()
                        Text(stringResource(R.string.cash_by_resource), style = MaterialTheme.typography.titleSmall)
                        cash.resources.forEach { line(it.name, it.amountMinor + it.tipMinor) }
                    }
                    if (cash.payments.isNotEmpty()) {
                        HorizontalDivider()
                        cash.payments.forEach { payment ->
                            Row(Modifier.fillMaxWidth()) {
                                Text(
                                    "${time(payment.createdAt, business.timezone)} · ${stringResource(methodLabel(payment.method))} · ${Money.format(payment.amountMinor + payment.tipMinor, cur)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = {
                                    scope.launch {
                                        try {
                                            panel.deleteCounterPayment(payment.id)
                                            version++
                                        } catch (e: Exception) {
                                            snackbar.showSnackbar(errorMessage(context, e))
                                        }
                                    }
                                }) { Text(stringResource(R.string.cash_undo)) }
                                ReassignPaymentButton(panel, payment.id) { version++ }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

/** Closing the day's cash: what should be in the drawer, and what was counted. */
@Composable
private fun CashCountCard(panel: Panel, date: LocalDate, version: Int, onSaved: () -> Unit) {
    val loaded = rememberLoad(date, version, "count") { panel.cashCount(date) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    Text(stringResource(R.string.cash_count_title), style = MaterialTheme.typography.titleSmall)
    Loading(loaded) { count ->
        val cur = count.currency
        var opening by remember(count) { mutableStateOf(if (count.openingMinor > 0) Money.input(count.openingMinor, cur) else "") }
        var counted by remember(count) { mutableStateOf(count.countedMinor?.let { Money.input(it, cur) }.orEmpty()) }
        val openingMinor = opening.ifBlank { "0" }.let { Money.parse(it, cur) }?.takeIf { it >= 0 }
        val countedMinor = Money.parse(counted, cur)?.takeIf { it >= 0 }
        val expected = (openingMinor ?: 0) + count.cashInMinor - count.cashOutMinor
        Text(
            stringResource(R.string.cash_count_moves, Money.format(count.cashInMinor, cur), Money.format(count.cashOutMinor, cur)),
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedTextField(
            opening, { opening = it.take(12) },
            label = { Text(stringResource(R.string.cash_count_opening)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("cash_count_opening"),
        )
        Text(stringResource(R.string.cash_count_expected, Money.format(expected, cur)), fontWeight = FontWeight.Bold, modifier = Modifier.testTag("cash_count_expected"))
        OutlinedTextField(
            counted, { counted = it.take(12) },
            label = { Text(stringResource(R.string.cash_count_counted)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("cash_count_counted"),
        )
        count.differenceMinor?.let { diff ->
            Text(
                when {
                    diff == 0L -> stringResource(R.string.cash_count_even)
                    diff > 0 -> stringResource(R.string.cash_count_over, Money.format(diff, cur))
                    else -> stringResource(R.string.cash_count_short, Money.format(-diff, cur))
                },
                color = if (diff == 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("cash_count_result"),
            )
        }
        OutlinedButton(
            onClick = {
                scope.launch {
                    try {
                        panel.saveCashCount(date, openingMinor ?: 0, countedMinor ?: return@launch, count.note)
                        snackbar.showSnackbar(context.getString(R.string.cash_count_saved))
                        onSaved()
                    } catch (e: Exception) {
                        snackbar.showSnackbar(errorMessage(context, e))
                    }
                }
            },
            enabled = openingMinor != null && countedMinor != null,
            modifier = Modifier.fillMaxWidth().testTag("cash_count_save"),
        ) { Text(stringResource(if (count.countedMinor == null) R.string.cash_count_close else R.string.cash_count_again)) }
    }
}

/** The products sold at the counter: add them, change their stock, turn them off and sell. */
@Composable
fun ProductsDialog(panel: Panel, business: Business, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    val loaded = rememberLoad(version) { panel.products() }
    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var stock by remember { mutableStateOf("") }
    var selling by remember { mutableStateOf<Product?>(null) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val priceMinor = Money.parse(price, business.currency)?.takeIf { it >= 0 }
    val stockCount = if (stock.isBlank()) null else stock.toIntOrNull()?.takeIf { it >= 0 }
    val canAdd = name.isNotBlank() && priceMinor != null && (stock.isBlank() || stockCount != null)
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.products_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Loading(loaded) { products ->
                    if (products.isEmpty()) Text(stringResource(R.string.products_empty), style = MaterialTheme.typography.bodySmall)
                    products.forEach { product ->
                        Column {
                            Text("${product.name} · ${Money.format(product.priceMinor, business.currency)}", style = MaterialTheme.typography.labelLarge)
                            Text(
                                product.stock?.let { stringResource(R.string.product_stock, it) } ?: stringResource(R.string.product_no_stock),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.testTag("product_stock_${product.id}"),
                            )
                            Row {
                                if (product.active) {
                                    TextButton(onClick = { selling = product }, modifier = Modifier.testTag("product_sell_${product.id}")) {
                                        Text(stringResource(R.string.product_sell))
                                    }
                                }
                                TextButton(onClick = { run { panel.updateProduct(product.id, active = !product.active) } }) {
                                    Text(stringResource(if (product.active) R.string.product_pause else R.string.product_resume))
                                }
                            }
                        }
                    }
                }
                HorizontalDivider()
                Text(stringResource(R.string.product_new), style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(name, { name = it.take(80) }, label = { Text(stringResource(R.string.product_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("product_name"))
                OutlinedTextField(
                    price,
                    { price = it },
                    label = { Text(stringResource(R.string.product_price)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("product_price"),
                )
                OutlinedTextField(
                    stock,
                    { stock = it.filter(Char::isDigit).take(7) },
                    label = { Text(stringResource(R.string.product_stock_field)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("product_stock"),
                )
                TextButton(
                    onClick = {
                        val minor = priceMinor ?: return@TextButton
                        run {
                            panel.createProduct(name.trim(), minor, stockCount)
                            name = ""; price = ""; stock = ""
                        }
                    },
                    enabled = canAdd,
                    modifier = Modifier.testTag("product_add"),
                ) { Text(stringResource(R.string.add)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
    selling?.let { product ->
        SellDialog(product, business.currency, onDismiss = { selling = null }) { quantity, method ->
            selling = null
            run {
                panel.sellProduct(product.id, quantity, method)
                snackbar.showSnackbar(context.getString(R.string.product_sold, Money.format(product.priceMinor * quantity, business.currency)))
            }
        }
    }
}

@Composable
private fun SellDialog(product: Product, currency: String, onDismiss: () -> Unit, onSell: (Int, CounterMethod) -> Unit) {
    var quantity by remember { mutableStateOf("1") }
    var method by remember { mutableStateOf(CounterMethod.CASH) }
    val count = quantity.toIntOrNull()?.takeIf { it in 1..1000 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.product_sell_title, product.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    quantity,
                    { quantity = it.filter(Char::isDigit).take(4) },
                    label = { Text(stringResource(R.string.product_quantity)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("product_quantity"),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CounterMethod.entries.forEach { option ->
                        FilterChip(method == option, { method = option }, label = { Text(stringResource(methodLabel(option))) }, modifier = Modifier.testTag("sell_method_${option.api}"))
                    }
                }
                count?.let { Text(stringResource(R.string.quote_total, Money.format(product.priceMinor * it, currency)), style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSell(count ?: return@TextButton, method) }, enabled = count != null, modifier = Modifier.testTag("product_sell_save")) {
                Text(stringResource(R.string.product_sell))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
