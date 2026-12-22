// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import fail.terrible.dev.hermod.engine.Names
import fail.terrible.dev.hermod.engine.reaches
import fail.terrible.dev.hermod.ui.kit.LocalFeedback
import androidx.compose.material.icons.filled.Flag
import androidx.compose.runtime.remember
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonElement
import fail.terrible.dev.hermod.engine.Staff
import fail.terrible.dev.hermod.engine.Role
import fail.terrible.dev.hermod.engine.Channel
import fail.terrible.dev.hermod.engine.contact
import fail.terrible.dev.hermod.engine.find
import fail.terrible.dev.hermod.ui.kit.AskFirstButton
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.automirrored.filled.Logout
import fail.terrible.dev.hermod.ui.kit.IconMenuItem
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.PublicOff
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.HeadsetOff
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import fail.terrible.dev.hermod.engine.Hearer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.engine.Connection
import fail.terrible.dev.hermod.engine.ConnectionState
import fail.terrible.dev.hermod.engine.Target
import fail.terrible.dev.hermod.ui.kit.Choice
import fail.terrible.dev.hermod.ui.kit.ChoiceSetting
import fail.terrible.dev.hermod.ui.kit.ConfirmDialog
import fail.terrible.dev.hermod.ui.kit.ChoiceDialog
import androidx.compose.runtime.collectAsState
import fail.terrible.dev.hermod.ui.kit.FieldKind
import fail.terrible.dev.hermod.ui.kit.Heading
import fail.terrible.dev.hermod.ui.kit.InfoDialog
import fail.terrible.dev.hermod.ui.kit.DialogAction
import fail.terrible.dev.hermod.ui.kit.KitDialog
import fail.terrible.dev.hermod.ui.kit.SwitchRow
import fail.terrible.dev.hermod.ui.kit.KitButton
import fail.terrible.dev.hermod.ui.kit.KitField
import fail.terrible.dev.hermod.ui.kit.KitNumberField
import fail.terrible.dev.hermod.ui.kit.RadioGroup
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * The dialogs a conversation's menu opens, as the desktop's Conversations and Admin menus, and
 * Nickname, which Conversation settings opens.
 */
enum class ConversationAction { WHO, VERIFY, LINK, LINKS, INVITE, BLOCK, STAFF_REPORTS, NICKNAME, CHANNEL_ADMIN, REPORT, REMOVE }

/** A conversation's own: whether this account is on a channel's staff. */
private class About(val admin: Boolean)

private fun about(state: ConnectionState, target: Target): About? =
    state.find(target)?.let { About((it as? Channel)?.level != null) }

/**
 * The actions of a conversation's menu after playing: each acts at once, or opens [open]'s
 * dialog. Its settings (pins, mute, read aloud, voice, volume, history) are in Conversation
 * settings, not here.
 */
@Composable
fun ConversationMenuItems(state: ConnectionState, target: Target, close: () -> Unit, open: (ConversationAction) -> Unit) {
    val a = about(state, target) ?: return
    MenuItem(stringResource(R.string.conversation_nudge), Icons.Filled.Vibration, close) { Connection.nudge(target) }
    MenuItem(stringResource(R.string.conversation_who), Icons.Filled.Groups, close) { open(ConversationAction.WHO) }
    // Solo is for contacts; a channel is disconnected instead, staying a member.
    if (target.kind == Target.Kind.CONTACT) {
        MenuItem(stringResource(R.string.conversation_solo), Icons.Filled.Headphones, close) { Connection.solo(target) }
        MenuItem(stringResource(R.string.conversation_unsolo), Icons.Filled.HeadsetOff, close) { Connection.solo(null) }
    } else {
        val off = (state.find(target) as? Channel)?.disconnected == true
        MenuItem(stringResource(if (off) R.string.conversation_connect else R.string.conversation_disconnect), if (off) Icons.Filled.Link else Icons.Filled.LinkOff, close) {
            Connection.setConnected(target, off)
        }
    }
    when (target.kind) {
        Target.Kind.CONTACT -> {
            MenuItem(stringResource(R.string.conversation_verify), Icons.Filled.VerifiedUser, close) { open(ConversationAction.VERIFY) }
            if (state.contact(target)?.isEcho != true) {
                MenuItem(stringResource(R.string.report_menu), Icons.Filled.Flag, close) { open(ConversationAction.REPORT) }
                MenuItem(stringResource(R.string.block_menu), Icons.Filled.Block, close) { open(ConversationAction.BLOCK) }
            }
        }
        Target.Kind.CHANNEL -> {
            MenuItem(stringResource(R.string.conversation_link), Icons.Filled.Share, close) { open(ConversationAction.LINK) }
            MenuItem(stringResource(R.string.conversation_links), Icons.Filled.Link, close) { open(ConversationAction.LINKS) }
            MenuItem(stringResource(R.string.report_menu), Icons.Filled.Flag, close) { open(ConversationAction.REPORT) }
            if (a.admin) MenuItem(stringResource(R.string.staff_reports_menu), Icons.Filled.Flag, close) { open(ConversationAction.STAFF_REPORTS) }
            MenuItem(stringResource(R.string.conversation_invite), Icons.Filled.PersonAdd, close) { open(ConversationAction.INVITE) }
            if (a.admin) MenuItem(stringResource(R.string.conversation_channel_admin), Icons.Filled.AdminPanelSettings, close) { open(ConversationAction.CHANNEL_ADMIN) }
        }
    }
    MenuItem(stringResource(if (target.kind == Target.Kind.CHANNEL) R.string.conversation_leave else R.string.conversation_remove), Icons.Filled.Delete, close) { open(ConversationAction.REMOVE) }
}

