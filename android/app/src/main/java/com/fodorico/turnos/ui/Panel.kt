@file:OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.fodorico.turnos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import com.fodorico.turnos.domain.HoursShape
import com.fodorico.turnos.domain.ServiceColors
import com.fodorico.turnos.domain.TodaySummary
import com.fodorico.turnos.domain.Week
import com.fodorico.turnos.domain.AgendaText
import com.fodorico.turnos.domain.ReviewReason
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import com.fodorico.turnos.domain.FaqItem
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.fodorico.turnos.R
import com.fodorico.turnos.data.Panel
import com.fodorico.turnos.data.TurnosException
import com.fodorico.turnos.domain.Block
import com.fodorico.turnos.domain.Booking
import com.fodorico.turnos.domain.BookingStatus
import com.fodorico.turnos.domain.Business
import com.fodorico.turnos.domain.BusinessSettings
import com.fodorico.turnos.domain.Contact
import com.fodorico.turnos.domain.CustomerInput
import com.fodorico.turnos.domain.DaySummary
import com.fodorico.turnos.domain.DepositKind
import com.fodorico.turnos.domain.HoursRange
import com.fodorico.turnos.domain.Money
import com.fodorico.turnos.domain.SpecialRange
import com.fodorico.turnos.domain.NoShowRule
import com.fodorico.turnos.domain.Profile
import com.fodorico.turnos.domain.Question
import com.fodorico.turnos.domain.Resource
import com.fodorico.turnos.domain.Service
import com.fodorico.turnos.domain.ServiceInput
import com.fodorico.turnos.domain.Slot
import com.fodorico.turnos.domain.Transitions
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private enum class Tab(val label: Int) {
    AGENDA(R.string.tab_agenda),
    CUSTOMERS(R.string.tab_customers),
    SERVICES(R.string.tab_services),
    RESOURCES(R.string.tab_resources),
    BUSINESS(R.string.tab_business),
}

/** The business's side: sign in on a server, then its agenda, services, resources and details. */
@Composable
fun PanelScreen(deps: AppDeps, back: () -> Unit) {
    val panel = deps.panel
    if (panel == null) {
        AccountScreen(deps)
        return
    }
    var tab by remember { mutableStateOf(Tab.AGENDA) }
    val business = rememberLoad(Unit) { panel.business() }
    val simple = LocalSimpleMode.current
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            Loading(business) { current ->
                when (tab) {
                    Tab.AGENDA -> Column(Modifier.fillMaxSize()) {
                        // Simple mode: what's left to start taking bookings, one tap from each step.
                        if (simple) SetupCard(panel, current, 0, onServices = { tab = Tab.SERVICES }, onHours = { tab = Tab.RESOURCES }, onBusiness = { tab = Tab.BUSINESS })
                        Box(Modifier.weight(1f)) { AgendaTab(deps, panel, current) }
                    }
                    Tab.CUSTOMERS -> CustomersTab(deps, panel, current)
                    Tab.SERVICES -> ServicesTab(panel, current)
                    Tab.RESOURCES -> ResourcesTab(panel, current.timezone)
                    Tab.BUSINESS -> BusinessTab(deps, panel, current, onChanged = business.reload, back = back)
                }
            }
        }
        NavigationBar {
            Tab.entries.forEach { item ->
                NavigationBarItem(
                    selected = tab == item,
                    onClick = { tab = item },
                    icon = {
                        Icon(
                            when (item) {
                                Tab.AGENDA -> Icons.Filled.DateRange
                                Tab.CUSTOMERS -> Icons.Filled.Face
                                Tab.SERVICES -> Icons.Filled.List
                                Tab.RESOURCES -> Icons.Filled.Person
                                Tab.BUSINESS -> Icons.Filled.Home
                            },
                            contentDescription = null,
                        )
                    },
                    label = { Text(stringResource(item.label)) },
                    modifier = Modifier.testTag("tab_${item.name.lowercase()}"),
                )
            }
        }
    }
}

