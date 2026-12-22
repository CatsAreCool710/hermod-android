// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.browser.customtabs.CustomTabsIntent
import fail.terrible.dev.hermod.ui.kit.rememberRefocus
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import fail.terrible.dev.hermod.engine.Names
import fail.terrible.dev.hermod.engine.BrowserLoginFlow
import fail.terrible.dev.hermod.ui.kit.DialogAction
import fail.terrible.dev.hermod.ui.kit.KitDialog
import fail.terrible.dev.hermod.ui.kit.KeepOffScreenshots
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.engine.Connection
import fail.terrible.dev.hermod.engine.ConnectionState
import fail.terrible.dev.hermod.engine.ConnectionState.Phase
import fail.terrible.dev.hermod.ui.kit.ButtonStyle
import fail.terrible.dev.hermod.ui.kit.FieldKind
import fail.terrible.dev.hermod.ui.kit.Heading
import fail.terrible.dev.hermod.ui.kit.KitButton
import fail.terrible.dev.hermod.ui.kit.KitField
import fail.terrible.dev.hermod.ui.kit.SwitchRow
import fail.terrible.dev.hermod.ui.kit.announcedWhenSettled

/**
 * Logging in: with address and password, or a login link from the account page; then a second
 * factor's code when the engine asks; [LinkScreen] shows the code that links this phone. Why a login failed is
 * read out once it settles. Or through the browser: [BrowserLoginPane] shows the server's code
 * and opens its page, where passkeys, password managers and two-step verification work.
 */
@Composable
fun LoginScreen(state: ConnectionState, onAbout: () -> Unit) {
    val browserStep by Connection.browserLogin.step.collectAsState()
    val native = browserStep as? BrowserLoginFlow.Step.Native
    val pending = browserStep as? BrowserLoginFlow.Step.Pending
    var stay by rememberSaveable { mutableStateOf(true) }
    val context = LocalContext.current
    var input by remember { mutableStateOf(state.address.ifEmpty { Connection.lastLogin(context).first }) }
    Scaffold { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (state.phase) {
                Phase.CONNECTING -> state.mail.prompt?.let { MailPromptPage(it) } ?: Connecting(state)
                Phase.SECOND_FACTOR -> SecondFactor(state)
                else -> if (browserStep != BrowserLoginFlow.Step.Idle && native == null && pending == null) {
                    BrowserLoginPane(browserStep)
                } else {
                    var signingUp by rememberSaveable { mutableStateOf(false) }
                    // An invitation link opened from elsewhere goes to the sign-up.
                    val openedInvite by Connection.openedInvite.collectAsState()
                    LaunchedEffect(openedInvite) { if (openedInvite != null) signingUp = true }
                    if (signingUp || native?.create == true) {
                        SignupForm(state, native?.server, stay) {
                            signingUp = false
                            Connection.browserLogin.cancel()
                        }
                    } else {
                        LoginForm(state, native?.server, pending?.message, input, { input = it }, stay, { stay = it })
                    }
                    // That Hermod is very experimental, and its licenses, before logging in too.
                    KitButton(icon = Icons.Filled.Info, label = stringResource(R.string.menu_about), style = ButtonStyle.TEXT, onClick = onAbout)
                }
            }
        }
    }
}

@Composable
private fun Connecting(state: ConnectionState) {
    val text = stringResource(R.string.login_connecting, state.address)
    Heading(stringResource(R.string.login_heading), style = MaterialTheme.typography.headlineSmall)
    Text(text, Modifier.announcedWhenSettled(text))
    KitButton(icon = Icons.Filled.Close, label = stringResource(R.string.cancel), onClick = { Connection.logOut(forget = false) })
}

@Composable
private fun SecondFactor(state: ConnectionState) {
    var code by remember { mutableStateOf("") }
    Heading(stringResource(R.string.second_factor_heading), style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(if (state.totp) R.string.second_factor_totp else R.string.second_factor_backup))
    val send = { if (code.isNotBlank()) Connection.secondFactor(code) }
    KitField(
        value = code,
        onValueChange = { code = it },
        label = stringResource(R.string.second_factor_code),
        kind = FieldKind.PLAIN,
        error = state.secondFactorProblem,
        announceError = true,
        imeAction = ImeAction.Done,
        onImeAction = send,
        modifier = Modifier.fillMaxWidth(),
    )
    KitButton(icon = Icons.Filled.Check, label = stringResource(R.string.second_factor_button), style = ButtonStyle.FILLED, onClick = send)
    KitButton(icon = Icons.Filled.Close, label = stringResource(R.string.cancel), onClick = { Connection.logOut(forget = false) })
}

