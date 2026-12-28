@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.fodorico.turnos.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.FilterChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fodorico.turnos.R
import com.fodorico.turnos.data.Booker
import com.fodorico.turnos.data.Panel
import com.fodorico.turnos.domain.Account
import com.fodorico.turnos.domain.CustomerInput
import java.time.Clock
import java.time.ZoneId

/** Where the app is; the last one of the back stack is on screen. */
sealed interface Route {
    data object Start : Route

    data object FindBusiness : Route

    data class BusinessPage(val slug: String) : Route

    data class Book(val slug: String, val serviceId: Int) : Route

    data class MyBooking(val token: String) : Route

    data class Pay(val reference: String) : Route

    data object MyBookings : Route

    data object Panel : Route

    data object Explore : Route

    data class Queue(val slug: String) : Route
}

/** What the screens need from the phone and the server. */
class AppDeps(
    val booker: Booker,
    /** The business's panel; null until the owner signs in on a server. */
    val panel: Panel?,
    /** No server: the demo business on this phone. */
    val demo: Boolean,
    val serverUrl: String?,
    val myBookings: () -> List<String>,
    val rememberBooking: (String) -> Unit,
    val onServerChange: (String?) -> Unit,
    val onDial: (String) -> Unit,
    val onOpenUrl: (String) -> Unit,
    val onShare: (String) -> Unit,
    val onSignIn: suspend (email: String, password: String) -> Unit,
    val onSignUp: suspend (business: String, name: String, email: String, password: String) -> Unit,
    val onSignOut: () -> Unit,
    val account: Account?,
    /** What "today" is; tests pin it. */
    val clock: Clock = Clock.systemUTC(),
    /** "auto", "light" or "dark". */
    val theme: () -> String = { "auto" },
    val onThemeChange: (String) -> Unit = {},
    /** Simple mode, switched from the first screen or the business tab. */
    val simpleMode: () -> Boolean = { false },
    val onSimpleModeChange: (Boolean) -> Unit = {},
    /** The professional chosen last at a business, kept on the phone. */
    val rememberedResource: (slug: String) -> Int? = { null },
    val onResourceChosen: (slug: String, id: Int?) -> Unit = { _, _ -> },
    /** Opens the phone's calendar with the booking filled in. */
    val onAddToCalendar: (title: String, starts: java.time.Instant, ends: java.time.Instant, place: String) -> Unit = { _, _, _, _ -> },
    /** "" follows the phone; otherwise "es", "en" or "pt". */
    val language: () -> String = { "" },
    val onLanguageChange: (String) -> Unit = {},
    /** The customer's details kept on the phone, when they asked for it. */
    val savedCustomer: () -> CustomerInput? = { null },
    val onSaveCustomer: (CustomerInput?) -> Unit = {},
    /** A booking of the customer's was just read: the phone reminds them before it. */
    val onBookingSeen: (token: String, booking: com.fodorico.turnos.domain.MyBooking) -> Unit = { _, _ -> },
    /** The agenda just read today: the home screen widget shows it. */
    val onTodaySeen: (business: String, zone: java.time.ZoneId, summary: com.fodorico.turnos.domain.TodaySummary) -> Unit = { _, _, _ -> },
    /** Businesses the customer saved, as slug and name, newest first. */
    val savedBusinesses: () -> List<Pair<String, String>> = { emptyList() },
    /** Saves or forgets a business; answers whether it's saved now. */
    val onToggleSavedBusiness: (slug: String, name: String) -> Boolean = { _, _ -> false },
    /** Asks the launcher to pin a shortcut to the business's page; false when it can't. */
    val onPinBusiness: (slug: String, name: String) -> Boolean = { _, _ -> false },
    /** How many hours before a booking the reminder comes. */
    val reminderHours: () -> Int = { 2 },
    val onReminderHoursChange: (Int) -> Unit = {},
)

@Composable
fun TurnosApp(deps: AppDeps, start: List<Route> = listOf(Route.Start)) {
    shownLocale = LocalConfiguration.current.locales[0]
    val stack = remember { mutableStateListOf<Route>().apply { addAll(start) } }
    val snackbar = remember { SnackbarHostState() }
    val appScope = androidx.compose.runtime.rememberCoroutineScope()
    val go: (Route) -> Unit = { stack.add(it) }
    val back: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    /** Replaces the screen on top, so Back skips it (e.g. the booking form once booked). */
    val replace: (Route) -> Unit = { stack[stack.lastIndex] = it }
    BackHandler(enabled = stack.size > 1, onBack = back)
    val route = stack.last()
    CompositionLocalProvider(LocalSnackbar provides snackbar, LocalAppScope provides appScope, LocalSimpleMode provides deps.simpleMode()) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                if (route != Route.Panel) {
                    TopAppBar(
                        title = { Text(stringResource(titleOf(route))) },
                        navigationIcon = {
                            if (stack.size > 1) {
                                IconButton(onClick = back) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                                }
                            }
                        },
                    )
                }
            },
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                when (route) {
                    Route.Start -> StartScreen(deps, go)
                    Route.FindBusiness -> FindBusinessScreen(deps, go)
                    is Route.BusinessPage -> BusinessPageScreen(deps, route.slug, go)
                    is Route.Book -> BookScreen(deps, route.slug, route.serviceId, replace, go, back)
                    is Route.MyBooking -> MyBookingScreen(deps, route.token, go)
                    is Route.Pay -> PayScreen(deps, route.reference, back)
                    Route.MyBookings -> MyBookingsScreen(deps, go)
                    Route.Panel -> PanelScreen(deps, back)
                    Route.Explore -> ExploreScreen(deps, go)
                    is Route.Queue -> QueueScreen(deps, route.slug)
                }
            }
        }
    }
}

