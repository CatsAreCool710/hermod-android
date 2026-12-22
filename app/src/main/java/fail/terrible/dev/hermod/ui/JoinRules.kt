// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * An invite link's terms (hermod-core's `LinkTerms`): how long it lasts and how many it lets in
 * (null for no end, any number), an optional label the server can read, and whoever joins with
 * it being a guest for [guest] seconds or only listening.
 */
data class LinkTerms(
    val expiresIn: Int? = DAY * 7,
    val uses: Int? = 25,
    val label: String? = null,
    val guest: Int? = null,
    val listener: Boolean = false,
) {
    /**
     * Whether the label passes hermod-proto's `TicketTerms::checked`: at most
     * [MOST_LABEL] characters, trimmed, with no control characters.
     */
    val labelOk: Boolean get() = label?.trim().orEmpty().let { l ->
        l.codePointCount(0, l.length) <= MOST_LABEL && l.none { Character.isISOControl(it) }
    }

    fun toJson(): JsonObject = buildJsonObject {
        put("expires_in", expiresIn?.let(::JsonPrimitive) ?: JsonNull)
        put("uses", uses?.let(::JsonPrimitive) ?: JsonNull)
        put("label", label?.trim()?.ifEmpty { null }?.let(::JsonPrimitive) ?: JsonNull)
        guest?.let { put("guest", it) }
        if (listener) put("listener", true)
    }

    companion object {
        const val HOUR = 3600
        const val DAY = 86_400

        /** The choices the apps offer (hermod-core's `LINK_LASTS`, `LINK_USES`, `LINK_GUEST`). */
        val LASTS: List<Int?> = listOf(HOUR, DAY, DAY * 7, null)
        val USES: List<Int?> = listOf(1, 5, 25, null)
        val GUEST: List<Int?> = listOf(null, HOUR, DAY, DAY * 7)

        /** The longest label, in characters (`MAX_TICKET_LABEL`). */
        const val MOST_LABEL = 64

        /** A guest pass lasts at most this many days (`MOST_GUEST_SECONDS`). */
        const val MOST_GUEST_DAYS = 30

        /** A contact link's terms to start with (`contact_link_terms`): 7 days, 1 person. */
        val CONTACT = LinkTerms(uses = 1)

        /** A guest pass of [days] days, held to 1 to 30. */
        fun guestDays(days: Int) = days.coerceIn(1, MOST_GUEST_DAYS) * DAY
    }
}

/** An entry of a server's public list (hermod-core's `ListedChannel`). */
data class Listed(val name: String, val inviteOnly: Boolean, val requests: Boolean)

/** What choosing Join or Ask to join on a public list's entry does, as the desktop's dialog. */
sealed interface ListChoice {
    data class Join(val address: String) : ListChoice
    data class Ask(val address: String) : ListChoice
    /** Nothing is sent; the reason is said. */
    enum class Why : ListChoice { ASK_INSTEAD, NO_REQUESTS, JOIN_INSTEAD }
}

object JoinRules {
    /** A channel's name on a list as the engine takes it: bare on the account's own server. */
    fun address(name: String, domain: String?) = if (domain == null) name else "#$name@$domain"

    fun choose(ask: Boolean, entry: Listed, domain: String?): ListChoice = when {
        !entry.inviteOnly && !ask -> ListChoice.Join(address(entry.name, domain))
        !entry.inviteOnly -> ListChoice.Why.JOIN_INSTEAD
        !entry.requests -> ListChoice.Why.NO_REQUESTS
        ask -> ListChoice.Ask(address(entry.name, domain))
        else -> ListChoice.Why.ASK_INSTEAD
    }

    /** The `hermod:` link hosts the app takes from elsewhere and asks about before joining. */
    val JOIN_HOSTS = setOf("channel", "local-channel", "contact")

    /**
     * Whether a pasted or opened link goes to the engine's question (AskJoinLink): a channel or
     * contact link. Anything else, such as an invitation to a server, joins as before.
     */
    fun asksFirst(link: String): Boolean {
        val l = link.trim()
        val fragment = webFragment(l)
        return JOIN_HOSTS.any { l.startsWith("hermod://$it/", ignoreCase = true) ||
            fragment?.startsWith("$it/") == true }
    }

    /** This is a routing check. Rust parses and confirms the account or channel. */
    fun webFragment(link: String): String? {
        val uri = runCatching { java.net.URI(link) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true) || uri.host == null ||
            uri.rawUserInfo != null || uri.rawPath != "/open" || uri.rawQuery != null) return null
        return uri.rawFragment
    }

    /** Pick the first shareable link, never a login token, from the Android share sheet. */
    fun sharedLink(text: String): String? = text.splitToSequence(Regex("\\s+"))
        .map { it.trim('<', '>', '"', '\'', '(', ')', '[', ']', ',', ';', '.') }
        .firstOrNull { asksFirst(it) || (InviteLink.isLink(it) && InviteLink.parse(it) != null) }
}
