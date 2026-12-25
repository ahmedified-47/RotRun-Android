package com.ahmed.rotrun.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.rotrun.data.SavedState
import com.ahmed.rotrun.data.UsageSnapshot
import com.ahmed.rotrun.logic.BrainHealthLevel
import com.ahmed.rotrun.logic.Scoring
import kotlinx.coroutines.delay

data class HomeThemeColors(
    val backdrop: Color,
    val backdropGradientEnd: Color,
    val hill: Color,
    val hillShadow: Color,
    val titleText: Color,
    val scoreText: Color,
    val captionText: Color,
    val healthBarTrack: Color,
    val healthBarFill: Color,
    val statCardBackground: Color,
    val statCardText: Color,
    val statCardCaption: Color,
    val statCardIconBg: Color,
    val offendersCardBg: Color,
    val offendersCardText: Color,
    val offendersDivider: Color,
    val sectionTitle: Color,
    val streakPillBg: Brush,
    val isLight: Boolean
)

fun homeThemeColorsFor(theme: String, isDark: Boolean): HomeThemeColors {
    return when (theme) {
        "Grassy" -> HomeThemeColors(
            backdrop = Color(0xFF8CD1ED),
            backdropGradientEnd = Color(0xFF6BBDE6),
            hill = Color(0xFF3DB370),
            hillShadow = Color(0xFF2E8C57),
            titleText = Color.White,
            scoreText = Color(0xFF1C1C1E),
            captionText = Color.White.copy(alpha = 0.85f),
            healthBarTrack = Color.Black.copy(alpha = 0.18f),
            healthBarFill = Color.White,
            statCardBackground = Color(0xFF4DA86B),
            statCardText = Color.White,
            statCardCaption = Color.White.copy(alpha = 0.9f),
            statCardIconBg = Color.White,
            offendersCardBg = Color(0xFF4DA86B).copy(alpha = 0.95f),
            offendersCardText = Color.White,
            offendersDivider = Color.White.copy(alpha = 0.12f),
            sectionTitle = Color.White,
            streakPillBg = Brush.verticalGradient(listOf(Color(0xFFFFC740), Color(0xFFFF6B1F))),
            isLight = false
        )
        "Sunrise" -> HomeThemeColors(
            backdrop = Color(0xFFFFC76B),
            backdropGradientEnd = Color(0xFFFF7A52),
            hill = Color(0xFF579E5C),
            hillShadow = Color(0xFF387A47),
            titleText = Color.White,
            scoreText = Color(0xFF1C1C1E),
            captionText = Color.White.copy(alpha = 0.9f),
            healthBarTrack = Color.Black.copy(alpha = 0.18f),
            healthBarFill = Color.White,
            statCardBackground = Color(0xFF5C8C47),
            statCardText = Color.White,
            statCardCaption = Color.White.copy(alpha = 0.9f),
            statCardIconBg = Color.White,
            offendersCardBg = Color(0xFF5C8C47).copy(alpha = 0.95f),
            offendersCardText = Color.White,
            offendersDivider = Color.White.copy(alpha = 0.12f),
            sectionTitle = Color.White,
            streakPillBg = Brush.verticalGradient(listOf(Color(0xFFFFC740), Color(0xFFFF6B1F))),
            isLight = false
        )
        "Zen" -> HomeThemeColors(
            backdrop = Color(0xFFBDE0DB),
            backdropGradientEnd = Color(0xFF8CC7C2),
            hill = Color(0xFF6BAD94),
            hillShadow = Color(0xFF478575),
            titleText = Color(0xFF2E5C4A),
            scoreText = Color(0xFF1C1C1E),
            captionText = Color(0xFF2E5C4A).copy(alpha = 0.85f),
            healthBarTrack = Color(0xFF478575).copy(alpha = 0.3f),
            healthBarFill = Color.White,
            statCardBackground = Color(0xFF5C9980),
            statCardText = Color.White,
            statCardCaption = Color.White.copy(alpha = 0.9f),
            statCardIconBg = Color.White,
            offendersCardBg = Color(0xFF5C9980).copy(alpha = 0.95f),
            offendersCardText = Color.White,
            offendersDivider = Color.White.copy(alpha = 0.12f),
            sectionTitle = Color(0xFF2E5C4A),
            streakPillBg = Brush.verticalGradient(listOf(Color(0xFFFFC740), Color(0xFFFF6B1F))),
            isLight = true
        )
        "Twilight" -> HomeThemeColors(
            backdrop = Color(0xFF8C61C7),
            backdropGradientEnd = Color(0xFF52388C),
            hill = Color(0xFF47336B),
            hillShadow = Color(0xFF291F47),
            titleText = Color.White,
            scoreText = Color.White,
            captionText = Color.White.copy(alpha = 0.85f),
            healthBarTrack = Color.White.copy(alpha = 0.2f),
            healthBarFill = Color(0xFFFFEB8C),
            statCardBackground = Color(0xFF5C4280),
            statCardText = Color.White,
            statCardCaption = Color.White.copy(alpha = 0.9f),
            statCardIconBg = Color.White,
            offendersCardBg = Color(0xFF5C4280).copy(alpha = 0.95f),
            offendersCardText = Color.White,
            offendersDivider = Color.White.copy(alpha = 0.12f),
            sectionTitle = Color.White,
            streakPillBg = Brush.verticalGradient(listOf(Color(0xFFFFEB8C), Color(0xFFE6C74D))),
            isLight = false
        )
        "Cosmic" -> HomeThemeColors(
            backdrop = Color(0xFF1A1A47),
            backdropGradientEnd = Color(0xFF291A66),
            hill = Color(0xFF1A1A42),
            hillShadow = Color(0xFF0F142E),
            titleText = Color.White,
            scoreText = Color.White,
            captionText = Color.White.copy(alpha = 0.8f),
            healthBarTrack = Color.White.copy(alpha = 0.15f),
            healthBarFill = Color(0xFF8CD1FF),
            statCardBackground = Color(0xFF2A2A5C),
            statCardText = Color.White,
            statCardCaption = Color.White.copy(alpha = 0.85f),
            statCardIconBg = Color.White,
            offendersCardBg = Color(0xFF2A2A5C).copy(alpha = 0.95f),
            offendersCardText = Color.White,
            offendersDivider = Color.White.copy(alpha = 0.1f),
            sectionTitle = Color.White,
            streakPillBg = Brush.verticalGradient(listOf(Color(0xFF8CD1FF), Color(0xFF5BA8E6))),
            isLight = false
        )
        else -> {
            if (isDark) {
                HomeThemeColors(
                    backdrop = Color(0xFF1C1C1E),
                    backdropGradientEnd = Color(0xFF2C2C2E),
                    hill = Color(0xFFD1D1D6),
                    hillShadow = Color(0xFFAEAEB2),
                    titleText = Color.White,
                    scoreText = Color.White,
                    captionText = Color(0xFF8E8E93),
                    healthBarTrack = Color(0xFF3A3A3C),
                    healthBarFill = Color(0xFF34C759),
                    statCardBackground = Color(0xFF2C2C2E),
                    statCardText = Color.White,
                    statCardCaption = Color(0xFF8E8E93),
                    statCardIconBg = Color(0xFF3A3A3C),
                    offendersCardBg = Color(0xFF2C2C2E),
                    offendersCardText = Color.White,
                    offendersDivider = Color(0xFF3A3A3C),
                    sectionTitle = Color.White,
                    streakPillBg = Brush.verticalGradient(listOf(Color(0xFFFFC740), Color(0xFFFF6B1F))),
                    isLight = false
                )
            } else {
                HomeThemeColors(
                    backdrop = Color.White,
                    backdropGradientEnd = Color(0xFFF8F8F8),
                    hill = Color(0xFFE8E8ED),
                    hillShadow = Color(0xFFD1D1D6),
                    titleText = Color(0xFF1C1C1E),
                    scoreText = Color(0xFF1C1C1E),
                    captionText = Color(0xFF8E8E93),
                    healthBarTrack = Color(0xFFE5E5EA),
                    healthBarFill = Color(0xFF34C759),
                    statCardBackground = Color(0xFFE8E8ED),
                    statCardText = Color(0xFF1C1C1E),
                    statCardCaption = Color(0xFF8E8E93),
                    statCardIconBg = Color.White,
                    offendersCardBg = Color(0xFFE8E8ED),
                    offendersCardText = Color(0xFF1C1C1E),
                    offendersDivider = Color(0xFFD1D1D6),
                    sectionTitle = Color(0xFF1C1C1E),
                    streakPillBg = Brush.verticalGradient(listOf(Color(0xFFFFC740), Color(0xFFFF6B1F))),
                    isLight = true
                )
            }
        }
    }
}

