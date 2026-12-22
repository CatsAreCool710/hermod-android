// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod

import androidx.compose.ui.res.stringResource
import androidx.compose.material3.Text
import androidx.compose.runtime.key
import fail.terrible.dev.hermod.engine.EngineEvent
import fail.terrible.dev.hermod.ui.kit.ChoiceDialog
import fail.terrible.dev.hermod.ui.kit.DialogAction
import fail.terrible.dev.hermod.ui.kit.ConfirmDialog
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import fail.terrible.dev.hermod.settings.Phone
import fail.terrible.dev.hermod.ui.kit.LocalFeedback
import fail.terrible.dev.hermod.ui.kit.LocalThickFocus
import kotlinx.coroutines.delay
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fail.terrible.dev.hermod.engine.Connection
import fail.terrible.dev.hermod.engine.ConnectionState
import fail.terrible.dev.hermod.ui.AboutScreen
import fail.terrible.dev.hermod.ui.JoinRules
import fail.terrible.dev.hermod.ui.InviteLink
import fail.terrible.dev.hermod.ui.AdminPage
import fail.terrible.dev.hermod.ui.AdminScreen
import fail.terrible.dev.hermod.ui.ConversationsScreen
import fail.terrible.dev.hermod.ui.SetupScreen
import fail.terrible.dev.hermod.ui.FeedbackHost
import fail.terrible.dev.hermod.ui.LinkScreen
import fail.terrible.dev.hermod.ui.LoginScreen
import fail.terrible.dev.hermod.ui.MainMenu
import fail.terrible.dev.hermod.ui.SettingsScreen
import fail.terrible.dev.hermod.ui.theme.HermodTheme

/**
 * The one activity: the log-in screen until logged in, then the lists.
 * A saved login is used at once. A `hermod://login?...` link from the account page logs in
 * with it (its token is never logged); a `hermod://invite?...` link opens the sign-up with it.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Phone.load(this)
        setContent { AccessibleTheme { FeedbackHost { AppRoot() } } }
        Connection.resume(this)
        // A link is new only on a fresh start: not when Android recreates the activity, or Recents
        // opens it again with the intent it first had.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        takeLink(intent, savedInstanceState == null && !fromHistory)
    }

    override fun onResume() {
        super.onResume()
        // Opened: whatever Android held back after a restart is allowed now.
        Notifications.cancelOpenOnce(this)
        Notifications.shown = true
        Notifications.cancelMessages(this)
    }

    override fun onPause() {
        super.onPause()
        Notifications.shown = false
    }

    override fun onStart() {
        super.onStart()
        Connection.onScreen(true)
    }

    override fun onStop() {
        super.onStop()
        // What was read and heard goes to the other devices now, before Android may stop the app.
        Connection.onScreen(false)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        takeLink(intent, intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0)
    }

    private var linkNotice by mutableStateOf<Int?>(null)

    /** Consume once. Neither the message nor its link belongs in restored activity state. */
    private fun takeLink(intent: Intent, fresh: Boolean) {
        val shared = intent.action == Intent.ACTION_SEND
        val data = intent.data
        val link = consumeLink(intent, fresh)
        if (!fresh) return
        if (!shared && data?.scheme == "fail.terrible.dev.hermod") {
            if (intent.action != Intent.ACTION_VIEW || link == null || !Connection.browserLogin.receive(link)) {
                linkNotice = R.string.browser_return_expired
            }
            return
        }
        when {
            link == null -> if (shared) linkNotice = R.string.shared_link_invalid
            !shared && data?.scheme == "hermod" && data.host == "login" -> Connection.offerLoginLink(link)
            InviteLink.isLink(link) && InviteLink.parse(link) != null -> Connection.openInvite(link)
            JoinRules.asksFirst(link) -> {
                if (Connection.state.value.phase == ConnectionState.Phase.LOGGED_OUT) {
                    linkNotice = R.string.shared_link_held
                }
                Connection.askJoinLinkWhenIn(link)
            }
            else -> linkNotice = R.string.shared_link_invalid
        }
    }

    @Composable
    private fun AppRoot() {
        val state by Connection.state.collectAsStateWithLifecycle()
        val phone by Phone.settings.collectAsState()
        var settings by rememberSaveable { mutableStateOf(false) }
        var account by rememberSaveable { mutableStateOf(false) }
        var admin by rememberSaveable { mutableStateOf(false) }
        var adminStart by rememberSaveable { mutableStateOf<AdminPage?>(null) }
        var about by rememberSaveable { mutableStateOf(false) }
        val loggedIn = state.phase != ConnectionState.Phase.LOGGED_OUT
        // An invitation opened while logged in is for a new account: dropped, saying so.
        val openedInvite by Connection.openedInvite.collectAsStateWithLifecycle()
        val tell = LocalFeedback.current
        val signedIn = stringResource(R.string.browser_signed_in, state.address)
        LaunchedEffect(state.phase) {
            if (state.phase == ConnectionState.Phase.CONNECTED) tell(signedIn)
        }
        linkNotice?.let { id ->
            val message = stringResource(id)
            LaunchedEffect(message) {
                tell(message)
                linkNotice = null
            }
        }
        val logOutFirst = stringResource(R.string.invite_link_logged_in)
        LaunchedEffect(openedInvite, loggedIn) {
            if (openedInvite != null && loggedIn) {
                Connection.takeOpenedInvite()
                tell(logOutFirst)
            }
        }
        val menu = MainMenu(
            settings = { account = false; settings = true },
            account = { account = true; settings = true },
            admin = { adminStart = it; admin = true },
            about = { about = true },
            exit = { Connection.exit(this); finishAndRemoveTask() },
        )
        // The engine asks before joining from a link, creating a channel of a name taken, and the like.
        val questions by Connection.questions.collectAsStateWithLifecycle()
        questions.firstOrNull()?.let { q ->
            key(q) {
                if (q is EngineEvent.OwnershipOffered) {
                    ChoiceDialog(
                        title = stringResource(R.string.owner_offer_title, q.channel),
                        onDismiss = { Connection.answer(q, null) },
                        choices = listOf(
                            DialogAction(stringResource(R.string.owner_offer_accept)) { Connection.answer(q, true) },
                            DialogAction(stringResource(R.string.owner_offer_decline)) { Connection.answer(q, false) },
                        ),
                    ) { Text(q.question) }
                } else {
                    ConfirmDialog(
                        title = stringResource(R.string.question_title),
                        body = q.question,
                        confirmLabel = stringResource(when (q) {
                            is EngineEvent.EraseCopy -> R.string.erase_closed_copy
                            is EngineEvent.StaffClosure -> R.string.staff_confirm_closure
                            else -> R.string.yes
                        }),
                        onConfirm = { Connection.answer(q, true) },
                        onDismiss = { Connection.answer(q, false) },
                        destructive = q !is EngineEvent.Confirm,
                    )
                }
            }
        }
        val offered by Connection.offeredLogin.collectAsStateWithLifecycle()
        offered?.let { o ->
            ConfirmDialog(
                title = stringResource(R.string.login_offer_title),
                body = if (loggedIn && state.address.isNotEmpty()) {
                    stringResource(R.string.login_offer_replaces, o.address, o.server, state.address)
                } else {
                    stringResource(R.string.login_offer_body, o.address, o.server)
                },
                confirmLabel = stringResource(R.string.login_offer_yes),
                onConfirm = { Connection.acceptOfferedLogin(this) },
                onDismiss = { Connection.declineOfferedLogin() },
                destructive = false,
            )
        }
        if (loggedIn) fail.terrible.dev.hermod.ui.MailNotices(state.mail)
        // Only the connected session owns list positions, routes and drafts.
        val session = state.phase == ConnectionState.Phase.CONNECTED || state.phase == ConnectionState.Phase.RECONNECTING
        val pages = if (session) androidx.compose.runtime.key(state.address) {
            androidx.compose.runtime.saveable.rememberSaveableStateHolder()
        } else null
        val drafts = if (session) remember(state.address) { fail.terrible.dev.hermod.ui.MessageDrafts() } else null
        when {
            about -> AboutScreen(onBack = { about = false })
            settings && loggedIn -> SettingsScreen(state, account = account, onBack = { settings = false })
            admin && loggedIn -> AdminScreen(state, adminStart, onBack = { admin = false })
            state.linkCode != null -> LinkScreen(state.linkCode!!)
            pages != null && drafts != null -> pages.SaveableStateProvider("lists") {
                androidx.compose.runtime.CompositionLocalProvider(fail.terrible.dev.hermod.ui.LocalDrafts provides drafts) {
                    if (setupUnfinished(phone.setupSeen)) SetupScreen() else ConversationsScreen(state, menu)
                }
            }
            else -> LoginScreen(state, onAbout = { about = true })
        }
    }
}

