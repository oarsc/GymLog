package org.oar.gymlog.wear

import com.google.android.gms.wearable.DataMap

/**
 * Wire protocol between the watch and the phone. The phone module keeps its
 * own copy of these constants (org.oar.gymlog.wear.WearProtocol in :app);
 * keep both in sync.
 */
object WearProtocol {
    const val PATH_STATE = "/gymlog/state"
    const val PATH_STATE_REQUEST = "/gymlog/state/request"
    const val PATH_TIMER_DELAY = "/gymlog/timer/delay"
    const val PATH_BIT_REGISTER = "/gymlog/bit/register"
    const val PATH_ACK = "/gymlog/ack"
}

data class WearState(
    val exerciseName: String = "",
    val variationName: String = "",
    val exerciseId: Int = 0,
    val variationId: Int = 0,
    val reps: Int = 10,
    /** Weight as shown in the phone form (partial weight, per variation spec). */
    val weight: String = "0",
    /** Variation step, used by the watch weight stepper. */
    val step: String = "2.5",
    val internationalSystem: Boolean = true,
    val trainingActive: Boolean = false,
    /** Rest timer end, epoch millis; 0 or past means no running timer. */
    val timerEndMs: Long = 0L,
    val updatedAt: Long = 0L
) {
    companion object {
        fun from(map: DataMap): WearState = WearState(
            exerciseName = map.getString("exerciseName", ""),
            variationName = map.getString("variationName", ""),
            exerciseId = map.getInt("exerciseId", 0),
            variationId = map.getInt("variationId", 0),
            reps = map.getInt("reps", 10),
            weight = map.getString("weight", "0"),
            step = map.getString("step", "2.5"),
            internationalSystem = map.getBoolean("internationalSystem", true),
            trainingActive = map.getBoolean("trainingActive", false),
            timerEndMs = map.getLong("timerEndMs", 0L),
            updatedAt = map.getLong("updatedAt", 0L)
        )
    }
}
