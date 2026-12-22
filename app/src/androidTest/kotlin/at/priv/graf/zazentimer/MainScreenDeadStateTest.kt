package at.priv.graf.zazentimer

import android.os.Build
import android.view.View
import androidx.test.espresso.Espresso.onIdle
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isEnabled
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import at.priv.graf.zazentimer.screens.MainPage
import at.priv.graf.zazentimer.screens.MeditationPage
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matcher
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@LargeTest
class MainScreenDeadStateTest : AbstractZazenTest() {
    @Before
    fun setupPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(
                "pm grant at.priv.graf.zazentimer.debug android.permission.POST_NOTIFICATIONS",
            )
        }
        activityRule.scenario.onActivity { activity ->
            ZazenTimerActivity
                .getPreferences(activity)
                .edit()
                .putBoolean(ZazenTimerActivity.PREF_KEY_SHOW_SESSION_EDIT_HELP_V13, true)
                .apply()
            if (runBlocking { activity.sessionRepo.readSessions().isEmpty() } ||
                runBlocking {
                    val sessions = activity.sessionRepo.readSessions()
                    sessions.isEmpty() || activity.sectionRepo.readSections(sessions[0].id).isEmpty()
                }
            ) {
                activity.resetDatabaseForTest()
            }
        }
    }

    @After
    fun tearDown() {
        activityRule.scenario.onActivity { activity ->
            activity.forceStopMeditationForTest()
        }
    }

    @Test
    fun butStart_enabledAfterStoppingMeditation() {
        var stopText = "Stop"
        activityRule.scenario.onActivity { stopText = it.getString(R.string.stop_meditation_stop) }

        MainPage()
            .verifyMainScreenIsDisplayed()
            .selectSessionByPosition(0)

        onView(withId(R.id.but_start)).perform(clickDirect())

        onIdle()

        MeditationPage()
            .verifyMeditationScreenIsDisplayed()
            .verifyStopButtonDisplayed()

        onView(withId(R.id.but_stop)).perform(clickDirect())

        onIdle()

        onView(withText(stopText)).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(withText(stopText)).inRoot(isDialog()).perform(clickDirect())

        onIdle()

        MainPage().verifyMainScreenIsDisplayed()

        onView(withId(R.id.but_start)).check(matches(isEnabled()))
    }

    // Direct View.performClick() on the main thread instead of Espresso's touch injection:
    // under heavy main-thread jank a synthetic DOWN/UP pair can be treated as a long-press
    // and the click listener never fires (observed on API 35, issue #296).
    private fun clickDirect(): ViewAction =
        object : ViewAction {
            override fun getConstraints(): Matcher<View> = isDisplayed()

            override fun getDescription(): String = "performClick() directly"

            override fun perform(
                uiController: UiController,
                view: View,
            ) {
                view.performClick()
            }
        }
}
