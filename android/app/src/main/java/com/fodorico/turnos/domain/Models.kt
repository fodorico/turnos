package com.fodorico.turnos.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** A booking's state, as the server names it. */
enum class BookingStatus(val api: String) {
    /** Holds its time until the business accepts or rejects it. */
    PENDING_APPROVAL("pending_approval"),

    /** Holds its time until [Booking.holdExpiresAt], waiting for the deposit. */
    PENDING_DEPOSIT("pending_deposit"),
    CONFIRMED("confirmed"),
    CANCELLED("cancelled"),

    /** The deposit didn't come in time and the time was freed. */
    EXPIRED("expired"),
    COMPLETED("completed"),
    NO_SHOW("no_show"),
    ;

    val active: Boolean get() = this == PENDING_APPROVAL || this == PENDING_DEPOSIT || this == CONFIRMED

    companion object {
        fun from(api: String): BookingStatus = entries.first { it.api == api }
    }
}

enum class DepositKind(val api: String) {
    NONE("none"),

    /** [Service.depositValue] is an amount in minor units, never more than the price. */
    FIXED("fixed"),

    /** [Service.depositValue] is a percentage of the price, 1 to 100. */
    PERCENT("percent"),
    ;

    companion object {
        fun from(api: String): DepositKind = entries.first { it.api == api }
    }
}

enum class CancelledBy(val api: String) {
    CUSTOMER("customer"),
    BUSINESS("business"),
    ;

    companion object {
        fun from(api: String?): CancelledBy? = entries.firstOrNull { it.api == api }
    }
}

/** Anyone who takes bookings; customers find it by [slug]. */
data class Business(
    val id: Int,
    val name: String,
    val slug: String,
    val timezone: ZoneId,
    val currency: String,
    val slotStepMinutes: Int = 15,
    val minNoticeMinutes: Int = 60,
    val maxDaysAhead: Int = 60,
    val depositHoldMinutes: Int = 30,
    val cancelUntilHours: Int = 24,
    val profile: Profile = Profile(),
    /** Online bookings wait for the business to accept them. */
    val requiresApproval: Boolean = false,
    /** Hours before the start that the customer gets a reminder; 0 sends none. */
    val reminderHours: Int = 24,
    /** Loyalty card: every that many visits earn [loyaltyReward]; 0 is no card. */
    val loyaltyVisits: Int = 0,
    val loyaltyReward: String = "",
    /** Customers booking online can pay the whole price instead of the deposit. */
    val allowFullPayment: Boolean = false,
    /** After that many no-shows (0 is off), [noShowRule] applies to their online bookings. */
    val noShowLimit: Int = 0,
    val noShowRule: NoShowRule = NoShowRule.DEPOSIT,
    /** At most that many upcoming bookings per customer online; 0 is off. */
    val maxActiveBookings: Int = 0,
    /** Rules customers accept when booking online; empty asks nothing. */
    val bookingPolicy: String = "",
    /** A notice at the top of the booking page; empty shows none. */
    val announcement: String = "",
    /** While on, customers can't book online; the business still books from the app. */
    val onlinePaused: Boolean = false,
    /** The pause's last day; online bookings open again by themselves the day after. */
    val onlinePausedUntil: LocalDate? = null,
    /** The business's own words after a visit, in place of the default thanks; empty uses it. */
    val thanksMessage: String = "",
    /** What it aims to take in a month from attended bookings, in minor units; 0 is none. */
    val monthlyGoalMinor: Long = 0,
    /** A greeting on customers' birthdays, to those who accept promotions; an empty message uses the default. */
    val birthdayGreeting: Boolean = false,
    val birthdayMessage: String = "",
    /** The business's own color for its page, #RRGGBB; empty uses Turnos's. */
    val brandColor: String = "",
    /** Questions customers ask, with the business's answers, for its page. */
    val faq: List<FaqItem> = emptyList(),
    /** Messages the team sends often on WhatsApp; {nombre}, {dia} and {hora} are filled in. */
    val quickReplies: List<String> = emptyList(),
    /** Minutes a customer can arrive late and still be seen; 0 says nothing. */
    val lateToleranceMinutes: Int = 0,
)

/** A question customers ask, with the business's answer. */
data class FaqItem(val question: String, val answer: String)

/** What happens online to a customer with too many no-shows. */
enum class NoShowRule(val wire: String) {
    /** They pay the service's deposit, or half the price where it takes none, even if trusted. */
    DEPOSIT("deposit"),

    /** They can't book online; the business still can for them. */
    BLOCK("block"),
    ;

    companion object {
        fun from(wire: String?): NoShowRule = entries.firstOrNull { it.wire == wire } ?: DEPOSIT
    }
}

/** What customers see about a business on its booking page. */
data class Profile(
    val description: String = "",
    val address: String = "",
    val phone: String = "",
    val whatsapp: String = "",
    val instagram: String = "",
)

/** The business's own settings, as the owner edits them. */
data class BusinessSettings(
    val name: String,
    val profile: Profile,
    val requiresApproval: Boolean,
    val slotStepMinutes: Int,
    val minNoticeMinutes: Int,
    val maxDaysAhead: Int,
    val depositHoldMinutes: Int,
    val cancelUntilHours: Int,
    val reminderHours: Int = 24,
    val loyaltyVisits: Int = 0,
    val loyaltyReward: String = "",
    val allowFullPayment: Boolean = false,
    val noShowLimit: Int = 0,
    val noShowRule: NoShowRule = NoShowRule.DEPOSIT,
    val birthdayGreeting: Boolean = false,
    val birthdayMessage: String = "",
    val maxActiveBookings: Int = 0,
    val bookingPolicy: String = "",
    val announcement: String = "",
    val thanksMessage: String = "",
    val monthlyGoalMinor: Long = 0,
    val brandColor: String = "",
    val onlinePaused: Boolean = false,
    val onlinePausedUntil: LocalDate? = null,
)

/** One range of a resource's hours on one date. */
data class SpecialRange(val starts: LocalTime, val ends: LocalTime) {
    init {
        require(starts < ends) { "$starts is not before $ends" }
    }
}

/** A date with its own hours, replacing the weekly ones that day. */
data class SpecialDay(val day: LocalDate, val hours: List<SpecialRange>)

