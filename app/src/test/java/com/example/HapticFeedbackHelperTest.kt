package com.example

import android.app.Application
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.test.core.app.ApplicationProvider
import com.example.engine.TouchpadEngine
import com.example.model.GestureAction
import com.example.model.HapticLevel
import com.example.model.TouchpadSettings
import com.example.service.HapticFeedbackHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [HapticFeedbackHelperTest.RecordingVibrator::class])
class HapticFeedbackHelperTest {
    // Count actual requests, including duplicates that a vibrating flag would hide.
    @Implements(className = "android.os.SystemVibrator", isInAndroidSdk = false)
    class RecordingVibrator {
        var available = true
        val requests = mutableListOf<VibrationEffect>()

        @Implementation
        fun hasVibrator() = available

        @Implementation
        @Suppress("UNUSED_PARAMETER")
        fun vibrate(uid: Int, pkg: String?, effect: VibrationEffect, reason: String?, attrs: VibrationAttributes?) {
            requests += effect
        }
    }

    @Test
    fun mappedSwipeRequestsOneDoubleClickUnlessOffOrHardwareUnavailable() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val manager = requireNotNull(app.getSystemService(VibratorManager::class.java))
        val vibrator = Shadow.extract<RecordingVibrator>(manager.defaultVibrator)
        val feedback = HapticFeedbackHelper(app)
        var level = HapticLevel.MEDIUM
        val engine = TouchpadEngine(
            settings = TouchpadSettings(),
            onSendMouse = { _, _, _, _ -> error("Unexpected mouse packet") },
            onTriggerAction = { action ->
                assertEquals(GestureAction.TASK_VIEW, action)
                feedback.gestureTriggered(level)
            }
        )
        engine.handleSwipe(3, 0f, -81f)
        assertEquals(listOf(VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)), vibrator.requests)

        vibrator.requests.clear()
        level = HapticLevel.OFF
        engine.handleSwipe(3, 0f, -81f)
        assertTrue(vibrator.requests.isEmpty())
        level = HapticLevel.MEDIUM
        vibrator.available = false
        engine.handleSwipe(3, 0f, -81f)
        assertTrue(vibrator.requests.isEmpty())
    }
}
