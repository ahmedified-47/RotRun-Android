package com.ahmed.rotrun.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.repeatOnLifecycle
import com.ahmed.rotrun.R
import com.ahmed.rotrun.data.Backend
import com.ahmed.rotrun.data.RotRunRepository
import com.ahmed.rotrun.data.SavedState
import com.ahmed.rotrun.logic.FriendActionState
import com.ahmed.rotrun.logic.FriendCameoPick
import com.ahmed.rotrun.logic.FriendGraph
import com.ahmed.rotrun.logic.FriendRequests
import com.ahmed.rotrun.logic.FriendshipRecord
import com.ahmed.rotrun.logic.InterventionCopy
import com.ahmed.rotrun.logic.ProfilePhoto
import com.ahmed.rotrun.logic.Scoring
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun StatsScreen(state: SavedState, health: Int?, screenMinutes: Int?, repo: RotRunRepository) {
    var page by remember { mutableStateOf("focus") }
    Column(Modifier.padding(bottom = 24.dp)) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().clip(CircleShape).background(rot().inset).padding(4.dp),
        ) {
            Toggle("Focus", page == "focus", Modifier.weight(1f)) { page = "focus" }
            Toggle("Leaderboard", page == "board", Modifier.weight(1f)) { page = "board" }
        }
        if (page == "focus") FocusStats(state, health) else Leaderboard(state, screenMinutes, repo)
    }
}