/** A stretch when a resource (time off) or the whole business (a closure) can't be booked. */
data class Block(val id: Int, val startsAt: Instant, val endsAt: Instant, val reason: String, val pending: Boolean = false)

/** One range of a resource's weekly hours in the business's local time; Monday is 0. */
data class HoursRange(val weekday: Int, val starts: LocalTime, val ends: LocalTime) {
    init {
        require(weekday in 0..6) { "weekday $weekday" }
        require(starts < ends) { "$starts is not before $ends" }
    }
}

/** What a booking takes up: a professional, a court, a room. [kind] is the business's own word. */
data class Resource(
    val id: Int,
    val name: String,
    val kind: String,
    val active: Boolean = true,
    val hours: List<HoursRange> = emptyList(),
    /** The professional's share of what their attended bookings earn, in percent. */
    val commissionPercent: Int = 0,
    /** A few words about them for the booking page. */
    val bio: String = "",
    /** The branch they work at, if the business has branches. */
    val locationId: Int? = null,
)

data class Service(
    val id: Int,
    val name: String,
    val description: String,
    val durationMinutes: Int,
    val priceMinor: Long,
    val depositKind: DepositKind,
    val depositValue: Long,
    val active: Boolean,
    val resourceIds: List<Int>,
    /** Time after each booking that stays blocked. */
    val bufferMinutes: Int = 0,
    val questions: List<Question> = emptyList(),
    /** More than 1 makes it a group class: that many people at one time on a resource. */
    val capacity: Int = 1,
    /** Days after a visit to invite the customer back; 0 sends nothing. */
    val rebookDays: Int = 0,
    /** Only for someone's first visit, online. */
    val newCustomersOnly: Boolean = false,
    /** Its color in the agenda, #RRGGBB, or empty. */
    val color: String = "",
    /** The group it shows under on the booking page; empty shows it first. */
    val category: String = "",
    /** Off: it isn't on the booking page and only the team books it. */
    val online: Boolean = true,
    /** The most online bookings on one day; 0 means no limit. */
    val dailyLimit: Int = 0,
    /** The weekdays it's offered online, Monday 0; empty is every day. */
    val weekdays: List<Int> = emptyList(),
    /** What the customer should know before coming; goes with the booking and its reminder. */
    val customerNote: String = "",
    /** How long ahead it has to be booked online, in minutes; null uses the business's. */
    val minNoticeMinutes: Int? = null,
    /** How many days ahead it can be booked online; null uses the business's. */
    val maxDaysAhead: Int? = null,
    /** Its price is where it starts; the booking page shows it as "desde". */
    val priceFrom: Boolean = false,
    /** Up to how many hours before the start the customer can cancel or move it; null uses the
     *  business's. */
    val cancelUntilHours: Int? = null,
) {
    /** The deposit this service asks for, in minor units; the same rounding as the server. */
    val depositMinor: Long
        get() = Deposits.of(priceMinor, depositKind, depositValue)

    val isClass: Boolean
        get() = capacity > 1

    /** The deposit when a coupon lowered the price to [discountedMinor]. */
    fun depositFor(discountedMinor: Long): Long = Deposits.of(discountedMinor, depositKind, depositValue)

    /** The deposit for [seats] people, on [priceMinor] (the full price for them, or less with a
     *  coupon). A fixed deposit is per person. */
    fun depositFor(priceMinor: Long, seats: Int): Long = when (depositKind) {
        DepositKind.FIXED -> minOf(depositValue * seats, priceMinor)
        else -> Deposits.of(priceMinor, depositKind, depositValue)
    }
}

/** Something the business asks whoever books a service. */
/** A question of the service: [kind] is text, yes_no, choice (one of [options]) or number. */
data class Question(
    val label: String,
    val required: Boolean = false,
    val kind: String = "text",
    val options: List<String> = emptyList(),
    val help: String = "",
    /** Only asked to someone who never came. */
    val newOnly: Boolean = false,
) {
    /** What a customer must answer to book. */
    val mustAnswer: Boolean get() = required && !newOnly

    /** Whether [answer] fits the kind; an empty one always fits here. */
    fun accepts(answer: String): Boolean = when {
        answer.isBlank() -> true
        kind == "yes_no" -> answer == "Sí" || answer == "No"
        kind == "choice" && options.isNotEmpty() -> answer in options
        kind == "number" -> answer.replace(',', '.').toDoubleOrNull() != null
        else -> true
    }
}

/** A question of the service with what the customer answered. */
data class Answer(val question: String, val answer: String)

data class Customer(
    val id: Int,
    val fullName: String,
    val phone: String,
    val email: String?,
    val tags: List<String> = emptyList(),
    /** Books online without a deposit. */
    val trusted: Boolean = false,
    /** What the team must see on every booking (an allergy, a need); empty is none. */
    val alert: String = "",
)

/** A customer with what the business knows of them. */
data class CustomerCard(
    val id: Int,
    val fullName: String,
    val phone: String,
    val email: String?,
    val notes: String,
    val tags: List<String>,
    /** Can't book online. */
    val blocked: Boolean,
    val trusted: Boolean,
    val bookings: Int,
    val completed: Int,
    val noShows: Int,
    val cancelled: Int,
    /** What they paid for the bookings they came to, in minor units. */
    val spentMinor: Long,
    val lastVisit: Instant?,
    /** Their bookings, newest first; empty in the list. */
    val history: List<Booking> = emptyList(),
    /** They said yes to promotions; campaigns only go to them. */
    val acceptsMarketing: Boolean = false,
    /** Stamps on their loyalty card, and whether a reward waits to be given. */
    val loyaltyStamps: Int = 0,
    val rewardReady: Boolean = false,
    /** "MM-DD", without the year. */
    val birthday: String? = null,
    val alert: String = "",
)

/** A customer whose birthday comes soon; [daysUntil] 0 is today. */
data class UpcomingBirthday(val customerId: Int, val fullName: String, val birthday: String, val daysUntil: Int)

/** The owner's changes to a customer; null leaves a field as it is. */
data class CustomerUpdate(
    val notes: String? = null,
    val tags: List<String>? = null,
    val blocked: Boolean? = null,
    val trusted: Boolean? = null,
    val acceptsMarketing: Boolean? = null,
    /** "MM-DD" sets it; an empty string takes it off. */
    val birthday: String? = null,
    /** Shown on every booking of theirs; empty takes it off. */
    val alert: String? = null,
)

