package com.ahmed.rotrun.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.rotrun.data.FocusSession
import com.ahmed.rotrun.data.RotRunRepository
import com.ahmed.rotrun.logic.Scoring
import kotlinx.coroutines.delay

private data class FocusChoice(val label: String, val minutes: Int?)

private val focusChoices = listOf(
    FocusChoice("15m", 15),
    FocusChoice("30m", 30),
    FocusChoice("45m", 45),
    FocusChoice("60m", 60),
    FocusChoice("Open", null),
)

@Composable
fun FocusChooser(onClose: () -> Unit, repo: RotRunRepository) {
    val state by repo.state.collectAsState()
    var choice by remember { mutableStateOf(focusChoices[1]) }
    var scope by remember { mutableStateOf(if (state.premiumActive()) "all" else "brainrot") }
    var legendary by remember { mutableStateOf(false) }
    var appsOpen by remember { mutableStateOf(false) }
    val chrome = rot()
    val excluded = state.excluded.size
    val except = if (excluded == 0) "No Excluded Apps are set." else "$excluded Excluded Apps stay open."
    val premium = state.premiumActive()
    val blockStatus = when {
        scope == "all" && premium -> "Blocks every app except Excluded Apps. $except"
        scope == "all" -> "All Apps Focus is Premium. Free includes 1 blocked app."
        state.appLists.any { it.apps.isNotEmpty() } || state.blockers.any { it.apps.isNotEmpty() } ->
            "Blocks the apps on your Block list. $except"
        premium -> "No Block apps are picked, so Focus falls back to All Apps. $except"
        else -> "Pick 1 app on Block to use Focus. $except"
    }
    Column(
        Modifier.fillMaxSize().background(chrome.page).statusBarsPadding().navigationBarsPadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.End) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(chrome.card).clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = chrome.ink, modifier = Modifier.size(18.dp))
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AnimatedRotMascot(energyLevel = RotEnergyLevel.High, modifier = Modifier.size(148.dp))
            Text("Focus Mode", color = chrome.ink, fontSize = 32.sp, fontWeight = FontWeight.Bold, fontFamily = Nunito)
            Text(
                if (choice.minutes == null) "Open" else "${choice.minutes}:00",
                color = chrome.ink,
                fontSize = 44.sp,
                fontWeight = FontWeight.Black,
                fontFamily = Nunito,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                focusChoices.forEach { option ->
                    val on = option == choice
                    Text(
                        option.label,
                        color = if (on) Color.White else chrome.ink,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).clip(CircleShape)
                            .background(if (on) chrome.blue else chrome.card)
                            .clickable { choice = option }
                            .padding(vertical = 10.dp),
                    )
                }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(chrome.card)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Apps to block", color = chrome.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(if (scope == "all") "All Apps" else "Brainrot Apps", color = chrome.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    }
                    Box {
                        Box(
                            Modifier.size(28.dp).clip(CircleShape).background(chrome.inset).clickable { appsOpen = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Change apps", tint = chrome.muted, modifier = Modifier.size(18.dp))
                        }
                        DropdownMenu(expanded = appsOpen, onDismissRequest = { appsOpen = false }) {
                            DropdownMenuItem(text = { Text("All Apps") }, onClick = {
                                appsOpen = false
                                if (premium) {
                                    scope = "all"
                                } else {
                                    repo.toast(com.ahmed.rotrun.logic.BlockRules.FREE_LIMIT_MESSAGE)
                                    repo.requestPaywall()
                                }
                            })
                            DropdownMenuItem(text = { Text("Brainrot Apps") }, onClick = { scope = "brainrot"; appsOpen = false })
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(chrome.pill))
                Text(blockStatus, color = chrome.muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(chrome.pill))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Legendary Mode", color = chrome.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(if (legendary) "On" else "Off", color = chrome.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    }
                    Switch(
                        checked = legendary,
                        onCheckedChange = { legendary = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = chrome.blue, checkedThumbColor = Color.White),
                    )
                }
            }
        }
        Box(
            Modifier.padding(horizontal = 20.dp, vertical = 16.dp).fillMaxWidth().height(54.dp).clip(CircleShape).background(chrome.blue)
                .clickable {
                    val unlimited = legendary || choice.minutes == null
                    repo.startFocus(if (unlimited) null else choice.minutes, legendary, scope)
                    onClose()
                },
            contentAlignment = Alignment.Center,
        ) {
            Text("Start Focus", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        }
    }
}

@Composable
fun FocusOverlay(session: FocusSession, repo: RotRunRepository) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(session.startedAt) {
        while (true) {
            now = System.currentTimeMillis()
            repo.maybeExpireFocus()
            delay(500)
        }
    }
    val chrome = rot()
    val elapsed = ((now - session.startedAt) / 1000).coerceAtLeast(0)
    val remaining = session.targetMinutes?.let { (it * 60 - elapsed).coerceAtLeast(0) }
    val unlimited = session.targetMinutes == null || session.legendary
    Column(
        Modifier.fillMaxSize().background(chrome.page).statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        AnimatedRotMascot(energyLevel = RotEnergyLevel.High, modifier = Modifier.size(168.dp))
        Text("Focus Mode", color = chrome.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = Nunito, modifier = Modifier.padding(top = 16.dp))
        Text(
            if (session.scope == "brainrot" || !repo.state.value.premiumActive()) "Brainrot Apps are blocked" else "All Apps are blocked",
            color = chrome.muted,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            Scoring.formatClock(if (unlimited) elapsed else (remaining ?: elapsed)),
            color = chrome.ink,
            fontSize = 54.sp,
            fontWeight = FontWeight.Black,
            fontFamily = Nunito,
            modifier = Modifier.padding(top = 22.dp),
        )
        Text(if (unlimited) "As long as you can" else "Time remaining", color = chrome.muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.fillMaxWidth().height(54.dp).clip(CircleShape).background(chrome.blue).clickable { repo.endFocus() },
            contentAlignment = Alignment.Center,
        ) {
            Text("End Focus", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        }
        Spacer(Modifier.height(28.dp))
    }
}
