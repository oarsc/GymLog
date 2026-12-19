package org.oar.gymlog.ui.exercises

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.widget.SearchView
import org.oar.gymlog.R
import org.oar.gymlog.databinding.ActivitySearchBinding
import org.oar.gymlog.databinding.ListitemExercisesRowBinding
import org.oar.gymlog.model.Exercise
import org.oar.gymlog.model.Muscle
import org.oar.gymlog.model.Variation
import org.oar.gymlog.ui.common.DatabaseAppCompatActivity
import org.oar.gymlog.ui.common.components.listView.SimpleListView.Companion.cast
import org.oar.gymlog.ui.common.dialogs.MenuDialogFragment
import org.oar.gymlog.ui.common.dialogs.TextChoiceDialogFragment
import org.oar.gymlog.ui.common.dialogs.TextChoiceDialogFragment.Companion.DIALOG_CLOSED
import org.oar.gymlog.ui.common.dialogs.TextDialogFragment
import org.oar.gymlog.ui.create.CreateExerciseActivity
import org.oar.gymlog.ui.top.TopActivity
import org.oar.gymlog.util.Constants.IntentReference
import org.oar.gymlog.util.Data
import org.oar.gymlog.util.extensions.ComponentsExts.mustRefreshParent
import org.oar.gymlog.util.extensions.DatabaseExts.dbThread
import org.oar.gymlog.util.extensions.RedirectionExts.goToVariation
import java.util.Locale


class SearchActivity : DatabaseAppCompatActivity<ActivitySearchBinding>(ActivitySearchBinding::inflate) {
    private var muscle: Muscle? = null
    private lateinit var exercises: MutableList<Exercise>
    private lateinit var handler: ExercisesListHandler
    private var textFilter: String = ""
    private var selectionMode = SelectionMode.RETURN_VARIATION

    override fun onDelayedCreate(savedInstanceState: Bundle?) {
        selectionMode = intent.getStringExtra("onSelect")
            ?.let { name -> SelectionMode.entries.firstOrNull { it.name == name } }
            ?: SelectionMode.RETURN_VARIATION

        binding.toolbar.apply {
            setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
            setOnMenuItemClickListener(::onOptionsItemSelected)
            onCreateOptionsMenu(menu)
        }

        muscle = intent.extras?.getInt("muscleId", -1)
            ?.let { if(it < 0) null else it }
            ?.let(Data::getMuscle)

        exercises = muscle
            ?.let { m -> Data.exercises.filter { it.primaryMuscles.contains(m) }.toMutableList()}
            ?: Data.exercises.toMutableList()

        val exercisesList = binding.exercisesList.cast<Exercise, ListitemExercisesRowBinding>()
        handler = ExercisesListHandler(this, exercisesList, muscle)
        exercisesList.init(exercises, handler)
        handler.init()
        handler.onExerciseClicked(this::itemClicked)
        handler.onVariationClicked(this::itemClicked)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.filterButton -> {
                showFilterDialog()
                true
            }
            R.id.searchButton -> super.onOptionsItemSelected(item)
            else -> false
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        val menuItem = menu.findItem(R.id.searchButton)
        val searchView = menuItem.actionView as SearchView

        menuItem.expandActionView()
        menuItem.setOnActionExpandListener(object: MenuItem.OnActionExpandListener {
            override fun onMenuItemActionExpand(item: MenuItem) = true
            override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                finish()
                return true
            }
        })

        searchView.setOnQueryTextListener(object: SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                searchView.clearFocus()
                return true
            }
            override fun onQueryTextChange(newText: String?): Boolean {
                textFilter = newText.orEmpty()
                applyFilter()
                return true
            }
        })
        return true
    }

    private fun showFilterDialog() {
        val muscles = Data.muscles
        val labels = mutableListOf(getString(R.string.text_all_muscles))
        labels.addAll(muscles.map { getString(it.text) })

        val selected = muscle?.let { muscles.indexOf(it) + 1 } ?: 0

        TextChoiceDialogFragment(
            title = R.string.title_filter,
            texts = labels,
            selectedOption = selected,
            callback = { idx, _ ->
                if (idx != DIALOG_CLOSED) {
                    muscle = if (idx == 0) null else muscles[idx - 1]
                    handler.muscle = muscle
                    applyFilter()
                }
            }
        ).show(supportFragmentManager, null)
    }

    private fun applyFilter() {
        val textParts = textFilter
            .lowercase(Locale.getDefault())
            .split(' ')
            .filter { it.isNotBlank() }

        exercises = Data.exercises
            .filter { exercise -> muscle?.let { exercise.primaryMuscles.contains(it) } ?: true }
            .toMutableList()

        val filtered = exercises.filter { exercise ->
            val exerciseName = exercise.name.lowercase(Locale.getDefault())
            textParts.all { part -> exerciseName.contains(part) }
        }

        binding.exercisesList.scrollToPosition(0)
        binding.exercisesList.setListData(filtered)
    }

    private fun itemClicked(exercise: Exercise, long: Boolean) {
        if (long) {
            MenuDialogFragment(R.menu.exercise_menu) { action ->
                exerciseMenuActionSelected(exercise, action)
            }.apply { show(supportFragmentManager, null) }
        } else {
            val variation = exercise.variations.first { it.default }
            selectVariation(variation)
        }
    }

    private fun itemClicked(variation: Variation) {
        selectVariation(variation)
    }

    private fun selectVariation(variation: Variation) {
        when (selectionMode) {
            SelectionMode.OPEN_REGISTRY -> goToVariation(variation, muscle)
            SelectionMode.RETURN_VARIATION -> {
                setResult(RESULT_OK, Intent().apply {
                    putExtra("variationId", variation.id)
                })
                finish()
            }
        }
    }

    private fun exerciseMenuActionSelected(exercise: Exercise, action: Int) {
        when (action) {
            R.id.open -> {
                itemClicked(exercise, false)
            }
            R.id.topRanking -> {
                val intent = Intent(this, TopActivity::class.java)
                intent.putExtra("exerciseId", exercise.id)
                startActivity(intent)
            }
            R.id.editExercise -> {
                val intent = Intent(this, CreateExerciseActivity::class.java)
                intent.putExtra("exerciseId", exercise.id)
                startActivityForResult(intent, IntentReference.EDIT_EXERCISE)
            }
            R.id.removeExercise -> {
                val dialog = TextDialogFragment(
                    R.string.dialog_confirm_remove_exercise_title,
                    R.string.dialog_confirm_remove_exercise_text
                ) { confirmed ->
                    if (confirmed) {
                        dbThread { db ->
                            if (db.exerciseDao().delete(exercise.toEntity()) == 1) {
                                runOnUiThread { binding.exercisesList.remove(exercise) }
                                db.trainingDao().deleteEmptyTraining()
                                Data.exercises.removeIf { it === exercise }
                                exercises.removeIf { it === exercise }

                                mustRefreshParent()
                            }
                        }
                    }
                }
                dialog.show(supportFragmentManager, null)
            }
        }
    }

    enum class SelectionMode {
        RETURN_VARIATION,
        OPEN_REGISTRY
    }
}