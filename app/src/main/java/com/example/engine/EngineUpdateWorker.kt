package com.example.engine

import android.content.Context
import androidx.work.Configuration
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.PreferencesRepository
import java.util.concurrent.TimeUnit

class EngineUpdateWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefsRepo = PreferencesRepository(applicationContext)
        return when (val result = EngineInitializer.updateEngine(applicationContext)) {
            is EngineUpdateResult.Updated -> {
                prefsRepo.setEngineLastUpdated(result.dateLabel)
                Result.success()
            }
            is EngineUpdateResult.AlreadyUpToDate -> {
                prefsRepo.setEngineLastUpdated(result.dateLabel)
                Result.success()
            }
            is EngineUpdateResult.Error -> {
                if (runAttemptCount < 2) Result.retry() else Result.failure()
            }
        }
    }

    companion object {
        const val WORK_NAME = "savepocket_engine_wifi_update"

        fun syncSchedule(context: Context, wifiAutoUpdate: Boolean) {
            val appContext = context.applicationContext
            val workManager = runCatching {
                if (!WorkManager.isInitialized()) {
                    val config = (appContext as? Configuration.Provider)?.workManagerConfiguration
                        ?: Configuration.Builder().build()
                    WorkManager.initialize(appContext, config)
                }
                WorkManager.getInstance(appContext)
            }.getOrNull() ?: return
            if (wifiAutoUpdate) {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.UNMETERED)
                    .setRequiresBatteryNotLow(true)
                    .build()

                val request = PeriodicWorkRequestBuilder<EngineUpdateWorker>(7, TimeUnit.DAYS)
                    .setConstraints(constraints)
                    .build()

                workManager.enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            } else {
                workManager.cancelUniqueWork(WORK_NAME)
            }
        }
    }
}
