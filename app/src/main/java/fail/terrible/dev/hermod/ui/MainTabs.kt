// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import fail.terrible.dev.hermod.engine.Channel
import fail.terrible.dev.hermod.engine.ChannelKind
import fail.terrible.dev.hermod.engine.ConnectionState
import fail.terrible.dev.hermod.engine.Role
import fail.terrible.dev.hermod.engine.Target

/**
 * The main screen's tabs, in order, as hermod-core's sections: Contacts, then the channels by
 * kind ([kind]), then Requests. Reports, the sixth section on the desktop, is in More options.
 */
enum class MainTab(val kind: ChannelKind? = null) {
    CONTACTS,
    PRIVATE(ChannelKind.PRIVATE),
    PUBLIC(ChannelKind.PUBLIC),
    LOCAL(ChannelKind.LOCAL),
    REQUESTS,
    ;

    val showsChannels get() = kind != null
}

/** What the tabs are built from, so the rules can be tested without the engine. */
data class TabsInput(
    val channels: List<Channel>,
    val contactTargets: List<Target>,
    val missed: Map<Target, Int>,
    val unread: Map<Target, Int>,
    val waitingRequests: Int,
    /** The account is local to its server. */
    val localAccount: Boolean = false,
    /** The tabs turned off on this phone; Contacts never is. */
    val off: Set<MainTab> = emptySet(),
) {
    companion object {
        fun of(state: ConnectionState, off: Set<String> = emptySet()) = TabsInput(
            channels = state.channels,
            contactTargets = state.contacts.map { it.target },
            missed = state.missed,
            unread = state.unread,
            // One for each request and invitation, and each channel's requests to join.
            waitingRequests = state.invitations.size + state.contactRequests.size + state.channels.sumOf { it.asking },
            localAccount = state.localAccount,
            off = MainTab.entries.filter { it != MainTab.CONTACTS && it.name in off }.toSet(),
        )
    }
}

object MainTabs {
    /**
     * The tabs shown, in order (hermod-core's `Shown::shows`): every one to start with, except
     * Public for an account local to its server once it has none left, and those turned off on
     * this phone. Contacts always.
     */
    fun shown(input: TabsInput): List<MainTab> = MainTab.entries.filter { tab ->
        when {
            tab == MainTab.CONTACTS -> true
            tab in input.off -> false
            tab == MainTab.PUBLIC -> has(tab, input) || !input.localAccount
            else -> true
        }
    }

    /** The channels on [tab], in the engine's order; none on a tab that isn't a channel tab. */
    fun channelsOn(tab: MainTab, channels: List<Channel>): List<Channel> =
        tab.kind?.let { kind -> channels.filter { it.kind == kind } } ?: emptyList()

    /**
     * The tab's badge: on a conversation tab, how many of its conversations have missed voice or
     * unread messages; on Requests, the invitations and contact requests waiting.
     */
    fun newCount(tab: MainTab, input: TabsInput): Int {
        fun new(t: Target) = (input.missed[t] ?: 0) > 0 || (input.unread[t] ?: 0) > 0
        return when {
            tab == MainTab.REQUESTS -> input.waitingRequests
            tab == MainTab.CONTACTS -> input.contactTargets.count(::new)
            else -> channelsOn(tab, input.channels).count { new(it.target) }
        }
    }

    /** The tab [target] is listed on, among [shown]; null when it's on none of them. */
    fun tabOf(target: Target, input: TabsInput, shown: List<MainTab>): MainTab? = shown.firstOrNull { tab ->
        when {
            tab == MainTab.CONTACTS -> target in input.contactTargets
            tab.showsChannels -> channelsOn(tab, input.channels).any { it.target == target }
            else -> false
        }
    }

    private fun has(tab: MainTab, input: TabsInput) = when {
        tab == MainTab.CONTACTS -> input.contactTargets.isNotEmpty()
        tab.showsChannels -> channelsOn(tab, input.channels).isNotEmpty()
        else -> input.waitingRequests > 0
    }

    /**
     * More options on [tab], in order, for someone with server [role] (null for none). Create
     * channel only where the account [mayCreate] a channel of the tab's kind; Undo marking only
     * while the last mark as read [mayUndo] be undone. The order of the lists is not here: Sort
     * and show is a button of its own, before the list.
     */
    fun menu(
        tab: MainTab,
        role: Role?,
        mayReports: Boolean,
        maySettings: Boolean,
        mayCreate: Boolean = true,
        mayUndo: Boolean = false,
    ): List<MenuItem> = buildList {
        if (mayCreate) add(MenuItem.CREATE_CHANNEL)
        add(MenuItem.FIND_CHANNEL)
        add(MenuItem.ADD_CONTACT)
        // The server's public list: its public and local channels, and invite-only ones it lists.
        if (tab.showsChannels) add(MenuItem.PUBLIC_LIST)
        if (tab.showsChannels) add(MenuItem.LISTENING)
        if (tab.showsChannels || tab == MainTab.REQUESTS) add(MenuItem.JOIN_LINK)
        if (tab == MainTab.CONTACTS) {
            add(MenuItem.SHARE_CONTACT_LINK)
            add(MenuItem.CONTACT_LINKS)
        }
        // Every conversation, on every tab: what waits is read and heard on all the account's devices.
        add(MenuItem.MARK_ALL_READ)
        // For 10 seconds after a mark, where focus does not go by itself.
        if (mayUndo) add(MenuItem.UNDO_MARK)
        add(MenuItem.STATUS)
        add(MenuItem.DEAFEN)
        add(MenuItem.VOICE_ACTIVITY)
        add(MenuItem.MESSAGE_OF_THE_DAY)
        if (role != null) {
            if (mayReports) add(MenuItem.REPORTS)
            if (maySettings) add(MenuItem.SERVER_SETTINGS)
            add(MenuItem.SERVER_STAFF)
        }
        add(MenuItem.SETTINGS)
        add(MenuItem.HELP)
        add(MenuItem.ABOUT)
        add(MenuItem.EXIT)
    }
}

/** An item of More options. */
enum class MenuItem {
    CREATE_CHANNEL, FIND_CHANNEL, ADD_CONTACT, PUBLIC_LIST, LISTENING, JOIN_LINK, SHARE_CONTACT_LINK, CONTACT_LINKS,
    MARK_ALL_READ, UNDO_MARK, STATUS, DEAFEN, VOICE_ACTIVITY,
    MESSAGE_OF_THE_DAY, REPORTS, SERVER_SETTINGS, SERVER_STAFF, SETTINGS, HELP, ABOUT, EXIT,
}
