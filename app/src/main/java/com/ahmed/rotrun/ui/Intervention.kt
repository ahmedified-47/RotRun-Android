package com.ahmed.rotrun.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.content.pm.PackageManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.rotrun.R
import com.ahmed.rotrun.data.RotRunRepository
import com.ahmed.rotrun.data.FriendCameoDisk
import com.ahmed.rotrun.logic.BrainCallPolicy
import com.ahmed.rotrun.logic.BrainHealthLevel
import com.ahmed.rotrun.logic.CameoOffer
import com.ahmed.rotrun.logic.Scoring
import com.ahmed.rotrun.logic.FriendCameoPick
import com.ahmed.rotrun.logic.FriendCameoSurface
import com.ahmed.rotrun.logic.InterventionCopy
import com.ahmed.rotrun.logic.ShieldPalette
import com.ahmed.rotrun.watch.AskBrainLaunch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    val usage by repo.usage.collectAsState()
    var mode by remember { mutableStateOf(startMode) }
    var pendingOpenMinutes by remember { mutableStateOf<Int?>(null) }
    var heldCameo by remember { mutableStateOf<FriendCameoPick.Choice?>(null) }
    val name = InterventionCopy.displayName(appName)
    val friend = state.cameoName.takeIf { state.cameoToday() }
    val reduce = reduceMotion()
    var pendingLeave by remember { mutableStateOf(false) }
    var ransom by remember { mutableStateOf(false) }
    var coverMode by remember { mutableStateOf(startMode) }
    if (mode != "shield") coverMode = mode
    val shieldUnderneath = startMode == "shield" || mode == "shield"
    val retreat = {
        if (startMode == "shield") mode = "shield" else pendingLeave = true
    }
    LaunchedEffect(pendingLeave) {
        if (!pendingLeave) return@LaunchedEffect
        delay(if (reduce) 10 else 280)
        onDismiss()
    }
    val level = BrainHealthLevel.fromLabel(state.brainHealth)
    val health = Scoring.shownHealth(usage.authorized, usage.todaySeconds, state.focusMinutesToday(), level)
    val context = LocalContext.current
    val openFromStandard: (Int) -> Unit = { minutes ->
        val choice = (FriendCameoDisk.surface(context, state.friendCameo) as? FriendCameoSurface.Friend)?.choice
        if (choice != null && CameoOffer.interceptStandardContinue(health, hasFriend = true)) {
            heldCameo = choice
            pendingOpenMinutes = minutes
            repo.holdCameoBeforeOpen()
            mode = "cameo"
        } else {
            onUnlock(minutes)
        }
    }
    Box(Modifier.fillMaxSize().rotInsets()) {
        if (shieldUnderneath && !pendingLeave) {
            val shieldCopy = InterventionCopy.forPackage(packageName, name)
            Column(
                Modifier.fillMaxSize().background(Color(ShieldPalette.background(shieldCopy.id))),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Shield(name, packageName) {
                    if (packageName.isNotBlank()) repo.requestAskIntervention(packageName, name)
                    mode = repo.askIntervention.value?.mode ?: repo.askMode()
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = mode != "shield" && !pendingLeave,
            modifier = Modifier.fillMaxSize(),
            enter = coverEnter(reduce),
            exit = coverExit(reduce),
        ) {
            val shown = coverMode
            if (BrainCallPolicy.isCall(shown)) {
                BrainCall(
                    friend = friend,
                    onDecline = {
                        if (BrainCallPolicy.afterDecline() == "dismiss") pendingLeave = true
                    },
                    onUnlock = openFromStandard,
                )
            } else if (shown == "standard") {
                Standard(name, friend, state.cameoKind, onDismiss = retreat, onUnlock = openFromStandard)
            } else if (shown == "breathing") {
                Breathing(friend, state.cameoKind, retreat, openFromStandard)
            } else if (shown == "cameo") {
                val choice = heldCameo ?: (FriendCameoDisk.surface(context, state.friendCameo) as? FriendCameoSurface.Friend)?.choice
                if (choice == null) {
                    Standard(name, friend, state.cameoKind, onDismiss = retreat, onUnlock = onUnlock)
                } else {
                    val confirmBeforeOpen = pendingOpenMinutes != null || CameoOffer.lastResort(
                        health,
                        state.standardDialogue,
                        state.breathingExercise,
                        state.mirrorMode,
                        state.quickCheck,
                        hasFriend = true,
                    )
                    Box(Modifier.fillMaxSize().background(Color(0xFFF2F2F7))) {
                        CameoConfirm(name, choice, repo, retreat, onUnlock, pendingOpenMinutes, confirmBeforeOpen)
                    }
                }
            } else {
                Box(Modifier.fillMaxSize()) {
                    GameStage()
                    Column(
                        Modifier.fillMaxSize().padding(horizontal = 24.dp).padding(top = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Quick(name, friend, retreat, openFromStandard)
                    }
                }
            }
        }
        if (ransom) {
            RansomSheet(
                reduce = reduce,
                onCancel = { ransom = false },
                onPaid = {
                    ransom = false
                    repo.payRansom()
                    onUnlock(10)
                },
            )
        }
    }
}

private fun meadowBrush() = Brush.verticalGradient(listOf(Melt.CardTop, Melt.CardBottom))

@Composable
private fun MeadowButton(label: String, filled: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        label,
        color = if (filled) Color.White else Melt.Ink,
        fontFamily = Nunito,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 18.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clip(CircleShape).background(if (filled) Melt.Action else Color.White).clickable(enabled = enabled, onClick = onClick).padding(vertical = 18.dp),
    )
}

@Composable
private fun ColumnScope.Shield(appName: String, packageName: String, onAsk: () -> Unit) {
    var opening by remember { mutableStateOf(false) }
    val copy = InterventionCopy.forPackage(packageName, appName)
    val ink = Color.White.copy(alpha = 0.82f)
    val shape = RoundedCornerShape(18.dp)
    Spacer(Modifier.heightIn(min = 12.dp).weight(1f))
    RotPose(
        R.drawable.rot_brain_character,
        Modifier
            .padding(bottom = 28.dp)
            .size(176.dp)
            .shadow(16.dp, CircleShape, clip = false, ambientColor = Color.Black.copy(alpha = 0.4f), spotColor = Color.Black.copy(alpha = 0.4f)),
    )
    Text(
        copy.headline.replace(". ", ".\n"),
        color = Color.White,
        fontFamily = Nunito,
        fontSize = 32.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        lineHeight = 38.sp,
        modifier = Modifier.padding(horizontal = 28.dp),
    )
    Column(
        Modifier.padding(top = 16.dp).padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(copy.body, color = ink, fontFamily = Nunito, fontSize = 17.sp, fontWeight = FontWeight.Normal, textAlign = TextAlign.Center, lineHeight = 21.sp)
        if (copy.footer != null) {
            Text(copy.footer, color = ink, fontFamily = Nunito, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, lineHeight = 21.sp)
        }
    }
    Spacer(Modifier.heightIn(min = 28.dp).weight(1f))
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 16.dp)
            .height(56.dp)
            .clip(shape)
            .background(Color(ShieldPalette.accent(copy.id)))
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
            .clickable(enabled = !opening) {
                if (opening) return@clickable
                opening = true
                onAsk()
            },
        contentAlignment = Alignment.Center,
    ) {
        Text("Ask my brain", color = Color.White, fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 18.sp, textAlign = TextAlign.Center)
    }
}

