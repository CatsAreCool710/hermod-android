// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors
//
// After Heidrun's WebPushManager and HexPushService: the UnifiedPush connector registers with the
// distributor the person installed, makes the device's keys and decrypts what comes.

package fail.terrible.dev.hermod.push

import android.content.Context
import android.content.Intent
import android.util.Log
import fail.terrible.dev.hermod.KeepAliveService
import fail.terrible.dev.hermod.engine.Connection
import org.unifiedpush.android.connector.FailedReason
import org.unifiedpush.android.connector.PushService
import org.unifiedpush.android.connector.UnifiedPush
import org.unifiedpush.android.connector.data.PushEndpoint
import org.unifiedpush.android.connector.data.PushMessage

/** Where pushes for this phone go, with the keys the server encrypts them to. */
class PushSubscription(val endpoint: String, val p256dh: String, val auth: String) {
    override fun toString() = "PushSubscription(<redacted>)"
}

/**
 * Waking by push, through a push app the person chose: never the platform's own. While the phone is not connected, the
 * server sends a push naming no one ("someone talked", "your inbox has something"); it wakes
 * Hermod, which connects and plays what it missed.
 */
object Push {
    private const val TAG = "HermodPush"
    private const val PREFS = "push"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Erase any subscription saved by an earlier build, including on a background start. */
    fun clearSavedSubscription(context: Context) {
        prefs(context).edit().remove("endpoint").remove("p256dh").remove("auth").remove("vapid").apply()
    }

    /** The distributors installed, by package name; none means push can't be offered. */
    fun distributors(context: Context): List<String> = runCatching { UnifiedPush.getDistributors(context) }.getOrDefault(emptyList())

    /** The distributor in use, if one was chosen and answered. */
    fun current(context: Context): String? = runCatching { UnifiedPush.getAckDistributor(context) }.getOrNull()

    /** Whether push was turned on here. */
    fun enabled(context: Context): Boolean = prefs(context).getBoolean("enabled", false)

    /**
     * Turns push on with [distributor], registering with the server's VAPID key [vapid] (from its
     * welcome), or off, unregistering.
     */
    fun setEnabled(context: Context, on: Boolean, distributor: String? = null, vapid: String? = null) {
        prefs(context).edit().putBoolean("enabled", on).apply()
        if (!on) {
            runCatching { UnifiedPush.unregister(context) }
            Connection.pushUnsubscribe()
            return
        }
        val chosen = distributor ?: current(context) ?: distributors(context).singleOrNull() ?: return
        runCatching { UnifiedPush.saveDistributor(context, chosen) }
        // Without the server's key yet, registering waits for it to come ([keyCame]).
        val key = vapid ?: return
        register(context, key)
    }

    /** Registers again, as after logging in with the server's [vapid] key. Does nothing while push is off. */
    fun register(context: Context, vapid: String?) {
        if (!enabled(context)) return
        runCatching { UnifiedPush.register(context, vapid = vapid) }.onFailure { Log.w(TAG, "Push registration failed.") }
    }

    /** Ask the distributor after login. Only the home server persists the subscription. */
    fun keyCame(context: Context, key: String?) {
        if (key != null) register(context, key)
    }
}

/** What the distributor tells Hermod: a new endpoint, a push, or that registration ended. */
class HermodPushService : PushService() {
    override fun onNewEndpoint(endpoint: PushEndpoint, instance: String) {
        // Pushes must be encrypted; an endpoint with no keys can't be used.
        val keys = endpoint.pubKeySet ?: return
        val s = PushSubscription(endpoint.url, keys.pubKey, keys.auth)
        if (Push.enabled(applicationContext)) Connection.pushSubscribe(s)
    }

    override fun onMessage(message: PushMessage, instance: String) {
        // Only what decrypted with this phone's keys counts; the content names no one, so only
        // its arrival matters: connect, and what was missed comes.
        if (!message.decrypted || !Push.enabled(applicationContext)) return
        Log.i("HermodPush", "woken by a push")
        runCatching {
            applicationContext.startForegroundService(
                Intent(applicationContext, KeepAliveService::class.java)
                    .setAction(KeepAliveService.ACTION_PUSH)
                    .putExtra(KeepAliveService.EXTRA_REASON, "push"),
            )
        }.onFailure {
            // Not dropped: Android would not let it connect from here, so ask the person to open it.
            Log.w("HermodPush", "the service would not start from a push: ${it.javaClass.simpleName}")
            runCatching { fail.terrible.dev.hermod.Notifications.showOpenOnce(applicationContext) }
        }
    }

    override fun onRegistrationFailed(reason: FailedReason, instance: String) {
        Log.w("HermodPush", "Push registration failed.")
    }

    override fun onUnregistered(instance: String) {
        Connection.pushUnsubscribe()
    }
}
