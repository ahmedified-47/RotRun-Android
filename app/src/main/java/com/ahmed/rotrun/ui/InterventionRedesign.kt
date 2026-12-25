package com.ahmed.rotrun.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

data class InterventionThemeColors(
    val skyTop: Color,
    val skyBottom: Color,
    val groundTop: Color,
    val groundBottom: Color,
    val primaryButton: Color,
    val primaryButtonShadow: Color,
    val primaryButtonText: Color,
    val secondaryButton: Color,
    val secondaryButtonShadow: Color,
    val secondaryButtonText: Color,
    val dangerText: Color,
    val bubbleBackground: Color,
    val bubbleText: Color
)

fun interventionThemeColorsFor(theme: String): InterventionThemeColors {
    return when (theme) {
        "Zen" -> InterventionThemeColors(
            skyTop = Color(0xFFB8E8E0),
            skyBottom = Color(0xFF8DCFC8),
            groundTop = Color(0xFF5DAD7A),
            groundBottom = Color(0xFF3D8C5C),
            primaryButton = Color(0xFF007AFF),
            primaryButtonShadow = Color(0xFF0055B3),
            primaryButtonText = Color.White,
            secondaryButton = Color.White,
            secondaryButtonShadow = Color(0xFFD1D1D6),
            secondaryButtonText = Color(0xFF1C1C1E),
            dangerText = Color(0xFFFF3B30),
            bubbleBackground = Color(0xFFF5F5F5),
            bubbleText = Color(0xFF1C1C1E)
        )
        "Grassy" -> InterventionThemeColors(
            skyTop = Color(0xFF8CD1ED),
            skyBottom = Color(0xFF6BBDE6),
            groundTop = Color(0xFF3DB370),
            groundBottom = Color(0xFF2E8C57),
            primaryButton = Color(0xFF007AFF),
            primaryButtonShadow = Color(0xFF0055B3),
            primaryButtonText = Color.White,
            secondaryButton = Color.White,
            secondaryButtonShadow = Color(0xFFD1D1D6),
            secondaryButtonText = Color(0xFF1C1C1E),
            dangerText = Color(0xFFFF3B30),
            bubbleBackground = Color(0xFFF5F5F5),
            bubbleText = Color(0xFF1C1C1E)
        )
        "Sunrise" -> InterventionThemeColors(
            skyTop = Color(0xFFFFC76B),
            skyBottom = Color(0xFFFF9052),
            groundTop = Color(0xFF579E5C),
            groundBottom = Color(0xFF387A47),
            primaryButton = Color(0xFF007AFF),
            primaryButtonShadow = Color(0xFF0055B3),
            primaryButtonText = Color.White,
            secondaryButton = Color.White,
            secondaryButtonShadow = Color(0xFFD1D1D6),
            secondaryButtonText = Color(0xFF1C1C1E),
            dangerText = Color(0xFFFF3B30),
            bubbleBackground = Color(0xFFF5F5F5),
            bubbleText = Color(0xFF1C1C1E)
        )
        "Twilight" -> InterventionThemeColors(
            skyTop = Color(0xFF8C61C7),
            skyBottom = Color(0xFF52388C),
            groundTop = Color(0xFF47336B),
            groundBottom = Color(0xFF291F47),
            primaryButton = Color(0xFF007AFF),
            primaryButtonShadow = Color(0xFF0055B3),
            primaryButtonText = Color.White,
            secondaryButton = Color.White,
            secondaryButtonShadow = Color(0xFFD1D1D6),
            secondaryButtonText = Color(0xFF1C1C1E),
            dangerText = Color(0xFFFF6B6B),
            bubbleBackground = Color(0xFFF5F5F5),
            bubbleText = Color(0xFF1C1C1E)
        )
        "Cosmic" -> InterventionThemeColors(
            skyTop = Color(0xFF1A1A47),
            skyBottom = Color(0xFF291A66),
            groundTop = Color(0xFF1A1A42),
            groundBottom = Color(0xFF0F142E),
            primaryButton = Color(0xFF007AFF),
            primaryButtonShadow = Color(0xFF0055B3),
            primaryButtonText = Color.White,
            secondaryButton = Color.White,
            secondaryButtonShadow = Color(0xFFD1D1D6),
            secondaryButtonText = Color(0xFF1C1C1E),
            dangerText = Color(0xFFFF6B6B),
            bubbleBackground = Color(0xFFF5F5F5),
            bubbleText = Color(0xFF1C1C1E)
        )
        else -> InterventionThemeColors(
            skyTop = Color(0xFFE8F4F8),
            skyBottom = Color(0xFFD0E8F0),
            groundTop = Color(0xFFD8D8DC),
            groundBottom = Color(0xFFC0C0C4),
            primaryButton = Color(0xFF007AFF),
            primaryButtonShadow = Color(0xFF0055B3),
            primaryButtonText = Color.White,
            secondaryButton = Color.White,
            secondaryButtonShadow = Color(0xFFD1D1D6),
            secondaryButtonText = Color(0xFF1C1C1E),
            dangerText = Color(0xFFFF3B30),
            bubbleBackground = Color(0xFFF5F5F5),
            bubbleText = Color(0xFF1C1C1E)
        )
    }
}

