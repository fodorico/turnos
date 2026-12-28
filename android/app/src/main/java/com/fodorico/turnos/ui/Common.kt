@file:OptIn(ExperimentalLayoutApi::class)

package com.fodorico.turnos.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fodorico.turnos.R
import com.fodorico.turnos.data.TurnosException
import com.fodorico.turnos.data.remote.ServerUnreachable
import com.fodorico.turnos.domain.Money
import com.fodorico.turnos.domain.BookingStatus
import com.fodorico.turnos.domain.Slot
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Where screens show a short message, such as an error after a tap. */
val LocalSnackbar = staticCompositionLocalOf<SnackbarHostState> { error("no snackbar host") }

/** Work that has to outlive the screen that starts it, like a change that waits for Undo. */
val LocalAppScope = staticCompositionLocalOf<kotlinx.coroutines.CoroutineScope> { error("no app scope") }

/** The language the screens are shown in, set as the app draws. */
internal var shownLocale: Locale? = null

/** The app's language: the one picked on the start screen, or the phone's. */
fun appLocale(): Locale = (shownLocale ?: Locale.getDefault()).let { if (it.language in Languages.CODES) it else Locale.forLanguageTag("es-AR") }

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

private fun dayPattern(locale: Locale): String = when (locale.language) {
    "en" -> "EEEE, MMMM d"
    "pt" -> "EEEE, d 'de' MMMM"
    else -> "EEEE d 'de' MMMM"
}

fun time(instant: Instant, zone: ZoneId): String = timeFormat.format(instant.atZone(zone))

fun day(date: LocalDate): String = appLocale().let { DateTimeFormatter.ofPattern(dayPattern(it), it).format(date) }

fun dayAndTime(instant: Instant, zone: ZoneId): String = "${day(instant.atZone(zone).toLocalDate())}, ${time(instant, zone)}"

fun shortDay(date: LocalDate): String = DateTimeFormatter.ofPattern("EEE d", appLocale()).format(date)

fun shortDateTime(instant: Instant, zone: ZoneId): String {
    val pattern = if (appLocale().language == "en") "M/d HH:mm" else "d/M HH:mm"
    return DateTimeFormatter.ofPattern(pattern, appLocale()).format(instant.atZone(zone))
}

/** The languages the app speaks, and what the start screen calls them. */
object Languages {
    val CODES = listOf("es", "en", "pt")
    val NAMES = mapOf("" to null, "es" to "Español", "en" to "English", "pt" to "Português")
}