@Composable
private fun MenuItem(label: String, icon: ImageVector, close: () -> Unit, act: () -> Unit) {
    IconMenuItem(label, icon) { close(); act() }
}

@Composable
fun ConversationActionDialog(action: ConversationAction, state: ConnectionState, target: Target, name: String, onDismiss: () -> Unit) {
    val address = Names.fullAddress(state.contact(target)?.address?.ifEmpty { target.name } ?: target.name, state.address)
    when (action) {
        ConversationAction.WHO -> WhoDialog(state, target, name, onDismiss)
        ConversationAction.VERIFY -> VerifyDialog(state, target.name, address, state.contact(target)?.verified ?: false, onDismiss = onDismiss)
        ConversationAction.LINK -> InviteLinkDialog(state, target.name, name, (state.find(target) as? Channel)?.private ?: false, onDismiss)
        ConversationAction.LINKS -> ChannelLinksDialog(state, target.name, name, (state.find(target) as? Channel)?.level, onDismiss)
        ConversationAction.INVITE -> InvitePersonDialog(state, target, name, onDismiss)
        ConversationAction.BLOCK -> BlockDialog(address, onDismiss)
        ConversationAction.STAFF_REPORTS -> ChannelReportsDialog(state, target.name, name, onDismiss)
        ConversationAction.NICKNAME -> {
            val channel = state.find(target) as? Channel
            OneFieldDialog(
                title = stringResource(R.string.nickname_title),
                label = stringResource(R.string.nickname_label, channel?.listed ?: target.name.removePrefix("#").substringBefore('@')),
                hint = stringResource(R.string.nickname_about),
                confirm = stringResource(R.string.nickname_save),
                initial = channel?.nickname.orEmpty(),
                allowEmpty = true,
                onDismiss = onDismiss,
            ) { Connection.setNickname(target.name, it) }
        }
        ConversationAction.CHANNEL_ADMIN -> ChannelAdminDialog(state, target.name, onDismiss)
        ConversationAction.REPORT -> {
            var selected by remember(target) { mutableStateOf<String?>(null) }
            if (selected == null && target.kind == Target.Kind.CHANNEL) {
                LaunchedEffect(target) { Connection.whoCanHear(target) }
                var who by remember { mutableStateOf("") }
                KitDialog(
                    title = stringResource(R.string.report_subject), onDismiss = onDismiss,
                    confirm = DialogAction(stringResource(R.string.report_member),
                        blockedBy = stringResource(R.string.field_needed).takeIf { who.isBlank() }) { selected = who.trim() },
                ) {
                    KitButton(label = stringResource(R.string.report_whole_channel), onClick = { selected = "" })
                    MemberPicker(state, target, full = true) { who = it }
                    KitField(value = who, onValueChange = { who = it }, label = stringResource(R.string.channel_admin_who), modifier = Modifier.fillMaxWidth())
                }
            } else {
                val member = selected?.takeIf { it.isNotBlank() }
                androidx.compose.runtime.key(member) {
                    ReportDialog(state, person = target.kind == Target.Kind.CONTACT || member != null, who = member ?: target.name, name = member ?: name, conversation = target, item = null, onDismiss = onDismiss)
                }
            }
        }
        ConversationAction.REMOVE -> if (target.kind == Target.Kind.CHANNEL) {
            LeaveChannelDialog(target, name, onDismiss)
        } else ConfirmDialog(
            title = stringResource(R.string.remove_title, name),
            body = stringResource(R.string.remove_contact_body),
            confirmLabel = stringResource(R.string.remove_button),
            onConfirm = { Connection.remove(target); onDismiss() },
            onDismiss = onDismiss,
        )
    }
}

