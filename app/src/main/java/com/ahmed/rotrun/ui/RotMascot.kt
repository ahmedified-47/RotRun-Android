package com.ahmed.rotrun.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class RotEnergyLevel {
    High,
    Medium,
    Low
}

enum class RotExpression {
    Happy,
    Peaceful,
    Neutral,
    Annoyed,
    Sick,
    Pleading,
    Breathing
}

enum class RotAnimationVariant {
    PhoneDown,
    Waving,
    IdleBlink,
    Bounce,
    Stretch
}

data class RotMascotState(
    val energyLevel: RotEnergyLevel = RotEnergyLevel.High,
    val healthPercent: Int = 100,
    val isInitialAppear: Boolean = true
)

@Composable
fun AnimatedRotMascot(
    state: RotMascotState,
    modifier: Modifier = Modifier,
    onTap: (() -> Unit)? = null
) {
    var currentVariant by remember { mutableStateOf(
        if (state.isInitialAppear) RotAnimationVariant.PhoneDown else RotAnimationVariant.IdleBlink
    ) }
    var variantCycleIndex by remember { mutableIntStateOf(0) }
    var isTapReacting by remember { mutableStateOf(false) }
    
    val phaseProgress = remember { Animatable(0f) }
    val squashAmount = remember { Animatable(1f) }
    val bounceOffset = remember { Animatable(0f) }
    val armWaveAngle = remember { Animatable(0f) }
    val phoneVisibility = remember { Animatable(if (state.isInitialAppear) 1f else 0f) }
    
    val infiniteTransition = rememberInfiniteTransition(label = "rot_idle")
    
    val breathingSpeed = when (state.energyLevel) {
        RotEnergyLevel.High -> 1800
        RotEnergyLevel.Medium -> 2400
        RotEnergyLevel.Low -> 3200
    }
    
    val breathingAmount = when (state.energyLevel) {
        RotEnergyLevel.High -> 0.035f
        RotEnergyLevel.Medium -> 0.025f
        RotEnergyLevel.Low -> 0.015f
    }
    
    val breathing by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1f + breathingAmount,
        animationSpec = infiniteRepeatable(
            tween(breathingSpeed, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "breathing"
    )
    
    val idleBob by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(2000, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "idle_bob"
    )
    
    val blinkPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(4000, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "blink"
    )
    
    LaunchedEffect(state.isInitialAppear) {
        if (state.isInitialAppear) {
            currentVariant = RotAnimationVariant.PhoneDown
            phaseProgress.snapTo(0f)
            phoneVisibility.snapTo(1f)
            delay(800)
            phaseProgress.animateTo(0.3f, tween(300, easing = FastOutSlowInEasing))
            squashAmount.animateTo(0.88f, tween(150, easing = FastOutSlowInEasing))
            phoneVisibility.animateTo(0f, tween(200))
            squashAmount.animateTo(1.02f, tween(100, easing = FastOutSlowInEasing))
            squashAmount.animateTo(1f, tween(150, easing = FastOutSlowInEasing))
            phaseProgress.animateTo(1f, tween(200))
            currentVariant = RotAnimationVariant.IdleBlink
        }
    }
    
    LaunchedEffect(currentVariant, variantCycleIndex) {
        if (currentVariant == RotAnimationVariant.IdleBlink && !isTapReacting) {
            val cycleDelay = when (state.energyLevel) {
                RotEnergyLevel.High -> 6000L
                RotEnergyLevel.Medium -> 8000L
                RotEnergyLevel.Low -> 10000L
            }
            delay(cycleDelay)
            
            if (!isTapReacting) {
                val variants = listOf(
                    RotAnimationVariant.Waving,
                    RotAnimationVariant.Bounce,
                    RotAnimationVariant.Stretch
                )
                currentVariant = variants[variantCycleIndex % variants.size]
            }
        }
    }
    
    LaunchedEffect(currentVariant) {
        when (currentVariant) {
            RotAnimationVariant.Waving -> {
                repeat(3) {
                    armWaveAngle.animateTo(25f, tween(200))
                    armWaveAngle.animateTo(-15f, tween(200))
                }
                armWaveAngle.animateTo(0f, tween(150))
                currentVariant = RotAnimationVariant.IdleBlink
                variantCycleIndex++
            }
            RotAnimationVariant.Bounce -> {
                repeat(2) {
                    bounceOffset.animateTo(-12f, tween(150, easing = FastOutSlowInEasing))
                    squashAmount.snapTo(0.95f)
                    bounceOffset.animateTo(0f, tween(150, easing = FastOutSlowInEasing))
                    squashAmount.animateTo(1.03f, tween(80))
                    squashAmount.animateTo(1f, tween(100))
                }
                currentVariant = RotAnimationVariant.IdleBlink
                variantCycleIndex++
            }
            RotAnimationVariant.Stretch -> {
                squashAmount.animateTo(1.08f, tween(400, easing = FastOutSlowInEasing))
                delay(200)
                squashAmount.animateTo(0.95f, tween(200))
                squashAmount.animateTo(1f, tween(200))
                currentVariant = RotAnimationVariant.IdleBlink
                variantCycleIndex++
            }
            else -> {}
        }
    }
    
    fun handleTap() {
        isTapReacting = true
        onTap?.invoke()
    }
    
    LaunchedEffect(isTapReacting) {
        if (isTapReacting) {
            val prevVariant = currentVariant
            currentVariant = RotAnimationVariant.Bounce
            bounceOffset.animateTo(-15f, tween(100))
            squashAmount.snapTo(0.9f)
            bounceOffset.animateTo(0f, tween(150))
            squashAmount.animateTo(1.05f, tween(80))
            squashAmount.animateTo(1f, tween(100))
            isTapReacting = false
            currentVariant = RotAnimationVariant.IdleBlink
        }
    }
    
    val isBlinking = blinkPhase in 0.48f..0.52f || blinkPhase in 0.78f..0.82f
    val eyeOpenAmount = when {
        isBlinking -> 0.1f
        currentVariant == RotAnimationVariant.PhoneDown && phaseProgress.value < 0.5f -> 0.7f
        currentVariant == RotAnimationVariant.PhoneDown && phaseProgress.value in 0.3f..0.6f -> 0.0f
        else -> 1f
    }
    
    val gentleBobY = sin(idleBob * 2 * PI.toFloat()) * 2f
    
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { handleTap() }
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = size.width / 2f
            val centerY = size.height / 2f
            val baseSize = minOf(size.width, size.height) * 0.42f
            
            val totalBounce = bounceOffset.value + gentleBobY
            val totalSquash = squashAmount.value * breathing
            
            drawRotCharacter(
                centerX = centerX,
                centerY = centerY + totalBounce,
                baseSize = baseSize,
                squash = totalSquash,
                eyeOpenAmount = eyeOpenAmount,
                armWaveAngle = armWaveAngle.value,
                energyLevel = state.energyLevel,
                showPhone = phoneVisibility.value > 0.1f,
                phoneAlpha = phoneVisibility.value,
                lookingDown = currentVariant == RotAnimationVariant.PhoneDown && phaseProgress.value < 0.5f,
                isHappy = currentVariant != RotAnimationVariant.PhoneDown || phaseProgress.value > 0.3f,
                isWaving = currentVariant == RotAnimationVariant.Waving
            )
        }
    }
}

