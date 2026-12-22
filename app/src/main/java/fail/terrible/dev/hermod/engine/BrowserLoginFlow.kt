// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Discovery chooses the native forms or a browser. A browser may return through the app
 * callback, or a person can approve a device code elsewhere. The login token and PKCE
 * verifier stay in the engine.
 *
 * The engine's calls block, so [work] runs them off the main thread; tests run them at once.
 * When Stay logged in was off, the person is asked once the code is approved, since the browser's
 * own login is used up and only the one the server gives in exchange can be kept.
 */
class BrowserLoginFlow(
    private val begin: (server: String, address: String) -> Code,
    private val logIn: (code: Code, address: String, server: String, stay: Boolean) -> Unit,
    private val work: (() -> Unit) -> Unit,
    private val resolve: (String) -> Server = { error("Discovery unavailable") },
    private val open: (Server, Boolean) -> Code = { _, _ -> error("Browser unavailable") },
) {
    /** One code from the server, as [uniffi.hermod_mobile.BrowserLogin] gives it. */
    data class Server(val address: String, val socket: String, val web: Boolean)

    interface Code {
        val approvedAddress: String get() = ""
        fun receive(uri: String): Boolean = false
        val userCode: String
        val page: String
        val expiresInSeconds: Long
        /** Blocks until the code is approved; throws with the engine's words otherwise. */
        fun finish()
        fun cancel()
    }

    sealed interface Step {
        data object Idle : Step
        data object Starting : Step
        data class Waiting(val userCode: String, val page: String, val minutes: Long) : Step {
            override fun toString() = "Waiting"
        }
        data class Native(val server: Server, val create: Boolean) : Step
        data class Pending(val message: String) : Step
        data object AskStay : Step
        data class Failed(val message: String) : Step
    }

    private val mutableStep = MutableStateFlow<Step>(Step.Idle)
    val step: StateFlow<Step> = mutableStep.asStateFlow()

    // Recreating the screen must not reopen a tab that the user just left.
    private var opened = false

    @Synchronized
    fun takePage(step: Step.Waiting): Boolean {
        if (opened || step !== mutableStep.value) return false
        opened = true
        return true
    }

    private var generation = 0
    private var code: Code? = null
    private var address = ""
    private var server = ""

    /** Device codes remain available as a fallback. */
    fun start(address: String, server: String, stay: Boolean) =
        run(stay, create = false, device = true) { Server(address, server, true) }

    fun startPage(input: String, stay: Boolean, create: Boolean, device: Boolean) =
        run(stay, create, device) { resolve(input) }

    private fun run(stay: Boolean, create: Boolean, device: Boolean, find: () -> Server) {
        val mine = synchronized(this) {
            cancel()
            mutableStep.value = Step.Starting
            generation
        }
        work {
            try {
                val found = find()
                synchronized(this) {
                    if (mine != generation) return@work
                    if (!found.web) {
                        mutableStep.value = Step.Native(found, create)
                        return@work
                    }
                }
                val got = if (device) begin(found.socket, found.address) else open(found, create)
                synchronized(this) {
                    if (mine != generation) {
                        got.cancel()
                        return@work
                    }
                    opened = false
                    code = got
                    address = found.address
                    server = found.socket
                    mutableStep.value = Step.Waiting(got.userCode, got.page, (got.expiresInSeconds + 59) / 60)
                }
                got.finish()
                approved(mine, got, stay)
            } catch (e: Exception) {
                fail(mine, e)
            }
        }
    }

    @Synchronized
    fun receive(uri: String): Boolean = mutableStep.value is Step.Waiting && code?.receive(uri) == true

    @Synchronized
    private fun fail(mine: Int, e: Exception) {
        if (mine != generation) return
        code = null
        val message = (e as? uniffi.hermod_mobile.MobileException.Login)?.v1 ?: e.message?.trim().orEmpty()
        mutableStep.value = if (e is uniffi.hermod_mobile.MobileException.Pending) {
            Step.Pending(e.v1)
        } else Step.Failed(message.ifEmpty { "The browser login failed." })
    }

    @Synchronized
    private fun approved(mine: Int, got: Code, stay: Boolean) {
        if (mine != generation) return
        if (stay) {
            finishWith(got, true)
        } else {
            mutableStep.value = Step.AskStay
        }
    }

    /** The answer to "Stay logged in on this phone?", once the code is approved. */
    @Synchronized
    fun answerStay(stay: Boolean) {
        val got = code ?: return
        if (mutableStep.value != Step.AskStay) return
        finishWith(got, stay)
    }

    private fun finishWith(got: Code, stay: Boolean) {
        code = null
        generation++
        mutableStep.value = Step.Idle
        logIn(got, got.approvedAddress.ifEmpty { address }, server, stay)
    }

    /** Stops waiting, or puts a failure away: back to the login form. */
    @Synchronized
    fun cancel() {
        generation++
        code?.cancel()
        code = null
        mutableStep.value = Step.Idle
    }
}
