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
 * The talk button, large, at the bottom: hold to talk, let go to stop; a quick double tap keeps
 * talking until the next press, as the desktop's talk key does (hermod-core's talk latch).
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
    val waiting = remember { arrayOfNulls<Job>(1) }
    fun live() = Connection.state.value.let { it.talking && it.talkingTo == target }
    fun requested() = target != null && Connection.state.value.requestedTalk == target
    fun active() = live() || requested()
    val phone by Phone.settings.collectAsState()
    val pressToStart by rememberUpdatedState(phone.pressToStart)
    val to by rememberUpdatedState(target)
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
            TalkAction.START -> to?.let { if (haveMic()) Connection.talkStart(it) else key.reset() }
            TalkAction.STOP -> {
                waiting[0]?.cancel()
                key.reset()
                Connection.talkStop()
            }
            TalkAction.WAIT -> {
                waiting[0]?.cancel()
                waiting[0] = scope.launch {
                    delay(uniffi.hermod_mobile.doubleTapMs().toLong())
                    act(key.waitOver())
                }
            }
            TalkAction.LOCK -> waiting[0]?.cancel()
            TalkAction.NOTHING -> {}
        }
    }

    fun press(toggle: Boolean) {
        if (toggle) act(if (active()) TalkAction.STOP else TalkAction.START)
        else act(key.down(false, active()))
    }

    fun release(released: Boolean) {
        if (released) act(key.up(false, live())) else act(TalkAction.STOP)
    }

    fun cancelHeld() {
        if (hardware.cancel()) release(false)
    }

    val windowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(windowFocused) {
        if (!windowFocused) cancelHeld()
    }

    // A turn ended some other way (refused, cut off): the next press starts afresh.
    LaunchedEffect(talking, pending) {
        if (!active()) {
            waiting[0]?.cancel()
            key.reset()
        }
    }
    DisposableEffect(target) {
        onDispose {
            if (hardware.cancel() || requested()) act(TalkAction.STOP)
        }
    }

    val label = when {
        target == null -> stringResource(R.string.talk_choose)
        pending -> stringResource(R.string.talk_wait_for, name.orEmpty())
        talking -> stringResource(R.string.talk_talking_to, name.orEmpty())
        else -> stringResource(R.string.talk_to, name.orEmpty())
    }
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
                    KeyEventType.KeyDown -> if (hardware.down(event.key, pressToStart)) press(pressToStart)
                    KeyEventType.KeyUp -> if (hardware.up(event.key)) release(true)
                    else -> return@onKeyEvent false
                }
                true
            }
            .focusable(enabled = target != null)
            .pointerInput(target) {
                if (target == null) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown()
                    val toggle = pressToStart
                    press(toggle)
                    var released = false
                    try {
                        released = waitForUpOrCancellation() != null
                    } finally {
                        if (!toggle) release(released)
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
                    customActions = listOf(
                        CustomAccessibilityAction(startLabel) { act(TalkAction.START); true },
                        CustomAccessibilityAction(stopLabel) { act(TalkAction.STOP); true },
                    )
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
