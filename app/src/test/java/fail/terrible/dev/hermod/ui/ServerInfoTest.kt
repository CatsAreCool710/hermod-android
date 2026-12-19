// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerInfoTest {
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
