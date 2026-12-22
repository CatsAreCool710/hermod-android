// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import fail.terrible.dev.hermod.engine.Names
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.engine.Connection
import fail.terrible.dev.hermod.engine.ConnectionState
import fail.terrible.dev.hermod.engine.HistoryItem
import fail.terrible.dev.hermod.engine.Target
import fail.terrible.dev.hermod.ui.kit.AskFirstButton
import fail.terrible.dev.hermod.ui.kit.Choice
import fail.terrible.dev.hermod.ui.kit.ChoiceSetting
import fail.terrible.dev.hermod.ui.kit.DialogAction
import fail.terrible.dev.hermod.ui.kit.Heading
import fail.terrible.dev.hermod.ui.kit.InfoDialog
import fail.terrible.dev.hermod.ui.kit.KitButton
import fail.terrible.dev.hermod.ui.kit.KitDialog
import fail.terrible.dev.hermod.ui.kit.KitField
import fail.terrible.dev.hermod.ui.kit.LocalFeedback
import fail.terrible.dev.hermod.ui.kit.SwitchRow
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The most items a report lists to tick, newest last. */
private const val LISTED = 20

@Composable
internal fun categoryWord(c: ReportCategory) = stringResource(
    when (c) {
        ReportCategory.SPAM -> R.string.report_category_spam
        ReportCategory.HARASSMENT -> R.string.report_category_harassment
        ReportCategory.HATE -> R.string.report_category_hate
        ReportCategory.SEXUAL -> R.string.report_category_sexual
        ReportCategory.IMPERSONATION -> R.string.report_category_impersonation
        ReportCategory.ILLEGAL -> R.string.report_category_illegal
        ReportCategory.OTHER -> R.string.report_category_other
    },
)

/**
 * Report a person ([person]) or a channel to this server's staff, as the desktop's Report dialog:
 * what happened, the items to send (the one reported ticked), a note, and where else it may go.
 * Review shows it exactly as it goes; nothing is sent until Send there.
 */
@Composable
internal fun ReportDialog(
    state: ConnectionState,
    person: Boolean,
    who: String,
    name: String,
    conversation: Target?,
    item: Long?,
    onDismiss: () -> Unit,
) {
    val own = state.address.substringAfter('@', "")
    val subject = if (person) Names.fullAddress(who, state.address) else who
    val subjectLabel = if (person) subject else name
    val contact = person && state.contacts.any { Names.sameAddress(it.address, subject) }
    // The latest items from that person, or from anyone in a channel; the app's notes and your own left out.
    val listed: List<HistoryItem> = remember(state.history, subject) {
        state.history.filter {
            !it.own && it.from.isNotEmpty() &&
                (!person || Names.sameAddress(Names.fullAddress(it.from, state.address), subject))
        }.takeLast(LISTED)
    }
    var form by remember {
        mutableStateOf(
            ReportForm(
                person = person,
                who = subject,
                conversation = conversation,
                category = ReportForm.firstCategory(person, contact),
                picks = setOfNotNull(item),
                other = if (person) ReportForm.otherServer(subject, own) else null,
            ),
        )
    }
    var reviewing by remember { mutableStateOf(false) }
    if (reviewing) {
        ReportReviewDialog(state, onBack = { reviewing = false }, onSent = onDismiss)
        return
    }
    val tooLong = stringResource(R.string.report_note_too_long)
    KitDialog(
        title = stringResource(R.string.report_title_to, subjectLabel, own),
        onDismiss = onDismiss,
        confirm = DialogAction(stringResource(R.string.report_review), blockedBy = tooLong.takeIf { form.tooLong }) {
            Connection.reviewReport(form.request())
            reviewing = true
        },
    ) {
        Text(
            buildString {
                append(if (person) stringResource(R.string.report_intro_person, subjectLabel) else stringResource(R.string.report_intro_channel))
                if (person && conversation?.kind == Target.Kind.CONTACT) append(' ').append(stringResource(R.string.report_intro_contact, subjectLabel))
                append(' ').append(stringResource(R.string.report_intro_copy))
            },
        )
        ChoiceSetting(
            stringResource(R.string.report_what_happened),
            ReportCategory.entries.map { Choice(it, categoryWord(it)) },
            form.category,
            { form = form.copy(category = it) },
        )
        Text(stringResource(R.string.report_privacy))
        Heading(stringResource(R.string.report_what_is_sent))
        if (!person) {
            SwitchRow(
                label = stringResource(R.string.report_include_welcome),
                checked = form.welcome,
                onCheckedChange = { form = form.copy(welcome = it) },
            )
        }
        if (listed.isEmpty()) Text(stringResource(R.string.report_nothing_listed))
        for (i in listed) {
            val voice = i.kind is HistoryItem.Kind.Voice
            val line = if (voice && !(i.kind as HistoryItem.Kind.Voice).downloaded) stringResource(R.string.report_not_downloaded, i.lineNow()) else i.lineNow()
            SwitchRow(
                label = line,
                checked = i.id in form.picks,
                onCheckedChange = { on -> form = form.copy(picks = if (on) form.picks + i.id else form.picks - i.id) },
                compact = true,
            )
            if (voice && conversation != null) {
                KitButton(
                    icon = Icons.Filled.PlayArrow, label = stringResource(R.string.report_play),
                    description = stringResource(R.string.report_play_named, i.lineNow()),
                    onClick = { Connection.playItem(conversation, i.id) },
                )
            }
        }
        if (listed.any { it.kind is HistoryItem.Kind.Voice }) {
            KitButton(icon = Icons.Filled.Stop, label = stringResource(R.string.report_stop), onClick = { Connection.stopPlaying() })
            SwitchRow(
                label = stringResource(R.string.report_recordings),
                checked = form.recordings,
                onCheckedChange = { form = form.copy(recordings = it) },
                description = stringResource(R.string.report_recordings_about),
            )
        }
        KitField(
            value = form.note,
            onValueChange = { form = form.copy(note = it) },
            label = stringResource(R.string.report_note),
            singleLine = false,
            modifier = Modifier.fillMaxWidth(),
        )
        form.other?.let { other ->
            SwitchRow(
                label = stringResource(R.string.report_pass_on, own, other),
                checked = form.pass,
                onCheckedChange = { form = form.copy(pass = it) },
                description = stringResource(R.string.report_pass_on_about),
            )
            if (form.pass) {
                SwitchRow(label = stringResource(R.string.report_pass_name), checked = form.named, onCheckedChange = { form = form.copy(named = it) })
                SwitchRow(label = stringResource(R.string.report_pass_note), checked = form.passNote, onCheckedChange = { form = form.copy(passNote = it) })
            }
        }
        form.staffChannel?.let { channel ->
            val shown = state.channels.firstOrNull { it.name == channel }?.let(ChannelWords::spoken) ?: channel
            SwitchRow(
                label = stringResource(R.string.report_to_staff, shown),
                checked = form.toStaff,
                onCheckedChange = { form = form.copy(toStaff = it) },
                description = stringResource(R.string.report_to_staff_about),
            )
            if (form.toStaff) {
                SwitchRow(label = stringResource(R.string.report_staff_name, shown), checked = form.staffNamed, onCheckedChange = { form = form.copy(staffNamed = it) })
            }
        }
        if (person) {
            SwitchRow(
                label = stringResource(R.string.report_block, subjectLabel),
                checked = form.block,
                onCheckedChange = { form = form.copy(block = it) },
                description = stringResource(R.string.report_block_about),
            )
        }
    }
}

