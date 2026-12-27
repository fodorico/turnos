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
import com.fodorico.turnos.ui.AppDeps
import com.fodorico.turnos.ui.TurnosApp
import com.fodorico.turnos.ui.TurnosTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity() {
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
            theme = { theme.value },
            onThemeChange = { value ->
                settings.theme = value
                theme.value = value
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
                    TurnosApp(deps)
                }
            }
        }
    }

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_app, Toast.LENGTH_SHORT).show()
        }
    }
}
