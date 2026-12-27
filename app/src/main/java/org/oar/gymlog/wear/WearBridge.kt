package org.oar.gymlog.wear

import android.content.Context
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import org.oar.gymlog.model.Exercise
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
        val exerciseId: Int = 0,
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
        exercise: Exercise,
        variation: Variation,
        reps: Int,
        weight: String,
        internationalSystem: Boolean
    ) {
        snapshot = Snapshot(
            exerciseName = exercise.name,
            variationName = if (variation.default) "" else variation.name,
            exerciseId = exercise.id,
            variationId = variation.id,
            reps = reps,
            weight = weight,
            step = variation.step.stripTrailingZeros().toPlainString(),
            internationalSystem = internationalSystem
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
            dataMap.putInt("exerciseId", current.exerciseId)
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
