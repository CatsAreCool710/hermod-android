// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Close
import fail.terrible.dev.hermod.ui.kit.returnAfter
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fail.terrible.dev.hermod.engine.Names
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.engine.ChannelKind
import fail.terrible.dev.hermod.engine.Availability
import fail.terrible.dev.hermod.engine.Connection
import fail.terrible.dev.hermod.engine.ConnectionState
import fail.terrible.dev.hermod.engine.Status
import fail.terrible.dev.hermod.ui.kit.Choice
import fail.terrible.dev.hermod.ui.kit.DialogAction
import fail.terrible.dev.hermod.ui.kit.FieldKind
import fail.terrible.dev.hermod.ui.kit.Heading
import fail.terrible.dev.hermod.ui.kit.InfoDialog
import fail.terrible.dev.hermod.ui.kit.KitButton
import fail.terrible.dev.hermod.ui.kit.KitDialog
import fail.terrible.dev.hermod.ui.kit.KitField
import fail.terrible.dev.hermod.ui.kit.KitNumberField
import fail.terrible.dev.hermod.ui.kit.RadioGroup
import fail.terrible.dev.hermod.ui.kit.SwitchRow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The dialogs the lists' menu opens, as the desktop's Conversations and Status menus. */
enum class ListAction { STATUS, NEW_CHANNEL, ADD_CHANNEL, ADD_CONTACT, JOIN_LINK, MOTD, PUBLIC_LIST, CONTACT_LINK, CONTACT_LINKS, LISTENING }

@Composable
fun ListActionDialog(action: ListAction, state: ConnectionState, onDismiss: () -> Unit, tab: MainTab? = null) {
    when (action) {
        ListAction.STATUS -> InfoDialog(title = stringResource(R.string.account_status), onDismiss = onDismiss) {
            Column { StatusChoices(state) }
        }
        ListAction.NEW_CHANNEL -> NewChannelDialog(state, tab?.kind, onDismiss)
        ListAction.ADD_CHANNEL -> JoinChannelDialog(state, onDismiss)
        ListAction.ADD_CONTACT -> OneFieldDialog(
            title = stringResource(R.string.add_contact_title),
            label = stringResource(R.string.add_contact_address),
            hint = stringResource(R.string.add_contact_about),
            confirm = stringResource(R.string.add_contact_button),
            kind = FieldKind.EMAIL,
            onDismiss = onDismiss,
        ) { Connection.addContact(it) }
        ListAction.JOIN_LINK -> JoinLinkDialog(onDismiss)
        ListAction.MOTD -> MotdDialog(state, onDismiss)
        ListAction.PUBLIC_LIST -> PublicChannelsDialog(state, onDismiss)
        ListAction.CONTACT_LINK -> ContactLinkDialog(state, onDismiss)
        ListAction.CONTACT_LINKS -> ContactLinksDialog(state, onDismiss)
        ListAction.LISTENING -> ListeningDialog(state, onDismiss)
    }
}

/** Your availability and status message, on every device of the account. */
@Composable
fun StatusChoices(state: ConnectionState) {
    RadioGroup(
        listOf(
            Choice(Availability.AVAILABLE, stringResource(R.string.status_available)),
            Choice(Availability.AWAY, stringResource(R.string.status_away)),
            Choice(Availability.BUSY, stringResource(R.string.status_busy), stringResource(R.string.status_busy_about)),
            Choice(Availability.INVISIBLE, stringResource(R.string.status_invisible), stringResource(R.string.status_invisible_about)),
        ),
        state.status.availability,
        { Connection.setStatus(state.status.copy(availability = it)) },
    )
    var message by rememberSaveable(state.status.message) { mutableStateOf(state.status.message) }
    KitField(value = message, onValueChange = { if (it.length <= 100) message = it }, label = stringResource(R.string.account_status_message))
    KitButton(
        icon = Icons.Filled.Save, label = stringResource(R.string.account_save_status_message),
        onClick = { Connection.setStatus(Status(state.status.availability, message.trim())) },
        enabled = message.trim() != state.status.message,
    )
}

