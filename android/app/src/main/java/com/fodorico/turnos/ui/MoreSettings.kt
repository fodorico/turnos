package com.fodorico.turnos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fodorico.turnos.R
import com.fodorico.turnos.data.Panel
import com.fodorico.turnos.domain.Business
import com.fodorico.turnos.domain.CounterMethod
import com.fodorico.turnos.domain.MORE_SETTINGS
import com.fodorico.turnos.domain.Money
import com.fodorico.turnos.domain.SettingGroup
import com.fodorico.turnos.domain.SettingSpec
import com.fodorico.turnos.domain.SettingType
import kotlinx.coroutines.launch

private val SETTING_LABELS: Map<String, Int> = mapOf(
    "daily_online_limit" to R.string.setting_daily_online_limit,
    "max_parallel" to R.string.setting_max_parallel,
    "one_per_day" to R.string.setting_one_per_day,
    "weekly_limit" to R.string.setting_weekly_limit,
    "monthly_limit" to R.string.setting_monthly_limit,
    "max_moves" to R.string.setting_max_moves,
    "compact_slots" to R.string.setting_compact_slots,
    "look_busy_percent" to R.string.setting_look_busy_percent,
    "same_day_alert" to R.string.setting_same_day_alert,
    "same_day_until" to R.string.setting_same_day_until,
    "approval_expiry_hours" to R.string.setting_approval_expiry_hours,
    "trusted_skip_approval" to R.string.setting_trusted_skip_approval,
    "returning_skip_approval" to R.string.setting_returning_skip_approval,
    "require_email" to R.string.setting_require_email,
    "ask_birthday" to R.string.setting_ask_birthday,
    "ask_heard_from" to R.string.setting_ask_heard_from,
    "ask_document" to R.string.setting_ask_document,
    "ask_insurance" to R.string.setting_ask_insurance,
    "ask_emergency" to R.string.setting_ask_emergency,
    "ask_invoice" to R.string.setting_ask_invoice,
    "cancel_reason_required" to R.string.setting_cancel_reason_required,
    "cancel_reasons" to R.string.setting_cancel_reasons,
    "hide_resource_choice" to R.string.setting_hide_resource_choice,
    "open_matches" to R.string.setting_open_matches,
    "customer_fields" to R.string.setting_customer_fields,
    "booking_code" to R.string.setting_booking_code,
    "late_cancel_hours" to R.string.setting_late_cancel_hours,
    "late_cancel_fee_minor" to R.string.setting_late_cancel_fee_minor,
    "no_show_fee_minor" to R.string.setting_no_show_fee_minor,
    "fee_staff_percent" to R.string.setting_fee_staff_percent,
    "late_cancels_count" to R.string.setting_late_cancels_count,
    "late_tolerance_minutes" to R.string.setting_late_tolerance_minutes,
    "refund_as_credit" to R.string.setting_refund_as_credit,
    "refund_until_hours" to R.string.setting_refund_until_hours,
    "accepted_methods" to R.string.setting_accepted_methods,
    "tip_percents" to R.string.setting_tip_percents,
    "full_payment_discount_percent" to R.string.setting_full_payment_discount_percent,
    "transfer_info" to R.string.setting_transfer_info,
    "tax_id" to R.string.setting_tax_id,
    "tax_percent" to R.string.setting_tax_percent,
    "gift_card_amounts" to R.string.setting_gift_card_amounts,
    "sell_packages" to R.string.setting_sell_packages,
    "show_packages" to R.string.setting_show_packages,
    "expense_budget_minor" to R.string.setting_expense_budget_minor,
    "auto_fixed_expenses" to R.string.setting_auto_fixed_expenses,
    "birthday_percent" to R.string.setting_birthday_percent,
    "first_visit_percent" to R.string.setting_first_visit_percent,
    "referral_percent" to R.string.setting_referral_percent,
    "last_minute_hours" to R.string.setting_last_minute_hours,
    "last_minute_percent" to R.string.setting_last_minute_percent,
    "early_days" to R.string.setting_early_days,
    "early_percent" to R.string.setting_early_percent,
    "welcome_message" to R.string.setting_welcome_message,
    "booked_message" to R.string.setting_booked_message,
    "cancelled_message" to R.string.setting_cancelled_message,
    "reminder_message" to R.string.setting_reminder_message,
    "no_slots_message" to R.string.setting_no_slots_message,
    "success_message" to R.string.setting_success_message,
    "message_signature" to R.string.setting_message_signature,
    "second_reminder_hours" to R.string.setting_second_reminder_hours,
    "review_delay_hours" to R.string.setting_review_delay_hours,
    "google_review_url" to R.string.setting_google_review_url,
    "map_in_reminder" to R.string.setting_map_in_reminder,
    "quiet_from" to R.string.setting_quiet_from,
    "quiet_until" to R.string.setting_quiet_until,
    "daily_summary" to R.string.setting_daily_summary,
    "weekly_summary" to R.string.setting_weekly_summary,
    "queue_enabled" to R.string.setting_queue_enabled,
    "queue_max" to R.string.setting_queue_max,
    "queue_minutes_each" to R.string.setting_queue_minutes_each,
    "queue_tolerance_minutes" to R.string.setting_queue_tolerance_minutes,
    "queue_until" to R.string.setting_queue_until,
    "walk_in_weekdays" to R.string.setting_walk_in_weekdays,
    "door_check_in" to R.string.setting_door_check_in,
    "listed" to R.string.setting_listed,
    "show_count" to R.string.setting_show_count,
    "show_reviews" to R.string.setting_show_reviews,
    "show_team" to R.string.setting_show_team,
    "hide_address" to R.string.setting_hide_address,
    "city" to R.string.setting_city,
    "cover_url" to R.string.setting_cover_url,
    "gallery" to R.string.setting_gallery,
    "website" to R.string.setting_website,
    "facebook" to R.string.setting_facebook,
    "tiktok" to R.string.setting_tiktok,
    "amenities" to R.string.setting_amenities,
    "privacy_policy" to R.string.setting_privacy_policy,
    "auto_complete" to R.string.setting_auto_complete,
    "auto_tag" to R.string.setting_auto_tag,
    "auto_tag_visits" to R.string.setting_auto_tag_visits,
    "frequent_visits" to R.string.setting_frequent_visits,
    "balance_team" to R.string.setting_balance_team,
    "idle_logout_minutes" to R.string.setting_idle_logout_minutes,
    "quick_notes" to R.string.setting_quick_notes,
    "note_templates" to R.string.setting_note_templates,
    "block_with_debt" to R.string.setting_block_with_debt,
    "no_show_deposit_percent" to R.string.setting_no_show_deposit_percent,
    "no_show_deposit_cap_percent" to R.string.setting_no_show_deposit_cap_percent,
    "unconfirmed_release_hours" to R.string.setting_unconfirmed_release_hours,
    "new_customers_daily" to R.string.setting_new_customers_daily,
    "new_customer_notice_hours" to R.string.setting_new_customer_notice_hours,
    "forgive_first_late_cancel" to R.string.setting_forgive_first_late_cancel,
    "pencil_hours" to R.string.setting_pencil_hours,
    "overbook_daily" to R.string.setting_overbook_daily,
    "tier_silver_minor" to R.string.setting_tier_silver_minor,
    "tier_silver_percent" to R.string.setting_tier_silver_percent,
    "tier_gold_minor" to R.string.setting_tier_gold_minor,
    "tier_gold_percent" to R.string.setting_tier_gold_percent,
    "winback_days" to R.string.setting_winback_days,
    "winback_percent" to R.string.setting_winback_percent,
    "ask_nps" to R.string.setting_ask_nps,
    "away_message" to R.string.setting_away_message,
    "points_per_thousand" to R.string.setting_points_per_thousand,
    "points_online_bonus" to R.string.setting_points_online_bonus,
    "points_birthday_bonus" to R.string.setting_points_birthday_bonus,
    "points_referral_bonus" to R.string.setting_points_referral_bonus,
    "point_value_minor" to R.string.setting_point_value_minor,
    "points_min_redeem" to R.string.setting_points_min_redeem,
    "points_expire_days" to R.string.setting_points_expire_days,
    "referral_reward_minor" to R.string.setting_referral_reward_minor,
    "referral_min_minor" to R.string.setting_referral_min_minor,
    "customer_portal" to R.string.setting_customer_portal,
    "embed_label" to R.string.setting_embed_label,
    "embed_color" to R.string.setting_embed_color,
)

