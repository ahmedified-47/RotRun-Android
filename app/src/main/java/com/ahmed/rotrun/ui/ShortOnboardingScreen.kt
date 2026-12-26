package com.ahmed.rotrun.ui

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import com.ahmed.rotrun.data.AppList
import com.ahmed.rotrun.data.DeviceAccessReader
import com.ahmed.rotrun.data.RotRunRepository
import com.ahmed.rotrun.logic.BlockRules
import com.ahmed.rotrun.logic.BrainHealthLevel
import com.ahmed.rotrun.logic.ShortOnboardingStep

@Composable
fun ShortOnboardingScreen(repo: RotRunRepository) {
    val state by repo.state.collectAsState()
    val installed by repo.installed.collectAsState()
    val access by repo.access.collectAsState()
    val step = ShortOnboardingStep.fromRaw(state.onboardingStep)
    val chrome = rot()
    val context = LocalContext.current
    var picking by remember { mutableStateOf(false) }
    var signNote by remember { mutableStateOf<String?>(null) }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        repo.refreshAccess()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { repo.refreshAccess() }
    BackHandler(enabled = state.onboardingStep > 0) { repo.back() }
    LaunchedEffect(Unit) { repo.loadInstalled() }

    Column(
        Modifier.fillMaxSize().background(chrome.page).statusBarsPadding().navigationBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (step != ShortOnboardingStep.Welcome) {
                Text("‹", color = chrome.blue, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { repo.back() })
            }
            Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(chrome.line)) {
                Box(Modifier.fillMaxWidth(step.progress()).height(6.dp).clip(CircleShape).background(chrome.blue))
            }
            Text("${step.raw + 1}/4", color = chrome.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (step) {
                ShortOnboardingStep.Welcome -> {
                    Spacer(Modifier.height(12.dp))
                    RotMascot(RotPose.Happy, Modifier.size(132.dp), animated = false)
                    Text("Meet Rot", color = chrome.ink, fontSize = 32.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
                    Text(
                        "RotRun watches the apps that pull you in, then helps you stop before your brain is fried.",
                        color = chrome.muted,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    if (repo.backend.signedIn) {
                        Text("Signed in. Your profile is ready.", color = chrome.blue, fontWeight = FontWeight.SemiBold)
                    } else {
                        PrimaryButton("Sign in with Google") {
                            val activity = context as? Activity ?: return@PrimaryButton
                            repo.backend.signIn(activity) { error ->
                                signNote = error
                                if (error.isNullOrBlank()) repo.advance()
                            }
                        }
                        Text(
                            "Not now",
                            color = chrome.muted,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 14.dp).clickable { repo.advance() },
                        )
                    }
                    if (repo.backend.signedIn) {
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton("Continue") { repo.advance() }
                    }
                    signNote?.let { Text(it, color = chrome.danger, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
                    Spacer(Modifier.height(16.dp))
                }
                ShortOnboardingStep.Permissions -> {
                    Text("Allow RotRun to help", color = chrome.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                    Text(
                        "These four permissions let Rot see usage, cover a blocked app, and send routine check-ins.",
                        color = chrome.muted,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
                    )
                    PermissionLine("Usage Access", "Brain Health and Screen Time", access.usage) {
                        DeviceAccessReader.open(context, DeviceAccessReader.usageIntent(context))
                    }
                    PermissionLine("Draw over other apps", "The block shield", access.overlay) {
                        DeviceAccessReader.open(context, DeviceAccessReader.overlayIntent(context))
                    }
                    PermissionLine("Accessibility", "Catch a blocked app as it opens", access.accessibility) {
                        DeviceAccessReader.open(context, DeviceAccessReader.accessibilityIntent())
                    }
                    PermissionLine("Notifications", "Routines and nudges", access.notifications) {
                        if (Build.VERSION.SDK_INT >= 33) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else DeviceAccessReader.open(context, DeviceAccessReader.notificationIntent(context))
                    }
                    Spacer(Modifier.weight(1f))
                    PrimaryButton("Continue") { repo.advance() }
                    Spacer(Modifier.height(16.dp))
                }
                ShortOnboardingStep.Setup -> {
                    val selected = state.appLists.firstOrNull { it.id == "list.brainmelt" }?.apps.orEmpty()
                    Text("Choose what to block", color = chrome.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                    Text(
                        "Pick the apps that distract you. The daily limit starts at ${state.goalHours} hours.",
                        color = chrome.muted,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
                    )
                    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                        if (selected.isEmpty()) {
                            item { Text("No apps yet. You can add them now or later in Block.", color = chrome.muted, modifier = Modifier.padding(vertical = 8.dp)) }
                        }
                        items(selected, key = { it.packageName }) { app ->
                            Text(app.label, color = chrome.ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                        }
                    }
                    Text(
                        if (selected.isEmpty()) "Choose apps" else "Edit apps",
                        color = chrome.blue,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 8.dp).clickable { picking = true },
                    )
                    Text("${state.goalHours} hour daily limit", color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Slider(
                        value = state.goalHours.toFloat(),
                        onValueChange = { next ->
                            val hours = next.toInt().coerceIn(1, 8)
                            repo.update { it.copy(goalHours = hours, brainHealth = BrainHealthLevel.matching(hours).label) }
                        },
                        valueRange = 1f..8f,
                        steps = 6,
                        colors = SliderDefaults.colors(thumbColor = chrome.blue, activeTrackColor = chrome.blue),
                    )
                    PrimaryButton("Continue") { repo.advance() }
                    Spacer(Modifier.height(16.dp))
                    if (picking) {
                        AppPickerDialog(
                            apps = installed,
                            selected = selected,
                            onDismiss = { picking = false },
                            onSave = { chosen ->
                                repo.update { current ->
                                    val lists = current.appLists.ifEmpty { listOf(AppList("list.brainmelt", "RotRun Apps")) }.map { list ->
                                        if (list.id == "list.brainmelt") list.copy(apps = chosen) else list
                                    }
                                    current.copy(
                                        appLists = lists,
                                        blockers = current.blockers.map { if (it.id == "brick") it.copy(apps = chosen) else it },
                                    )
                                }
                                picking = false
                            },
                            exceedsCap = { proposed -> repo.wouldExceedFreeCap(proposed, exceptBlocker = "brick", exceptList = "list.brainmelt") },
                            onUpgrade = {
                                picking = false
                                repo.toast(BlockRules.FREE_LIMIT_MESSAGE)
                                if (com.ahmed.rotrun.logic.ShortOnboarding.freeLimitOpensPaywall()) repo.requestPaywall()
                            },
                        )
                    }
                }
                ShortOnboardingStep.Ready -> {
                    Spacer(Modifier.height(12.dp))
                    RotMascot(RotPose.Cheer, Modifier.size(132.dp), animated = false)
                    Text("You're set", color = chrome.ink, fontSize = 32.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
                    Text(
                        "Daily limit ${state.goalHours} hours. Standard Dialogue stays on. You can change apps, limits, and permissions later.",
                        color = chrome.muted,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    PrimaryButton("Start RotRun") { repo.finishOnboarding() }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun PermissionLine(title: String, detail: String, on: Boolean, open: () -> Unit) {
    val chrome = rot()
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(18.dp)).background(chrome.card).clickable(onClick = open).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = chrome.ink, fontWeight = FontWeight.Bold)
            Text(detail, color = chrome.muted, fontSize = 13.sp)
        }
        Text(if (on) "On" else "Allow", color = if (on) chrome.green else chrome.blue, fontWeight = FontWeight.Bold)
    }
}
