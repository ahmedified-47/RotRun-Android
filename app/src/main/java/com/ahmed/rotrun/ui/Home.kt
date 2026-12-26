package com.ahmed.rotrun.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.ahmed.rotrun.R
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.rotrun.data.SavedState
import com.ahmed.rotrun.data.UsageSnapshot
import com.ahmed.rotrun.logic.BrainHealthLevel
import com.ahmed.rotrun.logic.Scoring
import java.time.LocalTime

private val TodayOrange = Color(0xFFF8B15C)

@Composable
fun HomeScreen(
    state: SavedState,
    usage: UsageSnapshot,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onTalk: () -> Unit,
    onConnect: () -> Unit,
    lockout: Boolean = false,
    hour: Int = LocalTime.now().hour,
) {
    val scene = homeSceneFor(state.theme, rot().dark)
    val level = BrainHealthLevel.fromLabel(state.brainHealth)
    val health = Scoring.shownHealth(usage.authorized, usage.drainSeconds, state.focusMinutesToday(), level)
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        HomeHero(scene, state, health, refreshing, onRefresh, onTalk)
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Score(health, scene, refreshing, onRefresh)
            HealthBar(health, scene)
            if (lockout) LockoutBanner(scene)
            if (!usage.authorized) ConnectCard(scene, onConnect)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(Glyph.Skull, if (usage.authorized) Scoring.formatDuration(usage.todaySeconds) else "—", "Screen Time", scene, Modifier.weight(1f))
                StatCard(Glyph.Phone, if (usage.authorized) usage.pickups.toString() else "—", "Pickups", scene, Modifier.weight(1f))
                StatCard(Glyph.Padlock, Scoring.formatDuration(state.focusMinutesToday() * 60L), "Focus Time", scene, Modifier.weight(1f))
            }
            SectionTitle("Top Offenders", scene)
            Offenders(usage, scene)
            if (usage.authorized) {
                SectionTitle("Highlights", scene, Modifier.padding(top = 18.dp))
                PaceCard(usage, scene, hour)
                CompareCard(usage, scene)
                WeekCard(usage, scene)
            }
        }
    }
}

@Composable
private fun HomeHero(scene: HomeScene, state: SavedState, health: Int?, refreshing: Boolean, onRefresh: () -> Unit, onTalk: () -> Unit) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val height = top + 312.dp
    BoxWithConstraints(Modifier.fillMaxWidth().height(height)) {
        val density = LocalDensity.current
        val horizon = with(density) { (top + 192.dp).toPx() / height.toPx() }
        Canvas(Modifier.fillMaxSize()) { drawHomeScene(scene, horizon) }
        Box(Modifier.fillMaxWidth().padding(top = top + 14.dp, start = 20.dp, end = 20.dp).height(64.dp)) {
            Text(
                "ROTRUN",
                color = scene.ink,
                fontWeight = FontWeight.Black,
                fontSize = 30.sp,
                letterSpacing = 0.5.sp,
                modifier = Modifier.align(Alignment.Center),
            )
            Row(
                Modifier.align(Alignment.CenterStart),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HeaderRefresh(scene, refreshing, onRefresh)
                TalkRotButton(onTalk)
            }
            StreakPill(state.streak.coerceAtLeast(1), scene, Modifier.align(Alignment.CenterEnd))
        }
        HomeRot(
            energy = energyFor(health),
            theme = state.theme,
            interactive = true,
            onTap = onTalk,
            onLongPress = onTalk,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = top + 78.dp).size(width = 199.dp, height = 166.dp),
        )
    }
}

@Composable
private fun HeaderRefresh(scene: HomeScene, refreshing: Boolean, onRefresh: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape)
            .background(Color.White.copy(alpha = 0.22f))
            .clickable(enabled = !refreshing, onClick = onRefresh)
            .semantics { contentDescription = "Refresh" },
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (scene.light) scene.ink else Color.White
        Canvas(Modifier.size(18.dp)) {
            val stroke = 2.2.dp.toPx()
            drawArc(
                color = tint,
                startAngle = 40f,
                sweepAngle = 280f,
                useCenter = false,
                style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round),
            )
            val tip = androidx.compose.ui.graphics.Path().apply {
                moveTo(size.width * 0.72f, size.height * 0.08f)
                lineTo(size.width * 0.98f, size.height * 0.22f)
                lineTo(size.width * 0.70f, size.height * 0.38f)
                close()
            }
            drawPath(tip, tint)
        }
    }
}

