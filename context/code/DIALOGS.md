# Dialogs, menus and messaging

Shared UI helpers live in `ui/common/dialogs/` and `util/extensions/`.

## Dialog conventions

- Dialogs are `DialogFragment`s shown with
  `show(supportFragmentManager, null)`; dialogs opened from another dialog use
  `childFragmentManager`.
- `CustomDialogFragment<T>` is the base for typed dialogs (`title`, `confirm:
  Consumer<T>`, `cancel: Runnable`, abstract `initialValue`).
- Standard buttons are `R.string.button_confirm` / `button_cancel`; validation
  happens inside the confirm callback (the dialog already dismisses on confirm).
- Dialogs with no AlertDialog cancel callback track `callbackCalled` and report
  a sentinel in `onDismiss` (`TextDialogFragment`, `MenuDialogFragment`,
  `TextSelectDialogFragment`).
- Layouts are `dialog_*.xml` under `res/layout/`.

## Available dialogs

| Dialog | Purpose / callback |
|--------|--------------------|
| `EditTextDialogFragment` | Text input (`initialValue`, `inputType`); `confirm: Consumer<String>`. |
| `EditNumberDialogFragment` | Decimal number input with +/- modifiers; `confirm: Consumer<BigDecimal>`; `allowNegatives` / `showButtons`. |
| `EditNotesDialogFragment` | Notes input + recent notes history for a `Variation`; `confirm: Consumer<String>`. |
| `EditTimerDialogFragment` | Timer/countdown for a `Variation`; `confirm: Consumer<Int>` plus play/stop/add-time listeners. |
| `EditBitLogDialogFragment` | Full set log form (reps, weight/unit conversion, time, notes, clone, instant); `BiConsumer<Bit, Boolean>` confirm and `Consumer<Boolean>` cancel. |
| `EditTrainingDialogFragment` | Gym (if allowed) + note for a `Training`; `confirm: Consumer<Training>`. |
| `EditWeightFormDialogFragment` | Weight form (`WeightFormData`, unit conversion); `confirm: Consumer<WeightFormData>`. |
| `TextDialogFragment` | Fixed text message (`textId` or `customText`); `callback: Consumer<Boolean>`. |
| `TextSelectDialogFragment` | Pick one string from a list; `callback: BiConsumer<Int, String>`, `DIALOG_CLOSED = -1`. |
| `MenuDialogFragment` | Show a menu resource as a list (`menuId`, `removedActions`); `callback: Consumer<Int>`, `DIALOG_CLOSED = -1`. |
| `SelectTimeDialogFragment` | Wheel picker for `LocalTime` (`showSeconds`, `showMillis`); `confirm: Consumer<LocalTime>`. |
| `SelectMonthDialogFragment` | Wheel picker for month/year (`Month`, year); min year from `trainingDao`. |

List-based dialogs reuse `dialog_menu.xml` with `MenuRecyclerViewAdapter` /
`TextSelectRecyclerViewAdapter`; `EditNotesDialogFragment` uses
`EditNotesRecyclerViewAdapter`. `ui/common/dialogs/model/` holds dialog data
classes such as `WeightFormData`.

## Menus

- Toolbar menus live in `res/menu/*.xml`; the `Toolbar` attaches them with
  `app:menu="@menu/..."` in its layout. Activities wire the listener with
  `setOnMenuItemClickListener(::onOptionsItemSelected)` and override
  `onOptionsItemSelected`; Fragments set it directly in `onCreateView` on
  `binding.toolbar.setOnMenuItemClickListener { item -> ... }`.
- Overflow actions use `app:showAsAction="never"`; hidden actions use
  `android:visible="false"`. Items can be checkable (e.g. `totalsButton`).
- `MenuDialogFragment` is the in-dialog alternative for showing a menu list.

## Messaging

`util/extensions/MessagingExts.kt` provides `toast` and `snackbar` extensions
on `Activity`, `View` and `Fragment` (string resource or `CharSequence`,
optional `viewId` / duration). They marshal to the UI thread internally when
called from background threads. **Prefer `toast`** (most widely used);
`snackbar` is mostly for validation in create/edit activities.
