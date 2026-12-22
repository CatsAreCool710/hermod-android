// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import fail.terrible.dev.hermod.engine.Availability
import fail.terrible.dev.hermod.engine.Channel
import fail.terrible.dev.hermod.engine.Contact
import fail.terrible.dev.hermod.engine.Status
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** List rows say what the desktop app's rows say, in its order. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ConversationRowsTest {
    private val res get() = ApplicationProvider.getApplicationContext<Application>().resources

    @Test
    fun channelRows() {
        assertEquals(
            "channel, 3 can hear, 1 online",
            ConversationRows.channel(res, Channel(name = "Lobby", online = 1, canHear = 3), missed = 0),
        )
        assertEquals(
            "channel, nobody else can hear, nobody online, notifications muted, volume 150%, 2 missed",
            ConversationRows.channel(res, Channel(name = "Team", private = true, muted = true, volume = 150), missed = 2),
        )
        // This phone's own volume counts instead of the account's; with none, the account's does.
        assertEquals(
            "channel, 3 can hear, 1 online, volume 80%",
            ConversationRows.channel(res, Channel(name = "Lobby", online = 1, canHear = 3, volume = 150, localVolume = 80), missed = 0),
        )
        assertEquals(
            "channel, 3 can hear, 1 online",
            ConversationRows.channel(res, Channel(name = "Lobby", online = 1, canHear = 3, volume = 150, localVolume = 100), missed = 0),
        )
    }

    @Test
    fun howThisAccountStandsComesBeforeWhoCanHear() {
        assertEquals(
            "channel, you are an Owner, 2 requests to join, nobody else can hear, nobody online",
            ConversationRows.channel(res, Channel(name = "Den", private = true, level = fail.terrible.dev.hermod.engine.Role.OWNER, asking = 2), 0),
        )
        assertEquals(
            "channel, you are a listener, 1 can hear, nobody online",
            ConversationRows.channel(res, Channel(name = "Den", listener = true, canHear = 1), 0),
        )
        val guest = ConversationRows.channel(res, Channel(name = "Den", guestUntil = 1_000_000L), 0, now = 1_000_000L)
        assertEquals(true, guest.startsWith("channel, guest until "))
    }

    @Test
    fun aDisconnectedOrUnreachableChannelHasNoCounts() {
        assertEquals(
            "channel, disconnected, 1 missed",
            ConversationRows.channel(res, Channel(name = "Lobby", online = 4, canHear = 9, disconnected = true), missed = 1),
        )
        assertEquals("channel, cannot be reached", ConversationRows.channel(res, Channel(name = "#Lobby@example.net", unreachable = true), 0))
    }

    @Test
    fun aContactOnAnotherServerAndOneOutOfReach() {
        val kim = Contact(name = "kim@example.net", address = "kim@example.net", displayName = "Kim", mutual = true, online = true)
        assertEquals("Kim (example.net)", ConversationRows.contactName(res, kim, ownDomain = "example.org"))
        assertEquals("Kim", ConversationRows.contactName(res, kim, ownDomain = "example.net"))
        assertEquals(
            "kim@example.net, not reachable: your account is local to this server",
            ConversationRows.contact(res, kim.copy(localAccount = true), 0),
        )
        assertEquals("kim@example.net, cannot be reached", ConversationRows.contact(res, kim.copy(unreachable = true), 0))
    }

    @Test
    fun contactRows() {
        val kim = Contact(
            name = "kim",
            address = "kim@example.org",
            displayName = "Kim",
            online = true,
            mutual = true,
            status = Status(Availability.BUSY, "driving"),
            verified = true,
        )
        assertEquals("Kim", ConversationRows.contactName(res, kim))
        assertEquals("kim, online, busy, driving, verified", ConversationRows.contact(res, kim, missed = 0, account = "sam@example.org"))
        assertEquals("kim@example.org, online, busy, driving, verified", ConversationRows.contact(res, kim, missed = 0, account = "sam@example.net"))
        assertEquals("kim@example.org, online, busy, driving, verified", ConversationRows.contact(res, kim, missed = 0))
        assertEquals("request pending", ConversationRows.contact(res, Contact(name = "lee"), missed = 0))
        assertEquals("test contact, plays back what you say, 1 missed", ConversationRows.contact(res, Contact(name = "Echo"), missed = 1))
    }

    @Test
    fun tabsCountWhoIsOnline() {
        val channels = listOf(Channel(name = "Lobby", online = 2), Channel(name = "Team"))
        val missed = mapOf(Channel(name = "Team").target to 3)
        assertEquals("1 with people online, 3 missed", ConversationRows.channelsTab(res, channels, missed))
        val contacts = listOf(
            Contact(name = "Echo", online = true, mutual = true),
            Contact(name = "kim", online = true, mutual = true),
            Contact(name = "lee", online = true),
            Contact(name = "sam", mutual = true),
        )
        // Echo counts, as any contact; lee and sam are not both ways and online.
        assertEquals("2 online", ConversationRows.contactsTab(res, contacts, emptyMap()))
        assertEquals("nobody online", ConversationRows.contactsTab(res, emptyList(), emptyMap()))
    }

    @Test
    fun botsAreMarkedAfterTheirName() {
        assertEquals("helper, bot", ConversationRows.contactName(res, Contact(name = "helper", bot = true)))
        assertEquals("Kim", ConversationRows.contactName(res, Contact(name = "kim", displayName = "Kim")))
    }

    @Test
    fun pinsAreSaidAsTheDesktopSaysThem() {
        assertEquals("channel, pinned, nobody else can hear, nobody online", ConversationRows.channel(res, Channel(name = "Lobby", pinned = true), 0))
        assertEquals("pinned on this device", ConversationRows.pin(res, false, true))
        assertEquals("not pinned on this device", ConversationRows.pin(res, true, false))
        assertEquals(null, ConversationRows.pin(res, false, false))
        assertEquals(null, ConversationRows.pin(res, false, null))
    }
}
