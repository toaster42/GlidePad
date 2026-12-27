package com.example

import com.example.engine.TouchpadEngine
import com.example.model.AccelerationProfile
import com.example.model.GestureAction
import com.example.model.GestureType
import com.example.model.TouchpadSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TouchpadEngineTest {

    @Test
    fun swipeRoutesOnlySupportedDirectionsOnce() {
        val actions = mutableListOf<GestureAction>()
        val engine = TouchpadEngine(
            settings = TouchpadSettings(),
            onSendMouse = { _, _, _, _ -> error("Unexpected mouse packet") },
            onTriggerAction = { actions += it }
        )
        fun checkSwipe(count: Int, x: Float, y: Float, expected: GestureAction?) {
            actions.clear()
            engine.handleSwipe(count, x, y)
            assertEquals("Swipe $count ($x, $y)", listOfNotNull(expected), actions)
        }
        checkSwipe(3, -81f, 0f, GestureAction.CYCLE_APPS_BACKWARD)
        checkSwipe(3, 81f, 0f, GestureAction.CYCLE_APPS_FORWARD)
        checkSwipe(3, 0f, -81f, GestureAction.TASK_VIEW)
        checkSwipe(3, 0f, 81f, GestureAction.SHOW_DESKTOP)
        checkSwipe(3, 60f, 60f, GestureAction.SHOW_DESKTOP)
        checkSwipe(4, -81f, 0f, GestureAction.SWITCH_DESKTOP_LEFT)
        checkSwipe(4, 81f, 0f, GestureAction.SWITCH_DESKTOP_RIGHT)
        checkSwipe(4, 0f, 81f, null)
        checkSwipe(4, 0f, -81f, null)
        checkSwipe(4, 60f, 60f, null)
        checkSwipe(5, 81f, 0f, null)
        engine.updateSettings(TouchpadSettings(gestures = mapOf(
            GestureType.THREE_FINGER_SWIPE_UP to GestureAction.NONE
        )))
        checkSwipe(3, 0f, -81f, null)
        checkSwipe(3, 0f, 81f, null)
    }

    @Test
    fun enabledTapsEmitPressReleasePairsAndDisabledTapsStaySilent() {
        val buttons = mutableListOf<Int>()
        val engine = TouchpadEngine(
            settings = TouchpadSettings(),
            onSendMouse = { mask, _, _, _ -> buttons += mask.toInt() },
            onTriggerAction = { error("Unexpected desktop action: $it") }
        )
        engine.handleOneFingerTap()
        engine.handleTwoFingerTap()
        engine.handleThreeFingerTap()
        assertEquals(listOf(1, 0, 2, 0, 4, 0), buttons)

        buttons.clear()
        engine.updateSettings(TouchpadSettings(tapToClick = false, twoFingerRightClick = false))
        engine.handleOneFingerTap()
        engine.handleTwoFingerTap()
        assertTrue(buttons.isEmpty())
    }

    @Test
    fun testLinearAccelerationDirectOutput() {
        var sentDx = 0
        var sentDy = 0

        val settings = TouchpadSettings(
            pointerSensitivity = 1.0f,
            accelerationProfile = AccelerationProfile.LINEAR
        )

        val engine = TouchpadEngine(
            settings = settings,
            onSendMouse = { _, dx, dy, _ ->
                sentDx = dx
                sentDy = dy
            },
            onTriggerAction = {}
        )

        engine.processPointerMove(10f, 20f, 16L)
        assertEquals(10, sentDx)
        assertEquals(20, sentDy)
    }

    @Test
    fun testSensitivityMultiplierScaling() {
        var sentDx = 0
        var sentDy = 0

        val settings = TouchpadSettings(
            pointerSensitivity = 2.0f,
            accelerationProfile = AccelerationProfile.LINEAR
        )

        val engine = TouchpadEngine(
            settings = settings,
            onSendMouse = { _, dx, dy, _ ->
                sentDx = dx
                sentDy = dy
            },
            onTriggerAction = {}
        )

        engine.processPointerMove(15f, 10f, 16L)
        assertEquals(30, sentDx)
        assertEquals(20, sentDy)
    }

    @Test
    fun testNaturalScrollDirection() {
        var sentWheel = 0

        val naturalSettings = TouchpadSettings(
            naturalScroll = true,
            scrollSensitivity = 1.0f
        )

        val engine = TouchpadEngine(
            settings = naturalSettings,
            onSendMouse = { _, _, _, wheel ->
                sentWheel = wheel
            },
            onTriggerAction = {}
        )

        engine.processScroll(48f, 0f)
        assertTrue(sentWheel < 0)
    }

    @Test
    fun testOneFingerTapLeftClick() {
        var clickCount = 0
        val settings = TouchpadSettings(
            tapToClick = true,
            gestures = mapOf(GestureType.ONE_FINGER_TAP to GestureAction.LEFT_CLICK)
        )
        val engine = TouchpadEngine(
            settings = settings,
            onSendMouse = { btn, _, _, _ ->
                if ((btn.toInt() and 1) != 0) clickCount++
            },
            onTriggerAction = {}
        )
        engine.handleOneFingerTap()
        assertTrue(clickCount > 0)
    }

    @Test
    fun testGestureTapActionTriggered() {
        var triggeredAction: GestureAction? = null

        val settings = TouchpadSettings(
            gestures = mapOf(GestureType.THREE_FINGER_TAP to GestureAction.TASK_VIEW)
        )

        val engine = TouchpadEngine(
            settings = settings,
            onSendMouse = { _, _, _, _ -> },
            onTriggerAction = { action ->
                triggeredAction = action
            }
        )

        engine.handleThreeFingerTap()
        assertEquals(GestureAction.TASK_VIEW, triggeredAction)
    }

    @Test
    fun testIsDraggingStateFlowTracksStartAndStopDrag() {
        val sentButtons = mutableListOf<Byte>()
        val engine = TouchpadEngine(
            settings = TouchpadSettings(),
            onSendMouse = { btn, _, _, _ -> sentButtons.add(btn) },
            onTriggerAction = {}
        )

        assertFalse(engine.isDragging.value)

        // stopDrag when idle is a no-op
        engine.stopDrag()
        assertFalse(engine.isDragging.value)
        assertTrue(sentButtons.isEmpty())

        engine.startDrag()
        assertTrue(engine.isDragging.value)
        assertEquals(listOf(1.toByte()), sentButtons)

        engine.stopDrag()
        assertFalse(engine.isDragging.value)
        assertEquals(listOf(1.toByte(), 0.toByte()), sentButtons)
    }
}
