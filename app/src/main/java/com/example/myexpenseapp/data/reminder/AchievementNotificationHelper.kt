package com.example.myexpenseapp.data.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.myexpenseapp.MainActivity
import com.example.myexpenseapp.R
import com.example.myexpenseapp.data.entity.Budget
import com.example.myexpenseapp.data.entity.SavingsGoal
import com.example.myexpenseapp.data.entity.Transaction
import com.example.myexpenseapp.data.entity.TransactionType
import com.example.myexpenseapp.data.entity.UserNotification
import com.example.myexpenseapp.data.repository.ExpenseRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object AchievementNotificationHelper {
    private const val CHANNEL_ID = "finance_achievements"
    private const val CHANNEL_NAME = "Budget and savings goals"
    private const val PREFS_NAME = "finance_achievement_notifications"
    private val lock = Any()

    fun onExpenseAdded(context: Context, repository: ExpenseRepository, transaction: Transaction) {
        if (transaction.type != TransactionType.EXPENSE) return
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val budgets = repository.getBudgetsByUser(transaction.userId)
                val transactions = repository.getTransactionsByUser(transaction.userId)
                val preferences = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

                budgets.forEach { budget ->
                    if (transaction.date !in budget.startDate..budget.endDate) return@forEach
                    if (budget.categoryId != null && budget.categoryId != transaction.categoryId) return@forEach

                    val spent = transactions.asSequence()
                        .filter { it.type == TransactionType.EXPENSE }
                        .filter { it.date in budget.startDate..budget.endDate }
                        .filter { budget.categoryId == null || it.categoryId == budget.categoryId }
                        .sumOf { it.amount }
                    val spentBeforeThisTransaction = (spent - transaction.amount).coerceAtLeast(0.0)
                    val preferenceKey = budgetKey(budget)

                    val shouldNotify = synchronized(lock) {
                        if (spentBeforeThisTransaction < budget.amount &&
                            spent >= budget.amount &&
                            !preferences.getBoolean(preferenceKey, false)
                        ) {
                            preferences.edit().putBoolean(preferenceKey, true).apply()
                            true
                        } else {
                            false
                        }
                    }
                    if (shouldNotify) {
                        try {
                            val title = "Budget reached"
                            val message = "You've reached your ${budgetName(budget, repository)} budget."
                            val inserted = repository.insertNotification(
                                UserNotification(
                                    userId = transaction.userId,
                                    type = "BUDGET_REACHED",
                                    title = title,
                                    message = message
                                )
                            )
                            if (inserted > 0L) {
                                showNotification(
                                    appContext,
                                    notificationId = 1_000_000 + budget.id.toInt(),
                                    title = title,
                                    message = message
                                )
                            } else {
                                preferences.edit().putBoolean(preferenceKey, false).apply()
                            }
                        } catch (exception: Exception) {
                            preferences.edit().putBoolean(preferenceKey, false).apply()
                            throw exception
                        }
                    }
                }
            } catch (_: Exception) {
                // Keep transaction saving independent from notification delivery.
            }
        }
    }

    fun onSavingsGoalUpdated(context: Context, oldGoal: SavingsGoal, newGoal: SavingsGoal) {
        if (oldGoal.currentAmount >= oldGoal.targetAmount ||
            newGoal.currentAmount < newGoal.targetAmount
        ) return

        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val preferences = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val preferenceKey = "goal_reached_${newGoal.id}"
            val shouldNotify = synchronized(lock) {
                if (preferences.getBoolean(preferenceKey, false)) {
                    false
                } else {
                    preferences.edit().putBoolean(preferenceKey, true).apply()
                    true
                }
            }
            if (shouldNotify) {
                try {
                    val title = "Savings goal achieved 🎉"
                    val message = "You've reached your \"${newGoal.name}\" savings goal."
                    val inserted = ExpenseRepository.getInstance(appContext).insertNotification(
                        UserNotification(
                            userId = newGoal.userId,
                            type = "SAVINGS_GOAL_REACHED",
                            title = title,
                            message = message
                        )
                    )
                    if (inserted > 0L) {
                        showNotification(
                            appContext,
                            notificationId = 2_000_000 + newGoal.id.toInt(),
                            title = title,
                            message = message
                        )
                    } else {
                        preferences.edit().putBoolean(preferenceKey, false).apply()
                    }
                } catch (_: Exception) {
                    preferences.edit().putBoolean(preferenceKey, false).apply()
                }
            }
        }
    }

    private fun budgetKey(budget: Budget): String =
        "budget_reached_${budget.id}_${budget.startDate}_${budget.endDate}"

    private suspend fun budgetName(budget: Budget, repository: ExpenseRepository): String {
        val categoryId = budget.categoryId ?: return "monthly"
        return repository.getCategoryById(categoryId)?.name ?: "category"
    }

    private fun showNotification(
        context: Context,
        notificationId: Int,
        title: String,
        message: String
    ): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT)
            )
        }

        return try {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentIntent = PendingIntent.getActivity(
                context,
                notificationId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(message)
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
            manager.notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}