/** Who books, as typed on the form. [acceptsMarketing] true when they ticked "send me
 *  promotions"; null keeps what they said before. */
data class CustomerInput(val fullName: String, val phone: String, val email: String? = null, val acceptsMarketing: Boolean? = null)

/** A promotional message sent to the customers who accept promotions. */
data class Campaign(val id: Int, val body: String, val tag: String?, val inactiveDays: Int?, val recipients: Int, val createdAt: Instant)

/** A booking as the business sees it in its agenda. */
data class Booking(
    val id: Int,
    val status: BookingStatus,
    val serviceId: Int,
    val serviceName: String,
    val resourceId: Int,
    val resourceName: String,
    val customer: Customer,
    val startsAt: Instant,
    val endsAt: Instant,
    val priceMinor: Long,
    val depositMinor: Long,
    val currency: String,
    val depositPaid: Boolean,
    val refundDue: Boolean,
    val holdExpiresAt: Instant?,
    val note: String,
    val cancelledBy: CancelledBy?,
    val online: Boolean,
    val answers: List<Answer> = emptyList(),
    /** When the customer said, with their link, that they're coming. */
    val attendanceConfirmedAt: Instant? = null,
    /** When the customer said, with their link, that they're already there. */
    val arrivedAt: Instant? = null,
    /** When it was booked. */
    val createdAt: Instant? = null,
    /** Bookings of one weekly series ("turno fijo") share it. */
    val seriesId: String? = null,
    val discountMinor: Long = 0,
    val couponCode: String? = null,
    /** The part of the deposit a gift card paid. */
    val giftCardMinor: Long = 0,
    /** Set when a session of a customer's package paid for it. */
    val customerPackageId: Int? = null,
    /** People it's for; more than 1 only in a group class. */
    val seats: Int = 1,
    val extras: List<BookedExtra> = emptyList(),
    /** What a price rule added to the price, or took off it (negative). */
    val adjustmentMinor: Long = 0,
    /** What was paid at the business, tips aside. */
    val counterPaidMinor: Long = 0,
    /** The team's own note; the customer never sees it. */
    val staffNote: String = "",
    /** The service's color in the agenda, #RRGGBB, or empty. */
    val serviceColor: String = "",
    /** Why it was cancelled, when someone said. */
    val cancelReason: String = "",
    /** In the agenda: how many times the customer came before this booking. */
    val visitsBefore: Int? = null,
    /** When the team marked the visit started and finished. */
    val startedAt: Instant? = null,
    val finishedAt: Instant? = null,
    /** At the customer's place: the zone they chose. */
    val zone: String = "",
    /** Something the customer needs to come (a ramp, a quiet room). */
    val accessNeed: String = "",
    /** When the customer said they're on their way. */
    val onTheWayAt: Instant? = null,
    /** Marked by the team to look at again. */
    val flagged: Boolean = false,
    val labels: List<String> = emptyList(),
    /** A new time the business offered and the customer hasn't answered. */
    val proposedStartsAt: Instant? = null,
    /** Set while the booking is in pencil: it's freed at that time unless confirmed. */
    val tentativeUntil: Instant? = null,
    /** Booked over a time already taken. */
    val overbooked: Boolean = false,
    /** What was given back of the online payment. */
    val refundedMinor: Long = 0,
)

/** A weekly series booked from the panel: what got booked, and the times already taken. */
data class WeeklySeries(val seriesId: String, val created: List<Booking>, val skipped: List<Instant>)

/** A free start time and who is free then. */
data class Slot(
    val startsAt: Instant,
    val endsAt: Instant,
    val resourceIds: List<Int>,
    /** For a group class: the most people that can still book this time on one resource. */
    val seatsLeft: Int? = null,
    /** The price per person then, with its price rule, before extras and codes. */
    val priceMinor: Long? = null,
    val ruleName: String = "",
)

/** `priceMinor`: what the service costs with this professional, when it's their own price. */
data class PublicResource(
    val id: Int,
    val name: String,
    val kind: String,
    val priceMinor: Long? = null,
    val bio: String = "",
    /** What they do best, as the business wrote it. */
    val specialties: List<String> = emptyList(),
    /** Their Instagram user; empty is none. */
    val instagram: String = "",
    /** The languages they speak, besides the page's. */
    val languages: List<String> = emptyList(),
    /** Photos of their work, https only. */
    val portfolio: List<String> = emptyList(),
    /** The branch they work at; null when the business has one place. */
    val locationId: Int? = null,
    /** Stars of their visible reviews; null with none. */
    val ratingAverage: Double? = null,
    val ratingCount: Int = 0,
) {
    /** " · ★ 4,8" once they have a few reviews, so one review doesn't decide. */
    fun stars(locale: java.util.Locale): String =
        if (ratingAverage == null || ratingCount < 3) "" else " · ★ " + java.text.NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 }.format(ratingAverage)
}

/** A version of a service the customer picks, adding minutes and price. */
data class VariantItem(val name: String, val minutes: Int = 0, val priceMinor: Long = 0)

/** A piece of news on the booking page. */
data class PostItem(val date: LocalDate, val title: String, val body: String = "")

/** A button at the top of the page that shows only some services. */
data class ShortcutItem(val label: String, val serviceIds: List<Int>)

/** Where a service at the customer's place goes, and what it adds. */
data class ZoneItem(val name: String, val surchargeMinor: Long = 0)

/** A business that chose to show up on Turnos's finder. */
data class ExploreBusiness(val slug: String, val name: String, val kind: String = "", val city: String = "", val description: String = "")

/** Where someone is in a business's walk-in line. */
data class QueuePlace(
    val businessName: String,
    val name: String,
    val status: String,
    val ahead: Int,
    /** Their number for the day, shown on the screen. */
    val number: Int = 0,
    val preferential: Boolean = false,
    /** About how long until their turn. */
    val waitMinutes: Int = 0,
) {
    val waiting: Boolean get() = status == "waiting"
}

/** A monthly plan on the business's page: a percent off every booking and bookings included. */
data class MembershipPlanItem(
    val id: Int,
    val name: String,
    val description: String,
    val priceMinor: Long,
    val discountPercent: Int,
    val includedPerMonth: Int,
    val currency: String = "ARS",
)