@Composable
fun RedesignedHomeScreen(
    state: SavedState,
    usage: UsageSnapshot,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onTalk: () -> Unit,
    onConnect: () -> Unit
) {
    val chrome = rot()
    val themeColors = homeThemeColorsFor(state.theme, chrome.dark)
    val level = BrainHealthLevel.fromLabel(state.brainHealth)
    val health = Scoring.shownHealth(usage.authorized, usage.drainSeconds, state.focusMinutesToday(), level)
    val shownLabel = health?.let { "$it%" } ?: "—"
    val short = LocalConfiguration.current.screenHeightDp < 500
    
    var isInitialAppear by remember { mutableStateOf(true) }
    var tapCount by remember { mutableIntStateOf(0) }
    
    LaunchedEffect(Unit) {
        delay(3000)
        isInitialAppear = false
    }
    
    val energyLevel = health?.let { healthToEnergyLevel(it) } ?: RotEnergyLevel.Medium
    val mascotState = RotMascotState(
        energyLevel = energyLevel,
        healthPercent = health ?: 50,
        isInitialAppear = isInitialAppear
    )
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (short) 4.dp else 12.dp)
    ) {
        if (!usage.authorized) {
            RedesignedConnectUsageCard(themeColors, onConnect)
        }
        
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (short) 220.dp else 320.dp)
        ) {
            HeroBackdropRedesigned(
                themeColors = themeColors,
                theme = state.theme,
                modifier = Modifier.fillMaxSize()
            )
            
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                RedesignedHeader(
                    streak = state.streak.coerceAtLeast(1),
                    themeColors = themeColors,
                    onTalk = onTalk
                )
                
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedRotMascot(
                        state = mascotState,
                        modifier = Modifier.size(if (short) 100.dp else 140.dp),
                        onTap = { tapCount++ }
                    )
                }
            }
        }
        
        ScoreSection(
            health = health,
            shownLabel = shownLabel,
            themeColors = themeColors,
            isShort = short
        )
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatCardRedesigned(
                title = "Screen Time",
                value = Scoring.visibleDuration(if (usage.authorized) usage.todaySeconds else 0L),
                icon = Icons.Default.PhoneAndroid,
                iconTint = Color(0xFF8E8E93),
                themeColors = themeColors,
                modifier = Modifier.weight(1f)
            )
            StatCardRedesigned(
                title = "Pickups",
                value = if (usage.authorized) Scoring.visibleCount(usage.pickups) else "—",
                icon = Icons.Default.PhoneAndroid,
                iconTint = Color(0xFF5AC8FA),
                themeColors = themeColors,
                modifier = Modifier.weight(1f)
            )
            StatCardRedesigned(
                title = "Focus Time",
                value = Scoring.visibleDuration(state.focusMinutesToday() * 60L),
                icon = Icons.Default.Lock,
                iconTint = Color(0xFFFF9500),
                themeColors = themeColors,
                modifier = Modifier.weight(1f)
            )
        }
        
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Top Offenders",
                color = themeColors.sectionTitle,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp)
            )
            
            TopOffendersCard(
                offenders = usage.offenders,
                authorized = usage.authorized,
                themeColors = themeColors
            )
            
            if (usage.authorized) {
                Text(
                    text = "Highlights",
                    color = themeColors.sectionTitle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                )
                
                HighlightsPaceCard(
                    todaySeconds = usage.todaySeconds,
                    avgSeconds = usage.avgSeconds,
                    hourlyToday = usage.hourlyToday,
                    hourlyAvg = usage.hourlyAvg,
                    aheadOfPace = usage.aheadOfPace,
                    themeColors = themeColors
                )
                
                HighlightsComparisonCard(
                    todaySeconds = usage.todaySeconds,
                    avgSeconds = usage.avgSeconds,
                    diffPercent = usage.diffPercent,
                    belowAverage = usage.belowAverage,
                    themeColors = themeColors
                )
                
                HighlightsWeeklyCard(
                    week = usage.week,
                    avgSeconds = usage.avgSeconds,
                    themeColors = themeColors
                )
            }
        }
    }
}

