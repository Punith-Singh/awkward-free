package com.punith.awkwardfree.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.res.stringResource
import com.punith.awkwardfree.R

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.punith.awkwardfree.model.*
import com.punith.awkwardfree.ui.theme.*
import com.punith.awkwardfree.util.*
import java.time.LocalDate

// Animate the current content in place. Never keep an outgoing form or its BackHandler alive.
@Composable
internal fun Modifier.revealOnChange(
    value: Any?,
    distance: Dp = 8.dp,
): Modifier {
    val scale = rememberCoroutineScope().coroutineContext[MotionDurationScale]
    if (scale?.scaleFactor == 0f) return this
    val fraction = remember(value) { Animatable(0f) }
    LaunchedEffect(fraction) {
        fraction.animateTo(1f, tween(190))
    }
    return graphicsLayer {
        val remaining = 1f - fraction.value
        alpha = 1f - remaining * .55f
        translationY = remaining * distance.toPx()
    }
}

@Composable
internal fun Modifier.pressFeedback(source: MutableInteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val factor = animateFloatAsState(
        targetValue = if (pressed) .965f else 1f,
        animationSpec = tween(if (pressed) 70 else 140),
        label = "Button press",
    )
    return graphicsLayer {
        scaleX = factor.value
        scaleY = factor.value
    }
}

@Composable internal fun Heading(eyebrow: String, title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) { Text(eyebrow.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Violet, letterSpacing = .6.sp); Text(title, modifier = Modifier.semantics { heading() }, fontSize = 27.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface); Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}
@Composable internal fun Modifier.softCard(shape: Shape = RoundedCornerShape(20.dp), elevation: Dp = 0.dp): Modifier =
    shadow(elevation, shape, ambientColor = Violet.copy(alpha = .10f), spotColor = Violet.copy(alpha = .12f))
        .background(MaterialTheme.colorScheme.surface, shape)
        .border(1.dp, MaterialTheme.colorScheme.outline, shape)

@Composable internal fun StatusChip(text: String, background: Color, foreground: Color) {
    Row(
        Modifier.background(background, RoundedCornerShape(50)).padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(Modifier.size(6.dp).background(foreground, CircleShape))
        Text(text, color = foreground, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable internal fun BackHeader(label: String, back: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconButton(onClick = back, modifier = Modifier.size(48.dp)) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.loc_components_go_back), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp)) }
        Text(label, modifier = Modifier.weight(1f).semantics { heading() }, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
    }
}
@Composable internal fun Pill(text: String, bg: Color, fg: Color, onClick: (() -> Unit)? = null) {
    val background by animateColorAsState(bg, tween(160), label = "Pill background")
    val foreground by animateColorAsState(fg, tween(160), label = "Pill text")
    val modifier = Modifier.background(background, RoundedCornerShape(50))
    val target = if (onClick == null) modifier else modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick)
    Text(
        text,
        target.padding(horizontal = 12.dp, vertical = 7.dp),
        color = foreground,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        maxLines = 1,
    )
}
@Composable internal fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactions = remember { MutableInteractionSource() }
    Button(
        interactionSource = interactions,
        onClick = onClick,
        modifier = modifier.pressFeedback(interactions).fillMaxWidth().heightIn(min = 52.dp),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
        shape = RoundedCornerShape(16.dp),
        elevation = null
    ) { Text(text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp) }
}

private val AvatarTints = listOf(
    Color(0xFFFFE5D9) to Color(0xFFAA4F31),
    Color(0xFFE4DFFF) to Color(0xFF5B45C5),
    Color(0xFFDDF6EA) to Color(0xFF116A47),
    Color(0xFFFFF0D2) to Color(0xFF865300),
    Color(0xFFDCEBFF) to Color(0xFF245AA8),
    Color(0xFFFCE1F0) to Color(0xFF9B286F)
)

@Composable internal fun Avatar(name: String) {
    val (background, foreground) = AvatarTints[(name.trim().lowercase().hashCode() and Int.MAX_VALUE) % AvatarTints.size]
    Box(Modifier.size(44.dp).background(background, CircleShape).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        Text(name.trim().take(1).uppercase(), color = foreground, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
    }
}
@Composable
internal fun DueCard(
    d: Due,
    onClick: () -> Unit,
    onNudge: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val today = LocalDate.now()
    val dueDate = runCatching { LocalDate.parse(d.date) }.getOrNull()
    val overdue = !d.settled && dueDate?.isBefore(today) == true
    val soon = !d.settled && dueDate != null && !overdue && !dueDate.isAfter(today.plusDays(6))
    val status = when {
        d.settled -> stringResource(R.string.common_settled)
        overdue -> stringResource(R.string.common_overdue)
        soon -> stringResource(R.string.common_due_soon)
        else -> stringResource(R.string.common_open)
    }
    val statusColor = when {
        overdue -> scheme.error
        d.settled -> scheme.primary
        else -> scheme.onSurfaceVariant
    }
    val amount = money(if (d.settled) d.amount else d.remaining().toPlainString())
    val direction = stringResource(if (d.owedByMe) R.string.common_you_owe else R.string.common_owed_to_you)
    val detailsLabel = stringResource(R.string.common_open_details)
    val reminderLabel = stringResource(R.string.common_remind_person, d.name)
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .fillMaxWidth()
            .softCard(shape)
            .clip(shape)
            .clickable(role = Role.Button, onClickLabel = detailsLabel, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Avatar(d.name)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(d.name, color = scheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(d.reason, color = scheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Column(Modifier.weight(.8f), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(amount, color = if (d.settled) scheme.onSurface else if (d.owedByMe) scheme.error else scheme.primary,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold))
                if (!d.settled) Text(direction, color = scheme.onSurfaceVariant, fontSize = 11.sp)
            }
        }
        HorizontalDivider(color = scheme.outline.copy(alpha = .35f))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 32.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(status, color = statusColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                if (!d.settled) Text(dateLabel(d.date), color = scheme.onSurfaceVariant, fontSize = 11.sp)
            }
            if (!d.settled && !d.owedByMe) {
                TextButton(onClick = onNudge, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = reminderLabel }) {
                    Icon(Icons.Outlined.ChatBubbleOutline, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.loc_components_remind), fontWeight = FontWeight.Medium)
                }
            } else {
                Icon(Icons.Outlined.ChevronRight, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
    }
}
@Composable internal fun EmptyCard(title: String, subtitle: String) { Column(Modifier.fillMaxWidth().softCard(RoundedCornerShape(20.dp), 2.dp).padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface); Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
@Composable internal fun Input(value: String, change: (String) -> Unit, label: String, placeholder: String, keyboard: KeyboardType = KeyboardType.Text) {
    var focused by remember { mutableStateOf(false) }
    val ring by animateColorAsState(if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, label = "input focus")
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, shape)
            .border(if (focused) 1.5.dp else 1.dp, ring, shape)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(label.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        BasicTextField(value = value, onValueChange = change, modifier = Modifier.fillMaxWidth().semantics { contentDescription = label }.onFocusChanged { focused = it.isFocused }, singleLine = true,
            textStyle = TextStyle(fontFamily = Jakarta, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) {
                        Text(placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
                    }
                    inner()
                }
            })
    }
}
@Composable internal fun EmptyFallback(home: () -> Unit) { Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) { EmptyCard(stringResource(R.string.common_tab_missing), stringResource(R.string.common_tab_deleted)); Spacer(Modifier.height(16.dp)); PrimaryButton(stringResource(R.string.common_back_home), home) } }