/** What went wrong, in words the person can act on. */
fun errorMessage(context: Context, error: Throwable): String {
    if (error is ServerUnreachable) return context.getString(R.string.error_unreachable)
    val code = (error as? TurnosException)?.code
    val id = when (code) {
        "slot_taken" -> R.string.error_slot_taken
        "overbook_off" -> R.string.error_overbook_off
        "overbook_full" -> R.string.error_overbook_full
        "not_pencilled" -> R.string.error_not_pencilled
        "not_cancelled" -> R.string.error_not_cancelled
        "already_started" -> R.string.error_already_started
        "too_much" -> R.string.error_too_much
        "poll_closed" -> R.string.error_poll_closed
        "already_received" -> R.string.error_already_received
        "already_paid" -> R.string.error_already_paid
        "link_expired" -> R.string.error_link_expired
        "invalid_family" -> R.string.error_invalid_family
        "no_change" -> R.string.error_no_change
        "invalid_hours" -> R.string.error_invalid_hours
        "unpaid_charges" -> R.string.error_unpaid_charges
        "too_soon_for_new" -> R.string.error_too_soon_for_new
        "new_customers_full" -> R.string.error_new_customers_full
        "slot_unavailable" -> R.string.error_slot_unavailable
        "too_late" -> R.string.error_too_late
        "not_active", "not_pending" -> R.string.error_not_active
        "invalid_credentials" -> R.string.error_invalid_credentials
        "too_many_attempts" -> R.string.error_too_many_attempts
        "too_many_requests" -> R.string.error_too_many_requests
        "not_now" -> R.string.error_not_now
        "email_taken" -> R.string.error_email_taken
        "business_not_found" -> R.string.error_business_not_found
        "booking_not_found" -> R.string.error_booking_not_found
        "payment_unavailable" -> R.string.error_payment_unavailable
        "invalid_transition" -> R.string.error_invalid_transition
        "customer_blocked" -> R.string.error_customer_blocked
        "missing_answer" -> R.string.error_missing_answer
        "forbidden" -> R.string.error_forbidden
        "already_reviewed" -> R.string.error_already_reviewed
        "invalid_coupon" -> R.string.error_invalid_coupon
        "invalid_gift_card" -> R.string.error_invalid_gift_card
        "no_package" -> R.string.error_no_package
        "code_taken" -> R.string.error_code_taken
        "class_full" -> R.string.error_class_full
        "no_recipients" -> R.string.error_no_recipients
        "no_reward" -> R.string.error_no_reward
        "no_resource" -> R.string.error_no_resource
        "invalid_extra" -> R.string.error_invalid_extra
        "full_payment_off" -> R.string.error_full_payment_off
        "cancelled" -> R.string.error_cancelled
        "nothing_due" -> R.string.error_nothing_due
        "too_many_no_shows" -> R.string.error_too_many_no_shows
        "too_many_bookings" -> R.string.error_too_many_bookings
        "online_paused" -> R.string.error_online_paused
        "day_full" -> R.string.error_day_full
        "day_not_offered" -> R.string.error_day_not_offered
        "new_customers_only" -> R.string.error_new_customers_only
        "returning_only" -> R.string.error_returning_only
        "too_many_moves" -> R.string.error_too_many_moves
        "email_required" -> R.string.error_email_required
        "address_required" -> R.string.error_address_required
        "note_required" -> R.string.error_note_required
        "one_per_day" -> R.string.error_one_per_day
        "coupon_used" -> R.string.error_coupon_used
        "coupon_first_visit" -> R.string.error_coupon_first_visit
        "coupon_min_price" -> R.string.error_coupon_min_price
        "coupon_weekday" -> R.string.error_coupon_weekday
        "business_day_full" -> R.string.error_business_day_full
        "week_limit" -> R.string.error_week_limit
        "month_limit" -> R.string.error_month_limit
        "too_soon" -> R.string.error_too_soon
        "members_only" -> R.string.error_members_only
        "needs_previous" -> R.string.error_needs_previous
        "coupon_tag" -> R.string.error_coupon_tag
        "service_once" -> R.string.error_service_once
        "coupon_not_started" -> R.string.error_coupon_not_started
        "gift_card_service" -> R.string.error_gift_card_service
        "business_week_limit" -> R.string.error_business_week_limit
        "service_upcoming" -> R.string.error_service_upcoming
        "no_proposal" -> R.string.error_no_proposal
        "reason_required" -> R.string.error_reason_required
        "document_required" -> R.string.error_document_required
        "too_many_seats" -> R.string.error_too_many_seats
        "code_required" -> R.string.error_code_required
        "policy_not_accepted" -> R.string.error_policy_not_accepted
        "out_of_stock" -> R.string.error_out_of_stock
        "product_inactive" -> R.string.error_product_inactive
        "extra_time_class" -> R.string.error_extra_time_class
        "one_seat" -> R.string.error_one_seat
        "package_one_seat" -> R.string.error_package_one_seat
        else -> if ((error as? TurnosException)?.status == 422) R.string.error_invalid else null
    }
    return if (id != null) context.getString(id) else context.getString(R.string.error_generic, code ?: error.javaClass.simpleName)
}

@Composable
fun statusLabel(status: BookingStatus): String = stringResource(
    when (status) {
        BookingStatus.PENDING_APPROVAL -> R.string.status_pending_approval
        BookingStatus.PENDING_DEPOSIT -> R.string.status_pending_deposit
        BookingStatus.CONFIRMED -> R.string.status_confirmed
        BookingStatus.CANCELLED -> R.string.status_cancelled
        BookingStatus.EXPIRED -> R.string.status_expired
        BookingStatus.COMPLETED -> R.string.status_completed
        BookingStatus.NO_SHOW -> R.string.status_no_show
    },
)

/** Something read from the server or the demo, and how to read it again. */
sealed interface Load<out T> {
    data object Loading : Load<Nothing>

    data class Ready<T>(val value: T) : Load<T>

    data class Failed(val error: Throwable) : Load<Nothing>
}

class Loaded<T>(val state: Load<T>, val reload: () -> Unit)

/** Runs [load] when [keys] change or on reload, keeping the last value shown while it reloads. */
@Composable
fun <T> rememberLoad(vararg keys: Any?, load: suspend () -> T): Loaded<T> {
    var tick by remember { mutableIntStateOf(0) }
    var state by remember(*keys) { mutableStateOf<Load<T>>(Load.Loading) }
    LaunchedEffect(*keys, tick) {
        state = try {
            Load.Ready(load())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Load.Failed(e)
        }
    }
    return Loaded(state) { tick++ }
}

/** Shows a spinner while loading and the error with a retry when it failed. */
@Composable
fun <T> Loading(loaded: Loaded<T>, content: @Composable (T) -> Unit) {
    when (val state = loaded.state) {
        Load.Loading -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is Load.Failed -> Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(errorMessage(androidx.compose.ui.platform.LocalContext.current, state.error))
            Button(onClick = loaded.reload) { Text(stringResource(R.string.retry)) }
        }
        is Load.Ready<*> -> {
            @Suppress("UNCHECKED_CAST")
            content((state as Load.Ready<T>).value)
        }
    }
}

/** A day with arrows to the one before and after; never before [first]. */
@Composable
fun DayBar(date: LocalDate, onChange: (LocalDate) -> Unit, first: LocalDate? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = { onChange(date.minusDays(1)) }, enabled = first == null || date > first) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_day))
        }
        Text(day(date).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        IconButton(onClick = { onChange(date.plusDays(1)) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_day))
        }
    }
}

