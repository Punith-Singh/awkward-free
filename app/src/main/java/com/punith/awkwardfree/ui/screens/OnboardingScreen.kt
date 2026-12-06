package com.punith.awkwardfree.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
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
    val pages = remember {
        listOf(
            IntroPage("01 / YOUR BALANCE", "Money made\nsimple.", "Know what you owe and what you’re owed. Keep every shared expense in one clear place."),
            IntroPage("02 / SHARED EXPENSES", "Split without\nthe stress.", "Divide expenses, track individual shares and settle up at your own pace."),
            IntroPage("03 / SMART REMINDERS", "Never miss\na payment.", "Get timely reminders for money to pay or collect. Send a friendly nudge whenever you need to.")
        )
    }
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    val scheme = MaterialTheme.colorScheme
    fun goTo(index: Int) {
        scope.launch { pager.animateScrollToPage(index, animationSpec = tween(340)) }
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
                Text("Awkward-Free", color = scheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onFinish) { Text("Skip", color = scheme.onSurfaceVariant) }
            }
            HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { index ->
                val current = pages[index]
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 20.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    PremiumIntroVisual(index, Modifier.fillMaxWidth().height(visualHeight).graphicsLayer {
                        val offset = (pager.currentPage - index) + pager.currentPageOffsetFraction
                        val distance = abs(offset).coerceIn(0f, 1f)
                        alpha = 1f - .35f * distance
                        scaleX = 1f - .05f * distance
                        scaleY = scaleX
                        translationX = offset * size.width * .10f
                    })
                    Spacer(Modifier.height(30.dp))
                    Text(current.eyebrow, color = scheme.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    Spacer(Modifier.height(10.dp))
                    Text(current.title, color = scheme.onSurface, fontSize = 34.sp, lineHeight = 39.sp,
                        letterSpacing = (-1).sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    Text(current.description, color = scheme.onSurfaceVariant, fontSize = 15.sp, lineHeight = 23.sp)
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
                if (page > 0) TextButton(onClick = { goTo(page - 1) }) { Text("Back") }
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

@Composable private fun PremiumIntroVisual(page: Int, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(28.dp)
    val soft = Color(0xFFDAD3F5)
    val lime = Color(0xFFD9F99D)
    BoxWithConstraints(modifier.clip(shape).background(Brush.linearGradient(listOf(Color(0xFF241D50), Color(0xFF403275)))), contentAlignment = Alignment.Center) {
        // Decorative rings are intentionally static; movement comes from the swipe.
        Box(Modifier.align(Alignment.TopEnd).offset(x = 44.dp, y = (-46).dp).size(178.dp).border(1.dp, Color.White.copy(alpha = .12f), CircleShape))
        Box(Modifier.align(Alignment.BottomStart).offset(x = (-56).dp, y = 56.dp).size(180.dp).border(1.dp, Color.White.copy(alpha = .10f), CircleShape))
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (page) {
                0 -> {
                    IntroPanel {
                        Text("NET BALANCE", color = soft, fontSize = 10.sp, letterSpacing = 1.sp)
                        Text("+₹2,450", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 30.sp)
                        HorizontalDivider(color = Color.White.copy(alpha = .14f))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text("To collect", color = soft, fontSize = 11.sp)
                                Text("₹3,200", color = lime, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Column(Modifier.weight(1f)) {
                                Text("To pay", color = soft, fontSize = 11.sp)
                                Text("₹750", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                1 -> {
                    IntroPanel {
                        Text("Weekend dinner", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("₹1,800 · 3 equal shares", color = soft, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(3) { index ->
                                Box(Modifier.weight(1f).height(6.dp).background(if (index == 0) lime else Color.White.copy(alpha = .22f), CircleShape))
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("1 of 3 settled", color = lime, fontSize = 11.sp)
                            Text("₹600 each", color = Color.White, fontSize = 11.sp)
                        }
                    }
                }
                else -> {
                    IntroPanel {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(36.dp).background(lime, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Notifications, null, tint = Color(0xFF241D50), modifier = Modifier.size(20.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text("Payment reminder", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("Tomorrow · 9:00 AM", color = soft, fontSize = 11.sp)
                            }
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = .14f))
                        Text("₹750 to pay", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text("Review payment", color = lime, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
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
