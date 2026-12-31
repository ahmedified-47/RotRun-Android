package com.ahmed.rotrun.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.ahmed.rotrun.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Brain Health bands: 80–100 bright, 40–79 steady, under 40 tired. */
enum class RotEnergy { High, Mid, Low }

fun energyFor(health: Int?): RotEnergy = when {
    health == null -> RotEnergy.Mid
    health >= 80 -> RotEnergy.High
    health >= 40 -> RotEnergy.Mid
    else -> RotEnergy.Low
}

/** Theme costume names. Home swaps pose sprites. It never draws a costume on top of Rot. */
fun homeCostume(theme: String): String = when (theme) {
    "Sunrise" -> "flower"
    "Zen" -> "zen"
    "Twilight" -> "scholar"
    "Cosmic" -> "robe"
    else -> "none"
}

fun homeSprite(energy: RotEnergy, seconds: Double, theme: String): RotPose {
    val band = when (energy) {
        RotEnergy.Low -> 0
        RotEnergy.Mid -> 1
        RotEnergy.High -> 2
    }
    if (band <= 0) {
        val poses = listOf(RotPose.PhoneSad, RotPose.Dizzy, RotPose.Sick, RotPose.PhoneSad)
        return poses[(seconds / 4.0).toInt().mod(poses.size)]
    }
    val costume = homeCostume(theme)
    val poses = when (costume) {
        "zen" -> listOf(RotPose.Breathing, RotPose.Happy, RotPose.Morning)
        "scholar" -> listOf(RotPose.Work, RotPose.Morning, RotPose.Happy)
        "flower" -> listOf(RotPose.Grass, RotPose.Happy, RotPose.Cheer)
        "robe" -> listOf(RotPose.Morning, RotPose.Happy, RotPose.Cheer)
        else -> if (band == 2) listOf(RotPose.Happy, RotPose.Morning, RotPose.Cheer, RotPose.Happy, RotPose.Grass)
        else listOf(RotPose.Morning, RotPose.Work, RotPose.Happy, RotPose.Watch)
    }
    val beat = if (costume == "none") 3.2 else 3.4
    return poses[(seconds / beat).toInt().mod(poses.size)]
}

/** Fixed poses for interventions, shields, presets and small badges. Each one keeps moving. */
enum class RotPose {
    Happy, Neutral, Pleading, Annoyed, Sick, Dizzy, Breathing, Sleeping,
    PhoneSad, Grass, Lounge, Beach, Watch, Spa, Cheer, Work, Morning,
}

/** Tests and previews pin the clock so a frame is reproducible. */
internal val LocalRotTime = compositionLocalOf<Long?> { null }

internal fun RotPose.sprite(): Int = when (this) {
    RotPose.Happy -> R.drawable.rot_wave_happy
    RotPose.Neutral -> R.drawable.rot_morning_fresh
    RotPose.Pleading -> R.drawable.rot_pleading_peaceful
    RotPose.Annoyed -> R.drawable.rot_annoyed_hip
    RotPose.Sick -> R.drawable.rot_thermometer_sick
    RotPose.Dizzy -> R.drawable.rot_dizzy_rot
    RotPose.Breathing, RotPose.Spa -> R.drawable.rot_zen_breathe
    RotPose.Sleeping -> R.drawable.rot_bedtime_sleep
    RotPose.PhoneSad -> R.drawable.rot_phone_sad
    RotPose.Grass -> R.drawable.rot_touch_grass
    RotPose.Lounge -> R.drawable.rot_sunglasses_chill
    RotPose.Beach -> R.drawable.rot_sunglasses_beach
    RotPose.Watch -> R.drawable.rot_watch_check
    RotPose.Cheer -> R.drawable.rot_celebrate_star
    RotPose.Work -> R.drawable.rot_work_focus
    RotPose.Morning -> R.drawable.rot_morning_fresh
}

/**
 * The Home Rot. Roams the hill, waves, and swaps sprites with Brain Health.
 * High health waves and celebrates, mid sips coffee, low looks dizzy or glued to a phone.
 * Only set [interactive] where nothing underneath needs the tap.
 */