@Composable
private fun TalkRotButton(onTalk: () -> Unit, unread: Boolean = false) {
    Box(
        Modifier.size(44.dp).clickable(onClick = onTalk).semantics { contentDescription = "Talk to Rot" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(40.dp).shadow(3.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.28f), spotColor = Color.Black.copy(alpha = 0.28f))
                .clip(CircleShape).background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.rot_wave_happy),
                contentDescription = null,
                modifier = Modifier.size(36.dp),
            )
        }
        if (unread) {
            Box(Modifier.align(Alignment.TopEnd).size(10.dp).clip(CircleShape).background(Color(0xFFF24752)))
        }
    }
}

@Composable
private fun StreakPill(streak: Int, scene: HomeScene, modifier: Modifier) {
    Box(
        modifier.size(62.dp).clip(CircleShape).background(if (scene.light) Color.White else Color.Black.copy(alpha = 0.1f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CartoonIcon(Glyph.Flame, Modifier.size(30.dp))
            Text(
                "$streak",
                color = if (scene.light) scene.ink else Color.Black,
                fontWeight = FontWeight.Black,
                fontSize = 15.sp,
                lineHeight = 15.sp,
                modifier = Modifier.offset(y = (-2).dp),
            )
        }
    }
}

@Composable
private fun OutlinedText(text: String, size: TextUnit, outline: Dp, modifier: Modifier = Modifier) {
    val stroke = with(LocalDensity.current) { outline.toPx() }
    Box(modifier) {
        Text(
            text,
            style = TextStyle(
                fontFamily = Nunito,
                fontWeight = FontWeight.Black,
                fontSize = size,
                color = Color.White,
                drawStyle = Stroke(stroke * 2, join = StrokeJoin.Round),
            ),
        )
        Text(text, style = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Black, fontSize = size, color = Color(0xFF111111)))
    }
}

@Composable
private fun Score(health: Int?, scene: HomeScene, refreshing: Boolean, onRefresh: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = !refreshing, onClick = onRefresh),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.Bottom,
    ) {
        OutlinedText(health?.toString() ?: "—", 84.sp, 4.dp)
        if (health != null) OutlinedText("%", 30.sp, 3.dp, Modifier.padding(start = 2.dp, bottom = 18.dp))
    }
}

@Composable
private fun HealthBar(health: Int?, scene: HomeScene) {
    val target = ((health ?: 0) / 100f).coerceIn(0f, 1f)
    val progress = remember { Animatable(0f) }
    LaunchedEffect(target) { progress.animateTo(target, tween(1100, easing = FastOutSlowInEasing)) }
    Box(
        Modifier.fillMaxWidth().height(24.dp).clip(CircleShape).background(Color.White.copy(alpha = if (scene.light) 1f else 0.86f))
            .then(if (scene.light) Modifier.border(1.dp, Color(0xFFE5E5EA), CircleShape) else Modifier)
            .padding(4.dp),
    ) {
        if (health != null) {
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(progress.value.coerceAtLeast(if (target > 0f) 0.04f else 0f))
                    .clip(CircleShape).background(scene.fill),
            )
        }
    }
}

@Composable
private fun LockoutBanner(scene: HomeScene) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF2B2224)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RotMascot(RotPose.Dizzy, Modifier.size(44.dp))
        Column(Modifier.padding(start = 12.dp)) {
            Text("Brain Health hit 0%", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
            Text("Blocked apps stay locked until it recovers.", color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp)
        }
    }
}

@Composable
private fun ConnectCard(scene: HomeScene, onConnect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(scene.card).clickable(onClick = onConnect).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Connect usage access", color = scene.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("Brain Health stays blank until you allow it", color = scene.soft, fontSize = 13.sp)
        }
        Text("›", color = scene.soft, fontWeight = FontWeight.Bold, fontSize = 22.sp)
    }
}

