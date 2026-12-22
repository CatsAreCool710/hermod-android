// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors
//
// The pattern of Heidrun's KeepAliveService: a specialUse foreground service, no permanent wake
// lock (a bounded one while reconnecting, [ReconnectWake]), a WifiLock, and if Android refuses the foreground start (as when it restarts a killed
// service by itself), stop rather than crash, and wait for the app to be opened.

package fail.terrible.dev.hermod

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import fail.terrible.dev.hermod.settings.EngineAudio
import kotlinx.coroutines.Job
import uniffi.hermod_mobile.TalkAction
import uniffi.hermod_mobile.TalkKey
import kotlinx.coroutines.delay
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.RemoteInput
import androidx.core.app.ServiceCompat
import fail.terrible.dev.hermod.audio.HeadsetButton
import fail.terrible.dev.hermod.audio.HeadsetHold
import fail.terrible.dev.hermod.audio.HeadsetMode
import fail.terrible.dev.hermod.engine.Connection
import fail.terrible.dev.hermod.settings.Phone
import fail.terrible.dev.hermod.engine.ConnectionState
import fail.terrible.dev.hermod.ui.conversationName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps the session while Hermod is in the background, with its notification: what the
 * connection is doing and who you talk to, with Talk, Reply and Quit. It runs while a session
 * does, started by [Connection] as one starts; after a restart, [BootReceiver] starts it and it
 * logs in with the saved login.
 *
 * While a turn of yours is on, it is a microphone service as well, so the microphone keeps
 * working with the screen off. Android allows that only from something the person did: the app
 * on screen, the notification's Talk, or the headset's button.
 */
