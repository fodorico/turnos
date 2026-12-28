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
import com.fodorico.turnos.domain.Automation
import com.fodorico.turnos.domain.Flows
import com.fodorico.turnos.domain.FormRequest
import com.fodorico.turnos.domain.IntakeForm
import com.fodorico.turnos.domain.MyBooking
import com.fodorico.turnos.domain.Question
import kotlinx.coroutines.launch

private fun triggerLabel(trigger: String): Int = when (trigger) {
    "booking.created" -> R.string.trigger_created
    "booking.completed" -> R.string.trigger_completed
    "first_visit" -> R.string.trigger_first_visit
    "booking.no_show" -> R.string.trigger_no_show
    else -> R.string.trigger_cancelled
}

/** When something happens to a booking: a message (simulated), a tag or points. */
@Composable
fun AutomationsDialog(panel: Panel, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf("booking.completed") }
    var serviceId by remember { mutableStateOf<Int?>(null) }
    var delay by remember { mutableStateOf("0") }
    var message by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf("") }
    var points by remember { mutableStateOf("0") }
    val loaded = rememberLoad(version) { panel.automations() to panel.services().filter { it.active } }
    ToolDialog(stringResource(R.string.automations_title), onDismiss, "automations") { run ->
        Text(stringResource(R.string.automations_note), style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Flows.TEMPLATES.forEachIndexed { i, tpl ->
                OutlinedButton(
                    onClick = { name = tpl.name; trigger = tpl.trigger; delay = tpl.delayHours.toString(); message = tpl.message; tag = tpl.addTag; points = "0" },
                    modifier = Modifier.testTag("automation_template_$i"),
                ) { Text(tpl.name) }
            }
        }
        OutlinedTextField(name, { name = it.take(80) }, label = { Text(stringResource(R.string.automation_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("automation_name"))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Flows.TRIGGERS.forEach { t ->
                FilterChip(trigger == t, { trigger = t }, label = { Text(stringResource(triggerLabel(t))) }, modifier = Modifier.testTag("automation_trigger_$t"))
            }
        }
        Loading(loaded) { (_, services) ->
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(serviceId == null, { serviceId = null }, label = { Text(stringResource(R.string.all_services)) })
                services.forEach { s -> FilterChip(serviceId == s.id, { serviceId = s.id }, label = { Text(s.name) }) }
            }
        }
        OutlinedTextField(
            delay,
            { delay = it.filter(Char::isDigit).take(3) },
            label = { Text(stringResource(R.string.automation_delay)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(message, { message = it.take(500) }, label = { Text(stringResource(R.string.automation_message)) }, modifier = Modifier.fillMaxWidth().testTag("automation_message"))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(tag, { tag = it.take(30) }, label = { Text(stringResource(R.string.automation_tag)) }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(
                points,
                { points = it.filter(Char::isDigit).take(5) },
                label = { Text(stringResource(R.string.automation_points)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
        }
        val draft = Automation(0, name.trim(), trigger, serviceId, delay.toIntOrNull() ?: 0, message.trim(), tag.trim(), points.toIntOrNull() ?: 0)
        Button(
            onClick = { run { panel.saveAutomation(draft); name = ""; message = ""; tag = ""; points = "0"; delay = "0"; version++ } },
            enabled = draft.name.isNotBlank() && draft.doesSomething && draft.delayHours <= 720,
            modifier = Modifier.fillMaxWidth().testTag("automation_create"),
        ) { Text(stringResource(R.string.automation_create)) }
        HorizontalDivider()
        Loading(loaded) { (rules, services) ->
            if (rules.isEmpty()) Text(stringResource(R.string.automations_empty), style = MaterialTheme.typography.bodySmall)
            rules.forEach { rule ->
                BorderCard(modifier = Modifier.testTag("automation_${rule.id}")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(rule.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Switch(rule.active, { on -> run { panel.saveAutomation(rule.copy(active = on)); version++ } })
                    }
                    val where = rule.serviceId?.let { id -> services.firstOrNull { it.id == id }?.name } ?: stringResource(R.string.all_services)
                    Text(
                        stringResource(R.string.automation_line, stringResource(triggerLabel(rule.trigger)), where, rule.delayHours),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (rule.message.isNotBlank()) Text(rule.message, style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.automation_runs, rule.runs), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("automation_runs_${rule.id}"))
                    TextButton(onClick = { run { panel.deleteAutomation(rule.id); version++ } }) { Text(stringResource(R.string.block_delete)) }
                }
            }
        }
    }
}

/** Consultation forms: make them, see who filled them and their answers. */
@Composable
fun IntakeFormsDialog(panel: Panel, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var intro by remember { mutableStateOf("") }
    val fields = remember { mutableStateListOf(Question("")) }
    var chosen by remember { mutableStateOf(setOf<Int>()) }
    var every by remember { mutableStateOf("0") }
    var askName by remember { mutableStateOf(false) }
    var showing by remember { mutableStateOf<Int?>(null) }
    val loaded = rememberLoad(version) { panel.intakeForms() to panel.services().filter { it.active } }
    ToolDialog(stringResource(R.string.forms_title), onDismiss, "intake_forms") { run ->
        Text(stringResource(R.string.forms_note), style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(name, { name = it.take(80) }, label = { Text(stringResource(R.string.form_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("form_name"))
        OutlinedTextField(intro, { intro = it.take(500) }, label = { Text(stringResource(R.string.form_intro)) }, modifier = Modifier.fillMaxWidth())
        fields.forEachIndexed { index, field ->
            OutlinedTextField(field.label, { fields[index] = field.copy(label = it.take(120)) }, label = { Text(stringResource(R.string.service_question, index + 1)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("form_field_$index"))
            QuestionKindEditor(field, 100 + index) { fields[index] = it.copy(newOnly = false) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(field.required, { fields[index] = field.copy(required = it) })
                Text(stringResource(R.string.service_question_required))
                if (fields.size > 1) TextButton(onClick = { fields.removeAt(index) }) { Text(stringResource(R.string.service_question_remove)) }
            }
        }
        if (fields.size < 30) TextButton(onClick = { fields += Question("") }, modifier = Modifier.testTag("form_field_add")) { Text(stringResource(R.string.service_question_add)) }
        Loading(loaded) { (_, services) ->
            Text(stringResource(R.string.form_services), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                services.forEach { s -> FilterChip(s.id in chosen, { chosen = if (s.id in chosen) chosen - s.id else chosen + s.id }, label = { Text(s.name) }) }
            }
        }
        OutlinedTextField(
            every,
            { every = it.filter(Char::isDigit).take(4) },
            label = { Text(stringResource(R.string.form_every)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(askName, { askName = it })
            Text(stringResource(R.string.form_ask_name))
        }
        val ready = fields.filter { it.label.isNotBlank() }
        Button(
            onClick = {
                run {
                    panel.saveIntakeForm(IntakeForm(0, name.trim(), intro.trim(), ready, chosen.sorted(), every.toIntOrNull() ?: 0, askName))
                    name = ""; intro = ""; fields.clear(); fields += Question(""); chosen = emptySet(); every = "0"; askName = false; version++
                }
            },
            enabled = name.isNotBlank() && ready.isNotEmpty() && ready.none { it.kind == "choice" && it.options.size < 2 },
            modifier = Modifier.fillMaxWidth().testTag("form_create"),
        ) { Text(stringResource(R.string.form_create)) }
        HorizontalDivider()
        Loading(loaded) { (forms, _) ->
            if (forms.isEmpty()) Text(stringResource(R.string.forms_empty), style = MaterialTheme.typography.bodySmall)
            forms.forEach { form ->
                BorderCard(modifier = Modifier.testTag("form_${form.id}")) {
                    Text(form.name, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.form_counts, form.filled, form.sent), style = MaterialTheme.typography.bodySmall)
                    Row {
                        TextButton(onClick = { showing = if (showing == form.id) null else form.id }, modifier = Modifier.testTag("form_answers_${form.id}")) {
                            Text(stringResource(R.string.form_see_answers))
                        }
                        TextButton(onClick = { run { panel.deleteIntakeForm(form.id); version++ } }) { Text(stringResource(R.string.block_delete)) }
                    }
                    if (showing == form.id) {
                        Loading(rememberLoad(form.id, version) { panel.formRequests(formId = form.id) }) { rows ->
                            if (rows.isEmpty()) Text(stringResource(R.string.form_nobody), style = MaterialTheme.typography.bodySmall)
                            rows.forEach { FormAnswers(it) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FormAnswers(request: FormRequest) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.testTag("form_request_${request.id}")) {
        Text(
            request.customerName + " · " + stringResource(if (request.doneAt != null) R.string.form_done else R.string.form_pending),
            style = MaterialTheme.typography.labelLarge,
        )
        request.answers.forEach { Text("${it.question}: ${it.answer.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall) }
        if (request.signedName.isNotBlank()) Text(stringResource(R.string.form_signed, request.signedName), style = MaterialTheme.typography.bodySmall)
    }
}

/** On the customer card: their forms with answers, and sending one now. */
@Composable
fun CustomerFormsCard(panel: Panel, customerId: Int) {
    var version by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val loaded = rememberLoad(customerId, version) { panel.formRequests(customerId = customerId) to panel.intakeForms().filter { it.active } }
    Loading(loaded) { (rows, forms) ->
        if (rows.isEmpty() && forms.isEmpty()) return@Loading
        Column(Modifier.testTag("customer_forms"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.forms_title), style = MaterialTheme.typography.titleSmall)
            rows.forEach { FormAnswers(it) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                forms.forEach { form ->
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                try {
                                    panel.sendIntakeForm(form.id, customerId)
                                    snackbar.showSnackbar(context.getString(R.string.form_sent))
                                    version++
                                } catch (e: Exception) {
                                    snackbar.showSnackbar(errorMessage(context, e))
                                }
                            }
                        },
                        modifier = Modifier.testTag("form_send_${form.id}"),
                    ) { Text(stringResource(R.string.form_send, form.name)) }
                }
            }
        }
    }
}

/** On the customer's booking: the forms to fill before coming, opened on the web. */
@Composable
fun PendingFormsNote(deps: AppDeps, booking: MyBooking) {
    if (booking.pendingForms.isEmpty() || !booking.status.active) return
    Column(Modifier.testTag("my_pending_forms"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.my_forms_title), fontWeight = FontWeight.Bold)
        val base = deps.serverUrl?.takeIf { !deps.demo }?.trimEnd('/')
        booking.pendingForms.forEach { form ->
            if (base != null) {
                OutlinedButton(onClick = { deps.onOpenUrl(base + form.url) }) { Text(form.name) }
            } else {
                Text(form.name, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** "Help me choose" on the booking page: a few questions that narrow the services shown. */
@Composable
fun FinderCard(steps: List<com.fodorico.turnos.domain.FinderStep>, serviceNames: Map<Int, String>, onPick: (List<Int>?) -> Unit) {
    if (steps.isEmpty()) return
    var step by remember(steps) { mutableStateOf(-1) }
    var ids by remember(steps) { mutableStateOf<List<Int>?>(null) }
    BorderCard(modifier = Modifier.testTag("finder")) {
        when {
            step < 0 -> OutlinedButton(onClick = { step = 0; ids = null }, modifier = Modifier.testTag("finder_start")) { Text(stringResource(R.string.finder_start)) }
            step >= steps.size -> {
                Text(stringResource(R.string.finder_result, ids.orEmpty().mapNotNull { serviceNames[it] }.joinToString(", ")), modifier = Modifier.testTag("finder_result"))
                TextButton(onClick = { step = -1; ids = null; onPick(null) }) { Text(stringResource(R.string.finder_all)) }
            }
            else -> {
                val current = steps[step]
                Text(stringResource(R.string.finder_progress, step + 1, steps.size), style = MaterialTheme.typography.bodySmall)
                Text(current.question, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    current.answers.forEachIndexed { i, answer ->
                        OutlinedButton(
                            onClick = {
                                ids = com.fodorico.turnos.domain.Finder.narrow(ids, answer)
                                step += 1
                                if (step >= steps.size) onPick(ids)
                            },
                            modifier = Modifier.testTag("finder_answer_$i"),
                        ) { Text(answer.label) }
                    }
                }
                TextButton(onClick = { step = -1; ids = null; onPick(null) }) { Text(stringResource(R.string.finder_cancel)) }
            }
        }
    }
}

/** The business edits its "help me choose" guide. */
@Composable
fun FinderDialog(panel: Panel, onDismiss: () -> Unit) {
    val steps = remember { mutableStateListOf<com.fodorico.turnos.domain.FinderStep>() }
    var loadedOnce by remember { mutableStateOf(false) }
    val loaded = rememberLoad(Unit) { panel.finder() to panel.services().filter { it.active && it.online } }
    ToolDialog(stringResource(R.string.finder_title), onDismiss, "finder_dialog") { run ->
        Text(stringResource(R.string.finder_note), style = MaterialTheme.typography.bodySmall)
        Loading(loaded) { (saved, services) ->
            if (!loadedOnce) {
                steps.clear(); steps.addAll(saved); loadedOnce = true
            }
            steps.forEachIndexed { si, step ->
                BorderCard(modifier = Modifier.testTag("finder_step_$si")) {
                    OutlinedTextField(step.question, { steps[si] = step.copy(question = it.take(120)) }, label = { Text(stringResource(R.string.finder_question)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("finder_question_$si"))
                    step.answers.forEachIndexed { ai, answer ->
                        OutlinedTextField(
                            answer.label,
                            { v -> steps[si] = step.copy(answers = step.answers.toMutableList().also { it[ai] = answer.copy(label = v.take(60)) }) },
                            label = { Text(stringResource(R.string.finder_answer, ai + 1)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("finder_answer_${si}_$ai"),
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            services.forEach { s ->
                                FilterChip(
                                    s.id in answer.serviceIds,
                                    {
                                        val ids = if (s.id in answer.serviceIds) answer.serviceIds - s.id else answer.serviceIds + s.id
                                        steps[si] = step.copy(answers = step.answers.toMutableList().also { it[ai] = answer.copy(serviceIds = ids) })
                                    },
                                    label = { Text(s.name) },
                                )
                            }
                        }
                    }
                    Row {
                        if (step.answers.size < 6) {
                            TextButton(onClick = { steps[si] = step.copy(answers = step.answers + com.fodorico.turnos.domain.FinderAnswer("", emptyList())) }) { Text(stringResource(R.string.finder_add_answer)) }
                        }
                        TextButton(onClick = { steps.removeAt(si) }) { Text(stringResource(R.string.finder_remove)) }
                    }
                }
            }
            if (steps.size < 5) {
                TextButton(
                    onClick = { steps += com.fodorico.turnos.domain.FinderStep("", listOf(com.fodorico.turnos.domain.FinderAnswer("", emptyList()), com.fodorico.turnos.domain.FinderAnswer("", emptyList()))) },
                    modifier = Modifier.testTag("finder_add"),
                ) { Text(stringResource(R.string.finder_add)) }
            }
            Button(
                onClick = { run { val kept = panel.saveFinder(steps.toList()); steps.clear(); steps.addAll(kept) } },
                enabled = com.fodorico.turnos.domain.Finder.problem(steps.toList()) == null,
                modifier = Modifier.fillMaxWidth().testTag("finder_save"),
            ) { Text(stringResource(R.string.finder_save)) }
        }
    }
}

/** On the customer's booking: the before and after pictures, opened on the web. */
@Composable
fun VisitPhotosNote(deps: AppDeps, token: String, booking: MyBooking) {
    if (booking.visitPhotos.isEmpty()) return
    val base = deps.serverUrl?.takeIf { !deps.demo }?.trimEnd('/')
    Column(Modifier.testTag("my_visit_photos"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.visit_photos_title), fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            booking.visitPhotos.forEach { photo ->
                val label = stringResource(if (photo.kind == "before") R.string.photo_before else R.string.photo_after)
                if (base != null) {
                    OutlinedButton(onClick = { deps.onOpenUrl("$base/api/public/bookings/$token/photos/${photo.id}") }) { Text(label) }
                } else {
                    Text(label, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** Services: a new one made of several, one after the other, with a discount. */
@Composable
fun ComboTools(panel: Panel, run: (suspend () -> Unit) -> Unit, onMade: () -> Unit) {
    var chosen by remember { mutableStateOf(listOf<Int>()) }
    var name by remember { mutableStateOf("") }
    var discount by remember { mutableStateOf("10") }
    var version by remember { mutableIntStateOf(0) }
    Text(stringResource(R.string.combo_title), style = MaterialTheme.typography.titleSmall)
    Text(stringResource(R.string.combo_note), style = MaterialTheme.typography.bodySmall)
    Loading(rememberLoad(version) { panel.services().filter { it.active } }) { services ->
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            services.forEach { s ->
                FilterChip(s.id in chosen, { chosen = if (s.id in chosen) chosen - s.id else chosen + s.id }, label = { Text(s.name) }, modifier = Modifier.testTag("combo_pick_${s.id}"))
            }
        }
        val parts = chosen.mapNotNull { id -> services.firstOrNull { it.id == id } }
        val off = discount.toIntOrNull()?.takeIf { it in 0..50 }
        if (parts.size >= 2 && off != null) {
            val price = com.fodorico.turnos.domain.Combos.price(parts.map { it.priceMinor }, off)
            Text(
                stringResource(R.string.combo_preview, parts.sumOf { it.durationMinutes }, com.fodorico.turnos.domain.Money.format(price, "ARS")),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("combo_preview"),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(name, { name = it.take(80) }, label = { Text(stringResource(R.string.combo_name)) }, singleLine = true, modifier = Modifier.weight(2f))
            OutlinedTextField(
                discount,
                { discount = it.filter(Char::isDigit).take(2) },
                label = { Text(stringResource(R.string.combo_discount)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
        }
        Button(
            onClick = { run { panel.makeCombo(name.trim(), chosen, off ?: 0); chosen = emptyList(); name = ""; version++; onMade() } },
            enabled = parts.size in 2..5 && off != null,
            modifier = Modifier.fillMaxWidth().testTag("combo_create"),
        ) { Text(stringResource(R.string.combo_create)) }
    }
}


/** Running late today: customers see it on their booking and can be told now (simulated). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DelayDialog(panel: Panel, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf<Int?>(null) }
    var tell by remember { mutableStateOf(false) }
    var told by remember { mutableStateOf<Int?>(null) }
    val loaded = rememberLoad(version) { panel.delayToday() }
    ToolDialog(stringResource(R.string.delay_title), onDismiss, "delay") { run ->
        Text(stringResource(R.string.delay_note), style = MaterialTheme.typography.bodySmall)
        Loading(loaded) { now ->
            val chosen = picked ?: now
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0, 10, 15, 20, 30, 45, 60, 90).forEach { m ->
                    FilterChip(
                        chosen == m,
                        { picked = m },
                        label = { Text(if (m == 0) stringResource(R.string.delay_on_time) else stringResource(R.string.delay_minutes, m)) },
                        modifier = Modifier.testTag("delay_$m"),
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(tell, { tell = it }, modifier = Modifier.testTag("delay_tell"))
                Text(stringResource(R.string.delay_tell))
            }
            Button(
                onClick = { run { told = panel.setDelayToday(chosen, tell); tell = false; picked = null; version++ } },
                modifier = Modifier.fillMaxWidth().testTag("delay_save"),
            ) { Text(stringResource(R.string.save)) }
            told?.let { Text(stringResource(R.string.delay_told, it), style = MaterialTheme.typography.bodySmall) }
        }
    }
}


/** Argentine holidays as closed days: the fixed ones ticked, the movable ones to confirm. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HolidaysDialog(panel: Panel, zone: java.time.ZoneId, onDismiss: () -> Unit) {
    val today = remember { java.time.LocalDate.now(zone) }
    var year by remember { mutableIntStateOf(today.year) }
    val picked = remember { mutableStateListOf<java.time.LocalDate>() }
    var done by remember { mutableIntStateOf(-1) }
    val days = remember(year) { com.fodorico.turnos.domain.Holidays.argentina(year).filter { !it.day.isBefore(today) } }
    androidx.compose.runtime.LaunchedEffect(year) { picked.clear(); picked.addAll(days.filter { !it.movable }.map { it.day }) }
    ToolDialog(stringResource(R.string.holidays_title), onDismiss, "holidays") { run ->
        Text(stringResource(R.string.holidays_note), style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(today.year, today.year + 1).forEach { y -> FilterChip(year == y, { year = y }, label = { Text(y.toString()) }, modifier = Modifier.testTag("holidays_$y")) }
        }
        val format = java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", appLocale())
        days.forEach { h ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(h.day in picked, { on -> if (on) picked.add(h.day) else picked.remove(h.day) }, modifier = Modifier.testTag("holiday_${h.day}"))
                Text(
                    format.format(h.day) + " · " + h.name + if (h.movable) " (" + stringResource(R.string.holiday_movable) + ")" else "",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        Button(
            onClick = {
                run {
                    val chosen = days.filter { it.day in picked }
                    chosen.forEach { h -> panel.addClosure(h.day.atStartOfDay(zone).toInstant(), h.day.plusDays(1).atStartOfDay(zone).toInstant(), h.name) }
                    done = chosen.size
                }
            },
            enabled = picked.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().testTag("holidays_save"),
        ) { Text(stringResource(R.string.holidays_save)) }
        if (done >= 0) Text(stringResource(R.string.holidays_done, done), style = MaterialTheme.typography.bodySmall)
    }
}


/** On today's agenda: the delay customers see, one tap to change it. */
@Composable
fun DelayChip(panel: Panel) {
    var version by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    val loaded = rememberLoad(version) { runCatching { panel.delayToday() }.getOrDefault(0) }
    val minutes = (loaded.state as? Load.Ready)?.value ?: 0
    FilterChip(
        minutes > 0,
        { editing = true },
        label = { Text(if (minutes > 0) stringResource(R.string.delay_chip, minutes) else stringResource(R.string.delay_chip_none)) },
        modifier = Modifier.testTag("agenda_delay"),
    )
    if (editing) DelayDialog(panel, onDismiss = { editing = false; version++ })
}
