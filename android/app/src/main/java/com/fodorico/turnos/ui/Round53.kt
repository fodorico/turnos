@file:OptIn(ExperimentalLayoutApi::class)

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
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fodorico.turnos.R
import com.fodorico.turnos.domain.CustomerInput
import com.fodorico.turnos.domain.Money
import com.fodorico.turnos.domain.MyBooking
import com.fodorico.turnos.domain.PublicBusiness
import com.fodorico.turnos.domain.PublicService
import com.fodorico.turnos.domain.QueuePlace
import com.fodorico.turnos.domain.ShortcutItem
import com.fodorico.turnos.domain.BookingStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/** What each amenity key reads as. */
@Composable
private fun amenityText(key: String): String = when (key) {
    "wifi" -> stringResource(R.string.amenity_wifi)
    "parking" -> stringResource(R.string.amenity_parking)
    "accessible" -> stringResource(R.string.amenity_accessible)
    "air" -> stringResource(R.string.amenity_air)
    "card" -> stringResource(R.string.amenity_card)
    "pets" -> stringResource(R.string.amenity_pets)
    "kids" -> stringResource(R.string.amenity_kids)
    "coffee" -> stringResource(R.string.amenity_coffee)
    "shower" -> stringResource(R.string.amenity_shower)
    "lockers" -> stringResource(R.string.amenity_lockers)
    else -> key
}

/** Under the business's header: save it, pin it to the home screen, the line, the place's
 *  amenities, the early-booking discount and its news. */
