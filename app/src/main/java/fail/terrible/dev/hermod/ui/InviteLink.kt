// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import java.net.URI
import java.net.URLDecoder

/**
 * A server invitation, typed, pasted, scanned or opened: a bare code, or a
 * `hermod://invite?domain=DOMAIN&server=URL&code=CODE` link from an invite's page or QR code.
 * The server takes only the code, so a link is read here and never sent whole. As hermod-core's
 * `invite_code`.
 */
object InviteLink {
    /** An invitation's code, and the server it is for when it came as a link. Never logged. */
    class Invite(val code: String, val domain: String?, val server: String?) {
        override fun toString() = "Invite(domain=$domain)"
    }

    private val CODE = Regex("[A-Za-z0-9_-]{16,64}")

    /** Only the fragment names an invitation. The web origin is never contacted. */
    fun isLink(link: String): Boolean {
        val value = link.trim().trim('<', '>').trim()
        return value.startsWith("hermod://invite", ignoreCase = true) ||
            JoinRules.webFragment(value)?.startsWith("invite?") == true
    }

    /** The invitation in [text], or null when it is neither a code nor an invitation link. */
    fun parse(text: String): Invite? {
        val t = text.trim().trim('<', '>').trim()
        if (!isLink(t)) {
            // A code read out or typed in groups: its spaces are not part of it.
            val code = t.filterNot { it.isWhitespace() }
            return if (CODE.matches(code)) Invite(code, null, null) else null
        }
        val web = JoinRules.webFragment(t)
        val uri = runCatching { URI(if (web == null) t else "hermod://$web") }.getOrNull() ?: return null
        if (!uri.host.equals("invite", ignoreCase = true) || uri.rawUserInfo != null ||
            uri.port != -1 || uri.rawPath.isNotEmpty() || uri.rawFragment != null) return null
        val query = mutableMapOf<String, String>()
        for (pair in (uri.rawQuery ?: return null).split('&')) {
            val key = pair.substringBefore('=')
            if (key !in setOf("code", "domain", "server") || key in query) return null
            val value = runCatching { URLDecoder.decode(pair.substringAfter('=', ""), "UTF-8") }.getOrNull() ?: return null
            if (value.isBlank() || value.any { it.isISOControl() }) return null
            query[key] = value
        }
        val domain = query["domain"] ?: return null
        if (runCatching { java.net.IDN.toASCII(domain, java.net.IDN.USE_STD3_ASCII_RULES) }.isFailure) return null
        query["server"]?.let { server ->
            val address = runCatching { URI(server) }.getOrNull() ?: return null
            if (address.scheme !in setOf("wss", "ws") || address.host == null || address.rawUserInfo != null ||
                address.rawFragment != null) return null
        }
        val code = query["code"]?.takeIf { CODE.matches(it) } ?: return null
        return Invite(code, domain, query["server"])
    }
}