/** The hours most booked on one weekday (Monday is 0), busiest first. */
data class PopularHour(val weekday: Int, val hours: List<Int>)

/** Someone in today's walk-in line, as the panel sees them. */
data class QueueEntryItem(val id: Int, val name: String, val status: String, val number: Int, val preferential: Boolean)

/** For the agenda: customers with a membership and what each owes in fees. */
data class ClubFlags(val members: Set<Int> = emptySet(), val debts: Map<Int, Long> = emptyMap())

/** What a service costs with one professional. */
data class ResourcePrice(val resourceId: Int, val priceMinor: Long)

data class PublicService(
    val id: Int,
    val name: String,
    val description: String,
    val durationMinutes: Int,
    val bufferMinutes: Int = 0,
    val priceMinor: Long,
    val depositMinor: Long,
    val resources: List<PublicResource>,
    val questions: List<Question> = emptyList(),
    /** More than 1: a group class, and the customer can book for several people. */
    val capacity: Int = 1,
    /** The most people one booking can be for; 0 is up to [capacity]. */
    val maxSeats: Int = 0,
    /** Online it starts only between these local times; null is any time. */
    val startsFrom: LocalTime? = null,
    val startsUntil: LocalTime? = null,
    val extras: List<Extra> = emptyList(),
    /** Some times cost more or less; each slot says its price. */
    val hasPriceRules: Boolean = false,
    /** Only for someone's first visit. */
    val newCustomersOnly: Boolean = false,
    /** The group it shows under; empty shows it first. */
    val category: String = "",
    /** The weekdays it's offered online, Monday 0; empty is every day. */
    val weekdays: List<Int> = emptyList(),
    /** What to know before coming. */
    val customerNote: String = "",
    /** How many days ahead it can be booked, when it isn't the business's. */
    val maxDaysAhead: Int? = null,
    /** The price is where it starts: the final one depends on the work. */
    val priceFrom: Boolean = false,
    /** Up to how many hours before the start it can be cancelled or moved, when it isn't the
     *  business's. */
    val cancelUntilHours: Int? = null,
    /** Its agenda color as #RRGGBB, drawn on the booking page too; empty is none. */
    val color: String = "",
    /** Added in the last 30 days. */
    val isNew: Boolean = false,
    /** The most booked online in the last 60 days. */
    val popular: Boolean = false,
    /** The business recommends it: it comes first on the page. */
    val featured: Boolean = false,
    /** A group class goes ahead with at least this many; 0 says nothing. */
    val minSeats: Int = 0,
    /** Only customers with this tag can book it online; empty is anyone. */
    val onlyTag: String = "",
    /** Online, only customers who did this other service before can book it. */
    val requiresServiceName: String = "",
    /** A few words next to the price, like "por sesión". */
    val priceNote: String = "",
    /** The business's own short tag for it, like "-20%". */
    val badge: String = "",
    /** Each customer books it online only once. */
    val oncePerCustomer: Boolean = false,
    /** The page doesn't say how long it takes. */
    val hideDuration: Boolean = false,
    /** Left off the page's list: it's booked with its own link. */
    val unlisted: Boolean = false,
    /** A video about it, https only; empty is none. */
    val videoUrl: String = "",
    /** What it includes, a line each. */
    val includes: List<String> = emptyList(),
    /** The deposit isn't returned when the customer cancels. */
    val depositNonRefundable: Boolean = false,
    /** Other words people search it by; never shown. */
    val keywords: String = "",
    /** The price before, crossed out as an offer; 0 is none. */
    val wasPriceMinor: Long = 0,
    /** Given by video call: the link comes with the booking. */
    val onlineMeeting: Boolean = false,
    /** Given at the customer's place: booking asks their address. */
    val atHome: Boolean = false,
    /** Only for customers who already came. */
    val returningOnly: Boolean = false,
    /** The business accepts each booking before it's taken. */
    val requiresApproval: Boolean = false,
    /** Customers who already came book it without a deposit. */
    val depositFirstVisitOnly: Boolean = false,
    /** What the form says to write in the note, and whether the note is needed. */
    val noteHint: String = "",
    val noteRequired: Boolean = false,
    /** Asks who it's for (a child, a pet). */
    val asksAttendee: Boolean = false,
    /** Without a deposit: the same time can be booked for this many weeks after. */
    val weeklyRepeatMax: Int = 0,
    /** The page says "ask" instead of the price. */
    val priceHidden: Boolean = false,
    /** What the customer agrees to before booking; empty asks nothing. */
    val consentText: String = "",
    /** Prices the customer chooses from (pay what you can); empty is the usual price. */
    val priceOptions: List<Long> = emptyList(),
    /** The booking offers to send a reference photo. */
    val askPhoto: Boolean = false,
    /** Versions to pick, each with its own minutes and price. */
    val variants: List<VariantItem> = emptyList(),
    /** Asked for without a time: the business gives it. */
    val requestOnly: Boolean = false,
    /** A group class: per person off when 2 or more book together. */
    val groupDiscountPercent: Int = 0,
    /** Only customers with a membership book it online. */
    val membersOnly: Boolean = false,
    /** What to bring or how to get ready. */
    val prepareText: String = "",
)

/** Finding a service by what the customer types: any word of its name, description or
 *  category, without minding accents or case. */
object ServiceSearch {
    private fun plain(text: String): String =
        java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()

    fun matches(service: PublicService, query: String): Boolean {
        val words = plain(query).split(Regex("\\s+")).filter { it.isNotEmpty() }
        val text = plain("${service.name} ${service.description} ${service.category} ${service.keywords}")
        return words.all { it in text }
    }
}

/** Services in their categories, in the order each first appears; those without one first. */
object Categories {
    fun <T> group(items: List<T>, category: (T) -> String): List<Pair<String, List<T>>> {
        val groups = linkedMapOf<String, MutableList<T>>("" to mutableListOf())
        items.forEach { groups.getOrPut(category(it).trim()) { mutableListOf() } += it }
        return groups.filterValues { it.isNotEmpty() }.map { (key, list) -> key to list.toList() }
    }
}

