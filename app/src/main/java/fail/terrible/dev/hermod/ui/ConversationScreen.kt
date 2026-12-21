// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import androidx.compose.ui.platform.LocalContext
import fail.terrible.dev.hermod.engine.contact
import fail.terrible.dev.hermod.engine.find
import androidx.compose.material.icons.filled.Close
import fail.terrible.dev.hermod.ui.kit.IconMenuItem
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.remember
import fail.terrible.dev.hermod.ui.kit.focusHighlight
import fail.terrible.dev.hermod.ui.kit.returnAfter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import fail.terrible.dev.hermod.ui.kit.Heading
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.unit.dp
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.engine.Connection
import fail.terrible.dev.hermod.engine.ConnectionState
import fail.terrible.dev.hermod.engine.HistoryItem
import fail.terrible.dev.hermod.engine.Target
import fail.terrible.dev.hermod.ui.kit.ActionsMenuButton
import fail.terrible.dev.hermod.ui.kit.ButtonStyle
import fail.terrible.dev.hermod.ui.kit.ConfirmDialog
import fail.terrible.dev.hermod.ui.kit.KitButton

/**
 * One conversation: its history (messages and turns, newest at the bottom), a field to write a
 * message, and the talk button. Each history item is one stop, read as the desktop reads it; a
 * turn plays on a double tap, and Reply is among each item's actions. Messages read aloud as they
 * come (Connection), so the list itself does not announce them.
 *
 * [onBack] is null when the lists are beside it, on a wide screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationScreen(state: ConnectionState, target: Target, onBack: (() -> Unit)?) {
    val name = conversationName(LocalContext.current.resources, state, target)
    val missed = state.missed[target] ?: 0
    var replyTo by rememberSaveable(target) { mutableStateOf<Long?>(null) }
    val answering = replyTo?.let { id -> state.history.firstOrNull { it.id == id } }
    val list = rememberLazyListState()
    // Heidrun's reactions: an item's actions (a long press, or React), a typed reaction, and who
    // reacted, each for the item by its id.
    var actionsFor by rememberSaveable(target) { mutableStateOf<Long?>(null) }
    var customFor by rememberSaveable(target) { mutableStateOf<Long?>(null) }
    var whoFor by rememberSaveable(target) { mutableStateOf<Long?>(null) }
    var whoShown by rememberSaveable(target) { mutableStateOf<String?>(null) }
    var reportFor by rememberSaveable(target) { mutableStateOf<Long?>(null) }
    var deleteFor by rememberSaveable(target) { mutableStateOf<Long?>(null) }
    fun item(id: Long?) = id?.let { i -> state.history.firstOrNull { it.id == i } }
    // Anyone's, for a channel's staff; one's own, for anyone. Only what the server has.
    val staff = (state.find(target) as? fail.terrible.dev.hermod.engine.Channel)?.level != null
    item(actionsFor)?.let { it ->
        ItemActionsSheet(
            item = it,
            line = it.lineNow(),
            onReact = { emoji, mine -> Connection.react(target, it.id, emoji, !mine) },
            onCustomReaction = { customFor = it.id },
            onReply = { replyTo = it.id },
            onPlay = if (it.kind is HistoryItem.Kind.Voice) ({ Connection.playItem(target, it.id) }) else null,
            onShowWho = { whoShown = null; whoFor = it.id },
            onDismiss = { actionsFor = null },
            onReport = if (it.own) null else ({ reportFor = it.id }),
            onMarkHeard = if (it.kind is HistoryItem.Kind.Voice) ({ heard -> Connection.markHeard(target, it.id, heard) }) else null,
            onMarkUnread = if (it.own) null else ({ Connection.markUnread(target, it.id) }),
            onDeleteHere = { Connection.deleteItem(target, it.id, false) },
            onDeleteEverywhere = if (it.seq > 0 && (it.own || staff)) ({ deleteFor = it.id }) else null,
        )
    }
    item(deleteFor)?.let { it ->
        ConfirmDialog(
            title = stringResource(R.string.item_delete_everyone_title),
            body = stringResource(R.string.item_delete_everyone_ask),
            confirmLabel = stringResource(R.string.item_delete_everyone_confirm),
            onConfirm = { deleteFor = null; Connection.deleteItem(target, it.id, true) },
            onDismiss = { deleteFor = null },
        )
    }
    item(reportFor)?.let { it ->
        // What was said goes as its line, copied as plain text: never the signed message.
        ReportDialog(state, person = true, who = it.from, name = it.name, conversation = target, item = it.id) { reportFor = null }
    }
    customFor?.let { id ->
        CustomReactionDialog(
            key = id,
            onSend = { text -> Connection.react(target, id, text, item(id)?.ownReaction(text) != true) },
            onDismiss = { customFor = null },
        )
    }
    item(whoFor)?.let { it ->
        ReactionDetailsSheet(it, whoShown, onSelect = { whoShown = it }, onDismiss = { whoFor = null })
    }
    var action by rememberSaveable(target) { mutableStateOf<ConversationAction?>(null) }
    action?.let { ConversationActionDialog(it, state, target, name, onDismiss = { action = null }) }
    // Conversation settings, a page over the conversation; Back returns here, to its button.
    var settingsOpen by rememberSaveable(target) { mutableStateOf(false) }
    var settingsLeft by remember(target) { mutableStateOf(false) }
    if (settingsOpen) {
        ConversationSettingsScreen(state, target, name) { settingsOpen = false; settingsLeft = true }
        return
    }
    val settingsLabel = stringResource(R.string.conversation_settings)
    // A restored list can be reading older items. Only follow from the end.
    var following by rememberSaveable(target) { mutableStateOf(true) }
    LaunchedEffect(target, list) {
        androidx.compose.runtime.snapshotFlow { list.isScrollInProgress to list.canScrollForward }.collect { (moving, more) ->
            if (moving) following = !more
        }
    }
    LaunchedEffect(target, state.history.lastOrNull()?.id) {
        if (following && state.history.isNotEmpty()) list.scrollToItem(state.history.lastIndex)
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(name, Modifier.semantics { heading() }) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    }
                },
                actions = {
                    // Actions first, then the conversation's settings, as TalkBack reaches them.
                    ActionsMenuButton(stringResource(R.string.conversation_options)) { close ->
                        if (missed > 0) {
                            IconMenuItem(stringResource(R.string.play_missed, missed), Icons.Filled.PlayArrow) { close(); Connection.playMissed(target) }
                        }
                        IconMenuItem(stringResource(R.string.stop_playing), Icons.Filled.Stop) { close(); Connection.stopPlaying() }
                        for ((label, act) in markActions(state, target)) {
                            IconMenuItem(label, Icons.Filled.DoneAll) { close(); act() }
                        }
                        if (state.find(target) != null) {
                            IconMenuItem(stringResource(R.string.conversation_settings_menu), Icons.Filled.Tune) { close(); settingsOpen = true }
                        }
                        ConversationMenuItems(state, target, close) { action = it }
                    }
                    if (state.find(target) != null) {
                        IconButton(onClick = { settingsLeft = false; settingsOpen = true }, modifier = rememberReturnFocus(settingsLeft).focusHighlight()) {
                            Icon(Icons.Filled.Tune, contentDescription = settingsLabel)
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            val listener = (state.find(target) as? fail.terrible.dev.hermod.engine.Channel)?.listener == true
            if (listener) {
                Text(stringResource(R.string.listener_only, name), Modifier.fillMaxWidth().padding(16.dp))
            } else {
                TalkButton(target, name, state.talking && state.talkingTo == target, state.requestedTalk == target)
            }
            Heading(stringResource(R.string.conversation_history_heading))
            if (state.history.isEmpty()) {
                Text(stringResource(R.string.history_empty), Modifier.padding(16.dp))
            }
            val replyLabel = stringResource(R.string.reply)
            val playLabel = stringResource(R.string.play)
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list) {
                items(state.history, key = { it.id }) { item ->
                    HistoryRow(
                        item,
                        overlay = item.id in listOf(actionsFor, customFor, whoFor, reportFor, deleteFor),
                        onPlay = if (item.kind is HistoryItem.Kind.Voice) ({ Connection.playItem(target, item.id) }) else null,
                        onReply = { replyTo = item.id },
                        onActions = { actionsFor = item.id },
                        onToggle = { emoji, mine -> Connection.react(target, item.id, emoji, !mine) },
                        onAddReaction = { customFor = item.id },
                        onShowWho = { emoji -> whoShown = emoji; whoFor = item.id },
                        replyLabel = replyLabel,
                        playLabel = playLabel,
                    )
                }
            }
            if (answering != null) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.replying_to, answering.name, answering.excerpt),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    KitButton(icon = Icons.Filled.Close, label = stringResource(R.string.cancel_reply), onClick = { replyTo = null }, style = ButtonStyle.TEXT)
                }
            }
            // A listener hears and reads only; the engine refuses their talking with its own words.
            if (listener) return@Column
            MessageComposer(
                key = target.toJson(),
                label = stringResource(R.string.message_to, name),
                onSend = { text ->
                    Connection.sendMessage(target, text, replyTo)
                    replyTo = null
                },
            )

        }
    }
}

/**
 * One item: its line, read whole, with its reactions, as the desktop says them. A turn plays on a
 * double tap; a long press opens its actions (Heidrun's), and Reply, Play and React are among the
 * screen reader's actions. Its reactions follow as chips, each toggling this account's.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryRow(
    item: HistoryItem,
    overlay: Boolean,
    onPlay: (() -> Unit)?,
    onReply: () -> Unit,
    onActions: () -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onAddReaction: () -> Unit,
    onShowWho: (String) -> Unit,
    replyLabel: String,
    playLabel: String,
) {
    val line = item.lineNow()
    val reactLabel = stringResource(R.string.chat_react_send)
    val actionsLabel = stringResource(R.string.chat_message_actions)
    Column(Modifier.fillMaxWidth()) {
        Text(
            line,
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .returnAfter(overlay)
                .combinedClickable(onClick = { onPlay?.invoke() }, onLongClick = onActions)
                .clearAndSetSemantics {
                    contentDescription = line
                    if (onPlay != null) onClick(label = playLabel) { onPlay(); true }
                    onLongClick(label = actionsLabel) { onActions(); true }
                    customActions = buildList {
                        add(CustomAccessibilityAction(replyLabel) { onReply(); true })
                        if (onPlay != null) add(CustomAccessibilityAction(playLabel) { onPlay(); true })
                        add(CustomAccessibilityAction(reactLabel) { onActions(); true })
                    }
                }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = if (item.isMissed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        val groups = reactionGroups(item)
        if (groups.isNotEmpty()) ReactionRow(groups, onToggle, onAddReaction, onShowWho)
    }
}

/** How a conversation is named on screen: a contact by the name the user knows them by. */
internal fun conversationName(res: android.content.res.Resources, state: ConnectionState, target: Target): String = when (target.kind) {
    Target.Kind.CHANNEL -> state.channels.firstOrNull { it.target == target }?.let(ChannelWords::spoken) ?: target.name
    Target.Kind.CONTACT -> state.contact(target)?.let {
        ConversationRows.contactName(res, it, state.address.substringAfter('@', "").ifEmpty { null })
    } ?: target.name
}