private data class DialogueLine(val brain: Boolean, val text: String)

@Composable
private fun Standard(appName: String, friend: String?, kind: String, onDismiss: () -> Unit, onUnlock: (Int) -> Unit) {
    var beat by remember { mutableStateOf("intro") }
    var minutes by remember { mutableIntStateOf(10) }
    val lines = remember { mutableStateListOf<DialogueLine>() }
    val scope = rememberCoroutineScope()
    var turn by remember { mutableStateOf<Job?>(null) }
    val stamp = remember {
        val format = SimpleDateFormat("h:mm a", Locale.US)
        format.dateFormatSymbols = java.text.DateFormatSymbols(Locale.US).apply { amPmStrings = arrayOf("am", "pm") }
        format.format(Date())
    }
    val blue = Color(0xFF007AFF)
    val note = friend?.let { "$it left a note." }
    val question = if (friend != null) "Opening $appName anyway?" else "you really gotta open this?"
    val scroll = rememberScrollState()
    fun chooseNah() {
        if (beat == "closing") return
        turn?.cancel()
        beat = "closing"
        turn = scope.launch {
            lines.add(DialogueLine(false, "nah, you're right"))
            delay(400)
            lines.add(DialogueLine(true, "bet. go live."))
            delay(850)
            onDismiss()
        }
    }
    fun chooseYes() {
        if (beat == "closing") return
        turn?.cancel()
        beat = "intro"
        turn = scope.launch {
            lines.add(DialogueLine(false, "yes i really do"))
            delay(450)
            lines.add(DialogueLine(true, "alright more rot it is 🥱"))
            delay(480)
            lines.add(DialogueLine(true, "so how long?"))
            delay(250)
            beat = "duration"
        }
    }
    fun chooseDuration(value: Int) {
        if (beat == "closing") return
        minutes = value
        turn?.cancel()
        beat = "intro"
        turn = scope.launch {
            lines.add(DialogueLine(false, "$value mins"))
            delay(420)
            lines.add(DialogueLine(true, "ok lol go for it"))
            delay(280)
            beat = "confirm"
        }
    }
    LaunchedEffect(Unit) {
        delay(380)
        lines.add(DialogueLine(true, "yo it's me. brain"))
        delay(520)
        if (note != null) {
            lines.add(DialogueLine(true, note))
            delay(420)
            lines.add(DialogueLine(true, question))
        } else {
            lines.add(DialogueLine(true, question))
        }
        delay(280)
        if (beat == "intro") beat = "yesno"
    }
    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) {
            scroll.animateScrollTo(scroll.maxValue, androidx.compose.animation.core.tween(250, easing = androidx.compose.animation.core.EaseOut))
        }
    }
    Column(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = blue, fontFamily = FontFamily.Default, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onDismiss))
                Text(appName, color = blue, fontFamily = FontFamily.Default, fontSize = 17.sp, fontWeight = FontWeight.Normal, modifier = Modifier.padding(start = 3.dp).clickable(onClick = onDismiss))
            }
            Box(Modifier.padding(top = 8.dp).size(78.dp).clip(CircleShape).background(Color(0xFFB8E0FA)), contentAlignment = Alignment.Center) {
                RotPose(R.drawable.rot_sleep_cap, Modifier.size(72.dp).offset(y = 4.dp), animated = false)
            }
            Row(
                Modifier.padding(top = 8.dp).clip(CircleShape).border(1.dp, Color(0xFFC6C6C8), CircleShape).background(Color(0xFFF2F2F7)).padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Your Brain", fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Color(0xFF1C1C1E))
                Text("›", color = Color(0xFF8E8E93), fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp))
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Today $stamp", color = Color(0xFFC7C7CC), fontFamily = FontFamily.Default, fontSize = 12.sp, fontWeight = FontWeight.Normal, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp))
            lines.forEachIndexed { index, line ->
                val grouped = index > 0 && lines[index - 1].brain == line.brain
                androidx.compose.runtime.key(index, line.brain, line.text) {
                    ChatBubble(line.text, line.brain, blue, grouped)
                }
            }
            if (beat == "yesno" || beat == "duration") {
                SpringBeat {
                    Column(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Tap to reply ↓", color = Color(0xFFC7C7CC), fontFamily = FontFamily.Default, fontSize = 13.sp, fontWeight = FontWeight.Normal)
                        if (beat == "yesno") {
                            ReplyPill("nah, you're right", blue) { chooseNah() }
                            ReplyPill("yes i really do", blue) { chooseYes() }
                        } else {
                            listOf(10, 20, 30).forEach { value -> ReplyPill("$value mins", blue) { chooseDuration(value) } }
                            ReplyPill("actually nevermind", blue) { chooseNah() }
                        }
                    }
                }
            }
        }
        if (beat == "confirm") {
            SpringBeat {
                Column(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 22.dp)) {
                    Text(
                        "Actually I don't need this",
                        color = Color.White,
                        fontFamily = FontFamily.Default,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().clip(CircleShape).background(blue).clickable(onClick = onDismiss).padding(vertical = 16.dp),
                    )
                    Text(
                        "Open the app and rot",
                        color = Color(0xFFFF3B30),
                        fontFamily = FontFamily.Default,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 14.dp).clickable { onUnlock(minutes) }.padding(vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SpringBeat(content: @Composable () -> Unit) {
    val scale = remember { androidx.compose.animation.core.Animatable(0.86f) }
    val alpha = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        scale.animateTo(1f, swiftSpring(0.38f, 0f))
    }
    LaunchedEffect(Unit) {
        alpha.animateTo(1f, swiftSpring(0.38f, 0f))
    }
    Box(Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value; this.alpha = alpha.value }) { content() }
}

@Composable
private fun ChatBubble(text: String, brain: Boolean, blue: Color, grouped: Boolean) {
    val scale = remember { androidx.compose.animation.core.Animatable(0.86f) }
    val alpha = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(text) {
        val bounce = if (brain) 0.18f else 0.12f
        val duration = if (brain) 0.36f else 0.32f
        scale.animateTo(1f, swiftSpring(duration, bounce))
    }
    LaunchedEffect(text) {
        val bounce = if (brain) 0.18f else 0.12f
        val duration = if (brain) 0.36f else 0.32f
        alpha.animateTo(1f, swiftSpring(duration, bounce))
    }
    val tail = if (grouped) 18.dp else 5.dp
    val bubbleShape = ContinuousCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomEnd = if (brain) 18.dp else tail,
        bottomStart = if (brain) tail else 18.dp,
    )
    Row(Modifier.fillMaxWidth().padding(top = if (grouped) 2.dp else 8.dp).graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        this.alpha = alpha.value
        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (brain) 0f else 1f, 1f)
    }) {
        if (!brain) Spacer(Modifier.weight(1f).widthIn(min = 48.dp))
        Text(
            text,
            color = if (brain) Color.White else Melt.Ink,
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Normal,
            fontSize = 17.sp,
            modifier = Modifier.weight(1f, fill = false).clip(bubbleShape).background(if (brain) blue else Color(0xFFE5E5EA)).padding(horizontal = 14.dp, vertical = 9.dp),
        )
        if (brain) Spacer(Modifier.weight(1f).widthIn(min = 48.dp))
    }
}