/** A business's booking page. */
data class PublicBusiness(
    val name: String,
    val slug: String,
    val timezone: ZoneId,
    val currency: String,
    val maxDaysAhead: Int,
    val cancelUntilHours: Int,
    val services: List<PublicService>,
    val profile: Profile = Profile(),
    val requiresApproval: Boolean = false,
    /** Visible reviews: the average of their stars, how many, and the last ten. */
    val ratingAverage: Double? = null,
    val ratingCount: Int = 0,
    val reviews: List<PublicReview> = emptyList(),
    val loyaltyVisits: Int = 0,
    val loyaltyReward: String = "",
    val allowFullPayment: Boolean = false,
    /** Rules the customer accepts when booking; empty asks nothing. */
    val bookingPolicy: String = "",
    /** Online bookings need an email. */
    val requireEmail: Boolean = false,
    /** Booking needs the business's code (a private page). */
    val needsCode: Boolean = false,
    /** The form asks for the customer's health insurance (optional for them). */
    val askInsurance: Boolean = false,
    /** The form needs the customer's ID number (DNI). */
    val askDocument: Boolean = false,
    /** Customers book with whoever is free: no choice of professional. */
    val hideResourceChoice: Boolean = false,
    /** Customers who cancel must say why. */
    val cancelReasonRequired: Boolean = false,
    /** Paying it all online takes this percent off. */
    val fullPaymentDiscountPercent: Int = 0,
    /** How late they can arrive and still be seen; 0 says nothing. */
    val lateToleranceMinutes: Int = 0,
    /** The form offers to ask for an invoice with a tax ID. */
    val askInvoice: Boolean = false,
    /** Online bookings starting within these hours cost this percent less; 0 hours is none. */
    val lastMinuteHours: Int = 0,
    val lastMinutePercent: Int = 0,
    /** A notice from the business at the top of its page; empty shows none. */
    val announcement: String = "",
    /** The business stopped online bookings for now: its page says so and offers to write instead. */
    val onlinePaused: Boolean = false,
    val onlinePausedUntil: LocalDate? = null,
    /** When it attends: the weekly hours of whoever gives its services, joined. */
    val openingHours: List<HoursRange> = emptyList(),
    /** The business's own color for its page, #RRGGBB; empty uses Turnos's. */
    val brandColor: String = "",
    /** Questions customers ask, with the business's answers. */
    val faq: List<FaqItem> = emptyList(),
    /** When it will be closed soon (the next 60 days). */
    val closures: List<Block> = emptyList(),
    /** The form asks for an emergency contact (optional for the customer). */
    val askEmergency: Boolean = false,
    /** Coupons the business shows on its page for anyone to use. */
    val promos: List<Promo> = emptyList(),
    /** The session packages the business sells, when it shows them on its page. */
    val packages: List<PublicPackage> = emptyList(),
    /** A customer's first booking in their birthday month takes this percent off; 0 is none. */
    val birthdayPercent: Int = 0,
    /** A welcome discount on a new customer's first online booking. */
    val firstVisitPercent: Int = 0,
    /** The business's words right after someone books; empty shows none. */
    val successMessage: String = "",
    /** What the place has (wifi, parking...), as keys. */
    val amenities: List<String> = emptyList(),
    val posts: List<PostItem> = emptyList(),
    val shortcuts: List<ShortcutItem> = emptyList(),
    /** For services at the customer's place; empty asks only for the address. */
    val zones: List<ZoneItem> = emptyList(),
    /** Gift card amounts it sells on its page; empty sells none. */
    val giftCardAmounts: List<Long> = emptyList(),
    val sellPackages: Boolean = false,
    /** Walk-ins can join its line. */
    val queueEnabled: Boolean = false,
    /** Booking [earlyDays] days or more ahead takes [earlyPercent] off; 0 is none. */
    val earlyPercent: Int = 0,
    val earlyDays: Int = 0,
    /** Weekdays (Monday 0) it only takes walk-ins, with no online bookings. */
    val walkInWeekdays: List<Int> = emptyList(),
    /** Fees kept as the customer's debt: cancelling within [lateCancelHours], and not coming. */
    val lateCancelHours: Int = 0,
    val lateCancelFeeMinor: Long = 0,
    val noShowFeeMinor: Long = 0,
    /** It sells membership plans on its page. */
    val hasPlans: Boolean = false,
    /** Shown on the page while the business is away; empty is none. */
    val awayMessage: String = "",
    val askNps: Boolean = false,
    /** Its branches, when it has them. */
    val locations: List<Location> = emptyList(),
    /** It gives loyalty points, and customers have their own page. */
    val pointsPerThousand: Int = 0,
    val customerPortal: Boolean = false,
    /** The "help me choose" guide. */
    val finder: List<FinderStep> = emptyList(),
    /** Minutes the team is running late today; 0 is on time. */
    val delayMinutes: Int = 0,
)

/** A coupon shown on the business's page: [percent] says whether [value] is a percent or money. */
data class PublicPackage(
    val name: String,
    val sessions: Int,
    val priceMinor: Long,
    val serviceNames: List<String> = emptyList(),
    val id: Int = 0,
    /** Days it lasts from the purchase; null is no end. */
    val validDays: Int? = null,
)

data class Promo(
    val code: String,
    val percent: Boolean,
    val value: Long,
    val validUntil: LocalDate? = null,
    val minPriceMinor: Long? = null,
    /** The first day it can be used; null is from now. */
    val validFrom: LocalDate? = null,
)

/** When a business attends, from several people's weekly hours. */
object OpeningHours {
    /** Whether it's open at [time] on [weekday] (Monday 0). */
    fun openAt(hours: List<HoursRange>, weekday: Int, time: LocalTime): Boolean =
        hours.any { it.weekday == weekday && it.starts <= time && time < it.ends }

    /** The ranges joined where they overlap or touch, by weekday and start. */
    fun join(hours: List<HoursRange>): List<HoursRange> {
        val joined = mutableListOf<HoursRange>()
        hours.sortedWith(compareBy({ it.weekday }, { it.starts })).forEach { item ->
            val last = joined.lastOrNull()
            if (last != null && last.weekday == item.weekday && item.starts <= last.ends) {
                joined[joined.lastIndex] = last.copy(ends = maxOf(last.ends, item.ends))
            } else {
                joined += item
            }
        }
        return joined
    }
}

/** A review on the booking page; only the first name shows who wrote it. */
data class PublicReview(
    val firstName: String,
    val rating: Int,
    val comment: String,
    val createdAt: Instant,
    /** The business's public answer; empty when it hasn't answered. */
    val reply: String = "",
)

