package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myexpenseapp.R
import com.example.myexpenseapp.ui.components.MooOnLaunchTag
import com.example.myexpenseapp.ui.components.showMooOnLaunchOverlay
import com.example.myexpenseapp.ui.theme.LightColorScheme
import com.example.myexpenseapp.ui.theme.MooOnCream
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class MooOnBrandingRegressionTest {
    @Test fun appNameIconAndTransparentLogoArePackagedWithTheCreamBackground() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val info=context.applicationInfo
        assertEquals("Moo On",context.packageManager.getApplicationLabel(info).toString())
        assertEquals(R.mipmap.moo_on_launcher,info.icon)
        assertTrue(ContextCompat.getDrawable(context,info.icon) is AdaptiveIconDrawable)
        assertEquals(MooOnCream,LightColorScheme.background)
        val logo=BitmapFactory.decodeResource(context.resources,R.drawable.moo_on_logo)
        try {
            assertTrue(logo.width>=1024)
            assertEquals(logo.width,logo.height)
            assertEquals(0,android.graphics.Color.alpha(logo.getPixel(0,0)))
            assertTrue(android.graphics.Color.alpha(logo.getPixel(logo.width/2,logo.height/2))>0)
        } finally {logo.recycle()}
        // Android rasterizes splash artwork into pixel-sized buffers, independent of screen density.
        // Its outer edges must stay transparent so the mascot and wordmark are never cut off.
        for (size in listOf(192,288)) {
            val mark=ContextCompat.getDrawable(context,R.drawable.moo_on_splash_mark)!!
            val buffer=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888)
            try {
                mark.setBounds(0,0,size,size)
                mark.draw(Canvas(buffer))
                for (pixel in 0 until size) {
                    for ((x,y) in listOf(0 to pixel,(size-1) to pixel,pixel to 0,pixel to (size-1))) {
                        assertEquals("Splash art must fit inside the system icon bounds",
                            0,android.graphics.Color.alpha(buffer.getPixel(x,y)))
                    }
                }
            } finally {buffer.recycle()}
        }
    }

    @Suppress("DEPRECATION")
    @Test fun notificationBrandingPreservesTheExistingReminderAndTimestamp() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val channel="recurring_bill_reminders"
        val timestamp=1795568460000L
        val pending=android.app.PendingIntent.getActivity(context,9901,
            android.content.Intent(context,com.example.myexpenseapp.MainActivity::class.java),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
        val original=android.app.Notification.Builder(context,channel)
            .setSmallIcon(android.R.drawable.stat_notify_more).setContentTitle("Weekly reminder")
            .setContentText("gg").setWhen(timestamp).setContentIntent(pending).setAutoCancel(true).build()
        val branded=com.example.myexpenseapp.data.reminder.AchievementNotificationHelper.withMooOnBranding(context,original)
        assertEquals(R.drawable.moo_on_logo,branded.icon)
        assertNotNull(branded.getLargeIcon())
        assertEquals(channel,branded.channelId)
        assertEquals(timestamp,branded.`when`)
        assertEquals("Weekly reminder",branded.extras.getString(android.app.Notification.EXTRA_TITLE))
        assertEquals("gg",branded.extras.getString(android.app.Notification.EXTRA_TEXT))
        assertEquals(pending,branded.contentIntent)
        assertTrue(branded.flags and android.app.Notification.FLAG_AUTO_CANCEL!=0)
        assertTrue(branded.flags and android.app.Notification.FLAG_ONLY_ALERT_ONCE!=0)
    }

    @Test fun launchAnimationRevealsTheExistingPageWithoutLeavingADuplicateOverlay() {
        val removed=CountDownLatch(1)
        ActivityScenario.launch(ComponentActivity::class.java).use {scenario->
            lateinit var page: TextView
            scenario.onActivity {activity->
                page=TextView(activity).apply {text="Ready"}
                activity.setContentView(page)
                val overlay=activity.showMooOnLaunchOverlay()
                if(overlay.parent==null)removed.countDown()
                else overlay.addOnAttachStateChangeListener(object: View.OnAttachStateChangeListener {
                    override fun onViewAttachedToWindow(view: View) = Unit
                    override fun onViewDetachedFromWindow(view: View) {removed.countDown()}
                })
                assertSame(overlay,activity.showMooOnLaunchOverlay())
            }
            assertTrue("Launch animation should finish without any network dependency",
                removed.await(5,TimeUnit.SECONDS))
            scenario.onActivity {activity->
                val root=activity.findViewById<ViewGroup>(android.R.id.content)
                assertNull(root.findViewWithTag<View>(MooOnLaunchTag))
                assertSame(page,root.getChildAt(0))
                assertEquals(1,root.childCount)
                assertEquals("Ready",page.text.toString())
            }
        }
    }
}
