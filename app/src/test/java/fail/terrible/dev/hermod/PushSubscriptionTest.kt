// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod

import fail.terrible.dev.hermod.push.PushSubscription
import org.junit.Assert.assertEquals
import org.junit.Test

class PushSubscriptionTest {
    @Test
    fun diagnosticsNeverIncludeTheAddressOrKeys() {
        val target = PushSubscription("https://push.example.org/kim", "public", "private")
        assertEquals("PushSubscription(<redacted>)", target.toString())
    }
}