@Composable
private fun StatCard(glyph: Glyph, value: String, label: String, scene: HomeScene, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(scene.card).padding(vertical = 18.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CartoonIcon(glyph, Modifier.size(50.dp))
        Text(value, color = scene.ink, fontWeight = FontWeight.Black, fontSize = 24.sp, maxLines = 1, modifier = Modifier.padding(top = 12.dp))
        Text(label, color = scene.soft, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
private fun SectionTitle(title: String, scene: HomeScene, modifier: Modifier = Modifier) {
    Text(title, color = scene.ink, fontWeight = FontWeight.Black, fontSize = 22.sp, modifier = modifier.padding(top = 10.dp, start = 4.dp))
}

@Composable
private fun HomeCard(scene: HomeScene, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(scene.card)) { content() }
}

internal fun appCategory(context: Context, packageName: String): String {
    val info = runCatching { context.packageManager.getApplicationInfo(packageName, 0) }.getOrNull() ?: return "Other"
    if (info.category == ApplicationInfo.CATEGORY_UNDEFINED) return "Other"
    return ApplicationInfo.getCategoryTitle(context, info.category)?.toString() ?: "Other"
}

@Composable
private fun Offenders(usage: UsageSnapshot, scene: HomeScene) {
    val context = LocalContext.current
    val apps = usage.offenders.filter { it.seconds >= 60L }.take(5)
    HomeCard(scene) {
        if (apps.isEmpty()) {
            Text(
                if (usage.authorized) "Nothing yet today. Your most-used apps show up here." else "Connect usage access to see which apps eat your day.",
                color = scene.soft,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                modifier = Modifier.padding(20.dp),
            )
        } else {
            Column(Modifier.padding(vertical = 8.dp)) {
                apps.forEach { app ->
                    val category = remember(app.packageName) { appCategory(context, app.packageName) }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconTile(app.packageName, app.label, 48.dp)
                        Column(Modifier.padding(start = 16.dp).weight(1f)) {
                            Text(app.label, color = scene.ink, fontWeight = FontWeight.Black, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(category, color = scene.soft, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
                        }
                        Text(Scoring.formatDuration(app.seconds), color = scene.ink, fontWeight = FontWeight.Black, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

/** App icon on a white tile with a soft drop, like the reference rows. */
@Composable
fun IconTile(packageName: String, label: String, size: Dp) {
    Box(
        Modifier.size(size).shadow(3.dp, RoundedCornerShape(size * 0.26f)).clip(RoundedCornerShape(size * 0.26f)).background(Color.White).padding(size * 0.06f),
        contentAlignment = Alignment.Center,
    ) {
        val context = LocalContext.current
        val installed = remember(packageName) { runCatching { context.packageManager.getApplicationInfo(packageName, 0) }.isSuccess }
        if (installed) {
            AppGlyph(packageName, Modifier.fillMaxSize())
        } else {
            Text(label.take(1).uppercase(), color = Color(0xFF8E8E93), fontWeight = FontWeight.Black, fontSize = (size.value * 0.4f).sp)
        }
    }
}

@Composable
private fun Divider(scene: HomeScene) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(scene.ink.copy(alpha = 0.16f)))
}

@Composable
private fun PaceCard(usage: UsageSnapshot, scene: HomeScene, hour: Int) {
    HomeCard(scene) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(Scoring.paceLine(usage.aheadOfPace), color = scene.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 24.sp)
            Divider(scene)
            Row(horizontalArrangement = Arrangement.spacedBy(30.dp)) {
                LegendValue("Today", Scoring.formatDuration(usage.todaySeconds), TodayOrange, TodayOrange, scene)
                LegendValue("Average", Scoring.formatDuration(usage.avgSeconds), scene.soft, scene.ink, scene)
            }
            CumulativeChart(usage.hourlyToday, usage.hourlyAvg, hour, scene, Modifier.fillMaxWidth().height(220.dp))
            Row(Modifier.fillMaxWidth()) {
                Text("12 AM", color = scene.soft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text("11 PM", color = scene.soft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun LegendValue(label: String, value: String, dot: Color, valueColor: Color, scene: HomeScene) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
            Text(label, color = scene.soft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 5.dp))
        }
        Text(value, color = valueColor, fontWeight = FontWeight.Black, fontSize = 24.sp)
    }
}

internal fun cumulative(values: List<Float>): List<Float> {
    var sum = 0f
    return values.map { sum += it.coerceAtLeast(0f); sum }
}

@Composable
private fun CumulativeChart(today: List<Float>, average: List<Float>, hour: Int, scene: HomeScene, modifier: Modifier) {
    val todayRun = cumulative(today).take((hour + 1).coerceIn(1, 24))
    val avgRun = cumulative(average)
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) { reveal.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val avgLine = if (scene.light) Color(0xFFC7C7CC) else Color.White.copy(alpha = 0.42f)
    Canvas(modifier) {
        val peak = maxOf(avgRun.maxOrNull() ?: 0f, todayRun.maxOrNull() ?: 0f, 1f)
        val w = size.width
        val h = size.height
        fun point(i: Int, v: Float) = Offset(w * i / 23f, h - h * 0.94f * (v / peak) * reveal.value - 2f)
        fun line(values: List<Float>) = Path().apply {
            values.forEachIndexed { i, v -> point(i, v).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
        }
        drawPath(line(avgRun), avgLine, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(line(todayRun), TodayOrange, style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(TodayOrange, 5.dp.toPx(), point(todayRun.lastIndex, todayRun.last()))
    }
}

@Composable
private fun CompareCard(usage: UsageSnapshot, scene: HomeScene) {
    val max = maxOf(usage.todaySeconds, usage.avgSeconds, 1L).toFloat()
    val grey = if (scene.light) Color(0xFFD1D1D6) else Color.White.copy(alpha = 0.38f)
    HomeCard(scene) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                Scoring.comparisonLine(usage.todaySeconds, usage.avgSeconds),
                color = scene.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 24.sp,
            )
            Spacer(Modifier.height(4.dp))
            CompareRow(Scoring.formatDuration(usage.todaySeconds), "Today", usage.todaySeconds / max, TodayOrange, scene)
            CompareRow(Scoring.formatDuration(usage.avgSeconds), "7-day avg", usage.avgSeconds / max, grey, scene)
        }
    }
}

@Composable
private fun CompareRow(value: String, label: String, fraction: Float, color: Color, scene: HomeScene) {
    val grow = remember { Animatable(0f) }
    LaunchedEffect(fraction) { grow.animateTo(fraction.coerceIn(0.03f, 1f), tween(900, easing = FastOutSlowInEasing)) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, color = scene.ink, fontWeight = FontWeight.Black, fontSize = 24.sp)
            Text(label, color = scene.soft, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp, bottom = 3.dp))
        }
        Box(Modifier.fillMaxWidth(grow.value).height(10.dp).clip(CircleShape).background(color))
    }
}

@Composable
private fun WeekCard(usage: UsageSnapshot, scene: HomeScene) {
    val peak = maxOf(usage.week.maxOfOrNull { it.seconds } ?: 0L, usage.avgSeconds, 1L).toFloat() * 1.12f
    val bar = if (scene.light) Color(0xFFD1D1D6) else Color.White.copy(alpha = 0.32f)
    val plot = 168.dp
    val labels = 22.dp
    val avgFraction = (usage.avgSeconds / peak).coerceIn(0f, 1f)
    HomeCard(scene) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(Scoring.weeklyLine(usage.avgSeconds), color = scene.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 24.sp)
            Divider(scene)
            Box(Modifier.fillMaxWidth().height(plot + labels)) {
                Row(Modifier.fillMaxSize()) {
                    Column(Modifier.weight(0.40f).fillMaxHeight().padding(end = 8.dp, bottom = labels)) {
                        Spacer(Modifier.weight((1f - avgFraction).coerceAtLeast(0.08f)))
                        Text("Average", color = scene.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(Scoring.formatDuration(usage.avgSeconds), color = scene.ink, fontWeight = FontWeight.Black, fontSize = 24.sp)
                            Text("per day", color = scene.soft, fontSize = 12.sp, modifier = Modifier.padding(start = 5.dp, bottom = 4.dp))
                        }
                        Spacer(Modifier.weight(avgFraction.coerceAtLeast(0.08f)))
                    }
                    Column(Modifier.weight(0.60f).fillMaxHeight()) {
                        Row(
                            Modifier.fillMaxWidth().height(plot),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            usage.week.forEach { day ->
                                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                                    Box(
                                        Modifier.fillMaxWidth()
                                            .height((plot * (day.seconds / peak)).coerceAtLeast(4.dp))
                                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                            .background(bar),
                                    )
                                }
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth().height(labels),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            usage.week.forEach { day ->
                                Text(
                                    day.label,
                                    color = scene.soft,
                                    fontSize = 12.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
                Box(
                    Modifier.align(Alignment.BottomStart)
                        .padding(bottom = labels + plot * avgFraction)
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(TodayOrange),
                )
            }
        }
    }
}
