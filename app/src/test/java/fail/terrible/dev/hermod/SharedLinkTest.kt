// SPDX-License-Identifier: GPL-3.0-or-later

package fail.terrible.dev.hermod

import android.content.ClipData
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
