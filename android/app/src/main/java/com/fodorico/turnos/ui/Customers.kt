package com.fodorico.turnos.ui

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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fodorico.turnos.R
import com.fodorico.turnos.data.Panel
import com.fodorico.turnos.domain.Business
import com.fodorico.turnos.domain.CustomerCard
import com.fodorico.turnos.domain.CustomerUpdate
import com.fodorico.turnos.domain.MessageStatus
import com.fodorico.turnos.domain.Money
import com.fodorico.turnos.domain.Tags
import kotlinx.coroutines.launch

/** Everyone who booked, with what the business knows of them. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomersTab(deps: AppDeps, panel: Panel, business: Business) {
    var search by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf<String?>(null) }
    var inactive by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) }
    val list = rememberLoad(search, tag, inactive, version) { panel.customers(search, tag, if (inactive) 60 else null) }
    // The tags to filter by come from the whole list, so a filter doesn't hide the others.
    val all = rememberLoad(version) { panel.customers() }
    var open by remember { mutableStateOf<Int?>(null) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            search,
            { search = it },
            placeholder = { Text(stringResource(R.string.customers_search)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().testTag("customers_search"),
        )
        val tags = (all.state as? Load.Ready)?.value?.flatMap { it.tags }?.distinct()?.sorted().orEmpty()
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (tags.isNotEmpty()) {
                FilterChip(tag == null, { tag = null }, label = { Text(stringResource(R.string.customers_all)) })
                tags.forEach { item -> FilterChip(tag == item, { tag = item }, label = { Text(item) }) }
            }
            FilterChip(inactive, { inactive = !inactive }, label = { Text(stringResource(R.string.customers_inactive)) }, modifier = Modifier.testTag("customers_inactive"))
        }
        val coming = rememberLoad(version) { panel.birthdays(7) }
        (coming.state as? Load.Ready)?.value?.takeIf { it.isNotEmpty() }?.let { soon ->
            val today = stringResource(R.string.birthday_today)
            val inDays = stringResource(R.string.birthday_in_days, 0).replace("0", "{n}")
            Text(
                stringResource(
                    R.string.birthdays_week,
                    soon.joinToString(", ") { "${it.fullName} (${if (it.daysUntil == 0) today else inDays.replace("{n}", it.daysUntil.toString())})" },
                ),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("customers_birthdays"),
            )
        }
        Loading(list) { customers ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (customers.isEmpty()) Text(stringResource(R.string.customers_empty))
                else Text(
                    if (customers.size == 1) stringResource(R.string.customers_count_one) else stringResource(R.string.customers_count, customers.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp),
                )
                customers.forEach { customer ->
                    BorderCard(Modifier.fillMaxWidth().testTag("customer_${customer.id}"), onClick = { open = customer.id }, padding = 14.dp) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(customer.fullName, size = 44.dp, round = true)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(customer.fullName, style = MaterialTheme.typography.titleMedium)
                                Text(customer.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (customer.noShows > 0) Tag(stringResource(R.string.customer_no_shows_short, customer.noShows), Tone.DANGER)
                        }
                        Text(stats(customer), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Badges(customer)
                    }
                }
            }
        }
    }
    open?.let { id ->
        CustomerDialog(deps, panel, business, id, onDismiss = { open = null }, onChanged = { version++ })
    }
}

@Composable
private fun stats(customer: CustomerCard): String =
    stringResource(R.string.customer_stats, customer.bookings, customer.completed, customer.noShows, customer.cancelled)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Badges(customer: CustomerCard) {
    val badges = buildList {
        if (customer.blocked) add(stringResource(R.string.customer_blocked_badge) to Tone.DANGER)
        if (customer.trusted) add(stringResource(R.string.customer_trusted_badge) to Tone.OK)
        if (customer.rewardReady) add(stringResource(R.string.loyalty_ready) to Tone.WARN)
        if (customer.acceptsMarketing) add(stringResource(R.string.customer_marketing_badge) to Tone.PLAIN)
        addAll(customer.tags.map { it to Tone.BRAND })
    }
    if (badges.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        badges.forEach { (text, tone) -> Tag(text, tone) }
    }
}

/** One customer's card: stats, private notes, tags, trust, block and their history. */
@Composable
fun CustomerDialog(deps: AppDeps, panel: Panel, business: Business, customerId: Int, onDismiss: () -> Unit, onChanged: () -> Unit) {
    val loaded = rememberLoad(customerId) { panel.customer(customerId) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val customer = (loaded.state as? Load.Ready)?.value
    var notes by remember(customer?.id) { mutableStateOf(customer?.notes.orEmpty()) }
    var alert by remember(customer?.id) { mutableStateOf(customer?.alert.orEmpty()) }
    var tags by remember(customer?.id) { mutableStateOf(customer?.tags?.joinToString(", ").orEmpty()) }
    var trusted by remember(customer?.id) { mutableStateOf(customer?.trusted ?: false) }
    var blocked by remember(customer?.id) { mutableStateOf(customer?.blocked ?: false) }
    var marketing by remember(customer?.id) { mutableStateOf(customer?.acceptsMarketing ?: false) }
    var birthday by remember(customer?.id) { mutableStateOf(customer?.birthday.orEmpty()) }
    val birthdayOk = birthday.isBlank() || birthdayValid(birthday.trim())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(customer?.fullName.orEmpty()) },
        text = {
            Loading(loaded) { card ->
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(listOfNotNull(card.phone, card.email).joinToString(" · "))
                    Text(stats(card))
                    if (card.spentMinor > 0) Text(stringResource(R.string.customer_spent, Money.format(card.spentMinor, business.currency)))
                    card.lastVisit?.let { Text(stringResource(R.string.customer_last_visit, shortDateTime(it, business.timezone))) }
                    TextButton(onClick = { deps.onDial(card.phone) }) { Text(stringResource(R.string.action_call)) }
                    OutlinedTextField(
                        alert,
                        { alert = it.take(200) },
                        label = { Text(stringResource(R.string.customer_alert)) },
                        supportingText = { Text(stringResource(R.string.customer_alert_hint)) },
                        modifier = Modifier.fillMaxWidth().testTag("customer_alert"),
                    )
                    OutlinedTextField(
                        notes,
                        { notes = it },
                        label = { Text(stringResource(R.string.customer_notes)) },
                        modifier = Modifier.fillMaxWidth().testTag("customer_notes"),
                    )
                    OutlinedTextField(
                        tags,
                        { tags = it },
                        label = { Text(stringResource(R.string.customer_tags)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("customer_tags"),
                    )
                    OutlinedTextField(
                        birthday,
                        { birthday = it.take(5) },
                        label = { Text(stringResource(R.string.customer_birthday)) },
                        supportingText = { Text(stringResource(if (birthdayOk) R.string.customer_birthday_hint else R.string.customer_birthday_invalid)) },
                        isError = !birthdayOk,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("customer_birthday"),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(trusted, { trusted = it }, modifier = Modifier.testTag("customer_trusted"))
                        Text(stringResource(R.string.customer_trusted), modifier = Modifier.padding(start = 8.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(blocked, { blocked = it }, modifier = Modifier.testTag("customer_blocked"))
                        Text(stringResource(R.string.customer_blocked), modifier = Modifier.padding(start = 8.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(marketing, { marketing = it }, modifier = Modifier.testTag("customer_marketing"))
                        Text(stringResource(R.string.customer_marketing), modifier = Modifier.padding(start = 8.dp))
                    }
                    if (business.loyaltyVisits > 0) {
                        Text(
                            if (card.rewardReady) stringResource(R.string.loyalty_ready)
                            else stringResource(R.string.loyalty_card, card.loyaltyStamps, business.loyaltyVisits),
                            modifier = Modifier.testTag("customer_loyalty"),
                        )
                        if (card.rewardReady) {
                            val givenText = stringResource(R.string.loyalty_given)
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        try {
                                            panel.giveReward(card.id)
                                            snackbar.showSnackbar(givenText)
                                            loaded.reload()
                                            onChanged()
                                        } catch (e: Exception) {
                                            snackbar.showSnackbar(errorMessage(context, e))
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("customer_give_reward"),
                            ) { Text(stringResource(R.string.loyalty_give)) }
                        }
                    }
                    CustomerPackages(panel, business, card.id)
                    CustomerClubCard(panel, business, card.id)
                    CustomerOfficeActions(panel, business, card.id, onChanged)
                    CustomerToolboxCard(panel, business, card.id, onChanged)
                    CustomerPointsCard(panel, business, card.id, onChanged)
                    CustomerFormsCard(panel, card.id)
                    Text(stringResource(R.string.customer_history), style = MaterialTheme.typography.titleSmall)
                    if (card.history.isEmpty()) Text(stringResource(R.string.customer_history_empty))
                    card.history.forEach { booking ->
                        Text(
                            "${shortDateTime(booking.startsAt, business.timezone)} · ${booking.serviceName} · ${statusLabel(booking.status)}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    scope.launch {
                        try {
                            if (!birthdayOk) return@launch
                            val update = CustomerUpdate(
                                notes = notes,
                                alert = alert.trim(),
                                tags = Tags.parse(tags),
                                trusted = trusted,
                                blocked = blocked,
                                acceptsMarketing = marketing,
                                birthday = birthday.trim(),
                            )
                            panel.updateCustomer(customerId, update)
                            onChanged()
                            onDismiss()
                        } catch (e: Exception) {
                            snackbar.showSnackbar(errorMessage(context, e))
                        }
                    }
                },
                enabled = customer != null,
                modifier = Modifier.testTag("customer_save"),
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun messageStatus(status: MessageStatus): String = stringResource(
    when (status) {
        MessageStatus.SCHEDULED -> R.string.message_scheduled
        MessageStatus.SENT -> R.string.message_sent
        MessageStatus.CANCELLED -> R.string.message_cancelled
        MessageStatus.SKIPPED -> R.string.message_skipped
    },
)

/** The outbox: what the customers got, or will get, and when. */
@Composable
fun MessagesDialog(panel: Panel, business: Business, onDismiss: () -> Unit) {
    var messagesVersion by remember { mutableIntStateOf(0) }
    val loaded = rememberLoad(messagesVersion) { panel.messages() }
    val messagesScope = rememberCoroutineScope()
    val messagesSnackbar = LocalSnackbar.current
    val messagesContext = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.messages_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.messages_note), style = MaterialTheme.typography.bodySmall)
                Loading(loaded) { messages ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (messages.isEmpty()) Text(stringResource(R.string.messages_empty))
                        messages.forEach { message ->
                            Column(Modifier.testTag("message_${message.id}")) {
                                Text(
                                    "${message.customerName} · ${shortDateTime(message.sendAt, business.timezone)} · ${messageStatus(message.status)}",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                Text(message.body, style = MaterialTheme.typography.bodySmall)
                                if (message.status == MessageStatus.SCHEDULED) {
                                    TextButton(onClick = {
                                        messagesScope.launch {
                                            try {
                                                panel.cancelMessage(message.id)
                                                messagesVersion++
                                            } catch (e: Exception) {
                                                messagesSnackbar.showSnackbar(errorMessage(messagesContext, e))
                                            }
                                        }
                                    }, modifier = Modifier.testTag("message_cancel_${message.id}")) { Text(stringResource(R.string.message_cancel)) }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

/** Who waits for a time to free up, and whether they've heard. */
@Composable
fun WaitlistDialog(panel: Panel, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    val loaded = rememberLoad(version) { panel.waitlist() }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.waitlist_title)) },
        text = {
            Loading(loaded) { entries ->
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (entries.isEmpty()) Text(stringResource(R.string.waitlist_empty))
                    entries.forEach { entry ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${entry.day} · ${entry.serviceName}", style = MaterialTheme.typography.labelLarge)
                                Text("${entry.customerName} · ${entry.customerPhone}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    entry.notifiedAt?.let { stringResource(R.string.waitlist_notified, it.toString().take(16).replace('T', ' ')) }
                                        ?: stringResource(R.string.waitlist_waiting),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            TextButton(onClick = {
                                scope.launch {
                                    try {
                                        panel.deleteWaitlistEntry(entry.id)
                                        version++
                                    } catch (e: Exception) {
                                        snackbar.showSnackbar(errorMessage(context, e))
                                    }
                                }
                            }) { Text(stringResource(R.string.waitlist_remove)) }
                        }
                        val hello = stringResource(R.string.waitlist_whatsapp_text, entry.customerName.substringBefore(' '), entry.serviceName, entry.day.toString())
                        com.fodorico.turnos.domain.Contact.whatsappUrl(entry.customerPhone, hello)?.let { url ->
                            TextButton(onClick = { runCatching { uri.openUri(url) } }, modifier = Modifier.testTag("waitlist_whatsapp_${entry.id}")) {
                                Text(stringResource(R.string.waitlist_whatsapp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

/** "MM-DD" for a real day of the year, February 29 included. */
internal fun birthdayValid(text: String): Boolean {
    if (!Regex("""\d{2}-\d{2}""").matches(text)) return false
    val (month, day) = text.split("-").map { it.toInt() }
    return runCatching { java.time.LocalDate.of(2000, month, day) }.isSuccess
}
