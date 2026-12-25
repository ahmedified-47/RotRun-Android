package com.ahmed.rotrun.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Brain Health bands: 80–100 bright, 40–79 steady, under 40 tired. */
enum class RotEnergy { High, Mid, Low }

fun energyFor(health: Int?): RotEnergy = when {
    health == null -> RotEnergy.Mid
    health >= 80 -> RotEnergy.High
    health >= 40 -> RotEnergy.Mid
    else -> RotEnergy.Low
}

/** Streak-theme extras worn by the Home Rot. */
enum class RotAccessory { None, FlowerCrown, Lotus, ReadingGlasses, WizardHat }

fun accessoryFor(theme: String): RotAccessory = when (theme) {
    "Sunrise" -> RotAccessory.FlowerCrown
    "Zen" -> RotAccessory.Lotus
    "Twilight" -> RotAccessory.ReadingGlasses
    "Cosmic" -> RotAccessory.WizardHat
    else -> RotAccessory.None
}

/** Fixed poses for interventions, shields, presets and small badges. Each one keeps moving. */
enum class RotPose {
    Happy, Neutral, Pleading, Annoyed, Sick, Dizzy, Breathing, Sleeping,
    PhoneSad, Grass, Lounge, Beach, Watch, Spa, Cheer,
}

/** Tests and previews pin the clock so a frame is reproducible. */
internal val LocalRotTime = compositionLocalOf<Long?> { null }

/**
 * The Home Rot. Cycles phone check, wave, look-around and hop, with blinks and breathing
 * between them. Energy changes how bright, how fast and how slumped every move is.
 * Only set [interactive] where nothing underneath needs the tap.
 */
@Composable
fun HomeRot(
    energy: RotEnergy,
    modifier: Modifier = Modifier,
    accessory: RotAccessory = RotAccessory.None,
    intro: Boolean = true,
    interactive: Boolean = false,
    onLongPress: (() -> Unit)? = null,
) {
    val clock = rememberRotClock()
    var tapAt by remember { mutableLongStateOf(-1L) }
    val tap = if (interactive) {
        Modifier.pointerInput(onLongPress) {
            detectTapGestures(
                onTap = { tapAt = clock.value },
                onLongPress = onLongPress?.let { action -> { action() } },
            )
        }
    } else {
        Modifier
    }
    Canvas(modifier.then(tap).semantics { contentDescription = "Rot" }) {
        val ms = clock.value
        val age = if (tapAt >= 0) ms - tapAt else null
        drawRot(homeLook(ms, energy, accessory, age, intro))
    }
}