/**
 * Offer changes only to the candidates verified by the engine. Both an immediate
 * handoff and a successor nomination need the recipient to accept. A list with
 * no eligible candidates does not mean this is the last member.
 */
@Composable
private fun LeaveChannelDialog(target: Target, name: String, onDismiss: () -> Unit) {
    val channel = target.name
    LaunchedEffect(channel) { Connection.askLeaving(channel) }
    val leaving by Connection.leaving.collectAsState()
    val info = leaving?.takeIf { it.channel == channel } ?: return
    val done = { Connection.leavingAnswered(); onDismiss() }
    var step by remember { mutableStateOf(LeaveStep.ASK) }
    val leave = { Connection.remove(target); done() }
    val delete = DialogAction(stringResource(R.string.channel_delete), destructive = true) { step = LeaveStep.DELETE }
    when (step) {
        LeaveStep.CLEAR -> ConfirmDialog(
            title = stringResource(R.string.clear_successor),
            body = stringResource(R.string.clear_successor_question, name),
            confirmLabel = stringResource(R.string.clear_successor),
            onConfirm = { Connection.clearSuccessor(channel); done() },
            onDismiss = done,
        )
        LeaveStep.DELETE -> ConfirmDialog(
            title = stringResource(R.string.channel_delete_named, name),
            body = stringResource(R.string.ask_delete_channel, name),
            confirmLabel = stringResource(R.string.channel_delete),
            onConfirm = { Connection.deleteChannel(channel); done() },
            onDismiss = done,
        )
        LeaveStep.OWNER, LeaveStep.SUCCESSOR -> ChoiceDialog(
            title = stringResource(if (step == LeaveStep.OWNER) R.string.leave_owner_title else R.string.successor_title, name),
            onDismiss = done,
            choices = info.members.map { m ->
                val said = if (m.name == m.address) m.name else stringResource(R.string.leave_owner_member, m.name, m.address)
                DialogAction(said) {
                    if (step == LeaveStep.OWNER) Connection.handOver(channel, m.address)
                    else Connection.nameSuccessor(channel, m.address)
                    done()
                }
            },
        ) { Text(stringResource(if (step == LeaveStep.OWNER) R.string.leave_owner_body else R.string.successor_body, name)) }
        LeaveStep.ASK -> when (info.kind) {
            "hand_over" -> ChoiceDialog(
                title = stringResource(R.string.leave_title, name),
                onDismiss = done,
                // With nobody this device can see in it (it is not in the channel's encryption),
                // there is nobody to hand it to: deleting it is all it offers.
                choices = if (info.members.isEmpty()) listOf(delete) else listOf(
                    DialogAction(stringResource(R.string.leave_hand_over)) { step = LeaveStep.OWNER },
                    DialogAction(stringResource(R.string.name_successor)) { step = LeaveStep.SUCCESSOR },
                    DialogAction(stringResource(R.string.clear_successor)) { step = LeaveStep.CLEAR },
                    delete,
                ),
            ) { Text(info.question) }
            "last_owner" -> ChoiceDialog(
                title = stringResource(R.string.leave_title, name),
                onDismiss = done,
                choices = listOf(
                    DialogAction(stringResource(R.string.leave_disconnect)) {
                        Connection.setConnected(target, false)
                        done()
                    },
                    delete,
                ),
            ) { Text(info.question) }
            else -> ConfirmDialog(
                title = stringResource(R.string.leave_title, name),
                body = info.question,
                confirmLabel = stringResource(if (info.kind == "last_private") R.string.leave_and_delete else R.string.leave_button),
                onConfirm = leave,
                onDismiss = done,
            )
        }
    }
}

private enum class LeaveStep { ASK, OWNER, SUCCESSOR, CLEAR, DELETE }

/**
 * Who can hear the conversation, asked for as it opens. Each person has a Verify button, contact
 * or not, which opens their safety words; the list is asked for again when that closes.
 */
