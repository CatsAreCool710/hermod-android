// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.engine

import fail.terrible.dev.hermod.engine.BrowserLoginFlow.Step
import fail.terrible.dev.hermod.ui.spokenCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserLoginFlowTest {
    private class FakeCode(private val approve: () -> Unit = {}) : BrowserLoginFlow.Code {
        override val userCode = "BCDF-GHJK"
        override val page = "https://hermod.test/oauth/device?user_code=BCDF-GHJK"
        override val expiresInSeconds = 600L
        var canceled = false
        override fun finish() = approve()
        override fun cancel() { canceled = true }
    }

    private class Run(code: () -> BrowserLoginFlow.Code) {
        val logins = mutableListOf<Pair<String, Boolean>>()
        val steps = mutableListOf<Step>()
        val flow: BrowserLoginFlow = BrowserLoginFlow(
            begin = { _, _ -> code() },
            logIn = { _, address, _, stay -> logins += address to stay },
            work = { it() },
        )
    }

    @Test
    fun stayingLogsInOnceApproved() {
        val run = Run { FakeCode() }
        run.flow.start("kim@hermod.test", "", stay = true)
        assertEquals(listOf("kim@hermod.test" to true), run.logins)
        assertEquals(Step.Idle, run.flow.step.value)
    }

    @Test
    fun notStayingAsksOnceApproved() {
        val run = Run { FakeCode() }
        run.flow.start("kim@hermod.test", "", stay = false)
        assertEquals(Step.AskStay, run.flow.step.value)
        assertTrue(run.logins.isEmpty())
        run.flow.answerStay(false)
        assertEquals(listOf("kim@hermod.test" to false), run.logins)
        // Each code logs in once.
        run.flow.answerStay(true)
        assertEquals(1, run.logins.size)
    }

    @Test
    fun theCodeAndPageAreShownWhileWaiting() {
        lateinit var flow: BrowserLoginFlow
        var seen: Step? = null
        flow = BrowserLoginFlow(
            begin = { _, _ -> FakeCode { seen = flow.step.value } },
            logIn = { _, _, _, _ -> },
            work = { it() },
        )
        flow.start("kim@hermod.test", "", stay = true)
        assertEquals(Step.Waiting("BCDF-GHJK", "https://hermod.test/oauth/device?user_code=BCDF-GHJK", 10), seen)
    }

    @Test
    fun theEnginesWordsAreShownWhenItFails() {
        val run = Run { FakeCode { throw RuntimeException("The code expired.") } }
        run.flow.start("kim@hermod.test", "", stay = true)
        assertEquals(Step.Failed("The code expired."), run.flow.step.value)
        assertTrue(run.logins.isEmpty())
        val noServer = Run { throw RuntimeException("No Hermod server was found for hermod.test.") }
        noServer.flow.start("kim@hermod.test", "", stay = true)
        assertEquals(Step.Failed("No Hermod server was found for hermod.test."), noServer.flow.step.value)
    }

    @Test
    fun cancelingStopsWaitingAndNeverLogsIn() {
        lateinit var flow: BrowserLoginFlow
        val code = FakeCode { flow.cancel(); throw RuntimeException("Login canceled.") }
        val logins = mutableListOf<Boolean>()
        flow = BrowserLoginFlow(begin = { _, _ -> code }, logIn = { _, _, _, stay -> logins += stay }, work = { it() })
        flow.start("kim@hermod.test", "", stay = true)
        assertTrue(code.canceled)
        assertEquals(Step.Idle, flow.step.value)
        assertTrue(logins.isEmpty())
    }

    @Test
    fun serverDiscoveryChoosesPagesOrFormsAndUsesTheApprovedName() {
        val server = BrowserLoginFlow.Server("kim@example.org", "wss://example.org/ws", true)
        val logins = mutableListOf<String>()
        lateinit var flow: BrowserLoginFlow
        var mode = "web"
        val page = object : BrowserLoginFlow.Code {
            override val userCode = ""
            override val page = "https://example.org/oauth/authorize"
            override val expiresInSeconds = 900L
            override val approvedAddress = "sam@example.org"
            override fun receive(uri: String) = uri == "fail.terrible.dev.hermod:/callback"
            override fun cancel() = Unit
            override fun finish() {
                val waiting = flow.step.value as Step.Waiting
                assertTrue(flow.takePage(waiting))
                assertTrue(!flow.takePage(waiting))
                assertTrue(!flow.receive("wrong"))
                assertTrue(flow.receive("fail.terrible.dev.hermod:/callback"))
                if (mode == "pending") throw uniffi.hermod_mobile.MobileException.Pending("Waiting for an Admin.")
                if (mode == "cancel") flow.cancel()
            }
        }
        flow = BrowserLoginFlow(
            begin = { _, _ -> error("unexpected device grant") },
            open = { found, create -> assertTrue(create && found.web); page },
            resolve = {
                if (mode == "failed") error("Discovery failed.")
                server.copy(web = mode != "native")
            },
            logIn = { _, address, _, _ -> logins += address },
            work = { it() },
        )
        fun start() = flow.startPage("example.org", stay = true, create = true, device = false)
        start()
        assertTrue(!flow.receive("fail.terrible.dev.hermod:/callback"))
        mode = "native"
        start()
        assertEquals(Step.Native(server.copy(web = false), true), flow.step.value)
        mode = "pending"
        start()
        assertEquals(Step.Pending("Waiting for an Admin."), flow.step.value)
        mode = "failed"
        start()
        assertEquals(Step.Failed("Discovery failed."), flow.step.value)
        mode = "cancel"
        start()
        assertEquals(Step.Idle, flow.step.value)
        assertEquals(listOf("sam@example.org"), logins)
    }

    @Test
    fun codesAreReadACharacterAtATime() {
        assertEquals("B C D F - G H J K", spokenCode("BCDF-GHJK"))
    }
}