enum class InterventionStep {
    Initial,
    DurationPicker,
    Confirmation
}

@Composable
fun AnimatedInterventionScreen(
    theme: String,
    appName: String,
    onDismiss: () -> Unit,
    onProceed: (Int) -> Unit,
    interventionType: String = "standard"
) {
    val themeColors = interventionThemeColorsFor(theme)
    var step by remember { mutableStateOf(InterventionStep.Initial) }
    var selectedMinutes by remember { mutableIntStateOf(0) }
    var typedText by remember { mutableStateOf("") }
    var showButtons by remember { mutableStateOf(false) }
    var breathingPhase by remember { mutableStateOf(0f) }
    
    val fullText = when (step) {
        InterventionStep.Initial -> {
            when (interventionType) {
                "breathing" -> "Take a deep breath. Do you really need $appName right now?"
                "cameo" -> "Hey! Your friend is watching. Do you really need this right now?"
                else -> "Do you really need to use this right now?"
            }
        }
        InterventionStep.DurationPicker -> "Alright. Set the limit: how long are we doing this?"
        InterventionStep.Confirmation -> "Ouch! Alright, $selectedMinutes more minutes, but this is painful..."
    }
    
    LaunchedEffect(step) {
        typedText = ""
        showButtons = false
        
        for (i in fullText.indices) {
            typedText = fullText.substring(0, i + 1)
            delay(35)
        }
        
        delay(100)
        showButtons = true
    }
    
    val expression = when (step) {
        InterventionStep.Initial -> if (interventionType == "breathing") RotExpression.Breathing else RotExpression.Peaceful
        InterventionStep.DurationPicker -> RotExpression.Annoyed
        InterventionStep.Confirmation -> RotExpression.Sick
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        InterventionBackdrop(
            themeColors = themeColors,
            theme = theme,
            modifier = Modifier.fillMaxSize()
        )
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.weight(0.15f))
            
            SpeechBubble(
                text = typedText,
                themeColors = themeColors,
                modifier = Modifier.fillMaxWidth()
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            InterventionRotMascot(
                expression = expression,
                modifier = Modifier.size(160.dp),
                breathingPhase = breathingPhase
            )
            
            Spacer(modifier = Modifier.weight(1f))
            
            AnimatedVisibility(
                visible = showButtons,
                enter = fadeIn(tween(300)) + slideInVertically(
                    initialOffsetY = { it / 4 },
                    animationSpec = tween(300)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (step) {
                        InterventionStep.Initial -> {
                            BeveledPillButton(
                                text = "Nah, you're right.",
                                backgroundColor = themeColors.primaryButton,
                                shadowColor = themeColors.primaryButtonShadow,
                                textColor = themeColors.primaryButtonText,
                                onClick = onDismiss
                            )
                            
                            Text(
                                text = "Yes I really do",
                                color = themeColors.dangerText,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                                modifier = Modifier
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { step = InterventionStep.DurationPicker }
                                    .padding(vertical = 12.dp)
                            )
                        }
                        InterventionStep.DurationPicker -> {
                            listOf(10, 20, 30).forEach { minutes ->
                                BeveledPillButton(
                                    text = "$minutes Mins",
                                    backgroundColor = themeColors.secondaryButton,
                                    shadowColor = themeColors.secondaryButtonShadow,
                                    textColor = themeColors.secondaryButtonText,
                                    onClick = {
                                        selectedMinutes = minutes
                                        step = InterventionStep.Confirmation
                                    }
                                )
                            }
                            
                            Text(
                                text = "Nah actually nevermind",
                                color = themeColors.dangerText,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                                modifier = Modifier
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onDismiss() }
                                    .padding(vertical = 12.dp)
                            )
                        }
                        InterventionStep.Confirmation -> {
                            LaunchedEffect(Unit) {
                                delay(2000)
                                onProceed(selectedMinutes)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InterventionBackdrop(
    themeColors: InterventionThemeColors,
    theme: String,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(themeColors.skyTop, themeColors.skyBottom),
                startY = 0f,
                endY = height * 0.5f
            )
        )
        
        if (theme == "Cosmic") {
            listOf(
                0.1f to 0.08f, 0.25f to 0.12f, 0.4f to 0.06f,
                0.6f to 0.14f, 0.75f to 0.09f, 0.9f to 0.11f,
                0.15f to 0.22f, 0.5f to 0.18f, 0.85f to 0.20f
            ).forEach { (x, y) ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.7f),
                    radius = 1.5f,
                    center = Offset(x * width, y * height)
                )
            }
        }
        
        if (theme == "Zen") {
            drawZenSceneElements(width, height, themeColors)
        } else if (theme == "Grassy") {
            drawGrassySceneElements(width, height, themeColors)
        }
        
        val hillPath = Path().apply {
            moveTo(0f, height * 0.45f)
            quadraticBezierTo(
                width * 0.3f, height * 0.38f,
                width * 0.5f, height * 0.42f
            )
            quadraticBezierTo(
                width * 0.7f, height * 0.46f,
                width, height * 0.40f
            )
            lineTo(width, height)
            lineTo(0f, height)
            close()
        }
        
        drawPath(
            hillPath,
            Brush.verticalGradient(
                colors = listOf(themeColors.groundTop, themeColors.groundBottom),
                startY = height * 0.4f,
                endY = height
            )
        )
        
        if (theme == "Zen") {
            drawZenGardenLines(width, height)
        }
    }
}

private fun DrawScope.drawZenSceneElements(width: Float, height: Float, colors: InterventionThemeColors) {
    drawCloud(Offset(width * 0.15f, height * 0.08f), width * 0.12f)
    drawCloud(Offset(width * 0.75f, height * 0.12f), width * 0.1f)
    
    drawBonsaiTree(Offset(width * 0.25f, height * 0.35f), width * 0.2f)
    
    drawRocks(Offset(width * 0.78f, height * 0.42f), width * 0.08f)
    drawRocks(Offset(width * 0.72f, height * 0.75f), width * 0.06f)
    
    drawBush(Offset(width * 0.08f, height * 0.65f), width * 0.1f, Color(0xFF3D8C5C))
    drawBush(Offset(width * 0.05f, height * 0.72f), width * 0.08f, Color(0xFF4DA86B))
}

private fun DrawScope.drawGrassySceneElements(width: Float, height: Float, colors: InterventionThemeColors) {
    listOf(
        0.08f to 0.06f, 0.25f to 0.10f, 0.55f to 0.07f,
        0.78f to 0.12f, 0.92f to 0.08f
    ).forEach { (x, y) ->
        drawCircle(
            color = Color.Yellow.copy(alpha = 0.9f),
            radius = 3f,
            center = Offset(x * width, y * height)
        )
    }
    
    drawBush(Offset(width * 0.1f, height * 0.52f), width * 0.08f, Color(0xFF73C761))
    drawBush(Offset(width * 0.85f, height * 0.48f), width * 0.07f, Color(0xFF5DB34D))
    
    drawFlower(Offset(width * 0.15f, height * 0.58f), Color.White, width * 0.015f)
    drawFlower(Offset(width * 0.8f, height * 0.55f), Color.Yellow, width * 0.012f)
}

private fun DrawScope.drawCloud(center: Offset, size: Float) {
    val cloudColor = Color.White.copy(alpha = 0.9f)
    drawOval(
        color = cloudColor,
        topLeft = Offset(center.x - size * 0.6f, center.y - size * 0.3f),
        size = Size(size * 1.2f, size * 0.6f)
    )
    drawOval(
        color = cloudColor,
        topLeft = Offset(center.x - size * 0.3f, center.y - size * 0.5f),
        size = Size(size * 0.8f, size * 0.5f)
    )
    drawOval(
        color = cloudColor,
        topLeft = Offset(center.x + size * 0.1f, center.y - size * 0.35f),
        size = Size(size * 0.7f, size * 0.45f)
    )
}

private fun DrawScope.drawBonsaiTree(base: Offset, treeSize: Float) {
    val trunkColor = Color(0xFF6B5344)
    val leafColor = Color(0xFF2E8C57)
    val leafColorDark = Color(0xFF1F6B40)
    
    val trunkPath = Path().apply {
        moveTo(base.x, base.y)
        lineTo(base.x - treeSize * 0.08f, base.y - treeSize * 0.6f)
        quadraticBezierTo(
            base.x - treeSize * 0.15f, base.y - treeSize * 0.8f,
            base.x + treeSize * 0.3f, base.y - treeSize * 1.1f
        )
        lineTo(base.x + treeSize * 0.35f, base.y - treeSize * 1.05f)
        quadraticBezierTo(
            base.x - treeSize * 0.05f, base.y - treeSize * 0.75f,
            base.x + treeSize * 0.05f, base.y - treeSize * 0.6f
        )
        lineTo(base.x + treeSize * 0.12f, base.y)
        close()
    }
    drawPath(trunkPath, trunkColor)
    
    drawOval(
        color = leafColorDark,
        topLeft = Offset(base.x + treeSize * 0.1f, base.y - treeSize * 1.4f),
        size = Size(treeSize * 0.5f, treeSize * 0.35f)
    )
    drawOval(
        color = leafColor,
        topLeft = Offset(base.x + treeSize * 0.05f, base.y - treeSize * 1.5f),
        size = Size(treeSize * 0.55f, treeSize * 0.4f)
    )
    drawOval(
        color = leafColor,
        topLeft = Offset(base.x + treeSize * 0.25f, base.y - treeSize * 1.3f),
        size = Size(treeSize * 0.4f, treeSize * 0.3f)
    )
}

private fun DrawScope.drawRocks(base: Offset, rockSize: Float) {
    val rockColor = Color(0xFF8C8C8C)
    val rockColorDark = Color(0xFF6B6B6B)
    val rockColorLight = Color(0xFFA8A8A8)
    
    val rock1 = Path().apply {
        moveTo(base.x - rockSize * 0.8f, base.y + rockSize * 0.3f)
        lineTo(base.x - rockSize * 0.6f, base.y - rockSize * 0.4f)
        lineTo(base.x - rockSize * 0.2f, base.y - rockSize * 0.6f)
        lineTo(base.x + rockSize * 0.3f, base.y - rockSize * 0.3f)
        lineTo(base.x + rockSize * 0.4f, base.y + rockSize * 0.3f)
        close()
    }
    drawPath(rock1, rockColor)
    
    val rock2 = Path().apply {
        moveTo(base.x + rockSize * 0.2f, base.y + rockSize * 0.5f)
        lineTo(base.x + rockSize * 0.5f, base.y - rockSize * 0.2f)
        lineTo(base.x + rockSize * 0.9f, base.y - rockSize * 0.4f)
        lineTo(base.x + rockSize * 1.2f, base.y + rockSize * 0.1f)
        lineTo(base.x + rockSize * 1.1f, base.y + rockSize * 0.5f)
        close()
    }
    drawPath(rock2, rockColorDark)
    
    drawLine(
        color = rockColorLight,
        start = Offset(base.x - rockSize * 0.4f, base.y - rockSize * 0.2f),
        end = Offset(base.x + rockSize * 0.1f, base.y - rockSize * 0.1f),
        strokeWidth = 2f
    )
}

private fun DrawScope.drawBush(center: Offset, bushSize: Float, color: Color) {
    drawOval(
        color = color,
        topLeft = Offset(center.x - bushSize * 0.6f, center.y - bushSize * 0.4f),
        size = Size(bushSize * 1.2f, bushSize * 0.8f)
    )
    drawOval(
        color = color,
        topLeft = Offset(center.x - bushSize * 0.3f, center.y - bushSize * 0.6f),
        size = Size(bushSize * 0.6f, bushSize * 0.5f)
    )
}

private fun DrawScope.drawFlower(center: Offset, petalColor: Color, size: Float) {
    for (i in 0 until 5) {
        val angle = i * 72f * (kotlin.math.PI / 180f)
        val petalX = center.x + kotlin.math.cos(angle).toFloat() * size * 1.5f
        val petalY = center.y + kotlin.math.sin(angle).toFloat() * size * 1.5f
        drawCircle(
            color = petalColor,
            radius = size,
            center = Offset(petalX, petalY)
        )
    }
    drawCircle(
        color = Color.Yellow,
        radius = size * 0.6f,
        center = center
    )
}

private fun DrawScope.drawZenGardenLines(width: Float, height: Float) {
    val lineColor = Color(0xFF4A9668).copy(alpha = 0.4f)
    val startY = height * 0.55f
    val endY = height * 0.9f
    val lineSpacing = (endY - startY) / 8
    
    for (i in 0..8) {
        val y = startY + i * lineSpacing
        val curve = kotlin.math.sin(i * 0.5f) * width * 0.02f
        
        val linePath = Path().apply {
            moveTo(width * 0.1f, y + curve)
            quadraticBezierTo(
                width * 0.5f, y - curve * 2,
                width * 0.9f, y + curve
            )
        }
        drawPath(
            linePath,
            lineColor,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f)
        )
    }
}

