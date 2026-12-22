// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PersonAdd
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
import androidx.compose.ui.res.stringResource
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.engine.Connection
import fail.terrible.dev.hermod.engine.ConnectionState
import fail.terrible.dev.hermod.engine.Role
import fail.terrible.dev.hermod.ui.kit.AskFirstButton
import fail.terrible.dev.hermod.ui.kit.Choice
import fail.terrible.dev.hermod.ui.kit.ChoiceSetting
import fail.terrible.dev.hermod.ui.kit.DialogAction
import fail.terrible.dev.hermod.ui.kit.Heading
import fail.terrible.dev.hermod.ui.kit.InfoDialog
import fail.terrible.dev.hermod.ui.kit.KitButton
import fail.terrible.dev.hermod.ui.kit.KitDialog
import fail.terrible.dev.hermod.ui.kit.KitField
import fail.terrible.dev.hermod.ui.kit.KitNumberField
import fail.terrible.dev.hermod.ui.kit.SwitchRow

/** How long a link lasts, as offered. */
@Composable
private fun lastsWords(seconds: Int?) = when (seconds) {
    LinkTerms.HOUR -> stringResource(R.string.link_lasts_hour)
    LinkTerms.DAY -> stringResource(R.string.link_lasts_day)
    null -> stringResource(R.string.link_lasts_forever)
    else -> stringResource(R.string.link_lasts_week)
}

@Composable
private fun usesWords(uses: Int?) = when (uses) {
    null -> stringResource(R.string.link_uses_any)
    1 -> stringResource(R.string.link_uses_one)
    5 -> stringResource(R.string.link_uses_five)
    else -> stringResource(R.string.link_uses_twenty_five)
}

/** Guest choices: a member, three lengths, or a number of days (-1 here). */
private const val GUEST_DAYS = -1

@Composable
private fun guestWords(guest: Int?) = when (guest) {
    null -> stringResource(R.string.link_guest_member)
    LinkTerms.HOUR -> stringResource(R.string.link_guest_hour)
    LinkTerms.DAY -> stringResource(R.string.link_guest_day)
    GUEST_DAYS -> stringResource(R.string.link_guest_days)
    else -> stringResource(R.string.link_guest_week)
}

/**
 * An invite link to a channel, as the desktop's Copy invite link: for an invite-only channel, how
 * long it lasts, how many it lets in, whether those who join are guests or only listen, and a
 * label; then the link, shown once, with what it does. A public channel's link is plain.
 */
