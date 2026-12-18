package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.example.ui.SavePocketApp
import com.example.ui.SavePocketViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: SavePocketViewModel by viewModels {
        SavePocketViewModel.Factory(applicationContext)
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingShareIntent(intent)
        setContent {
            SavePocketApp(
                viewModel = viewModel,
                onRequestNotificationPermission = ::requestNotificationPermissionIfNeeded
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private fun handleIncomingShareIntent(incoming: Intent?) {
        if (incoming?.action == Intent.ACTION_SEND && incoming.type?.startsWith("text/") == true) {
            val sharedText = incoming.getStringExtra(Intent.EXTRA_TEXT)
            viewModel.onSharedTextReceived(sharedText)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) return

        val prefs = getPreferences(MODE_PRIVATE)
        if (prefs.getBoolean(PREF_NOTIFICATION_PERMISSION_PROMPTED, false)) return
        prefs.edit().putBoolean(PREF_NOTIFICATION_PERMISSION_PROMPTED, true).apply()
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    companion object {
        private const val PREF_NOTIFICATION_PERMISSION_PROMPTED = "notification_permission_prompted"
    }
}