@Composable
private fun WhoDialog(state: ConnectionState, target: Target, name: String, onDismiss: () -> Unit) {
    LaunchedEffect(target) { Connection.whoCanHear(target) }
    var verifying by remember { mutableStateOf<Hearer?>(null) }
    verifying?.let { h ->
        // The newest list says whether they are verified now.
        val now = state.audience?.hearers?.firstOrNull { Names.sameAddress(it.address, h.address) } ?: h
        VerifyDialog(state, h.address, h.address, now.verified, onChanged = { Connection.whoCanHear(target) }) {
            verifying = null
            Connection.whoCanHear(target)
        }
    }
    InfoDialog(title = stringResource(R.string.who_title, name), onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val a = state.audience?.takeIf { it.conversation == target }
            if (a == null) {
                Text(stringResource(R.string.loading))
            } else {
                Text(stringResource(R.string.who_online, a.online))
                if (a.disconnected.isNotEmpty()) Text(stringResource(R.string.who_disconnected, a.disconnected.joinToString(", ")))
                if (a.elsewhere.isNotEmpty()) Text(stringResource(R.string.who_elsewhere, a.elsewhere.joinToString(", ")))
                for (h in a.hearers) {
                    val parts = buildList {
                        add(h.displayName?.let { "$it, ${h.address}" } ?: h.address)
                        add(stringResource(if (h.online) R.string.who_is_online else R.string.who_is_offline))
                        if (h.verified) add(stringResource(R.string.who_verified))
                        if (h.bot) add(stringResource(R.string.who_bot))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(parts.joinToString(", "), modifier = Modifier.weight(1f))
                        KitButton(icon = Icons.Filled.VerifiedUser, label = stringResource(R.string.who_verify, h.address), onClick = { verifying = h })
                    }
                }
                if (a.strangers.isNotEmpty()) Text(stringResource(R.string.who_strangers, a.strangers.joinToString(", ")))
            }
        }
    }
}

