package at.priv.graf.zazentimer.utils

import android.view.View
import androidx.recyclerview.widget.RecyclerView
import androidx.test.espresso.Espresso
import androidx.test.espresso.Espresso.onIdle
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.openActionBarOverflowOrOptionsMenu
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.ViewInteraction
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.doesNotExist
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.contrib.RecyclerViewActions
import androidx.test.espresso.matcher.ViewMatchers
import androidx.test.espresso.matcher.ViewMatchers.Visibility
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.platform.app.InstrumentationRegistry.getInstrumentation
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiSelector
import org.hamcrest.Description
import org.hamcrest.Matcher
import org.hamcrest.Matchers.allOf
import org.hamcrest.TypeSafeMatcher

class ScreenRobot {
    fun checkElementIsDisplayed(viewId: Int): ScreenRobot {
        for (i in 0 until 20) {
            try {
                onViewWithId(viewId).check(matches(allOf(withEffectiveVisibility(Visibility.VISIBLE), hasNonZeroHeight())))
                return this
            } catch (_: Throwable) {
                Thread.sleep(500)
            }
        }
        onViewWithId(viewId).check(matches(allOf(withEffectiveVisibility(Visibility.VISIBLE), hasNonZeroHeight())))
        return this
    }

    private fun hasNonZeroHeight(): Matcher<View> =
        object : TypeSafeMatcher<View>() {
            override fun describeTo(description: Description) {
                description.appendText("view has non-zero height")
            }

            override fun matchesSafely(view: View): Boolean = view.height > 0
        }

    fun clickOnView(viewId: Int): ScreenRobot {
        onViewWithId(viewId).perform(click())
        return this
    }

    fun onViewWithId(viewId: Int): ViewInteraction = Espresso.onView(ViewMatchers.withId(viewId))

    fun clickToolbarOverflowItem(textResId: Int): ScreenRobot {
        onIdle()
        val context = getInstrumentation().targetContext
        val menuText = context.getString(textResId)
        val device = UiDevice.getInstance(getInstrumentation())

        for (attempt in 0 until 3) {
            try {
                openActionBarOverflowOrOptionsMenu(context)
            } catch (e: Exception) {
                val overflowButton = device.findObject(UiSelector().descriptionContains("More options"))
                if (overflowButton.waitForExists(2000)) {
                    overflowButton.click()
                    Thread.sleep(1000)
                }
            }

            val menuItem = device.findObject(UiSelector().text(menuText))
            if (menuItem.waitForExists(4000)) {
                menuItem.click()
                return this
            }

            // PITFALLS #81: popup menu animation not tracked by Espresso idle
            var espressoVisible = false
            for (i in 0 until 6) {
                try {
                    onView(withText(textResId)).check(matches(isDisplayed()))
                    espressoVisible = true
                    break
                } catch (e: Exception) {
                    Thread.sleep(500)
                }
            }
            if (espressoVisible) {
                onView(withText(textResId)).perform(click())
                return this
            }

            device.pressBack()
        }

        onView(withText(textResId)).perform(click())
        return this
    }

    fun clickDialogButton(textId: Int): ScreenRobot {
        onView(withText(textId)).perform(click())
        return this
    }

    fun assertRecyclerViewItemCount(
        recyclerViewId: Int,
        expectedCount: Int,
    ): ScreenRobot {
        onView(withId(recyclerViewId)).check(matches(RecyclerViewItemCountMatcher(expectedCount)))
        return this
    }

    fun waitForRecyclerViewToBePopulated(recyclerViewId: Int): ScreenRobot {
        for (i in 0 until 20) {
            try {
                onView(withId(recyclerViewId)).check(matches(RecyclerViewPopulatedMatcher()))
                return this
            } catch (e: Throwable) {
                Thread.sleep(500)
            }
        }
        onView(withId(recyclerViewId)).check(matches(RecyclerViewPopulatedMatcher()))
        return this
    }

    fun scrollToRecyclerViewPosition(
        recyclerViewId: Int,
        position: Int,
    ): ScreenRobot {
        onView(withId(recyclerViewId))
            .perform(RecyclerViewActions.scrollToPosition<RecyclerView.ViewHolder>(position))
        return this
    }

    fun pressBack() {
        Espresso.pressBack()
    }

    fun waitForTextDisplayed(text: String): ScreenRobot {
        val deadline = System.currentTimeMillis() + SNACKBAR_WAIT_MS
        while (System.currentTimeMillis() < deadline) {
            try {
                onView(withText(text)).check(matches(isDisplayed()))
                return this
            } catch (_: Throwable) {
                Thread.sleep(POLL_INTERVAL_MS)
            }
        }
        onView(withText(text)).check(matches(isDisplayed()))
        return this
    }

    fun waitForSnackbarAction(textResId: Int): ScreenRobot {
        val deadline = System.currentTimeMillis() + SNACKBAR_WAIT_MS
        while (System.currentTimeMillis() < deadline) {
            try {
                onView(withText(textResId)).check(matches(isDisplayed()))
                return this
            } catch (_: Throwable) {
                Thread.sleep(POLL_INTERVAL_MS)
            }
        }
        onView(withText(textResId)).check(matches(isDisplayed()))
        return this
    }

    fun clickSnackbarAction(textResId: Int): ScreenRobot {
        waitForSnackbarAction(textResId)
        onView(withText(textResId)).perform(click())
        return this
    }

    fun waitForSnackbarActionToDisappear(textResId: Int): ScreenRobot {
        val deadline = System.currentTimeMillis() + SNACKBAR_DISAPPEAR_WAIT_MS
        while (System.currentTimeMillis() < deadline) {
            try {
                onView(withText(textResId)).check(matches(isDisplayed()))
                Thread.sleep(POLL_INTERVAL_MS)
            } catch (_: Throwable) {
                return this
            }
        }
        onView(withText(textResId)).check(doesNotExist())
        return this
    }

    companion object {
        private const val POLL_INTERVAL_MS = 100L
        private const val SNACKBAR_WAIT_MS = 3000L
        private const val SNACKBAR_DISAPPEAR_WAIT_MS = 8000L

        fun clickChildViewWithId(id: Int): ViewAction =
            object : ViewAction {
                override fun getConstraints(): Matcher<View> = isAssignableFrom(View::class.java)

                override fun getDescription(): String = "Click child view with id $id"

                override fun perform(
                    uiController: UiController,
                    view: View,
                ) {
                    val child = view.findViewById<View>(id)
                    child?.performClick()
                }
            }
    }

    private class RecyclerViewItemCountMatcher(
        private val expectedCount: Int,
    ) : TypeSafeMatcher<View>() {
        override fun describeTo(description: Description) {
            description.appendText("RecyclerView with item count: $expectedCount")
        }

        override fun matchesSafely(item: View): Boolean {
            if (item is RecyclerView) {
                return item.adapter != null && item.adapter!!.itemCount == expectedCount
            }
            return false
        }
    }

    private class RecyclerViewPopulatedMatcher : TypeSafeMatcher<View>() {
        override fun describeTo(description: Description) {
            description.appendText("RecyclerView with item count > 0")
        }

        override fun matchesSafely(item: View): Boolean {
            if (item is RecyclerView) {
                return item.adapter != null && item.adapter!!.itemCount > 0
            }
            return false
        }
    }
}
