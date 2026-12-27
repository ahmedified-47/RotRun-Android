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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) note = "Microphone access is off."
        else startVoice(repo) { note = it }
    }
    val chrome = rot()
    val meadow = Melt.Meadow
    val usage by repo.usage.collectAsState()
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
                .background(
                    Brush.verticalGradient(
                        listOf(chrome.page, meadow.copy(alpha = if (chrome.dark) 0.28f else 0.18f), chrome.page),
                    ),
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Close",
                    tint = chrome.blue,
                    modifier = Modifier.size(40.dp).clip(CircleShape).clickable {
                        repo.backend.stopVoice()
                        onClose()
                    }.padding(8.dp),
                )
                Text(
                    "Routines",
                    color = chrome.blue,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { routinesOpen = true }.padding(horizontal = 8.dp, vertical = 8.dp),
                )
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("🧠", fontSize = 16.sp)
                    Image(painterResource(R.drawable.rot_wave_happy), contentDescription = "Rot", modifier = Modifier.size(28.dp))
                    Text("Rot", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
                Spacer(Modifier.weight(1f))
                if (signedIn && !needsConsent) {
                    Icon(
                        Icons.Default.Call,
                        contentDescription = "Call Rot",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp).clip(CircleShape).background(chrome.green).clickable {
                            mic.launch(Manifest.permission.RECORD_AUDIO)
                        }.padding(8.dp),
                    )
                } else {
                    Spacer(Modifier.width(36.dp))
                }
            }
            if (routinesOpen) {
                RoutinesPage { routinesOpen = false; turns = repo.backend.turns() }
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
                BrainHeader(usage.offenders)
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                    if (turns.isEmpty()) {
                        Text("Ask Rot anything", color = chrome.muted, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp, bottom = 10.dp))
                        promptIdeas.forEach { prompt ->
                            Text(
                                prompt,
                                color = chrome.ink,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(chrome.card)
                                    .border(1.dp, meadow.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                    .clickable(enabled = !busy) { send(prompt) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            )
                        }
                    }
                    turns.forEach { (role, content) ->
                        TurnBubble(user = role == "user", content = content)
                    }
                    Spacer(Modifier.height(12.dp))
                }
                note?.let { Text(it, color = Melt.House, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
                Row(
                    Modifier.fillMaxWidth().background(chrome.card.copy(alpha = 0.92f)).padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(chrome.card)
                            .border(1.dp, meadow.copy(alpha = 0.4f), RoundedCornerShape(22.dp))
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
                        Modifier.size(40.dp).clip(CircleShape).background(if (canSend) Melt.MeadowDeep else chrome.pill).clickable(enabled = canSend) { send(draft) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Send", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun BrainHeader(offenders: List<com.ahmed.rotrun.data.Offender>) {
    val chrome = rot()
    val caption = offenders.take(3).takeIf { it.isNotEmpty() }?.joinToString(" · ") { offender ->
        val minutes = (offender.seconds / 60).coerceAtLeast(0)
        "${offender.label} ${minutes}m"
    }?.let { "Today's biggest apps: $it" }
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(chrome.card)
            .border(1.dp, Melt.Meadow.copy(alpha = if (chrome.dark) 0.5f else 0.35f), RoundedCornerShape(22.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Image(painterResource(R.drawable.rot_wave_happy), contentDescription = "Rot", modifier = Modifier.size(64.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("🧠", fontSize = 22.sp)
                Text("Rot", fontWeight = FontWeight.Bold, fontSize = 22.sp)
            }
            Text("Your brain", color = chrome.muted, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            caption?.let { Text(it, color = chrome.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp)) }
        }
    }
}

@Composable
private fun TurnBubble(user: Boolean, content: String) {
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
                .background(if (user) chrome.blue else chrome.card)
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