private fun titleOf(route: Route): Int = when (route) {
    Route.Start -> R.string.app_name
    Route.FindBusiness, is Route.BusinessPage, is Route.Book -> R.string.find_title
    is Route.MyBooking -> R.string.booking_title
    is Route.Pay -> R.string.pay_title
    Route.MyBookings -> R.string.my_bookings_title
    Route.Panel -> R.string.tab_agenda
    Route.Explore -> R.string.explore_title
    is Route.Queue -> R.string.queue_title
}

/** The customer's next booking, saved on this phone, right on the first screen. */
@Composable
private fun NextBookingCard(deps: AppDeps, go: (Route) -> Unit) {
    val loaded = rememberLoad("next_booking") {
        val now = deps.clock.instant()
        deps.myBookings().take(20)
            .mapNotNull { token -> runCatching { token to deps.booker.myBooking(token) }.getOrNull() }
            .filter { (_, booking) -> booking.status.active && booking.endsAt.isAfter(now) }
            .minByOrNull { (_, booking) -> booking.startsAt }
    }
    val (token, booking) = (loaded.state as? Load.Ready)?.value ?: return
    val zone = booking.timezone ?: ZoneId.systemDefault()
    BorderCard(Modifier.fillMaxWidth().testTag("start_next"), onClick = { go(Route.MyBooking(token)) }) {
        Text(stringResource(R.string.start_next_title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(booking.serviceName, style = MaterialTheme.typography.titleMedium)
        Text("${booking.businessName} · ${dayAndTime(booking.startsAt, zone)}", style = MaterialTheme.typography.bodyMedium)
        untilText(booking.startsAt, deps.clock)?.let { Tag(it, Tone.BRAND) }
    }
}

@Composable
private fun StartScreen(deps: AppDeps, go: (Route) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.start_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
        NextBookingCard(deps, go)
        BigChoice(R.string.start_book, R.string.start_book_detail, "start_book", Icons.Filled.DateRange) { go(Route.FindBusiness) }
        BigChoice(R.string.start_panel, R.string.start_panel_detail, "start_panel", Icons.Filled.Home) { go(Route.Panel) }
        TextButton(onClick = { go(Route.MyBookings) }) { Text(stringResource(R.string.start_my_bookings)) }
        SimpleModeCard(deps)
        Text(
            if (deps.demo) stringResource(R.string.server_demo) else stringResource(R.string.server_on, deps.serverUrl.orEmpty()),
            style = MaterialTheme.typography.bodySmall,
        )
        TextButton(onClick = { editing = true }) { Text(stringResource(R.string.server_change)) }
        Text(stringResource(R.string.theme_title), style = MaterialTheme.typography.labelLarge)
        var theme by remember { mutableStateOf(deps.theme()) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("auto" to R.string.theme_auto, "light" to R.string.theme_light, "dark" to R.string.theme_dark).forEach { (value, label) ->
                FilterChip(
                    theme == value,
                    { theme = value; deps.onThemeChange(value) },
                    label = { Text(stringResource(label)) },
                    modifier = Modifier.testTag("theme_$value"),
                )
            }
        }
        Text(stringResource(R.string.language_title), style = MaterialTheme.typography.labelLarge)
        val language = deps.language()
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Languages.NAMES.forEach { (code, name) ->
                FilterChip(
                    language == code,
                    { if (language != code) deps.onLanguageChange(code) },
                    label = { Text(name ?: stringResource(R.string.language_phone)) },
                    modifier = Modifier.testTag("language_${code.ifEmpty { "phone" }}"),
                )
            }
        }
        // How long before each booking the phone reminds the customer.
        Text(stringResource(R.string.reminder_hours_title), style = MaterialTheme.typography.labelLarge)
        var hours by remember { mutableStateOf(deps.reminderHours()) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.fodorico.turnos.domain.ReminderTime.CHOICES.forEach { value ->
                FilterChip(
                    hours == value,
                    { hours = value; deps.onReminderHoursChange(value) },
                    label = { Text(if (value == 24) stringResource(R.string.reminder_day_before) else stringResource(R.string.reminder_hours_before, value)) },
                    modifier = Modifier.testTag("reminder_hours_$value"),
                )
            }
        }
    }
    if (editing) {
        ServerDialog(deps.serverUrl, onDismiss = { editing = false }) {
            editing = false
            deps.onServerChange(it)
        }
    }
}

@Composable
private fun BigChoice(title: Int, detail: Int, tag: String, icon: ImageVector, onClick: () -> Unit) {
    BorderCard(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag(tag), padding = 18.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(12.dp).size(26.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(detail), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ServerDialog(current: String?, onDismiss: () -> Unit, onSave: (String?) -> Unit) {
    var url by remember { mutableStateOf(current.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.server_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.server_hint))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(stringResource(R.string.server_label)) },
                    placeholder = { Text("https://turnos.example.com") },
                    singleLine = true,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(url.ifBlank { null }) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
