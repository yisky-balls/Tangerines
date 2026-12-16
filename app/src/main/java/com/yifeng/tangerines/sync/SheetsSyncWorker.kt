package com.yifeng.tangerines.sync

import android.content.Context
import androidx.room.withTransaction
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.yifeng.tangerines.TangerinesApplication
import com.yifeng.tangerines.data.local.SyncStatus
import com.yifeng.tangerines.widget.TangerinesWidgetUpdater
import java.util.concurrent.TimeUnit

class SheetsSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? TangerinesApplication ?: return Result.failure()
        val settings = app.settingsRepository.getSettings()
        if (!settings.hasSheetsEndpoint) {
            return Result.success()
        }

        val mealLogDao = app.database.mealLogDao()
        val weightDao = app.database.weightEntryDao()
        val pendingLogs = mealLogDao.getUnsynced()
        val pendingWeights = weightDao.getUnsynced()
        if (pendingLogs.isEmpty() && pendingWeights.isEmpty()) {
            return Result.success()
        }

        val syncResult = app.sheetsSyncClient.syncLogs(
            endpointUrl = settings.sheetsEndpointUrl,
            secretToken = settings.sheetsSecretToken,
            logs = pendingLogs,
            weights = pendingWeights
        )

        return syncResult.fold(
            onSuccess = {
                app.database.withTransaction {
                    pendingLogs.forEach { log ->
                        mealLogDao.updateSyncStatusIfUnchanged(log.id, log.updatedAt, SyncStatus.SYNCED)
                    }
                    if (pendingLogs.isNotEmpty()) {
                        mealLogDao.purgeSyncedDeleted()
                    }
                    pendingWeights.forEach { w ->
                        weightDao.updateSyncStatusIfUnchanged(w.dateIso, w.updatedAt, SyncStatus.SYNCED)
                    }
                }
                app.settingsRepository.recordSyncResult(
                    timestamp = System.currentTimeMillis(),
                    error = null
                )
                TangerinesWidgetUpdater.refreshAll(applicationContext)
                Result.success()
            },
            onFailure = { error ->
                app.database.withTransaction {
                    pendingLogs.forEach { log ->
                        mealLogDao.updateSyncStatusIfUnchanged(log.id, log.updatedAt, SyncStatus.FAILED)
                    }
                    pendingWeights.forEach { w ->
                        weightDao.updateSyncStatusIfUnchanged(w.dateIso, w.updatedAt, SyncStatus.FAILED)
                    }
                }
                app.settingsRepository.recordSyncResult(
                    timestamp = null,
                    error = error.message ?: "Errore sync Google Sheets"
                )
                if (runAttemptCount < 4) Result.retry() else Result.failure()
            }
        )
    }
}

object SheetsSyncScheduler {
    private const val UNIQUE_SYNC_WORK = "tangerines_sheets_sync"

    fun enqueueSync(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val workRequest = OneTimeWorkRequestBuilder<SheetsSyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .build()

        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(
                UNIQUE_SYNC_WORK,
                ExistingWorkPolicy.REPLACE,
                workRequest
            )
    }
}
