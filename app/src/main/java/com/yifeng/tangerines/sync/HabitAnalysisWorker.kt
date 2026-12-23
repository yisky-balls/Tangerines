package com.yifeng.tangerines.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.yifeng.tangerines.TangerinesApplication
import com.yifeng.tangerines.data.repository.HabitAnalysisOutcome
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class HabitAnalysisWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? TangerinesApplication ?: return Result.failure()
        return when (app.habitAnalysisRepository.runHabitAnalysis(force = false)) {
            is HabitAnalysisOutcome.Success,
            is HabitAnalysisOutcome.Skipped -> Result.success()
            is HabitAnalysisOutcome.Failure -> {
                if (runAttemptCount < 3) Result.retry() else Result.failure()
            }
        }
    }
}

object HabitAnalysisScheduler {
    private const val UNIQUE_PERIODIC_HABITS_WORK = "tangerines_daily_habit_analysis"

    /**
     * Schedula il prompt Gemini automatico ogni 24 ore a fine serata (~22:30 ora locale).
     */
    fun schedulePeriodic(context: Context) {
        val initialDelayMinutes = computeInitialDelayMinutesToEvening()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<HabitAnalysisWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_HABITS_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
    }

    internal fun computeInitialDelayMinutesToEvening(now: ZonedDateTime = ZonedDateTime.now()): Long {
        var target = now.withHour(22).withMinute(30).withSecond(0).withNano(0)
        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        return Duration.between(now, target).toMinutes().coerceAtLeast(1L)
    }
}