/**
 * Safety words to compare by voice or in person, and marking them verified: a contact's, by
 * [who] its name, or a channel member's, by [who] their address. [onChanged] follows each change.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VerifyDialog(state: ConnectionState, who: String, name: String, verified: Boolean, onChanged: () -> Unit = {}, onDismiss: () -> Unit) {
    LaunchedEffect(who) { Connection.safetyWords(who) }
    InfoDialog(title = stringResource(R.string.verify_title, name), onDismiss = { Connection.forgetSafetyWords(); onDismiss() }) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.verify_about))
            val words = state.safetyWords?.takeIf { it.contact == who || Names.sameAddress(it.contact, who) }
            if (words == null) Text(stringResource(R.string.loading))
            words?.rows?.forEach { row ->
                Heading(stringResource(if (row.own) R.string.verify_yours else R.string.verify_theirs, row.address))
                Text(row.words.joinToString(" "))
            }
            Text(stringResource(if (verified) R.string.verify_is_verified else R.string.verify_not_verified))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!verified) KitButton(icon = Icons.Filled.VerifiedUser, label = stringResource(R.string.verify_match), onClick = { Connection.setVerified(who, true); onChanged() })
                else KitButton(icon = Icons.Filled.GppBad, label = stringResource(R.string.verify_unmark), onClick = { Connection.setVerified(who, false); onChanged() })
                KitButton(icon = Icons.Filled.Key, label = stringResource(R.string.verify_accept_keys), onClick = { Connection.acceptKeys(who); onChanged() })
            }
        }
    }
}

/**
 * A channel's settings, as the desktop's Channel settings dialog: its staff and rules, then only
 * what this account's level reaches, as the engine says. Moderators kick; admins also ban and
 * unban, set the rules and choose moderators. Owners choose admins and can delete the
 * channel. Nobody acts on someone above their own level.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChannelAdminDialog(state: ConnectionState, channel: String, onDismiss: () -> Unit) {
    val about = state.find(Target(Target.Kind.CHANNEL, channel)) as? Channel
    val level = about?.level
    var listing by remember { mutableStateOf(false) }
    var server by rememberSaveable { mutableStateOf("") }
    val staff = state.channelStaff[channel]
    val audience = Target(Target.Kind.CHANNEL, channel)
    LaunchedEffect(channel) {
        Connection.channelStaff(channel)
        Connection.whoCanHear(audience)
    }
    var who by rememberSaveable { mutableStateOf("") }
    var limit by rememberSaveable { mutableIntStateOf(0) }
    var welcome by rememberSaveable { mutableStateOf("") }
    var changing by remember { mutableStateOf<Pair<String, Role?>?>(null) }
    fun may(what: JsonElement) = Staff.mayModerate(level, what)
    fun moderate(name: String, value: String) = Connection.moderate(channel, buildJsonObject { put(name, value) })
    val sample = JsonPrimitive("x")
    InfoDialog(title = stringResource(R.string.channel_admin_title, channel), onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (staff == null) Text(stringResource(R.string.loading)) else {
                if (staff.summary.isNotBlank()) Text(staff.summary)
                Heading(stringResource(R.string.channel_staff))
                for (m in staff.staff) Text(stringResource(R.string.channel_staff_line, m.name, roleWord(m.level)))
            }
            val typed = who.trim()
            val address = Names.fullAddress(typed, state.address)
            val person = staff?.staff?.firstOrNull { Names.sameAddress(it.address, address) }
            val theirs = person?.level
            // Nobody acts on someone above their own level; equals may.
            val notAbove = theirs == null || reaches(level, theirs)
            if (may(buildJsonObject { put("Kick", sample) })) {
                Heading(stringResource(R.string.channel_admin_people))
                MemberPicker(state, audience) { who = it }
            KitField(value = who, onValueChange = { who = it }, label = stringResource(R.string.channel_admin_who), kind = FieldKind.EMAIL, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val enabled = typed.isNotEmpty() && notAbove
                    AskFirstButton(icon = Icons.AutoMirrored.Filled.Logout, label = stringResource(R.string.channel_admin_kick), enabled = enabled,
                        question = stringResource(R.string.ask_kick, typed, channel), onConfirm = { moderate("Kick", typed) })
                    // Only for invite-only channels: a public one is joined by its name, so a new key keeps nobody out.
                    if (about?.private == true && may(buildJsonObject { put("KickRekey", sample) })) {
                        AskFirstButton(icon = Icons.Filled.Key, label = stringResource(R.string.channel_admin_kick_rekey), enabled = enabled,
                            question = stringResource(R.string.ask_kick_rekey, address, channel), onConfirm = { moderate("KickRekey", typed) })
                    }
                    if (may(buildJsonObject { put("Ban", sample) })) {
                        AskFirstButton(icon = Icons.Filled.Block, label = stringResource(R.string.channel_admin_ban), enabled = enabled,
                            question = stringResource(R.string.ask_ban, typed, channel), onConfirm = { moderate("Ban", typed) })
                        KitButton(icon = Icons.Filled.CheckCircle, label = stringResource(R.string.channel_admin_unban), enabled = typed.isNotEmpty(),
                            onClick = { moderate("Unban", typed) })
                    }
                    if (may(buildJsonObject { put("Listener", buildJsonArray { add("x"); add(true) }) })) {
                        // A listener hears and reads, and can't talk, write or react.
                        KitButton(icon = Icons.Filled.Hearing, label = stringResource(R.string.channel_admin_listener), enabled = enabled,
                            onClick = { Connection.moderate(channel, buildJsonObject { put("Listener", buildJsonArray { add(typed); add(true) }) }) })
                        KitButton(icon = Icons.Filled.RecordVoiceOver, label = stringResource(R.string.channel_admin_full_member), enabled = enabled,
                            onClick = { Connection.moderate(channel, buildJsonObject { put("Listener", buildJsonArray { add(typed); add(false) }) }) })
                        // A guest's pass no longer ends.
                        KitButton(icon = Icons.Filled.HowToReg, label = stringResource(R.string.channel_admin_keep_guest), enabled = enabled,
                            onClick = { moderate("KeepGuest", typed) })
                    }
                }
                val choosesStaff = may(buildJsonObject { put("Staff", buildJsonArray { add("x"); add(JsonNull) }) })
                val highest = staffCeiling(level, theirs, about?.private != false, about?.on, person?.address ?: address)
                if (choosesStaff && typed.isNotEmpty() && highest != null) {
                    RolePicker(stringResource(R.string.channel_role_of, typed), theirs, highest = highest) {
                        changing = typed to it
                    }
                }
            }
            if (may(buildJsonObject { put("TalkLimit", 0) })) {
                Heading(stringResource(R.string.channel_admin_rules))
                TalkLimitField(limit) { limit = it }
                KitButton(icon = Icons.Filled.Timer, label = stringResource(R.string.channel_admin_set_limit), onClick = {
                    Connection.moderate(channel, buildJsonObject { put("TalkLimit", limit) })
                })
                WelcomeField(welcome) { welcome = it }
                KitButton(icon = Icons.Filled.Save, label = stringResource(R.string.channel_admin_set_welcome), onClick = { moderate("Welcome", welcome.trim()) })
            }
            if (about != null && may(buildJsonObject { put("Reports", true) })) {
                SwitchRow(
                    label = stringResource(R.string.channel_admin_take_reports),
                    checked = !about.noReports,
                    onCheckedChange = { Connection.moderate(channel, buildJsonObject { put("Reports", it) }) },
                    description = stringResource(R.string.channel_admin_take_reports_about),
                )
            }
            if (about != null && may(buildJsonObject { put("NewcomerHistory", "day") })) {
                // What the rules say, or what the channel's kind gives before they say anything.
                val now = about.newcomerHistory ?: if (about.private) "none" else "day"
                ChoiceSetting(
                    label = stringResource(R.string.channel_admin_newcomers),
                    choices = listOf(
                        Choice("none", stringResource(R.string.channel_admin_newcomers_none)),
                        Choice("hour", stringResource(R.string.channel_admin_newcomers_hour)),
                        Choice("day", stringResource(R.string.channel_admin_newcomers_day)),
                        Choice("week", stringResource(R.string.channel_admin_newcomers_week)),
                        Choice("all", stringResource(R.string.channel_admin_newcomers_all)),
                    ),
                    selected = now,
                    onSelect = { if (it != now) Connection.moderate(channel, buildJsonObject { put("NewcomerHistory", it) }) },
                )
                Text(stringResource(R.string.channel_admin_newcomers_about))
                SwitchRow(
                    label = stringResource(R.string.channel_admin_guest_history),
                    checked = about.guestHistory,
                    onCheckedChange = { Connection.moderate(channel, buildJsonObject { put("GuestHistory", it) }) },
                    description = stringResource(R.string.channel_admin_guest_history_about),
                )
            }
            if (about?.private == true && may(buildJsonObject { put("MemberInvites", true) })) {
                // The engine doesn't say which it is now: both are offered.
                Text(stringResource(R.string.channel_admin_member_invites_about))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KitButton(icon = Icons.Filled.GroupAdd, label = stringResource(R.string.channel_admin_member_invites_on),
                        onClick = { Connection.moderate(channel, buildJsonObject { put("MemberInvites", true) }) })
                    KitButton(icon = Icons.Filled.AdminPanelSettings, label = stringResource(R.string.channel_admin_member_invites_off),
                        onClick = { Connection.moderate(channel, buildJsonObject { put("MemberInvites", false) }) })
                }
            }
            if (about?.private == true && may(buildJsonObject { put("List", buildJsonObject { put("description", JsonNull) }) })) {
                Heading(stringResource(R.string.channel_admin_public_list))
                Text(about.listed?.let { stringResource(R.string.channel_admin_listed, it.ifEmpty { stringResource(R.string.channel_admin_no_description) }) }
                    ?: stringResource(R.string.channel_admin_not_listed))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KitButton(icon = Icons.Filled.Public, label = stringResource(if (about.listed == null) R.string.channel_admin_list else R.string.channel_admin_describe),
                        onClick = { listing = true })
                    if (about.listed != null) {
                        AskFirstButton(icon = Icons.Filled.PublicOff, label = stringResource(R.string.channel_admin_unlist),
                            question = stringResource(R.string.ask_unlist, channel),
                            onConfirm = { Connection.moderate(channel, JsonPrimitive("Unlist")) })
                    }
                }
                if (about.listed != null && may(buildJsonObject { put("JoinRequests", true) })) {
                    SwitchRow(
                        label = stringResource(R.string.channel_admin_join_requests),
                        checked = !about.noJoinRequests,
                        onCheckedChange = { Connection.moderate(channel, buildJsonObject { put("JoinRequests", it) }) },
                        description = stringResource(R.string.channel_admin_join_requests_about),
                    )
                }
            }
            if (about != null && may(buildJsonObject { put("AllowServer", "x") })) {
                Heading(stringResource(R.string.channel_admin_servers))
                Text(stringResource(R.string.channel_admin_servers_about))
                KitField(value = server, onValueChange = { server = it }, label = stringResource(R.string.channel_admin_server), kind = FieldKind.PLAIN, modifier = Modifier.fillMaxWidth())
                val domain = server.trim()
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KitButton(icon = Icons.Filled.AddCircle, label = stringResource(R.string.channel_admin_allow_server), enabled = domain.isNotEmpty(),
                        onClick = { moderate("AllowServer", domain) })
                    AskFirstButton(icon = Icons.Filled.RemoveCircle, label = stringResource(R.string.channel_admin_remove_server), enabled = domain.isNotEmpty(),
                        question = stringResource(R.string.ask_remove_server, domain, channel),
                        onConfirm = { moderate("RemoveServer", domain) })
                    AskFirstButton(icon = Icons.Filled.Dns, label = stringResource(R.string.channel_admin_any_server),
                        question = stringResource(R.string.ask_any_server, channel),
                        onConfirm = { Connection.moderate(channel, JsonPrimitive("AnyServer")) })
                }
            }
            if (about?.local == true && about.on != null && may(JsonPrimitive("OpenToServers"))) {
                AskFirstButton(icon = Icons.Filled.Public, label = stringResource(R.string.channel_admin_open),
                    description = stringResource(R.string.channel_admin_open_about),
                    question = stringResource(R.string.ask_open, about.name, "#${about.name}@${about.on}"),
                    onConfirm = { Connection.moderate(channel, JsonPrimitive("OpenToServers")) })
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (may(JsonPrimitive("Show"))) {
                    KitButton(icon = Icons.Filled.Gavel, label = stringResource(R.string.channel_admin_show), onClick = { Connection.moderate(channel, JsonPrimitive("Show")) })
                }
                if (may(JsonPrimitive("Close"))) {
                    AskFirstButton(icon = Icons.Filled.Delete, label = stringResource(R.string.channel_delete),
                        question = stringResource(R.string.ask_delete_channel, channel),
                        onConfirm = { Connection.deleteChannel(channel); onDismiss() })
                }
            }
        }
    }
    if (listing) {
        OneFieldDialog(
            title = stringResource(R.string.channel_admin_list),
            label = stringResource(R.string.channel_admin_description),
            hint = stringResource(R.string.channel_admin_description_about),
            confirm = stringResource(R.string.channel_admin_list_button),
            initial = about?.listed.orEmpty(),
            allowEmpty = true,
            onDismiss = { listing = false },
        ) { d -> Connection.moderate(channel, buildJsonObject { put("List", buildJsonObject { put("description", d.ifEmpty { null }?.let(::JsonPrimitive) ?: JsonNull) }) }) }
    }
    changing?.let { (name, role) ->
        ConfirmDialog(
            title = stringResource(R.string.channel_role_of, name),
            body = if (role == null) stringResource(R.string.ask_no_channel_role, name, channel)
            else stringResource(R.string.ask_channel_role, name, roleWord(role), channel),
            confirmLabel = stringResource(R.string.admin_role_change),
            onConfirm = { changing = null; Connection.setChannelStaff(channel, name, role) },
            onDismiss = { changing = null },
        )
    }
}


/**
 * Whether someone at [mine] on a channel's staff may change the level of someone at [theirs]
 * (null for not on the staff), as the desktop's `may_change`: owners anyone, admins moderators.
 */
