package dev.seedoubleyou.sleepytime

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {
    private lateinit var preferences: Preferences
    private lateinit var content: LinearLayout
    private var learning = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = Preferences(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(220), dp(27), dp(220), dp(27))
        }
        setContentView(ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(content)
        })
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onPause() {
        stopLearning()
        super.onPause()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (learning) {
            stopLearning()
            render(focus = TAG_SHORTCUT)
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    /** Rebuilds the screen, and puts the highlight back on the view with the tag [focus]. */
    private fun render(focus: String? = null) {
        content.removeAllViews()

        content.addView(text(24f, R.color.text).apply {
            setText(R.string.app_name)
            setIcon(R.drawable.ic_moon)
            setPadding(dp(16), 0, dp(16), 0)
        })

        val buttonAccess = SleepService.instance != null
        val mediaAccess = PlaybackReader(this).hasAccess()
        val isSetUp = buttonAccess && mediaAccess
        if (!isSetUp) setupSection(buttonAccess, mediaAccess)
        shortcutSection()
        durationsSection()
        if (isSetUp) setupSection(buttonAccess, mediaAccess)

        focus?.let { content.findViewWithTag<View>(it)?.requestFocus() }
    }

    private fun setupSection(buttonAccess: Boolean, mediaAccess: Boolean) {
        header(R.string.settings_setup)
        setupRow(R.string.settings_button_access, buttonAccess, Settings.ACTION_ACCESSIBILITY_SETTINGS)
        setupRow(R.string.settings_media_access, mediaAccess, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    }

    private fun shortcutSection() {
        header(R.string.settings_shortcut)
        val label = if (learning) {
            getString(R.string.shortcut_learn)
        } else {
            "${keyName(preferences.shortcutKeyCode)}\n${getString(R.string.shortcut_change)}"
        }
        content.addView(button(label, TAG_SHORTCUT) { startLearning() }, fullWidth())
    }

    private fun durationsSection() {
        header(R.string.settings_durations)
        preferences.durations.forEach(::durationRow)
        content.addView(button(getString(R.string.add_duration), TAG_ADD) { addDuration() }, fullWidth())
    }

    private fun header(title: Int) {
        content.addView(text(14f, R.color.accent).apply {
            setText(title)
            setPadding(dp(16), dp(20), dp(16), dp(8))
        })
    }

    private fun setupRow(label: Int, isOn: Boolean, settingsScreen: String) {
        val state = getString(if (isOn) R.string.state_on else R.string.state_off)
        content.addView(button("${getString(label)}\n$state") { openSystemSettings(settingsScreen) }, fullWidth())
    }

    private fun openSystemSettings(screen: String) {
        try {
            startActivity(Intent(screen))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.open_settings_failed, Toast.LENGTH_LONG).show()
        }
    }

    private fun startLearning() {
        val service = SleepService.instance
        if (service == null) {
            Toast.makeText(this, R.string.shortcut_needs_service, Toast.LENGTH_LONG).show()
            return
        }
        learning = true
        service.learnKey = { key ->
            learning = false
            preferences.shortcutKeyCode = key
            render(focus = TAG_SHORTCUT)
        }
        render(focus = TAG_SHORTCUT)
    }

    private fun stopLearning() {
        learning = false
        SleepService.instance?.learnKey = null
    }

    private fun durationRow(minutes: Int) {
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        row.addView(
            text(18f, R.color.text).apply {
                text = minutes(minutes)
                setPadding(dp(16), 0, 0, 0)
            },
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f),
        )
        for (step in listOf(-5, -1, 1, 5)) {
            val label = if (step > 0) "+$step" else "\u2212${-step}"
            row.addView(button(label, "$minutes/$step") { changeDuration(minutes, step) })
        }
        row.addView(button(getString(R.string.remove)) {
            preferences.durations -= minutes
            render(focus = TAG_ADD)
        })
        content.addView(row, fullWidth())
    }

    private fun changeDuration(minutes: Int, step: Int) {
        var changed = minutes + step
        // Two equal options would merge into one, so step over a value that is already there.
        while (changed in preferences.durations) changed += step
        if (changed !in 1..Preferences.MAX_MINUTES) return
        preferences.durations = preferences.durations - minutes + changed
        render(focus = "$changed/$step")
    }

    private fun addDuration() {
        val added = ((preferences.durations.maxOrNull() ?: 0) + 15).coerceAtMost(Preferences.MAX_MINUTES)
        preferences.durations += added
        render(focus = "$added/5")
    }

    private fun keyName(key: Int): String = when (key) {
        Preferences.NETFLIX_KEY_CODE -> getString(R.string.shortcut_netflix)
        Preferences.YOUTUBE_KEY_CODE -> getString(R.string.shortcut_youtube)
        else -> KeyEvent.keyCodeToString(key).removePrefix("KEYCODE_").replace('_', ' ').lowercase()
            .replaceFirstChar { it.uppercase() }
    }

    private fun button(label: String, tag: String? = null, run: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 18f
        setTextColor(getColor(R.color.text))
        setPadding(dp(16), dp(10), dp(16), dp(10))
        this.tag = tag
        isFocusable = true
        isClickable = true
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), roundedBackground(getColor(R.color.selected)))
        }
        setOnClickListener { run() }
    }

    private fun fullWidth() = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)

    private companion object {
        const val TAG_SHORTCUT = "shortcut"
        const val TAG_ADD = "add"
    }
}
