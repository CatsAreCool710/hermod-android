// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import fail.terrible.dev.hermod.engine.Channel
import fail.terrible.dev.hermod.engine.Role
import fail.terrible.dev.hermod.engine.Target
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MainTabsTest {
    @Test
    fun peopleListsExcludeSelfEchoAndDuplicates() {
        assertEquals(
            listOf("Sam@example.net", "Sam@example.org"),
            peopleToOffer(listOf("Kim", "Sam", "sam@example.org", "Sam@example.net"), "kim@example.org"),
        )
        val names = listOf("Sam@example.net", "Ana@example.org", "ana@example.org", "Kim@example.org", "echo")
        assertEquals(listOf("Ana@example.org", "Sam@example.net"), peopleToOffer(names, "kim@example.org"))
    }

    @Test
    fun staffCanReturnToTheSameReportAndChooseSomeoneFromTheChannel() {
        val ui = java.io.File("src/main/java/fail/terrible/dev/hermod/ui")
        val reports = ui.resolve("AdminScreen.kt").readText()
        assertFalse(reports.contains("zip(admin.reportNumbers).sortedByDescending"))
        assertTrue(reports.contains("rememberReturnFocus(number == last)"))
        assertTrue(ui.resolve("ConversationActions.kt").readText().contains("MemberPicker(state, audience)"))
        assertTrue(ui.resolve("ListActions.kt").readText().contains("BlockDialog("))
    }

    @Test
    fun accountPagesShareOneParentAndCrossLinksReturnToTheOpenPage() {
        assertEquals(9, accountPages.distinct().size)
        assertEquals(SettingsPage.ACCOUNT_SECURITY, accountPages[1])
        assertEquals(SettingsPage.ACCOUNT_DELETE, accountPages.last())
        assertTrue(accountPages.all { it.parent == SettingsPage.ACCOUNT })
        val start = listOf(SettingsPage.OUTPUT)
        val linked = openPage(start, SettingsPage.ACCOUNT_LISTENING)
        assertEquals(start, openPage(linked, SettingsPage.OUTPUT))
        assertEquals(linked, openPage(linked, SettingsPage.ACCOUNT_LISTENING))
    }

    private val lobby = Channel("lobby")
    private val crew = Channel("crew", private = true)
    private val here = Channel("here", local = true)
    private val theirs = Channel("#den@example.net", private = true, local = true, on = "example.net")
    private val sam = Target(Target.Kind.CONTACT, "sam")
    private val ana = Target(Target.Kind.CONTACT, "ana")

    private fun input(
        channels: List<Channel> = listOf(lobby, crew),
        contacts: List<Target> = listOf(sam, ana),
        missed: Map<Target, Int> = emptyMap(),
        unread: Map<Target, Int> = emptyMap(),
        requests: Int = 0,
    ) = TabsInput(channels, contacts, missed, unread, requests)

    @Test
    fun everyTabShowsUntilTurnedOffAndContactsAlways() {
        val all = listOf(MainTab.CONTACTS, MainTab.PRIVATE, MainTab.PUBLIC, MainTab.LOCAL, MainTab.REQUESTS)
        assertEquals(all, MainTabs.shown(input()))
        // Empty tabs stay, Local included.
        assertEquals(all, MainTabs.shown(input(channels = emptyList(), contacts = emptyList())))
        // Turned off on this phone: gone, but Contacts can't be.
        val off = setOf(MainTab.LOCAL.name, MainTab.CONTACTS.name, MainTab.REQUESTS.name)
        assertEquals(
            listOf(MainTab.CONTACTS, MainTab.PRIVATE, MainTab.PUBLIC),
            MainTabs.shown(input().copy(off = TabsInput.of(fail.terrible.dev.hermod.engine.ConnectionState(), off).off)),
        )
    }

    @Test
    fun anAccountLocalToItsServerLosesPublicOnceItHasNone() {
        assertFalse(MainTab.PUBLIC in MainTabs.shown(input(channels = listOf(crew)).copy(localAccount = true)))
        assertTrue(MainTab.PUBLIC in MainTabs.shown(input().copy(localAccount = true)))
    }

    @Test
    fun eachChannelIsOnTheTabOfItsKindInTheEnginesOrder() {
        val all = listOf(lobby, crew, here, theirs)
        // Private first, whatever its reach; then local; else public.
        assertEquals(listOf(crew, theirs), MainTabs.channelsOn(MainTab.PRIVATE, all))
        assertEquals(listOf(lobby), MainTabs.channelsOn(MainTab.PUBLIC, all))
        assertEquals(listOf(here), MainTabs.channelsOn(MainTab.LOCAL, all))
        assertEquals(emptyList<Channel>(), MainTabs.channelsOn(MainTab.CONTACTS, all))
        assertEquals(emptyList<Channel>(), MainTabs.channelsOn(MainTab.REQUESTS, all))
    }

    @Test
    fun eachConversationIsOnItsTab() {
        val i = input()
        val shown = MainTabs.shown(i)
        assertEquals(MainTab.CONTACTS, MainTabs.tabOf(sam, i, shown))
        assertEquals(MainTab.PRIVATE, MainTabs.tabOf(crew.target, i, shown))
        assertEquals(MainTab.PUBLIC, MainTabs.tabOf(lobby.target, i, shown))
        assertNull(MainTabs.tabOf(Target(Target.Kind.CHANNEL, "gone"), i, shown))
    }

    @Test
    fun conversationTabsCountConversationsWithSomethingNew() {
        val i = input(
            missed = mapOf(sam to 3, lobby.target to 1),
            unread = mapOf(sam to 2, ana to 1, crew.target to 0),
        )
        // Sam's missed voice and messages count once.
        assertEquals(2, MainTabs.newCount(MainTab.CONTACTS, i))
        assertEquals(1, MainTabs.newCount(MainTab.PUBLIC, i))
        assertEquals(0, MainTabs.newCount(MainTab.PRIVATE, i))
        assertEquals(0, MainTabs.newCount(MainTab.PUBLIC, input()))
    }

    @Test
    fun requestsCountsWhatIsWaiting() {
        assertEquals(2, MainTabs.newCount(MainTab.REQUESTS, input(requests = 2)))
        assertEquals(0, MainTabs.newCount(MainTab.REQUESTS, input()))
    }

    @Test
    fun requestsToJoinCountForTheChannelsStaff() {
        val state = fail.terrible.dev.hermod.engine.ConnectionState(
            channels = listOf(crew.copy(asking = 2), lobby),
        )
        assertEquals(2, MainTabs.newCount(MainTab.REQUESTS, TabsInput.of(state)))
    }

    @Test
    fun everyTabsMenuHasTheSharedItemsInOrder() {
        for (tab in MainTab.entries) {
            val m = MainTabs.menu(tab, role = null, mayReports = false, maySettings = false)
            assertEquals(listOf(MenuItem.CREATE_CHANNEL, MenuItem.FIND_CHANNEL, MenuItem.ADD_CONTACT), m.take(3))
            assertEquals(listOf(MenuItem.SETTINGS, MenuItem.HELP, MenuItem.ABOUT, MenuItem.EXIT), m.takeLast(4))
            for (always in listOf(MenuItem.STATUS, MenuItem.DEAFEN, MenuItem.VOICE_ACTIVITY, MenuItem.MESSAGE_OF_THE_DAY)) {
                assertTrue("$tab $always", always in m)
            }
            assertEquals(m.toSet().size, m.size)
        }
    }

    @Test
    fun createChannelIsLeftOutWhereNothingCanBeCreated() {
        val m = MainTabs.menu(MainTab.PUBLIC, role = null, mayReports = false, maySettings = false, mayCreate = false)
        assertTrue(MenuItem.CREATE_CHANNEL !in m)
        assertEquals(MenuItem.FIND_CHANNEL, m.first())
    }

    @Test
    fun eachTabAddsItsOwnActions() {
        fun menu(tab: MainTab) = MainTabs.menu(tab, null, mayReports = false, maySettings = false)
        for (tab in listOf(MainTab.PRIVATE, MainTab.PUBLIC, MainTab.LOCAL)) {
            assertTrue(MenuItem.JOIN_LINK in menu(tab))
            assertTrue(MenuItem.PUBLIC_LIST in menu(tab))
            assertTrue(MenuItem.LISTENING in menu(tab))
            assertFalse(MenuItem.SHARE_CONTACT_LINK in menu(tab))
        }
        assertFalse(MenuItem.PUBLIC_LIST in menu(MainTab.CONTACTS))
        assertTrue(MenuItem.SHARE_CONTACT_LINK in menu(MainTab.CONTACTS))
        assertTrue(MenuItem.CONTACT_LINKS in menu(MainTab.CONTACTS))
        assertTrue(MenuItem.JOIN_LINK in menu(MainTab.REQUESTS))
        assertFalse(MenuItem.JOIN_LINK in menu(MainTab.CONTACTS))
    }

    @Test
    fun markAllIsOnEveryTabAndUndoOnlyForAWhile() {
        for (tab in MainTab.entries) {
            val m = MainTabs.menu(tab, null, mayReports = false, maySettings = false)
            assertTrue("$tab", MenuItem.MARK_ALL_READ in m)
            assertFalse("$tab", MenuItem.UNDO_MARK in m)
            val after = MainTabs.menu(tab, null, mayReports = false, maySettings = false, mayUndo = true)
            assertEquals(after.indexOf(MenuItem.MARK_ALL_READ) + 1, after.indexOf(MenuItem.UNDO_MARK))
        }
    }

    @Test
    fun staffItemsFollowTheRole() {
        val staff = listOf(MenuItem.REPORTS, MenuItem.SERVER_SETTINGS, MenuItem.SERVER_STAFF)
        // Not staff: none, whatever is passed.
        assertTrue(MainTabs.menu(MainTab.PUBLIC, null, mayReports = true, maySettings = true).none { it in staff })
        // A moderator: reports and the staff screen.
        assertEquals(
            listOf(MenuItem.REPORTS, MenuItem.SERVER_STAFF),
            MainTabs.menu(MainTab.PUBLIC, Role.MODERATOR, mayReports = true, maySettings = false).filter { it in staff },
        )
        // An owner: all three, before Settings.
        val owner = MainTabs.menu(MainTab.CONTACTS, Role.OWNER, mayReports = true, maySettings = true)
        assertEquals(staff, owner.filter { it in staff })
        assertTrue(owner.indexOf(MenuItem.SERVER_STAFF) < owner.indexOf(MenuItem.SETTINGS))
    }
}
