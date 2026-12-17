package org.oar.gymlog.ui.common.dialogs

import android.app.AlertDialog
import android.app.Dialog
import android.os.Bundle
import androidx.annotation.StringRes
import org.oar.gymlog.R
import org.oar.gymlog.databinding.DialogEditWorkoutSetBinding
import org.oar.gymlog.model.WorkoutSet
import org.oar.gymlog.util.FormatUtils.integer
import java.util.function.Consumer

class EditWorkoutSetDialogFragment(
    @StringRes title: Int,
    override var initialValue: WorkoutSet,
    confirm: Consumer<WorkoutSet>,
    private val delete: Consumer<WorkoutSet>
) : CustomDialogFragment<WorkoutSet>(title, confirm, Runnable {}) {
    private lateinit var binding: DialogEditWorkoutSetBinding

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        binding = DialogEditWorkoutSetBinding.inflate(layoutInflater)
        binding.apply {
            editNotes.apply {
                setText(initialValue.note)
                setOnClickListener {
                    EditNotesDialogFragment(
                        title = R.string.text_notes,
                        variation = initialValue.workoutExercise.variation,
                        initialValue = text.toString(),
                        confirm = ::setText
                    ).show(childFragmentManager, null)
                }
            }

            clearButton.setOnClickListener { editNotes.text.clear() }

            editReps.integer = initialValue.reps
            editWarmUp.isChecked = initialValue.warmUp
        }

        return AlertDialog.Builder(activity)
            .setTitle(title)
            .setView(binding.root)
            .setPositiveButton(R.string.button_confirm) { _, _ ->
                val updated = initialValue.copy(
                    reps = binding.editReps.integer,
                    note = binding.editNotes.text.toString(),
                    warmUp = binding.editWarmUp.isChecked
                )
                confirm.accept(updated)
            }
            .setNegativeButton(R.string.button_cancel) { _, _ -> cancel.run() }
            .setNeutralButton(R.string.button_delete, null)
            .create()
            .apply {
                setOnShowListener {
                    this.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                        delete.accept(initialValue)
                        dismiss()
                    }
                }
            }
    }
}
