@file:OptIn(ExperimentalLayoutApi::class)

package com.fodorico.turnos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.fodorico.turnos.domain.OpeningHours
import com.fodorico.turnos.domain.PublicBusiness
import com.fodorico.turnos.domain.ServiceColors
import com.fodorico.turnos.domain.ServiceSearch
import java.time.Clock
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fodorico.turnos.R
import com.fodorico.turnos.data.TurnosException
import com.fodorico.turnos.data.demo.DemoTurnos
import com.fodorico.turnos.domain.BookingStatus
import com.fodorico.turnos.domain.HoursRange
import com.fodorico.turnos.domain.CustomerInput
import com.fodorico.turnos.domain.Links
import com.fodorico.turnos.domain.Quote
import com.fodorico.turnos.domain.BookingCodes
import androidx.compose.ui.Alignment
import androidx.compose.material3.Switch
import androidx.compose.foundation.layout.Row
import com.fodorico.turnos.domain.Money
import com.fodorico.turnos.domain.Categories
import com.fodorico.turnos.domain.MyBooking
import com.fodorico.turnos.domain.Profile
import com.fodorico.turnos.domain.PublicService
import com.fodorico.turnos.domain.Contact
import com.fodorico.turnos.domain.Slot
import com.fodorico.turnos.domain.Stars
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun FindBusinessScreen(deps: AppDeps, go: (Route) -> Unit) {
    var text by remember { mutableStateOf("") }
    val slug = Links.slug(text)
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.find_hint))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(stringResource(R.string.find_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("find_slug"),
        )
        Button(onClick = { slug?.let { go(Route.BusinessPage(it)) } }, enabled = slug != null) {
            Text(stringResource(R.string.find_go))
        }
        if (deps.demo) {
            OutlinedButton(onClick = { go(Route.BusinessPage(DemoTurnos.SLUG)) }, modifier = Modifier.testTag("find_demo")) {
                Text(stringResource(R.string.find_demo))
            }
        }
        OutlinedButton(onClick = { go(Route.Explore) }, modifier = Modifier.testTag("find_explore")) { Text(stringResource(R.string.explore_open)) }
        SavedBusinesses(deps, go)
    }
}

private fun priceLine(price: Long, deposit: Long, currency: String, noDeposit: String, format: (String, String) -> String): String =
    if (deposit > 0) format(Money.format(price, currency), Money.format(deposit, currency)) else "${Money.format(price, currency)} · $noDeposit"

@Composable
private fun priceText(price: Long, deposit: Long, currency: String, from: Boolean = false): String {
    val noDeposit = stringResource(R.string.no_deposit)
    val template = stringResource(R.string.price_and_deposit)
    val line = priceLine(price, deposit, currency, noDeposit) { a, b -> String.format(template, a, b) }
    return if (from) stringResource(R.string.price_from, line) else line
}

