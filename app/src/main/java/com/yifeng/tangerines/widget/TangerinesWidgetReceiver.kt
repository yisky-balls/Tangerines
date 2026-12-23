package com.yifeng.tangerines.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TangerinesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TangerinesWidget()
}

class TangerinesWideWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TangerinesWideWidget()
}

class WidgetDayChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_DATE_CHANGED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) {
            return
        }
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                TangerinesWidgetUpdater.refreshAll(context.applicationContext)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

object TangerinesWidgetUpdater {

    suspend fun refreshAll(context: Context) {
        val appCtx = context.applicationContext
        runCatching { TangerinesWidget().updateAll(appCtx) }
        runCatching { TangerinesWideWidget().updateAll(appCtx) }
    }

    fun getInstalledWidgetCount(context: Context): Int {
        return runCatching {
            val manager = AppWidgetManager.getInstance(context)
            val compact = manager.getAppWidgetIds(
                ComponentName(context, TangerinesWidgetReceiver::class.java)
            ).size
            val wide = manager.getAppWidgetIds(
                ComponentName(context, TangerinesWideWidgetReceiver::class.java)
            ).size
            compact + wide
        }.getOrDefault(0)
    }

    fun requestPinWidget(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val provider = ComponentName(context, TangerinesWidgetReceiver::class.java)
        return manager.requestPinAppWidget(provider, null, null)
    }

    fun requestPinWideWidget(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val provider = ComponentName(context, TangerinesWideWidgetReceiver::class.java)
        return manager.requestPinAppWidget(provider, null, null)
    }
}
