package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.example.ui.components.Stepper
import com.example.ui.theme.KinetixTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StepperRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `stepper single taps and touch clicks increment and decrement by exactly one step without glitching`() {
        var restSeconds by mutableIntStateOf(150)

        composeTestRule.setContent {
            KinetixTheme {
                Stepper(
                    label = "Rest Duration (sec)",
                    valueText = "${restSeconds}s",
                    onDecrement = { restSeconds = (restSeconds - 5).coerceAtLeast(5) },
                    onIncrement = { restSeconds = (restSeconds + 5).coerceAtMost(600) },
                    decrementEnabled = restSeconds > 5,
                    incrementEnabled = restSeconds < 600,
                    decrementTestTag = "rest_dec",
                    incrementTestTag = "rest_inc"
                )
            }
        }

        composeTestRule.onNodeWithText("150s").assertExists()

        // Tap decrement via touch input (down + immediate up)
        composeTestRule.onNodeWithTag("rest_dec").performTouchInput { click() }
        composeTestRule.waitForIdle()
        assertEquals(145, restSeconds)
        composeTestRule.onNodeWithText("145s").assertExists()

        // Tap decrement again
        composeTestRule.onNodeWithTag("rest_dec").performClick()
        composeTestRule.waitForIdle()
        assertEquals(140, restSeconds)
        composeTestRule.onNodeWithText("140s").assertExists()

        // Tap increment via touch input
        composeTestRule.onNodeWithTag("rest_inc").performTouchInput { click() }
        composeTestRule.waitForIdle()
        assertEquals(145, restSeconds)
        composeTestRule.onNodeWithText("145s").assertExists()

        // Touch down and cancel (e.g. parent scroll/sheet swipe) must not loop to 5s
        composeTestRule.onNodeWithTag("rest_dec").performTouchInput {
            down(center)
            cancel()
        }
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.waitForIdle()
        assertEquals(145, restSeconds)
    }
}
