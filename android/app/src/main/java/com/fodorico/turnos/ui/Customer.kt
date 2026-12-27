@file:OptIn(ExperimentalLayoutApi::class)

package com.fodorico.turnos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fodorico.turnos.R
import com.fodorico.turnos.data.TurnosException
import com.fodorico.turnos.data.demo.DemoTurnos
import com.fodorico.turnos.domain.BookingStatus
import com.fodorico.turnos.domain.HoursRange
import com.fodorico.turnos.domain.CustomerInput
import com.fodorico.turnos.domain.Links
import com.fodorico.turnos.domain.Quote
import com.fodorico.turnos.domain.BookingCodes
import androidx.compose.ui.Alignment
import androidx.compose.material3.Switch
import androidx.compose.foundation.layout.Row
import com.fodorico.turnos.domain.Money
import com.fodorico.turnos.domain.Categories
import com.fodorico.turnos.domain.MyBooking
import com.fodorico.turnos.domain.Profile
import com.fodorico.turnos.domain.PublicService
import com.fodorico.turnos.domain.Contact
import com.fodorico.turnos.domain.Slot
import com.fodorico.turnos.domain.Stars
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun FindBusinessScreen(deps: AppDeps, go: (Route) -> Unit) {
    var text by remember { mutableStateOf("") }
    val slug = Links.slug(text)
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.find_hint))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(stringResource(R.string.find_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("find_slug"),
        )
        Button(onClick = { slug?.let { go(Route.BusinessPage(it)) } }, enabled = slug != null) {
            Text(stringResource(R.string.find_go))
        }
        if (deps.demo) {
            OutlinedButton(onClick = { go(Route.BusinessPage(DemoTurnos.SLUG)) }, modifier = Modifier.testTag("find_demo")) {
                Text(stringResource(R.string.find_demo))
            }
        }
    }
}

private fun priceLine(price: Long, deposit: Long, currency: String, noDeposit: String, format: (String, String) -> String): String =
    if (deposit > 0) format(Money.format(price, currency), Money.format(deposit, currency)) else "${Money.format(price, currency)} · $noDeposit"

@Composable
private fun priceText(price: Long, deposit: Long, currency: String, from: Boolean = false): String {
    val noDeposit = stringResource(R.string.no_deposit)
    val template = stringResource(R.string.price_and_deposit)
    val line = priceLine(price, deposit, currency, noDeposit) { a, b -> String.format(template, a, b) }
    return if (from) stringResource(R.string.price_from, line) else line
}