/** The next [count] days from [from] in a row that scrolls sideways: the weekday (or today,
 * tomorrow) over the day of the month. The chosen one stays in view. */
@Composable
fun DayChips(from: LocalDate, count: Int, selected: LocalDate, full: Set<LocalDate> = emptySet(), few: Set<LocalDate> = emptySet(), onSelect: (LocalDate) -> Unit) {
    val days = (0 until count).map { from.plusDays(it.toLong()) }
    val state = rememberLazyListState()
    LaunchedEffect(selected) {
        val index = days.indexOf(selected)
        if (index > 0) state.animateScrollToItem(maxOf(0, index - 1))
    }
    val todayLabel = stringResource(R.string.today)
    val tomorrowLabel = stringResource(R.string.tomorrow)
    val fullLabel = stringResource(R.string.day_full)
    val fewLabel = stringResource(R.string.day_few)
    LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 2.dp)) {
        items(days) { date ->
            val chosen = date == selected
            // A day with nothing free reads faded and says so; it still opens, for the waitlist.
            val none = date in full && !chosen
            val top = when (date) {
                from -> todayLabel
                from.plusDays(1) -> tomorrowLabel
                else -> DateTimeFormatter.ofPattern("EEE", appLocale()).format(date).trimEnd('.')
            }
            val colors = MaterialTheme.colorScheme
            Surface(
                onClick = { onSelect(date) },
                shape = RoundedCornerShape(14.dp),
                color = if (chosen) colors.primary else colors.surfaceContainerHighest,
                contentColor = if (chosen) colors.onPrimary else colors.onSurface,
                border = if (chosen) null else BorderStroke(1.dp, colors.outlineVariant),
                modifier = Modifier.widthIn(min = 58.dp).alpha(if (none) 0.45f else 1f).semantics { this.selected = chosen }.testTag("day_$date"),
            ) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        top.uppercase(appLocale()),
                        style = SectionLabel,
                        color = if (chosen) colors.onPrimary.copy(alpha = 0.85f) else colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (date in full) fullLabel else if (date in few) fewLabel else DateTimeFormatter.ofPattern("MMM", appLocale()).format(date).trimEnd('.'),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (chosen) colors.onPrimary.copy(alpha = 0.85f) else colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Free start times to pick one. */
/** How many people a group class booking is for, 1 to the class's capacity (10 at most). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeatsPicker(capacity: Int, seats: Int, onChange: (Int) -> Unit) {
    Text(stringResource(R.string.seats_title), style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..minOf(capacity, 10)).forEach { count ->
            FilterChip(
                selected = count == seats,
                onClick = { onChange(count) },
                label = { Text(if (count == 1) stringResource(R.string.seats_one) else stringResource(R.string.seats_many, count)) },
                modifier = Modifier.testTag("seats_$count"),
            )
        }
    }
}

/** Free start times to pick one, grouped by morning, afternoon and night. */
@Composable
fun SlotChips(slots: List<Slot>, zone: ZoneId, selected: Instant?, currency: String? = null, now: Instant? = null, onSelect: (Slot) -> Unit) {
    if (slots.isEmpty()) {
        Text(stringResource(R.string.no_slots), style = MaterialTheme.typography.bodyMedium)
        return
    }
    val parts = listOf(R.string.part_morning, R.string.part_afternoon, R.string.part_night)
    val groups = slots.groupBy { slot -> slot.startsAt.atZone(zone).hour.let { if (it < 12) 0 else if (it < 19) 1 else 2 } }
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        groups.keys.sorted().forEach { part ->
            val own = groups.getValue(part)
            GroupLabel("${stringResource(parts[part])} · ${own.size}")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                own.forEach { slot ->
                    val clock = time(slot.startsAt, zone)
                    val label = when (val left = slot.seatsLeft) {
                        null -> clock
                        1 -> stringResource(R.string.slot_one_seat, clock)
                        else -> stringResource(R.string.slot_seats, clock, left)
                    }.let { text ->
                        // With price rules, each time says what it costs.
                        val price = slot.priceMinor
                        if (currency != null && price != null) stringResource(R.string.slot_price, text, Money.format(price, currency)) else text
                    }.let { text ->
                        // A time that starts soon says how long until it does.
                        val soon = now?.let { com.fodorico.turnos.domain.BookingHelp.soonMinutes(slot.startsAt, it) }
                        if (soon != null) text + " · " + if (soon < 60) stringResource(R.string.slot_in_minutes, soon.toInt()) else stringResource(R.string.slot_in_hours, (soon / 60).toInt(), (soon % 60).toInt()) else text
                    }
                    FilterChip(
                        selected = slot.startsAt == selected,
                        onClick = { onSelect(slot) },
                        label = { Text(label) },
                        colors = chipColors,
                        modifier = Modifier.widthIn(min = 76.dp),
                    )
                }
            }
        }
    }
}
