package com.fodorico.turnos.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.fodorico.turnos.domain.ServiceColors
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fodorico.turnos.domain.BookingStatus

/** How a small tag reads: plain, the brand's, or a state's color (ok, warning, problem, news, ended). */
enum class Tone { PLAIN, BRAND, WARN, DANGER, OK, INFO, IDLE }

@Composable
private fun toneColors(tone: Tone): Pair<Color, Color> {
    val c = MaterialTheme.colorScheme
    val s = LocalStatusColors.current
    return when (tone) {
        Tone.PLAIN -> c.surfaceVariant to c.onSurfaceVariant
        Tone.BRAND -> c.secondaryContainer to c.onSecondaryContainer
        Tone.WARN -> s.warnSoft to s.warn
        Tone.DANGER -> s.dangerSoft to s.danger
        Tone.OK -> s.okSoft to s.ok
        Tone.INFO -> s.infoSoft to s.info
        Tone.IDLE -> s.idleSoft to s.idle
    }
}

/** A small rounded tag, like "45 min" or "seña $ 5.400". */
@Composable
fun Tag(text: String, tone: Tone = Tone.PLAIN, modifier: Modifier = Modifier) {
    val (bg, fg) = toneColors(tone)
    Surface(color = bg, contentColor = fg, shape = RoundedCornerShape(50), modifier = modifier) {
        Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp))
    }
}

/** A booking's state as a badge with a color, a symbol and the word, so it never rests on color alone. */
@Composable
fun StatusBadge(status: BookingStatus, modifier: Modifier = Modifier) {
    val (tone, symbol) = when (status) {
        BookingStatus.CONFIRMED -> Tone.OK to Icons.Filled.Check
        BookingStatus.PENDING_DEPOSIT, BookingStatus.PENDING_APPROVAL -> Tone.WARN to Icons.Filled.Info
        BookingStatus.COMPLETED -> Tone.INFO to Icons.Filled.CheckCircle
        BookingStatus.NO_SHOW -> Tone.DANGER to Icons.Filled.Warning
        BookingStatus.CANCELLED, BookingStatus.EXPIRED -> Tone.IDLE to Icons.Filled.Close
    }
    val (bg, fg) = toneColors(tone)
    Surface(color = bg, contentColor = fg, shape = RoundedCornerShape(50), modifier = modifier) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(symbol, contentDescription = null, modifier = Modifier.size(14.dp))
            Text(statusLabel(status), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** A white card with a thin line around it, as on the web. */
@Composable
fun BorderCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padding: Dp = 16.dp, spacing: Dp = 6.dp, content: @Composable ColumnScope.() -> Unit) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier, colors = colors, border = border) {
            Column(Modifier.padding(padding), verticalArrangement = Arrangement.spacedBy(spacing), content = content)
        }
    } else {
        Card(modifier = modifier, colors = colors, border = border) {
            Column(Modifier.padding(padding), verticalArrangement = Arrangement.spacedBy(spacing), content = content)
        }
    }
}

/** The first letters of a name in a rounded square with the brand's gradient. */
@Composable
fun Avatar(name: String, size: Dp = 60.dp, round: Boolean = false, color: Color? = null) {
    val letters = name.split(Regex("\\s+")).filter { it.firstOrNull()?.isLetterOrDigit() == true }.take(2)
        .joinToString("") { it.first().uppercase() }.ifEmpty { "·" }
    // The brand's violet, flat, as on the web.
    val primary = color ?: MaterialTheme.colorScheme.secondary
    Box(
        Modifier.size(size).clip(if (round) CircleShape else RoundedCornerShape(size / 3.5f))
            .background(primary),
        contentAlignment = Alignment.Center,
    ) {
        Text(letters, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = (size.value / 2.6f).sp)
    }
}

/** A contact button as on the known booking apps: a round white button with a thin line and an
 *  icon, its label under it. */
@Composable
fun ActionTile(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.size(46.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
            }
        }
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

/** A small, spaced heading over a group. */
@Composable
fun GroupLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(appLocale()), style = SectionLabel, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

/** A row of a menu: an icon, what it opens, and an arrow. */
@Composable
fun MenuRow(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Menu rows under a small heading, in one card. */
@Composable
fun MenuGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    GroupLabel(title, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
    BorderCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp, spacing = 0.dp, content = content)
}

/** A big number with what it counts under it, for a day's or a month's summary. */
@Composable
fun Stat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.headlineSmall)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A business's own color on its pages: the accent in the light theme when white text reads
 * well on it; otherwise Turnos's own. */
@Composable
fun BrandTheme(hex: String, content: @Composable () -> Unit) {
    val argb = ServiceColors.argb(hex)
    val scheme = MaterialTheme.colorScheme
    val brand = argb?.let { Color(it) }
    if (brand == null || scheme.background.luminance() < 0.5f || brand.luminance() > 0.183f) {
        content()
        return
    }
    MaterialTheme(
        colorScheme = scheme.copy(
            primary = brand,
            onPrimary = Color.White,
            primaryContainer = brand.copy(alpha = 0.18f).compositeOver(Color.White),
            secondaryContainer = brand.copy(alpha = 0.10f).compositeOver(Color.White),
            onSecondaryContainer = brand.copy(alpha = 0.85f).compositeOver(Color.Black),
        ),
        shapes = MaterialTheme.shapes,
        typography = MaterialTheme.typography,
        content = content,
    )
}
