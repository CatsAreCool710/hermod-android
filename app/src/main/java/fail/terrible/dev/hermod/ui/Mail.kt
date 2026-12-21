// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import android.text.format.DateUtils
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.engine.Connection
import fail.terrible.dev.hermod.engine.EngineEvent
import fail.terrible.dev.hermod.engine.MailPending
import fail.terrible.dev.hermod.engine.MailState
import fail.terrible.dev.hermod.ui.kit.AskFirstButton
import fail.terrible.dev.hermod.ui.kit.CheckRow
import fail.terrible.dev.hermod.ui.kit.DialogAction
import fail.terrible.dev.hermod.ui.kit.FieldKind
import fail.terrible.dev.hermod.ui.kit.Heading
import fail.terrible.dev.hermod.ui.kit.KitButton
import fail.terrible.dev.hermod.ui.kit.KitDialog
import fail.terrible.dev.hermod.ui.kit.KitField
import fail.terrible.dev.hermod.ui.kit.announcedWhenSettled
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Composable
private fun MailField(label: String, kind: FieldKind, value: String, change: (String) -> Unit) {
    val focus = remember(label) { FocusRequester() }
    KitField(value = value, onValueChange = change, label = label, kind = kind,
        modifier = Modifier.focusRequester(focus), required = true)
    LaunchedEffect(focus) { focus.requestFocus() }
}

@Composable
fun MailPromptPage(prompt: EngineEvent.MailPrompt) {
    var typed by remember(prompt) { mutableStateOf("") }
    var agreed by remember(prompt) { mutableStateOf(false) }
    val rules = prompt.step == "Rules"
    val label = stringResource(when (prompt.step) {
        "Rules" -> R.string.mail_rules
        "Address" -> R.string.mail_address
        "Code" -> R.string.mail_code
        "Second" -> R.string.mail_second
        "NewPassword" -> R.string.account_password_new
        else -> R.string.mail_confirm
    })
    Heading(label)
    if (prompt.detail.isNotEmpty()) Text(prompt.detail, Modifier.announcedWhenSettled(prompt.detail))
    if (rules) {
        CheckRow(label = stringResource(R.string.mail_agree), checked = agreed, onCheckedChange = { agreed = it })
    } else {
        val kind = when (prompt.step) {
            "Code" -> FieldKind.PLAIN
            "Address" -> FieldKind.EMAIL
            else -> FieldKind.PASSWORD
        }
        MailField(label, kind, typed) { typed = it }
    }
    KitButton(label = stringResource(R.string.mail_continue), enabled = if (rules) agreed else typed.isNotBlank(),
        onClick = { Connection.answerMail(if (rules) "agree" else typed); typed = "" })
    if (prompt.step == "Code") {
        KitButton(label = stringResource(R.string.mail_again), onClick = { Connection.answerMail("") })
    }
    KitButton(label = stringResource(R.string.cancel), onClick = { Connection.logOut(forget = false) })
}

@Composable
private fun date(at: Long) = DateUtils.formatDateTime(LocalContext.current, at * 1000L,
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_SHOW_TIME)

@Composable
private fun requestText(item: MailPending): String {
    val what = stringResource(if (item.kind == "closure") R.string.mail_closure else R.string.mail_reset)
    return item.at?.let { stringResource(R.string.mail_due, what, date(it)) } ?: what
}

internal fun stopRequest(item: MailPending) {
    Connection.mail("stop") { put("kind", item.kind); put("id", item.id) }
}

private fun approveReset(item: MailPending) {
    if (item.approvable) Connection.mail("approve_reset") { put("id", item.id) }
}

@Composable
fun MailNotices(mail: MailState) {
    val item = mail.notices.firstOrNull()
    val dismiss = Connection::dismissMail
    if (item != null) {
        KitDialog(title = stringResource(R.string.mail_security), onDismiss = dismiss,
            dismissLabel = stringResource(R.string.close),
            confirm = DialogAction(stringResource(R.string.mail_stop)) { stopRequest(item) },
            secondary = if (item.approvable) DialogAction(stringResource(R.string.mail_approve)) { approveReset(item) } else null,
        ) {
            Text(requestText(item))
            mail.problem?.let { Text(it, Modifier.announcedWhenSettled(it)) }
        }
    } else if (mail.rules != null || mail.problem != null || mail.sent) {
        KitDialog(title = stringResource(if (mail.rules != null) R.string.mail_rules else R.string.mail_security),
            onDismiss = dismiss, confirm = null, dismissLabel = stringResource(R.string.close)) {
            Text(mail.rules ?: mail.problem ?: stringResource(R.string.mail_sent))
        }
    }
}

/** A single form's input, never saved across recreation or navigation. */
internal class EmailEdit(val address: String = "", val code: String = "") {
    fun enteredAddress(value: String) = EmailEdit(value)
    fun enteredCode(value: String) = EmailEdit(address, value)
    fun withoutCode() = EmailEdit(address)
    val complete get() = code.length == 6 && code.all { it in '0'..'9' }
    override fun toString() = "EmailEdit"
}