/** A report exactly as it goes, from the engine, with Send; Back returns to the form. */
@Composable
internal fun ReportReviewDialog(state: ConnectionState, onBack: () -> Unit, onSent: () -> Unit) {
    val tell = LocalFeedback.current
    val sent = stringResource(R.string.report_sending)
    val review = state.reportReview
    KitDialog(
        title = stringResource(R.string.report_review_title),
        onDismiss = { Connection.forgetReportReview(); onBack() },
        dismissLabel = stringResource(R.string.back),
        confirm = review?.let {
            DialogAction(stringResource(R.string.report_send)) {
                Connection.sendReport(it.request)
                tell(sent)
                onSent()
            }
        },
    ) {
        Heading(stringResource(R.string.report_exactly))
        Text(review?.text ?: stringResource(R.string.loading))
    }
}

/** The reports not sent, which this device keeps: Review and send, or Delete. */
@Composable
internal fun ReportDraftsDialog(state: ConnectionState, onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { Connection.reportDrafts(JsonPrimitive("list")) }
    var reviewing by remember { mutableStateOf(false) }
    if (reviewing) {
        ReportReviewDialog(state, onBack = { reviewing = false }, onSent = { reviewing = false })
        return
    }
    InfoDialog(title = stringResource(R.string.report_drafts_title), onDismiss = onDismiss) {
        Text(stringResource(R.string.report_drafts_about))
        val drafts = state.reportDrafts
        when {
            drafts == null -> Text(stringResource(R.string.loading))
            drafts.isEmpty() -> Text(stringResource(R.string.report_drafts_none))
        }
        for (d in drafts.orEmpty()) {
            Text(listOf(d.line, d.reason).filter { it.isNotBlank() }.joinToString(". "))
            KitButton(
                icon = Icons.AutoMirrored.Filled.Send, label = stringResource(R.string.report_drafts_review),
                description = stringResource(R.string.report_drafts_review_named, d.line),
                onClick = {
                    Connection.forgetReportReview()
                    Connection.reportDrafts(buildJsonObject { put("review", d.number) })
                    reviewing = true
                },
            )
            AskFirstButton(
                icon = Icons.Filled.Delete, label = stringResource(R.string.delete),
                description = stringResource(R.string.report_drafts_delete_named, d.line),
                question = stringResource(R.string.report_drafts_delete_ask, d.line),
                onConfirm = { Connection.reportDrafts(buildJsonObject { put("delete", d.number) }) },
            )
        }
    }
}

/** The reports this account sent, newest first, each with Take back while the staff haven't resolved it. */
@Composable
internal fun SentReportsDialog(state: ConnectionState, onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { Connection.sentReports() }
    InfoDialog(title = stringResource(R.string.reports_sent_title), onDismiss = onDismiss) {
        val sent = state.sentReports
        if (sent == null) {
            Text(stringResource(R.string.loading))
            return@InfoDialog
        }
        if (sent.count == 0) sent.lines.forEach { Text(it) }
        for (n in 1..sent.count) {
            val line = sent.lines.getOrNull(n - 1) ?: n.toString()
            Text(line)
            AskFirstButton(
                icon = Icons.Filled.Undo, label = stringResource(R.string.reports_sent_withdraw),
                description = stringResource(R.string.reports_sent_withdraw_named, line),
                question = stringResource(R.string.reports_sent_withdraw_ask, line),
                onConfirm = { Connection.withdrawReport(n); Connection.sentReports() },
            )
        }
    }
}
