package com.punith.awkwardfree.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.punith.awkwardfree.R
import com.punith.awkwardfree.model.Due
import com.punith.awkwardfree.model.normalizePhone
import com.punith.awkwardfree.ui.components.*
import com.punith.awkwardfree.ui.theme.*
import com.punith.awkwardfree.util.money
import com.punith.awkwardfree.util.parseDueDateOrNull
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

@Composable
internal fun DuesDashboard(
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
    val projection = remember(dues, today) { projectDashboard(dues, today) }
    val open = projection.open
    val overdue = projection.overdue.size
    val overdueTotal = projection.overdueTotal
    val target = projection.balances
    val summary = projection.summary
    val displayed = remember { mutableStateOf(DashboardBalances.Zero) }
    val barFill = remember { mutableFloatStateOf(0f) }
    // Keep animation state outside the lazy item so scrolling cannot restart it.
    LaunchedEffect(target, animateBalances) {
        if (!animateBalances) {
            displayed.value = target
            barFill.floatValue = if ((target.receivable + target.payable).signum() > 0) 1f else 0f
            return@LaunchedEffect
        }
        val start = displayed.value
        val startFill = barFill.floatValue
        val targetFill = if ((target.receivable + target.payable).signum() > 0) 1f else 0f
        if (start.receivable.compareTo(target.receivable) != 0 ||
            start.payable.compareTo(target.payable) != 0 || startFill != targetFill
        ) {
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
            ) { fraction, _ ->
                displayed.value = interpolateBalances(start, target, fraction)
                barFill.floatValue = interpolateBarFill(startFill, targetFill, fraction)
            }
        }
        // Always finish at the exact stored decimal values.
        displayed.value = target
        barFill.floatValue = targetFill
    }
    val visible = remember(projection, query, filter) { projection.visible(query, filter) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp + barClearance),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        stringResource(R.string.nav_dues),
                        modifier = Modifier.semantics { heading() },
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        stringResource(R.string.loc_dues_your_payments_at_a_glance),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                    )
                }
                Box(
                    Modifier.size(42.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.ReceiptLong,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
        }
        item(key = "balance-summary") {
            AnimatedBalanceCard(displayed, barFill, target, summary)
        }
        if (overdue > 0 && filter != "Overdue") item {
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(14.dp)).padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.dues_overdue_total, overdue, money(overdueTotal.toPlainString())),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f),
                    fontSize = 12.sp,
                )
                TextButton(onClick = {
                    query = ""
                    filter = "Overdue"
                }) { Text(stringResource(R.string.loc_dues_review)) }
            }
        }
        if (dues.isNotEmpty() || query.isNotBlank()) item {
            OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                placeholder = { Text(stringResource(R.string.loc_dues_search_name_or_reason), color = MaterialTheme.colorScheme.onSurfaceVariant) }, label = { Text(stringResource(R.string.loc_dues_search_tabs)) },
                trailingIcon = if (query.isNotBlank()) { { IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.loc_dues_clear_search)) } } } else null,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = MaterialTheme.colorScheme.surface, focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline, focusedBorderColor = MaterialTheme.colorScheme.primary))
        }
        item {
            val scheme = MaterialTheme.colorScheme
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf("Open" to open.size, "Overdue" to overdue, "Settled" to projection.settled.size).forEach { (option, count) ->
                    val active = filter == option
                    val localizedOption = stringResource(when (option) {
                        "Overdue" -> R.string.common_overdue
                        "Settled" -> R.string.common_settled
                        else -> R.string.common_open
                    })
                    val filterLabel = stringResource(R.string.common_filter_count, localizedOption, count)
                    FilterChip(
                        selected = active,
                        onClick = { filter = option },
                        modifier = Modifier.heightIn(min = 48.dp),
                        label = {
                            Row(
                                Modifier.clearAndSetSemantics { contentDescription = filterLabel },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(localizedOption, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    count.toString(),
                                    modifier = Modifier.background(
                                        if (active) scheme.onPrimary.copy(alpha = .16f) else scheme.surfaceVariant,
                                        CircleShape,
                                    ).padding(horizontal = 6.dp, vertical = 3.dp),
                                    fontSize = 11.sp,
                                )
                            }
                        },
                        shape = RoundedCornerShape(50),
                        border = null,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = scheme.surface,
                            labelColor = scheme.onSurfaceVariant,
                            selectedContainerColor = scheme.primary,
                            selectedLabelColor = scheme.onPrimary,
                        ),
                    )
                }
                AssistChip(
                    onClick = friends,
                    label = { Text(stringResource(R.string.loc_dues_by_friend), fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Outlined.People, null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(when (filter) {
                    "Overdue" -> R.string.dues_overdue_title
                    "Settled" -> R.string.dues_settled_title
                    else -> R.string.dues_open_title
                }),
                    color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).semantics { heading() })
                Text(pluralStringResource(R.plurals.dues_item_count, visible.size, visible.size),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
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
                val emptyText = when {
                    dues.isEmpty() -> "Track money you lend or borrow."
                    query.isNotBlank() -> "Try a name, reason, amount or phone number."
                    filter == "Overdue" -> "No open tabs are past their due date."
                    filter == "Settled" -> "Paid tabs will appear here."
                    else -> "All your tabs are settled."
                }
                Text(emptyTitle, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(emptyText, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                if (query.isNotBlank()) TextButton(onClick = { query = "" }) {
                    Text(stringResource(R.string.loc_dues_clear_search))
                }
                if (dues.isEmpty()) TextButton(onClick = add) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp)); Text(stringResource(R.string.loc_dues_add_your_first_tab))
                }
            }
        }
        items(visible, key = { it.id }) { due ->
            DueCard(due, { details(due) }, { nudge(due) }, Modifier.animateItem())
        }
    }
}

