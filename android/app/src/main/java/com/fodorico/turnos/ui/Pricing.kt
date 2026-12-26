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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fodorico.turnos.R
import com.fodorico.turnos.data.Panel
import com.fodorico.turnos.domain.Money
import com.fodorico.turnos.domain.ResourcePrice
import com.fodorico.turnos.domain.Resource
import androidx.compose.runtime.mutableStateMapOf
import com.fodorico.turnos.domain.PriceRule
import com.fodorico.turnos.domain.PriceRuleInput
import com.fodorico.turnos.domain.Pricing
import com.fodorico.turnos.domain.Service
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val hourMinute = DateTimeFormatter.ofPattern("H:mm")

private fun parseClock(text: String): LocalTime? = runCatching { LocalTime.parse(text.trim(), hourMinute) }.getOrNull()

private val WEEKDAYS = listOf(
    R.string.weekday_0, R.string.weekday_1, R.string.weekday_2, R.string.weekday_3,
    R.string.weekday_4, R.string.weekday_5, R.string.weekday_6,
)

/** What the service costs with each professional; empty is the service's own price. */
@Composable
fun ResourcePricesDialog(panel: Panel, service: Service, resources: List<Resource>, currency: String, onDismiss: () -> Unit) {
    val loaded = rememberLoad(service.id) { panel.resourcePrices(service.id) }
    val texts = remember(service.id) { mutableStateMapOf<Int, String>() }
    var filled by remember(service.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val parsed = resources.associate { r -> r.id to texts[r.id].orEmpty().trim().let { if (it.isEmpty()) null else Money.parse(it, currency)?.takeIf { p -> p >= 0 } ?: -1L } }
    val valid = parsed.values.none { it == -1L }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.resource_prices_title, service.name)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.resource_prices_hint, Money.format(service.priceMinor, currency)), style = MaterialTheme.typography.bodySmall)
                Loading(loaded) { prices ->
                    if (!filled) {
                        prices.forEach { texts[it.resourceId] = Money.format(it.priceMinor, currency).replace("$", "").trim() }
                        filled = true
                    }
                    resources.forEach { resource ->
                        OutlinedTextField(
                            texts[resource.id].orEmpty(),
                            { texts[resource.id] = it },
                            label = { Text(resource.name) },
                            singleLine = true,
                            isError = parsed[resource.id] == -1L,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().testTag("resource_price_${resource.id}"),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val prices = parsed.mapNotNull { (id, price) -> price?.let { ResourcePrice(id, it) } }
                    scope.launch {
                        try {
                            panel.setResourcePrices(service.id, prices)
                            onDismiss()
                            snackbar.showSnackbar(context.getString(R.string.resource_prices_saved))
                        } catch (e: Exception) {
                            snackbar.showSnackbar(errorMessage(context, e))
                        }
                    }
                },
                enabled = valid && filled,
                modifier = Modifier.testTag("resource_prices_save"),
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** A service's extras: add one, or turn one off or on. */
@Composable
fun ExtrasDialog(panel: Panel, service: Service, currency: String, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    val loaded = rememberLoad(version) { panel.extras(service.id) }
    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf(if (service.isClass) "0" else "") }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val priceMinor = Money.parse(price, currency)?.takeIf { it >= 0 }
    val extraMinutes = minutes.ifBlank { "0" }.toIntOrNull()?.takeIf { it in 0..240 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.service_extras_title, service.name)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Loading(loaded) { extras ->
                    if (extras.isEmpty()) Text(stringResource(R.string.extras_empty), style = MaterialTheme.typography.bodySmall)
                    extras.forEach { extra ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val text = Money.format(extra.priceMinor, currency)
                            Text(
                                if (extra.minutes > 0) stringResource(R.string.extra_label_minutes, extra.name, text, extra.minutes)
                                else stringResource(R.string.extra_label, extra.name, text),
                                modifier = Modifier.weight(1f),
                            )
                            Switch(extra.active, { on ->
                                scope.launch {
                                    try {
                                        panel.setExtraActive(extra.id, on)
                                        version++
                                    } catch (e: Exception) {
                                        snackbar.showSnackbar(errorMessage(context, e))
                                    }
                                }
                            })
                        }
                    }
                }
                HorizontalDivider()
                Text(stringResource(R.string.extra_new), style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.extra_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("extra_name"))
                OutlinedTextField(
                    price,
                    { price = it },
                    label = { Text(stringResource(R.string.extra_price)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("extra_price"),
                )
                if (!service.isClass) {
                    OutlinedTextField(
                        minutes,
                        { minutes = it.filter(Char::isDigit).take(3) },
                        label = { Text(stringResource(R.string.extra_minutes)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().testTag("extra_minutes"),
                    )
                }
                OutlinedButton(
                    onClick = {
                        val p = priceMinor ?: return@OutlinedButton
                        val m = extraMinutes ?: return@OutlinedButton
                        scope.launch {
                            try {
                                panel.createExtra(service.id, name.trim(), p, m)
                                name = ""
                                price = ""
                                minutes = if (service.isClass) "0" else ""
                                version++
                            } catch (e: Exception) {
                                snackbar.showSnackbar(errorMessage(context, e))
                            }
                        }
                    },
                    enabled = name.isNotBlank() && priceMinor != null && extraMinutes != null,
                    modifier = Modifier.testTag("extra_add"),
                ) { Text(stringResource(R.string.extra_new)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun ruleText(rule: PriceRule, services: List<Service>): String {
    val days = rule.weekdays.map { stringResource(WEEKDAYS[it]) }.joinToString(" ")
    val sign = if (rule.percent > 0) "+${rule.percent} %" else "${rule.percent} %"
    val which = services.firstOrNull { it.id == rule.serviceId }?.name ?: stringResource(R.string.price_rule_all_services)
    return stringResource(R.string.price_rule_summary, rule.name, days, rule.starts.format(hourMinute), rule.ends.format(hourMinute), "$sign · $which")
}

/** Times with a different price: a percentage up or down by weekday and hours. */
@Composable
fun PriceRulesDialog(panel: Panel, services: List<Service>, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    val loaded = rememberLoad(version) { panel.priceRules() }
    var name by remember { mutableStateOf("") }
    var percent by remember { mutableStateOf("") }
    var from by remember { mutableStateOf("9:00") }
    var to by remember { mutableStateOf("12:00") }
    var serviceId by remember { mutableStateOf<Int?>(null) }
    val days = remember { mutableStateListOf(0, 1, 2, 3, 4) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val input = run {
        val starts = parseClock(from)
        val ends = parseClock(to)
        val value = percent.trim().toIntOrNull()
        if (starts == null || ends == null || value == null) null else PriceRuleInput(name.trim(), serviceId, days.sorted(), starts, ends, value)
    }?.takeIf { Pricing.validate(it) == null }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.price_rules)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Loading(loaded) { rules ->
                    if (rules.isEmpty()) Text(stringResource(R.string.price_rules_empty), style = MaterialTheme.typography.bodySmall)
                    rules.forEach { rule ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(ruleText(rule, services), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Switch(rule.active, { on ->
                                scope.launch {
                                    try {
                                        panel.setPriceRuleActive(rule.id, on)
                                        version++
                                    } catch (e: Exception) {
                                        snackbar.showSnackbar(errorMessage(context, e))
                                    }
                                }
                            })
                        }
                    }
                }
                HorizontalDivider()
                Text(stringResource(R.string.price_rule_new), style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.price_rule_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("rule_name"))
                OutlinedTextField(
                    percent,
                    { percent = it.filter { c -> c.isDigit() || c == '-' || c == '+' }.take(4) },
                    label = { Text(stringResource(R.string.price_rule_percent)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier.fillMaxWidth().testTag("rule_percent"),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WEEKDAYS.forEachIndexed { day, label ->
                        FilterChip(day in days, { if (day in days) days -= day else days += day }, label = { Text(stringResource(label)) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(from, { from = it }, label = { Text(stringResource(R.string.price_rule_from)) }, singleLine = true, modifier = Modifier.weight(1f).testTag("rule_from"))
                    OutlinedTextField(to, { to = it }, label = { Text(stringResource(R.string.price_rule_to)) }, singleLine = true, modifier = Modifier.weight(1f).testTag("rule_to"))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(serviceId == null, { serviceId = null }, label = { Text(stringResource(R.string.price_rule_all_services)) })
                    services.filter { it.active }.forEach { service ->
                        FilterChip(serviceId == service.id, { serviceId = service.id }, label = { Text(service.name) })
                    }
                }
                OutlinedButton(
                    onClick = {
                        val rule = input ?: return@OutlinedButton
                        scope.launch {
                            try {
                                panel.createPriceRule(rule)
                                name = ""
                                percent = ""
                                version++
                            } catch (e: Exception) {
                                snackbar.showSnackbar(errorMessage(context, e))
                            }
                        }
                    },
                    enabled = input != null,
                    modifier = Modifier.testTag("rule_add"),
                ) { Text(stringResource(R.string.price_rule_new)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}
