package com.fodorico.turnos.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fodorico.turnos.data.demo.DemoTurnos
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * Pictures of the app's screens on the demo business, phone-sized, light and dark, to look at
 * the design. They run only with -Pshots=true (the Screenshots workflow) and land in
 * build/outputs/roborazzi.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "es-w393dp-h1200dp-xxhdpi")
class AppScreenshotsTest {

    @get:Rule
    val compose = createComposeRule()

    /** Monday 1 March 2027, 8:00 in Buenos Aires. */
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    @Before
    fun onlyWhenAsked() = assumeTrue(System.getProperty("shots") == "true")

    private fun deps(demo: DemoTurnos, tokens: MutableList<String>, simple: Boolean = false) = AppDeps(
        booker = demo,
        panel = demo,
        demo = true,
        serverUrl = null,
        myBookings = { tokens },
        rememberBooking = { tokens.add(0, it) },
        onServerChange = {},
        onDial = {},
        onOpenUrl = {},
        onShare = {},
        onSignIn = { _, _ -> },
        onSignUp = { _, _, _, _ -> },
        onSignOut = {},
        account = null,
        clock = clock,
        simpleMode = { simple },
    )

    private fun count(tag: String? = null, text: String? = null): Int =
        (if (tag != null) compose.onAllNodesWithTag(tag) else compose.onAllNodesWithText(text!!, substring = true))
            .fetchSemanticsNodes().size

    private fun shot(name: String) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private fun walk(dark: Boolean) {
        val theme = if (dark) "dark" else "light"
        val demo = DemoTurnos(clock)
        val tokens = mutableListOf<String>()
        compose.setContent { TurnosTheme(dark = dark) { TurnosApp(deps(demo, tokens)) } }
        shot("01-inicio-$theme")
        compose.onNodeWithTag("start_book").performClick()
        compose.onNodeWithTag("find_demo").performClick()
        compose.waitUntil(5_000) { count(text = "Corte") > 0 }
        shot("02-negocio-$theme")
        compose.onNodeWithText("Corte").performScrollTo().performClick()
        compose.waitUntil(5_000) { count(tag = "book_summary") > 0 }
        shot("03a-servicio-$theme")
        compose.toBookStep("time")
        compose.waitUntil(5_000) { count(text = "09:00") > 0 }
        shot("03-reservar-$theme")
        compose.onNodeWithText("09:00", substring = true).performScrollTo().performClick()
        compose.toBookStep("confirm")
        compose.onNodeWithTag("book_name").performScrollTo().performTextInput("Ana Gómez")
        compose.onNodeWithTag("book_phone").performScrollTo().performTextInput("1155550000")
        shot("03b-reservar-datos-$theme")
        compose.onNodeWithTag("book_submit").performScrollTo().performClick()
        compose.waitUntil(5_000) { count(tag = "pay_approve") > 0 }
        shot("04-pagar-$theme")
        compose.onNodeWithTag("pay_approve").performClick()
        compose.waitUntil(5_000) { count(tag = "booking_status") > 0 }
        shot("05-turno-$theme")
    }

    private fun panel(dark: Boolean, simple: Boolean = false) {
        val theme = (if (simple) "simple-" else "") + if (dark) "dark" else "light"
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme(dark = dark) { TurnosApp(deps(demo, mutableListOf(), simple), start = listOf(Route.Start, Route.Panel)) } }
        compose.waitForIdle()
        shot("10-agenda-$theme")
        compose.onNodeWithTag("tab_customers").performClick()
        shot("11-clientes-$theme")
        compose.onNodeWithTag("tab_services").performClick()
        shot("12-servicios-$theme")
        compose.onNodeWithTag("tab_resources").performClick()
        shot("12b-recursos-$theme")
        compose.onNodeWithTag("tab_business").performClick()
        shot("13-negocio-$theme")
    }

    @Test
    fun customerLight() = walk(dark = false)

    @Test
    fun customerDark() = walk(dark = true)

    @Test
    fun panelLight() = panel(dark = false)

    @Test
    fun panelSimple() = panel(dark = false, simple = true)

    @Test
    fun panelDark() = panel(dark = true)
}