/** A booking as its customer sees it with their private link. */
data class MyBooking(
    val businessName: String,
    val businessSlug: String,
    val serviceId: Int,
    val serviceName: String,
    val resourceId: Int,
    val resourceName: String,
    val customerName: String,
    val status: BookingStatus,
    val startsAt: Instant,
    val endsAt: Instant,
    val priceMinor: Long,
    val depositMinor: Long,
    val currency: String,
    val depositPaid: Boolean,
    val refundDue: Boolean,
    val holdExpiresAt: Instant?,
    val checkoutUrl: String?,
    val canChange: Boolean,
    val changeUntil: Instant,
    val attendanceConfirmedAt: Instant? = null,
    /** When the customer said they're already there. */
    val arrivedAt: Instant? = null,
    /** The business's time zone, which its times are shown in; null reads the phone's. */
    val timezone: java.time.ZoneId? = null,
    /** Why it was cancelled, when someone said. */
    val cancelReason: String = "",
    /** The service's notes for the customer: what to know before coming. */
    val customerNote: String = "",
    /** The business's note for this customer, on all their bookings. */
    val customerPublicNote: String = "",
    /** Their stars, once they reviewed it. */
    val reviewRating: Int? = null,
    val discountMinor: Long = 0,
    val giftCardMinor: Long = 0,
    val paidWithPackage: Boolean = false,
    val seats: Int = 1,
    /** Their loyalty card at the business, when it has one: stamps so far of [loyaltyVisits]. */
    val loyaltyStamps: Int = 0,
    val loyaltyVisits: Int = 0,
    val loyaltyReward: String = "",
    /** Their code to invite friends, and the percent a friend gets; empty when the business
     *  gives none. */
    val referralCode: String = "",
    val referralPercent: Int = 0,
    /** How to pay by transfer, while something is left to pay; empty shows nothing. */
    val transferInfo: String = "",
    /** What their credit at the business paid. */
    val creditMinor: Long = 0,
    /** Something to add, offered right after booking. */
    val suggestedServiceId: Int? = null,
    val suggestedServiceName: String = "",
    /** A new time the business proposed, waiting for their answer. */
    val proposedStartsAt: Instant? = null,
    val extras: List<BookedExtra> = emptyList(),
    val adjustmentMinor: Long = 0,
    /** They chose to pay the whole price online: [depositMinor] is the price. */
    val paidInFull: Boolean = false,
    /** What's left to pay of the price, and whether it can be paid online now. */
    val restDueMinor: Long = 0,
    val canPayRest: Boolean = false,
    val restCheckoutUrl: String? = null,
    /** A short code to tell the business; not secret. */
    val code: String = "",
    /** After a good review: where to leave one on Google too; empty is none. */
    val googleReviewUrl: String = "",
    /** Come this many minutes before the time. */
    val arriveEarlyMinutes: Int = 0,
    /** Which visit to the business this is, counting it. */
    val visitNumber: Int = 1,
    /** Sessions left in the package that paid for it; null when no package did. */
    val packageSessionsLeft: Int? = null,
    val onlineTipMinor: Long = 0,
    val zone: String = "",
    /** They asked to hear if an earlier time frees up. */
    val waitingEarlier: Boolean = false,
    /** They asked the business to erase their data. */
    val deletionRequested: Boolean = false,
    /** The business's own website, to go back to; empty is none. */
    val website: String = "",
    /** What to bring or how to get ready. */
    val prepareText: String = "",
    val accessNeed: String = "",
    val onTheWayAt: Instant? = null,
    /** What they owe the business in fees, and the fee if they cancelled now. */
    val debtMinor: Long = 0,
    val cancelFeeMinor: Long = 0,
    /** Their membership's plan, and the bookings it still includes this month. */
    val membershipName: String = "",
    val includedLeft: Int = 0,
    /** What the customer wrote for the business. */
    val note: String = "",
    /** They said they'd be this many minutes late. */
    val lateMinutes: Int? = null,
    /** They asked for no reminders. */
    val messagesOff: Boolean = false,
    /** Places of a group booking they offered to others. */
    val openSpots: Int = 0,
    val openNote: String = "",
    /** whatsapp, sms, email or call; empty is no choice. */
    val contactPreference: String = "",
    val photos: Int = 0,
    /** The customer's level this year: "", "silver" or "gold". */
    val tier: String = "",
    val tierPercent: Int = 0,
    /** What was given back of the online payment. */
    val refundedMinor: Long = 0,
    /** The business asks 0..10 how likely they'd recommend it. */
    val askNps: Boolean = false,
    /** The customer's loyalty points, what one is worth and whether they can use them now. */
    val points: Int = 0,
    val pointValueMinor: Long = 0,
    val canRedeemPoints: Boolean = false,
    val creditMinorLeft: Long = 0,
    /** The branch it's at. */
    val locationName: String = "",
    val locationAddress: String = "",
    val locationNote: String = "",
    /** Consultation forms still to fill. */
    val pendingForms: List<PendingForm> = emptyList(),
    /** The visit's before and after pictures the team shared. */
    val visitPhotos: List<VisitPhoto> = emptyList(),
    /** Minutes the business is running late today, for a booking of today still to come. */
    val delayMinutes: Int = 0,
)

/** A new booking: [token] is the customer's private key to it, shown only once. */
data class NewBooking(val token: String, val booking: MyBooking)

/** The simulated checkout's details, when the server charges nothing. */
data class MockPayment(
    val reference: String,
    val businessName: String,
    val serviceName: String,
    val amountMinor: Long,
    val currency: String,
    val status: String,
    /** The whole price rather than a deposit. */
    val paidInFull: Boolean = false,
    /** What was left after the deposit. */
    val rest: Boolean = false,
)

/** A new service, or the whole of an edited one. */
data class ServiceInput(
    val name: String,
    val description: String,
    val durationMinutes: Int,
    val priceMinor: Long,
    val depositKind: DepositKind,
    val depositValue: Long,
    val resourceIds: List<Int>,
    val active: Boolean = true,
    val bufferMinutes: Int = 0,
    val questions: List<Question> = emptyList(),
    val capacity: Int = 1,
    val rebookDays: Int = 0,
    val newCustomersOnly: Boolean = false,
    val color: String = "",
    val category: String = "",
    val online: Boolean = true,
    val dailyLimit: Int = 0,
    val weekdays: List<Int> = emptyList(),
    val customerNote: String = "",
    val minNoticeMinutes: Int? = null,
    val maxDaysAhead: Int? = null,
    val priceFrom: Boolean = false,
    val cancelUntilHours: Int? = null,
)

