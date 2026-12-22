// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import android.content.res.Resources
import fail.terrible.dev.hermod.engine.Names
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.engine.Availability
import fail.terrible.dev.hermod.engine.Channel
import fail.terrible.dev.hermod.engine.Role
import fail.terrible.dev.hermod.engine.Contact
import fail.terrible.dev.hermod.engine.Target

/**
 * What a list row says after its name, in the desktop app's words and order: "channel, 3 can
 * hear, 1 online, muted, 2 missed". The name comes first, on its own, so it is heard before the
 * rest.
 */
object ConversationRows {
    /**
     * A channel's details, after its name (which says its kind, [ChannelWords]): how this account
     * stands there, then who can hear and who is online, or that it's disconnected or can't be
     * reached, as hermod-core's `Item::label` says them. [now] is Unix seconds, for a guest pass.
     */
    fun channel(res: Resources, c: Channel, missed: Int, unread: Int = 0, now: Long = System.currentTimeMillis() / 1000): String = buildList {
        add(res.getString(R.string.row_channel))
        pin(res, c.pinned, c.localPinned)?.let(::add)
        c.level?.let {
            add(
                res.getString(
                    when (it) {
                        Role.MODERATOR -> R.string.row_you_are_moderator
                        Role.ADMIN -> R.string.row_you_are_admin
                        Role.OWNER -> R.string.row_you_are_owner
                    },
                ),
            )
        }
        if (c.listener) add(res.getString(R.string.row_listener))
        c.guestUntil?.let { add(res.getString(R.string.row_guest_until, ChannelWords.time(it, now))) }
        if (c.asking > 0) add(res.getQuantityString(R.plurals.row_asking, c.asking, c.asking))
        when {
            c.disconnected -> add(res.getString(R.string.row_disconnected))
            c.unreachable -> add(res.getString(R.string.row_unreachable))
            else -> {
                add(if (c.canHear == 0) res.getString(R.string.row_nobody_hears) else res.getString(R.string.row_can_hear, c.canHear))
                add(if (c.online == 0) res.getString(R.string.row_nobody_online) else res.getString(R.string.row_online_count, c.online))
            }
        }
        if (c.muted) add(res.getString(R.string.row_muted))
        if (c.voiceMuted) add(res.getString(R.string.row_voices_muted))
        volume(res, c.playVolume)?.let(::add)
        if (unread > 0) add(res.getString(R.string.row_unread, unread))
        if (missed > 0) add(res.getString(R.string.row_missed, missed))
    }.joinToString(", ")

    fun contact(res: Resources, c: Contact, missed: Int, unread: Int = 0, account: String = ""): String = buildList {
        pin(res, c.pinned, c.localPinned)?.let(::add)
        if (c.isEcho) {
            add(res.getString(R.string.row_echo))
        } else {
            if (c.displayName != null && c.address.isNotEmpty()) add(Names.label(c.address, account))
            add(
                when {
                    c.localAccount -> res.getString(R.string.row_local_account)
                    c.unreachable -> res.getString(R.string.row_unreachable)
                    !c.mutual -> res.getString(R.string.row_not_mutual)
                    !c.online -> res.getString(R.string.row_offline)
                    else -> res.getString(R.string.row_online)
                },
            )
            if (c.mutual && c.online && !c.localAccount && !c.unreachable) {
                when (c.status.availability) {
                    Availability.AWAY -> add(res.getString(R.string.row_away))
                    Availability.BUSY -> add(res.getString(R.string.row_busy))
                    else -> {}
                }
                if (c.status.message.isNotEmpty()) add(c.status.message)
            }
            if (c.verified) add(res.getString(R.string.row_verified))
            if (c.strangers.isNotEmpty()) add(res.getString(R.string.row_stranger))
            if (c.muted) add(res.getString(R.string.row_muted))
            if (c.voiceMuted) add(res.getString(R.string.row_voices_muted))
            volume(res, c.playVolume)?.let(::add)
        }
        if (unread > 0) add(res.getString(R.string.row_unread, unread))
        if (missed > 0) add(res.getString(R.string.row_missed, missed))
    }.joinToString(", ")

    /** Whether a row is pinned, as the desktop says it: on every device, or this phone's own. */
    fun pin(res: Resources, pinned: Boolean, local: Boolean?): String? = when {
        local == true -> res.getString(R.string.row_pinned_here)
        local == false && pinned -> res.getString(R.string.row_not_pinned_here)
        local == null && pinned -> res.getString(R.string.row_pinned)
        else -> null
    }

    /** Under the Channels tab: how many have others online, and turns missed in them. */
    fun channelsTab(res: Resources, channels: List<Channel>, missed: Map<Target, Int>): String = buildList {
        val active = channels.count { it.online > 0 }
        add(if (active == 0) res.getString(R.string.tab_nobody_online) else res.getString(R.string.tab_channels_active, active))
        val waiting = channels.sumOf { missed[it.target] ?: 0 }
        if (waiting > 0) add(res.getString(R.string.row_missed, waiting))
    }.joinToString(", ")

    /**
     * Under the Contacts tab: how many are online, and turns missed from them. Echo is a contact
     * like any other and always answers, so it counts as online.
     */
    fun contactsTab(res: Resources, contacts: List<Contact>, missed: Map<Target, Int>): String = buildList {
        val online = contacts.count { it.isEcho || (it.mutual && it.online) }
        add(if (online == 0) res.getString(R.string.tab_nobody_online) else res.getString(R.string.tab_contacts_online, online))
        val waiting = contacts.sumOf { missed[it.target] ?: 0 }
        if (waiting > 0) add(res.getString(R.string.row_missed, waiting))
    }.joinToString(", ")

    /** The name a contact is shown by: their display name, else their name. */
    fun contactName(res: Resources, c: Contact, ownDomain: String? = null): String =
        ChannelWords.person(c.displayName, c.address.ifEmpty { c.name }, ownDomain)
            .let { if (c.bot) res.getString(R.string.row_bot, it) else it }

    private fun volume(res: Resources, volume: Int?): String? =
        volume?.takeIf { it != 100 }?.let { res.getString(R.string.row_volume, it) }
}
