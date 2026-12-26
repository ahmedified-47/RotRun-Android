package com.ahmed.rotrun.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ahmed.rotrun.data.RotRunRepository
import com.ahmed.rotrun.logic.InterventionCopy
import com.ahmed.rotrun.logic.ShieldKind
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun InterventionFlow(
    appName: String,
    startMode: String,
    repo: RotRunRepository,
    onDismiss: () -> Unit,
    onUnlock: (Int) -> Unit,
    packageName: String = "",
) {
    val state by repo.state.collectAsState()
    var mode by remember { mutableStateOf(startMode) }
    val name = InterventionCopy.displayName(appName)
    val friend = state.cameoName.takeIf { state.cameoToday() }
    val kind = repo.shieldKind()
    if (mode == "shield" || kind != ShieldKind.Blocked) {
        val left = state.focus?.targetMinutes?.let { target ->
            ((target * 60_000L - (System.currentTimeMillis() - state.focus!!.startedAt)) / 60_000L).toInt().coerceAtLeast(0) + 1
        }
        ShieldScreen(
            content = shieldContent(kind, packageName, name, state.focusRecovery, left),
            onAction = {
                when (kind) {
                    ShieldKind.Blocked -> {
                        repo.chargeAskBrain(System.currentTimeMillis())
                        mode = repo.pickStyle() ?: "standard"
                    }
                    else -> onDismiss()
                }
            },
            onSecondary = onDismiss,
        )
        return
    }
    val garden = gardenFor(state.theme)
    when (mode) {
        "breathing" -> BreathingFlow(garden, onDismiss, onUnlock)
        "mirror" -> MirrorFlow(garden, onDismiss, onUnlock)
        "call" -> BrainCallFlow(garden, onDismiss, onUnlock)
        "cameo" -> if (friend != null) CameoFlow(garden, friend, state.cameoKind, name, onDismiss, onUnlock) else CheckFlow(garden, onDismiss, onUnlock)
        "standard" -> StandardDialogueFlow(name, onDismiss, onUnlock)
        "quick" -> CheckFlow(garden, onDismiss, onUnlock)
        else -> CheckFlow(garden, onDismiss, onUnlock)
    }
}

private enum class Step { Ask, Limit, Ouch }

/** The three beats every style ends on: plead, set the limit, the painful yes. */
@Composable
private fun CheckFlow(
    garden: GardenPalette,
    onDismiss: () -> Unit,
    onUnlock: (Int) -> Unit,
    start: Step = Step.Ask,
    overlay: @Composable () -> Unit = {},
) {
    var step by remember { mutableStateOf(start) }
    var minutes by remember { mutableIntStateOf(10) }
    val unlock by rememberUpdatedState(onUnlock)
    if (step == Step.Ouch) {
        LaunchedEffect(Unit) {
            delay(2800)
            unlock(minutes)
        }
    }
    GardenStage(
        garden = garden,
        pose = when (step) {
            Step.Ask -> RotPose.Pleading
            Step.Limit -> RotPose.Annoyed
            Step.Ouch -> RotPose.Sick
        },
        line = when (step) {
            Step.Ask -> "Do you really need to use this right now?"
            Step.Limit -> "Alright. Set the limit: how long are we doing this?"
            Step.Ouch -> "Ouch! Alright, $minutes more minutes, but this is painful..."
        },
        overlay = overlay,
    ) {
        when (step) {
            Step.Ask -> {
                PillButton("Nah, you're right.", Color(0xFF2F86F6), Color(0xFF1B63CC), Color.White, onDismiss)
                TextAction("Yes I really do") { step = Step.Limit }
            }
            Step.Limit -> {
                listOf(10, 20, 30).forEach { value ->
                    PillButton("$value Mins", Color.White, Color(0xFFC4C4C8), Color(0xFF1C1C1E)) {
                        minutes = value
                        step = Step.Ouch
                    }
                }
                TextAction("Nah actually nevermind", onDismiss)
            }
            Step.Ouch -> Spacer(Modifier.height(1.dp))
        }
    }
}

