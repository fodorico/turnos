package com.fodorico.turnos.ui

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fodorico.turnos.data.demo.DemoTurnos
import com.fodorico.turnos.domain.CustomerInput
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** A customer books a haircut with a deposit on the demo business, pays it, and the owner sees it. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "es")
class BookingFlowTest {

    @get:Rule
    val compose = createComposeRule()

    /** Monday 1 March 2027, 8:00 in Buenos Aires. */
    private val clock = Clock.fixed(Instant.parse("2027-03-01T11:00:00Z"), ZoneOffset.UTC)

    private fun deps(
        demo: DemoTurnos,
        tokens: MutableList<String>,
        themes: MutableList<String> = mutableListOf(),
        languages: MutableList<String> = mutableListOf(),
        shared: MutableList<String> = mutableListOf(),
        opened: MutableList<String> = mutableListOf(),
        customers: MutableList<CustomerInput?> = mutableListOf(),
    ) = AppDeps(
        booker = demo,
        panel = demo,
        demo = true,
        serverUrl = null,
        myBookings = { tokens },
        rememberBooking = { tokens.add(0, it) },
        onServerChange = {},
        onDial = {},
        onOpenUrl = { opened += it },
        onShare = { shared += it },
        onSignIn = { _, _ -> },
        onSignUp = { _, _, _, _ -> },
        onSignOut = {},
        account = null,
        clock = clock,
        theme = { themes.lastOrNull() ?: "auto" },
        onThemeChange = { themes += it },
        language = { languages.lastOrNull() ?: "" },
        onLanguageChange = { languages += it },
        savedCustomer = { customers.lastOrNull() },
        onSaveCustomer = { customers += it },
    )

