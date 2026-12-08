package com.balance.ledger

import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.balance.ledger.data.ThemeMode
import com.balance.ledger.ui.AppRoot
import com.balance.ledger.ui.theme.BalanceTheme
import com.balance.ledger.util.AppLock

// FragmentActivity (a ComponentActivity) because the system unlock prompt needs it.
class MainActivity : FragmentActivity() {
    /** True until the user unlocks; only matters when App lock is on. */
    private var locked by mutableStateOf(true)
    private var stoppedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settings = (application as BalanceApp).container.settings
        setContent {
            val mode by settings.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val lockOn by settings.appLock.collectAsStateWithLifecycle(initialValue = null)
            val dark = when (mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                )
                onDispose {}
            }
            // With App lock on: hide content in Recents and block screenshots, like banking apps.
            LaunchedEffect(lockOn) {
                if (lockOn == true) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            BalanceTheme(darkTheme = dark) {
                when {
                    lockOn == null -> Surface(Modifier.fillMaxSize()) {} // settings still loading: show nothing
                    lockOn == true && locked && AppLock.available(this) -> LockScreen { unlock() }
                    else -> AppRoot()
                }
            }
        }
    }

    private fun unlock() = AppLock.prompt(this, "Unlock Balance", onSuccess = { locked = false })

    override fun onStart() {
        super.onStart()
        // Short trips (file picker, share sheet, QR scanner) don't re-lock.
        if (stoppedAt != 0L && SystemClock.elapsedRealtime() - stoppedAt > RELOCK_AFTER_MS) locked = true
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = SystemClock.elapsedRealtime()
    }

    private companion object {
        const val RELOCK_AFTER_MS = 30_000L
    }
}

@Composable
private fun LockScreen(onUnlock: () -> Unit) {
    LaunchedEffect(Unit) { onUnlock() }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(120.dp))
            Text("Balance is locked", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(32.dp))
            Button(onClick = onUnlock, modifier = Modifier.height(52.dp), shape = RoundedCornerShape(16.dp)) {
                Icon(Icons.Outlined.Fingerprint, null)
                Spacer(Modifier.width(8.dp))
                Text("Unlock")
            }
        }
    }
}