@Composable
fun HomeRot(
    energy: RotEnergy,
    modifier: Modifier = Modifier,
    theme: String = "Grassy",
    intro: Boolean = true,
    interactive: Boolean = false,
    onLongPress: (() -> Unit)? = null,
    onTap: (() -> Unit)? = null,
) {
    val clock = rememberRotClock()
    var tapAt by remember { mutableLongStateOf(-1L) }
    val tap = if (interactive) {
        Modifier.pointerInput(onLongPress, onTap) {
            detectTapGestures(
                onTap = {
                    tapAt = clock.value
                    onTap?.invoke()
                },
                onLongPress = onLongPress?.let { action -> { action() } },
            )
        }
    } else {
        Modifier
    }
    val ms = clock.value
    val t = ms / 1000.0
    val pose = homeSprite(energy, t, theme)
    val stepRate = if (energy == RotEnergy.Low) 1.7 else 2.6
    val step = t * stepRate
    val hop = abs(sin(step * PI)).toFloat()
    val roamAmp = if (energy == RotEnergy.Low) 26f else 52f
    val roam = sin(t * 0.62).toFloat()
    val facing = if (cos(t * 0.62) >= 0) 1f else -1f
    val landing = 1f - hop
    var scaleX = 1f + landing * 0.09f
    var scaleY = 1f - landing * 0.08f
    var y = -hop * if (energy == RotEnergy.Low) 9f else 18f
    var tilt = roam * if (energy == RotEnergy.Low) 5f else 9f
    val tapAge = if (tapAt >= 0) (ms - tapAt) / 1000f else -1f
    if (tapAge in 0f..1f) {
        val tapHop = if (tapAge < 0.62f) sin((tapAge / 0.62f) * PI.toFloat()) else 0f
        y -= (if (energy == RotEnergy.Low) 16f else 28f) * tapHop
        scaleY += 0.08f * tapHop
        if (tapAge > 0.62f && tapAge < 0.86f) {
            val land = (tapAge - 0.62f) / 0.24f
            scaleX += 0.10f * (1f - land)
            scaleY -= 0.08f * (1f - land)
        }
    }
    Box(modifier.then(tap).semantics { contentDescription = "Rot" }, contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxSize()) {
            drawOval(
                Color.Black.copy(alpha = 0.16f),
                topLeft = Offset(size.width * 0.28f, size.height * 0.86f),
                size = Size(size.width * 0.44f, size.height * 0.08f),
            )
        }
        Image(
            painter = painterResource(pose.sprite()),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                translationX = roam * roamAmp
                translationY = y
                rotationZ = tilt
                this.scaleX = scaleX * facing
                this.scaleY = scaleY
            },
        )
    }
}

/** A posed Rot. [breath] (0 exhale … 1 inhale) lets the Breathing pose follow an outside timer. */
@Composable
fun RotMascot(pose: RotPose, modifier: Modifier = Modifier, breath: (() -> Float)? = null, animated: Boolean = true) {
    val clock = rememberRotClock()
    var changedAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(pose) { changedAt = clock.value }
    val ms = if (animated) clock.value else 0L
    val age = (ms - changedAt).coerceAtLeast(0L)
    val motion = if (animated) poseMotion(pose, ms, age, breath?.invoke()) else PoseMotion(0f, 0f, 0f, 1f, 1f)
    Image(
        painter = painterResource(pose.sprite()),
        contentDescription = "Rot",
        contentScale = ContentScale.Fit,
        modifier = modifier.graphicsLayer {
            translationX = motion.dx
            translationY = motion.dy
            rotationZ = motion.tilt
            scaleX = motion.scaleX
            scaleY = motion.scaleY
        },
    )
}

enum class RotEnergyLevel { High, Medium, Low }

enum class RotExpression { Peaceful, Neutral, Pleading, Annoyed, Sick, Breathing }

fun healthToEnergyLevel(healthPercent: Int): RotEnergyLevel = when (energyFor(healthPercent)) {
    RotEnergy.High -> RotEnergyLevel.High
    RotEnergy.Mid -> RotEnergyLevel.Medium
    RotEnergy.Low -> RotEnergyLevel.Low
}

@Composable
fun AnimatedRotMascot(energyLevel: RotEnergyLevel = RotEnergyLevel.High, modifier: Modifier = Modifier) {
    val energy = when (energyLevel) {
        RotEnergyLevel.High -> RotEnergy.High
        RotEnergyLevel.Medium -> RotEnergy.Mid
        RotEnergyLevel.Low -> RotEnergy.Low
    }
    HomeRot(energy, modifier, intro = false)
}

@Composable
fun InterventionRotMascot(expression: RotExpression, modifier: Modifier = Modifier) {
    val pose = when (expression) {
        RotExpression.Peaceful -> RotPose.Happy
        RotExpression.Neutral -> RotPose.Neutral
        RotExpression.Pleading -> RotPose.Pleading
        RotExpression.Annoyed -> RotPose.Annoyed
        RotExpression.Sick -> RotPose.Sick
        RotExpression.Breathing -> RotPose.Breathing
    }
    RotMascot(pose, modifier)
}