class KeepAliveService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var wifiLock: WifiManager.WifiLock? = null
    private val reconnectLock: PowerManager.WakeLock? by lazy {
        runCatching {
            getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Hermod:reconnect")
                .apply { setReferenceCounted(false) }
        }.getOrNull()
    }
    private val reconnectWake = ReconnectWake(
        acquire = { ms -> reconnectLock?.let { runCatching { it.acquire(ms) } } },
        release = { reconnectLock?.let { lock -> if (lock.isHeld) runCatching { lock.release() } } },
    )
    private var foreground = false
    /** Whether the microphone type was taken, so it is given back when the turn ends. */
    private var microphone = false
    private var following = false
    private var headset: HeadsetButton? = null
    /** The screen's on and off, for away when idle. */
    private var screen: BroadcastReceiver? = null
    private var idleTimer: Job? = null
    private var idle = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val reason = intent?.getStringExtra(EXTRA_REASON) ?: action ?: "restarted by Android"
        if (!foreground && !startForegroundOrStop(reason)) return START_NOT_STICKY
        when (action) {
            ACTION_STOP -> return stop()
            ACTION_QUIT -> {
                // The session ends and the login stays: opening Hermod connects again.
                Connection.logOut(forget = false)
                return stop()
            }
            ACTION_TALK -> talk()
            ACTION_REPLY -> reply(intent)
            ACTION_RESUME, ACTION_PUSH, null -> {
                // After a restart or an update, or restarted by Android: log in again with the
                // saved login, or stop if there is none.
                if (!Connection.resume(this)) return stop()
                // Android may keep voice silent after a restart until the app is opened once.
                if (action == ACTION_RESUME) Notifications.showOpenOnce(this)
            }
        }
        follow()
        return START_STICKY
    }

    /** Keeps the notification and the microphone type in step with the connection, once. */
    private fun follow() {
        if (following) return
        following = true
        Phone.load(this)
        watchScreen()
        // The headset's button, while chosen in the settings.
        scope.launch {
            Phone.settings.map { it.headset }.distinctUntilChanged().collect { mode ->
                headsetHold.release()
                val on = mode != HeadsetMode.OFF
                headset?.release()
                headset = if (on) HeadsetButton(this@KeepAliveService, { Phone.settings.value.headset }, ::headsetPress, headsetHold::release) else null
            }
        }
        // Awake while connecting again, for a while: see [ReconnectWake].
        scope.launch {
            Connection.state.map { it.phase }.distinctUntilChanged().collect { reconnectWake.phase(it) }
        }
        scope.launch {
            Connection.state
                .map { Shown(it.phase, it.address, it.held ?: it.selected, it.talking, it.talkingTo, it.requestedTalk, it.vox) }
                .distinctUntilChanged()
                .collect { shown ->
                    val s = Connection.state.value
                    if (shown.phase == ConnectionState.Phase.LOGGED_OUT) {
                        stop()
                        return@collect
                    }
                    // The microphone type while a turn is on, and all the time voice activity is, so
                    // Android does not feed it silence in the background.
                    if (!s.talking && s.requestedTalk == null) {
                        clearHeadset()
                        headsetHold.ended()
                    }
                    val wanted = shown.talking || shown.requestedTalk != null || shown.vox
                    if (wanted != microphone && !setMicrophone(wanted) && wanted) {
                        // Refused: no silent turn that looks live, and no voice activity that cannot hear.
                        if (shown.talking || shown.requestedTalk != null) Connection.talkStop()
                        if (shown.vox) Connection.setVox(false)
                        Connection.warn(getString(R.string.microphone_refused))
                    }
                    runCatching {
                        getSystemService(NotificationManager::class.java)
                            .notify(Notifications.ID_CONNECTION, Notifications.connection(this@KeepAliveService, s) { conversationName(resources, s, it) })
                    }
                }
        }
    }

    /** What the notification shows, so it is posted again only when that changes. */
    private data class Shown(
        val phase: ConnectionState.Phase,
        val address: String,
        val selected: fail.terrible.dev.hermod.engine.Target?,
        val talking: Boolean,
        val talkingTo: fail.terrible.dev.hermod.engine.Target?,
        val requestedTalk: fail.terrible.dev.hermod.engine.Target?,
        val vox: Boolean,
    )

    /** The notification's Talk: starts a turn to the conversation chosen, or ends the one on. */
    private fun talk() {
        val s = Connection.state.value
        if (s.talking || s.requestedTalk != null) {
            Connection.talkStop()
            return
        }
        // A held channel comes before the one chosen, as the push-to-talk key does.
        val target = s.held ?: s.selected ?: return
        // The tap is the person's own action, so the microphone type is allowed now. If Android
        // refuses it all the same, the turn would send silence: say so instead of starting it.
        if (!microphone && !setMicrophone(true)) {
            Connection.warn(getString(R.string.microphone_refused))
            return
        }
        Connection.talkStart(target)
    }

    /**
     * Away when idle: with the screen off and no turn of yours for the engine's away minutes,
     * this phone is idle, and the others see you as away; the screen coming on ends it.
     */
    private fun watchScreen() {
        if (screen != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                idleTimer?.cancel()
                if (intent.action == Intent.ACTION_SCREEN_ON) {
                    if (idle) { idle = false; Connection.setIdle(false) }
                    return
                }
                if (!Phone.settings.value.awayWhenIdle) return
                idleTimer = scope.launch {
                    delay(EngineAudio.settings.value.awayMinutes * 60_000L)
                    // Not while a turn of yours is on: wait for it to end, then the minutes again.
                    while (Connection.state.value.talking) delay(60_000L)
                    idle = true
                    Connection.setIdle(true)
                }
            }
        }
        val filter = IntentFilter().apply { addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON) }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        screen = receiver
    }

    /** Only the button that started a turn can extend it. Route loss always cancels the timer. */
    private var headsetTimer: Job? = null
    private var headsetKey: TalkKey? = null
    private var headsetTarget: fail.terrible.dev.hermod.engine.Target? = null
    private val headsetHold = HeadsetHold(
        start = {
            val s = Connection.state.value
            headsetTarget = s.held ?: s.selected
            headsetKey = TalkKey().also { it.down(false, false) }
            talk()
        },
        stop = {
            clearHeadset()
            Connection.talkStop()
        },
    )

    private fun clearHeadset() {
        headsetTimer?.cancel()
        headsetTimer = null
        headsetKey?.close()
        headsetKey = null
        headsetTarget = null
    }

    private fun headsetPress(down: Boolean) {
        val settings = Phone.settings.value
        if (settings.headset == HeadsetMode.TOGGLE) {
            if (down) talk()
            return
        }
        val s = Connection.state.value
        val key = headsetKey
        if (key == null) {
            if (down) {
                headsetHold.press(s.talking || s.requestedTalk != null)
                val after = Connection.state.value
                if (!after.talking && after.requestedTalk == null) {
                    clearHeadset()
                    headsetHold.ended()
                }
            }
            return
        }
        val live = s.talking && s.talkingTo == headsetTarget
        val action = if (down) {
            if (headsetTimer == null && !key.locked()) return
            if (!live || (s.held ?: s.selected) != headsetTarget) {
                headsetHold.release()
                return
            }
            key.down(false, true)
        } else {
            key.up(false, live, settings.talkLockMs.toUShort(), settings.talkReleaseMs.toUShort())
        }
        when (action) {
            TalkAction.RESUME, TalkAction.LOCK -> {
                headsetTimer?.cancel()
                headsetTimer = null
                if (action == TalkAction.LOCK) Connection.announceTalkLock()
            }
            TalkAction.WAIT -> {
                headsetTimer = scope.launch {
                    delay(key.waitMs().toLong())
                    if (headsetKey === key && key.waitOver() == TalkAction.STOP) headsetHold.release()
                }
            }
            TalkAction.STOP -> headsetHold.release()
            else -> Unit
        }
    }

    /**
     * The notification's Reply: the text typed goes to the conversation the notification named.
     * The notification is posted again after, which ends the reply's spinner.
     */
    private fun reply(intent: Intent?) {
        val text = intent?.let { RemoteInput.getResultsFromIntent(it)?.getCharSequence(Notifications.KEY_REPLY) }
            ?.toString()?.trim().orEmpty()
        val target = intent?.getStringExtra(Notifications.EXTRA_TARGET)
            ?.let { runCatching { fail.terrible.dev.hermod.engine.Target.fromJson(it) }.getOrNull() }
        if (text.isNotEmpty() && target != null) Connection.sendMessage(target, text)
        val s = Connection.state.value
        runCatching {
            getSystemService(NotificationManager::class.java)
                .notify(Notifications.ID_CONNECTION, Notifications.connection(this, s) { conversationName(resources, s, it) })
        }
    }

    /**
     * Adds or drops the microphone type; false when Android refused it, as it does when nothing
     * the person did allows it, or without the microphone permission.
     */
    private fun setMicrophone(on: Boolean): Boolean {
        val type = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
            (if (on) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0)
        val s = Connection.state.value
        return runCatching {
            ServiceCompat.startForeground(
                this, Notifications.ID_CONNECTION,
                Notifications.connection(this, s) { conversationName(resources, s, it) }, type,
            )
            microphone = on
        }.onFailure { Log.w(TAG, "the microphone type was refused: ${it.javaClass.simpleName}") }.isSuccess
    }

    private fun startForegroundOrStop(reason: String): Boolean {
        val started = runCatching {
            ServiceCompat.startForeground(
                this,
                Notifications.ID_CONNECTION,
                Notifications.connection(this, getString(R.string.notification_connecting)),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        }
        started.exceptionOrNull()?.let { Log.w(TAG, "foreground start refused ($reason): $it") }
        if (started.isFailure) {
            stopSelf()
            return false
        }
        foreground = true
        Log.i(TAG, "foreground service started: $reason")
        runCatching {
            val wifi = applicationContext.getSystemService(WifiManager::class.java)
            // Low latency: the one mode that still does anything since Android 10. Android holds
            // it only while Hermod is in front with the screen on, which is when voice matters most.
            wifiLock = wifi.createWifiLock(WifiManager.WIFI_MODE_FULL_LOW_LATENCY, "Hermod:connection").apply { acquire() }
        }
        return true
    }

    private fun stop(): Int {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        headsetHold.release()
        headset?.release()
        headset = null
        screen?.let { runCatching { unregisterReceiver(it) } }
        screen = null
        wifiLock?.takeIf { it.isHeld }?.release()
        reconnectWake.end()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "HermodService"
        const val ACTION_STOP = "fail.terrible.dev.hermod.action.STOP"
        /** Woken by a push: connect with the saved login, and what was missed comes. */
        const val ACTION_PUSH = "fail.terrible.dev.hermod.action.PUSH"
        /** Shows the session that has started, from the app on screen. */
        const val ACTION_SHOW = "fail.terrible.dev.hermod.action.SHOW"
        /** After a restart or an update: log in with the saved login. */
        const val ACTION_RESUME = "fail.terrible.dev.hermod.action.RESUME"
        const val ACTION_TALK = "fail.terrible.dev.hermod.action.TALK"
        const val ACTION_REPLY = "fail.terrible.dev.hermod.action.REPLY"
        const val ACTION_QUIT = "fail.terrible.dev.hermod.action.QUIT"
        const val EXTRA_REASON = "reason"

        /**
         * Starts the service for a session that has started, if it isn't running. Android allows
         * it while Hermod is on screen; from the background it may refuse, which is fine: the
         * session still runs while the app does.
         */
        fun show(context: Context) {
            runCatching {
                context.startForegroundService(
                    Intent(context, KeepAliveService::class.java).setAction(ACTION_SHOW).putExtra(EXTRA_REASON, "session started"),
                )
            }.onFailure { Log.w(TAG, "the service was refused: $it") }
        }
    }
}
