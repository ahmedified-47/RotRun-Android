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
import com.ahmed.rotrun.logic.Lockout
import com.ahmed.rotrun.logic.ShieldKind
import com.ahmed.rotrun.logic.ShieldPalette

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

private val FocusLounge = ShieldContent(
    RotPose.Lounge, Color(0xFF26231F), Color(0xFFE49B56),
    "Focus Mode active", "Brain's off the clock. Leave a message.", "Close",
)

private val FocusBeach = ShieldContent(
    RotPose.Beach, Color(0xFF21262A), Color(0xFF68B0DC),
    "Focus Mode active", "Gone to the beach. Back never.", "Close",
)

fun shieldContent(kind: ShieldKind, packageName: String, label: String, recoveryOn: Boolean, minutesLeft: Int? = null): ShieldContent {
    val name = InterventionCopy.displayName(label)
    return when (kind) {
        ShieldKind.Blocked -> {
            val copy = InterventionCopy.forPackage(packageName, name)
            ShieldContent(
                RotPose.Sick,
                Color(ShieldPalette.background(copy.id)),
                Color(ShieldPalette.accent(copy.id)),
                copy.headline,
                listOfNotNull(copy.body, copy.footer).joinToString("\n\n"),
                "Ask my brain",
            )
        }
        ShieldKind.Focus -> if ((packageName.hashCode() and 1) == 0) FocusLounge else FocusBeach
        ShieldKind.Lockout -> ShieldContent(
            RotPose.Dizzy, Color(0xFF231F24), Color(0xFF7C6CF2),
            "Brain Health hit 0%",
            if (recoveryOn) {
                "Your brain is fried, so $name stays locked. ${Lockout.RECOVERY_MINUTES} minutes of Focus brings it back."
            } else {
                "Your brain is fried, so $name stays locked until your Brain Health climbs back above 0%."
            },
            if (recoveryOn) "Start Focus Mode to Recover" else "Close",
            secondary = if (recoveryOn) "Close" else null,
        )
        ShieldKind.Recovering -> ShieldContent(
            RotPose.Sick, Color(0xFF1F2624), Color(0xFF4FB286),
            "Recovering…",
            "Stay off $name and your brain climbs back above 0%." + (minutesLeft?.let { "\n\n${it}m to go." } ?: ""),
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
        RotMascot(content.pose, Modifier.size(148.dp))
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
            color = Color(0xFFA6A2A4),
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
