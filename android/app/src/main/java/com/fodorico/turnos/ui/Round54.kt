@file:OptIn(ExperimentalLayoutApi::class)

package com.fodorico.turnos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.fodorico.turnos.R
import com.fodorico.turnos.data.Panel
import com.fodorico.turnos.domain.Booking
import com.fodorico.turnos.domain.BookingStatus
import com.fodorico.turnos.domain.ClubFlags
import com.fodorico.turnos.domain.CustomerInput
import com.fodorico.turnos.domain.MembershipPlanItem
import com.fodorico.turnos.domain.Money
import com.fodorico.turnos.domain.MyBooking
import com.fodorico.turnos.domain.PopularHour
import com.fodorico.turnos.domain.PublicBusiness
import com.fodorico.turnos.domain.PublicService
import com.fodorico.turnos.domain.QueueEntryItem
import com.fodorico.turnos.domain.QueuePlace
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.launch

/** The line's number, the wait and the priority, under the place. */
@Composable
fun QueueExtras(place: QueuePlace) {
    if (place.number > 0) {
        Text(stringResource(R.string.queue_number, place.number), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.testTag("queue_number"))
    }
    if (place.waiting && place.waitMinutes > 0) {
        Text(stringResource(R.string.queue_wait, place.waitMinutes), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("queue_wait"))
    }
    if (place.preferential) Tag(stringResource(R.string.queue_preferential_tag), Tone.BRAND, modifier = Modifier.testTag("queue_preferential_tag"))
}

/** On the business page: walk-in days, the fees, the plans and the busiest hours. */
@Composable
fun BusinessClub(deps: AppDeps, business: PublicBusiness) {
    if (business.walkInWeekdays.isNotEmpty()) {
        val days = business.walkInWeekdays.map { weekdayName(it) }.joinToString(", ")
        Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().testTag("business_walk_in")) {
            Text(stringResource(R.string.walk_in_days, days), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
        }
    }
    FeeNote(business)
    if (business.hasPlans) PlansSection(deps, business)
    PopularTimes(deps, business.slug)
}