@Composable
private fun ReplyPill(label: String, blue: Color, onClick: () -> Unit) {
    Text(
        label,
        color = blue,
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        modifier = Modifier.clip(CircleShape).border(1.5.dp, blue, CircleShape).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp),
    )
}

@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
private fun Quick(appName: String, friend: String?, onDismiss: () -> Unit, onUnlock: (Int) -> Unit) {
    var step by remember { mutableIntStateOf(1) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val fromBelow = with(density) { 12.dp.roundToPx() }
    val leave = with(density) { 8.dp.roundToPx() }
    Appear(0f) { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("QUICK CHECK", color = Color(0xFF1A522E), fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, letterSpacing = 1.1.sp, modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.92f)).padding(horizontal = 12.dp, vertical = 6.dp))
            Text(appName, color = Color(0xFF1A2938), fontFamily = Nunito, fontWeight = FontWeight.Black, fontSize = 28.sp, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(1, 2).forEach { pip ->
            val filled = pip <= step
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(if (filled) Color.White else Color.White.copy(alpha = 0.22f)).border(if (filled) 0.dp else 1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text("$pip", color = if (filled) Color(0xFF1A522E) else Color.White, fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            }
        }
        }
    } }
    Spacer(Modifier.height(20.dp))
    androidx.compose.animation.SharedTransitionLayout {
        val shared = this
        androidx.compose.animation.AnimatedContent(
            step,
            transitionSpec = {
                androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(550, easing = androidx.compose.animation.core.EaseInOut)) togetherWith
                    androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(550, easing = androidx.compose.animation.core.EaseInOut))
            },
            label = "quick-body",
        ) { current ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val bubbleMod = with(shared) {
                    Modifier.sharedElement(
                        rememberSharedContentState("quick-bubble"),
                        animatedVisibilityScope = this@AnimatedContent,
                        boundsTransform = { _, _ -> swiftSpring(0.45f, 0.12f) },
                    )
                }
                val mascotMod = with(shared) {
                    Modifier.sharedElement(
                        rememberSharedContentState("quick-mascot"),
                        animatedVisibilityScope = this@AnimatedContent,
                        boundsTransform = { _, _ -> swiftSpring(0.45f, 0.12f) },
                    )
                }
                val bubble = @Composable {
                    Bubble(if (current == 1) {
                        if (friend != null) "Would $friend believe this is important?" else "Hey. Do you really need this right now?"
                    } else {
                        "Okay, you can scroll some more, just remember it hurts me."
                    })
                }
                val mascot = @Composable {
                    val pose = if (current == 1) R.drawable.rot_checking_watch else R.drawable.rot_pleading
                    Box(mascotMod.height(216.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            Modifier
                                .size(width = 144.dp, height = 26.dp)
                                .offset(y = (-8).dp)
                                .clip(CircleShape)
                                .background(Color(0xFF083814).copy(alpha = 0.28f)),
                        )
                        RotPose(pose, Modifier.size(200.dp))
                    }
                }
                if (current == 1) {
                    Appear(0.06f) { Box(bubbleMod) { bubble() } }
                    Appear(0.10f) { mascot() }
                } else {
                    Box(bubbleMod) { bubble() }
                    mascot()
                }
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    androidx.compose.animation.AnimatedContent(
        step,
        transitionSpec = {
            val up = targetState > initialState
            val fade = swiftSpring<Float>(0.45f, 0.12f)
            val move = swiftSpring<androidx.compose.ui.unit.IntOffset>(0.45f, 0.12f)
            (androidx.compose.animation.slideInVertically(move) { fromBelow } + androidx.compose.animation.fadeIn(fade)) togetherWith
                (androidx.compose.animation.slideOutVertically(move) { if (up) -leave else leave } + androidx.compose.animation.fadeOut(fade))
        },
        label = "quick-controls",
    ) { current ->
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (current == 1) {
                QuickNah("Nah, you're right", onDismiss)
                Text("Yes, I really do", color = Color.White, fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp).clickable { step = 2 })
            } else {
                DurationTiles(onUnlock, game = true)
                Text(
                    "Nah, never mind",
                    color = Color(0xFF1A472E),
                    fontFamily = Nunito,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(top = 6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.92f)).clickable(onClick = onDismiss).padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun Breathing(
    @Suppress("UNUSED_PARAMETER") friend: String?,
    @Suppress("UNUSED_PARAMETER") kind: String,
    onDismiss: () -> Unit,
    onUnlock: (Int) -> Unit,
) {
    val context = LocalContext.current
    var phase by remember { mutableIntStateOf(0) }
    var left by remember { mutableIntStateOf(3) }
    val labels = listOf("Breathe in.", "Hold.", "Breathe out.")
    val lengths = listOf(3, 3, 3)
    val breath = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(phase) {
        if (phase > 2) return@LaunchedEffect
        val vibrator = vibrator(context)
        when (phase) {
            0 -> pulseHaptic(vibrator, (0.72f * 255).toInt(), 3000)
            1 -> runCatching { vibrator?.vibrate(VibrationEffect.createOneShot(40, 255)) }
            2 -> pulseHaptic(vibrator, (0.55f * 255).toInt(), 3000)
        }
    }
    LaunchedEffect(phase) {
        if (phase > 2) return@LaunchedEffect
        when (phase) {
            0 -> breath.animateTo(1.08f, androidx.compose.animation.core.tween(3000, easing = androidx.compose.animation.core.EaseInOut))
            2 -> breath.animateTo(1f, androidx.compose.animation.core.tween(3000, easing = androidx.compose.animation.core.EaseInOut))
        }
    }
    LaunchedEffect(phase) {
        if (phase > 2) return@LaunchedEffect
        var remaining = lengths[phase]
        while (remaining > 0) {
            left = remaining
            delay(1000)
            remaining -= 1
        }
        phase += 1
    }
    var ask by remember { mutableStateOf(true) }
    androidx.compose.animation.AnimatedContent(
        targetState = phase <= 2,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(450, easing = androidx.compose.animation.core.EaseInOut)) togetherWith
                androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(450, easing = androidx.compose.animation.core.EaseInOut))
        },
        label = "breath-swap",
    ) { breathing ->
        if (breathing) {
            BreathingCycle(left = left, scale = breath.value, title = labels[phase.coerceAtMost(2)])
        } else {
            BreathingGarden(asking = ask, onNah = onDismiss, onYes = { ask = false }, onUnlock = onUnlock, onNevermind = onDismiss)
        }
    }
}

