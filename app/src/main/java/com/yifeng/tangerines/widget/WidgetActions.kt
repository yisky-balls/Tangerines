package com.yifeng.tangerines.widget

import android.content.Context
import android.content.Intent
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.yifeng.tangerines.MainActivity
import com.yifeng.tangerines.TangerinesApplication

object WidgetActions {
    const val ACTION_OPEN_CHAT = "com.yifeng.tangerines.ACTION_OPEN_CHAT"
    const val ACTION_QUICK_VOICE = "com.yifeng.tangerines.ACTION_QUICK_VOICE"
    const val ACTION_QUICK_CAMERA = "com.yifeng.tangerines.ACTION_QUICK_CAMERA"

    val PARAM_FOOD_ID = ActionParameters.Key<String>("food_id")

    fun openAppIntent(context: Context, action: String): Intent {
        return Intent(context, MainActivity::class.java).apply {
            this.action = action
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
    }

    fun startBackgroundVoiceIntent(context: Context): Intent {
        return Intent(context, WidgetVoiceTrampolineActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_NO_ANIMATION or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
        }
    }
}

class QuickAddFoodAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val foodId = parameters[WidgetActions.PARAM_FOOD_ID] ?: return
        val app = context.applicationContext as? TangerinesApplication ?: return
        app.trackerRepository.quickLogFood(foodId = foodId)
    }
}

class IncrementQuickCounterAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val foodId = parameters[WidgetActions.PARAM_FOOD_ID]
        val app = context.applicationContext as? TangerinesApplication ?: return
        app.trackerRepository.incrementQuickCounter(preferredFoodId = foodId)
    }
}

class StopWidgetVoiceAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        WidgetVoiceCaptureService.stopIfRunning(context)
    }
}