@Composable
fun BusinessPageScreen(deps: AppDeps, slug: String, go: (Route) -> Unit) {
    val page = rememberLoad(slug) { deps.booker.business(slug) }
    Loading(page) { business -> BrandTheme(business.brandColor) {
        var query by remember { mutableStateOf("") }
        var category by remember { mutableStateOf<String?>(null) }
        var shortcut by remember { mutableStateOf<com.fodorico.turnos.domain.ShortcutItem?>(null) }
        val categories = business.services.map { it.category }.filter { it.isNotEmpty() }.distinct()
        // Each service's first free time, on its card.
        val soonLoad = rememberLoad(slug, "soonest") { runCatching { deps.booker.soonest(slug) }.getOrDefault(emptyMap()) }
        val soon = (soonLoad.state as? Load.Ready)?.value.orEmpty()
        val pausedSnackbar = LocalSnackbar.current
        val pausedScope = rememberCoroutineScope()
        val pausedText = business.onlinePausedUntil?.let { stringResource(R.string.online_paused_until_page, business.name, day(it)) }
            ?: stringResource(R.string.online_paused_page, business.name)
        // The customer's last booking here, from this phone: the same again in one tap.
        val last = rememberLoad("last_$slug") {
            deps.myBookings().take(10).mapNotNull { token -> runCatching { deps.booker.myBooking(token) }.getOrNull() }
                .filter { b -> b.businessSlug == slug && business.services.any { it.id == b.serviceId } }
                .maxByOrNull { it.startsAt }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            (last.state as? Load.Ready)?.value?.let { previous ->
                BorderCard(modifier = Modifier.fillMaxWidth().testTag("business_again"), onClick = { go(Route.Book(slug, previous.serviceId)) }) {
                    Text(stringResource(R.string.again_title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.again_with, previous.serviceName, previous.resourceName), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.again_book), style = MaterialTheme.typography.bodySmall)
                }
            }
            if (business.onlinePaused) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("business_paused"),
                ) {
                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text(pausedText, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            business.closures.forEach { closure ->
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().testTag("business_closure")) {
                    Text(closureText(closure, business.timezone), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
                }
            }
            if (business.lateToleranceMinutes > 0) {
                Text(stringResource(R.string.late_tolerance, business.lateToleranceMinutes), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("business_tolerance"))
            }
            if (business.lastMinuteHours > 0 && business.lastMinutePercent > 0) {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().testTag("business_last_minute")) {
                    Text(
                        if (business.lastMinuteHours == 1) stringResource(R.string.last_minute_one, business.lastMinutePercent)
                        else stringResource(R.string.last_minute_many, business.lastMinutePercent, business.lastMinuteHours),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
            if (business.announcement.isNotBlank()) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("business_announcement"),
                ) {
                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text(business.announcement, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            HeroBlock(deps, business)
            if (business.firstVisitPercent > 0) {
                Text(
                    stringResource(R.string.welcome_promo, business.firstVisitPercent),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("business_welcome_promo"),
                )
            }
            if (business.birthdayPercent > 0) {
                Text(
                    stringResource(R.string.birthday_promo, business.birthdayPercent),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("business_birthday_promo"),
                )
            }
            business.promos.forEach { promo ->
                val startsLater = promo.validFrom?.takeIf { it.isAfter(LocalDate.now()) }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth().testTag("business_promo_${promo.code}"),
                ) {
                    Text(
                        stringResource(
                            R.string.promo_line,
                            promo.code,
                            if (promo.percent) "${promo.value}%" else Money.format(promo.value, business.currency),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = if (startsLater != null) 4.dp else 14.dp),
                    )
                    startsLater?.let { from ->
                        Text(
                            stringResource(R.string.promo_from, day(from)),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp).testTag("business_promo_from_${promo.code}"),
                        )
                    }
                }
            }
            if (business.packages.isNotEmpty()) {
                Card(modifier = Modifier.fillMaxWidth().testTag("business_packages")) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.public_packages_title), style = MaterialTheme.typography.titleSmall)
                        business.packages.forEach { pack ->
                            Text(
                                stringResource(R.string.public_package_line, pack.name, pack.sessions, Money.format(pack.priceMinor, business.currency)) +
                                    if (pack.serviceNames.isEmpty()) "" else " · " + pack.serviceNames.joinToString(", "),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Text(stringResource(R.string.public_packages_note), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (business.requiresApproval) Text(stringResource(R.string.approval_note), style = MaterialTheme.typography.bodySmall)
            if (business.loyaltyVisits > 0) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Text(
                            if (business.loyaltyReward.isNotBlank()) stringResource(R.string.loyalty_rule, business.loyaltyVisits, business.loyaltyReward)
                            else stringResource(R.string.loyalty_rule_no_reward, business.loyaltyVisits),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.testTag("business_loyalty"),
                        )
                    }
                }
            }
            if (business.delayMinutes > 0) {
                Text(stringResource(R.string.delay_business_note, business.delayMinutes), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("business_delay_note"))
            }
            Text(stringResource(R.string.services_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))
            // The cancel rule beside the services, as booking pages show their policies before booking.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("business_policy")) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Text(stringResource(R.string.cancel_policy, business.cancelUntilHours), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ShortcutChips(business.shortcuts, shortcut) { shortcut = it }
            FinderCard(business.finder, business.services.associate { it.id to it.name }) { ids ->
                shortcut = ids?.let { com.fodorico.turnos.domain.ShortcutItem("", it) }
            }
            // With many services, a search; with several categories, a filter for each.
            if (business.services.size > 5) {
                OutlinedTextField(
                    query,
                    { query = it },
                    placeholder = { Text(stringResource(R.string.search_services)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().testTag("service_search"),
                )
            }
            if (categories.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(category == null, { category = null }, label = { Text(stringResource(R.string.all_categories)) }, modifier = Modifier.testTag("filter_all"))
                    }
                    items(categories) { name ->
                        FilterChip(category == name, { category = if (category == name) null else name }, label = { Text(name) }, modifier = Modifier.testTag("filter_$name"))
                    }
                }
            }
            val shown = business.services.filter {
                !it.unlisted && (category == null || it.category == category) && ServiceSearch.matches(it, query) &&
                    (shortcut?.serviceIds?.contains(it.id) ?: true)
            }
            if (shown.isEmpty() && business.services.isNotEmpty()) {
                Text(stringResource(R.string.no_services_match), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 16.dp))
            }
            Categories.group(shown) { it.category }.forEach { (name, services) ->
                if (name.isNotEmpty()) GroupLabel(name, modifier = Modifier.padding(top = 8.dp).testTag("category_$name"))
                services.forEach { service ->
                    ServiceCard(service, business.currency, soon[service.id]?.takeIf { !business.onlinePaused }?.let { soonText(it, business.timezone, deps.clock) }) {
                        // While paused, a tap says so instead of opening a booking that can't go through.
                        if (business.onlinePaused) pausedScope.launch { pausedSnackbar.showSnackbar(pausedText) } else go(Route.Book(slug, service.id))
                    }
                }
            }
            // Saving the business, the queue, news and memberships come after the services:
            // booking is what most people come for.
            BusinessExtras(deps, business, go)
            if (business.faq.isNotEmpty()) {
                Text(stringResource(R.string.faq_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                business.faq.forEachIndexed { index, item -> FaqCard(item, index) }
            }
            business.ratingAverage?.let { average ->
                Text(
                    stringResource(R.string.reviews_summary, Stars.text(average), String.format(appLocale(), "%.1f", average), business.ratingCount),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp).testTag("rating"),
                )
                business.reviews.forEach { review ->
                    BorderCard(modifier = Modifier.fillMaxWidth()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Avatar(review.firstName, size = 38.dp, round = true)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${Stars.text(review.rating.toDouble())} · ${review.firstName}", style = MaterialTheme.typography.labelLarge)
                                if (review.comment.isNotBlank()) Text(review.comment, style = MaterialTheme.typography.bodyMedium)
                                if (review.reply.isNotBlank()) {
                                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small, modifier = Modifier.padding(top = 4.dp)) {
                                        Text(
                                            stringResource(R.string.review_reply_public, business.name, review.reply),
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(8.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    } }
}

/** "Cerrado del lunes 4 al miércoles 6 de enero: Vacaciones", in the business's time zone. */
@Composable
private fun closureText(closure: com.fodorico.turnos.domain.Block, zone: ZoneId): String {
    val first = closure.startsAt.atZone(zone).toLocalDate()
    val end = closure.endsAt.atZone(zone)
    // The end is when it opens again: a closure to midnight leaves the day before as the last one.
    val last = if (end.toLocalTime() == java.time.LocalTime.MIDNIGHT) end.toLocalDate().minusDays(1) else end.toLocalDate()
    val why = closure.reason.takeIf { it.isNotBlank() }?.let { ": $it" }.orEmpty()
    return if (first >= last) stringResource(R.string.closed_on, day(first), why)
    else stringResource(R.string.closed_from_to, day(first), day(last), why)
}

/** One question with its answer, which opens with a tap. */
@Composable
private fun FaqCard(item: com.fodorico.turnos.domain.FaqItem, index: Int) {
    var open by remember { mutableStateOf(false) }
    BorderCard(Modifier.fillMaxWidth().testTag("faq_$index"), onClick = { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(item.question, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(if (open) "–" else "+", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (open) Text(item.answer, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("faq_answer_shown_$index"))
    }
}

/** The business's card at the top: who it is, how to reach it and when it attends. */
@Composable
private fun HeroBlock(deps: AppDeps, business: PublicBusiness) {
    val profile = business.profile
    BorderCard(modifier = Modifier.fillMaxWidth(), padding = 18.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(business.name, color = ServiceColors.argb(business.brandColor)?.let { Color(it) })
            Column(Modifier.weight(1f)) {
                Text(business.name, style = MaterialTheme.typography.headlineSmall)
                val average = business.ratingAverage
                Text(
                    if (average != null) "${Stars.text(average)} ${String.format(appLocale(), "%.1f", average)} (${business.ratingCount})"
                    else stringResource(R.string.book_online_fast),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (profile.description.isNotBlank()) Text(profile.description, modifier = Modifier.padding(top = 8.dp))
        if (profile.address.isNotBlank()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Place, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Text(profile.address, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val actions = buildList<Triple<ImageVector, Int, () -> Unit>> {
            Contact.whatsappUrl(profile.whatsapp)?.let { url -> add(Triple(Icons.AutoMirrored.Filled.Send, R.string.brand_whatsapp) { deps.onOpenUrl(url) }) }
            if (profile.phone.isNotBlank()) add(Triple(Icons.Filled.Call, R.string.contact_call) { deps.onDial(profile.phone) })
            Contact.instagramUrl(profile.instagram)?.let { url -> add(Triple(Icons.Filled.Favorite, R.string.brand_instagram) { deps.onOpenUrl(url) }) }
            Contact.mapsUrl(profile.address)?.let { url -> add(Triple(Icons.Filled.Place, R.string.map) { deps.onOpenUrl(url) }) }
        }
        if (actions.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                actions.forEach { (icon, label, onClick) ->
                    val tag = if (label == R.string.map) "business_directions" else "business_action_$label"
                    ActionTile(icon, stringResource(label), modifier = Modifier.weight(1f).testTag(tag), onClick = onClick)
                }
            }
        }
        if (business.openingHours.isNotEmpty()) OpeningHoursBlock(business.openingHours, business.timezone, deps.clock)
    }
}

/** When the business attends, Monday to Sunday, folded under whether it's open now. */
@Composable
private fun OpeningHoursBlock(hours: List<HoursRange>, zone: ZoneId, clock: Clock) {
    var open by remember { mutableStateOf(false) }
    val now = java.time.ZonedDateTime.now(clock.withZone(zone))
    val today = now.dayOfWeek.value - 1
    val openNow = OpeningHours.openAt(hours, today, now.toLocalTime())
    HorizontalDivider(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
    Column(Modifier.fillMaxWidth().testTag("opening_hours")) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Filled.DateRange, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.opening_hours), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(
                stringResource(if (openNow) R.string.open_now else R.string.closed_now),
                style = MaterialTheme.typography.labelLarge,
                color = if (openNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
            Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, contentDescription = null)
        }
        if (open) {
            (0..6).forEach { day ->
                val own = hours.filter { it.weekday == day }
                val style = if (day == today) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Text(weekdayName(day).replaceFirstChar { it.uppercase() }, style = style, modifier = Modifier.weight(1f))
                    Text(if (own.isEmpty()) stringResource(R.string.opening_closed) else own.joinToString(", ") { "${it.starts}–${it.ends}" }, style = style)
                }
            }
        }
    }
}

@Composable
private fun ServiceCard(service: PublicService, currency: String, soon: String? = null, onClick: () -> Unit) {
    val stripe = ServiceColors.argb(service.color)?.let { Color(it) }
    BorderCard(onClick = onClick, padding = 0.dp, modifier = Modifier.fillMaxWidth().testTag("service_${service.id}")) {
        // The service's color as a thin line on the left, drawn behind so the card sizes to its text.
        Row(Modifier.drawBehind { if (stripe != null) drawRect(stripe, size = Size(4.dp.toPx(), size.height)) }) {
            Row(Modifier.weight(1f).padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(service.name, style = MaterialTheme.typography.titleMedium)
                    if (service.includes.isNotEmpty()) {
                        Text(
                            stringResource(R.string.service_includes, service.includes.joinToString(", ")),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("service_includes_${service.id}"),
                        )
                    }
                    if (service.depositNonRefundable && service.depositMinor > 0) {
                        Text(stringResource(R.string.service_kept_deposit), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    if (service.description.isNotBlank()) {
                        Text(service.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    // Duration, deposit and the first free time as one quiet line, so name and price lead.
                    val meta = listOfNotNull(
                        stringResource(R.string.minutes, service.durationMinutes).takeIf { !service.hideDuration },
                        stringResource(R.string.tag_deposit, Money.format(service.depositMinor, currency)).takeIf { service.depositMinor > 0 },
                    ).joinToString(" · ")
                    if (meta.isNotEmpty() || soon != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (soon != null) {
                                if (meta.isNotEmpty()) Text("·", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    soon,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("service_soon_${service.id}"),
                                )
                            }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (service.videoUrl.isNotEmpty()) {
                            val links = LocalUriHandler.current
                            Tag(
                                stringResource(R.string.service_video_badge),
                                Tone.PLAIN,
                                modifier = Modifier.testTag("service_video_${service.id}").clickable { runCatching { links.openUri(service.videoUrl) } },
                            )
                        }
                        if (service.oncePerCustomer) Tag(stringResource(R.string.once_per_customer_badge), Tone.BRAND, modifier = Modifier.testTag("service_once_${service.id}"))
                        if (service.capacity > 1) Tag(stringResource(R.string.class_badge, service.capacity), Tone.BRAND)
                        if (service.newCustomersOnly) Tag(stringResource(R.string.first_visit_badge), Tone.BRAND)
                        if (service.badge.isNotBlank()) Tag(service.badge, Tone.OK, modifier = Modifier.testTag("service_badge_${service.id}"))
                        if (service.requiresServiceName.isNotBlank()) Tag(stringResource(R.string.service_needs_previous, service.requiresServiceName), Tone.WARN)
                        if (service.priceNote.isNotBlank()) Tag(service.priceNote)
                        if (service.onlyTag.isNotBlank()) Tag(stringResource(R.string.service_only_tag, service.onlyTag), Tone.WARN)
                        if (service.minSeats > 1) Tag(stringResource(R.string.service_min_seats, service.minSeats), Tone.PLAIN)
                        if (service.featured) Tag(stringResource(R.string.service_featured), Tone.BRAND, modifier = Modifier.testTag("service_featured_${service.id}"))
                        if (service.popular) Tag(stringResource(R.string.service_popular), Tone.OK, modifier = Modifier.testTag("service_popular_${service.id}"))
                        if (service.isNew) Tag(stringResource(R.string.service_new_badge), Tone.BRAND, modifier = Modifier.testTag("service_new_${service.id}"))
                        if (service.wasPriceMinor > service.priceMinor) Tag(stringResource(R.string.service_offer), Tone.OK, modifier = Modifier.testTag("service_offer_${service.id}"))
                        if (service.onlineMeeting) Tag(stringResource(R.string.service_video), Tone.BRAND, modifier = Modifier.testTag("service_video_${service.id}"))
                        if (service.atHome) Tag(stringResource(R.string.service_at_home), Tone.BRAND, modifier = Modifier.testTag("service_home_${service.id}"))
                        if (service.returningOnly) Tag(stringResource(R.string.service_returning))
                        if (service.requiresApproval) Tag(stringResource(R.string.service_needs_approval))
                        val from = service.startsFrom
                        val until = service.startsUntil
                        when {
                            from != null && until != null -> Tag(stringResource(R.string.service_starts_between, from.toString().take(5), until.toString().take(5)), modifier = Modifier.testTag("service_window_${service.id}"))
                            from != null -> Tag(stringResource(R.string.service_starts_from, from.toString().take(5)), modifier = Modifier.testTag("service_window_${service.id}"))
                            until != null -> Tag(stringResource(R.string.service_starts_until, until.toString().take(5)), modifier = Modifier.testTag("service_window_${service.id}"))
                        }
                        if (service.depositFirstVisitOnly && service.depositMinor > 0) Tag(stringResource(R.string.service_deposit_first_only), Tone.OK, modifier = Modifier.testTag("service_first_deposit_${service.id}"))
                    }
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val price = Money.format(service.priceMinor, currency)
                    if (service.wasPriceMinor > service.priceMinor) {
                        Text(
                            Money.format(service.wasPriceMinor, currency),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textDecoration = TextDecoration.LineThrough,
                            modifier = Modifier.testTag("service_was_${service.id}"),
                        )
                    }
                    Text(
                        when {
                            service.priceHidden -> stringResource(R.string.price_hidden)
                            service.priceFrom -> stringResource(R.string.price_from, price)
                            else -> price
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.testTag("service_price_${service.id}"),
                    )
                    // The whole card books; a small round arrow says so without a button on every row.
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer, shape = CircleShape) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.book_short), modifier = Modifier.padding(4.dp).size(20.dp))
                    }
                }
            }
        }
    }
}

/** Who, which day and time, and the customer's details; then the booking. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookScreen(deps: AppDeps, slug: String, serviceId: Int, replace: (Route) -> Unit, go: (Route) -> Unit, back: () -> Unit = {}) {
    val page = rememberLoad(slug) { deps.booker.business(slug) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    Loading(page) { business -> BrandTheme(business.brandColor) {
        val service = business.services.firstOrNull { it.id == serviceId } ?: return@BrandTheme
        // Asked for without a time: the business writes back with it.
        if (service.requestOnly) {
            RequestTimeForm(deps, business, service, back)
            return@BrandTheme
        }
        val zone = business.timezone
        val today = LocalDate.now(deps.clock.withZone(zone))
        // The version of the service, the zone of a visit at home, the consent and weekly repeats.
        var variant by remember(service.id) { mutableStateOf<Int?>(null) }
        var zonePick by remember { mutableStateOf<com.fodorico.turnos.domain.ZoneItem?>(null) }
        var consented by remember(service.id) { mutableStateOf(false) }
        var repeatWeeks by remember(service.id) { mutableIntStateOf(0) }
        // The professional chosen last time here starts chosen.
        var resourceId by remember {
            mutableStateOf(deps.rememberedResource(slug)?.takeIf { id -> !business.hideResourceChoice && service.resources.any { it.id == id } })
        }
        var date by remember { mutableStateOf(today) }
        var partFilter by remember { mutableStateOf<Int?>(null) }
        var pickFirst by remember { mutableStateOf(false) }
        var switching by remember { mutableStateOf(false) }
        var nameFocused by remember { mutableStateOf(false) }
        var nameLeft by remember { mutableStateOf(false) }
        var leaving by remember { mutableStateOf(false) }
        var slot by remember { mutableStateOf<Slot?>(null) }
        val saved = remember { deps.savedCustomer() }
        var name by remember { mutableStateOf(saved?.fullName.orEmpty()) }
        var phone by remember { mutableStateOf(saved?.phone.orEmpty()) }
        var email by remember { mutableStateOf(saved?.email.orEmpty()) }
        var rememberMe by remember { mutableStateOf(saved != null) }
        var note by remember { mutableStateOf("") }
        val answers = remember(service.id) { mutableStateListOf(*Array(service.questions.size) { "" }) }
        var sending by remember { mutableStateOf(false) }
        var showCodes by remember { mutableStateOf(false) }
        var coupon by remember { mutableStateOf("") }
        var giftCard by remember { mutableStateOf("") }
        var usePackage by remember { mutableStateOf(false) }
        var quote by remember { mutableStateOf<Quote?>(null) }
        var seats by remember { mutableIntStateOf(1) }
        var promos by remember { mutableStateOf(false) }
        var policyAccepted by remember { mutableStateOf(false) }
        var address by remember { mutableStateOf("") }
        var attendee by remember { mutableStateOf("") }
        var accessCode by remember { mutableStateOf("") }
        var insurance by remember { mutableStateOf("") }
        var document by remember { mutableStateOf("") }
        var emergency by remember { mutableStateOf("") }
        var accessNeed by remember { mutableStateOf("") }
        var wantsInvoice by remember { mutableStateOf(false) }
        var taxId by remember { mutableStateOf("") }
        var payAll by remember { mutableStateOf(false) }
        // What's optional waits folded, so booking needs only a name and a phone.
        var moreData by remember { mutableStateOf(saved?.email?.isNotBlank() == true) }
        var otherDate by remember { mutableStateOf(false) }
        val formScroll = rememberScrollState()
        var detailsY by remember { mutableIntStateOf(0) }
        // The customer's own bookings here from this phone, to say when they already have one that day.
        val mine = rememberLoad("mine_$slug") {
            val now = deps.clock.instant()
            deps.myBookings().take(10).mapNotNull { token -> runCatching { deps.booker.myBooking(token) }.getOrNull() }
                .filter { it.businessSlug == slug && it.status.active && it.startsAt.isAfter(now) }
        }
        val isClass = service.capacity > 1
        // Extras the customer adds: more price, and with minutes, longer free times.
        val chosen = remember(service.id) { mutableStateListOf<Int>() }
        val extraIds = chosen.toList()
        val slots = rememberLoad(resourceId, date, seats, extraIds, variant) { deps.booker.availabilityFor(slug, serviceId, date, resourceId, seats, extraIds, variant) }
        // How many times each day has, to mark the full ones; when the first day is full, it opens
        // on the first one with room, unless the customer already picked a day.
        val dayCount = minOf((service.maxDaysAhead ?: business.maxDaysAhead) + 1, 30)
        var dayChosen by remember { mutableStateOf(false) }
        val freeLoad = rememberLoad(resourceId, seats, extraIds) {
            runCatching { deps.booker.freeDays(slug, serviceId, today, dayCount, resourceId, seats, extraIds) }.getOrDefault(emptyMap())
        }
        val freeDays = (freeLoad.state as? Load.Ready)?.value.orEmpty()
        LaunchedEffect(freeDays) {
            if (!dayChosen && freeDays[date] == 0) {
                freeDays.entries.filter { it.value > 0 }.minByOrNull { it.key }?.let { date = it.key; slot = null }
            }
        }
        // With several people, extras or a price for the time, the total comes from the server.
        // Some professionals charge their own price.
        val ownPrices = service.resources.any { it.priceMinor != null }
        val needsQuote = seats > 1 || extraIds.isNotEmpty() || ((service.hasPriceRules || ownPrices) && slot != null) || payAll
        LaunchedEffect(seats, extraIds, slot?.startsAt, payAll, resourceId) {
            quote = if (needsQuote) {
                runCatching { deps.booker.quote(slug, serviceId, coupon, giftCard, seats, extraIds, slot?.startsAt, payAll, resourceId) }.getOrNull()
            } else {
                null
            }
        }
        val answered = service.questions.indices.all { (!service.questions[it].mustAnswer || answers[it].isNotBlank()) && service.questions[it].accepts(answers[it]) }
        // What's left to pay online now, with the codes applied.
        val toPay = when {
            usePackage -> 0L
            quote != null -> quote!!.toPayMinor
            else -> service.depositMinor * seats
        }
        val picked = slot
        val missing = when {
            picked == null -> R.string.pick_a_time
            name.isBlank() -> R.string.missing_name
            phone.count { it.isDigit() } < 6 -> R.string.missing_phone
            !answered -> R.string.missing_answers
            business.requireEmail && email.isBlank() -> R.string.missing_email
            service.atHome && address.isBlank() -> R.string.missing_address
            service.noteRequired && note.isBlank() -> R.string.missing_note
            business.needsCode && accessCode.isBlank() -> R.string.missing_code
            business.askDocument && document.isBlank() -> R.string.missing_document
            business.bookingPolicy.isNotBlank() && !policyAccepted -> R.string.missing_policy
            service.variants.isNotEmpty() && variant == null -> R.string.missing_variant
            service.atHome && business.zones.isNotEmpty() && zonePick == null -> R.string.missing_zone
            service.consentText.isNotBlank() && !consented -> R.string.missing_consent
            else -> null
        }
        // The booking in screens of its own: the service, who (when there is more than one to
        // pick), the day and time, and last the details and the confirmation.
        var stepIndex by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
        val stepList = listOfNotNull(
            BookStep.SERVICE,
            BookStep.PRO.takeIf { service.resources.size > 1 && !business.hideResourceChoice },
            BookStep.TIME,
            BookStep.CONFIRM,
        )
        val current = stepList[stepIndex.coerceIn(0, stepList.lastIndex)]
        val noSlots = (slots.state as? Load.Ready)?.value?.isEmpty() == true
        Column(Modifier.fillMaxSize()) {
        // A time picked and a name typed: leaving with Back asks first.
        androidx.activity.compose.BackHandler(enabled = slot != null && name.isNotBlank() && !sending) { leaving = true }
        // Past the first screen, Back goes to the one before.
        androidx.activity.compose.BackHandler(enabled = stepIndex > 0 && !sending) { stepIndex -= 1 }
        if (leaving) {
            AlertDialog(
                onDismissRequest = { leaving = false },
                title = { Text(stringResource(R.string.leave_title)) },
                text = { Text(stringResource(R.string.leave_text)) },
                confirmButton = { TextButton(onClick = { leaving = false; back() }, modifier = Modifier.testTag("leave_yes")) { Text(stringResource(R.string.leave_yes)) } },
                dismissButton = { TextButton(onClick = { leaving = false }) { Text(stringResource(R.string.leave_no)) } },
            )
        }
        // Each screen opens at its top.
        LaunchedEffect(stepIndex) { formScroll.scrollTo(0) }
        Column(Modifier.weight(1f).verticalScroll(formScroll).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Where the booking stands: one screen each, as the known booking apps do.
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().testTag("book_steps")) {
                stepList.forEachIndexed { i, s ->
                    val color = when { i < stepIndex -> MaterialTheme.colorScheme.primary; i == stepIndex -> MaterialTheme.colorScheme.secondary; else -> MaterialTheme.colorScheme.outlineVariant }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.fillMaxWidth().height(3.dp).background(color, RoundedCornerShape(2.dp)))
                        Text(stringResource(s.label), style = MaterialTheme.typography.labelSmall, color = if (i <= stepIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
            Text(stringResource(current.title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.testTag("book_step_${current.name.lowercase()}"))
            if (current == BookStep.SERVICE) {
            // What is being booked stays together on top: name, length, price and deposit, the
            // cancel rule; changing or sharing the service are small links inside it.
            BorderCard(modifier = Modifier.fillMaxWidth().testTag("book_summary"), spacing = 4.dp) {
                Text(service.name, style = MaterialTheme.typography.titleLarge)
                Text(business.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    stringResource(R.string.minutes, service.durationMinutes) + " · " +
                        if (isClass) stringResource(R.string.per_person, Money.format(service.priceMinor, business.currency))
                        else priceText(service.priceMinor, service.depositMinor, business.currency, service.priceFrom),
                    fontWeight = FontWeight.SemiBold,
                )
                service.cancelUntilHours?.let {
                    Text(stringResource(R.string.service_cancel_rule, it), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("service_cancel_rule"))
                }
                val serviceLink = deps.serverUrl?.takeIf { !deps.demo }?.trimEnd('/')?.let { "$it/$slug/reservar/$serviceId" }
                val shareServiceText = "${service.name} · ${business.name}" + (serviceLink?.let { "\n$it" } ?: "")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val otherServices = business.services.filter { !it.unlisted && it.id != service.id }
                    if (otherServices.isNotEmpty()) {
                        Box {
                            TextButton(onClick = { switching = true }, modifier = Modifier.testTag("book_switch_service")) { Text(stringResource(R.string.switch_service)) }
                            androidx.compose.material3.DropdownMenu(expanded = switching, onDismissRequest = { switching = false }) {
                                otherServices.forEach { other ->
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text(other.name) },
                                        onClick = { switching = false; replace(Route.Book(slug, other.id)) },
                                        modifier = Modifier.testTag("book_switch_${other.id}"),
                                    )
                                }
                            }
                        }
                    }
                    TextButton(onClick = { deps.onShare(shareServiceText) }, modifier = Modifier.testTag("book_share_service")) { Text(stringResource(R.string.share_service)) }
                }
            }
            if (isClass) SeatsPicker(if (service.maxSeats > 0) minOf(service.capacity, service.maxSeats) else service.capacity, seats) { seats = it; slot = null }
            if (isClass && service.groupDiscountPercent > 0) {
                Text(stringResource(R.string.group_discount_note, service.groupDiscountPercent), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("book_group_discount"))
            }
            if (service.variants.isNotEmpty()) {
                Text(stringResource(R.string.variant_title), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("book_variants")) {
                    service.variants.forEachIndexed { index, item ->
                        val extra = listOfNotNull(
                            item.priceMinor.takeIf { it > 0 }?.let { "+" + Money.format(it, business.currency) },
                            item.minutes.takeIf { it > 0 }?.let { "+" + stringResource(R.string.minutes, it) },
                        ).joinToString(" · ")
                        FilterChip(
                            variant == index,
                            { variant = index; slot = null },
                            label = { Text(if (extra.isEmpty()) item.name else "${item.name} · $extra") },
                            modifier = Modifier.testTag("book_variant_$index"),
                        )
                    }
                }
            }
            if (variant != null || zonePick != null) {
                Text(
                    stringResource(R.string.price_with_options, Money.format(com.fodorico.turnos.domain.BookingPrice.of(service, variant, zonePick), business.currency),
                        com.fodorico.turnos.domain.BookingPrice.minutes(service, variant)),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("book_options_price"),
                )
            }
            if (service.extras.isNotEmpty()) {
                Text(stringResource(R.string.extras_title), style = MaterialTheme.typography.titleMedium)
                service.extras.forEach { extra ->
                    val price = Money.format(extra.priceMinor, business.currency)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            extra.id in chosen,
                            { on -> if (on) chosen += extra.id else chosen -= extra.id; slot = null },
                            modifier = Modifier.testTag("book_extra_${extra.id}"),
                        )
                        Text(
                            if (extra.minutes > 0) stringResource(R.string.extra_label_minutes, extra.name, price, extra.minutes)
                            else stringResource(R.string.extra_label, extra.name, price),
                        )
                    }
                }
            }
            if (service.hasPriceRules) Text(stringResource(R.string.price_by_time), style = MaterialTheme.typography.bodySmall)
            ServiceClubNotes(service)
            if (service.customerNote.isNotBlank()) {
                Text(
                    stringResource(R.string.before_you_come, service.customerNote),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("book_customer_note"),
                )
            }
            if (service.weekdays.isNotEmpty()) {
                Text(
                    stringResource(R.string.service_offered_on, service.weekdays.map { weekdayName(it) }.joinToString(", ")),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("book_weekdays"),
                )
            }
            }
            if (current == BookStep.PRO) {
            if (service.resources.size > 1 && !business.hideResourceChoice) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = resourceId == null, onClick = { resourceId = null; slot = null; deps.onResourceChosen(slug, null) }, label = { Text(stringResource(R.string.anyone)) })
                    service.resources.forEach { resource ->
                        FilterChip(
                            selected = resourceId == resource.id,
                            onClick = { resourceId = resource.id; slot = null; deps.onResourceChosen(slug, resource.id) },
                            label = { Text((resource.priceMinor?.let { "${resource.name} · ${Money.format(it, business.currency)}" } ?: resource.name) + resource.stars(appLocale())) },
                            modifier = Modifier.testTag("book_resource_${resource.id}"),
                        )
                    }
                }
                service.resources.firstOrNull { it.id == resourceId }?.bio?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("book_resource_bio"))
                }
                service.resources.firstOrNull { it.id == resourceId }?.specialties?.takeIf { it.isNotEmpty() }?.let {
                    Text(it.joinToString(" · "), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("book_resource_specialties"))
                }
                service.resources.firstOrNull { it.id == resourceId }?.instagram?.takeIf { it.matches(Regex("[A-Za-z0-9._]{1,30}")) }?.let {
                    Text("@$it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("book_resource_instagram"))
                }
            }
            }
            if (current == BookStep.TIME) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The screen's title already asks for the day and time.
                Spacer(Modifier.weight(1f))
                // The first day with a free time, from the one shown.
                val firstFree = freeDays.entries.filter { it.key >= date && it.value > 0 }.minByOrNull { it.key }?.key
                if (firstFree != null && firstFree != date) {
                    TextButton(onClick = { date = firstFree; slot = null; dayChosen = true }, modifier = Modifier.testTag("book_first_free")) {
                        Text(stringResource(R.string.first_free))
                    }
                }
                // The soonest time at all, day and time chosen in one tap.
                val soonestDay = freeDays.entries.filter { it.value > 0 }.minByOrNull { it.key }?.key
                if (soonestDay != null) {
                    TextButton(onClick = { date = soonestDay; slot = null; dayChosen = true; pickFirst = true }, modifier = Modifier.testTag("book_asap")) {
                        Text(stringResource(R.string.book_asap))
                    }
                }
            }
            DayChips(today, dayCount, date, full = freeDays.filterValues { it == 0 }.keys, few = freeDays.filterValues { it in 1..3 }.keys) { date = it; slot = null; dayChosen = true }
            // Further than the chips: any day up to the last one that can be booked.
            val lastDay = today.plusDays((service.maxDaysAhead ?: business.maxDaysAhead).toLong())
            if (lastDay >= today.plusDays(30)) {
                TextButton(onClick = { otherDate = true }, modifier = Modifier.testTag("book_other_date")) {
                    Text(if (date >= today.plusDays(dayCount.toLong())) stringResource(R.string.book_other_date_chosen, day(date)) else stringResource(R.string.book_other_date))
                }
            }
            if (otherDate) {
                val utcToday = today.toEpochDay() * 86_400_000L
                val utcLast = lastDay.toEpochDay() * 86_400_000L
                val pickerState = androidx.compose.material3.rememberDatePickerState(
                    initialSelectedDateMillis = date.toEpochDay() * 86_400_000L,
                    selectableDates = object : androidx.compose.material3.SelectableDates {
                        override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis in utcToday..utcLast
                    },
                )
                androidx.compose.material3.DatePickerDialog(
                    onDismissRequest = { otherDate = false },
                    confirmButton = {
                        TextButton(onClick = {
                            pickerState.selectedDateMillis?.let { date = LocalDate.ofEpochDay(it / 86_400_000L); slot = null; dayChosen = true }
                            otherDate = false
                        }, modifier = Modifier.testTag("book_other_date_ok")) { Text(stringResource(R.string.ok)) }
                    },
                    dismissButton = { TextButton(onClick = { otherDate = false }) { Text(stringResource(R.string.cancel)) } },
                ) { androidx.compose.material3.DatePicker(state = pickerState) }
            }
            Loading(slots) { all ->
                // Morning, afternoon or night only, when the day has more than one.
                val partOf = { s: Slot -> s.startsAt.atZone(zone).hour.let { if (it < 12) 0 else if (it < 19) 1 else 2 } }
                val present = all.map(partOf).distinct().sorted()
                if (present.size > 1) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(partFilter == null, { partFilter = null }, label = { Text(stringResource(R.string.part_all_day)) }, modifier = Modifier.testTag("book_part_all"))
                        val names = listOf(R.string.part_morning, R.string.part_afternoon, R.string.part_night)
                        present.forEach { part ->
                            FilterChip(partFilter == part, { partFilter = part }, label = { Text(stringResource(names[part])) }, modifier = Modifier.testTag("book_part_$part"))
                        }
                    }
                }
                val shown = if (partFilter != null && partFilter in present) all.filter { partOf(it) == partFilter } else all
                SlotChips(shown, zone, slot?.startsAt, business.currency.takeIf { service.hasPriceRules || ownPrices }, now = deps.clock.instant()) { picked -> slot = picked }
            }
            LaunchedEffect(slots.state, pickFirst) {
                val ready = (slots.state as? Load.Ready)?.value ?: return@LaunchedEffect
                if (pickFirst && ready.isNotEmpty()) {
                    slot = ready.first()
                    pickFirst = false
                }
            }
            // The chosen professional has no room that day: say how many times anyone else has.
            if (noSlots && resourceId != null) {
                val others = rememberLoad(date, seats, extraIds, "others") {
                    runCatching { deps.booker.availability(slug, serviceId, date, null, seats, extraIds) }.getOrDefault(emptyList())
                }
                val count = (others.state as? Load.Ready)?.value?.size ?: 0
                val chosenName = service.resources.firstOrNull { it.id == resourceId }?.name.orEmpty()
                if (count > 0) {
                    OutlinedButton(onClick = { resourceId = null; slot = null }, modifier = Modifier.fillMaxWidth().testTag("book_others_free")) {
                        Text(if (count == 1) stringResource(R.string.book_others_free_one, chosenName) else stringResource(R.string.book_others_free, chosenName, count))
                    }
                }
            }
            if (noSlots) Text(stringResource(R.string.waitlist_join_hint), style = MaterialTheme.typography.bodySmall)
            }
            if (current == BookStep.CONFIRM) {
            Text(
                stringResource(R.string.your_details),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.onGloballyPositioned { detailsY = it.positionInParent().y.toInt() },
            )
            OutlinedTextField(
                name,
                { name = it },
                label = { Text(stringResource(R.string.full_name)) },
                singleLine = true,
                // One word only, once they move on: the business finds people by their full name.
                supportingText = if (nameLeft && com.fodorico.turnos.domain.BookingHelp.lacksSurname(name)) {
                    { Text(stringResource(R.string.surname_hint), modifier = Modifier.testTag("book_surname_hint")) }
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth().testTag("book_name").onFocusChanged { state ->
                    if (nameFocused && !state.isFocused) nameLeft = true
                    nameFocused = state.isFocused
                },
            )
            OutlinedTextField(
                phone,
                { phone = it },
                label = { Text(stringResource(R.string.phone)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth().testTag("book_phone"),
            )
            // The saved details are the customer's own: booking for someone else starts empty.
            if (saved != null && name == saved.fullName) {
                TextButton(onClick = { name = ""; phone = ""; email = ""; rememberMe = false }, modifier = Modifier.testTag("book_for_other")) {
                    Text(stringResource(R.string.book_for_other))
                }
            }
            TextButton(onClick = { moreData = !moreData }, modifier = Modifier.testTag("book_more_data")) {
                Text(stringResource(if (moreData) R.string.book_less_data else R.string.book_more_data))
            }
            if (business.requireEmail || moreData) {
                OutlinedTextField(
                    email,
                    { email = it },
                    label = { Text(stringResource(if (business.requireEmail) R.string.email_required else R.string.email_optional)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth().testTag("book_email"),
                )
                // A typo in a usual domain, like gmial.com, fixed with one tap.
                com.fodorico.turnos.domain.BookingHelp.emailSuggestion(email)?.let { meant ->
                    TextButton(onClick = { email = meant }, modifier = Modifier.testTag("book_email_fix")) { Text(stringResource(R.string.email_did_you_mean, meant)) }
                }
            }
            if (service.atHome) {
                OutlinedTextField(
                    address,
                    { address = it.take(300) },
                    label = { Text(stringResource(R.string.home_address)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("book_address"),
                )
                if (business.zones.isNotEmpty()) {
                    Text(stringResource(R.string.zone_pick), style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("book_zones")) {
                        business.zones.forEach { item ->
                            FilterChip(
                                zonePick == item,
                                { zonePick = item },
                                label = { Text(if (item.surchargeMinor > 0) "${item.name} · +${Money.format(item.surchargeMinor, business.currency)}" else item.name) },
                                modifier = Modifier.testTag("book_zone_${item.name}"),
                            )
                        }
                    }
                }
            }
            if (service.onlineMeeting) {
                Text(stringResource(R.string.service_video_note), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("book_video_note"))
            }
            if (business.needsCode) {
                OutlinedTextField(
                    accessCode,
                    { accessCode = it.take(30) },
                    label = { Text(stringResource(R.string.booking_code)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("book_code"),
                )
            }
            if (business.askDocument) {
                OutlinedTextField(
                    document,
                    { value -> document = value.filter { it.isLetterOrDigit() || it in ". -" }.take(20) },
                    label = { Text(stringResource(R.string.document_field)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("book_document"),
                )
            }
            if (business.askEmergency && moreData) {
                OutlinedTextField(
                    emergency,
                    { emergency = it.take(160) },
                    label = { Text(stringResource(R.string.emergency_field)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("book_emergency"),
                )
            }
            if (business.askInvoice && moreData) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(wantsInvoice, { wantsInvoice = it }, modifier = Modifier.testTag("book_wants_invoice"))
                    Text(stringResource(R.string.wants_invoice))
                }
                if (wantsInvoice) {
                    OutlinedTextField(
                        taxId,
                        { value -> taxId = value.filter { it.isDigit() || it == '-' }.take(20) },
                        label = { Text(stringResource(R.string.invoice_tax_id)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("book_tax_id"),
                    )
                }
            }
            if (business.askInsurance && moreData) {
                OutlinedTextField(
                    insurance,
                    { insurance = it.take(120) },
                    label = { Text(stringResource(R.string.insurance_optional)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("book_insurance"),
                )
            }
            if (service.asksAttendee && moreData) {
                OutlinedTextField(
                    attendee,
                    { attendee = it.take(120) },
                    label = { Text(stringResource(R.string.attendee_optional)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("book_attendee"),
                )
            }
            if (service.noteRequired || moreData) OutlinedTextField(
                note,
                { note = it },
                label = {
                    Text(
                        when {
                            service.noteHint.isNotBlank() -> service.noteHint
                            service.noteRequired -> stringResource(R.string.note_required_label)
                            else -> stringResource(R.string.note_optional)
                        },
                    )
                },
                modifier = Modifier.fillMaxWidth().testTag("book_note"),
            )
            OutlinedTextField(
                accessNeed,
                { accessNeed = it.take(200) },
                label = { Text(stringResource(R.string.access_need_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("book_access_need"),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                val rememberLabel = stringResource(R.string.remember_me)
                Switch(rememberMe, { rememberMe = it }, modifier = Modifier.testTag("book_remember").semantics { contentDescription = rememberLabel })
                Text(rememberLabel, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 8.dp))
            }
            if (moreData) Row(verticalAlignment = Alignment.CenterVertically) {
                val promosLabel = stringResource(R.string.book_promos, business.name)
                Switch(promos, { promos = it }, modifier = Modifier.testTag("book_promos").semantics { contentDescription = promosLabel })
                Text(stringResource(R.string.book_promos, business.name), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 8.dp))
            }
            if (business.bookingPolicy.isNotBlank()) {
                Text(stringResource(R.string.policy_title, business.name), style = MaterialTheme.typography.titleSmall)
                Text(business.bookingPolicy, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("book_policy_text"))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val policyLabel = stringResource(R.string.policy_accept)
                    Switch(policyAccepted, { policyAccepted = it }, modifier = Modifier.testTag("book_policy").semantics { contentDescription = policyLabel })
                    Text(policyLabel, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 8.dp))
                }
            }
            if (service.consentText.isNotBlank()) {
                Text(stringResource(R.string.consent_title), style = MaterialTheme.typography.titleSmall)
                Text(service.consentText, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("book_consent_text"))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val consentLabel = stringResource(R.string.consent_accept)
                    Switch(consented, { consented = it }, modifier = Modifier.testTag("book_consent").semantics { contentDescription = consentLabel })
                    Text(consentLabel, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 8.dp))
                }
            }
            if (service.weeklyRepeatMax > 0 && service.depositMinor == 0L && !isClass) {
                Text(stringResource(R.string.weekly_repeat_title), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("book_repeat")) {
                    (0..minOf(service.weeklyRepeatMax, 12)).forEach { weeks ->
                        FilterChip(
                            repeatWeeks == weeks,
                            { repeatWeeks = weeks },
                            label = { Text(if (weeks == 0) stringResource(R.string.weekly_repeat_none) else stringResource(R.string.weekly_repeat_weeks, weeks)) },
                            modifier = Modifier.testTag("book_repeat_$weeks"),
                        )
                    }
                }
            }
            if (business.allowFullPayment) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val payLabel = stringResource(R.string.pay_in_full)
                    Switch(payAll, { payAll = it }, modifier = Modifier.testTag("book_pay_in_full").semantics { contentDescription = payLabel })
                    Text(
                        if (business.fullPaymentDiscountPercent > 0) stringResource(R.string.pay_in_full_off, business.fullPaymentDiscountPercent)
                        else stringResource(R.string.pay_in_full),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
            service.questions.forEachIndexed { index, question ->
                QuestionInput(question, answers[index], index) { answers[index] = it }
            }
            TextButton(onClick = { showCodes = !showCodes }, modifier = Modifier.testTag("book_codes")) { Text(stringResource(R.string.codes_title)) }
            if (showCodes) {
                OutlinedTextField(
                    coupon,
                    { coupon = it; quote = null },
                    label = { Text(stringResource(R.string.codes_coupon)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("book_coupon"),
                )
                OutlinedTextField(
                    giftCard,
                    { giftCard = it; quote = null },
                    label = { Text(stringResource(R.string.codes_gift_card)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("book_gift_card"),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val packageLabel = stringResource(R.string.codes_use_package)
                    Switch(usePackage, { usePackage = it }, modifier = Modifier.testTag("book_use_package").semantics { contentDescription = packageLabel })
                    Text(stringResource(R.string.codes_use_package), modifier = Modifier.padding(start = 8.dp))
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            try {
                                quote = deps.booker.quote(slug, serviceId, coupon, giftCard, seats, extraIds, slot?.startsAt, payAll, resourceId)
                            } catch (e: Exception) {
                                quote = null
                                snackbar.showSnackbar(errorMessage(context, e))
                            }
                        }
                    },
                    enabled = coupon.isNotBlank() || giftCard.isNotBlank(),
                    modifier = Modifier.testTag("book_apply"),
                ) { Text(stringResource(R.string.codes_apply)) }
                quote?.let { q ->
                    val cur = business.currency
                    val parts = buildList {
                        add(stringResource(R.string.quote_price, Money.format(q.priceMinor, cur)))
                        if (q.discountMinor > 0) add(stringResource(R.string.quote_discount, Money.format(q.discountMinor, cur)))
                        if (q.depositMinor > 0) add(stringResource(R.string.quote_deposit, Money.format(q.depositMinor, cur)))
                        if (q.giftCardMinor > 0) add(stringResource(R.string.quote_gift_card, Money.format(q.giftCardMinor, cur)))
                        add(if (q.toPayMinor > 0) stringResource(R.string.quote_to_pay, Money.format(q.toPayMinor, cur)) else stringResource(R.string.quote_nothing))
                    }
                    Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("book_quote"))
                }
            }
            // What the booking will be, read once more before confirming.
            picked?.let { chosen ->
                val who = (resourceId ?: chosen.resourceIds.singleOrNull())?.let { id -> service.resources.firstOrNull { it.id == id }?.name }
                BorderCard(modifier = Modifier.fillMaxWidth().testTag("book_recap")) {
                    Text(stringResource(R.string.book_recap_title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(service.name + (if (seats > 1) " · " + stringResource(R.string.seats_count, seats) else "") + (who?.let { " · " + stringResource(R.string.book_recap_with, it) } ?: ""))
                    Text("${day(date).replaceFirstChar { it.uppercase() }} · " + stringResource(R.string.time_range, time(chosen.startsAt, zone), time(chosen.endsAt, zone)))
                    val price = quote?.priceMinor ?: service.priceMinor * seats
                    Text(Money.format(price, business.currency) + if (toPay > 0) " · " + stringResource(R.string.quote_pay_now, Money.format(toPay, business.currency)) else "")
                    val rest = (quote?.let { it.priceMinor - it.discountMinor - it.giftCardMinor } ?: (service.priceMinor * seats)) - toPay
                    if (toPay > 0 && rest > 0 && !service.priceFrom) {
                        Text(stringResource(R.string.recap_rest, Money.format(rest, business.currency)), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("book_recap_rest"))
                    }
                    val until = chosen.startsAt.minusSeconds((service.cancelUntilHours ?: business.cancelUntilHours) * 3600L)
                    Text(
                        if (until.isAfter(deps.clock.instant())) stringResource(R.string.recap_cancel_until, day(until.atZone(zone).toLocalDate()), time(until, zone))
                        else stringResource(R.string.recap_cancel_closed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("book_recap_cancel"),
                    )
                    if (name.isNotBlank()) Text(listOf(name.trim(), phone.trim()).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                }
            }
            (mine.state as? Load.Ready)?.value?.firstOrNull { it.startsAt.atZone(zone).toLocalDate() == date }?.let { other ->
                Text(
                    stringResource(R.string.book_same_day, other.serviceName, time(other.startsAt, zone)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.testTag("book_same_day"),
                )
            }
            if (business.requiresApproval) {
                Text(stringResource(R.string.approval_note), style = MaterialTheme.typography.bodySmall)
            } else if (service.depositMinor > 0) {
                Text(stringResource(R.string.deposit_explained), style = MaterialTheme.typography.bodySmall)
            }
            if (noSlots) {
                val joinedText = stringResource(R.string.waitlist_joined, service.name, date.toString())
                var waitPart by remember { mutableIntStateOf(0) }
                WaitHoursChips(waitPart) { waitPart = it }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            try {
                                deps.booker.joinWaitlist(
                                    slug, serviceId, date, CustomerInput(name.trim(), phone.trim(), email.trim().ifBlank { null }),
                                    resourceId, WAIT_PARTS[waitPart].first, WAIT_PARTS[waitPart].second,
                                )
                                snackbar.showSnackbar(joinedText)
                            } catch (e: Exception) {
                                snackbar.showSnackbar(errorMessage(context, e))
                            }
                        }
                    },
                    enabled = name.isNotBlank() && phone.count { it.isDigit() } >= 6,
                    modifier = Modifier.fillMaxWidth().testTag("waitlist_join"),
                ) { Text(stringResource(R.string.waitlist_join)) }
            }
            }
        }
        // The bar at the bottom, always in view: the time chosen, what's missing, and the button.
        // (Its own scroll lets a test scroll to the button as it does in the form.)
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shadowElevation = 12.dp, modifier = Modifier.fillMaxWidth()) {
          Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.DateRange, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(
                    picked?.let { "${shortDay(date).replaceFirstChar { c -> c.uppercase() }} · " + stringResource(R.string.time_range, time(it.startsAt, zone), time(it.endsAt, zone)) } ?: stringResource(R.string.pick_a_time),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f).testTag("book_bar_time"),
                )
                if (missing != null && picked != null) {
                    Text(stringResource(missing), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.testTag("book_bar_missing"))
                }
            }
            // The running total, in view on every screen as in the known booking apps.
            quote?.takeIf { needsQuote && coupon.isBlank() && giftCard.isBlank() }?.let { q ->
                val parts = buildList {
                    add(stringResource(R.string.quote_total, Money.format(q.priceMinor, business.currency)) + if (q.ruleName.isNotBlank()) " " + stringResource(R.string.quote_rule, q.ruleName) else "")
                    if (q.extraMinutes > 0) add(stringResource(R.string.minutes, service.durationMinutes + q.extraMinutes))
                    if (q.depositMinor > 0) {
                        add(stringResource(if (payAll) R.string.quote_pay_now else R.string.quote_deposit, Money.format(q.depositMinor, business.currency)))
                    }
                }
                Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("book_total"))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (stepIndex > 0) {
                // A round arrow, so the main button keeps the room for its words.
                val backLabel = stringResource(R.string.book_step_back)
                OutlinedIconButton(onClick = { stepIndex -= 1 }, modifier = Modifier.size(48.dp).testTag("book_back").semantics { contentDescription = backLabel }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                }
            }
            if (current != BookStep.CONFIRM) {
                Button(
                    onClick = { stepIndex += 1 },
                    // The day and time can go on without a time only when the day is full: the last
                    // screen then offers the waiting list.
                    enabled = when (current) {
                        BookStep.SERVICE -> service.variants.isEmpty() || variant != null
                        BookStep.TIME -> picked != null || noSlots
                        else -> true
                    },
                    modifier = Modifier.weight(1f).testTag("book_next"),
                ) { Text(stringResource(R.string.book_continue)) }
            } else {
            Button(
                onClick = {
                    if (picked == null) return@Button
                    sending = true
                    scope.launch {
                        try {
                            val created = deps.booker.book(
                                slug,
                                serviceId,
                                resourceId,
                                picked.startsAt,
                                CustomerInput(name.trim(), phone.trim(), email.trim().ifBlank { null }, acceptsMarketing = promos.takeIf { it }),
                                note.trim(),
                                answers.map { it.trim() },
                                BookingCodes(coupon, giftCard, usePackage, acceptPolicy = policyAccepted, address = address, attendeeName = attendee, accessCode = accessCode, insurance = insurance, document = document,
                                    invoiceTaxId = if (wantsInvoice && taxId.count { it.isDigit() } >= 8) taxId else "", emergencyContact = emergency,
                                    variant = variant, zone = zonePick?.name.orEmpty(), acceptConsent = consented, repeatWeeks = repeatWeeks, accessNeed = accessNeed, linkCode = PendingLinks.codeFor(slug, serviceId)),
                                seats,
                                extraIds,
                                payAll && !usePackage,
                            )
                            deps.rememberBooking(created.token)
                            deps.onSaveCustomer(if (rememberMe) CustomerInput(name.trim(), phone.trim(), email.trim().ifBlank { null }) else null)
                            replace(Route.MyBooking(created.token))
                            created.booking.checkoutUrl?.let { url -> openCheckout(deps, url, go) }
                        } catch (e: Exception) {
                            snackbar.showSnackbar(errorMessage(context, e))
                            val code = (e as? TurnosException)?.code
                            if (code == "slot_taken" || code == "slot_unavailable") {
                                slot = null
                                slots.reload()
                            }
                        } finally {
                            sending = false
                        }
                    }
                },
                enabled = picked != null && name.isNotBlank() && phone.count { it.isDigit() } >= 6 && answered && !sending &&
                    (business.bookingPolicy.isBlank() || policyAccepted) &&
                    (!business.requireEmail || email.isNotBlank()) && (!service.atHome || address.isNotBlank()) &&
                    (!service.noteRequired || note.isNotBlank()) && (!business.needsCode || accessCode.isNotBlank()) &&
                    (!business.askDocument || document.isNotBlank()) &&
                    (service.variants.isEmpty() || variant != null) && (!service.atHome || business.zones.isEmpty() || zonePick != null) &&
                    (service.consentText.isBlank() || consented),
                modifier = Modifier.weight(1f).testTag("book_submit"),
            ) {
                Text(
                    if (toPay > 0 && !business.requiresApproval) {
                        stringResource(R.string.book_with_deposit, Money.format(toPay, business.currency))
                    } else {
                        stringResource(R.string.book_button, picked?.let { time(it.startsAt, zone) }.orEmpty())
                    },
                )
            }
            }
            }
          }
        }
        }
    } }
}

/** The booking's screens, each with its short label above and its title. */
private enum class BookStep(val label: Int, val title: Int) {
    SERVICE(R.string.step_service, R.string.step_service_title),
    PRO(R.string.step_pro, R.string.step_pro_title),
    TIME(R.string.step_datetime, R.string.step_datetime_title),
    CONFIRM(R.string.step_confirm, R.string.step_confirm_title),
}

/** When a first free time is, short: "Hoy 15:30", "Mañana 9:00", "jue 4 · 9:00". */
@Composable
private fun soonText(at: java.time.Instant, zone: ZoneId, clock: Clock): String {
    val day = at.atZone(zone).toLocalDate()
    val today = LocalDate.now(clock.withZone(zone))
    val hm = time(at, zone)
    return when (day) {
        today -> stringResource(R.string.soon_today, hm)
        today.plusDays(1) -> stringResource(R.string.soon_tomorrow, hm)
        else -> "${shortDay(day)} · $hm"
    }
}

/** How long until a booking, in words ("en 3 días", "mañana"), or null once it's past. */
@Composable
internal fun untilText(at: java.time.Instant, clock: Clock): String? {
    val minutes = java.time.Duration.between(clock.instant(), at).toMinutes()
    return when {
        minutes < 0 -> null
        minutes < 60 -> stringResource(R.string.in_minutes, minutes.toInt())
        minutes < 24 * 60 -> stringResource(R.string.in_hours, (minutes / 60).toInt())
        minutes < 48 * 60 -> stringResource(R.string.tomorrow_lower)
        else -> stringResource(R.string.in_days, (minutes / (24 * 60)).toInt())
    }
}

/** The simulated checkout is shown in the app; a real provider's page opens in the browser. */
private fun openCheckout(deps: AppDeps, url: String, go: (Route) -> Unit) {
    val reference = Links.mockPaymentReference(url)
    if (reference != null && (deps.demo || "/pagar/" in url)) go(Route.Pay(reference)) else deps.onOpenUrl(url)
}

@Composable
fun MyBookingScreen(deps: AppDeps, token: String, go: (Route) -> Unit) {
    val loaded = rememberLoad(token) { deps.booker.myBooking(token) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var cancelling by remember { mutableStateOf(false) }
    var showReceipt by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    Loading(loaded) { booking ->
        LaunchedEffect(booking) { deps.onBookingSeen(token, booking) }
        val page = rememberLoad(booking.businessSlug) { deps.booker.business(booking.businessSlug) }
        val zone = booking.timezone ?: (page.state as? Load.Ready)?.value?.timezone ?: ZoneId.systemDefault()
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(booking.businessName, style = MaterialTheme.typography.headlineSmall)
            // The ticket: its state and how long until it, the day and time big, and what it is.
            BorderCard(modifier = Modifier.fillMaxWidth(), padding = 18.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusBadge(booking.status, modifier = Modifier.testTag("booking_status"))
                    Spacer(Modifier.weight(1f))
                    if (booking.status.active) untilText(booking.startsAt, deps.clock)?.let { Tag(it, Tone.BRAND) }
                }
                Text(
                    dayAndTime(booking.startsAt, zone).replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Text(stringResource(R.string.booking_with, booking.serviceName, booking.resourceName), style = MaterialTheme.typography.titleMedium)
                if (booking.code.isNotBlank()) {
                    Text(stringResource(R.string.booking_code_line, booking.code), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("booking_short_code"))
                }
            }
            val address = (page.state as? Load.Ready)?.value?.profile?.address.orEmpty()
            val coming = booking.status in setOf(BookingStatus.CONFIRMED, BookingStatus.PENDING_DEPOSIT, BookingStatus.PENDING_APPROVAL)
            if (coming) {
                Contact.mapsUrl(address)?.let { url ->
                    Text(address, style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = { deps.onOpenUrl(url) }, modifier = Modifier.testTag("booking_directions")) { Text(stringResource(R.string.directions)) }
                }
            }
            Text(stringResource(R.string.booking_price, Money.format(booking.priceMinor, booking.currency)))
            if (booking.depositMinor > 0) {
                Text(
                    stringResource(
                        if (booking.depositPaid) R.string.booking_deposit_paid else R.string.booking_deposit_due,
                        Money.format(booking.depositMinor, booking.currency),
                    ),
                )
            }
            if (booking.extras.isNotEmpty()) {
                Text(stringResource(R.string.booking_extras, booking.extras.joinToString(", ") { it.name }), modifier = Modifier.testTag("my_booking_extras"))
            }
            if (booking.discountMinor > 0) Text(stringResource(R.string.booking_discount, Money.format(booking.discountMinor, booking.currency)))
            if (booking.giftCardMinor > 0) Text(stringResource(R.string.booking_gift_card, Money.format(booking.giftCardMinor, booking.currency)))
            if (booking.paidWithPackage) Text(stringResource(R.string.booking_package))
            if (booking.seats > 1) Text(stringResource(R.string.seats_many, booking.seats))
            if (booking.loyaltyVisits > 0) {
                Text(
                    if (booking.loyaltyStamps >= booking.loyaltyVisits) stringResource(R.string.loyalty_ready_customer) +
                        booking.loyaltyReward.takeIf { it.isNotBlank() }?.let { " $it." }.orEmpty()
                    else stringResource(R.string.loyalty_card, booking.loyaltyStamps, booking.loyaltyVisits),
                    modifier = Modifier.testTag("booking_loyalty"),
                )
            }
            if (booking.creditMinor > 0) Text(stringResource(R.string.booking_credit, Money.format(booking.creditMinor, booking.currency)))
            if (booking.transferInfo.isNotBlank()) {
                Text(stringResource(R.string.booking_transfer, booking.transferInfo), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("booking_transfer"))
            }
            MyBookingExtras(deps, token, booking) { loaded.reload() }
            val suggested = booking.suggestedServiceId
            if (suggested != null && booking.status.active) {
                OutlinedButton(
                    onClick = { go(Route.Book(booking.businessSlug, suggested)) },
                    modifier = Modifier.fillMaxWidth().testTag("booking_suggestion"),
                ) { Text(stringResource(R.string.booking_suggestion, booking.suggestedServiceName)) }
            }
            booking.proposedStartsAt?.let { proposed ->
                Card(modifier = Modifier.fillMaxWidth().testTag("booking_proposal")) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.booking_proposal, dayAndTime(proposed, zone)))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(true to R.string.proposal_accept, false to R.string.proposal_decline).forEach { (accept, label) ->
                                OutlinedButton(onClick = {
                                    scope.launch {
                                        try {
                                            deps.booker.answerProposal(token, accept)
                                            loaded.reload()
                                        } catch (e: Exception) {
                                            snackbar.showSnackbar(errorMessage(context, e))
                                        }
                                    }
                                }) { Text(stringResource(label)) }
                            }
                        }
                    }
                }
            }
            if (booking.referralCode.isNotBlank() && booking.referralPercent > 0) {
                Text(
                    stringResource(R.string.referral_invite, booking.referralCode, booking.referralPercent),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("booking_referral"),
                )
            }
            if (booking.status == BookingStatus.PENDING_APPROVAL) Text(stringResource(R.string.booking_waiting_approval))
            if (booking.status == BookingStatus.PENDING_DEPOSIT) {
                booking.holdExpiresAt?.let { until ->
                    // The minutes left to pay, counting down while the screen is open.
                    var now by remember { mutableStateOf(deps.clock.instant()) }
                    LaunchedEffect(until) {
                        while (now.isBefore(until)) {
                            kotlinx.coroutines.delay(30_000)
                            now = deps.clock.instant()
                        }
                    }
                    val left = com.fodorico.turnos.domain.BookingHelp.minutesLeft(until, now)
                    Text(
                        stringResource(R.string.booking_hold, time(until, zone)) + " " +
                            if (left == 1L) stringResource(R.string.booking_hold_one) else stringResource(R.string.booking_hold_left, left.toInt()),
                        modifier = Modifier.testTag("booking_hold"),
                    )
                }
                val checkout = booking.checkoutUrl
                Button(
                    onClick = {
                        if (checkout != null) {
                            openCheckout(deps, checkout, go)
                        } else {
                            scope.launch {
                                try {
                                    deps.booker.pay(token).checkoutUrl?.let { openCheckout(deps, it, go) }
                                } catch (e: Exception) {
                                    snackbar.showSnackbar(errorMessage(context, e))
                                    loaded.reload()
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("booking_pay"),
                ) { Text(stringResource(if (checkout != null) R.string.booking_pay else R.string.booking_pay_again)) }
            }
            if (booking.canPayRest) {
                Text(stringResource(R.string.booking_rest_due, Money.format(booking.restDueMinor, booking.currency)), modifier = Modifier.testTag("booking_rest_due"))
                OutlinedButton(
                    onClick = {
                        val open = booking.restCheckoutUrl
                        if (open != null) {
                            openCheckout(deps, open, go)
                        } else {
                            scope.launch {
                                try {
                                    deps.booker.payRest(token).restCheckoutUrl?.let { openCheckout(deps, it, go) }
                                } catch (e: Exception) {
                                    snackbar.showSnackbar(errorMessage(context, e))
                                    loaded.reload()
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("booking_pay_rest"),
                ) { Text(stringResource(R.string.booking_pay_rest)) }
            }
            if (booking.refundDue) Text(stringResource(R.string.booking_refund_due))
            if (booking.arriveEarlyMinutes > 0 && booking.status.active) {
                Text(stringResource(R.string.arrive_early, booking.arriveEarlyMinutes), modifier = Modifier.testTag("my_arrive_early"))
            }
            if (booking.customerNote.isNotBlank() && booking.status.active) {
                Text(stringResource(R.string.before_you_come, booking.customerNote), modifier = Modifier.testTag("my_customer_note"))
            }
            if (booking.customerPublicNote.isNotBlank() && booking.status.active) {
                Text(booking.customerPublicNote, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("my_public_note"))
            }
            MyBookingToolbox(booking)
            MyBookingGrowth(deps, token, booking, onDone = loaded.reload)
            PendingFormsNote(deps, booking)
            VisitPhotosNote(deps, token, booking)
            if (booking.delayMinutes > 0) {
                Text(stringResource(R.string.delay_today_note, booking.delayMinutes), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("my_delay"))
            }
            if (booking.status == BookingStatus.COMPLETED) {
                ReviewBlock(deps, token, booking.reviewRating, booking.askNps, onDone = loaded.reload)
                val google = booking.googleReviewUrl
                if ((booking.reviewRating ?: 0) >= 4 && google.startsWith("https://")) {
                    OutlinedButton(onClick = { deps.onOpenUrl(google) }, modifier = Modifier.testTag("google_review")) {
                        Text(stringResource(R.string.google_review))
                    }
                }
            }
            // From half an hour before until it ends, the customer tells the team they're there.
            val nowAt = deps.clock.instant()
            val canArrive = booking.status == BookingStatus.CONFIRMED &&
                !nowAt.isBefore(booking.startsAt.minus(java.time.Duration.ofMinutes(30))) && !nowAt.isAfter(booking.endsAt)
            if (booking.arrivedAt != null) {
                Text(stringResource(R.string.arrived_done), modifier = Modifier.testTag("arrived_done"))
            } else if (canArrive) {
                Button(
                    onClick = {
                        scope.launch {
                            try {
                                deps.booker.arrive(token)
                                loaded.reload()
                            } catch (e: Exception) {
                                snackbar.showSnackbar(errorMessage(context, e))
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("arrive"),
                ) { Text(stringResource(R.string.arrive)) }
            } else if (booking.attendanceConfirmedAt != null) {
                Text(stringResource(R.string.attend_confirmed), modifier = Modifier.testTag("attend_done"))
            } else if (booking.status == BookingStatus.CONFIRMED) {
                Button(
                    onClick = {
                        scope.launch {
                            try {
                                deps.booker.confirmAttendance(token)
                                loaded.reload()
                            } catch (e: Exception) {
                                snackbar.showSnackbar(errorMessage(context, e))
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("attend"),
                ) { Text(stringResource(R.string.attend_confirm)) }
            }
            if (booking.status.active && booking.startsAt.isAfter(deps.clock.instant())) {
                OutlinedButton(
                    onClick = { deps.onAddToCalendar("${booking.serviceName} · ${booking.businessName}", booking.startsAt, booking.endsAt, booking.businessName) },
                    modifier = Modifier.fillMaxWidth().testTag("booking_calendar"),
                ) { Text(stringResource(R.string.booking_add_calendar)) }
                TextButton(onClick = { go(Route.BusinessPage(booking.businessSlug)) }, modifier = Modifier.testTag("booking_book_another")) {
                    Text(stringResource(R.string.booking_book_another, booking.businessName))
                }
                // Telling the business on WhatsApp, with the booking's code.
                val page = rememberLoad("wa_${booking.businessSlug}") { runCatching { deps.booker.business(booking.businessSlug) }.getOrNull() }
                val whatsapp = (page.state as? Load.Ready)?.value?.profile?.whatsapp?.filter { it.isDigit() }.orEmpty()
                if (whatsapp.length >= 8) {
                    val tellText = stringResource(R.string.booking_tell_text, booking.serviceName, dayAndTime(booking.startsAt, zone)) +
                        if (booking.code.isNotBlank()) " " + stringResource(R.string.booking_tell_code, booking.code) else ""
                    TextButton(
                        onClick = { deps.onOpenUrl("https://wa.me/$whatsapp?text=" + java.net.URLEncoder.encode(tellText, "UTF-8").replace("+", "%20")) },
                        modifier = Modifier.testTag("booking_tell_business"),
                    ) { Text(stringResource(R.string.booking_tell_business)) }
                }
            }
            if (booking.code.isNotBlank()) {
                val copied = stringResource(R.string.booking_code_copied)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.booking_code_label, booking.code), modifier = Modifier.weight(1f).testTag("booking_code"))
                    TextButton(onClick = {
                        val clip = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clip.setPrimaryClip(android.content.ClipData.newPlainText("code", booking.code))
                        scope.launch { snackbar.showSnackbar(copied) }
                    }, modifier = Modifier.testTag("booking_code_copy")) { Text(stringResource(R.string.copy)) }
                }
            }
            // Done, cancelled or let go: the same service again, one tap away.
            if (booking.status in setOf(BookingStatus.COMPLETED, BookingStatus.CANCELLED, BookingStatus.EXPIRED, BookingStatus.NO_SHOW)) {
                Button(onClick = { go(Route.Book(booking.businessSlug, booking.serviceId)) }, modifier = Modifier.fillMaxWidth().testTag("booking_rebook")) {
                    Text(stringResource(R.string.again_book))
                }
            }
            if (booking.status.active && com.fodorico.turnos.domain.ReminderTime.of(booking.startsAt, deps.clock.instant(), deps.reminderHours()) != null) {
                Text(
                    stringResource(R.string.reminder_on_phone_hours, deps.reminderHours()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("reminder_on_phone"),
                )
            }
            if (booking.canChange) {
                Text(stringResource(R.string.booking_change_until, dayAndTime(booking.changeUntil, zone)), style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { moving = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.booking_move)) }
                OutlinedButton(onClick = { cancelling = true }, modifier = Modifier.fillMaxWidth().testTag("booking_cancel")) {
                    Text(stringResource(R.string.booking_cancel))
                }
            }
            // After paying in the browser, this shows whether the payment arrived.
            TextButton(onClick = loaded.reload) { Text(stringResource(R.string.refresh)) }
            val shareText = stringResource(R.string.share_booking_text, booking.businessName, booking.serviceName, dayAndTime(booking.startsAt, zone))
            TextButton(onClick = { deps.onShare(shareText) }) { Text(stringResource(R.string.booking_share)) }
            TextButton(onClick = { showReceipt = true }, modifier = Modifier.testTag("receipt_open")) { Text(stringResource(R.string.receipt_open)) }
        }
        if (showReceipt) ReceiptDialog({ deps.booker.receipt(token) }, deps.onShare) { showReceipt = false }
        var cancelReason by remember { mutableStateOf("") }
        val reasonNeeded = (page.state as? Load.Ready)?.value?.cancelReasonRequired == true
        if (cancelling) {
            AlertDialog(
                onDismissRequest = { cancelling = false },
                title = { Text(stringResource(R.string.booking_cancel_confirm, booking.serviceName)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.cancel_offer_move), style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { cancelling = false; moving = true }, modifier = Modifier.testTag("cancel_move_instead")) {
                            Text(stringResource(R.string.booking_move))
                        }
                        if (booking.depositPaid) Text(stringResource(R.string.booking_cancel_refund))
                        OutlinedTextField(
                            cancelReason,
                            { cancelReason = it.take(200) },
                            label = { Text(stringResource(R.string.cancel_reason_customer)) },
                            modifier = Modifier.fillMaxWidth().testTag("my_cancel_reason"),
                        )
                    }
                },
                confirmButton = {
                    TextButton(enabled = !reasonNeeded || cancelReason.isNotBlank(), onClick = {
                        cancelling = false
                        scope.launch {
                            try {
                                deps.booker.cancel(token, cancelReason.trim())
                            } catch (e: Exception) {
                                snackbar.showSnackbar(errorMessage(context, e))
                            }
                            loaded.reload()
                        }
                    }) { Text(stringResource(R.string.booking_cancel_yes)) }
                },
                dismissButton = { TextButton(onClick = { cancelling = false }) { Text(stringResource(R.string.booking_keep)) } },
            )
        }
        if (moving) {
            MoveDialog(deps, booking, zone, onDismiss = { moving = false }) { slot ->
                moving = false
                scope.launch {
                    try {
                        val moved = deps.booker.move(token, slot.startsAt, null)
                        snackbar.showSnackbar(context.getString(R.string.booking_move_done, dayAndTime(moved.startsAt, zone)))
                    } catch (e: Exception) {
                        snackbar.showSnackbar(errorMessage(context, e))
                    }
                    loaded.reload()
                }
            }
        }
    }
}

@Composable
private fun MoveDialog(deps: AppDeps, booking: MyBooking, zone: ZoneId, onDismiss: () -> Unit, onPick: (Slot) -> Unit) {
    val today = LocalDate.now(deps.clock.withZone(zone))
    var date by remember { mutableStateOf(booking.startsAt.atZone(zone).toLocalDate().coerceAtLeast(today)) }
    var picked by remember { mutableStateOf<Slot?>(null) }
    val slots = rememberLoad(date) { deps.booker.availability(booking.businessSlug, booking.serviceId, date, null, booking.seats) }
    // Full days are faded, as on the booking form.
    val freeLoad = rememberLoad(booking.serviceId, booking.startsAt, "move_days") {
        runCatching { deps.booker.freeDays(booking.businessSlug, booking.serviceId, today, 30, null, booking.seats, emptyList()) }.getOrDefault(emptyMap())
    }
    val full = (freeLoad.state as? Load.Ready)?.value.orEmpty().filterValues { it == 0 }.keys
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.booking_move_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DayChips(today, 30, date, full = full) { date = it; picked = null }
                Loading(slots) { SlotChips(it, zone, picked?.startsAt) { slot -> picked = slot } }
            }
        },
        confirmButton = {
            TextButton(onClick = { picked?.let(onPick) }, enabled = picked != null) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** The simulated checkout: approve or reject, as a real provider would report. */
@Composable
fun PayScreen(deps: AppDeps, reference: String, back: () -> Unit) {
    val loaded = rememberLoad(reference) { deps.booker.mockPayment(reference) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    Loading(loaded) { payment ->
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (payment.paidInFull) Text(stringResource(R.string.pay_title_full), style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("pay_full"))
            if (payment.rest) Text(stringResource(R.string.pay_title_rest), style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("pay_rest"))
            Text(
                stringResource(R.string.pay_amount, Money.format(payment.amountMinor, payment.currency), payment.serviceName, payment.businessName),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(stringResource(R.string.pay_simulated), style = MaterialTheme.typography.bodySmall)
            listOf(true, false).forEach { approved ->
                val label = stringResource(if (approved) R.string.pay_approve else R.string.pay_reject)
                val done = stringResource(if (approved) R.string.pay_approved else R.string.pay_rejected)
                val modifier = Modifier.fillMaxWidth().testTag(if (approved) "pay_approve" else "pay_reject")
                val onClick: () -> Unit = {
                    scope.launch {
                        try {
                            deps.booker.completeMockPayment(reference, approved)
                            snackbar.showSnackbar(done)
                            back()
                        } catch (e: Exception) {
                            snackbar.showSnackbar(errorMessage(context, e))
                        }
                    }
                }
                if (approved) Button(onClick, modifier) { Text(label) } else OutlinedButton(onClick, modifier) { Text(label) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyBookingsScreen(deps: AppDeps, go: (Route) -> Unit) {
    val loaded = rememberLoad(Unit) {
        deps.myBookings().mapNotNull { token -> runCatching { token to deps.booker.myBooking(token) }.getOrNull() }
    }
    Loading(loaded) { items ->
        val now = deps.clock.instant()
        val upcoming = items.filter { (_, b) -> b.status.active && b.startsAt.isAfter(now) }.sortedBy { it.second.startsAt }
        val past = items.filter { it !in upcoming }.sortedByDescending { it.second.startsAt }
        var showPast by remember { mutableStateOf(upcoming.isEmpty() && past.isNotEmpty()) }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (items.isEmpty()) {
                Text(stringResource(R.string.my_bookings_empty), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 24.dp))
                return@Column
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(!showPast, { showPast = false }, SegmentedButtonDefaults.itemShape(0, 2), modifier = Modifier.testTag("my_upcoming")) {
                    Text(stringResource(R.string.upcoming_tab, upcoming.size))
                }
                SegmentedButton(showPast, { showPast = true }, SegmentedButtonDefaults.itemShape(1, 2), modifier = Modifier.testTag("my_past")) {
                    Text(stringResource(R.string.past_tab, past.size))
                }
            }
            val shown = if (showPast) past else upcoming
            if (shown.isEmpty()) {
                Text(
                    stringResource(if (showPast) R.string.no_past else R.string.no_upcoming),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
            shown.forEach { (token, booking) ->
                // Each booking in its business's own time zone, as the business shows it.
                val zone = booking.timezone ?: ZoneId.systemDefault()
                val local = booking.startsAt.atZone(zone)
                BorderCard(onClick = { go(Route.MyBooking(token)) }, modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer, shape = MaterialTheme.shapes.small) {
                            Column(Modifier.width(54.dp).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(local.dayOfMonth.toString(), style = MaterialTheme.typography.titleLarge)
                                Text(
                                    java.time.format.DateTimeFormatter.ofPattern("MMM", appLocale()).format(local).trimEnd('.').uppercase(appLocale()),
                                    style = SectionLabel,
                                )
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(booking.businessName, style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.booking_with, booking.serviceName, booking.resourceName), style = MaterialTheme.typography.bodyMedium)
                            Text(dayAndTime(booking.startsAt, zone), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusBadge(booking.status)
                                if (!showPast) untilText(booking.startsAt, deps.clock)?.let { Tag(it, Tone.BRAND) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A review for a booking the customer came to, or the stars they gave. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewBlock(deps: AppDeps, token: String, given: Int?, askNps: Boolean, onDone: () -> Unit) {
    if (given != null) {
        Text(stringResource(R.string.review_given, Stars.text(given.toDouble())), modifier = Modifier.testTag("review_done"))
        return
    }
    var rating by remember { mutableIntStateOf(0) }
    var comment by remember { mutableStateOf("") }
    var nps by remember { mutableStateOf<Int?>(null) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    Text(stringResource(R.string.review_ask), style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..5).forEach { stars ->
            FilterChip(
                selected = rating == stars,
                onClick = { rating = stars },
                label = { Text(Stars.text(stars.toDouble())) },
                modifier = Modifier.testTag("review_$stars"),
            )
        }
    }
    OutlinedTextField(
        comment,
        { comment = it.take(500) },
        label = { Text(stringResource(R.string.review_comment)) },
        modifier = Modifier.fillMaxWidth(),
    )
    if (askNps) NpsPicker(nps) { nps = it }
    Button(
        onClick = {
            scope.launch {
                try {
                    deps.booker.review(token, rating, comment.trim(), nps)
                    onDone()
                } catch (e: Exception) {
                    snackbar.showSnackbar(errorMessage(context, e))
                }
            }
        },
        enabled = rating in 1..5,
        modifier = Modifier.fillMaxWidth().testTag("review_send"),
    ) { Text(stringResource(R.string.review_send)) }
}
