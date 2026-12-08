package com.balance.ledger.reminders

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.balance.ledger.BalanceApp
import com.balance.ledger.data.Todo
import com.balance.ledger.ui.theme.BalanceTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Full-screen ringing view (also over the lock screen). Buttons go through the same receiver as the notification. */
class AlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        val id = intent.getLongExtra(Reminders.EXTRA_ID, -1)
        val todos = (application as BalanceApp).container.todos
        setContent {
            BalanceTheme(darkTheme = true) {
                val todo by produceState<Todo?>(null) { value = todos.get(id) }
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(
                        Modifier.fillMaxSize().systemBarsPadding().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Outlined.Alarm, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(16.dp))
                        Text(
                            DateTimeFormatter.ofPattern("h:mm a").format(Instant.now().atZone(ZoneId.systemDefault())),
                            style = MaterialTheme.typography.displayMedium,
                        )
                        Spacer(Modifier.height(20.dp))
                        Text(todo?.title.orEmpty(), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                        todo?.description?.takeIf { it.isNotBlank() }?.let {
                            Spacer(Modifier.height(8.dp))
                            Text(it, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(48.dp))
                        Button(onClick = { send(ReminderReceiver.ACTION_DONE, id) }, Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(18.dp)) {
                            Text("Done", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = { send(ReminderReceiver.ACTION_SNOOZE, id) }, Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(18.dp)) {
                                Text("Snooze 10 min")
                            }
                            OutlinedButton(onClick = { send(ReminderReceiver.ACTION_DISMISS, id) }, Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(18.dp)) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }
        }
    }

    private fun send(action: String, id: Long) {
        sendBroadcast(Intent(this, ReminderReceiver::class.java).setAction(action).putExtra(Reminders.EXTRA_ID, id))
        finish()
    }
}