/** A dialog asking for one thing, sent with [onSend] when it is filled in. */
@Composable
internal fun OneFieldDialog(
    title: String,
    label: String,
    confirm: String,
    onDismiss: () -> Unit,
    hint: String? = null,
    kind: FieldKind = FieldKind.TEXT,
    initial: String = "",
    singleLine: Boolean = true,
    /** An empty field is an answer too, such as no nickname. */
    allowEmpty: Boolean = false,
    validate: (String) -> String? = { null },
    onSend: (String) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val needed = stringResource(R.string.field_needed)
    val problem = needed.takeIf { text.isBlank() && !allowEmpty } ?: validate(text.trim())
    KitDialog(
        title = title,
        onDismiss = onDismiss,
        confirm = DialogAction(confirm, blockedBy = problem) { onSend(text.trim()); onDismiss() },
        contentTakesFocus = true,
    ) {
        KitField(
            value = text,
            onValueChange = { text = it },
            label = label,
            hint = hint,
            kind = kind,
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 3,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * A new channel, set up as the desktop's New channel dialog does: who may join, its talk time limit
 * and welcome message as its first rules, and who to invite.
 */
@Composable
private fun NewChannelDialog(state: ConnectionState, tabKind: ChannelKind?, onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { Connection.channelLimits() }
    val limits = state.channelLimits
    // A channel tab's own kind alone; from elsewhere, each kind the account may create.
    val offered = NewChannelKinds.offered(tabKind, limits?.public?.allowed == true, state.localAccount)
    var name by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(offered.firstOrNull() ?: ChannelKind.PRIVATE) }
    // A private channel takes people from this server only, unless chosen otherwise.
    var fromOtherServers by rememberSaveable { mutableStateOf(false) }
    var talkLimit by rememberSaveable { mutableIntStateOf(0) }
    var welcome by rememberSaveable { mutableStateOf("") }
    var invite by rememberSaveable { mutableStateOf("") }
    val needed = stringResource(R.string.new_channel_needs_name)
    val nameProblem = when (Names.problem(name, channel = true)) {
        Names.Problem.LEADING_DASH -> stringResource(R.string.channel_name_dash)
        Names.Problem.RESERVED -> stringResource(R.string.name_reserved, name.trim())
        null -> null
    }
    KitDialog(
        title = stringResource(
            when (offered.singleOrNull()) {
                ChannelKind.PRIVATE -> R.string.new_channel_title_private
                ChannelKind.PUBLIC -> R.string.new_channel_title_public
                ChannelKind.LOCAL -> R.string.new_channel_title_local
                null -> R.string.new_channel_title
            },
        ),
        onDismiss = onDismiss,
        confirm = DialogAction(stringResource(R.string.new_channel_button), blockedBy = needed.takeIf { name.isBlank() } ?: nameProblem) {
            val rules = buildList {
                if (talkLimit > 0) add(buildJsonObject { put("TalkLimit", talkLimit) })
                if (welcome.isNotBlank()) add(buildJsonObject { put("Welcome", welcome.trim()) })
            }
            val people = invite.split(',', ' ', '\n').map { it.trim() }.filter { it.isNotEmpty() }
            val (inviteOnly, open) = NewChannelKinds.sent(kind, fromOtherServers && !state.localAccount)
            Connection.newChannel(name, inviteOnly, open, rules, people)
            onDismiss()
        },
        contentTakesFocus = true,
    ) {
        KitField(value = name, onValueChange = { name = it }, label = stringResource(R.string.new_channel_name), modifier = Modifier.fillMaxWidth())
        nameProblem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (offered.size > 1) {
            Heading(stringResource(R.string.new_channel_kind))
            RadioGroup(
                offered.map { k -> Choice(k, stringResource(kindLabel(k)), stringResource(kindAbout(k))) },
                kind,
                { kind = it },
            )
        } else {
            // What the one kind is, read before its count.
            Text(stringResource(kindAbout(kind)))
        }
        // How many of that kind the account has, and the most: "Private channels: 2 of 25 used."
        limits?.line(NewChannelKinds.pool(kind))?.let { Text(it) }
        if (kind == ChannelKind.PRIVATE && !state.localAccount) {
            Heading(stringResource(R.string.new_channel_reach))
            RadioGroup(
                listOf(
                    Choice(false, stringResource(R.string.new_channel_this_server)),
                    Choice(true, stringResource(R.string.new_channel_other_servers)),
                ),
                fromOtherServers,
                { fromOtherServers = it },
            )
        }
        TalkLimitField(talkLimit, server = state.serverTalk) { talkLimit = it }
        WelcomeField(welcome) { welcome = it }
        KitField(
            value = invite,
            onValueChange = { invite = it },
            label = stringResource(R.string.new_channel_invite),
            hint = stringResource(R.string.new_channel_invite_about),
            kind = FieldKind.EMAIL,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun BlockSender(row: String, address: String) {
    var open by remember(row, address) { mutableStateOf(false) }
    KitButton(
        label = stringResource(R.string.block_request, address),
        modifier = Modifier.returnAfter(open),
        onClick = { open = true },
    )
    if (open) BlockDialog(address) { open = false }
}

/** Channel invitations and contact requests waiting, each with its answers. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RequestsList(state: ConnectionState) {
    var answering by rememberSaveable { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading(stringResource(R.string.invitations_channels))
        if (state.invitations.isEmpty()) Text(stringResource(R.string.invitations_none))
        for (i in state.invitations) {
            val from = when {
                i.verified -> stringResource(R.string.invitation_from_verified, i.from)
                i.contact -> stringResource(R.string.invitation_from_contact, i.from)
                else -> stringResource(R.string.invitation_from_stranger, i.from)
            }
            Text(stringResource(if (i.private) R.string.invitation_private else R.string.invitation_public, i.channel, from))
            // What the channel is and who made it, as the engine says it.
            if (i.on.isNotEmpty()) {
                runCatching { uniffi.hermod_mobile.channelAbout(i.private, i.maker, i.on) }.getOrNull()?.let { Text(it) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KitButton(
                    icon = Icons.AutoMirrored.Filled.Login, label = stringResource(R.string.invitation_join),
                    description = stringResource(R.string.invitation_join_named, i.channel),
                    onClick = { Connection.acceptInvitation(i.id) },
                )
                KitButton(
                    icon = Icons.Filled.Close, label = stringResource(R.string.invitation_decline),
                    description = stringResource(R.string.invitation_decline_named, i.channel),
                    onClick = { Connection.declineInvitation(i.id) },
                )
                BlockSender(i.id, Names.fullAddress(i.from, state.address))
            }
        }
        SwitchRow(
            label = stringResource(R.string.invitations_auto_join),
            checked = state.autoJoin,
            onCheckedChange = { Connection.setAutoJoin(it) },
            description = stringResource(R.string.invitations_auto_join_about),
        )
        Heading(stringResource(R.string.invitations_contacts))
        if (state.contactRequests.isEmpty()) Text(stringResource(R.string.invitations_none))
        for (r in state.contactRequests) {
            val address = Names.fullAddress(r.address.ifEmpty { r.name }, state.address)
            val label = Names.label(address, state.address)
            val who = r.displayName?.let { "$it, $label" } ?: label
            Text(who)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KitButton(
                    icon = Icons.Filled.PersonAdd, label = stringResource(R.string.contact_request_add),
                    description = stringResource(R.string.contact_request_add_named, who),
                    onClick = { Connection.addContact(r.address.ifEmpty { r.name }) },
                )
                KitButton(
                    icon = Icons.Filled.Close, label = stringResource(R.string.contact_request_decline),
                    description = stringResource(R.string.contact_request_decline_named, who),
                    onClick = { Connection.declineContact(r.name) },
                )
                BlockSender(r.name, address)
            }
        }
        // For a channel's admins and owners: who asks to join it.
        val asking = state.channels.filter { it.asking > 0 }
        if (asking.isNotEmpty()) {
            Heading(stringResource(R.string.join_requests_heading))
            for (c in asking) {
                val spoken = ChannelWords.spoken(c)
                Text(stringResource(R.string.join_requests_row, spoken, pluralStringResource(R.plurals.row_asking, c.asking, c.asking)))
                KitButton(
                    icon = Icons.Filled.PersonAdd, label = stringResource(R.string.join_requests_answer),
                    description = stringResource(R.string.join_requests_answer_named, spoken),
                    onClick = { answering = c.name },
                )
            }
        }
    }
    answering?.let { channel ->
        val name = state.channels.firstOrNull { it.name == channel }?.let(ChannelWords::spoken) ?: channel
        JoinRequestsDialog(state, channel, name) { answering = null }
    }
}

/** Joins by a channel link or server invitation, pasted or scanned from a QR code. */
@Composable
private fun JoinLinkDialog(onDismiss: () -> Unit) {
// Not saved with the screen: a link may be secret.
var link by remember { mutableStateOf("") }
val needed = stringResource(R.string.field_needed)
val scan = rememberQrScanner { link = it }
KitDialog(
    title = stringResource(R.string.join_link_title),
    onDismiss = onDismiss,
    confirm = DialogAction(stringResource(R.string.join_link_button), blockedBy = needed.takeIf { link.isBlank() }) {
        // Channel and contact links: the engine asks first, naming the channel's kind and maker.
        if (InviteLink.isLink(link)) Connection.openInvite(link.trim()) else Connection.askJoinLink(link)
        onDismiss()
    },
    contentTakesFocus = true,
) {
    Text(stringResource(R.string.join_link_about))
    KitField(value = link, onValueChange = { link = it }, label = stringResource(R.string.join_link_field), kind = FieldKind.PLAIN, modifier = Modifier.fillMaxWidth())
    KitButton(icon = Icons.Filled.QrCodeScanner, label = stringResource(R.string.qr_scan), onClick = scan)
}
}

/** The server's message of the day, asked for as it opens. */
@Composable
private fun MotdDialog(state: ConnectionState, onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { Connection.motd() }
    InfoDialog(title = stringResource(R.string.motd_title), onDismiss = onDismiss) {
        val text = when (val m = state.motd) {
            null -> stringResource(R.string.loading)
            "" -> stringResource(R.string.motd_none)
            else -> m
        }
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * A channel's talk time limit in seconds, 0 for the server's: when making one or changing it.
 * [server] is the server's own limit when known (0 if not): nothing longer is taken, since the
 * server would cut it to its own.
 */
@Composable
internal fun TalkLimitField(seconds: Int, server: Int = 0, onCommit: (Int) -> Unit) = KitNumberField(
    value = seconds,
    range = 0..(if (server > 0) server else 600),
    onCommit = onCommit,
    label = stringResource(R.string.new_channel_talk_limit),
    hint = if (server > 0) {
        stringResource(R.string.new_channel_talk_limit_server, server)
    } else {
        stringResource(R.string.new_channel_talk_limit_about)
    },
)

/** A channel's welcome, said to each who joins: when making one or changing it. */
@Composable
internal fun WelcomeField(text: String, onChange: (String) -> Unit) = KitField(
    value = text,
    onValueChange = onChange,
    label = stringResource(R.string.new_channel_welcome),
    hint = stringResource(R.string.new_channel_welcome_about),
    singleLine = false,
    modifier = Modifier.fillMaxWidth(),
)

/** A list of [items], each with [buttons], or [none] when empty. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> ItemsWithButtons(items: List<T>, none: String, line: @Composable (T) -> String, buttons: @Composable (T) -> Unit) {
    if (items.isEmpty()) Text(none)
    for (item in items) {
        Column(Modifier.fillMaxWidth()) {
            Text(line(item))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { buttons(item) }
        }
    }
}

private fun kindLabel(kind: ChannelKind) = when (kind) {
    ChannelKind.PRIVATE -> R.string.new_channel_private
    ChannelKind.PUBLIC -> R.string.new_channel_public
    ChannelKind.LOCAL -> R.string.new_channel_local
}

private fun kindAbout(kind: ChannelKind) = when (kind) {
    ChannelKind.PRIVATE -> R.string.new_channel_private_about
    ChannelKind.PUBLIC -> R.string.new_channel_public_about
    ChannelKind.LOCAL -> R.string.new_channel_local_about
}

@Composable
private fun JoinChannelDialog(state: ConnectionState, onDismiss: () -> Unit) {
    var route by remember { mutableStateOf<ListAction?>(null) }
    when (route) {
        ListAction.PUBLIC_LIST -> PublicChannelsDialog(state) { route = null }
        ListAction.JOIN_LINK -> JoinLinkDialog { route = null }
        else -> {
            var name by remember { mutableStateOf("") }
            val needed = stringResource(R.string.field_needed)
            KitDialog(
                title = stringResource(R.string.add_channel_title),
                onDismiss = onDismiss,
                confirm = DialogAction(stringResource(R.string.add_channel_button), blockedBy = needed.takeIf { name.isBlank() }) {
                    if (JoinRules.asksFirst(name) || name.trim().startsWith("hermod:", ignoreCase = true)) Connection.askJoinLink(name)
                    else Connection.addChannel(name.trim())
                    onDismiss()
                },
            ) {
                KitField(value = name, onValueChange = { name = it }, label = stringResource(R.string.add_channel_name),
                    hint = stringResource(R.string.add_channel_about), modifier = Modifier.fillMaxWidth())
                KitButton(label = stringResource(R.string.menu_join_link), onClick = { route = ListAction.JOIN_LINK })
                KitButton(label = stringResource(R.string.menu_public_list), onClick = { route = ListAction.PUBLIC_LIST })
            }
        }
    }
}