@Composable
private fun HeroBackdropRedesigned(
    themeColors: HomeThemeColors,
    theme: String,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(themeColors.backdrop, themeColors.backdropGradientEnd),
                startY = 0f,
                endY = height * 0.6f
            )
        )
        
        if (theme == "Cosmic") {
            listOf(
                0.12f to 0.08f, 0.28f to 0.15f, 0.72f to 0.10f, 
                0.88f to 0.18f, 0.50f to 0.06f, 0.35f to 0.22f,
                0.65f to 0.12f, 0.82f to 0.25f
            ).forEach { (x, y) ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.8f),
                    radius = 2f,
                    center = Offset(x * width, y * height)
                )
            }
            
            val moonCenter = Offset(width * 0.78f, height * 0.12f)
            drawCircle(
                color = Color(0xFFF2EDD1),
                radius = 18f,
                center = moonCenter
            )
            drawCircle(
                color = themeColors.backdropGradientEnd.copy(alpha = 0.5f),
                radius = 18f,
                center = moonCenter + Offset(5f, -3f)
            )
        }
        
        val hillPath = Path().apply {
            moveTo(0f, height * 0.55f)
            quadraticBezierTo(
                width * 0.5f, height * 0.38f,
                width, height * 0.52f
            )
            lineTo(width, height)
            lineTo(0f, height)
            close()
        }
        
        drawPath(hillPath, themeColors.hillShadow)
        
        val hillTopPath = Path().apply {
            moveTo(0f, height * 0.58f)
            quadraticBezierTo(
                width * 0.5f, height * 0.42f,
                width, height * 0.55f
            )
            lineTo(width, height)
            lineTo(0f, height)
            close()
        }
        
        drawPath(hillTopPath, themeColors.hill)
    }
}

