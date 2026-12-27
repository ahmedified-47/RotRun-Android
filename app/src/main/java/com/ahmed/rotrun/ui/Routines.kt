package com.ahmed.rotrun.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.rotrun.data.RoutineStore
import com.ahmed.rotrun.logic.RotRoutine
import com.ahmed.rotrun.logic.RotRoutineChat
import com.ahmed.rotrun.logic.RotRoutineRepeat
import com.ahmed.rotrun.logic.Scoring
import com.ahmed.rotrun.watch.RotRoutineAlarms

@Composable
fun RoutinesPage(
    scrollIndependently: Boolean = true,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val chrome = rot()
    var routines by remember { mutableStateOf(runCatching { RoutineStore.load(context) }.getOrDefault(emptyList())) }
    var editing by remember { mutableStateOf<RotRoutine?>(null) }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun reload() {
        routines = runCatching { RoutineStore.load(context) }.getOrDefault(emptyList())
    }
    fun requestNotify() {
        if (Build.VERSION.SDK_INT >= 33 && !RotRoutineAlarms.notificationsAllowed(context)) {
            runCatching { askNotify.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }
    val scroll = if (scrollIndependently) Modifier.verticalScroll(rememberScrollState()) else Modifier
    val fill = if (scrollIndependently) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
    val draft = editing
    if (draft != null) {
        RoutineEditor(
            draft,
            modifier = modifier.then(fill).then(scroll),
            onDismiss = { editing = null },
            onSave = { saved ->
                runCatching { RoutineStore.upsert(context, saved) }
                requestNotify()
                runCatching { RotRoutineAlarms.schedule(context, saved) }
                reload()
                editing = null
            },
        )
        return
    }
    Column(modifier.then(fill).then(scroll).padding(bottom = 24.dp)) {
        Text("‹ Routines", color = chrome.blue, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).clickable(onClick = onBack))
        Text("Routines", color = chrome.ink, fontSize = 32.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp))
        Text(
            "Ask Rot in Talk to Rot, or add a routine here. Rot texts you at that time and drops the same line in chat.",
            color = chrome.muted,
            fontSize = 15.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        routines.forEach { routine ->
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(chrome.card)
                    .clickable { editing = routine }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(routine.title, color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(routine.message, color = chrome.muted, fontSize = 14.sp)
                    Text(routine.scheduleLabel, color = chrome.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
                Switch(
                    checked = routine.enabled,
                    onCheckedChange = { enabled ->
                        val next = routine.copy(enabled = enabled)
                        runCatching { RoutineStore.upsert(context, next) }
                        if (enabled) requestNotify()
                        runCatching { RotRoutineAlarms.schedule(context, next) }
                        reload()
                    },
                )
            }
            Text(
                "Delete",
                color = chrome.danger,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 24.dp, bottom = 4.dp).clickable {
                    runCatching { RotRoutineAlarms.cancel(context, routine.id) }
                    runCatching { RoutineStore.delete(context, routine.id) }
                    reload()
                },
            )
        }
        Text(
            "Add routine",
            color = chrome.blue,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp).clickable {
                editing = RotRoutine(
                    title = "Check in",
                    message = "Hey. Put the phone down for a minute.",
                    hour = 20,
                    minute = 0,
                    repeatKind = RotRoutineRepeat.Daily,
                    weekdays = listOf(2, 3, 4, 5, 6),
                    onceDay = Scoring.dayKey(),
                )
            },
        )
    }
}

@Composable
private fun RoutineEditor(
    initial: RotRoutine,
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
    onSave: (RotRoutine) -> Unit,
) {
    val chrome = rot()
    var title by remember { mutableStateOf(initial.title) }
    var message by remember { mutableStateOf(initial.message) }
    var hour by remember { mutableStateOf(initial.hour.toString()) }
    var minute by remember { mutableStateOf(initial.minute.toString().padStart(2, '0')) }
    var repeat by remember { mutableStateOf(initial.repeatKind) }
    var onceDay by remember { mutableStateOf(initial.onceDay ?: Scoring.dayKey()) }
    var days by remember { mutableStateOf(initial.weekdays.toSet()) }
    Column(
        modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("‹ Routines", color = chrome.blue, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onDismiss))
        Text("Routine", color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        TextField(title, { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth())
        TextField(message, { message = it }, label = { Text("What Rot should say") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextField(hour, { hour = it.filter(Char::isDigit).take(2) }, label = { Text("Hour") }, modifier = Modifier.weight(1f))
            TextField(minute, { minute = it.filter(Char::isDigit).take(2) }, label = { Text("Minute") }, modifier = Modifier.weight(1f))
        }
        RotRoutineRepeat.entries.forEach { kind ->
            Text(
                kind.title,
                color = if (repeat == kind) chrome.blue else chrome.ink,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { repeat = kind }.padding(vertical = 4.dp),
            )
        }
        if (repeat == RotRoutineRepeat.Custom) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..7).forEach { day ->
                    val on = day in days
                    Text(
                        RotRoutine.weekdayName(day),
                        color = if (on) chrome.blue else chrome.muted,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { days = if (on) days - day else days + day }.padding(4.dp),
                    )
                }
            }
        }
        if (repeat == RotRoutineRepeat.Once) {
            TextField(onceDay, { onceDay = it }, label = { Text("Day yyyy-MM-dd") }, modifier = Modifier.fillMaxWidth())
        }
        Text("Save", color = chrome.blue, fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
            val parsedHour = hour.toIntOrNull()?.coerceIn(0, 23) ?: return@clickable
            val parsedMinute = minute.toIntOrNull()?.coerceIn(0, 59) ?: return@clickable
            if (title.isBlank()) return@clickable
            onSave(
                initial.copy(
                    title = title.trim(),
                    message = RotRoutineChat.rotLine(message),
                    hour = parsedHour,
                    minute = parsedMinute,
                    repeatKind = repeat,
                    weekdays = days.sorted(),
                    onceDay = onceDay,
                    enabled = true,
                ),
            )
        }.padding(vertical = 8.dp))
        Text("Cancel", color = chrome.muted, modifier = Modifier.clickable(onClick = onDismiss).padding(vertical = 4.dp))
    }
}
