package com.ahmed.rotrun

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.ahmed.rotrun.data.RotRunGraph
import com.ahmed.rotrun.data.RotRunRepository
import com.ahmed.rotrun.ui.InterventionFlow
import com.ahmed.rotrun.ui.RotRunRoot
import com.ahmed.rotrun.ui.RotRunTheme
import com.ahmed.rotrun.watch.AskBrainLaunch
import com.ahmed.rotrun.watch.ShieldSession

class RotRunApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val repository = RotRunRepository(this)
        RotRunGraph.repo = repository
        repository.onLaunch()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        enableEdgeToEdge()
        if (RotRunGraph.ready()) RotRunGraph.repo.attach(this)
        handle(intent)
        setContent { RotRunTheme { RotRunRoot(RotRunGraph.repo) } }
    }

    override fun onResume() {
        super.onResume()
        if (RotRunGraph.ready()) RotRunGraph.repo.attach(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun openHeldIntervention() {
        val held = ShieldSession.chatPackage() ?: return
        AskBrainLaunch.cancel(this)
        if (RotRunGraph.ready()) RotRunGraph.repo.requestAskIntervention(held, ShieldSession.chatLabel())
    }

    private fun handle(intent: Intent?) {
        if (intent?.getBooleanExtra(com.ahmed.rotrun.watch.GatePrompt.EXTRA, false) == true) {
            intent.removeExtra(com.ahmed.rotrun.watch.GatePrompt.EXTRA)
            if (RotRunGraph.ready()) RotRunGraph.repo.requestAccessGate()
        }
        if (intent?.getBooleanExtra(AskBrainLaunch.EXTRA_OPEN_CHAT, false) == true) {
            val held = intent.getStringExtra(AskBrainLaunch.EXTRA_HELD_PACKAGE).orEmpty()
            val label = intent.getStringExtra(AskBrainLaunch.EXTRA_HELD_LABEL).orEmpty()
            if (held.isNotBlank()) ShieldSession.holdForChat(held, label.ifBlank { ShieldSession.chatLabel() })
            AskBrainLaunch.cancel(this)
            intent.removeExtra(AskBrainLaunch.EXTRA_OPEN_CHAT)
            openHeldIntervention()
        }
        val uri = intent?.data ?: return
        if (uri.scheme != "rotrun") return
        val repo = RotRunGraph.repo
        when (uri.host) {
            "blocked" -> openIntervention(uri.getQueryParameter("app") ?: "this app", "style")
            "focus" -> when {
                uri.getQueryParameter("end") == "1" -> repo.endFocus()
                uri.getQueryParameter("minutes") != null -> {
                    val minutes = uri.getQueryParameter("minutes")?.toIntOrNull() ?: 30
                    repo.startFocus(minutes, false, "all")
                }
                else -> repo.requestFocusChooser()
            }
            "bailout" -> repo.noteBailout(uri.getQueryParameter("from") ?: "a friend")
            "audioslap" -> repo.noteAudioSlap(uri.getQueryParameter("from") ?: "a friend")
            "duel" -> repo.pinDuel(uri.getQueryParameter("vs") ?: "a friend")
        }
    }

    private fun openIntervention(appName: String, mode: String) {
        startActivity(
            Intent(this, InterventionActivity::class.java)
                .putExtra(InterventionActivity.EXTRA_APP, appName)
                .putExtra(InterventionActivity.EXTRA_MODE, mode),
        )
    }
}

class InterventionActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mode = intent.getStringExtra(EXTRA_MODE) ?: "style"
        if (mode == "shield") {
            finish()
            return
        }
        enableEdgeToEdge()
        val appName = intent.getStringExtra(EXTRA_APP) ?: "this app"
        val packageName = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        val token = intent.getLongExtra(EXTRA_TOKEN, 0L).takeIf { it != 0L } ?: System.currentTimeMillis().also {
            intent.putExtra(EXTRA_TOKEN, it)
        }
        approvedUnlock = false
        com.ahmed.rotrun.watch.AskBrainLaunch.cancel(this)
        if (packageName.isNotBlank()) {
            showingPackage = packageName
            com.ahmed.rotrun.watch.ShieldSession.hold(packageName)
            com.ahmed.rotrun.watch.BlockAccessibilityService.dismiss()
            com.ahmed.rotrun.watch.BlockWatchService.dismiss()
        }
        RotRunGraph.repo.chargeAskBrain(token)
        setContent {
            RotRunTheme {
            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                InterventionFlow(
                    appName = appName,
                    startMode = mode,
                    packageName = packageName,
                    repo = RotRunGraph.repo,
                    onDismiss = { goHome() },
                    onUnlock = { minutes ->
                        if (!com.ahmed.rotrun.watch.ShieldExit.grantsUnlock(approved = true) || !RotRunGraph.repo.grantUnlock(minutes)) {
                            RotRunGraph.repo.toast("Unlock waits until Focus ends")
                        } else {
                            approvedUnlock = true
                            com.ahmed.rotrun.watch.ShieldSession.markOpened(packageName)
                            com.ahmed.rotrun.watch.BlockAccessibilityService.dismiss()
                            com.ahmed.rotrun.watch.BlockWatchService.dismiss()
                            packageManager.getLaunchIntentForPackage(packageName)?.let { launch ->
                                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { startActivity(launch) }
                            }
                        }
                        finish()
                    },
                )
            }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if ((intent.getStringExtra(EXTRA_MODE) ?: "style") == "shield") finish()
    }

    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) return
        if ((intent.getStringExtra(EXTRA_MODE) ?: "style") == "shield") return
        if (!com.ahmed.rotrun.watch.ShieldExit.grantsUnlock(approvedUnlock)) abandon()
    }

    override fun onDestroy() {
        if ((intent.getStringExtra(EXTRA_MODE) ?: "style") == "shield") {
            super.onDestroy()
            return
        }
        val packageName = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        if (showingPackage == packageName) showingPackage = null
        if (!com.ahmed.rotrun.watch.ShieldExit.grantsUnlock(approvedUnlock)) {
            abandon()
        }
        super.onDestroy()
    }

    /** Home, recents, back, or process teardown. No unlock, and the cover is drawn again. */
    private fun abandon() {
        if (abandoned) return
        abandoned = true
        val packageName = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        if (!com.ahmed.rotrun.watch.ShieldSession.openedInto(packageName)) {
            com.ahmed.rotrun.watch.ShieldSession.release()
        }
        if (RotRunGraph.ready()) RotRunGraph.repo.clearAskIntervention()
        com.ahmed.rotrun.watch.BlockAccessibilityService.recheck()
        com.ahmed.rotrun.watch.BlockWatchService.recheck()
    }

    private fun goHome() {
        val blocked = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        if (RotRunGraph.ready()) RotRunGraph.repo.clearAskIntervention()
        val sent = com.ahmed.rotrun.watch.BlockAccessibilityService.declineAndGoHome(blocked) ||
            com.ahmed.rotrun.watch.BlockWatchService.declineAndGoHome(blocked)
        if (!sent) {
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        finish()
    }

    companion object {
        const val EXTRA_APP = "app"
        const val EXTRA_PACKAGE = "package"
        const val EXTRA_MODE = "mode"
        const val EXTRA_TOKEN = "token"

        @Volatile
        var showingPackage: String? = null
    }

    private var approvedUnlock = false
    private var abandoned = false
}