/** A panel account. */
data class Account(val token: String, val email: String, val fullName: String)

/** Where a message stands. Nothing is really sent yet: [SENT] means it would have gone out. */
enum class MessageStatus(val api: String) {
    SCHEDULED("scheduled"),
    SENT("sent"),

    /** A reminder replaced because the booking moved or was cancelled. */
    CANCELLED("cancelled"),

    /** A reminder for a booking that stopped being active. */
    SKIPPED("skipped"),
    ;

    companion object {
        fun from(api: String): MessageStatus = entries.first { it.api == api }
    }
}

/** A message to a customer in the outbox. [kind] is the server's name for it, like "reminder". */
data class Message(
    val id: Int,
    val kind: String,
    val to: String,
    val customerName: String,
    val bookingId: Int?,
    val body: String,
    val sendAt: Instant,
    val status: MessageStatus,
)

/** Someone waiting for a time on a day with none free. */
data class WaitlistEntry(
    val id: Int,
    val serviceId: Int,
    val serviceName: String,
    val day: java.time.LocalDate,
    val customerName: String,
    val customerPhone: String,
    val notifiedAt: Instant?,
)

/** A review as the business sees it; [hidden] ones stay off the booking page. */
data class Review(
    val id: Int,
    val bookingId: Int,
    val customerName: String,
    val serviceName: String,
    val rating: Int,
    val comment: String,
    val hidden: Boolean,
    val createdAt: Instant,
    /** The business's public answer; empty when it hasn't answered. */
    val reply: String = "",
    val repliedAt: Instant? = null,
)

data class ServiceReport(val serviceId: Int, val name: String, val bookings: Int, val completed: Int, val revenueMinor: Long)

/** The services of one category together; an empty category is those without one. */
data class CategoryReport(val category: String, val bookings: Int, val completed: Int, val revenueMinor: Long) {
    companion object {
        /** The service rows added up by each service's category, most revenue first; none when
         *  no service in them has a category. */
        fun of(rows: List<ServiceReport>, category: (Int) -> String): List<CategoryReport> {
            if (rows.none { category(it.serviceId).isNotBlank() }) return emptyList()
            return rows.groupBy { category(it.serviceId).trim() }
                .map { (name, items) -> CategoryReport(name, items.sumOf { it.bookings }, items.sumOf { it.completed }, items.sumOf { it.revenueMinor }) }
                .sortedWith(compareByDescending<CategoryReport> { it.revenueMinor }.thenByDescending { it.bookings })
        }
    }
}

data class ResourceReport(
    val resourceId: Int,
    val name: String,
    val bookings: Int,
    val bookedMinutes: Int,
    val workingMinutes: Int,
    /** 0 to 1; null without working hours. */
    val occupancy: Double?,
    /** What its attended bookings earned, and the professional's commission on it. */
    val revenueMinor: Long = 0,
    val commissionMinor: Long = 0,
)

/** What happened between two days, both included. */
data class Report(
    val from: java.time.LocalDate,
    val to: java.time.LocalDate,
    val currency: String,
    val bookings: Int,
    val confirmed: Int,
    val completed: Int,
    val noShows: Int,
    val cancelled: Int,
    val expired: Int,
    val revenueMinor: Long,
    val depositsMinor: Long,
    val noShowRate: Double?,
    val occupancy: Double?,
    val newCustomers: Int,
    val ratingAverage: Double?,
    val reviews: Int,
    val services: List<ServiceReport>,
    val resources: List<ResourceReport>,
    /** The most booked weekday and hour pairs, most first. */
    val busyHours: List<BusyHour> = emptyList(),
    /** The customers whose attended bookings came to the most, most first. */
    val topCustomers: List<TopCustomer> = emptyList(),
    /** The same number of days right before, to compare with. */
    val previous: PeriodTotals? = null,
    /** The month of the last day against the monthly goal; null when there's no goal. */
    val monthGoal: MonthGoal? = null,
    /** The services by their category, most revenue first; empty when no service has one. */
    val categories: List<CategoryReport> = emptyList(),
    /** Customers with an attended booking in the period, and how many of them had come before. */
    val customersCame: Int = 0,
    val returningCustomers: Int = 0,
    /** Where the bookings that weren't left to expire came from. */
    val onlineBookings: Int = 0,
    val panelBookings: Int = 0,
    /** What the bookings that came were worth on average; null when nobody came. */
    val averageTicketMinor: Long? = null,
    /** How far ahead online bookings were made, on average, in hours; null with none. */
    val averageLeadHours: Double? = null,
    /** Bookings by weekday, Monday first, without cancelled or expired ones. */
    val weekdays: List<Int> = emptyList(),
    /** Why bookings were cancelled, most first; an empty reason is none given. */
    val cancelReasons: List<ReasonCount> = emptyList(),
) {
    /** The share of those bookings made online; null when there were none. */
    val onlineShare: Double? get() = (onlineBookings + panelBookings).let { if (it == 0) null else onlineBookings.toDouble() / it }

    /** The share of the customers who came that had come before; null when nobody came. */
    val returnRate: Double? get() = if (customersCame == 0) null else returningCustomers.toDouble() / customersCame
}

data class ReasonCount(val reason: String, val count: Int)

/** A month's attended revenue against the business's goal. */
data class MonthGoal(val month: java.time.LocalDate, val goalMinor: Long, val revenueMinor: Long) {
    /** How much of the goal is reached, in whole percent (it can pass 100). */
    val percent: Int get() = if (goalMinor <= 0) 0 else Math.round(revenueMinor * 100.0 / goalMinor).toInt()
}