/** Cached presentation data, independent of animation and search input. */
internal data class DashboardProjection(
    val open: List<Due>,
    val overdue: List<Due>,
    val settled: List<Due>,
    val overdueTotal: BigDecimal,
    val balances: DashboardBalances,
    val summary: String,
) {
    fun visible(
        query: String,
        filter: String,
    ): List<Due> {
        val candidates =
            when (filter) {
                "Overdue" -> overdue
                "Settled" -> settled
                else -> open
            }
        val search = query.trim()
        if (search.isEmpty()) return candidates
        val amount = search.removePrefix("₹").trim().replace(",", "").takeIf {
            it.length <= 18 && it.all { c -> c.isDigit() || c == '.' }
        }?.toBigDecimalOrNull()
        val digits = if (search.all { it.isDigit() || it in "+ ()-" }) search.filter(Char::isDigit) else ""
        return candidates.filter { due ->
            due.name.contains(search, ignoreCase = true) ||
                due.reason.contains(search, ignoreCase = true) ||
                (digits.length >= 4 && due.phone.filter(Char::isDigit).contains(digits)) ||
                (amount != null && (due.amount.toBigDecimalOrNull()?.compareTo(amount) == 0 ||
                    due.remaining().compareTo(amount) == 0))
        }
    }
}

