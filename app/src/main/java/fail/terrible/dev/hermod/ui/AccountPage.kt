// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import androidx.compose.ui.platform.LocalUriHandler
import fail.terrible.dev.hermod.ui.kit.AskFirstButton
import fail.terrible.dev.hermod.ui.kit.KeepOffScreenshots
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.Logout
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.engine.Connection
import fail.terrible.dev.hermod.engine.ConnectionState
import fail.terrible.dev.hermod.engine.Device
import fail.terrible.dev.hermod.ui.kit.ButtonStyle
import fail.terrible.dev.hermod.ui.kit.Heading
import fail.terrible.dev.hermod.ui.kit.InfoDialog
import fail.terrible.dev.hermod.ui.kit.KitButton
import fail.terrible.dev.hermod.ui.kit.FieldKind
import fail.terrible.dev.hermod.ui.kit.KitField
import fail.terrible.dev.hermod.ui.kit.KitNumberField

internal val accountPages = listOf(
    SettingsPage.ACCOUNT_PROFILE, SettingsPage.ACCOUNT_SECURITY, SettingsPage.ACCOUNT_DEVICES,
    SettingsPage.ACCOUNT_LISTENING, SettingsPage.ACCOUNT_INVITES, SettingsPage.ACCOUNT_HISTORY,
    SettingsPage.PRIVACY, SettingsPage.ACCOUNT_REPORTS, SettingsPage.ACCOUNT_DELETE,
)

@Composable
fun AccountPage(state: ConnectionState, open: (SettingsPage) -> Unit) {
    Text(state.address)
    state.serverName?.let { Text(stringResource(R.string.account_server_name, it)) }
    var aboutServer by rememberSaveable { mutableStateOf(false) }
    if (aboutServer) {
        ServerInfoSection(state.address)
    } else {
        KitButton(icon = Icons.Filled.Info, label = stringResource(R.string.server_info_open), description = stringResource(R.string.server_info_account_about), onClick = { aboutServer = true })
    }
    accountPages.forEach { PageRow(it, open) }
    Heading(stringResource(R.string.menu_log_out))
    AskFirstButton(
        icon = Icons.AutoMirrored.Filled.Logout, label = stringResource(R.string.menu_log_out),
        question = stringResource(R.string.ask_log_out, state.address),
        onConfirm = { Connection.logOut(forget = true) },
    )
}

/** Your display name and status. */
@Composable
fun ProfilePage(state: ConnectionState) {
    Heading(stringResource(R.string.account_display_name))
    var name by rememberSaveable(state.displayName) { mutableStateOf(state.displayName) }
    KitField(value = name, onValueChange = { name = it }, label = stringResource(R.string.account_display_name), hint = stringResource(R.string.account_display_name_about))
    KitButton(icon = Icons.Filled.Save, label = stringResource(R.string.account_save_name), onClick = { Connection.setDisplayName(name.trim()) }, enabled = name.trim() != state.displayName)

    Heading(stringResource(R.string.account_status))
    StatusChoices(state)

}

/** Changing the password, and a new recovery key. */
@Composable
fun SecurityPage(state: ConnectionState) {
    MailSecurity(state.mail)
    Heading(stringResource(R.string.account_password))
    // Never saved: kept only while typed, and cleared once sent.
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    Text(stringResource(R.string.account_password_effect))
    KitField(value = current, onValueChange = { current = it }, label = stringResource(R.string.account_password_current), kind = FieldKind.PASSWORD)
    KitField(value = new, onValueChange = { new = it }, label = stringResource(R.string.account_password_new), kind = FieldKind.PASSWORD)
    val mismatch = again.isNotEmpty() && new != again
    KitField(
        value = again, onValueChange = { again = it }, label = stringResource(R.string.account_password_again),
        kind = FieldKind.PASSWORD, required = true,
        error = if (mismatch) stringResource(R.string.account_password_mismatch) else null,
    )
    KitButton(
        icon = Icons.Filled.Password, label = stringResource(R.string.account_password_change),
        enabled = current.isNotEmpty() && new.isNotEmpty() && new == again,
        onClick = { Connection.changePassword(current, new); current = ""; new = ""; again = "" },
    )
    val uri = LocalUriHandler.current
    state.webPage("/account")?.let { url ->
        KitButton(icon = Icons.Filled.OpenInBrowser, label = stringResource(R.string.account_web), onClick = {
            runCatching { uri.openUri(url) }
        })
    }
}

@Composable
fun DeletePage(state: ConnectionState) {
    LaunchedEffect(Unit) { Connection.mail("status") }
    Heading(stringResource(R.string.review_account_title))
    Text(stringResource(R.string.review_account_about))
    KitButton(
        icon = Icons.Filled.Delete, label = stringResource(R.string.review_deletion),
        onClick = { Connection.reviewDeletion() },
    )
    state.mail.closure?.let { pending ->
        KitButton(
            icon = Icons.Filled.Close, label = stringResource(R.string.cancel_deletion),
            onClick = { stopRequest(pending) },
        )
    }
}

