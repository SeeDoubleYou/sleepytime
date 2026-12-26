package dev.seedoubleyou.sleepytime

import android.content.Context
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

data class PanelOption(
    val icon: Int,
    val label: String,
    val detail: String? = null,
    val enabled: Boolean = true,
    val run: () -> Unit,
)

/**
 * The list on the right of the screen.
 *
 * It never takes input focus, because some video apps pause when they lose it. The service passes on the
 * remote's buttons instead, so the highlight is kept here and not by Android.
 */
class PanelView(context: Context) : LinearLayout(context) {
    private val status = context.text(16f, R.color.text_dim)
    private val rows = LinearLayout(context).apply { orientation = VERTICAL }
    private val scroller = ScrollView(context).apply {
        isVerticalScrollBarEnabled = false
        addView(rows)
    }
    private val picker = TimePickerView(context).apply { visibility = GONE }
    private var onPicked: ((Int) -> Unit)? = null
    private var options = emptyList<PanelOption>()

    private var selected = 0

    init {
        orientation = VERTICAL
        setBackgroundColor(context.getColor(R.color.panel))
        setPadding(dp(20), dp(40), dp(20), dp(27))
        addView(context.text(24f, R.color.text).apply {
            setText(R.string.panel_title)
            setPadding(dp(16), 0, dp(16), 0)
            setIcon(R.drawable.ic_moon)
        })
        addView(status.apply { setPadding(dp(16), dp(4), dp(16), dp(24)) })
        addView(scroller, LayoutParams(MATCH_PARENT, 0, 1f))
        addView(picker, LayoutParams(MATCH_PARENT, 0, 1f))
    }

    fun setStatus(value: String) {
        status.text = value
    }

    fun setOptions(value: List<PanelOption>) {
        options = value
        rows.removeAllViews()
        value.forEach { rows.addView(row(it), LayoutParams(MATCH_PARENT, WRAP_CONTENT)) }
        select(value.indexOfFirst { it.enabled }.coerceAtLeast(0))
    }

    /** Replaces the list with a screen to set a time, starting at [minutes]. */
    fun pickTime(minutes: Int, onPicked: (Int) -> Unit) {
        this.onPicked = onPicked
        picker.minutes = minutes
        scroller.visibility = GONE
        picker.visibility = VISIBLE
    }

    /** Goes back to the list. Returns false when it was already showing. */
    fun back(): Boolean {
        if (onPicked == null) return false
        onPicked = null
        picker.visibility = GONE
        scroller.visibility = VISIBLE
        return true
    }

    fun up() = if (onPicked != null) picker.changeByFive(1) else move(-1)

    fun down() = if (onPicked != null) picker.changeByFive(-1) else move(1)

    fun left() {
        if (onPicked != null) picker.minutes--
    }

    fun right() {
        if (onPicked != null) picker.minutes++
    }

    fun confirm() {
        onPicked?.let { it(picker.minutes) } ?: runSelected()
    }

    private fun move(step: Int) {
        var next = selected + step
        while (next in options.indices && !options[next].enabled) next += step
        if (next in options.indices) select(next)
    }

    private fun runSelected() {
        options.getOrNull(selected)?.takeIf { it.enabled }?.run?.invoke()
    }

    private fun select(index: Int) {
        selected = index
        for (i in 0 until rows.childCount) {
            rows.getChildAt(i).background =
                if (i == index) roundedBackground(context.getColor(R.color.selected)) else null
        }
        rows.getChildAt(index)?.let { row ->
            scroller.post { scroller.smoothScrollTo(0, row.top - (scroller.height - row.height) / 2) }
        }
    }

    private fun row(option: PanelOption) = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(52)
        setPadding(dp(16), dp(10), dp(16), dp(10))
        val icon = ImageView(context).apply {
            setImageResource(option.icon)
            alpha = if (option.enabled) 1f else 0.4f
        }
        addView(icon, LayoutParams(dp(24), dp(24)).apply { marginEnd = dp(16) })
        val texts = LinearLayout(context).apply { orientation = VERTICAL }
        texts.addView(
            context.text(18f, if (option.enabled) R.color.text else R.color.text_dim).apply { text = option.label },
        )
        option.detail?.let { detail ->
            texts.addView(context.text(13f, R.color.text_dim).apply { text = detail })
        }
        addView(texts, LayoutParams(0, WRAP_CONTENT, 1f))
    }
}