/** Garden backdrop, Rot on its stone, typewriter bubble above and the actions pinned to the bottom. */
@Composable
private fun GardenStage(
    garden: GardenPalette,
    pose: RotPose,
    line: String,
    breath: (() -> Float)? = null,
    overlay: @Composable () -> Unit = {},
    actions: @Composable () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(garden.skyTop)) {
        val stoneY = 0.555f
        val rotSize = maxWidth * 0.46f
        Canvas(Modifier.fillMaxSize()) { drawGarden(garden, stoneY) }
        RotMascot(
            pose,
            breath = breath,
            modifier = Modifier.size(rotSize).offset(x = maxWidth * 0.45f - rotSize / 2, y = maxHeight * stoneY - rotSize * 0.88f),
        )
        SpeechBubble(
            line,
            tailTo = Offset(0.2f, 0.42f),
            modifier = Modifier.padding(top = maxHeight * 0.215f, start = 18.dp, end = 18.dp).fillMaxWidth(),
            stageHeight = maxHeight,
        )
        overlay()
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { actions() }
    }
}

@Composable
private fun rememberTyped(text: String): String {
    val still = LocalInspectionMode.current || LocalRotTime.current != null
    var shown by remember(text) { mutableIntStateOf(if (still) text.length else 0) }
    LaunchedEffect(text, still) {
        if (still) return@LaunchedEffect
        while (shown < text.length) {
            delay(if (text[shown] == ' ') 36L else 54L)
            shown += 1
        }
    }
    return text.take(shown)
}

