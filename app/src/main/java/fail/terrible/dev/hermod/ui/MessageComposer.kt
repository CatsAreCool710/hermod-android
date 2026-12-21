// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.ui.kit.KeyboardPanel
import fail.terrible.dev.hermod.ui.kit.KeyboardPanelButton
import fail.terrible.dev.hermod.ui.kit.KitButton
import fail.terrible.dev.hermod.ui.kit.deleteBeforeCursor
import fail.terrible.dev.hermod.ui.kit.focusHighlight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** How long after opening a conversation the emoji are loaded, so opening it doesn't wait for them. */
private const val EMOJI_WARMUP_MS = 1500L

/**
 * The message field, as Heidrun's: Android's own text box, the emoji button before it, which puts
 * the emoji picker in the keyboard's place, and Send after it. A ":" and a word at the end, as in
 * ":thumbs", offers emoji above the field, and closing it, as ":thumbs_up:", becomes the emoji.
 * The keyboard comes up only when asked for, not as the conversation opens.
 *
 * [key] keeps a draft for each conversation; [onSend] has the text, trimmed.
 */
@Composable
internal fun MessageComposer(key: String, label: String, onSend: (String) -> Unit) {
    val ctx = LocalContext.current
    val drafts = LocalDrafts.current
    var input by remember(drafts, key) { drafts.field(key) }
    var emojiOpen by rememberSaveable(key) { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    var tone by remember { mutableIntStateOf(EmojiRecents.tone(ctx)) }
    val control = remember { MessageFieldControl() }

    // The word after a ":" at the end, and the emoji to search, loaded off the main thread: a
    // moment after the conversation opens, or at once if a ":" comes first.
    val emojiQ = remember(input.text) { emojiQuery(input.text) }
    val emojiData by produceState(EmojiAssets.cached(), emojiQ != null) {
        if (value == null) {
            if (emojiQ == null) delay(EMOJI_WARMUP_MS)
            value = withContext(Dispatchers.Default) { EmojiAssets.load(ctx) }
        }
    }

    fun send() {
        val text = input.text.trim()
        if (text.isEmpty()) return
        onSend(text)
        input = TextFieldValue("")
    }

    /** [e] in place of the ":word" being typed. */
    fun pickEmoji(e: String) {
        val t = input.text
        val s = t.substring(0, t.lastIndexOf(':')) + e
        input = TextFieldValue(s, TextRange(s.length))
        EmojiRecents.add(ctx, e)
    }

    /** [e] where the cursor is, from the picker. */
    fun insertAtCursor(e: String) {
        val t = input.text
        val start = input.selection.min.coerceIn(0, t.length)
        val end = input.selection.max.coerceIn(0, t.length)
        input = TextFieldValue(t.substring(0, start) + e + t.substring(end), TextRange(start + e.length))
    }

    /**
     * A ":name:" just closed with its second colon becomes its emoji, as ":heart:" does: the
     * first suggestion for the name, in the skin tone chosen. Null when [after] isn't that.
     */
    fun closeEmoji(before: TextFieldValue, after: TextFieldValue): TextFieldValue? {
        if (after.text.length <= before.text.length || !after.selection.collapsed || after.selection.start != after.text.length) return null
        val name = closedEmojiName(after.text) ?: return null
        val data = emojiData ?: return null
        val e = data.suggest(name).firstOrNull()?.let { data.toned(it, tone) } ?: return null
        val t = after.text.dropLast(name.length + 2) + e
        EmojiRecents.add(ctx, e)
        return TextFieldValue(t, TextRange(t.length))
    }

    // The picker closed: the cursor goes back to the field, without the keyboard.
    var panelWasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(emojiOpen) {
        if (emojiOpen) panelWasOpen = true
        else if (panelWasOpen) {
            panelWasOpen = false
            delay(100)
            control.focusWithoutKeyboard()
        }
    }

    val data = emojiData
    val hinting = emojiQ != null && data != null && data.suggest(emojiQ).isNotEmpty()
    val suggestions: (@Composable () -> Unit)? = if (!hinting) null else { {
        EmojiHints(query = emojiQ!!, data = data!!, tone = tone, onPick = ::pickEmoji)
    } }

    // Where the field's row starts, in the window: the suggestions sit just above it.
    var barTop by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .onGloballyPositioned { barTop = it.positionInWindow().y.roundToInt() },
            verticalAlignment = Alignment.Bottom,
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .border(
                        1.dp,
                        if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        RoundedCornerShape(4.dp),
                    )
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                KeyboardPanelButton(
                    open = emojiOpen,
                    onOpenChange = { emojiOpen = it },
                    icon = Icons.Filled.EmojiEmotions,
                    label = stringResource(R.string.chat_cd_emoji),
                    hideKeyboard = control::hideKeyboard,
                    showKeyboard = control::showKeyboard,
                    modifier = Modifier.minimumInteractiveComponentSize().size(40.dp).focusHighlight(CircleShape),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box(Modifier.weight(1f).heightIn(min = 40.dp).padding(vertical = 9.dp), contentAlignment = Alignment.CenterStart) {
                    MessageField(
                        value = input,
                        onValueChange = { new -> input = closeEmoji(input, new) ?: new },
                        label = label,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        cursorColor = MaterialTheme.colorScheme.primary,
                        onFocusChange = { focused = it },
                        onKey = { false },
                        onSend = ::send,
                        actions = emptyList(),
                        menu = emptyList(),
                        suggestionsBottom = barTop,
                        suggestions = suggestions,
                        control = control,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            KitButton(
                icon = Icons.AutoMirrored.Filled.Send, label = stringResource(R.string.send),
                onClick = ::send,
                enabled = input.text.isNotBlank(),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        // The emoji, in the keyboard's place.
        KeyboardPanel(
            open = emojiOpen,
            onClose = { emojiOpen = false },
            fieldFocused = focused,
            title = stringResource(R.string.chat_cd_emoji),
            onShowKeyboard = {
                emojiOpen = false
                control.showKeyboard()
            },
            onDelete = {
                deleteBeforeCursor(input)?.let { (left, gone) ->
                    input = left
                    gone
                }
            },
        ) {
            EmojiPanel(
                onPick = ::insertAtCursor,
                tone = tone,
                onTone = { t -> tone = t; EmojiRecents.setTone(ctx, t) },
            )
        }
    }
}

/** The session owns edits, never a saved Android state bundle. */
internal class MessageDrafts {
    private val fields = mutableMapOf<String, androidx.compose.runtime.MutableState<TextFieldValue>>()
    fun field(key: String) = fields.getOrPut(key) { mutableStateOf(TextFieldValue("")) }
}

internal val LocalDrafts = androidx.compose.runtime.staticCompositionLocalOf { MessageDrafts() }
