package dev.seedoubleyou.sleepytime

import android.content.Context
import android.text.format.DateFormat
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import java.util.Date

/** Shows the custom time, between the arrows that change it. */
class TimePickerView(context: Context) : LinearLayout(context) {
    private val value = context.text(32f, R.color.text)
    private val clockTime = context.text(16f, R.color.text_dim)

    var minutes = 1
        set(newValue) {
            field = newValue.coerceIn(1, Preferences.MAX_MINUTES)
            value.text = context.minutes(field)
            val end = Date(System.currentTimeMillis() + field * 60_000L)
            clockTime.text = context.getString(R.string.picker_time, DateFormat.getTimeFormat(context).format(end))
        }

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(16), dp(32), dp(16), 0)
        addView(arrow(R.drawable.ic_up))
        addView(value.apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        })
        addView(clockTime.apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(12))
        })
        addView(arrow(R.drawable.ic_down))
        addView(context.text(14f, R.color.text_dim).apply {
            setText(R.string.picker_hint)
            gravity = Gravity.CENTER
            setPadding(0, dp(32), 0, 0)
        })
    }

    /** Goes to the next multiple of five up or down, so 47 becomes 50 or 45. */
    fun changeByFive(direction: Int) {
        minutes = if (direction > 0) (minutes / 5 + 1) * 5 else (minutes - 1) / 5 * 5
    }

    private fun arrow(icon: Int) = ImageView(context).apply {
        setImageResource(icon)
        layoutParams = LayoutParams(dp(32), dp(32))
    }
}