private fun DrawScope.bubblePath(w: Float, h: Float): Path {
    val path = Path()
    val steps = 72
    val cx = w / 2f
    val cy = h / 2f
    for (i in 0..steps) {
        val t = i / steps.toFloat() * 2f * PI.toFloat()
        val c = cos(t)
        val s = sin(t)
        val ex = 2.6f
        val x = cx + (w / 2f) * Math.signum(c) * Math.pow(Math.abs(c).toDouble(), 2.0 / ex).toFloat()
        val y = cy + (h / 2f) * Math.signum(s) * Math.pow(Math.abs(s).toDouble(), 2.0 / ex).toFloat()
        val wobble = 1f + 0.018f * sin(t * 5f + 0.7f) + 0.012f * sin(t * 9f)
        val px = cx + (x - cx) * wobble
        val py = cy + (y - cy) * wobble
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    return path
}

@Composable
private fun SpeechBubble(text: String, tailTo: Offset, modifier: Modifier, stageHeight: Dp) {
    val typed = rememberTyped(text)
    Box(
        modifier.drawBehind {
            val tailStart = Offset(size.width * 0.13f, size.height * 0.88f)
            val tip = Offset(size.width * tailTo.x, stageHeight.toPx() * (tailTo.y - 0.215f))
            val tail = Path().apply {
                moveTo(tailStart.x - 14.dp.toPx(), tailStart.y)
                cubicTo(tailStart.x - 22.dp.toPx(), tip.y * 0.7f, tip.x - 30.dp.toPx(), tip.y, tip.x, tip.y)
                cubicTo(tip.x - 16.dp.toPx(), tip.y - 8.dp.toPx(), tailStart.x + 2.dp.toPx(), tip.y * 0.6f, tailStart.x + 10.dp.toPx(), tailStart.y)
                close()
            }
            drawPath(tail, Color.White)
            drawPath(bubblePath(size.width, size.height), Color.White)
        }.padding(horizontal = 26.dp, vertical = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.Transparent, fontSize = 24.sp, lineHeight = 31.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Text(typed, color = Color(0xFF1C1C1E), fontSize = 24.sp, lineHeight = 31.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun PillButton(label: String, face: Color, lip: Color, ink: Color, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(58.dp)) {
        Box(Modifier.fillMaxWidth().height(54.dp).offset(y = 4.dp).clip(CircleShape).background(lip))
        Box(
            Modifier.fillMaxWidth().height(54.dp).clip(CircleShape).background(face).clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, color = ink, fontWeight = FontWeight.Bold, fontSize = 19.sp)
        }
    }
}

@Composable
private fun TextAction(label: String, onClick: () -> Unit) {
    Text(
        label,
        style = TextStyle(
            fontFamily = Nunito,
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = 19.sp,
            shadow = Shadow(Color.Black.copy(alpha = 0.25f), Offset(0f, 2f), 4f),
        ),
        modifier = Modifier.clip(CircleShape).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun BreathingFlow(garden: GardenPalette, onDismiss: () -> Unit, onUnlock: (Int) -> Unit) {
    var done by remember { mutableStateOf(false) }
    if (done) {
        CheckFlow(garden, onDismiss, onUnlock)
        return
    }
    val beats = listOf("Breathe in…" to 4, "Hold…" to 2, "Breathe out…" to 4)
    var beat by remember { mutableIntStateOf(0) }
    var left by remember { mutableIntStateOf(beats[0].second) }
    val breath = remember { Animatable(0f) }
    val still = LocalInspectionMode.current || LocalRotTime.current != null
    LaunchedEffect(Unit) {
        if (still) return@LaunchedEffect
        beats.forEachIndexed { index, (_, seconds) ->
            beat = index
            val target = when (index) { 0 -> 1f; 1 -> 1f; else -> 0f }
            coroutineScope {
                launch { breath.animateTo(target, tween(seconds * 1000, easing = LinearEasing)) }
                for (s in seconds downTo 1) {
                    left = s
                    delay(1000)
                }
            }
        }
        done = true
    }
    GardenStage(garden, RotPose.Breathing, beats[beat].first, breath = { breath.value }) {
        Text("$left", color = Color.White, fontWeight = FontWeight.Black, fontSize = 44.sp)
        TextAction("Skip", onDismiss)
    }
}

@Composable
private fun CameoFlow(garden: GardenPalette, friend: String, kind: String, appName: String, onDismiss: () -> Unit, onUnlock: (Int) -> Unit) {
    var past by remember { mutableStateOf(false) }
    if (past) {
        CheckFlow(garden, onDismiss, onUnlock, start = Step.Limit)
        return
    }
    val line = "${InterventionCopy.roast(kind.ifBlank { "note" }, friend)} Opening $appName anyway?"
    Column(
        Modifier.fillMaxSize().background(garden.skyTop).statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(friend, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.padding(top = 18.dp))
        Text("left a note", color = Color.White.copy(alpha = 0.86f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(18.dp))
        Text(
            line,
            color = Color(0xFF1C1C1E),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White).padding(18.dp),
        )
        Spacer(Modifier.height(28.dp))
        RotMascot(RotPose.Cheer, Modifier.size(168.dp))
        Spacer(Modifier.weight(1f))
        PillButton("Walk away", Color(0xFF2F86F6), Color(0xFF1B63CC), Color.White, onDismiss)
        TextAction("Open it anyway") { past = true }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun StandardDialogueFlow(appName: String, onDismiss: () -> Unit, onUnlock: (Int) -> Unit) {
    val chrome = rot()
    var lines by remember { mutableStateOf(listOf<Pair<Boolean, String>>()) }
    var beat by remember { mutableStateOf("intro") }
    var minutes by remember { mutableIntStateOf(10) }
    LaunchedEffect(Unit) {
        delay(280)
        lines = lines + (true to "yo it's me. brain")
        delay(420)
        lines = lines + (true to "you really gotta open this?")
        beat = "yesno"
    }
    Column(Modifier.fillMaxSize().background(chrome.page).statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Your Brain", color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(appName, color = chrome.muted, fontSize = 13.sp)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            lines.forEach { (brain, text) ->
                Text(
                    text,
                    color = if (brain) chrome.ink else Color.White,
                    modifier = Modifier.padding(vertical = 4.dp).clip(RoundedCornerShape(18.dp))
                        .background(if (brain) chrome.card else Color(0xFF007AFF))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (beat) {
                "yesno" -> {
                    Text("yes i really do", color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clip(CircleShape).background(Color(0xFF007AFF)).clickable {
                        beat = "intro"
                        lines = lines + (false to "yes i really do")
                    }.padding(vertical = 12.dp))
                    Text("nah, you're right", color = chrome.ink, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clickable {
                        lines = lines + (false to "nah, you're right") + (true to "bet. go live.")
                        onDismiss()
                    }.padding(vertical = 8.dp))
                }
                "duration" -> listOf(10, 20, 30).forEach { value ->
                    Text("$value mins", color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clip(CircleShape).background(Color(0xFF007AFF)).clickable {
                        minutes = value
                        lines = lines + (false to "$value mins") + (true to "ok lol go for it")
                        beat = "confirm"
                    }.padding(vertical = 12.dp))
                }
                "confirm" -> {
                    Text("Open the app and rot", color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clip(CircleShape).background(Color(0xFF007AFF)).clickable { onUnlock(minutes) }.padding(vertical = 12.dp))
                    Text("Actually I don't need this", color = chrome.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clickable(onClick = onDismiss).padding(vertical = 8.dp))
                }
            }
        }
    }
    LaunchedEffect(lines.size) {
        if (beat == "intro" && lines.any { it.second == "yes i really do" } && lines.none { it.second == "so how long?" }) {
            delay(360)
            lines = lines + (true to "alright more rot it is")
            delay(360)
            lines = lines + (true to "so how long?")
            beat = "duration"
        }
    }
}

@Composable
private fun MirrorFlow(garden: GardenPalette, onDismiss: () -> Unit, onUnlock: (Int) -> Unit) {
    var accepted by remember { mutableStateOf(false) }
    if (!accepted) {
        IncomingCall(onDecline = onDismiss, onAccept = { accepted = true })
    } else {
        CheckFlow(garden, onDismiss, onUnlock, overlay = { MirrorTile() })
    }
}

/** Simpler Video Call entry: same black brain call, then the live garden without the camera tile. */
@Composable
private fun BrainCallFlow(garden: GardenPalette, onDismiss: () -> Unit, onUnlock: (Int) -> Unit) {
    var accepted by remember { mutableStateOf(false) }
    if (!accepted) {
        IncomingCall(onDecline = onDismiss, onAccept = { accepted = true })
    } else {
        CheckFlow(garden, onDismiss, onUnlock)
    }
}

/** Mirror Mode part one: the brain is calling and it has places to be. */
@Composable
fun IncomingCall(onDecline: () -> Unit, onAccept: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Your Brain", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 38.sp, modifier = Modifier.padding(top = 110.dp))
        Text("Video Call", color = Color(0xFF8E8E93), fontSize = 21.sp, modifier = Modifier.padding(top = 2.dp))
        Spacer(Modifier.weight(1f))
        RotMascot(RotPose.Watch, Modifier.size(220.dp))
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth().padding(horizontal = 56.dp, vertical = 48.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            CallButton("Decline", Color(0xFFEB4D4B), onDecline) {
                Canvas(Modifier.size(28.dp)) {
                    val s = 3.2.dp.toPx()
                    drawLine(Color.White, Offset(0f, 0f), Offset(size.width, size.height), s, StrokeCap.Round)
                    drawLine(Color.White, Offset(size.width, 0f), Offset(0f, size.height), s, StrokeCap.Round)
                }
            }
            CallButton("Accept", Color(0xFF65D06B), onAccept) {
                Canvas(Modifier.size(width = 38.dp, height = 24.dp)) {
                    val body = size.width * 0.66f
                    drawRoundRect(Color.White, size = androidx.compose.ui.geometry.Size(body, size.height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(5.dp.toPx()))
                    val lens = Path().apply {
                        moveTo(body + 2.dp.toPx(), size.height * 0.38f)
                        lineTo(size.width, size.height * 0.12f)
                        lineTo(size.width, size.height * 0.88f)
                        lineTo(body + 2.dp.toPx(), size.height * 0.62f)
                        close()
                    }
                    drawPath(lens, Color.White)
                }
            }
        }
    }
}

@Composable
private fun CallButton(label: String, color: Color, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(84.dp).clip(CircleShape).background(color).clickable(onClick = onClick), contentAlignment = Alignment.Center) { icon() }
        Text(label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
    }
}

/** Mirror Mode part two: your own face, small, in the corner of the call. */
@Composable
private fun MirrorTile() {
    val context = LocalContext.current
    val preview = LocalInspectionMode.current
    var granted by remember {
        mutableStateOf(!preview && context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    Box(Modifier.fillMaxSize().statusBarsPadding().padding(14.dp), contentAlignment = Alignment.TopEnd) {
        Box(
            Modifier.width(104.dp).height(146.dp).clip(RoundedCornerShape(18.dp)).background(Color.Black)
                .border(2.dp, Color.White, RoundedCornerShape(18.dp))
                .clickable(enabled = !granted) { ask.launch(Manifest.permission.CAMERA) },
            contentAlignment = Alignment.Center,
        ) {
            if (granted) {
                MirrorPreview(Modifier.fillMaxSize())
            } else {
                Text("Tap to\nsee you", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun MirrorPreview(modifier: Modifier) {
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val view = androidx.camera.view.PreviewView(ctx)
            val future = androidx.camera.lifecycle.ProcessCameraProvider.getInstance(ctx)
            future.addListener({
                val provider = future.get()
                val preview = androidx.camera.core.Preview.Builder().build()
                preview.surfaceProvider = view.surfaceProvider
                runCatching {
                    provider.unbindAll()
                    provider.bindToLifecycle(owner, androidx.camera.core.CameraSelector.DEFAULT_FRONT_CAMERA, preview)
                }
            }, androidx.core.content.ContextCompat.getMainExecutor(ctx))
            view
        },
    )
}
