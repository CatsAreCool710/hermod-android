// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NamesTest {
    @Test
    fun theSignedInAccountDeterminesWhichServerCanBeLeftOut() {
        val account = "sam@example.org"
        assertEquals("Kim@example.org", Names.fullAddress(" Kim ", account))
        assertEquals("Kim@example.net", Names.fullAddress("Kim@example.net", account))
        assertEquals("@example.net", Names.fullAddress("@example.net", account))
        assertEquals("", Names.fullAddress(" ", account))
        assertEquals("Kim", Names.label("Kim@EXAMPLE.ORG", account))
        assertEquals("Kim@example.net", Names.label("Kim@example.net", account))
        assertEquals("Kim@example.org", Names.label("Kim@example.org", ""))
        assertEquals("@example.org", Names.label("@example.org", account))
    }

    // Stands in for hermod-proto's reserved_name, which needs the engine's library.
    private val reserved = { name: String, _: Boolean -> name.equals("admin", ignoreCase = true) }

    @Test
    fun aLeadingDashIsRefusedBeforeTheReservedNames() {
        assertEquals(Names.Problem.LEADING_DASH, Names.problem("-admin", channel = true, reserved = reserved))
        assertEquals(Names.Problem.LEADING_DASH, Names.problem(" -Den", channel = false, reserved = reserved))
    }

    @Test
    fun reservedNamesAreAskedOfTheLibrary() {
        assertEquals(Names.Problem.RESERVED, Names.problem("Admin", channel = true, reserved = reserved))
        assertNull(Names.problem("Den", channel = true, reserved = reserved))
        assertNull(Names.problem("  ", channel = true, reserved = reserved))
    }

    @Test
    fun anAccountsNameIsBeforeTheAt() {
        assertEquals("kim", Names.accountName(" kim@example.org "))
        assertEquals("kim", Names.accountName("kim"))
    }
}
