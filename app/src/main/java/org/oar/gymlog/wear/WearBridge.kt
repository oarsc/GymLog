package org.oar.gymlog.wear

import android.content.Context
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import org.oar.gymlog.model.Variation
import org.oar.gymlog.service.NotificationService
import org.oar.gymlog.util.Data
import java.util.concurrent.atomic.AtomicReference

/**
 * Phone side of the Wear OS bridge.
 *
 * RegistryActivity reports its current form state here; the snapshot is
 * published to the watch as a DataItem so the watch always shows the same
 * exercise/reps/weight and the same rest-timer end time as the phone.
 * The watch module keeps its own copy of the path constants; keep in sync.
 */
object WearBridge {

    const val PATH_STATE = "/gymlog/state"
    const val PATH_STATE_REQUEST = "/gymlog/state/request"
    const val PATH_TIMER_DELAY = "/gymlog/timer/delay"
    const val PATH_BIT_REGISTER = "/gymlog/bit/register"
    const val PATH_ACK = "/gymlog/ack"

    data class Snapshot(
        val exerciseName: String = "",
        val variationName: String = "",
        val variationId: Int = 0,
        val reps: Int = 10,
        val weight: String = "0",
        val step: String = "2.5",
        val internationalSystem: Boolean = true
    )

    // Updated from the UI thread (RegistryActivity), the listener thread
    // (watch commands) and the notification service, so every update goes
    // through updateAndGet: a partial update must merge against the latest
    // snapshot, never against values read before a concurrent registration.
    private val snapshotRef = AtomicReference(Snapshot())

    val snapshot: Snapshot
        get() = snapshotRef.get()

    // Set by RegistryActivity while it is alive, so a set logged from the
    // watch refreshes the open registry screen instead of only showing up
    // after leaving and re-entering it. Invoked with the variation id of
    // the logged set, on the database thread; the activity is responsible
    // for checking the variation and hopping to the UI thread.
    @Volatile
    private var bitRegisteredListener: ((Int) -> Unit)? = null

    fun setBitRegisteredListener(listener: (Int) -> Unit) {
        bitRegisteredListener = listener
    }

    fun clearBitRegisteredListener(listener: (Int) -> Unit) {
        // Only clear our own registration: when switching variation the new
        // activity may register before the old one is destroyed.
        if (bitRegisteredListener === listener) {
            bitRegisteredListener = null
        }
    }

    /**
     * Partial update: any argument left null keeps its current snapshot
     * value, same as calling [publish] directly for the untouched fields.
     */
    fun onRegistryState(
        context: Context,
        variation: Variation? = null,
        reps: Int? = null,
        weight: String? = null,
        internationalSystem: Boolean? = null
    ) {
        snapshotRef.updateAndGet { current ->
            Snapshot(
                exerciseName = variation?.exercise?.name ?: current.exerciseName,
                variationName = variation?.let { if (it.default) "" else it.name }
                    ?: current.variationName,
                variationId = variation?.id ?: current.variationId,
                reps = reps ?: current.reps,
                weight = weight ?: current.weight,
                step = variation?.step?.stripTrailingZeros()?.toPlainString() ?: current.step,
                internationalSystem = internationalSystem ?: current.internationalSystem,
            )
        }
        publish(context)
    }

    fun onRegistered(
        context: Context,
        variationId: Int,
        reps: Int,
        weight: String,
        internationalSystem: Boolean
    ) {
        snapshotRef.updateAndGet { current ->
            current.copy(
                reps = reps,
                weight = weight,
                internationalSystem = internationalSystem
            )
        }
        publish(context)
        bitRegisteredListener?.invoke(variationId)
    }

    fun publish(context: Context) {
        val current = snapshotRef.get()
        val request = PutDataMapRequest.create(PATH_STATE).apply {
            dataMap.putString("exerciseName", current.exerciseName)
            dataMap.putString("variationName", current.variationName)
            dataMap.putInt("variationId", current.variationId)
            dataMap.putInt("reps", current.reps)
            dataMap.putString("weight", current.weight)
            dataMap.putString("step", current.step)
            dataMap.putBoolean("internationalSystem", current.internationalSystem)
            dataMap.putBoolean("trainingActive", Data.training != null)
            dataMap.putLong("timerEndMs", NotificationService.lastEndTime)
            dataMap.putLong("updatedAt", System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()
        Wearable.getDataClient(context.applicationContext).putDataItem(request)
    }
}