private fun DrawScope.drawRotCharacter(
    centerX: Float,
    centerY: Float,
    baseSize: Float,
    squash: Float,
    eyeOpenAmount: Float,
    armWaveAngle: Float,
    energyLevel: RotEnergyLevel,
    showPhone: Boolean,
    phoneAlpha: Float,
    lookingDown: Boolean,
    isHappy: Boolean,
    isWaving: Boolean
) {
    val brainPink = Color(0xFFFAB999)
    val brainShadow = Color(0xFFE8A085)
    val outline = Color(0xFF3D2C2E)
    val blush = Color(0xFFF58099)
    val eyeColor = Color(0xFF1C1C1E)
    val highlight = Color.White
    
    val brainWidth = baseSize * 1.1f
    val brainHeight = baseSize * 0.85f * squash
    val brainTop = centerY - brainHeight * 0.55f
    
    val shadowAlpha = when (energyLevel) {
        RotEnergyLevel.High -> 0.25f
        RotEnergyLevel.Medium -> 0.2f
        RotEnergyLevel.Low -> 0.15f
    }
    drawOval(
        color = Color.Black.copy(alpha = shadowAlpha),
        topLeft = Offset(centerX - baseSize * 0.35f, centerY + brainHeight * 0.65f),
        size = Size(baseSize * 0.7f, baseSize * 0.12f)
    )
    
    val legWidth = baseSize * 0.08f
    val legHeight = baseSize * 0.22f
    val legSpacing = baseSize * 0.25f
    
    drawRoundRect(
        color = brainPink,
        topLeft = Offset(centerX - legSpacing - legWidth / 2, centerY + brainHeight * 0.35f),
        size = Size(legWidth, legHeight),
        cornerRadius = CornerRadius(legWidth / 2)
    )
    drawRoundRect(
        color = outline,
        topLeft = Offset(centerX - legSpacing - legWidth / 2, centerY + brainHeight * 0.35f),
        size = Size(legWidth, legHeight),
        cornerRadius = CornerRadius(legWidth / 2),
        style = Stroke(width = baseSize * 0.025f)
    )
    
    drawRoundRect(
        color = brainPink,
        topLeft = Offset(centerX + legSpacing - legWidth / 2, centerY + brainHeight * 0.35f),
        size = Size(legWidth, legHeight),
        cornerRadius = CornerRadius(legWidth / 2)
    )
    drawRoundRect(
        color = outline,
        topLeft = Offset(centerX + legSpacing - legWidth / 2, centerY + brainHeight * 0.35f),
        size = Size(legWidth, legHeight),
        cornerRadius = CornerRadius(legWidth / 2),
        style = Stroke(width = baseSize * 0.025f)
    )
    
    val armWidth = baseSize * 0.07f
    val armLength = baseSize * 0.18f
    val armY = centerY + brainHeight * 0.1f
    
    if (!isWaving) {
        drawRoundRect(
            color = brainPink,
            topLeft = Offset(centerX - brainWidth * 0.52f - armWidth, armY),
            size = Size(armLength, armWidth),
            cornerRadius = CornerRadius(armWidth / 2)
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(centerX - brainWidth * 0.52f - armWidth, armY),
            size = Size(armLength, armWidth),
            cornerRadius = CornerRadius(armWidth / 2),
            style = Stroke(width = baseSize * 0.025f)
        )
    }
    
    if (isWaving) {
        val wavePivotX = centerX + brainWidth * 0.48f
        val wavePivotY = armY
        val waveAngleRad = armWaveAngle * PI.toFloat() / 180f
        
        drawContext.canvas.save()
        drawContext.canvas.translate(wavePivotX, wavePivotY)
        drawContext.canvas.rotate(waveAngleRad * 180f / PI.toFloat())
        
        drawRoundRect(
            color = brainPink,
            topLeft = Offset(0f, -armWidth / 2),
            size = Size(armLength * 1.2f, armWidth),
            cornerRadius = CornerRadius(armWidth / 2)
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(0f, -armWidth / 2),
            size = Size(armLength * 1.2f, armWidth),
            cornerRadius = CornerRadius(armWidth / 2),
            style = Stroke(width = baseSize * 0.025f)
        )
        
        drawContext.canvas.restore()
    } else {
        drawRoundRect(
            color = brainPink,
            topLeft = Offset(centerX + brainWidth * 0.42f, armY),
            size = Size(armLength, armWidth),
            cornerRadius = CornerRadius(armWidth / 2)
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(centerX + brainWidth * 0.42f, armY),
            size = Size(armLength, armWidth),
            cornerRadius = CornerRadius(armWidth / 2),
            style = Stroke(width = baseSize * 0.025f)
        )
    }
    
    val brainPath = Path().apply {
        val cx = centerX
        val top = brainTop
        val bottom = centerY + brainHeight * 0.45f
        val left = cx - brainWidth * 0.5f
        val right = cx + brainWidth * 0.5f
        
        moveTo(cx, top)
        cubicTo(cx + brainWidth * 0.15f, top - brainHeight * 0.08f, 
                cx + brainWidth * 0.35f, top - brainHeight * 0.05f,
                cx + brainWidth * 0.4f, top + brainHeight * 0.1f)
        cubicTo(right + brainWidth * 0.05f, top + brainHeight * 0.15f,
                right + brainWidth * 0.08f, top + brainHeight * 0.4f,
                right, centerY)
        cubicTo(right + brainWidth * 0.02f, centerY + brainHeight * 0.25f,
                right - brainWidth * 0.1f, bottom,
                cx, bottom)
        cubicTo(left + brainWidth * 0.1f, bottom,
                left - brainWidth * 0.02f, centerY + brainHeight * 0.25f,
                left, centerY)
        cubicTo(left - brainWidth * 0.08f, top + brainHeight * 0.4f,
                left - brainWidth * 0.05f, top + brainHeight * 0.15f,
                cx - brainWidth * 0.4f, top + brainHeight * 0.1f)
        cubicTo(cx - brainWidth * 0.35f, top - brainHeight * 0.05f,
                cx - brainWidth * 0.15f, top - brainHeight * 0.08f,
                cx, top)
        close()
    }
    
    drawPath(brainPath, brainPink, style = Fill)
    drawPath(brainPath, outline, style = Stroke(width = baseSize * 0.04f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    
    val foldColor = brainShadow
    val foldStroke = baseSize * 0.022f
    
    drawArc(
        color = foldColor,
        startAngle = 200f,
        sweepAngle = 70f,
        useCenter = false,
        topLeft = Offset(centerX - brainWidth * 0.3f, brainTop + brainHeight * 0.1f),
        size = Size(brainWidth * 0.25f, brainHeight * 0.25f),
        style = Stroke(width = foldStroke, cap = StrokeCap.Round)
    )
    drawArc(
        color = foldColor,
        startAngle = 220f,
        sweepAngle = 60f,
        useCenter = false,
        topLeft = Offset(centerX + brainWidth * 0.08f, brainTop + brainHeight * 0.08f),
        size = Size(brainWidth * 0.22f, brainHeight * 0.22f),
        style = Stroke(width = foldStroke, cap = StrokeCap.Round)
    )
    drawArc(
        color = foldColor,
        startAngle = 180f,
        sweepAngle = 80f,
        useCenter = false,
        topLeft = Offset(centerX - brainWidth * 0.15f, brainTop - brainHeight * 0.02f),
        size = Size(brainWidth * 0.3f, brainHeight * 0.2f),
        style = Stroke(width = foldStroke, cap = StrokeCap.Round)
    )
    
    val eyeSpacing = brainWidth * 0.18f
    val eyeY = centerY - brainHeight * 0.08f + (if (lookingDown) brainHeight * 0.05f else 0f)
    val eyeSize = baseSize * 0.09f
    
    val eyeHeight = eyeSize * eyeOpenAmount
    
    if (eyeOpenAmount > 0.2f) {
        drawOval(
            color = eyeColor,
            topLeft = Offset(centerX - eyeSpacing - eyeSize / 2, eyeY - eyeHeight / 2),
            size = Size(eyeSize, eyeHeight)
        )
        drawOval(
            color = eyeColor,
            topLeft = Offset(centerX + eyeSpacing - eyeSize / 2, eyeY - eyeHeight / 2),
            size = Size(eyeSize, eyeHeight)
        )
        
        if (eyeOpenAmount > 0.5f) {
            val highlightSize = eyeSize * 0.35f
            drawCircle(
                color = highlight,
                radius = highlightSize / 2,
                center = Offset(centerX - eyeSpacing + eyeSize * 0.15f, eyeY - eyeHeight * 0.15f)
            )
            drawCircle(
                color = highlight,
                radius = highlightSize / 2,
                center = Offset(centerX + eyeSpacing + eyeSize * 0.15f, eyeY - eyeHeight * 0.15f)
            )
        }
    } else {
        val lineY = eyeY
        val lineWidth = eyeSize * 1.2f
        drawLine(
            color = eyeColor,
            start = Offset(centerX - eyeSpacing - lineWidth / 2, lineY),
            end = Offset(centerX - eyeSpacing + lineWidth / 2, lineY),
            strokeWidth = baseSize * 0.03f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = eyeColor,
            start = Offset(centerX + eyeSpacing - lineWidth / 2, lineY),
            end = Offset(centerX + eyeSpacing + lineWidth / 2, lineY),
            strokeWidth = baseSize * 0.03f,
            cap = StrokeCap.Round
        )
    }
    
    val eyebrowY = eyeY - eyeSize * 0.9f
    val eyebrowWidth = eyeSize * 0.8f
    val eyebrowDroop = when (energyLevel) {
        RotEnergyLevel.High -> 0f
        RotEnergyLevel.Medium -> brainHeight * 0.015f
        RotEnergyLevel.Low -> brainHeight * 0.035f
    }
    
    drawLine(
        color = brainShadow,
        start = Offset(centerX - eyeSpacing - eyebrowWidth / 2, eyebrowY + eyebrowDroop),
        end = Offset(centerX - eyeSpacing + eyebrowWidth / 2, eyebrowY),
        strokeWidth = baseSize * 0.025f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = brainShadow,
        start = Offset(centerX + eyeSpacing - eyebrowWidth / 2, eyebrowY),
        end = Offset(centerX + eyeSpacing + eyebrowWidth / 2, eyebrowY + eyebrowDroop),
        strokeWidth = baseSize * 0.025f,
        cap = StrokeCap.Round
    )
    
    val blushY = eyeY + eyeSize * 0.6f
    val blushSize = baseSize * 0.08f
    val blushAlpha = when (energyLevel) {
        RotEnergyLevel.High -> 0.6f
        RotEnergyLevel.Medium -> 0.4f
        RotEnergyLevel.Low -> 0.25f
    }
    drawOval(
        color = blush.copy(alpha = blushAlpha),
        topLeft = Offset(centerX - eyeSpacing - brainWidth * 0.08f - blushSize / 2, blushY),
        size = Size(blushSize, blushSize * 0.6f)
    )
    drawOval(
        color = blush.copy(alpha = blushAlpha),
        topLeft = Offset(centerX + eyeSpacing + brainWidth * 0.08f - blushSize / 2, blushY),
        size = Size(blushSize, blushSize * 0.6f)
    )
    
    val mouthY = centerY + brainHeight * 0.12f
    val mouthWidth = brainWidth * 0.18f
    
    if (isHappy && eyeOpenAmount <= 0.2f) {
        val smilePath = Path().apply {
            moveTo(centerX - mouthWidth / 2, mouthY - mouthWidth * 0.1f)
            quadraticBezierTo(centerX, mouthY + mouthWidth * 0.4f, centerX + mouthWidth / 2, mouthY - mouthWidth * 0.1f)
        }
        drawPath(smilePath, eyeColor, style = Stroke(width = baseSize * 0.03f, cap = StrokeCap.Round))
    } else if (isHappy) {
        val smilePath = Path().apply {
            moveTo(centerX - mouthWidth / 2, mouthY)
            quadraticBezierTo(centerX, mouthY + mouthWidth * 0.35f, centerX + mouthWidth / 2, mouthY)
        }
        drawPath(smilePath, eyeColor, style = Stroke(width = baseSize * 0.028f, cap = StrokeCap.Round))
    } else {
        when (energyLevel) {
            RotEnergyLevel.Low -> {
                val frownPath = Path().apply {
                    moveTo(centerX - mouthWidth / 2, mouthY + mouthWidth * 0.15f)
                    quadraticBezierTo(centerX, mouthY - mouthWidth * 0.1f, centerX + mouthWidth / 2, mouthY + mouthWidth * 0.15f)
                }
                drawPath(frownPath, eyeColor, style = Stroke(width = baseSize * 0.025f, cap = StrokeCap.Round))
            }
            else -> {
                drawLine(
                    color = eyeColor,
                    start = Offset(centerX - mouthWidth / 3, mouthY),
                    end = Offset(centerX + mouthWidth / 3, mouthY),
                    strokeWidth = baseSize * 0.025f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
    
    if (showPhone) {
        val phoneWidth = baseSize * 0.12f
        val phoneHeight = baseSize * 0.18f
        val phoneX = centerX - phoneWidth / 2
        val phoneY = centerY + brainHeight * 0.05f
        
        drawRoundRect(
            color = Color(0xFF4A4A4A).copy(alpha = phoneAlpha),
            topLeft = Offset(phoneX, phoneY),
            size = Size(phoneWidth, phoneHeight),
            cornerRadius = CornerRadius(baseSize * 0.015f)
        )
        drawRoundRect(
            color = Color(0xFF6ECFFF).copy(alpha = phoneAlpha * 0.8f),
            topLeft = Offset(phoneX + phoneWidth * 0.1f, phoneY + phoneHeight * 0.1f),
            size = Size(phoneWidth * 0.8f, phoneHeight * 0.75f),
            cornerRadius = CornerRadius(baseSize * 0.008f)
        )
    }
}

fun healthToEnergyLevel(healthPercent: Int): RotEnergyLevel = when {
    healthPercent >= 80 -> RotEnergyLevel.High
    healthPercent >= 40 -> RotEnergyLevel.Medium
    else -> RotEnergyLevel.Low
}

@Composable
fun InterventionRotMascot(
    expression: RotExpression,
    modifier: Modifier = Modifier,
    breathingPhase: Float = 0f
) {
    val infiniteTransition = rememberInfiniteTransition(label = "intervention_rot")
    
    val breathing by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            tween(2200, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "breathing"
    )
    
    val gentleBob by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(2500, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "gentle_bob"
    )
    
    val blinkPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(4500, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "blink"
    )
    
    val isBlinking = blinkPhase in 0.46f..0.50f
    val bobY = sin(gentleBob * 2 * PI.toFloat()) * 3f
    
    Box(modifier = modifier.aspectRatio(1f)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = size.width / 2f
            val centerY = size.height / 2f
            val baseSize = minOf(size.width, size.height) * 0.42f
            
            drawInterventionRotCharacter(
                centerX = centerX,
                centerY = centerY + bobY,
                baseSize = baseSize,
                squash = breathing,
                expression = expression,
                isBlinking = isBlinking && expression != RotExpression.Sick,
                breathingPhase = breathingPhase
            )
        }
    }
}

private fun DrawScope.drawInterventionRotCharacter(
    centerX: Float,
    centerY: Float,
    baseSize: Float,
    squash: Float,
    expression: RotExpression,
    isBlinking: Boolean,
    breathingPhase: Float
) {
    val brainPink = Color(0xFFFAB999)
    val brainShadow = Color(0xFFE8A085)
    val outline = Color(0xFF3D2C2E)
    val blush = Color(0xFFF58099)
    val eyeColor = Color(0xFF1C1C1E)
    val highlight = Color.White
    
    val brainWidth = baseSize * 1.1f
    val brainHeight = baseSize * 0.85f * squash
    val brainTop = centerY - brainHeight * 0.55f
    
    val slumped = expression == RotExpression.Sick
    val verticalOffset = if (slumped) brainHeight * 0.15f else 0f
    val adjustedCenterY = centerY + verticalOffset
    val adjustedBrainTop = brainTop + verticalOffset
    
    drawOval(
        color = Color.Black.copy(alpha = 0.2f),
        topLeft = Offset(centerX - baseSize * 0.4f, adjustedCenterY + brainHeight * 0.6f),
        size = Size(baseSize * 0.8f, baseSize * 0.14f)
    )
    
    val legWidth = baseSize * 0.08f
    val legHeight = if (slumped) baseSize * 0.12f else baseSize * 0.22f
    val legSpacing = baseSize * 0.25f
    val legY = adjustedCenterY + brainHeight * (if (slumped) 0.4f else 0.35f)
    
    if (slumped) {
        drawRoundRect(
            color = brainPink,
            topLeft = Offset(centerX - legSpacing * 1.2f - legWidth, legY),
            size = Size(legWidth * 1.5f, legHeight),
            cornerRadius = CornerRadius(legWidth / 2)
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(centerX - legSpacing * 1.2f - legWidth, legY),
            size = Size(legWidth * 1.5f, legHeight),
            cornerRadius = CornerRadius(legWidth / 2),
            style = Stroke(width = baseSize * 0.025f)
        )
        drawRoundRect(
            color = brainPink,
            topLeft = Offset(centerX + legSpacing * 0.5f, legY),
            size = Size(legWidth * 1.5f, legHeight),
            cornerRadius = CornerRadius(legWidth / 2)
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(centerX + legSpacing * 0.5f, legY),
            size = Size(legWidth * 1.5f, legHeight),
            cornerRadius = CornerRadius(legWidth / 2),
            style = Stroke(width = baseSize * 0.025f)
        )
    } else {
        drawRoundRect(
            color = brainPink,
            topLeft = Offset(centerX - legSpacing - legWidth / 2, legY),
            size = Size(legWidth, legHeight),
            cornerRadius = CornerRadius(legWidth / 2)
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(centerX - legSpacing - legWidth / 2, legY),
            size = Size(legWidth, legHeight),
            cornerRadius = CornerRadius(legWidth / 2),
            style = Stroke(width = baseSize * 0.025f)
        )
        drawRoundRect(
            color = brainPink,
            topLeft = Offset(centerX + legSpacing - legWidth / 2, legY),
            size = Size(legWidth, legHeight),
            cornerRadius = CornerRadius(legWidth / 2)
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(centerX + legSpacing - legWidth / 2, legY),
            size = Size(legWidth, legHeight),
            cornerRadius = CornerRadius(legWidth / 2),
            style = Stroke(width = baseSize * 0.025f)
        )
    }
    
    val armWidth = baseSize * 0.07f
    val armLength = baseSize * 0.18f
    val armY = adjustedCenterY + brainHeight * 0.1f
    
    when (expression) {
        RotExpression.Peaceful, RotExpression.Pleading, RotExpression.Breathing -> {
            val handsCenterX = centerX
            val handsY = adjustedCenterY + brainHeight * 0.25f
            drawOval(
                color = brainPink,
                topLeft = Offset(handsCenterX - armWidth * 1.2f, handsY - armWidth * 0.8f),
                size = Size(armWidth * 2.4f, armWidth * 1.6f)
            )
            drawOval(
                color = outline,
                topLeft = Offset(handsCenterX - armWidth * 1.2f, handsY - armWidth * 0.8f),
                size = Size(armWidth * 2.4f, armWidth * 1.6f),
                style = Stroke(width = baseSize * 0.02f)
            )
        }
        RotExpression.Annoyed -> {
            drawRoundRect(
                color = brainPink,
                topLeft = Offset(centerX - brainWidth * 0.52f - armWidth, armY),
                size = Size(armLength, armWidth),
                cornerRadius = CornerRadius(armWidth / 2)
            )
            drawRoundRect(
                color = outline,
                topLeft = Offset(centerX - brainWidth * 0.52f - armWidth, armY),
                size = Size(armLength, armWidth),
                cornerRadius = CornerRadius(armWidth / 2),
                style = Stroke(width = baseSize * 0.025f)
            )
            
            val hipArmX = centerX + brainWidth * 0.35f
            val hipArmY = adjustedCenterY + brainHeight * 0.15f
            drawCircle(
                color = brainPink,
                radius = armWidth * 0.9f,
                center = Offset(hipArmX, hipArmY)
            )
            drawCircle(
                color = outline,
                radius = armWidth * 0.9f,
                center = Offset(hipArmX, hipArmY),
                style = Stroke(width = baseSize * 0.025f)
            )
        }
        RotExpression.Sick -> {
            val leftArmX = centerX - brainWidth * 0.4f
            val leftArmY = adjustedCenterY + brainHeight * 0.35f
            drawOval(
                color = brainPink,
                topLeft = Offset(leftArmX - armWidth, leftArmY),
                size = Size(armWidth * 1.5f, armWidth * 0.8f)
            )
            drawOval(
                color = outline,
                topLeft = Offset(leftArmX - armWidth, leftArmY),
                size = Size(armWidth * 1.5f, armWidth * 0.8f),
                style = Stroke(width = baseSize * 0.02f)
            )
            
            val rightArmX = centerX + brainWidth * 0.3f
            val rightArmY = adjustedCenterY + brainHeight * 0.35f
            drawOval(
                color = brainPink,
                topLeft = Offset(rightArmX, rightArmY),
                size = Size(armWidth * 1.5f, armWidth * 0.8f)
            )
            drawOval(
                color = outline,
                topLeft = Offset(rightArmX, rightArmY),
                size = Size(armWidth * 1.5f, armWidth * 0.8f),
                style = Stroke(width = baseSize * 0.02f)
            )
        }
        else -> {
            drawRoundRect(
                color = brainPink,
                topLeft = Offset(centerX - brainWidth * 0.52f - armWidth, armY),
                size = Size(armLength, armWidth),
                cornerRadius = CornerRadius(armWidth / 2)
            )
            drawRoundRect(
                color = outline,
                topLeft = Offset(centerX - brainWidth * 0.52f - armWidth, armY),
                size = Size(armLength, armWidth),
                cornerRadius = CornerRadius(armWidth / 2),
                style = Stroke(width = baseSize * 0.025f)
            )
            drawRoundRect(
                color = brainPink,
                topLeft = Offset(centerX + brainWidth * 0.42f, armY),
                size = Size(armLength, armWidth),
                cornerRadius = CornerRadius(armWidth / 2)
            )
            drawRoundRect(
                color = outline,
                topLeft = Offset(centerX + brainWidth * 0.42f, armY),
                size = Size(armLength, armWidth),
                cornerRadius = CornerRadius(armWidth / 2),
                style = Stroke(width = baseSize * 0.025f)
            )
        }
    }
    
    val brainPath = Path().apply {
        val cx = centerX
        val top = adjustedBrainTop
        val bottom = adjustedCenterY + brainHeight * 0.45f
        val left = cx - brainWidth * 0.5f
        val right = cx + brainWidth * 0.5f
        
        moveTo(cx, top)
        cubicTo(cx + brainWidth * 0.15f, top - brainHeight * 0.08f, 
                cx + brainWidth * 0.35f, top - brainHeight * 0.05f,
                cx + brainWidth * 0.4f, top + brainHeight * 0.1f)
        cubicTo(right + brainWidth * 0.05f, top + brainHeight * 0.15f,
                right + brainWidth * 0.08f, top + brainHeight * 0.4f,
                right, adjustedCenterY)
        cubicTo(right + brainWidth * 0.02f, adjustedCenterY + brainHeight * 0.25f,
                right - brainWidth * 0.1f, bottom,
                cx, bottom)
        cubicTo(left + brainWidth * 0.1f, bottom,
                left - brainWidth * 0.02f, adjustedCenterY + brainHeight * 0.25f,
                left, adjustedCenterY)
        cubicTo(left - brainWidth * 0.08f, top + brainHeight * 0.4f,
                left - brainWidth * 0.05f, top + brainHeight * 0.15f,
                cx - brainWidth * 0.4f, top + brainHeight * 0.1f)
        cubicTo(cx - brainWidth * 0.35f, top - brainHeight * 0.05f,
                cx - brainWidth * 0.15f, top - brainHeight * 0.08f,
                cx, top)
        close()
    }
    
    drawPath(brainPath, brainPink, style = Fill)
    drawPath(brainPath, outline, style = Stroke(width = baseSize * 0.04f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    
    val foldColor = brainShadow
    val foldStroke = baseSize * 0.022f
    
    drawArc(
        color = foldColor,
        startAngle = 200f,
        sweepAngle = 70f,
        useCenter = false,
        topLeft = Offset(centerX - brainWidth * 0.3f, adjustedBrainTop + brainHeight * 0.1f),
        size = Size(brainWidth * 0.25f, brainHeight * 0.25f),
        style = Stroke(width = foldStroke, cap = StrokeCap.Round)
    )
    drawArc(
        color = foldColor,
        startAngle = 220f,
        sweepAngle = 60f,
        useCenter = false,
        topLeft = Offset(centerX + brainWidth * 0.08f, adjustedBrainTop + brainHeight * 0.08f),
        size = Size(brainWidth * 0.22f, brainHeight * 0.22f),
        style = Stroke(width = foldStroke, cap = StrokeCap.Round)
    )
    drawArc(
        color = foldColor,
        startAngle = 180f,
        sweepAngle = 80f,
        useCenter = false,
        topLeft = Offset(centerX - brainWidth * 0.15f, adjustedBrainTop - brainHeight * 0.02f),
        size = Size(brainWidth * 0.3f, brainHeight * 0.2f),
        style = Stroke(width = foldStroke, cap = StrokeCap.Round)
    )
    
    val eyeSpacing = brainWidth * 0.18f
    val eyeY = adjustedCenterY - brainHeight * 0.08f
    val eyeSize = baseSize * 0.09f
    
    when (expression) {
        RotExpression.Peaceful, RotExpression.Pleading, RotExpression.Breathing -> {
            val lineY = eyeY
            val lineWidth = eyeSize * 1.1f
            val curveAmount = baseSize * 0.015f
            
            val leftEyePath = Path().apply {
                moveTo(centerX - eyeSpacing - lineWidth / 2, lineY)
                quadraticBezierTo(
                    centerX - eyeSpacing, lineY - curveAmount,
                    centerX - eyeSpacing + lineWidth / 2, lineY
                )
            }
            drawPath(leftEyePath, eyeColor, style = Stroke(width = baseSize * 0.03f, cap = StrokeCap.Round))
            
            val rightEyePath = Path().apply {
                moveTo(centerX + eyeSpacing - lineWidth / 2, lineY)
                quadraticBezierTo(
                    centerX + eyeSpacing, lineY - curveAmount,
                    centerX + eyeSpacing + lineWidth / 2, lineY
                )
            }
            drawPath(rightEyePath, eyeColor, style = Stroke(width = baseSize * 0.03f, cap = StrokeCap.Round))
        }
        RotExpression.Annoyed -> {
            val lineY = eyeY
            val lineWidth = eyeSize * 0.9f
            drawLine(
                color = eyeColor,
                start = Offset(centerX - eyeSpacing - lineWidth / 2, lineY),
                end = Offset(centerX - eyeSpacing + lineWidth / 2, lineY),
                strokeWidth = baseSize * 0.03f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = eyeColor,
                start = Offset(centerX + eyeSpacing - lineWidth / 2, lineY),
                end = Offset(centerX + eyeSpacing + lineWidth / 2, lineY),
                strokeWidth = baseSize * 0.03f,
                cap = StrokeCap.Round
            )
            
            val browY = eyeY - eyeSize * 0.7f
            val browWidth = eyeSize * 0.7f
            drawLine(
                color = brainShadow,
                start = Offset(centerX - eyeSpacing - browWidth / 2, browY + baseSize * 0.02f),
                end = Offset(centerX - eyeSpacing + browWidth / 2, browY - baseSize * 0.02f),
                strokeWidth = baseSize * 0.028f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = brainShadow,
                start = Offset(centerX + eyeSpacing - browWidth / 2, browY - baseSize * 0.02f),
                end = Offset(centerX + eyeSpacing + browWidth / 2, browY + baseSize * 0.02f),
                strokeWidth = baseSize * 0.028f,
                cap = StrokeCap.Round
            )
        }
        RotExpression.Sick -> {
            drawOval(
                color = eyeColor,
                topLeft = Offset(centerX - eyeSpacing - eyeSize * 0.5f, eyeY - eyeSize * 0.3f),
                size = Size(eyeSize, eyeSize * 0.6f)
            )
            drawCircle(
                color = highlight,
                radius = eyeSize * 0.15f,
                center = Offset(centerX - eyeSpacing + eyeSize * 0.1f, eyeY - eyeSize * 0.1f)
            )
            
            drawOval(
                color = eyeColor,
                topLeft = Offset(centerX + eyeSpacing - eyeSize * 0.5f, eyeY - eyeSize * 0.3f),
                size = Size(eyeSize, eyeSize * 0.6f)
            )
            drawCircle(
                color = highlight,
                radius = eyeSize * 0.15f,
                center = Offset(centerX + eyeSpacing + eyeSize * 0.1f, eyeY - eyeSize * 0.1f)
            )
            
            val browY = eyeY - eyeSize * 0.8f
            val browWidth = eyeSize * 0.8f
            drawLine(
                color = brainShadow,
                start = Offset(centerX - eyeSpacing - browWidth / 2, browY - baseSize * 0.03f),
                end = Offset(centerX - eyeSpacing + browWidth / 2, browY + baseSize * 0.02f),
                strokeWidth = baseSize * 0.025f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = brainShadow,
                start = Offset(centerX + eyeSpacing - browWidth / 2, browY + baseSize * 0.02f),
                end = Offset(centerX + eyeSpacing + browWidth / 2, browY - baseSize * 0.03f),
                strokeWidth = baseSize * 0.025f,
                cap = StrokeCap.Round
            )
        }
        else -> {
            if (isBlinking) {
                val lineY = eyeY
                val lineWidth = eyeSize * 1.2f
                drawLine(
                    color = eyeColor,
                    start = Offset(centerX - eyeSpacing - lineWidth / 2, lineY),
                    end = Offset(centerX - eyeSpacing + lineWidth / 2, lineY),
                    strokeWidth = baseSize * 0.03f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = eyeColor,
                    start = Offset(centerX + eyeSpacing - lineWidth / 2, lineY),
                    end = Offset(centerX + eyeSpacing + lineWidth / 2, lineY),
                    strokeWidth = baseSize * 0.03f,
                    cap = StrokeCap.Round
                )
            } else {
                drawOval(
                    color = eyeColor,
                    topLeft = Offset(centerX - eyeSpacing - eyeSize / 2, eyeY - eyeSize / 2),
                    size = Size(eyeSize, eyeSize)
                )
                drawCircle(
                    color = highlight,
                    radius = eyeSize * 0.18f,
                    center = Offset(centerX - eyeSpacing + eyeSize * 0.15f, eyeY - eyeSize * 0.15f)
                )
                
                drawOval(
                    color = eyeColor,
                    topLeft = Offset(centerX + eyeSpacing - eyeSize / 2, eyeY - eyeSize / 2),
                    size = Size(eyeSize, eyeSize)
                )
                drawCircle(
                    color = highlight,
                    radius = eyeSize * 0.18f,
                    center = Offset(centerX + eyeSpacing + eyeSize * 0.15f, eyeY - eyeSize * 0.15f)
                )
            }
        }
    }
    
    val blushY = eyeY + eyeSize * 0.6f
    val blushSize = baseSize * 0.08f
    val blushAlpha = if (expression == RotExpression.Sick) 0.7f else 0.5f
    drawOval(
        color = blush.copy(alpha = blushAlpha),
        topLeft = Offset(centerX - eyeSpacing - brainWidth * 0.08f - blushSize / 2, blushY),
        size = Size(blushSize, blushSize * 0.6f)
    )
    drawOval(
        color = blush.copy(alpha = blushAlpha),
        topLeft = Offset(centerX + eyeSpacing + brainWidth * 0.08f - blushSize / 2, blushY),
        size = Size(blushSize, blushSize * 0.6f)
    )
    
    val mouthY = adjustedCenterY + brainHeight * 0.12f
    val mouthWidth = brainWidth * 0.18f
    
    when (expression) {
        RotExpression.Peaceful, RotExpression.Pleading, RotExpression.Breathing -> {
            val smilePath = Path().apply {
                moveTo(centerX - mouthWidth / 2, mouthY - mouthWidth * 0.08f)
                quadraticBezierTo(centerX, mouthY + mouthWidth * 0.3f, centerX + mouthWidth / 2, mouthY - mouthWidth * 0.08f)
            }
            drawPath(smilePath, eyeColor, style = Stroke(width = baseSize * 0.028f, cap = StrokeCap.Round))
        }
        RotExpression.Annoyed -> {
            val frownPath = Path().apply {
                moveTo(centerX - mouthWidth / 2, mouthY + mouthWidth * 0.1f)
                quadraticBezierTo(centerX, mouthY - mouthWidth * 0.15f, centerX + mouthWidth / 2, mouthY + mouthWidth * 0.1f)
            }
            drawPath(frownPath, eyeColor, style = Stroke(width = baseSize * 0.028f, cap = StrokeCap.Round))
        }
        RotExpression.Sick -> {
            val sadPath = Path().apply {
                moveTo(centerX - mouthWidth / 3, mouthY + mouthWidth * 0.08f)
                quadraticBezierTo(centerX, mouthY - mouthWidth * 0.08f, centerX + mouthWidth / 3, mouthY + mouthWidth * 0.08f)
            }
            drawPath(sadPath, eyeColor, style = Stroke(width = baseSize * 0.025f, cap = StrokeCap.Round))
            
            val thermometerX = centerX + mouthWidth * 0.4f
            val thermometerY = mouthY
            val thermometerLength = baseSize * 0.18f
            val thermometerWidth = baseSize * 0.04f
            
            rotate(degrees = 25f, pivot = Offset(thermometerX, thermometerY)) {
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(thermometerX, thermometerY - thermometerWidth / 2),
                    size = Size(thermometerLength, thermometerWidth),
                    cornerRadius = CornerRadius(thermometerWidth / 2)
                )
                drawRoundRect(
                    color = outline,
                    topLeft = Offset(thermometerX, thermometerY - thermometerWidth / 2),
                    size = Size(thermometerLength, thermometerWidth),
                    cornerRadius = CornerRadius(thermometerWidth / 2),
                    style = Stroke(width = baseSize * 0.012f)
                )
                drawCircle(
                    color = Color(0xFFFF3B30),
                    radius = thermometerWidth * 0.6f,
                    center = Offset(thermometerX + thermometerLength - thermometerWidth * 0.8f, thermometerY)
                )
            }
        }
        else -> {
            val smilePath = Path().apply {
                moveTo(centerX - mouthWidth / 2, mouthY)
                quadraticBezierTo(centerX, mouthY + mouthWidth * 0.35f, centerX + mouthWidth / 2, mouthY)
            }
            drawPath(smilePath, eyeColor, style = Stroke(width = baseSize * 0.028f, cap = StrokeCap.Round))
        }
    }
}
