package com.punith.awkwardfree.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.util.Locale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.punith.awkwardfree.model.Due
import com.punith.awkwardfree.ui.components.*
import com.punith.awkwardfree.ui.theme.*
import com.punith.awkwardfree.util.money
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

@Composable internal fun DuesDashboard(
    dues: List<Due>,
    friends: () -> Unit,
    add: () -> Unit,
    details: (Due) -> Unit,
    nudge: (Due) -> Unit,
    animateBalances: Boolean = true,
    barClearance: Dp = 0.dp,
) {
    var filter by rememberSaveable { mutableStateOf("Open") }
    var query by rememberSaveable { mutableStateOf("") }
    val today = LocalDate.now()
    val open = dues.filterNot { it.settled }
    val late = open.filter { runCatching { LocalDate.parse(it.date).isBefore(today) }.getOrDefault(false) }
    val overdue = late.size
    val overdueTotal = late.fold(BigDecimal.ZERO) { sum, due -> sum + due.remaining() }
    val receivable = open.filterNot { it.owedByMe }.fold(BigDecimal.ZERO) { sum, due -> sum + due.remaining() }
    val payable = open.filter { it.owedByMe }.fold(BigDecimal.ZERO) { sum, due -> sum + due.remaining() }
    val target = DashboardBalances(receivable, payable)
    val displayed = remember { mutableStateOf(DashboardBalances.Zero) }
    // Keep animation state outside the lazy item so scrolling cannot restart it.
    LaunchedEffect(target, animateBalances) {
        if (!animateBalances) return@LaunchedEffect
        val start = displayed.value
        if (start.receivable.compareTo(target.receivable) != 0 ||
            start.payable.compareTo(target.payable) != 0
        ) {
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
            ) { fraction, _ ->
                displayed.value = interpolateBalances(start, target, fraction)
            }
        }
        // Always finish at the exact stored decimal values.
        displayed.value = target
    }
    val visible = dues.filter { due ->
        val matches = query.isBlank() || due.name.contains(query.trim(), true) || due.reason.contains(query.trim(), true)
        matches && when (filter) {
            "Settled" -> due.settled
            "Overdue" -> !due.settled && runCatching { LocalDate.parse(due.date).isBefore(today) }.getOrDefault(false)
            else -> !due.settled
        }
    }.sortedWith(compareBy<Due> { runCatching { LocalDate.parse(it.date) }.getOrDefault(LocalDate.MAX) }.thenBy { it.id })

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp + barClearance), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Dues", color = MaterialTheme.colorScheme.onSurface, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text("Your payments at a glance", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
                Box(Modifier.size(42.dp).background(Lavender, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = Violet, modifier = Modifier.size(21.dp))
                }
            }
        }
        item(key = "balance-summary") {
            AnimatedBalanceCard(displayed, target)
        }
        if (overdue > 0) item {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(14.dp)).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("$overdue overdue · ${money(overdueTotal.toPlainString())}", color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f), fontSize = 12.sp)
                TextButton(onClick = { filter = "Overdue" }) { Text("Review") }
            }
        }
        if (dues.isNotEmpty() || query.isNotBlank()) item {
            OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                placeholder = { Text("Search name or reason", color = MaterialTheme.colorScheme.onSurfaceVariant) }, label = { Text("Search tabs") },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = MaterialTheme.colorScheme.surface, focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline, focusedBorderColor = MaterialTheme.colorScheme.primary))
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("Open", "Overdue", "Settled").forEach { option ->
                    FilterChip(selected = filter == option, onClick = { filter = option }, modifier = Modifier.heightIn(min = 40.dp),
                        label = { Text("$option  ${when (option) { "Open" -> open.size; "Overdue" -> overdue; else -> dues.count { it.settled } }}", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                        shape = RoundedCornerShape(50), border = null,
                        colors = FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surface, labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary))
                }
                AssistChip(onClick = friends, label = { Text("By friend", fontSize = 12.sp) })
            }
        }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text(if (filter == "Open") "Open dues" else "$filter dues", color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp, fontWeight = FontWeight.SemiBold); Text("${visible.size} items", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) } }
        if (visible.isEmpty()) item {
            Column(Modifier.fillMaxWidth().softCard(RoundedCornerShape(24.dp), 2.dp).padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(58.dp).background(Lavender, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = Violet, modifier = Modifier.size(26.dp))
                }
                val emptyTitle = when {
                    dues.isEmpty() -> "No tabs yet"
                    query.isNotBlank() -> "No matching tabs"
                    filter == "Overdue" -> "Nothing overdue"
                    filter == "Settled" -> "No settled tabs yet"
                    else -> "You’re all caught up"
                }
                val emptyText = if (dues.isEmpty()) "Add a payment to get started." else "Try another filter or search."
                Text(emptyTitle, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(emptyText, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                if (dues.isEmpty()) TextButton(onClick = add) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp)); Text("Add your first tab")
                }
            }
        }
        items(visible, key = { it.id }) { due -> DueCard(due, { details(due) }, { nudge(due) }) }
    }
}