/** The business's fees for cancelling late and not coming, when it has them. */
@Composable
fun FeeNote(business: PublicBusiness) {
    val parts = buildList {
        if (business.lateCancelFeeMinor > 0 && business.lateCancelHours > 0) {
            add(stringResource(R.string.fee_late_cancel, business.lateCancelHours, Money.format(business.lateCancelFeeMinor, business.currency)))
        }
        if (business.noShowFeeMinor > 0) add(stringResource(R.string.fee_no_show, Money.format(business.noShowFeeMinor, business.currency)))
    }
    if (parts.isNotEmpty()) {
        Text(parts.joinToString(" "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("business_fees"))
    }
}

@Composable
private fun PlansSection(deps: AppDeps, business: PublicBusiness) {
    var plans by remember { mutableStateOf<List<MembershipPlanItem>>(emptyList()) }
    LaunchedEffect(business.slug) { plans = runCatching { deps.booker.plans(business.slug) }.getOrDefault(emptyList()) }
    if (plans.isEmpty()) return
    Text(stringResource(R.string.plans_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
    plans.forEach { plan -> PlanCard(deps, business, plan) }
}

@Composable
private fun PlanCard(deps: AppDeps, business: PublicBusiness, plan: MembershipPlanItem) {
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val me = remember { deps.savedCustomer() }
    var open by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(me?.fullName.orEmpty()) }
    var phone by remember { mutableStateOf(me?.phone.orEmpty()) }
    var joined by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    BorderCard(Modifier.fillMaxWidth().testTag("plan_card")) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(plan.name, style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.plan_per_month, Money.format(plan.priceMinor, plan.currency)), style = MaterialTheme.typography.titleSmall)
        }
        if (plan.description.isNotBlank()) Text(plan.description, style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (plan.discountPercent > 0) Tag(stringResource(R.string.plan_discount, plan.discountPercent), Tone.OK)
            if (plan.includedPerMonth > 0) Tag(stringResource(R.string.plan_included, plan.includedPerMonth), Tone.BRAND)
        }
        val done = joined
        when {
            done != null -> Text(stringResource(R.string.plan_joined, done), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("plan_joined"))
            !open -> OutlinedButton(onClick = { open = true }, modifier = Modifier.testTag("plan_open")) { Text(stringResource(R.string.plan_join_open, plan.name)) }
            else -> {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.queue_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("plan_name"))
                OutlinedTextField(phone, { phone = it }, label = { Text(stringResource(R.string.plan_phone)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("plan_phone"))
                Button(
                    onClick = {
                        busy = true
                        scope.launch {
                            try {
                                joined = deps.booker.joinPlan(business.slug, plan.id, CustomerInput(name.trim(), phone.trim()))
                            } catch (e: Exception) {
                                snackbar.showSnackbar(errorMessage(context, e))
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = !busy && name.isNotBlank() && phone.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().testTag("plan_join"),
                ) { Text(stringResource(R.string.plan_join)) }
            }
        }
    }
}

@Composable
private fun PopularTimes(deps: AppDeps, slug: String) {
    var open by remember { mutableStateOf(false) }
    var rows by remember { mutableStateOf<List<PopularHour>?>(null) }
    LaunchedEffect(open) { if (open && rows == null) rows = runCatching { deps.booker.popularTimes(slug) }.getOrDefault(emptyList()) }
    TextButton(onClick = { open = !open }, modifier = Modifier.testTag("popular_times")) { Text(stringResource(R.string.popular_times)) }
    if (open) {
        val list = rows.orEmpty()
        if (list.isEmpty()) {
            Text(stringResource(R.string.popular_none), style = MaterialTheme.typography.bodySmall)
        } else {
            list.forEach { row ->
                Text("${weekdayName(row.weekday)}: ${row.hours.joinToString(", ") { "%02d:00".format(it) }}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("popular_row"))
            }
            Text(stringResource(R.string.popular_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** On the booking form: what to bring and that the service is only for members. */
@Composable
fun ServiceClubNotes(service: PublicService) {
    if (service.prepareText.isNotBlank()) {
        Text(stringResource(R.string.prepare_note, service.prepareText), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("book_prepare"))
    }
    if (service.membersOnly) Tag(stringResource(R.string.members_only), Tone.WARN, modifier = Modifier.testTag("book_members_only"))
}

/** On the customer's booking: their plan, what they owe, the fee to cancel now, on the way and their data. */
@Composable
fun MyBookingClub(deps: AppDeps, token: String, booking: MyBooking, act: (suspend () -> MyBooking) -> Unit) {
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    if (booking.prepareText.isNotBlank()) {
        Text(stringResource(R.string.prepare_note, booking.prepareText), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("booking_prepare"))
    }
    if (booking.membershipName.isNotBlank()) {
        Text(
            if (booking.includedLeft > 0) stringResource(R.string.booking_plan_left, booking.membershipName, booking.includedLeft) else stringResource(R.string.booking_plan, booking.membershipName),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag("booking_plan"),
        )
    }
    if (booking.debtMinor > 0) {
        Text(stringResource(R.string.booking_debt, Money.format(booking.debtMinor, booking.currency)), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("booking_debt"))
    }
    if (booking.cancelFeeMinor > 0) {
        Text(stringResource(R.string.booking_cancel_fee, Money.format(booking.cancelFeeMinor, booking.currency)), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("booking_cancel_fee"))
    }
    if (booking.accessNeed.isNotBlank()) Text(stringResource(R.string.booking_access, booking.accessNeed), style = MaterialTheme.typography.bodySmall)
    if (booking.status == BookingStatus.CONFIRMED && booking.arrivedAt == null) {
        if (booking.onTheWayAt != null) {
            Text(stringResource(R.string.on_the_way_done), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("booking_on_the_way_done"))
        } else {
            OutlinedButton(onClick = { act { deps.booker.onTheWay(token) } }, modifier = Modifier.testTag("booking_on_the_way")) { Text(stringResource(R.string.on_the_way)) }
        }
    }
    TextButton(onClick = {
        scope.launch {
            try {
                deps.onShare(deps.booker.myData(token))
            } catch (e: Exception) {
                snackbar.showSnackbar(errorMessage(context, e))
            }
        }
    }, modifier = Modifier.testTag("booking_my_data")) { Text(stringResource(R.string.my_data)) }
}

/** Marks on a booking in the panel: member, debt, on the way, access need, past the tolerance. */
@Composable
fun ClubTags(booking: Booking, flags: ClubFlags, toleranceMinutes: Int, now: Instant) {
    val customerId = booking.customer.id
    val debt = flags.debts[customerId] ?: 0L
    val late = toleranceMinutes > 0 && booking.status == BookingStatus.CONFIRMED && booking.arrivedAt == null && booking.startedAt == null &&
        now.isAfter(booking.startsAt.plus(Duration.ofMinutes(toleranceMinutes.toLong())))
    val any = customerId in flags.members || debt > 0 || booking.onTheWayAt != null || booking.accessNeed.isNotBlank() || late
    if (!any) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("club_tags")) {
        if (customerId in flags.members) Tag(stringResource(R.string.tag_member), Tone.BRAND, modifier = Modifier.testTag("tag_member"))
        if (debt > 0) Tag(stringResource(R.string.tag_debt, Money.format(debt, booking.currency)), Tone.WARN, modifier = Modifier.testTag("tag_debt"))
        if (booking.onTheWayAt != null && booking.arrivedAt == null) Tag(stringResource(R.string.tag_on_the_way), Tone.OK, modifier = Modifier.testTag("tag_on_the_way"))
        if (booking.accessNeed.isNotBlank()) Tag(stringResource(R.string.tag_access, booking.accessNeed), modifier = Modifier.testTag("tag_access"))
        if (late) Tag(stringResource(R.string.tag_tolerance), Tone.DANGER, modifier = Modifier.testTag("tag_tolerance"))
    }
}

/** After the visit: the day to suggest for the next one, the service's rebook days later (or 4 weeks). */
@Composable
fun NextVisitNote(booking: Booking, rebookDays: Int, zone: ZoneId) {
    if (booking.status != BookingStatus.COMPLETED && booking.finishedAt == null) return
    val next = booking.startsAt.atZone(zone).toLocalDate().plusDays((if (rebookDays > 0) rebookDays else 28).toLong())
    Tag(stringResource(R.string.next_visit, day(next)), Tone.BRAND, modifier = Modifier.testTag("next_visit"))
}

/** The day's walk-in line in the panel, with calling the next one. */
@Composable
fun PanelQueueCard(panel: Panel) {
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf<List<QueueEntryItem>>(emptyList()) }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(tick) { entries = runCatching { panel.queueToday() }.getOrDefault(emptyList()) }
    if (entries.isEmpty()) return
    val calledText = stringResource(R.string.queue_called_next)
    BorderCard(Modifier.fillMaxWidth().testTag("panel_queue")) {
        Text(stringResource(R.string.panel_queue_title, entries.count { it.status == "waiting" }), style = MaterialTheme.typography.titleSmall)
        entries.take(5).forEachIndexed { index, entry ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${index + 1}. ${entry.name}", style = MaterialTheme.typography.bodyMedium)
                Tag(stringResource(R.string.queue_number, entry.number))
                if (entry.preferential) Tag(stringResource(R.string.queue_preferential_tag), Tone.BRAND)
                if (entry.status == "called") Tag(stringResource(R.string.queue_called_tag), Tone.OK)
            }
        }
        if (entries.any { it.status == "waiting" }) {
            Button(onClick = {
                scope.launch {
                    try {
                        panel.queueCallNext()
                        snackbar.showSnackbar(calledText)
                        tick++
                    } catch (e: Exception) {
                        snackbar.showSnackbar(errorMessage(context, e))
                    }
                }
            }, modifier = Modifier.testTag("panel_queue_next")) { Text(stringResource(R.string.queue_call_next)) }
        }
    }
}

/** The priority box when joining the line. */
@Composable
fun PreferentialBox(checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange).testTag("queue_preferential"),
    ) {
        Checkbox(checked, null)
        Text(stringResource(R.string.queue_preferential), style = MaterialTheme.typography.bodyMedium)
    }
}
