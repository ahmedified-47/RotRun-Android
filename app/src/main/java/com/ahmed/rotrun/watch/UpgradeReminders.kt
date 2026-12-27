package com.ahmed.rotrun.watch

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.ahmed.rotrun.MainActivity
import com.ahmed.rotrun.R
import com.ahmed.rotrun.data.RotRunGraph
import com.ahmed.rotrun.data.SavedState
import com.ahmed.rotrun.logic.PaywallGate
import java.util.Calendar

/**
 * One note a day at 19:00 from Rot for people who are not on Premium.
 * There is no Settings toggle. Scheduling never asks for notification permission.
 */
object UpgradeReminders {
    const val EXTRA_PAYWALL = "openPaywall"
    const val TITLE = "Rot"
    const val BODY = "It's Rot. Free chats run out after three a day. Premium is how I stay with you."
    const val NOTIFICATION_ID = 77
    private const val channel = "rotrun.upgrade"
    private const val prefsName = "rotrun.flags"
    private const val flagKey = "upgrade"

    /** Free users get these notes while the paywall is on. Premium users never do. */
    fun scheduled(state: SavedState, paywall: Boolean = PaywallGate.shows): Boolean =
        scheduled(premium = state.premiumActive(), paywall = paywall)

    fun scheduled(premium: Boolean, paywall: Boolean = PaywallGate.shows): Boolean =
        paywall && !premium

    fun opensPaywall(intent: Intent?): Boolean =
        intent?.getBooleanExtra(EXTRA_PAYWALL, false) == true

    fun consumePaywallTap(intent: Intent?, requestPaywall: () -> Unit): Boolean {
        if (!opensPaywall(intent)) return false
        requestPaywall()
        intent?.removeExtra(EXTRA_PAYWALL)
        return true
    }

    fun tapIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_PAYWALL, true)
        }

    fun sync(context: Context, state: SavedState) {
        val due = scheduled(state)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = alarmPending(context)
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit()
            .putBoolean(flagKey, due)
            .apply()
        if (!due) {
            runCatching { alarm.cancel(pending) }
            manager.cancel(NOTIFICATION_ID)
            return
        }
        if (Build.VERSION.SDK_INT >= 26 && manager.getNotificationChannel(channel) == null) {
            manager.createNotificationChannel(NotificationChannel(channel, "Rot", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 19)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        runCatching { alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pending) }
    }

    fun deliver(context: Context, state: SavedState? = liveState()) {
        val due = when {
            state != null -> scheduled(state)
            else -> context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).getBoolean(flagKey, false) && PaywallGate.shows
        }
        if (!due) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.cancel(NOTIFICATION_ID)
            return
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26 && manager.getNotificationChannel(channel) == null) {
            manager.createNotificationChannel(NotificationChannel(channel, "Rot", NotificationManager.IMPORTANCE_DEFAULT))
        }
        if (notificationsAllowed(context)) {
            val tap = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                tapIntent(context),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_stat_rot)
                .setContentTitle(TITLE)
                .setContentText(BODY)
                .setStyle(NotificationCompat.BigTextStyle().bigText(BODY))
                .setContentIntent(tap)
                .setAutoCancel(true)
                .build()
            manager.notify(NOTIFICATION_ID, notification)
        }
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val next = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 19)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        runCatching { alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, alarmPending(context)) }
    }

    private fun liveState(): SavedState? =
        if (RotRunGraph.ready()) RotRunGraph.repo.state.value else null

    private fun notificationsAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 33) return true
        return ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun alarmPending(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            NOTIFICATION_ID,
            Intent(context, UpgradeReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}

class UpgradeReminderReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        UpgradeReminders.deliver(context)
    }
}
