// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InviteLinkTest {
    @Test
    fun shareFragmentsNeverTakeThePageHostAsTheAccountServer() {
        val web = "https://example.net/open#invite?domain=example.org&code=abcdefghijklmnop"
        assertEquals("example.org", InviteLink.parse(web)!!.domain)
        assertEquals("abcdefghijklmnop", InviteLink.parse(web)!!.code)
        assertEquals(web, JoinRules.sharedLink("See <$web>."))
        assertNull(JoinRules.sharedLink("hermod://login?token=x"))
        assertNull(JoinRules.sharedLink("https://example.org/open#login?token=x"))
        assertNull(InviteLink.parse(web.replace("https:", "http:")))
        assertNull(InviteLink.parse(web.replace("/open#", "/open?code=x#")))
        assertNull(InviteLink.parse(web + "&code=abcdefghijklmnop"))
        assertNull(InviteLink.parse(web.replace("invite", "login")))
        assertFalse(InviteLink.parse(web).toString().contains("abcdefgh"))
        for (kind in listOf("contact", "channel", "local-channel")) {
            val link = "https://example.net/open#$kind/example.org/Kim"
            assertTrue(JoinRules.asksFirst(link))
            assertEquals(link, JoinRules.sharedLink("See this link: $link"))
        }
        assertFalse(JoinRules.asksFirst("https://example.net/open#channelx/example.org/Kim"))
    }

    @Test
    fun aLinkGivesItsCodeAndServer() {
        val i = InviteLink.parse("hermod://invite?domain=example.org&server=wss%3A%2F%2Fvoice.example.org%2Fws&code=abcdefghijklmnop")!!
        assertEquals("abcdefghijklmnop", i.code)
        assertEquals("example.org", i.domain)
        assertEquals("wss://voice.example.org/ws", i.server)
    }

    @Test
    fun aLinkPastedFromMailOrWithSpaces() {
        assertEquals("abcdefghijklmnop", InviteLink.parse(" <hermod://invite?domain=example.org&code=abcdefghijklmnop> ")!!.code)
        assertNull(InviteLink.parse("hermod://invite?domain=example.org&code=abcdefghijklmnop")!!.server)
    }

    @Test
    fun aBareCodeEvenInGroups() {
        assertEquals("abcdefghijklmnop", InviteLink.parse(" abcd efgh ijkl mnop ")!!.code)
        assertNull(InviteLink.parse("abcdefghijklmnop")!!.domain)
    }

    @Test
    fun notAnInvite() {
        assertNull(InviteLink.parse("too short"))
        assertNull(InviteLink.parse("hermod://invite?domain=example.org&code=short"))
        assertNull(InviteLink.parse("hermod://invite?domain=example.org"))
        assertNull(InviteLink.parse("hermod://login?address=kim%40example.org&token=abc"))
    }

    @Test
    fun whichLinksOpenTheSignUp() {
        assertTrue(InviteLink.isLink("hermod://invite?domain=example.org&code=abcdefghijklmnop"))
        assertTrue(InviteLink.isLink("HERMOD://INVITE?code=x"))
        assertFalse(InviteLink.isLink("hermod://login?token=abc"))
        assertFalse(InviteLink.isLink("abcdefghijklmnop"))
    }

    @Test
    fun theCodeIsNeverPrinted() {
        assertFalse(InviteLink.parse("hermod://invite?domain=example.org&code=abcdefghijklmnop").toString().contains("abcdefgh"))
    }
}
