package dev.seedoubleyou.sleepytime

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.TextView

fun View.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

fun View.roundedBackground(color: Int) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = dp(8).toFloat()
}

fun TextView.setIcon(icon: Int) {
    setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0)
    compoundDrawablePadding = dp(16)
}

fun Context.text(size: Float, color: Int) = TextView(this).apply {
    textSize = size
    setTextColor(getColor(color))
}

fun Context.minutes(count: Int): String = resources.getQuantityString(R.plurals.minutes, count, count)

/** Formats as 4:05 or 1:04:05. */
fun clock(milliseconds: Long): String {
    val total = (milliseconds.coerceAtLeast(0) + 999) / 1000
    val (hours, minutes, seconds) = Triple(total / 3600, total / 60 % 60, total % 60)
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}