/** Presentation-only animation: financial totals remain exact BigDecimal values. */
internal data class DashboardBalances(
    val receivable: BigDecimal,
    val payable: BigDecimal,
) {
    val net: BigDecimal
        get() = receivable - payable

    companion object {
        val Zero = DashboardBalances(BigDecimal.ZERO, BigDecimal.ZERO)
    }
}

internal fun interpolateBalances(
    from: DashboardBalances,
    to: DashboardBalances,
    fraction: Float,
): DashboardBalances {
    if (fraction <= 0f) return from
    if (fraction >= 1f) return to
    val progress = BigDecimal(fraction.toString())
    fun interpolate(start: BigDecimal, end: BigDecimal): BigDecimal =
        (start + (end - start) * progress).setScale(2, RoundingMode.HALF_UP)
    return DashboardBalances(
        receivable = interpolate(from.receivable, to.receivable),
        payable = interpolate(from.payable, to.payable),
    )
}

private fun signedBalance(value: BigDecimal): String {
    val sign = when (value.signum()) {
        1 -> "+"
        -1 -> "−"
        else -> ""
    }
    return sign + money(value.abs().toPlainString())
}

@Composable
private fun AnimatedBalanceCard(displayedState: State<DashboardBalances>, target: DashboardBalances) {
    val displayed = displayedState.value
    val counting = displayed != target
    val formatter = remember { NumberFormat.getNumberInstance(Locale("en", "IN")).apply { maximumFractionDigits = 0 } }
    fun shown(value: BigDecimal, finalValue: BigDecimal, signed: Boolean = false): String {
        if (!counting || value.compareTo(finalValue) == 0) {
            return if (signed) signedBalance(finalValue) else money(finalValue.toPlainString())
        }
        // Whole rupees while moving; never expose interpolation precision or paise as rupees.
        val rupees = value.setScale(0, RoundingMode.DOWN)
        val sign = if (!signed || rupees.signum() == 0) "" else if (rupees.signum() < 0) "−" else "+"
        return sign + "₹" + formatter.format(rupees.abs())
    }
    val secondary = Color(0xFFD6D0F2)
    val shape = RoundedCornerShape(22.dp)
    val background = remember {
        Brush.linearGradient(listOf(Color(0xFF30265D), Deep, Color(0xFF211B46)))
    }
    Column(
        Modifier.fillMaxWidth()
            .background(background, shape)
            .border(1.dp, Color.White.copy(alpha = .08f), shape)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Net balance", color = secondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            BalanceCounter(
                shown(displayed.net, target.net, signed = true),
                signedBalance(target.net),
                Color.White,
                36.sp,
            )
            val status = when (target.net.signum()) {
                1 -> "Net amount to receive"
                -1 -> "Net amount to pay"
                else -> "Balances are even"
            }
            Text(status, color = secondary, fontSize = 12.sp, lineHeight = 16.sp)
        }

        HorizontalDivider(color = Color.White.copy(alpha = .14f))

        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BalanceBreakdown(
                label = "You’re owed",
                icon = Icons.Outlined.CallReceived,
                visibleAmount = shown(displayed.receivable, target.receivable),
                actualAmount = money(target.receivable.toPlainString()),
                amountColor = Lime,
                modifier = Modifier.weight(1f),
            )
            VerticalDivider(
                modifier = Modifier.fillMaxHeight(),
                color = Color.White.copy(alpha = .14f),
            )
            BalanceBreakdown(
                label = "You owe",
                icon = Icons.Outlined.CallMade,
                visibleAmount = shown(displayed.payable, target.payable),
                actualAmount = money(target.payable.toPlainString()),
                amountColor = Color.White,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BalanceBreakdown(
    label: String,
    icon: ImageVector,
    visibleAmount: String,
    actualAmount: String,
    amountColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = amountColor,
                modifier = Modifier.size(14.dp),
            )
            Text(label, color = Color(0xFFD6D0F2), fontSize = 12.sp, lineHeight = 16.sp)
        }
        BalanceCounter(visibleAmount, actualAmount, amountColor, 20.sp)
    }
}

@Composable
private fun BalanceCounter(
    visibleAmount: String,
    actualAmount: String,
    color: Color,
    fontSize: TextUnit,
) {
    Text(
        text = visibleAmount,
        // Screen readers should read the real balance, not every intermediate frame.
        modifier = Modifier.clearAndSetSemantics { contentDescription = actualAmount },
        style = MaterialTheme.typography.titleLarge.copy(
            fontFeatureSettings = "tnum",
            fontSize = fontSize,
            lineHeight = fontSize * 1.20f,
            fontWeight = FontWeight.SemiBold,
        ),
        color = color,
    )
}
