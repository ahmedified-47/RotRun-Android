package com.ahmed.rotrun.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.rotrun.R
import com.ahmed.rotrun.data.AppList
import com.ahmed.rotrun.data.Blocker
import com.ahmed.rotrun.data.DeviceAccess
import com.ahmed.rotrun.data.DeviceAccessReader
import com.ahmed.rotrun.data.RotRunRepository
import com.ahmed.rotrun.data.SavedState
import com.ahmed.rotrun.data.TrackedApp
import com.ahmed.rotrun.logic.BlockRules
import com.ahmed.rotrun.logic.BlockerPreset
import com.ahmed.rotrun.logic.Lockout
import com.ahmed.rotrun.logic.Presets
import com.ahmed.rotrun.logic.Scoring
import java.time.ZonedDateTime

data class BlockColors(
    val page: Color,
    val card: Color,
    val edge: Color,
    val inset: Color,
    val ink: Color,
    val muted: Color,
    val section: Color,
    val pill: Color,
)

object BlockInk {
    val Page = Color(0xFFF5F5F7)
    val Light = BlockColors(
        page = Page,
        card = Color.White,
        edge = Color(0xFFD5D5DB),
        inset = Color(0xFFF4F4F6),
        ink = Color(0xFF1C1C22),
        muted = Color(0xFF8E8C99),
        section = Color(0xFF6E6B80),
        pill = Color(0xFFE4E4E9),
    )
    val Blue = Color(0xFF3B82F6)
    val BlueLip = Color(0xFF2763C9)
}

@Composable
fun blockColors(): BlockColors {
    val chrome = rot()
    if (!chrome.dark) return BlockInk.Light
    return BlockColors(
        page = chrome.page,
        card = chrome.card,
        edge = Color.Black.copy(alpha = 0.45f),
        inset = chrome.inset,
        ink = chrome.ink,
        muted = chrome.muted,
        section = chrome.muted,
        pill = chrome.pill,
    )
}

/** White card with the heavy grey lip along the bottom edge. */
@Composable
fun LipCard(modifier: Modifier = Modifier, radius: Dp = 26.dp, face: Color? = null, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val ink = blockColors()
    val shape = RoundedCornerShape(radius)
    Box(modifier.fillMaxWidth().clip(shape).background(ink.edge).padding(bottom = 5.dp)) {
        Column(
            Modifier.fillMaxWidth().clip(shape).background(face ?: ink.card)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
            content = content,
        )
    }
}

