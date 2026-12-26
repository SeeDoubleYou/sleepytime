package dev.seedoubleyou.sleepytime

import android.content.Context
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

data class PanelOption(val label: String, val detail: String? = null, val enabled: Boolean = true, val run: () -> Unit)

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
    private var options = emptyList<PanelOption>()

    var selected = 0
        private set

    init {
        orientation = VERTICAL
        setBackgroundColor(context.getColor(R.color.panel))
        setPadding(dp(20), dp(40), dp(20), dp(27))
        addView(context.text(24f, R.color.text).apply {
            setText(R.string.panel_title)
            setPadding(dp(16), 0, dp(16), 0)
        })
        addView(status.apply { setPadding(dp(16), dp(4), dp(16), dp(24)) })
        addView(scroller, LayoutParams(MATCH_PARENT, 0, 1f))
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

    fun move(step: Int) {
        var next = selected + step
        while (next in options.indices && !options[next].enabled) next += step
        if (next in options.indices) select(next)
    }

    fun runSelected() {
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
        orientation = VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(52)
        setPadding(dp(16), dp(10), dp(16), dp(10))
        addView(context.text(18f, if (option.enabled) R.color.text else R.color.text_dim).apply { text = option.label })
        option.detail?.let { detail ->
            addView(context.text(13f, R.color.text_dim).apply { text = detail })
        }
    }
}
