package com.ahmed.rotrun.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.rotrun.logic.InterventionCopy
import com.ahmed.rotrun.logic.ShieldKind
import com.ahmed.rotrun.logic.ShieldMascotRotation
import com.ahmed.rotrun.logic.ShieldPresentation

/** Everything a shield needs to draw. Built by the overlay and the in-app fallback alike. */
data class ShieldContent(
    val pose: RotPose,
    val background: Color,
    val accent: Color,
    val title: String,
    val body: String,
    val action: String,
    val secondary: String? = null,
)

fun shieldContent(kind: ShieldKind, packageName: String, label: String, recoveryOn: Boolean, minutesLeft: Int? = null): ShieldContent {
    val name = InterventionCopy.displayName(label)
    return when (kind) {
        ShieldKind.Blocked -> {
            val beat = ShieldPresentation.beatFor(packageName, kind) ?: ShieldMascotRotation.beats.first()
            ShieldContent(
                beat.pose,
                Color(0xFF282325),
                Color(beat.button),
                ShieldMascotRotation.filled(beat.title, name),
                ShieldMascotRotation.filled(beat.subtitle, name),
                "Ask my brain",
            )
        }
        ShieldKind.Focus, ShieldKind.Recovering -> {
            val beach = (packageName.hashCode() and 1) != 0
            val remaining = minutesLeft?.takeIf { it > 0 }?.let { "${it}m left" }
            ShieldContent(
                if (beach) RotPose.Beach else RotPose.Lounge,
                if (beach) Color(0xFF21262A) else Color(0xFF26231F),
                if (beach) Color(0xFF68B0DC) else Color(0xFFE49B56),
                "Focus Mode Active",
                listOfNotNull("Stay locked in — no bypasses during Focus Mode.", remaining).joinToString("\n\n"),
                "Close",
            )
        }
        ShieldKind.Lockout -> ShieldContent(
            RotPose.Dizzy,
            Color(0xFF1C1A1B),
            Color(0xFF55505A),
            "Hard Lockout Active",
            "Brain Health at 0%.\n\nYour brain is fried for today. Blocked apps stay locked until tomorrow.",
            "Close",
        )
    }
}

@Composable
fun ShieldScreen(content: ShieldContent, onAction: () -> Unit, onSecondary: () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().background(content.background).statusBarsPadding().navigationBarsPadding().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        RotMascot(content.pose, Modifier.size(148.dp), animated = false)
        Text(
            content.title,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 18.dp),
        )
        Text(
            content.body,
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 20.sp,
            lineHeight = 27.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 20.dp),
        )
        Spacer(Modifier.weight(1.3f))
        Box(
            Modifier.fillMaxWidth().height(58.dp).clip(CircleShape).background(content.accent).clickable(onClick = onAction),
            contentAlignment = Alignment.Center,
        ) {
            Text(content.action, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        if (content.secondary != null) {
            Text(
                content.secondary,
                color = Color.White.copy(alpha = 0.7f),
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.padding(top = 14.dp).clickable(onClick = onSecondary).padding(8.dp),
            )
        }
        Spacer(Modifier.height(20.dp))
    }
}