@Composable
fun BusinessPageScreen(deps: AppDeps, slug: String, go: (Route) -> Unit) {
    val page = rememberLoad(slug) { deps.booker.business(slug) }
    Loading(page) { business ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(business.name, style = MaterialTheme.typography.headlineSmall)
            if (business.announcement.isNotBlank()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth().testTag("business_announcement"),
                ) { Text(business.announcement, modifier = Modifier.padding(12.dp)) }
            }
            ProfileBlock(deps, business.profile)
            if (business.openingHours.isNotEmpty()) OpeningHoursBlock(business.openingHours)
            if (business.requiresApproval) Text(stringResource(R.string.approval_note), style = MaterialTheme.typography.bodySmall)
            if (business.loyaltyVisits > 0) {
                Text(
                    if (business.loyaltyReward.isNotBlank()) stringResource(R.string.loyalty_rule, business.loyaltyVisits, business.loyaltyReward)
                    else stringResource(R.string.loyalty_rule_no_reward, business.loyaltyVisits),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("business_loyalty"),
                )
            }
            Text(stringResource(R.string.services_title), style = MaterialTheme.typography.titleMedium)
            Categories.group(business.services) { it.category }.forEach { (category, services) ->
                if (category.isNotEmpty()) {
                    Text(category, style = MaterialTheme.typography.titleSmall, modifier = Modifier.testTag("category_$category"))
                }
                services.forEach { service ->
                    ServiceCard(service, business.currency) { go(Route.Book(slug, service.id)) }
                }
            }
            Text(stringResource(R.string.cancel_policy, business.cancelUntilHours), style = MaterialTheme.typography.bodySmall)
            business.ratingAverage?.let { average ->
                Text(
                    stringResource(R.string.reviews_summary, Stars.text(average), String.format(appLocale(), "%.1f", average), business.ratingCount),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.testTag("rating"),
                )
                business.reviews.forEach { review ->
                    Column {
                        Text("${Stars.text(review.rating.toDouble())} · ${review.firstName}", style = MaterialTheme.typography.labelLarge)
                        if (review.comment.isNotBlank()) Text(review.comment, style = MaterialTheme.typography.bodySmall)
                        if (review.reply.isNotBlank()) {
                            Text(
                                stringResource(R.string.review_reply_public, business.name, review.reply),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(start = 12.dp, top = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The business's description, address and ways to reach it. */
@Composable
private fun ProfileBlock(deps: AppDeps, profile: Profile) {
    if (profile.description.isNotBlank()) Text(profile.description)
    if (profile.address.isNotBlank()) Text(profile.address, style = MaterialTheme.typography.bodyMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Contact.whatsappUrl(profile.whatsapp)?.let { url ->
            OutlinedButton(onClick = { deps.onOpenUrl(url) }) { Text(stringResource(R.string.contact_whatsapp)) }
        }
        if (profile.phone.isNotBlank()) {
            OutlinedButton(onClick = { deps.onDial(profile.phone) }) { Text(stringResource(R.string.contact_call)) }
        }
        Contact.instagramUrl(profile.instagram)?.let { url ->
            OutlinedButton(onClick = { deps.onOpenUrl(url) }) { Text(stringResource(R.string.contact_instagram)) }
        }
        Contact.mapsUrl(profile.address)?.let { url ->
            OutlinedButton(onClick = { deps.onOpenUrl(url) }, modifier = Modifier.testTag("business_directions")) { Text(stringResource(R.string.directions)) }
        }
    }
}

/** When the business attends, Monday to Sunday; a day with no hours reads closed. */
@Composable
private fun OpeningHoursBlock(hours: List<HoursRange>) {
    Card(modifier = Modifier.fillMaxWidth().testTag("opening_hours")) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.opening_hours), style = MaterialTheme.typography.titleSmall)
            (0..6).forEach { day ->
                val own = hours.filter { it.weekday == day }
                Text(
                    "${weekdayName(day)}: " + if (own.isEmpty()) stringResource(R.string.opening_closed) else own.joinToString(", ") { "${it.starts}–${it.ends}" },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun ServiceCard(service: PublicService, currency: String, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag("service_${service.id}")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(service.name, style = MaterialTheme.typography.titleMedium)
            if (service.description.isNotBlank()) Text(service.description, style = MaterialTheme.typography.bodyMedium)
            if (service.capacity > 1) Text(stringResource(R.string.class_badge, service.capacity), style = MaterialTheme.typography.bodySmall)
            if (service.newCustomersOnly) Text(stringResource(R.string.first_visit_badge), style = MaterialTheme.typography.bodySmall)
            Text(
                stringResource(R.string.minutes, service.durationMinutes) + " · " + priceText(service.priceMinor, service.depositMinor, currency, service.priceFrom),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** Who, which day and time, and the customer's details; then the booking. */
@Composable
fun BookScreen(deps: AppDeps, slug: String, serviceId: Int, replace: (Route) -> Unit, go: (Route) -> Unit) {
    val page = rememberLoad(slug) { deps.booker.business(slug) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    Loading(page) { business ->
        val service = business.services.firstOrNull { it.id == serviceId } ?: return@Loading
        val zone = business.timezone
        val today = LocalDate.now(deps.clock.withZone(zone))
        var resourceId by remember { mutableStateOf<Int?>(null) }
        var date by remember { mutableStateOf(today) }
        var slot by remember { mutableStateOf<Slot?>(null) }
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        val answers = remember(service.id) { mutableStateListOf(*Array(service.questions.size) { "" }) }
        var sending by remember { mutableStateOf(false) }
        var showCodes by remember { mutableStateOf(false) }
        var coupon by remember { mutableStateOf("") }
        var giftCard by remember { mutableStateOf("") }
        var usePackage by remember { mutableStateOf(false) }
        var quote by remember { mutableStateOf<Quote?>(null) }
        var seats by remember { mutableIntStateOf(1) }
        var promos by remember { mutableStateOf(false) }
        var policyAccepted by remember { mutableStateOf(false) }
        var payAll by remember { mutableStateOf(false) }
        val isClass = service.capacity > 1
        // Extras the customer adds: more price, and with minutes, longer free times.
        val chosen = remember(service.id) { mutableStateListOf<Int>() }
        val extraIds = chosen.toList()
        val slots = rememberLoad(resourceId, date, seats, extraIds) { deps.booker.availability(slug, serviceId, date, resourceId, seats, extraIds) }
        // With several people, extras or a price for the time, the total comes from the server.
        // Some professionals charge their own price.
        val ownPrices = service.resources.any { it.priceMinor != null }
        val needsQuote = seats > 1 || extraIds.isNotEmpty() || ((service.hasPriceRules || ownPrices) && slot != null) || payAll
        LaunchedEffect(seats, extraIds, slot?.startsAt, payAll, resourceId) {
            quote = if (needsQuote) {
                runCatching { deps.booker.quote(slug, serviceId, coupon, giftCard, seats, extraIds, slot?.startsAt, payAll, resourceId) }.getOrNull()
            } else {
                null
            }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("${business.name} · ${service.name}", style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.minutes, service.durationMinutes) + " · " +
                    if (isClass) stringResource(R.string.per_person, Money.format(service.priceMinor, business.currency))
                    else priceText(service.priceMinor, service.depositMinor, business.currency, service.priceFrom),
            )
            service.cancelUntilHours?.let {
                Text(stringResource(R.string.service_cancel_rule, it), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("service_cancel_rule"))
            }
            if (isClass) SeatsPicker(service.capacity, seats) { seats = it; slot = null }
            if (service.extras.isNotEmpty()) {
                Text(stringResource(R.string.extras_title), style = MaterialTheme.typography.titleMedium)
                service.extras.forEach { extra ->
                    val price = Money.format(extra.priceMinor, business.currency)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            extra.id in chosen,
                            { on -> if (on) chosen += extra.id else chosen -= extra.id; slot = null },
                            modifier = Modifier.testTag("book_extra_${extra.id}"),
                        )
                        Text(
                            if (extra.minutes > 0) stringResource(R.string.extra_label_minutes, extra.name, price, extra.minutes)
                            else stringResource(R.string.extra_label, extra.name, price),
                        )
                    }
                }
            }
            quote?.takeIf { needsQuote && coupon.isBlank() && giftCard.isBlank() }?.let { q ->
                val parts = buildList {
                    add(stringResource(R.string.quote_total, Money.format(q.priceMinor, business.currency)) + if (q.ruleName.isNotBlank()) " " + stringResource(R.string.quote_rule, q.ruleName) else "")
                    if (q.extraMinutes > 0) add(stringResource(R.string.minutes, service.durationMinutes + q.extraMinutes))
                    if (q.depositMinor > 0) {
                        add(stringResource(if (payAll) R.string.quote_pay_now else R.string.quote_deposit, Money.format(q.depositMinor, business.currency)))
                    }
                }
                Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("book_total"))
            }
            if (service.hasPriceRules) Text(stringResource(R.string.price_by_time), style = MaterialTheme.typography.bodySmall)
            if (service.customerNote.isNotBlank()) {
                Text(
                    stringResource(R.string.before_you_come, service.customerNote),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("book_customer_note"),
                )
            }
            if (service.weekdays.isNotEmpty()) {
                Text(
                    stringResource(R.string.service_offered_on, service.weekdays.map { weekdayName(it) }.joinToString(", ")),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("book_weekdays"),
                )
            }
            if (service.resources.size > 1) {
                Text(stringResource(R.string.who), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = resourceId == null, onClick = { resourceId = null; slot = null }, label = { Text(stringResource(R.string.anyone)) })
                    service.resources.forEach { resource ->
                        FilterChip(
                            selected = resourceId == resource.id,
                            onClick = { resourceId = resource.id; slot = null },
                            label = { Text(resource.priceMinor?.let { "${resource.name} · ${Money.format(it, business.currency)}" } ?: resource.name) },
                            modifier = Modifier.testTag("book_resource_${resource.id}"),
                        )
                    }
                }
                service.resources.firstOrNull { it.id == resourceId }?.bio?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("book_resource_bio"))
                }
            }
            Text(stringResource(R.string.when_label), style = MaterialTheme.typography.titleMedium)
            DayChips(today, minOf((service.maxDaysAhead ?: business.maxDaysAhead) + 1, 30), date) { date = it; slot = null }
            Loading(slots) { SlotChips(it, zone, slot?.startsAt, business.currency.takeIf { service.hasPriceRules || ownPrices }) { picked -> slot = picked } }
            val noSlots = (slots.state as? Load.Ready)?.value?.isEmpty() == true
            if (noSlots) Text(stringResource(R.string.waitlist_join_hint), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.your_details), style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.full_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("book_name"))
            OutlinedTextField(
                phone,
                { phone = it },
                label = { Text(stringResource(R.string.phone)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth().testTag("book_phone"),
            )
            OutlinedTextField(
                email,
                { email = it },
                label = { Text(stringResource(R.string.email_optional)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.note_optional)) }, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                val promosLabel = stringResource(R.string.book_promos, business.name)
                Switch(promos, { promos = it }, modifier = Modifier.testTag("book_promos").semantics { contentDescription = promosLabel })
                Text(stringResource(R.string.book_promos, business.name), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 8.dp))
            }
            if (business.bookingPolicy.isNotBlank()) {
                Text(stringResource(R.string.policy_title, business.name), style = MaterialTheme.typography.titleSmall)
                Text(business.bookingPolicy, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("book_policy_text"))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val policyLabel = stringResource(R.string.policy_accept)
                    Switch(policyAccepted, { policyAccepted = it }, modifier = Modifier.testTag("book_policy").semantics { contentDescription = policyLabel })
                    Text(policyLabel, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 8.dp))
                }
            }
            if (business.allowFullPayment) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val payLabel = stringResource(R.string.pay_in_full)
                    Switch(payAll, { payAll = it }, modifier = Modifier.testTag("book_pay_in_full").semantics { contentDescription = payLabel })
                    Text(stringResource(R.string.pay_in_full), modifier = Modifier.padding(start = 8.dp))
                }
            }
            service.questions.forEachIndexed { index, question ->
                OutlinedTextField(
                    answers[index],
                    { answers[index] = it },
                    label = { Text(if (question.required) stringResource(R.string.required_mark, question.label) else question.label) },
                    modifier = Modifier.fillMaxWidth().testTag("book_answer_$index"),
                )
            }
            val answered = service.questions.indices.all { !service.questions[it].required || answers[it].isNotBlank() }
            TextButton(onClick = { showCodes = !showCodes }, modifier = Modifier.testTag("book_codes")) { Text(stringResource(R.string.codes_title)) }
            if (showCodes) {
                OutlinedTextField(
                    coupon,
                    { coupon = it; quote = null },
                    label = { Text(stringResource(R.string.codes_coupon)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("book_coupon"),
                )
                OutlinedTextField(
                    giftCard,
                    { giftCard = it; quote = null },
                    label = { Text(stringResource(R.string.codes_gift_card)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("book_gift_card"),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val packageLabel = stringResource(R.string.codes_use_package)
                    Switch(usePackage, { usePackage = it }, modifier = Modifier.testTag("book_use_package").semantics { contentDescription = packageLabel })
                    Text(stringResource(R.string.codes_use_package), modifier = Modifier.padding(start = 8.dp))
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            try {
                                quote = deps.booker.quote(slug, serviceId, coupon, giftCard, seats, extraIds, slot?.startsAt, payAll, resourceId)
                            } catch (e: Exception) {
                                quote = null
                                snackbar.showSnackbar(errorMessage(context, e))
                            }
                        }
                    },
                    enabled = coupon.isNotBlank() || giftCard.isNotBlank(),
                    modifier = Modifier.testTag("book_apply"),
                ) { Text(stringResource(R.string.codes_apply)) }
                quote?.let { q ->
                    val cur = business.currency
                    val parts = buildList {
                        add(stringResource(R.string.quote_price, Money.format(q.priceMinor, cur)))
                        if (q.discountMinor > 0) add(stringResource(R.string.quote_discount, Money.format(q.discountMinor, cur)))
                        if (q.depositMinor > 0) add(stringResource(R.string.quote_deposit, Money.format(q.depositMinor, cur)))
                        if (q.giftCardMinor > 0) add(stringResource(R.string.quote_gift_card, Money.format(q.giftCardMinor, cur)))
                        add(if (q.toPayMinor > 0) stringResource(R.string.quote_to_pay, Money.format(q.toPayMinor, cur)) else stringResource(R.string.quote_nothing))
                    }
                    Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("book_quote"))
                }
            }
            // What's left to pay online now, with the codes applied.
            val toPay = when {
                usePackage -> 0L
                quote != null -> quote!!.toPayMinor
                else -> service.depositMinor * seats
            }
            if (business.requiresApproval) {
                Text(stringResource(R.string.approval_note), style = MaterialTheme.typography.bodySmall)
            } else if (service.depositMinor > 0) {
                Text(stringResource(R.string.deposit_explained), style = MaterialTheme.typography.bodySmall)
            }
            val picked = slot
            if (noSlots) {
                val joinedText = stringResource(R.string.waitlist_joined, service.name, date.toString())
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            try {
                                deps.booker.joinWaitlist(slug, serviceId, date, CustomerInput(name.trim(), phone.trim(), email.trim().ifBlank { null }))
                                snackbar.showSnackbar(joinedText)
                            } catch (e: Exception) {
                                snackbar.showSnackbar(errorMessage(context, e))
                            }
                        }
                    },
                    enabled = name.isNotBlank() && phone.count { it.isDigit() } >= 6,
                    modifier = Modifier.fillMaxWidth().testTag("waitlist_join"),
                ) { Text(stringResource(R.string.waitlist_join)) }
            }
            Button(
                onClick = {
                    if (picked == null) return@Button
                    sending = true
                    scope.launch {
                        try {
                            val created = deps.booker.book(
                                slug,
                                serviceId,
                                resourceId,
                                picked.startsAt,
                                CustomerInput(name.trim(), phone.trim(), email.trim().ifBlank { null }, acceptsMarketing = promos.takeIf { it }),
                                note.trim(),
                                answers.map { it.trim() },
                                BookingCodes(coupon, giftCard, usePackage, acceptPolicy = policyAccepted),
                                seats,
                                extraIds,
                                payAll && !usePackage,
                            )
                            deps.rememberBooking(created.token)
                            replace(Route.MyBooking(created.token))
                            created.booking.checkoutUrl?.let { url -> openCheckout(deps, url, go) }
                        } catch (e: Exception) {
                            snackbar.showSnackbar(errorMessage(context, e))
                            val code = (e as? TurnosException)?.code
                            if (code == "slot_taken" || code == "slot_unavailable") {
                                slot = null
                                slots.reload()
                            }
                        } finally {
                            sending = false
                        }
                    }
                },
                enabled = picked != null && name.isNotBlank() && phone.count { it.isDigit() } >= 6 && answered && !sending &&
                    (business.bookingPolicy.isBlank() || policyAccepted),
                modifier = Modifier.fillMaxWidth().testTag("book_submit"),
            ) {
                Text(
                    if (toPay > 0 && !business.requiresApproval) {
                        stringResource(R.string.book_with_deposit, Money.format(toPay, business.currency))
                    } else {
                        stringResource(R.string.book_button, picked?.let { time(it.startsAt, zone) }.orEmpty())
                    },
                )
            }
        }
    }
}

