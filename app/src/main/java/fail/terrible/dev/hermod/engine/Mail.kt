// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.engine

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MailPending(
    val kind: String,
    val id: String,
    @SerialName("applies_at") val at: Long? = null,
) {
    val approvable get() = kind == "reset" && at != null
    override fun toString() = "MailPending"
}

@Serializable
data class MailStatus(
    @SerialName("verified_at") val verified: Long? = null,
    val pending: List<MailPending> = emptyList(),
)

@Serializable
data class MailPolicy(
    val ready: Boolean,
    val require: Boolean,
    @SerialName("password_reset") val reset: Boolean,
    @SerialName("wait_seconds") val seconds: Int,
    @SerialName("accounts_per_address") val limit: Int,
    val rules: String,
)

@Serializable
class MailReply(
    val event: String,
    val status: MailStatus? = null,
    val policy: MailPolicy? = null,
    val pending: MailPending? = null,
    @SerialName("verified_at") val verified: Long? = null,
    val rules: String? = null,
    val message: String? = null,
)

data class MailState(
    val prompt: EngineEvent.MailPrompt? = null,
    val policy: MailPolicy? = null,
    val status: MailStatus = MailStatus(),
    val notices: List<MailPending> = emptyList(),
    val rules: String? = null,
    // Track the open form's progress only. No input goes into connection state.
    val requestingCode: Boolean = false,
    val changing: Boolean = false,
    val verifying: Boolean = false,
    val completed: Long = 0,
    val changeError: String? = null,
    val problem: String? = null,
    val sent: Boolean = false,
) {
    val closure get() = status.pending.firstOrNull { it.kind == "closure" }

    fun cancelChange() = copy(requestingCode = false, changing = false, verifying = false, changeError = null)

    fun receive(reply: MailReply): MailState = when (reply.event) {
        "status" -> {
            val current = requireNotNull(reply.status)
            val updated = copy(status = current, notices = notices.filter { it in current.pending }, problem = null)
            if (verifying && current.verified != null) updated.cancelChange().copy(completed = completed + 1) else updated
        }
        "notice" -> {
            val next = requireNotNull(reply.pending)
            copy(
                status = status.copy(pending = status.pending.filterNot { it.kind == next.kind } + next),
                notices = notices.filterNot { it.kind == next.kind } + next,
            )
        }
        "rules" -> copy(rules = reply.rules)
        "policy" -> copy(policy = reply.policy, problem = null)
        "change_code" -> if (requestingCode) copy(requestingCode = false, changing = true, problem = null) else this
        "changed" -> cancelChange().copy(
            status = MailStatus(reply.verified, status.pending.filter { it.kind == "closure" }),
            notices = notices.filter { it.kind == "closure" },
            completed = completed + 1, problem = null,
        )
        "problem" -> if (requestingCode || verifying) {
            copy(requestingCode = false, verifying = false, changeError = reply.message)
        } else copy(problem = reply.message)
        "sent" -> copy(sent = true, problem = null)
        else -> this
    }
}
