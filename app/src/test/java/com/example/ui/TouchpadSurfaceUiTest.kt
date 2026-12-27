package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.example.engine.TouchpadEngine
import com.example.model.AccelerationProfile
import com.example.model.ConnectionStatus
import com.example.model.GestureAction
import com.example.model.TouchpadSettings
import com.example.ui.components.FloatModeOverlay
import com.example.ui.components.TouchpadSurface
import com.example.ui.screens.TouchpadScreenContent
import com.example.ui.theme.MyApplicationTheme
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TouchpadSurfaceUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun testSettings(): TouchpadSettings = TouchpadSettings(
        pointerSensitivity = 1.0f,
        accelerationProfile = AccelerationProfile.LINEAR,
        tapToClick = true,
        showPhysicalButtons = true
    )

    private class Trace {
        val presses = mutableListOf<Int>()
        val wheel = mutableListOf<Int>()
        val actions = mutableListOf<GestureAction>()
        val engine = TouchpadEngine(
            settings = TouchpadSettings(),
            onSendMouse = { buttons, _, _, scroll ->
                if (buttons.toInt() != 0) presses.add(buttons.toInt())
                if (scroll != 0) wheel.add(scroll)
            },
            onTriggerAction = { actions.add(it) }
        )
    }

    private fun TouchInjectionScope.contact(count: Int) {
        repeat(count) { down(it, center + Offset(0f, (it - 1) * 20f)) }
    }

    private fun TouchInjectionScope.shift(count: Int, delta: Offset, elapsed: Long = 16L) {
        repeat(count) { updatePointerBy(it, delta) }
        move(elapsed)
    }

    @Test
    @Config(qualifiers = "w600dp-h600dp")
    fun tapAndSwipeBoundariesUseEventTimeAndPixels() {
        val trace = Trace()
        var scale by mutableStateOf(1f)
        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(scale)) {
                TouchpadSurface(engine = trace.engine, modifier = Modifier.fillMaxSize())
            }
        }
        val pad = composeTestRule.onNodeWithTag("main_touchpad_surface")
        for (density in listOf(1f, 2f)) {
            scale = density
            composeTestRule.waitForIdle()
            for ((ms, px) in listOf(349L to 24f, 350L to 24f, 351L to 24f, 349L to 25f, 349L to 26f)) {
                trace.presses.clear()
                pad.performTouchInput {
                    contact(3)
                    shift(3, Offset(px, 0f), ms)
                    up(2); up(1); up(0)
                }
                val expected = if (ms == 349L && px == 24f) listOf(4) else emptyList()
                assertEquals("density=$density, ${ms}ms, ${px}px", expected, trace.presses)
                assertTrue(trace.actions.isEmpty())
            }
            for (px in listOf(79f, 80f, 81f, 50f * density)) {
                trace.actions.clear()
                trace.presses.clear()
                pad.performTouchInput {
                    contact(3)
                    shift(3, Offset(px, 0f))
                    up(2); up(1); up(0)
                }
                val expected = if (px > 80f) listOf(GestureAction.CYCLE_APPS_FORWARD) else emptyList()
                assertEquals("density=$density, ${px}px", expected, trace.actions)
                assertTrue(trace.presses.isEmpty())
            }
            trace.actions.clear()
        }
    }

    @Test
    @Config(qualifiers = "w600dp-h600dp")
    fun reversedScrollAndEarlierCursorMotionDoNotTriggerReleaseActions() {
        val trace = Trace()
        composeTestRule.setContent {
            TouchpadSurface(engine = trace.engine, modifier = Modifier.fillMaxSize())
        }
        val pad = composeTestRule.onNodeWithTag("main_touchpad_surface")
        pad.performTouchInput {
            contact(2)
            shift(2, Offset(0f, 40f), 100)
            shift(2, Offset(0f, -40f), 100)
            up(1); up(0)
        }
        assertTrue(trace.wheel.any { it > 0 } && trace.wheel.any { it < 0 })
        assertTrue("Unexpected click after scroll: ${trace.presses}", trace.presses.isEmpty())
        pad.performTouchInput {
            down(0, center)
            moveBy(Offset(90f, 0f))
            down(1, center + Offset(90f, 20f))
            down(2, center + Offset(90f, 40f))
            up(2); up(1); up(0)
        }
        assertTrue(trace.actions.isEmpty())
        assertTrue(trace.presses.isEmpty())
    }

    @Test
    @Config(qualifiers = "w600dp-h600dp")
    fun replacingMainWithFloatCancelsContactAndBothSurfacesDispatchOnce() {
        val trace = Trace()
        var floating by mutableStateOf(false)
        composeTestRule.setContent {
            MyApplicationTheme {
                if (floating) {
                    Box(Modifier.size(400.dp, 300.dp)) {
                        TouchpadSurface(
                            engine = trace.engine,
                            modifier = Modifier.fillMaxSize(),
                            surfaceTestTag = "float_touchpad_surface",
                            showGestureHints = false
                        )
                        FloatModeOverlay(status = ConnectionStatus.CONNECTED, onExitFloat = {})
                    }
                } else {
                    TouchpadScreenContent(
                        engine = trace.engine, settings = testSettings(),
                        onSensitivityChange = {}, onButtonHaptic = {}
                    )
                }
            }
        }
        for (tag in listOf("main_touchpad_surface", "float_touchpad_surface")) {
            val pad = composeTestRule.onNodeWithTag(tag)
            pad.performTouchInput { click() }
            pad.performTouchInput {
                contact(3)
                shift(3, Offset(81f, 0f))
                up(2)
                advanceEventTime(30)
                up(1)
                advanceEventTime(30)
                up(0)
            }
            assertEquals(listOf(1), trace.presses)
            assertEquals(listOf(GestureAction.CYCLE_APPS_FORWARD), trace.actions)
            trace.actions.clear()
            trace.presses.clear()
            if (!floating) {
                pad.performTouchInput { contact(3); shift(3, Offset(81f, 0f)) }
                floating = true
                composeTestRule.waitForIdle()
                composeTestRule.onNodeWithTag("float_touchpad_surface").performTouchInput {
                    up(2); up(1); up(0)
                }
                assertTrue(trace.presses.isEmpty() && trace.actions.isEmpty())
            }
        }
    }

    @Test
    @Config(qualifiers = "w600dp-h600dp")
    fun `AC-10 float touchpad surface drag emits nonzero dx dy and tap triggers left click`() {
        val sentEvents = mutableListOf<Triple<Byte, Int, Int>>()
        val engine = TouchpadEngine(
            settings = testSettings(),
            onSendMouse = { btn, dx, dy, _ ->
                sentEvents.add(Triple(btn, dx, dy))
            },
            onTriggerAction = {}
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                Box(modifier = Modifier.size(400.dp, 300.dp)) {
                    TouchpadSurface(
                        engine = engine,
                        modifier = Modifier.fillMaxSize(),
                        showGestureHints = false,
                        surfaceTestTag = "float_touchpad_surface"
                    )
                    FloatModeOverlay(
                        status = ConnectionStatus.CONNECTED,
                        onExitFloat = {}
                    )
                }
            }
        }

        // Gesture hints must be hidden when showGestureHints = false
        composeTestRule.onNodeWithText("1-Finger: Cursor").assertDoesNotExist()

        // 1-finger drag must pass through FloatModeOverlay and emit nonzero dx/dy
        composeTestRule.onNodeWithTag("float_touchpad_surface").performTouchInput {
            down(center)
            moveBy(Offset(100f, 50f))
            up()
        }
        composeTestRule.waitForIdle()

        assertTrue(
            "Expected nonzero dx or dy from drag on float_touchpad_surface, got: $sentEvents",
            sentEvents.any { (_, dx, dy) -> dx != 0 || dy != 0 }
        )

        // 1-finger tap must trigger left click (btn bit 1 set)
        sentEvents.clear()
        composeTestRule.onNodeWithTag("float_touchpad_surface").performTouchInput {
            click()
        }
        composeTestRule.waitForIdle()

        assertTrue(
            "Expected left-click mouse report (bit 1 set), got: $sentEvents",
            sentEvents.any { (btn, _, _) -> (btn.toInt() and 1) != 0 }
        )
    }

    @Test
    @Config(qualifiers = "w1600dp-h900dp")
    fun `AC-5 main touchpad surface expands beyond 1000dp inside 1600x900dp host`() {
        val engine = TouchpadEngine(
            settings = testSettings(),
            onSendMouse = { _, _, _, _ -> },
            onTriggerAction = {}
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                Box(modifier = Modifier.size(1600.dp, 900.dp)) {
                    TouchpadScreenContent(
                        engine = engine,
                        settings = testSettings(),
                        onSensitivityChange = {},
                        onButtonHaptic = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("touchpad_quick_controls").assertIsDisplayed()
        composeTestRule.onNodeWithTag("physical_buttons_bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("1-Finger: Cursor").assertIsDisplayed()

        val bounds = composeTestRule.onNodeWithTag("main_touchpad_surface").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected main_touchpad_surface width > 1000.dp, was ${bounds.width}",
            bounds.width > 1000.dp
        )
    }

    @Test
    @Config(qualifiers = "w600dp-h800dp")
    fun `AC-6 float toggle button invokes onToggleFloat and meets 48dp touch target and a11y`() {
        var toggleCount = 0
        val engine = TouchpadEngine(
            settings = testSettings(),
            onSendMouse = { _, _, _, _ -> },
            onTriggerAction = {}
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                Box(modifier = Modifier.size(480.dp, 640.dp)) {
                    TouchpadScreenContent(
                        engine = engine,
                        settings = testSettings(),
                        onSensitivityChange = {},
                        onButtonHaptic = {},
                        onToggleFloat = { toggleCount++ }
                    )
                }
            }
        }

        val toggleNode = composeTestRule.onNodeWithTag("float_toggle_button")
        toggleNode.assertIsDisplayed()
        toggleNode.assertContentDescriptionEquals("Enter float mode")
        val toggleBounds = toggleNode.getUnclippedBoundsInRoot()
        assertTrue("float_toggle_button width >= 48.dp, was ${toggleBounds.width}", toggleBounds.width >= 48.dp)
        assertTrue("float_toggle_button height >= 48.dp, was ${toggleBounds.height}", toggleBounds.height >= 48.dp)
        toggleNode.performClick()
        assertEquals(1, toggleCount)
    }

    @Test
    fun `AC-6 float exit button invokes onExitFloat and meets 48dp touch target and a11y`() {
        var exitCount = 0

        composeTestRule.setContent {
            MyApplicationTheme {
                Box(modifier = Modifier.size(300.dp, 220.dp)) {
                    FloatModeOverlay(
                        status = ConnectionStatus.CONNECTED,
                        onExitFloat = { exitCount++ }
                    )
                }
            }
        }

        val exitNode = composeTestRule.onNodeWithTag("float_exit_button")
        exitNode.assertIsDisplayed()
        exitNode.assertContentDescriptionEquals("Exit float mode")
        val exitBounds = exitNode.getUnclippedBoundsInRoot()
        assertTrue("float_exit_button width >= 48.dp, was ${exitBounds.width}", exitBounds.width >= 48.dp)
        assertTrue("float_exit_button height >= 48.dp, was ${exitBounds.height}", exitBounds.height >= 48.dp)
        exitNode.performClick()
        assertEquals(1, exitCount)
    }

    @Test
    fun `AC-6 float status dot exposes ConnectionStatus label as contentDescription`() {
        var status by mutableStateOf(ConnectionStatus.DISCONNECTED)

        composeTestRule.setContent {
            MyApplicationTheme {
                Box(modifier = Modifier.size(300.dp, 220.dp)) {
                    FloatModeOverlay(
                        status = status,
                        onExitFloat = {}
                    )
                }
            }
        }

        for (nextStatus in ConnectionStatus.entries) {
            status = nextStatus
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("float_status_dot")
                .assertContentDescriptionEquals(nextStatus.label)
        }
    }

    @Test
    @Config(qualifiers = "w600dp-h600dp")
    fun `AC-4 touchpad surface dynamically fills host constraints from 400x300dp to 320x240dp`() {
        val engine = TouchpadEngine(
            settings = testSettings(),
            onSendMouse = { _, _, _, _ -> },
            onTriggerAction = {}
        )
        var hostWidth by mutableStateOf(400.dp)
        var hostHeight by mutableStateOf(300.dp)

        composeTestRule.setContent {
            MyApplicationTheme {
                Box(modifier = Modifier.size(hostWidth, hostHeight)) {
                    TouchpadSurface(
                        engine = engine,
                        modifier = Modifier.fillMaxSize(),
                        surfaceTestTag = "main_touchpad_surface"
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        val initialBounds = composeTestRule.onNodeWithTag("main_touchpad_surface").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected initial width ~400.dp (+/-1.dp), was ${initialBounds.width}",
            abs(initialBounds.width.value - 400f) <= 1f
        )
        assertTrue(
            "Expected initial height ~300.dp (+/-1.dp), was ${initialBounds.height}",
            abs(initialBounds.height.value - 300f) <= 1f
        )

        hostWidth = 320.dp
        hostHeight = 240.dp
        composeTestRule.waitForIdle()

        val resizedBounds = composeTestRule.onNodeWithTag("main_touchpad_surface").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected resized width ~320.dp (+/-1.dp), was ${resizedBounds.width}",
            abs(resizedBounds.width.value - 320f) <= 1f
        )
        assertTrue(
            "Expected resized height ~240.dp (+/-1.dp), was ${resizedBounds.height}",
            abs(resizedBounds.height.value - 240f) <= 1f
        )
    }

    @Test
    @Config(qualifiers = "w600dp-h600dp")
    fun batchedScrollDoesNotClickAfterCrossingTapThreshold() {
        checkBatchedMove(40f, 16f, listOf(-1), emptyList())
    }

    @Test
    @Config(qualifiers = "w600dp-h600dp")
    fun batchedMoveBelowTapThresholdStillTaps() {
        checkBatchedMove(24f, 5f, emptyList(), listOf(2))
    }

    @Test
    @Config(qualifiers = "w600dp-h600dp")
    fun batchedMoveAtTapThresholdCancelsTapWithoutScrolling() {
        checkBatchedMove(25f, 5f, emptyList(), emptyList())
    }

    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    private fun checkBatchedMove(
        peak: Float,
        end: Float,
        expectedWheel: List<Int>,
        expectedPresses: List<Int>
    ) {
        val trace = Trace()
        composeTestRule.setContent {
            TouchpadSurface(engine = trace.engine, modifier = Modifier.fillMaxSize())
        }
        composeTestRule.onNodeWithTag("main_touchpad_surface").performTouchInput {
            contact(2)
            repeat(2) { updatePointerBy(it, Offset(0f, end)) }
            moveWithHistoryMultiPointer(
                listOf(-50L),
                List(2) { listOf(center + Offset(0f, (it - 1) * 20f + peak)) },
                100L
            )
            up(1)
            up(0)
        }
        assertEquals(expectedWheel, trace.wheel)
        assertEquals(expectedPresses, trace.presses)
    }
}