@Composable
private fun SpeechBubble(
    text: String,
    themeColors: InterventionThemeColors,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .shadow(8.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(themeColors.bubbleBackground)
                    .padding(horizontal = 24.dp, vertical = 20.dp)
            ) {
                Text(
                    text = text,
                    color = themeColors.bubbleText,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    lineHeight = 28.sp
                )
            }
            
            Canvas(
                modifier = Modifier
                    .size(20.dp)
                    .offset(x = (-30).dp, y = (-2).dp)
            ) {
                val tailPath = Path().apply {
                    moveTo(size.width * 0.3f, 0f)
                    lineTo(size.width * 0.1f, size.height * 0.8f)
                    lineTo(size.width * 0.7f, 0f)
                    close()
                }
                drawPath(tailPath, themeColors.bubbleBackground)
            }
        }
    }
}

@Composable
private fun BeveledPillButton(
    text: String,
    backgroundColor: Color,
    shadowColor: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(y = 4.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(shadowColor)
        )
        
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(28.dp))
                .background(backgroundColor)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                color = textColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun BreathingInterventionScreen(
    theme: String,
    appName: String,
    onDismiss: () -> Unit,
    onProceed: (Int) -> Unit
) {
    AnimatedInterventionScreen(
        theme = theme,
        appName = appName,
        onDismiss = onDismiss,
        onProceed = onProceed,
        interventionType = "breathing"
    )
}

@Composable
fun CameoInterventionScreen(
    theme: String,
    cameoName: String,
    onDismiss: () -> Unit,
    onProceed: (Int) -> Unit
) {
    AnimatedInterventionScreen(
        theme = theme,
        appName = "",
        onDismiss = onDismiss,
        onProceed = onProceed,
        interventionType = "cameo"
    )
}
