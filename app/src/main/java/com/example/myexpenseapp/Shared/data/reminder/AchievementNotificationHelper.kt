package com.example.myexpenseapp.data.reminder

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.util.Log
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.graphics.BitmapFactory
import androidx.core.app.NotificationCompat
import com.example.myexpenseapp.MainActivity
import com.example.myexpenseapp.R
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.repository.ExpenseRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object AchievementNotificationHelper {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private val delivery=Mutex()
    private const val PREFS="finance_notification_delivery_v2"

    /** Apply the app name and icon to a notification. */
    internal fun withMooOnBranding(context:Context,notification:Notification):Notification =
        Notification.Builder.recoverBuilder(context,notification)
            .setSmallIcon(R.drawable.moo_on_logo)
            .setLargeIcon(BitmapFactory.decodeResource(context.resources,R.drawable.moo_on_logo,
                BitmapFactory.Options().apply {inSampleSize=8}))
            .setOnlyAlertOnce(true).build()

    /** Update already displayed finance notices without generating another reminder or alert. */
    @Suppress("DEPRECATION")
    fun refreshNotificationBranding(context:Context) {
        try {
            val manager=context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.activeNotifications.filter {
                it.tag?.startsWith("finance:")==true && it.notification.icon!=R.drawable.moo_on_logo
            }.forEach {active->
                manager.notify(active.tag,active.id,withMooOnBranding(context,active.notification))
            }
        } catch(error:RuntimeException) {
            Log.w("MooOnNotifications","Could not update notification artwork",error)
        }
    }

    /** Check for finance notices after saving a transaction. */
    fun onTransactionSaved(context:Context,repository:ExpenseRepository,transaction:Transaction) {
        refresh(context,repository,transaction.userId,transaction.id)
    }
    /** Refresh the user's finance notifications. */
    fun refresh(context:Context,repository:ExpenseRepository,userId:Long,transactionId:Long?=null) {
        val app=context.applicationContext
        scope.launch {
            try {
                repository.checkFinanceAchievements(transactionId)
                deliverPending(app,repository,userId)
            } catch(cancelled:CancellationException) {throw cancelled}
            catch(_:Exception) { /* Saving money must not depend on notification delivery. */ }
        }
    }
    /** Display finance notices waiting on the server. */
    suspend fun deliverPending(context:Context,repository:ExpenseRepository,userId:Long)=delivery.withLock {
        val preferences=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
        repository.getUserNotifications(userId).filter {
            !it.isRead && it.eventKey!=null && !it.isAdoptedFinanceNotice() &&
                it.type in setOf("BUDGET_REACHED","SAVINGS_GOAL_REACHED","BILL_REMINDER")
        }.forEach {notice->
            val key="${userId}:${notice.id}"
            if(!preferences.getBoolean(key,false) && showNotification(context,notice)) {
                preferences.edit().putBoolean(key,true).commit()
            }
        }
    }
    private fun showNotification(context:Context,notice:UserNotification):Boolean {
        if(Build.VERSION.SDK_INT>=33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return false
        val manager=context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val bill=notice.type=="BILL_REMINDER"
        val channelId=if(bill)"recurring_bill_reminders" else "finance_achievements"
        val text=notificationCopy(notice,AppSettings.currentLanguage)
        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.O)manager.createNotificationChannel(NotificationChannel(
            channelId,if(bill)AppSettings.tr("Bill reminders","账单提醒") else AppSettings.tr("Budget and savings goals","预算与储蓄目标"),
            NotificationManager.IMPORTANCE_DEFAULT))
        val id=notice.id.hashCode()
        val launch=Intent(context,MainActivity::class.java).apply {flags=Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP}
        val intent=PendingIntent.getActivity(context,id,launch,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return try {
            manager.notify("finance:${notice.userId}",id,NotificationCompat.Builder(context,channelId).setSmallIcon(R.drawable.moo_on_logo)
                .setLargeIcon(BitmapFactory.decodeResource(context.resources,R.drawable.moo_on_logo,
                    BitmapFactory.Options().apply {inSampleSize=8}))
                .setContentTitle(text.title).setContentText(text.message).setStyle(NotificationCompat.BigTextStyle().bigText(text.message))
                .setContentIntent(intent).setAutoCancel(true).setOnlyAlertOnce(true).setPriority(NotificationCompat.PRIORITY_DEFAULT).build())
            true
        } catch(_:SecurityException) {false}
    }
}
