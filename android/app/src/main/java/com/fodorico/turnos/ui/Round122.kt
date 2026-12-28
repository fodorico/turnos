@file:OptIn(ExperimentalLayoutApi::class)

package com.fodorico.turnos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fodorico.turnos.R
import com.fodorico.turnos.data.Panel
import com.fodorico.turnos.domain.Business
import com.fodorico.turnos.domain.LocationInput
import com.fodorico.turnos.domain.Money
import com.fodorico.turnos.domain.MyBooking
import com.fodorico.turnos.domain.Points
import com.fodorico.turnos.domain.PublicBusiness
import com.fodorico.turnos.domain.Question
import kotlinx.coroutines.launch

private fun pointReason(reason: String): Int = when (reason) {
    "visit" -> R.string.points_reason_visit
    "online" -> R.string.points_reason_online
    "birthday" -> R.string.points_reason_birthday
    "referral" -> R.string.points_reason_referral
    "redeem" -> R.string.points_reason_redeem
    "expire" -> R.string.points_reason_expire
    "undo" -> R.string.points_reason_undo
    else -> R.string.points_reason_adjust
}

/** One question of the service, answered the way its kind asks. */
@Composable
fun QuestionInput(question: Question, value: String, index: Int, onChange: (String) -> Unit) {
    val label = if (question.mustAnswer) stringResource(R.string.required_mark, question.label) else question.label
    when (question.kind) {
        "yes_no", "choice" -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            val choices = if (question.kind == "yes_no") listOf("Sí", "No") else question.options
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("book_answer_$index")) {
                choices.forEach { choice ->
                    FilterChip(value == choice, { onChange(if (value == choice) "" else choice) }, label = { Text(choice) }, modifier = Modifier.testTag("book_answer_${index}_$choice"))
                }
            }
        }
        else -> OutlinedTextField(
            value,
            { onChange(if (question.kind == "number") it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(12) else it.take(500)) },
            label = { Text(label) },
            isError = !question.accepts(value),
            keyboardOptions = if (question.kind == "number") KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
            modifier = Modifier.fillMaxWidth().testTag("book_answer_$index"),
        )
    }
    if (question.help.isNotBlank()) Text(question.help, style = MaterialTheme.typography.bodySmall)
}