private fun groupLabel(group: SettingGroup): Int = when (group) {
    SettingGroup.BOOKING -> R.string.setting_group_booking
    SettingGroup.RULES -> R.string.setting_group_rules
    SettingGroup.MONEY -> R.string.setting_group_money
    SettingGroup.PROMOS -> R.string.setting_group_promos
    SettingGroup.MESSAGES -> R.string.setting_group_messages
    SettingGroup.LINE -> R.string.setting_group_line
    SettingGroup.PAGE -> R.string.setting_group_page
    SettingGroup.TEAM -> R.string.setting_group_team
}

/** A value as the text field shows it. */
private fun toText(spec: SettingSpec, value: Any?, currency: String): String = when (spec.type) {
    SettingType.MONEY -> (value as? Long)?.let { Money.format(it, currency).filter { c -> c.isDigit() || c == ',' } }.orEmpty()
    SettingType.LIST_MONEY -> (value as? List<*>).orEmpty().mapNotNull { it as? Long }.joinToString("\n") { Money.format(it, currency).filter { c -> c.isDigit() || c == ',' } }
    SettingType.LIST_TEXT, SettingType.LIST_INT -> (value as? List<*>).orEmpty().joinToString("\n")
    else -> value?.toString().orEmpty()
}

/** The text back to a value, or [Invalid] when it doesn't fit. */
private object Invalid