/**
 * The theme and the accessibility settings that reach every screen: contrast, font, undimmed
 * text, focus outline, touch size, the screen kept on, and the frame that flashes for a message.
 */
@Composable
private fun AccessibleTheme(content: @Composable () -> Unit) {
    val p by Phone.settings.collectAsState()
    HermodTheme(
        themeMode = p.theme,
        readableFont = p.readableFont,
        fullStrengthText = p.fullStrengthText,
    ) {
        CompositionLocalProvider(
            LocalThickFocus provides p.thickFocus,
            LocalMinimumInteractiveComponentSize provides if (p.largerTargets) 56.dp else 48.dp,
        ) {
            val view = LocalView.current
            DisposableEffect(p.keepScreenOn) {
                view.keepScreenOn = p.keepScreenOn
                onDispose { view.keepScreenOn = false }
            }
            var flashing by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                Connection.alerts.collect {
                    flashing = true
                    delay(FLASH_MS)
                    flashing = false
                }
            }
            Box(Modifier.fillMaxSize()) {
                content()
                if (flashing) {
                    // Seen, not read: the message itself is read or shown as usual.
                    Box(
                        Modifier.fillMaxSize()
                            .border(12.dp, MaterialTheme.colorScheme.primary)
                            .clearAndSetSemantics { },
                    )
                }
            }
        }
    }
}

private const val FLASH_MS = 600L

/** Take a shared link once. Discard even a stale intent's text and clipboard payload. */
internal fun consumeLink(intent: Intent, fresh: Boolean): String? {
    val shared = intent.action == Intent.ACTION_SEND
    // Clearing data clears the MIME type too. Read it first.
    val data = intent.data
    val plain = intent.type == "text/plain"
    intent.data = null
    if (!shared) {
        if (data?.scheme == "fail.terrible.dev.hermod") {
            intent.replaceExtras(null as Bundle?)
            intent.clipData = null
        }
        return if (fresh) data?.toString() else null
    }
    val text = if (fresh && plain) intent.getCharSequenceExtra(Intent.EXTRA_TEXT) else null
    intent.replaceExtras(null as Bundle?)
    intent.clipData = null
    return text?.let { JoinRules.sharedLink(it.toString()) }
}
