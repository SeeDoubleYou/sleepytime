package dev.seedoubleyou.sleepytime

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import android.widget.TextView

/** Listens for the shortcut button, shows the panel and puts the device to sleep. */
class SleepService : AccessibilityService() {
    private lateinit var preferences: Preferences
    private lateinit var playback: PlaybackReader
    private lateinit var windows: WindowManager
    private lateinit var timer: SleepTimer

    private var panel: PanelView? = null
    private var notice: View? = null
    private var noticeText: TextView? = null
    private var lastKeyPress = 0L

    /** Keys whose press was taken here, so that their release is taken too. */
    private val takenKeys = mutableSetOf<Int>()

    /** Called with the next button pressed, while the settings screen waits for one. */
    var learnKey: ((Int) -> Unit)? = null

    /** The device can also go to sleep by itself or by the power button. A timer must not outlive that. */
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            closePanel()
            timer.cancel()
        }
    }

    override fun onServiceConnected() {
        preferences = Preferences(this)
        playback = PlaybackReader(this)
        windows = getSystemService(WindowManager::class.java)
        timer = SleepTimer(playback::read, { lastKeyPress }, ::showTimer, ::sleep)
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
            unregisterReceiver(screenOff)
            closePanel()
            timer.cancel()
        }
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) = Unit

    override fun onInterrupt() = Unit

    // Every button press on the remote waits for this, so it must stay quick.
    public override fun onKeyEvent(event: KeyEvent): Boolean {
        val key = event.keyCode
        if (event.action == KeyEvent.ACTION_UP) return takenKeys.remove(key)
        if (event.action != KeyEvent.ACTION_DOWN) return false
        val taken = onKeyDown(key, isRepeat = event.repeatCount > 0)
        if (taken) takenKeys += key
        return taken
    }

    private fun onKeyDown(key: Int, isRepeat: Boolean): Boolean {
        learnKey?.let { learn ->
            if (key in RESERVED_KEYS) return false
            learnKey = null
            learn(key)
            return true
        }
        if (isRepeat && key in takenKeys && key !in MOVE_KEYS) return true
        if (notice != null) {
            timer.cancel()
            return key != KeyEvent.KEYCODE_POWER
        }
        if (key == preferences.shortcutKeyCode) {
            if (panel == null) openPanel() else closePanel()
            return true
        }
        val open = panel
        if (open == null) {
            lastKeyPress = SystemClock.elapsedRealtime()
            return false
        }
        when (key) {
            KeyEvent.KEYCODE_DPAD_UP -> open.up()
            KeyEvent.KEYCODE_DPAD_DOWN -> open.down()
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> open.confirm()
            KeyEvent.KEYCODE_BACK -> if (!open.back()) closePanel()
            KeyEvent.KEYCODE_DPAD_LEFT -> open.left()
            KeyEvent.KEYCODE_DPAD_RIGHT -> open.right()
            KeyEvent.KEYCODE_HOME -> {
                closePanel()
                lastKeyPress = SystemClock.elapsedRealtime()
                return false
            }
            else -> return false
        }
        return true
    }

    private fun openPanel() {
        val view = PanelView(this)
        view.setOptions(options())
        val width = view.dp(320)
        val layout = overlay(width, LayoutParams.MATCH_PARENT, Gravity.END or Gravity.TOP)
        windows.addView(view, layout)
        view.translationX = width.toFloat()
        view.animate().translationX(0f).setDuration(180).start()
        panel = view
        showStatus(timer.timer)
    }

    private fun closePanel() {
        panel?.let(windows::removeView)
        panel = null
    }

    private fun options(): List<PanelOption> = buildList {
        if (timer.timer != null) add(choice(R.drawable.ic_cancel, getString(R.string.cancel_timer)) { timer.cancel() })
        add(endOfContentOption())
        preferences.durations.forEach { minutes ->
            add(choice(R.drawable.ic_timer, minutes(minutes)) { timer.sleepIn(minutes) })
        }
        add(PanelOption(R.drawable.ic_custom, getString(R.string.custom_time), run = ::pickCustomTime))
    }

    private fun pickCustomTime() {
        panel?.pickTime(preferences.customMinutes) { minutes ->
            preferences.customMinutes = minutes
            closePanel()
            timer.sleepIn(minutes)
        }
    }

    private fun endOfContentOption(): PanelOption {
        val icon = R.drawable.ic_content_end
        val label = getString(R.string.end_of_content)
        if (!playback.hasAccess()) {
            return choice(icon, label, getString(R.string.end_needs_access)) {
                startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        val current = playback.read()?.takeIf { it.state != Playback.State.STOPPED }
            ?: return PanelOption(icon, label, getString(R.string.end_nothing_playing), enabled = false) {}
        val detail = current.duration
            ?.let { getString(R.string.end_remaining, clock(it - current.position)) }
            ?: getString(R.string.end_estimated)
        return choice(icon, label, detail) { timer.sleepAtEndOfContent() }
    }

    private fun choice(icon: Int, label: String, detail: String? = null, run: () -> Unit) =
        PanelOption(icon, label, detail) {
            closePanel()
            run()
        }

    private fun showTimer(current: SleepTimer.Timer?, noticeSeconds: Int?) {
        showStatus(current)
        if (noticeSeconds == null) {
            notice?.let(windows::removeView)
            notice = null
            noticeText = null
            return
        }
        if (notice == null) {
            closePanel()
            showNotice()
        }
        noticeText?.text = getString(R.string.notice, noticeSeconds)
    }

    private fun showStatus(current: SleepTimer.Timer?) {
        panel?.setStatus(
            when (current) {
                null -> getString(R.string.status_off)
                SleepTimer.Timer.EndOfContent -> getString(R.string.status_end)
                is SleepTimer.Timer.At ->
                    getString(R.string.status_countdown, clock(current.time - SystemClock.elapsedRealtime()))
            },
        )
    }

    private fun showNotice() {
        val text = text(18f, R.color.text).apply { setIcon(R.drawable.ic_moon) }
        val view = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(16), dp(24), dp(16))
            background = roundedBackground(getColor(R.color.panel))
            addView(text)
            addView(text(14f, R.color.text_dim).apply {
                setText(R.string.notice_hint)
                setPadding(dp(40), 0, 0, 0)
            })
        }
        val layout = overlay(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.END or Gravity.TOP)
        layout.x = view.dp(48)
        layout.y = view.dp(27)
        windows.addView(view, layout)
        notice = view
        noticeText = text
    }

    private fun overlay(width: Int, height: Int, position: Int) = LayoutParams(
        width,
        height,
        LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCHABLE or
            LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    ).apply { gravity = position }

    /** Same as a short press on the power button. With HDMI-CEC on, the TV goes to standby as well. */
    private fun sleep() {
        if (!performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)) Log.w("Sleepytime", "The system refused to sleep")
    }

    companion object {
        /** The running service, or null while it is turned off. */
        var instance: SleepService? = null
            private set

        /** Buttons that keep working while they are held down. */
        private val MOVE_KEYS = setOf(
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
        )

        /** Buttons that the remote can't do without, and the code that all unknown buttons share. */
        val RESERVED_KEYS = MOVE_KEYS + setOf(
            KeyEvent.KEYCODE_UNKNOWN,
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_HOME,
            KeyEvent.KEYCODE_POWER,
            KeyEvent.KEYCODE_VOLUME_UP,
            KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_MUTE,
        )
    }
}