    @Test
    fun theAgendaMarksTheNextBookingAndCardsTheFirstFreeTime() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }
        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("agenda_summary") > 0 }
        compose.onNodeWithText("Sigue", useUnmergedTree = true).assertExists()
    }

    @Test
    fun eachServiceCardSaysItsFirstFreeTime() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }
        compose.onNodeWithTag("start_book").performClick()
        compose.onNodeWithTag("find_demo").performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(androidx.compose.ui.test.hasText("Hoy 09:00"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun remembersTheCustomersDetailsWhenAsked() {
        val demo = DemoTurnos(clock)
        val customers = mutableListOf<CustomerInput?>()
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf(), customers = customers)) } }
        compose.onNodeWithTag("start_book").performClick()
        compose.onNodeWithTag("find_demo").performClick()
        compose.onNodeWithText("Corte").performScrollTo().performClick()
        compose.toBookStep("time")
        compose.onNodeWithText("09:00", substring = true).performScrollTo().performClick()
        compose.toBookStep("confirm")
        compose.onNodeWithTag("book_name").performScrollTo().performTextInput("Ana Gómez")
        compose.onNodeWithTag("book_phone").performScrollTo().performTextInput("1155550000")
        compose.onNodeWithTag("book_remember").performScrollTo().performClick()
        compose.onNodeWithTag("book_submit").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("pay_approve") > 0 }
        assertEquals(CustomerInput("Ana Gómez", "1155550000"), customers.last())
    }

    @Test
    fun theRememberedDetailsAreFilledIn() {
        val demo = DemoTurnos(clock)
        val customers = mutableListOf<CustomerInput?>(CustomerInput("Ana Gómez", "1155550000"))
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf(), customers = customers)) } }
        compose.onNodeWithTag("start_book").performClick()
        compose.onNodeWithTag("find_demo").performClick()
        compose.onNodeWithText("Corte").performScrollTo().performClick()
        compose.toBookStep("time")
        compose.onNodeWithText("09:00", substring = true).performScrollTo().performClick()
        compose.toBookStep("confirm")
        compose.onNodeWithTag("book_name").performScrollTo().assertTextContains("Ana Gómez")
        compose.onNodeWithTag("book_submit").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("pay_approve") > 0 }
    }

    @Test
    fun booksPaysAndShowsUpInTheAgenda() {
        val demo = DemoTurnos(clock)
        val tokens = mutableListOf<String>()
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, tokens)) } }

        compose.onNodeWithTag("start_book").performClick()
        compose.onNodeWithTag("find_demo").performClick()
        compose.onNodeWithText("Corte").performScrollTo().performClick()
        compose.toBookStep("time")
        compose.onNodeWithText("09:00", substring = true).performScrollTo().performClick()
        compose.toBookStep("confirm")
        compose.onNodeWithTag("book_name").performScrollTo().performTextInput("Ana Gómez")
        compose.onNodeWithTag("book_phone").performScrollTo().performTextInput("1155550000")
        compose.onNodeWithTag("book_submit").performScrollTo().performClick()

        // The simulated checkout opens by itself.
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("pay_approve") > 0 }
        compose.onNodeWithTag("pay_approve").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("booking_status") > 0 }
        compose.onNodeWithText("Confirmado").assertExists()
        compose.onNodeWithTag("attend").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("attend_done") > 0 }
    }

    @Test
    fun aCouponLowersWhatTheCustomerPays() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_book").performClick()
        compose.onNodeWithTag("find_demo").performClick()
        compose.onNodeWithText("Corte").performScrollTo().performClick()
        compose.toBookStep("time")
        compose.onNodeWithText("09:00", substring = true).performScrollTo().performClick()
        compose.toBookStep("confirm")
        compose.onNodeWithTag("book_name").performScrollTo().performTextInput("Ana Gómez")
        compose.onNodeWithTag("book_phone").performScrollTo().performTextInput("1155550000")
        compose.onNodeWithTag("book_codes").performScrollTo().performClick()
        compose.onNodeWithTag("book_coupon").performScrollTo().performTextInput("bienvenida10")
        compose.onNodeWithTag("book_apply").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("book_quote") > 0 }
        compose.onNodeWithText("descuento $ 1.200", substring = true).assertExists()
        compose.onNodeWithTag("book_quote").assertTextContains("pagás ahora $ 3.240", substring = true)
        // The recap before confirming says it too.
        compose.onNodeWithTag("book_recap", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("book_submit").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("pay_approve") > 0 }
        assertEquals(1, runBlocking { demo.coupons().first { it.code == "BIENVENIDA10" }.uses })
    }

    @Test
    fun aCustomerBooksAClassForThreePeople() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_book").performClick()
        compose.onNodeWithTag("find_demo").performClick()
        compose.onNodeWithText("Taller de peinados").performScrollTo().performClick()
        compose.onNodeWithTag("seats_3").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("book_total") > 0 }
        compose.onNodeWithText("Total $ 24.000", substring = true).assertExists()
        compose.toBookStep("time")
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("11:00 · 6 lugares") > 0 }
        compose.onNodeWithText("11:00 · 6 lugares").performScrollTo().performClick()
        compose.toBookStep("confirm")
        compose.onNodeWithTag("book_name").performScrollTo().performTextInput("Ana Gómez")
        compose.onNodeWithTag("book_phone").performScrollTo().performTextInput("1155550000")
        compose.onNodeWithTag("book_submit").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("pay_approve") > 0 }
        val today = java.time.LocalDate.of(2027, 3, 1)
        assertEquals(3, runBlocking { demo.bookings(today).first { it.serviceName == "Taller de peinados" }.seats })
    }

    @Test
    fun theOwnerSendsACampaignToWhoAcceptsPromotions() {
        val demo = DemoTurnos(clock)
        runBlocking {
            val barba = demo.services().first { it.name == "Barba" }
            val day = java.time.LocalDate.of(2027, 3, 3)
            val start = demo.availability(DemoTurnos.SLUG, barba.id, day, null).first().startsAt
            demo.book(DemoTurnos.SLUG, barba.id, null, start, com.fodorico.turnos.domain.CustomerInput("Eva Sol", "1155550011", acceptsMarketing = true), "")
        }
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.onNodeWithTag("tab_business").performClick()
        compose.onNodeWithTag("business_campaigns").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("campaign_audience") > 0 }
        compose.onNodeWithText("Le llega a 1 clientes").assertExists()
        compose.onNodeWithTag("campaign_body").performTextInput("Hola {nombre}, 2x1 en barba")
        compose.onNodeWithTag("campaign_send").performScrollTo().performClick()
        compose.waitUntil(5_000) { runBlocking { demo.campaigns().isNotEmpty() } }
        assertTrue(runBlocking { demo.messages().any { it.kind == "campaign" && it.body.startsWith("Hola Eva, 2x1") } })
    }

    @Test
    fun anExtraAddsToThePriceAndTheBooking() {
        val demo = DemoTurnos(clock)
        val extra = runBlocking { demo.business(DemoTurnos.SLUG).services.first { it.name == "Corte" }.extras.single() }
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_book").performClick()
        compose.onNodeWithTag("find_demo").performClick()
        compose.onNodeWithText("Corte").performScrollTo().performClick()
        compose.onNodeWithTag("book_extra_${extra.id}").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("book_total") > 0 }
        compose.onNodeWithText("Total $ 15.000 · 45 min", substring = true).assertExists()
        compose.toBookStep("time")
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("09:00", substring = true) > 0 }
        compose.onNodeWithText("09:00", substring = true).performScrollTo().performClick()
        compose.toBookStep("confirm")
        compose.onNodeWithTag("book_name").performScrollTo().performTextInput("Ana Gómez")
        compose.onNodeWithTag("book_phone").performScrollTo().performTextInput("1155550000")
        compose.onNodeWithTag("book_submit").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("pay_approve") > 0 }
        compose.onNodeWithTag("pay_approve").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("my_booking_extras") > 0 }
        compose.onNodeWithText("Con Hidratación").assertExists()
    }

    @Test
    fun theOwnerAddsAPriceRule() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.onNodeWithTag("tab_services").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("price_rules_open") > 0 }
        compose.onNodeWithTag("price_rules_open").performClick()
        compose.onNodeWithTag("rule_name").performTextInput("Mañanas")
        compose.onNodeWithTag("rule_percent").performTextInput("-20")
        compose.onNodeWithTag("rule_add").performScrollTo().performClick()
        compose.waitUntil(5_000) { runBlocking { demo.priceRules() }.isNotEmpty() }
        val rule = runBlocking { demo.priceRules() }.single()
        assertEquals(-20, rule.percent)
        assertEquals(listOf(0, 1, 2, 3, 4), rule.weekdays)
    }

    @Test
    fun aCustomerPaysInFullAndSeesTheReceipt() {
        val demo = DemoTurnos(clock)
        runBlocking {
            val b = demo.business()
            demo.updateBusiness(
                com.fodorico.turnos.domain.BusinessSettings(
                    b.name, b.profile, b.requiresApproval, b.slotStepMinutes, b.minNoticeMinutes, b.maxDaysAhead,
                    b.depositHoldMinutes, b.cancelUntilHours, b.reminderHours, b.loyaltyVisits, b.loyaltyReward, allowFullPayment = true,
                ),
            )
        }
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_book").performClick()
        compose.onNodeWithTag("find_demo").performClick()
        compose.onNodeWithText("Corte").performScrollTo().performClick()
        compose.toBookStep("time")
        compose.onNodeWithText("09:00", substring = true).performScrollTo().performClick()
        compose.toBookStep("confirm")
        compose.onNodeWithTag("book_pay_in_full").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("book_total") > 0 }
        compose.onNodeWithTag("book_total").assertTextContains("pagás ahora $ 12.000", substring = true)
        compose.onNodeWithTag("book_name").performScrollTo().performTextInput("Ana Gómez")
        compose.onNodeWithTag("book_phone").performScrollTo().performTextInput("1155550000")
        compose.onNodeWithTag("book_submit").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("pay_full") > 0 }
        compose.onNodeWithTag("pay_approve").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("receipt_open") > 0 }
        compose.onNodeWithTag("receipt_open").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("receipt_due") > 0 }
        compose.onNodeWithTag("receipt_due").assertTextEquals(com.fodorico.turnos.domain.Money.format(0, "ARS"))
        compose.onNodeWithText("Pagado online").assertExists()
    }

    @Test
    fun theOwnerTakesAPaymentAndSeesTheDaysCash() {
        val demo = DemoTurnos(clock)
        val ana = runBlocking { demo.bookings(java.time.LocalDate.of(2027, 3, 1)).first { it.customer.fullName == "Ana Gómez" } }
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("booking_${ana.id}") > 0 }
        compose.onNodeWithTag("booking_${ana.id}").performScrollTo().performClick()
        compose.onNodeWithTag("action_take_payment").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("take_payment_due") > 0 }
        compose.onNodeWithTag("method_transfer").performClick()
        compose.onNodeWithTag("take_payment_tip").performTextInput("1000")
        compose.onNodeWithTag("take_payment_save").performClick()
        compose.waitUntil(5_000) { runBlocking { demo.receipt(ana.id) }.dueMinor == 0L }
        compose.onNodeWithText("Cerrar").performClick()
        compose.onNodeWithTag("tab_business").performClick()
        compose.onNodeWithTag("business_cash").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("cash_total") > 0 }
        val total = runBlocking { demo.cash(java.time.LocalDate.of(2027, 3, 1)) }.totalMinor
        compose.onNodeWithTag("cash_total").assertTextEquals(com.fodorico.turnos.domain.Money.format(total, "ARS"))
    }

    @Test
    fun aCustomerPaysTheRestOnline() {
        val demo = DemoTurnos(clock)
        val tokens = mutableListOf<String>()
        runBlocking {
            val b = demo.business()
            demo.updateBusiness(
                com.fodorico.turnos.domain.BusinessSettings(
                    b.name, b.profile, b.requiresApproval, b.slotStepMinutes, b.minNoticeMinutes, b.maxDaysAhead,
                    b.depositHoldMinutes, b.cancelUntilHours, b.reminderHours, b.loyaltyVisits, b.loyaltyReward, allowFullPayment = true,
                ),
            )
        }
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, tokens)) } }

        compose.onNodeWithTag("start_book").performClick()
        compose.onNodeWithTag("find_demo").performClick()
        compose.onNodeWithText("Corte").performScrollTo().performClick()
        compose.toBookStep("time")
        compose.onNodeWithText("09:00", substring = true).performScrollTo().performClick()
        compose.toBookStep("confirm")
        compose.onNodeWithTag("book_name").performScrollTo().performTextInput("Ana Gómez")
        compose.onNodeWithTag("book_phone").performScrollTo().performTextInput("1155550000")
        compose.onNodeWithTag("book_submit").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("pay_approve") > 0 }
        compose.onNodeWithTag("pay_approve").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("booking_pay_rest") > 0 }
        compose.onNodeWithTag("booking_pay_rest").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("pay_rest") > 0 }
        compose.onNodeWithTag("pay_approve").performClick()
        compose.waitUntil(5_000) { runBlocking { demo.myBooking(tokens.first()) }.restDueMinor == 0L }
    }

    @Test
    @Config(qualifiers = "en")
    fun theAppSpeaksEnglishAndPortuguese() {
        val demo = DemoTurnos(clock)
        val picked = mutableListOf<String>()
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf(), languages = picked)) } }
        compose.onNodeWithText("What do you want to do?").assertExists()
        compose.onNodeWithText("Manage my business").assertExists()
        compose.onNodeWithTag("language_pt").performScrollTo().performClick()
        assertEquals(listOf("pt"), picked)
    }

    @Test
    fun theOwnerWritesAQuestionAndCustomersReadIt() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }
        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("tab_business") > 0 }
        compose.onNodeWithTag("tab_business").performClick()
        compose.onNodeWithTag("business_faq").performScrollTo().performClick()
        compose.onNodeWithTag("faq_add").performScrollTo().performClick()
        compose.onNodeWithTag("faq_question_2").performTextInput("¿Atienden chicos?")
        compose.onNodeWithTag("faq_answer_2").performTextInput("Sí, desde los 3 años.")
        compose.onNodeWithTag("faq_save").performClick()
        compose.waitUntil(5_000) { runBlocking { demo.business() }.faq.size == 3 }
        val page = runBlocking { demo.business(DemoTurnos.SLUG) }
        assertEquals("¿Atienden chicos?", page.faq.last().question)
    }

    @Test
    fun theBusinessPageAnswersQuestions() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }
        compose.onNodeWithTag("start_book").performClick()
        compose.onNodeWithTag("find_demo").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("faq_0") > 0 }
        compose.onNodeWithTag("faq_0").performScrollTo().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("faq_answer_shown_0"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun theOwnerBooksSomeoneWhoWalkedIn() {
        val demo = DemoTurnos(clock)
        fun inDialog(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isDialog()))
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }
        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("agenda_new") > 0 }
        compose.onNodeWithTag("agenda_new").performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Barba") and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty() }
        inDialog("Barba").performClick()
        inDialog("Julián").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("booking_now") > 0 }
        compose.onNodeWithTag("booking_now").performScrollTo().performClick()
        inDialog("Nombre y apellido").performScrollTo().performTextInput("Leo Paz")
        inDialog("Teléfono").performScrollTo().performTextInput("1155550044")
        inDialog("Reservar").performClick()
        compose.waitUntil(5_000) {
            runBlocking { demo.bookings(java.time.LocalDate.of(2027, 3, 1)) }.any { it.customer.fullName == "Leo Paz" && it.startsAt == clock.instant() }
        }
    }

    @Test
    fun theFirstScreenShowsTheNextBooking() {
        val demo = DemoTurnos(clock)
        val token = runBlocking {
            val barba = demo.services().first { it.name == "Barba" }
            val day = java.time.LocalDate.of(2027, 3, 3)
            val start = demo.availability(DemoTurnos.SLUG, barba.id, day, null).first().startsAt
            demo.book(DemoTurnos.SLUG, barba.id, null, start, com.fodorico.turnos.domain.CustomerInput("Dora Paz", "1155550009"), "").token
        }
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf(token))) } }
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("start_next") > 0 }
        compose.onNodeWithTag("start_next").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("booking_cancel") > 0 }
    }

    @Test
    fun theOwnerRepliesToAReview() {
        val demo = DemoTurnos(clock)
        val review = runBlocking {
            val barba = demo.services().first { it.name == "Barba" }
            val day = java.time.LocalDate.of(2027, 3, 3)
            val start = demo.availability(DemoTurnos.SLUG, barba.id, day, null).first().startsAt
            val created = demo.book(DemoTurnos.SLUG, barba.id, null, start, com.fodorico.turnos.domain.CustomerInput("Dora Paz", "1155550009"), "")
            demo.setStatus(demo.bookings(day).single().id, com.fodorico.turnos.domain.BookingStatus.COMPLETED)
            demo.review(created.token, 5, "Excelente")
            demo.reviews().single()
        }
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("tab_business") > 0 }
        compose.onNodeWithTag("tab_business").performClick()
        compose.onNodeWithTag("business_reviews").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("review_reply_button_${review.id}") > 0 }
        compose.onNodeWithTag("review_reply_button_${review.id}").performScrollTo().performClick()
        compose.onNodeWithTag("review_reply_text").performTextInput("Gracias por venir")
        compose.onNodeWithTag("review_reply_save").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("review_reply_${review.id}") > 0 }
        assertEquals("Gracias por venir", runBlocking { demo.reviews().first { it.id == review.id } }.reply)
    }

    @Test
    fun theOwnerGivesADayItsOwnHours() {
        val demo = DemoTurnos(clock)
        val rosa = runBlocking { demo.resources().first { it.name == "Rosa" } }
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("tab_resources") > 0 }
        compose.onNodeWithTag("tab_resources").performClick()
        compose.onNodeWithTag("resource_special_${rosa.id}").performScrollTo().performClick()
        compose.onNodeWithTag("special_day").performTextInput("2027-03-05")
        compose.onNodeWithTag("special_from").performTextInput("18:00")
        compose.onNodeWithTag("special_to").performTextInput("21:00")
        compose.onNodeWithTag("special_save").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("special_remove_2027-03-05") > 0 }
        val saved = runBlocking { demo.specialDays(rosa.id) }.single()
        assertEquals(java.time.LocalDate.of(2027, 3, 5), saved.day)
        assertEquals(java.time.LocalTime.of(18, 0), saved.hours.single().starts)
    }

    @Test
    fun specialRangesReadTheTypedTimes() {
        assertEquals(2, specialRanges("15:00", "17:00", "9:00", "12:00")!!.size)
        assertEquals(java.time.LocalTime.of(9, 0), specialRanges("15:00", "17:00", "9:00", "12:00")!!.first().starts)
        assertEquals(null, specialRanges("10:00", "09:00", "", ""))
        assertEquals(null, specialRanges("10:00", "12:00", "11:00", "13:00"))
    }

    @Test
    fun theOwnerSellsAProductAtTheCounter() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("tab_business") > 0 }
        compose.onNodeWithTag("tab_business").performClick()
        compose.onNodeWithTag("business_products").performScrollTo().performClick()
        compose.onNodeWithTag("product_name").performScrollTo().performTextInput("Shampoo")
        compose.onNodeWithTag("product_price").performScrollTo().performTextInput("8000")
        compose.onNodeWithTag("product_stock").performScrollTo().performTextInput("3")
        compose.onNodeWithTag("product_add").performScrollTo().performClick()
        compose.waitUntil(5_000) { runBlocking { demo.products() }.isNotEmpty() }
        val shampoo = runBlocking { demo.products() }.single()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("product_sell_${shampoo.id}") > 0 }
        compose.onNodeWithTag("product_sell_${shampoo.id}").performScrollTo().performClick()
        compose.onNodeWithTag("sell_method_card").performClick()
        compose.onNodeWithTag("product_sell_save").performClick()
        compose.waitUntil(5_000) { runBlocking { demo.products() }.single().stock == 2 }
        assertEquals(shampoo.priceMinor, runBlocking { demo.cash(java.time.LocalDate.of(2027, 3, 1)) }.productsMinor)
    }

    @Test
    fun theOwnerAddsAnExpense() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("tab_business") > 0 }
        compose.onNodeWithTag("tab_business").performClick()
        compose.onNodeWithTag("business_expenses").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("results_net") > 0 }
        compose.onNodeWithTag("expense_category").performScrollTo().performTextInput("Alquiler")
        compose.onNodeWithTag("expense_amount").performScrollTo().performTextInput("3000")
        compose.onNodeWithTag("expense_add").performScrollTo().performClick()
        compose.waitUntil(5_000) { runBlocking { demo.expenses(java.time.LocalDate.of(2027, 3, 1), java.time.LocalDate.of(2027, 3, 1)) }.isNotEmpty() }
        val saved = runBlocking { demo.expenses(java.time.LocalDate.of(2027, 3, 1), java.time.LocalDate.of(2027, 3, 1)) }.single()
        assertEquals("Alquiler", saved.category)
    }

    @Test
    fun theAgendaFindsACustomersBookings() {
        val demo = DemoTurnos(clock)
        val ana = runBlocking { demo.bookings(java.time.LocalDate.of(2027, 3, 1)).first { it.customer.fullName == "Ana Gómez" } }
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("agenda_search") > 0 }
        compose.onNodeWithTag("agenda_search").performTextInput("Ana G")
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("booking_${ana.id}") > 0 }
        compose.onNodeWithTag("agenda_search").performTextClearance()
        compose.onNodeWithTag("agenda_search").performTextInput("zzz")
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("No hay turnos de ese cliente.") > 0 }
    }

    @Test
    fun theOwnerSeesTheTeamsActivity() {
        val demo = DemoTurnos(clock)
        val ana = runBlocking { demo.bookings(java.time.LocalDate.of(2027, 3, 1)).first { it.customer.fullName == "Ana Gómez" } }
        runBlocking { demo.setStaffNote(ana.id, "Trae foto") }
        val entry = runBlocking { demo.activity(java.time.LocalDate.of(2027, 3, 1), java.time.LocalDate.of(2027, 3, 1)) }.single()
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("tab_business") > 0 }
        compose.onNodeWithTag("tab_business").performClick()
        compose.onNodeWithTag("business_activity").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("activity_${entry.id}") > 0 }
        compose.onNodeWithText("Editó la nota interna").assertExists()
    }

    @Test
    fun aBookingIsRepeatedAWeekLater() {
        val demo = DemoTurnos(clock)
        val ana = runBlocking { demo.bookings(java.time.LocalDate.of(2027, 3, 1)).first { it.customer.fullName == "Ana Gómez" } }
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("booking_${ana.id}") > 0 }
        compose.onNodeWithTag("booking_${ana.id}").performScrollTo().performClick()
        compose.onNodeWithTag("repeat_1").performScrollTo().performClick()
        compose.waitUntil(5_000) {
            runBlocking { demo.bookings(java.time.LocalDate.of(2027, 3, 8)) }.any { it.customer.fullName == "Ana Gómez" && it.startsAt == ana.startsAt.plus(java.time.Duration.ofDays(7)) }
        }
    }

    @Test
    fun theAgendaSumsUpTheDay() {
        val demo = DemoTurnos(clock)
        val summary = com.fodorico.turnos.domain.DaySummary.of(runBlocking { demo.bookings(java.time.LocalDate.of(2027, 3, 1)) })
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("agenda_summary") > 0 }
        compose.onNodeWithText("Turnos: ${summary.bookings}", substring = true).assertExists()
    }

    @Test
    fun theAgendaShowsTheServiceColor() {
        val demo = DemoTurnos(clock)
        val ana = runBlocking { demo.bookings(java.time.LocalDate.of(2027, 3, 1)).first { it.customer.fullName == "Ana Gómez" } }
        val service = runBlocking { demo.services() }.first { it.id == ana.serviceId }
        runBlocking {
            demo.updateService(
                service.id,
                com.fodorico.turnos.domain.ServiceInput(
                    service.name, service.description, service.durationMinutes, service.priceMinor, service.depositKind, service.depositValue,
                    service.resourceIds, service.active, service.bufferMinutes, service.questions, service.capacity, service.rebookDays,
                    color = "#43A047",
                ),
            )
        }
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        // The card merges what's inside it, so the strip is in the unmerged tree.
        compose.waitUntil(5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("booking_color_${ana.id}"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun theAgendaShowsACustomerAlert() {
        val demo = DemoTurnos(clock)
        val ana = runBlocking { demo.bookings(java.time.LocalDate.of(2027, 3, 1)).first { it.customer.fullName == "Ana Gómez" } }
        runBlocking { demo.updateCustomer(ana.customer.id, com.fodorico.turnos.domain.CustomerUpdate(alert = "Alérgica al látex")) }
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("agenda_alert_${ana.id}"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Atención: Alérgica al látex", useUnmergedTree = true).assertExists()
    }

    @Test
    fun theBookingOpensWhatsappWithAMessage() {
        val demo = DemoTurnos(clock)
        val ana = runBlocking { demo.bookings(java.time.LocalDate.of(2027, 3, 1)).first { it.customer.fullName == "Ana Gómez" } }
        val opened = mutableListOf<String>()
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf(), opened = opened)) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("booking_${ana.id}") > 0 }
        compose.onNodeWithTag("booking_${ana.id}").performScrollTo().performClick()
        compose.onNodeWithTag("booking_whatsapp").performScrollTo().performClick()
        compose.waitUntil(5_000) { opened.isNotEmpty() }
        assertTrue(opened.single().startsWith("https://wa.me/5491155550001?text=Hola%20Ana%20G%C3%B3mez"))
    }

    @Test
    fun theDayIsSharedAsText() {
        val demo = DemoTurnos(clock)
        val shared = mutableListOf<String>()
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf(), shared = shared)) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("agenda_share") > 0 }
        compose.onNodeWithTag("agenda_share").performScrollTo().performClick()
        compose.waitUntil(5_000) { shared.isNotEmpty() }
        val lines = shared.single().lines()
        assertTrue(lines.size > 1)
        assertTrue(lines.drop(1).all { Regex("^\\d\\d:\\d\\d-\\d\\d:\\d\\d ").containsMatchIn(it) })
    }

    @Test
    fun theAgendaShowsTheWeek() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("agenda_view_week") > 0 }
        compose.onNodeWithTag("agenda_view_week").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("agenda_week_day_2027-03-07") > 0 }
        compose.onNodeWithTag("agenda_week_day_2027-03-01").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("agenda_summary") > 0 }
    }

    @Test
    fun theCashExportsTheMonth() {
        val demo = DemoTurnos(clock)
        runBlocking { demo.addExpense(java.time.LocalDate.of(2027, 3, 1), "Alquiler", "", 300_000, com.fodorico.turnos.domain.CounterMethod.CASH) }
        val shared = mutableListOf<String>()
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf(), shared = shared)) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("tab_business") > 0 }
        compose.onNodeWithTag("tab_business").performClick()
        compose.onNodeWithTag("business_cash").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("cash_export_month") > 0 }
        compose.onNodeWithTag("cash_export_month").performScrollTo().performClick()
        compose.waitUntil(5_000) { shared.isNotEmpty() }
        assertTrue(shared.single().startsWith("fecha,hora,tipo,medio,detalle,ingreso,gasto,propina"))
        assertTrue(shared.single().contains("2027-03-01,,gasto,efectivo,Alquiler,,3000.00,"))
    }

    @Test
    fun birthdaysAreChecked() {
        assertTrue(birthdayValid("02-29"))
        assertTrue(birthdayValid("12-31"))
        assertEquals(false, birthdayValid("02-30"))
        assertEquals(false, birthdayValid("2-3"))
    }

    @Test
    fun theTeamWritesAnInternalNote() {
        val demo = DemoTurnos(clock)
        val ana = runBlocking { demo.bookings(java.time.LocalDate.of(2027, 3, 1)).first { it.customer.fullName == "Ana Gómez" } }
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("booking_${ana.id}") > 0 }
        compose.onNodeWithTag("booking_${ana.id}").performScrollTo().performClick()
        compose.onNodeWithTag("staff_note").performScrollTo().performTextInput("Viene con el hijo")
        compose.onNodeWithTag("staff_note_save").performScrollTo().performClick()
        compose.waitUntil(5_000) { runBlocking { demo.bookings(java.time.LocalDate.of(2027, 3, 1)) }.first { it.id == ana.id }.staffNote == "Viene con el hijo" }
    }

    @Test
    fun theStartScreenPicksTheTheme() {
        val themes = mutableListOf<String>()
        compose.setContent { TurnosTheme { TurnosApp(deps(DemoTurnos(clock), mutableListOf(), themes)) } }

        compose.onNodeWithTag("theme_dark").performScrollTo().performClick()
        compose.onNodeWithTag("theme_light").performScrollTo().performClick()
        assertEquals(listOf("dark", "light"), themes)
    }

    @Test
    fun theAgendaShowsOneProfessional() {
        val demo = DemoTurnos(clock)
        val julian = runBlocking { demo.resources().first { it.name == "Julián" } }
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Ana Gómez") > 0 }
        compose.onNodeWithTag("agenda_only_${julian.id}").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Ana Gómez") == 0 }
        compose.onNodeWithText("Bruno Díaz").assertExists()
    }

    @Test
    fun theOwnerCreatesAGiftCard() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.onNodeWithTag("tab_business").performClick()
        compose.onNodeWithTag("business_sales").performScrollTo().performClick()
        compose.onNodeWithTag("gift_card_amount").performScrollTo().performTextInput("5000")
        compose.onNodeWithTag("gift_card_add").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("gift_card_code") > 0 }
        assertEquals(500_000L, runBlocking { demo.giftCards().single().amountMinor })
    }

    @Test
    fun theOwnerReadsTheMessagesSentToCustomers() {
        val demo = DemoTurnos(clock)
        val barba = runBlocking { demo.services().first { it.name == "Barba" } }
        runBlocking {
            val day = java.time.LocalDate.of(2027, 3, 3)
            val start = demo.availability(DemoTurnos.SLUG, barba.id, day, null).first().startsAt
            demo.book(DemoTurnos.SLUG, barba.id, null, start, com.fodorico.turnos.domain.CustomerInput("Dora Paz", "1155550009"), "")
        }
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.onNodeWithTag("tab_business").performClick()
        compose.onNodeWithTag("business_messages").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Dora Paz", substring = true) > 0 }
    }

    @Test
    fun theOwnerSeesTheMonthsReport() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.onNodeWithTag("tab_business").performClick()
        compose.onNodeWithTag("business_reports").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("report") > 0 }
        compose.onNodeWithText("3 turnos", substring = true).assertExists()
        val busiest = runBlocking { demo.report(java.time.LocalDate.of(2027, 3, 1), java.time.LocalDate.of(2027, 3, 31)) }.busyHours.first()
        compose.onNodeWithTag("report_busy_${busiest.weekday}_${busiest.hour}").performScrollTo().assertExists()
    }

    @Test
    fun theOwnerMarksABookingAsDone() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Ana Gómez") > 0 }
        // The day's summary sits above the list, so the card may be below the fold.
        compose.onNodeWithText("Ana Gómez").performScrollTo().performClick()
        compose.onNodeWithTag("action_completed").performScrollTo().performClick()
        compose.waitUntil(15_000) { compose.onAllNodesWithTextCount("Atendido") > 0 }
    }

    @Test
    fun theOwnerUndoesACancel() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Ana Gómez") > 0 }
        compose.onNodeWithText("Ana Gómez").performScrollTo().performClick()
        compose.onNodeWithTag("action_cancelled").performScrollTo().performClick()
        compose.onNodeWithTag("cancel_reason_confirm").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Deshacer") > 0 }
        compose.onNodeWithText("Deshacer").performClick()
        compose.mainClock.advanceTimeBy(6_000)
        compose.waitForIdle()
        val day = kotlinx.coroutines.runBlocking { demo.bookings(java.time.LocalDate.of(2027, 3, 1)) }
        assertTrue(day.none { it.customer.fullName == "Ana Gómez" && it.status == com.fodorico.turnos.domain.BookingStatus.CANCELLED })
    }

    @Test
    fun theOwnerCancelsWithAReason() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Ana Gómez") > 0 }
        compose.onNodeWithText("Ana Gómez").performScrollTo().performClick()
        compose.onNodeWithTag("action_cancelled").performScrollTo().performClick()
        compose.onNodeWithTag("cancel_reason").performTextInput("Rosa está enferma")
        compose.onNodeWithTag("cancel_reason_confirm").performClick()
        compose.waitUntil(15_000) {
            kotlinx.coroutines.runBlocking { demo.bookings(java.time.LocalDate.of(2027, 3, 1)) }.any { it.cancelReason == "Rosa está enferma" }
        }
    }

    @Test
    fun theOwnerTrustsACustomerFromTheirCard() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.onNodeWithTag("tab_customers").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Bruno Díaz") > 0 }
        compose.onNodeWithText("Bruno Díaz").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("customer_trusted") > 0 }
        compose.onNodeWithTag("customer_notes").performTextInput("Viene los martes")
        compose.onNodeWithTag("customer_trusted").performScrollTo().performClick()
        compose.onNodeWithTag("customer_save").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Sin seña") > 0 }
        val bruno = runBlocking { demo.customers(search = "Bruno").single() }
        assertTrue(bruno.trusted)
        assertEquals("Viene los martes", bruno.notes)
    }

    @Test
    fun theOwnerPausesOnlineBookingsInOneTap() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.onNodeWithTag("tab_business").performClick()
        compose.onNodeWithTag("online_switch").performScrollTo().performClick()
        compose.waitUntil(5_000) { runBlocking { demo.business().onlinePaused } }
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Pausadas", substring = true) > 0 }
    }

    @Test
    fun aPausedBusinessSaysSoInsteadOfTakingBookings() {
        val demo = DemoTurnos(clock)
        runBlocking { demo.setOnlinePaused(true) }
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_book").performClick()
        compose.onNodeWithTag("find_demo").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("business_paused") > 0 }
        compose.onNodeWithText("Corte").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("no toma reservas online", substring = true) > 1 }
        compose.onAllNodesWithTagCount("book_submit").let { assertEquals(0, it) }
    }

    @Test
    fun theTeamWritesTheDayNoteAndTellsEveryoneBooked() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        // The day's tools fold under the bookings now.
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("agenda_tools") > 0 }
        compose.onNodeWithTag("agenda_tools").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("day_tools") > 0 }
        compose.onNodeWithTag("day_note_edit").performScrollTo().performClick()
        compose.onNodeWithTag("day_note_field").performTextInput("Cubre Rosa")
        compose.onNodeWithTag("day_note_save").performClick()
        compose.waitUntil(5_000) { runBlocking { demo.dayNote(java.time.LocalDate.of(2027, 3, 1)) } == "Cubre Rosa" }
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Cubre Rosa") > 0 }
        compose.onNodeWithTag("day_notice_open").performScrollTo().performClick()
        compose.onNodeWithTag("day_notice_field").performTextInput("Vamos 20 minutos atrasados")
        compose.onNodeWithTag("day_notice_send").performClick()
        compose.waitUntil(5_000) { runBlocking { demo.messages() }.any { it.kind == "notice" } }
    }

    @Test
    fun aQuickReplyOpensWhatsappFilledIn() {
        val demo = DemoTurnos(clock)
        val ana = runBlocking { demo.bookings(java.time.LocalDate.of(2027, 3, 1)).first { it.customer.fullName == "Ana Gómez" } }
        val opened = mutableListOf<String>()
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf(), opened = opened)) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("booking_${ana.id}") > 0 }
        compose.onNodeWithTag("booking_${ana.id}").performScrollTo().performClick()
        compose.onNodeWithTag("booking_quick_replies").performScrollTo().performClick()
        compose.onNodeWithTag("quick_reply_1").performClick()
        compose.waitUntil(5_000) { opened.isNotEmpty() }
        assertTrue(opened.single(), opened.single().startsWith("https://wa.me/5491155550001?text=Hola%20Ana%2C%20%C2%BFpod%C3%A9s"))
    }

    @Test
    fun theTeamClosesTheDaysCash() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }

        compose.onNodeWithTag("start_panel").performClick()
        compose.onNodeWithTag("tab_business").performClick()
        compose.onNodeWithTag("business_cash").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("cash_count_counted") > 0 }
        compose.onNodeWithTag("cash_count_counted").performScrollTo().performTextInput("1000")
        compose.onNodeWithTag("cash_count_save").performScrollTo().performClick()
        compose.waitUntil(5_000) { runBlocking { demo.cashCount(java.time.LocalDate.of(2027, 3, 1)) }.countedMinor == 100_000L }
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("cash_count_result") > 0 }
    }

    @Test
    fun theBusinessPageShowsItsAmenitiesNewsAndCanBeSaved() {
        val demo = DemoTurnos(clock)
        val saved = mutableListOf<Pair<String, String>>()
        val base = deps(demo, mutableListOf())
        val withSaved = AppDeps(
            booker = base.booker, panel = base.panel, demo = true, serverUrl = null, myBookings = base.myBookings, rememberBooking = base.rememberBooking,
            onServerChange = {}, onDial = {}, onOpenUrl = {}, onShare = {}, onSignIn = { _, _ -> }, onSignUp = { _, _, _, _ -> }, onSignOut = {},
            account = null, clock = clock,
            savedBusinesses = { saved.toList() },
            onToggleSavedBusiness = { slug, name -> if (saved.none { it.first == slug }) { saved += slug to name; true } else { saved.removeAll { it.first == slug }; false } },
        )
        compose.setContent { TurnosTheme { TurnosApp(withSaved) } }
        compose.onNodeWithTag("start_book").performClick()
        compose.onNodeWithTag("find_demo").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("business_extras") > 0 }
        compose.onNodeWithTag("business_amenities").performScrollTo().assertExists()
        compose.onNodeWithTag("business_post").performScrollTo().assertExists()
        compose.onNodeWithTag("business_save").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(DemoTurnos.SLUG, saved.single().first)
    }

    @Test
    fun theLineShowsThePlaceAfterJoining() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf()), start = listOf(Route.Start, Route.Queue(DemoTurnos.SLUG))) } }
        compose.onNodeWithTag("queue_name").performTextInput("Luis Fila")
        compose.onNodeWithTag("queue_join").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("queue_place") > 0 }
        compose.onNodeWithTag("queue_place").assertTextContains("próximo", substring = true)
    }

    @Test
    fun theLineTakesPriorityAndShowsTheNumber() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf()), start = listOf(Route.Start, Route.Queue(DemoTurnos.SLUG))) } }
        compose.onNodeWithTag("queue_name").performTextInput("Elsa Prefe")
        compose.onNodeWithTag("queue_preferential").performClick()
        compose.onNodeWithTag("queue_join").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("queue_number") > 0 }
        compose.onNodeWithTag("queue_preferential_tag").assertExists()
    }

    @Test
    fun theBusinessPageSellsItsPlan() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }
        compose.onNodeWithTag("start_book").performClick()
        compose.onNodeWithTag("find_demo").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("plan_card") > 0 }
        compose.onNodeWithTag("plan_open").performScrollTo().performClick()
        compose.onNodeWithTag("plan_name").performScrollTo().performTextInput("Mara Plan")
        compose.onNodeWithTag("plan_phone").performScrollTo().performTextInput("+54 9 11 5555-0101")
        compose.onNodeWithTag("plan_join").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("plan_joined") > 0 }
    }

    @Test
    fun exploreFindsTheDemoBusiness() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf()), start = listOf(Route.Start, Route.Explore)) } }
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("explore_${DemoTurnos.SLUG}") > 0 }
        compose.onNodeWithTag("explore_${DemoTurnos.SLUG}").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("business_extras") > 0 }
    }

    private fun openBusiness(demo: DemoTurnos, shared: MutableList<String> = mutableListOf()) {
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf(), shared = shared)) } }
        compose.onNodeWithTag("start_panel").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("tab_business") > 0 }
        compose.onNodeWithTag("tab_business").performClick()
    }

    @Test
    fun theOwnerSellsAMembershipInTheApp() {
        val demo = DemoTurnos(clock)
        val ana = runBlocking { demo.customers("Ana") }.first()
        openBusiness(demo)
        compose.onNodeWithTag("business_memberships").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("membership_customer") > 0 }
        compose.onNodeWithTag("membership_customer").performScrollTo().performTextInput("Ana")
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("membership_pick_${ana.id}") > 0 }
        compose.onNodeWithTag("membership_pick_${ana.id}").performScrollTo().performClick()
        compose.onNodeWithTag("membership_plan_1").performScrollTo().performClick()
        compose.onNodeWithTag("membership_sell").performScrollTo().performClick()
        compose.waitUntil(5_000) { runBlocking { demo.memberships() }.isNotEmpty() }
        assertEquals(ana.id, runBlocking { demo.memberships() }.single().customerId)
    }

    @Test
    fun theOwnerForgivesAFeeInTheApp() {
        val demo = DemoTurnos(clock)
        val fee = runBlocking { demo.charges() }.single()
        openBusiness(demo)
        compose.onNodeWithTag("business_charges").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("charge_waive_${fee.id}") > 0 }
        compose.onNodeWithTag("charge_waive_${fee.id}").performScrollTo().performClick()
        compose.waitUntil(5_000) { runBlocking { demo.charges() }.isEmpty() }
    }

    @Test
    fun theOwnerSendsAQuoteInTheApp() {
        val demo = DemoTurnos(clock)
        val shared = mutableListOf<String>()
        val service = runBlocking { demo.services() }.first()
        openBusiness(demo, shared)
        compose.onNodeWithTag("business_quotes").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("quote_customer") > 0 }
        compose.onNodeWithTag("quote_customer").performScrollTo().performTextInput("Juana Pérez")
        compose.onNodeWithTag("quote_service_${service.id}").performScrollTo().performClick()
        compose.onNodeWithTag("quote_create").performScrollTo().performClick()
        compose.waitUntil(5_000) { runBlocking { demo.priceQuotes() }.isNotEmpty() }
        val quote = runBlocking { demo.priceQuotes() }.single()
        assertEquals(service.priceMinor, quote.totalMinor)
        compose.waitUntil(5_000) { shared.isNotEmpty() }
        assertEquals(quote.code, shared.last())
    }

    @Test
    fun theTeamClocksInAndAddsATask() {
        val demo = DemoTurnos(clock)
        openBusiness(demo)
        compose.onNodeWithTag("business_clock").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("clock_toggle") > 0 }
        compose.onNodeWithTag("clock_toggle").performClick()
        compose.waitUntil(5_000) { runBlocking { demo.clockMonth(java.time.YearMonth.of(2027, 3)) }.entries.isNotEmpty() }
    }


    @Test
    fun theOwnerSeesTheMonthOutlookInTheApp() {
        val demo = DemoTurnos(clock)
        openBusiness(demo)
        compose.onNodeWithTag("business_club_reports").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("outlook_projected") > 0 }
        compose.onNodeWithTag("report_page_year").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("year_total") > 0 }
    }

    @Test
    fun theFrontDeskAddsAndCallsSomeoneInTheLine() {
        val demo = DemoTurnos(clock)
        openBusiness(demo)
        compose.onNodeWithTag("business_line").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("line_add_name") > 0 }
        compose.onNodeWithTag("line_add_name").performScrollTo().performTextInput("Tito Fila")
        compose.onNodeWithTag("line_add_button").performScrollTo().performClick()
        compose.waitUntil(5_000) { runBlocking { demo.queueToday() }.isNotEmpty() }
        val entry = runBlocking { demo.queueToday() }.single()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("line_call_${entry.id}") > 0 }
        compose.onNodeWithTag("line_call_${entry.id}").performScrollTo().performClick()
        compose.waitUntil(5_000) { runBlocking { demo.queueToday() }.single().status == "called" }
    }

    @Test
    fun theDayToolsFindTheNextFreeTime() {
        val demo = DemoTurnos(clock)
        val service = runBlocking { demo.services() }.first()
        openBusiness(demo)
        compose.onNodeWithTag("business_day_help").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("find_service_${service.id}") > 0 }
        compose.onNodeWithTag("find_service_${service.id}").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("found_slot") > 0 }
    }

    @Test
    fun theCustomerCardKeepsAFormula() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf())) } }
        compose.onNodeWithTag("start_panel").performClick()
        compose.onNodeWithTag("tab_customers").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTextCount("Bruno Díaz") > 0 }
        compose.onNodeWithText("Bruno Díaz").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("formula_text") > 0 }
        compose.onNodeWithTag("formula_text").performScrollTo().performTextInput("Tintura 7.1 + 20 vol")
        compose.onNodeWithTag("formula_add").performScrollTo().performClick()
        val bruno = runBlocking { demo.customers(search = "Bruno").single() }
        compose.waitUntil(5_000) { runBlocking { demo.customerClub(bruno.id) }.formulas.isNotEmpty() }
    }


    @Test
    fun theBackOfficeCancelsAWholeDay() {
        val demo = DemoTurnos(clock)
        openBusiness(demo)
        compose.onNodeWithTag("business_back_office").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("office_page_days") > 0 }
        compose.onNodeWithTag("office_page_days").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("cancel_day_reason") > 0 }
        compose.onNodeWithTag("cancel_day_reason").performScrollTo().performTextInput("Corte de luz")
        compose.onNodeWithTag("cancel_day").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("cancel_day_yes") > 0 }
        compose.onNodeWithTag("cancel_day_yes").performClick()
        compose.waitUntil(5_000) { runBlocking { demo.bookings(java.time.LocalDate.of(2027, 3, 1)) }.none { it.status.active } }
    }

    @Test
    fun theCustomerToolsTagSeveral() {
        val demo = DemoTurnos(clock)
        val ana = runBlocking { demo.customers("Ana") }.first()
        openBusiness(demo)
        compose.onNodeWithTag("business_customer_tools").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("bulk_tag_search") > 0 }
        compose.onNodeWithTag("bulk_tag_search").performScrollTo().performTextInput("Ana")
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("bulk_pick_${ana.id}") > 0 }
        compose.onNodeWithTag("bulk_pick_${ana.id}").performScrollTo().performClick()
        compose.onNodeWithTag("bulk_tag_name").performScrollTo().performTextInput("VIP")
        compose.onNodeWithTag("bulk_tag_save").performScrollTo().performClick()
        compose.waitUntil(5_000) { runBlocking { demo.customerTags() }.any { it.tag == "VIP" } }
    }


    @Test
    fun aCustomerBuysAGiftCardInTheApp() {
        val demo = DemoTurnos(clock)
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf()), start = listOf(Route.Start, Route.BusinessPage(DemoTurnos.SLUG))) } }
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("visit_gift") > 0 }
        compose.onNodeWithTag("visit_gift").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("gift_name") > 0 }
        compose.onNodeWithTag("gift_name").performScrollTo().performTextInput("Ana Gómez")
        compose.onNodeWithTag("gift_phone").performScrollTo().performTextInput("+54 9 11 5555-0000")
        compose.onNodeWithTag("gift_buy").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("gift_code") > 0 }
    }

    @Test
    fun aCustomerSaysTheyRunLate() {
        val demo = DemoTurnos(clock)
        val service = runBlocking { demo.services() }.first()
        val made = runBlocking {
            val slot = demo.nextFreeDay(DemoTurnos.SLUG, service.id, null, null).slots.first()
            demo.book(DemoTurnos.SLUG, service.id, null, slot.startsAt, CustomerInput("Ana Gómez", "+54 9 11 5555-0000"), "")
        }
        compose.setContent { TurnosTheme { TurnosApp(deps(demo, mutableListOf(made.token)), start = listOf(Route.Start, Route.MyBooking(made.token))) } }
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("late_10") > 0 }
        compose.onNodeWithTag("late_10").performScrollTo().performClick()
        compose.waitUntil(5_000) { runBlocking { demo.myBooking(made.token) }.lateMinutes == 10 }
    }


    @Test
    fun theOwnerSavesMoreSettingsInTheApp() {
        val demo = DemoTurnos(clock)
        openBusiness(demo)
        compose.onNodeWithTag("business_more_settings").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("settings_group_line") > 0 }
        compose.onNodeWithTag("settings_group_line").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTagCount("setting_queue_max") > 0 }
        compose.onNodeWithTag("setting_queue_max").performScrollTo().performTextClearance()
        compose.onNodeWithTag("setting_queue_max").performTextInput("12")
        compose.onNodeWithTag("setting_queue_enabled").performScrollTo().performClick()
        compose.onNodeWithTag("more_settings_save").performClick()
        compose.waitUntil(5_000) { runBlocking { demo.moreSettings() }["queue_max"] == 12L }
    }

}

private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTagCount(tag: String): Int =
    onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().size

private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextCount(text: String, substring: Boolean = false): Int =
    onAllNodes(androidx.compose.ui.test.hasText(text, substring = substring)).fetchSemanticsNodes().size
