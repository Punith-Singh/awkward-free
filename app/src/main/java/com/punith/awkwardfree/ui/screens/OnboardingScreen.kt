package com.punith.awkwardfree.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.launch
import kotlin.math.*

private val Night = Color(0xFF100D19)
private val Silver = Color(0xFFE9E4F2)
private val Lilac = Color(0xFFB9A7F9)
private val Dim = Color(0xFFB6AFCA)
private data class CinemaPage(val label: String, val title: String, val body: String)

@Composable internal fun OnboardingScreen(onFinish: () -> Unit) {
    val pages = remember { listOf(
        CinemaPage("01 — BALANCE", "Money.\nIn balance.", "See what you owe and what’s owed to you, without the mental arithmetic."),
        CinemaPage("02 — SHARED EXPENSES", "Share the cost.\nNot the stress.", "Split expenses with friends and keep every share accounted for."),
        CinemaPage("03 — REMINDERS", "Right time.\nRight nudge.", "Stay on top of upcoming payments with reminders that work on your schedule.")
    ) }
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    fun goTo(index: Int) { scope.launch { pager.animateScrollToPage(index, animationSpec = tween(560, easing = FastOutSlowInEasing)) } }
    BackHandler(pager.currentPage > 0) { goTo(pager.currentPage - 1) }
    // Deliberately dark cinematic stage in both app themes, with fixed high-contrast text.
    BoxWithConstraints(Modifier.fillMaxSize().background(Night).safeDrawingPadding()) {
        val width = maxWidth.coerceAtMost(540.dp)
        val artworkHeight = (maxHeight * .47f).coerceIn(180.dp, 370.dp)
        Column(Modifier.align(Alignment.TopCenter).width(width).fillMaxHeight().padding(horizontal = 24.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("awkward-free.", color = Silver, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onFinish) { Text("Skip", color = Dim) }
            }
            HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { index ->
                val page = pages[index]
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 12.dp), verticalArrangement = Arrangement.Center) {
                    CinemaArtwork(index, index == pager.settledPage, Modifier.fillMaxWidth().height(artworkHeight).graphicsLayer {
                        val offset = pager.currentPage - index + pager.currentPageOffsetFraction
                        val d = abs(offset).coerceIn(0f, 1f)
                        alpha = 1f - .5f * d
                        scaleX = 1f - .09f * d
                        scaleY = scaleX
                        translationX = offset * size.width * .17f
                    })
                    Spacer(Modifier.height(12.dp))
                    Text(page.label, color = Lilac, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(14.dp))
                    Text(page.title, color = Silver, fontSize = 38.sp, lineHeight = 43.sp, letterSpacing = (-1.6).sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(14.dp))
                    Text(page.body, color = Dim, fontSize = 15.sp, lineHeight = 23.sp)
                }
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    pages.indices.forEach { index ->
                        val segment by animateDpAsState(if (pager.currentPage == index) 32.dp else 13.dp, animationSpec = tween(300), label = "progress")
                        Box(Modifier.width(segment).height(3.dp).background(if (pager.currentPage == index) Lilac else Dim.copy(alpha = .28f), CircleShape))
                    }
                }
                if (pager.currentPage > 0) TextButton(onClick = { goTo(pager.currentPage - 1) }) { Text("Back", color = Dim) }
            }
            Button(onClick = { if (pager.currentPage == pages.lastIndex) onFinish() else goTo(pager.currentPage + 1) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Silver, contentColor = Night)) {
                Text(if (pager.currentPage == pages.lastIndex) "Get started" else "Continue", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(10.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, modifier = Modifier.size(19.dp))
            }
        }
    }
}

@Composable private fun CinemaArtwork(page: Int, active: Boolean, modifier: Modifier = Modifier) {
    // Frame-driven animation only on the settled page. The Compose animation clock respects system duration scale.
    val clock = if (active) {
        val transition = rememberInfiniteTransition(label = "cinematic light")
        val phase by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(6500, easing = LinearEasing), RepeatMode.Reverse), label = "slow light sweep")
        phase
    } else .5f
    Canvas(modifier.semantics { contentDescription = when(page) { 0 -> "Sculptural balance rings"; 1 -> "Interlocking metallic links"; else -> "A luminous orbital ring" } }) {
        val u = size.minDimension
        val c = Offset(size.width / 2, size.height * .48f)
        val breath = sin(clock * PI).toFloat()
        drawCircle(Brush.radialGradient(listOf(Color(0xFF7452D8).copy(alpha = .25f), Color(0xFF452D83).copy(alpha = .10f), Color.Transparent), c, u * .48f), u * .48f, c)
        val y = breath * u * .022f
        val center = c.copy(y = c.y - y)
        // Soft floor reflection, restrained rather than a pulsing neon effect.
        drawOval(Brush.radialGradient(listOf(Color(0xFF8F70DD).copy(alpha = .19f), Color.Transparent), Offset(c.x, c.y + u * .34f), u * .32f),
            topLeft = Offset(c.x - u * .32f, c.y + u * .29f), size = Size(u * .64f, u * .10f))
        when(page) {
            0 -> {
                metalRing(center.copy(x = center.x - u * .07f), u * .55f, u * .32f, -35f + clock * 10f, u * .073f, clock)
                metalRing(center.copy(x = center.x + u * .07f), u * .55f, u * .32f, 35f - clock * 10f, u * .073f, 1f - clock)
            }
            1 -> {
                metalRing(Offset(center.x - u * .13f, center.y - u * .06f), u * .44f, u * .29f, -35f, u * .065f, clock)
                metalRing(Offset(center.x + u * .13f, center.y + u * .06f), u * .44f, u * .29f, -35f + clock * 9f, u * .065f, 1f - clock)
            }
            else -> {
                metalRing(center, u * .66f, u * .39f, -28f + clock * 10f, u * .047f, clock)
                metalRing(center, u * .42f, u * .42f, 0f, u * .045f, 1f - clock)
                val dot = Offset(center.x + u * .105f, center.y - u * .13f)
                drawCircle(Brush.radialGradient(listOf(Color(0xFFF8F4FF), Color(0xFFBBA3FF), Color(0xFF51378B)), dot - Offset(u * .018f, u * .018f), u * .09f), u * .055f, dot)
            }
        }
    }
}

private fun DrawScope.metalRing(center: Offset, width: Float, height: Float, angle: Float, thickness: Float, light: Float) {
    val top = Offset(center.x - width / 2, center.y - height / 2)
    val oval = Size(width, height)
    rotate(angle, center) {
        drawOval(Color.Black.copy(alpha = .58f), top + Offset(0f, thickness * .25f), oval, style = Stroke(thickness * 1.13f))
        drawOval(Brush.linearGradient(listOf(Color(0xFF382B57), Color(0xFF8F78BD), Color(0xFFF0E9FF), Color(0xFF64508A), Color(0xFF211A38)),
            start = top + Offset(width * light * .25f, 0f), end = top + Offset(width, height)), top, oval, style = Stroke(thickness))
        drawOval(Brush.linearGradient(listOf(Color.White.copy(alpha = .7f), Color.Transparent, Color(0xFFC5A8FF).copy(alpha = .55f)),
            start = top, end = top + Offset(width, height)), top, oval, style = Stroke(thickness * .10f))
    }
}