@Composable
private fun FocusStats(state: SavedState, health: Int?) {
    val week = Scoring.thursdayWeek()
    var selected by remember { mutableStateOf(LocalDate.now()) }
    val minutes = state.focusMinutesByDay[Scoring.dayKey(selected)] ?: 0
    val weekMinutes = week.sumOf { state.focusMinutesByDay[Scoring.dayKey(it)] ?: 0 }
    val longest = state.focusMinutesByDay.maxByOrNull { it.value }
    val lifetime = state.focusMinutesByDay.values.sum()
    val year = if (weekMinutes == 0) 0 else (weekMinutes / 7.0 * 365).toInt()
    val max = (state.focusMinutesByDay.values.maxOrNull() ?: 1).coerceAtLeast(1)
    val chrome = rot()
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            week.forEach { day ->
                val on = day == selected
                Column(Modifier.weight(1f).clickable { selected = day }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(day.dayOfWeek.name.take(3), color = chrome.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Box(
                        Modifier.padding(top = 8.dp).size(36.dp).clip(CircleShape).background(if (on) Color(0xFFFF8C2E) else chrome.inset),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(day.dayOfMonth.toString(), color = if (on) Color.White else chrome.ink, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        Text(Scoring.formatDuration(minutes * 60L), color = chrome.ink, fontSize = 44.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp).fillMaxWidth(), textAlign = TextAlign.Center)
        Text(
            if (selected == LocalDate.now()) "Today, ${selected.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))}" else selected.format(DateTimeFormatter.ofPattern("MMM d", Locale.US)),
            color = chrome.muted,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        Row(Modifier.fillMaxWidth().height(92.dp).padding(top = 12.dp, start = 8.dp, end = 8.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            week.forEach { day ->
                val value = (state.focusMinutesByDay[Scoring.dayKey(day)] ?: 0).toFloat()
                Box(
                    Modifier.weight(1f).height((72f * value / max).dp.coerceAtLeast(12.dp)).clip(RoundedCornerShape(8.dp))
                        .background(if (day == selected) Color(0xFFFF8C2E) else chrome.line),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp, start = 8.dp, end = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            week.forEach { day ->
                Text(
                    day.dayOfWeek.name.take(3),
                    color = chrome.muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
    val storyBg = if (chrome.dark) chrome.page else Color(0xFFFCE6C7)
    Column(Modifier.fillMaxWidth().background(storyBg).padding(bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedRotMascot(energyLevel = RotEnergyLevel.High, modifier = Modifier.padding(top = 8.dp).size(150.dp))
        FocusStory(
            weekLabel = Scoring.formatDuration(weekMinutes * 60L),
            healthLabel = health?.let { "$it%" } ?: "—",
            yearLabel = Scoring.formatDuration(year * 60L),
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(22.dp)).background(if (chrome.dark) chrome.inset else Color(0xFFF2F2F7)).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Mini("Longest", longest?.let { Scoring.formatDuration(it.value * 60L) } ?: "-", Modifier.weight(1f))
            Mini("Best day", longest?.key?.let { Scoring.parseDay(it)?.dayOfWeek?.name?.take(3) } ?: "-", Modifier.weight(1f))
            Mini("Lifetime", if (lifetime == 0) "-" else Scoring.formatDuration(lifetime * 60L), Modifier.weight(1f))
        }
    }
}

@Composable
private fun FocusStory(weekLabel: String, healthLabel: String, yearLabel: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        StoryLine {
            StoryText("You have spent")
            StoryChip(weekLabel) { Icon(Icons.Default.Alarm, contentDescription = null, tint = Color(0xFFFF3B30), modifier = Modifier.size(14.dp)) }
            StoryText("in")
        }
        StoryText("focus time this week,", fill = true)
        StoryLine {
            StoryText("regaining")
            StoryChip(healthLabel) { Image(painterResource(R.drawable.rot_wave_happy), contentDescription = "Rot", modifier = Modifier.size(16.dp)) }
        }
        StoryText("of your brain health.", fill = true)
        StoryText("With this average, you're on", fill = true)
        StoryLine {
            StoryText("track to spend")
            StoryChip(yearLabel) { Icon(Icons.Default.DateRange, contentDescription = null, tint = Color(0xFF5AC8FA), modifier = Modifier.size(14.dp)) }
        }
        StoryText("focused this year instead of rotting.", fill = true)
    }
}

@Composable
private fun StoryLine(content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        content()
    }
}

@Composable
private fun StoryText(text: String, fill: Boolean = false) {
    Text(
        text,
        color = rot().ink,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        textAlign = TextAlign.Center,
        modifier = if (fill) Modifier.fillMaxWidth().padding(top = 2.dp) else Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun StoryChip(text: String, icon: @Composable () -> Unit) {
    Row(
        Modifier.padding(horizontal = 3.dp).clip(RoundedCornerShape(10.dp)).background(rot().card).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        icon()
        Text(text, color = rot().ink, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
    }
}

@Composable
private fun Leaderboard(state: SavedState, screenMinutes: Int?, repo: RotRunRepository) {
    Column(Modifier.padding(horizontal = 20.dp)) {
    LeaderboardBody(state, screenMinutes, repo)
    }
}

@Composable
private fun LeaderboardBody(state: SavedState, screenMinutes: Int?, repo: RotRunRepository) {
    var friends by remember { mutableStateOf(false) }
    val xp = screenMinutes?.let { Scoring.dailyXp(it, state.goalHours * 60, state.askBrainCount, state.ransomDebit, state.recoveryXp) }
    var rows by remember { mutableStateOf<List<Backend.BoardPerson>>(emptyList()) }
    var graph by remember { mutableStateOf<FriendGraph?>(null) }
    var answering by remember { mutableStateOf(emptySet<String>()) }
    val shownGraph = graph?.let { FriendRequests.hide(it, answering) }
    var friendNote by remember { mutableStateOf<String?>(null) }
    var inviteDraft by remember { mutableStateOf("") }
    var friendTarget by remember { mutableStateOf<Backend.BoardPerson?>(null) }
    var editingProfile by remember { mutableStateOf(false) }
    var boardTick by remember { mutableStateOf(0) }
    val friendLoads = remember { java.util.concurrent.atomic.AtomicInteger(0) }
    fun reloadFriends(writeCameo: Boolean = true) {
        val ticket = friendLoads.incrementAndGet()
        CoroutineScope(Dispatchers.IO).launch {
            val loaded = repo.backend.loadFriendGraph()
            withContext(Dispatchers.Main) {
                if (ticket != friendLoads.get()) return@withContext
                if (loaded != null) graph = loaded
                friendNote = FriendRequests.noteAfterReload(friendNote, loaded != null)
            }
            if (loaded != null && writeCameo) repo.backend.rememberFriendCameo(loaded, xp ?: 0)
        }
    }
    fun respondTo(record: FriendshipRecord, accept: Boolean) {
        val id = record.id
        answering = answering + id
        friendLoads.incrementAndGet()
        CoroutineScope(Dispatchers.IO).launch {
            val failure = repo.backend.setFriendStatus(id, if (accept) "accepted" else "declined")
            withContext(Dispatchers.Main) {
                answering = answering - id
                if (failure == null) {
                    graph = graph?.let { current ->
                        current.copy(
                            records = if (accept) FriendRequests.accepted(current.records, id) else FriendRequests.removed(current.records, id),
                        )
                    }
                }
                friendNote = failure
                reloadFriends()
            }
        }
    }
    fun respondToId(id: String, accept: Boolean) {
        val record = FriendRequests.byId(id, FriendRequests.hide(graph?.records.orEmpty(), answering))
        if (record == null) {
            friendNote = FriendRequests.goneNote
            reloadFriends()
        } else {
            respondTo(record, accept)
        }
    }
    fun respondToPlayer(me: String, other: String, accept: Boolean) {
        val record = FriendRequests.respondTarget(me, other, FriendRequests.hide(graph?.records.orEmpty(), answering))
        if (record == null) {
            friendNote = FriendRequests.goneNote
            reloadFriends()
        } else {
            respondTo(record, accept)
        }
    }
    LaunchedEffect(xp, repo.backend.signedIn, boardTick) {
        val score = xp ?: return@LaunchedEffect
        rows = withContext(Dispatchers.IO) {
            repo.backend.rememberRemoteProfile()
            repo.backend.syncXp(score, repo.backend.savedDisplayName())
            repo.backend.leaderboardRows()
        }
        reloadFriends()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        reloadFriends()
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, repo.backend.signedIn) {
        if (!repo.backend.signedIn) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(FriendRequests.pollMillis)
                reloadFriends(writeCameo = false)
            }
        }
    }
    val board = if (xp == null) emptyList() else dailyBoard(rows, xp, repo.backend.userId, repo.backend.savedDisplayName(), repo.backend.savedAvatarUrl())
    val chrome = rot()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = Melt.Orange, modifier = Modifier.size(28.dp))
        Text(" Leaderboard", color = chrome.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
    }
    Text(
        if (friends) "Accepted friends, today only." else "See how your Daily XP stacks up.",
        color = chrome.muted,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center,
    )
    Row(Modifier.padding(vertical = 8.dp).fillMaxWidth().clip(CircleShape).background(chrome.inset).padding(4.dp)) {
        Toggle("Daily XP", !friends, Modifier.weight(1f)) { friends = false }
        Toggle("Friends", friends, Modifier.weight(1f)) { friends = true }
    }
    friendNote?.takeIf { it.isNotBlank() }?.let {
        Text(it, color = chrome.ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), textAlign = TextAlign.Center)
    }
    if (xp == null && !friends) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(chrome.card).padding(16.dp)) {
            Text("Daily XP", color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Connect usage access to score Daily XP. A blank day is not a perfect score.", color = chrome.muted, modifier = Modifier.padding(top = 4.dp))
        }
    } else if (friends) {
        FriendsBoard(
            graph = shownGraph,
            signedIn = repo.backend.signedIn,
            draft = inviteDraft,
            onDraft = { inviteDraft = it },
            onAddCode = {
                val typed = inviteDraft
                inviteDraft = ""
                CoroutineScope(Dispatchers.IO).launch {
                    val message = repo.backend.addFriendByCode(typed)
                    withContext(Dispatchers.Main) {
                        friendNote = message
                        reloadFriends()
                    }
                }
            },
            onRespond = { id, accept -> respondToId(id, accept) },
            onOpen = { person -> friendTarget = person },
            yourXp = xp ?: 0,
            savedName = repo.backend.savedDisplayName(),
            savedAvatar = repo.backend.savedAvatarUrl(),
            onYou = { editingProfile = true },
        )
    } else {
        RankedBoard(
            rows = board,
            youId = repo.backend.userId,
            savedName = repo.backend.savedDisplayName(),
            savedAvatar = repo.backend.savedAvatarUrl(),
            onYou = { editingProfile = true },
            onOther = { friendTarget = it },
        )
        Spacer(Modifier.height(28.dp))
    }
    if (editingProfile) {
        ProfileEditor(
            repo = repo,
            onClose = { editingProfile = false },
            onSaved = {
                editingProfile = false
                boardTick += 1
            },
        )
    }
    friendTarget?.let { row ->
        val meId = graph?.yourUserId?.takeIf { it.isNotBlank() } ?: repo.backend.userId.orEmpty()
        val openState = FriendCameoPick.actionState(meId, row.userId, shownGraph?.records.orEmpty())
        LaunchedEffect(row.userId) { reloadFriends(writeCameo = false) }
        FriendActionDialog(
            name = FriendCameoPick.displayName(row.name),
            state = openState,
            onAdd = {
                val id = row.userId
                val records = graph?.records.orEmpty()
                friendTarget = null
                CoroutineScope(Dispatchers.IO).launch {
                    val message = repo.backend.requestFriend(id, records)
                    withContext(Dispatchers.Main) {
                        friendNote = message
                        reloadFriends()
                    }
                }
            },
            onAccept = {
                friendTarget = null
                respondToPlayer(meId, row.userId, accept = true)
            },
            onDecline = {
                friendTarget = null
                respondToPlayer(meId, row.userId, accept = false)
            },
            onDismiss = { friendTarget = null },
        )
    }
}

@Composable
private fun FriendsBoard(
    graph: FriendGraph?,
    signedIn: Boolean,
    draft: String,
    onDraft: (String) -> Unit,
    onAddCode: () -> Unit,
    onRespond: (String, Boolean) -> Unit,
    onOpen: (Backend.BoardPerson) -> Unit,
    yourXp: Int,
    savedName: String,
    savedAvatar: String?,
    onYou: () -> Unit,
) {
    val chrome = rot()
    if (!signedIn) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(chrome.card).padding(16.dp)) {
            Text("Friends", color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Sign in to send and answer friend requests.", color = chrome.muted, modifier = Modifier.padding(top = 4.dp))
        }
        return
    }
    val me = graph?.yourUserId.orEmpty()
    val incoming = FriendCameoPick.incomingPending(me, graph?.records.orEmpty())
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(chrome.card).padding(16.dp)) {
        Text("Your code", color = chrome.muted, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        Text(graph?.inviteCode ?: "——", color = chrome.ink, fontWeight = FontWeight.Black, fontSize = 22.sp)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                value = draft,
                onValueChange = { onDraft(it.uppercase()) },
                textStyle = TextStyle(color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp),
                singleLine = true,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(chrome.inset).padding(horizontal = 14.dp, vertical = 10.dp),
                decorationBox = { inner ->
                    if (draft.isEmpty()) Text("Invite code", color = chrome.muted, fontWeight = FontWeight.Bold)
                    inner()
                },
            )
            Text(
                "Add",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp).clip(CircleShape).background(chrome.blue).clickable(onClick = onAddCode).padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
        incoming.forEach { request ->
            val name = graph?.names?.get(request.requesterId.lowercase()) ?: "RotRun user"
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, color = chrome.ink, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
                Text("Accept", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clip(CircleShape).background(chrome.blue).clickable { onRespond(request.id, true) }.padding(horizontal = 10.dp, vertical = 6.dp))
                Text("Decline", color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp).clip(CircleShape).background(chrome.inset).clickable { onRespond(request.id, false) }.padding(horizontal = 10.dp, vertical = 6.dp))
            }
        }
        val outgoing = graph?.records.orEmpty().filter { FriendRequests.status(it) == "pending" && it.requesterId.equals(me, ignoreCase = true) }
        outgoing.forEach { request ->
            val other = FriendCameoPick.otherId(request, me)
            val name = graph?.names?.get(other.lowercase()) ?: "RotRun user"
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, color = chrome.ink, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
                Text("Pending", color = chrome.muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
    val friends = graph?.friendXp.orEmpty()
    val ranked = buildList {
        add(Backend.BoardPerson(me, savedName.ifBlank { "You" }, yourXp, savedAvatar))
        friends.forEach { row ->
            add(Backend.BoardPerson(row.userId, row.name, row.xp, row.avatarUrl))
        }
    }.sortedWith(compareByDescending<Backend.BoardPerson> { it.xp }.thenBy { it.name })
    RankedBoard(
        rows = ranked,
        youId = me,
        savedName = savedName,
        savedAvatar = savedAvatar,
        onYou = onYou,
        onOther = onOpen,
    )
    if (friends.isEmpty()) {
        Text("No friends yet. Add someone with their invite code.", color = chrome.muted, modifier = Modifier.padding(top = 16.dp))
    }
}

@Composable
private fun FriendActionDialog(
    name: String,
    state: FriendActionState,
    onAdd: () -> Unit,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onDismiss: () -> Unit,
) {
    val chrome = rot()
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(RoundedCornerShape(24.dp)).background(chrome.card).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(name, color = chrome.ink, fontWeight = FontWeight.Black, fontSize = 22.sp)
            val line = when (state) {
                FriendActionState.Add -> "Send a friend request"
                FriendActionState.Pending -> "Waiting for them to answer"
                FriendActionState.Incoming -> "They asked to be friends"
                FriendActionState.Friends -> "You're friends"
            }
            Text(line, color = chrome.muted, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
            when (state) {
                FriendActionState.Add -> Text("Add friend", color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clip(CircleShape).background(chrome.blue).clickable(onClick = onAdd).padding(vertical = 12.dp))
                FriendActionState.Pending -> Text("Request pending", color = chrome.ink, fontWeight = FontWeight.Bold)
                FriendActionState.Incoming -> {
                    Text("Accept", color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clip(CircleShape).background(chrome.blue).clickable(onClick = onAccept).padding(vertical = 12.dp))
                    Text("Decline", color = chrome.ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp).clickable(onClick = onDecline))
                }
                FriendActionState.Friends -> Text("Friends", color = chrome.ink, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun dailyBoard(
    rows: List<Backend.BoardPerson>,
    xp: Int,
    youId: String?,
    savedName: String = "",
    savedAvatar: String? = null,
): List<Backend.BoardPerson> {
    val youLabel = savedName.ifBlank { "You" }
    val source = if (rows.isEmpty()) listOf(Backend.BoardPerson(youId.orEmpty(), youLabel, xp, savedAvatar)) else rows
    val seen = mutableSetOf<String>()
    val board = mutableListOf<Backend.BoardPerson>()
    source.forEach { person ->
        val mine = youId != null && person.userId.equals(youId, ignoreCase = true)
        val label = when {
            mine && savedName.isNotBlank() -> savedName
            else -> person.name.ifBlank { "Someone" }
        }
        val key = (person.userId.ifBlank { label }).trim().lowercase()
        if (!seen.add(key)) return@forEach
        board.add(person.copy(name = label, avatarUrl = person.avatarUrl ?: if (mine) savedAvatar else null))
    }
    val mine = youId?.lowercase().orEmpty()
    if (mine.isBlank() || board.none { it.userId.equals(mine, ignoreCase = true) }) {
        if (board.none { it.name.equals(youLabel, ignoreCase = true) || it.name.equals("You", ignoreCase = true) }) {
            board.add(Backend.BoardPerson(youId.orEmpty(), youLabel, xp, savedAvatar))
        }
    }
    return board
}

@Composable
private fun Toggle(label: String, on: Boolean, modifier: Modifier = Modifier, click: () -> Unit) {
    Text(
        label,
        color = if (on) Color.White else Melt.Muted,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        textAlign = TextAlign.Center,
        modifier = modifier.clip(CircleShape).background(if (on) rot().blue else Color.Transparent).clickable(onClick = click).padding(vertical = 9.dp),
    )
}

@Composable
private fun Mini(title: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(rot().card).padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = rot().ink, fontWeight = FontWeight.Bold, fontSize = 18.sp, textAlign = TextAlign.Center, maxLines = 1)
        Text(title, color = rot().muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp), textAlign = TextAlign.Center)
    }
}

@Composable
private fun LeaderAvatar(name: String, url: String?, size: Dp, modifier: Modifier = Modifier) {
    var bitmap by remember(url) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(url) {
        bitmap = if (url.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            runCatching {
                java.net.URL(url).openStream().use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
        }
    }
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    Box(
        modifier.size(size).clip(CircleShape).background(Color(0xFF3A3A3C)),
        contentAlignment = Alignment.Center,
    ) {
        Text(initial, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.4f).sp)
        bitmap?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
        }
    }
}

@Composable
internal fun ProfileEditor(repo: RotRunRepository, onClose: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    val chrome = rot()
    var given by remember { mutableStateOf(repo.backend.savedGivenName()) }
    var family by remember { mutableStateOf(repo.backend.savedFamilyName()) }
    var jpeg by remember { mutableStateOf<ByteArray?>(null) }
    var preview by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
        val packed = bytes?.let { ProfilePhoto.jpegBytes(it) }
        if (packed == null) {
            message = "That photo couldn't be read, or it is still over 2 MB."
        } else {
            jpeg = packed
            preview = BitmapFactory.decodeByteArray(packed, 0, packed.size)
            message = null
        }
    }
    val board = ProfilePhoto.composedName(given, family)
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(chrome.page).padding(20.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Name and photo", color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Text(
                if (board != null) "Shown as your first name and last initial, like $board. Tap your row later to change it."
                else "Shown as your first name and last initial. Tap your row later to change it.",
                color = chrome.muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
            )
            Box(
                Modifier.size(120.dp).clip(CircleShape).background(chrome.inset).clickable {
                    pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                contentAlignment = Alignment.Center,
            ) {
                val local = preview
                val remote = repo.backend.savedAvatarUrl()
                when {
                    local != null -> Image(local.asImageBitmap(), contentDescription = "Your photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    !remote.isNullOrBlank() -> LeaderAvatar(board ?: "You", remote, 120.dp)
                    else -> Text("Add photo", color = chrome.muted, fontWeight = FontWeight.SemiBold)
                }
            }
            Text("FIRST NAME", color = chrome.muted, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(top = 18.dp))
            BasicTextField(
                value = given,
                onValueChange = { given = it },
                textStyle = TextStyle(color = chrome.ink, fontSize = 16.sp),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(12.dp)).background(chrome.card).padding(14.dp),
                decorationBox = { inner ->
                    if (given.isEmpty()) Text("First name", color = chrome.muted)
                    inner()
                },
            )
            Text("LAST NAME", color = chrome.muted, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
            BasicTextField(
                value = family,
                onValueChange = { family = it },
                textStyle = TextStyle(color = chrome.ink, fontSize = 16.sp),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(12.dp)).background(chrome.card).padding(14.dp),
                decorationBox = { inner ->
                    if (family.isEmpty()) Text("Last name", color = chrome.muted)
                    inner()
                },
            )
            message?.let { Text(it, color = chrome.danger, modifier = Modifier.padding(top = 12.dp), textAlign = TextAlign.Center) }
            Text(
                if (saving) "Saving…" else "Save",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp).fillMaxWidth().clip(CircleShape).background(chrome.blue).clickable(enabled = !saving) {
                    saving = true
                    CoroutineScope(Dispatchers.IO).launch {
                        val error = repo.backend.saveProfile(given, family, jpeg)
                        withContext(Dispatchers.Main) {
                            saving = false
                            if (error == null) onSaved() else message = error
                        }
                    }
                }.padding(vertical = 14.dp),
            )
            Text("Cancel", color = chrome.muted, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp).clickable(onClick = onClose))
        }
    }
}

@Composable
private fun RankedBoard(
    rows: List<Backend.BoardPerson>,
    youId: String?,
    savedName: String,
    savedAvatar: String?,
    onYou: () -> Unit,
    onOther: (Backend.BoardPerson) -> Unit,
) {
    val chrome = rot()
    val top = rows.take(3)
    val rest = rows.drop(3)
    val slots = when (top.size) {
        2 -> listOf(top[1] to 2, top[0] to 1)
        3 -> listOf(top[1] to 2, top[0] to 1, top[2] to 3)
        else -> top.mapIndexed { index, person -> person to (index + 1) }
    }
    if (slots.isNotEmpty()) {
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom,
        ) {
            slots.forEach { (person, rank) ->
                val featured = rank == 1
                val you = isYou(person, youId)
                val name = if (you && savedName.isNotBlank()) savedName else person.name
                val photo = person.avatarUrl ?: if (you) savedAvatar else null
                val medal = when (rank) {
                    1 -> Color(0xFFFFC747)
                    2 -> Color(0xFFC7CEDB)
                    else -> Color(0xFFE68C52)
                }
                Column(
                    Modifier.width(if (featured) 128.dp else 100.dp).clickable {
                        if (you) onYou() else if (person.userId.isNotBlank()) onOther(person)
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(name, color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = if (featured) 15.sp else 13.sp, maxLines = 1)
                    Box(Modifier.padding(top = 8.dp), contentAlignment = Alignment.TopEnd) {
                        LeaderAvatar(
                            name,
                            photo,
                            if (featured) 108.dp else 78.dp,
                            Modifier.border(if (featured) 4.dp else 3.dp, medal, CircleShape).then(
                                if (you) Modifier.border(2.dp, Melt.Orange, CircleShape) else Modifier,
                            ),
                        )
                        Text(
                            "#$rank",
                            color = Color.Black.copy(alpha = 0.88f),
                            fontWeight = FontWeight.Black,
                            fontSize = if (featured) 12.sp else 11.sp,
                            modifier = Modifier.clip(CircleShape).background(medal).padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                    Text("${person.xp} XP", color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = if (featured) 15.sp else 13.sp, modifier = Modifier.padding(top = 8.dp, bottom = if (featured) 18.dp else 0.dp))
                }
            }
        }
    }
    rest.forEachIndexed { index, person ->
        val rank = index + 4
        val title = Scoring.rank(person.xp).title
        val you = isYou(person, youId)
        val name = if (you && savedName.isNotBlank()) savedName else person.name
        val photo = person.avatarUrl ?: if (you) savedAvatar else null
        Row(
            Modifier.padding(vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(chrome.card).border(if (you) 2.dp else 0.dp, if (you) Melt.Orange else Color.Transparent, RoundedCornerShape(22.dp)).clickable(enabled = you || person.userId.isNotBlank()) {
                if (you) onYou() else onOther(person)
            }.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("#$rank", fontWeight = FontWeight.Black, color = Melt.Orange)
            LeaderAvatar(name, photo, 40.dp, Modifier.padding(horizontal = 10.dp))
            Column(Modifier.weight(1f)) {
                Text(name, color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(title, color = chrome.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Text("${person.xp} XP", color = chrome.muted, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun isYou(person: Backend.BoardPerson, youId: String?): Boolean {
    if (!youId.isNullOrBlank() && person.userId.equals(youId, ignoreCase = true)) return true
    return youId.isNullOrBlank() && person.userId.isBlank()
}

private val Melt.Accent get() = Color(0xFFFF8C2E)

@Composable
fun AudioSlap(name: String, onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(24.dp).clip(RoundedCornerShape(24.dp)).background(Color(0xFF102218)).padding(20.dp)) {
        Text("Nature notes", color = Color.White, fontWeight = FontWeight.Bold)
        Text("A brief documentary from $name. One take. No siren.", color = Color.White.copy(alpha = 0.8f))
        Text(InterventionCopy.natureScript(name), color = Color.White, modifier = Modifier.padding(vertical = 12.dp))
        Text("OK cool", color = Melt.Orange, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onClose))
    }
}
