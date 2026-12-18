package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.updateAll
import com.example.data.local.TripDatabase
import com.example.logic.TripScheduleLogic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object WidgetUpdateScheduler {
    private const val REQUEST_CODE_BOUNDARY = 4102

    fun scheduleNextBoundary(context: Context, nextBoundaryMillis: Long?) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val intent = Intent(appContext, WidgetBoundaryReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_BOUNDARY,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        alarmManager.cancel(pendingIntent)
        if (nextBoundaryMillis != null && nextBoundaryMillis > System.currentTimeMillis()) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                nextBoundaryMillis,
                pendingIntent,
            )
        }
    }
}

class WidgetBoundaryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = TripDatabase.getInstance(appContext).tripEventDao()
                val events = dao.getAllOnce()
                val selection = TripScheduleLogic.selectNextForWidget(
                    events = events,
                    nowMillis = System.currentTimeMillis(),
                )
                WidgetUpdateScheduler.scheduleNextBoundary(appContext, selection?.nextBoundaryMillis)
                TripAppWidget().updateAll(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
