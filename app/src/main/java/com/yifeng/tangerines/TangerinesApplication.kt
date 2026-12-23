package com.yifeng.tangerines

import android.app.Application
import com.yifeng.tangerines.data.local.TangerinesDatabase
import com.yifeng.tangerines.data.prefs.SettingsRepository
import com.yifeng.tangerines.data.remote.GeminiApiClient
import com.yifeng.tangerines.data.remote.SheetsSyncClient
import com.yifeng.tangerines.data.repository.HabitAnalysisRepository
import com.yifeng.tangerines.data.repository.TrackerRepository
import com.yifeng.tangerines.essential.EssentialShizukuBridge
import com.yifeng.tangerines.sync.HabitAnalysisScheduler
import com.yifeng.tangerines.util.ImageLabelHelper
import com.yifeng.tangerines.util.VoiceNoteHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class TangerinesApplication : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Singolo OkHttpClient condiviso (un solo ConnectionPool e Dispatcher HTTP/2)
     * da cui derivano GeminiApiClient e SheetsSyncClient via newBuilder() a costo zero.
     */
    val sharedHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
            .retryOnConnectionFailure(true)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    val database: TangerinesDatabase by lazy {
        TangerinesDatabase.getInstance(this)
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(this)
    }

    val geminiApiClient: GeminiApiClient by lazy {
        GeminiApiClient(
            httpClient = sharedHttpClient.newBuilder()
                .readTimeout(45, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build()
        )
    }

    val sheetsSyncClient: SheetsSyncClient by lazy {
        SheetsSyncClient(
            httpClient = sharedHttpClient.newBuilder()
                .followRedirects(true)
                .followSslRedirects(true)
                .readTimeout(30, TimeUnit.SECONDS)
                .build()
        )
    }

    val trackerRepository: TrackerRepository by lazy {
        TrackerRepository(
            context = this,
            database = database,
            settingsRepository = settingsRepository,
            geminiApiClient = geminiApiClient,
            sheetsSyncClient = sheetsSyncClient
        )
    }

    val habitAnalysisRepository: HabitAnalysisRepository by lazy {
        HabitAnalysisRepository(
            context = this,
            database = database,
            settingsRepository = settingsRepository,
            geminiApiClient = geminiApiClient
        )
    }

    override fun onCreate() {
        super.onCreate()
        EssentialShizukuBridge.init(this)
        HabitAnalysisScheduler.schedulePeriodic(this)
        applicationScope.launch {
            trackerRepository.ensureStarterFoodsSeeded()
            ImageLabelHelper.pruneEmptyTempFiles(this@TangerinesApplication)
            VoiceNoteHelper.pruneEmptyVoiceFiles(this@TangerinesApplication)
        }
    }
}