private val BreathNavy = Color(0xFF1F2E47)
private val BreathSky = Color(0xFF9EDBFA)
private val BreathGrass = Color(0xFF6BC761)
private val BreathGrassDeep = Color(0xFF479E47)
private val BreathBlue = Color(0xFF387AF5)

@Composable
private fun BreathingCycle(left: Int, scale: Float, title: String) {
    val fade = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(left) {
        fade.snapTo(1f)
        delay(200)
        fade.animateTo(0.45f, androidx.compose.animation.core.tween(800, easing = androidx.compose.animation.core.EaseOut))
    }
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFFB9E6FF), Color(0xFF8CC7EB), Color(0xFF7EBFEE))))
            drawCircle(Color.White, radius = size.minDimension * 0.075f, center = Offset(size.width * 0.84f, size.height * 0.11f))
            fun cloud(cx: Float, cy: Float, radius: Float) {
                drawCircle(Color.White.copy(alpha = 0.95f), radius, Offset(cx, cy))
                drawCircle(Color.White.copy(alpha = 0.95f), radius * 0.72f, Offset(cx - radius, cy + radius * 0.2f))
                drawCircle(Color.White.copy(alpha = 0.95f), radius * 0.78f, Offset(cx + radius * 0.9f, cy + radius * 0.25f))
            }
            cloud(size.width * 0.18f, size.height * 0.14f, size.minDimension * 0.05f)
            cloud(size.width * 0.42f, size.height * 0.08f, size.minDimension * 0.038f)
            cloud(size.width * 0.58f, size.height * 0.18f, size.minDimension * 0.032f)
            drawOval(
                BreathGrass,
                topLeft = Offset(-size.width * 0.08f, size.height * 0.68f),
                size = Size(size.width * 0.62f, size.height * 0.22f),
            )
            val trunkW = 14.dp.toPx()
            val trunkH = size.height * 0.06f
            val treeX = size.width * 0.16f
            val treeY = size.height * 0.70f
            drawRect(Color(0xFF8A5A32), topLeft = Offset(treeX - trunkW / 2f, treeY), size = Size(trunkW, trunkH))
            drawCircle(BreathGrassDeep, radius = 34.dp.toPx(), center = Offset(treeX, treeY))
            drawCircle(Color(0xFF57B35A), radius = 22.dp.toPx(), center = Offset(treeX - 18.dp.toPx(), treeY + 10.dp.toPx()))
            drawRect(Color(0xFFF3D7A4), topLeft = Offset(0f, size.height * 0.80f), size = Size(size.width, size.height * 0.20f))
            drawOval(Color(0xFF9AA3AD), topLeft = Offset(size.width * 0.40f, size.height * 0.86f), size = Size(42.dp.toPx(), 20.dp.toPx()))
            drawOval(Color(0xFFB7BEC6), topLeft = Offset(size.width * 0.58f, size.height * 0.90f), size = Size(30.dp.toPx(), 16.dp.toPx()))
            drawOval(Color(0xFF7E8791), topLeft = Offset(size.width * 0.74f, size.height * 0.84f), size = Size(24.dp.toPx(), 14.dp.toPx()))
        }
        Column(
            Modifier.fillMaxSize().padding(top = 36.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "\u221220 XP · caught rotting",
                color = Color(0xFF3A3A3C),
                fontFamily = Nunito,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier.clip(CircleShape).background(Color(0xFFD1D1D6)).padding(horizontal = 14.dp, vertical = 8.dp),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "BREATHE",
                color = BreathNavy.copy(alpha = 0.7f),
                fontFamily = Nunito,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                letterSpacing = 4.sp,
            )
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.size(188.dp).border(4.dp, Color.White, CircleShape).background(Color.White.copy(alpha = 0.38f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                CartoonBrain(
                    BrainStyle.Meditating,
                    Modifier.size(144.dp).graphicsLayer { scaleX = scale; scaleY = scale },
                    animated = false,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(title, color = BreathNavy, fontFamily = Nunito, fontSize = 40.sp, fontWeight = FontWeight.Bold)
            val blurRadius = (10f * (1f - fade.value)).dp
            val hardware = LocalView.current.isHardwareAccelerated
            Text(
                "$left",
                color = BreathNavy,
                fontFamily = Nunito,
                fontSize = 64.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.graphicsLayer { alpha = fade.value }.then(
                    if (hardware) Modifier.blur(blurRadius) else Modifier,
                ),
            )
        }
    }
}

@Composable
private fun BreathingGarden(
    asking: Boolean,
    onNah: () -> Unit,
    onYes: () -> Unit,
    onUnlock: (Int) -> Unit,
    onNevermind: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) { zenGarden() }
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(48.dp))
            Text(
                if (asking) "Be honest. Do you actually want this right now?" else "How long do you need?",
                color = Color(0xFF262626),
                fontFamily = Nunito,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 28.dp).padding(bottom = 8.dp).shadow(8.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(Color.White).padding(horizontal = 22.dp, vertical = 16.dp),
            )
            CartoonBrain(BrainStyle.Meditating, Modifier.padding(top = 8.dp).size(168.dp))
            Spacer(Modifier.weight(1f))
            Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp).padding(bottom = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (asking) {
                    GardenCapsule("Nah, you're right.", BreathBlue, Color.White, onNah)
                    Spacer(Modifier.height(16.dp))
                    GardenCapsule("Yes I really do", Color.White, BreathNavy, onYes)
                } else {
                    listOf(10, 20, 30).forEach { minutes ->
                        Text(
                            "$minutes min",
                            color = Color.White,
                            fontFamily = Nunito,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(bottom = 12.dp).fillMaxWidth().clip(CircleShape).background(BreathBlue).clickable { onUnlock(minutes) }.padding(vertical = 14.dp),
                        )
                    }
                    Text(
                        "Nah actually nevermind",
                        color = Color.White,
                        fontFamily = Nunito,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(top = 4.dp).clickable(onClick = onNevermind),
                    )
                }
            }
        }
    }
}

