package com.fodorico.turnos

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import com.fodorico.turnos.data.Booker
import com.fodorico.turnos.data.Panel
import com.fodorico.turnos.data.Settings
import com.fodorico.turnos.data.demo.DemoTurnos
import com.fodorico.turnos.data.remote.Accounts
import com.fodorico.turnos.data.remote.ApiClient
import com.fodorico.turnos.data.remote.RemoteBooker
import com.fodorico.turnos.data.remote.RemotePanel
import com.fodorico.turnos.domain.ReminderTime
import com.fodorico.turnos.ui.AppDeps
import com.fodorico.turnos.ui.Route
import com.fodorico.turnos.ui.TurnosApp
import com.fodorico.turnos.ui.TurnosTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : ComponentActivity() {
    // Asked once, the first time a booking could use a reminder.
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun attachBaseContext(newBase: Context) {
        // A language picked on the start screen wins over the phone's.
        val code = Settings(newBase).language
        if (code.isEmpty()) return super.attachBaseContext(newBase)
        val locale = if (code == "es") Locale.forLanguageTag("es-AR") else if (code == "pt") Locale.forLanguageTag("pt-BR") else Locale.forLanguageTag("en-US")
        Locale.setDefault(locale)
        val config = Configuration(newBase.resources.configuration).apply { setLocale(locale) }
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settings = Settings(this)
        val theme = mutableStateOf(settings.theme)
        val simple = mutableStateOf(settings.simpleMode)
        val serverUrl = settings.serverUrl
        val api = serverUrl?.let { ApiClient(it) }
        // Without a server, the panel and the booking page share one demo business on the phone.
        val demo = if (api == null) DemoTurnos() else null
        val booker: Booker = demo ?: RemoteBooker(requireNotNull(api))
        val account = settings.account.takeIf { api != null }
        val panel: Panel? = demo ?: account?.let { RemotePanel(requireNotNull(api), it.token) }
        val deps = AppDeps(
            booker = booker,
            panel = panel,
            demo = demo != null,
            serverUrl = serverUrl,
            myBookings = { settings.myBookings },
            rememberBooking = settings::rememberBooking,
            onServerChange = { url ->
                settings.serverUrl = url
                // Accounts and bookings belong to one server.
                settings.account = null
                settings.myBookings = emptyList()
                recreate()
            },
            onDial = { phone -> open(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.filter { it.isDigit() || it == '+' }))) },
            onOpenUrl = { url -> open(Intent(Intent.ACTION_VIEW, Uri.parse(url))) },
            onShare = { text -> open(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)) },
            rememberedResource = { slug -> settings.resourceFor(slug) },
            onResourceChosen = { slug, id -> settings.rememberResource(slug, id) },
            onAddToCalendar = { title, starts, ends, place ->
                open(
                    Intent(Intent.ACTION_INSERT).setData(android.provider.CalendarContract.Events.CONTENT_URI)
                        .putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, starts.toEpochMilli())
                        .putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, ends.toEpochMilli())
                        .putExtra(android.provider.CalendarContract.Events.TITLE, title)
                        .putExtra(android.provider.CalendarContract.Events.EVENT_LOCATION, place),
                )
            },
            onSignIn = { email, password ->
                settings.account = Accounts(requireNotNull(api)).signIn(email, password)
                recreate()
            },
            onSignUp = { business, name, email, password ->
                settings.account = Accounts(requireNotNull(api)).signUp(business, name, email, password)
                recreate()
            },
            onSignOut = {
                account?.let { ended -> CoroutineScope(Dispatchers.IO).launch { runCatching { Accounts(requireNotNull(api)).signOut(ended) } } }
                settings.account = null
                recreate()
            },
            account = account,
            savedCustomer = { settings.customer },
            onSaveCustomer = { settings.customer = it },
            onTodaySeen = { name, zone, summary -> TodayWidget.save(this, name, zone, summary) },
            onBookingSeen = { token, booking ->
                NextBookingWidget.seen(this, token, booking)
                val at = ReminderTime.of(booking.startsAt, java.time.Instant.now(), settings.reminderHours)
                if (booking.status.active && at != null) {
                    val zone = booking.timezone ?: ZoneId.systemDefault()
                    val time = DateTimeFormatter.ofPattern("HH:mm").format(booking.startsAt.atZone(zone))
                    Reminders.schedule(
                        this,
                        token,
                        at,
                        getString(R.string.reminder_title, booking.serviceName, time),
                        getString(R.string.reminder_text, booking.businessName),
                    )
                    if (!Reminders.canNotify(this) && !settings.notificationsAsked && android.os.Build.VERSION.SDK_INT >= 33) {
                        settings.notificationsAsked = true
                        askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    }
                } else {
                    Reminders.cancel(this, token)
                }
            },
            savedBusinesses = { settings.savedBusinesses },
            onToggleSavedBusiness = { slug, name -> settings.toggleSavedBusiness(slug, name) },
            onPinBusiness = { slug, name -> pinBusiness(slug, name) },
            reminderHours = { settings.reminderHours },
            onReminderHoursChange = { settings.reminderHours = it },
            theme = { theme.value },
            onThemeChange = { value ->
                settings.theme = value
                theme.value = value
            },
            simpleMode = { simple.value },
            onSimpleModeChange = { value ->
                settings.simpleMode = value
                simple.value = value
            },
            language = { settings.language },
            onLanguageChange = { code ->
                settings.language = code
                if (code.isEmpty()) Locale.setDefault(Resources.getSystem().configuration.locales[0])
                recreate()
            },
        )
        setContent {
            val dark = when (theme.value) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }
            TurnosTheme(dark = dark) {
                // Lets UI checks find tagged controls by id.
                Box(Modifier.semantics { testTagsAsResourceId = true }) {
                    // A tapped reminder opens its booking.
                    // A long press on the icon opens today's agenda or the customer's bookings.
                    val reminded = intent.getStringExtra(Reminders.EXTRA_TOKEN)
                    val start = when {
                        reminded != null -> listOf(Route.Start, Route.MyBooking(reminded))
                        intent.getStringExtra("open") == "panel" -> listOf(Route.Start, Route.Panel)
                        intent.getStringExtra("open") == "my_bookings" -> listOf(Route.Start, Route.MyBookings)
                        // A business pinned to the home screen opens its page.
                        intent.getStringExtra("open") == "business" && intent.getStringExtra("slug")?.matches(Regex("[a-z0-9-]{3,40}")) == true ->
                            listOf(Route.Start, Route.BusinessPage(requireNotNull(intent.getStringExtra("slug"))))
                        else -> listOf(Route.Start)
                    }
                    TurnosApp(deps, start = start)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getStringExtra(Reminders.EXTRA_TOKEN) != null || intent.getStringExtra("open") != null) {
            setIntent(intent)
            recreate()
        }
    }

    /** Asks the launcher to pin a shortcut that opens the business's page; false when it can't. */
    private fun pinBusiness(slug: String, name: String): Boolean {
        val manager = getSystemService(android.content.pm.ShortcutManager::class.java) ?: return false
        if (!manager.isRequestPinShortcutSupported) return false
        val label = name.ifBlank { slug }
        val shortcut = android.content.pm.ShortcutInfo.Builder(this, "business_$slug")
            .setShortLabel(label.take(24))
            .setLongLabel(label.take(60))
            .setIcon(android.graphics.drawable.Icon.createWithResource(this, R.mipmap.ic_launcher))
            .setIntent(Intent(this, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra("open", "business").putExtra("slug", slug))
            .build()
        return runCatching { manager.requestPinShortcut(shortcut, null) }.getOrDefault(false)
    }

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_app, Toast.LENGTH_SHORT).show()
        }
    }
}
