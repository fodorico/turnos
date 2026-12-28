package com.fodorico.turnos.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Button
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
import androidx.compose.ui.unit.dp
import com.fodorico.turnos.R
import com.fodorico.turnos.domain.CustomerInput
import com.fodorico.turnos.domain.GiftCardBalance
import com.fodorico.turnos.domain.Money
import com.fodorico.turnos.domain.MyBooking
import com.fodorico.turnos.domain.PublicBusiness
import com.fodorico.turnos.domain.PublicQuote
import com.fodorico.turnos.domain.ReviewPageItem
import com.fodorico.turnos.domain.ReviewSort
import kotlinx.coroutines.launch

/** One-use links the customer opened, kept until they book with them. */
object PendingLinks {
    private val codes = mutableMapOf<String, Pair<String, Int?>>()

    fun remember(slug: String, code: String, serviceId: Int?) {
        codes[slug] = code to serviceId
    }

    /** The link for this business, if it fits the service. */
    fun codeFor(slug: String, serviceId: Int): String = codes[slug]?.takeIf { it.second == null || it.second == serviceId }?.first.orEmpty()

    fun forget(slug: String) {
        codes.remove(slug)
    }
}

@Composable
private fun rememberAct(): (suspend () -> Unit) -> Unit {
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    return { block ->
        scope.launch {
            try {
                block()
            } catch (e: Exception) {
                snackbar.showSnackbar(errorMessage(context, e))
            }
        }
    }
}

