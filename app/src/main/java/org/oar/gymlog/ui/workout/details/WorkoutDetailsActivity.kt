package org.oar.gymlog.ui.workout.details

import android.os.Bundle
import android.view.MenuItem
import org.oar.gymlog.R
import org.oar.gymlog.databinding.ActivityWorkoutDetailsBinding
import org.oar.gymlog.databinding.ListitemWorkoutDetailsRowBinding
import org.oar.gymlog.model.Workout
import org.oar.gymlog.model.WorkoutExercise
import org.oar.gymlog.model.WorkoutSet
import org.oar.gymlog.ui.common.DatabaseAppCompatActivity
import org.oar.gymlog.ui.common.components.listView.SimpleListView.Companion.cast
import org.oar.gymlog.ui.common.dialogs.EditTextDialogFragment
import org.oar.gymlog.ui.common.dialogs.TextDialogFragment
import org.oar.gymlog.util.Data
import org.oar.gymlog.util.extensions.ComponentsExts.mustRefreshParent
import org.oar.gymlog.util.extensions.DatabaseExts.dbThread
import org.oar.gymlog.util.extensions.MessagingExts.toast
import org.oar.gymlog.util.extensions.RedirectionExts.goToVariation

class WorkoutDetailsActivity : DatabaseAppCompatActivity<ActivityWorkoutDetailsBinding>(ActivityWorkoutDetailsBinding::inflate) {
    private lateinit var workout: Workout
    private lateinit var handler: WorkoutDetailsListHandler

    override fun onDelayedCreate(savedInstanceState: Bundle?) {
        workout = intent.extras!!.getInt("workoutId").let(Data::getWorkout)

        binding.toolbar.apply {
            setTitle(workout.name)
            setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
            setOnMenuItemClickListener(::onOptionsItemSelected)
        }

        handler = WorkoutDetailsListHandler(this).apply {
            onExerciseClicked(::itemClicked)
            onSetClicked(::itemClicked)
        }

        val workoutDetailsListView = binding.workoutDetailsList.cast<WorkoutExercise, ListitemWorkoutDetailsRowBinding>()
        workoutDetailsListView.init(workout.exercises, handler)
    }

    private fun itemClicked(workoutExercise: WorkoutExercise, long: Boolean) {
        if (long) {

        } else {
            goToVariation(workoutExercise.variation)
        }
    }

    private fun itemClicked(set: WorkoutSet) {

    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.renameButton -> {
                showRenameDialog()
                return true
            }
            R.id.removeButton -> {
                showRemoveDialog()
                return true
            }
        }
        return false
    }

    private fun showRenameDialog() {
        EditTextDialogFragment(
            title = R.string.dialog_rename_workout,
            initialValue = workout.name,
            confirm = { result ->
                val name = result.trim()
                when {
                    name.isEmpty() -> toast(R.string.validation_name)
                    Data.workouts.any {
                        it !== workout && it.name.equals(name, ignoreCase = true)
                    } -> toast(R.string.validation_workout_name_exists)
                    name != workout.name -> {
                        workout.name = name
                        binding.toolbar.setTitle(name)
                        dbThread { db ->
                            db.workoutDao().update(workout.toEntity())
                        }
                        mustRefreshParent()
                    }
                }
            }
        ).show(supportFragmentManager, null)
    }

    private fun showRemoveDialog() {
        TextDialogFragment(
            title = R.string.dialog_confirm_remove_workout_title,
            textId = R.string.dialog_confirm_remove_workout_text,
            callback = { confirmed ->
                if (confirmed) {
                    dbThread { db ->
                        if (db.workoutDao().delete(workout.toEntity()) == 1) {
                            Data.workouts.removeIf { it === workout }
                            runOnUiThread {
                                mustRefreshParent()
                                finish()
                            }
                        }
                    }
                }
            }
        ).show(supportFragmentManager, null)
    }
}