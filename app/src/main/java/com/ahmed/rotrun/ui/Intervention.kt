package com.ahmed.rotrun.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
    var mode by remember { mutableStateOf(if (startMode == "style") repo.pickStyle() ?: "standard" else startMode) }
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
        "mirror", "call" -> MirrorFlow(garden, onDismiss, onUnlock)
        "cameo" -> CameoFlow(garden, friend, state.cameoKind, name, repo, onDismiss, onUnlock)
        "standard" -> StandardDialogueFlow(name, friend, onDismiss, onUnlock)
        "quick" -> CheckFlow(garden, onDismiss, onUnlock)
        else -> StandardDialogueFlow(name, friend, onDismiss, onUnlock)
    }
}

/** iMessage-style Standard Dialogue. Quick Check stays on the garden CheckFlow. */
@Composable
internal fun StandardDialogueFlow(appName: String, friend: String?, onDismiss: () -> Unit, onUnlock: (Int) -> Unit) {
    val blue = Color(0xFF007AFF)
    val red = Color(0xFFFF3B30)
    val sky = Color(0xFFB8E0FA)
    var lines by remember { mutableStateOf(listOf<Pair<Boolean, String>>()) }
    var beat by remember { mutableStateOf("intro") }
    var minutes by remember { mutableIntStateOf(10) }
    val stamp = remember {
        val format = java.text.SimpleDateFormat("h:mm a", java.util.Locale.US)
        "Today " + format.format(java.util.Date()).lowercase(java.util.Locale.US)
    }
    LaunchedEffect(Unit) {
        delay(380)
        lines = lines + (true to "yo it's me. brain")
        delay(520)
        if (!friend.isNullOrBlank()) {
            lines = lines + (true to "$friend left a note.")
            delay(420)
            lines = lines + (true to "Opening $appName anyway?")
        } else {
            lines = lines + (true to "you really gotta open this?")
        }
        delay(280)
        beat = "yesno"
    }
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).clickable(onClick = onDismiss), verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = blue, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                Text(appName, color = blue, fontSize = 17.sp, modifier = Modifier.padding(start = 3.dp))
            }
            Box(Modifier.size(78.dp).clip(CircleShape).background(sky), contentAlignment = Alignment.Center) {
                Image(
                    painter = androidx.compose.ui.res.painterResource(com.ahmed.rotrun.R.drawable.rot_bedtime_sleep),
                    contentDescription = "Rot",
                    modifier = Modifier.size(72.dp).offset(y = 4.dp),
                )
            }
            Row(
                Modifier.padding(top = 8.dp).clip(CircleShape).background(Color(0xFFF2F2F7)).border(1.dp, Color(0xFFD1D1D6), CircleShape).padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Your Brain", color = Color(0xFF1C1C1E), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("›", color = Color(0xFF8E8E93), fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp))
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(stamp, color = Color(0xFF8E8E93), fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp))
            lines.forEachIndexed { index, (brain, text) ->
                val grouped = index > 0 && lines[index - 1].first == brain
                Row(Modifier.fillMaxWidth().padding(top = if (grouped) 2.dp else 8.dp), horizontalArrangement = if (brain) Arrangement.Start else Arrangement.End) {
                    Text(
                        text,
                        color = if (brain) Color.White else Color(0xFF1C1C1E),
                        fontSize = 17.sp,
                        modifier = Modifier.clip(
                            RoundedCornerShape(
                                topStart = 18.dp,
                                topEnd = 18.dp,
                                bottomStart = if (brain && !grouped) 5.dp else 18.dp,
                                bottomEnd = if (!brain && !grouped) 5.dp else 18.dp,
                            ),
                        ).background(if (brain) blue else Color(0xFFE9E9EB)).padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
            }
            if (beat == "yesno" || beat == "duration") {
                Column(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Tap to reply ↓", color = Color(0xFF8E8E93), fontSize = 13.sp)
                    if (beat == "yesno") {
                        ReplyPill("nah, you're right", blue) {
                            beat = "closing"
                        }
                        ReplyPill("yes i really do", blue) { beat = "yes" }
                    } else {
                        listOf(10, 20, 30).forEach { value ->
                            ReplyPill("$value mins", blue) {
                                minutes = value
                                beat = "picked"
                            }
                        }
                        ReplyPill("actually nevermind", blue, onDismiss)
                    }
                }
            }
        }
        if (beat == "confirm") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    "Actually I don't need this",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clip(CircleShape).background(blue).clickable(onClick = onDismiss).padding(vertical = 16.dp),
                )
                Text(
                    "Open the app and rot",
                    color = red,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clickable { onUnlock(minutes) }.padding(vertical = 6.dp),
                )
            }
        }
    }
    LaunchedEffect(beat) {
        when (beat) {
            "closing" -> {
                lines = lines + (false to "nah, you're right")
                delay(400)
                lines = lines + (true to "bet. go live.")
                delay(850)
                onDismiss()
            }
            "yes" -> {
                lines = lines + (false to "yes i really do")
                delay(450)
                lines = lines + (true to "alright more rot it is 🥱")
                delay(480)
                lines = lines + (true to "so how long?")
                delay(250)
                beat = "duration"
            }
            "picked" -> {
                lines = lines + (false to "$minutes mins")
                delay(420)
                lines = lines + (true to "ok lol go for it")
                delay(280)
                beat = "confirm"
            }
        }
    }
}

@Composable
private fun ReplyPill(title: String, blue: Color, onClick: () -> Unit) {
    Text(
        title,
        color = blue,
        fontSize = 16.sp,
        modifier = Modifier.clip(CircleShape).border(1.5.dp, blue, CircleShape).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp),
    )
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
private fun CameoFlow(
    garden: GardenPalette,
    friend: String?,
    kind: String,
    appName: String,
    repo: RotRunRepository,
    onDismiss: () -> Unit,
    onUnlock: (Int) -> Unit,
) {
    var past by remember { mutableStateOf(false) }
    if (past) {
        CheckFlow(garden, onDismiss, onUnlock, start = Step.Limit)
        return
    }
    val context = LocalContext.current
    val surface = remember {
        com.ahmed.rotrun.data.FriendCameoDisk.launchSurface(context, repo.state.value.friendCameo)
    }
    val header = when (surface) {
        is com.ahmed.rotrun.logic.FriendCameoSurface.Friend -> surface.choice.name
        else -> friend ?: "Rot"
    }
    val line = when (surface) {
        is com.ahmed.rotrun.logic.FriendCameoSurface.Friend ->
            "${surface.choice.line}. Opening $appName anyway?"
        is com.ahmed.rotrun.logic.FriendCameoSurface.Fallback ->
            "${surface.text} Opening $appName anyway?"
        com.ahmed.rotrun.logic.FriendCameoSurface.Hidden ->
            if (friend != null) "${InterventionCopy.roast(kind.ifBlank { "note" }, friend)} Opening $appName anyway?"
            else "Opening $appName anyway?"
    }
    Column(Modifier.fillMaxSize().background(garden.skyTop).statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(header, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Text("left a note", color = Color.White.copy(alpha = 0.9f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(
                line,
                color = Color(0xFF1C1C1E),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White).padding(18.dp),
            )
        }
        Spacer(Modifier.height(36.dp))
        RotMascot(RotPose.Cheer, Modifier.size(156.dp).align(Alignment.CenterHorizontally), animated = false)
        Spacer(Modifier.weight(1f))
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PillButton("Walk away", Color(0xFF2F86F6), Color(0xFF1B63CC), Color.White, onDismiss)
            TextAction("Open it anyway") { past = true }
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
