package com.fodorico.turnos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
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
import com.fodorico.turnos.domain.DepositKind
import com.fodorico.turnos.domain.Money
import com.fodorico.turnos.domain.ServiceInput
import com.fodorico.turnos.domain.ServiceTemplates
import com.fodorico.turnos.domain.SetupSteps
import kotlinx.coroutines.launch

/** Simple mode: fewer options on screen and quicker ways to load the business. */
val LocalSimpleMode = staticCompositionLocalOf { false }

/** The switch for simple mode, with what it does. */
@Composable
fun SimpleModeCard(deps: AppDeps) {
    val on = LocalSimpleMode.current
    BorderCard(modifier = Modifier.fillMaxWidth().testTag("simple_card")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.simple_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(if (on) R.string.simple_on_hint else R.string.simple_off_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(on, { deps.onSimpleModeChange(it) }, modifier = Modifier.testTag("simple_switch"))
        }
    }
}

/** In simple mode, what a new business still has to do, each step one tap away. */
@Composable
fun SetupCard(panel: Panel, business: Business, version: Int, onServices: () -> Unit, onHours: () -> Unit, onBusiness: () -> Unit) {
    val loaded = rememberLoad("setup", version) { SetupSteps.of(panel.services(), panel.resources(), business.onlinePaused) }
    val steps = (loaded.state as? Load.Ready)?.value ?: return
    if (steps.done) return
    BorderCard(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp).testTag("setup_card")) {
        Text(stringResource(R.string.setup_title, steps.count, 3), style = MaterialTheme.typography.titleMedium)
        SetupRow(steps.hasServices, R.string.setup_services, "setup_services", onServices)
        SetupRow(steps.hoursReady, R.string.setup_hours, "setup_hours", onHours)
        SetupRow(steps.online, R.string.setup_online, "setup_online", onBusiness)
    }
}

@Composable
private fun SetupRow(done: Boolean, label: Int, tag: String, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (done) Icons.Filled.CheckCircle else Icons.Filled.Info,
            contentDescription = null,
            tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(20.dp),
        )
        androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
        Text(stringResource(label), modifier = Modifier.weight(1f))
        if (!done) TextButton(onClick = onClick, modifier = Modifier.testTag(tag)) { Text(stringResource(R.string.setup_do)) }
    }
}

/** Usual services of a kind of business: tick the ones offered, write their prices, add them all. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ServiceTemplatesDialog(panel: Panel, business: Business, onDismiss: () -> Unit, onSaved: () -> Unit) {
    var kind by remember { mutableStateOf(ServiceTemplates.KINDS.first().first) }
    val templates = ServiceTemplates.of(kind)
    val picked = remember(kind) { mutableStateListOf(*Array(templates.size) { true }) }
    val prices = remember(kind) { mutableStateListOf(*Array(templates.size) { "" }) }
    var sending by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val chosen = templates.indices.filter { picked[it] }
    val valid = chosen.isNotEmpty() && chosen.all { Money.parse(prices[it], business.currency) != null }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.templates_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.templates_hint), style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ServiceTemplates.KINDS.forEach { (key, _) ->
                        FilterChip(kind == key, { kind = key }, label = { Text(stringResource(kindLabel(key))) }, modifier = Modifier.testTag("template_kind_$key"))
                    }
                }
                templates.forEachIndexed { index, template ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(picked[index], { picked[index] = it }, modifier = Modifier.testTag("template_pick_$index"))
                        Column(Modifier.weight(1f)) {
                            Text(template.name)
                            Text(stringResource(R.string.minutes, template.minutes), style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedTextField(
                            prices[index],
                            { prices[index] = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(12) },
                            label = { Text(stringResource(R.string.service_price)) },
                            prefix = { Text("$ ") },
                            singleLine = true,
                            enabled = picked[index],
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.width(130.dp).testTag("template_price_$index"),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    sending = true
                    scope.launch {
                        try {
                            val resourceIds = panel.resources().filter { it.active }.map { it.id }
                            chosen.forEach { index ->
                                val template = templates[index]
                                panel.createService(
                                    ServiceInput(
                                        name = template.name,
                                        description = "",
                                        durationMinutes = template.minutes,
                                        priceMinor = Money.parse(prices[index], business.currency) ?: 0,
                                        depositKind = DepositKind.NONE,
                                        depositValue = 0,
                                        resourceIds = resourceIds,
                                        capacity = template.capacity,
                                    ),
                                )
                            }
                            snackbar.showSnackbar(context.getString(R.string.templates_done, chosen.size))
                            onSaved()
                        } catch (e: Exception) {
                            snackbar.showSnackbar(errorMessage(context, e))
                        } finally {
                            sending = false
                        }
                    }
                },
                enabled = valid && !sending,
                modifier = Modifier.testTag("templates_save"),
            ) { Text(stringResource(R.string.templates_save, chosen.size)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun kindLabel(key: String): Int = when (key) {
    "hair" -> R.string.kind_hair
    "health" -> R.string.kind_health
    "beauty" -> R.string.kind_beauty
    "sports" -> R.string.kind_sports
    "classes" -> R.string.kind_classes
    else -> R.string.kind_rooms
}

/** The label of a weekly hours preset. */
fun presetLabel(key: String): Int = when (key) {
    "weekdays_9_18" -> R.string.preset_weekdays_9_18
    "weekdays_split" -> R.string.preset_weekdays_split
    "mon_sat_split" -> R.string.preset_mon_sat_split
    "tue_sat_10_20" -> R.string.preset_tue_sat_10_20
    else -> R.string.preset_every_day_10_22
}
