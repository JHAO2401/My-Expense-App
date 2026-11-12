package com.example.myexpenseapp.data.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.Manifest
import android.content.BroadcastReceiver
import android.content.pm.PackageManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.myexpenseapp.MainActivity
import com.example.myexpenseapp.R
import com.example.myexpenseapp.data.entity.CycleType
import com.example.myexpenseapp.data.entity.RecurringBill
import com.example.myexpenseapp.data.entity.UserNotification
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.repository.ExpenseRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Calendar

object BillReminderScheduler {
    const val ACTION_REMIND = "com.example.myexpenseapp.action.BILL_REMINDER"
    const val EXTRA_BILL_ID = "bill_id"
    const val EXTRA_USER_ID = "user_id"
    private const val CHANNEL_ID = "recurring_bill_reminders"

    fun schedule(context: Context, bill: RecurringBill) {
        if (!bill.isActive || bill.id <= 0L || !AppSettings.isBillReminderEnabled(context, bill.userId)) {
            cancel(context, bill.id)
            return
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            bill.nextDueDate,
            pendingIntent(context, bill)
        )
    }

    fun cancel(context: Context, billId: Long) {
        if (billId <= 0L) return
        val intent = Intent(context, Receiver::class.java).setAction(ACTION_REMIND)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            billId.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun pendingIntent(context: Context, bill: RecurringBill): PendingIntent {
        val intent = Intent(context, Receiver::class.java)
            .setAction(ACTION_REMIND)
            .putExtra(EXTRA_BILL_ID, bill.id)
            .putExtra(EXTRA_USER_ID, bill.userId)
        return PendingIntent.getBroadcast(
            context,
            bill.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun nextOccurrence(bill: RecurringBill, afterTime: Long = System.currentTimeMillis()): Long {
        var nextTime = bill.nextDueDate
        do {
            val calendar = Calendar.getInstance().apply { timeInMillis = nextTime }
            when (bill.cycleType) {
                CycleType.DAILY -> calendar.add(Calendar.DAY_OF_YEAR, 1)
                CycleType.WEEKLY -> calendar.add(Calendar.DAY_OF_YEAR, 7)
                CycleType.MONTHLY -> {
                    val desiredDay = bill.dayOfMonth.coerceIn(1, 31)
                    calendar.set(Calendar.DAY_OF_MONTH, 1)
                    calendar.add(Calendar.MONTH, 1)
                    calendar.set(Calendar.DAY_OF_MONTH, desiredDay.coerceAtMost(calendar.getActualMaximum(Calendar.DAY_OF_MONTH)))
                }
            }
            nextTime = calendar.timeInMillis
        } while (nextTime <= afterTime)
        return nextTime
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Bill reminders", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
    }

    private fun showNotification(context: Context, bill: RecurringBill) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            bill.id.toInt(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("${bill.avatar}  ${bill.name}")
            .setContentText("Your recurring bill reminder is due.")
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .notify(bill.id.toInt(), notification)
    }

    private suspend fun rescheduleAll(context: Context, repository: ExpenseRepository) {
        repository.getAllUsers().forEach { user ->
            repository.getBillsByUser(user.id).filter { it.isActive }.forEach { bill ->
                schedule(context, bill)
            }
        }
    }

    class Receiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            val pendingResult = goAsync()
            val appContext = context.applicationContext
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    val repository = ExpenseRepository.getInstance(appContext)
                    if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
                        rescheduleAll(appContext, repository)
                    } else if (intent?.action == ACTION_REMIND) {
                        val billId = intent.getLongExtra(EXTRA_BILL_ID, 0L)
                        val userId = intent.getLongExtra(EXTRA_USER_ID, 0L)
                        val bill = repository.getBillsByUser(userId).firstOrNull { it.id == billId }
                        if (bill != null && bill.isActive && AppSettings.isBillReminderEnabled(appContext, userId)) {
                            repository.insertNotification(
                                UserNotification(
                                    userId = userId,
                                    type = "BILL_REMINDER",
                                    title = bill.name,
                                    message = "Your bill reminder is due."
                                )
                            )
                            try {
                                showNotification(appContext, bill)
                            } catch (_: SecurityException) {
                                // Notification permission may have been denied; keep the recurring schedule.
                            }
                            val nextBill = bill.copy(nextDueDate = nextOccurrence(bill))
                            repository.updateBill(nextBill)
                            schedule(appContext, nextBill)
                        }
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
