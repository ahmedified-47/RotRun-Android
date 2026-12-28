package com.ahmed.rotrun.ui

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.BitmapFactory
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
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
import com.ahmed.rotrun.data.DeviceAccessReader
import com.ahmed.rotrun.data.RotRunRepository
import com.ahmed.rotrun.data.UiPulse
import com.ahmed.rotrun.logic.BlockRules
import com.ahmed.rotrun.logic.BrainHealthLevel
import com.ahmed.rotrun.logic.OfferQuotes
import com.ahmed.rotrun.logic.PaywallGate
import com.ahmed.rotrun.logic.PlayCatalog
import com.ahmed.rotrun.logic.Products
import com.ahmed.rotrun.logic.ProfilePhoto
import com.ahmed.rotrun.logic.ShortOnboardingStep
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    var upgrade by remember { mutableStateOf(false) }
    var seenPaywallRequests by remember { mutableStateOf(0) }
    var plan by remember { mutableStateOf(Products.YEARLY) }
    val catalogStatus by PlayCatalog.status.collectAsState()
    val plans by PlayCatalog.plans.collectAsState()
    val screenTwo = OfferQuotes.screenTwoGate(catalogStatus, plans)
    val paywallRequests by repo.paywallRequests.collectAsState()
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        repo.refreshAccess()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { repo.refreshAccess() }
    BackHandler(enabled = upgrade || state.onboardingStep > 0) {
        when {
            upgrade -> upgrade = false
            step == ShortOnboardingStep.OneTimeOffer -> repo.back()
            else -> repo.back()
        }
    }
    LaunchedEffect(Unit) { repo.loadInstalled() }
    LaunchedEffect(step, screenTwo) {
        if (step == ShortOnboardingStep.OneTimeOffer && screenTwo == OfferQuotes.ScreenTwoGate.Skip) {
            repo.leaveOnboardingOffer()
        }
    }
    LaunchedEffect(Unit) {
        repo.pulses.collect { pulse ->
            if (pulse == UiPulse.OpenPaywall) upgrade = true
        }
    }
    LaunchedEffect(paywallRequests) {
        if (paywallRequests > seenPaywallRequests) {
            upgrade = true
            seenPaywallRequests = paywallRequests
        }
    }

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize().background(chrome.page).statusBarsPadding().navigationBarsPadding(),
    ) {
        if (!step.isPaywall()) {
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
                Text("${step.raw + 1}/${ShortOnboardingStep.Ready.raw + 1}", color = chrome.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = if (step.isPaywall()) 0.dp else 22.dp),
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
                ShortOnboardingStep.Profile -> {
                    SignupProfileStep(repo) { repo.advance() }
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
                                val brick = state.blockers.firstOrNull { it.id == "brick" }
                                    ?: com.ahmed.rotrun.data.Blocker(id = "brick", name = "Brick Mode", mode = "allDay")
                                if (repo.saveBlocker(brick.copy(apps = chosen))) picking = false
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
                    PrimaryButton("Start RotRun") { repo.advance() }
                    Spacer(Modifier.height(16.dp))
                }
                ShortOnboardingStep.GetAccess -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    GetAccessPaywall(
                        state = state,
                        showClose = true,
                        showDiscountLink = screenTwo != OfferQuotes.ScreenTwoGate.Skip,
                        onClose = { repo.declineOnboardingAccess() },
                        onDiscount = { repo.declineOnboardingAccess() },
                        onPurchase = repo::purchase,
                        onRestore = repo::restore,
                        selected = plan,
                        onSelect = { plan = it },
                    )
                }
                ShortOnboardingStep.OneTimeOffer -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    OneTimeOffer(
                        onRedeem = { repo.purchase(Products.YEARLY70) },
                        onOther = { repo.back() },
                        showClose = true,
                        onClose = { repo.leaveOnboardingOffer() },
                    )
                }
            }
        }
    }
    if (upgrade && PaywallGate.shows && !state.premiumActive()) {
        Column(Modifier.fillMaxSize().background(rot().page).statusBarsPadding().verticalScroll(rememberScrollState())) {
            GetAccessPaywall(
                state = state,
                showClose = true,
                showDiscountLink = false,
                onClose = { upgrade = false },
                onDiscount = { upgrade = false },
                onPurchase = repo::purchase,
                onRestore = repo::restore,
                selected = plan,
                onSelect = { plan = it },
            )
        }
    }
    }
}

@Composable
private fun SignupProfileStep(repo: RotRunRepository, onSaved: () -> Unit) {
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Your name on the board", color = chrome.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
        Text(
            if (board != null) "Shown as your first name and last initial, like $board. You can change it later on the leaderboard."
            else "Add your name and a photo. They show on the leaderboard. You can change them later by tapping your row.",
            color = chrome.muted,
            fontSize = 15.sp,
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
            if (local != null) {
                Image(local.asImageBitmap(), contentDescription = "Your photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Text("Add photo", color = chrome.muted, fontWeight = FontWeight.SemiBold)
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
        Spacer(Modifier.height(16.dp))
        PrimaryButton(if (saving) "Saving…" else "Continue", enabled = !saving && board != null) {
            saving = true
            CoroutineScope(Dispatchers.IO).launch {
                val error = repo.backend.saveProfile(given, family, jpeg)
                withContext(Dispatchers.Main) {
                    saving = false
                    if (error == null) onSaved() else message = error
                }
            }
        }
        Spacer(Modifier.height(16.dp))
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
