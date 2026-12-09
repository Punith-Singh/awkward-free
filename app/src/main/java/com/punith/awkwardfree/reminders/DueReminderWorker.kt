package com.punith.awkwardfree.reminders

import com.punith.awkwardfree.util.reportFailure

import android.Manifest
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
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.punith.awkwardfree.MainActivity
import com.punith.awkwardfree.R
import com.punith.awkwardfree.data.Store
import com.punith.awkwardfree.data.reminderHourFor
import com.punith.awkwardfree.model.materializeMonthly
import com.punith.awkwardfree.model.Due
import com.punith.awkwardfree.util.money
import com.punith.awkwardfree.data.localDataOwner
import com.punith.awkwardfree.data.localDataSelected
import com.punith.awkwardfree.data.previousLocalOwners
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.Duration
import java.util.concurrent.TimeUnit

class DueReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        if (!localDataSelected(applicationContext) && previousLocalOwners(applicationContext).isNotEmpty()) return Result.success()
        val uid = localDataOwner(applicationContext)
        val store = Store(applicationContext, uid)
        if (!store.remindersEnabled) return Result.success()
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return Result.success()
        val now = ZonedDateTime.now()
        if (outsideQuietHours(now, store.quietHoursEnabled).isAfter(now)) return Result.retry()
        val today = LocalDate.now()
        val upcoming = selectDueReminders(materializeMonthly(store.read(), today), today, store.reminderLeadDays, store.remindPayables, store.remindReceivables)
        val count = upcoming.size
        if (count == 0) return Result.success()
        val lines = upcoming.take(5).map { due ->
            val date = LocalDate.parse(due.date)
            val timing = when { date.isBefore(today) -> "overdue"; date == today -> "due today"; date == today.plusDays(1) -> "due tomorrow"; else -> "due $date" }
            (if (due.owedByMe) "You owe " else "Collect from ") + due.name + ": " + money(due.remaining().toPlainString()) + " · $timing"
        }
        val inbox = NotificationCompat.InboxStyle().setBigContentTitle("Tabs due soon or overdue")
        lines.forEach { inbox.addLine(it) }
        if (count > lines.size) inbox.setSummaryText("And ${count - lines.size} more")
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel("due_reminders", "Due date reminders", NotificationManager.IMPORTANCE_DEFAULT))
        val intent = PendingIntent.getActivity(applicationContext, 0, Intent(applicationContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = NotificationCompat.Builder(applicationContext, "due_reminders")
            .setSmallIcon(R.drawable.ic_notification).setContentTitle(if (count == 1) { if (upcoming.first().owedByMe) "Payment to make" else "Payment to collect" } else "Your payment reminders")
            .setContentText(if (count == 1) lines.first() else "You have $count tabs due soon or overdue. Open to review.")
            .setStyle(inbox).setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true).setContentIntent(intent)
        if (upcoming.size == 1) {
            val due = upcoming.first()
            fun reviewIntent(openNudge: Boolean, requestCode: Int): PendingIntent {
                val action = Intent(applicationContext, MainActivity::class.java)
                    .setAction(ACTION_REVIEW_DUE)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(EXTRA_DUE_ID, due.id)
                    .putExtra(EXTRA_OWNER_ID, uid ?: "")
                    .putExtra(EXTRA_OPEN_NUDGE, openNudge)
                return PendingIntent.getActivity(applicationContext, requestCode, action, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            }
            if (!due.owedByMe) builder.addAction(0, "Remind", reviewIntent(true, 1002))
            builder.addAction(0, "Review payment", reviewIntent(false, 1003))
        }
        val notification = builder.build()
        try { NotificationManagerCompat.from(applicationContext).notify(1001, notification) } catch (failure: SecurityException) { reportFailure("Post due reminder", failure); }
        return Result.success()
    }
}
internal fun scheduleReminders(context: Context, enabled: Boolean, replace: Boolean = false) {
    val work = WorkManager.getInstance(context)
    if (!enabled) { work.cancelUniqueWork("due_reminders"); return }
    val uid = localDataOwner(context)
    val now = ZonedDateTime.now(); var next = now.withHour(reminderHourFor(context, uid)).withMinute(0).withSecond(0).withNano(0)
    if (!next.isAfter(now)) next = next.plusDays(1)
    val delay = Duration.between(now, next).toMillis().coerceAtLeast(0)
    val request = PeriodicWorkRequestBuilder<DueReminderWorker>(24, TimeUnit.HOURS).setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
    work.enqueueUniquePeriodicWork("due_reminders", if (replace) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP, request)
}

internal fun selectDueReminders(dues: List<Due>, today: LocalDate, leadDays: Int, payables: Boolean, receivables: Boolean): List<Due> =
    dues.filter { due ->
        !due.settled && due.remaining().signum() > 0 &&
            (if (due.owedByMe) payables else receivables) &&
            runCatching { !LocalDate.parse(due.date).isAfter(today.plusDays(leadDays.coerceIn(0, 7).toLong())) }.getOrDefault(false)
    }.sortedBy { it.date }
