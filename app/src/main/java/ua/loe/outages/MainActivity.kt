package ua.loe.outages

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import ua.loe.outages.ui.LoeNav
import ua.loe.outages.ui.theme.LoeTheme
import ua.loe.outages.widget.OutageWidget
import ua.loe.outages.work.OutageReminderScheduler

class MainActivity : ComponentActivity() {
    private val notifPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* user choice; toggle lives in settings */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch {
            OutageWidget().updateAll(this@MainActivity)
            val cache = LoeApp.instance.dataStore.readOnce()
            if (cache.notificationsEnabled) {
                OutageReminderScheduler.rescheduleAll(this@MainActivity)
                maybeRequestNotifications()
            }
        }
        val openAddressId = intent?.getStringExtra(EXTRA_ADDRESS_ID)
        setContent {
            LoeTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    LoeNav(initialAddressId = openAddressId)
                }
            }
        }
    }

    private fun maybeRequestNotifications() {
        if (Build.VERSION.SDK_INT < 33) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    companion object {
        const val EXTRA_ADDRESS_ID = "address_id"
    }
}