@Composable
internal fun InviteLinkDialog(state: ConnectionState, channel: String, name: String, private: Boolean, onDismiss: () -> Unit) {
    var asked by remember { mutableStateOf(!private) }
    LaunchedEffect(asked) { if (asked && !private) Connection.channelLink(channel) }
    val link = state.channelLink?.takeIf { it.channel == channel }
    val close = { Connection.forgetChannelLink(); onDismiss() }
    if (asked) {
        if (link == null) {
            InfoDialog(title = stringResource(R.string.link_title, name), onDismiss = close) { Text(stringResource(R.string.loading)) }
        } else {
            LinkDialog(
                title = stringResource(R.string.link_title, name),
                about = link.about.ifEmpty { stringResource(if (link.private) R.string.link_private_about else R.string.link_public_about) },
                link = link.link,
                secret = link.private,
                appLink = link.appLink,
                shareable = true,
                onDismiss = close,
            )
        }
        return
    }
    var lasts by rememberSaveable { mutableStateOf<Int?>(LinkTerms().expiresIn) }
    var uses by rememberSaveable { mutableStateOf<Int?>(LinkTerms().uses) }
    var guest by rememberSaveable { mutableStateOf<Int?>(null) }
    var days by rememberSaveable { mutableIntStateOf(3) }
    var listener by rememberSaveable { mutableStateOf(false) }
    var label by rememberSaveable { mutableStateOf("") }
    val labelTooLong = stringResource(R.string.link_label_too_long)
    KitDialog(
        title = stringResource(R.string.link_title, name),
        onDismiss = onDismiss,
        confirm = DialogAction(stringResource(R.string.link_make), blockedBy = labelTooLong.takeIf { !LinkTerms(label = label).labelOk }) {
            val terms = LinkTerms(
                expiresIn = lasts,
                uses = uses,
                label = label,
                guest = if (guest == GUEST_DAYS) LinkTerms.guestDays(days) else guest,
                listener = listener,
            )
            Connection.createChannelLink(channel, terms.toJson())
            asked = true
        },
    ) {
        ChoiceSetting(stringResource(R.string.link_lasts), LinkTerms.LASTS.map { Choice(it, lastsWords(it)) }, lasts, { lasts = it })
        ChoiceSetting(stringResource(R.string.link_lets_in), LinkTerms.USES.map { Choice(it, usesWords(it)) }, uses, { uses = it })
        ChoiceSetting(
            stringResource(R.string.link_whoever_joins),
            (LinkTerms.GUEST + GUEST_DAYS).map { Choice(it, guestWords(it)) },
            guest,
            { guest = it },
        )
        if (guest == GUEST_DAYS) {
            KitNumberField(days, 1..LinkTerms.MOST_GUEST_DAYS, { days = it }, stringResource(R.string.link_guest_days_field))
        }
        SwitchRow(
            label = stringResource(R.string.link_listen_only),
            checked = listener,
            onCheckedChange = { listener = it },
            description = stringResource(R.string.link_listen_only_about),
        )
        KitField(
            value = label,
            onValueChange = { label = it },
            label = stringResource(R.string.link_label),
            hint = stringResource(R.string.link_label_about),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * A channel's open invite links, as the engine words them, each with Revoke; Revoke all for its
 * admins and owners. Both ask first.
 */
@Composable
internal fun ChannelLinksDialog(state: ConnectionState, channel: String, name: String, level: Role?, onDismiss: () -> Unit) {
    LaunchedEffect(channel) { Connection.channelLinks(channel) }
    val links = state.channelLinks[channel]
    InfoDialog(title = stringResource(R.string.links_title, name), onDismiss = onDismiss) {
        if (links == null) {
            Text(stringResource(R.string.loading))
            return@InfoDialog
        }
        // The first line is a heading, then one line for each link, in order.
        links.lines.firstOrNull()?.let { Heading(it) }
        links.links.forEachIndexed { i, link ->
            Text(links.lines.getOrNull(i + 1) ?: link.id.toString())
            AskFirstButton(
                label = stringResource(R.string.links_revoke),
                description = stringResource(R.string.links_revoke_named, link.id),
                question = stringResource(R.string.links_revoke_ask, link.id, name),
                icon = Icons.Filled.LinkOff,
                onConfirm = { Connection.revokeChannelLink(channel, link.id); Connection.channelLinks(channel) },
            )
        }
        if (links.links.isNotEmpty() && level != null && level.reaches(Role.ADMIN)) {
            AskFirstButton(
                label = stringResource(R.string.links_revoke_all),
                question = stringResource(R.string.links_revoke_all_ask, name),
                icon = Icons.Filled.LinkOff,
                onConfirm = { Connection.revokeChannelLinks(channel); Connection.channelLinks(channel) },
            )
        }
    }
}

/**
 * A server's public list: this account's own, or another's by its domain. Each entry has Join,
 * or Ask to join for an invite-only channel that takes requests; Ask confirms first.
 */
@Composable
internal fun PublicChannelsDialog(state: ConnectionState, onDismiss: () -> Unit) {
    var domain by rememberSaveable { mutableStateOf<String?>(null) }
    var typing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(domain) { Connection.publicChannels(domain) }
    val list = state.publicList?.takeIf { it.domain == domain }
    if (typing) {
        OneFieldDialog(
            title = stringResource(R.string.public_list_other),
            label = stringResource(R.string.public_list_domain),
            confirm = stringResource(R.string.public_list_show),
            onDismiss = { typing = false },
            kind = fail.terrible.dev.hermod.ui.kit.FieldKind.PLAIN,
        ) { domain = it.trim().ifEmpty { null } }
    }
    InfoDialog(
        title = domain?.let { stringResource(R.string.public_list_title_on, it) } ?: stringResource(R.string.public_list_title),
        onDismiss = onDismiss,
    ) {
        Heading(domain?.let { stringResource(R.string.public_list_heading_on, it) } ?: stringResource(R.string.public_list_heading))
        if (list == null) {
            Text(stringResource(R.string.loading))
        } else {
            if (list.channels.isEmpty()) list.lines.forEach { Text(it) }
            list.channels.forEachIndexed { i, c ->
                Text(list.lines.getOrNull(i) ?: c.name)
                val entry = Listed(c.name, c.inviteOnly, c.requests)
                val ask = JoinRules.choose(true, entry, domain)
                val join = JoinRules.choose(false, entry, domain)
                when {
                    join is ListChoice.Join -> KitButton(
                        icon = Icons.AutoMirrored.Filled.Login, label = stringResource(R.string.invitation_join),
                        description = stringResource(R.string.invitation_join_named, c.name),
                        onClick = { Connection.addChannel(join.address); onDismiss() },
                    )
                    ask is ListChoice.Ask -> AskFirstButton(
                        label = stringResource(R.string.public_list_ask),
                        description = stringResource(R.string.public_list_ask_named, c.name),
                        question = stringResource(R.string.public_list_ask_question, c.name),
                        icon = Icons.Filled.PersonAdd,
                        destructive = false,
                        onConfirm = { Connection.askToJoin(ask.address) },
                    )
                    else -> Text(stringResource(R.string.public_list_no_requests, c.name))
                }
            }
            // Over 500: the last line says the list goes on.
            if (list.lines.size > list.channels.size && list.channels.isNotEmpty()) Text(list.lines.last())
        }
        KitButton(icon = Icons.Filled.Dns, label = stringResource(R.string.public_list_other), onClick = { typing = true })
    }
}

/** Who waits to join a channel, with Let in and Decline, for its admins and owners. */
@Composable
internal fun JoinRequestsDialog(state: ConnectionState, channel: String, name: String, onDismiss: () -> Unit) {
    LaunchedEffect(channel) { Connection.joinRequests(channel) }
    val requests = state.joinRequests[channel]
    InfoDialog(title = stringResource(R.string.join_requests_title, name), onDismiss = onDismiss) {
        if (requests == null) {
            Text(stringResource(R.string.loading))
            return@InfoDialog
        }
        if (requests.waiting.isEmpty()) requests.lines.forEach { Text(it) }
        requests.waiting.forEachIndexed { i, r ->
            val who = r.name ?: r.address
            Text(requests.lines.getOrNull(i) ?: r.address)
            KitButton(
                icon = Icons.Filled.Check, label = stringResource(R.string.join_requests_let_in),
                description = stringResource(R.string.join_requests_let_in_named, who),
                onClick = { Connection.answerJoinRequest(channel, r.address, letIn = true) },
            )
            AskFirstButton(
                label = stringResource(R.string.invitation_decline),
                description = stringResource(R.string.join_requests_decline_named, who),
                question = stringResource(R.string.join_requests_decline_ask, who, name),
                icon = Icons.Filled.Close,
                onConfirm = { Connection.answerJoinRequest(channel, r.address, letIn = false) },
            )
        }
    }
}

/**
 * Share a contact link: how long it lasts, how many people it lets send a request, and a label;
 * then the link, shown once, to share.
 */
@Composable
internal fun ContactLinkDialog(state: ConnectionState, onDismiss: () -> Unit) {
    var asked by remember { mutableStateOf(false) }
    val close = { Connection.forgetContactLink(); onDismiss() }
    if (asked) {
        val link = state.contactLink
        if (link == null) {
            InfoDialog(title = stringResource(R.string.contact_link_title), onDismiss = close) { Text(stringResource(R.string.loading)) }
        } else {
            LinkDialog(
                title = stringResource(R.string.contact_link_title),
                about = link.about,
                link = link.link,
                secret = true,
                shareable = true,
                onDismiss = close,
            )
        }
        return
    }
    var lasts by rememberSaveable { mutableStateOf<Int?>(LinkTerms.CONTACT.expiresIn) }
    var uses by rememberSaveable { mutableStateOf<Int?>(LinkTerms.CONTACT.uses) }
    var label by rememberSaveable { mutableStateOf("") }
    val labelTooLong = stringResource(R.string.link_label_too_long)
    KitDialog(
        title = stringResource(R.string.contact_link_title),
        onDismiss = onDismiss,
        confirm = DialogAction(stringResource(R.string.link_make), blockedBy = labelTooLong.takeIf { !LinkTerms(label = label).labelOk }) {
            Connection.createContactLink(LinkTerms(expiresIn = lasts, uses = uses, label = label).toJson())
            asked = true
        },
    ) {
        Text(stringResource(R.string.contact_link_about))
        ChoiceSetting(stringResource(R.string.link_lasts), LinkTerms.LASTS.map { Choice(it, lastsWords(it)) }, lasts, { lasts = it })
        ChoiceSetting(stringResource(R.string.contact_link_lets), LinkTerms.USES.map { Choice(it, usesWords(it)) }, uses, { uses = it })
        KitField(
            value = label,
            onValueChange = { label = it },
            label = stringResource(R.string.link_label),
            hint = stringResource(R.string.link_label_about),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The account's open contact links, each with Revoke, and Revoke all; both ask first. */
@Composable
internal fun ContactLinksDialog(state: ConnectionState, onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { Connection.contactLinks() }
    val links = state.contactLinks
    InfoDialog(title = stringResource(R.string.contact_links_title), onDismiss = onDismiss) {
        if (links == null) {
            Text(stringResource(R.string.loading))
            return@InfoDialog
        }
        links.lines.firstOrNull()?.let { Heading(it) }
        links.links.forEachIndexed { i, link ->
            Text(links.lines.getOrNull(i + 1) ?: link.id.toString())
            AskFirstButton(
                label = stringResource(R.string.links_revoke),
                description = stringResource(R.string.links_revoke_named, link.id),
                question = stringResource(R.string.contact_links_revoke_ask, link.id),
                icon = Icons.Filled.LinkOff,
                onConfirm = { Connection.revokeContactLink(link.id); Connection.contactLinks() },
            )
        }
        if (links.links.isNotEmpty()) {
            AskFirstButton(
                label = stringResource(R.string.links_revoke_all),
                question = stringResource(R.string.contact_links_revoke_all_ask),
                icon = Icons.Filled.LinkOff,
                onConfirm = { Connection.revokeContactLinks(); Connection.contactLinks() },
            )
        }
    }
}
