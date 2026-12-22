// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.engine

/**
 * Names and addresses as the engine and the server compare them, through hermod-mobile, so a
 * form refuses a name before anything is sent and a lookup finds what someone typed.
 */
object Names {
    /** A bare name belongs to the signed-in account's server, even in a remote channel. */
    fun fullAddress(typed: String, account: String): String {
        val name = typed.trim()
        val home = account.substringAfterLast('@', "")
        return if (name.isEmpty() || '@' in name || home.isEmpty()) name else "$name@$home"
    }

    /** A label only. Commands, identity checks and reports keep the address. */
    fun label(address: String, account: String): String {
        val home = account.substringAfterLast('@', "")
        val domain = address.substringAfterLast('@', "")
        return if (domain.isNotEmpty() && !address.startsWith('@') && domain.equals(home, true)) {
            address.substringBeforeLast('@')
        } else {
            address
        }
    }

    /** Why a server would refuse a name for an account or, with [channel], a channel. */
    enum class Problem { LEADING_DASH, RESERVED }

    /**
     * What is wrong with [name], or null. [reserved] is hermod-proto's `reserved_name`, which a
     * test may stand in for.
     */
    fun problem(
        name: String,
        channel: Boolean,
        reserved: (String, Boolean) -> Boolean = { n, c -> uniffi.hermod_mobile.reservedName(n, c) },
    ): Problem? {
        val typed = name.trim()
        return when {
            typed.isEmpty() -> null
            typed.startsWith('-') -> Problem.LEADING_DASH
            reserved(typed, channel) -> Problem.RESERVED
            else -> null
        }
    }

    /** The name in an address someone typed for a new account: before the `@`, if there is one. */
    fun accountName(address: String): String = address.trim().substringBefore('@')

    /** Whether two addresses are one account: names in any letter case, domains ignoring case. */
    fun sameAddress(a: String, b: String): Boolean = uniffi.hermod_mobile.sameAddress(a, b)
}