/** The main counts of a period, to compare with. */
data class PeriodTotals(
    val from: java.time.LocalDate,
    val to: java.time.LocalDate,
    val bookings: Int,
    val completed: Int,
    val noShows: Int,
    val cancelled: Int,
    val revenueMinor: Long,
) {
    companion object {
        /** How [now] compares with [before], in whole percent; null when there was nothing before. */
        fun change(now: Long, before: Long): Int? =
            if (before == 0L) null else Math.round((now - before) * 100.0 / before).toInt()

        fun of(from: java.time.LocalDate, to: java.time.LocalDate, bookings: List<Booking>): PeriodTotals = PeriodTotals(
            from,
            to,
            bookings.size,
            bookings.count { it.status == BookingStatus.COMPLETED },
            bookings.count { it.status == BookingStatus.NO_SHOW },
            bookings.count { it.status == BookingStatus.CANCELLED },
            bookings.filter { it.status == BookingStatus.COMPLETED }.sumOf { it.priceMinor },
        )
    }
}

/** A customer by what their attended bookings in the period came to. */
data class TopCustomer(val customerId: Int, val name: String, val visits: Int, val spentMinor: Long)

object TopCustomers {
    /** The ten customers whose attended bookings came to the most. */
    fun of(bookings: List<Booking>): List<TopCustomer> = bookings
        .filter { it.status == BookingStatus.COMPLETED }
        .groupBy { it.customer.id }
        .map { (id, items) -> TopCustomer(id, items.first().customer.fullName, items.size, items.sumOf { it.priceMinor }) }
        .sortedWith(compareByDescending<TopCustomer> { it.spentMinor }.thenByDescending { it.visits }.thenBy { it.customerId })
        .take(10)
}

/** A weekday (0 is Monday) and hour in the business's time zone, with how many bookings start then. */
data class BusyHour(val weekday: Int, val hour: Int, val bookings: Int)

object BusyHours {
    /** The ten most booked weekday and hour pairs; cancelled and expired bookings don't count. */
    fun of(bookings: List<Booking>, zone: java.time.ZoneId): List<BusyHour> = bookings
        .filter { it.status != BookingStatus.CANCELLED && it.status != BookingStatus.EXPIRED }
        .groupingBy { it.startsAt.atZone(zone).let { at -> at.dayOfWeek.value - 1 to at.hour } }
        .eachCount()
        .map { (key, count) -> BusyHour(key.first, key.second, count) }
        .sortedWith(compareByDescending<BusyHour> { it.bookings }.thenBy { it.weekday }.thenBy { it.hour })
        .take(10)
}

/** Someone with an account in the business: the owner, or staff. */
data class StaffMember(
    val id: Int,
    val email: String,
    val fullName: String,
    val owner: Boolean,
    val active: Boolean,
    /** Their own resource (agenda), when linked. */
    val resourceId: Int? = null,
)


/** What a day in the agenda holds, for the line at its top. */
data class DaySummary(
    /** Bookings that weren't cancelled or expired. */
    val bookings: Int,
    val confirmed: Int,
    /** Waiting for the business's yes or for the deposit. */
    val pending: Int,
    val completed: Int,
    val noShows: Int,
    /** The prices of the bookings that weren't cancelled, expired or missed. */
    val expectedMinor: Long,
) {
    companion object {
        fun of(day: List<Booking>): DaySummary {
            val live = day.filter { it.status != BookingStatus.CANCELLED && it.status != BookingStatus.EXPIRED }
            return DaySummary(
                bookings = live.size,
                confirmed = live.count { it.status == BookingStatus.CONFIRMED },
                pending = live.count { it.status == BookingStatus.PENDING_APPROVAL || it.status == BookingStatus.PENDING_DEPOSIT },
                completed = live.count { it.status == BookingStatus.COMPLETED },
                noShows = live.count { it.status == BookingStatus.NO_SHOW },
                expectedMinor = live.filter { it.status != BookingStatus.NO_SHOW }.sumOf { it.priceMinor },
            )
        }
    }
}


/** The colors a service can have in the agenda. */
object ServiceColors {
    val PALETTE = listOf("#E53935", "#FB8C00", "#FDD835", "#43A047", "#00897B", "#1E88E5", "#5E35B1", "#D81B60")

    /** The color as 0xAARRGGBB, or null when it isn't #RRGGBB. */
    fun argb(hex: String): Long? =
        if (Regex("#[0-9A-Fa-f]{6}").matches(hex)) 0xFF000000L or hex.drop(1).toLong(16) else null
}


/** The week, Monday to Sunday, that holds a day. */
object Week {
    fun start(day: java.time.LocalDate): java.time.LocalDate =
        day.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))

    fun days(day: java.time.LocalDate): List<java.time.LocalDate> = start(day).let { first -> (0L..6L).map(first::plusDays) }
}


/** One set of hours for the hours dialog: the days it's open and up to two ranges. */
data class HoursShape(val days: Set<Int>, val ranges: List<Pair<java.time.LocalTime, java.time.LocalTime>>) {
    companion object {
        /** How a resource's hours fill the dialog: its open days, with the ranges of the first one. */
        fun of(hours: List<HoursRange>): HoursShape {
            val first = hours.groupBy { it.weekday }.toSortedMap().values.firstOrNull().orEmpty().sortedBy { it.starts }
            return HoursShape(hours.map { it.weekday }.toSet(), first.map { it.starts to it.ends })
        }
    }
}


/** Why a booking needs a look: it waits for approval, has a deposit to give back, or ended
 *  without being marked attended or no-show. */
enum class ReviewReason(val wire: String) {
    APPROVE("approve"),
    REFUND("refund"),
    CLOSE("close"),
    ;

    companion object {
        fun of(wire: String): ReviewReason = entries.first { it.wire == wire }
    }
}

data class ReviewItem(val reason: ReviewReason, val booking: Booking)


/** A day's agenda as plain text, to send to the team: one line a booking, in order, without
 *  the cancelled and expired ones. */
object AgendaText {
    private val clock = java.time.format.DateTimeFormatter.ofPattern("HH:mm")

    fun lines(bookings: List<Booking>, zone: java.time.ZoneId): List<String> =
        bookings
            .filter { it.status != BookingStatus.CANCELLED && it.status != BookingStatus.EXPIRED }
            .sortedWith(compareBy({ it.startsAt }, { it.id }))
            .map { b ->
                val from = clock.format(b.startsAt.atZone(zone))
                val to = clock.format(b.endsAt.atZone(zone))
                "$from-$to ${b.serviceName} · ${b.customer.fullName} · ${b.resourceName}"
            }

    fun of(title: String, bookings: List<Booking>, zone: java.time.ZoneId): String =
        (listOf(title) + lines(bookings, zone)).joinToString("\n")
}
