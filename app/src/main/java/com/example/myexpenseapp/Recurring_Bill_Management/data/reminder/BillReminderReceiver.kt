package com.example.myexpenseapp.data.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.myexpenseapp.data.entity.RecurringBill
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.data.remote.SupabaseAuthRepository
import com.example.myexpenseapp.data.remote.SupabaseClientProvider
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.*

object BillReminderScheduler {
    const val ACTION_REMIND="com.example.myexpenseapp.action.BILL_REMINDER"
    const val EXTRA_BILL_ID="bill_id"
    const val EXTRA_USER_ID="user_id"

    /** Schedule the next bill reminder. */
    fun schedule(context:Context,bill:RecurringBill) {
        if(!bill.isActive || bill.id<=0) {cancel(context,bill.id);return}
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,bill.nextDueDate.coerceAtLeast(System.currentTimeMillis()+1000),pendingIntent(context,bill))
    }
    /** Cancel the scheduled reminder for this bill. */
    fun cancel(context:Context,billId:Long) {
        if(billId<=0)return
        val intent=Intent(context,Receiver::class.java).setAction(ACTION_REMIND)
        val alarm=PendingIntent.getBroadcast(context,billId.toInt(),intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE) ?: return
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(alarm);alarm.cancel()
    }
    private fun pendingIntent(context:Context,bill:RecurringBill)=PendingIntent.getBroadcast(
        context,bill.id.toInt(),Intent(context,Receiver::class.java).setAction(ACTION_REMIND)
            .putExtra(EXTRA_BILL_ID,bill.id).putExtra(EXTRA_USER_ID,bill.userId),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** The server claims the occurrence and saves its notice in the same transaction. */
    suspend fun refreshSchedule(context:Context,repository:ExpenseRepository,bill:RecurringBill):RecurringBill? {
        val now=System.currentTimeMillis()
        if(!bill.isActive || bill.nextDueDate>now) {schedule(context,bill);return bill}
        val advanced=repository.advanceBillReminder(bill,now)
        val current=advanced ?: repository.getBillsByUser(bill.userId).firstOrNull {it.id==bill.id}
        if(current==null)cancel(context,bill.id) else schedule(context,current)
        if(advanced!=null)AchievementNotificationHelper.deliverPending(context,repository,bill.userId)
        return current
    }
    private fun retry(context:Context,billId:Long,userId:Long) {
        if(billId<=0)return
        val intent=Intent(context,Receiver::class.java).setAction(ACTION_REMIND)
            .putExtra(EXTRA_BILL_ID,billId).putExtra(EXTRA_USER_ID,userId)
        val alarm=PendingIntent.getBroadcast(context,billId.toInt(),intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+10*60_000,alarm)
    }
    /** Receive bill reminders and device restart events. */
    class Receiver:BroadcastReceiver() {
        /** Handle a scheduled reminder or device restart. */
        override fun onReceive(context:Context,intent:Intent?) {
            val pending=goAsync();val app=context.applicationContext
            CoroutineScope(SupervisorJob()+Dispatchers.IO).launch {
                try {
                    AppSettings.init(app)
                    val repository=ExpenseRepository.getInstance(app)
                    SupabaseClientProvider.client.auth.awaitInitialization()
                    if(intent?.action==Intent.ACTION_BOOT_COMPLETED) {
                        val user=SupabaseAuthRepository.currentAppUser()
                        if(user!=null)repository.getBillsByUser(user.id).forEach {refreshSchedule(app,repository,it)}
                    } else if(intent?.action==ACTION_REMIND) {
                        val billId=intent.getLongExtra(EXTRA_BILL_ID,0)
                        val userId=intent.getLongExtra(EXTRA_USER_ID,0)
                        val bill=repository.getBillsByUser(userId).firstOrNull {it.id==billId}
                        if(bill==null)cancel(app,billId) else refreshSchedule(app,repository,bill)
                    }
                } catch(cancelled:CancellationException) {throw cancelled}
                catch(error:Exception) {
                    Log.w("BillReminder","Could not refresh the bill reminder",error)
                    if(intent?.action==ACTION_REMIND)retry(app,intent.getLongExtra(EXTRA_BILL_ID,0),intent.getLongExtra(EXTRA_USER_ID,0))
                } finally {pending.finish()}
            }
        }
    }
}
