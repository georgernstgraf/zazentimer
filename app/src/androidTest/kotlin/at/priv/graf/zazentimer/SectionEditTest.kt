package at.priv.graf.zazentimer

import android.content.Context
import androidx.test.espresso.Espresso.onIdle
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import at.priv.graf.zazentimer.bo.Section
import at.priv.graf.zazentimer.bo.Session
import at.priv.graf.zazentimer.database.SectionRepository
import at.priv.graf.zazentimer.database.SessionRepository
import at.priv.graf.zazentimer.screens.MainPage
import at.priv.graf.zazentimer.screens.SectionEditPage
import at.priv.graf.zazentimer.screens.SessionEditPage
import at.priv.graf.zazentimer.utils.ScreenRobot
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import javax.inject.Inject

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@LargeTest
class SectionEditTest : AbstractZazenTest() {
    @Inject
    lateinit var sessionRepo: SessionRepository

    @Inject
    lateinit var sectionRepo: SectionRepository

    @Before
    fun setupPreferences() {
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
    fun addNewSection_addsSection() {
        MainPage()
            .verifyMainScreenIsDisplayed()
            .clickSessionOverflowAction(0, R.string.menu_edit_session)

        val sessionEditPage =
            SessionEditPage()
                .verifyEditSessionScreen()

        val sectionEditPage = sessionEditPage.clickAddSection()

        sectionEditPage.verifySectionEditScreen()

        onView(withId(R.id.section_time)).check(matches(withText("01:00")))
    }

    @Test
    fun editSectionConfig_opensEditor() {
        MainPage()
            .verifyMainScreenIsDisplayed()
            .clickSessionOverflowAction(0, R.string.menu_edit_session)

        SessionEditPage()
            .verifyEditSessionScreen()
            .clickSectionAtPosition(0)

        SectionEditPage()
            .verifySectionEditScreen()
            .tapDurationPicker()

        onIdle()

        onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click())

        SectionEditPage()
            .setBellCount(3)
            .setBellGap(8)
            .goBack()

        SessionEditPage().verifyEditSessionScreen()
    }

    @Test
    fun deleteSection_undoRestoresSection() {
        val session = requireNotNull(findSessionByName(targetContext().getString(R.string.demo_sess1_name)))
        val sectionsBefore = readSections(session.id)
        assertEquals(6, sectionsBefore.size)
        val deletedSection = sectionsBefore[0]

        openSessionEdit()
        SessionEditPage()
            .verifyEditSessionScreen()
            .clickSectionOverflowAction(0, R.string.menu_delete_section)

        ScreenRobot().clickSnackbarAction(R.string.action_undo)
        onIdle()

        val sectionsAfter = readSections(session.id)
        assertEquals(6, sectionsAfter.size)
        assertEquals(deletedSection.id, sectionsAfter[0].id)
        assertEquals(deletedSection.name, sectionsAfter[0].name)
        SessionEditPage()
            .verifyEditSessionScreen()
            .verifySectionCount(6)
    }

    @Test
    fun deleteSection_withoutUndoKeepsSectionDeleted() {
        val session = requireNotNull(findSessionByName(targetContext().getString(R.string.demo_sess1_name)))
        val sectionsBefore = readSections(session.id)
        assertEquals(6, sectionsBefore.size)
        val deletedSection = sectionsBefore[0]

        openSessionEdit()
        SessionEditPage()
            .verifyEditSessionScreen()
            .clickSectionOverflowAction(0, R.string.menu_delete_section)

        ScreenRobot()
            .waitForSnackbarAction(R.string.action_undo)
            .waitForSnackbarActionToDisappear(R.string.action_undo)
        onIdle()

        val sectionsAfter = readSections(session.id)
        assertEquals(5, sectionsAfter.size)
        assertFalse(sectionsAfter.any { it.id == deletedSection.id })
        SessionEditPage()
            .verifyEditSessionScreen()
            .verifySectionCount(5)
    }

    @Test
    fun bellSoundPlayback_playsSound() {
        MainPage()
            .verifyMainScreenIsDisplayed()
            .clickSessionOverflowAction(0, R.string.menu_edit_session)

        SessionEditPage()
            .verifyEditSessionScreen()
            .clickSectionAtPosition(0)

        val sectionEditPage =
            SectionEditPage()
                .verifySectionEditScreen()

        sectionEditPage.clickPlayBell()

        sectionEditPage.verifySectionEditScreen()
    }

    private fun openSessionEdit() {
        MainPage()
            .verifyMainScreenIsDisplayed()
            .clickSessionOverflowAction(0, R.string.menu_edit_session)
    }

    private fun targetContext(): Context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun findSessionByName(name: String): Session? =
        runBlocking(Dispatchers.IO) {
            sessionRepo.readSessions().firstOrNull { it.name == name }
        }

    private fun readSections(sessionId: Int): List<Section> = runBlocking(Dispatchers.IO) { sectionRepo.readSections(sessionId).toList() }
}
