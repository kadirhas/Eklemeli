// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import android.app.Activity
import android.app.Dialog
import android.view.View
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The height of the keyboard's window, set while the window's view is not on the screen.
 * Android 17 was seen to hand the keyboard such a window right after its service started
 * (five crash reports of 0.13.1 and 0.14.0, `docs/wp19-notes.md`, "Changed in 0.14.1").
 */
@RunWith(RobolectricTestRunner::class)
class WindowHeightTest {
    @Test
    fun aWindowWhoseViewIsNotOnTheScreenTakesTheHeightWithoutAnError() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val dialog = Dialog(activity)
        dialog.setContentView(View(activity))
        dialog.show()
        val window = dialog.window!!
        activity.windowManager.removeViewImmediate(window.decorView) // the dialog still holds the view
        ViewLayoutUtils.updateLayoutHeightOf(window, 123)
        assertEquals(123, window.attributes.height)
    }

    @Test
    fun aWindowOnTheScreenTakesTheHeight() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val dialog = Dialog(activity)
        dialog.setContentView(View(activity))
        dialog.show()
        ViewLayoutUtils.updateLayoutHeightOf(dialog.window!!, 123)
        assertEquals(123, dialog.window!!.attributes.height)
    }
}