internal fun staffCeiling(mine: Role?, theirs: Role?, privateChannel: Boolean, home: String?, who: String): Role? {
    if (!mayChangeLevel(mine, theirs)) return null
    if (mine != Role.OWNER) return Role.MODERATOR
    // A private handover goes through the signed offer, never a staff edit.
    if (privateChannel && theirs == Role.OWNER) return null
    val host = who.substringAfterLast('@', home.orEmpty())
    return if (!privateChannel && !home.isNullOrBlank() && home.equals(host, ignoreCase = true)) Role.OWNER else Role.ADMIN
}

internal fun mayChangeLevel(mine: Role?, theirs: Role?): Boolean = when (mine) {
    Role.OWNER -> true
    Role.ADMIN -> theirs == null || theirs == Role.MODERATOR
    else -> false
}

/**
 * Block a contact, or everyone on their server: their contact requests and channel invites stop
 * reaching you, and what a blocked server's people say or write in channels isn't played, shown
 * or kept. They aren't told.
 */
@Composable
internal fun BlockDialog(address: String, onDismiss: () -> Unit) {
    val domain = address.substringAfter('@', "")
    var server by remember { mutableStateOf(false) }
    KitDialog(
        title = stringResource(R.string.block_title, address),
        onDismiss = onDismiss,
        confirm = DialogAction(stringResource(R.string.privacy_block), destructive = true) {
            if (server) Connection.block(null, domain) else Connection.block(address, null)
            onDismiss()
        },
    ) {
        Text(stringResource(R.string.block_about, address))
        if (domain.isNotEmpty()) {
            RadioGroup(
                listOf(
                    Choice(false, stringResource(R.string.block_person, address)),
                    Choice(true, stringResource(R.string.privacy_everyone_on, domain), stringResource(R.string.block_server_about)),
                ),
                server,
                { server = it },
            )
        }
    }
}

