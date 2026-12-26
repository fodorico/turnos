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
import androidx.compose.ui.unit.dp
import com.fodorico.turnos.R
import com.fodorico.turnos.data.Panel
import com.fodorico.turnos.domain.Business
import com.fodorico.turnos.domain.CouponInput
import com.fodorico.turnos.domain.CouponKind
import com.fodorico.turnos.domain.Money
import com.fodorico.turnos.domain.PackageInput
import kotlinx.coroutines.launch

/** Coupons, packages of sessions and gift cards: list them, create new ones, turn them off. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SalesDialog(deps: AppDeps, panel: Panel, business: Business, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    val coupons = rememberLoad(version) { panel.coupons() }
    val packages = rememberLoad(version) { panel.packages() }
    val cards = rememberLoad(version) { panel.giftCards() }
    val services = rememberLoad(Unit) { panel.services() }
    val currency = business.currency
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

    var code by remember { mutableStateOf("") }
    var percent by remember { mutableStateOf(true) }
    var value by remember { mutableStateOf("") }
    var maxUses by remember { mutableStateOf("") }
    val couponValue = if (percent) value.trim().toLongOrNull()?.takeIf { it in 1..100 } else Money.parse(value, currency)?.takeIf { it > 0 }
    val codeOk = code.trim().length in 3..30 && code.trim().all { it.isLetterOrDigit() || it == '-' }

    var packName by remember { mutableStateOf("") }
    var sessions by remember { mutableStateOf("") }
    var packPrice by remember { mutableStateOf("") }
    var days by remember { mutableStateOf("30") }
    var packServices by remember { mutableStateOf(emptySet<Int>()) }

    var amount by remember { mutableStateOf("") }
    var recipient by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sales_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.sales_note), style = MaterialTheme.typography.bodySmall)

                Text(stringResource(R.string.coupons_title), style = MaterialTheme.typography.titleSmall)
                Loading(coupons) { list ->
                    if (list.isEmpty()) Text(stringResource(R.string.coupons_empty))
                    list.forEach { coupon ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(coupon.code, style = MaterialTheme.typography.labelLarge)
                                val line = if (coupon.kind == CouponKind.PERCENT) {
                                    stringResource(R.string.coupon_line_percent, coupon.value.toInt(), coupon.uses)
                                } else {
                                    stringResource(R.string.coupon_line_fixed, Money.format(coupon.value, currency), coupon.uses)
                                }
                                Text(
                                    coupon.maxUses?.let { stringResource(R.string.coupon_of_max, line, it) } ?: line,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Switch(coupon.active, { active -> run { panel.setCouponActive(coupon.id, active) } })
                        }
                    }
                }
                OutlinedTextField(
                    code,
                    { code = it.uppercase().filterNot(Char::isWhitespace) },
                    label = { Text(stringResource(R.string.coupon_code)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("coupon_code"),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(percent, { percent = true }, label = { Text(stringResource(R.string.coupon_percent)) })
                    FilterChip(!percent, { percent = false }, label = { Text(stringResource(R.string.coupon_fixed)) })
                }
                OutlinedTextField(
                    value,
                    { value = it },
                    label = { Text(stringResource(if (percent) R.string.coupon_value_percent else R.string.coupon_value_amount)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("coupon_value"),
                )
                OutlinedTextField(
                    maxUses,
                    { maxUses = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.coupon_max_uses)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = {
                        val input = CouponInput(
                            code = code.trim(),
                            kind = if (percent) CouponKind.PERCENT else CouponKind.FIXED,
                            value = couponValue ?: return@OutlinedButton,
                            maxUses = maxUses.toIntOrNull()?.takeIf { it > 0 },
                        )
                        run {
                            panel.createCoupon(input)
                            code = ""
                            value = ""
                            maxUses = ""
                        }
                    },
                    enabled = codeOk && couponValue != null,
                    modifier = Modifier.fillMaxWidth().testTag("coupon_add"),
                ) { Text(stringResource(R.string.coupon_add)) }

                HorizontalDivider()
                Text(stringResource(R.string.packages_title), style = MaterialTheme.typography.titleSmall)
                Loading(packages) { list ->
                    if (list.isEmpty()) Text(stringResource(R.string.packages_empty))
                    list.forEach { pack ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(pack.name, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    stringResource(R.string.package_line, pack.sessions, Money.format(pack.priceMinor, currency), pack.validDays),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Switch(pack.active, { active -> run { panel.setPackageActive(pack.id, active) } })
                        }
                    }
                }
                OutlinedTextField(
                    packName,
                    { packName = it },
                    label = { Text(stringResource(R.string.package_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("package_name"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        sessions,
                        { sessions = it.filter(Char::isDigit) },
                        label = { Text(stringResource(R.string.package_sessions)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("package_sessions"),
                    )
                    OutlinedTextField(
                        days,
                        { days = it.filter(Char::isDigit) },
                        label = { Text(stringResource(R.string.package_days)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    packPrice,
                    { packPrice = it },
                    label = { Text(stringResource(R.string.package_price)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("package_price"),
                )
                Loading(services) { list ->
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(packServices.isEmpty(), { packServices = emptySet() }, label = { Text(stringResource(R.string.package_all_services)) })
                        list.filter { it.active }.forEach { service ->
                            FilterChip(
                                service.id in packServices,
                                { packServices = if (service.id in packServices) packServices - service.id else packServices + service.id },
                                label = { Text(service.name) },
                            )
                        }
                    }
                }
                val sessionCount = sessions.toIntOrNull()?.takeIf { it in 1..500 }
                val price = Money.parse(packPrice, currency)
                val validDays = days.toIntOrNull()?.takeIf { it in 1..730 }
                OutlinedButton(
                    onClick = {
                        val input = PackageInput(
                            name = packName.trim(),
                            serviceIds = packServices.toList(),
                            sessions = sessionCount ?: return@OutlinedButton,
                            priceMinor = price ?: return@OutlinedButton,
                            validDays = validDays ?: return@OutlinedButton,
                        )
                        run {
                            panel.createPackage(input)
                            packName = ""
                            sessions = ""
                            packPrice = ""
                            packServices = emptySet()
                        }
                    },
                    enabled = packName.isNotBlank() && sessionCount != null && price != null && validDays != null,
                    modifier = Modifier.fillMaxWidth().testTag("package_add"),
                ) { Text(stringResource(R.string.package_add)) }

                HorizontalDivider()
                Text(stringResource(R.string.gift_cards_title), style = MaterialTheme.typography.titleSmall)
                Loading(cards) { list ->
                    if (list.isEmpty()) Text(stringResource(R.string.gift_cards_empty))
                    list.forEach { card ->
                        val shareText = stringResource(R.string.gift_card_share_text, business.name, Money.format(card.amountMinor, currency), card.code)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(card.code, style = MaterialTheme.typography.labelLarge, modifier = Modifier.testTag("gift_card_code"))
                                Text(
                                    listOf(
                                        stringResource(R.string.gift_card_line, Money.format(card.balanceMinor, currency), Money.format(card.amountMinor, currency)),
                                        card.recipient,
                                    ).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                TextButton(onClick = { deps.onShare(shareText) }) { Text(stringResource(R.string.gift_card_share)) }
                            }
                            Switch(card.active, { active -> run { panel.setGiftCardActive(card.id, active) } })
                        }
                    }
                }
                OutlinedTextField(
                    amount,
                    { amount = it },
                    label = { Text(stringResource(R.string.gift_card_amount)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("gift_card_amount"),
                )
                OutlinedTextField(
                    recipient,
                    { recipient = it },
                    label = { Text(stringResource(R.string.gift_card_recipient)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                val cardAmount = Money.parse(amount, currency)?.takeIf { it > 0 }
                OutlinedButton(
                    onClick = {
                        val minor = cardAmount ?: return@OutlinedButton
                        run {
                            panel.createGiftCard(minor, recipient.trim(), null)
                            amount = ""
                            recipient = ""
                        }
                    },
                    enabled = cardAmount != null,
                    modifier = Modifier.fillMaxWidth().testTag("gift_card_add"),
                ) { Text(stringResource(R.string.gift_card_add)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

/** A customer's packages, with the sessions left, and buttons to record a new sale. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerPackages(panel: Panel, business: Business, customerId: Int) {
    var version by remember { mutableIntStateOf(0) }
    val owned = rememberLoad(customerId, version) { panel.customerPackages(customerId) }
    val forSale = rememberLoad(Unit) { panel.packages().filter { it.active } }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    Text(stringResource(R.string.customer_packages), style = MaterialTheme.typography.titleSmall)
    Loading(owned) { list ->
        if (list.isEmpty()) Text(stringResource(R.string.customer_packages_empty), style = MaterialTheme.typography.bodySmall)
        list.forEach { item ->
            Text(
                stringResource(
                    R.string.customer_package_line,
                    item.name,
                    item.sessionsLeft,
                    item.sessions,
                    shortDay(item.expiresAt.atZone(business.timezone).toLocalDate()),
                ),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("customer_package"),
            )
        }
    }
    Loading(forSale) { packs ->
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            packs.forEach { pack ->
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            try {
                                panel.sellPackage(customerId, pack.id)
                                version++
                            } catch (e: Exception) {
                                snackbar.showSnackbar(errorMessage(context, e))
                            }
                        }
                    },
                    modifier = Modifier.testTag("sell_package_${pack.id}"),
                ) { Text(stringResource(R.string.customer_sell_package, pack.name)) }
            }
        }
    }
}
