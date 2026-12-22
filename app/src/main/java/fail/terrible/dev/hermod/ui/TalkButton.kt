// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalWindowInfo
import fail.terrible.dev.hermod.ui.kit.focusHighlight
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.engine.Connection
import fail.terrible.dev.hermod.engine.Target
import fail.terrible.dev.hermod.settings.Phone
import fail.terrible.dev.hermod.ui.kit.LocalFeedback
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uniffi.hermod_mobile.TalkAction
import uniffi.hermod_mobile.TalkKey

/**
 * Hold to talk and let go to stop. Slide up to keep the live turn or, if enabled,
 * press twice within the chosen time. Both use the engine's talk latch.
 * With "press to start" chosen, each press starts or stops instead.
 *
 * Under TalkBack, double tap and hold holds it. A plain double tap starts a turn that stays on,
 * and double tapping again stops it, for readers and switch access that cannot hold; Start
 * talking and Stop talking are also its actions. The first press asks for the microphone.
 *
 * [name] is how the chosen conversation is read, or null when none is chosen.
 */
@Composable
fun TalkButton(target: Target?, name: String?, talking: Boolean, pending: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val tell = LocalFeedback.current
    val key = remember(target) { TalkKey() }
    val hardware = remember(target) { HardwareTalk() }
    val scope = rememberCoroutineScope()
    val waiting = remember(target) { arrayOfNulls<Job>(1) }
    var locked by remember(target) { mutableStateOf(false) }
    val touch = remember(target) { TouchHold() }
    var lastButton by remember(target) { mutableStateOf<Key?>(null) }
    fun live() = Connection.state.value.let { it.talking && it.talkingTo == target }
    fun requested() = target != null && Connection.state.value.requestedTalk == target
    fun active() = live() || requested()
    val phone by Phone.settings.collectAsState()
    val pressToStart by rememberUpdatedState(phone.pressToStart)
    val lockMs by rememberUpdatedState(phone.talkLockMs)
    val releaseMs by rememberUpdatedState(phone.talkReleaseMs)
    val micRefused = stringResource(R.string.talk_needs_microphone)
    val askForMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) tell(micRefused)
    }

    fun haveMic(): Boolean {
        val granted = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!granted) askForMic.launch(Manifest.permission.RECORD_AUDIO)
        return granted
    }

    fun act(action: TalkAction) {
        when (action) {
            TalkAction.START -> target?.let { if (haveMic()) Connection.talkStart(it) else key.reset() }
            TalkAction.STOP -> {
                waiting[0]?.cancel()
                locked = false
                key.reset()
                if (active()) Connection.talkStop()
            }
            TalkAction.WAIT -> {
                waiting[0]?.cancel()
                waiting[0] = scope.launch {
                    delay(key.waitMs().toLong())
                    act(key.waitOver())
                }
            }
            TalkAction.LOCK -> {
                waiting[0]?.cancel()
                locked = true
                Connection.announceTalkLock()
            }
            TalkAction.RESUME -> waiting[0]?.cancel()
            TalkAction.NOTHING -> {}
        }
    }

    fun lock(): Boolean {
        val action = key.lockTurn(live())
        act(action)
        return action == TalkAction.LOCK
    }

    fun press(toggle: Boolean, button: Key? = null) {
        when {
            toggle -> act(if (active()) TalkAction.STOP else TalkAction.START)
            waiting[0]?.isActive == true && lastButton != button -> act(TalkAction.STOP)
            else -> {
                lastButton = button
                act(key.down(false, active()))
            }
        }
    }

    fun release(released: Boolean) {
        if (released) act(key.up(false, live(), lockMs.toUShort(), releaseMs.toUShort())) else act(TalkAction.STOP)
    }

    fun cancelHeld() {
        if (hardware.cancel() || (lastButton != null && waiting[0]?.isActive == true)) release(false)
    }

    val windowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(windowFocused) {
        if (!windowFocused) {
            cancelHeld()
            if (touch.finish() || waiting[0]?.isActive == true) release(false)
        }
    }

    // A turn ended some other way (refused, cut off): the next press starts afresh.
    LaunchedEffect(talking, pending) {
        if (!active()) {
            locked = false
            waiting[0]?.cancel()
            key.reset()
        }
    }
    DisposableEffect(target) {
        onDispose {
            if (hardware.cancel() || touch.finish() || requested() || locked || waiting[0]?.isActive == true) act(TalkAction.STOP)
        }
    }

    val label = when {
        target == null -> stringResource(R.string.talk_choose)
        pending -> stringResource(R.string.talk_wait_for, name.orEmpty())
        talking && locked -> stringResource(R.string.talk_locked_to, name.orEmpty())
        talking && !pressToStart -> stringResource(R.string.talk_slide, name.orEmpty())
        talking -> stringResource(R.string.talk_talking_to, name.orEmpty())
        else -> stringResource(R.string.talk_to, name.orEmpty())
    }
    val lockLabel = stringResource(R.string.talk_lock_action)
    val startLabel = stringResource(R.string.talk_start)
    val stopLabel = stringResource(if (pending) R.string.cancel_turn else R.string.talk_stop)
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp)
            .padding(16.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (talking) colors.error else if (target == null) colors.surfaceVariant else colors.primary)
            .focusHighlight()
            .onFocusChanged { if (!it.isFocused) cancelHeld() }
            .onKeyEvent { event ->
                if (target == null || event.key !in talkKeys) return@onKeyEvent false
                when (event.type) {
                    KeyEventType.KeyDown -> if (hardware.down(event.key, pressToStart)) press(pressToStart, event.key)
                    KeyEventType.KeyUp -> if (hardware.up(event.key)) release(true)
                    else -> return@onKeyEvent false
                }
                true
            }
            .focusable(enabled = target != null)
            .pointerInput(target) {
                if (target == null) return@pointerInput
                awaitEachGesture {
                    val first = awaitFirstDown()
                    if (pressToStart) {
                        press(true)
                        waitForUpOrCancellation()
                        return@awaitEachGesture
                    }
                    val starting = !active()
                    touch.begin()
                    press(false)
                    var released = false
                    try {
                        // Keep following the original finger beyond the top edge of the button.
                        while (touch.held) {
                            val event = awaitPointerEvent()
                            val point = event.changes.singleOrNull() ?: break
                            if (point.id != first.id || point.isConsumed) break
                            val delta = point.position - first.position
                            if (starting && touch.slide(delta.x, -delta.y, 40.dp.toPx(), live())) lock()
                            point.consume()
                            if (!point.pressed) {
                                released = true
                                break
                            }
                        }
                    } finally {
                        if (touch.finish()) release(released)
                    }
                }
            }
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                if (target == null) {
                    disabled()
                } else {
                    onClick {
                        press(true)
                        true
                    }
                    customActions = buildList {
                        add(CustomAccessibilityAction(startLabel) { act(TalkAction.START); true })
                        if (talking && !locked && !pressToStart) {
                            add(CustomAccessibilityAction(lockLabel) { lock() })
                        }
                        add(CustomAccessibilityAction(stopLabel) { act(TalkAction.STOP); true })
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleLarge,
            color = if (talking) colors.onError else if (target == null) colors.onSurfaceVariant else colors.onPrimary,
        )
    }
}

/** A canceled gesture loses ownership immediately. Crossing before the grant cannot arm a lock. */
internal class TouchHold {
    var held = false
        private set
    private var above = false

    fun begin() {
        held = true
        above = false
    }

    fun slide(dx: Float, up: Float, threshold: Float, live: Boolean): Boolean {
        val crossed = up >= threshold && up > kotlin.math.abs(dx)
        val lock = held && crossed && !above && live
        above = crossed
        return lock
    }

    fun finish(): Boolean {
        val wasHeld = held
        held = false
        return wasHeld
    }
}

internal val talkKeys = setOf(Key.Spacebar, Key.Enter, Key.NumPadEnter, Key.DirectionCenter)

/** Ignore repeats and unmatched releases. A toggle never owns a held turn. */
internal class HardwareTalk {
    private var held: Key? = null
    private var toggle = false

    fun down(key: Key, toggles: Boolean): Boolean {
        if (held != null || key !in talkKeys) return false
        held = key
        toggle = toggles
        return true
    }

    fun up(key: Key) = held == key && cancel()

    fun cancel(): Boolean {
        val stop = held != null && !toggle
        held = null
        return stop
    }
}