/** The reports members sent to a channel's staff, kept on this device: read one, or delete one. */
@Composable
private fun ChannelReportsDialog(state: ConnectionState, channel: String, name: String, onDismiss: () -> Unit) {
    LaunchedEffect(channel) { Connection.channelReports(channel, JsonPrimitive("list")) }
    var reading by remember { mutableStateOf<fail.terrible.dev.hermod.engine.ChannelReport?>(null) }
    InfoDialog(title = stringResource(R.string.staff_reports_title, name), onDismiss = onDismiss) {
        val reports = state.channelReports[channel]
        when {
            reports == null -> Text(stringResource(R.string.loading))
            reports.isEmpty() -> Text(stringResource(R.string.staff_reports_none))
        }
        for (r in reports.orEmpty()) {
            Text(r.line)
            KitButton(icon = Icons.Filled.Description, label = stringResource(R.string.staff_reports_read),
                description = stringResource(R.string.staff_reports_read_named, r.line), onClick = { reading = r })
            AskFirstButton(icon = Icons.Filled.Delete, label = stringResource(R.string.delete),
                description = stringResource(R.string.staff_reports_delete_named, r.line),
                question = stringResource(R.string.staff_reports_delete_ask, r.line),
                onConfirm = { Connection.channelReports(channel, buildJsonObject { put("delete", r.number) }) })
        }
    }
    reading?.let { r ->
        InfoDialog(title = r.line, onDismiss = { reading = null }) { Text(r.text) }
    }
}

