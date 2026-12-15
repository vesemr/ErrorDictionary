package com.vesemr.errordictionary

import android.view.View
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hamcrest.Matcher
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityUiTest {

    @get:Rule
    val activityRule = ActivityScenarioRule(MainActivity::class.java)

    @Test
    fun mainScreen_loadsListSearchAndBottomNavigationTabs() {
        onView(isRoot()).perform(waitFor(600))

        // Ana liste ve arama alanı görünür olmalı
        onView(withId(R.id.etSearch)).check(matches(isDisplayed()))
        onView(withId(R.id.recyclerViewErrors)).check(matches(isDisplayed()))

        // Arama kutusuna terim girildiğinde temizle butonu görünmeli
        onView(withId(R.id.etSearch)).perform(replaceText("NullPointer"), closeSoftKeyboard())
        onView(withId(R.id.btnClearSearch)).check(matches(isDisplayed()))

        // Aramayı temizle
        onView(withId(R.id.btnClearSearch)).perform(click())

        // Alt navigasyon sekmeleri arasında geçiş (Favoriler -> Geçmiş -> Sözlük)
        onView(withId(R.id.nav_favorites)).perform(click())
        onView(withId(R.id.bottomNavigation)).check(matches(isDisplayed()))

        onView(withId(R.id.nav_history)).perform(click())
        onView(withId(R.id.bottomNavigation)).check(matches(isDisplayed()))

        onView(withId(R.id.nav_dictionary)).perform(click())
        onView(withId(R.id.chipGroupCategories)).check(matches(isDisplayed()))
    }

    private fun waitFor(millis: Long): ViewAction {
        return object : ViewAction {
            override fun getConstraints(): Matcher<View> = isRoot()
            override fun getDescription(): String = "Wait for $millis milliseconds."
            override fun perform(uiController: UiController, view: View?) {
                uiController.loopMainThreadForAtLeast(millis)
            }
        }
    }
}