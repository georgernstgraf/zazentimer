package at.priv.graf.zazentimer

import android.content.Context
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.Espresso.onIdle
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import at.priv.graf.zazentimer.bo.Session
import at.priv.graf.zazentimer.database.SectionRepository
import at.priv.graf.zazentimer.database.SessionRepository
import at.priv.graf.zazentimer.screens.MainPage
import at.priv.graf.zazentimer.screens.SessionEditPage
import at.priv.graf.zazentimer.utils.ScreenRobot
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.not
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import javax.inject.Inject

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@LargeTest
class SessionCrudTest : AbstractZazenTest() {
    @Inject
    lateinit var sessionRepo: SessionRepository

    @Inject
    lateinit var sectionRepo: SectionRepository

    @Before
    fun setupDatabase() {
        var activityRef: ZazenTimerActivity? = null
        activityRule.scenario.onActivity { activity ->
            activityRef = activity
            ZazenTimerActivity
                .getPreferences(activity)
                .edit()
                .putBoolean(ZazenTimerActivity.PREF_KEY_SHOW_SESSION_EDIT_HELP_V13, true)
                .apply()
        }
        activityRef?.resetDatabaseForTest()
    }

    @Test
    fun openEditSession_navigatesToEdit() {
        MainPage()
            .verifyMainScreenIsDisplayed()
            .clickSessionOverflowAction(0, R.string.menu_edit_session)

        SessionEditPage()
            .verifyEditSessionScreen()

        onView(withId(R.id.text_session_name))
            .check(matches(not(withText(""))))
    }

    @Test
    fun updateSessionMetadata_savesChanges() {
        var demoSessionName = "Zazen and Kinhin"
        activityRule.scenario.onActivity { demoSessionName = it.getString(R.string.demo_sess1_name) }

        MainPage()
            .verifyMainScreenIsDisplayed()
            .verifySessionNameVisible(demoSessionName)
            .clickSessionOverflowAction(0, R.string.menu_edit_session)

        SessionEditPage()
            .verifyEditSessionScreen()

        onView(withId(R.id.text_session_name)).check(matches(withText(demoSessionName)))

        onView(withId(R.id.text_session_name))
            .perform(replaceText("Updated Session Name"))
        onView(withId(R.id.text_session_description))
            .perform(replaceText("Updated Description"))

        closeSoftKeyboard()
        SessionEditPage().goBack()

        onIdle()

        MainPage().verifySessionNameVisible("Updated Session Name")
    }

    @Test
    fun deleteSession_removesSession() {
        MainPage()
            .verifyMainScreenIsDisplayed()
            .clickSessionOverflowAction(0, R.string.menu_delete_session)

        onView(withText(R.string.title_question_delete_session))
            .inRoot(isDialog())
            .check(matches(isDisplayed()))
        onView(withText(R.string.ok))
            .inRoot(isDialog())
            .perform(click())

        onIdle()

        MainPage()
            .verifyMainScreenIsDisplayed()
    }

    @Test
    fun swipeDeleteSession_undoRestoresSession() {
        val sessionName = targetContext().getString(R.string.demo_sess1_name)
        val session = requireNotNull(findSessionByName(sessionName))
        val sectionCountBefore = readSectionCount(session.id)

        MainPage()
            .verifyMainScreenIsDisplayed()
            .swipeSessionAtPosition(0)

        ScreenRobot()
            .waitForTextDisplayed(targetContext().getString(R.string.session_deleted, sessionName))
            .clickSnackbarAction(R.string.action_undo)
        onIdle()

        val restored = findSessionByName(sessionName)
        assertEquals(session.id, restored?.id)
        assertEquals(sectionCountBefore, readSectionCount(session.id))
        MainPage()
            .verifyMainScreenIsDisplayed()
            .verifySessionCount(2)
        ScreenRobot().waitForTextDisplayed(sessionName)
    }

    @Test
    fun swipeDeleteSession_withoutUndoKeepsSessionDeleted() {
        val sessionName = targetContext().getString(R.string.demo_sess1_name)
        val session = requireNotNull(findSessionByName(sessionName))
        val sectionCountBefore = readSectionCount(session.id)
        assertEquals(6, sectionCountBefore)

        MainPage()
            .verifyMainScreenIsDisplayed()
            .swipeSessionAtPosition(0)

        ScreenRobot()
            .waitForTextDisplayed(targetContext().getString(R.string.session_deleted, sessionName))
            .waitForSnackbarAction(R.string.action_undo)
            .waitForSnackbarActionToDisappear(R.string.action_undo)
        onIdle()

        assertNull(findSessionByName(sessionName))
        assertEquals(0, readSectionCount(session.id))
        MainPage()
            .verifyMainScreenIsDisplayed()
            .verifySessionCount(1)
    }

    @Test
    fun deleteCancel_keepsSession() {
        MainPage()
            .verifyMainScreenIsDisplayed()
            .clickSessionOverflowAction(0, R.string.menu_delete_session)

        onView(withText(R.string.title_question_delete_session))
            .inRoot(isDialog())
            .check(matches(isDisplayed()))
        onView(withText(R.string.cancel))
            .inRoot(isDialog())
            .perform(click())

        onIdle()

        MainPage()
            .verifyMainScreenIsDisplayed()
    }

    private fun targetContext(): Context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun findSessionByName(name: String): Session? =
        runBlocking(Dispatchers.IO) {
            sessionRepo.readSessions().firstOrNull { it.name == name }
        }

    private fun readSectionCount(sessionId: Int): Int = runBlocking(Dispatchers.IO) { sectionRepo.readSections(sessionId).size }
}
