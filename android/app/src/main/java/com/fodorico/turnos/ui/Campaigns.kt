package com.fodorico.turnos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import com.fodorico.turnos.R
import com.fodorico.turnos.data.Panel
import kotlinx.coroutines.launch

/** Promotions to the customers who accept them: who it reaches, then send; past campaigns below. */
@Composable
fun CampaignsDialog(panel: Panel, onDismiss: () -> Unit) {
    var body by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf("") }
    var inactive by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) }
    val days = if (inactive) 60 else null
    val audience = rememberLoad(tag.trim(), inactive, version) { panel.campaignAudience(tag.trim().ifBlank { null }, days) }
    val past = rememberLoad(version) { panel.campaigns() }
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val reach = (audience.state as? Load.Ready)?.value
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.campaigns_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.campaigns_note), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    body,
                    { body = it.take(500) },
                    label = { Text(stringResource(R.string.campaign_body)) },
                    modifier = Modifier.fillMaxWidth().testTag("campaign_body"),
                )
                OutlinedTextField(
                    tag,
                    { tag = it.take(30) },
                    label = { Text(stringResource(R.string.campaign_tag)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(inactive, { inactive = it }, modifier = Modifier.testTag("campaign_inactive"))
                    Text(stringResource(R.string.campaign_inactive), modifier = Modifier.padding(start = 8.dp))
                }
                reach?.let { Text(stringResource(R.string.campaign_audience, it), modifier = Modifier.testTag("campaign_audience")) }
                Button(
                    onClick = {
                        scope.launch {
                            try {
                                val sent = panel.sendCampaign(body.trim(), tag.trim().ifBlank { null }, days)
                                snackbar.showSnackbar(context.getString(R.string.campaign_sent, sent.recipients))
                                body = ""
                                version++
                            } catch (e: Exception) {
                                snackbar.showSnackbar(errorMessage(context, e))
                            }
                        }
                    },
                    enabled = body.trim().length >= 5 && (reach ?: 0) > 0,
                    modifier = Modifier.fillMaxWidth().testTag("campaign_send"),
                ) { Text(stringResource(R.string.campaign_send, reach ?: 0)) }
                HorizontalDivider()
                Loading(past) { list ->
                    list.forEach { campaign ->
                        Text(stringResource(R.string.campaign_line, campaign.body, campaign.recipients), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}