/** The devices that stay logged in, and linking a new one by its code, typed or scanned. */
@Composable
fun DevicesPage(state: ConnectionState) {
    LaunchedEffect(Unit) { Connection.listDevices() }
    DevicesList(state.devices)
    Heading(stringResource(R.string.account_recovery))
    AskFirstButton(
        icon = Icons.Filled.Key, label = stringResource(R.string.account_new_recovery),
        question = stringResource(R.string.account_new_recovery_about),
        confirmLabel = stringResource(R.string.account_new_recovery_confirm),
        destructive = false,
        onConfirm = { Connection.setUpRecovery() },
    )
    state.recoveryWords?.let { words ->
        // Shown once, to write down: never copied, never logged, gone when closed.
        KeepOffScreenshots()
        InfoDialog(title = stringResource(R.string.account_recovery_words), onDismiss = { Connection.forgetRecoveryWords() }) {
            Text(stringResource(R.string.account_recovery_words_about))
            Text(words)
        }
    }
    Heading(stringResource(R.string.account_link))
    // Not saved with the screen: the code links a device to the account.
    var code by remember { mutableStateOf("") }
    val scan = rememberQrScanner { code = it }
    if (state.linkRequested) Text(stringResource(R.string.account_link_requested))
    KitField(value = code, onValueChange = { code = it }, label = stringResource(R.string.account_link_code), hint = stringResource(R.string.account_link_code_about))
    KitButton(icon = Icons.Filled.QrCodeScanner, label = stringResource(R.string.qr_scan), onClick = scan)
    KitButton(icon = Icons.Filled.Link, label = stringResource(R.string.account_link), onClick = { Connection.linkDevice(code); code = "" }, enabled = code.isNotBlank())

    Heading(stringResource(R.string.login_other))
    Text(stringResource(R.string.login_other_about))
    KitButton(icon = Icons.Filled.QrCode, label = stringResource(R.string.login_other_button), onClick = { Connection.askLoginLink() })
    state.loginLink?.let { login ->
        LinkDialog(
            title = stringResource(R.string.login_other),
            about = stringResource(R.string.login_other_warning, login.minutes),
            link = login.link,
            secret = true,
            onDismiss = { Connection.forgetLoginLink() },
        )
    }
}

/**
 * Invitations to the server: making one, for some people within some days, shown as a link and
 * QR code to give, and the ones made, to take back.
 */
@Composable
fun InvitesPage(state: ConnectionState) {
    ContactSettings(state)
    Heading(stringResource(R.string.account_invites))
    LaunchedEffect(Unit) { Connection.listInvites() }
    var uses by rememberSaveable { mutableIntStateOf(1) }
    var days by rememberSaveable { mutableIntStateOf(7) }
    Text(stringResource(R.string.invites_about))
    KitNumberField(value = uses, range = 1..100, onCommit = { uses = it }, label = stringResource(R.string.invites_uses))
    KitNumberField(value = days, range = 1..365, onCommit = { days = it }, label = stringResource(R.string.invites_days))
    KitButton(icon = Icons.Filled.Add, label = stringResource(R.string.invites_make), onClick = { Connection.createInvite(uses, days) })
    state.newInvite?.let { invite ->
        LinkDialog(
            title = stringResource(R.string.invites_new),
            about = stringResource(R.string.invites_new_about, invite.code),
            link = invite.link,
            secret = true,
            // Meant to be given to the people invited.
            shareable = true,
            onDismiss = { Connection.forgetNewInvite(); Connection.listInvites() },
        )
    }
    Heading(stringResource(R.string.invites_made))
    val invites = state.invites
    if (invites == null) {
        Text(stringResource(R.string.loading))
    } else {
        ItemsWithButtons(invites, stringResource(R.string.invites_none), { i ->
            val expires = DateUtils.getRelativeTimeSpanString(i.expiresAt * 1000).toString()
            pluralStringResource(R.plurals.invites_line, i.usesLeft, i.usesLeft, i.used, expires)
        }) { i ->
            KitButton(icon = Icons.Filled.Delete, label = stringResource(R.string.invites_revoke), onClick = { Connection.revokeInvite(i.id); Connection.listInvites() })
        }
    }
}

@Composable
private fun DevicesList(devices: List<Device>?) {
    if (devices == null) {
        KitButton(icon = Icons.Filled.Devices, label = stringResource(R.string.account_show_devices), onClick = { Connection.listDevices() })
        return
    }
    for (d in devices) {
        val seen = DateUtils.getRelativeTimeSpanString((d.lastSeen ?: d.createdAt) * 1000).toString()
        val said = if (d.thisDevice) stringResource(R.string.account_this_device, d.name) else stringResource(R.string.account_device, d.name, seen)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(said, Modifier.weight(1f))
            if (!d.thisDevice) {
                AskFirstButton(
                    icon = Icons.Filled.PersonRemove, label = stringResource(R.string.account_forget),
                    description = stringResource(R.string.account_forget_device, d.name),
                    question = stringResource(R.string.account_forget_about),
                    onConfirm = { Connection.forgetDevice(d.id) },
                    style = ButtonStyle.TEXT,
                    compact = true,
                )
            }
        }
    }
}