@Composable
private fun GardenCapsule(label: String, fill: Color, ink: Color, onClick: () -> Unit) {
    Text(
        label,
        color = ink,
        fontFamily = Nunito,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clip(CircleShape).background(fill).clickable(onClick = onClick).padding(vertical = 16.dp),
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.zenGarden() {
    drawRect(BreathSky)
    val grassTop = size.height * 0.42f
    drawRect(BreathGrass, topLeft = Offset(0f, grassTop), size = Size(size.width, size.height - grassTop))
    gardenCloud(size.width * 0.18f, 72.dp.toPx(), 90.dp.toPx(), 36.dp.toPx(), 0.95f)
    gardenCloud(size.width * 0.78f, 96.dp.toPx(), 70.dp.toPx(), 28.dp.toPx(), 0.90f)
    gardenCloud(size.width * 0.52f, 58.dp.toPx(), 54.dp.toPx(), 22.dp.toPx(), 0.85f)
    val ring = BreathGrassDeep.copy(alpha = 0.35f)
    val ringCenter = Offset(size.width * 0.5f, size.height * 0.58f)
    listOf(70, 110, 150, 190).forEach { radius ->
        drawCircle(ring, radius = radius.dp.toPx(), center = ringCenter, style = Stroke(width = 3.dp.toPx()))
    }
    val treeX = size.width * 0.18f
    val horizon = size.height * 0.42f
    val unit = 1.dp.toPx()
    // iOS tree is a bottom-aligned stack 183.36pt tall, centered on the horizon, canopy offset up 50pt.
    val stackH = 183.36f * unit
    val stackTop = horizon - stackH / 2f
    val trunkH = 90f * unit
    drawRoundRect(
        Color(0xFF38241A),
        topLeft = Offset(treeX - 9f * unit, stackTop + stackH - trunkH),
        size = Size(18f * unit, trunkH),
        cornerRadius = CornerRadius(9f * unit),
    )
    gardenCanopy(treeX, stackTop, unit, 0f, 63.36f, 88f)
    gardenCanopy(treeX, stackTop, unit, 51.36f, 77.76f, 108f)
    gardenCanopy(treeX, stackTop, unit, 117.12f, 66.24f, 92f)
    gardenRock(size.width * 0.82f, size.height * 0.55f, 86.dp.toPx(), 54.dp.toPx())
    gardenRock(size.width * 0.72f, size.height * 0.62f, 52.dp.toPx(), 36.dp.toPx())
    gardenRock(size.width * 0.50f, size.height * 0.72f, 120.dp.toPx(), 28.dp.toPx())
    drawOval(Color(0xFF38943D), Offset(size.width * 0.38f - 18.dp.toPx(), size.height * 0.66f - 11.dp.toPx()), Size(36.dp.toPx(), 22.dp.toPx()))
    drawOval(Color(0xFF38943D), Offset(size.width * 0.58f - 18.dp.toPx(), size.height * 0.68f - 11.dp.toPx()), Size(36.dp.toPx(), 22.dp.toPx()))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.gardenCanopy(
    treeX: Float,
    stackTop: Float,
    unit: Float,
    top: Float,
    height: Float,
    width: Float,
) {
    val centerY = stackTop + top * unit + (height * unit) / 2f - 50f * unit
    gardenFoliage(treeX, centerY, width * unit)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.gardenCloud(cx: Float, cy: Float, width: Float, height: Float, alpha: Float) {
    val color = Color.White.copy(alpha = alpha)
    drawOval(color, Offset(cx - width / 2f, cy - height * 0.15f), Size(width * 0.55f, height * 0.7f))
    drawOval(color, Offset(cx - width * 0.22f, cy - height * 0.5f), Size(width * 0.5f, height * 0.85f))
    drawOval(color, Offset(cx, cy - height * 0.2f), Size(width * 0.48f, height * 0.65f))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.gardenFoliage(cx: Float, cy: Float, width: Float) {
    val height = width * 0.72f
    val topLeft = Offset(cx - width / 2f, cy - height / 2f)
    val oval = Size(width, height)
    drawOval(Color(0xFF47B852), topLeft, oval)
    drawOval(Color.Black.copy(alpha = 0.25f), topLeft, oval, style = Stroke(width = 1.5.dp.toPx()))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.gardenRock(cx: Float, cy: Float, width: Float, height: Float) {
    rotate(degrees = -8f, pivot = Offset(cx, cy)) {
        val topLeft = Offset(cx - width / 2f, cy - height / 2f)
        val rock = Size(width, height)
        val radius = CornerRadius(8.dp.toPx())
        drawRoundRect(Color(0xFF8C8C8C), topLeft, rock, radius)
        drawRoundRect(Color.Black.copy(alpha = 0.35f), topLeft, rock, radius, style = Stroke(width = 1.5.dp.toPx()))
    }
}

@Composable
private fun BrainCall(friend: String?, onDecline: () -> Unit, onUnlock: (Int) -> Unit) {
    val context = LocalContext.current
    val activity = context as? Activity
    var accepted by remember { mutableStateOf(false) }
    var incomingHandled by remember { mutableStateOf(false) }
    var granted by remember { mutableStateOf(context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
    }
    LaunchedEffect(activity != null) {
        if (granted) return@LaunchedEffect
        if (BrainCallPolicy.cameraPrompt(activity != null) == "request") {
            askCamera.launch(Manifest.permission.CAMERA)
        }
    }
    val openSettings = {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(android.net.Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
    var step by remember { mutableIntStateOf(1) }
    IncomingRing(active = !accepted)
    Box(Modifier.fillMaxSize()) {
        if (accepted) {
            Canvas(Modifier.fillMaxSize()) { mirrorMeadow() }
        } else if (granted) {
            MirrorPreview(Modifier.fillMaxSize())
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                    ),
                ),
            )
        } else {
            Box(Modifier.fillMaxSize().background(Color.Black))
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Appear(0f, Modifier.align(Alignment.Start).padding(top = 18.dp)) {
                Text(
                    "MIRROR MODE",
                    color = Color(0xFF1A522E),
                    fontFamily = Nunito,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp,
                    letterSpacing = 1.1.sp,
                    modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.92f)).padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            if (!accepted) {
                val ring = rememberPulse(1.08f, 1150, true)
                Spacer(Modifier.height(36.dp))
                Appear(0f) {
                    Box(Modifier.size(140.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(132.dp).graphicsLayer { scaleX = ring; scaleY = ring }.border(3.dp, Color.White.copy(alpha = 0.35f), CircleShape))
                        Box(Modifier.size(108.dp).border(4.dp, Color.White.copy(alpha = 0.7f), CircleShape))
                        CartoonBrain(BrainStyle.Meadow, Modifier.size(78.dp), animated = false)
                    }
                }
                Appear(0f) {
                    Text(friend ?: "Your Brain", color = Color.White, fontFamily = Nunito, fontSize = 34.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
                }
                Appear(0.08f) {
                    Text("Wants a mirror match", color = Color.White.copy(alpha = 0.86f), fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.padding(top = 6.dp))
                }
                Spacer(Modifier.weight(1f))
                Appear(0.16f, Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ChunkyButton("Decline", Color(0xFFF25247), Color(0xFF8C1F1F), Modifier.weight(1f), Icons.Filled.Close) {
                            if (!incomingHandled) {
                                incomingHandled = true
                                onDecline()
                            }
                        }
                        ChunkyButton("Accept", Color(0xFF38C766), Color(0xFF146628), Modifier.weight(1f), Icons.Filled.Videocam) {
                            if (incomingHandled || BrainCallPolicy.answerStartsVoice()) return@ChunkyButton
                            incomingHandled = true
                            accepted = true
                        }
                    }
                }
                if (!granted) {
                    Appear(0.22f) {
                        Text("Camera access is off — the match still works.", color = Color.White.copy(alpha = 0.85f), fontFamily = Nunito, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
                        Text("Open Settings", color = Color.White, fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp, bottom = 28.dp).clickable { openSettings() })
                    }
                } else {
                    Spacer(Modifier.height(48.dp))
                }
            } else {
                Spacer(Modifier.height(12.dp))
                Spacer(Modifier.weight(1f))
                Appear(0f) {
                    MirrorQuestion(if (step == 1) "You really wanna keep scrolling?" else "How long do you need?")
                }
                Appear(0.08f) {
                    CartoonBrain(if (step == 1) BrainStyle.Watch else BrainStyle.Pleading, Modifier.padding(top = 8.dp).size(180.dp), animated = false)
                }
                Spacer(Modifier.weight(1f))
                Appear(0.16f, Modifier.fillMaxWidth()) {
                    if (step == 1) {
                        ChunkyButton("Nah, you're right", Color(0xFF217AFF), Color(0xFF0F3D9E), Modifier.fillMaxWidth(), icon = null, shield = true, onClick = onDecline)
                        Text("Yes, I really do", color = Color.White, fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.padding(top = 12.dp).clickable { step = 2 })
                    } else {
                        DurationTiles(onUnlock, delays = listOf(0f, 0.05f, 0.10f), game = true)
                        Text("Actually, never mind", color = Color.White, fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp).clickable(onClick = onDecline))
                    }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
        if (accepted) {
            Appear(0.2f, Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 22.dp)) {
                Text("YOU", color = Color(0xFF1A522E), fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, modifier = Modifier.clip(CircleShape).background(Color.White).padding(horizontal = 8.dp, vertical = 3.dp))
                Box(
                    Modifier.padding(top = 6.dp).size(104.dp, 140.dp).clip(RoundedCornerShape(22.dp)).background(Color.White).padding(4.dp),
                ) {
                    if (granted) MirrorPreview(Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)))
                    else Box(Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)).background(Color.Black.copy(alpha = 0.85f)))
                }
            }
        }
    }
}

@Composable
private fun ChunkyButton(
    label: String,
    fill: Color,
    lip: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    shield: Boolean = false,
    onClick: () -> Unit,
) {
    Box(modifier.padding(bottom = 6.dp).clickable(onClick = onClick)) {
        Box(Modifier.matchParentSize().offset(y = 5.dp).clip(CircleShape).background(lip))
        Row(
            Modifier.fillMaxWidth().clip(CircleShape).background(Brush.verticalGradient(listOf(fill.copy(alpha = 0.92f), fill))).padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
            } else if (shield) {
                Image(painterResource(R.drawable.ic_shield_fill), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(label, color = Color.White, fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.mirrorMeadow() {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFF8FDBFA), Color(0xFF66C785), Color(0xFF338C57)),
        ),
    )
    val center = Offset(size.width / 2f, size.height / 2f)
    drawCircle(Color.White.copy(alpha = 0.45f), radius = 110.dp.toPx(), center = center + Offset(130.dp.toPx(), (-300).dp.toPx()))
    drawCircle(Color.White.copy(alpha = 0.18f), radius = 70.dp.toPx(), center = center + Offset((-150).dp.toPx(), (-180).dp.toPx()))
}

@Composable
private fun IncomingRing(active: Boolean) {
    val context = LocalContext.current
    DisposableEffect(active) {
        if (!active) return@DisposableEffect onDispose { }
        val tone = ringtone(context)
        val vibrator = vibrator(context)
        tone?.play()
        val pattern = VibrationEffect.createWaveform(longArrayOf(0, 700, 500), 0)
        runCatching { vibrator?.vibrate(pattern) }
        onDispose {
            runCatching { tone?.stop() }
            runCatching { vibrator?.cancel() }
        }
    }
}

private fun ringtone(context: Context): Ringtone? = runCatching {
    val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
    RingtoneManager.getRingtone(context, uri)
}.getOrNull()

private suspend fun pulseHaptic(vibrator: Vibrator?, amplitude: Int, totalMs: Int) {
    val ticks = totalMs / 500
    repeat(ticks) {
        runCatching { vibrator?.vibrate(VibrationEffect.createOneShot(80, amplitude.coerceIn(1, 255))) }
        delay(500)
    }
}

private fun vibrator(context: Context): Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
    context.getSystemService(VibratorManager::class.java)?.defaultVibrator
} else {
    @Suppress("DEPRECATION")
    context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
}

@Composable
private fun MirrorPreview(modifier: Modifier) {
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val view = androidx.camera.view.PreviewView(ctx).apply {
                implementationMode = androidx.camera.view.PreviewView.ImplementationMode.COMPATIBLE
                scaleType = androidx.camera.view.PreviewView.ScaleType.FILL_CENTER
            }
            val future = androidx.camera.lifecycle.ProcessCameraProvider.getInstance(ctx)
            future.addListener({
                val provider = future.get()
                val preview = androidx.camera.core.Preview.Builder().build()
                preview.surfaceProvider = view.surfaceProvider
                runCatching {
                    provider.unbindAll()
                    provider.bindToLifecycle(
                        owner,
                        androidx.camera.core.CameraSelector.DEFAULT_FRONT_CAMERA,
                        preview,
                    )
                }
            }, androidx.core.content.ContextCompat.getMainExecutor(ctx))
            view
        },
    )
}

@Composable
private fun CameoConfirm(
    appName: String,
    choice: FriendCameoPick.Choice,
    repo: RotRunRepository,
    onDismiss: () -> Unit,
    onUnlock: (Int) -> Unit,
    pendingMinutes: Int? = null,
    confirmBeforeOpen: Boolean = false,
) {
    var opened by remember { mutableStateOf(false) }
    val reduce = reduceMotion()
    val who = CameoOffer.firstName(choice.name)
    val ink = Color(0xFF1C1C1E)
    val muted = Color(0xFF8E8E93)
    AnimatedContent(
        targetState = opened,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = { cameoContinue(reduce) },
        label = "cameoStep",
    ) { showDuration ->
        if (!showDuration) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.heightIn(min = 36.dp).weight(1f))
                Appear(0f) { CameoAvatar(choice, who) }
                Appear(0.06f) {
                    Text("Note from $who", color = muted, fontFamily = Nunito, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.padding(top = 14.dp))
                }
                Appear(0.1f) {
                    Text(
                        CameoOffer.comparisonLine(choice.name, choice.xp, choice.yourXp),
                        color = ink,
                        fontFamily = Nunito,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
                Appear(0.14f) {
                    Text("Opening $appName anyway?", color = muted, fontFamily = Nunito, fontWeight = FontWeight.Medium, fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
                }
                Appear(0.16f) {
                    CartoonBrain(BrainStyle.Watch, Modifier.padding(top = 12.dp).size(168.dp), animated = false)
                }
                if (confirmBeforeOpen) {
                    Text(CameoOffer.confirmQuestion, color = ink, fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 22.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
                }
                Spacer(Modifier.heightIn(min = 20.dp).weight(1f))
                Appear(0.2f, Modifier.fillMaxWidth()) {
                    Text(
                        "Walk away",
                        color = Color.White,
                        fontFamily = Nunito,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().clip(CircleShape).background(BreathBlue).clickable {
                            if (confirmBeforeOpen) repo.recordWalkAwayBailout()
                            onDismiss()
                        }.padding(vertical = 16.dp),
                    )
                }
                Appear(0.26f) {
                    Text(
                        "Continue",
                        color = Color(0xFFFF3B30),
                        fontFamily = Nunito,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        modifier = Modifier.padding(top = 16.dp, bottom = 36.dp).clickable {
                            if (pendingMinutes != null) onUnlock(pendingMinutes) else opened = true
                        },
                    )
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.heightIn(min = 24.dp).weight(1f))
                CartoonBrain(BrainStyle.Pleading, Modifier.padding(bottom = 24.dp).size(160.dp), animated = false)
                Text("How long do you need?", color = ink, fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 22.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(20.dp))
                DurationTiles(onUnlock, delays = listOf(0f, 0.04f, 0.08f), game = true)
                Appear(0.16f) {
                    Text("Actually, never mind", color = muted, fontFamily = Nunito, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.padding(top = 12.dp).clickable(onClick = onDismiss))
                }
                Spacer(Modifier.heightIn(min = 24.dp).weight(1f))
            }
        }
    }
}

@Composable
private fun CameoAvatar(choice: FriendCameoPick.Choice, who: String) {
    val context = LocalContext.current
    val local = remember(choice.userId) {
        FriendCameoDisk.portraitBytes(context, choice.userId)?.let { bytes ->
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }
    }
    val url = FriendCameoPick.httpsAvatar(choice.avatarUrl)
    when {
        local != null -> Image(
            local.asImageBitmap(),
            contentDescription = who,
            modifier = Modifier.size(88.dp).clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
        url != null -> PlayerAvatar(
            who,
            url,
            88.dp,
            fill = Color(0xFFFF9F0A).copy(alpha = 0.22f),
            ink = Color(0xFFFF9F0A),
        )
        else -> {
            val initial = who.firstOrNull { it.isLetter() }?.uppercaseChar()?.toString() ?: "?"
            Box(Modifier.size(88.dp).clip(CircleShape).background(Color(0xFFFF9F0A).copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                Text(initial, color = Color(0xFFFF9F0A), fontFamily = Nunito, fontWeight = FontWeight.Black, fontSize = 36.sp)
            }
        }
    }
}

@Composable
private fun DurationTiles(onUnlock: (Int) -> Unit, delays: List<Float> = emptyList(), game: Boolean = false) {
    data class Tile(val minutes: Int, val label: String)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (game) 8.dp else 0.dp)) {
    listOf(Tile(10, "Quick peek"), Tile(20, "A chapter"), Tile(30, "Long scroll")).forEachIndexed { index, tile ->
        val body = @Composable {
            if (game) QuickMinuteTile(tile.minutes, tile.label) { onUnlock(tile.minutes) }
            else Column(
                Modifier.padding(vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).clickable { onUnlock(tile.minutes) }.padding(12.dp),
            ) {
                Text("${tile.minutes}", fontWeight = FontWeight.Black, fontSize = 22.sp)
                Text("minutes · ${tile.label}", color = Melt.Muted)
            }
        }
        val delaySec = delays.getOrNull(index)
        if (delaySec == null) body() else Appear(delaySec) { body() }
    }
    }
}

@Composable
private fun QuickMinuteTile(minutes: Int, caption: String, onClick: () -> Unit) {
    val ink = Color(0xFF1A472E)
    val press = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxWidth().padding(bottom = 4.dp).chunkyPress(press)) {
        Box(Modifier.matchParentSize().offset(y = 4.dp).clip(ContinuousCornerShape(18.dp)).background(Color(0xFF739E7A)))
        Row(
            Modifier.fillMaxWidth().clip(ContinuousCornerShape(18.dp)).background(Color(0xFFF2FCF5)).clickable(interactionSource = press, indication = null, onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("$minutes", color = ink, fontFamily = Nunito, fontWeight = FontWeight.Black, fontSize = 28.sp, modifier = Modifier.widthIn(min = 44.dp))
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text("minutes", color = ink, fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                Text(caption, color = ink.copy(alpha = 0.55f), fontFamily = Nunito, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Image(painterResource(R.drawable.ic_hourglass), contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun QuickNah(label: String, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxWidth().padding(bottom = 6.dp).chunkyPress(press)) {
        Box(Modifier.matchParentSize().offset(y = 5.dp).clip(CircleShape).background(Color(0xFF0F3D9E)))
        Row(
            Modifier.fillMaxWidth().clip(CircleShape).background(Brush.verticalGradient(listOf(Color(0xFF217AFF).copy(alpha = 0.92f), Color(0xFF217AFF)))).clickable(interactionSource = press, indication = null, onClick = onClick).padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(painterResource(R.drawable.ic_shield_fill), contentDescription = null, modifier = Modifier.size(16.dp))
            Text(label, color = Color.White, fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun GameStage() {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFFBAD6FA), Color(0xFF8CD1F5), Color(0xFFA8DB94))))
        val sun = Offset(size.width * 0.78f, size.height * 0.16f)
        drawCircle(Color(0xFFFFED8C), radius = 36.dp.toPx(), center = sun)
        gameCloud(Offset(size.width * 0.22f, size.height * 0.12f), 1f)
        gameCloud(Offset(size.width * 0.55f, size.height * 0.08f), 0.62f)
        val far = Path().apply {
            moveTo(0f, size.height * 0.58f)
            quadraticTo(size.width * 0.45f, size.height * 0.44f, size.width, size.height * 0.52f)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(far, Color(0xFF7DC76B))
        val near = Path().apply {
            moveTo(0f, size.height * 0.74f)
            quadraticTo(size.width * 0.42f, size.height * 0.64f, size.width, size.height * 0.70f)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(near, Color(0xFF5CAD52))
        gameTree(Offset(size.width * 0.16f, size.height * 0.56f))
        drawOval(Color(0xFFC7C7C7), Offset(size.width * 0.82f - 22.dp.toPx(), size.height * 0.68f - 12.dp.toPx()), Size(44.dp.toPx(), 24.dp.toPx()))
        drawOval(Color(0xFFC7C7C7), Offset(size.width * 0.70f - 15.4.dp.toPx(), size.height * 0.76f - 8.4.dp.toPx()), Size(30.8.dp.toPx(), 16.8.dp.toPx()))
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.gameCloud(center: Offset, scale: Float) {
    val color = Color.White.copy(alpha = 0.92f)
    drawOval(color, Offset(center.x - 46.dp.toPx() * scale, center.y - 10.dp.toPx() * scale), Size(54.dp.toPx() * scale, 28.dp.toPx() * scale))
    drawOval(color, Offset(center.x - 16.dp.toPx() * scale, center.y - 22.dp.toPx() * scale), Size(48.dp.toPx() * scale, 34.dp.toPx() * scale))
    drawOval(color, Offset(center.x + 16.dp.toPx() * scale, center.y - 8.dp.toPx() * scale), Size(42.dp.toPx() * scale, 24.dp.toPx() * scale))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.gameTree(at: Offset) {
    drawRoundRect(Color(0xFF5C381F), Offset(at.x - 7.dp.toPx(), at.y), Size(14.dp.toPx(), 70.dp.toPx()), CornerRadius(4.dp.toPx()))
    drawOval(Color(0xFF3D9E4D), Offset(at.x - 34.dp.toPx(), at.y - 28.dp.toPx()), Size(68.dp.toPx(), 42.dp.toPx()))
    drawOval(Color(0xFF3D9E4D), Offset(at.x - 24.dp.toPx(), at.y - 52.dp.toPx()), Size(52.dp.toPx(), 40.dp.toPx()))
    drawOval(Color(0xFF3D9E4D), Offset(at.x - 14.dp.toPx(), at.y - 70.dp.toPx()), Size(34.dp.toPx(), 30.dp.toPx()))
}

@Composable
private fun MirrorQuestion(question: String) {
    Box(Modifier.padding(vertical = 8.dp).fillMaxWidth()) {
        Box(Modifier.matchParentSize().offset(y = 5.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF295C38)))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White).padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("🧠", fontFamily = FontFamily.Default, fontSize = 28.sp, textAlign = TextAlign.Center)
            Text(
                question,
                color = Color(0xFF1F3329),
                fontWeight = FontWeight.Black,
                fontSize = 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun Bubble(text: String) {
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().padding(bottom = 5.dp)) {
            Box(Modifier.matchParentSize().offset(y = 5.dp).clip(ContinuousCornerShape(22.dp)).background(Color(0xFF295C38)))
            Text(
                text,
                color = Color(0xFF1F3329),
                fontFamily = Nunito,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clip(ContinuousCornerShape(22.dp)).background(Color.White).border(1.dp, Color.White.copy(alpha = 0.9f), ContinuousCornerShape(22.dp)).padding(horizontal = 18.dp, vertical = 16.dp),
            )
        }
        Canvas(Modifier.size(22.dp, 12.dp).offset(y = (-6).dp)) {
            val tail = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width / 2f, size.height)
                close()
            }
            drawPath(tail, Color.White)
        }
    }
}

@Composable
private fun RansomSheet(reduce: Boolean, onCancel: () -> Unit, onPaid: () -> Unit) {
    val context = LocalContext.current
    var holding by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var done by remember { mutableStateOf(false) }
    val scale by androidx.compose.animation.core.animateFloatAsState(
        if (holding && !reduce) 1.08f else 1f,
        androidx.compose.animation.core.tween(400, easing = androidx.compose.animation.core.EaseInOut),
        label = "robe",
    )
    LaunchedEffect(holding) {
        if (!holding || done) {
            if (!done) progress = 0f
            return@LaunchedEffect
        }
        while (progress < 1f) {
            delay(50)
            progress = (progress + 50f / 8000f).coerceAtMost(1f)
        }
        if (!done) {
            done = true
            runCatching { vibrator(context)?.vibrate(VibrationEffect.createOneShot(40, 180)) }
            onPaid()
        }
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF1A1030)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Text("Hold to bail out", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 28.sp, textAlign = TextAlign.Center)
            Text("8 seconds. It costs 100 XP.", color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp, bottom = 24.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(220.dp).pointerInput(done) {
                    detectTapGestures(onPress = {
                        if (done) return@detectTapGestures
                        holding = true
                        tryAwaitRelease()
                        holding = false
                    })
                },
            ) {
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 10.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    drawArc(Color.White.copy(alpha = 0.25f), 0f, 360f, false, style = stroke)
                    drawArc(Color.White, -90f, 360f * progress, false, style = stroke)
                }
                CartoonBrain(BrainStyle.Robe, Modifier.size(140.dp).graphicsLayer { scaleX = scale; scaleY = scale }, animated = false)
            }
            Text("Cancel", color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 28.dp).clickable(onClick = onCancel))
        }
    }
}

@Composable
private fun Pill(label: String, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Box(Modifier.padding(vertical = 4.dp).fillMaxWidth().chunkyPress(press)) {
        Box(Modifier.matchParentSize().offset(y = 5.dp).clip(CircleShape).background(Color(0xFF0F3D9E)))
        Text(
            label,
            fontWeight = FontWeight.Black,
            modifier = Modifier.fillMaxWidth().clip(CircleShape).background(Melt.Action).clickable(interactionSource = press, indication = null, onClick = onClick).padding(vertical = 14.dp),
            color = Color.White,
            textAlign = TextAlign.Center,
        )
    }
}