/** A posed Rot. [breath] (0 exhale … 1 inhale) lets the Breathing pose follow an outside timer. */
@Composable
fun RotMascot(pose: RotPose, modifier: Modifier = Modifier, breath: (() -> Float)? = null) {
    val clock = rememberRotClock()
    var changedAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(pose) { changedAt = clock.value }
    Canvas(modifier.semantics { contentDescription = "Rot" }) {
        val ms = clock.value
        drawRot(poseLook(pose, ms, ms - changedAt, breath?.invoke()))
    }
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

// ─── Look: every continuous parameter of one frame ────────────────────────────────────────────

internal enum class RotEyes { Open, Wide, Happy, Closed, Squeeze, Droopy, Spiral, Cucumber }
internal enum class RotMouth { Smile, Grin, Flat, Frown, Wavy, O, Smirk }

internal data class RotLook(
    val lift: Float = 0f,
    val squash: Float = 1f,
    val tilt: Float = 0f,
    val eyes: RotEyes = RotEyes.Open,
    val eyeOpen: Float = 1f,
    val lookX: Float = 0f,
    val lookY: Float = 0f,
    val brow: Float = 0f,
    val showBrows: Boolean = true,
    val mouth: RotMouth = RotMouth.Smile,
    val mouthSize: Float = 1f,
    val blush: Float = 0.55f,
    val sickCheeks: Boolean = false,
    val tired: Boolean = false,
    val skin: Color = RotInk.skin,
    val leftHand: Offset = LeftRest,
    val rightHand: Offset = RightRest,
    val leftFront: Boolean = false,
    val rightFront: Boolean = false,
    val leftBend: Float = 1.5f,
    val rightBend: Float = 1.5f,
    val rightFootLift: Float = 0f,
    val seated: Boolean = false,
    val showLegs: Boolean = true,
    val phone: Float = 0f,
    val phoneAt: Offset = Offset(50f, 70f),
    val phoneTilt: Float = 0f,
    val thermometer: Boolean = false,
    val watch: Boolean = false,
    val sunglasses: Boolean = false,
    val blanket: Boolean = false,
    val grass: Boolean = false,
    val towel: Boolean = false,
    val lounger: Boolean = false,
    val sweat: Float = -1f,
    val vein: Float = 0f,
    val zzz: Float = -1f,
    val sparkle: Float = 0f,
    val stars: Float = -1f,
    val sway: Float = 0f,
    val accessory: RotAccessory = RotAccessory.None,
    val shadow: Float = 1f,
)

internal object RotInk {
    val skin = Color(0xFFF7B396)
    val tiredSkin = Color(0xFFEBB4A2)
    val shade = Color(0xFFEE9C83)
    val sulci = Color(0xFFE48C79)
    val line = Color(0xFF1F1513)
    val brow = Color(0xFF9B7772)
    val blush = Color(0xFFF08B84)
    val mouthIn = Color(0xFF6A2A2E)
    val tongue = Color(0xFFF27D84)
    val sick = Color(0xFFA9D48A)
    val gold = Color(0xFFFFD45C)
}

private const val OW = 2.3f
private val LeftShoulder = Offset(20.5f, 61f)
private val RightShoulder = Offset(79.5f, 61f)
private val LeftHip = Offset(40f, 72f)
private val RightHip = Offset(60f, 72f)

internal fun armAt(left: Boolean, degFromDown: Float, length: Float = 15f): Offset {
    val shoulder = if (left) LeftShoulder else RightShoulder
    val r = degFromDown * PI.toFloat() / 180f
    val dir = if (left) -1f else 1f
    return Offset(shoulder.x + dir * length * sin(r), shoulder.y + length * cos(r))
}

internal val LeftRest = armAt(true, 24f)
internal val RightRest = armAt(false, 18f)

// ─── Motion ───────────────────────────────────────────────────────────────────────────────────

private fun seg(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)
private fun ease(x: Float): Float { val c = x.coerceIn(0f, 1f); return c * c * (3 - 2 * c) }
private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun mix(a: Offset, b: Offset, t: Float) = Offset(mix(a.x, b.x, t), mix(a.y, b.y, t))
private fun wave(ms: Long, period: Float): Float = sin(2f * PI.toFloat() * (ms % period.toLong()) / period)
private fun phase(ms: Long, period: Long): Float = (ms % period).toFloat() / period

private val blinkGaps = longArrayOf(3200, 4100, 2700, 3600)
private val blinkCycle = blinkGaps.sum()

private fun blink(ms: Long): Float {
    var t = ms % blinkCycle
    for (gap in blinkGaps) {
        if (t < gap) {
            val since = gap - t
            return if (since < 150) abs(since / 75f - 1f) else 1f
        }
        t -= gap
    }
    return 1f
}

private fun RotLook.blinked(ms: Long): RotLook =
    if (eyes == RotEyes.Open || eyes == RotEyes.Wide || eyes == RotEyes.Droopy) copy(eyeOpen = eyeOpen * blink(ms)) else this

internal fun baseLook(ms: Long, energy: RotEnergy, accessory: RotAccessory): RotLook {
    val period = when (energy) { RotEnergy.High -> 2600f; RotEnergy.Mid -> 3200f; RotEnergy.Low -> 4300f }
    val b = wave(ms, period)
    val look = when (energy) {
        RotEnergy.High -> RotLook(lift = -b * 0.8f, squash = 1f + b * 0.022f, brow = 0.15f, mouthSize = 1.1f, blush = 0.65f)
        RotEnergy.Mid -> RotLook(
            lift = -b * 0.5f, squash = 1f + b * 0.016f, mouthSize = 0.75f, blush = 0.4f,
            lookX = wave(ms, 7000f) * 0.35f,
        )
        RotEnergy.Low -> RotLook(
            lift = 3f - b * 0.3f, squash = 0.95f + b * 0.01f, tilt = wave(ms, 5200f) * 1.6f,
            eyes = RotEyes.Droopy, eyeOpen = 0.9f, brow = 0.6f, mouth = RotMouth.Frown, mouthSize = 0.8f,
            blush = 0f, tired = true, skin = RotInk.tiredSkin,
            leftHand = armAt(true, 10f), rightHand = armAt(false, 8f), shadow = 1.05f,
        )
    }
    return if (accessory == RotAccessory.Lotus) {
        look.copy(lift = look.lift - 4f - wave(ms, 3400f) * 1.6f, shadow = 0.75f, accessory = accessory)
    } else {
        look.copy(accessory = accessory)
    }
}

internal enum class HomeMove { Idle, PhoneCheck, Wave, LookAround, Hop }

private fun moveLength(move: HomeMove, energy: RotEnergy): Long = when (move) {
    HomeMove.PhoneCheck -> if (energy == RotEnergy.Low) 3600 else 2300
    HomeMove.Wave -> 1700
    HomeMove.LookAround -> if (energy == RotEnergy.Low) 3200 else 2600
    HomeMove.Hop -> if (energy == RotEnergy.Low) 2000 else 1150
    HomeMove.Idle -> 0
}

private val homeOrder = listOf(HomeMove.Wave, HomeMove.LookAround, HomeMove.Hop, HomeMove.PhoneCheck)

internal fun homeSchedule(ms: Long, energy: RotEnergy, intro: Boolean): Pair<HomeMove, Float> {
    var t = ms
    if (intro) {
        val first = moveLength(HomeMove.PhoneCheck, energy)
        if (t < first) return HomeMove.PhoneCheck to t.toFloat() / first
        t -= first
    }
    val gap = when (energy) { RotEnergy.High -> 2600L; RotEnergy.Mid -> 3800L; RotEnergy.Low -> 5200L }
    val cycle = homeOrder.sumOf { gap + moveLength(it, energy) }
    var r = t % cycle
    for (move in homeOrder) {
        if (r < gap) return HomeMove.Idle to 0f
        r -= gap
        val length = moveLength(move, energy)
        if (r < length) return move to r.toFloat() / length
        r -= length
    }
    return HomeMove.Idle to 0f
}

internal fun homeLook(ms: Long, energy: RotEnergy, accessory: RotAccessory, tapAge: Long?, intro: Boolean): RotLook {
    val base = baseLook(ms, energy, accessory)
    val (move, p) = homeSchedule(ms, energy, intro)
    var look = when (move) {
        HomeMove.PhoneCheck -> phoneCheck(base, p, energy)
        HomeMove.Wave -> waveMove(base, p, energy)
        HomeMove.LookAround -> lookAround(base, p, energy)
        HomeMove.Hop -> if (energy == RotEnergy.Low) yawn(base, p) else hop(base, p, energy)
        HomeMove.Idle -> base
    }
    if (tapAge != null && tapAge in 0 until TAP_MS) look = tapped(look, tapAge / TAP_MS.toFloat(), energy)
    return look.blinked(ms)
}

private const val TAP_MS = 900L

private fun phoneCheck(base: RotLook, p: Float, energy: RotEnergy): RotLook {
    val holdL = Offset(43.5f, 70f)
    val holdR = Offset(56.5f, 70f)
    if (energy == RotEnergy.Low) {
        val out = ease(seg(p, 0.82f, 1f))
        val sigh = sin(PI.toFloat() * seg(p, 0.62f, 0.85f))
        return base.copy(
            leftHand = mix(holdL, base.leftHand, out), rightHand = mix(holdR, base.rightHand, out),
            leftFront = out < 1f, rightFront = out < 1f, leftBend = 3f, rightBend = 3f,
            phone = 1f - out, phoneAt = Offset(50f, 70f + out * 6f), phoneTilt = sin(p * 18f) * 2f,
            eyes = RotEyes.Droopy, lookY = 1f, brow = 0.75f, mouth = RotMouth.Frown,
            squash = base.squash - 0.04f * sigh, lift = base.lift + 1.2f * sigh,
        )
    }
    val lower = ease(seg(p, 0.52f, 0.78f))
    val dip = sin(PI.toFloat() * seg(p, 0.52f, 0.74f))
    val restRight = Offset(87f, 77f)
    var look = base.copy(
        leftHand = mix(holdL, base.leftHand, lower), rightHand = mix(holdR, restRight, lower),
        leftFront = lower < 1f, rightFront = lower < 1f, leftBend = 3f, rightBend = 3f,
        phone = 1f - seg(p, 0.6f, 0.8f), phoneAt = mix(Offset(50f, 70f), Offset(88f, 78f), lower),
        phoneTilt = lower * 28f,
        squash = base.squash * (1f - 0.09f * dip), lift = base.lift + 1.6f * dip,
    )
    look = when {
        p < 0.4f -> look.copy(lookY = 1f, eyeOpen = 0.78f, mouth = RotMouth.Flat, brow = 0.1f)
        p < 0.52f -> look.copy(lookY = mix(1f, -0.4f, ease(seg(p, 0.4f, 0.47f))), mouth = RotMouth.O, mouthSize = 0.6f, brow = 0.45f)
        p < 0.82f -> look.copy(eyes = RotEyes.Happy, mouth = RotMouth.Grin, sparkle = sin(PI.toFloat() * seg(p, 0.52f, 0.82f)))
        else -> look
    }
    return look
}

private fun waveMove(base: RotLook, p: Float, energy: RotEnergy): RotLook {
    val up = ease(seg(p, 0f, 0.18f)) * (1f - ease(seg(p, 0.82f, 1f)))
    val amp = when (energy) { RotEnergy.High -> 22f; RotEnergy.Mid -> 17f; RotEnergy.Low -> 9f }
    val top = if (energy == RotEnergy.Low) 112f else 148f
    val angle = mix(18f, top + sin(p * PI.toFloat() * 7f) * amp, up)
    val look = base.copy(rightHand = armAt(false, angle, 16f), tilt = base.tilt + up * 3f, brow = base.brow + 0.1f * up)
    return when (energy) {
        RotEnergy.High -> look.copy(eyes = if (up > 0.3f) RotEyes.Happy else look.eyes, mouth = RotMouth.Grin)
        RotEnergy.Mid -> look.copy(mouth = RotMouth.Smile, mouthSize = 1f)
        RotEnergy.Low -> look.copy(mouth = RotMouth.Flat)
    }
}

private fun lookAround(base: RotLook, p: Float, energy: RotEnergy): RotLook {
    val x = when {
        p < 0.2f -> mix(0f, -1f, ease(p / 0.2f))
        p < 0.4f -> -1f
        p < 0.55f -> mix(-1f, 1f, ease(seg(p, 0.4f, 0.55f)))
        p < 0.75f -> 1f
        p < 0.9f -> mix(1f, 0f, ease(seg(p, 0.75f, 0.9f)))
        else -> 0f
    } * if (energy == RotEnergy.Low) 0.6f else 1f
    val curious = if (energy == RotEnergy.Mid) RotMouth.O else base.mouth
    return base.copy(
        lookX = x, lookY = -0.15f, brow = base.brow + 0.3f * abs(x),
        mouth = if (abs(x) > 0.5f) curious else base.mouth, mouthSize = if (abs(x) > 0.5f && curious == RotMouth.O) 0.5f else base.mouthSize,
        tilt = base.tilt - x * 2f,
    )
}

private fun hop(base: RotLook, p: Float, energy: RotEnergy): RotLook {
    val height = if (energy == RotEnergy.High) 11f else 7f
    val crouch = ease(seg(p, 0f, 0.2f))
    val jump = seg(p, 0.2f, 0.6f)
    val land = seg(p, 0.6f, 0.75f)
    val air = sin(PI.toFloat() * jump)
    val (lift, squash) = when {
        p < 0.2f -> 2f * crouch to 1f - 0.12f * crouch
        p < 0.6f -> -height * 4f * jump * (1f - jump) to 1f + 0.07f * air
        p < 0.75f -> 2f * sin(PI.toFloat() * land) to 1f - 0.12f * sin(PI.toFloat() * land)
        else -> 0f to 1f
    }
    val arms = 20f + 125f * air
    return base.copy(
        lift = base.lift + lift, squash = squash,
        leftHand = armAt(true, arms), rightHand = armAt(false, arms),
        eyes = if (p in 0.2f..0.75f) RotEyes.Happy else base.eyes, mouth = RotMouth.Grin,
        sparkle = sin(PI.toFloat() * seg(p, 0.3f, 0.95f)), shadow = base.shadow * (1f - 0.4f * air),
    )
}

private fun yawn(base: RotLook, p: Float): RotLook {
    val s = ease(seg(p, 0f, 0.35f)) * (1f - ease(seg(p, 0.7f, 1f)))
    val arms = mix(10f, 158f, s)
    return base.copy(
        leftHand = armAt(true, arms), rightHand = armAt(false, arms),
        mouth = RotMouth.O, mouthSize = mix(0.4f, 1.4f, s),
        eyes = if (s > 0.5f) RotEyes.Closed else RotEyes.Droopy,
        squash = 0.95f + 0.08f * s, lift = base.lift - 2f * s,
    )
}

private fun tapped(look: RotLook, a: Float, energy: RotEnergy): RotLook {
    if (energy == RotEnergy.Low) {
        val jolt = sin(PI.toFloat() * seg(a, 0f, 0.3f))
        return look.copy(
            eyes = if (a < 0.35f) RotEyes.Wide else RotEyes.Droopy, eyeOpen = 1f,
            mouth = RotMouth.O, mouthSize = 0.7f, lift = look.lift - 3f * jolt,
            tilt = look.tilt + sin(a * PI.toFloat() * 4f) * 3f * (1f - a), phone = 0f,
            leftFront = false, rightFront = false, leftHand = armAt(true, 10f), rightHand = armAt(false, 10f),
        )
    }
    val jump = seg(a, 0f, 0.5f)
    val height = if (energy == RotEnergy.High) 8f else 5f
    val land = seg(a, 0.5f, 0.7f)
    val envelope = 1f - ease(seg(a, 0.75f, 1f))
    return look.copy(
        lift = look.lift - height * sin(PI.toFloat() * jump) + 1.5f * sin(PI.toFloat() * land),
        squash = 1f + 0.08f * sin(PI.toFloat() * jump) - 0.1f * sin(PI.toFloat() * land),
        eyes = RotEyes.Happy, mouth = RotMouth.Grin, phone = 0f, leftFront = false, rightFront = false,
        leftHand = look.leftHand.takeIf { !look.leftFront } ?: LeftRest,
        rightHand = armAt(false, 18f + (130f + sin(a * PI.toFloat() * 6f) * 18f) * envelope),
        sparkle = envelope,
    )
}

internal fun poseLook(pose: RotPose, ms: Long, changeAge: Long, breath: Float?): RotLook {
    val pop = if (changeAge in 0 until 420) {
        val t = changeAge / 420f
        sin(PI.toFloat() * t) * (1f - t)
    } else {
        0f
    }
    val b = wave(ms, 3000f)
    val look = when (pose) {
        RotPose.Happy -> baseLook(ms, RotEnergy.High, RotAccessory.None)
        RotPose.Neutral -> baseLook(ms, RotEnergy.Mid, RotAccessory.None)
        RotPose.Cheer -> {
            val arms = 140f + wave(ms, 700f) * 14f
            baseLook(ms, RotEnergy.High, RotAccessory.None).copy(
                eyes = RotEyes.Happy, mouth = RotMouth.Grin, leftHand = armAt(true, arms), rightHand = armAt(false, arms),
                lift = -abs(wave(ms, 1400f)) * 4f, sparkle = 0.8f,
            )
        }
        RotPose.Pleading -> {
            val rub = wave(ms, 700f) * 0.8f
            RotLook(
                lift = -b * 0.5f, squash = 1f + b * 0.015f, tilt = wave(ms, 3000f) * 2f,
                eyes = RotEyes.Closed, brow = 0.55f, mouth = RotMouth.Smile, mouthSize = 0.75f, blush = 0.75f,
                leftHand = Offset(45.5f, 69f + rub), rightHand = Offset(54.5f, 69f - rub),
                leftFront = true, rightFront = true, leftBend = 4f, rightBend = 4f,
            )
        }
        RotPose.Annoyed -> RotLook(
            lift = -b * 0.4f, tilt = -2f + wave(ms, 2600f) * 0.8f,
            eyes = RotEyes.Squeeze, brow = -0.9f, mouth = RotMouth.Frown, mouthSize = 1.1f, blush = 0.3f,
            leftHand = Offset(21f, 70f), leftFront = true, leftBend = 9f,
            rightHand = Offset(80f, 70f), rightFront = true, rightBend = -8f,
            rightFootLift = max(0f, wave(ms, 440f)) * 2.5f,
            vein = 1f + 0.15f * wave(ms, 500f),
        )
        RotPose.Sick -> RotLook(
            lift = 7f - b * 0.3f, squash = 0.9f, tilt = 4f + wave(ms, 3600f) * 2.5f,
            eyes = RotEyes.Droopy, eyeOpen = 0.8f, brow = 0.9f, mouth = RotMouth.Wavy, mouthSize = 0.9f,
            blush = 0.35f, sickCheeks = true, tired = true, thermometer = true, seated = true,
            leftHand = Offset(18f, 80f), rightHand = Offset(83f, 81f),
            sweat = phase(ms, 2400), skin = RotInk.tiredSkin,
        )
        RotPose.Dizzy -> RotLook(
            lift = 3f, squash = 0.96f, tilt = wave(ms, 1800f) * 6f,
            eyes = RotEyes.Spiral, brow = 0.7f, mouth = RotMouth.Wavy, blush = 0.2f, sickCheeks = true, tired = true,
            leftHand = armAt(true, 40f + wave(ms, 1800f) * 10f), rightHand = armAt(false, 40f - wave(ms, 1800f) * 10f),
            stars = phase(ms, 2200), skin = RotInk.tiredSkin,
        )
        RotPose.Breathing -> {
            val inhale = breath ?: (wave(ms, 8000f) * 0.5f + 0.5f)
            RotLook(
                eyes = RotEyes.Closed, brow = 0.15f, mouth = RotMouth.Smile, mouthSize = 0.7f, blush = 0.55f,
                squash = 0.95f + 0.1f * inhale, lift = -2.5f * inhale,
                leftHand = armAt(true, 24f + 42f * inhale), rightHand = armAt(false, 24f + 42f * inhale),
                sparkle = 0.5f * inhale,
            )
        }
        RotPose.Sleeping -> {
            val snore = wave(ms, 4500f)
            RotLook(
                lift = 8f - snore * 0.7f, squash = 0.97f + snore * 0.015f, tilt = 6f,
                eyes = RotEyes.Closed, brow = 0.1f, mouth = RotMouth.O, mouthSize = 0.4f + 0.15f * snore, blush = 0.5f,
                blanket = true, seated = true, showLegs = false, zzz = phase(ms, 3000),
            )
        }
        RotPose.PhoneSad -> RotLook(
            lift = 3f, squash = 0.96f, tilt = wave(ms, 4000f) * 1.2f,
            eyes = RotEyes.Droopy, lookY = 1f, brow = 0.7f, mouth = RotMouth.Frown, tired = true, blush = 0f,
            leftHand = Offset(43.5f, 70f), rightHand = Offset(56.5f, 70f), leftFront = true, rightFront = true,
            leftBend = 3f, rightBend = 3f, phone = 1f, phoneTilt = wave(ms, 900f) * 3f, seated = true,
            skin = RotInk.tiredSkin,
        )
        RotPose.Grass -> {
            val sway = wave(ms, 2600f)
            RotLook(
                lift = 7f - b * 0.5f, tilt = sway * 2f, eyes = RotEyes.Happy, mouth = RotMouth.Grin, blush = 0.75f,
                leftHand = armAt(true, 58f + sway * 6f), rightHand = armAt(false, 58f - sway * 6f),
                seated = true, showLegs = false, grass = true, sway = sway, sparkle = 0.3f,
            )
        }
        RotPose.Lounge -> RotLook(
            lift = 5f + wave(ms, 3200f) * 0.5f, tilt = -6f, sunglasses = true, mouth = RotMouth.Smirk,
            brow = 0.3f, blush = 0.4f, leftHand = armAt(true, 165f), rightHand = armAt(false, 165f),
            seated = true, lounger = true,
        )
        RotPose.Beach -> RotLook(
            lift = 5f + wave(ms, 3600f) * 0.4f, tilt = -8f, sunglasses = true, mouth = RotMouth.Smirk,
            brow = 0.3f, blush = 0.4f, rightHand = armAt(false, 166f), leftHand = Offset(39f, 68f),
            leftFront = true, leftBend = 3f, seated = true, towel = true,
        )
        RotPose.Watch -> {
            val c = phase(ms, 3000)
            val raise = ease(seg(c, 0f, 0.1f)) * (1f - ease(seg(c, 0.84f, 0.94f)))
            val wrist = Offset(36f, 58f)
            val tap = max(0f, sin(seg(c, 0.2f, 0.8f) * PI.toFloat() * 6f)) * 1.6f
            RotLook(
                lift = -b * 0.4f, tilt = wave(ms, 3000f) * 1.2f,
                leftHand = mix(LeftRest, wrist, raise), leftFront = raise > 0.02f, leftBend = 7f,
                rightHand = mix(armAt(false, 10f), wrist + Offset(8f, -3.5f - tap), raise), rightFront = raise > 0.02f, rightBend = -4f,
                watch = true, lookX = -0.8f * raise, lookY = 0.7f * raise, brow = -0.5f,
                mouth = if (raise > 0.5f) RotMouth.Flat else RotMouth.Smirk, mouthSize = 0.8f, blush = 0.35f,
                rightFootLift = if (c > 0.86f) max(0f, sin((c - 0.86f) / 0.14f * PI.toFloat() * 2f)) * 3f else 0f,
            )
        }
        RotPose.Spa -> RotLook(
            lift = -b * 0.5f, squash = 1f + b * 0.015f, eyes = RotEyes.Cucumber, showBrows = false,
            mouth = RotMouth.Smile, mouthSize = 0.9f, blush = 0.7f,
        )
    }
    return look.copy(squash = look.squash + 0.09f * pop, lift = look.lift - 3f * pop).blinked(ms)
}

// ─── Drawing ──────────────────────────────────────────────────────────────────────────────────

internal fun DrawScope.drawRot(look: RotLook) {
    val unit = min(size.width, size.height) / 104f
    val dx = (size.width - 104f * unit) / 2f + 2f * unit
    val dy = (size.height - 104f * unit) / 2f + 2f * unit
    withTransform({
        translate(dx, dy)
        scale(unit, unit, Offset.Zero)
    }) {
        drawRotUnits(look)
    }
}

private fun DrawScope.drawRotUnits(look: RotLook) {
    val seatDrop = if (look.seated) 5f else 0f
    if (look.towel) drawTowel()
    if (look.lounger) drawLounger()
    if (look.accessory == RotAccessory.Lotus) drawLotus()
    if (!look.towel && !look.blanket) {
        val spread = look.shadow.coerceIn(0.3f, 1.3f)
        drawOval(
            Color.Black.copy(alpha = 0.13f),
            topLeft = Offset(50f - 26f * spread, 91f - 3.4f),
            size = Size(52f * spread, 6.8f),
        )
    }
    val pivot = Offset(50f, 92f)
    val sx = 1f + (1f - look.squash) * 0.8f
    withTransform({
        translate(0f, look.lift + seatDrop)
        rotate(look.tilt, pivot)
        scale(sx, look.squash, pivot)
    }) {
        if (look.accessory == RotAccessory.WizardHat) drawCape()
        if (!look.leftFront) arm(LeftShoulder, look.leftHand, look.leftBend, look.skin)
        if (!look.rightFront) arm(RightShoulder, look.rightHand, look.rightBend, look.skin)
        if (look.showLegs) legs(look)
        drawBody(look.skin)
        drawFace(look)
        if (look.blanket) drawBlanket()
        if (look.phone > 0.01f) drawPhone(look)
        if (look.leftFront) arm(LeftShoulder, look.leftHand, look.leftBend, look.skin)
        if (look.watch) drawWatch(look.leftHand)
        if (look.rightFront) arm(RightShoulder, look.rightHand, look.rightBend, look.skin)
        when (look.accessory) {
            RotAccessory.FlowerCrown -> drawFlowerCrown()
            RotAccessory.WizardHat -> drawWizardHat()
            else -> Unit
        }
        if (look.sweat >= 0f) drawSweat(look.sweat)
        if (look.vein > 0f) drawVein(look.vein)
        if (look.zzz >= 0f) drawZzz(look.zzz)
        if (look.stars >= 0f) drawOrbitStars(look.stars)
    }
    if (look.sparkle > 0.01f) drawSparkles(look.sparkle)
    if (look.grass) drawGrass(look.sway)
}

private fun DrawScope.arm(shoulder: Offset, hand: Offset, bend: Float, skin: Color) {
    val d = hand - shoulder
    val len = d.getDistance().coerceAtLeast(0.01f)
    val perp = Offset(-d.y / len, d.x / len)
    val side = if (shoulder.x < 50f) 1f else -1f
    val ctrl = (shoulder + hand) / 2f + perp * (bend * side)
    val path = Path().apply {
        moveTo(shoulder.x, shoulder.y)
        quadraticTo(ctrl.x, ctrl.y, hand.x, hand.y)
    }
    drawPath(path, RotInk.line, style = Stroke(4.4f + OW * 2, cap = StrokeCap.Round))
    drawCircle(RotInk.line, 3.1f + OW, hand)
    drawPath(path, skin, style = Stroke(4.4f, cap = StrokeCap.Round))
    drawCircle(skin, 3.1f, hand)
}

private fun DrawScope.legs(look: RotLook) {
    if (look.seated) {
        foot(Offset(41f, 77f), Offset(37f, 85f), -1f, 0f, look.skin)
        foot(Offset(59f, 77f), Offset(63f, 85f), 1f, 0f, look.skin)
    } else {
        foot(LeftHip, Offset(38f, 88f), -1f, 0f, look.skin)
        foot(RightHip, Offset(62f, 88f - look.rightFootLift), 1f, look.rightFootLift * 6f, look.skin)
    }
}

private fun DrawScope.foot(hip: Offset, ankle: Offset, toe: Float, raise: Float, skin: Color) {
    val center = Offset(ankle.x + toe * 2.6f, ankle.y + 0.8f)
    drawLine(RotInk.line, hip, ankle, 4.8f + OW * 2, StrokeCap.Round)
    rotate(-toe * raise, center) {
        drawOval(RotInk.line, Offset(center.x - 5.2f - OW, center.y - 3f - OW), Size(10.4f + OW * 2, 6f + OW * 2))
    }
    drawLine(skin, hip, ankle, 4.8f, StrokeCap.Round)
    rotate(-toe * raise, center) {
        drawOval(skin, Offset(center.x - 5.2f, center.y - 3f), Size(10.4f, 6f))
    }
}

private val bodyShape: Path by lazy {
    val cx = 50.0
    val cy = 44.0
    val rx = 37.0
    val ry = 31.0
    val n = 12
    val step = 2.0 * PI / n
    val start = -PI / 2
    fun pt(a: Double, k: Double) = Offset((cx + rx * k * cos(a)).toFloat(), (cy + ry * k * sin(a)).toFloat())
    Path().apply {
        val first = pt(start, 1.0)
        moveTo(first.x, first.y)
        for (i in 0 until n) {
            val a0 = start + i * step
            val am = a0 + step / 2
            val k = if (sin(am) > 0.5) 1.07 else 1.15
            val c = pt(am, k)
            val p1 = pt(a0 + step, 1.0)
            quadraticTo(c.x, c.y, p1.x, p1.y)
        }
        close()
    }
}

private val sulciPaths: List<Path> by lazy {
    listOf(
        floatArrayOf(25f, 31f, 28f, 24f, 37f, 24f),
        floatArrayOf(63f, 21f, 71f, 19f, 75f, 27f),
        floatArrayOf(79f, 40f, 82f, 47f, 77f, 52f),
        floatArrayOf(21f, 47f, 19f, 53f, 24f, 57f),
        floatArrayOf(58f, 31f, 64f, 30f, 66f, 35f),
    ).map { p -> Path().apply { moveTo(p[0], p[1]); quadraticTo(p[2], p[3], p[4], p[5]) } }
}

private val foldPath: Path by lazy {
    Path().apply {
        moveTo(50f, 13.4f)
        cubicTo(47.5f, 18f, 46f, 24f, 47f, 30f)
    }
}

private fun DrawScope.drawBody(skin: Color) {
    drawPath(bodyShape, skin)
    clipPath(bodyShape) {
        drawOval(RotInk.shade, Offset(4f, 57f), Size(92f, 34f))
        drawOval(Color.White.copy(alpha = 0.14f), Offset(20f, 17f), Size(30f, 13f))
        sulciPaths.forEach { drawPath(it, RotInk.sulci, style = Stroke(1.8f, cap = StrokeCap.Round)) }
    }
    drawPath(foldPath, RotInk.line, style = Stroke(2f, cap = StrokeCap.Round))
    drawPath(bodyShape, RotInk.line, style = Stroke(OW, join = StrokeJoin.Round))
}

private fun DrawScope.drawFace(look: RotLook) {
    val face = Offset(50f + look.lookX * 2.2f, 46.5f + look.lookY * 1.2f)
    val leftEye = face + Offset(-12.5f, 1.5f)
    val rightEye = face + Offset(12.5f, 1.5f)
    val cheek = if (look.sickCheeks) RotInk.sick.copy(alpha = 0.6f) else RotInk.blush.copy(alpha = look.blush * 0.65f)
    if (look.sickCheeks || look.blush > 0.01f) {
        drawOval(cheek, face + Offset(-23.5f, 7.5f), Size(8.5f, 4.4f))
        drawOval(cheek, face + Offset(15f, 7.5f), Size(8.5f, 4.4f))
    }
    if (look.phone > 0.01f && look.lookY > 0.5f) {
        drawCircle(Color(0xFF9FD8FF).copy(alpha = 0.16f * look.phone), 17f, face + Offset(0f, 8f))
    }
    eye(leftEye, look, right = false)
    eye(rightEye, look, right = true)
    if (look.tired && look.eyes != RotEyes.Spiral) {
        listOf(leftEye, rightEye).forEach { c ->
            val bag = Path().apply { moveTo(c.x - 2.8f, c.y + 5.6f); quadraticTo(c.x, c.y + 7.1f, c.x + 2.8f, c.y + 5.6f) }
            drawPath(bag, RotInk.sulci, style = Stroke(1.3f, cap = StrokeCap.Round))
        }
    }
    if (look.showBrows) {
        brow(face + Offset(-13f, -8f), look.brow, right = false, raise = if (look.sunglasses) -1.6f else 0f)
        brow(face + Offset(13f, -8f), look.brow, right = true, raise = if (look.sunglasses) -1.6f else 0f)
    }
    if (look.sunglasses) drawSunglasses(leftEye, rightEye)
    if (look.accessory == RotAccessory.ReadingGlasses) drawReadingGlasses(leftEye, rightEye)
    mouth(face + Offset(0f, 10.5f), look)
    if (look.thermometer) drawThermometer(face + Offset(0f, 10.5f))
}

private fun DrawScope.eye(c: Offset, look: RotLook, right: Boolean) {
    val line = RotInk.line
    when (look.eyes) {
        RotEyes.Open, RotEyes.Wide -> {
            val wide = look.eyes == RotEyes.Wide
            val rx = if (wide) 4.3f else 3.7f
            val ry = (if (wide) 5.3f else 4.6f) * look.eyeOpen.coerceIn(0f, 1.1f)
            val at = c + Offset(look.lookX * 1.1f, look.lookY * 1.2f)
            if (ry < 0.9f) {
                drawLine(line, at - Offset(rx, 0f), at + Offset(rx, 0f), 1.9f, StrokeCap.Round)
            } else {
                drawOval(line, Offset(at.x - rx, at.y - ry), Size(rx * 2, ry * 2))
                if (ry > 2f) {
                    drawCircle(Color.White, if (wide) 1.5f else 1.25f, at + Offset(1.2f, -ry * 0.45f))
                    if (wide) drawCircle(Color.White, 0.7f, at + Offset(-1.3f, ry * 0.4f))
                }
            }
        }
        RotEyes.Droopy -> {
            val rx = 3.7f
            val ry = 4.4f
            val at = c + Offset(look.lookX * 1f, look.lookY * 1f + 0.6f)
            if (look.eyeOpen < 0.35f) {
                drawLine(line, at - Offset(rx, 0f), at + Offset(rx, 0f), 1.9f, StrokeCap.Round)
                return
            }
            clipRect(at.x - rx - 1f, at.y - ry * 0.12f, at.x + rx + 1f, at.y + ry + 1f) {
                drawOval(line, Offset(at.x - rx, at.y - ry), Size(rx * 2, ry * 2))
                drawCircle(Color.White, 0.8f, at + Offset(1.1f, 1f))
            }
            val inner = if (right) at.x - rx - 0.6f else at.x + rx + 0.6f
            val outer = if (right) at.x + rx + 0.6f else at.x - rx - 0.6f
            drawLine(line, Offset(inner, at.y - ry * 0.25f), Offset(outer, at.y + ry * 0.05f), 1.9f, StrokeCap.Round)
        }
        RotEyes.Happy -> {
            val p = Path().apply { moveTo(c.x - 3.9f, c.y + 1.2f); quadraticTo(c.x, c.y - 4.8f, c.x + 3.9f, c.y + 1.2f) }
            drawPath(p, line, style = Stroke(2.1f, cap = StrokeCap.Round))
        }
        RotEyes.Closed -> {
            val p = Path().apply { moveTo(c.x - 3.9f, c.y); quadraticTo(c.x, c.y + 3.2f, c.x + 3.9f, c.y) }
            drawPath(p, line, style = Stroke(2f, cap = StrokeCap.Round))
        }
        RotEyes.Squeeze -> {
            val s = if (right) -1f else 1f
            val p = Path().apply {
                moveTo(c.x - 3f * s, c.y - 3f)
                lineTo(c.x + 3f * s, c.y)
                lineTo(c.x - 3f * s, c.y + 3f)
            }
            drawPath(p, line, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        RotEyes.Spiral -> {
            val p = Path()
            val turns = 2.2f
            val steps = 40
            for (i in 0..steps) {
                val t = i / steps.toFloat()
                val a = t * turns * 2f * PI.toFloat() + (if (right) PI.toFloat() else 0f)
                val r = 0.3f + t * 4.2f
                val x = c.x + r * cos(a)
                val y = c.y + r * sin(a)
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            drawPath(p, line, style = Stroke(1.4f, cap = StrokeCap.Round))
        }
        RotEyes.Cucumber -> {
            drawCircle(RotInk.line, 5.6f + 1.2f, c)
            drawCircle(Color(0xFF5DB85A), 5.6f, c)
            drawCircle(Color(0xFFCDEFA9), 4.4f, c)
            for (k in 0 until 6) {
                val a = k * PI.toFloat() / 3f
                drawOval(Color(0xFF8CCB6A), Offset(c.x + cos(a) * 2.2f - 0.6f, c.y + sin(a) * 2.2f - 0.9f), Size(1.2f, 1.8f))
            }
        }
    }
}

private fun DrawScope.brow(c: Offset, b: Float, right: Boolean, raise: Float) {
    val dir = if (right) -1f else 1f
    val inner = Offset(c.x + 3.4f * dir, c.y + raise - b * 2.3f)
    val outer = Offset(c.x - 3.4f * dir, c.y + raise + b * 0.6f)
    val mid = (inner + outer) / 2f + Offset(0f, -1.1f)
    val p = Path().apply { moveTo(outer.x, outer.y); quadraticTo(mid.x, mid.y, inner.x, inner.y) }
    drawPath(p, RotInk.brow, style = Stroke(1.8f, cap = StrokeCap.Round))
}

private fun DrawScope.mouth(m: Offset, look: RotLook) {
    val s = look.mouthSize
    val line = RotInk.line
    val stroke = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (look.mouth) {
        RotMouth.Smile -> {
            val p = Path().apply { moveTo(m.x - 4.6f * s, m.y - 1f); quadraticTo(m.x, m.y + 4.4f * s, m.x + 4.6f * s, m.y - 1f) }
            drawPath(p, line, style = stroke)
        }
        RotMouth.Grin -> {
            val p = Path().apply {
                moveTo(m.x - 5.4f * s, m.y - 1.4f)
                quadraticTo(m.x, m.y + 8f * s, m.x + 5.4f * s, m.y - 1.4f)
                close()
            }
            drawPath(p, RotInk.mouthIn)
            clipPath(p) { drawOval(RotInk.tongue, Offset(m.x - 3.6f * s, m.y + 1.6f * s), Size(7.2f * s, 5f * s)) }
            drawPath(p, line, style = stroke)
        }
        RotMouth.Flat -> drawLine(line, Offset(m.x - 3.4f * s, m.y + 0.6f), Offset(m.x + 3.4f * s, m.y + 0.6f), 2f, StrokeCap.Round)
        RotMouth.Frown -> {
            val p = Path().apply { moveTo(m.x - 4f * s, m.y + 2.6f); quadraticTo(m.x, m.y - 1.6f, m.x + 4f * s, m.y + 2.6f) }
            drawPath(p, line, style = stroke)
        }
        RotMouth.Wavy -> {
            val p = Path()
            val w = 9f * s
            for (i in 0..16) {
                val t = i / 16f
                val x = m.x - w / 2 + w * t
                val y = m.y + 1f + sin(t * 3f * PI.toFloat()) * 1.1f
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            drawPath(p, line, style = stroke)
        }
        RotMouth.O -> {
            val rx = 2.3f * s
            val ry = 2.9f * s
            drawOval(RotInk.mouthIn, Offset(m.x - rx, m.y + 1f - ry), Size(rx * 2, ry * 2))
            drawOval(line, Offset(m.x - rx, m.y + 1f - ry), Size(rx * 2, ry * 2), style = Stroke(1.8f))
        }
        RotMouth.Smirk -> {
            val p = Path().apply { moveTo(m.x - 3.6f * s, m.y + 0.4f); quadraticTo(m.x + 1f, m.y + 3.4f * s, m.x + 4.8f * s, m.y - 1.4f) }
            drawPath(p, line, style = stroke)
        }
    }
}

private fun DrawScope.drawThermometer(m: Offset) {
    val start = m + Offset(2.2f, 1.2f)
    val end = m + Offset(17f, -3.2f)
    drawLine(RotInk.line, start, end, 3.2f + 3f, StrokeCap.Round)
    drawLine(Color.White, start, end, 3.2f, StrokeCap.Round)
    drawLine(Color(0xFFE5484D), start, start + (end - start) * 0.6f, 1.3f, StrokeCap.Round)
    drawCircle(RotInk.line, 2.4f + 1.4f, start)
    drawCircle(Color(0xFFE5484D), 2.4f, start)
}

private fun DrawScope.drawSunglasses(l: Offset, r: Offset) {
    val w = 17f
    val h = 11f
    val lens = Color(0xFF141418)
    listOf(l to -1f, r to 1f).forEach { (c, side) ->
        val left = c.x - w / 2 + side * 1.2f
        val top = c.y - h / 2 - 0.6f
        val shape = Path().apply {
            moveTo(left, top)
            lineTo(left + w, top)
            cubicTo(left + w, top + h * 0.9f, left + w * 0.7f, top + h, left + w * 0.5f, top + h)
            cubicTo(left + w * 0.2f, top + h, left, top + h * 0.85f, left, top)
            close()
        }
        drawPath(shape, RotInk.line, style = Stroke(2.2f))
        drawPath(shape, lens)
        drawLine(Color.White.copy(alpha = 0.5f), Offset(left + 3f, top + h * 0.62f), Offset(left + 6.4f, top + h * 0.2f), 1.3f, StrokeCap.Round)
    }
    drawLine(lens, Offset(l.x + w / 2 - 1.2f, l.y - h / 2 + 0.6f), Offset(r.x - w / 2 + 1.2f, r.y - h / 2 + 0.6f), 2.6f)
    drawLine(lens, Offset(l.x - w / 2 - 1.2f, l.y - h / 2), Offset(13f, l.y - 4f), 2f, StrokeCap.Round)
    drawLine(lens, Offset(r.x + w / 2 + 1.2f, r.y - h / 2), Offset(87f, r.y - 4f), 2f, StrokeCap.Round)
}

private fun DrawScope.drawReadingGlasses(l: Offset, r: Offset) {
    val gold = Color(0xFFC69A3B)
    drawCircle(gold, 5.6f, l, style = Stroke(1.4f))
    drawCircle(gold, 5.6f, r, style = Stroke(1.4f))
    val bridge = Path().apply { moveTo(l.x + 5.6f, l.y - 0.6f); quadraticTo(50f, l.y - 3.2f, r.x - 5.6f, r.y - 0.6f) }
    drawPath(bridge, gold, style = Stroke(1.3f))
}

private fun DrawScope.drawPhone(look: RotLook) {
    val c = look.phoneAt
    rotate(look.phoneTilt, c) {
        val body = Color(0xFF2C2C36).copy(alpha = look.phone)
        val corner = androidx.compose.ui.geometry.CornerRadius(2.4f)
        drawRoundRect(RotInk.line.copy(alpha = look.phone), Offset(c.x - 5.5f - 1.2f, c.y - 8f - 1.2f), Size(11f + 2.4f, 16f + 2.4f), androidx.compose.ui.geometry.CornerRadius(3.2f))
        drawRoundRect(body, Offset(c.x - 5.5f, c.y - 8f), Size(11f, 16f), corner)
        drawRoundRect(Color(0xFF9FD8FF).copy(alpha = look.phone), Offset(c.x - 4f, c.y - 6.5f), Size(8f, 12.5f), androidx.compose.ui.geometry.CornerRadius(1.4f))
    }
}

private fun DrawScope.drawWatch(hand: Offset) {
    val toShoulder = LeftShoulder - hand
    val len = toShoulder.getDistance().coerceAtLeast(0.01f)
    val wrist = hand + toShoulder * (3.6f / len)
    val perp = Offset(-toShoulder.y / len, toShoulder.x / len)
    drawLine(Color(0xFF3A3A46), wrist - perp * 3.8f, wrist + perp * 3.8f, 2.6f, StrokeCap.Round)
    drawCircle(RotInk.line, 3.4f + 1.3f, wrist)
    drawCircle(Color.White, 3.4f, wrist)
    drawLine(RotInk.line, wrist, wrist + Offset(0f, -2.2f), 0.9f, StrokeCap.Round)
    drawLine(RotInk.line, wrist, wrist + Offset(1.6f, 0.4f), 0.9f, StrokeCap.Round)
}

private fun star(c: Offset, r: Float): Path = Path().apply {
    for (i in 0 until 8) {
        val a = i * PI.toFloat() / 4f - PI.toFloat() / 2f
        val rr = if (i % 2 == 0) r else r * 0.38f
        val x = c.x + rr * cos(a)
        val y = c.y + rr * sin(a)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

private fun DrawScope.drawSparkles(alpha: Float) {
    val a = alpha.coerceIn(0f, 1f)
    listOf(Offset(10f, 24f) to 3.6f, Offset(90f, 18f) to 3f, Offset(94f, 46f) to 2.4f, Offset(6f, 50f) to 2f).forEach { (c, r) ->
        drawPath(star(c, r * (0.7f + 0.3f * a)), RotInk.gold.copy(alpha = a))
    }
}

private fun DrawScope.drawOrbitStars(phase: Float) {
    for (k in 0 until 3) {
        val a = (phase + k / 3f) * 2f * PI.toFloat()
        val c = Offset(50f + cos(a) * 26f, 9f + sin(a) * 5f)
        val front = sin(a) > 0f
        val p = star(c, if (front) 3.6f else 2.6f)
        drawPath(p, RotInk.gold.copy(alpha = if (front) 1f else 0.6f))
        drawPath(p, RotInk.line.copy(alpha = if (front) 1f else 0.5f), style = Stroke(0.9f, join = StrokeJoin.Round))
    }
}

private fun DrawScope.drawSweat(phase: Float) {
    val y = 24f + phase * 9f
    val a = 1f - ease(seg(phase, 0.75f, 1f))
    val p = Path().apply {
        moveTo(81f, y - 4.2f)
        cubicTo(83.8f, y - 0.6f, 84f, y + 2.6f, 81f, y + 2.6f)
        cubicTo(78f, y + 2.6f, 78.2f, y - 0.6f, 81f, y - 4.2f)
        close()
    }
    drawPath(p, Color(0xFF8FD3FF).copy(alpha = a))
    drawPath(p, RotInk.line.copy(alpha = a), style = Stroke(1.1f))
}

private fun DrawScope.drawVein(scale: Float) {
    val c = Offset(74f, 22f)
    val red = Color(0xFFE5484D)
    for (k in 0 until 4) {
        rotate(45f + k * 90f, c) {
            val p = Path().apply {
                moveTo(c.x + 1.2f * scale, c.y - 3.4f * scale)
                quadraticTo(c.x + 1.4f * scale, c.y - 1.4f * scale, c.x + 3.4f * scale, c.y - 1.2f * scale)
            }
            drawPath(p, red, style = Stroke(1.5f, cap = StrokeCap.Round))
        }
    }
}

private fun DrawScope.drawZzz(phase: Float) {
    val ink = Color(0xFF4B47B8)
    for (k in 0 until 3) {
        val ph = (phase + k / 3f) % 1f
        val s = 3f + ph * 3f
        val x = 70f + ph * 18f
        val y = 30f - ph * 24f
        val a = sin(PI.toFloat() * ph)
        val p = Path().apply {
            moveTo(x, y); lineTo(x + s, y); lineTo(x, y + s); lineTo(x + s, y + s)
        }
        drawPath(p, ink.copy(alpha = a), style = Stroke(1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun DrawScope.drawBlanket() {
    val fill = Color(0xFF8C7BE8)
    val dark = Color(0xFF6A58D0)
    val p = Path().apply {
        moveTo(3f, 64f)
        cubicTo(28f, 55f, 70f, 66f, 97f, 58f)
        lineTo(100f, 96f)
        quadraticTo(50f, 99f, 0f, 96f)
        close()
    }
    drawPath(p, fill)
    clipPath(p) {
        drawLine(dark, Offset(30f, 66f), Offset(26f, 98f), 1.4f)
        drawLine(dark, Offset(70f, 64f), Offset(74f, 98f), 1.4f)
        val moon = Offset(22f, 78f)
        drawCircle(RotInk.gold, 4.6f, moon)
        drawCircle(fill, 4f, moon + Offset(2f, -1.4f))
        listOf(Offset(48f, 74f) to 2.4f, Offset(62f, 86f) to 2.8f, Offset(84f, 72f) to 2.2f, Offset(38f, 90f) to 2f, Offset(88f, 88f) to 2.4f).forEach { (c, r) ->
            drawPath(star(c, r), Color.White.copy(alpha = 0.9f))
        }
    }
    drawPath(p, RotInk.line, style = Stroke(OW, join = StrokeJoin.Round))
}

private fun DrawScope.drawGrass(sway: Float) {
    val greens = listOf(Color(0xFF5DBB5F), Color(0xFF3E9D4C), Color(0xFF6FCB6A))
    for (i in 0 until 27) {
        val x = -1f + i * 4f
        val h = 8f + ((i * 37) % 7)
        val tip = Offset(x + sway * 1.5f + 0.6f, 98f - h)
        val p = Path().apply { moveTo(x - 2.6f, 98f); lineTo(tip.x, tip.y); lineTo(x + 2.6f, 98f); close() }
        drawPath(p, greens[i % 3])
    }
    listOf(Offset(9f, 80f), Offset(23f, 87f), Offset(78f, 85f), Offset(92f, 78f)).forEachIndexed { k, at ->
        val c = at + Offset(sway * (1.2f + k * 0.2f), 0f)
        drawLine(Color(0xFF3E9D4C), c, Offset(at.x, 98f), 1.4f)
        val petal = if (k % 2 == 0) Color(0xFFFFC93C) else Color(0xFFFF9B3D)
        for (j in 0 until 5) {
            val a = j * 2f * PI.toFloat() / 5f
            drawCircle(petal, 2.5f, c + Offset(cos(a) * 2.5f, sin(a) * 2.5f))
        }
        drawCircle(Color(0xFF9A5B22), 1.6f, c)
    }
}

private fun DrawScope.drawTowel() {
    val p = Path().apply { moveTo(10f, 82f); lineTo(94f, 82f); lineTo(101f, 97f); lineTo(-1f, 97f); close() }
    drawPath(p, Color.White)
    clipPath(p) {
        var y = 82f
        var k = 0
        while (y < 97f) {
            if (k % 2 == 0) drawRect(Color(0xFF6CB8E6), Offset(-2f, y), Size(104f, 2.6f))
            y += 2.6f
            k++
        }
    }
    drawPath(p, RotInk.line, style = Stroke(1.6f, join = StrokeJoin.Round))
}

private fun DrawScope.drawLounger() {
    val frame = Color(0xFF6B5A4A)
    val back = Path().apply { moveTo(16f, 34f); lineTo(84f, 34f); lineTo(94f, 90f); lineTo(6f, 90f); close() }
    drawPath(back, Color(0xFF4A4A4A))
    clipPath(back) {
        var x = 4f
        var k = 0
        while (x < 96f) {
            drawRect(if (k % 2 == 0) Color(0xFF5C5C5C) else Color(0xFF3E3E3E), Offset(x, 30f), Size(8f, 62f))
            x += 8f
            k++
        }
    }
    drawPath(back, RotInk.line, style = Stroke(1.6f, join = StrokeJoin.Round))
    drawLine(frame, Offset(8f, 90f), Offset(4f, 97f), 2f, StrokeCap.Round)
    drawLine(frame, Offset(92f, 90f), Offset(96f, 97f), 2f, StrokeCap.Round)
}

private fun DrawScope.drawLotus() {
    drawOval(Color(0xFF7CC48A), Offset(18f, 88f), Size(64f, 9f))
    listOf(-62f, -32f, 32f, 62f, 0f).forEach { angle ->
        rotate(angle, Offset(50f, 95f)) {
            drawOval(RotInk.line, Offset(43.8f, 77.8f), Size(12.4f, 19.4f))
            drawOval(Color(0xFFF6A6C1), Offset(45f, 79f), Size(10f, 17f))
            drawLine(Color(0xFFE77FA3), Offset(50f, 82f), Offset(50f, 93f), 0.9f)
        }
    }
}

private fun DrawScope.drawFlowerCrown() {
    listOf(Offset(27f, 21f), Offset(38f, 14.5f), Offset(50f, 12.6f), Offset(62f, 14.5f), Offset(73f, 21f)).forEachIndexed { k, c ->
        drawOval(Color(0xFF6CC070), Offset(c.x - 4.5f, c.y + 0.4f), Size(4f, 2.2f))
        val petal = if (k % 2 == 0) Color(0xFFFF8FB1) else Color.White
        for (j in 0 until 5) {
            val a = j * 2f * PI.toFloat() / 5f
            drawCircle(petal, 1.9f, c + Offset(cos(a) * 1.9f, sin(a) * 1.9f))
        }
        drawCircle(RotInk.gold, 1.3f, c)
    }
}

private fun DrawScope.drawWizardHat() {
    val hat = Path().apply {
        moveTo(30f, 18f)
        quadraticTo(44f, 8f, 52f, -7f)
        quadraticTo(56f, -9f, 58f, -5f)
        quadraticTo(62f, 6f, 70f, 18f)
        close()
    }
    drawPath(hat, Color(0xFF5B3FB8))
    drawPath(star(Offset(50f, 8f), 3.2f), RotInk.gold)
    drawPath(star(Offset(60f, 13f), 2f), RotInk.gold)
    drawPath(hat, RotInk.line, style = Stroke(OW, join = StrokeJoin.Round))
    drawOval(Color(0xFF4A32A0), Offset(25f, 15f), Size(50f, 7f))
    drawOval(RotInk.line, Offset(25f, 15f), Size(50f, 7f), style = Stroke(OW))
}

private fun DrawScope.drawCape() {
    val cape = Path().apply { moveTo(14f, 50f); lineTo(86f, 50f); lineTo(95f, 90f); lineTo(5f, 90f); close() }
    drawPath(cape, Color(0xFF3B2A86))
    drawPath(star(Offset(12f, 80f), 2.4f), RotInk.gold)
    drawPath(star(Offset(90f, 74f), 2f), RotInk.gold)
    drawPath(cape, RotInk.line, style = Stroke(OW, join = StrokeJoin.Round))
}