internal fun peopleToOffer(names: List<String>, me: String): List<String> =
    names.map { Names.fullAddress(it, me) }.filter { it.isNotBlank() && !it.equals(me, true) && !it.substringBefore('@').equals("echo", true) }
        .distinctBy { it.lowercase() }.sortedBy { it.lowercase() }

@Composable
private fun PersonPicker(names: List<String>, me: String, full: Boolean = false, pick: (String) -> Unit) {
    val choices = peopleToOffer(names, me)
    if (choices.isEmpty()) return
    fail.terrible.dev.hermod.ui.kit.MenuButton(label = stringResource(R.string.pick_person)) { close ->
        for (person in choices) {
            val label = if (full) person else Names.label(person, me)
            IconMenuItem(label, Icons.Filled.PersonAdd) { close(); pick(label) }
        }
    }
}

@Composable
private fun MemberPicker(state: ConnectionState, target: Target, full: Boolean = false, pick: (String) -> Unit) {
    val audience = state.audience?.takeIf { it.conversation == target } ?: return
    PersonPicker(audience.hearers.map { it.address } + audience.disconnected + audience.elsewhere, state.address, full, pick)
}

@Composable
private fun InvitePersonDialog(state: ConnectionState, target: Target, name: String, onDismiss: () -> Unit) {
    var who by remember(target) { mutableStateOf("") }
    val needed = stringResource(R.string.field_needed)
    KitDialog(
        title = stringResource(R.string.invite_title, name), onDismiss = onDismiss,
        confirm = DialogAction(stringResource(R.string.invite_button), blockedBy = needed.takeIf { who.isBlank() }) {
            Connection.inviteToChannel(target.name, who.trim())
            onDismiss()
        },
    ) {
        PersonPicker(state.contacts.map { it.address.ifEmpty { it.name } }, state.address) { who = it }
        KitField(value = who, onValueChange = { who = it }, label = stringResource(R.string.add_contact_address),
            hint = stringResource(R.string.invite_about), kind = FieldKind.EMAIL, modifier = Modifier.fillMaxWidth())
    }
}
