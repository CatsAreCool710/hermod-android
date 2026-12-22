// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import fail.terrible.dev.hermod.audio.VoiceOutput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class PhoneSettingsTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun talkLockStartsOffAndOnlyValidIntervalsSurviveReload() {
        assertEquals(0, PhoneSettings().talkLockMs)
        for (ms in listOf(1, 200, 450, 1000, -1, 1001, 0)) {
            Phone.update(ctx) { it.copy(talkLockMs = ms) }
            Phone.forget()
            Phone.load(ctx)
            assertEquals(if (ms in 0..1000) ms else 0, Phone.settings.value.talkLockMs)
        }
    }

    @Test
    fun releaseDelayIsSeparateAndOffByDefault() {
        assertEquals(0, PhoneSettings().talkReleaseMs)
        for (ms in listOf(150, 1000, -1, 1001, 0)) {
            Phone.update(ctx) { it.copy(talkReleaseMs = ms, talkLockMs = 200) }
            Phone.forget()
            Phone.load(ctx)
            assertEquals(if (ms in 0..1000) ms else 0, Phone.settings.value.talkReleaseMs)
            assertEquals(200, Phone.settings.value.talkLockMs)
        }
        Phone.update(ctx) { it.copy(talkLockMs = 0) }
    }

    @Test
    fun settingsAreKeptInOneStoreAndReadBack() {
        Phone.forget()
        Phone.update(ctx) { it.copy(startAfterRestart = false, throughDnd = ThroughDnd.ALARM, voiceOutput = VoiceOutput.EARPIECE) }
        Phone.forget()
        Phone.load(ctx)
        val s = Phone.settings.value
        assertFalse(s.startAfterRestart)
        assertEquals(ThroughDnd.ALARM, s.throughDnd)
        assertEquals(VoiceOutput.EARPIECE, s.voiceOutput)
    }

    @Test
    fun storesOfDevelopmentBuildsAreNotRead() {
        ctx.getSharedPreferences("background", Context.MODE_PRIVATE).edit().putBoolean("start_after_restart", false).commit()
        Phone.forget()
        ctx.getSharedPreferences("phone", Context.MODE_PRIVATE).edit().clear().commit()
        Phone.load(ctx)
        assertTrue(Phone.settings.value.startAfterRestart)
    }
}
