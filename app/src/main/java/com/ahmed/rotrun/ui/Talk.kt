package com.ahmed.rotrun.ui

import android.Manifest
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.rotrun.R
import com.ahmed.rotrun.data.RotRunRepository
import com.ahmed.rotrun.logic.FreeTier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val promptIdeas = listOf(
    "How's my brain today?",
    "What should I do instead?",
    "Help me put the phone down",
)

private val ChatCallGreen = Color(0xFF89EB9C)
private val ChatHangRed = Color(0xFFFF5A5F)
private val ChatPillDark = Color(0xFF3A4936)
private val ChatCardDark = Color(0xFF1C1C1D)
private val ChatSendIdle = Color(0xFF48484A)

@Composable
fun TalkSheet(repo: RotRunRepository, onClose: () -> Unit) {
    val context = LocalContext.current
    var draft by remember { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    var signedIn by remember { mutableStateOf(repo.backend.signedIn) }
    var needsConsent by remember { mutableStateOf(repo.backend.needsConsent()) }
    var turns by remember { mutableStateOf(repo.backend.turns()) }
    var routinesOpen by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val inCall by repo.backend.voiceActive.collectAsState()
    val callStatus by repo.backend.voiceStatus.collectAsState()
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) note = "Microphone access is off."
        else startVoice(repo) { note = it }
    }
    val chrome = rot()
    val look = chatLook(chrome)
    DisposableEffect(repo) {
        onDispose { repo.backend.stopVoice() }
    }
    LaunchedEffect(signedIn, needsConsent) {
        if (signedIn && !needsConsent) {
            repo.backend.seedGreetingIfNeeded()
            turns = repo.backend.turns()
        }
    }
    fun send(message: String) {
        val text = message.trim()
        if (text.isEmpty() || busy) return
        if (com.ahmed.rotrun.logic.RotRoutineChat.looksLikeRoutine(text) && android.os.Build.VERSION.SDK_INT >= 33) {
            askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        busy = true
        draft = ""
        CoroutineScope(Dispatchers.IO).launch {
            val routine = com.ahmed.rotrun.logic.RotRoutineChat.parse(text)
            val reply = if (com.ahmed.rotrun.logic.RotRoutineChat.looksLikeRoutine(text)) {
                repo.backend.noteFromUser(text)
                val savedText = if (routine == null) {
                    com.ahmed.rotrun.logic.RotRoutineChat.missingTimeReply()
                } else {
                    val saved = com.ahmed.rotrun.logic.RotRoutine(
                        title = routine.note,
                        message = com.ahmed.rotrun.logic.RotRoutineChat.rotLine(routine.note),
                        hour = routine.hour,
                        minute = routine.minute,
                        repeatKind = routine.repeatKind,
                        onceDay = routine.onceDay,
                    )
                    com.ahmed.rotrun.data.RoutineStore.upsert(context, saved)
                    com.ahmed.rotrun.watch.RotRoutineAlarms.schedule(context, saved)
                    com.ahmed.rotrun.logic.RotRoutineChat.savedReply(saved, com.ahmed.rotrun.watch.RotRoutineAlarms.notificationsAllowed(context))
                }
                repo.backend.noteFromRot(savedText)
                savedText
            } else {
                repo.backend.sendChat(text, "home")
            }
            withContext(Dispatchers.Main) {
                turns = repo.backend.turns().ifEmpty { turns + ("assistant" to reply) }
                if (reply == FreeTier.limitMessage) note = reply
                busy = false
            }
        }
    }
    CompositionLocalProvider(LocalContentColor provides chrome.ink) {
        Column(
            Modifier.fillMaxSize()
                .background(look.canvas)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            TalkTopBar(
                look = look,
                showCall = signedIn && !needsConsent && !inCall,
                inCall = inCall,
                callStatus = callStatus,
                onClose = {
                    repo.backend.stopVoice()
                    onClose()
                },
                onRoutines = { routinesOpen = true },
                onCall = { mic.launch(Manifest.permission.RECORD_AUDIO) },
                onHangUp = { repo.backend.stopVoice() },
            )
            if (routinesOpen) {
                RoutinesPage(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    routinesOpen = false
                    turns = repo.backend.turns()
                }
                return@Column
            }
            if (inCall) {
                VoiceCallStage(status = callStatus, modifier = Modifier.weight(1f).fillMaxWidth())
                return@Column
            }
            if (!signedIn) {
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Image(painterResource(R.drawable.rot_wave_happy), contentDescription = "Rot", modifier = Modifier.size(120.dp))
                    Text("Sign in to chat", fontWeight = FontWeight.Bold, fontSize = 24.sp, modifier = Modifier.padding(top = 20.dp))
                    Text(
                        "Sign in with Google to talk to your brain. Your conversations help it learn about you and give better advice.",
                        color = chrome.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 10.dp, start = 8.dp, end = 8.dp),
                    )
                    PrimaryButton("Sign in with Google") {
                        val activity = context as? Activity ?: return@PrimaryButton
                        repo.backend.signIn(activity) { error ->
                            signedIn = repo.backend.signedIn
                            needsConsent = repo.backend.needsConsent()
                            note = when {
                                error.isNullOrBlank() -> null
                                error.contains("GOOGLE_WEB_CLIENT_ID") || error.contains("local.properties") || error.contains("does not create") -> "Sign-in isn’t set up yet"
                                else -> error
                            }
                        }
                    }
                    note?.let { Text(it, color = chrome.danger, modifier = Modifier.padding(top = 12.dp), textAlign = TextAlign.Center) }
                }
            } else if (needsConsent) {
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Image(painterResource(R.drawable.rot_wave_happy), contentDescription = "Rot", modifier = Modifier.size(100.dp))
                    Text("Enable AI Chat", fontWeight = FontWeight.Bold, fontSize = 24.sp, modifier = Modifier.padding(top = 20.dp))
                    Text(
                        "Replies are generated by AI. Chats are stored to give you memory. You can forget everything later. Streak and XP stay.",
                        color = chrome.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    PrimaryButton("Allow") {
                        CoroutineScope(Dispatchers.IO).launch {
                            val error = repo.backend.grantConsent()
                            withContext(Dispatchers.Main) {
                                needsConsent = repo.backend.needsConsent()
                                note = error
                            }
                        }
                    }
                    Text("Not now", color = chrome.muted, modifier = Modifier.padding(top = 14.dp).clickable(onClick = onClose))
                    note?.let { Text(it, color = chrome.danger, modifier = Modifier.padding(top = 12.dp)) }
                }
            } else {
                BrainHeader(look)
                val showSuggestions = turns.none { it.first == "user" }
                BoxWithConstraints(Modifier.weight(1f)) {
                    Column(
                        Modifier.fillMaxWidth()
                            .heightIn(min = maxHeight)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        if (showSuggestions) {
                            Text(
                                "Ask Rot anything",
                                color = chrome.muted,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                modifier = Modifier.padding(top = 8.dp, bottom = 10.dp),
                            )
                            promptIdeas.forEach { prompt ->
                                Text(
                                    prompt,
                                    color = chrome.ink,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 15.sp,
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(look.card)
                                        .border(1.dp, Melt.Meadow.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                        .clickable(enabled = !busy) { send(prompt) }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                )
                            }
                        }
                        turns.forEach { (role, content) ->
                            TurnBubble(user = role == "user", content = content, look = look)
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                }
                note?.let { Text(it, color = Melt.House, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(look.card)
                            .border(1.dp, Melt.Meadow.copy(alpha = if (chrome.dark) 0.55f else 0.4f), RoundedCornerShape(22.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        textStyle = TextStyle(color = chrome.ink, fontSize = 16.sp),
                        cursorBrush = SolidColor(chrome.blue),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { send(draft) }),
                        decorationBox = { inner ->
                            if (draft.isEmpty()) Text("Message Rot", color = chrome.muted, fontSize = 16.sp)
                            inner()
                        },
                    )
                    val canSend = draft.trim().isNotEmpty() && !busy
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(if (canSend) Melt.MeadowDeep else ChatSendIdle).clickable(enabled = canSend) { send(draft) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Send", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

private data class ChatLook(
    val canvas: Brush,
    val card: Color,
    val pill: Color,
    val pillInk: Color,
)

@Composable
private fun chatLook(chrome: RotChrome): ChatLook {
    return if (chrome.dark) {
        ChatLook(
            canvas = Brush.verticalGradient(
                listOf(Color(0xFF212C1D), Color(0xFF0B100A), Color.Black, Color.Black),
            ),
            card = ChatCardDark,
            pill = ChatPillDark,
            pillInk = Color.White,
        )
    } else {
        ChatLook(
            canvas = Brush.verticalGradient(
                listOf(Melt.Meadow.copy(alpha = 0.18f), chrome.page, chrome.page),
            ),
            card = chrome.card,
            pill = Color(0xFFE5E5EA),
            pillInk = chrome.ink,
        )
    }
}

@Composable
private fun TalkTopBar(
    look: ChatLook,
    showCall: Boolean,
    inCall: Boolean,
    callStatus: String,
    onClose: () -> Unit,
    onRoutines: () -> Unit,
    onCall: () -> Unit,
    onHangUp: () -> Unit,
) {
    val chrome = rot()
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(
            Modifier.align(Alignment.CenterStart),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(look.pill).clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Close",
                    tint = look.pillInk,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                "Routines",
                color = look.pillInk,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                modifier = Modifier.clip(RoundedCornerShape(18.dp))
                    .background(look.pill)
                    .clickable(onClick = onRoutines)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            )
            if (inCall) {
                Box(
                    Modifier.size(48.dp).clickable(onClick = onHangUp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(ChatHangRed),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.CallEnd,
                            contentDescription = "End call",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
        if (inCall) {
            Row(
                Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PinkBrain(18.dp)
                Image(
                    painterResource(R.drawable.rot_wave_happy),
                    contentDescription = "Rot",
                    modifier = Modifier.size(28.dp),
                    contentScale = ContentScale.Fit,
                )
                Column {
                    Text("Rot", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(callStatus, color = chrome.muted, fontSize = 12.sp)
                }
            }
        } else {
            Row(
                Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PinkBrain(18.dp)
                Image(
                    painterResource(R.drawable.rot_wave_happy),
                    contentDescription = "Rot",
                    modifier = Modifier.size(28.dp),
                    contentScale = ContentScale.Fit,
                )
                Text("Rot", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
            if (showCall) {
                Box(
                    Modifier.align(Alignment.CenterEnd).size(40.dp).clip(CircleShape).background(ChatCallGreen).clickable(onClick = onCall),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Call, contentDescription = "Call Rot", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            } else {
                Spacer(Modifier.align(Alignment.CenterEnd).width(40.dp))
            }
        }
    }
}

@Composable
private fun VoiceCallStage(status: String, modifier: Modifier = Modifier) {
    val chrome = rot()
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painterResource(R.drawable.rot_wave_happy),
            contentDescription = "Rot",
            modifier = Modifier.size(168.dp),
            contentScale = ContentScale.Fit,
        )
        Row(
            Modifier.padding(top = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PinkBrain(28.dp)
            Text("Rot", fontWeight = FontWeight.Bold, fontSize = 28.sp)
        }
        Text(status, color = chrome.muted, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun PinkBrain(size: androidx.compose.ui.unit.Dp) {
    Image(
        painterResource(R.drawable.rot_brain_pink),
        contentDescription = "Brain",
        modifier = Modifier.size(size),
        contentScale = ContentScale.Fit,
    )
}

@Composable
private fun BrainHeader(look: ChatLook) {
    val chrome = rot()
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(look.card)
            .border(1.dp, Melt.Meadow.copy(alpha = if (chrome.dark) 0.5f else 0.35f), RoundedCornerShape(22.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Image(painterResource(R.drawable.rot_wave_happy), contentDescription = "Rot", modifier = Modifier.size(64.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PinkBrain(22.dp)
                Text("Rot", fontWeight = FontWeight.Bold, fontSize = 22.sp)
            }
            Text("Your brain", color = chrome.muted, fontWeight = FontWeight.Medium, fontSize = 14.sp)
        }
    }
}

@Composable
private fun TurnBubble(user: Boolean, content: String, look: ChatLook) {
    val chrome = rot()
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = if (user) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!user) {
            Image(
                painterResource(R.drawable.rot_wave_happy),
                contentDescription = null,
                modifier = Modifier.padding(end = 8.dp).size(32.dp),
            )
        } else {
            Spacer(Modifier.width(56.dp))
        }
        Text(
            content,
            color = if (user) Color.White else chrome.ink,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f, fill = false)
                .clip(RoundedCornerShape(20.dp))
                .background(if (user) chrome.blue else look.card)
                .then(if (user) Modifier else Modifier.border(1.dp, Melt.Meadow.copy(alpha = if (chrome.dark) 0.45f else 0.3f), RoundedCornerShape(20.dp)))
                .padding(horizontal = 14.dp, vertical = 11.dp),
        )
        if (!user) Spacer(Modifier.width(40.dp))
    }
}

private fun startVoice(repo: RotRunRepository, onNote: (String?) -> Unit) {
    CoroutineScope(Dispatchers.IO).launch {
        val error = repo.backend.startVoice("You are Rot, the RotRun brain. Keep it short, roasting, and never medical or fitness.")
        withContext(Dispatchers.Main) { onNote(error) }
    }
}
