package com.fodorico.turnos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fodorico.turnos.R
import com.fodorico.turnos.domain.Money
import com.fodorico.turnos.domain.Receipt
import com.fodorico.turnos.domain.ReceiptWords
import com.fodorico.turnos.domain.Receipts

/** A booking's receipt, with a button to share it as text. */
@Composable
fun ReceiptDialog(load: suspend () -> Receipt, onShare: (String) -> Unit, onDismiss: () -> Unit) {
    val loaded = rememberLoad(Unit) { load() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.receipt_title)) },
        text = {
            Loading(loaded) { receipt ->
                val cur = receipt.currency
                @Composable
                fun line(label: String, amount: Long, strong: Boolean = false, tag: String? = null) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(label, modifier = Modifier.weight(1f), fontWeight = if (strong) FontWeight.Bold else null)
                        Text(
                            Money.format(amount, cur),
                            fontWeight = if (strong) FontWeight.Bold else null,
                            modifier = if (tag != null) Modifier.testTag(tag) else Modifier,
                        )
                    }
                }
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(receipt.businessName, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.receipt_number, receipt.number), style = MaterialTheme.typography.labelLarge)
                    Text("${receipt.customerName} · ${receipt.customerPhone}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "${receipt.serviceName} · ${receipt.resourceName} · ${dayAndTime(receipt.startsAt, receipt.timezone)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    HorizontalDivider()
                    receipt.lines.forEach { line(it.label, it.amountMinor) }
                    line(stringResource(R.string.receipt_total), receipt.priceMinor, strong = true)
                    if (receipt.paidOnlineMinor > 0) line(stringResource(R.string.receipt_paid_online), -receipt.paidOnlineMinor)
                    if (receipt.giftCardMinor > 0) line(stringResource(R.string.receipt_gift_card), -receipt.giftCardMinor)
                    if (receipt.paidHereMinor > 0) line(stringResource(R.string.receipt_paid_here), -receipt.paidHereMinor)
                    if (receipt.paidWithPackage) {
                        Text(stringResource(R.string.receipt_package), style = MaterialTheme.typography.bodySmall)
                    } else {
                        line(stringResource(R.string.receipt_due), receipt.dueMinor, strong = true, tag = "receipt_due")
                    }
                    if (receipt.tipsMinor > 0) line(stringResource(R.string.receipt_tips), receipt.tipsMinor)
                    if (receipt.refundDue) Text(stringResource(R.string.receipt_refund), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.receipt_not_invoice), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            val receipt = (loaded.state as? Load.Ready)?.value
            val words = receiptWords()
            TextButton(onClick = { receipt?.let { onShare(Receipts.text(it, words)) } }, enabled = receipt != null, modifier = Modifier.testTag("receipt_share")) {
                Text(stringResource(R.string.receipt_share))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

/** The shared receipt's words, in the app's language. */
@Composable
private fun receiptWords(): ReceiptWords = ReceiptWords(
    receipt = stringResource(R.string.receipt_number, "%s"),
    people = stringResource(R.string.seats_many, 0).replace("0", "%d"),
    with = stringResource(R.string.booking_with, "%s", "%s"),
    total = stringResource(R.string.receipt_total),
    paidOnline = stringResource(R.string.receipt_paid_online),
    giftCard = stringResource(R.string.receipt_gift_card),
    paidHere = stringResource(R.string.receipt_paid_here),
    tip = stringResource(R.string.receipt_tips),
    withPackage = stringResource(R.string.receipt_package).removeSuffix("."),
    due = stringResource(R.string.receipt_due),
    refund = stringResource(R.string.receipt_refund),
    notInvoice = stringResource(R.string.receipt_not_invoice),
    locale = appLocale(),
)