/** What kind of answer a question takes, for the service editor. */
@Composable
fun QuestionKindEditor(question: Question, index: Int, onChange: (Question) -> Unit) {
    val kinds = listOf(
        "text" to R.string.question_kind_text,
        "yes_no" to R.string.question_kind_yes_no,
        "choice" to R.string.question_kind_choice,
        "number" to R.string.question_kind_number,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        kinds.forEach { (kind, label) ->
            FilterChip(question.kind == kind, { onChange(question.copy(kind = kind)) }, label = { Text(stringResource(label)) }, modifier = Modifier.testTag("question_${index}_kind_$kind"))
        }
    }
    if (question.kind == "choice") {
        var typed by remember(index) { mutableStateOf(question.options.joinToString(", ")) }
        OutlinedTextField(
            typed,
            { text ->
                typed = text.take(400)
                onChange(question.copy(options = typed.split(',').map { it.trim().take(60) }.filter { it.isNotEmpty() }.distinct().take(12)))
            },
            label = { Text(stringResource(R.string.question_options)) },
            isError = question.options.size < 2,
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("question_${index}_options"),
        )
    }
    OutlinedTextField(
        question.help,
        { onChange(question.copy(help = it.take(200))) },
        label = { Text(stringResource(R.string.question_help)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("question_${index}_help"),
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(question.newOnly, { onChange(question.copy(newOnly = it)) }, modifier = Modifier.testTag("question_${index}_new_only"))
        Text(stringResource(R.string.question_new_only))
    }
}

/** The customer's points on their card: how many, what they're worth, their history and the buttons. */
@Composable
fun CustomerPointsCard(panel: Panel, business: Business, customerId: Int, onChanged: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    var change by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val loaded = rememberLoad(customerId, version) { panel.customerPoints(customerId) }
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
    Loading(loaded) { info ->
        Column(Modifier.testTag("customer_points"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.points_title), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.points_have, info.points, Money.format(info.valueMinor, business.currency)),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("customer_points_count"),
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    change,
                    { change = it.filter { c -> c.isDigit() || c == '-' }.take(8) },
                    label = { Text(stringResource(R.string.points_change)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag("points_change"),
                )
                OutlinedTextField(note, { note = it.take(200) }, label = { Text(stringResource(R.string.points_note)) }, singleLine = true, modifier = Modifier.weight(1f))
            }
            val amount = change.toIntOrNull()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { run { panel.adjustPoints(customerId, amount!!, note.trim()); change = ""; note = "" } },
                    enabled = amount != null && amount != 0,
                    modifier = Modifier.testTag("points_adjust"),
                ) { Text(stringResource(R.string.points_adjust)) }
                if (info.canRedeem) {
                    Button(onClick = { run { panel.redeemPoints(customerId, null) } }, modifier = Modifier.testTag("points_redeem")) {
                        Text(stringResource(R.string.points_redeem_all))
                    }
                }
            }
            info.entries.take(8).forEach { entry ->
                Text(
                    stringResource(R.string.points_entry, if (entry.change > 0) "+${entry.change}" else "${entry.change}", stringResource(pointReason(entry.reason))) +
                        entry.note.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

/** The business's branches, and where each of the team works. */
@Composable
fun LocationsDialog(panel: Panel, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val loaded = rememberLoad(version) { panel.locations() to panel.resources().filter { it.active } }
    ToolDialog(stringResource(R.string.locations_title), onDismiss, "locations") { run ->
        Text(stringResource(R.string.locations_note), style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(name, { name = it.take(80) }, label = { Text(stringResource(R.string.location_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("location_name"))
        OutlinedTextField(address, { address = it.take(200) }, label = { Text(stringResource(R.string.location_address)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("location_address"))
        OutlinedTextField(note, { note = it.take(200) }, label = { Text(stringResource(R.string.location_how)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = { run { panel.createLocation(LocationInput(name.trim(), address.trim(), note = note.trim())); name = ""; address = ""; note = ""; version++ } },
            enabled = name.isNotBlank(),
            modifier = Modifier.fillMaxWidth().testTag("location_create"),
        ) { Text(stringResource(R.string.location_create)) }
        HorizontalDivider()
        Loading(loaded) { (places, team) ->
            if (places.isEmpty()) Text(stringResource(R.string.locations_empty), style = MaterialTheme.typography.bodySmall)
            places.forEach { place ->
                BorderCard(modifier = Modifier.testTag("location_${place.id}")) {
                    Text(place.name, fontWeight = FontWeight.Bold)
                    if (place.address.isNotBlank()) Text(place.address, style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.location_team, place.resources), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { run { panel.deleteLocation(place.id); version++ } }, modifier = Modifier.testTag("location_delete_${place.id}")) {
                        Text(stringResource(R.string.block_delete))
                    }
                }
            }
            if (places.isNotEmpty() && team.isNotEmpty()) {
                Text(stringResource(R.string.locations_who), style = MaterialTheme.typography.titleSmall)
                team.forEach { resource ->
                    Text(resource.name, style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(resource.locationId == null, { run { panel.setResourceLocation(resource.id, null); version++ } }, label = { Text(stringResource(R.string.location_none)) })
                        places.forEach { place ->
                            FilterChip(
                                resource.locationId == place.id,
                                { run { panel.setResourceLocation(resource.id, place.id); version++ } },
                                label = { Text(place.name) },
                                modifier = Modifier.testTag("resource_${resource.id}_at_${place.id}"),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Keys for other programs, webhooks (simulated) and the code to put the page on a website. */
@Composable
fun IntegrationsDialog(deps: AppDeps, panel: Panel, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    var keyName by remember { mutableStateOf("") }
    var shown by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var events by remember { mutableStateOf(setOf("booking.created", "booking.cancelled")) }
    val loaded = rememberLoad(version) { Triple(panel.apiKeys(), panel.webhooks(), panel.embedCode()) }
    ToolDialog(stringResource(R.string.integrations_title), onDismiss, "integrations") { run ->
        Loading(loaded) { (keys, hooks, embed) ->
            Text(stringResource(R.string.embed_title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.embed_note), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { deps.onShare(embed.iframe) }, modifier = Modifier.testTag("embed_share")) { Text(stringResource(R.string.embed_share_iframe)) }
                OutlinedButton(onClick = { deps.onShare(embed.button) }) { Text(stringResource(R.string.embed_share_button)) }
            }
            HorizontalDivider()
            Text(stringResource(R.string.api_keys_title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.api_keys_note), style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(keyName, { keyName = it.take(80) }, label = { Text(stringResource(R.string.api_key_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("api_key_name"))
            Button(
                onClick = { run { shown = panel.createApiKey(keyName.trim()).key; keyName = ""; version++ } },
                enabled = keyName.isNotBlank(),
                modifier = Modifier.fillMaxWidth().testTag("api_key_create"),
            ) { Text(stringResource(R.string.api_key_create)) }
            if (shown.isNotBlank()) {
                Text(stringResource(R.string.api_key_shown_once), style = MaterialTheme.typography.bodySmall)
                Text(shown, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("api_key_shown"))
                TextButton(onClick = { deps.onShare(shown) }) { Text(stringResource(R.string.share)) }
            }
            keys.forEach { key ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("api_key_${key.id}")) {
                    Text("${key.name} · ${key.prefix}…", modifier = Modifier.weight(1f))
                    if (key.revokedAt == null) {
                        TextButton(onClick = { run { panel.revokeApiKey(key.id); version++ } }, modifier = Modifier.testTag("api_key_revoke_${key.id}")) {
                            Text(stringResource(R.string.api_key_revoke))
                        }
                    } else {
                        Tag(stringResource(R.string.api_key_revoked), Tone.DANGER)
                    }
                }
            }
            HorizontalDivider()
            Text(stringResource(R.string.webhooks_title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.webhooks_note), style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(url, { url = it.trim().take(300) }, label = { Text(stringResource(R.string.webhook_url)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("webhook_url"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Points.WEBHOOK_EVENTS.forEach { event ->
                    FilterChip(event in events, { events = if (event in events) events - event else events + event }, label = { Text(event) })
                }
            }
            Button(
                onClick = { run { panel.createWebhook(url, events.toList()); url = ""; version++ } },
                enabled = url.startsWith("https://") && events.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().testTag("webhook_create"),
            ) { Text(stringResource(R.string.webhook_create)) }
            hooks.forEach { hook ->
                BorderCard(modifier = Modifier.testTag("webhook_${hook.id}")) {
                    Text(hook.url, fontWeight = FontWeight.Bold)
                    Text(hook.events.joinToString(", "), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.webhook_deliveries, hook.deliveries), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("webhook_count_${hook.id}"))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(hook.active, { on -> run { panel.setWebhookActive(hook, on); version++ } })
                        TextButton(onClick = { run { panel.testWebhook(hook.id); version++ } }, modifier = Modifier.testTag("webhook_test_${hook.id}")) {
                            Text(stringResource(R.string.webhook_test))
                        }
                        TextButton(onClick = { run { panel.deleteWebhook(hook.id); version++ } }) { Text(stringResource(R.string.block_delete)) }
                    }
                }
            }
        }
    }
}

/** Points, who brings friends and what customers answer. */
@Composable
fun GrowthReportsPage(panel: Panel, business: Business) {
    val cur = business.currency
    Loading(rememberLoad(business.id) { Triple(panel.pointsReport(), panel.referrers(), panel.answersReport()) }) { (points, referrers, answers) ->
        Column(Modifier.testTag("growth_reports"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.points_report_title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.points_report_outstanding, points.outstanding, Money.format(points.outstandingMinor, cur)), fontWeight = FontWeight.Bold, modifier = Modifier.testTag("points_outstanding"))
            Text(stringResource(R.string.points_report_moves, points.earned, points.redeemed, points.expired), style = MaterialTheme.typography.bodySmall)
            points.top.forEach { Text("${it.name}: ${it.points}", style = MaterialTheme.typography.bodySmall) }
            HorizontalDivider()
            Text(stringResource(R.string.referrers_title), style = MaterialTheme.typography.titleSmall)
            if (referrers.isEmpty()) Text(stringResource(R.string.referrers_empty), style = MaterialTheme.typography.bodySmall)
            referrers.forEach {
                Text(stringResource(R.string.referrer_line, it.name, it.friends, it.firstVisits, Money.format(it.rewardsMinor, cur)), style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider()
            Text(stringResource(R.string.answers_report_title), style = MaterialTheme.typography.titleSmall)
            if (answers.isEmpty()) Text(stringResource(R.string.answers_report_empty), style = MaterialTheme.typography.bodySmall)
            answers.groupBy { it.serviceName to it.question }.forEach { (key, rows) ->
                Text("${key.first} · ${key.second}", style = MaterialTheme.typography.labelLarge)
                rows.take(6).forEach { Text("${it.answer}: ${it.count}", style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

/** On the customer's booking: the branch it's at and their points, with the button to use them. */
@Composable
fun MyBookingGrowth(deps: AppDeps, token: String, booking: MyBooking, onDone: () -> Unit) {
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    if (booking.locationName.isNotBlank()) {
        Text(stringResource(R.string.my_location, booking.locationName), fontWeight = FontWeight.Bold, modifier = Modifier.testTag("my_location"))
        if (booking.locationAddress.isNotBlank()) Text(booking.locationAddress, style = MaterialTheme.typography.bodySmall)
        if (booking.locationNote.isNotBlank()) Text(booking.locationNote, style = MaterialTheme.typography.bodySmall)
    }
    if (booking.points > 0) {
        Text(
            stringResource(R.string.my_points, booking.points, Money.format(Points.worth(booking.points, booking.pointValueMinor), booking.currency)),
            modifier = Modifier.testTag("my_points"),
        )
    }
    if (booking.canRedeemPoints) {
        OutlinedButton(
            onClick = {
                scope.launch {
                    try {
                        deps.booker.redeemMyPoints(token)
                        onDone()
                    } catch (e: Exception) {
                        snackbar.showSnackbar(errorMessage(context, e))
                    }
                }
            },
            modifier = Modifier.testTag("my_points_redeem"),
        ) { Text(stringResource(R.string.my_points_redeem)) }
    }
    if (booking.creditMinorLeft > 0) {
        Text(stringResource(R.string.my_credit_left, Money.format(booking.creditMinorLeft, booking.currency)), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("my_credit_left"))
    }
}

/** The business's branches on its page, when it has more than one. */
@Composable
fun BranchesNote(business: PublicBusiness) {
    if (business.locations.size < 2) return
    Column(Modifier.testTag("branches"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(R.string.branches_title), style = MaterialTheme.typography.titleSmall)
        business.locations.forEach { place ->
            Text(place.name + place.address.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty(), style = MaterialTheme.typography.bodySmall)
        }
    }
    if (business.pointsPerThousand > 0) {
        Text(stringResource(R.string.branches_points, business.pointsPerThousand), style = MaterialTheme.typography.bodySmall)
    }
}
