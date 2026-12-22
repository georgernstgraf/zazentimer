package at.priv.graf.zazentimer.screens

import android.view.View
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.swipeLeft
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.contrib.RecyclerViewActions
import androidx.test.espresso.matcher.ViewMatchers.Visibility
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import at.priv.graf.zazentimer.R
import at.priv.graf.zazentimer.utils.ScreenRobot
import org.hamcrest.Matcher

class MainPage {
    private val robot = ScreenRobot()

    fun verifyMainScreenIsDisplayed(): MainPage {
        robot.checkElementIsDisplayed(R.id.my_toolbar)
        robot.checkElementIsDisplayed(R.id.but_start)
        onView(withId(R.id.recycler_sessions))
            .check(matches(withEffectiveVisibility(Visibility.VISIBLE)))
        return this
    }

    fun verifyDefaultSessionsAreVisible(): MainPage {
        robot.waitForRecyclerViewToBePopulated(R.id.recycler_sessions)
        onView(withId(R.id.recycler_sessions)).check(matches(isDisplayed()))
        onView(withId(R.id.but_start)).check(matches(isDisplayed()))
        return this
    }

    fun selectSessionByPosition(position: Int): MainPage {
        onView(withId(R.id.recycler_sessions))
            .perform(
                RecyclerViewActions.actionOnItemAtPosition<RecyclerView.ViewHolder>(
                    position,
                    object : androidx.test.espresso.ViewAction {
                        override fun getConstraints(): Matcher<View> = isDisplayed()

                        override fun getDescription(): String = "click session at position $position"

                        override fun perform(
                            uiController: UiController,
                            view: View,
                        ) {
                            view.performClick()
                        }
                    },
                ),
            )
        return this
    }

    fun clickStartMeditation(): MeditationPage {
        robot.clickOnView(R.id.but_start)
        return MeditationPage()
    }

    fun verifySessionSelected(position: Int): MainPage {
        onView(withId(R.id.recycler_sessions))
            .perform(RecyclerViewActions.scrollToPosition<RecyclerView.ViewHolder>(position))
        onView(withId(R.id.recycler_sessions))
            .perform(
                RecyclerViewActions.actionOnItemAtPosition<RecyclerView.ViewHolder>(
                    position,
                    object : androidx.test.espresso.ViewAction {
                        override fun getConstraints(): Matcher<View> = isDisplayed()

                        override fun getDescription(): String = "check selected at position $position"

                        override fun perform(
                            uiController: UiController,
                            view: View,
                        ) {
                            if (!view.isSelected && !view.isActivated) {
                                throw AssertionError("View at position $position is not selected/activated")
                            }
                        }
                    },
                ),
            )
        return this
    }

    fun clickSessionOverflowAtPosition(position: Int): MainPage {
        onView(withId(R.id.recycler_sessions))
            .perform(
                RecyclerViewActions.actionOnItemAtPosition<RecyclerView.ViewHolder>(
                    position,
                    ScreenRobot.clickChildViewWithId(R.id.session_overflow),
                ),
            )
        return this
    }

    fun clickSessionOverflowAction(
        position: Int,
        textResId: Int,
    ): MainPage {
        clickSessionOverflowAtPosition(position)
        onView(withText(textResId)).perform(click())
        return this
    }

    fun verifySessionNameVisible(name: String): MainPage {
        onView(withText(name)).check(matches(isDisplayed()))
        return this
    }

    fun swipeSessionAtPosition(position: Int): MainPage {
        onView(withId(R.id.recycler_sessions))
            .perform(
                RecyclerViewActions.actionOnItemAtPosition<RecyclerView.ViewHolder>(
                    position,
                    swipeLeft(),
                ),
            )
        return this
    }

    fun verifySessionCount(count: Int): MainPage {
        robot.assertRecyclerViewItemCount(R.id.recycler_sessions, count)
        return this
    }

    fun clickToolbarOverflowItem(textResId: Int): MainPage {
        robot.clickToolbarOverflowItem(textResId)
        return this
    }

    fun getSessionNameAt(position: Int): String {
        var name = ""
        onView(withId(R.id.recycler_sessions))
            .perform(
                RecyclerViewActions.actionOnItemAtPosition<RecyclerView.ViewHolder>(
                    position,
                    object : ViewAction {
                        override fun getConstraints(): Matcher<View> = isDisplayed()

                        override fun getDescription(): String = "get session name at position $position"

                        override fun perform(
                            uiController: UiController,
                            view: View,
                        ) {
                            val textView = view.findViewById<TextView>(R.id.session_name)
                            name = textView?.text?.toString() ?: ""
                        }
                    },
                ),
            )
        return name
    }
}