@Composable
private fun RedesignedHeader(
    streak: Int,
    themeColors: HomeThemeColors,
    onTalk: () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "ROTRUN",
                color = themeColors.titleText,
                fontWeight = FontWeight.Black,
                fontSize = 24.sp,
                letterSpacing = 1.sp
            )
            
            Box(
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable(onClick = onTalk)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(themeColors.streakPillBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("🔥", fontSize = 16.sp)
                        }
                        Text(
                            text = "$streak",
                            color = themeColors.titleText,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreSection(
    health: Int?,
    shownLabel: String,
    themeColors: HomeThemeColors,
    isShort: Boolean
) {
    val healthBarProgress = remember { Animatable(0f) }
    
    LaunchedEffect(health) {
        val target = (health ?: 0) / 100f
        healthBarProgress.animateTo(
            targetValue = target.coerceIn(0f, 1f),
            animationSpec = tween(
                durationMillis = 1200,
                easing = FastOutSlowInEasing
            )
        )
    }
    
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = shownLabel,
            color = themeColors.scoreText,
            fontWeight = FontWeight.Black,
            fontSize = if (isShort) 48.sp else 72.sp,
            textAlign = TextAlign.Center
        )
        
        Box(
            modifier = Modifier
                .padding(horizontal = 28.dp, vertical = if (isShort) 4.dp else 8.dp)
                .fillMaxWidth()
                .height(if (isShort) 10.dp else 14.dp)
                .clip(CircleShape)
                .background(themeColors.healthBarTrack),
            contentAlignment = Alignment.CenterStart
        ) {
            if (health != null) {
                val fraction = healthBarProgress.value
                if (fraction <= 0.02f) {
                    Box(
                        modifier = Modifier
                            .padding(start = 3.dp)
                            .size(if (isShort) 8.dp else 12.dp)
                            .clip(CircleShape)
                            .background(themeColors.healthBarFill)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(themeColors.healthBarFill)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCardRedesigned(
    title: String,
    value: String,
    icon: ImageVector,
    iconTint: Color,
    themeColors: HomeThemeColors,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.padding(bottom = 6.dp)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 5.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(themeColors.statCardBackground.copy(alpha = 0.5f))
        )
        
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            themeColors.statCardBackground,
                            themeColors.statCardBackground.copy(alpha = 0.85f)
                        )
                    )
                )
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.size(44.dp)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .offset(y = 3.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.2f))
                )
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(themeColors.statCardIconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            
            Text(
                text = value,
                color = themeColors.statCardText,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                maxLines = 1
            )
            
            Text(
                text = title,
                color = themeColors.statCardCaption,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TopOffendersCard(
    offenders: List<com.ahmed.rotrun.data.Offender>,
    authorized: Boolean,
    themeColors: HomeThemeColors
) {
    val displayOffenders = offenders.filter { it.seconds >= 60L }.take(3)
    val rows = if (!authorized || displayOffenders.isEmpty()) {
        listOf(null, null)
    } else {
        displayOffenders.map { it }
    }
    
    Box(modifier = Modifier.padding(bottom = 6.dp)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 5.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(themeColors.offendersCardBg.copy(alpha = 0.4f))
        )
        
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            themeColors.offendersCardBg,
                            themeColors.offendersCardBg.copy(alpha = 0.9f)
                        )
                    )
                )
        ) {
            rows.forEachIndexed { index, app ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIconDot(app?.label ?: "?", themeColors)
                    
                    Text(
                        text = app?.label ?: "Not in yet",
                        color = themeColors.offendersCardText,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .weight(1f)
                    )
                    
                    Text(
                        text = if (app == null) "—" else Scoring.visibleDuration(app.seconds),
                        color = themeColors.offendersCardText.copy(alpha = 0.85f),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                }
                
                if (index < rows.lastIndex) {
                    Box(
                        modifier = Modifier
                            .padding(start = 56.dp)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(themeColors.offendersDivider)
                    )
                }
            }
        }
    }
}

