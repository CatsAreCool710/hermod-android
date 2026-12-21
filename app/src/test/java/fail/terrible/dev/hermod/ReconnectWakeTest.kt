// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod

import fail.terrible.dev.hermod.audio.HeadsetHold
import fail.terrible.dev.hermod.audio.lostMicrophone
import fail.terrible.dev.hermod.engine.ConnectionState.Phase
import org.junit.Assert.assertEquals
import org.junit.Test

class HeadsetHoldTest {
    @Test
    fun losingTheRoutedMicrophoneEndsAHeldPressEvenWithoutKeyUp() {
        val events = mutableListOf<String>()
        val hold = HeadsetHold({ events += "ask" }, { events += "stop" })
        hold.press(false)
        assertEquals(false, lostMicrophone(true, 7, 8, 9, true))
        assertEquals(false, lostMicrophone(false, 7, 8, 7, true))
        assertEquals(true, lostMicrophone(true, 7, 8, 8, false))
        assertEquals(true, lostMicrophone(true, 0, null, 7, true))
        assertEquals(false, lostMicrophone(true, 0, null, 9, false))
        if (lostMicrophone(true, 7, 8, 7, true)) {
            events += "stop"
            hold.ended()
        }
        hold.release()
        hold.press(false)
        hold.release()
        assertEquals(listOf("ask", "stop", "ask", "stop"), events)
    }

    @Test
    fun aRapidReplyNeedsAnotherPress() {
        val events = mutableListOf<String>()
        val hold = HeadsetHold({ events += "ask" }, { events += "stop" })
        hold.press(false)
        hold.release()
        // While the previous turn ends, a busy press cannot carry over.
        hold.press(true)
        hold.ended()
        hold.release()
        assertEquals(listOf("ask", "stop"), events)
        hold.press(false)
        hold.release()
        assertEquals(listOf("ask", "stop", "ask", "stop"), events)
    }

    @Test
    fun releaseCancelsAWaitingPressExactlyOnce() {
        val events = mutableListOf<String>()
        val hold = HeadsetHold({ events += "ask" }, { events += "stop" })
        hold.press(false)
        hold.press(false)
        hold.release()
        hold.release()
        assertEquals(listOf("ask", "stop"), events)
    }

    @Test
    fun aRefusedOrUnrelatedPressCannotStopSomeoneElsesTurn() {
        val events = mutableListOf<String>()
        val hold = HeadsetHold({ events += "ask" }, { events += "stop" })
        hold.press(false)
        hold.ended()
        hold.press(true)
        hold.release()
        assertEquals(listOf("ask"), events)
    }
}

class ReconnectWakeTest {
    private val log = mutableListOf<String>()
    private val wake = ReconnectWake(acquire = { log += "acquire $it" }, release = { log += "release" })

    @Test
    fun heldWhileReconnectingAndGivenBackOnceConnected() {
        wake.phase(Phase.CONNECTED)
        wake.phase(Phase.RECONNECTING)
        wake.phase(Phase.CONNECTED)
        assertEquals(listOf("acquire ${ReconnectWake.HOLD_MS}", "release"), log)
    }

    @Test
    fun takenOnceForAConnectionThatKeepsTrying() {
        // Connecting, then reconnecting again before it got in: one bounded hold, not a new one
        // for each try, so a server that stays down does not keep the phone awake.
        wake.phase(Phase.CONNECTING)
        wake.phase(Phase.RECONNECTING)
        wake.phase(Phase.RECONNECTING)
        assertEquals(listOf("acquire ${ReconnectWake.HOLD_MS}"), log)
    }

    @Test
    fun givenBackWhenLoggedOutOrTheServiceEnds() {
        wake.phase(Phase.CONNECTING)
        wake.phase(Phase.LOGGED_OUT)
        wake.phase(Phase.RECONNECTING)
        wake.end()
        wake.end()
        assertEquals(listOf("acquire ${ReconnectWake.HOLD_MS}", "release", "acquire ${ReconnectWake.HOLD_MS}", "release"), log)
    }

    @Test
    fun neverHeldWhileConnected() {
        wake.phase(Phase.CONNECTED)
        wake.phase(Phase.SECOND_FACTOR)
        wake.end()
        assertEquals(emptyList<String>(), log)
    }
}