internal fun projectDashboard(
    dues: List<Due>,
    today: LocalDate,
): DashboardProjection {
    // Parse once per record, not inside the sort comparator or on each query change.
    val dates = dues.associate { it.id to parseDueDateOrNull(it.date) }
    val sorted = dues.sortedWith(compareBy<Due> { dates[it.id] ?: LocalDate.MAX }.thenBy { it.id })
    val open = sorted.filterNot { it.settled }
    val overdue = open.filter { dates[it.id]?.isBefore(today) == true }
    val settled = sorted.filter { it.settled }
    var receivable = BigDecimal.ZERO
    var payable = BigDecimal.ZERO
    for (due in open) {
        if (due.owedByMe) {
            payable += due.remaining()
        } else {
            receivable += due.remaining()
        }
    }
    val balances = DashboardBalances(receivable, payable)
    return DashboardProjection(
        open = open,
        overdue = overdue,
        settled = settled,
        overdueTotal = overdue.fold(BigDecimal.ZERO) { sum, due -> sum + due.remaining() },
        balances = balances,
        summary = balanceSummary(open, balances, today),
    )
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

private val BalanceCoral = Color(0xFFFF9AA2)
private val BalanceSecondary = Color(0xFFD6D0F2)
private val BalanceNeutral = Color(0xFFE0DDF0)
private val BalanceZero = Color(0xFFD0C8EE)

internal fun receivableFraction(balances: DashboardBalances): Float {
    val total = balances.receivable + balances.payable
    if (total.signum() <= 0) return 0f
    return balances.receivable.divide(total, MathContext.DECIMAL64).toFloat().coerceIn(0f, 1f)
}

internal fun interpolateBarFill(from: Float, to: Float, fraction: Float): Float =
    (from + (to - from) * fraction.coerceIn(0f, 1f)).coerceIn(0f, 1f)

internal fun balanceSummary(open: List<Due>, balances: DashboardBalances, today: LocalDate): String {
    val active = open.filter { !it.settled && it.remaining().signum() > 0 }
    if (active.isEmpty()) return "No active payments"
    fun people(entries: List<Due>): Int = entries.map {
        it.name.trim().lowercase(Locale.ROOT) to normalizePhone(it.phone).orEmpty()
    }.distinct().size
    fun dates(entries: List<Due>): List<LocalDate> = entries.mapNotNull {
        parseDueDateOrNull(it.date)
    }
    val incoming = active.filterNot { it.owedByMe }
    val outgoing = active.filter { it.owedByMe }
    val incomingPeople = people(incoming)
    val outgoingPeople = people(outgoing)
    if (balances.net.signum() == 0) {
        return "${incoming.size} to receive · ${outgoing.size} to pay"
    }
    val side = if (balances.net.signum() > 0) incoming else outgoing
    val base = if (balances.net.signum() > 0) {
        if (incomingPeople == 1) "1 person owes you" else "$incomingPeople people owe you"
    } else {
        if (outgoingPeople == 1) "You owe 1 person" else "You owe $outgoingPeople people"
    }
    val dueDates = dates(side)
    val overdue = dueDates.count { it.isBefore(today) }
    val dueSoon = dueDates.count { !it.isBefore(today) && !it.isAfter(today.plusDays(6)) }
    return when {
        overdue > 0 -> "$base · $overdue overdue"
        dueSoon > 0 -> "$base · $dueSoon due this week"
        else -> base
    }
}

@Composable
private fun balanceDescription(target: DashboardBalances, summary: String): String {
    val description = when (target.net.signum()) {
        1 -> R.string.balance_accessibility_positive
        -1 -> R.string.balance_accessibility_negative
        else -> R.string.balance_accessibility_zero
    }
    return stringResource(
        description,
        money(target.net.abs().toPlainString()),
        money(target.receivable.toPlainString()),
        money(target.payable.toPlainString()),
        summary,
    )
}

@Composable
private fun AnimatedBalanceCard(
    displayedState: State<DashboardBalances>,
    barFill: State<Float>,
    target: DashboardBalances,
    summary: String,
) {
    val displayed = displayedState.value
    val counting = displayed != target
    val formatter = remember {
        NumberFormat.getNumberInstance(Locale("en", "IN")).apply { maximumFractionDigits = 0 }
    }
    fun digits(value: BigDecimal, finalValue: BigDecimal): String {
        if (!counting || value.compareTo(finalValue) == 0) {
            return money(finalValue.abs().toPlainString()).removePrefix("₹")
        }
        return formatter.format(value.abs().setScale(0, RoundingMode.DOWN))
    }

    val status = when (target.net.signum()) {
        1 -> stringResource(R.string.balance_ahead)
        -1 -> stringResource(R.string.balance_behind)
        else -> stringResource(R.string.balance_balanced)
    }
    val statusColor = when (target.net.signum()) {
        1 -> Lime
        -1 -> BalanceCoral
        else -> BalanceNeutral
    }
    val sign = when (displayed.net.signum()) {
        1 -> "+"
        -1 -> "−"
        else -> ""
    }
    val signColor = if (displayed.net.signum() < 0) BalanceCoral else Lime
    val shape = RoundedCornerShape(24.dp)
    val gradient = remember { Brush.linearGradient(listOf(Deep, Color(0xFF4B3BB5))) }
    val fontScale = LocalDensity.current.fontScale
    val description = balanceDescription(target, summary)

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth()
            .clip(shape)
            .background(gradient)
            .drawBehind {
                drawCircle(
                    color = Color.White.copy(alpha = .06f),
                    radius = size.width * .43f,
                    center = Offset(size.width * 1.03f, size.height * .03f),
                )
                drawCircle(
                    color = Lime.copy(alpha = .10f),
                    radius = size.width * .24f,
                    center = Offset(size.width * .01f, size.height * 1.03f),
                )
            }
            .clearAndSetSemantics { contentDescription = description }
            .padding(18.dp),
    ) {
        val stacked = fontScale >= 1.3f || maxWidth < 260.dp
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (stacked) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NetBalanceLabel()
                    BalanceStatusChip(status, statusColor)
                }
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.weight(1f)) { NetBalanceLabel() }
                    BalanceStatusChip(status, statusColor)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = buildAnnotatedString {
                        if (sign.isNotEmpty()) {
                            withStyle(SpanStyle(color = signColor, fontSize = 25.sp)) { append(sign) }
                        }
                        withStyle(SpanStyle(color = BalanceSecondary, fontSize = 25.sp)) { append("₹") }
                        append(digits(displayed.net, target.net))
                    },
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFeatureSettings = "tnum",
                        fontSize = 39.sp,
                        lineHeight = 47.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color.White,
                )
                Text(summary, color = BalanceSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            }

            BalanceProportionBar(displayedState, barFill)

            if (stacked) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BalanceTile(
                        stringResource(R.string.balance_receivable), Icons.Outlined.CallReceived,
                        digits(displayed.receivable, target.receivable), Lime,
                        target.receivable.signum() == 0, Modifier.fillMaxWidth(),
                    )
                    BalanceTile(
                        stringResource(R.string.common_you_owe), Icons.Outlined.CallMade,
                        digits(displayed.payable, target.payable), BalanceCoral,
                        target.payable.signum() == 0, Modifier.fillMaxWidth(),
                    )
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BalanceTile(
                        stringResource(R.string.balance_receivable), Icons.Outlined.CallReceived,
                        digits(displayed.receivable, target.receivable), Lime,
                        target.receivable.signum() == 0, Modifier.weight(1f).fillMaxHeight(),
                    )
                    BalanceTile(
                        stringResource(R.string.common_you_owe), Icons.Outlined.CallMade,
                        digits(displayed.payable, target.payable), BalanceCoral,
                        target.payable.signum() == 0, Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun NetBalanceLabel() {
    Text(
        stringResource(R.string.loc_dues_net_balance),
        color = BalanceSecondary,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = .7.sp,
    )
}

@Composable
private fun BalanceStatusChip(status: String, color: Color) {
    Row(
        Modifier.background(color.copy(alpha = .15f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(6.dp).background(color, CircleShape))
        Text(status, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun BalanceProportionBar(displayed: State<DashboardBalances>, fill: State<Float>) {
    Box(
        Modifier.fillMaxWidth().height(8.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = .14f))
            .drawBehind {
                val current = displayed.value
                val filledWidth = size.width * fill.value
                if (filledWidth > 0f) {
                    val incomingWidth = filledWidth * receivableFraction(current)
                    if (incomingWidth > 0f) {
                        drawRect(Lime, size = Size(incomingWidth, size.height))
                    }
                    if (filledWidth > incomingWidth) {
                        drawRect(
                            BalanceCoral,
                            topLeft = Offset(incomingWidth, 0f),
                            size = Size(filledWidth - incomingWidth, size.height),
                        )
                    }
                }
            },
    )
}

@Composable
private fun BalanceTile(
    label: String,
    icon: ImageVector,
    digits: String,
    accent: Color,
    zero: Boolean,
    modifier: Modifier = Modifier,
) {
    // Dim surfaces and decorative accents for zero while keeping text readable.
    val emphasis = if (zero) .55f else 1f
    val amountColor = if (zero) BalanceZero else accent
    Column(
        modifier.background(Color.White.copy(alpha = .09f * emphasis), RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                Modifier.size(24.dp).background(accent.copy(alpha = .17f * emphasis), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent.copy(alpha = emphasis), modifier = Modifier.size(14.dp))
            }
            Text(
                label, color = if (zero) BalanceZero else BalanceSecondary,
                fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = if (zero) BalanceNeutral else BalanceSecondary, fontSize = 14.sp)) {
                    append("₹")
                }
                append(digits)
            },
            color = amountColor,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFeatureSettings = "tnum",
                fontSize = 20.sp,
                lineHeight = 24.sp,
                fontWeight = if (zero) FontWeight.Medium else FontWeight.SemiBold,
            ),
        )
    }
}