@Composable
private fun AppIconDot(label: String, themeColors: HomeThemeColors) {
    val colors = when {
        label.contains("instagram", true) -> listOf(Color(0xFFFABF40), Color(0xFFE64073), Color(0xFF7338D9))
        label.contains("youtube", true) -> listOf(Color(0xFFFF0000), Color(0xFFCC0000))
        label.contains("tiktok", true) -> listOf(Color(0xFF00F2EA), Color(0xFFFF0050))
        label.contains("whatsapp", true) -> listOf(Color(0xFF2EBF61), Color(0xFF1A8C47))
        label.contains("twitter", true) || label.contains("x", true) -> listOf(Color(0xFF1DA1F2), Color(0xFF0D8ECF))
        label.contains("facebook", true) -> listOf(Color(0xFF1877F2), Color(0xFF0D65D9))
        label.contains("snapchat", true) -> listOf(Color(0xFFFFFC00), Color(0xFFFFE600))
        label.contains("reddit", true) -> listOf(Color(0xFFFF4500), Color(0xFFCC3700))
        else -> listOf(Color(0xFF8E8E93), Color(0xFF636366))
    }
    
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(colors))
    )
}

@Composable
private fun HighlightsPaceCard(
    todaySeconds: Long,
    avgSeconds: Long,
    hourlyToday: List<Float>,
    hourlyAvg: List<Float>,
    aheadOfPace: Boolean,
    themeColors: HomeThemeColors
) {
    val headline = if (aheadOfPace) {
        "You're using your phone more than you usually do by this point."
    } else {
        "You're using your phone less than you usually do by this point."
    }
    
    Box(modifier = Modifier.padding(bottom = 6.dp)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 5.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(themeColors.offendersCardBg.copy(alpha = 0.4f))
        )
        
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            themeColors.offendersCardBg,
                            themeColors.offendersCardBg.copy(alpha = 0.9f)
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Text(
                text = headline,
                color = themeColors.offendersCardText,
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                LegendItem(
                    color = Color(0xFFFF9E2E),
                    label = "Today",
                    value = Scoring.visibleDuration(todaySeconds),
                    valueColor = Color(0xFFFF9E2E),
                    textColor = themeColors.offendersCardText
                )
                LegendItem(
                    color = themeColors.offendersCardText.copy(alpha = 0.5f),
                    label = "Average",
                    value = Scoring.visibleDuration(avgSeconds),
                    valueColor = themeColors.offendersCardText,
                    textColor = themeColors.offendersCardText
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            HourlyChart(
                hourlyToday = hourlyToday,
                hourlyAvg = hourlyAvg,
                todayColor = Color(0xFFFF9E2E),
                avgColor = themeColors.offendersCardText.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
            )
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "12 AM",
                    color = themeColors.offendersCardText.copy(alpha = 0.6f),
                    fontSize = 11.sp
                )
                Text(
                    text = "11 PM",
                    color = themeColors.offendersCardText.copy(alpha = 0.6f),
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun LegendItem(
    color: Color,
    label: String,
    value: String,
    valueColor: Color,
    textColor: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Column(modifier = Modifier.padding(start = 8.dp)) {
            Text(
                text = label,
                color = textColor.copy(alpha = 0.7f),
                fontSize = 12.sp
            )
            Text(
                text = value,
                color = valueColor,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        }
    }
}

@Composable
private fun HourlyChart(
    hourlyToday: List<Float>,
    hourlyAvg: List<Float>,
    todayColor: Color,
    avgColor: Color,
    modifier: Modifier = Modifier
) {
    val hour = java.time.LocalTime.now().hour
    
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height - 16f
        val peak = maxOf(
            hourlyAvg.maxOrNull() ?: 1f,
            hourlyToday.take(hour + 1).maxOrNull() ?: 1f,
            1f
        )
        
        fun pathOf(values: List<Float>, limit: Int): Path = Path().apply {
            values.take(limit).forEachIndexed { index, value ->
                val x = width * index / 23f
                val y = height - height * (value / peak)
                if (index == 0) moveTo(x, y) else lineTo(x, y)
            }
        }
        
        drawPath(
            pathOf(hourlyAvg, hourlyAvg.size),
            avgColor,
            style = androidx.compose.ui.graphics.drawscope.Stroke(3f, cap = StrokeCap.Round)
        )
        
        val todayPath = pathOf(hourlyToday, hour + 1)
        drawPath(
            todayPath,
            todayColor,
            style = androidx.compose.ui.graphics.drawscope.Stroke(3.5f, cap = StrokeCap.Round)
        )
        
        if (hourlyToday.isNotEmpty() && hour >= 0) {
            val last = hour.coerceIn(0, hourlyToday.lastIndex)
            val x = width * last / 23f
            val y = height - height * (hourlyToday[last] / peak)
            drawCircle(todayColor, 5f, Offset(x, y))
        }
    }
}

@Composable
private fun HighlightsComparisonCard(
    todaySeconds: Long,
    avgSeconds: Long,
    diffPercent: Int,
    belowAverage: Boolean,
    themeColors: HomeThemeColors
) {
    val direction = if (belowAverage) "less" else "more"
    val headline = "Today you've spent $diffPercent% $direction screen time than your 7-day average."
    
    Box(modifier = Modifier.padding(bottom = 6.dp)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 5.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(themeColors.offendersCardBg.copy(alpha = 0.4f))
        )
        
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            themeColors.offendersCardBg,
                            themeColors.offendersCardBg.copy(alpha = 0.9f)
                        )
                    )
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = headline,
                color = themeColors.offendersCardText,
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp
            )
            
            ComparisonBar(
                value = Scoring.visibleDuration(todaySeconds),
                label = "Today",
                amount = todaySeconds,
                maxAmount = maxOf(todaySeconds, avgSeconds),
                barColor = Color(0xFFFF9E2E),
                textColor = themeColors.offendersCardText
            )
            
            ComparisonBar(
                value = Scoring.visibleDuration(avgSeconds),
                label = "7-day avg",
                amount = avgSeconds,
                maxAmount = maxOf(todaySeconds, avgSeconds),
                barColor = themeColors.offendersCardText.copy(alpha = 0.35f),
                textColor = themeColors.offendersCardText
            )
        }
    }
}

