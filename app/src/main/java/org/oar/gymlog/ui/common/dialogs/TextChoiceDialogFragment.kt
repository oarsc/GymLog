package org.oar.gymlog.ui.common.dialogs

import android.app.AlertDialog
import android.app.Dialog
import android.content.DialogInterface
import android.os.Bundle
import androidx.annotation.StringRes
import androidx.fragment.app.DialogFragment
import java.util.function.BiConsumer

class TextChoiceDialogFragment(
    @param:StringRes private val title: Int? = null,
    private val texts: List<String>,
    private val selectedOption: Int = -1,
    private val callback: BiConsumer<Int, String>,
) : DialogFragment() {

    private var callbackCalled = false

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        return AlertDialog.Builder(activity)
            .apply { if (title != null) setTitle(title) }
            .setSingleChoiceItems(texts.toTypedArray(), selectedOption) { dialog, which ->
                callbackCalled = true
                callback.accept(which, texts[which])
                dialog.dismiss()
            }
            .create()
    }

    override fun onDismiss(dialog: DialogInterface) {
        if (!callbackCalled) {
            callback.accept(DIALOG_CLOSED, "")
        }
        super.onDismiss(dialog)
    }

    companion object {
        const val DIALOG_CLOSED = -1
    }
}