@Composable
private fun AccountScreen(deps: AppDeps) {
    var signingUp by remember { mutableStateOf(false) }
    var businessName by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(if (signingUp) R.string.sign_up_title else R.string.sign_in_title), style = MaterialTheme.typography.headlineSmall)
        if (signingUp) {
            OutlinedTextField(businessName, { businessName = it }, label = { Text(stringResource(R.string.business_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.your_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        OutlinedTextField(
            email,
            { email = it },
            label = { Text(stringResource(R.string.email)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            password,
            { password = it },
            label = { Text(stringResource(R.string.password)) },
            supportingText = { if (signingUp) Text(stringResource(R.string.password_hint)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        val ready = email.contains('@') && if (signingUp) password.length >= 10 && businessName.isNotBlank() && name.isNotBlank() else password.isNotEmpty()
        Button(
            onClick = {
                sending = true
                scope.launch {
                    try {
                        if (signingUp) deps.onSignUp(businessName.trim(), name.trim(), email.trim(), password) else deps.onSignIn(email.trim(), password)
                    } catch (e: Exception) {
                        snackbar.showSnackbar(errorMessage(context, e))
                    } finally {
                        sending = false
                    }
                }
            },
            enabled = ready && !sending,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(if (signingUp) R.string.sign_up else R.string.sign_in)) }
        TextButton(onClick = { signingUp = !signingUp }) {
            Text(stringResource(if (signingUp) R.string.sign_in_switch else R.string.sign_up_switch))
        }
    }
}

@Composable
private fun AgendaTab(deps: AppDeps, panel: Panel, business: Business) {
    val zone = business.timezone
    var date by remember { mutableStateOf(LocalDate.now(deps.clock.withZone(zone))) }
    val day = rememberLoad(date) { panel.bookings(date) }
    // Someone who said they arrived since the last look: the team hears it with a snackbar.
    val arrivalSnackbar = LocalSnackbar.current
    val arrivedText = stringResource(R.string.agenda_arrived_now)
    var seenArrivals by remember(date) { mutableStateOf<Set<Int>?>(null) }
    LaunchedEffect(day.state) {
        val bookings = (day.state as? Load.Ready)?.value ?: return@LaunchedEffect
        if (date == LocalDate.now(deps.clock.withZone(zone))) deps.onTodaySeen(business.name, zone, TodaySummary.of(bookings, deps.clock.instant()))
        val arrived = bookings.filter { it.arrivedAt != null && it.status == BookingStatus.CONFIRMED }
        val before = seenArrivals
        seenArrivals = arrived.map { it.id }.toSet()
        if (before != null) arrived.filter { it.id !in before }.forEach { arrivalSnackbar.showSnackbar(arrivedText.format(it.customer.fullName)) }
    }
    var open by remember { mutableStateOf<Booking?>(null) }
    var adding by remember { mutableStateOf(false) }
    // A professional's agenda opens on their own resource; they can still see everyone's.
    val people = rememberLoad(Unit) { panel.resources().filter { it.active } to runCatching { panel.myResourceId() }.getOrNull() }
    var only by remember { mutableStateOf<Int?>(null) }
    var picked by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var weekView by remember { mutableStateOf(false) }
    var searchVersion by remember { mutableIntStateOf(0) }
    val searching = search.trim().length >= 2
    val results = rememberLoad(search.trim(), searchVersion) { if (searching) panel.searchBookings(search) else emptyList() }
    LaunchedEffect(people.state) {
        val mine = (people.state as? Load.Ready)?.value?.second
        if (mine != null && !picked) {
            only = mine
            picked = true
        }
    }
    // Pull down to read the day again; with a server, it also reads it again every minute, so new
    // online bookings and who arrived show up by themselves.
    val refreshScope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    if (!deps.demo) {
        LaunchedEffect(date) {
            while (true) {
                kotlinx.coroutines.delay(60_000)
                day.reload()
            }
        }
    }
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            refreshScope.launch {
                refreshing = true
                day.reload()
                searchVersion++
                kotlinx.coroutines.delay(600)
                refreshing = false
            }
        },
        modifier = Modifier.fillMaxSize().testTag("agenda_refresh"),
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(business.name, style = MaterialTheme.typography.headlineSmall)
            if (date == LocalDate.now(deps.clock.withZone(zone)) && !LocalSimpleMode.current) DelayChip(panel)
            OutlinedTextField(
                search,
                { search = it.take(80) },
                placeholder = { Text(stringResource(R.string.agenda_search)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().testTag("agenda_search"),
            )
            if (searching) {
                Loading(results) { found ->
                    if (found.isEmpty()) Text(stringResource(R.string.agenda_search_empty))
                    found.forEach { booking ->
                        Text(day(booking.startsAt.atZone(zone).toLocalDate()), style = MaterialTheme.typography.labelMedium)
                        BookingCard(booking, business) { open = booking }
                    }
                }
                Box(Modifier.padding(36.dp))
            } else {
            if (!LocalSimpleMode.current) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!weekView, { weekView = false }, label = { Text(stringResource(R.string.agenda_day_view)) }, modifier = Modifier.testTag("agenda_view_day"))
                FilterChip(weekView, { weekView = true }, label = { Text(stringResource(R.string.agenda_week_view)) }, modifier = Modifier.testTag("agenda_view_week"))
            }
            if (weekView) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { date = date.minusWeeks(1) }, modifier = Modifier.testTag("week_previous")) { Text("‹") }
                    Text(
                        stringResource(R.string.agenda_week_of, day(Week.start(date))),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { date = date.plusWeeks(1) }, modifier = Modifier.testTag("week_next")) { Text("›") }
                }
                val week = rememberLoad(Week.start(date)) { Week.days(date).map { it to panel.bookings(it) } }
                Loading(week) { days ->
                    days.forEach { (weekDay, all) ->
                        val bookings = all.filter { (only == null || it.resourceId == only) && it.status != BookingStatus.CANCELLED && it.status != BookingStatus.EXPIRED }
                        Card(
                            onClick = { date = weekDay; weekView = false },
                            modifier = Modifier.fillMaxWidth().testTag("agenda_week_day_$weekDay"),
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    stringResource(R.string.agenda_week_day, day(weekDay), bookings.size),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                bookings.take(6).forEach {
                                    Text("${time(it.startsAt, zone)} · ${it.customer.fullName} · ${it.serviceName}", style = MaterialTheme.typography.bodySmall)
                                }
                                if (bookings.size > 6) Text(stringResource(R.string.agenda_week_more, bookings.size - 6), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                Box(Modifier.padding(36.dp))
            } else {
            val review = rememberLoad(day.state) { panel.reviewBookings() }
            ((review.state as? Load.Ready)?.value).orEmpty().takeIf { it.isNotEmpty() }?.let { items ->
                var open by remember { mutableStateOf(false) }
                Card(
                    onClick = { open = !open },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    modifier = Modifier.fillMaxWidth().testTag("agenda_review"),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.review_count, items.size), style = MaterialTheme.typography.titleSmall)
                        if (open) {
                            items.forEach { item ->
                                val b = item.booking
                                val why = when (item.reason) {
                                    ReviewReason.APPROVE -> stringResource(R.string.review_approve)
                                    ReviewReason.REFUND -> stringResource(R.string.review_refund)
                                    ReviewReason.CLOSE -> stringResource(R.string.review_close)
                                }
                                TextButton(
                                    onClick = { date = b.startsAt.atZone(zone).toLocalDate() },
                                    modifier = Modifier.testTag("agenda_review_${b.id}"),
                                ) {
                                    Text(
                                        "$why · ${day(b.startsAt.atZone(zone).toLocalDate())} ${time(b.startsAt, zone)} · ${b.customer.fullName}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        } else {
                            Text(stringResource(R.string.review_open), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { DayBar(date, { date = it }) }
                FilledTonalButton(onClick = { date = LocalDate.now(deps.clock.withZone(zone)) }) { Text(stringResource(R.string.today)) }
            }
            val resources = (people.state as? Load.Ready)?.value?.first.orEmpty()
            if (resources.size > 1) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(only == null, { only = null; picked = true }, label = { Text(stringResource(R.string.agenda_everyone)) })
                    resources.forEach { resource ->
                        FilterChip(only == resource.id, { only = resource.id; picked = true }, label = { Text(resource.name) }, modifier = Modifier.testTag("agenda_only_${resource.id}"))
                    }
                }
            }
            Loading(day) { all ->
                val bookings = all.filter { only == null || it.resourceId == only }
                val summary = DaySummary.of(bookings)
                if (summary.bookings > 0) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("agenda_summary"),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                stringResource(R.string.summary_line, summary.bookings, Money.format(summary.expectedMinor, business.currency)),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            val parts = buildList {
                                if (summary.confirmed > 0) add(stringResource(R.string.summary_confirmed, summary.confirmed))
                                if (summary.pending > 0) add(stringResource(R.string.summary_pending, summary.pending))
                                if (summary.completed > 0) add(stringResource(R.string.summary_completed, summary.completed))
                                if (summary.noShows > 0) add(stringResource(R.string.summary_no_shows, summary.noShows))
                            }
                            if (parts.isNotEmpty()) Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (bookings.isEmpty()) Text(stringResource(R.string.agenda_empty))
                if (AgendaText.lines(bookings, zone).isNotEmpty()) {
                    val title = stringResource(R.string.agenda_share_title, business.name, day(date))
                    TextButton(
                        onClick = { deps.onShare(AgendaText.of(title, bookings, zone)) },
                        modifier = Modifier.testTag("agenda_share"),
                    ) { Text(stringResource(R.string.agenda_share)) }
                }
                // On today's agenda, the booking going on now and the one that follows.
                val now = deps.clock.instant()
                val live = bookings.filter { it.status.active }
                val current = live.firstOrNull { it.startsAt <= now && now < it.endsAt }
                val following = live.filter { it.startsAt > now }.minByOrNull { it.startsAt }
                val nowLabel = stringResource(R.string.agenda_now)
                val nextLabel = stringResource(R.string.agenda_next)
                bookings.forEach { booking ->
                    val badge = when (booking.id) {
                        current?.id -> nowLabel
                        following?.id -> nextLabel
                        else -> null
                    }
                    val fresh = booking.online && booking.status.active && booking.createdAt?.let {
                        java.time.Duration.between(it, now).toHours() in 0..11
                    } == true
                    BookingCard(booking, business, badge, fresh) { open = booking }
                }
            }
            // The day's tools after the bookings, folded, so the list comes first.
            if (!LocalSimpleMode.current) {
                var toolsOpen by remember { mutableStateOf(false) }
                OutlinedButton(onClick = { toolsOpen = !toolsOpen }, modifier = Modifier.fillMaxWidth().testTag("agenda_tools")) {
                    Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.agenda_tools))
                    Spacer(Modifier.weight(1f))
                    Text(if (toolsOpen) "▴" else "▾")
                }
                if (toolsOpen) DayTools(panel, date, LocalDate.now(deps.clock.withZone(zone)), day.reload)
            }
            // Room for the button over the list.
            Box(Modifier.padding(36.dp))
            }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { adding = true },
            icon = { Icon(Icons.Filled.Add, null) },
            text = { Text(stringResource(R.string.agenda_new)) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("agenda_new"),
        )
    }
    open?.let { booking ->
        BookingActions(deps, panel, booking, business, onDismiss = { open = null }) {
            open = null
            day.reload()
            searchVersion++
        }
    }
    if (adding) {
        NewBookingDialog(deps, panel, business, date, onDismiss = { adding = false }) {
            adding = false
            day.reload()
        }
    }
}

@Composable
private fun BookingCard(booking: Booking, business: Business, badge: String? = null, isNew: Boolean = false, onClick: () -> Unit) {
    val zone = business.timezone
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("booking_${booking.id}"),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
        ServiceColors.argb(booking.serviceColor)?.let { argb ->
            Box(Modifier.width(6.dp).fillMaxHeight().background(Color(argb)).testTag("booking_color_${booking.id}"))
        }
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${time(booking.startsAt, zone)} – ${time(booking.endsAt, zone)}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                // Booked online in the last 12 hours: the team may not have seen it yet.
                if (isNew) {
                    Tag(stringResource(R.string.agenda_new_badge), Tone.WARN, modifier = Modifier.padding(end = 6.dp).testTag("booking_new_${booking.id}"))
                }
                if (booking.arrivedAt != null && booking.status == BookingStatus.CONFIRMED) {
                    Tag(stringResource(R.string.agenda_arrived), Tone.OK, modifier = Modifier.padding(end = 6.dp).testTag("booking_arrived_${booking.id}"))
                }
                badge?.let { Tag(it, Tone.BRAND, modifier = Modifier.padding(end = 6.dp).testTag("booking_badge_${booking.id}")) }
                if (booking.visitsBefore == 0 && booking.status != BookingStatus.CANCELLED && booking.status != BookingStatus.EXPIRED) {
                    Tag(stringResource(R.string.agenda_first_visit), Tone.BRAND, modifier = Modifier.padding(end = 6.dp).testTag("booking_first_${booking.id}"))
                }
                BookingToolboxTags(booking)
                StatusBadge(booking.status)
            }
            Text(booking.customer.fullName, style = MaterialTheme.typography.bodyLarge)
            Text("${booking.serviceName} · ${booking.resourceName}", style = MaterialTheme.typography.bodyMedium)
            val extras = buildList {
                if (booking.depositPaid) add(stringResource(R.string.agenda_deposit_paid) + " " + Money.format(booking.depositMinor, booking.currency))
                if (booking.refundDue) add(stringResource(R.string.agenda_refund_due))
                if (booking.arrivedAt != null) add(stringResource(R.string.agenda_arrived))
                else if (booking.attendanceConfirmedAt != null) add(stringResource(R.string.agenda_coming))
                if (booking.seriesId != null) add(stringResource(R.string.agenda_weekly))
                if (booking.seats > 1) add(stringResource(R.string.seats_many, booking.seats))
                if (booking.counterPaidMinor > 0) add(stringResource(R.string.agenda_paid_here, Money.format(booking.counterPaidMinor, booking.currency)))
                if (!booking.online) add(stringResource(R.string.agenda_from_panel))
                booking.visitsBefore?.takeIf { it > 0 }?.let { add(stringResource(R.string.agenda_visit_number, it + 1)) }
            }
            if (booking.customer.alert.isNotBlank()) {
                Text(
                    stringResource(R.string.customer_alert_line, booking.customer.alert),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("agenda_alert_${booking.id}"),
                )
            }
            if (extras.isNotEmpty()) Text(extras.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
            if (booking.note.isNotBlank()) Text(booking.note, style = MaterialTheme.typography.bodySmall)
            if (booking.staffNote.isNotBlank()) {
                Text(stringResource(R.string.staff_note_line, booking.staffNote), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("agenda_staff_note_${booking.id}"))
            }
        }
        }
    }
}

@Composable
private fun actionLabel(from: BookingStatus, status: BookingStatus): String = stringResource(
    when {
        from == BookingStatus.PENDING_APPROVAL && status == BookingStatus.CONFIRMED -> R.string.action_accept
        from == BookingStatus.PENDING_APPROVAL && status == BookingStatus.CANCELLED -> R.string.action_reject
        else -> actionLabelId(status)
    },
)

private fun actionLabelId(status: BookingStatus): Int = when (status) {
    BookingStatus.CONFIRMED -> R.string.action_confirm
    BookingStatus.COMPLETED -> R.string.action_complete
    BookingStatus.NO_SHOW -> R.string.action_no_show
    BookingStatus.CANCELLED -> R.string.action_cancel
    else -> R.string.close
}

@Composable
private fun BookingActions(deps: AppDeps, panel: Panel, booking: Booking, business: Business, onDismiss: () -> Unit, onChanged: () -> Unit) {
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var card by remember { mutableStateOf(false) }
    var receipt by remember { mutableStateOf(false) }
    var quick by remember { mutableStateOf(false) }
    var charging by remember { mutableStateOf(false) }
    var staffNote by remember(booking.id) { mutableStateOf(booking.staffNote) }
    var askReason by remember { mutableStateOf(false) }
    var flags by remember { mutableStateOf(com.fodorico.turnos.domain.ClubFlags()) }
    var rebookDays by remember { mutableStateOf(0) }
    LaunchedEffect(booking.id) {
        flags = runCatching { panel.clubFlags() }.getOrDefault(com.fodorico.turnos.domain.ClubFlags())
        rebookDays = runCatching { panel.services().firstOrNull { it.id == booking.serviceId }?.rebookDays ?: 0 }.getOrDefault(0)
    }
    val appScope = LocalAppScope.current
    val undo = stringResource(R.string.action_undo)
    val who = booking.customer.fullName
    val undoText = mapOf(
        BookingStatus.COMPLETED to stringResource(R.string.undo_completed, who),
        BookingStatus.NO_SHOW to stringResource(R.string.undo_no_show, who),
        BookingStatus.CANCELLED to stringResource(R.string.undo_cancelled, who),
    )
    fun change(status: BookingStatus, depositPaid: Boolean? = null, refundDue: Boolean? = null, cancelReason: String = "") {
        // Marking it done, absent or cancelled waits a few seconds for Undo before it goes to the
        // server, which sends the customer's message; nothing is sent if it's undone.
        val text = undoText[status]
        if (text != null && status != booking.status && depositPaid == null && refundDue == null) {
            onDismiss()
            appScope.launch {
                if (snackbar.showSnackbar(text, actionLabel = undo, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) return@launch
                try {
                    panel.setStatus(booking.id, status, depositPaid, refundDue, cancelReason)
                    onChanged()
                } catch (e: Exception) {
                    snackbar.showSnackbar(errorMessage(context, e))
                }
            }
            return
        }
        scope.launch {
            try {
                panel.setStatus(booking.id, status, depositPaid, refundDue, cancelReason)
                onChanged()
            } catch (e: Exception) {
                snackbar.showSnackbar(errorMessage(context, e))
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${booking.customer.fullName} · ${time(booking.startsAt, business.timezone)}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${booking.serviceName} · ${booking.resourceName}")
                Text(statusLabel(booking.status))
                if (booking.attendanceConfirmedAt != null) Text(stringResource(R.string.agenda_coming), style = MaterialTheme.typography.labelMedium)
                Text(booking.customer.phone)
                if (booking.customer.alert.isNotBlank()) {
                    Text(stringResource(R.string.customer_alert_line, booking.customer.alert), color = MaterialTheme.colorScheme.error)
                }
                val tags = booking.customer.tags + listOfNotNull(stringResource(R.string.customer_trusted_badge).takeIf { booking.customer.trusted })
                if (tags.isNotEmpty()) Text(tags.joinToString(" · "), style = MaterialTheme.typography.labelMedium)
                if (booking.note.isNotBlank()) Text(booking.note, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    staffNote,
                    { staffNote = it.take(1000) },
                    label = { Text(stringResource(R.string.staff_note)) },
                    supportingText = { Text(stringResource(R.string.staff_note_hint)) },
                    modifier = Modifier.fillMaxWidth().testTag("staff_note"),
                )
                if (staffNote.trim() != booking.staffNote) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                try {
                                    panel.setStaffNote(booking.id, staffNote.trim())
                                    snackbar.showSnackbar(context.getString(R.string.profile_saved))
                                    onChanged()
                                } catch (e: Exception) {
                                    snackbar.showSnackbar(errorMessage(context, e))
                                }
                            }
                        },
                        modifier = Modifier.testTag("staff_note_save"),
                    ) { Text(stringResource(R.string.save)) }
                }
                if (booking.status == BookingStatus.CANCELLED && booking.cancelReason.isNotBlank()) {
                    Text(
                        stringResource(R.string.cancel_reason_line, booking.cancelReason),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("booking_cancel_reason"),
                    )
                }
                if (booking.answers.isNotEmpty()) {
                    Text(stringResource(R.string.booking_answers), style = MaterialTheme.typography.titleSmall)
                    booking.answers.forEach { Text("${it.question} ${it.answer.ifBlank { "–" }}", style = MaterialTheme.typography.bodySmall) }
                }
                if (booking.zone.isNotBlank()) Text(stringResource(R.string.booking_zone, booking.zone), style = MaterialTheme.typography.bodySmall)
                ClubTags(booking, flags, business.lateToleranceMinutes, deps.clock.instant())
                NextVisitNote(booking, rebookDays, business.timezone)
                BookingOfficeRow(panel, booking, business, onChanged)
                BookingToolboxRow(deps, panel, booking, business, onChanged)
                // When the visit really started and finished, and calling the customer in.
                if (booking.status == BookingStatus.CONFIRMED) {
                    val visit: (suspend () -> Unit) -> Unit = { work ->
                        scope.launch {
                            try {
                                work()
                                onChanged()
                            } catch (e: Exception) {
                                snackbar.showSnackbar(errorMessage(context, e))
                            }
                        }
                    }
                    val calledText = stringResource(R.string.visit_called)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("visit_actions")) {
                        if (booking.startedAt == null) {
                            OutlinedButton(onClick = { visit { panel.callIn(booking.id); snackbar.showSnackbar(calledText) } }, modifier = Modifier.testTag("visit_call")) {
                                Text(stringResource(R.string.visit_call))
                            }
                            OutlinedButton(onClick = { visit { panel.startVisit(booking.id) } }, modifier = Modifier.testTag("visit_start")) { Text(stringResource(R.string.visit_start)) }
                        } else if (booking.finishedAt == null) {
                            OutlinedButton(onClick = { visit { panel.finishVisit(booking.id) } }, modifier = Modifier.testTag("visit_finish")) { Text(stringResource(R.string.visit_finish)) }
                        }
                    }
                    booking.startedAt?.let { started ->
                        Text(stringResource(R.string.visit_started_at, time(started, business.timezone)), style = MaterialTheme.typography.labelMedium)
                    }
                }
                Transitions.from(booking.status).forEach { next ->
                    // Confirming a booking that waits for its deposit means the deposit came another way;
                    // accepting a request leaves the deposit to be paid.
                    val paidElsewhere = booking.status == BookingStatus.PENDING_DEPOSIT && next == BookingStatus.CONFIRMED
                    OutlinedButton(
                        onClick = {
                            if (next == BookingStatus.CANCELLED) askReason = true
                            else change(next, depositPaid = if (paidElsewhere) true else null)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("action_${next.api}"),
                    ) { Text(actionLabel(booking.status, next)) }
                }
                if (booking.status != BookingStatus.EXPIRED) {
                    Text(stringResource(R.string.repeat_title), style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3, 4).forEach { weeks ->
                            OutlinedButton(
                                onClick = {
                                    val zone = business.timezone
                                    val startsAt = booking.startsAt.atZone(zone).plusWeeks(weeks.toLong()).toInstant()
                                    scope.launch {
                                        try {
                                            val again = panel.book(
                                                booking.serviceId,
                                                booking.resourceId,
                                                startsAt,
                                                CustomerInput(booking.customer.fullName, booking.customer.phone, booking.customer.email),
                                                "",
                                                seats = booking.seats,
                                            )
                                            snackbar.showSnackbar(
                                                context.getString(R.string.repeat_done, "${day(again.startsAt.atZone(zone).toLocalDate())} ${time(again.startsAt, zone)}"),
                                            )
                                            onChanged()
                                        } catch (e: Exception) {
                                            snackbar.showSnackbar(errorMessage(context, e))
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("repeat_$weeks"),
                            ) { Text(stringResource(R.string.repeat_weeks, weeks)) }
                        }
                    }
                }
                if (booking.seriesId != null && booking.status.active) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                try {
                                    val cancelled = panel.cancelSeries(booking.id)
                                    snackbar.showSnackbar(context.getString(R.string.weekly_cancelled, cancelled))
                                    onChanged()
                                } catch (e: Exception) {
                                    snackbar.showSnackbar(errorMessage(context, e))
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("action_cancel_series"),
                    ) { Text(stringResource(R.string.weekly_cancel)) }
                }
                if (booking.status != BookingStatus.CANCELLED && booking.status != BookingStatus.EXPIRED) {
                    OutlinedButton(onClick = { charging = true }, modifier = Modifier.fillMaxWidth().testTag("action_take_payment")) {
                        Text(stringResource(R.string.take_payment))
                    }
                }
                if (booking.refundDue) {
                    OutlinedButton(onClick = { change(booking.status, refundDue = false) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.action_refunded))
                    }
                }
                FlowRow {
                    TextButton(onClick = { deps.onDial(booking.customer.phone) }) { Text(stringResource(R.string.action_call)) }
                    val zone = business.timezone
                    Contact.whatsappUrl(
                        booking.customer.phone,
                        Contact.bookingMessage(
                            booking.customer.fullName,
                            business.name,
                            booking.serviceName,
                            day(booking.startsAt.atZone(zone).toLocalDate()),
                            time(booking.startsAt, zone),
                        ),
                    )?.let { url ->
                        TextButton(onClick = { deps.onOpenUrl(url) }, modifier = Modifier.testTag("booking_whatsapp")) {
                            Text(stringResource(R.string.action_whatsapp))
                        }
                        if (business.quickReplies.isNotEmpty()) {
                            TextButton(onClick = { quick = true }, modifier = Modifier.testTag("booking_quick_replies")) {
                                Text(stringResource(R.string.quick_replies))
                            }
                        }
                    }
                    TextButton(onClick = { card = true }, modifier = Modifier.testTag("action_customer_card")) {
                        Text(stringResource(R.string.action_customer_card))
                    }
                    TextButton(onClick = { receipt = true }, modifier = Modifier.testTag("action_receipt")) {
                        Text(stringResource(R.string.receipt_title))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
    if (card) CustomerDialog(deps, panel, business, booking.customer.id, onDismiss = { card = false }, onChanged = onChanged)
    if (receipt) ReceiptDialog({ panel.receipt(booking.id) }, deps.onShare) { receipt = false }
    if (quick) {
        val zone = business.timezone
        AlertDialog(
            onDismissRequest = { quick = false },
            title = { Text(stringResource(R.string.quick_replies)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    business.quickReplies.forEachIndexed { index, reply ->
                        val text = Contact.fillQuickReply(reply, booking.customer.fullName, day(booking.startsAt.atZone(zone).toLocalDate()), time(booking.startsAt, zone))
                        Contact.whatsappUrl(booking.customer.phone, text)?.let { url ->
                            TextButton(
                                onClick = { quick = false; deps.onOpenUrl(url) },
                                modifier = Modifier.fillMaxWidth().testTag("quick_reply_$index"),
                            ) { Text(text, modifier = Modifier.fillMaxWidth()) }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { quick = false }) { Text(stringResource(R.string.close)) } },
        )
    }
    if (askReason) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { askReason = false },
            title = { Text(stringResource(R.string.cancel_reason_title)) },
            text = {
                OutlinedTextField(
                    reason,
                    { reason = it.take(200) },
                    label = { Text(stringResource(R.string.cancel_reason_field)) },
                    modifier = Modifier.fillMaxWidth().testTag("cancel_reason"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        askReason = false
                        change(BookingStatus.CANCELLED, cancelReason = reason.trim())
                    },
                    modifier = Modifier.testTag("cancel_reason_confirm"),
                ) { Text(stringResource(R.string.booking_cancel_yes)) }
            },
            dismissButton = { TextButton(onClick = { askReason = false }) { Text(stringResource(R.string.booking_keep)) } },
        )
    }
    if (charging) {
        TakePaymentDialog(panel, booking, onDismiss = { charging = false }) {
            charging = false
            onChanged()
        }
    }
}

@Composable
private fun NewBookingDialog(deps: AppDeps, panel: Panel, business: Business, date: LocalDate, onDismiss: () -> Unit, onBooked: () -> Unit) {
    val catalog = rememberLoad(Unit) { panel.services().filter { it.active } to panel.resources().filter { it.active } }
    var serviceId by remember { mutableStateOf<Int?>(null) }
    var resourceId by remember { mutableStateOf<Int?>(null) }
    var slot by remember { mutableStateOf<Slot?>(null) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var weekly by remember { mutableStateOf(false) }
    var weeks by remember { mutableStateOf("8") }
    var seats by remember { mutableIntStateOf(1) }
    var pencil by remember { mutableStateOf(false) }
    val chosenExtras = remember(serviceId) { mutableStateListOf<Int>() }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val count = weeks.toIntOrNull()?.takeIf { it in 2..52 }
    val simple = LocalSimpleMode.current
    // With one service, or one person who gives it, it's already chosen.
    LaunchedEffect(catalog.state, serviceId) {
        val (services, resources) = (catalog.state as? Load.Ready)?.value ?: return@LaunchedEffect
        if (serviceId == null && services.size == 1) serviceId = services.first().id
        val service = services.firstOrNull { it.id == serviceId } ?: return@LaunchedEffect
        val givers = resources.filter { it.id in service.resourceIds }
        if (resourceId == null && givers.size == 1) resourceId = givers.first().id
    }
    // Customers already on file who match what's typed, to fill name and phone with one tap.
    val known = rememberLoad(name.trim().take(40)) {
        if (name.trim().length >= 2 && phone.isBlank()) runCatching { panel.customers(search = name.trim()).take(4) }.getOrDefault(emptyList()) else emptyList()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.new_booking_title) + " · " + shortDay(date)) },
        text = {
            Loading(catalog) { (services, resources) ->
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.service), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        services.forEach { service ->
                            FilterChip(service.id == serviceId, { serviceId = service.id; resourceId = null; slot = null; seats = 1 }, label = { Text(service.name) })
                        }
                    }
                    val service = services.firstOrNull { it.id == serviceId }
                    if (service != null) {
                        Text(stringResource(R.string.resource), style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            resources.filter { it.id in service.resourceIds }.forEach { resource ->
                                FilterChip(resource.id == resourceId, { resourceId = resource.id; slot = null }, label = { Text(resource.name) })
                            }
                        }
                    }
                    if (service != null && service.isClass) SeatsPicker(service.capacity, seats) { seats = it; slot = null }
                    if (service != null && !weekly && !simple) {
                        val offered = rememberLoad(service.id) { panel.extras(service.id).filter { it.active } }
                        val options = (offered.state as? Load.Ready)?.value.orEmpty()
                        if (options.isNotEmpty()) {
                            Text(stringResource(R.string.service_extras), style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                options.forEach { extra ->
                                    FilterChip(
                                        extra.id in chosenExtras,
                                        { if (extra.id in chosenExtras) chosenExtras -= extra.id else chosenExtras += extra.id; slot = null },
                                        label = { Text("${extra.name} +${Money.format(extra.priceMinor, business.currency)}") },
                                        modifier = Modifier.testTag("new_booking_extra_${extra.id}"),
                                    )
                                }
                            }
                        }
                    }
                    val pickedResource = resourceId
                    val extraIds = if (weekly) emptyList() else chosenExtras.toList()
                    if (service != null && pickedResource != null) {
                        val slots = rememberLoad(service.id, pickedResource, date, seats, extraIds) {
                            deps.booker.availability(business.slug, service.id, date, pickedResource, seats, extraIds)
                        }
                        // Someone who walked in: right now, if the resource is free (the server checks).
                        val today = LocalDate.now(deps.clock.withZone(business.timezone))
                        if (date == today) {
                            val nowStart = deps.clock.instant().truncatedTo(java.time.temporal.ChronoUnit.MINUTES).let {
                                it.minusSeconds((it.epochSecond / 60 % 5) * 60)
                            }
                            FilterChip(
                                slot?.startsAt == nowStart,
                                { slot = Slot(nowStart, nowStart.plusSeconds(service.durationMinutes * 60L), listOf(pickedResource)) },
                                label = { Text(stringResource(R.string.walk_in_now, time(nowStart, business.timezone))) },
                                modifier = Modifier.testTag("booking_now"),
                            )
                        }
                        Loading(slots) { SlotChips(it, business.timezone, slot?.startsAt) { picked -> slot = picked } }
                    }
                    OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.full_name)) }, singleLine = true, modifier = Modifier.testTag("new_booking_name"))
                    val matches = (known.state as? Load.Ready)?.value.orEmpty()
                    if (matches.isNotEmpty() && phone.isBlank()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            matches.forEach { customer ->
                                FilterChip(
                                    false,
                                    { name = customer.fullName; phone = customer.phone },
                                    label = { Text("${customer.fullName} · ${customer.phone}") },
                                    modifier = Modifier.testTag("new_booking_known_${customer.id}"),
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        phone,
                        { phone = it },
                        label = { Text(stringResource(R.string.phone)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    )
                    if (!simple) Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(weekly, { weekly = it }, modifier = Modifier.testTag("booking_weekly"))
                        Text(stringResource(R.string.weekly_booking), modifier = Modifier.padding(start = 8.dp))
                    }
                    if (!simple && !weekly) PencilSwitch(pencil) { pencil = it }
                    if (weekly) {
                        OutlinedTextField(
                            weeks,
                            { weeks = it.filter(Char::isDigit).take(2) },
                            label = { Text(stringResource(R.string.weekly_count)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                    }
                }
            }
        },
        confirmButton = {
            val picked = slot
            TextButton(
                onClick = {
                    val s = serviceId ?: return@TextButton
                    val r = resourceId ?: return@TextButton
                    if (picked == null) return@TextButton
                    scope.launch {
                        try {
                            val who = CustomerInput(name.trim(), phone.trim())
                            if (weekly && count != null) {
                                val series = panel.bookWeekly(s, r, picked.startsAt, who, "", count)
                                snackbar.showSnackbar(context.getString(R.string.weekly_done, series.created.size, series.skipped.size))
                            } else {
                                if (pencil) panel.bookSpecial(s, r, picked.startsAt, who, "", tentative = true, overbook = false, seats = seats, extraIds = chosenExtras.toList())
                                else panel.book(s, r, picked.startsAt, who, "", seats, chosenExtras.toList())
                            }
                            onBooked()
                        } catch (e: Exception) {
                            snackbar.showSnackbar(errorMessage(context, e))
                        }
                    }
                },
                enabled = picked != null && name.isNotBlank() && phone.count { it.isDigit() } >= 6 && (!weekly || count != null),
            ) { Text(stringResource(R.string.book_for_customer)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun ServicesTab(panel: Panel, business: Business) {
    var version by remember { mutableIntStateOf(0) }
    val catalog = rememberLoad(version) { panel.services() to panel.resources() }
    var editing by remember { mutableStateOf<Service?>(null) }
    var adding by remember { mutableStateOf(false) }
    var extrasOf by remember { mutableStateOf<Service?>(null) }
    var pricesOf by remember { mutableStateOf<Service?>(null) }
    var rules by remember { mutableStateOf(false) }
    var templates by remember { mutableStateOf(false) }
    val simple = LocalSimpleMode.current
    Box(Modifier.fillMaxSize()) {
        Loading(catalog) { (services, resources) ->
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (services.size == 1) stringResource(R.string.services_count_one) else stringResource(R.string.services_count, services.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f).padding(start = 4.dp),
                    )
                    if (!simple) OutlinedButton(onClick = { rules = true }, modifier = Modifier.testTag("price_rules_open")) { Text(stringResource(R.string.price_rules)) }
                }
                if (services.isEmpty()) Text(stringResource(R.string.services_empty))
                // Usual services of the kind of business, to load several at once.
                if (simple || services.isEmpty()) {
                    OutlinedButton(onClick = { templates = true }, modifier = Modifier.fillMaxWidth().testTag("templates_open")) { Text(stringResource(R.string.templates_open)) }
                }
                services.forEach { service ->
                    val stripe = ServiceColors.argb(service.color)?.let { Color(it) }
                    BorderCard(Modifier.fillMaxWidth().testTag("panel_service_${service.id}"), onClick = { editing = service }, padding = 0.dp) {
                        // The service's color as a thin line on the left, as on its page.
                        Column(
                            Modifier.fillMaxWidth()
                                .drawBehind { if (stripe != null) drawRect(stripe, size = androidx.compose.ui.geometry.Size(4.dp.toPx(), size.height)) }
                                .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(service.name, style = MaterialTheme.typography.titleMedium)
                                    if (service.category.isNotBlank()) {
                                        Text(service.category, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                val price = Money.format(service.priceMinor, business.currency)
                                Text(
                                    if (service.priceFrom) stringResource(R.string.price_from, price) else price,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Tag(stringResource(R.string.minutes, service.durationMinutes))
                                if (service.depositMinor > 0) Tag(stringResource(R.string.tag_deposit, Money.format(service.depositMinor, business.currency)), Tone.WARN)
                                else Tag(stringResource(R.string.no_deposit))
                                if (service.capacity > 1) Tag(stringResource(R.string.class_badge, service.capacity), Tone.BRAND)
                                if (!service.active) Tag(stringResource(R.string.service_inactive), Tone.DANGER)
                                else if (!service.online) Tag(stringResource(R.string.service_panel_only), Tone.PLAIN)
                            }
                            val people = resources.filter { it.id in service.resourceIds }.joinToString { it.name }
                            if (people.isNotBlank()) {
                                Text(people, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (!simple) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = { extrasOf = service }, modifier = Modifier.testTag("service_extras_${service.id}")) {
                                    Text(stringResource(R.string.service_extras))
                                }
                                if (service.resourceIds.isNotEmpty()) {
                                    TextButton(onClick = { pricesOf = service }, modifier = Modifier.testTag("service_prices_${service.id}")) {
                                        Text(stringResource(R.string.resource_prices))
                                    }
                                }
                            }
                        }
                    }
                }
                Box(Modifier.padding(36.dp))
            }
            extrasOf?.let { service -> ExtrasDialog(panel, service, business.currency) { extrasOf = null } }
            pricesOf?.let { service ->
                ResourcePricesDialog(panel, service, resources.filter { it.id in service.resourceIds }, business.currency) { pricesOf = null }
            }
            if (rules) PriceRulesDialog(panel, services) { rules = false }
            if (templates) ServiceTemplatesDialog(panel, business, onDismiss = { templates = false }) { templates = false; version++ }
            if (adding || editing != null) {
                ServiceDialog(panel, business, resources, editing, onDismiss = { adding = false; editing = null }) {
                    adding = false
                    editing = null
                    version++
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { adding = true },
            icon = { Icon(Icons.Filled.Add, null) },
            text = { Text(stringResource(R.string.service_new)) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

@Composable
private fun ServiceDialog(panel: Panel, business: Business, resources: List<Resource>, service: Service?, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val currency = business.currency
    // In simple mode only the basics show, with the rest one tap away.
    var more by remember { mutableStateOf(false) }
    val full = !LocalSimpleMode.current || more
    var name by remember { mutableStateOf(service?.name.orEmpty()) }
    var description by remember { mutableStateOf(service?.description.orEmpty()) }
    var duration by remember { mutableStateOf(service?.durationMinutes?.toString() ?: "30") }
    var buffer by remember { mutableStateOf(service?.bufferMinutes?.toString() ?: "0") }
    var capacity by remember { mutableStateOf(service?.capacity?.toString() ?: "1") }
    var rebook by remember { mutableStateOf(service?.rebookDays?.toString() ?: "0") }
    var offeredDays by remember { mutableStateOf(service?.weekdays?.toSet().orEmpty()) }
    var noticeHours by remember { mutableStateOf(service?.minNoticeMinutes?.let { (it / 60).toString() }.orEmpty()) }
    var daysAheadText by remember { mutableStateOf(service?.maxDaysAhead?.toString().orEmpty()) }
    var cancelText by remember { mutableStateOf(service?.cancelUntilHours?.toString().orEmpty()) }
    var dailyLimitText by remember { mutableStateOf(service?.dailyLimit?.takeIf { it > 0 }?.toString().orEmpty()) }
    var firstVisit by remember { mutableStateOf(service?.newCustomersOnly ?: false) }
    var priceFrom by remember { mutableStateOf(service?.priceFrom ?: false) }
    var online by remember { mutableStateOf(service?.online ?: true) }
    var color by remember { mutableStateOf(service?.color.orEmpty()) }
    var category by remember { mutableStateOf(service?.category.orEmpty()) }
    var customerNote by remember { mutableStateOf(service?.customerNote.orEmpty()) }
    var price by remember { mutableStateOf(service?.let { Money.format(it.priceMinor, currency).replace("$", "").trim() }.orEmpty()) }
    var kind by remember { mutableStateOf(service?.depositKind ?: DepositKind.NONE) }
    var depositText by remember {
        mutableStateOf(
            when (service?.depositKind) {
                DepositKind.FIXED -> Money.format(service.depositValue, currency).replace("$", "").trim()
                DepositKind.PERCENT -> service.depositValue.toString()
                else -> ""
            },
        )
    }
    var chosen by remember { mutableStateOf(service?.resourceIds?.toSet() ?: resources.filter { it.active }.map { it.id }.toSet()) }
    var active by remember { mutableStateOf(service?.active ?: true) }
    val questions = remember { mutableStateListOf(*service?.questions.orEmpty().toTypedArray()) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val minutes = duration.toIntOrNull()
    val extra = buffer.ifBlank { "0" }.toIntOrNull()?.takeIf { it in 0..240 }
    val people = capacity.ifBlank { "1" }.toIntOrNull()?.takeIf { it in 1..200 }
    val rebookDays = rebook.ifBlank { "0" }.toIntOrNull()?.takeIf { it in 0..365 }
    val dailyLimit = dailyLimitText.ifBlank { "0" }.toIntOrNull()?.takeIf { it in 0..500 }
    val serviceNotice = noticeHours.takeIf { it.isNotBlank() }?.toIntOrNull()?.takeIf { it in 0..720 }
    val noticeValid = noticeHours.isBlank() || serviceNotice != null
    val serviceDays = daysAheadText.takeIf { it.isNotBlank() }?.toIntOrNull()?.takeIf { it in 1..365 }
    val daysValid = daysAheadText.isBlank() || serviceDays != null
    val serviceCancel = cancelText.takeIf { it.isNotBlank() }?.toIntOrNull()?.takeIf { it in 0..720 }
    val cancelValid = cancelText.isBlank() || serviceCancel != null
    val priceMinor = Money.parse(price, currency)
    val depositValue = when (kind) {
        DepositKind.NONE -> 0L
        DepositKind.FIXED -> Money.parse(depositText, currency)?.takeIf { it > 0 }
        DepositKind.PERCENT -> depositText.toLongOrNull()?.takeIf { it in 1..100 }
    }
    val valid = name.isNotBlank() && minutes != null && minutes in 5..1440 && extra != null && people != null && rebookDays != null && priceMinor != null && depositValue != null && chosen.isNotEmpty() &&
        questions.all { it.label.isNotBlank() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (service == null) R.string.service_new else R.string.service_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.service_name)) }, singleLine = true)
                if (full) {
                OutlinedTextField(description, { description = it }, label = { Text(stringResource(R.string.service_description)) })
                OutlinedTextField(
                    category,
                    { category = it.take(60) },
                    label = { Text(stringResource(R.string.service_category)) },
                    supportingText = { Text(stringResource(R.string.service_category_hint)) },
                    singleLine = true,
                    modifier = Modifier.testTag("service_category"),
                )
                OutlinedTextField(
                    customerNote,
                    { customerNote = it.take(500) },
                    label = { Text(stringResource(R.string.service_customer_note)) },
                    supportingText = { Text(stringResource(R.string.service_customer_note_hint)) },
                    modifier = Modifier.fillMaxWidth().testTag("service_customer_note"),
                )
                }
                OutlinedTextField(
                    duration,
                    { duration = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.service_duration)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                if (full) {
                OutlinedTextField(
                    buffer,
                    { buffer = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.service_buffer)) },
                    supportingText = { Text(stringResource(R.string.service_buffer_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    capacity,
                    { capacity = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.service_capacity)) },
                    supportingText = { Text(stringResource(R.string.service_capacity_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.testTag("service_capacity"),
                )
                OutlinedTextField(
                    rebook,
                    { rebook = it.filter(Char::isDigit).take(3) },
                    label = { Text(stringResource(R.string.service_rebook)) },
                    supportingText = { Text(stringResource(R.string.service_rebook_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.testTag("service_rebook"),
                )
                OutlinedTextField(
                    dailyLimitText,
                    { dailyLimitText = it.filter(Char::isDigit).take(3) },
                    label = { Text(stringResource(R.string.service_daily_limit)) },
                    supportingText = { Text(stringResource(R.string.service_daily_limit_hint)) },
                    singleLine = true,
                    isError = dailyLimit == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.testTag("service_daily_limit"),
                )
                OutlinedTextField(
                    noticeHours,
                    { noticeHours = it.filter(Char::isDigit).take(3) },
                    label = { Text(stringResource(R.string.service_notice)) },
                    supportingText = { Text(stringResource(R.string.service_notice_hint)) },
                    singleLine = true,
                    isError = !noticeValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.testTag("service_notice"),
                )
                OutlinedTextField(
                    daysAheadText,
                    { daysAheadText = it.filter(Char::isDigit).take(3) },
                    label = { Text(stringResource(R.string.service_days_ahead)) },
                    supportingText = { Text(stringResource(R.string.service_days_ahead_hint)) },
                    singleLine = true,
                    isError = !daysValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.testTag("service_days_ahead"),
                )
                OutlinedTextField(
                    cancelText,
                    { cancelText = it.filter(Char::isDigit).take(3) },
                    label = { Text(stringResource(R.string.service_cancel_until)) },
                    supportingText = { Text(stringResource(R.string.service_cancel_until_hint)) },
                    singleLine = true,
                    isError = !cancelValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.testTag("service_cancel_until"),
                )
                Text(stringResource(R.string.service_weekdays), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (0..6).forEach { day ->
                        FilterChip(
                            day in offeredDays,
                            { offeredDays = if (day in offeredDays) offeredDays - day else offeredDays + day },
                            label = { Text(weekdayName(day)) },
                            modifier = Modifier.testTag("service_weekday_$day"),
                        )
                    }
                }
                Text(stringResource(R.string.service_weekdays_hint), style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    price,
                    { price = it },
                    label = { Text(stringResource(R.string.service_price)) },
                    prefix = { Text("$ ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                Text(stringResource(R.string.deposit), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(DepositKind.NONE to R.string.deposit_none, DepositKind.FIXED to R.string.deposit_fixed, DepositKind.PERCENT to R.string.deposit_percent)
                        .forEach { (option, label) ->
                            FilterChip(kind == option, { kind = option; depositText = "" }, label = { Text(stringResource(label)) })
                        }
                }
                if (kind != DepositKind.NONE) {
                    OutlinedTextField(
                        depositText,
                        { depositText = it },
                        label = { Text(stringResource(if (kind == DepositKind.FIXED) R.string.deposit_amount else R.string.deposit_percentage)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
                if (full || resources.size > 1) {
                Text(stringResource(R.string.service_resources), style = MaterialTheme.typography.labelLarge)
                resources.forEach { resource ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(resource.id in chosen, { checked -> chosen = if (checked) chosen + resource.id else chosen - resource.id })
                        Text(resource.name)
                    }
                }
                }
                if (full) {
                Text(stringResource(R.string.service_questions), style = MaterialTheme.typography.labelLarge)
                questions.forEachIndexed { index, question ->
                    OutlinedTextField(
                        question.label,
                        { questions[index] = question.copy(label = it.take(120)) },
                        label = { Text(stringResource(R.string.service_question, index + 1)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("question_$index"),
                    )
                    QuestionKindEditor(question, index) { questions[index] = it }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(question.required, { questions[index] = question.copy(required = it) })
                        Text(stringResource(R.string.service_question_required))
                        TextButton(onClick = { questions.removeAt(index) }) { Text(stringResource(R.string.service_question_remove)) }
                    }
                }
                if (questions.size < 10) {
                    TextButton(onClick = { questions += Question("") }, modifier = Modifier.testTag("question_add")) {
                        Text(stringResource(R.string.service_question_add))
                    }
                }
                Text(stringResource(R.string.service_color), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(color.isEmpty(), { color = "" }, label = { Text(stringResource(R.string.service_color_none)) }, modifier = Modifier.testTag("service_color_none"))
                    ServiceColors.PALETTE.forEach { hex ->
                        FilterChip(
                            color == hex,
                            { color = hex },
                            label = { Box(Modifier.size(16.dp).background(Color(ServiceColors.argb(hex)!!))) },
                            modifier = Modifier.testTag("service_color_${hex.drop(1)}"),
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(priceFrom, { priceFrom = it }, modifier = Modifier.testTag("service_price_from"))
                    Text(stringResource(R.string.service_price_from), modifier = Modifier.padding(start = 8.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(firstVisit, { firstVisit = it }, modifier = Modifier.testTag("service_first_visit"))
                    Text(stringResource(R.string.service_first_visit), modifier = Modifier.padding(start = 8.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(online, { online = it }, modifier = Modifier.testTag("service_online"))
                    Text(stringResource(R.string.service_online), modifier = Modifier.padding(start = 8.dp))
                }
                }
                if (!full) TextButton(onClick = { more = true }, modifier = Modifier.testTag("service_more")) { Text(stringResource(R.string.simple_more_options)) }
                if (service != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(active, { active = it })
                        Text(stringResource(R.string.service_active), modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val input = ServiceInput(
                        name = name.trim(),
                        description = description.trim(),
                        durationMinutes = minutes ?: return@TextButton,
                        priceMinor = priceMinor ?: return@TextButton,
                        depositKind = kind,
                        depositValue = depositValue ?: return@TextButton,
                        resourceIds = chosen.sorted(),
                        active = active,
                        bufferMinutes = extra ?: return@TextButton,
                        questions = questions.map { it.copy(label = it.label.trim()) },
                        capacity = people ?: return@TextButton,
                        rebookDays = rebookDays ?: return@TextButton,
                        newCustomersOnly = firstVisit,
                        priceFrom = priceFrom,
                        color = color,
                        category = category.trim(),
                        online = online,
                        dailyLimit = dailyLimit ?: return@TextButton,
                        weekdays = offeredDays.sorted(),
                        customerNote = customerNote.trim(),
                        minNoticeMinutes = if (noticeValid) serviceNotice?.let { it * 60 } else return@TextButton,
                        maxDaysAhead = if (daysValid) serviceDays else return@TextButton,
                        cancelUntilHours = if (cancelValid) serviceCancel else return@TextButton,
                    )
                    scope.launch {
                        try {
                            if (service == null) panel.createService(input) else panel.updateService(service.id, input)
                            onSaved()
                        } catch (e: Exception) {
                            snackbar.showSnackbar(errorMessage(context, e))
                        }
                    }
                },
                enabled = valid,
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row {
                if (service != null) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                try {
                                    panel.duplicateService(service.id)
                                    snackbar.showSnackbar(context.getString(R.string.service_duplicated, service.name))
                                    onSaved()
                                } catch (e: Exception) {
                                    snackbar.showSnackbar(errorMessage(context, e))
                                }
                            }
                        },
                        modifier = Modifier.testTag("service_duplicate"),
                    ) { Text(stringResource(R.string.service_duplicate)) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}

@Composable
internal fun weekdayName(day: Int): String = stringResource(
    when (day) {
        0 -> R.string.weekday_0
        1 -> R.string.weekday_1
        2 -> R.string.weekday_2
        3 -> R.string.weekday_3
        4 -> R.string.weekday_4
        5 -> R.string.weekday_5
        else -> R.string.weekday_6
    },
)

@Composable
private fun hoursSummary(hours: List<HoursRange>): String {
    if (hours.isEmpty()) return stringResource(R.string.resource_no_hours)
    val names = (0..6).map { weekdayName(it) }
    return hours.groupBy { it.weekday }.toSortedMap().entries.joinToString("; ") { (day, ranges) ->
        names[day] + " " + ranges.joinToString(", ") { "${it.starts}–${it.ends}" }
    }
}

@Composable
private fun ResourcesTab(panel: Panel, zone: ZoneId) {
    var version by remember { mutableIntStateOf(0) }
    val loaded = rememberLoad(version) { panel.resources() }
    var adding by remember { mutableStateOf(false) }
    var hoursOf by remember { mutableStateOf<Resource?>(null) }
    var blocksOf by remember { mutableStateOf<Resource?>(null) }
    var specialOf by remember { mutableStateOf<Resource?>(null) }
    var commissionOf by remember { mutableStateOf<Resource?>(null) }
    var bioOf by remember { mutableStateOf<Resource?>(null) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize()) {
        Loading(loaded) { resources ->
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (resources.isEmpty()) Text(stringResource(R.string.resources_empty))
                resources.forEach { resource ->
                    BorderCard(Modifier.fillMaxWidth().testTag("resource_card_${resource.id}"), padding = 14.dp, spacing = 4.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Avatar(resource.name, size = 44.dp, round = true)
                                Column(Modifier.weight(1f)) {
                                    Text(resource.name, style = MaterialTheme.typography.titleMedium)
                                    if (resource.kind.isNotBlank()) Text(resource.kind, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(resource.active, { on ->
                                    scope.launch {
                                        try {
                                            panel.setResourceActive(resource.id, on)
                                            version++
                                        } catch (e: Exception) {
                                            snackbar.showSnackbar(errorMessage(context, e))
                                        }
                                    }
                                })
                            }
                            Text(hoursSummary(resource.hours), style = MaterialTheme.typography.bodySmall)
                            if (resource.commissionPercent > 0) {
                                Text(stringResource(R.string.resource_commission, resource.commissionPercent), style = MaterialTheme.typography.bodySmall)
                            }
                            if (resource.bio.isNotBlank()) Text(resource.bio, style = MaterialTheme.typography.bodySmall)
                            FlowRow {
                                TextButton(onClick = { hoursOf = resource }) { Text(stringResource(R.string.resource_hours)) }
                                TextButton(onClick = { blocksOf = resource }) { Text(stringResource(R.string.time_off_button)) }
                                TextButton(onClick = { specialOf = resource }, modifier = Modifier.testTag("resource_special_${resource.id}")) {
                                    Text(stringResource(R.string.special_button))
                                }
                                TextButton(onClick = { commissionOf = resource }, modifier = Modifier.testTag("resource_commission_${resource.id}")) {
                                    Text(stringResource(R.string.resource_commission_button))
                                }
                                TextButton(onClick = { bioOf = resource }, modifier = Modifier.testTag("resource_bio_${resource.id}")) {
                                    Text(stringResource(R.string.resource_bio_button))
                                }
                            }
                        }
                    }
                }
                Box(Modifier.padding(36.dp))
            }
        }
        ExtendedFloatingActionButton(
            onClick = { adding = true },
            icon = { Icon(Icons.Filled.Add, null) },
            text = { Text(stringResource(R.string.resource_new)) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
    bioOf?.let { resource ->
        var bio by remember(resource.id) { mutableStateOf(resource.bio) }
        AlertDialog(
            onDismissRequest = { bioOf = null },
            title = { Text(stringResource(R.string.resource_bio_title, resource.name)) },
            text = {
                OutlinedTextField(
                    bio,
                    { bio = it.take(300) },
                    label = { Text(stringResource(R.string.resource_bio_field)) },
                    supportingText = { Text(stringResource(R.string.resource_bio_hint)) },
                    minLines = 2,
                    modifier = Modifier.testTag("resource_bio"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            try {
                                panel.setResourceBio(resource.id, bio)
                                bioOf = null
                                version++
                            } catch (e: Exception) {
                                snackbar.showSnackbar(errorMessage(context, e))
                            }
                        }
                    },
                    modifier = Modifier.testTag("resource_bio_save"),
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { bioOf = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    commissionOf?.let { resource ->
        var percent by remember(resource.id) { mutableStateOf(resource.commissionPercent.toString()) }
        val value = percent.ifBlank { "0" }.toIntOrNull()?.takeIf { it in 0..100 }
        AlertDialog(
            onDismissRequest = { commissionOf = null },
            title = { Text(stringResource(R.string.resource_commission_title, resource.name)) },
            text = {
                OutlinedTextField(
                    percent,
                    { percent = it.filter(Char::isDigit).take(3) },
                    label = { Text(stringResource(R.string.resource_commission_field)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.testTag("commission_percent"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val chosen = value ?: return@TextButton
                        scope.launch {
                            try {
                                panel.setResourceCommission(resource.id, chosen)
                                commissionOf = null
                                version++
                            } catch (e: Exception) {
                                snackbar.showSnackbar(errorMessage(context, e))
                            }
                        }
                    },
                    enabled = value != null,
                    modifier = Modifier.testTag("commission_save"),
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { commissionOf = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (adding) {
        ResourceDialog(onDismiss = { adding = false }) { name, kind ->
            adding = false
            scope.launch {
                try {
                    val created = panel.createResource(name, kind)
                    version++
                    hoursOf = created
                } catch (e: Exception) {
                    snackbar.showSnackbar(errorMessage(context, e))
                }
            }
        }
    }
    blocksOf?.let { resource ->
        BlocksDialog(
            title = stringResource(R.string.time_off_title, resource.name),
            empty = stringResource(R.string.time_off_empty),
            addLabel = stringResource(R.string.time_off_new),
            zone = zone,
            load = { panel.timeOff(resource.id) },
            add = { start, end, reason -> panel.addTimeOff(resource.id, start, end, reason) },
            remove = { panel.deleteTimeOff(resource.id, it) },
            onDismiss = { blocksOf = null },
        )
    }
    specialOf?.let { resource -> SpecialDaysDialog(panel, resource, onDismiss = { specialOf = null }) }
    hoursOf?.let { resource ->
        val others = (loaded.state as? Load.Ready)?.value.orEmpty().filter { it.id != resource.id && it.hours.isNotEmpty() }
        HoursDialog(resource, others, onDismiss = { hoursOf = null }) { hours ->
            hoursOf = null
            scope.launch {
                try {
                    panel.replaceHours(resource.id, hours)
                    version++
                } catch (e: Exception) {
                    snackbar.showSnackbar(errorMessage(context, e))
                }
            }
        }
    }
}

@Composable
private fun ResourceDialog(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.resource_new)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.resource_name)) }, singleLine = true)
                OutlinedTextField(kind, { kind = it }, label = { Text(stringResource(R.string.resource_kind)) }, singleLine = true)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name.trim(), kind.trim()) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private val clock = DateTimeFormatter.ofPattern("H:mm")

private fun parseTime(text: String): LocalTime? = runCatching { LocalTime.parse(text.trim(), clock) }.getOrNull()

/**
 * The same one or two ranges on the days picked: enough for most businesses. Days with other
 * hours can be set again day by day.
 */
@Composable
private fun HoursDialog(resource: Resource, others: List<Resource>, onDismiss: () -> Unit, onSave: (List<HoursRange>) -> Unit) {
    val first = resource.hours.groupBy { it.weekday }.values.firstOrNull().orEmpty()
    var days by remember { mutableStateOf(resource.hours.map { it.weekday }.toSet().ifEmpty { (0..4).toSet() }) }
    var from1 by remember { mutableStateOf(first.getOrNull(0)?.starts?.toString() ?: "09:00") }
    var to1 by remember { mutableStateOf(first.getOrNull(0)?.ends?.toString() ?: "13:00") }
    var from2 by remember { mutableStateOf(first.getOrNull(1)?.starts?.toString() ?: "") }
    var to2 by remember { mutableStateOf(first.getOrNull(1)?.ends?.toString() ?: "") }
    val ranges = buildList<Pair<LocalTime, LocalTime>?> {
        val a = parseTime(from1)
        val b = parseTime(to1)
        if (a == null || b == null || a >= b) {
            add(null)
            return@buildList
        }
        add(a to b)
        if (from2.isNotBlank() || to2.isNotBlank()) {
            val c = parseTime(from2)
            val d = parseTime(to2)
            add(if (c != null && d != null && c < d && c >= b) c to d else null)
        }
    }
    val valid = days.isNotEmpty() && ranges.none { it == null }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.hours_title, resource.name)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (others.isNotEmpty()) {
                    Text(stringResource(R.string.hours_copy_from), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        others.forEach { other ->
                            OutlinedButton(
                                onClick = {
                                    val shape = HoursShape.of(other.hours)
                                    days = shape.days
                                    from1 = shape.ranges.getOrNull(0)?.first?.toString().orEmpty()
                                    to1 = shape.ranges.getOrNull(0)?.second?.toString().orEmpty()
                                    from2 = shape.ranges.getOrNull(1)?.first?.toString().orEmpty()
                                    to2 = shape.ranges.getOrNull(1)?.second?.toString().orEmpty()
                                },
                                modifier = Modifier.testTag("hours_copy_${other.id}"),
                            ) { Text(other.name) }
                        }
                    }
                }
                // The usual weeks, filled in one tap.
                Text(stringResource(R.string.hours_presets), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.fodorico.turnos.domain.HoursPresets.ALL.forEach { preset ->
                        OutlinedButton(
                            onClick = {
                                days = preset.days
                                from1 = preset.ranges[0].first.toString()
                                to1 = preset.ranges[0].second.toString()
                                from2 = preset.ranges.getOrNull(1)?.first?.toString().orEmpty()
                                to2 = preset.ranges.getOrNull(1)?.second?.toString().orEmpty()
                            },
                            modifier = Modifier.testTag("hours_preset_${preset.key}"),
                        ) { Text(stringResource(presetLabel(preset.key))) }
                    }
                }
                Text(stringResource(R.string.hours_days), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (0..6).forEach { day ->
                        FilterChip(day in days, { days = if (day in days) days - day else days + day }, label = { Text(weekdayName(day)) })
                    }
                }
                Text(stringResource(R.string.hours_morning), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(from1, { from1 = it }, label = { Text(stringResource(R.string.hours_from)) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(to1, { to1 = it }, label = { Text(stringResource(R.string.hours_to)) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Text(stringResource(R.string.hours_afternoon), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(from2, { from2 = it }, label = { Text(stringResource(R.string.hours_from)) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(to2, { to2 = it }, label = { Text(stringResource(R.string.hours_to)) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                if (!valid) Text(stringResource(R.string.hours_invalid), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val pairs = ranges.filterNotNull()
                    onSave(days.sorted().flatMap { day -> pairs.map { (from, to) -> HoursRange(day, from, to) } })
                },
                enabled = valid,
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun BusinessTab(deps: AppDeps, panel: Panel, business: Business, onChanged: () -> Unit, back: () -> Unit) {
    // With a server, the booking web is at the server's own address.
    val webLink = deps.serverUrl?.takeIf { !deps.demo }?.trimEnd('/')?.let { "$it/${business.slug}" }
    val shareText = if (webLink != null) {
        stringResource(R.string.share_business_web_text, business.name, webLink)
    } else {
        stringResource(R.string.share_business_text, business.name, business.slug)
    }
    var editing by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    var outbox by remember { mutableStateOf(false) }
    var waitlist by remember { mutableStateOf(false) }
    var reports by remember { mutableStateOf(false) }
    var reviewing by remember { mutableStateOf(false) }
    var team by remember { mutableStateOf(false) }
    var cashOpen by remember { mutableStateOf(false) }
    var productsOpen by remember { mutableStateOf(false) }
    var expensesOpen by remember { mutableStateOf(false) }
    var activityOpen by remember { mutableStateOf(false) }
    var calendar by remember { mutableStateOf(false) }
    var sales by remember { mutableStateOf(false) }
    var campaigns by remember { mutableStateOf(false) }
    var clubOpen by remember { mutableStateOf("") }
    var faqOpen by remember { mutableStateOf(false) }
    val simple = LocalSimpleMode.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BorderCard(modifier = Modifier.fillMaxWidth(), padding = 18.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(business.name, color = ServiceColors.argb(business.brandColor)?.let { Color(it) })
                Column(Modifier.weight(1f)) {
                    Text(business.name, style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.business_link), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(business.slug, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("business_slug"))
                }
            }
            Text(stringResource(R.string.business_link_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        webLink?.let { link ->
            Text(stringResource(R.string.business_web_hint, link), modifier = Modifier.testTag("business_web"))
            if (!simple) {
            val widget = "<iframe src=\"${link.substringBeforeLast('/')}/embed/${business.slug}\" width=\"100%\" height=\"720\" style=\"border:0\"></iframe>"
            Text(stringResource(R.string.business_poster_hint, "$link/afiche"), style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { deps.onShare(widget) }) { Text(stringResource(R.string.business_widget_share)) }
            }
        }
            Button(onClick = { deps.onShare(shareText) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.business_share))
            }
        }
        // Online bookings on or paused for a while, in one tap.
        var pausing by remember { mutableStateOf(false) }
        BorderCard(modifier = Modifier.fillMaxWidth().testTag("business_online")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.online_bookings), style = MaterialTheme.typography.titleMedium)
                    Text(
                        business.onlinePausedUntil?.takeIf { business.onlinePaused }?.let { stringResource(R.string.online_paused_until_hint, day(it)) }
                            ?: stringResource(if (business.onlinePaused) R.string.online_paused_hint else R.string.online_open_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = !business.onlinePaused,
                    enabled = !pausing,
                    onCheckedChange = { open ->
                        pausing = true
                        scope.launch {
                            try {
                                panel.setOnlinePaused(!open)
                                snackbar.showSnackbar(context.getString(if (open) R.string.online_opened else R.string.online_paused))
                                onChanged()
                            } catch (e: Exception) {
                                snackbar.showSnackbar(errorMessage(context, e))
                            } finally {
                                pausing = false
                            }
                        }
                    },
                    modifier = Modifier.testTag("online_switch"),
                )
            }
        }
        SimpleModeCard(deps)
        GroupLabel(stringResource(R.string.business_profile), modifier = Modifier.padding(top = 8.dp, start = 4.dp))
        BorderCard(modifier = Modifier.fillMaxWidth()) {
            with(business.profile) {
                listOf(description, address, phone, whatsapp, instagram).filter { it.isNotBlank() }.forEach { Text(it) }
            }
        }
        // The booking rules are for those who tune them; simple mode leaves them out.
        if (!simple) {
        GroupLabel(stringResource(R.string.business_rules), modifier = Modifier.padding(top = 8.dp, start = 4.dp))
        BorderCard(modifier = Modifier.fillMaxWidth()) {
        if (business.requiresApproval) Text(stringResource(R.string.business_approval))
        Text(stringResource(R.string.business_hold, business.depositHoldMinutes))
        Text(stringResource(R.string.business_cancel, business.cancelUntilHours))
        Text(stringResource(R.string.business_notice, business.minNoticeMinutes, business.maxDaysAhead))
        if (business.noShowLimit > 0) {
            val rule = if (business.noShowRule == NoShowRule.BLOCK) R.string.business_no_show_block else R.string.business_no_show_deposit
            Text(stringResource(rule, business.noShowLimit), modifier = Modifier.testTag("business_no_show_rule"))
        }
        if (business.maxActiveBookings > 0) {
            Text(stringResource(R.string.business_max_active, business.maxActiveBookings), modifier = Modifier.testTag("business_max_active"))
        }
        Text(
            if (business.reminderHours > 0) stringResource(R.string.business_reminder, business.reminderHours)
            else stringResource(R.string.business_no_reminder),
        )
        if (business.loyaltyVisits > 0) {
            Text(
                if (business.loyaltyReward.isNotBlank()) stringResource(R.string.loyalty_rule, business.loyaltyVisits, business.loyaltyReward)
                else stringResource(R.string.loyalty_rule_no_reward, business.loyaltyVisits),
            )
        }
        }
        }
        MenuGroup(stringResource(R.string.group_business)) {
            MenuRow(Icons.Filled.Edit, stringResource(R.string.business_edit), Modifier.testTag("business_edit")) { editing = true }
            MenuRow(Icons.Filled.Lock, stringResource(R.string.closures_title), Modifier.testTag("business_closures")) { closing = true }
            if (!simple) MenuRow(Icons.Filled.Info, stringResource(R.string.faq_title), Modifier.testTag("business_faq")) { faqOpen = true }
            MenuRow(Icons.Filled.Person, stringResource(R.string.team_title), Modifier.testTag("business_team")) { team = true }
            if (!simple) MenuRow(Icons.Filled.DateRange, stringResource(R.string.calendar_title), Modifier.testTag("business_calendar")) { calendar = true }
            if (!simple) MenuRow(Icons.Filled.PlayArrow, stringResource(R.string.clock_title), Modifier.testTag("business_clock")) { clubOpen = "clock" }
            if (!simple) MenuRow(Icons.Filled.Person, stringResource(R.string.line_title), Modifier.testTag("business_line")) { clubOpen = "line" }
            if (!simple) MenuRow(Icons.Filled.DateRange, stringResource(R.string.day_help_title), Modifier.testTag("business_day_help")) { clubOpen = "day_help" }
            if (!simple) MenuRow(Icons.Filled.Settings, stringResource(R.string.back_office_title), Modifier.testTag("business_back_office")) { clubOpen = "back_office" }
            if (!simple) MenuRow(Icons.Filled.Settings, stringResource(R.string.more_settings_title), Modifier.testTag("business_more_settings")) { clubOpen = "more_settings" }
            if (!simple) MenuRow(Icons.Filled.Check, stringResource(R.string.todos_title), Modifier.testTag("business_todos")) { clubOpen = "todos" }
            if (!simple) MenuRow(Icons.Filled.Check, stringResource(R.string.checklist_title), Modifier.testTag("business_checklist")) { clubOpen = "checklist" }
            if (!simple) MenuRow(Icons.Filled.DateRange, stringResource(R.string.polls_title), Modifier.testTag("business_polls")) { clubOpen = "polls" }
            if (!simple) MenuRow(Icons.Filled.ShoppingCart, stringResource(R.string.stock_title), Modifier.testTag("business_stock")) { clubOpen = "stock" }
            if (!simple) MenuRow(Icons.Filled.Share, stringResource(R.string.pay_links_title), Modifier.testTag("business_pay_links")) { clubOpen = "pay_links" }
            if (!simple) MenuRow(Icons.Filled.Home, stringResource(R.string.locations_title), Modifier.testTag("business_locations")) { clubOpen = "locations" }
            if (!simple) MenuRow(Icons.Filled.Build, stringResource(R.string.integrations_title), Modifier.testTag("business_integrations")) { clubOpen = "integrations" }
            if (!simple) MenuRow(Icons.Filled.Notifications, stringResource(R.string.delay_title), Modifier.testTag("business_delay")) { clubOpen = "delay" }
            if (!simple) MenuRow(Icons.Filled.DateRange, stringResource(R.string.holidays_title), Modifier.testTag("business_holidays")) { clubOpen = "holidays" }
            if (!simple) MenuRow(Icons.Filled.Notifications, stringResource(R.string.automations_title), Modifier.testTag("business_automations")) { clubOpen = "automations" }
            if (!simple) MenuRow(Icons.Filled.Edit, stringResource(R.string.forms_title), Modifier.testTag("business_forms")) { clubOpen = "forms" }
            if (!simple) MenuRow(Icons.Filled.Search, stringResource(R.string.finder_title), Modifier.testTag("business_finder")) { clubOpen = "finder" }
            MenuRow(Icons.Filled.Search, stringResource(R.string.search_title), Modifier.testTag("business_search")) { clubOpen = "search" }
        }
        // Every row here is for the full mode, so simple mode skips the group and its title.
        if (!simple) {
        MenuGroup(stringResource(R.string.group_customers)) {
            if (!simple) MenuRow(Icons.Filled.Email, stringResource(R.string.messages_title), Modifier.testTag("business_messages")) { outbox = true }
            if (!simple) MenuRow(Icons.Filled.Notifications, stringResource(R.string.waitlist_title), Modifier.testTag("business_waitlist")) { waitlist = true }
            if (!simple) MenuRow(Icons.AutoMirrored.Filled.Send, stringResource(R.string.campaigns_title), Modifier.testTag("business_campaigns")) { campaigns = true }
            if (!simple) MenuRow(Icons.Filled.Star, stringResource(R.string.sales_title), Modifier.testTag("business_sales")) { sales = true }
            if (!simple) MenuRow(Icons.Filled.Favorite, stringResource(R.string.memberships_title), Modifier.testTag("business_memberships")) { clubOpen = "memberships" }
            if (!simple) MenuRow(Icons.Filled.Warning, stringResource(R.string.charges_title), Modifier.testTag("business_charges")) { clubOpen = "charges" }
            if (!simple) MenuRow(Icons.Filled.AddCircle, stringResource(R.string.links_title), Modifier.testTag("business_links")) { clubOpen = "links" }
            if (!simple) MenuRow(Icons.Filled.MailOutline, stringResource(R.string.quotes_title), Modifier.testTag("business_quotes")) { clubOpen = "quotes" }
            if (!simple) MenuRow(Icons.Filled.Face, stringResource(R.string.customer_tools_title), Modifier.testTag("business_customer_tools")) { clubOpen = "customer_tools" }
            if (!simple) MenuRow(Icons.Filled.ThumbUp, stringResource(R.string.reviews_title), Modifier.testTag("business_reviews")) { reviewing = true }
            if (!simple) MenuRow(Icons.Filled.Share, stringResource(R.string.export_customers), Modifier.testTag("business_export")) {
                scope.launch {
                    try {
                        deps.onShare(panel.exportCustomers())
                    } catch (e: Exception) {
                        snackbar.showSnackbar(errorMessage(context, e))
                    }
                }
            }
        }
        }
        MenuGroup(stringResource(R.string.group_numbers)) {
            MenuRow(Icons.AutoMirrored.Filled.List, stringResource(R.string.reports_title), Modifier.testTag("business_reports")) { reports = true }
            MenuRow(Icons.Filled.CheckCircle, stringResource(R.string.cash_title), Modifier.testTag("business_cash")) { cashOpen = true }
            if (!simple) MenuRow(Icons.Filled.ShoppingCart, stringResource(R.string.products_title), Modifier.testTag("business_products")) { productsOpen = true }
            if (!simple) MenuRow(Icons.Filled.Create, stringResource(R.string.expenses_title), Modifier.testTag("business_expenses")) { expensesOpen = true }
            if (!simple) MenuRow(Icons.Filled.Build, stringResource(R.string.supplies_title), Modifier.testTag("business_supplies")) { clubOpen = "supplies" }
            if (!simple) MenuRow(Icons.Filled.Info, stringResource(R.string.club_reports_title), Modifier.testTag("business_club_reports")) { clubOpen = "reports" }
            if (!simple) MenuRow(Icons.Filled.Info, stringResource(R.string.activity_title), Modifier.testTag("business_activity")) { activityOpen = true }
        }
        if (deps.account != null) {
            MenuGroup(stringResource(R.string.group_account)) {
                MenuRow(Icons.AutoMirrored.Filled.ExitToApp, stringResource(R.string.sign_out)) { deps.onSignOut() }
            }
        }
        TextButton(onClick = back) { Text(stringResource(R.string.back)) }
    }
    if (faqOpen) {
        FaqDialog(panel, business, onDismiss = { faqOpen = false }) {
            faqOpen = false
            onChanged()
        }
    }
    if (editing) {
        BusinessDialog(panel, business, onDismiss = { editing = false }) {
            editing = false
            onChanged()
        }
    }
    if (closing) {
        BlocksDialog(
            title = stringResource(R.string.closures_title),
            empty = stringResource(R.string.closures_empty),
            addLabel = stringResource(R.string.closure_new),
            zone = business.timezone,
            load = { panel.closures() },
            add = { start, end, reason -> panel.addClosure(start, end, reason) },
            remove = { panel.deleteClosure(it) },
            onDismiss = { closing = false },
        )
    }
    if (outbox) MessagesDialog(panel, business, onDismiss = { outbox = false })
    if (waitlist) WaitlistDialog(panel, onDismiss = { waitlist = false })
    if (reports) ReportDialog(deps, panel, business, onDismiss = { reports = false })
    if (reviewing) ReviewsDialog(panel, onDismiss = { reviewing = false })
    if (team) TeamDialog(panel, onDismiss = { team = false })
    if (cashOpen) CashDialog(deps, panel, business, onDismiss = { cashOpen = false })
    if (productsOpen) ProductsDialog(panel, business, onDismiss = { productsOpen = false })
    if (expensesOpen) ExpensesDialog(deps, panel, business, onDismiss = { expensesOpen = false })
    if (activityOpen) ActivityDialog(deps, panel, business, onDismiss = { activityOpen = false })
    if (calendar) CalendarDialog(deps, panel, onDismiss = { calendar = false })
    if (sales) SalesDialog(deps, panel, business, onDismiss = { sales = false })
    if (campaigns) CampaignsDialog(panel, onDismiss = { campaigns = false })
    val clubToday = LocalDate.now(deps.clock.withZone(business.timezone))
    val closeClub = { clubOpen = "" }
    when (clubOpen) {
        "memberships" -> MembershipsDialog(panel, business, onDismiss = closeClub)
        "charges" -> ChargesDialog(panel, business, clubToday, onDismiss = closeClub)
        "links" -> OneUseLinksDialog(deps, panel, business, onDismiss = closeClub)
        "quotes" -> PriceQuotesDialog(deps, panel, business, onDismiss = closeClub)
        "supplies" -> SuppliesDialog(deps, panel, business, clubToday, onDismiss = closeClub)
        "clock" -> ClockDialog(panel, business, clubToday, onDismiss = closeClub)
        "todos" -> TodosDialog(panel, onDismiss = closeClub)
        "checklist" -> ChecklistDialog(panel, clubToday, onDismiss = closeClub)
        "polls" -> PollsDialog(deps, panel, business, clubToday, onDismiss = closeClub)
        "stock" -> StockDialog(deps, panel, business, onDismiss = closeClub)
        "pay_links" -> PayLinksDialog(deps, panel, business, onDismiss = closeClub)
        "locations" -> LocationsDialog(panel, onDismiss = closeClub)
        "integrations" -> IntegrationsDialog(deps, panel, onDismiss = closeClub)
        "automations" -> AutomationsDialog(panel, onDismiss = closeClub)
        "delay" -> DelayDialog(panel, onDismiss = closeClub)
        "holidays" -> HolidaysDialog(panel, business.timezone, onDismiss = closeClub)
        "forms" -> IntakeFormsDialog(panel, onDismiss = closeClub)
        "finder" -> FinderDialog(panel, onDismiss = closeClub)
        "search" -> PanelSearchDialog(panel, business, onDismiss = closeClub)
        "reports" -> ClubReportsDialog(deps, panel, business, clubToday, onDismiss = closeClub)
        "line" -> LineDialog(panel, business, onDismiss = closeClub)
        "day_help" -> DayHelpDialog(panel, business, onDismiss = closeClub)
        "customer_tools" -> CustomersToolsDialog(deps, panel, onDismiss = closeClub)
        "back_office" -> BackOfficeDialog(deps, panel, business, clubToday, onDismiss = closeClub)
        "more_settings" -> MoreSettingsDialog(panel, business, onDismiss = closeClub)
    }
}

@Composable
private fun BusinessDialog(panel: Panel, business: Business, onDismiss: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf(business.name) }
    var description by remember { mutableStateOf(business.profile.description) }
    var address by remember { mutableStateOf(business.profile.address) }
    var phone by remember { mutableStateOf(business.profile.phone) }
    var whatsapp by remember { mutableStateOf(business.profile.whatsapp) }
    var instagram by remember { mutableStateOf(business.profile.instagram) }
    var approval by remember { mutableStateOf(business.requiresApproval) }
    var step by remember { mutableStateOf(business.slotStepMinutes.toString()) }
    var notice by remember { mutableStateOf(business.minNoticeMinutes.toString()) }
    var days by remember { mutableStateOf(business.maxDaysAhead.toString()) }
    var hold by remember { mutableStateOf(business.depositHoldMinutes.toString()) }
    var cancelHours by remember { mutableStateOf(business.cancelUntilHours.toString()) }
    var reminder by remember { mutableStateOf(business.reminderHours.toString()) }
    var loyaltyVisits by remember { mutableStateOf(business.loyaltyVisits.toString()) }
    var loyaltyReward by remember { mutableStateOf(business.loyaltyReward) }
    var fullPayment by remember { mutableStateOf(business.allowFullPayment) }
    var noShowLimit by remember { mutableStateOf(business.noShowLimit.toString()) }
    var noShowRule by remember { mutableStateOf(business.noShowRule) }
    var maxActive by remember { mutableStateOf(business.maxActiveBookings.toString()) }
    var policy by remember { mutableStateOf(business.bookingPolicy) }
    var announcement by remember { mutableStateOf(business.announcement) }
    var thanks by remember { mutableStateOf(business.thanksMessage) }
    var goalText by remember { mutableStateOf(business.monthlyGoalMinor.takeIf { it > 0 }?.let { Money.format(it, business.currency).replace("$", "").trim() }.orEmpty()) }
    val goal = if (goalText.isBlank()) 0L else Money.parse(goalText, business.currency)
    var birthdayGreeting by remember { mutableStateOf(business.birthdayGreeting) }
    var birthdayMessage by remember { mutableStateOf(business.birthdayMessage) }
    var brand by remember { mutableStateOf(business.brandColor) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val numbers = listOf(
        step.toIntOrNull()?.takeIf { it in 5..240 },
        notice.toIntOrNull()?.takeIf { it in 0..43_200 },
        days.toIntOrNull()?.takeIf { it in 1..365 },
        hold.toIntOrNull()?.takeIf { it in 5..1_440 },
        cancelHours.toIntOrNull()?.takeIf { it in 0..720 },
        reminder.toIntOrNull()?.takeIf { it in 0..168 },
        loyaltyVisits.ifBlank { "0" }.toIntOrNull()?.takeIf { it in 0..100 },
        noShowLimit.ifBlank { "0" }.toIntOrNull()?.takeIf { it in 0..20 },
        maxActive.ifBlank { "0" }.toIntOrNull()?.takeIf { it in 0..50 },
    )
    val valid = name.isNotBlank() && numbers.none { it == null } && goal != null
    var more by remember { mutableStateOf(false) }
    val full = !LocalSimpleMode.current || more
    @Composable
    fun field(value: String, onChange: (String) -> Unit, label: Int, digits: Boolean = false) {
        OutlinedTextField(
            value,
            { onChange(if (digits) it.filter(Char::isDigit) else it) },
            label = { Text(stringResource(label)) },
            singleLine = true,
            keyboardOptions = if (digits) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.business_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                field(name, { name = it }, R.string.business_name)
                Text(stringResource(R.string.business_profile), style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(description, { description = it }, label = { Text(stringResource(R.string.business_description)) }, modifier = Modifier.fillMaxWidth())
                field(address, { address = it }, R.string.business_address)
                field(phone, { phone = it }, R.string.business_phone)
                field(whatsapp, { whatsapp = it }, R.string.business_whatsapp)
                if (full) {
                field(instagram, { instagram = it }, R.string.business_instagram)
                Text(stringResource(R.string.business_rules), style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(approval, { approval = it })
                    Column(Modifier.padding(start = 8.dp)) {
                        Text(stringResource(R.string.business_approval))
                        Text(stringResource(R.string.business_approval_hint), style = MaterialTheme.typography.bodySmall)
                    }
                }
                field(step, { step = it }, R.string.rule_step, digits = true)
                field(notice, { notice = it }, R.string.rule_notice, digits = true)
                field(days, { days = it }, R.string.rule_days, digits = true)
                field(hold, { hold = it }, R.string.rule_hold, digits = true)
                field(cancelHours, { cancelHours = it }, R.string.rule_cancel, digits = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(fullPayment, { fullPayment = it }, modifier = Modifier.testTag("business_full_payment"))
                    Column(Modifier.padding(start = 8.dp)) {
                        Text(stringResource(R.string.business_full_payment))
                        Text(stringResource(R.string.business_full_payment_hint), style = MaterialTheme.typography.bodySmall)
                    }
                }
                field(reminder, { reminder = it }, R.string.rule_reminder, digits = true)
                Text(stringResource(R.string.loyalty_title), style = MaterialTheme.typography.labelLarge)
                field(loyaltyVisits, { loyaltyVisits = it }, R.string.loyalty_visits, digits = true)
                field(loyaltyReward, { loyaltyReward = it.take(120) }, R.string.loyalty_reward)
                Text(stringResource(R.string.no_show_title), style = MaterialTheme.typography.labelLarge)
                field(noShowLimit, { noShowLimit = it }, R.string.no_show_limit, digits = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(NoShowRule.DEPOSIT to R.string.no_show_deposit, NoShowRule.BLOCK to R.string.no_show_block).forEach { (rule, label) ->
                        FilterChip(noShowRule == rule, { noShowRule = rule }, label = { Text(stringResource(label)) }, modifier = Modifier.testTag("no_show_${rule.wire}"))
                    }
                }
                Text(stringResource(R.string.policy_settings), style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    policy,
                    { policy = it.take(1000) },
                    label = { Text(stringResource(R.string.policy_field)) },
                    supportingText = { Text(stringResource(R.string.policy_hint)) },
                    modifier = Modifier.fillMaxWidth().testTag("business_policy"),
                )
                OutlinedTextField(
                    announcement,
                    { announcement = it.take(300) },
                    label = { Text(stringResource(R.string.announcement_field)) },
                    supportingText = { Text(stringResource(R.string.announcement_hint)) },
                    modifier = Modifier.fillMaxWidth().testTag("business_announcement_field"),
                )
                OutlinedTextField(
                    thanks,
                    { thanks = it.take(300) },
                    label = { Text(stringResource(R.string.thanks_field)) },
                    supportingText = { Text(stringResource(R.string.thanks_hint)) },
                    modifier = Modifier.fillMaxWidth().testTag("business_thanks_field"),
                )
                OutlinedTextField(
                    goalText,
                    { goalText = it.take(16) },
                    label = { Text(stringResource(R.string.month_goal_field)) },
                    supportingText = { Text(stringResource(R.string.month_goal_hint)) },
                    singleLine = true,
                    isError = goal == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("business_month_goal"),
                )
                Text(stringResource(R.string.max_active_title), style = MaterialTheme.typography.labelLarge)
                field(maxActive, { maxActive = it }, R.string.max_active, digits = true)
                Text(stringResource(R.string.birthday_title), style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(birthdayGreeting, { birthdayGreeting = it }, modifier = Modifier.testTag("business_birthday"))
                    Text(stringResource(R.string.birthday_greeting))
                }
                if (birthdayGreeting) {
                    OutlinedTextField(
                        birthdayMessage,
                        { birthdayMessage = it.take(300) },
                        label = { Text(stringResource(R.string.birthday_message)) },
                        supportingText = { Text(stringResource(R.string.birthday_message_hint)) },
                        modifier = Modifier.fillMaxWidth().testTag("business_birthday_message"),
                    )
                }
                Text(stringResource(R.string.brand_color_title), style = MaterialTheme.typography.labelLarge)
                Text(stringResource(R.string.brand_color_hint), style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(brand.isEmpty(), { brand = "" }, label = { Text(stringResource(R.string.brand_color_none)) }, modifier = Modifier.testTag("brand_none"))
                    ServiceColors.PALETTE.forEach { hex ->
                        val chosen = brand.equals(hex, ignoreCase = true)
                        Box(
                            Modifier.size(32.dp).clip(CircleShape).background(Color(ServiceColors.argb(hex)!!))
                                .border(if (chosen) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                .clickable { brand = hex }.testTag("brand_$hex"),
                        )
                    }
                }
                }
                if (!full) TextButton(onClick = { more = true }, modifier = Modifier.testTag("business_more")) { Text(stringResource(R.string.simple_more_options)) }
                if (!valid) Text(stringResource(R.string.rules_invalid), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val values = numbers.map { it ?: return@TextButton }
                    val settings = BusinessSettings(
                        name = name.trim(),
                        profile = Profile(description.trim(), address.trim(), phone.trim(), whatsapp.trim(), instagram.trim().removePrefix("@")),
                        requiresApproval = approval,
                        slotStepMinutes = values[0],
                        minNoticeMinutes = values[1],
                        maxDaysAhead = values[2],
                        depositHoldMinutes = values[3],
                        cancelUntilHours = values[4],
                        reminderHours = values[5],
                        loyaltyVisits = values[6],
                        loyaltyReward = loyaltyReward.trim(),
                        allowFullPayment = fullPayment,
                        noShowLimit = values[7],
                        noShowRule = noShowRule,
                        birthdayGreeting = birthdayGreeting,
                        birthdayMessage = birthdayMessage.trim(),
                        maxActiveBookings = values[8],
                        bookingPolicy = policy.trim(),
                        announcement = announcement.trim(),
                        onlinePaused = business.onlinePaused,
                        onlinePausedUntil = business.onlinePausedUntil,
                        thanksMessage = thanks.trim(),
                        monthlyGoalMinor = goal ?: return@TextButton,
                        brandColor = brand,
                    )
                    scope.launch {
                        try {
                            panel.updateBusiness(settings)
                            snackbar.showSnackbar(context.getString(R.string.profile_saved))
                            onSaved()
                        } catch (e: Exception) {
                            snackbar.showSnackbar(errorMessage(context, e))
                        }
                    }
                },
                enabled = valid,
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private val isoDay = DateTimeFormatter.ISO_LOCAL_DATE

/** The stretch from [from] to [to] (both included) in [zone]; with [startTime] and [endTime], those
 *  hours of each day are joined into one stretch only when it's a single day. */
fun blockRange(from: String, to: String, startTime: String, endTime: String, zone: ZoneId): Pair<Instant, Instant>? {
    val first = runCatching { LocalDate.parse(from.trim(), isoDay) }.getOrNull() ?: return null
    val last = if (to.isBlank()) first else runCatching { LocalDate.parse(to.trim(), isoDay) }.getOrNull() ?: return null
    if (last < first) return null
    if (startTime.isBlank() && endTime.isBlank()) {
        return first.atStartOfDay(zone).toInstant() to last.plusDays(1).atStartOfDay(zone).toInstant()
    }
    val a = parseTime(startTime) ?: return null
    val b = parseTime(endTime) ?: return null
    if (a >= b) return null
    return first.atTime(a).atZone(zone).toInstant() to last.atTime(b).atZone(zone).toInstant()
}

/** A list of blocks (a resource's time off, or the business's closures) with add and remove. */
@Composable
private fun BlocksDialog(
    title: String,
    empty: String,
    addLabel: String,
    zone: ZoneId,
    load: suspend () -> List<Block>,
    add: suspend (Instant, Instant, String) -> Block,
    remove: suspend (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var version by remember { mutableIntStateOf(0) }
    val blocks = rememberLoad(version) { load() }
    var from by remember { mutableStateOf("") }
    var to by remember { mutableStateOf("") }
    var startTime by remember { mutableStateOf("") }
    var endTime by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val range = blockRange(from, to, startTime, endTime, zone)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Loading(blocks) { items ->
                    if (items.isEmpty()) Text(empty)
                    items.forEach { block ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.block_line, shortDateTime(block.startsAt, zone), shortDateTime(block.endsAt, zone)))
                                if (block.reason.isNotBlank()) Text(block.reason, style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = {
                                scope.launch {
                                    try {
                                        remove(block.id)
                                        version++
                                    } catch (e: Exception) {
                                        snackbar.showSnackbar(errorMessage(context, e))
                                    }
                                }
                            }) { Text(stringResource(R.string.block_delete)) }
                        }
                    }
                }
                Text(addLabel, style = MaterialTheme.typography.labelLarge)
                Text(stringResource(R.string.block_dates_hint), style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(from, { from = it }, label = { Text(stringResource(R.string.block_from)) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(to, { to = it }, label = { Text(stringResource(R.string.block_to)) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Text(stringResource(R.string.block_hours), style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(startTime, { startTime = it }, label = { Text(stringResource(R.string.hours_from)) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(endTime, { endTime = it }, label = { Text(stringResource(R.string.hours_to)) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(reason, { reason = it }, label = { Text(stringResource(R.string.block_reason)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = {
                        val (start, end) = range ?: return@Button
                        scope.launch {
                            try {
                                add(start, end, reason.trim())
                                from = ""
                                to = ""
                                startTime = ""
                                endTime = ""
                                reason = ""
                                version++
                            } catch (e: Exception) {
                                snackbar.showSnackbar(errorMessage(context, e))
                            }
                        }
                    },
                    enabled = range != null,
                ) { Text(addLabel) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

/** A date's own hours for a resource, which replace the weekly ones that day. */
@Composable
private fun SpecialDaysDialog(panel: Panel, resource: Resource, onDismiss: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    val days = rememberLoad(version) { panel.specialDays(resource.id) }
    var dayText by remember { mutableStateOf("") }
    var from by remember { mutableStateOf("") }
    var to by remember { mutableStateOf("") }
    var from2 by remember { mutableStateOf("") }
    var to2 by remember { mutableStateOf("") }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val date = runCatching { LocalDate.parse(dayText.trim()) }.getOrNull()
    val ranges = specialRanges(from, to, from2, to2)
    fun save(target: LocalDate, hours: List<SpecialRange>) {
        scope.launch {
            try {
                panel.setSpecialDay(resource.id, target, hours)
                version++
                if (hours.isNotEmpty()) {
                    dayText = ""; from = ""; to = ""; from2 = ""; to2 = ""
                }
            } catch (e: Exception) {
                snackbar.showSnackbar(errorMessage(context, e))
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.special_title, resource.name)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.special_note), style = MaterialTheme.typography.bodySmall)
                val rangeWords = stringResource(R.string.block_line, "{a}", "{b}")
                Loading(days) { items ->
                    if (items.isEmpty()) Text(stringResource(R.string.special_empty))
                    items.forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(day(item.day), style = MaterialTheme.typography.labelLarge)
                                Text(item.hours.joinToString(" · ") { rangeWords.replace("{a}", it.starts.toString()).replace("{b}", it.ends.toString()) }, style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { save(item.day, emptyList()) }, modifier = Modifier.testTag("special_remove_${item.day}")) {
                                Text(stringResource(R.string.special_remove))
                            }
                        }
                    }
                }
                Text(stringResource(R.string.special_new), style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    dayText,
                    { dayText = it },
                    label = { Text(stringResource(R.string.special_day)) },
                    supportingText = { Text(stringResource(R.string.block_dates_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("special_day"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(from, { from = it }, label = { Text(stringResource(R.string.hours_from)) }, singleLine = true, modifier = Modifier.weight(1f).testTag("special_from"))
                    OutlinedTextField(to, { to = it }, label = { Text(stringResource(R.string.hours_to)) }, singleLine = true, modifier = Modifier.weight(1f).testTag("special_to"))
                }
                Text(stringResource(R.string.hours_afternoon), style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(from2, { from2 = it }, label = { Text(stringResource(R.string.hours_from)) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(to2, { to2 = it }, label = { Text(stringResource(R.string.hours_to)) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                if ((dayText.isNotBlank() && date == null) || (from.isNotBlank() && ranges == null)) {
                    Text(stringResource(R.string.hours_invalid), style = MaterialTheme.typography.bodySmall)
                }
                Button(
                    onClick = { save(date ?: return@Button, ranges ?: return@Button) },
                    enabled = date != null && !ranges.isNullOrEmpty(),
                    modifier = Modifier.fillMaxWidth().testTag("special_save"),
                ) { Text(stringResource(R.string.save)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

/** The ranges typed for a special day: the first is needed, the second is optional. Null when
 *  a time can't be read, a range ends before it starts, or the two overlap. */
internal fun specialRanges(from: String, to: String, from2: String, to2: String): List<SpecialRange>? {
    fun time(text: String) = runCatching { LocalTime.parse(text.trim().let { if (it.length == 4) "0$it" else it }) }.getOrNull()
    fun range(a: String, b: String): SpecialRange? {
        val start = time(a) ?: return null
        val end = time(b) ?: return null
        return if (start < end) SpecialRange(start, end) else null
    }
    val first = range(from, to) ?: return null
    if (from2.isBlank() && to2.isBlank()) return listOf(first)
    val second = range(from2, to2) ?: return null
    val sorted = listOf(first, second).sortedBy { it.starts }
    return if (sorted[1].starts < sorted[0].ends) null else sorted
}


/** The questions customers ask, with the business's answers, shown on its page. */
@Composable
private fun FaqDialog(panel: Panel, business: Business, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val items = remember { mutableStateListOf<FaqItem>().apply { addAll(business.faq) } }
    var saving by remember { mutableStateOf(false) }
    val complete = items.all { it.question.isNotBlank() && it.answer.isNotBlank() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.faq_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.faq_hint), style = MaterialTheme.typography.bodySmall)
                items.forEachIndexed { index, item ->
                    BorderCard(Modifier.fillMaxWidth(), padding = 12.dp) {
                        OutlinedTextField(
                            item.question,
                            { items[index] = item.copy(question = it.take(200)) },
                            label = { Text(stringResource(R.string.faq_question)) },
                            modifier = Modifier.fillMaxWidth().testTag("faq_question_$index"),
                        )
                        OutlinedTextField(
                            item.answer,
                            { items[index] = item.copy(answer = it.take(1000)) },
                            label = { Text(stringResource(R.string.faq_answer)) },
                            modifier = Modifier.fillMaxWidth().testTag("faq_answer_$index"),
                            minLines = 2,
                        )
                        TextButton(onClick = { items.removeAt(index) }, modifier = Modifier.testTag("faq_remove_$index")) {
                            Text(stringResource(R.string.faq_remove))
                        }
                    }
                }
                if (items.size < 15) {
                    OutlinedButton(onClick = { items.add(FaqItem("", "")) }, modifier = Modifier.fillMaxWidth().testTag("faq_add")) {
                        Text(stringResource(R.string.faq_add))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    saving = true
                    scope.launch {
                        try {
                            panel.saveFaq(items.toList())
                            onSaved()
                        } catch (e: Exception) {
                            snackbar.showSnackbar(errorMessage(context, e))
                        } finally {
                            saving = false
                        }
                    }
                },
                enabled = complete && !saving,
                modifier = Modifier.testTag("faq_save"),
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** The day's note for the team, and a message to everyone booked that day. */
@Composable
private fun DayTools(panel: Panel, date: LocalDate, today: LocalDate, onChanged: () -> Unit) {
    val note = rememberLoad(date, "note") { runCatching { panel.dayNote(date) }.getOrDefault("") }
    var editing by remember { mutableStateOf(false) }
    var noticing by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val text = (note.state as? Load.Ready)?.value.orEmpty()
    if (date == today) PanelQueueCard(panel)
    BorderCard(modifier = Modifier.fillMaxWidth().testTag("day_tools")) {
        Text(
            if (text.isBlank()) stringResource(R.string.day_note_empty) else text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (text.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("day_note_text"),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { editing = true }, modifier = Modifier.testTag("day_note_edit")) { Text(stringResource(R.string.day_note_edit)) }
            TextButton(onClick = { noticing = true }, modifier = Modifier.testTag("day_notice_open")) { Text(stringResource(R.string.day_notice_open)) }
            // Ask the day's customers to confirm, and send tomorrow's agenda to each professional (simulated).
            if (!date.isBefore(today)) {
                TextButton(onClick = {
                    scope.launch {
                        try {
                            val sent = panel.askConfirm(date)
                            snackbar.showSnackbar(context.getString(R.string.ask_confirm_done, sent))
                        } catch (e: Exception) {
                            snackbar.showSnackbar(errorMessage(context, e))
                        }
                    }
                }, modifier = Modifier.testTag("day_ask_confirm")) { Text(stringResource(R.string.ask_confirm)) }
            }
            TextButton(onClick = {
                scope.launch {
                    try {
                        val sent = panel.tomorrowToTeam()
                        snackbar.showSnackbar(context.getString(R.string.tomorrow_team_done, sent))
                    } catch (e: Exception) {
                        snackbar.showSnackbar(errorMessage(context, e))
                    }
                }
            }, modifier = Modifier.testTag("day_tomorrow_team")) { Text(stringResource(R.string.tomorrow_team)) }
        }
        if (!date.isAfter(today)) {
            TextButton(onClick = {
                scope.launch {
                    try {
                        val done = panel.completePast(date)
                        snackbar.showSnackbar(
                            if (done == 0) context.getString(R.string.complete_past_none)
                            else context.resources.getQuantityString(R.plurals.complete_past_done, done, done),
                        )
                        onChanged()
                    } catch (e: Exception) {
                        snackbar.showSnackbar(errorMessage(context, e))
                    }
                }
            }, modifier = Modifier.testTag("day_complete_past")) { Text(stringResource(R.string.complete_past)) }
        }
    }
    if (editing) {
        var draft by remember { mutableStateOf(text) }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(stringResource(R.string.day_note_title)) },
            text = {
                OutlinedTextField(draft, { draft = it.take(500) }, label = { Text(stringResource(R.string.day_note_field)) }, modifier = Modifier.fillMaxWidth().testTag("day_note_field"))
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        try {
                            panel.saveDayNote(date, draft)
                            editing = false
                            note.reload()
                            snackbar.showSnackbar(context.getString(if (draft.isBlank()) R.string.day_note_removed else R.string.day_note_saved))
                        } catch (e: Exception) {
                            snackbar.showSnackbar(errorMessage(context, e))
                        }
                    }
                }, modifier = Modifier.testTag("day_note_save")) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (noticing) {
        var draft by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { noticing = false },
            title = { Text(stringResource(R.string.day_notice_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.day_notice_hint), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(draft, { draft = it.take(500) }, label = { Text(stringResource(R.string.day_notice_field)) }, modifier = Modifier.fillMaxWidth().testTag("day_notice_field"))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        try {
                            val reached = panel.sendDayNotice(date, draft)
                            noticing = false
                            snackbar.showSnackbar(context.resources.getQuantityString(R.plurals.day_notice_sent, reached, reached))
                        } catch (e: TurnosException) {
                            snackbar.showSnackbar(if (e.code == "no_recipients") context.getString(R.string.day_notice_nobody) else errorMessage(context, e))
                        } catch (e: Exception) {
                            snackbar.showSnackbar(errorMessage(context, e))
                        }
                    }
                }, enabled = draft.trim().length >= 5, modifier = Modifier.testTag("day_notice_send")) { Text(stringResource(R.string.day_notice_send)) }
            },
            dismissButton = { TextButton(onClick = { noticing = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