private fun fromText(spec: SettingSpec, text: String, currency: String): Any? {
    val t = text.trim()
    fun inRange(n: Long) = n >= spec.min && (spec.max == 0L || n <= spec.max)
    return when (spec.type) {
        SettingType.INT -> t.toLongOrNull()?.takeIf(::inRange) ?: Invalid
        SettingType.HOUR -> if (t.isEmpty()) null else t.toLongOrNull()?.takeIf { it in 0..23 } ?: Invalid
        SettingType.MONEY -> if (t.isEmpty()) 0L else Money.parse(t, currency)?.takeIf { it >= 0 } ?: Invalid
        SettingType.DECIMAL -> t.replace(',', '.').toDoubleOrNull()?.takeIf { it >= spec.min && (spec.max == 0L || it <= spec.max) } ?: Invalid
        SettingType.TEXT, SettingType.LONGTEXT -> if (spec.maxLength > 0 && t.length > spec.maxLength) Invalid else t
        SettingType.TIME_TEXT -> if (t.isEmpty() || Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$").matches(t)) t else Invalid
        SettingType.TIME_NULL -> if (t.isEmpty()) null else if (Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$").matches(t)) t else Invalid
        SettingType.LIST_TEXT -> t.lines().map { it.trim() }.filter { it.isNotEmpty() }.let { list ->
            if ((spec.maxItems > 0 && list.size > spec.maxItems) || (spec.maxLength > 0 && list.any { it.length > spec.maxLength })) Invalid else list
        }
        SettingType.LIST_INT -> t.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { it.toLongOrNull() }.let { list ->
            if (list.any { it == null || !inRange(it) } || (spec.maxItems > 0 && list.size > spec.maxItems)) Invalid else list.filterNotNull()
        }
        SettingType.LIST_MONEY -> t.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { Money.parse(it, currency) }.let { list ->
            if (list.any { it == null || it < 100 } || (spec.maxItems > 0 && list.size > spec.maxItems)) Invalid else list.filterNotNull()
        }
        SettingType.BOOL, SettingType.WEEKDAYS, SettingType.METHODS -> Invalid
    }
}

/** Every business setting the web panel has that the app's other screens don't, by group. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoreSettingsDialog(panel: Panel, business: Business, onDismiss: () -> Unit) {
    var version by remember { mutableStateOf(0) }
    val loaded = rememberLoad(version) { panel.moreSettings() }
    var group by remember { mutableStateOf(SettingGroup.BOOKING) }
    val texts = remember { mutableStateMapOf<String, String>() }
    val picks = remember { mutableStateMapOf<String, Any?>() }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val cur = business.currency
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.more_settings_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).testTag("more_settings"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.more_settings_note), style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingGroup.entries.forEach { g -> FilterChip(group == g, { group = g }, label = { Text(stringResource(groupLabel(g))) }, modifier = Modifier.testTag("settings_group_${g.name.lowercase()}")) }
                }
                HorizontalDivider()
                Loading(loaded) { values ->
                    MORE_SETTINGS.filter { it.group == group }.forEach { spec ->
                        val label = stringResource(SETTING_LABELS.getValue(spec.key))
                        val current: Any? = if (spec.key in picks) picks[spec.key] else values[spec.key]
                        when (spec.type) {
                            SettingType.BOOL -> Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(label, modifier = Modifier.weight(1f))
                                Switch(current == true, { picks[spec.key] = it }, modifier = Modifier.testTag("setting_${spec.key}"))
                            }
                            SettingType.WEEKDAYS -> {
                                Text(label, style = MaterialTheme.typography.labelLarge)
                                val days = (current as? List<*>).orEmpty().mapNotNull { it as? Long }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    (0L..6L).forEach { d ->
                                        FilterChip(d in days, { picks[spec.key] = if (d in days) days - d else (days + d).sorted() }, label = { Text(weekdayName(d.toInt())) })
                                    }
                                }
                            }
                            SettingType.METHODS -> {
                                Text(label, style = MaterialTheme.typography.labelLarge)
                                val chosen = (current as? List<*>).orEmpty().mapNotNull { it as? String }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CounterMethod.entries.forEach { m ->
                                        FilterChip(m.api in chosen, { picks[spec.key] = if (m.api in chosen) chosen - m.api else chosen + m.api }, label = { Text(stringResource(methodLabel(m))) })
                                    }
                                }
                            }
                            else -> {
                                val text = texts[spec.key] ?: toText(spec, values[spec.key], cur)
                                val bad = spec.key in texts && fromText(spec, text, cur) === Invalid
                                val multi = spec.type == SettingType.LONGTEXT || spec.type.name.startsWith("LIST")
                                val keyboard = when (spec.type) {
                                    SettingType.INT, SettingType.HOUR -> KeyboardType.Number
                                    SettingType.MONEY, SettingType.DECIMAL -> KeyboardType.Decimal
                                    else -> KeyboardType.Text
                                }
                                OutlinedTextField(
                                    text,
                                    { texts[spec.key] = it },
                                    label = { Text(label) },
                                    isError = bad,
                                    singleLine = !multi,
                                    minLines = if (multi) 2 else 1,
                                    keyboardOptions = KeyboardOptions(keyboardType = keyboard),
                                    modifier = Modifier.fillMaxWidth().testTag("setting_${spec.key}"),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val changes = mutableMapOf<String, Any?>()
                    var invalid = false
                    texts.forEach { (key, text) ->
                        val spec = MORE_SETTINGS.first { it.key == key }
                        val value = fromText(spec, text, cur)
                        if (value === Invalid) invalid = true else changes[key] = value
                    }
                    changes.putAll(picks)
                    if (invalid) {
                        scope.launch { snackbar.showSnackbar(context.getString(R.string.more_settings_invalid)) }
                        return@TextButton
                    }
                    scope.launch {
                        try {
                            if (changes.isNotEmpty()) panel.saveMoreSettings(changes)
                            texts.clear(); picks.clear()
                            version++
                            snackbar.showSnackbar(context.getString(R.string.more_settings_saved))
                        } catch (e: Exception) {
                            snackbar.showSnackbar(errorMessage(context, e))
                        }
                    }
                },
                modifier = Modifier.testTag("more_settings_save"),
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}