@Composable
private fun rememberRotClock(): State<Long> {
    val pinned = LocalRotTime.current
    val time = remember { mutableLongStateOf(pinned ?: 0L) }
    val still = LocalInspectionMode.current || pinned != null
    LaunchedEffect(still, pinned) {
        if (still) {
            time.longValue = pinned ?: 1_200L
            return@LaunchedEffect
        }
        val start = withFrameMillis { it } - time.longValue
        while (true) withFrameMillis { time.longValue = it - start }
    }
    return time
}

private fun homePose(ms: Long, energy: RotEnergy, tapAt: Long): RotPose {
    if (tapAt >= 0 && ms - tapAt in 0..900) {
        return if (energy == RotEnergy.Low) RotPose.Dizzy else RotPose.Cheer
    }
    val cycle = ((ms / 2800L) % 4L).toInt()
    return when (energy) {
        RotEnergy.High -> when (cycle) {
            0 -> RotPose.Happy
            1 -> RotPose.Morning
            2 -> RotPose.Cheer
            else -> RotPose.Happy
        }
        RotEnergy.Mid -> when (cycle) {
            0 -> RotPose.Morning
            1 -> RotPose.Happy
            2 -> RotPose.Watch
            else -> RotPose.Morning
        }
        RotEnergy.Low -> when (cycle) {
            0 -> RotPose.Dizzy
            1 -> RotPose.PhoneSad
            2 -> RotPose.Sick
            else -> RotPose.Dizzy
        }
    }
}

private fun homeRoam(ms: Long, energy: RotEnergy): Float {
    val speed = when (energy) {
        RotEnergy.High -> 0.00055
        RotEnergy.Mid -> 0.00038
        RotEnergy.Low -> 0.00022
    }
    val span = when (energy) {
        RotEnergy.High -> 0.22f
        RotEnergy.Mid -> 0.16f
        RotEnergy.Low -> 0.09f
    }
    return (sin(ms * speed) * span).toFloat()
}

private fun homeBob(ms: Long, energy: RotEnergy): Float {
    val amp = if (energy == RotEnergy.Low) 7f else 14f
    return (sin(ms / 380.0) * amp).toFloat()
}

private fun homeTilt(ms: Long, energy: RotEnergy, tapAt: Long): Float {
    if (tapAt >= 0 && ms - tapAt in 0..700) {
        return (sin((ms - tapAt) / 80.0) * 8.0).toFloat()
    }
    val amp = if (energy == RotEnergy.High) 4.5f else 2.5f
    return (sin(ms / 900.0) * amp).toFloat()
}

private data class PoseMotion(
    val dx: Float,
    val dy: Float,
    val tilt: Float,
    val scaleX: Float,
    val scaleY: Float,
)

private fun poseMotion(pose: RotPose, ms: Long, age: Long, breath: Float?): PoseMotion {
    val enter = (age / 280f).coerceIn(0f, 1f)
    val settle = 1f - enter
    val wave = sin(ms / 520.0).toFloat()
    val bob = sin(ms / 640.0).toFloat()
    return when (pose) {
        RotPose.Breathing, RotPose.Spa -> {
            val inhale = breath ?: ((sin(ms / 1400.0).toFloat() + 1f) / 2f)
            val scale = 0.94f + 0.10f * inhale
            PoseMotion(0f, -6f * inhale, 0f, scale, scale)
        }
        RotPose.Sleeping -> PoseMotion(0f, bob * 2.2f, wave * 1.2f, 1f, 1f + 0.02f * bob)
        RotPose.Sick, RotPose.Dizzy -> PoseMotion(wave * 3.5f, bob * 3f, wave * 3.5f, 1f, 1f)
        RotPose.Annoyed -> PoseMotion(wave * 2.2f, abs(bob) * -3f, wave * 2.4f, 1f, 1f)
        RotPose.Pleading -> PoseMotion(0f, bob * 3.5f, wave * 1.6f, 1f + 0.015f * bob, 1f)
        RotPose.Watch -> PoseMotion(wave * 1.5f, bob * 2.5f, wave * 2f, 1f, 1f)
        RotPose.Lounge, RotPose.Beach -> PoseMotion(wave * 2f, bob * 2f, wave * 1.4f, 1f, 1f)
        RotPose.Cheer, RotPose.Happy -> PoseMotion(wave * 2.5f, bob * 5f, wave * 3f, 1f + 0.02f * bob, 1f)
        RotPose.PhoneSad, RotPose.Grass, RotPose.Work, RotPose.Morning, RotPose.Neutral ->
            PoseMotion(wave * 1.8f, bob * 3.2f, wave * 1.8f, 1f, 1f)
    }.let { motion ->
        motion.copy(dy = motion.dy + settle * 10f, scaleX = motion.scaleX * (0.92f + 0.08f * enter), scaleY = motion.scaleY * (0.92f + 0.08f * enter))
    }
}
