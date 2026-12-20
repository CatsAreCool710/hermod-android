// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import fail.terrible.dev.hermod.engine.Target
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonPrimitive

class ReportFormTest {
    private val den = Target(Target.Kind.CHANNEL, "Den")

    @Test
    fun aReportStaysOnThisServerToStart() {
        val r = ReportForm(true, "kim@example.net", den, ReportCategory.HARASSMENT, other = "example.net").request()
        assertEquals("no", r["forward"]!!.jsonPrimitive.content)
        assertFalse(r["forward_note"]!!.jsonPrimitive.boolean)
        assertFalse(r["channel_staff"]!!.jsonPrimitive.boolean)
        assertFalse(r["block"]!!.jsonPrimitive.boolean)
    }

    @Test
    fun itIsSentAsTheEngineReadsIt() {
        val r = ReportForm(
            person = true, who = "kim@example.net", conversation = den, category = ReportCategory.SPAM,
            note = "  again ", picks = setOf(9, 3), recordings = false, other = "example.net",
            pass = true, named = true, passNote = true, toStaff = true, staffNamed = true, block = true,
        ).request().toString()
        assertEquals(
            """{"about":{"person":"kim@example.net"},"conversation":{"kind":"channel","name":"Den"},"category":"spam","note":"again",""" +
                """"items":[{"item":3,"audio":false},{"item":9,"audio":false}],"welcome":false,"forward":"with_name",""" +
                """"forward_note":true,"channel_staff":true,"channel_staff_named":true,"block":true}""",
            r,
        )
    }

    @Test
    fun passingOnNeedsAnotherServer() {
        val here = ReportForm(true, "sam", den, ReportCategory.OTHER, pass = true, named = true, passNote = true)
        assertEquals("no", here.forward)
        assertEquals("allowed", here.copy(other = "example.net", named = false).forward)
    }

    @Test
    fun aChannelReportCarriesItsWelcomeAndBlocksNobody() {
        val r = ReportForm(false, "Den", den, ReportCategory.HATE, block = true, toStaff = true)
        assertNull(r.staffChannel)
        assertTrue(r.request()["welcome"]!!.jsonPrimitive.boolean)
        assertFalse(r.copy(welcome = false).request()["welcome"]!!.jsonPrimitive.boolean)
        assertFalse(r.request()["block"]!!.jsonPrimitive.boolean)
        assertFalse(r.request()["channel_staff"]!!.jsonPrimitive.boolean)
    }

    @Test
    fun theFirstCategoryAndTheOtherServer() {
        assertEquals(ReportCategory.SPAM, ReportForm.firstCategory(person = true, contact = false))
        assertEquals(ReportCategory.HARASSMENT, ReportForm.firstCategory(person = true, contact = true))
        assertEquals(ReportCategory.HARASSMENT, ReportForm.firstCategory(person = false, contact = false))
        assertEquals("example.net", ReportForm.otherServer("kim@example.net", "example.org"))
        assertNull(ReportForm.otherServer("kim@Example.org", "example.org"))
        assertNull(ReportForm.otherServer("kim", "example.org"))
        assertTrue(ReportForm(true, "k", null, ReportCategory.OTHER, note = "x".repeat(1001)).tooLong)
    }
}