@Composable
fun BlockScreen(state: SavedState, installed: List<TrackedApp>, repo: RotRunRepository) {
    var editing by remember { mutableStateOf<Blocker?>(null) }
    var editingList by remember { mutableStateOf<AppList?>(null) }
    var listsOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<Blocker?>(null) }
    val ink = blockColors()
    val context = LocalContext.current
    val access by repo.access.collectAsState()
    var disclose by remember { mutableStateOf(false) }
    var pickBrick by remember { mutableStateOf(false) }
    val brick = state.blockers.firstOrNull { it.id == "brick" }
    LaunchedEffect(editing?.id, editingList?.id, pickBrick) {
        if (editing != null || editingList != null || pickBrick) repo.loadInstalled()
    }
    val scheduled = state.blockers.filter { it.id != "brick" }
    val now = ZonedDateTime.now()
    val nowMillis = System.currentTimeMillis()
    Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Block", fontSize = 34.sp, fontWeight = FontWeight.Black, fontFamily = Nunito, color = ink.ink)
            Text(
                "+ Add Blocker",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier.clip(CircleShape).background(BlockInk.Blue).clickable {
                    editing = Blocker(id = "new-${System.currentTimeMillis()}", name = "New Blocker", mode = "allDay")
                }.padding(horizontal = 14.dp, vertical = 9.dp),
            )
        }
        val missing = !access.usage || !access.accessibility && !access.overlay
        if (missing || !access.notifications || !access.batteryUnrestricted) {
            BlockingAccess(access, onUsage = {
                DeviceAccessReader.open(context, DeviceAccessReader.usageIntent(context))
            }, onAccessibility = { disclose = true }, onNotifications = {
                DeviceAccessReader.open(context, DeviceAccessReader.notificationIntent(context))
            }, onOverlay = {
                DeviceAccessReader.open(context, DeviceAccessReader.overlayIntent(context))
            }, onBattery = {
                DeviceAccessReader.open(context, DeviceAccessReader.batteryIntent(context))
            })
        }
        Spacer(Modifier.height(14.dp))
        if (brick != null) {
            BlockerCard(brick, state, now, nowMillis, onClick = { editing = brick }, onList = { listsOpen = true })
        } else {
            LipCard(onClick = { repo.loadInstalled(); pickBrick = true }) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Glyph.Padlock)
                    Column(Modifier.padding(start = 14.dp).weight(1f)) {
                        Text("Choose apps to block", color = ink.ink, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        Text("Your brain picks, the shield holds", color = ink.muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text("›", color = ink.muted, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        scheduled.forEach { blocker ->
            Spacer(Modifier.height(14.dp))
            BlockerCard(blocker, state, now, nowMillis, onClick = { editing = blocker }, onList = { listsOpen = true })
        }
        BlockSection("Presets for you")
        Row(
            Modifier.padding(horizontal = 0.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Presets.catalog.forEach { preset ->
                PresetCard(preset) {
                    editing = Blocker(
                        id = "preset:${preset.title}",
                        name = preset.title,
                        mode = preset.mode,
                        startHour = preset.start,
                        endHour = preset.end,
                        limitMinutes = preset.limitMinutes,
                        days = preset.days,
                    )
                }
            }
        }
        BlockSection("App Lists")
        state.appLists.forEachIndexed { index, list ->
            if (index > 0) Spacer(Modifier.height(12.dp))
            LipCard(onClick = { editingList = list }) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    Text(list.name, color = ink.ink, fontWeight = FontWeight.Bold, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    AppStrip(list.apps, Modifier.padding(top = 10.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().clip(CircleShape).background(ink.edge).padding(bottom = 4.dp)) {
            Row(
                Modifier.fillMaxWidth().clip(CircleShape).background(ink.pill).clickable {
                    val n = state.appLists.size + 1
                    editingList = AppList(id = "list.$n", name = if (n == 1) "RotRun Apps" else "RotRun Apps $n")
                }.padding(vertical = 15.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(20.dp).clip(CircleShape).background(ink.section), contentAlignment = Alignment.Center) {
                    Text("+", color = ink.pill, fontWeight = FontWeight.Black, fontSize = 16.sp, lineHeight = 16.sp)
                }
                Text("Add List", color = ink.section, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(start = 10.dp))
            }
        }
        Spacer(Modifier.height(18.dp))
        BlockSection("At 0% Brain Health")
        LipCard {
            LockoutRow(
                "0% Hard Lockout",
                "When Brain Health hits 0%, blocked apps stay locked. No Ask my brain, no temporary unlocks.",
                state.zeroLockout,
                enabled = true,
            ) { repo.setZeroLockout(it) }
            Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(ink.inset))
            LockoutRow(
                "Focus Mode Recovery",
                "Finish ${Lockout.RECOVERY_MINUTES} minutes of Focus Mode to earn +${Lockout.RECOVERY_XP} XP, lift Brain Health above 0% and unlock.",
                state.focusRecovery && state.zeroLockout,
                enabled = state.zeroLockout,
            ) { repo.setFocusRecovery(it) }
        }
    }
    if (disclose) {
        AlertDialog(
            onDismissRequest = { disclose = false },
            title = { Text("Accessibility") },
            text = { Text(stringResource(R.string.accessibility_disclosure)) },
            confirmButton = {
                TextButton(onClick = {
                    disclose = false
                    DeviceAccessReader.open(context, DeviceAccessReader.accessibilityIntent())
                }) { Text("Open settings") }
            },
            dismissButton = { TextButton(onClick = { disclose = false }) { Text("Not now") } },
        )
    }
    if (pickBrick) {
        val current = brick ?: Blocker(id = "brick", name = "Brick Mode", mode = "allDay")
        AppPickerDialog(
            apps = installed,
            selected = current.apps,
            onDismiss = { pickBrick = false },
            onSave = { chosen ->
                if (repo.saveBlocker(current.copy(apps = chosen))) pickBrick = false
            },
            exceedsCap = { proposed -> repo.wouldExceedFreeCap(proposed, exceptBlocker = current.id, exceptList = current.appListId) },
            onUpgrade = {
                pickBrick = false
                editing = null
                repo.toast(BlockRules.FREE_LIMIT_MESSAGE)
                repo.requestPaywall()
            },
        )
    }
    if (listsOpen) {
        BottomSheet(onDismiss = { listsOpen = false }) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
                Text("App Lists", color = ink.ink, fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                state.appLists.forEach { list ->
                    Column(
                        Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(ink.inset).clickable {
                            listsOpen = false
                            editingList = list
                        }.padding(16.dp),
                    ) {
                        Text(list.name, color = ink.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        AppStrip(list.apps, Modifier.padding(top = 8.dp))
                    }
                }
                Text(
                    "+ Add List",
                    color = ink.section,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp).fillMaxWidth().clip(CircleShape).background(ink.pill).clickable {
                        listsOpen = false
                        val n = state.appLists.size + 1
                        editingList = AppList(id = "list.$n", name = if (n == 1) "RotRun Apps" else "RotRun Apps $n")
                    }.padding(vertical = 14.dp),
                )
            }
        }
    }
    editing?.let { draft ->
        BlockerEditor(
            draft,
            installed,
            listName(state, draft),
            onDismiss = { editing = null },
            onSave = { blocker ->
                val saved = repo.saveBlocker(blocker)
                if (saved) editing = null
                saved
            },
            onDelete = { confirmDelete = it },
            exceedsCap = { proposed, exceptBlocker, exceptList -> repo.wouldExceedFreeCap(proposed, exceptBlocker, exceptList) },
            onUpgrade = {
                editing = null
                repo.toast(BlockRules.FREE_LIMIT_MESSAGE)
                repo.requestPaywall()
            },
        )
    }
    editingList?.let { list ->
        ListEditor(
            list,
            installed,
            onDismiss = { editingList = null },
            exceedsCap = { proposed -> repo.wouldExceedFreeCap(proposed, exceptList = list.id) },
            onUpgrade = {
                editingList = null
                repo.toast(BlockRules.FREE_LIMIT_MESSAGE)
                repo.requestPaywall()
            },
        ) { list ->
            val saved = repo.saveList(list)
            if (saved) editingList = null
            saved
        }
    }
    confirmDelete?.let { blocker ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete this blocker?") },
            confirmButton = {
                TextButton(onClick = { repo.deleteBlocker(blocker.id); confirmDelete = null; editing = null }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } },
        )
    }
}

private fun listName(state: SavedState, blocker: Blocker): String =
    state.appLists.firstOrNull { it.id == blocker.appListId }?.name ?: "RotRun Apps"

@Composable
private fun BlockSection(title: String) {
    Text(
        title,
        color = blockColors().section,
        fontWeight = FontWeight.Black,
        fontFamily = Nunito,
        fontSize = 22.sp,
        modifier = Modifier.padding(top = 26.dp, bottom = 12.dp),
    )
}

@Composable
private fun IconBadge(glyph: Glyph, size: Dp = 60.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(blockColors().inset), contentAlignment = Alignment.Center) {
        CartoonIcon(glyph, Modifier.size(size * 0.52f))
    }
}

/** Up to four app tiles, then a "+N" chip for the rest. */
@Composable
fun AppStrip(apps: List<TrackedApp>, modifier: Modifier = Modifier, tile: Dp = 36.dp) {
    val ink = blockColors()
    if (apps.isEmpty()) {
        Text("No apps yet", color = ink.muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = modifier)
        return
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        apps.take(4).forEach { app -> IconTile(app.packageName, app.label, tile) }
        if (apps.size > 4) {
            Box(Modifier.size(tile).clip(RoundedCornerShape(8.dp)).background(ink.pill), contentAlignment = Alignment.Center) {
                Text("+${apps.size - 4}", color = ink.muted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

private fun glyphFor(blocker: Blocker): Glyph {
    val name = blocker.name.lowercase()
    return when {
        "work" in name || "study" in name -> Glyph.Gear
        "bed" in name || "sleep" in name || "night" in name || "wind" in name -> Glyph.Moon
        "morning" in name -> Glyph.Sun
        "grass" in name || "outside" in name -> Glyph.Leaf
        blocker.mode == "dailyLimit" -> Glyph.Phone
        blocker.mode == "allDay" -> Glyph.Padlock
        else -> Glyph.Calendar
    }
}

private enum class Status { Active, Break, Today, Later }

@Composable
private fun BlockerCard(blocker: Blocker, state: SavedState, now: ZonedDateTime, nowMillis: Long, onClick: () -> Unit, onList: () -> Unit) {
    val ink = blockColors()
    val subtitle = when (blocker.mode) {
        "schedule" -> "${Scoring.hourLabel(blocker.startHour)} - ${Scoring.hourLabel(blocker.endHour)}"
        "dailyLimit" -> "Limit: ${blocker.limitMinutes} min · ${Scoring.daysLabel(blocker.days)}"
        else -> "All Day · ${Scoring.daysLabel(blocker.days)}"
    }
    val covering = blocker.apps.isNotEmpty() &&
        BlockRules.covers(if (blocker.mode == "schedule") "schedule" else "allDay", blocker.days.toSet(), blocker.startHour, blocker.endHour, now)
    val status = when {
        covering && nowMillis < state.unlockUntil -> Status.Break
        covering && blocker.mode != "dailyLimit" -> Status.Active
        BlockRules.dayIndex(now) in blocker.days -> Status.Today
        else -> Status.Later
    }
    LipCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (blocker.name.contains("work", ignoreCase = true) || blocker.name.contains("study", ignoreCase = true)) {
                Box(Modifier.size(60.dp).clip(CircleShape).background(ink.inset), contentAlignment = Alignment.Center) {
                    RotMascot(RotPose.Work, Modifier.size(58.dp))
                }
            } else {
                IconBadge(glyphFor(blocker))
            }
            Column(Modifier.padding(start = 14.dp).weight(1f)) {
                Text(blocker.name, color = ink.ink, fontWeight = FontWeight.Bold, fontSize = 21.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = ink.muted, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            StatusPill(status, state.unlockUntil - nowMillis)
        }
        Row(
            Modifier.padding(14.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(ink.inset).clickable(onClick = onList)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                listName(state, blocker),
                color = ink.section,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                maxLines = 2,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            AppStrip(blocker.apps, tile = 34.dp)
        }
    }
}

@Composable
private fun StatusPill(status: Status, breakLeft: Long) {
    val ink = blockColors()
    val (bg, fg, label) = when (status) {
        Status.Active -> Triple(Color(0xFFDDF4E2), Color(0xFF2E9E50), "Active")
        Status.Break -> Triple(Color(0xFFFBEFCB), Color(0xFFB7791F), "Break · ${breakLabel(breakLeft)}")
        Status.Today -> Triple(ink.inset, ink.section, "Today")
        Status.Later -> Triple(ink.inset, ink.muted, "Later")
    }
    Row(
        Modifier.clip(CircleShape).background(bg).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(14.dp)) {
            val w = 1.6.dp.toPx()
            when (status) {
                Status.Active -> drawCircle(fg, size.minDimension * 0.3f)
                Status.Break -> {
                    drawLine(fg, Offset(size.width * 0.34f, size.height * 0.2f), Offset(size.width * 0.34f, size.height * 0.8f), w * 1.4f, StrokeCap.Round)
                    drawLine(fg, Offset(size.width * 0.66f, size.height * 0.2f), Offset(size.width * 0.66f, size.height * 0.8f), w * 1.4f, StrokeCap.Round)
                }
                else -> {
                    drawCircle(fg, size.minDimension / 2 - w, style = Stroke(w))
                    drawLine(fg, center, Offset(center.x, size.height * 0.26f), w, StrokeCap.Round)
                    drawLine(fg, center, Offset(size.width * 0.7f, center.y), w, StrokeCap.Round)
                }
            }
        }
        Text(label, color = fg, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(start = 6.dp))
    }
}

private fun breakLabel(millis: Long): String {
    val minutes = (millis / 60_000L).coerceAtLeast(0) + 1
    return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
}

private data class PresetLook(val top: Color, val bottom: Color, val hill: Color, val chip: Color, val pose: RotPose)

private fun presetLook(title: String): PresetLook = when (title) {
    "Daily Limit" -> PresetLook(Color(0xFFE3C3E4), Color(0xFFD9AFDB), Color(0xFFEBD2EC), Color(0x1F5A2A5E), RotPose.PhoneSad)
    "Bedtime" -> PresetLook(Color(0xFFC2D1E4), Color(0xFFB2C6E0), Color(0xFFD2DEEC), Color(0x1F27405E), RotPose.Sleeping)
    "Touch Grass" -> PresetLook(Color(0xFFC7E2BF), Color(0xFFB7DBAE), Color(0xFFD8EDD2), Color(0x1F2F5A27), RotPose.Grass)
    "Evening Wind Down" -> PresetLook(Color(0xFFF2D2BE), Color(0xFFEBC1A8), Color(0xFFF6E0D2), Color(0x1F6A3A1E), RotPose.Breathing)
    "Mindful Morning" -> PresetLook(Color(0xFFF3E3B5), Color(0xFFEDD898), Color(0xFFF7ECCB), Color(0x1F6A5414), RotPose.Happy)
    else -> PresetLook(Color(0xFFCDE0E8), Color(0xFFBBD4E0), Color(0xFFDCEAF0), Color(0x1F1E4A5A), RotPose.Neutral)
}

@Composable
private fun PresetCard(preset: BlockerPreset, onClick: () -> Unit) {
    val look = presetLook(preset.title)
    Box(
        Modifier.width(206.dp).height(236.dp).clip(RoundedCornerShape(26.dp))
            .background(Brush.verticalGradient(listOf(look.top, look.bottom))).clickable(onClick = onClick),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val y = size.height * 0.36f
            val hill = Path().apply {
                moveTo(0f, y + size.height * 0.05f)
                quadraticTo(size.width * 0.5f, y - size.height * 0.07f, size.width, y + size.height * 0.03f)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(hill, Brush.verticalGradient(listOf(look.hill, look.bottom), startY = y, endY = size.height))
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            RotMascot(look.pose, Modifier.size(width = 148.dp, height = 112.dp).offset(y = (-6).dp))
            Text(preset.title, fontWeight = FontWeight.Black, fontFamily = Nunito, fontSize = 19.sp, color = Color(0xFF1C1C22), maxLines = 1)
            Text(
                preset.subtitle,
                color = Color(0xFF1C1C22).copy(alpha = 0.55f),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                modifier = Modifier.padding(top = 2.dp),
            )
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                preset.tags.forEach { tag ->
                    Text(
                        tag,
                        color = Color(0xFF1C1C22).copy(alpha = 0.78f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.clip(CircleShape).background(look.chip).padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun BlockingAccess(
    access: DeviceAccess,
    onUsage: () -> Unit,
    onAccessibility: () -> Unit,
    onNotifications: () -> Unit,
    onOverlay: () -> Unit,
    onBattery: () -> Unit,
) {
    val ink = blockColors()
    LipCard(Modifier.padding(top = 12.dp)) {
        AccessRow("Usage Access", "Which app is open, today’s time, and daily limits.", access.usage, onUsage)
        Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(ink.inset))
        AccessRow("Accessibility", "Shows the Rot shield over apps you chose. RotRun does not read what you type.", access.accessibility, onAccessibility)
        Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(ink.inset))
        AccessRow("Notifications", "The shield can still open if the overlay is off.", access.notifications, onNotifications)
        Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(ink.inset))
        AccessRow("Display over other apps", "Fallback shield when Accessibility is off.", access.overlay, onOverlay)
        Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(ink.inset))
        AccessRow("Battery", "Keep blocking after a restart and when RotRun is swiped away.", access.batteryUnrestricted, onBattery)
    }
}

@Composable
private fun LockoutRow(title: String, detail: String, on: Boolean, enabled: Boolean, change: (Boolean) -> Unit) {
    val ink = blockColors()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).clickable(enabled = enabled) { change(!on) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = if (enabled) ink.ink else ink.muted, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(detail, color = ink.muted, fontSize = 13.sp)
        }
        Text(if (on) "On" else "Off", color = if (on) Color(0xFF2E9E50) else ink.muted, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AccessRow(title: String, detail: String, granted: Boolean, onClick: () -> Unit) {
    val ink = blockColors()
    val chrome = rot()
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = ink.ink, fontWeight = FontWeight.Bold)
            Text(detail, color = ink.muted, fontSize = 12.sp)
        }
        Text(if (granted) "On" else "Off", color = if (granted) chrome.green else chrome.danger, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BlockerEditor(
    initial: Blocker,
    installed: List<TrackedApp>,
    listName: String,
    onDismiss: () -> Unit,
    onSave: (Blocker) -> Boolean,
    onDelete: (Blocker) -> Unit,
    exceedsCap: (Set<String>, String?, String?) -> Boolean,
    onUpgrade: () -> Unit,
) {
    var draft by remember(initial.id) { mutableStateOf(initial) }
    var picking by remember { mutableStateOf(false) }
    val chrome = rot()
    BottomSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(Color(0xFFD6E4FF)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = Color(0xFF5B6CFF), modifier = Modifier.size(32.dp))
            }
            BasicTextField(
                value = draft.name,
                onValueChange = { draft = draft.copy(name = it) },
                textStyle = TextStyle(color = chrome.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(chrome.inset).padding(16.dp),
            )
            Row(Modifier.padding(vertical = 14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("allDay" to "All Day", "schedule" to "Schedule", "dailyLimit" to "Daily Limit").forEach { (mode, label) ->
                    val on = draft.mode == mode
                    Text(
                        label,
                        color = if (on) Color.White else chrome.muted,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(CircleShape).background(if (on) chrome.blue else Color.Transparent).clickable {
                            if (mode == draft.mode) return@clickable
                            val stash = draft.modeApps + (draft.mode to draft.apps)
                            draft = draft.copy(mode = mode, apps = stash[mode].orEmpty(), modeApps = stash)
                        }.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
            Text("Blocked Apps", color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.fillMaxWidth())
            Text("Used for ${modeLabel(draft.mode)}. Each mode keeps its own list.", color = chrome.muted, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 8.dp))
            Text(listName, color = chrome.muted, fontSize = 13.sp, modifier = Modifier.fillMaxWidth())
            if (draft.apps.isEmpty()) {
                Text("No apps yet. Add the ones that rot your brain.", color = chrome.muted, fontSize = 15.sp, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            }
            AppRemoveGrid(draft.apps) { app ->
                draft = draft.copy(apps = draft.apps.filterNot { it.packageName == app.packageName })
            }
            Box(
                Modifier.padding(top = 8.dp).fillMaxWidth().height(56.dp).clip(CircleShape).background(BlockInk.Blue).clickable { picking = true },
                contentAlignment = Alignment.Center,
            ) {
                Text("Add More Apps", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            }
            if (draft.mode == "schedule") {
                Text("Timeframe", color = chrome.ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp).fillMaxWidth())
                Row(Modifier.padding(top = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(Scoring.hourLabel(draft.startHour), color = chrome.ink, modifier = Modifier.chip().clickable { draft = draft.copy(startHour = (draft.startHour + 1) % 24) })
                    Text(Scoring.hourLabel(draft.endHour), color = chrome.ink, modifier = Modifier.chip().clickable { draft = draft.copy(endHour = (draft.endHour + 1) % 24) })
                }
            }
            if (draft.mode == "dailyLimit") {
                Text("${draft.limitMinutes} min a day, then blocked", color = chrome.ink, modifier = Modifier.padding(top = 12.dp).fillMaxWidth())
                Row(Modifier.padding(top = 8.dp)) {
                    Text("−", color = chrome.ink, modifier = Modifier.chip().clickable { draft = draft.copy(limitMinutes = (draft.limitMinutes - 5).coerceIn(5, 240)) })
                    Text("+", color = chrome.ink, modifier = Modifier.padding(start = 8.dp).chip().clickable { draft = draft.copy(limitMinutes = (draft.limitMinutes + 5).coerceIn(5, 240)) })
                }
            }
            Text("Active Days", color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(top = 16.dp).fillMaxWidth())
            Row(Modifier.padding(top = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("Weekdays" to (1..5).toList(), "Weekends" to listOf(0, 6), "All" to (0..6).toList()).forEach { (label, days) ->
                    val on = draft.days == days
                    Text(
                        label,
                        color = if (on) Color.White else chrome.muted,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(CircleShape).background(if (on) chrome.blue else Color.Transparent).clickable { draft = draft.copy(days = days) }.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
            Row(Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa").forEachIndexed { index, label ->
                    val on = index in draft.days
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(if (on) chrome.blue else chrome.inset).clickable {
                            val days = if (on) draft.days - index else (draft.days + index).sorted()
                            draft = draft.copy(days = days)
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, color = if (on) Color.White else chrome.ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
            PrimaryButton("Save Changes") { onSave(draft.copy(modeApps = draft.modeApps + (draft.mode to draft.apps))) }
            Text(
                if (draft.mode == "schedule") "Delete Schedule" else "Delete Block",
                color = chrome.danger,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 16.dp, bottom = 12.dp).clickable { onDelete(draft) },
            )
        }
    }
    if (picking) {
        val reserved = draft.modeApps.filterKeys { it != draft.mode }.values.flatten().map { it.packageName }.toSet()
        AppPickerDialog(
            apps = installed,
            selected = draft.apps,
            onDismiss = { picking = false },
            onSave = { chosen ->
                val next = draft.copy(apps = chosen, modeApps = draft.modeApps + (draft.mode to chosen))
                draft = next
                if (onSave(next)) picking = false
            },
            exceedsCap = { proposed ->
                exceedsCap(proposed + reserved, draft.id, if (draft.id == "brick") draft.appListId else null)
            },
            onUpgrade = {
                picking = false
                onUpgrade()
            },
        )
    }
}

@Composable
private fun ListEditor(
    initial: AppList,
    installed: List<TrackedApp>,
    onDismiss: () -> Unit,
    exceedsCap: (Set<String>) -> Boolean,
    onUpgrade: () -> Unit,
    onSave: (AppList) -> Boolean,
) {
    var draft by remember(initial.id) { mutableStateOf(initial) }
    var picking by remember { mutableStateOf(false) }
    val close = {
        if (draft == initial || !onSave(draft)) onDismiss()
    }
    BottomSheet(onDismiss = close) {
        EditListSheet(draft, onRename = { draft = draft.copy(name = it) }, onClear = { draft = draft.copy(apps = emptyList()) }, onRemove = { app ->
            draft = draft.copy(apps = draft.apps.filterNot { it.packageName == app.packageName })
        }, onAdd = { picking = true })
    }
    if (picking) {
        AppPickerDialog(
            apps = installed,
            selected = draft.apps,
            onDismiss = { picking = false },
            onSave = { chosen ->
                draft = draft.copy(apps = chosen)
                picking = false
            },
            exceedsCap = exceedsCap,
            onUpgrade = { picking = false; onUpgrade() },
        )
    }
}

/** Sheet body: name field, a three-column grid of apps with remove badges, and a sticky add button. */
@Composable
fun EditListSheet(draft: AppList, onRename: (String) -> Unit, onClear: () -> Unit, onRemove: (TrackedApp) -> Unit, onAdd: () -> Unit) {
    val ink = blockColors()
    val field = if (rot().dark) ink.inset else Color(0xFFF4F4F6)
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 14.dp, bottom = 110.dp)) {
            Text("Edit List", color = ink.ink, fontWeight = FontWeight.Bold, fontSize = 26.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text("List Name", color = ink.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.padding(top = 22.dp))
            BasicTextField(
                value = draft.name,
                onValueChange = onRename,
                singleLine = true,
                textStyle = TextStyle(color = ink.ink.copy(alpha = 0.8f), fontSize = 18.sp),
                modifier = Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(field).padding(horizontal = 16.dp, vertical = 16.dp),
            )
            Row(Modifier.padding(top = 22.dp, bottom = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Apps (${draft.apps.size})", color = ink.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                if (draft.apps.isNotEmpty()) {
                    Text("Clear All", color = Color(0xFFE5483E), fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.clip(CircleShape).clickable(onClick = onClear).padding(4.dp))
                }
            }
            if (draft.apps.isEmpty()) {
                Text("No apps yet. Add the ones that rot your brain.", color = ink.muted, fontSize = 15.sp, modifier = Modifier.padding(vertical = 12.dp))
            }
            draft.apps.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { app -> AppCell(app, field, Modifier.weight(1f)) { onRemove(app) } }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp)) {
            Box(Modifier.fillMaxWidth().height(60.dp)) {
                Box(Modifier.fillMaxWidth().height(56.dp).offset(y = 4.dp).clip(CircleShape).background(BlockInk.BlueLip))
                Box(
                    Modifier.fillMaxWidth().height(56.dp).clip(CircleShape).background(BlockInk.Blue).clickable(onClick = onAdd),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Add More Apps", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                }
            }
        }
    }
}

@Composable
fun AppRemoveGrid(apps: List<TrackedApp>, onRemove: (TrackedApp) -> Unit) {
    val field = if (rot().dark) blockColors().inset else Color(0xFFF4F4F6)
    apps.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            row.forEach { app -> AppCell(app, field, Modifier.weight(1f)) { onRemove(app) } }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun AppCell(app: TrackedApp, face: Color, modifier: Modifier, onRemove: () -> Unit) {
    Box(modifier.height(144.dp).clip(RoundedCornerShape(18.dp)).background(face)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(10.dp))
            IconTile(app.packageName, app.label, 46.dp)
            Spacer(Modifier.weight(1f))
            Text(
                app.label,
                color = blockColors().ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(6.dp).size(26.dp).clip(CircleShape).background(Color(0xFFA8A8AE)).clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.width(12.dp).height(2.5.dp).clip(CircleShape).background(Color.White))
        }
    }
}

private fun modeLabel(mode: String) = when (mode) {
    "schedule" -> "Schedule"
    "dailyLimit" -> "Daily Limit"
    else -> "All Day"
}

@Composable
private fun Modifier.chip(): Modifier {
    val chrome = rot()
    return this.then(
        Modifier.clip(RoundedCornerShape(12.dp)).background(chrome.inset).padding(horizontal = 12.dp, vertical = 8.dp),
    )
}
