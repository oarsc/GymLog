package org.oar.gymlog.wear

import android.content.Context
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import org.oar.gymlog.model.Variation
import org.oar.gymlog.service.NotificationService
import org.oar.gymlog.util.Data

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

    @Volatile
    var snapshot: Snapshot = Snapshot()
        private set

    fun onRegistryState(
        context: Context,
        variation: Variation? = null,
        reps: Int = snapshot.reps,
        weight: String = snapshot.weight,
        internationalSystem: Boolean = snapshot.internationalSystem
    ) {
        snapshot = Snapshot(
            exerciseName = variation?.exercise?.name ?: snapshot.exerciseName,
            variationName = variation?.let { if (it.default) "" else it.name } ?: snapshot.variationName,
            variationId = variation?.id ?: snapshot.variationId,
            reps = reps,
            weight = weight,
            step = variation?.step?.stripTrailingZeros()?.toPlainString() ?: snapshot.step,
            internationalSystem = internationalSystem,
        )
        publish(context)
    }

    fun onRegistered(context: Context, reps: Int, weight: String, internationalSystem: Boolean) {
        snapshot = snapshot.copy(
            reps = reps,
            weight = weight,
            internationalSystem = internationalSystem
        )
        publish(context)
    }

    fun publish(context: Context) {
        val current = snapshot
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
