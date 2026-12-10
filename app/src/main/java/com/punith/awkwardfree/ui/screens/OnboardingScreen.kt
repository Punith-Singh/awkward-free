package com.punith.awkwardfree.ui.screens

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.punith.awkwardfree.R

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class IntroPage(val eyebrow: String, val title: String, val description: String)

@Composable internal fun OnboardingScreen(onFinish: () -> Unit) {
    val pages = listOf(
        IntroPage(stringResource(R.string.intro_eyebrow_balance), stringResource(R.string.intro_balance_title), stringResource(R.string.intro_balance_desc)),
        IntroPage(stringResource(R.string.intro_eyebrow_split), stringResource(R.string.intro_split_title), stringResource(R.string.intro_split_desc)),
        IntroPage(stringResource(R.string.intro_eyebrow_reminders), stringResource(R.string.intro_reminders_title), stringResource(R.string.intro_reminders_desc)),
    )
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    val scheme = MaterialTheme.colorScheme
    fun goTo(index: Int) {
        scope.launch { pager.animateScrollToPage(index, animationSpec = tween(480, easing = FastOutSlowInEasing)) }
    }
    BackHandler(page > 0) { goTo(page - 1) }
    BoxWithConstraints(Modifier.fillMaxSize().background(scheme.background).safeDrawingPadding()) {
        val contentWidth = maxWidth.coerceAtMost(480.dp)
        val visualHeight = (maxHeight * .40f).coerceIn(180.dp, 290.dp)
        Column(
            Modifier.align(Alignment.TopCenter).width(contentWidth).fillMaxHeight()
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(scheme.primary), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.ReceiptLong, null, tint = scheme.onPrimary, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.loc_onboarding_awkward_free), color = scheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onFinish) { Text(stringResource(R.string.loc_onboarding_skip), color = scheme.onSurfaceVariant) }
            }
            HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { index ->
                val current = pages[index]
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 20.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    PremiumIntroVisual(index, pager.settledPage == index, Modifier.fillMaxWidth().height(visualHeight).graphicsLayer {
                        val offset = (pager.currentPage - index) + pager.currentPageOffsetFraction
                        val distance = abs(offset).coerceIn(0f, 1f)
                        alpha = 1f - .35f * distance
                        scaleX = 1f - .05f * distance
                        scaleY = scaleX
                        translationX = offset * size.width * .10f
                    })
                    Spacer(Modifier.height(30.dp))
                    Column(Modifier.graphicsLayer {
                        val distance = abs(pager.currentPage - index + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                        alpha = 1f - .55f * distance
                        translationY = distance * 12.dp.toPx()
                    }) {
                    Text(current.eyebrow, color = scheme.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    Spacer(Modifier.height(10.dp))
                    Text(current.title, modifier = Modifier.semantics { heading() }, color = scheme.onSurface, fontSize = 34.sp, lineHeight = 39.sp,
                        letterSpacing = (-1).sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    Text(current.description, color = scheme.onSurfaceVariant, fontSize = 15.sp, lineHeight = 23.sp)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    pages.indices.forEach { index ->
                        val width by animateDpAsState(if (index == page) 24.dp else 7.dp, animationSpec = tween(220), label = "page indicator")
                        Box(Modifier.width(width).height(5.dp).background(
                            if (index == page) scheme.primary else scheme.primary.copy(alpha = .20f), CircleShape))
                    }
                }
                if (page > 0) TextButton(onClick = { goTo(page - 1) }) { Text(stringResource(R.string.loc_onboarding_back)) }
                else Spacer(Modifier.height(48.dp))
            }
            Button(onClick = { if (page == pages.lastIndex) onFinish() else goTo(page + 1) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(18.dp)) {
                Text(if (page == pages.lastIndex) "Get started" else "Continue", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

private fun rupees(amount: Int): String = "₹" + NumberFormat.getIntegerInstance(Locale("en", "IN")).format(amount)

@Composable private fun PremiumIntroVisual(page: Int, active: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(28.dp)
    val soft = Color(0xFFDAD3F5)
    val lime = Color(0xFFD9F99D)
    val motion = remember(page) { Animatable(0f) }
    val detail = remember(page) { Animatable(0f) }
    val sheen = remember(page) { Animatable(-1f) }
    LaunchedEffect(page, active) {
        if (!active) {
            motion.snapTo(0f)
            detail.snapTo(0f)
            sheen.snapTo(-1f)
            return@LaunchedEffect
        }
        // Play a finite product demonstration on arrival; replay on returning to this page.
        // All timings use the Compose animation clock and respect system animator duration scale.
        motion.snapTo(0f)
        detail.snapTo(0f)
        sheen.snapTo(-1f)
        launch { motion.animateTo(1f, tween(760, easing = FastOutSlowInEasing)) }
        launch {
            detail.animateTo(1f, tween(if (page == 0) 1050 else 650, delayMillis = 240, easing = FastOutSlowInEasing))
        }
        launch {
            sheen.animateTo(1.3f, tween(1250, delayMillis = 420, easing = LinearEasing))
        }
    }
    val progress = motion.value
    val value = detail.value
    Box(modifier.clip(shape).background(Brush.linearGradient(listOf(Color(0xFF241D50), Color(0xFF4B3BB5)))), contentAlignment = Alignment.Center) {
        Box(Modifier.align(Alignment.TopEnd).offset(x = 44.dp, y = (-46).dp).size(178.dp).border(1.dp, Color.White.copy(alpha = .12f), CircleShape))
        Box(Modifier.align(Alignment.BottomStart).offset(x = (-56).dp, y = 56.dp).size(180.dp).border(1.dp, Color.White.copy(alpha = .10f), CircleShape))
        val description = when(page) {
            0 -> "Example net balance: 2,450 rupees. Collect 3,200 rupees and pay 750 rupees."
            1 -> "Example dinner expense: 1,800 rupees split equally between three people, one share settled."
            else -> "Example payment reminder: 750 rupees to pay tomorrow at 9 AM."
        }
        Column(Modifier.fillMaxWidth().padding(18.dp).clearAndSetSemantics { contentDescription = description }.graphicsLayer {
            alpha = .38f + .62f * progress
            translationY = (1f - progress) * 16.dp.toPx()
            scaleX = .96f + .04f * progress
            scaleY = scaleX
        }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (page) {
                0 -> {
                    val collect = (3200 * value).roundToInt()
                    val pay = (750 * value).roundToInt()
                    IntroPanel {
                        Text(stringResource(R.string.loc_onboarding_net_balance), color = soft, fontSize = 10.sp, letterSpacing = 1.sp)
                        Text("+" + rupees(collect - pay), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 30.sp,
                            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"))
                        HorizontalDivider(color = Color.White.copy(alpha = .14f))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.loc_onboarding_to_collect), color = soft, fontSize = 11.sp)
                                Text(rupees(collect), color = lime, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.loc_onboarding_to_pay), color = soft, fontSize = 11.sp)
                                Text(rupees(pay), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"))
                            }
                        }
                    }
                }
                1 -> {
                    IntroPanel {
                        Text(stringResource(R.string.loc_onboarding_weekend_dinner), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.loc_onboarding_1_800_3_equal_shares), color = soft, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(3) { index ->
                                Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = .22f))) {
                                    if (index == 0) Box(Modifier.fillMaxHeight().fillMaxWidth(value).background(lime, CircleShape))
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (value >= .995f) "1 of 3 settled" else "0 of 3 settled", color = lime, fontSize = 11.sp)
                            Text(stringResource(R.string.loc_onboarding_600_each), color = Color.White, fontSize = 11.sp)
                        }
                    }
                }
                else -> {
                    IntroPanel {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(36.dp).graphicsLayer {
                                scaleX = .8f + .2f * value
                                scaleY = scaleX
                                alpha = .5f + .5f * value
                            }.background(lime, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Notifications, null, tint = Color(0xFF241D50), modifier = Modifier.size(20.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.loc_onboarding_payment_reminder), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(stringResource(R.string.loc_onboarding_tomorrow_9_00_am), color = soft, fontSize = 11.sp)
                            }
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = .14f))
                        Column(Modifier.graphicsLayer { alpha = value; translationY = (1f - value) * 8.dp.toPx() }) {
                            Text(stringResource(R.string.loc_onboarding_750_to_pay), color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text(stringResource(R.string.loc_onboarding_review_payment), color = lime, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        // One soft highlight moves across the scene, then stops; no distracting infinite loops.
        Canvas(Modifier.matchParentSize()) {
            val x = sheen.value * size.width
            val band = size.width * .28f
            drawRect(
                brush = Brush.linearGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = .055f), Color.Transparent),
                    start = Offset(x - band, 0f), end = Offset(x + band, size.height * .25f)
                ),
                topLeft = Offset.Zero,
                size = Size(size.width, size.height)
            )
        }
    }
}

@Composable private fun IntroPanel(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().background(Color.White.copy(alpha = .09f), shape)
            .border(1.dp, Color.White.copy(alpha = .19f), shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}
