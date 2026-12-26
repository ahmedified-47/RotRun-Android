package com.ahmed.rotrun.watch

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.ahmed.rotrun.MainActivity
import com.ahmed.rotrun.R
import com.ahmed.rotrun.data.RoutineStore
import com.ahmed.rotrun.logic.RotRoutine
import com.ahmed.rotrun.logic.RotRoutineSchedule
import java.time.LocalDateTime

object RotRoutineAlarms {
    const val EXTRA_ID = "rotRoutineId"
    const val EXTRA_MESSAGE = "rotRoutineMessage"
    private const val CHANNEL = "rotrun.routines"

    fun notificationsAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 33) return true
        return ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    fun rescheduleAll(context: Context) {
        RoutineStore.load(context).forEach { schedule(context, it) }
    }

    fun schedule(context: Context, routine: RotRoutine) {
        cancel(context, routine.id)
        val at = RotRoutineSchedule.nextTrigger(routine, LocalDateTime.now()) ?: return
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = pending(context, routine)
        val exact = Build.VERSION.SDK_INT < 31 || runCatching { alarm.canScheduleExactAlarms() }.getOrDefault(false)
        val scheduled = exact && runCatching {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }.isSuccess
        if (!scheduled) {
            runCatching { alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending) }
        }
    }

    fun cancel(context: Context, id: String) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        runCatching {
            alarm.cancel(pending(context, RotRoutine(id = id, title = "", message = "", hour = 0, minute = 0, repeatKind = com.ahmed.rotrun.logic.RotRoutineRepeat.Daily)))
        }
    }

    fun deliver(context: Context, id: String, message: String) {
        if (message.isBlank()) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26 && manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "Rot routines", NotificationManager.IMPORTANCE_HIGH))
        }
        if (!notificationsAllowed(context)) return
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_ID, id)
            putExtra(EXTRA_MESSAGE, message)
        }
        val pending = PendingIntent.getActivity(context, id.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_rot)
            .setContentTitle("Rot")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        manager.notify(id.hashCode(), notification)
    }

    private fun pending(context: Context, routine: RotRoutine): PendingIntent {
        val intent = Intent(context, RotRoutineReceiver::class.java)
            .putExtra(EXTRA_ID, routine.id)
            .putExtra(EXTRA_MESSAGE, routine.message)
        return PendingIntent.getBroadcast(
            context,
            routine.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

class RotRoutineReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val id = intent?.getStringExtra(RotRoutineAlarms.EXTRA_ID).orEmpty()
        val routine = RoutineStore.load(context).firstOrNull { it.id == id } ?: return
        if (!routine.enabled) return
        RotRoutineAlarms.deliver(context, routine.id, routine.message)
        if (com.ahmed.rotrun.data.RotRunGraph.ready()) {
            com.ahmed.rotrun.data.RotRunGraph.repo.recordRoutine(routine.message)
        }
        if (routine.repeatKind != com.ahmed.rotrun.logic.RotRoutineRepeat.Once) {
            RotRoutineAlarms.schedule(context, routine)
        } else {
            RoutineStore.upsert(context, routine.copy(enabled = false))
        }
    }
}
