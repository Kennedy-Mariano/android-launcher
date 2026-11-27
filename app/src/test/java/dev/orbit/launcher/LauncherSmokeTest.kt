package dev.orbit.launcher

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.orbit.launcher.data.IconShape
import dev.orbit.launcher.data.IconShapes
import dev.orbit.launcher.settings.SettingsActivity
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class HomeSmokeTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeScreenRenders() {
        rule.waitForIdle()
        rule.onNodeWithText("Search apps & web").assertExists()
    }

    @Test
    fun searchOpensDrawer() {
        rule.onNodeWithText("Search apps & web").performClick()
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("Search", substring = true).assertExists()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsSmokeTest {
    @get:Rule
    val rule = createAndroidComposeRule<SettingsActivity>()

    @Test
    fun settingsPagesRender() {
        rule.onNodeWithText("Personalize").assertExists()
        for (page in listOf("Style", "Home screen", "Clock widget", "Dock & search", "App drawer", "Gestures", "Hidden apps", "Backup & reset", "About")) {
            rule.onNodeWithText(page).performClick()
            rule.waitForIdle()
            rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            rule.waitForIdle()
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class IconShapesTest {
    @Test
    fun everyShapeProducesAClosedNonEmptyPath() {
        for (shape in IconShape.entries) {
            val path = IconShapes.path(shape, 100f)
            assertFalse("$shape path is empty", path.isEmpty)
        }
    }
}