@Composable
private fun ComparisonBar(
    value: String,
    label: String,
    amount: Long,
    maxAmount: Long,
    barColor: Color,
    textColor: Color
) {
    val fraction = if (maxAmount <= 0L) 0.08f else (amount.toFloat() / maxAmount.toFloat()).coerceIn(0.06f, 1f)
    
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                color = textColor,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp
            )
            Text(
                text = label,
                color = textColor.copy(alpha = 0.8f),
                fontSize = 14.sp,
                modifier = Modifier.padding(start = 8.dp, bottom = 3.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(10.dp)
                .clip(CircleShape)
                .background(barColor)
        )
    }
}

@Composable
private fun HighlightsWeeklyCard(
    week: List<com.ahmed.rotrun.data.DayUsage>,
    avgSeconds: Long,
    themeColors: HomeThemeColors
) {
    val headline = "You spent an average of ${Scoring.visibleDuration(avgSeconds)} a day over the last 7 days."
    val max = (week.maxOfOrNull { it.seconds } ?: 1L).coerceAtLeast(avgSeconds).coerceAtLeast(1L)
    
    Box(modifier = Modifier.padding(bottom = 6.dp)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 5.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(themeColors.offendersCardBg.copy(alpha = 0.4f))
        )
        
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            themeColors.offendersCardBg,
                            themeColors.offendersCardBg.copy(alpha = 0.9f)
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Text(
                text = headline,
                color = themeColors.offendersCardText,
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = "Average",
                color = Color(0xFFFF9E2E),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            
            Text(
                text = "${Scoring.visibleDuration(avgSeconds)} per day",
                color = themeColors.offendersCardText,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                val avgFraction = (avgSeconds.toFloat() / max.toFloat()).coerceIn(0f, 1f)
                
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(bottom = (140f * avgFraction).dp)
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(Color(0xFFFF9E2E))
                )
                
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    week.forEach { day ->
                        val fraction = (day.seconds.toFloat() / max.toFloat()).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height((120f * fraction).dp.coerceAtLeast(8.dp))
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(themeColors.offendersCardText.copy(alpha = 0.4f))
                        )
                    }
                }
            }
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach { dayLabel ->
                    Text(
                        text = dayLabel,
                        color = themeColors.offendersCardText.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun RedesignedConnectUsageCard(
    themeColors: HomeThemeColors,
    onConnect: () -> Unit
) {
    Row(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clickable(onClick = onConnect)
    ) {
        Box(modifier = Modifier.padding(bottom = 6.dp)) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(y = 5.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(themeColors.statCardBackground.copy(alpha = 0.4f))
            )
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(themeColors.statCardBackground)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("⌛", fontSize = 18.sp)
                }
                
                Column(
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .weight(1f)
                ) {
                    Text(
                        text = "Connect usage access",
                        color = themeColors.statCardText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        text = "Brain Health stays blank until you allow it",
                        color = themeColors.statCardCaption,
                        fontSize = 13.sp
                    )
                }
                
                Text(
                    text = "›",
                    color = themeColors.statCardText.copy(alpha = 0.6f),
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            }
        }
    }
}
