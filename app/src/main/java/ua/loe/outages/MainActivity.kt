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
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.map
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import ua.loe.outages.ui.LoeNav
import ua.loe.outages.ui.theme.LoeTheme
import ua.loe.outages.work.LocalChanges

class MainActivity : ComponentActivity() {
    private val notifPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* user choice; toggle lives in settings */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch {
            LocalChanges.apply(this@MainActivity)
            if (LoeApp.instance.dataStore.readOnce().notificationsEnabled) {
                maybeRequestNotifications()
            }
        }
        // Only on a fresh launch: after rotation the nav back stack is already restored.
        val openAddressId = if (savedInstanceState == null) intent?.getStringExtra(EXTRA_ADDRESS_ID) else null
        setContent {
            val dynamicColor by LoeApp.instance.dataStore.cacheFlow
                .map { it.dynamicColor }
                .collectAsStateWithLifecycle(initialValue = false)
            LoeTheme(dynamicColor = dynamicColor) {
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
