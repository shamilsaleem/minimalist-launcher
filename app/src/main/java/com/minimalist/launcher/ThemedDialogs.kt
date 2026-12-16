package com.minimalist.launcher

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView

object ThemedDialogs {

    data class Choice(val label: String, val iconRes: Int = 0)

    fun showMessage(
        activity: Activity,
        title: String,
        message: String,
        positiveLabel: String,
        negativeLabel: String?,
        onPositive: () -> Unit,
        onDismiss: (() -> Unit)? = null
    ): Dialog {
        val dialog = Dialog(activity)
        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_message, null, false)
        view.findViewById<TextView>(R.id.dialogTitle).text = title
        view.findViewById<TextView>(R.id.dialogMessage).text = message
        val positive = view.findViewById<TextView>(R.id.dialogPositive)
        positive.text = positiveLabel
        positive.setOnClickListener {
            dialog.dismiss()
            onPositive()
        }
        val negative = view.findViewById<TextView>(R.id.dialogNegative)
        if (negativeLabel.isNullOrEmpty()) {
            negative.visibility = View.GONE
        } else {
            negative.text = negativeLabel
            negative.setOnClickListener { dialog.dismiss() }
        }
        applyFont(activity, view)
        dialog.setContentView(view)
        dialog.setOnDismissListener { onDismiss?.invoke() }
        prepare(dialog, activity)
        return dialog
    }

    fun showChooser(
        activity: Activity,
        title: String,
        items: List<Choice>,
        selectedIndex: Int,
        onSelect: (Int) -> Unit
    ): Dialog {
        val dialog = Dialog(activity)
        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_list, null, false)
        view.findViewById<TextView>(R.id.dialogTitle).text = title
        val list = view.findViewById<ListView>(R.id.dialogList)
        list.adapter = OptionAdapter(LayoutInflater.from(activity), items, selectedIndex)
        list.setOnItemClickListener { _, _, position, _ ->
            dialog.dismiss()
            onSelect(position)
        }
        applyFont(activity, view)
        dialog.setContentView(view)
        prepare(dialog, activity)
        return dialog
    }

    fun showInput(
        activity: Activity,
        title: String,
        subtitle: String?,
        hint: String,
        initialValue: String?,
        positiveLabel: String,
        negativeLabel: String,
        neutralLabel: String?,
        onSave: (String) -> Unit,
        onNeutral: (() -> Unit)? = null
    ): Dialog {
        val dialog = Dialog(activity)
        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_input, null, false)
        view.findViewById<TextView>(R.id.dialogTitle).text = title
        val subtitleView = view.findViewById<TextView>(R.id.dialogSubtitle)
        if (subtitle.isNullOrEmpty()) {
            subtitleView.visibility = View.GONE
        } else {
            subtitleView.text = subtitle
        }
        val input = view.findViewById<EditText>(R.id.dialogInput)
        input.hint = hint
        if (!initialValue.isNullOrEmpty()) {
            input.setText(initialValue)
            input.setSelection(initialValue.length)
        }
        val submit = {
            dialog.dismiss()
            onSave(input.text.toString())
        }
        input.setOnEditorActionListener { _, actionId, event ->
            val isDone = actionId == EditorInfo.IME_ACTION_DONE ||
                (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_UP)
            if (isDone) {
                submit()
                true
            } else {
                false
            }
        }
        val positive = view.findViewById<TextView>(R.id.dialogPositive)
        positive.text = positiveLabel
        positive.setOnClickListener { submit() }

        val negative = view.findViewById<TextView>(R.id.dialogNegative)
        negative.text = negativeLabel
        negative.setOnClickListener { dialog.dismiss() }

        val neutral = view.findViewById<TextView>(R.id.dialogNeutral)
        if (neutralLabel.isNullOrEmpty()) {
            neutral.visibility = View.GONE
        } else {
            neutral.text = neutralLabel
            neutral.setOnClickListener {
                dialog.dismiss()
                onNeutral?.invoke()
            }
        }

        applyFont(activity, view)
        dialog.setContentView(view)
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        prepare(dialog, activity)
        input.requestFocus()
        return dialog
    }

    private fun applyFont(activity: Activity, view: View) {
        UiUtil.applyTypeface(view, UiUtil.loadTypeface(activity, Prefs.uiFontId(activity)))
    }

    private fun prepare(dialog: Dialog, activity: Activity) {
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setDimAmount(0.65f)
        dialog.setCanceledOnTouchOutside(true)
        dialog.show()
        val metrics = activity.resources.displayMetrics
        val width = minOf((metrics.widthPixels * 0.9f).toInt(), UiUtil.dp(activity, 380))
        dialog.window?.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT)
    }

    private class OptionViewHolder(
        val icon: ImageView,
        val label: TextView,
        val check: ImageView
    )

    private class OptionAdapter(
        private val inflater: LayoutInflater,
        private val items: List<Choice>,
        private val selectedIndex: Int
    ) : BaseAdapter() {

        override fun getCount(): Int = items.size
        override fun getItem(position: Int): Any = items[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view: View
            val holder: OptionViewHolder
            if (convertView == null) {
                view = inflater.inflate(R.layout.item_dialog_option, parent, false)
                holder = OptionViewHolder(
                    view.findViewById(R.id.optionIcon),
                    view.findViewById(R.id.optionLabel),
                    view.findViewById(R.id.optionCheck)
                )
                view.tag = holder
            } else {
                view = convertView
                holder = view.tag as OptionViewHolder
            }
            val item = items[position]
            if (item.iconRes != 0) {
                holder.icon.visibility = View.VISIBLE
                holder.icon.setImageResource(item.iconRes)
            } else {
                holder.icon.visibility = View.GONE
            }
            holder.label.text = item.label
            val selected = position == selectedIndex
            holder.label.setTextColor(if (selected) 0xFFFFFFFF.toInt() else 0xCCFFFFFF.toInt())
            holder.check.visibility = if (selected) View.VISIBLE else View.INVISIBLE
            return view
        }
    }
}