/** Logged in, waiting for the account's keys: shown over the lists until they come. */
@Composable
fun LinkScreen(code: String) {
    Scaffold { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { NeedsLink(code) }
    }
}

@Composable
private fun NeedsLink(code: String) {
    // The code that links this phone to the account: out of screenshots while shown.
    KeepOffScreenshots()
    Heading(stringResource(R.string.link_heading), style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(R.string.link_explain))
    // Spaced out, so a screen reader reads it a character at a time.
    Text(code, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.announcedWhenSettled(code.toList().joinToString(" ")))
    // Or scanned, from Devices in the account's settings on a device that has the keys.
    QrCode(code, stringResource(R.string.link_code_qr))
    KitButton(icon = Icons.Filled.Close, label = stringResource(R.string.cancel), onClick = { Connection.logOut(forget = false) })
}

@Composable
private fun LoginForm(
    state: ConnectionState, native: BrowserLoginFlow.Server?, notice: String?,
    input: String, changeInput: (String) -> Unit, stay: Boolean, changeStay: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val server = native?.socket.orEmpty()
    var address by remember(native) { mutableStateOf(native?.address.orEmpty()) }
    val focus = rememberRefocus()
    LaunchedEffect(native, notice) { focus.request() }
    // Never saved across a restart of the screen: the password stays only as long as it is typed.
    var password by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    val needsAddress = stringResource(R.string.login_needs_address)
    val needsPassword = stringResource(R.string.login_needs_password)
    val needsLink = stringResource(R.string.login_needs_link)
    val needsServer = stringResource(R.string.login_needs_server)
    fun browse(create: Boolean = false, device: Boolean = false) {
        problem = if (input.isBlank()) needsServer else null
        if (problem == null) Connection.logInWithBrowser(context, input.trim(), stay, create, device)
    }
    val logIn: () -> Unit = {
        if (native == null) {
            browse()
        } else {
            problem = when {
                address.isBlank() -> needsAddress
                password.isEmpty() -> needsPassword
                else -> null
            }
            if (problem == null) {
                Connection.browserLogin.cancel()
                Connection.logInWithPassword(context, address.trim(), server.trim(), password, stay)
                password = ""
            }
        }
    }

    Heading(stringResource(R.string.login_heading), style = MaterialTheme.typography.headlineSmall)
    val said = problem ?: notice ?: state.ended
    if (said != null) Text(said, modifier = Modifier.announcedWhenSettled(said))
    if (native == null) {
        KitField(
            value = input, onValueChange = changeInput,
            label = stringResource(R.string.login_first_server), hint = stringResource(R.string.login_first_hint),
            kind = FieldKind.EMAIL, imeAction = ImeAction.Done, onImeAction = logIn,
            modifier = focus.target.fillMaxWidth(),
        )
    } else {
        KitField(
            value = address,
            onValueChange = { address = it },
            label = stringResource(R.string.login_address),
            hint = stringResource(R.string.login_address_hint),
            kind = FieldKind.EMAIL,
            imeAction = ImeAction.Next,
            modifier = focus.target.fillMaxWidth(),
        )
        KitField(
            value = password,
            onValueChange = { password = it },
            label = stringResource(R.string.login_password),
            kind = FieldKind.PASSWORD,
            imeAction = ImeAction.Done,
            onImeAction = logIn,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    SwitchRow(
        label = stringResource(R.string.login_stay),
        description = stringResource(R.string.login_stay_description),
        checked = stay,
        onCheckedChange = changeStay,
    )
    KitButton(icon = Icons.AutoMirrored.Filled.Login, label = stringResource(R.string.login_button), style = ButtonStyle.FILLED, onClick = logIn)
    if (native == null) {
        KitButton(icon = Icons.Filled.PersonAdd, label = stringResource(R.string.signup_open), onClick = { browse(create = true) })
        Text(stringResource(R.string.login_browser_about))
        KitButton(icon = Icons.Filled.Language, label = stringResource(R.string.login_device_code), onClick = { browse(device = true) })
    } else {
        KitButton(icon = Icons.Filled.Info, label = stringResource(R.string.mail_forgot), onClick = {
            if (address.isBlank()) problem = needsAddress else {
                password = ""
                Connection.browserLogin.cancel()
                Connection.forgotPassword(context, address.trim(), server.trim())
            }
        })
        KitButton(icon = Icons.AutoMirrored.Filled.ArrowBack, label = stringResource(R.string.signup_back), onClick = { Connection.browserLogin.cancel() })
    }

    val held = stringResource(R.string.shared_link_held)
    val feedback = fail.terrible.dev.hermod.ui.kit.LocalFeedback.current
    fun openLink(value: String) {
        problem = null
        val text = value.trim()
        when {
            InviteLink.isLink(text) -> Connection.openInvite(text)
            JoinRules.asksFirst(text) -> {
                Connection.askJoinLinkWhenIn(text)
                feedback(held)
            }
            else -> Connection.logInWithLink(context, text, stay)
        }
    }
    Heading(stringResource(R.string.login_link_heading))
    KitField(
        value = link,
        onValueChange = { link = it },
        label = stringResource(R.string.login_link),
        kind = FieldKind.PASSWORD,
        modifier = Modifier.fillMaxWidth(),
    )
    KitButton(
        icon = Icons.Filled.Link, label = stringResource(R.string.login_link_button),
        onClick = {
            if (link.isBlank()) {
                problem = needsLink
            } else {
                openLink(link)
                link = ""
            }
        },
    )
    // A login link as a QR code, from another device's account page: logs in once scanned.
    val scan = rememberQrScanner { scanned -> openLink(scanned) }
    KitButton(icon = Icons.Filled.QrCodeScanner, label = stringResource(R.string.login_scan), onClick = scan)

}

/** Making an account, then logging in to it, as the desktop's Create account dialog. */
@Composable
private fun SignupForm(state: ConnectionState, native: BrowserLoginFlow.Server?, stay: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    var address by rememberSaveable { mutableStateOf(native?.address.orEmpty()) }
    var server by rememberSaveable { mutableStateOf(native?.socket.orEmpty()) }
    // Never saved across a restart of the screen.
    var password by remember { mutableStateOf("") }
    var invite by remember { mutableStateOf("") }
    val openedInvite by Connection.openedInvite.collectAsState()
    LaunchedEffect(openedInvite) { Connection.takeOpenedInvite()?.let { invite = it } }
    var note by rememberSaveable { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    val needsAddress = stringResource(R.string.login_needs_address)
    val needsPassword = stringResource(R.string.login_needs_password)
    val typedName = Names.accountName(address)
    val nameProblem = when (Names.problem(typedName, channel = false)) {
        Names.Problem.LEADING_DASH -> stringResource(R.string.account_name_dash)
        Names.Problem.RESERVED -> stringResource(R.string.name_reserved, typedName)
        null -> null
    }
    val scan = rememberQrScanner { invite = it }
    val notInvite = stringResource(R.string.signup_not_invite)
    val parsedInvite = InviteLink.parse(invite)
    Heading(stringResource(R.string.signup_heading), style = MaterialTheme.typography.headlineSmall)
    val said = problem ?: state.ended
    if (said != null) Text(said, color = MaterialTheme.colorScheme.error, modifier = Modifier.announcedWhenSettled(said))
    KitField(value = address, onValueChange = { address = it }, label = stringResource(R.string.signup_address), hint = stringResource(R.string.login_address_hint), kind = FieldKind.EMAIL, modifier = Modifier.fillMaxWidth())
    KitField(value = password, onValueChange = { password = it }, label = stringResource(R.string.login_password), kind = FieldKind.PASSWORD, modifier = Modifier.fillMaxWidth())
    KitField(value = invite, onValueChange = { invite = it }, label = stringResource(R.string.signup_invite), hint = stringResource(R.string.signup_invite_about), kind = FieldKind.PASSWORD, modifier = Modifier.fillMaxWidth())
    KitButton(icon = Icons.Filled.QrCodeScanner, label = stringResource(R.string.qr_scan), onClick = scan)
    parsedInvite?.domain?.let { Text(stringResource(R.string.signup_invite_for, it)) }
    // What the server says about itself, before signing up there.
    var aboutServer by remember(address, invite, server) { mutableStateOf<String?>(null) }
    KitButton(icon = Icons.Filled.Info, label = stringResource(R.string.server_info_open), description = stringResource(R.string.server_info_open_about), onClick = {
        aboutServer = serverToAsk(address, parsedInvite?.domain)
        if (aboutServer == null) problem = needsAddress
    })
    aboutServer?.let { ServerInfoSection(it) }
    KitField(value = note, onValueChange = { note = it }, label = stringResource(R.string.signup_note), hint = stringResource(R.string.signup_note_about), singleLine = false, modifier = Modifier.fillMaxWidth())
    if (native == null) KitField(value = server, onValueChange = { server = it }, label = stringResource(R.string.login_server), hint = stringResource(R.string.login_server_hint), kind = FieldKind.HOST, modifier = Modifier.fillMaxWidth())
    KitButton(icon = Icons.Filled.PersonAdd, label = stringResource(R.string.signup_button), style = ButtonStyle.FILLED, onClick = {
        problem = when {
            address.isBlank() -> needsAddress
            nameProblem != null -> nameProblem
            password.isEmpty() -> needsPassword
            invite.isNotBlank() && parsedInvite == null -> notInvite
            else -> null
        }
        if (problem == null) {
            // The server takes the code only; a link also says where to connect.
            val connectTo = server.trim().ifEmpty { parsedInvite?.server.orEmpty() }
            Connection.browserLogin.cancel()
            Connection.signUp(context, address.trim(), connectTo, password, parsedInvite?.code, note, stay)
            password = ""
            invite = ""
        }
    })
    KitButton(icon = Icons.AutoMirrored.Filled.ArrowBack, label = stringResource(R.string.signup_back), style = ButtonStyle.TEXT, onClick = onBack)
}

/**
 * A browser login under way: the code, large and read a character at a time, and the page,
 * opened once in the browser and again on request; then, when Stay logged in was off, whether
 * to stay logged in. Cancel stops waiting.
 */
@Composable
private fun BrowserLoginPane(step: BrowserLoginFlow.Step) {
    val context = LocalContext.current
    Heading(stringResource(R.string.login_browser_button), style = MaterialTheme.typography.headlineSmall)
    when (step) {
        BrowserLoginFlow.Step.Idle, is BrowserLoginFlow.Step.Native, is BrowserLoginFlow.Step.Pending -> Unit
        BrowserLoginFlow.Step.Starting -> {
            val text = stringResource(R.string.login_browser_starting)
            Text(text, Modifier.announcedWhenSettled(text))
        }
        is BrowserLoginFlow.Step.Waiting -> {
            KeepOffScreenshots()
            var opened by remember(step) { mutableStateOf(true) }
            LaunchedEffect(step) {
                if (Connection.browserLogin.takePage(step)) opened = openPage(context, step.page)
            }
            if (step.userCode.isNotEmpty()) {
                Text(stringResource(R.string.login_browser_code), style = MaterialTheme.typography.titleMedium)
                // Spaced out, so a screen reader reads it a character at a time.
                Text(
                    step.userCode,
                    style = MaterialTheme.typography.displaySmall,
                    modifier = Modifier.announcedWhenSettled(spokenCode(step.userCode)).semantics {
                        contentDescription = spokenCode(step.userCode)
                    },
                )
                Text(pluralStringResource(R.plurals.login_browser_explain, step.minutes.toInt(), step.minutes.toInt()))
            }
            if (!opened) {
                val text = stringResource(R.string.login_browser_no_browser)
                Text(text, color = MaterialTheme.colorScheme.error, modifier = Modifier.announcedWhenSettled(text))
            }
            val waiting = stringResource(R.string.login_browser_waiting)
            Text(waiting, Modifier.announcedWhenSettled(waiting))
            KitButton(icon = Icons.AutoMirrored.Filled.OpenInNew, label = stringResource(R.string.login_browser_open), onClick = { opened = openPage(context, step.page) })
        }
        BrowserLoginFlow.Step.AskStay -> KitDialog(
            title = stringResource(R.string.login_browser_stay_title),
            onDismiss = { Connection.browserLogin.answerStay(false) },
            confirm = DialogAction(stringResource(R.string.login_browser_stay_yes)) { Connection.browserLogin.answerStay(true) },
            dismissLabel = stringResource(R.string.login_browser_stay_no),
        ) { Text(stringResource(R.string.login_browser_stay_body)) }
        is BrowserLoginFlow.Step.Failed -> Text(step.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.announcedWhenSettled(step.message))
    }
    if (step is BrowserLoginFlow.Step.Failed) {
        KitButton(icon = Icons.AutoMirrored.Filled.ArrowBack, label = stringResource(R.string.signup_back), onClick = { Connection.browserLogin.cancel() })
    } else if (step != BrowserLoginFlow.Step.AskStay) {
        KitButton(icon = Icons.Filled.Close, label = stringResource(R.string.cancel), onClick = { Connection.browserLogin.cancel() })
    }
}

/** A code as a screen reader should say it: one character at a time, "B C D F - G H J K". */
internal fun spokenCode(code: String): String = code.toList().joinToString(" ")

/** A browser without a Custom Tabs service handles the ordinary view intent. */
internal fun openPage(context: Context, page: String): Boolean {
    val uri = page.toUri()
    return try {
        CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, uri)
        true
    } catch (_: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
