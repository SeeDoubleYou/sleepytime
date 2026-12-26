package dev.seedoubleyou.sleepytime

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowWindowManagerImpl
import java.io.File
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class SleepServiceTest {
    private lateinit var service: SleepService

    @Before
    fun connect() {
        service = Robolectric.buildService(SleepService::class.java).create().get()
        AccessibilityService::class.java.getDeclaredMethod("onServiceConnected").apply { isAccessible = true }
            .invoke(service)
    }

    @Test
    fun `shortcut opens and closes the panel, and never reaches Netflix`() {
        assertTrue(press(NETFLIX))
        assertEquals(listOf("When this ends", "15 minutes", "30 minutes", "60 minutes", "Custom time"), labels())
        save("panel")
        assertTrue(press(NETFLIX))
        assertTrue(windows().isEmpty())
    }

    @Test
    fun `other buttons keep working while the panel is closed`() {
        assertFalse(press(KeyEvent.KEYCODE_DPAD_CENTER))
        assertFalse(press(KeyEvent.KEYCODE_BACK))
    }

    @Test
    fun `picking a time closes the panel and sleeps when it runs out`() {
        press(NETFLIX)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue(windows().isEmpty())

        wait(minutes = 14, seconds = 45)
        assertTrue(windows().isEmpty())
        wait(seconds = 8)
        assertTrue(texts(windows().single()).first().startsWith("Going to sleep in"))
        save("notice")
        assertFalse(slept())
        wait(seconds = 8)
        assertTrue(slept())
        assertTrue(windows().isEmpty())
    }

    @Test
    fun `any button during the notice keeps the device awake`() {
        press(NETFLIX)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        wait(minutes = 14, seconds = 55)
        assertTrue(press(KeyEvent.KEYCODE_DPAD_LEFT))
        assertTrue(windows().isEmpty())
        wait(minutes = 5)
        assertFalse(slept())
    }

    @Test
    fun `a running timer can be cancelled from the panel`() {
        press(NETFLIX)
        assertFalse("Cancel timer" in labels())
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(NETFLIX)
        assertEquals("Cancel timer", labels().first())
        save("panel-running")
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue(windows().isEmpty())
        wait(minutes = 20)
        assertFalse(slept())
    }

    @Test
    fun `a timer does not outlive the device going to sleep`() {
        press(NETFLIX)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        service.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        wait(minutes = 20)
        assertFalse(slept())
    }

    @Test
    fun `a custom time is set with the arrows and remembered`() {
        openPicker()
        assertTrue("45 minutes" in texts(windows().single()))
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        assertTrue("49 minutes" in texts(windows().single()))
        save("picker")
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue(windows().isEmpty())
        wait(minutes = 48, seconds = 45)
        assertFalse(slept())
        wait(seconds = 20)
        assertTrue(slept())

        openPicker()
        assertTrue("49 minutes" in texts(windows().single()))
    }

    @Test
    fun `back leaves the custom time without setting it`() {
        openPicker()
        press(KeyEvent.KEYCODE_BACK)
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue(windows().isEmpty())
        wait(minutes = 46)
        assertFalse(slept())
        wait(minutes = 15)
        assertTrue(slept())
    }

    @Test
    fun `a custom time is at least one minute`() {
        openPicker()
        repeat(20) { press(KeyEvent.KEYCODE_DPAD_DOWN) }
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        assertTrue("1 minute" in texts(windows().single()))
        press(KeyEvent.KEYCODE_DPAD_UP)
        assertTrue("5 minutes" in texts(windows().single()))
    }

    @Test
    fun `another button can be chosen in the settings`() {
        val activity = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        val root = activity.window.decorView
        find(root, "Netflix button\nPress OK to choose another button").performClick()
        assertTrue(texts(root).any { it.startsWith("Now press the button") })
        assertFalse(press(KeyEvent.KEYCODE_DPAD_DOWN))
        assertFalse(press(KeyEvent.KEYCODE_UNKNOWN))
        assertTrue(press(KeyEvent.KEYCODE_BUTTON_3))
        find(root, "YouTube button\nPress OK to choose another button")
        activity.finish()

        val open = windows().size
        assertFalse(press(NETFLIX))
        assertEquals(open, windows().size)
        assertTrue(press(KeyEvent.KEYCODE_BUTTON_3))
        assertEquals(open + 1, windows().size)
    }

    @Test
    fun `back keeps the current button`() {
        val activity = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        val root = activity.window.decorView
        find(root, "Netflix button\nPress OK to choose another button").performClick()
        assertFalse(press(KeyEvent.KEYCODE_BACK))
        @Suppress("DEPRECATION")
        activity.onBackPressed()
        assertFalse(activity.isFinishing)
        assertFalse(press(KeyEvent.KEYCODE_BUTTON_3))
        assertEquals(NETFLIX, Preferences(activity).shortcutKeyCode)
    }

    @Test
    fun `configured times are the ones offered`() {
        Preferences(service).durations = listOf(45, 16, 45)
        press(NETFLIX)
        assertEquals(listOf("When this ends", "16 minutes", "45 minutes", "Custom time"), labels())
    }

    @Test
    fun `settings screen adds and changes times`() {
        val activity = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        val root = activity.window.decorView
        find(root, "Add option").performClick()
        assertEquals(listOf(15, 30, 60, 75), Preferences(activity).durations)
        find(root, "+1").performClick()
        assertEquals(listOf(16, 30, 60, 75), Preferences(activity).durations)
        find(root, "Remove").performClick()
        assertEquals(listOf(30, 60, 75), Preferences(activity).durations)
        find(root, "Add option").requestFocus()
        save("settings", root, 1920, 1080)
        for ((name, id) in listOf("banner" to R.drawable.banner, "icon" to R.drawable.icon)) {
            val picture = ImageView(activity).apply { setImageResource(id) }
            save(name, picture, picture.drawable.intrinsicWidth, picture.drawable.intrinsicHeight)
        }
    }

    private fun openPicker() {
        press(NETFLIX)
        repeat(4) { press(KeyEvent.KEYCODE_DPAD_DOWN) }
        press(KeyEvent.KEYCODE_DPAD_CENTER)
    }

    /** Sends a press and a release, and returns whether the service took both. */
    private fun press(key: Int): Boolean {
        val down = service.onKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
        val up = service.onKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
        assertEquals(down, up)
        return down
    }

    private fun wait(minutes: Long = 0, seconds: Long = 0) =
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(minutes).plusSeconds(seconds))

    private fun slept() =
        AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN in shadowOf(service).globalActionsPerformed

    private fun windows(): List<View> {
        val manager = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return (shadowOf(manager) as ShadowWindowManagerImpl).views
    }

    private fun labels() = texts(windows().single()).drop(2).filter { it.first().isDigit() || it in CHOICES }

    private fun texts(view: View): List<String> = when {
        view.visibility != View.VISIBLE -> emptyList()
        view is TextView -> listOf(view.text.toString())
        view is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        else -> emptyList()
    }

    private fun find(view: View, label: String): View = findOrNull(view, label) ?: error("No $label")

    private fun findOrNull(view: View, label: String): View? = when (view) {
        is TextView -> view.takeIf { it.text.toString() == label }
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { findOrNull(view.getChildAt(it), label) }
        else -> null
    }

    /** Leaves a picture in build/screenshots, to check the looks without a TV. */
    private fun save(name: String, view: View = windows().single(), width: Int = 640, height: Int = 1080) {
        wait(seconds = 0)
        val isNotice = name == "notice"
        view.measure(
            MeasureSpec.makeMeasureSpec(width, if (isNotice) MeasureSpec.AT_MOST else MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, if (isNotice) MeasureSpec.AT_MOST else MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File("build/screenshots").apply { mkdirs() }.resolve("$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private companion object {
        const val NETFLIX = KeyEvent.KEYCODE_BUTTON_4
        val CHOICES = setOf("Cancel timer", "When this ends", "Custom time")
    }
}