/** The simulated checkout is shown in the app; a real provider's page opens in the browser. */
private fun openCheckout(deps: AppDeps, url: String, go: (Route) -> Unit) {
    val reference = Links.mockPaymentReference(url)
    if (reference != null && (deps.demo || "/pagar/" in url)) go(Route.Pay(reference)) else deps.onOpenUrl(url)
}

@Composable
fun MyBookingScreen(deps: AppDeps, token: String, go: (Route) -> Unit) {
    val loaded = rememberLoad(token) { deps.booker.myBooking(token) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var cancelling by remember { mutableStateOf(false) }
    var showReceipt by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    Loading(loaded) { booking ->
        val page = rememberLoad(booking.businessSlug) { deps.booker.business(booking.businessSlug) }
        val zone = (page.state as? Load.Ready)?.value?.timezone ?: ZoneId.systemDefault()
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(booking.businessName, style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.booking_with, booking.serviceName, booking.resourceName), style = MaterialTheme.typography.titleMedium)
            Text(dayAndTime(booking.startsAt, zone).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium)
            Text(statusLabel(booking.status), style = MaterialTheme.typography.labelLarge, modifier = Modifier.testTag("booking_status"))
            val address = (page.state as? Load.Ready)?.value?.profile?.address.orEmpty()
            val coming = booking.status in setOf(BookingStatus.CONFIRMED, BookingStatus.PENDING_DEPOSIT, BookingStatus.PENDING_APPROVAL)
            if (coming) {
                Contact.mapsUrl(address)?.let { url ->
                    Text(address, style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = { deps.onOpenUrl(url) }, modifier = Modifier.testTag("booking_directions")) { Text(stringResource(R.string.directions)) }
                }
            }
            Text(stringResource(R.string.booking_price, Money.format(booking.priceMinor, booking.currency)))
            if (booking.depositMinor > 0) {
                Text(
                    stringResource(
                        if (booking.depositPaid) R.string.booking_deposit_paid else R.string.booking_deposit_due,
                        Money.format(booking.depositMinor, booking.currency),
                    ),
                )
            }
            if (booking.extras.isNotEmpty()) {
                Text(stringResource(R.string.booking_extras, booking.extras.joinToString(", ") { it.name }), modifier = Modifier.testTag("my_booking_extras"))
            }
            if (booking.discountMinor > 0) Text(stringResource(R.string.booking_discount, Money.format(booking.discountMinor, booking.currency)))
            if (booking.giftCardMinor > 0) Text(stringResource(R.string.booking_gift_card, Money.format(booking.giftCardMinor, booking.currency)))
            if (booking.paidWithPackage) Text(stringResource(R.string.booking_package))
            if (booking.seats > 1) Text(stringResource(R.string.seats_many, booking.seats))
            if (booking.loyaltyVisits > 0) {
                Text(
                    if (booking.loyaltyStamps >= booking.loyaltyVisits) stringResource(R.string.loyalty_ready_customer) +
                        booking.loyaltyReward.takeIf { it.isNotBlank() }?.let { " $it." }.orEmpty()
                    else stringResource(R.string.loyalty_card, booking.loyaltyStamps, booking.loyaltyVisits),
                    modifier = Modifier.testTag("booking_loyalty"),
                )
            }
            if (booking.status == BookingStatus.PENDING_APPROVAL) Text(stringResource(R.string.booking_waiting_approval))
            if (booking.status == BookingStatus.PENDING_DEPOSIT) {
                booking.holdExpiresAt?.let { Text(stringResource(R.string.booking_hold, time(it, zone))) }
                val checkout = booking.checkoutUrl
                Button(
                    onClick = {
                        if (checkout != null) {
                            openCheckout(deps, checkout, go)
                        } else {
                            scope.launch {
                                try {
                                    deps.booker.pay(token).checkoutUrl?.let { openCheckout(deps, it, go) }
                                } catch (e: Exception) {
                                    snackbar.showSnackbar(errorMessage(context, e))
                                    loaded.reload()
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("booking_pay"),
                ) { Text(stringResource(if (checkout != null) R.string.booking_pay else R.string.booking_pay_again)) }
            }
            if (booking.canPayRest) {
                Text(stringResource(R.string.booking_rest_due, Money.format(booking.restDueMinor, booking.currency)), modifier = Modifier.testTag("booking_rest_due"))
                OutlinedButton(
                    onClick = {
                        val open = booking.restCheckoutUrl
                        if (open != null) {
                            openCheckout(deps, open, go)
                        } else {
                            scope.launch {
                                try {
                                    deps.booker.payRest(token).restCheckoutUrl?.let { openCheckout(deps, it, go) }
                                } catch (e: Exception) {
                                    snackbar.showSnackbar(errorMessage(context, e))
                                    loaded.reload()
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("booking_pay_rest"),
                ) { Text(stringResource(R.string.booking_pay_rest)) }
            }
            if (booking.refundDue) Text(stringResource(R.string.booking_refund_due))
            if (booking.customerNote.isNotBlank() && booking.status.active) {
                Text(stringResource(R.string.before_you_come, booking.customerNote), modifier = Modifier.testTag("my_customer_note"))
            }
            if (booking.status == BookingStatus.COMPLETED) {
                ReviewBlock(deps, token, booking.reviewRating, onDone = loaded.reload)
            }
            if (booking.attendanceConfirmedAt != null) {
                Text(stringResource(R.string.attend_confirmed), modifier = Modifier.testTag("attend_done"))
            } else if (booking.status == BookingStatus.CONFIRMED) {
                Button(
                    onClick = {
                        scope.launch {
                            try {
                                deps.booker.confirmAttendance(token)
                                loaded.reload()
                            } catch (e: Exception) {
                                snackbar.showSnackbar(errorMessage(context, e))
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("attend"),
                ) { Text(stringResource(R.string.attend_confirm)) }
            }
            if (booking.canChange) {
                Text(stringResource(R.string.booking_change_until, dayAndTime(booking.changeUntil, zone)), style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { moving = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.booking_move)) }
                OutlinedButton(onClick = { cancelling = true }, modifier = Modifier.fillMaxWidth().testTag("booking_cancel")) {
                    Text(stringResource(R.string.booking_cancel))
                }
            }
            // After paying in the browser, this shows whether the payment arrived.
            TextButton(onClick = loaded.reload) { Text(stringResource(R.string.refresh)) }
            val shareText = stringResource(R.string.share_booking_text, booking.businessName, booking.serviceName, dayAndTime(booking.startsAt, zone))
            TextButton(onClick = { deps.onShare(shareText) }) { Text(stringResource(R.string.booking_share)) }
            TextButton(onClick = { showReceipt = true }, modifier = Modifier.testTag("receipt_open")) { Text(stringResource(R.string.receipt_open)) }
        }
        if (showReceipt) ReceiptDialog({ deps.booker.receipt(token) }, deps.onShare) { showReceipt = false }
        var cancelReason by remember { mutableStateOf("") }
        if (cancelling) {
            AlertDialog(
                onDismissRequest = { cancelling = false },
                title = { Text(stringResource(R.string.booking_cancel_confirm, booking.serviceName)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (booking.depositPaid) Text(stringResource(R.string.booking_cancel_refund))
                        OutlinedTextField(
                            cancelReason,
                            { cancelReason = it.take(200) },
                            label = { Text(stringResource(R.string.cancel_reason_customer)) },
                            modifier = Modifier.fillMaxWidth().testTag("my_cancel_reason"),
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        cancelling = false
                        scope.launch {
                            try {
                                deps.booker.cancel(token, cancelReason.trim())
                            } catch (e: Exception) {
                                snackbar.showSnackbar(errorMessage(context, e))
                            }
                            loaded.reload()
                        }
                    }) { Text(stringResource(R.string.booking_cancel_yes)) }
                },
                dismissButton = { TextButton(onClick = { cancelling = false }) { Text(stringResource(R.string.booking_keep)) } },
            )
        }
        if (moving) {
            MoveDialog(deps, booking, zone, onDismiss = { moving = false }) { slot ->
                moving = false
                scope.launch {
                    try {
                        val moved = deps.booker.move(token, slot.startsAt, null)
                        snackbar.showSnackbar(context.getString(R.string.booking_move_done, dayAndTime(moved.startsAt, zone)))
                    } catch (e: Exception) {
                        snackbar.showSnackbar(errorMessage(context, e))
                    }
                    loaded.reload()
                }
            }
        }
    }
}

@Composable
private fun MoveDialog(deps: AppDeps, booking: MyBooking, zone: ZoneId, onDismiss: () -> Unit, onPick: (Slot) -> Unit) {
    val today = LocalDate.now(deps.clock.withZone(zone))
    var date by remember { mutableStateOf(booking.startsAt.atZone(zone).toLocalDate().coerceAtLeast(today)) }
    var picked by remember { mutableStateOf<Slot?>(null) }
    val slots = rememberLoad(date) { deps.booker.availability(booking.businessSlug, booking.serviceId, date, null, booking.seats) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.booking_move_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DayChips(today, 30, date) { date = it; picked = null }
                Loading(slots) { SlotChips(it, zone, picked?.startsAt) { slot -> picked = slot } }
            }
        },
        confirmButton = {
            TextButton(onClick = { picked?.let(onPick) }, enabled = picked != null) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** The simulated checkout: approve or reject, as a real provider would report. */
@Composable
fun PayScreen(deps: AppDeps, reference: String, back: () -> Unit) {
    val loaded = rememberLoad(reference) { deps.booker.mockPayment(reference) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    Loading(loaded) { payment ->
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (payment.paidInFull) Text(stringResource(R.string.pay_title_full), style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("pay_full"))
            if (payment.rest) Text(stringResource(R.string.pay_title_rest), style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("pay_rest"))
            Text(
                stringResource(R.string.pay_amount, Money.format(payment.amountMinor, payment.currency), payment.serviceName, payment.businessName),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(stringResource(R.string.pay_simulated), style = MaterialTheme.typography.bodySmall)
            listOf(true, false).forEach { approved ->
                val label = stringResource(if (approved) R.string.pay_approve else R.string.pay_reject)
                val done = stringResource(if (approved) R.string.pay_approved else R.string.pay_rejected)
                val modifier = Modifier.fillMaxWidth().testTag(if (approved) "pay_approve" else "pay_reject")
                val onClick: () -> Unit = {
                    scope.launch {
                        try {
                            deps.booker.completeMockPayment(reference, approved)
                            snackbar.showSnackbar(done)
                            back()
                        } catch (e: Exception) {
                            snackbar.showSnackbar(errorMessage(context, e))
                        }
                    }
                }
                if (approved) Button(onClick, modifier) { Text(label) } else OutlinedButton(onClick, modifier) { Text(label) }
            }
        }
    }
}

@Composable
fun MyBookingsScreen(deps: AppDeps, go: (Route) -> Unit) {
    val loaded = rememberLoad(Unit) {
        deps.myBookings().mapNotNull { token -> runCatching { token to deps.booker.myBooking(token) }.getOrNull() }
    }
    Loading(loaded) { items ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (items.isEmpty()) Text(stringResource(R.string.my_bookings_empty))
            items.forEach { (token, booking) ->
                Card(onClick = { go(Route.MyBooking(token)) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(booking.businessName, style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.booking_with, booking.serviceName, booking.resourceName))
                        Text(dayAndTime(booking.startsAt, ZoneId.systemDefault()) + " · " + statusLabel(booking.status), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

/** A review for a booking the customer came to, or the stars they gave. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewBlock(deps: AppDeps, token: String, given: Int?, onDone: () -> Unit) {
    if (given != null) {
        Text(stringResource(R.string.review_given, Stars.text(given.toDouble())), modifier = Modifier.testTag("review_done"))
        return
    }
    var rating by remember { mutableIntStateOf(0) }
    var comment by remember { mutableStateOf("") }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    Text(stringResource(R.string.review_ask), style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..5).forEach { stars ->
            FilterChip(
                selected = rating == stars,
                onClick = { rating = stars },
                label = { Text(Stars.text(stars.toDouble())) },
                modifier = Modifier.testTag("review_$stars"),
            )
        }
    }
    OutlinedTextField(
        comment,
        { comment = it.take(500) },
        label = { Text(stringResource(R.string.review_comment)) },
        modifier = Modifier.fillMaxWidth(),
    )
    Button(
        onClick = {
            scope.launch {
                try {
                    deps.booker.review(token, rating, comment.trim())
                    onDone()
                } catch (e: Exception) {
                    snackbar.showSnackbar(errorMessage(context, e))
                }
            }
        },
        enabled = rating in 1..5,
        modifier = Modifier.fillMaxWidth().testTag("review_send"),
    ) { Text(stringResource(R.string.review_send)) }
}
