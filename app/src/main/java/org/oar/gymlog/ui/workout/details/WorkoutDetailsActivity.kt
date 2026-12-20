package org.oar.gymlog.ui.workout.details

import android.content.Intent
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
import org.oar.gymlog.ui.common.dialogs.EditWorkoutSetDialogFragment
import org.oar.gymlog.ui.common.dialogs.MenuDialogFragment
import org.oar.gymlog.ui.common.dialogs.TextDialogFragment
import org.oar.gymlog.ui.exercises.SearchActivity
import org.oar.gymlog.ui.exercises.SearchActivity.SelectionMode
import org.oar.gymlog.util.Constants.IntentReference
import org.oar.gymlog.util.Data
import org.oar.gymlog.util.extensions.ComponentsExts.mustRefreshParent
import org.oar.gymlog.util.extensions.DatabaseExts.dbThread
import org.oar.gymlog.util.extensions.MessagingExts.toast
import org.oar.gymlog.util.extensions.RedirectionExts.goToVariation

class WorkoutDetailsActivity : DatabaseAppCompatActivity<ActivityWorkoutDetailsBinding>(ActivityWorkoutDetailsBinding::inflate) {
    private lateinit var workout: Workout
    private lateinit var handler: WorkoutDetailsListHandler
    private var changingWorkoutExercise: WorkoutExercise? = null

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
            showExerciseMenu(workoutExercise)
        } else {
            goToVariation(workoutExercise.variation)
        }
    }

    private fun showExerciseMenu(workoutExercise: WorkoutExercise) {
        val index = workout.exercises.indexOfFirst { it === workoutExercise }
        if (index < 0) return

        val lastIndex = workout.exercises.lastIndex
        val removedActions = buildList {
            if (index <= 1) add(R.id.moveToTop)
            if (index == 0) add(R.id.moveUp)
            if (index == lastIndex) add(R.id.moveDown)
            if (index >= lastIndex - 1) add(R.id.moveToBottom)
        }

        MenuDialogFragment(R.menu.workout_exercise_menu, removedActions) { action ->
            when (action) {
                R.id.addSet -> addSet(workoutExercise)
                R.id.changeExercise -> changeExercise(workoutExercise)
                R.id.removeExercise -> showRemoveExerciseDialog(workoutExercise)
                R.id.moveToTop -> moveExercise(workoutExercise, 0)
                R.id.moveUp -> moveExercise(workoutExercise, index - 1)
                R.id.moveDown -> moveExercise(workoutExercise, index + 1)
                R.id.moveToBottom -> moveExercise(workoutExercise, lastIndex)
            }
        }.show(supportFragmentManager, null)
    }

    private fun addSet(workoutExercise: WorkoutExercise) {
        dbThread { db ->
            val order = (workoutExercise.sets.maxOfOrNull { it.order } ?: -1) + 1
            val set = WorkoutSet(order = order, workoutExercise = workoutExercise)
            val id = db.workoutSetDao().insert(set.toEntity()).toInt()
            if (id > 0) {
                set.id = id
                runOnUiThread {
                    workoutExercise.sets = workoutExercise.sets + set
                    binding.workoutDetailsList.notifyDataSetChanged()
                    itemClicked(set)
                }
            }
        }
    }

    private fun changeExercise(workoutExercise: WorkoutExercise) {
        changingWorkoutExercise = workoutExercise
        val intent = Intent(this, SearchActivity::class.java).apply {
            putExtra("onSelect", SelectionMode.RETURN_VARIATION.name)
        }
        startActivityForResult(intent, IntentReference.SEARCH_LIST)
    }

    private fun showRemoveExerciseDialog(workoutExercise: WorkoutExercise) {
        TextDialogFragment(
            title = R.string.dialog_confirm_remove_workout_exercise_title,
            textId = R.string.dialog_confirm_remove_workout_exercise_text,
            callback = { confirmed ->
                if (confirmed) removeExercise(workoutExercise)
            }
        ).show(supportFragmentManager, null)
    }

    private fun removeExercise(workoutExercise: WorkoutExercise) {
        dbThread { db ->
            if (db.workoutExerciseDao().delete(workoutExercise.toEntity()) == 1) {
                runOnUiThread {
                    workout.exercises = workout.exercises.filterNot { it === workoutExercise }
                    refreshExerciseList()
                }
            }
        }
    }

    private fun moveExercise(workoutExercise: WorkoutExercise, targetIndex: Int) {
        val exercises = workout.exercises.toMutableList()
        val currentIndex = exercises.indexOfFirst { it === workoutExercise }
        if (currentIndex < 0 || targetIndex !in exercises.indices || currentIndex == targetIndex) return

        exercises.add(targetIndex, exercises.removeAt(currentIndex))
        workout.exercises = exercises
        binding.workoutDetailsList.setListData(workout.exercises)
        binding.workoutDetailsList.notifyItemMoved(currentIndex, targetIndex)

        val orderUpdatedExercises = exercises
            .mapIndexedNotNull { index, exercise ->
                exercise
                    .takeUnless { it.order == index}
                    ?.also { it.order = index }
            }
            .ifEmpty { return }

        dbThread { db ->
            val workoutExerciseDao = db.workoutExerciseDao()
            orderUpdatedExercises.forEach { workoutExerciseDao.updateOrder(it.id, it.order) }
        }
    }

    private fun refreshExerciseList() {
        binding.workoutDetailsList.setListData(workout.exercises)
        binding.workoutDetailsList.notifyDataSetChanged()
    }

    private fun itemClicked(set: WorkoutSet) {
        EditWorkoutSetDialogFragment(
            title = R.string.dialog_edit_set,
            initialValue = set,
            confirm = { updated ->
                dbThread { db ->
                    val updatedRows = db.workoutSetDao().update(
                        updated.toEntity()
                    )
                    if (updatedRows == 1) {
                        runOnUiThread {
                            val sets = set.workoutExercise.sets
                            val index = sets.indexOfFirst { it === set }
                            if (index >= 0) {
                                set.workoutExercise.sets = sets.toMutableList()
                                    .also { it[index] = updated }
                            }
                            binding.workoutDetailsList.notifyAllSizeChanged()
                        }
                    }
                }
            },
            delete = { removed ->
                dbThread { db ->
                    if (db.workoutSetDao().delete(removed.id) == 1) {
                        runOnUiThread {
                            removed.workoutExercise.sets =
                                removed.workoutExercise.sets.filterNot { it === removed }
                            binding.workoutDetailsList.notifyDataSetChanged()
                        }
                    }
                }
            }
        ).show(supportFragmentManager, null)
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

    override fun onActivityResult(intentReference: IntentReference, data: Intent) {
        when(intentReference) {
            IntentReference.SEARCH_LIST -> {
                val workoutExercise = changingWorkoutExercise ?: return
                changingWorkoutExercise = null

                val variationId = data.getIntExtra("variationId", -1)
                val variation = variationId.takeIf { it > 0 }?.let(Data::getVariation) ?: return
                if (workoutExercise.variation.id == variation.id) return

                workoutExercise.variation = variation
                binding.workoutDetailsList.notifyItemChanged(workout.exercises.indexOf(workoutExercise))

                dbThread { db ->
                    db.workoutExerciseDao().update(workoutExercise.toEntity())
                }
            }
            else -> Unit
        }
    }
}