@Composable
fun BusinessExtras(deps: AppDeps, business: PublicBusiness, go: (Route) -> Unit) {
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var saved by remember { mutableStateOf(deps.savedBusinesses().any { it.first == business.slug }) }
    val savedText = stringResource(R.string.business_saved)
    val forgotText = stringResource(R.string.business_unsaved)
    val pinFailed = stringResource(R.string.business_pin_failed)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("business_extras")) {
        FilterChip(
            saved,
            {
                saved = deps.onToggleSavedBusiness(business.slug, business.name)
                scope.launch { snackbar.showSnackbar(if (saved) savedText else forgotText) }
            },
            label = { Text(stringResource(if (saved) R.string.business_saved_chip else R.string.business_save)) },
            modifier = Modifier.testTag("business_save"),
        )
        // Chips like the one beside them, so the row reads as one set of small choices.
        androidx.compose.material3.AssistChip(
            onClick = { if (!deps.onPinBusiness(business.slug, business.name)) scope.launch { snackbar.showSnackbar(pinFailed) } },
            label = { Text(stringResource(R.string.business_pin)) },
            modifier = Modifier.testTag("business_pin"),
        )
        if (business.queueEnabled) {
            androidx.compose.material3.AssistChip(
                onClick = { go(Route.Queue(business.slug)) },
                label = { Text(stringResource(R.string.queue_join_open)) },
                modifier = Modifier.testTag("business_queue"),
            )
        }
    }
    if (business.amenities.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("business_amenities")) {
            business.amenities.forEach { Tag(amenityText(it)) }
        }
    }
    if (business.earlyPercent > 0 && business.earlyDays > 0) {
        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().testTag("business_early")) {
            Text(stringResource(R.string.early_note, business.earlyDays, business.earlyPercent), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
        }
    }
    if (business.posts.isNotEmpty()) {
        Text(stringResource(R.string.posts_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
        business.posts.take(5).forEach { post ->
            BorderCard(Modifier.fillMaxWidth().testTag("business_post")) {
                Text(post.title, style = MaterialTheme.typography.titleSmall)
                Text(day(post.date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (post.body.isNotBlank()) Text(post.body, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    AwayNote(business)
    BranchesNote(business)
    BusinessClub(deps, business)
    VisitExtras(deps, business, go)
}

/** The business's shortcuts as chips: each shows only its services. */
@Composable
fun ShortcutChips(shortcuts: List<ShortcutItem>, picked: ShortcutItem?, onPick: (ShortcutItem?) -> Unit) {
    if (shortcuts.isEmpty()) return
    Text(stringResource(R.string.shortcuts_title), style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("business_shortcuts")) {
        shortcuts.forEach { item ->
            FilterChip(picked == item, { onPick(if (picked == item) null else item) }, label = { Text(item.label) }, modifier = Modifier.testTag("shortcut_${item.label}"))
        }
    }
}

/** Businesses on Turnos that chose to be found, by name, service or city. */
@Composable
fun ExploreScreen(deps: AppDeps, go: (Route) -> Unit) {
    var query by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    // Waits a moment after typing before asking.
    var asked by remember { mutableStateOf("" to "") }
    LaunchedEffect(query, city) {
        delay(350)
        asked = query.trim() to city.trim()
    }
    val found = rememberLoad(asked) { deps.booker.explore(asked.first, "", asked.second) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.explore_hint), style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(query, { query = it }, label = { Text(stringResource(R.string.explore_query)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("explore_query"))
        OutlinedTextField(city, { city = it }, label = { Text(stringResource(R.string.explore_city)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("explore_city"))
        Loading(found) { list ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (list.isEmpty()) Text(stringResource(R.string.explore_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
                list.forEach { item ->
                    BorderCard(Modifier.fillMaxWidth().testTag("explore_${item.slug}"), onClick = { go(Route.BusinessPage(item.slug)) }) {
                        Text(item.name, style = MaterialTheme.typography.titleMedium)
                        listOf(item.kind, item.city).filter { it.isNotBlank() }.joinToString(" · ").takeIf { it.isNotEmpty() }?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (item.description.isNotBlank()) Text(item.description, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                    }
                }
            }
        }
    }
}

/** The businesses the customer saved, to open them in a tap. */
@Composable
fun SavedBusinesses(deps: AppDeps, go: (Route) -> Unit) {
    val saved = remember { deps.savedBusinesses() }
    if (saved.isEmpty()) return
    Text(stringResource(R.string.saved_businesses), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
    saved.forEach { (slug, name) ->
        BorderCard(Modifier.fillMaxWidth().testTag("saved_$slug"), onClick = { go(Route.BusinessPage(slug)) }) {
            Text(name, style = MaterialTheme.typography.titleSmall)
        }
    }
}

/** The walk-in line: sign up with a name, then the place updates by itself. */
@Composable
fun QueueScreen(deps: AppDeps, slug: String) {
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val me = remember { deps.savedCustomer() }
    var name by remember { mutableStateOf(me?.fullName.orEmpty()) }
    var phone by remember { mutableStateOf(me?.phone.orEmpty()) }
    var token by rememberSaveable { mutableStateOf<String?>(null) }
    var place by remember { mutableStateOf<QueuePlace?>(null) }
    var sending by remember { mutableStateOf(false) }
    var preferential by remember { mutableStateOf(false) }
    LaunchedEffect(token) {
        val key = token ?: return@LaunchedEffect
        while (true) {
            place = runCatching { deps.booker.queuePlace(key) }.getOrNull() ?: place
            if (place?.waiting == false) break
            delay(20_000)
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val current = place
        if (token == null) {
            Text(stringResource(R.string.queue_hint), style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.queue_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("queue_name"))
            OutlinedTextField(
                phone,
                { phone = it },
                label = { Text(stringResource(R.string.queue_phone)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth().testTag("queue_phone"),
            )
            PreferentialBox(preferential) { preferential = it }
            Button(
                onClick = {
                    sending = true
                    scope.launch {
                        try {
                            token = deps.booker.joinQueue(slug, name.trim(), phone.trim(), preferential)
                        } catch (e: Exception) {
                            snackbar.showSnackbar(errorMessage(context, e))
                        } finally {
                            sending = false
                        }
                    }
                },
                enabled = name.isNotBlank() && !sending,
                modifier = Modifier.fillMaxWidth().testTag("queue_join"),
            ) { Text(stringResource(R.string.queue_join)) }
        } else if (current != null) {
            Text(current.businessName, style = MaterialTheme.typography.titleLarge)
            Text(
                when {
                    current.waiting && current.ahead == 0 -> stringResource(R.string.queue_next)
                    current.waiting -> stringResource(R.string.queue_ahead, current.ahead)
                    current.status == "called" -> stringResource(R.string.queue_called)
                    current.status == "done" -> stringResource(R.string.queue_done)
                    else -> stringResource(R.string.queue_left)
                },
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.testTag("queue_place"),
            )
            QueueExtras(current)
            if (current.waiting) {
                Text(stringResource(R.string.queue_updates), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = {
                    val key = token ?: return@TextButton
                    scope.launch { place = runCatching { deps.booker.leaveQueue(key) }.getOrNull() ?: place }
                }, modifier = Modifier.testTag("queue_leave")) { Text(stringResource(R.string.queue_leave)) }
            }
        }
    }
}

/** A service the business gives the time of: the customer asks for a day and part of the day. */
@Composable
fun RequestTimeForm(deps: AppDeps, business: PublicBusiness, service: PublicService, back: () -> Unit) {
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val today = LocalDate.now(deps.clock.withZone(business.timezone))
    val me = remember { deps.savedCustomer() }
    var date by remember { mutableStateOf(today) }
    var part by remember { mutableStateOf("") }
    var name by remember { mutableStateOf(me?.fullName.orEmpty()) }
    var phone by remember { mutableStateOf(me?.phone.orEmpty()) }
    var note by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("${business.name} · ${service.name}", style = MaterialTheme.typography.titleLarge)
        if (done) {
            Text(stringResource(R.string.request_done, business.name, day(date)), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("request_done"))
            Button(onClick = back) { Text(stringResource(R.string.back)) }
            return@Column
        }
        Text(stringResource(R.string.request_hint), style = MaterialTheme.typography.bodyMedium)
        DayChips(today, 30, date) { date = it }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("" to R.string.request_any, "morning" to R.string.request_morning, "afternoon" to R.string.request_afternoon, "evening" to R.string.request_evening).forEach { (value, label) ->
                FilterChip(part == value, { part = value }, label = { Text(stringResource(label)) }, modifier = Modifier.testTag("request_part_${value.ifEmpty { "any" }}"))
            }
        }
        OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.queue_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("request_name"))
        OutlinedTextField(phone, { phone = it }, label = { Text(stringResource(R.string.request_phone)) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth().testTag("request_phone"))
        OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.request_note)) }, modifier = Modifier.fillMaxWidth().testTag("request_note"))
        Button(
            onClick = {
                sending = true
                scope.launch {
                    try {
                        deps.booker.requestTime(business.slug, service.id, date, part, note.trim(), CustomerInput(name.trim(), phone.trim()))
                        done = true
                    } catch (e: Exception) {
                        snackbar.showSnackbar(errorMessage(context, e))
                    } finally {
                        sending = false
                    }
                }
            },
            enabled = name.isNotBlank() && phone.count { it.isDigit() } >= 6 && !sending,
            modifier = Modifier.fillMaxWidth().testTag("request_send"),
        ) { Text(stringResource(R.string.request_send)) }
    }
}

/** On the customer's booking: which visit it is, the package's sessions left, an earlier time,
 *  a tip after the visit, asking to erase their data and going back to the business's website. */
@Composable
fun MyBookingExtras(deps: AppDeps, token: String, booking: MyBooking, onChanged: (MyBooking) -> Unit) {
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val act: (suspend () -> MyBooking) -> Unit = { work ->
        busy = true
        scope.launch {
            try {
                onChanged(work())
            } catch (e: Exception) {
                snackbar.showSnackbar(errorMessage(context, e))
            } finally {
                busy = false
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("booking_extras")) {
        if (booking.visitNumber > 1) Tag(stringResource(R.string.visit_number, booking.visitNumber), Tone.BRAND, modifier = Modifier.testTag("booking_visit_number"))
        booking.packageSessionsLeft?.let { Tag(stringResource(R.string.sessions_left, it), Tone.OK, modifier = Modifier.testTag("booking_sessions_left")) }
        if (booking.zone.isNotBlank()) Tag(stringResource(R.string.booking_zone, booking.zone))
        if (booking.onlineTipMinor > 0) Tag(stringResource(R.string.tip_given, Money.format(booking.onlineTipMinor, booking.currency)), Tone.OK)
    }
    MyBookingClub(deps, token, booking, act)
    MyBookingVisit(deps, token, booking, act)
    if (booking.status.active && booking.startsAt.isAfter(deps.clock.instant())) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("booking_earlier")) {
            Checkbox(booking.waitingEarlier, { act { deps.booker.toggleEarlier(token) } }, enabled = !busy)
            Text(stringResource(R.string.earlier_toggle), style = MaterialTheme.typography.bodyMedium)
        }
    }
    if (booking.status == BookingStatus.COMPLETED && booking.onlineTipMinor == 0L) {
        var tip by remember { mutableStateOf("") }
        BorderCard(Modifier.fillMaxWidth().testTag("booking_tip")) {
            Text(stringResource(R.string.tip_title), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(tip, { tip = it.filter(Char::isDigit).take(7) }, singleLine = true, label = { Text(stringResource(R.string.tip_amount)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f).testTag("booking_tip_amount"))
                Button(onClick = { tip.toLongOrNull()?.let { amount -> act { deps.booker.tip(token, amount * 100) } } },
                    enabled = !busy && (tip.toLongOrNull() ?: 0) >= 1, modifier = Modifier.testTag("booking_tip_send")) { Text(stringResource(R.string.tip_send)) }
            }
            Text(stringResource(R.string.tip_simulated), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (booking.website.isNotBlank()) {
        TextButton(onClick = { deps.onOpenUrl(booking.website) }, modifier = Modifier.testTag("booking_website")) { Text(stringResource(R.string.back_to_site, booking.businessName)) }
    }
    if (booking.deletionRequested) {
        Text(stringResource(R.string.forget_done), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("booking_forgotten"))
    } else {
        var asking by remember { mutableStateOf(false) }
        if (asking) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { asking = false },
                text = { Text(stringResource(R.string.forget_confirm, booking.businessName)) },
                confirmButton = { TextButton(onClick = { asking = false; act { deps.booker.forget(token) } }, modifier = Modifier.testTag("forget_yes")) { Text(stringResource(R.string.forget_yes)) } },
                dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.forget_no)) } },
            )
        }
        TextButton(onClick = { asking = true }, modifier = Modifier.testTag("booking_forget")) { Text(stringResource(R.string.forget_ask)) }
    }
}
