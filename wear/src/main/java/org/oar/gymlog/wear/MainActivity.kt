package org.oar.gymlog.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.delay
import java.math.BigDecimal

/**
 * GymLog for Wear OS.
 *
 * The watch is a remote control, not a second source of truth: the phone
 * publishes the current registry state (exercise, variation, reps, weight
 * and rest-timer end time) as a DataItem at [WearProtocol.PATH_STATE] and
 * the watch sends commands back as messages. Registering a set and moving
 * the timer therefore reuse the exact phone logic (Bit insert + rest timer).
 */
class MainActivity : ComponentActivity() {

    private var state by mutableStateOf(WearState())
    private var status by mutableStateOf("")

    private val dataListener = DataClient.OnDataChangedListener { events: DataEventBuffer ->
        for (event in events) {
            if (event.type == DataEvent.TYPE_CHANGED &&
                event.dataItem.uri.path == WearProtocol.PATH_STATE
            ) {
                state = WearState.from(DataMapItem.fromDataItem(event.dataItem).dataMap)
            }
        }
    }

    private val messageListener = MessageClient.OnMessageReceivedListener { event: MessageEvent ->
        if (event.path == WearProtocol.PATH_ACK) {
            status = String(event.data, Charsets.UTF_8)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                GymLogWearScreen(
                    state = state,
                    status = status,
                    onDelay = { seconds -> send(WearProtocol.PATH_TIMER_DELAY, seconds.toString()) },
                    onRegister = { reps, weight, instant ->
                        val payload = listOf(
                            state.variationId.toString(),
                            reps.toString(),
                            weight,
                            state.internationalSystem.toString(),
                            instant.toString()
                        ).joinToString("|")
                        status = "Sending…"
                        send(WearProtocol.PATH_BIT_REGISTER, payload)
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        Wearable.getDataClient(this).addListener(dataListener)
        Wearable.getMessageClient(this).addListener(messageListener)
        loadState()
        send(WearProtocol.PATH_STATE_REQUEST, "")
    }

    override fun onPause() {
        Wearable.getDataClient(this).removeListener(dataListener)
        Wearable.getMessageClient(this).removeListener(messageListener)
        super.onPause()
    }

    private fun loadState() {
        Wearable.getDataClient(this).dataItems
            .addOnSuccessListener { items ->
                for (item in items) {
                    if (item.uri.path == WearProtocol.PATH_STATE) {
                        state = WearState.from(DataMapItem.fromDataItem(item).dataMap)
                    }
                }
                items.release()
            }
    }

    private fun send(path: String, payload: String) {
        Wearable.getNodeClient(this).connectedNodes
            .addOnSuccessListener { nodes ->
                val node = nodes.firstOrNull { it.isNearby } ?: nodes.firstOrNull()
                if (node == null) {
                    status = "No connection to phone"
                    return@addOnSuccessListener
                }
                Wearable.getMessageClient(this)
                    .sendMessage(node.id, path, payload.toByteArray(Charsets.UTF_8))
                    .addOnFailureListener { status = "Send failed" }
            }
            .addOnFailureListener { status = "No connection to phone" }
    }
}

@Composable
private fun GymLogWearScreen(
    state: WearState,
    status: String,
    onDelay: (Int) -> Unit,
    onRegister: (reps: Int, weight: String, instant: Boolean) -> Unit
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.timerEndMs) {
        while (true) {
            now = System.currentTimeMillis()
            delay(250)
        }
    }
    val remainingSeconds = ((state.timerEndMs - now) / 1000).coerceAtLeast(0)

    // Local editing copies. They are re-seeded only when the variation or
    // the published reps/weight actually change, so publishes that only
    // carry a new step or timer end (or nothing new at all) do not wipe
    // edits made on the watch that have not been logged yet. The step is
    // read live from state, so step changes still apply immediately.
    var reps by remember(state.variationId, state.reps) {
        mutableStateOf(state.reps)
    }
    var weight by remember(state.variationId, state.weight) {
        mutableStateOf(state.weight)
    }

    val listState = rememberScalingLazyListState()
    ScalingLazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item {
            Text(
                text = if (state.exerciseName.isEmpty()) "GymLog" else state.exerciseName,
                textAlign = TextAlign.Center,
                fontSize = 15.sp
            )
        }
        if (state.variationName.isNotEmpty()) {
            item { Text(text = state.variationName, textAlign = TextAlign.Center, fontSize = 12.sp) }
        }
        item {
            Text(
                text = if (state.timerEndMs > now) formatRemaining(remainingSeconds) else "--:--",
                textAlign = TextAlign.Center,
                fontSize = 34.sp
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Button(onClick = { onDelay(-10) }) { Text("-10s") }
                Button(onClick = { onDelay(10) }) { Text("+10s") }
            }
        }
        item {
            StepperRow(
                label = "Reps",
                value = reps.toString(),
                onMinus = { if (reps > 0) reps-- },
                onPlus = { reps++ }
            )
        }
        item {
            StepperRow(
                label = if (state.internationalSystem) "kg" else "lb",
                value = weight,
                onMinus = { weight = stepWeight(weight, state.step, down = true) },
                onPlus = { weight = stepWeight(weight, state.step, down = false) }
            )
        }
        item {
            Chip(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                colors = ChipDefaults.primaryChipColors(),
                onClick = { onRegister(reps, weight, false) },
                label = { Text("Log set") }
            )
        }
        item {
            Chip(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                onClick = { onRegister(reps, weight, true) },
                label = { Text("Log instant") }
            )
        }
        if (!state.trainingActive) {
            item {
                Text(
                    text = "No active workout on phone",
                    textAlign = TextAlign.Center,
                    fontSize = 12.sp
                )
            }
        }
        if (status.isNotEmpty()) {
            item { Text(text = status, textAlign = TextAlign.Center, fontSize = 12.sp) }
        }
    }
}

@Composable
private fun StepperRow(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, fontSize = 11.sp)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(onClick = onMinus) { Text("-") }
            Text(text = value, fontSize = 20.sp)
            Button(onClick = onPlus) { Text("+") }
        }
    }
}

private fun formatRemaining(totalSeconds: Long): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}

private fun stepWeight(current: String, step: String, down: Boolean): String {
    val value = current.toBigDecimalOrNull() ?: BigDecimal.ZERO
    val delta = step.toBigDecimalOrNull() ?: BigDecimal("2.5")
    val next = if (down) value.subtract(delta) else value.add(delta)
    return next.coerceAtLeast(BigDecimal.ZERO).stripTrailingZeros().toPlainString()
}

