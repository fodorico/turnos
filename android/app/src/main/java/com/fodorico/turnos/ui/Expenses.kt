@file:OptIn(ExperimentalLayoutApi::class)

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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fodorico.turnos.R
import com.fodorico.turnos.data.Panel
import com.fodorico.turnos.domain.Business
import com.fodorico.turnos.domain.CounterMethod
import com.fodorico.turnos.domain.Money
import kotlinx.coroutines.launch
import java.time.LocalDate

/** The periods the results can cover. */
private enum class ResultPeriod(val label: Int) {
    MONTH(R.string.period_month),
    LAST_MONTH(R.string.period_last_month),
    WEEK(R.string.period_week),
}

private fun resultRange(period: ResultPeriod, today: LocalDate): Pair<LocalDate, LocalDate> = when (period) {
    ResultPeriod.WEEK -> today.minusDays(6) to today
    ResultPeriod.MONTH -> today.withDayOfMonth(1) to today
    ResultPeriod.LAST_MONTH -> today.minusMonths(1).withDayOfMonth(1).let { it to it.plusMonths(1).minusDays(1) }
}

/** What the business spent and what's left of its income for a period, with a form to add an expense. */
@Composable
fun ExpensesDialog(deps: AppDeps, panel: Panel, business: Business, onDismiss: () -> Unit) {
    val today = LocalDate.now(deps.clock.withZone(business.timezone))
    var period by remember { mutableStateOf(ResultPeriod.MONTH) }
    var version by remember { mutableIntStateOf(0) }
    val (from, to) = resultRange(period, today)
    val loaded = rememberLoad(period to version) { panel.results(from, to) to panel.expenses(from, to) }
    var day by remember { mutableStateOf(today.toString()) }
    var category by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(CounterMethod.CASH) }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val cur = business.currency
    val date = runCatching { LocalDate.parse(day.trim()) }.getOrNull()
    val amountMinor = Money.parse(amount, cur)?.takeIf { it > 0 }
    val canAdd = date != null && category.isNotBlank() && amountMinor != null
    fun run(block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
                version++
            } catch (e: Exception) {
                snackbar.showSnackbar(errorMessage(context, e))
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.expenses_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ResultPeriod.entries.forEach { item ->
                        FilterChip(period == item, { period = item }, label = { Text(stringResource(item.label)) })
                    }
                }
                Text("$from – $to", style = MaterialTheme.typography.bodySmall)
                Loading(loaded) { (results, expenses) ->
                    @Composable
                    fun line(label: String, value: Long, strong: Boolean = false, tag: String? = null) {
                        Row(Modifier.fillMaxWidth()) {
                            Text(label, modifier = Modifier.weight(1f), fontWeight = if (strong) FontWeight.Bold else null)
                            Text(Money.format(value, cur), fontWeight = if (strong) FontWeight.Bold else null, modifier = if (tag != null) Modifier.testTag(tag) else Modifier)
                        }
                    }
                    line(stringResource(R.string.results_income), results.incomeMinor, tag = "results_income")
                    line(stringResource(R.string.cash_expenses), -results.expensesMinor, tag = "results_expenses")
                    line(stringResource(R.string.cash_net), results.netMinor, strong = true, tag = "results_net")
                    if (results.tipsMinor > 0) {
                        Text(stringResource(R.string.results_tips, Money.format(results.tipsMinor, cur)), style = MaterialTheme.typography.bodySmall)
                    }
                    if (results.categories.isNotEmpty()) {
                        HorizontalDivider()
                        results.categories.forEach { line(it.category, it.amountMinor) }
                    }
                    HorizontalDivider()
                    BudgetBlock(panel, business, LocalDate.now(deps.clock.withZone(business.timezone)))
                    HorizontalDivider()
                    if (expenses.isEmpty()) Text(stringResource(R.string.expenses_empty), style = MaterialTheme.typography.bodySmall)
                    expenses.forEach { expense ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${expense.day} · ${expense.category} · ${Money.format(expense.amountMinor, cur)}", style = MaterialTheme.typography.bodyMedium)
                                val detail = listOf(expense.description, stringResource(methodLabel(expense.method))).filter { it.isNotBlank() }
                                Text(detail.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { run { panel.deleteExpense(expense.id) } }, modifier = Modifier.testTag("expense_delete_${expense.id}")) {
                                Text(stringResource(R.string.block_delete))
                            }
                        }
                    }
                }
                HorizontalDivider()
                Text(stringResource(R.string.expense_new), style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(day, { day = it }, label = { Text(stringResource(R.string.special_day)) }, supportingText = { Text(stringResource(R.string.block_dates_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("expense_day"))
                OutlinedTextField(category, { category = it.take(40) }, label = { Text(stringResource(R.string.expense_category)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("expense_category"))
                OutlinedTextField(description, { description = it.take(200) }, label = { Text(stringResource(R.string.expense_description)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    amount,
                    { amount = it },
                    label = { Text(stringResource(R.string.take_payment_amount)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("expense_amount"),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CounterMethod.entries.forEach { option ->
                        FilterChip(method == option, { method = option }, label = { Text(stringResource(methodLabel(option))) })
                    }
                }
                TextButton(
                    onClick = {
                        val target = date ?: return@TextButton
                        val minor = amountMinor ?: return@TextButton
                        run {
                            panel.addExpense(target, category.trim(), description.trim(), minor, method)
                            category = ""; description = ""; amount = ""
                        }
                    },
                    enabled = canAdd,
                    modifier = Modifier.testTag("expense_add"),
                ) { Text(stringResource(R.string.add)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}