@Composable
private fun VisitDialog(title: String, tag: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()).testTag(tag), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() } },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun BuyerFields(name: String, phone: String, onName: (String) -> Unit, onPhone: (String) -> Unit, tag: String) {
    OutlinedTextField(name, { onName(it.take(120)) }, label = { Text(stringResource(R.string.queue_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("${tag}_name"))
    OutlinedTextField(phone, { onPhone(it.take(40)) }, label = { Text(stringResource(R.string.visit_phone)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("${tag}_phone"))
}

/** On the business page: gift cards, packages, classes, shared places, opinions, arriving and codes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VisitExtras(deps: AppDeps, business: PublicBusiness, go: (Route) -> Unit) {
    var open by remember { mutableStateOf("") }
    LaunchedEffect(business.slug) { runCatching { deps.booker.recordView(business.slug) } }
    val hasClasses = business.services.any { it.capacity > 1 }
    BorderCard(Modifier.fillMaxWidth().testTag("visit_extras")) {
        Text(stringResource(R.string.visit_more), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (business.giftCardAmounts.isNotEmpty()) FilterChip(false, { open = "gift" }, label = { Text(stringResource(R.string.visit_gift)) }, modifier = Modifier.testTag("visit_gift"))
            if (business.sellPackages && business.packages.isNotEmpty()) FilterChip(false, { open = "packages" }, label = { Text(stringResource(R.string.visit_packages)) }, modifier = Modifier.testTag("visit_packages"))
            if (hasClasses) FilterChip(false, { open = "classes" }, label = { Text(stringResource(R.string.visit_classes)) }, modifier = Modifier.testTag("visit_classes"))
            FilterChip(false, { open = "soonest" }, label = { Text(stringResource(R.string.visit_soonest)) }, modifier = Modifier.testTag("visit_soonest"))
            FilterChip(false, { open = "spots" }, label = { Text(stringResource(R.string.visit_spots)) }, modifier = Modifier.testTag("visit_spots"))
            if (business.ratingCount > 0) FilterChip(false, { open = "reviews" }, label = { Text(stringResource(R.string.visit_reviews)) }, modifier = Modifier.testTag("visit_reviews"))
            FilterChip(false, { open = "checkin" }, label = { Text(stringResource(R.string.visit_checkin)) }, modifier = Modifier.testTag("visit_checkin"))
            FilterChip(false, { open = "code" }, label = { Text(stringResource(R.string.visit_code)) }, modifier = Modifier.testTag("visit_code"))
        }
    }
    val close = { open = "" }
    when (open) {
        "gift" -> GiftCardDialog(deps, business, close)
        "packages" -> PackagesDialog(deps, business, close)
        "classes" -> ClassesDialog(deps, business, go, close)
        "soonest" -> SoonestDialog(deps, business, go, close)
        "spots" -> SpotsDialog(deps, business, close)
        "reviews" -> ReviewsPageDialog(deps, business, close)
        "checkin" -> CheckInDialog(deps, business, close)
        "code" -> CodeDialog(deps, business, go, close)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GiftCardDialog(deps: AppDeps, business: PublicBusiness, onDismiss: () -> Unit) {
    var amount by remember { mutableStateOf(business.giftCardAmounts.first()) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var recipient by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var bought by remember { mutableStateOf<String?>(null) }
    var check by remember { mutableStateOf("") }
    var balance by remember { mutableStateOf<GiftCardBalance?>(null) }
    var toPhone by remember { mutableStateOf("") }
    var deliverDay by remember { mutableStateOf("") }
    val act = rememberAct()
    val cur = business.currency
    VisitDialog(stringResource(R.string.visit_gift), "gift_dialog", onDismiss) {
        val code = bought
        if (code != null) {
            Text(stringResource(R.string.gift_bought, code), fontWeight = FontWeight.Bold, modifier = Modifier.testTag("gift_code"))
            TextButton(onClick = { deps.onShare(code) }) { Text(stringResource(R.string.share)) }
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                business.giftCardAmounts.forEach { a -> FilterChip(amount == a, { amount = a }, label = { Text(Money.format(a, cur)) }) }
            }
            BuyerFields(name, phone, { name = it }, { phone = it }, "gift")
            OutlinedTextField(recipient, { recipient = it.take(120) }, label = { Text(stringResource(R.string.gift_recipient)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(message, { message = it.take(300) }, label = { Text(stringResource(R.string.gift_message)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(toPhone, { toPhone = it.take(32) }, label = { Text(stringResource(R.string.gift_recipient_phone)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("gift_to_phone"))
            OutlinedTextField(deliverDay, { deliverDay = it.take(10) }, label = { Text(stringResource(R.string.gift_deliver_day)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("gift_deliver_day"))
            val deliverAt = typedInstant(deliverDay, "09:00", business.timezone)
            Button(
                onClick = {
                    act {
                        bought = deps.booker.buyGiftCard(
                            business.slug, amount, CustomerInput(name.trim(), phone.trim()), recipient.trim(), message.trim(),
                            toPhone.trim().ifBlank { null }, deliverAt.takeIf { toPhone.isNotBlank() },
                        ).code
                    }
                },
                enabled = name.isNotBlank() && phone.count(Char::isDigit) >= 6 && (deliverDay.isBlank() || deliverAt != null),
                modifier = Modifier.fillMaxWidth().testTag("gift_buy"),
            ) { Text(stringResource(R.string.gift_buy, Money.format(amount, cur))) }
            Text(stringResource(R.string.simulated_payment), style = MaterialTheme.typography.bodySmall)
        }
        HorizontalDivider()
        GroupLabel(stringResource(R.string.gift_check))
        OutlinedTextField(check, { check = it.take(30) }, label = { Text(stringResource(R.string.gift_code_field)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("gift_check_code"))
        TextButton(onClick = { act { balance = deps.booker.checkGiftCard(business.slug, check.trim()) } }, enabled = check.isNotBlank(), modifier = Modifier.testTag("gift_check")) {
            Text(stringResource(R.string.gift_check_button))
        }
        balance?.let { b ->
            Text(
                if (b.usable) stringResource(R.string.gift_balance, Money.format(b.balanceMinor, b.currency)) else stringResource(R.string.gift_not_usable),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("gift_balance"),
            )
        }
    }
}

@Composable
private fun PackagesDialog(deps: AppDeps, business: PublicBusiness, onDismiss: () -> Unit) {
    var chosen by remember { mutableStateOf<Int?>(null) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var done by remember { mutableStateOf<String?>(null) }
    var gift by remember { mutableStateOf(false) }
    var giftName by remember { mutableStateOf("") }
    var giftPhone by remember { mutableStateOf("") }
    var giftNote by remember { mutableStateOf("") }
    val act = rememberAct()
    val cur = business.currency
    VisitDialog(stringResource(R.string.visit_packages), "packages_dialog", onDismiss) {
        done?.let { Text(it, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("package_bought")) }
        val boughtText = stringResource(R.string.package_bought)
        business.packages.forEach { p ->
            BorderCard(onClick = { chosen = p.id }, modifier = Modifier.testTag("package_${p.id}")) {
                Text("${p.name} · ${Money.format(p.priceMinor, cur)}", fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.visit_package_line, p.sessions, p.serviceNames.joinToString(", ")), style = MaterialTheme.typography.bodySmall)
                p.validDays?.let { Text(stringResource(R.string.visit_package_days, it), style = MaterialTheme.typography.bodySmall) }
                if (chosen == p.id) Tag(stringResource(R.string.package_chosen), Tone.BRAND)
            }
        }
        if (chosen != null && done == null) {
            BuyerFields(name, phone, { name = it }, { phone = it }, "package")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(gift, { gift = it }, modifier = Modifier.testTag("package_gift"))
                Text(stringResource(R.string.package_is_gift), modifier = Modifier.padding(start = 8.dp))
            }
            if (gift) {
                OutlinedTextField(giftName, { giftName = it.take(120) }, label = { Text(stringResource(R.string.package_gift_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("package_gift_name"))
                OutlinedTextField(giftPhone, { giftPhone = it.take(32) }, label = { Text(stringResource(R.string.package_gift_phone)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("package_gift_phone"))
                OutlinedTextField(giftNote, { giftNote = it.take(300) }, label = { Text(stringResource(R.string.gift_message)) }, modifier = Modifier.fillMaxWidth())
            }
            Button(
                onClick = {
                    val id = chosen ?: return@Button
                    act {
                        val to = if (gift) CustomerInput(giftName.trim(), giftPhone.trim()) else null
                        val bought = deps.booker.buyPackage(business.slug, id, CustomerInput(name.trim(), phone.trim()), to, if (gift) giftNote.trim() else "")
                        done = boughtText.format(bought.name, bought.sessionsLeft)
                    }
                },
                enabled = name.isNotBlank() && phone.count(Char::isDigit) >= 6 && (!gift || giftName.isNotBlank() && giftPhone.count(Char::isDigit) >= 6),
                modifier = Modifier.fillMaxWidth().testTag("package_buy"),
            ) { Text(stringResource(R.string.package_buy)) }
            Text(stringResource(R.string.simulated_payment), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ClassesDialog(deps: AppDeps, business: PublicBusiness, go: (Route) -> Unit, onDismiss: () -> Unit) {
    val loaded = rememberLoad(business.slug) { deps.booker.classes(business.slug) }
    VisitDialog(stringResource(R.string.visit_classes), "classes_dialog", onDismiss) {
        Loading(loaded) { list ->
            if (list.isEmpty()) Text(stringResource(R.string.classes_empty), style = MaterialTheme.typography.bodySmall)
            list.forEach { c ->
                BorderCard(onClick = { onDismiss(); go(Route.Book(business.slug, c.serviceId)) }, modifier = Modifier.testTag("class_time")) {
                    Text("${dayAndTime(c.startsAt, business.timezone)} · ${c.serviceName}", fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.class_line, c.resourceName, c.seatsLeft, Money.format(c.priceMinor, business.currency)), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoonestDialog(deps: AppDeps, business: PublicBusiness, go: (Route) -> Unit, onDismiss: () -> Unit) {
    var serviceId by remember { mutableStateOf<Int?>(null) }
    val loaded = rememberLoad(serviceId) { serviceId?.let { deps.booker.soonestByPro(business.slug, it) }.orEmpty() }
    VisitDialog(stringResource(R.string.visit_soonest), "soonest_dialog", onDismiss) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            business.services.forEach { s -> FilterChip(serviceId == s.id, { serviceId = s.id }, label = { Text(s.name) }, modifier = Modifier.testTag("soonest_service_${s.id}")) }
        }
        val chosen = serviceId
        if (chosen != null) {
            Loading(loaded) { list ->
                list.forEach { p ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("soonest_pro_${p.resourceId}")) {
                        Text(p.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(p.startsAt?.let { dayAndTime(it, business.timezone) } ?: stringResource(R.string.soonest_none), style = MaterialTheme.typography.bodySmall)
                    }
                }
                TextButton(onClick = { onDismiss(); go(Route.Book(business.slug, chosen)) }) { Text(stringResource(R.string.visit_book)) }
            }
        }
    }
}

@Composable
private fun SpotsDialog(deps: AppDeps, business: PublicBusiness, onDismiss: () -> Unit) {
    val loaded = rememberLoad(business.slug) { deps.booker.openSpots(business.slug) }
    VisitDialog(stringResource(R.string.visit_spots), "spots_dialog", onDismiss) {
        Text(stringResource(R.string.spots_note), style = MaterialTheme.typography.bodySmall)
        Loading(loaded) { list ->
            if (list.isEmpty()) Text(stringResource(R.string.spots_empty), style = MaterialTheme.typography.bodySmall)
            list.forEach { s ->
                BorderCard {
                    Text("${dayAndTime(s.startsAt, business.timezone)} · ${s.serviceName}", fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.spots_line, s.spots, s.resourceName), style = MaterialTheme.typography.bodySmall)
                    if (s.note.isNotBlank()) Text(s.note, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewsPageDialog(deps: AppDeps, business: PublicBusiness, onDismiss: () -> Unit) {
    var sort by remember { mutableStateOf(ReviewSort.NEWEST) }
    var stars by remember { mutableStateOf<Int?>(null) }
    val items = remember { mutableStateListOf<ReviewPageItem>() }
    var next by remember { mutableStateOf<Int?>(0) }
    var average by remember { mutableStateOf<Double?>(null) }
    var count by remember { mutableIntStateOf(0) }
    val act = rememberAct()
    fun load(offset: Int) {
        act {
            val page = deps.booker.reviewsPage(business.slug, offset, sort, stars)
            if (offset == 0) items.clear()
            items += page.reviews
            next = page.nextOffset
            average = page.ratingAverage
            count = page.ratingCount
        }
    }
    LaunchedEffect(sort, stars) { load(0) }
    VisitDialog(stringResource(R.string.visit_reviews), "reviews_dialog", onDismiss) {
        average?.let { Text(stringResource(R.string.reviews_average, "%.1f".format(it), count), fontWeight = FontWeight.Bold) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(sort == ReviewSort.NEWEST, { sort = ReviewSort.NEWEST }, label = { Text(stringResource(R.string.reviews_newest)) })
            FilterChip(sort == ReviewSort.BEST, { sort = ReviewSort.BEST }, label = { Text(stringResource(R.string.reviews_best)) })
            FilterChip(sort == ReviewSort.WORST, { sort = ReviewSort.WORST }, label = { Text(stringResource(R.string.reviews_worst)) })
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(stars == null, { stars = null }, label = { Text(stringResource(R.string.reviews_all_stars)) })
            (5 downTo 1).forEach { n -> FilterChip(stars == n, { stars = n }, label = { Text("$n★") }) }
        }
        items.forEach { r ->
            Column(Modifier.testTag("review_item")) {
                Text("${"★".repeat(r.rating)} · ${r.firstName} · ${day(r.createdAt.atZone(business.timezone).toLocalDate())}", style = MaterialTheme.typography.labelMedium)
                if (r.comment.isNotBlank()) Text(r.comment, style = MaterialTheme.typography.bodySmall)
                if (r.reply.isNotBlank()) Text(stringResource(R.string.reviews_reply, r.reply), style = MaterialTheme.typography.bodySmall)
            }
        }
        next?.takeIf { it > 0 }?.let { offset -> TextButton(onClick = { load(offset) }) { Text(stringResource(R.string.reviews_more)) } }
    }
}

@Composable
private fun CheckInDialog(deps: AppDeps, business: PublicBusiness, onDismiss: () -> Unit) {
    var phone by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var done by remember { mutableStateOf<String?>(null) }
    val act = rememberAct()
    val welcome = stringResource(R.string.checkin_done)
    VisitDialog(stringResource(R.string.visit_checkin), "checkin_dialog", onDismiss) {
        val message = done
        if (message != null) {
            Text(message, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("checkin_done"))
        } else {
            Text(stringResource(R.string.checkin_note), style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(phone, { phone = it.take(40) }, label = { Text(stringResource(R.string.visit_phone)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("checkin_phone"))
            OutlinedTextField(code, { code = it.take(8) }, label = { Text(stringResource(R.string.checkin_code)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = {
                    act {
                        val c = deps.booker.checkIn(business.slug, phone.trim().ifBlank { null }, code.trim())
                        done = welcome.format(c.firstName, time(c.startsAt, business.timezone), c.serviceName)
                    }
                },
                enabled = phone.count(Char::isDigit) >= 6 || code.isNotBlank(),
                modifier = Modifier.fillMaxWidth().testTag("checkin_send"),
            ) { Text(stringResource(R.string.checkin_button)) }
        }
    }
}

@Composable
private fun CodeDialog(deps: AppDeps, business: PublicBusiness, go: (Route) -> Unit, onDismiss: () -> Unit) {
    var code by remember { mutableStateOf("") }
    var quote by remember { mutableStateOf<PublicQuote?>(null) }
    val act = rememberAct()
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    VisitDialog(stringResource(R.string.visit_code), "code_dialog", onDismiss) {
        Text(stringResource(R.string.code_note), style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(code, { code = it.uppercase().take(16) }, label = { Text(stringResource(R.string.gift_code_field)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("code_field"))
        Button(
            onClick = {
                val typed = code.trim()
                act {
                    if (typed.startsWith("P")) {
                        quote = deps.booker.publicQuote(typed)
                    } else {
                        val link = deps.booker.link(typed)
                        if (link.used) {
                            snackbar.showSnackbar(context.getString(R.string.link_already_used))
                        } else {
                            PendingLinks.remember(link.businessSlug, typed, link.serviceId)
                            onDismiss()
                            go(link.serviceId?.let { Route.Book(link.businessSlug, it) } ?: Route.BusinessPage(link.businessSlug))
                        }
                    }
                }
            },
            enabled = code.trim().length >= 4,
            modifier = Modifier.fillMaxWidth().testTag("code_open"),
        ) { Text(stringResource(R.string.code_open)) }
        quote?.let { q ->
            HorizontalDivider()
            Text(stringResource(R.string.quote_for, q.customerName), fontWeight = FontWeight.Bold, modifier = Modifier.testTag("public_quote"))
            q.items.forEach { Text("${it.name} · ${Money.format(it.priceMinor, q.currency)}", style = MaterialTheme.typography.bodySmall) }
            Text(stringResource(R.string.quote_total, Money.format(q.totalMinor, q.currency)), fontWeight = FontWeight.Bold)
            q.validUntil?.let { Text(stringResource(R.string.quote_valid_until, day(it)), style = MaterialTheme.typography.bodySmall) }
            if (q.note.isNotBlank()) Text(q.note, style = MaterialTheme.typography.bodySmall)
            q.items.firstOrNull { it.serviceId != null }?.serviceId?.let { id ->
                TextButton(onClick = { onDismiss(); go(Route.Book(q.businessSlug, id)) }) { Text(stringResource(R.string.visit_book)) }
            }
        }
    }
}

/** On the customer's booking: a note, running late, reminders, how to reach them, others, places and a photo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MyBookingVisit(deps: AppDeps, token: String, booking: MyBooking, act: (suspend () -> MyBooking) -> Unit) {
    var note by remember(booking.note) { mutableStateOf(booking.note) }
    var spots by remember(booking.openSpots) { mutableIntStateOf(booking.openSpots) }
    var spotsNote by remember(booking.openNote) { mutableStateOf(booking.openNote) }
    var showOthers by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val zone = booking.timezone ?: java.time.ZoneId.systemDefault()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            act {
                val type = context.contentResolver.getType(uri) ?: "image/jpeg"
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IllegalArgumentException("unreadable")
                deps.booker.addBookingPhoto(token, type, bytes)
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().testTag("my_booking_visit")) {
        if (booking.status.active) {
            booking.lateMinutes?.let { Tag(stringResource(R.string.late_told, it), Tone.WARN, modifier = Modifier.testTag("late_told")) }
            Text(stringResource(R.string.late_title), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15, 30).forEach { m -> FilterChip(booking.lateMinutes == m, { act { deps.booker.runningLate(token, m) } }, label = { Text("$m min") }, modifier = Modifier.testTag("late_$m")) }
            }
        }
        OutlinedTextField(note, { note = it.take(500) }, label = { Text(stringResource(R.string.my_note)) }, modifier = Modifier.fillMaxWidth().testTag("my_note"))
        if (note != booking.note) TextButton(onClick = { act { deps.booker.setBookingNote(token, note.trim()) } }, modifier = Modifier.testTag("my_note_save")) { Text(stringResource(R.string.save)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(booking.messagesOff, { off -> act { deps.booker.setMessagesOff(token, off) } }, modifier = Modifier.testTag("messages_off"))
            Text(stringResource(R.string.messages_off), modifier = Modifier.padding(start = 8.dp))
        }
        Text(stringResource(R.string.contact_title), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("whatsapp" to R.string.contact_pref_whatsapp, "llamada" to R.string.contact_pref_call, "sms" to R.string.contact_sms, "email" to R.string.contact_email).forEach { (key, label) ->
                FilterChip(booking.contactPreference == key, { act { deps.booker.setContactPreference(token, if (booking.contactPreference == key) "" else key) } }, label = { Text(stringResource(label)) }, modifier = Modifier.testTag("contact_$key"))
            }
        }
        if (booking.seats > 1 && booking.status.active) {
            Text(stringResource(R.string.share_spots_title), style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { if (spots > 0) spots-- }, enabled = spots > 0) { Text("−") }
                Text("$spots")
                TextButton(onClick = { if (spots < booking.seats - 1) spots++ }, enabled = spots < booking.seats - 1) { Text("+") }
            }
            OutlinedTextField(spotsNote, { spotsNote = it.take(200) }, label = { Text(stringResource(R.string.quote_note)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { act { deps.booker.shareSpots(token, spots, spotsNote.trim()) } }) { Text(stringResource(R.string.share_spots_save)) }
        }
        TextButton(onClick = { picker.launch("image/*") }, modifier = Modifier.testTag("booking_photo")) {
            Text(if (booking.photos > 0) stringResource(R.string.photo_added, booking.photos) else stringResource(R.string.photo_add))
        }
        TextButton(onClick = { showOthers = !showOthers }, modifier = Modifier.testTag("others_toggle")) { Text(stringResource(R.string.others_title)) }
        if (showOthers) {
            val others = rememberLoad(token) { deps.booker.otherBookings(token) }
            Loading(others) { list ->
                if (list.isEmpty()) Text(stringResource(R.string.others_empty), style = MaterialTheme.typography.bodySmall)
                list.forEach { Text("${dayAndTime(it.startsAt, zone)} · ${it.serviceName} · ${statusLabel(it.status)}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("other_booking")) }
            }
        }
    }
}
