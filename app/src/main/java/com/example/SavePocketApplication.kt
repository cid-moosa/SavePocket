package com.example

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.work.Configuration
import com.example.data.DownloadRepository
import com.example.data.PreferencesRepository
import com.example.data.SavePocketDatabase
import com.example.engine.CookieSyncManager
import com.example.engine.DownloadOrchestrator
import com.example.engine.EngineInitState
import com.example.engine.EngineInitializer
import com.example.engine.EngineUpdateWorker
import com.example.engine.MediaMetadataExtractor
import com.example.engine.StorageExporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class SavePocketApplication : Application(), Configuration.Provider {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    val engineInitState: StateFlow<EngineInitState> = EngineInitializer.initState

    val database: SavePocketDatabase by lazy {
        SavePocketDatabase.getInstance(this)
    }

    val downloadRepository: DownloadRepository by lazy {
        DownloadRepository(database.downloadDao())
    }

    val preferencesRepository: PreferencesRepository by lazy {
        PreferencesRepository(this)
    }

    val cookieSyncManager: CookieSyncManager by lazy {
        CookieSyncManager(this, preferencesRepository)
    }

    val storageExporter: StorageExporter by lazy {
        StorageExporter(this)
    }

    val metadataExtractor: MediaMetadataExtractor by lazy {
        MediaMetadataExtractor(this, cookieSyncManager)
    }

    val downloadOrchestrator: DownloadOrchestrator by lazy {
        DownloadOrchestrator.getInstance(this)
    }

    private val notificationActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            val downloadId = intent.getLongExtra(DownloadOrchestrator.EXTRA_DOWNLOAD_ID, -1L)
            if (downloadId <= 0L) return

            applicationScope.launch {
                val item = downloadRepository.getById(downloadId) ?: return@launch
                when (action) {
                    DownloadOrchestrator.ACTION_PAUSE_DOWNLOAD -> {
                        downloadOrchestrator.pauseItem(item)
                    }
                    DownloadOrchestrator.ACTION_CANCEL_DOWNLOAD -> {
                        downloadOrchestrator.cancelItem(item)
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        registerNotificationActionReceiver()

        applicationScope.launch {
            runCatching {
                EngineInitializer.ensureInitialized(this@SavePocketApplication)
            }
        }

        applicationScope.launch {
            runCatching {
                preferencesRepository.preferencesFlow
                    .map { it.wifiAutoUpdate }
                    .distinctUntilChanged()
                    .collect { enabled ->
                        EngineUpdateWorker.syncSchedule(this@SavePocketApplication, enabled)
                    }
            }
        }

        applicationScope.launch {
            runCatching {
                downloadOrchestrator.reconcileActiveWorkOnStartup()
            }
        }
    }

    private fun registerNotificationActionReceiver() {
        val filter = IntentFilter().apply {
            addAction(DownloadOrchestrator.ACTION_PAUSE_DOWNLOAD)
            addAction(DownloadOrchestrator.ACTION_CANCEL_DOWNLOAD)
        }
        ContextCompat.registerReceiver(
            this,
            notificationActionReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }
}