@Composable
fun MailSecurity(mail: MailState) {
    LaunchedEffect(Unit) { Connection.mail("status") }
    DisposableEffect(Unit) { onDispose { Connection.cancelEmailChange() } }
    var edit by remember(mail.completed) { mutableStateOf(EmailEdit()) }
    val busy = mail.requestingCode || mail.verifying
    Heading(stringResource(R.string.mail_heading))
    val verified = mail.status.verified
    Text(if (verified != null) stringResource(R.string.mail_verified, date(verified)) else stringResource(R.string.mail_none))
    Text(stringResource(R.string.mail_privacy))
    if (verified != null) {
        AskFirstButton(
            label = stringResource(R.string.mail_remove),
            question = stringResource(R.string.mail_remove_question),
            onConfirm = { Connection.mail("remove") },
        )
    }
    KitField(
        value = edit.address, onValueChange = { edit = edit.enteredAddress(it) },
        label = stringResource(R.string.mail_address), kind = FieldKind.EMAIL,
        enabled = !busy && !mail.changing, required = true,
        error = mail.changeError.takeUnless { mail.changing },
    )
    KitButton(
        label = stringResource(if (mail.changing) R.string.mail_again else R.string.mail_change),
        enabled = !busy && edit.address.isNotBlank(),
        onClick = {
            val destination = edit.address.trim()
            Connection.mail("change") { put("email", destination) }
            edit = edit.withoutCode()
        },
    )
    if (mail.changing) {
        val focus = remember { FocusRequester() }
        KitField(
            value = edit.code, onValueChange = { edit = edit.enteredCode(it) },
            label = stringResource(R.string.mail_code), kind = FieldKind.PASSWORD,
            modifier = Modifier.focusRequester(focus), error = mail.changeError,
            hint = stringResource(R.string.mail_six_digits), required = true,
        )
        LaunchedEffect(focus) { focus.requestFocus() }
        KitButton(label = stringResource(R.string.mail_verify), enabled = !busy && edit.complete, onClick = {
            val value = edit.code
            Connection.mail("verify_change") { put("code", value) }
            edit = edit.withoutCode()
        })
    }
    if (edit.address.isNotEmpty() || busy || mail.changing) {
        KitButton(label = stringResource(R.string.mail_cancel_change), onClick = {
            edit = EmailEdit()
            Connection.cancelEmailChange()
        })
    }
    for (item in mail.status.pending) {
        Text(requestText(item))
        KitButton(label = stringResource(R.string.mail_stop), description = stringResource(R.string.mail_stop_named, requestText(item)), onClick = { stopRequest(item) })
        if (item.approvable) KitButton(label = stringResource(R.string.mail_approve), onClick = { approveReset(item) })
    }
}

@Composable
fun MailSettings(mail: MailState) {
    LaunchedEffect(Unit) { Connection.mail("policy") }
    val p = mail.policy ?: return
    var require by remember(p) { mutableStateOf(p.require) }
    var reset by remember(p) { mutableStateOf(p.reset) }
    var wait by remember(p) { mutableStateOf(p.seconds.toString()) }
    var limit by remember(p) { mutableStateOf(p.limit.toString()) }
    var rules by remember(p) { mutableStateOf(p.rules) }
    var test by remember { mutableStateOf("") }
    Heading(stringResource(R.string.mail_rules))
    KitField(value = rules, onValueChange = { rules = it }, label = stringResource(R.string.mail_rules), singleLine = false, minLines = 3)
    Text(stringResource(if (p.ready) R.string.mail_ready else R.string.mail_unavailable))
    CheckRow(label = stringResource(R.string.mail_require), checked = require, onCheckedChange = { require = it })
    CheckRow(label = stringResource(R.string.mail_allow_reset), checked = reset, onCheckedChange = { reset = it })
    KitField(value = wait, onValueChange = { wait = it }, label = stringResource(R.string.mail_wait), kind = FieldKind.NUMBER)
    KitField(value = limit, onValueChange = { limit = it }, label = stringResource(R.string.mail_limit), kind = FieldKind.NUMBER)
    KitButton(label = stringResource(R.string.mail_save),
        enabled = (wait.toIntOrNull() ?: -1) in 0..604800 && (limit.toIntOrNull() ?: 0) > 0,
        onClick = {
            Connection.mail("set") {
                put("change", buildJsonObject {
                    put("require", require)
                    put("password_reset", reset)
                    put("wait_seconds", wait.toInt())
                    put("accounts_per_address", limit.toInt())
                    put("rules", rules)
                })
            }
        })
    if (p.ready) {
        KitField(value = test, onValueChange = { test = it }, label = stringResource(R.string.mail_address), kind = FieldKind.EMAIL)
        KitButton(label = stringResource(R.string.mail_test), enabled = test.isNotBlank(), onClick = {
            Connection.mail("test") { put("email", test.trim()) }
            test = ""
        })
    }
}
