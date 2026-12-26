package com.ahmed.rotrun.ui

import android.Manifest
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.rotrun.data.RotRunRepository
import com.ahmed.rotrun.logic.FreeTier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    CompositionLocalProvider(LocalContentColor provides rot().ink) {
    Column(Modifier.fillMaxSize().background(rot().page).statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Image(
                    painter = androidx.compose.ui.res.painterResource(com.ahmed.rotrun.R.drawable.rot_wave_happy),
                    contentDescription = "Rot",
                    modifier = Modifier.size(64.dp),
                )
                Text("Talk to Rot", fontWeight = FontWeight.Bold, fontSize = 22.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Routines", color = Melt.Action, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { routinesOpen = true })
                Text("Close", color = Melt.Action, modifier = Modifier.clickable {
                    repo.backend.stopVoice()
                    onClose()
                })
            }
        }
        if (routinesOpen) {
            RoutinesPage { routinesOpen = false; turns = repo.backend.turns() }
            return@Column
        }
        if (!signedIn) {
            AnimatedRotMascot(energyLevel = RotEnergyLevel.High, modifier = Modifier.padding(vertical = 16.dp).size(120.dp))
            Text("Sign in with Google to talk to your brain. Your conversations help it learn about you and give better advice.")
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
        } else if (needsConsent) {
            Text("Rot can remember facts you share so advice gets better. You can forget everything later. Streak and XP stay.")
            PrimaryButton("I agree") {
                CoroutineScope(Dispatchers.IO).launch {
                    val error = repo.backend.grantConsent()
                    withContext(Dispatchers.Main) {
                        needsConsent = repo.backend.needsConsent()
                        note = error
                    }
                }
            }
            Text("Not now", color = Melt.Muted, modifier = Modifier.padding(top = 12.dp).clickable(onClick = onClose))
        } else {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                if (turns.isEmpty()) Text("Hey, how are you? How can I help you?", modifier = Modifier.padding(vertical = 8.dp))
                turns.forEach { (role, content) ->
                    val user = role == "user"
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = if (user) Arrangement.End else Arrangement.Start,
                        verticalAlignment = androidx.compose.ui.Alignment.Bottom,
                    ) {
                        if (!user) {
                            Image(
                                painter = androidx.compose.ui.res.painterResource(com.ahmed.rotrun.R.drawable.rot_wave_happy),
                                contentDescription = null,
                                modifier = Modifier.padding(end = 8.dp).size(32.dp),
                            )
                        }
                        Text(
                            content,
                            color = if (user) Color.White else rot().ink,
                            modifier = Modifier.background(
                                if (user) Color(0xFF007AFF) else Color(0xFFF2F2F7),
                                RoundedCornerShape(20.dp),
                            ).padding(horizontal = 14.dp, vertical = 11.dp),
                        )
                    }
                }
            }
            note?.let { Text(it, color = Melt.House, modifier = Modifier.padding(vertical = 6.dp)) }
            TextField(draft, { draft = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Message Rot") })
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Send", color = Melt.Action, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp).clickable(enabled = !busy) {
                    val message = draft.trim()
                    if (message.isEmpty() || busy) return@clickable
                    if (com.ahmed.rotrun.logic.RotRoutineChat.looksLikeRoutine(message) && android.os.Build.VERSION.SDK_INT >= 33) {
                        askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    busy = true
                    draft = ""
                    CoroutineScope(Dispatchers.IO).launch {
                        val routine = com.ahmed.rotrun.logic.RotRoutineChat.parse(message)
                        val reply = if (com.ahmed.rotrun.logic.RotRoutineChat.looksLikeRoutine(message)) {
                            repo.backend.noteFromUser(message)
                            val text = if (routine == null) {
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
                            repo.backend.noteFromRot(text)
                            text
                        } else {
                            repo.backend.sendChat(message, "home")
                        }
                        withContext(Dispatchers.Main) {
                            turns = repo.backend.turns().ifEmpty { turns + ("assistant" to reply) }
                            if (reply == FreeTier.limitMessage) note = reply
                            busy = false
                        }
                    }
                })
                Text("Voice", color = Melt.Action, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp).clickable {
                    mic.launch(Manifest.permission.RECORD_AUDIO)
                })
            }
        }
        note?.let { Text(it, color = Melt.Muted, modifier = Modifier.padding(top = 8.dp)) }
    }
    }
}

private fun startVoice(repo: RotRunRepository, onNote: (String?) -> Unit) {
    CoroutineScope(Dispatchers.IO).launch {
        val error = repo.backend.startVoice("You are Rot, the RotRun brain. Keep it short, roasting, and never medical or fitness.")
        withContext(Dispatchers.Main) { onNote(error) }
    }
}
