package com.habitchain.tracker.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.habitchain.tracker.MainActivity
import com.habitchain.tracker.R
import com.habitchain.tracker.data.Habit
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

object ReminderScheduler {

    const val CHANNEL_ID = "habit_reminders"
    private const val GUARD_WORK = "streak_guard"
    private const val GUARD_MINUTES = 21 * 60 // 9 PM evening streak check

    fun createChannel(ctx: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Habit reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "Daily habit reminders and streak-at-risk alerts" }
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun delayUntil(minutesOfDay: Int): Long {
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(minutesOfDay / 60, minutesOfDay % 60)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return Duration.between(now, next).toMillis()
    }

    private fun workName(habitId: Long) = "reminder_$habitId"

    /** Daily reminder for one habit at the time the user picked. */
    fun schedule(ctx: Context, habit: Habit) {
        val wm = WorkManager.getInstance(ctx)
        if (!habit.reminderEnabled || habit.archived) {
            wm.cancelUniqueWork(workName(habit.id)); return
        }
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delayUntil(habit.reminderMinutes), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ReminderWorker.KEY_HABIT to habit.id))
            .build()
        wm.enqueueUniquePeriodicWork(
            workName(habit.id),
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            request
        )
    }

    fun cancel(ctx: Context, habitId: Long) {
        WorkManager.getInstance(ctx).cancelUniqueWork(workName(habitId))
    }

    /** One evening check across all habits: warns when a running streak hasn't been extended today. */
    fun scheduleStreakGuard(ctx: Context) {
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delayUntil(GUARD_MINUTES), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ReminderWorker.KEY_HABIT to ReminderWorker.GUARD_ID))
            .build()
        WorkManager.getInstance(ctx)
            .enqueueUniquePeriodicWork(GUARD_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    @SuppressLint("MissingPermission")
    fun post(ctx: Context, id: Int, title: String, text: String, habitId: Long?, color: Int?) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        val intent = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (habitId != null) putExtra(MainActivity.EXTRA_HABIT_ID, habitId)
        }
        val pending = PendingIntent.getActivity(
            ctx, id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
        if (color != null) builder.setColor(color)
        try {
            NotificationManagerCompat.from(ctx).notify(id, builder.build())
        } catch (_: SecurityException) {
            // Permission was revoked; nothing to do.
        }
    }
}
