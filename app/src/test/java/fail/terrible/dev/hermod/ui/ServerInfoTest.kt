// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerInfoTest {
    @Test
    fun sharedWordingForJoiningAndPush() {
        val res = java.io.File("src/main/res/values")
        val screens = res.resolve("features_strings.xml").readText()
        val local = res.resolve("strings.xml").readText()
        org.junit.Assert.assertTrue(local.contains(">Volume on this device</string>"))
        org.junit.Assert.assertTrue(local.contains(">Pinned on this device</string>"))
        org.junit.Assert.assertTrue(screens.contains(">Join channel</string>"))
        org.junit.Assert.assertTrue(screens.contains(">Find public channels</string>"))
        for (file in listOf("setup_strings.xml", "settings_strings.xml")) {
            val content = res.resolve(file).readText()
            org.junit.Assert.assertTrue(content.contains(">Wake with push</string>"))
            org.junit.Assert.assertFalse(content.contains("Push wake-up", ignoreCase = true))
        }
    }

    @Test
    fun slideUpLocksOnlyOnAFreshCrossingDuringALivePress() {
        val hold = TouchHold()
        fun slide(x: Float, up: Float, live: Boolean = true) = hold.slide(x, up, 40f, live)
        assertEquals(false, slide(0f, 44f))
        hold.begin()
        assertEquals(false, slide(0f, -50f))
        assertEquals(false, slide(0f, 39f))
        assertEquals(false, slide(-60f, 45f))
        assertEquals(false, slide(0f, 45f, false))
        assertEquals(false, slide(0f, 46f))
        assertEquals(false, slide(0f, 10f))
        assertEquals(true, slide(0f, 40f))
        assertEquals(false, slide(0f, 80f))
        assertEquals(true, hold.finish())
        assertEquals(false, hold.finish())
        assertEquals(false, slide(0f, 50f))
    }

    @Test
    fun onePhysicalPressHasOneReleaseEvenAcrossFocusLoss() {
        val key = HardwareTalk()
        assertEquals(4, talkKeys.size)
        for (button in talkKeys) {
            assertEquals(true, key.down(button, false))
            assertEquals(false, key.down(button, false))
            assertEquals(false, key.up(androidx.compose.ui.input.key.Key.Escape))
            assertEquals(true, key.cancel())
            assertEquals(false, key.up(button))
            assertEquals(true, key.down(button, false))
            assertEquals(true, key.up(button))
            assertEquals(true, key.down(button, true))
            assertEquals(false, key.up(button))
        }
    }

    @Test
    fun draftsAreScopedToOneSessionAndConversation() {
        val session = MessageDrafts()
        session.field("General").value = androidx.compose.ui.text.input.TextFieldValue("Hello")
        assertEquals("", session.field("Team").value.text)
        assertEquals("Hello", session.field("General").value.text)
        assertEquals("", MessageDrafts().field("General").value.text)
    }

    @Test
    fun accountEditDiscardsThePriorLookupAndClosingAFormKeepsTheComposer() {
        val ui = java.io.File("src/main/java/fail/terrible/dev/hermod")
        val login = ui.resolve("ui/LoginScreen.kt").readText()
        org.junit.Assert.assertTrue(login.contains("remember(address, invite"))
        org.junit.Assert.assertTrue(ui.resolve("MainActivity.kt").readText().contains("SaveableStateProvider"))
        val conversation = ui.resolve("ui/ConversationScreen.kt").readText()
        org.junit.Assert.assertTrue(conversation.indexOf("TalkButton(") in 1 until conversation.indexOf("LazyColumn("))
        val talk = ui.resolve("ui/TalkButton.kt").readText()
        org.junit.Assert.assertTrue(talk.contains(".onKeyEvent") && talk.contains(".focusable("))
    }

    @Test
    fun theFactsAreShownAsLabeledLines() {
        val facts = ServerFacts(
            listOf("Name" to "Example Talk", "Languages" to "English, German", "Contact account" to "kim@example.org"),
            problem = null,
        )
        assertEquals(
            listOf("Name: Example Talk", "Languages: English, German", "Contact account: kim@example.org"),
            factLines(facts),
        )
    }

    @Test
    fun theServerAskedIsTheAddresssOrTheInvitesDomain() {
        assertEquals("example.org", serverToAsk(" kim@example.org ", null))
        assertEquals("example.net", serverToAsk("kim", "example.net"))
        assertEquals("example.org", serverToAsk("kim@example.org", "example.net"))
        assertNull(serverToAsk("kim", null))
        assertNull(serverToAsk("", " "))
    }
}
