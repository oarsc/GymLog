package org.oar.gymlog.wear

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import org.oar.gymlog.Init.ensureDataLoaded
import org.oar.gymlog.model.Bit
import org.oar.gymlog.model.Weight
import org.oar.gymlog.service.NotificationService
import org.oar.gymlog.ui.main.preferences.PreferencesDefinition
import org.oar.gymlog.util.Data
import org.oar.gymlog.util.DateUtils.NOW
import org.oar.gymlog.util.WeightUtils.calculateTotal
import org.oar.gymlog.util.extensions.DatabaseExts.dbThread
import org.oar.gymlog.util.extensions.PreferencesExts.loadString
import java.math.BigDecimal

/**
 * Receives watch commands. Registering reuses the same path as
 * RegistryActivity.saveBitLog: build a Bit for the active training, insert
 * it, mark the exercise as trained and start the rest timer. Delaying the
 * timer reuses NotificationService.editNotification, same as the +/-10s
 * buttons in EditTimerDialogFragment.
 */
class GymLogWearListenerService : WearableListenerService() {

    override fun onMessageReceived(event: MessageEvent) {
        val payload = String(event.data, Charsets.UTF_8)
        when (event.path) {
            WearBridge.PATH_STATE_REQUEST -> WearBridge.publish(this)
            WearBridge.PATH_TIMER_DELAY -> delayTimer(event.sourceNodeId, payload)
            WearBridge.PATH_BIT_REGISTER -> registerBit(event.sourceNodeId, payload)
        }
    }

    private fun delayTimer(nodeId: String, payload: String) {
        val seconds = payload.toIntOrNull() ?: return
        if (NotificationService.lastEndTime <= 0L) {
            ack(nodeId, "No timer running")
            return
        }
        NotificationService(this)
            .editNotification(NotificationService.lastEndTime + seconds * 1000L)
        WearBridge.publish(this)
        ack(nodeId, if (seconds >= 0) "+${seconds}s" else "${seconds}s")
    }

    private fun registerBit(nodeId: String, payload: String) {
        // variationId|reps|weight|internationalSystem|instant
        val parts = payload.split("|")
        if (parts.size != 5) {
            ack(nodeId, "Invalid data")
            return
        }
        val variationId = parts[0].toIntOrNull() ?: 0
        val reps = parts[1].toIntOrNull() ?: 0
        val weightText = parts[2]
        val weightValue = weightText.toBigDecimalOrNull()
        val internationalSystem = parts[3].toBoolean()
        val instant = parts[4].toBoolean()
        if (variationId <= 0 || weightValue == null) {
            ack(nodeId, "Open the exercise on the phone first")
            return
        }

        dbThread { db ->
            try {
                ensureDataLoaded(db)
                val training = Data.training
                if (training == null) {
                    ack(nodeId, "No active workout on phone")
                    return@dbThread
                }
                val variation = Data.getVariation(variationId)
                val exercise = variation.exercise

                val bit = Bit(variation)
                bit.weight = Weight(weightValue, internationalSystem)
                    .calculateTotal(variation.weightSpec, variation.bar)
                bit.reps = reps
                bit.trainingId = training.id
                bit.instant = instant
                bit.superSet = Data.superSet ?: 0

                exercise.lastTrained = NOW
                bit.id = db.bitDao().insert(bit.toEntity()).toInt()
                db.exerciseDao().update(exercise.toEntity())

                if (!instant) {
                    startRestTimer(variation.restTime, variation)
                }
                WearBridge.onRegistered(this, variationId, reps, weightText, internationalSystem)
                ack(nodeId, "Set logged")
            } catch (e: Exception) {
                ack(nodeId, "Failed to log set")
            }
        }
    }

    private fun startRestTimer(restTime: Int, variation: org.oar.gymlog.model.Variation) {
        val defaultTimer = loadString(PreferencesDefinition.DEFAULT_REST_TIME)
            .toIntOrNull() ?: 60
        val seconds = if (restTime < 0) defaultTimer else restTime
        val endDate = System.currentTimeMillis() + seconds * 1000L
        // Same guard as RegistryActivity.startTimer: never shorten a
        // countdown that is already running further into the future.
        if (NotificationService.lastEndTime < endDate) {
            NotificationService(this).startNewNotification(endDate, seconds, variation)
        }
    }

    private fun ack(nodeId: String, message: String) {
        Wearable.getMessageClient(this)
            .sendMessage(nodeId, WearBridge.PATH_ACK, message.toByteArray(Charsets.UTF_8))
    }

    private fun String.toBigDecimalOrNull(): BigDecimal? =
        try {
            BigDecimal(replace(',', '.'))
        } catch (e: NumberFormatException) {
            null
        }
}

