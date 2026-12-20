// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod

import android.app.Application
import fail.terrible.dev.hermod.audio.PhoneAudio
import fail.terrible.dev.hermod.data.SecretSafe
import fail.terrible.dev.hermod.engine.HermodNative

class HermodApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Before anything connects: certificates are checked by Android itself.
        HermodNative.initTls(this)
        // Keys, history and logs in the app's private folder; secrets in the Keystore-backed safe.
        uniffi.hermod_mobile.setup(filesDir.path, SecretSafe(this))
        // The engine plays and records itself; the app takes focus and routes.
        uniffi.hermod_mobile.useAudioRouting(PhoneAudio(this))
        fail.terrible.dev.hermod.push.Push.clearSavedSubscription(this)
        Notifications.createChannels(this)
        // This phone's settings and the engine's audio ones, for the service and the screens.
        fail.terrible.dev.hermod.settings.Phone.load(this)
        fail.terrible.dev.hermod.settings.EngineAudio.load()
    }
}
