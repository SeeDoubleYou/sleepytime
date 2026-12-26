package dev.seedoubleyou.sleepytime

import android.content.Context
import android.view.KeyEvent

class Preferences(context: Context) {
    private val store = context.getSharedPreferences("sleepytime", Context.MODE_PRIVATE)

    /** Minutes offered in the panel, sorted and without duplicates. */
    var durations: List<Int>
        get() = store.getString(KEY_DURATIONS, null)
            ?.split(',')?.mapNotNull { it.toIntOrNull() }
            ?: DEFAULT_DURATIONS
        set(value) {
            val clean = value.map { it.coerceIn(1, MAX_MINUTES) }.distinct().sorted()
            store.edit().putString(KEY_DURATIONS, clean.joinToString(",")).apply()
        }

    /** The custom time that was used last, so that the next one starts there. */
    var customMinutes: Int
        get() = store.getInt(KEY_CUSTOM, 45)
        set(value) = store.edit().putInt(KEY_CUSTOM, value).apply()

    var shortcutKeyCode: Int
        get() = store.getInt(KEY_SHORTCUT, NETFLIX_KEY_CODE)
        set(value) = store.edit().putInt(KEY_SHORTCUT, value).apply()

    companion object {
        /** What the app buttons send on the Chromecast with Google TV remote. */
        const val NETFLIX_KEY_CODE = KeyEvent.KEYCODE_BUTTON_4
        const val YOUTUBE_KEY_CODE = KeyEvent.KEYCODE_BUTTON_3
        const val MAX_MINUTES = 600
        val DEFAULT_DURATIONS = listOf(15, 30, 60)

        private const val KEY_DURATIONS = "durations"
        private const val KEY_CUSTOM = "custom_minutes"
        private const val KEY_SHORTCUT = "shortcut_key_code"
    }
}
