package com.example.engine

import androidx.compose.ui.geometry.Offset

/** One contact sequence, discarded without dispatch if the touch surface disappears. */
internal class GestureTracker(private val startMillis: Long) {
    private val origins = mutableMapOf<Long, Offset>()
    private var tapEligible = true
    private var peakCount = 0
    private var lastMillis = startMillis
    private var swipe = Offset.Zero

    fun trackContact(id: Long, position: Offset) {
        if (!tapEligible) return
        val origin = origins.getOrPut(id) { position }
        // Crossing slop disqualifies a tap even when the finger returns to its origin.
        if ((position - origin).getDistanceSquared() >= TAP_PX * TAP_PX) tapEligible = false
    }

    fun move(now: Long, count: Int, membershipChanged: Boolean, delta: Offset, engine: TouchpadEngine) {
        val elapsed = (now - lastMillis).coerceAtLeast(1L)
        lastMillis = now
        peakCount = maxOf(peakCount, count)
        when (count) {
            1 -> engine.processPointerMove(delta.x, delta.y, elapsed)
            2 -> engine.processScroll(delta.y, delta.x)
            // Freeze the peak group's displacement during staggered lift. Never
            // inherit cursor, scroll or a different group's motion on entry.
            3, 4 -> if (count == peakCount) {
                swipe = if (membershipChanged) Offset.Zero else swipe + delta
            }
        }
    }

    fun finish(now: Long, engine: TouchpadEngine) {
        if (tapEligible && now - startMillis in 0L until TAP_MS) {
            when (peakCount) {
                1 -> engine.handleOneFingerTap()
                2 -> engine.handleTwoFingerTap()
                3 -> engine.handleThreeFingerTap()
                4 -> engine.handleFourFingerTap()
            }
        } else if (peakCount in 3..4 && swipe.getDistanceSquared() > SWIPE_PX * SWIPE_PX) {
            engine.handleSwipe(peakCount, swipe.x, swipe.y)
        }
    }

    private companion object {
        const val TAP_MS = 350L
        const val TAP_PX = 25f
        const val SWIPE_PX = 80f
    }
}
