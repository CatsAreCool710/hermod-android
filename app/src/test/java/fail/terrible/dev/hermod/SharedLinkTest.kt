// SPDX-License-Identifier: GPL-3.0-or-later

package fail.terrible.dev.hermod

import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.os.Bundle
import android.content.ClipData
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import fail.terrible.dev.hermod.ui.openPage
import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class SharedLinkTest {
    @Test
    fun callbackIsTakenOnlyOnceAndClearedEvenFromHistory() {
        val callback = "fail.terrible.dev.hermod:/callback?error=access_denied&state=test"
        for (fresh in listOf(true, false)) {
            val intent = Intent(Intent.ACTION_VIEW, callback.toUri()).putExtra(Intent.EXTRA_TEXT, callback)
            intent.clipData = ClipData.newPlainText("Callback", callback)
            assertEquals(if (fresh) callback else null, consumeLink(intent, fresh))
            assertNull(intent.data)
            assertNull(intent.clipData)
            assertNull(intent.extras)
            assertNull(consumeLink(intent, true))
        }
    }

    @Test
    fun aMissingCustomTabFallsBackToAnOrdinaryView() {
        val page = "https://example.org/oauth/authorize"
        val attempts = mutableListOf<Boolean>()
        // Record both overloads locally. No activity is started.
        val context = object : ContextWrapper(org.robolectric.RuntimeEnvironment.getApplication()) {
            override fun startActivity(intent: Intent) = startActivity(intent, null)
            override fun startActivity(intent: Intent, options: Bundle?) {
                assertEquals(Intent.ACTION_VIEW, intent.action)
                assertEquals(page, intent.dataString)
                val custom = intent.hasExtra(CustomTabsIntent.EXTRA_SESSION)
                attempts.add(custom)
                if (custom) throw ActivityNotFoundException()
            }
        }
        assertEquals(true, openPage(context, page))
        assertEquals(listOf(true, false), attempts)
    }

    @Test
    fun onlyFreshTextIsOfferedAndNothingIsReplayed() {
        val link = "https://example.org/open#channel/example.net/Book"
        for (fresh in listOf(true, false)) {
            val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "Join <$link>.")
                .putExtra(Intent.EXTRA_HTML_TEXT, link)
            intent.clipData = ClipData.newPlainText("Link", link)
            assertEquals(if (fresh) link else null, consumeLink(intent, fresh))
            assertNull(intent.clipData)
            assertNull(intent.getStringExtra(Intent.EXTRA_TEXT))
            assertNull(intent.getStringExtra(Intent.EXTRA_HTML_TEXT))
            assertNull(consumeLink(intent, true))
        }
    }
}
