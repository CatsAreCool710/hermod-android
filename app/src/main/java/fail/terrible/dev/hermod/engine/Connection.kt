// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.engine

import kotlin.concurrent.thread
import fail.terrible.dev.hermod.R
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
import android.util.Log
import fail.terrible.dev.hermod.access.TtsSpeaker
import fail.terrible.dev.hermod.access.blinkCameraLight
import fail.terrible.dev.hermod.settings.Phone
import fail.terrible.dev.hermod.settings.ReadFrom
import fail.terrible.dev.hermod.settings.SpeakWith
import fail.terrible.dev.hermod.ui.kit.tellScreenReader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import fail.terrible.dev.hermod.KeepAliveService
import fail.terrible.dev.hermod.Notifications
import uniffi.hermod_mobile.EventSink
import uniffi.hermod_mobile.LoginInfo
import uniffi.hermod_mobile.LoginSecret
import uniffi.hermod_mobile.Session

private fun ownershipCommand(channel: String, action: String, value: JsonPrimitive) = buildJsonObject {
    put("Ownership", buildJsonObject {
        put("channel", channel)
        put("what", buildJsonObject { put(action, value) })
    })
}.toString()

/** Only a deliberate choice answers an offer. Dismissing it leaves it unanswered. */
internal fun EngineEvent.Question.reply(yes: Boolean?): String? {
    fun numbered(action: String, n: Long) = buildJsonObject { put(action, n) }.toString()
    return when (this) {
        is EngineEvent.Confirm -> command.takeIf { yes == true }
        is EngineEvent.OwnershipOffered -> yes?.let {
            ownershipCommand(channel, if (it) "Accept" else "Decline", JsonPrimitive(number))
        }
        is EngineEvent.StaffClosure -> numbered(if (yes == true) "ConfirmClosure" else "CancelClosure", number)
        is EngineEvent.AccountReview -> if (yes == true) numbered("ConfirmAccount", number) else JsonPrimitive("CancelAccount").toString()
        is EngineEvent.EraseCopy -> if (yes == true) numbered("EraseCopy", number) else null
    }
}

/** The channel or contact [target] names, or null when it is not in the lists. */
fun ConnectionState.find(target: Target): Conversation? = when (target.kind) {
    Target.Kind.CHANNEL -> channels.firstOrNull { it.name == target.name }
    Target.Kind.CONTACT -> contacts.firstOrNull { it.name == target.name }
}

/** The contact [target] names, if it is one in the list. */
fun ConnectionState.contact(target: Target): Contact? = find(target) as? Contact

/** Where the session stands, for the screens to follow. */
data class ConnectionState(
    val phase: Phase = Phase.LOGGED_OUT,
    val mail: MailState = MailState(),
    /** The address logged in to, or being logged in to. */
    val address: String = "",
    val channels: List<Channel> = emptyList(),
    val contacts: List<Contact> = emptyList(),
    val missed: Map<Target, Int> = emptyMap(),
    /** Why the last session ended or a login failed, for the log-in screen. */
    val ended: String? = null,
    /** Logged in, but the account's keys are not on this phone yet: the code to type on a device that has them. */
    val linkCode: String? = null,
    /** What was wrong with the last code, while [Phase.SECOND_FACTOR]. */
    val secondFactorProblem: String? = null,
    /** Whether an authenticator app's code works, while [Phase.SECOND_FACTOR]; else backup codes only. */
    val totp: Boolean = true,
    /** The last warning, something to stop and read, shown until the session ends. */
    val warning: String? = null,
    /** The conversation chosen to talk to. */
    val selected: Target? = null,
    /** Where the push-to-talk key talks now in place of [selected], while scanning or talking back. */
    val held: Target? = null,
    /** How the account listens to its channels, once told. */
    val listening: ListeningInfo? = null,
    /** Missed voice from contacts plays by itself on coming back: off to start. */
    val playMissed: Boolean = false,
    /** Read receipts with contacts, as the engine last said. */
    val readReceipts: Boolean = false,
    /** Whether a turn of ours is on, and where. */
    val talking: Boolean = false,
    val talkingTo: Target? = null,
    /** A request can be cancelled before the microphone opens. */
    val requestedTalk: Target? = null,
    /** The account's list order, and this phone's own, which counts when set. */
    val sortAccount: SortOrder = SortOrder.ADDED,
    val sortHere: SortOrder? = null,
    /** Unread first, as it counts on this phone: its own while it keeps its own order, or else the account's. */
    val unreadFirst: Boolean = false,
    /** The conversation open on screen, and its history, oldest first. */
    val open: Target? = null,
    val history: List<HistoryItem> = emptyList(),
    /** Messages not yet read on any of the account's devices, as the engine counts them. */
    val unread: Map<Target, Int> = emptyMap(),
    /** Until when, in milliseconds since the epoch, the last mark as read can be undone. */
    val undoUntil: Long = 0,
    /** Your own status and display name. */
    val status: Status = Status(),
    val displayName: String = "",
    /** The account's devices, once asked for. */
    val devices: List<Device>? = null,
    /** A new recovery key's words, until shown and closed. Never logged. */
    val recoveryWords: String? = null,
    /** A one-time login link for another device, until shown and closed. Never logged. */
    val loginLink: LoginLinkInfo? = null,
    /** A new device of the account asked to be linked. */
    val linkRequested: Boolean = false,
    /** The server's VAPID key for pushes, from its welcome, once the engine passes it on. */
    val pushKey: String? = null,
    /** The server's websocket address, from its welcome, for its web pages. */
    val server: String = "",
    /** Whether the server has web pages (an account page, and an admin page for admins). */
    val web: Boolean = false,
    /** This account's place on the server's staff, if any. */
    val role: Role? = null,
    /** The server's channels, once asked for, for its staff. */
    val serverChannels: List<ServerChannel>? = null,
    val requestedReport: Int? = null,
    val openedReport: EngineEvent.CaseDetail? = null,
    /** Channels' staff and rules in words, by channel, once asked for. */
    val channelStaff: Map<String, EngineEvent.ChannelStaff> = emptyMap(),
    /** The server's administration, once asked for, for admins. */
    val adminState: AdminState? = null,
    /** Channel invitations waiting, and whether contacts' are taken at once. */
    val invitations: List<Invitation> = emptyList(),
    val autoJoin: Boolean = false,
    /** Whose contact requests and channel invites reach the account: anyone, server or contacts. */
    val invitesFrom: String = "anyone",
    /** Whom the account blocks: people by address, and servers by domain. */
    val blockedPeople: List<String> = emptyList(),
    val blockedDomains: List<String> = emptyList(),
    /** A report to read before sending it, while asked for. */
    val reportReview: EngineEvent.ReportReview? = null,
    val reportDrafts: List<ReportDraft>? = null,
    val sentReports: EngineEvent.SentReports? = null,
    val channelReports: Map<String, List<ChannelReport>> = emptyMap(),
    /** People asking to add this account as a contact. */
    val contactRequests: List<ContactRequest> = emptyList(),
    /** Nobody's voice plays. */
    val deafened: Boolean = false,
    /** Voice activity: a turn starts when the microphone hears you. */
    val vox: Boolean = false,
    /** What the server is called, if its owners named it. */
    val serverName: String? = null,
    /** The server's talk time limit in seconds, at login and on changes. */
    val serverTalk: Int = 0,
    /** The selected host and channel limits for the engine's Input readout. */
    val voiceInput: String? = null,
    /** Who can hear a conversation, last asked for. */
    val audience: AudienceInfo? = null,
    /** A channel's link, last asked for, to share. */
    val channelLink: ChannelLinkInfo? = null,
    /** The safety words last asked for, a contact's or a channel member's, to compare. */
    val safetyWords: SafetyWordsInfo? = null,
    /** The message of the day, once it came; empty for none. */
    val motd: String? = null,
    /** This account's server invitations, once asked for, and a new one's code and link. Never logged. */
    val invites: List<InviteInfo>? = null,
    val newInvite: NewInvite? = null,
    /** History kept, by conversation, as asked for. */
    val retention: Map<Target, Retention> = emptyMap(),
    /** Keep my history for, and the most the server keeps; null until logged in. */
    val keep: EngineEvent.Keep? = null,
    /** This account is local to its server, and whether its admins set that. */
    val localAccount: Boolean = false,
    val localLocked: Boolean = false,
    /** Each channel's open invite links, once asked for. */
    val channelLinks: Map<String, EngineEvent.ChannelLinks> = emptyMap(),
    /** The public list last asked for. */
    val publicList: EngineEvent.PublicChannels? = null,
    /** Who asks to join each channel this account helps run, once told. */
    val joinRequests: Map<String, EngineEvent.JoinRequests> = emptyMap(),
    /** A new contact link, shown once, and the open ones once asked for. */
    val contactLink: ContactLinkInfo? = null,
    val contactLinks: EngineEvent.ContactLinks? = null,
    /** A new pairing ticket, shown once. Never logged. */
    val pairTicket: ContactLinkInfo? = null,
    /** How many channels of each kind the account may still create, once told. */
    val channelLimits: ChannelLimitsInfo? = null,
) {
    /** The web page at [path] on the server, such as /account; null without web pages. */
    fun webPage(path: String): String? {
        if (!web) return null
        val uri = runCatching { java.net.URI(server) }.getOrNull() ?: return null
        val scheme = when (uri.scheme) { "wss" -> "https"; "ws" -> "http"; else -> return null }
        return runCatching { java.net.URI(scheme, null, uri.host ?: return null, uri.port, path, null, null).toString() }.getOrNull()
    }

    class LoginLinkInfo(val link: String, val minutes: Int) {
        override fun toString() = "LoginLinkInfo"
    }

    class ChannelLinkInfo(val channel: String, val link: String, val private: Boolean, val about: String = "", val appLink: String? = null) {
        override fun toString() = "ChannelLinkInfo($channel)"
    }

    /** A new contact link and what it does, shown once. Never logged. */
    class ContactLinkInfo(val link: String, val about: String) {
        override fun toString() = "ContactLinkInfo"
    }
    data class SafetyWordsInfo(val contact: String, val rows: List<SafetyRow>)
    class NewInvite(val code: String, val link: String) {
        override fun toString() = "NewInvite"
    }

    // The recovery words are left out, so a logged state gives them away nowhere.
    override fun toString() = "ConnectionState(phase=$phase, address=$address, selected=$selected, talking=$talking)"

    enum class Phase { LOGGED_OUT, CONNECTING, SECOND_FACTOR, CONNECTED, RECONNECTING }
}

/**
 * The app's one session with the engine: logging in and out, and the events, kept as a
 * [ConnectionState]. One per process, so the foreground service and the screens share it.
 *
 * What the engine says for the user (someone came online, the connection came back) is read by
 * the screen reader as announcements, in order, as Heidrun reads incoming lines: none is left on
 * screen as a stop. A warning is also kept on screen.
 *
 * Secrets never pass through here except as typed: a password or second-factor code goes
 * straight to the engine. Device tokens stay in the engine (hermod-mobile saves them); a
 * login link is handed over whole.
 */
object Connection {
    private const val TAG = "HermodConnection"
    private const val PREFS = "login"
    private const val ADDRESS = "address"
    private const val SERVER = "server"
    /** Whether the address last used has a saved login: kept here so the main thread, a boot
     *  and the service can tell without opening the Keystore-backed safe. */
    private const val STAYS = "stays"

    private val mutableState = MutableStateFlow(ConnectionState())
    val state: StateFlow<ConnectionState> = mutableState.asStateFlow()

    @Volatile private var session: Session? = null
    /** Counts sessions: events from one that was stopped are dropped. */
    @Volatile private var generation = 0
    /** The address the session was started to stay logged in to, if it was. */
    @Volatile private var stayingFor: String? = null
    /** For the screen reader's announcements; set at the first login. */
    @Volatile private var appContext: Context? = null

    /** The address and server last logged in to, to fill the log-in screen with. */
    fun lastLogin(context: Context): Pair<String, String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return (prefs.getString(ADDRESS, null).orEmpty()) to (prefs.getString(SERVER, null).orEmpty())
    }

    /**
     * Whether this phone stays logged in to the address last used. From what this app noted, so
     * it never blocks on the key safe; asked of the engine only once, on the first start after
     * an update that had not noted it.
     */
    fun hasSavedLogin(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val (address, _) = lastLogin(context)
        if (address.isEmpty()) return false
        if (prefs.contains(STAYS)) return prefs.getBoolean(STAYS, false)
        val saved = runCatching { uniffi.hermod_mobile.hasSavedLogin(address) }.getOrDefault(false)
        prefs.edit().putBoolean(STAYS, saved).apply()
        return saved
    }

    private fun noteStays(context: Context, stays: Boolean) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(STAYS, stays).apply()

    /** Logs in with the saved login, if this phone stays logged in. Returns whether it started. */
    fun resume(context: Context): Boolean {
        if (session != null) return true
        val (address, server) = lastLogin(context)
        if (!hasSavedLogin(context)) return false
        start(context, address, server, LoginSecret.Saved, stayLoggedIn = true, keepTrying = true)
        return true
    }

    fun forgotPassword(context: Context, address: String, server: String) =
        start(context, address, server, LoginSecret.Reset, stayLoggedIn = false, keepTrying = false)

    fun answerMail(text: String) {
        mutableState.update { it.copy(mail = it.mail.copy(prompt = null)) }
        command("EmailAnswer", JsonPrimitive(text))
    }

    fun dismissMail() {
        mutableState.update { s ->
            val mail = s.mail
            s.copy(mail = when {
                mail.notices.isNotEmpty() -> mail.copy(notices = mail.notices.drop(1))
                mail.rules != null -> mail.copy(rules = null)
                else -> mail.copy(problem = null, sent = false)
            })
        }
    }

    fun cancelEmailChange() {
        mutableState.update { it.copy(mail = it.mail.cancelChange()) }
    }

    fun mail(action: String, fields: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit = {}) {
        if (action == "change" || action == "verify_change") {
            mutableState.update { s ->
                s.copy(mail = s.mail.copy(requestingCode = action == "change", verifying = action == "verify_change", changeError = null))
            }
        }
        val sent = command("Email", buildJsonObject { put("action", action); fields() })
        if (!sent && (action == "change" || action == "verify_change")) cancelEmailChange()
    }

    fun logInWithPassword(context: Context, address: String, server: String, password: String, stayLoggedIn: Boolean) =
        start(context, address, server, LoginSecret.Password(password), stayLoggedIn, keepTrying = false)

    /** The browser login's codes and steps; [LoginScreen] shows them. */
    val browserLogin = BrowserLoginFlow(
        resolve = { input ->
            val found = uniffi.hermod_mobile.loginServer(input)
            BrowserLoginFlow.Server(found.address, found.websocket, found.webLogin)
        },
        open = { server, create ->
            EngineCode(uniffi.hermod_mobile.BrowserLogin.open(server.socket, server.address, "Hermod for Android", create))
        },
        begin = { server, address -> EngineCode(uniffi.hermod_mobile.BrowserLogin.start(server, address, "Hermod for Android")) },
        logIn = { code, address, server, stay ->
            appContext?.let { start(it, address, server, LoginSecret.Browser((code as EngineCode).login), stay, keepTrying = false) }
        },
        work = { thread(name = "browser-login", isDaemon = true) { it() } },
    )

    private class EngineCode(val login: uniffi.hermod_mobile.BrowserLogin) : BrowserLoginFlow.Code {
        override val approvedAddress: String get() = login.approvedAddress()
        override fun receive(uri: String) = login.receive(uri)
        override val userCode: String get() = login.userCode()
        override val page: String get() = login.page()
        override val expiresInSeconds: Long get() = login.expiresInSeconds().toLong()
        override fun finish() = login.finish()
        override fun cancel() = login.cancel()
        override fun toString() = "EngineCode"
    }

    /** Discover first, so a network error never asks the person for a password. */
    fun logInWithBrowser(context: Context, input: String, stay: Boolean, create: Boolean, device: Boolean) {
        appContext = context.applicationContext
        browserLogin.startPage(input, stay, create, device)
    }

    /**
     * Makes an account and logs in to it: with an invitation's code or link when the server asks
     * for one, and a note for its admins when they approve new accounts.
     */
    fun signUp(context: Context, address: String, server: String, password: String, invite: String?, note: String, stay: Boolean = true) =
        start(context, address, server, LoginSecret.Signup(password, invite?.trim()?.ifEmpty { null }, note.trim()), stayLoggedIn = stay, keepTrying = false)

    /** Confirm a lock through the same speech output as the other talk announcements. */
    fun announceTalkLock() {
        appContext?.let { say(it.getString(R.string.talk_lock_confirm)) }
    }

    /** A problem the app itself found, shown and said as the engine's warnings are. */
    fun warn(text: String) {
        mutableState.update { it.copy(warning = text) }
        say(text)
    }

    /**
     * A login link that came from another app or a web page, waiting for the person to say yes:
     * opening a link must never move them to another account or server by itself. Kept in memory
     * only, never saved, so it is gone if Android ends the app.
     */
    class OfferedLogin(val link: String, val address: String, val server: String) {
        override fun toString() = "OfferedLogin"
    }

    private val mutableQuestions = MutableStateFlow<List<EngineEvent.Question>>(emptyList())
    val questions = mutableQuestions.asStateFlow()

    /** Ignore a second tap or a prompt left over from another login. */
    @Synchronized
    fun answer(shown: EngineEvent.Question, yes: Boolean?) {
        if (mutableQuestions.value.firstOrNull() !== shown) return
        mutableQuestions.value = mutableQuestions.value.drop(1)
        shown.reply(yes)?.let { send(it) }
    }

    fun reviewDeletion() = unit("ReviewDeletion")
    fun cancelDeletion() = unit("CancelAccount")
    fun reviewClosure(name: String) = command("ReviewClosure", JsonPrimitive(name))

    fun nameSuccessor(channel: String, member: String) =
        send(ownershipCommand(channel, "Successor", JsonPrimitive(member)))

    fun clearSuccessor(channel: String) =
        command("Ownership", buildJsonObject { put("channel", channel); put("what", "Clear") })

    private val mutableLeaving = MutableStateFlow<LeaveInfo?>(null)

    /** What leaving a channel means, asked for with [askLeaving], to put the right question. */
    val leaving: StateFlow<LeaveInfo?> = mutableLeaving.asStateFlow()

    /** Asks what leaving [channel] means; the answer comes in [leaving]. */
    fun askLeaving(channel: String): Boolean {
        mutableLeaving.value = null
        return command("Leaving", JsonPrimitive(channel))
    }

    /** The question about leaving was answered or put away. */
    fun leavingAnswered() {
        mutableLeaving.value = null
    }

    /** Offers the handoff. The engine waits for the member to accept. */
    fun handOver(channel: String, to: String) =
        command("HandOver", buildJsonObject { put("channel", channel); put("to", to) })

    private val mutableOffered = MutableStateFlow<OfferedLogin?>(null)
    val offeredLogin: StateFlow<OfferedLogin?> = mutableOffered.asStateFlow()

    private val mutableOpenedInvite = MutableStateFlow<String?>(null)

    /** An invitation link opened from elsewhere, for the sign-up to fill in. Kept in memory only, never logged. */
    val openedInvite: StateFlow<String?> = mutableOpenedInvite.asStateFlow()

    fun openInvite(link: String) {
        mutableOpenedInvite.value = link
    }

    /** The sign-up took the opened invitation. */
    fun takeOpenedInvite(): String? = mutableOpenedInvite.value.also { mutableOpenedInvite.value = null }

    /** A login link opened from elsewhere: asked about before it is used. */
    fun offerLoginLink(link: String) {
        val info = uniffi.hermod_mobile.parseLoginLink(link) ?: run {
            mutableState.update { it.copy(ended = appContext?.getString(R.string.not_a_login_link) ?: "That is not a login link.") }
            return
        }
        mutableOffered.value = OfferedLogin(link, info.address, info.server)
    }

    /** The person said yes to the offered login link. */
    fun acceptOfferedLogin(context: Context) {
        val offered = mutableOffered.value ?: return
        mutableOffered.value = null
        logInWithLink(context, offered.link, stayLoggedIn = true)
    }

    fun declineOfferedLogin() { mutableOffered.value = null }

    /** Logs in with a `hermod://login?...` link from the account page, which names the address. */
    fun logInWithLink(context: Context, link: String, stayLoggedIn: Boolean) {
        val info = uniffi.hermod_mobile.parseLoginLink(link) ?: run {
            mutableState.update { it.copy(ended = appContext?.getString(R.string.not_a_login_link) ?: "That is not a login link.") }
            return
        }
        start(context, info.address, info.server, LoginSecret.Link(link), stayLoggedIn, keepTrying = false)
    }

    @Synchronized
    private fun start(
        context: Context,
        address: String,
        server: String,
        secret: LoginSecret,
        stayLoggedIn: Boolean,
        keepTrying: Boolean,
    ) {
        stop()
        appContext = context.applicationContext
        val same = lastLogin(context).first == address
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(ADDRESS, address).putString(SERVER, server).apply()
        // A new address has no saved login until one is made; logging in with one says it does.
        if (!same) noteStays(context, false)
        stayingFor = if (stayLoggedIn) address else null
        mutableState.value = ConnectionState(phase = ConnectionState.Phase.CONNECTING, address = address)
        val login = LoginInfo(
            server = server,
            username = address,
            secret = secret,
            rememberAs = if (stayLoggedIn) deviceName(context) else null,
            keyStore = uniffi.hermod_mobile.keyStorePath(address),
            keepTrying = keepTrying,
        )
        session = uniffi.hermod_mobile.startSession(login, Events(++generation))
        Phone.load(context)
        setVoiceAhead(Phone.settings.value.voiceAhead)
        watchNetwork(context.applicationContext)
        // This phone's history limits: the engine keeps them for the session and its reconnections.
        historyLimits(Phone.settings.value)
        // The service keeps it while Hermod is in the background.
        KeepAliveService.show(context)
    }

    /** Sends a command, as the control socket's JSON. False if there is no session. */
    fun send(command: String): Boolean {
        val s = session ?: return false
        return runCatching { s.send(command) }.onFailure { Log.w(TAG, "a command was refused: ${it.javaClass.simpleName}") }.isSuccess
    }

    /** Chooses the conversation the talk button talks to. Shown at once; the engine confirms it. */
    fun select(target: Target?) {
        mutableState.update { it.copy(selected = target) }
        command("Select", target?.let(::target) ?: JsonNull)
    }

    /** Starts a turn to [target]: the floor is asked for, and a tone says when it is given. */
    @Synchronized
    fun talkStart(target: Target) {
        if (state.value.talking || state.value.requestedTalk != null) return
        mutableState.update { it.copy(requestedTalk = target) }
        if (!command("TalkStart", target(target))) mutableState.update { it.copy(requestedTalk = null) }
    }

    @Synchronized
    fun talkStop() {
        mutableState.update { it.copy(requestedTalk = null) }
        unit("TalkStop")
    }

    /** Opens a conversation: it becomes the one talked to, and its history comes. */
    fun open(target: Target) {
        mutableState.update { it.copy(open = target, history = emptyList(), selected = target) }
        command("Select", target(target))
        command("History", target(target))
        viewing()
    }

    /** Back to the lists; the conversation stays the one talked to. */
    fun close() {
        mutableState.update { it.copy(open = null, history = emptyList()) }
        viewing()
    }

    /** Whether Hermod is on screen: what is in the open conversation is read only while it is. */
    @Volatile private var onScreen = false

    /**
     * Hermod came on screen, or left it. Leaving, what was read and heard is saved for the
     * account's other devices at once, before Android may stop the app.
     */
    fun onScreen(on: Boolean) {
        onScreen = on
        command("Background", JsonPrimitive(!on))
        viewing()
    }

    /** Tells the engine the conversation in front of the person, if any. */
    private fun viewing() {
        val open = state.value.open.takeIf { onScreen }
        command("Viewing", open?.let { target(it) } ?: JsonNull)
    }

    /** Marks what waits in [conversation], or in every conversation when null, read and heard on every device. */
    fun markRead(conversation: Target?) {
        if (command("MarkRead", conversation?.let { target(it) } ?: JsonNull)) {
            mutableState.update { it.copy(undoUntil = System.currentTimeMillis() + UNDO_FOR_MILLIS) }
        }
    }

    /** How long after a mark as read the menu offers to undo it, as the engine allows. */
    const val UNDO_FOR_MILLIS = 10_000L

    /** Makes [conversation] wait again from item [id], or from its newest message from someone else. */
    fun markUnread(conversation: Target, id: Long? = null) {
        command("MarkUnread", buildJsonObject {
            put("conversation", target(conversation))
            put("id", id?.let { JsonPrimitive(it) } ?: JsonNull)
        })
    }

    /** Takes back the last mark all, or mark as read, within 10 seconds of it. */
    fun undoMark() {
        unit("UndoMark")
        mutableState.update { it.copy(undoUntil = 0) }
    }

    /** Sends a text message, answering history item [replyTo] when given. */
    fun sendMessage(to: Target, text: String, replyTo: Long? = null) {
        command("SendMessage", buildJsonObject {
            put("to", target(to))
            put("text", text)
            if (replyTo != null) put("reply_to", replyTo)
        })
    }

    fun playItem(conversation: Target, id: Long) {
        command("PlayItem", buildJsonObject { put("conversation", target(conversation)); put("id", id) })
    }

    fun playMissed(conversation: Target) {
        command("PlayMissed", target(conversation))
    }

    /** Marks a voice message heard, or not heard, on every device, without playing it. */
    fun markHeard(conversation: Target, id: Long, heard: Boolean) =
        command("MarkHeard", buildJsonObject { put("conversation", target(conversation)); put("id", id); put("heard", heard) })

    /** Deletes an item from this phone; [everywhere], from the server and others' devices too. */
    fun deleteItem(conversation: Target, id: Long, everywhere: Boolean) =
        command("DeleteItem", buildJsonObject { put("conversation", target(conversation)); put("id", id); put("everywhere", everywhere) })

    fun stopPlaying() {
        unit("StopPlaying")
    }

    /** Adds a reaction to an item, or takes this account's back. */
    fun react(conversation: Target, id: Long, emoji: String, on: Boolean) {
        command("React", buildJsonObject { put("conversation", target(conversation)); put("id", id); put("emoji", emoji); put("on", on) })
    }

    /** The phone is put away (true) or in use again: idle, the others see the account as away. */
    fun setIdle(idle: Boolean) {
        command("SetIdle", JsonPrimitive(idle))
    }

    /**
     * Gives the server this phone's push endpoint and keys, so it pushes while the phone is not
     * connected; the engine then watches each room it opens.
     */
    fun pushSubscribe(s: fail.terrible.dev.hermod.push.PushSubscription) {
        if (stayingFor == null || state.value.pushKey == null) return
        command("PushSubscribe", buildJsonObject { put("endpoint", s.endpoint); put("p256dh", s.p256dh); put("auth", s.auth) })
    }

    fun pushUnsubscribe() {
        unit("PushUnsubscribe")
    }

    fun setStatus(status: Status) {
        command("SetStatus", EngineEvent.json.encodeToJsonElement(Status.serializer(), status))
    }

    fun setDisplayName(name: String) {
        command("SetDisplayName", JsonPrimitive(name))
    }

    /** Asks for the account's devices; they come as [ConnectionState.devices]. */
    fun listDevices() {
        server("list_devices")
    }

    /** Logs a device of the account out for good. */
    fun forgetDevice(id: Long) {
        server("forget_device") { put("device", id) }
    }

    /** Links the new device that shows [code]. */
    fun linkDevice(code: String) {
        mutableState.update { it.copy(linkRequested = false) }
        command("LinkDevice", JsonPrimitive(code.trim()))
    }

    fun dismissLinkRequest() {
        mutableState.update { it.copy(linkRequested = false) }
    }

    /** Makes a new recovery key; its words come as [ConnectionState.recoveryWords]. */
    fun setUpRecovery() {
        unit("SetUpRecovery")
    }

    /** The recovery words were shown and closed: they are not kept. */
    fun forgetRecoveryWords() {
        mutableState.update { it.copy(recoveryWords = null) }
    }

    fun setMuted(target: Target, muted: Boolean) {
        command("SetMuted", pair(target, JsonPrimitive(muted)))
    }

    /** [target]'s volume in percent, 0 to 200, on every device while volumes are synced. */
    fun setVolume(target: Target, percent: Int) {
        command("SetVolume", pair(target, JsonPrimitive(percent)))
    }

    /** [target]'s volume on this phone only; null follows the account. */
    fun setLocalVolume(target: Target, percent: Int?) {
        command("SetLocalVolume", pair(target, JsonPrimitive(percent)))
    }

    /** Pins [target] on every device, or unpins it. The engine says what it did. */
    fun setPinned(target: Target, pinned: Boolean) {
        command("SetPinned", pair(target, JsonPrimitive(pinned)))
    }

    /** Pins [target] on this phone only, or unpins it here; null follows the account. */
    fun setLocalPinned(target: Target, pinned: Boolean?) {
        command("SetLocalPinned", pair(target, JsonPrimitive(pinned)))
    }

    /** How the lists are ordered on every device. */
    fun setSort(order: SortOrder) {
        command("SetSort", EngineEvent.json.encodeToJsonElement(SortOrder.serializer(), order))
    }

    /** How the lists are ordered on this phone; null follows the account. */
    /** Unread first: this phone's own while it keeps its own order, or else the account's. */
    fun setUnreadFirst(on: Boolean) = command("SetUnreadFirst", JsonPrimitive(on))

    fun setLocalSort(order: SortOrder?) {
        command("SetLocalSort", order?.let { EngineEvent.json.encodeToJsonElement(SortOrder.serializer(), it) } ?: JsonNull)
    }

    private fun command(name: String, body: JsonElement): Boolean = send(buildJsonObject { put(name, body) }.toString())

    private fun target(t: Target): JsonElement = EngineEvent.json.encodeToJsonElement(Target.serializer(), t)

    /** A command with nothing more to it, which serde writes as its bare name. */
    private fun unit(name: String): Boolean = send(JsonPrimitive(name).toString())

    private fun pair(t: Target, value: JsonElement): JsonElement = buildJsonArray { add(target(t)); add(value) }

    /** Sends a request to the server, as hermod-proto's `ClientMessage` with its `type`. */
    private fun server(type: String, fields: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit = {}): Boolean =
        command("Send", buildJsonObject { put("type", type); fields() })

    /** An administration request (hermod-proto's `AdminRequest`), by its `action`. */
    fun admin(action: String, fields: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit = {}) =
        server("admin") { put("action", action); fields() }

    /**
     * Changes some of the server's settings (owners only): [change] has only the values that
     * change, as hermod-proto's `SettingsChange`. Check it with [checkServerSettings] first.
     */
    fun setServerSettings(change: kotlinx.serialization.json.JsonObject) = admin("set_settings") { put("change", change) }

    /** Whether the server would take [change] to [now], as the engine checks it. */
    fun checkServerSettings(now: fail.terrible.dev.hermod.engine.ServerSettings, change: kotlinx.serialization.json.JsonObject) =
        uniffi.hermod_mobile.checkServerSettings(settingsJson.encodeToString(ServerSettings.serializer(), now), change.toString())

    /** Every field written, as the engine's `ServerSettings` needs them; no name left out as null. */
    private val settingsJson = kotlinx.serialization.json.Json { encodeDefaults = true; explicitNulls = false }

    /** Asks the server for its administration; it comes as [ConnectionState.adminState]. */
    fun adminState() = admin("state")

    fun nudge(t: Target) = command("Nudge", target(t))
    /** Only [t] is heard, a contact; null hears everyone again. Channels are disconnected instead. */
    fun solo(t: Target?) = command("Solo", t?.let(::target) ?: JsonNull)

    /** Stay a member of a channel and hear nothing from it, or connect it again. */
    fun setConnected(t: Target, connected: Boolean) =
        command("SetConnected", buildJsonArray { add(target(t)); add(JsonPrimitive(connected)) })

    fun setAllConnected(connected: Boolean) = command("SetAllConnected", JsonPrimitive(connected))

    /** A change to how the account listens: a [fail.terrible.dev.hermod.ui.ListenRules] act. */
    fun listen(act: JsonElement) = command("Listen", act)

    fun setPlayMissed(on: Boolean) = command("SetPlayMissed", JsonPrimitive(on))
    fun setReceipts(on: Boolean) = command("SetReceipts", JsonPrimitive(on))

    /** When this phone downloads missed voice messages; kept in [Phone], told the engine. */
    fun setVoiceAhead(when_: fail.terrible.dev.hermod.settings.VoiceAhead) = command(
        "SetVoiceAhead",
        buildJsonObject {
            put("when", when (when_) {
                fail.terrible.dev.hermod.settings.VoiceAhead.OFF -> "Off"
                fail.terrible.dev.hermod.settings.VoiceAhead.ON_WIFI -> "OnWifi"
                fail.terrible.dev.hermod.settings.VoiceAhead.ALWAYS -> "Always"
            })
            put("cap_mb", Phone.MOBILE_CAP_MB)
        },
    )

    private var network: ConnectivityManager.NetworkCallback? = null

    /**
     * Tells the engine whether the network is metered, now and on each change, so missed voice is
     * downloaded ahead on Wi-Fi only, or within the daily cap on mobile data. Nothing about the
     * network goes further than the engine.
     */
    private fun watchNetwork(context: Context) {
        unwatchNetwork()
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return
        command("SetMetered", JsonPrimitive(cm.isActiveNetworkMetered))
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(n: Network, caps: NetworkCapabilities) {
                command("SetMetered", JsonPrimitive(!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)))
            }
        }
        if (runCatching { cm.registerDefaultNetworkCallback(callback) }.isSuccess) {
            network = callback
            connectivity = cm
        }
    }

    private var connectivity: ConnectivityManager? = null

    private fun unwatchNetwork() {
        val callback = network ?: return
        network = null
        runCatching { connectivity?.unregisterNetworkCallback(callback) }
    }
    fun setDeafened(on: Boolean) = command("SetDeafened", JsonPrimitive(on))
    fun setVox(on: Boolean) = command("SetVox", JsonPrimitive(on))
    fun setVoiceMuted(t: Target, muted: Boolean) = command("SetVoiceMuted", pair(t, JsonPrimitive(muted)))
    fun setReadAloud(t: Target, on: Boolean?) = command("SetReadAloud", pair(t, JsonPrimitive(on)))

    /** A conversation's Keep on the server for: a contact's for both sides, a channel's as its Admin. */
    fun setRetention(t: Target, r: Retention) = command("SetRetention", pair(t, EngineEvent.json.encodeToJsonElement(Retention.serializer(), r)))

    /** Asks who can hear [t]; it comes as [ConnectionState.audience]. */
    fun whoCanHear(t: Target) {
        mutableState.update { it.copy(audience = null) }
        command("WhoCanHear", target(t))
    }

    fun remove(t: Target) = command("Remove", target(t))
    fun addChannel(name: String) = command("AddChannel", JsonPrimitive(name.trim()))
    fun addContact(who: String) = command("AddContact", JsonPrimitive(who.trim()))
    fun declineContact(who: String) = command("DeclineContact", JsonPrimitive(who))
    fun acceptInvitation(id: String) = command("AcceptInvitation", JsonPrimitive(id))
    fun declineInvitation(id: String) = command("DeclineInvitation", JsonPrimitive(id))
    fun setAutoJoin(on: Boolean) = command("SetAutoJoin", JsonPrimitive(on))
    fun inviteToChannel(channel: String, who: String) =
        command("InviteToChannel", buildJsonObject { put("channel", channel); put("who", who.trim()) })

    /** Joins by a channel link or server invitation link, as pasted or scanned. */
    fun joinLink(text: String) = command("JoinLink", JsonPrimitive(text.trim()))

    /** Asks for a channel's link; it comes as [ConnectionState.channelLink]. */
    fun channelLink(channel: String) {
        mutableState.update { it.copy(channelLink = null) }
        command("ChannelLink", JsonPrimitive(channel))
    }

    fun forgetChannelLink() = mutableState.update { it.copy(channelLink = null) }

    /**
     * Makes a channel: [inviteOnly] for one only those invited can join, with its first [rules]
     * (the engine's `Moderate`, as JSON) and the people to [invite].
     */
    /** A new invite link to [channel] on [terms] (a [fail.terrible.dev.hermod.ui.LinkTerms]'s JSON). */
    fun createChannelLink(channel: String, terms: JsonElement) {
        mutableState.update { it.copy(channelLink = null) }
        command("CreateChannelLink", buildJsonObject { put("channel", channel); put("terms", terms) })
    }

    /** Asks for a channel's open invite links; admins and owners get everyone's. */
    fun channelLinks(channel: String) = command("ChannelLinks", JsonPrimitive(channel))

    fun revokeChannelLink(channel: String, link: Long) =
        command("RevokeChannelLink", buildJsonObject { put("channel", channel); put("link", link) })

    /** Revokes every invite link to [channel]: admins and owners. */
    fun revokeChannelLinks(channel: String) = command("RevokeChannelLinks", JsonPrimitive(channel))

    /** Asks for a server's public list: [domain] null for this account's own. */
    fun publicChannels(domain: String?) = command("PublicChannels", domain?.trim()?.let(::JsonPrimitive) ?: JsonNull)

    /** Asks to join an invite-only channel on a public list. */
    fun askToJoin(channel: String) = command("AskToJoin", JsonPrimitive(channel))

    /** Asks who waits to join [channel]: its admins and owners. */
    fun joinRequests(channel: String) = command("JoinRequests", JsonPrimitive(channel))

    fun answerJoinRequest(channel: String, who: String, letIn: Boolean) = command("AnswerJoinRequest", buildJsonObject {
        put("channel", channel)
        put("who", who)
        put("let_in", letIn)
    })

    /** A link opened, pasted or typed: the engine asks before using it, or says why it can't. Never logged. */
    fun askJoinLink(link: String) = command("AskJoinLink", JsonPrimitive(link.trim()))

    /** A link opened from elsewhere: asked about now if logged in, else once logged in. Kept in memory only. */
    @Volatile private var heldLink: String? = null

    fun askJoinLinkWhenIn(link: String) {
        if (state.value.phase == ConnectionState.Phase.CONNECTED) askJoinLink(link) else heldLink = link
    }

    /** A new contact link on [terms]; it comes once as [ConnectionState.contactLink]. */
    fun createContactLink(terms: JsonElement) {
        mutableState.update { it.copy(contactLink = null) }
        command("ContactLink", buildJsonObject { put("Create", terms) })
    }

    fun forgetContactLink() = mutableState.update { it.copy(contactLink = null) }

    fun contactLinks() = command("ContactLink", JsonPrimitive("List"))

    fun revokeContactLink(id: Long) = command("ContactLink", buildJsonObject { put("Revoke", id) })

    fun revokeContactLinks() = command("ContactLink", JsonPrimitive("RevokeAll"))

    /** As an owner: a ticket that pairs one other server with this one, lasting [minutes] (1 to 1440). */
    fun pairTicket(minutes: Int) {
        mutableState.update { it.copy(pairTicket = null) }
        command("PairTicket", buildJsonObject { put("minutes", minutes) })
    }

    fun forgetPairTicket() = mutableState.update { it.copy(pairTicket = null) }

    /**
     * Makes this account local to its server, or lets it reach other servers again. If it's in
     * channels other servers reach, the engine shows which to keep and which to leave.
     * Confirmation returns the reviewed command unchanged.
     */
    fun setLocalAccount(on: Boolean) =
        command("SetLocalAccount", buildJsonObject { put("on", on) })

    /** Asks how many channels of each kind the account may create; the answer is [ConnectionState.channelLimits]. */
    fun channelLimits() = send("\"ChannelLimits\"")

    /** This account's own name for a channel, said before its real one; null takes it away. */
    fun setNickname(channel: String, nickname: String?) = command("SetNickname", buildJsonObject {
        put("channel", channel)
        put("nickname", nickname?.trim()?.ifEmpty { null }?.let(::JsonPrimitive) ?: JsonNull)
    })

    /** Creates a channel: [open] reaches other servers too (`#Name@domain`), else it's on this one only. */
    fun newChannel(name: String, inviteOnly: Boolean, open: Boolean, rules: List<JsonElement>, invite: List<String>) =
        command("NewChannel", buildJsonObject {
            put("name", name.trim())
            put("invite_only", inviteOnly)
            put("open", open)
            if (rules.isNotEmpty()) put("rules", JsonArray(rules))
            if (invite.isNotEmpty()) put("invite", buildJsonArray { invite.forEach { add(it) } })
        })

    /** A channel admin's command: [what] is the engine's `Moderate`, such as `{"Kick":"kim"}` or `"Show"`. */
    fun moderate(channel: String, what: JsonElement) =
        command("Moderate", buildJsonObject { put("channel", channel); put("what", what) })

    /** Asks for a channel's staff and rules; they come in [ConnectionState.channelStaff]. */
    fun channelStaff(channel: String) = command("ChannelStaff", JsonPrimitive(channel))

    /** Puts [who] on [channel]'s staff at [level], or takes them off it with null. */
    fun setChannelStaff(channel: String, who: String, level: Role?) = moderate(
        channel,
        buildJsonObject { put("Staff", buildJsonArray { add(who); add(level?.let { JsonPrimitive(it.word) } ?: JsonNull) }) },
    )

    /** Deletes a channel for everyone: its owners only. */
    fun deleteChannel(channel: String) = moderate(channel, JsonPrimitive("Close"))

    /**
     * Tells the server's moderators about [who], in [conversation] if it happened in one, with
     * what was said copied as plain text in [quoted]: an item's line, never the signed message.
     */
    /** Asks for a report as it would be sent ([ConnectionState.reportReview]); nothing is sent. */
    fun reviewReport(request: JsonObject) {
        mutableState.update { it.copy(reportReview = null) }
        command("ReportReview", request)
    }

    /** Sends a report read in review: to this server's staff, and where it says. */
    fun sendReport(request: JsonObject) {
        mutableState.update { it.copy(reportReview = null) }
        command("Report", request)
    }

    fun forgetReportReview() = mutableState.update { it.copy(reportReview = null) }

    /** Lists the report drafts, reviews one again, or deletes one: `"list"`, `{"review":n}`, `{"delete":n}`. */
    fun reportDrafts(act: JsonElement) = command("ReportDrafts", act)

    fun sentReports() = unit("SentReports")

    /** Takes back sent report [number] (1 for the first listed) while the staff haven't resolved it. */
    fun withdrawReport(number: Int) = command("WithdrawReport", JsonPrimitive(number))

    /** Blocks or unblocks a person by address, or everyone on a server by its domain. They aren't told. */
    fun block(person: String?, domain: String?, on: Boolean = true) = command(if (on) "Block" else "Unblock", buildJsonObject {
        if (person != null) put("person", person.trim()) else put("domain", domain.orEmpty().trim().removePrefix("@"))
    })

    /** Whose contact requests and channel invites reach the account: anyone, server or contacts. */
    fun setInvitesFrom(from: String) = command("SetInvitesFrom", JsonPrimitive(from))

    /** As server staff: warn, suspend, keep out of public channels, or undo that. [act] as hermod-core's `AccountAct`. */
    fun staffAccount(who: String, act: JsonElement) =
        command("StaffAccount", buildJsonObject { put("who", who.trim()); put("act", act) })

    fun listedChannel(channel: ServerChannel, action: JsonElement) {
        command("ListedChannel", buildJsonObject {
            put("reference", channel.reference)
            put("revision", channel.revision)
            put("action", action)
        })
        serverChannels()
    }

    fun memberLimit(channel: ServerChannel, most: Int?) {
        command("LimitChannel", buildJsonObject {
            put("reference", channel.reference)
            put("revision", channel.revision)
            most?.let { put("most", it) }
        })
        serverChannels()
    }

    /** As a channel's staff: the reports members sent it, kept here. `"list"`, `{"show":n}`, `{"delete":n}`. */
    fun channelReports(channel: String, act: JsonElement) =
        command("ChannelReports", buildJsonObject { put("channel", channel); put("act", act) })

    /** A staff action on report [number] (this device's number for it): show, delete, forward or resolve. */
    fun staffReport(number: Int, act: JsonElement) = command("StaffReport", buildJsonObject {
        put("number", number)
        put("act", act)
    })

    fun serverChannels() {
        mutableState.update { it.copy(serverChannels = null) }
        admin("public_channels")
    }

    fun readReport(number: Int) {
        mutableState.update { it.copy(requestedReport = number, openedReport = null) }
        staffReport(number, JsonPrimitive("show"))
    }

    fun clearReport() {
        mutableState.update { it.copy(requestedReport = null, openedReport = null) }
    }

    fun caseChannel(number: Int, action: JsonElement) {
        val opened = mutableState.value.openedReport ?: return
        if (opened.number != number || opened.detail.revision == null) return
        clearReport()
        staffReport(number, buildJsonObject { put("channel", action) })
    }

    /** Gives [who] a place on the server's staff, or with null takes it away: owners only. */
    fun setServerRole(who: String, role: Role?) = admin("set_role") { put("name", who); role?.let { put("role", it.word) } }

    /**
     * Asks for safety words: a contact's by name, or a channel member's by address. They come as
     * [ConnectionState.safetyWords].
     */
    fun safetyWords(contact: String) {
        mutableState.update { it.copy(safetyWords = null) }
        command("SafetyWords", JsonPrimitive(contact))
    }

    fun forgetSafetyWords() = mutableState.update { it.copy(safetyWords = null) }
    fun setVerified(contact: String, verified: Boolean) =
        command("SetVerified", buildJsonArray { add(contact); add(verified) })
    fun acceptKeys(contact: String) = command("AcceptKeys", JsonPrimitive(contact))

    /** Deletes a conversation's history on this phone, or all of it with null. */
    fun clearHistory(t: Target?) = command("ClearHistory", t?.let(::target) ?: JsonNull)

    /** Keep my history for: [keep] is a choice's JSON from `keep_choices`. [ConnectionState.keep] answers. */
    fun setKeep(keep: String) = command("SetKeep", kotlinx.serialization.json.Json.parseToJsonElement(keep))

    /** Says a conversation's Keep on the server for changed: "Kim: Keep on the server for is now a week of messages, a day of voice." */
    private fun keepChanged(s: ConnectionState, conversation: Target, retention: Retention) {
        val c = appContext ?: return
        val name = fail.terrible.dev.hermod.ui.conversationName(c.resources, s, conversation)
        val words = uniffi.hermod_mobile.keepWords(retentionJson(retention), false).replaceFirstChar { it.lowercase() }
        say(c.getString(fail.terrible.dev.hermod.R.string.keep_changed_of, name, words))
    }

    /** History on this device: how much the engine keeps of each conversation, and in all. */
    fun historyLimits(p: fail.terrible.dev.hermod.settings.PhoneSettings) = command("HistoryLimits", buildJsonObject {
        put("texts", p.historyMessages)
        put("turns", p.historyVoiceMessages)
        put("total_bytes", p.historyMegabytes.toLong() shl 20)
    })

    /** A retention as the engine's JSON, for `keep_choices` and `keep_words`. */
    fun retentionJson(r: Retention): String = EngineEvent.json.encodeToString(Retention.serializer(), r)

    /** Asks for the message of the day; it comes as [ConnectionState.motd]. */
    fun motd() = unit("Motd")


    /** Changes the account's password. Both go straight to the engine and are never kept. */
    fun changePassword(current: String, new: String) =
        command("ChangePassword", buildJsonObject { put("current", current); put("new", new) })

    /** Server invitations: make one, for [uses] people within [days] (null for the server's limits). */
    fun createInvite(uses: Int?, days: Int?) = server("invite") {
        put("request", buildJsonObject {
            put("action", "create")
            uses?.let { put("uses", it) }
            days?.let { put("days", it) }
        })
    }

    fun listInvites() = server("invite") { put("request", buildJsonObject { put("action", "list") }) }
    fun revokeInvite(id: Long) = server("invite") { put("request", buildJsonObject { put("action", "revoke"); put("id", id) }) }

    /** The new invitation was shown and closed: its code is not kept. */
    fun forgetNewInvite() = mutableState.update { it.copy(newInvite = null) }

    /** Asks the server for a one-time login for another device; it comes as [ConnectionState.loginLink]. */
    fun askLoginLink() = server("login_link") {}

    /** The login link was shown and closed: gone from memory. */
    fun forgetLoginLink() = mutableState.update { it.copy(loginLink = null) }

    /**
     * Ends the session and closes Hermod: the service stops, and it stays logged in, to
     * connect again when opened.
     */
    fun exit(context: Context) {
        val address = state.value.address
        stop()
        mutableState.value = ConnectionState(address = address)
        synchronized(this) { speaker?.shutdown(); speaker = null }
        runCatching { context.stopService(android.content.Intent(context, KeepAliveService::class.java)) }
    }

    /** The code a second factor asked for. */
    fun secondFactor(code: String) {
        command("SecondFactor", JsonPrimitive(code.trim()))
        mutableState.update { it.copy(phase = ConnectionState.Phase.CONNECTING, secondFactorProblem = null) }
    }

    /** Ends the session. With [forget], this phone no longer stays logged in to the address. */
    fun logOut(forget: Boolean) {
        val address = state.value.address
        // The server forgets this phone's push endpoint too, before the session ends: nothing
        // more is pushed here for an account no longer logged in.
        if (forget) {
            appContext?.let { fail.terrible.dev.hermod.push.Push.setEnabled(it, false) }
            server("end_login")
        }
        stop()
        synchronized(this) { speaker?.shutdown(); speaker = null }
        if (forget && address.isNotEmpty()) {
            uniffi.hermod_mobile.forgetSavedLogin(address)
            appContext?.let { noteStays(it, false) }
        }
        mutableState.value = ConnectionState(address = address)
    }

    /** Under the same lock as [handle] and [start], so an old session's events never touch a new one. */
    @Synchronized
    private fun stop() {
        generation++
        mutableQuestions.value = emptyList()
        mutableLeaving.value = null
        unwatchNetwork()
        session?.let { runCatching { it.stop() }; it.destroy() }
        session = null
    }

    /** The phone's name as its owner set it, for the account's device list. */
    private fun deviceName(context: Context): String =
        Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)?.takeIf { it.isNotBlank() }
            ?: Build.MODEL

    @Synchronized
    private fun handle(from: Int, event: EngineEvent) {
        if (from != generation) return
        // What the event does besides the state: run once the state is set, not inside update,
        // which runs its block again when another change got in first.
        var effects = mutableListOf<() -> Unit>()
        fun later(effect: () -> Unit) { effects.add(effect) }
        mutableState.update { s ->
            effects = mutableListOf()
            when (event) {
                is EngineEvent.Connected -> s.clearStaff().also {
                    heldLink?.let { link -> heldLink = null; later { askJoinLink(link) } }
                    // Logged in, staying logged in: the saved login is made.
                    later { stayingFor?.let { a -> appContext?.let { c -> if (lastLogin(c).first == a) noteStays(c, true) } } }
                }.copy(
                    phase = ConnectionState.Phase.CONNECTED,
                    address = event.address,
                    ended = null,
                    server = event.server,
                    web = event.web,
                    role = event.role,
                )
                is EngineEvent.AdminChanged -> s.clearStaff().copy(role = event.role).also {
                    later { mutableQuestions.value = mutableQuestions.value.filterNot { it is EngineEvent.StaffClosure } }
                }
                is EngineEvent.ServerChannels -> if (s.role == null) s else s.copy(serverChannels = event.channels)
                is EngineEvent.CaseDetail -> s.openReport(event)
                is EngineEvent.ChannelStaff -> s.copy(channelStaff = s.channelStaff + (event.channel to event))
                is EngineEvent.Admin -> if (s.role == null) s else s.copy(
                    adminState = event.state,
                    openedReport = s.openedReport?.takeIf { it.detail.summary in event.state.reports },
                )
                is EngineEvent.ChannelLimits -> s.copy(channelLimits = event.limits)
                is EngineEvent.LocalAccount -> s.copy(localAccount = event.on, localLocked = event.locked)
                is EngineEvent.Question -> s.also { later { mutableQuestions.value += event } }
                is EngineEvent.Leaving -> s.also { mutableLeaving.value = event.info }
                is EngineEvent.Invitations -> s.copy(invitations = event.waiting, autoJoin = event.autoJoin, invitesFrom = event.from)
                is EngineEvent.Blocked -> s.copy(blockedPeople = event.people, blockedDomains = event.domains)
                is EngineEvent.ReportReview -> s.copy(reportReview = event)
                is EngineEvent.ReportDrafts -> s.copy(reportDrafts = event.drafts)
                is EngineEvent.SentReports -> s.copy(sentReports = event)
                is EngineEvent.ChannelReports -> s.copy(channelReports = s.channelReports + (event.channel to event.reports))
                is EngineEvent.ContactRequests -> s.copy(contactRequests = event.waiting)
                is EngineEvent.Deafened -> s.copy(deafened = event.on)
                is EngineEvent.Vox -> s.copy(vox = event.on)
                is EngineEvent.ServerName -> s.copy(serverName = event.name)
                is EngineEvent.VoiceInput -> s.copy(voiceInput = event.limits)
                is EngineEvent.ServerTalkLimit -> s.copy(serverTalk = event.seconds)
                is EngineEvent.Audience -> s.copy(audience = event.audience)
                is EngineEvent.ChannelLink -> s.copy(channelLink = ConnectionState.ChannelLinkInfo(event.channel, event.link, event.private, event.about, event.appLink))
                is EngineEvent.ChannelLinks -> s.copy(channelLinks = s.channelLinks + (event.channel to event))
                is EngineEvent.PublicChannels -> s.copy(publicList = event)
                is EngineEvent.JoinRequests -> s.copy(joinRequests = s.joinRequests + (event.channel to event))
                is EngineEvent.ContactLink -> s.copy(contactLink = ConnectionState.ContactLinkInfo(event.link, event.about))
                is EngineEvent.ContactLinks -> s.copy(contactLinks = event)
                is EngineEvent.PairTicket -> s.copy(pairTicket = ConnectionState.ContactLinkInfo(event.ticket, event.about))
                is EngineEvent.SafetyWords -> s.copy(safetyWords = ConnectionState.SafetyWordsInfo(event.contact, event.rows))
                is EngineEvent.Motd -> s.copy(motd = event.text.orEmpty())
                is EngineEvent.Invites -> s.copy(invites = event.invites)
                is EngineEvent.InviteCreated -> s.copy(newInvite = ConnectionState.NewInvite(event.code, event.link))
                is EngineEvent.RetentionOf -> s.copy(retention = s.retention + (event.conversation to event.retention)).also {
                    // Said only when it just changed, not each time a conversation opens.
                    if (event.changed) later { keepChanged(s, event.conversation, event.retention) }
                }
                is EngineEvent.Keep -> s.copy(keep = event).also {
                    // Said on every device of the account, when one of them changed it.
                    if (event.changed) later { say(uniffi.hermod_mobile.keepWords(retentionJson(event.keep), true)) }
                }
                // The engine says nothing of its own: every app says these words.
                EngineEvent.PasswordChanged -> s.also { later { say(uniffi.hermod_mobile.passwordChangedWords()) } }
                EngineEvent.Reconnecting -> s.clearStaff().copy(
                    voiceInput = null,
                    phase = ConnectionState.Phase.RECONNECTING, requestedTalk = null, talking = false, talkingTo = null,
                    mail = s.mail.cancelChange(),
                ).also {
                    later { mutableQuestions.value = mutableQuestions.value.filterNot { it is EngineEvent.StaffClosure } }
                }
                is EngineEvent.Lists -> s.copy(channels = event.channels, contacts = event.contacts)
                is EngineEvent.Missed -> s.copy(missed = event.counts).also { if (cleared(s, it)) later(::cancelMessages) }
                is EngineEvent.Unread -> s.copy(unread = event.counts).also { if (cleared(s, it)) later(::cancelMessages) }
                is EngineEvent.MailPrompt -> s.copy(mail = s.mail.copy(prompt = event))
                is EngineEvent.Email -> s.copy(mail = s.mail.receive(event.reply)).also {
                    if (event.reply.event == "changed") later {
                        appContext?.let { c -> say(c.getString(fail.terrible.dev.hermod.R.string.mail_changed)) }
                    }
                }
                is EngineEvent.SecondFactorNeeded -> s.copy(
                    phase = ConnectionState.Phase.SECOND_FACTOR,
                    totp = event.totp,
                    secondFactorProblem = event.problem,
                )
                is EngineEvent.NeedsLink -> s.copy(linkCode = event.code)
                EngineEvent.Linked -> s.copy(linkCode = null)
                is EngineEvent.Say -> s.also { later { say(event.text) } }
                is EngineEvent.Warning -> s.copy(warning = event.text).also { later { say(event.text) } }
                is EngineEvent.Notify -> s.also { later { appContext?.let { Notifications.notify(it, event.title, event.body) } } }
                is EngineEvent.Talking -> s.answerTalk(event)
                is EngineEvent.History -> if (event.conversation == s.open) s.copy(history = event.items) else s
                is EngineEvent.Item -> {
                    if (event.live && !event.item.own) {
                        later {
                            messageCame(from, s, event.conversation, event.item)
                            alert()
                        }
                    }
                    val history = if (event.conversation == s.open) place(s.history, event.item) else s.history
                    s.copy(history = history)
                }
                is EngineEvent.ItemRemoved ->
                    if (event.conversation == s.open) s.copy(history = s.history.filterNot { it.id == event.id }) else s
                is EngineEvent.Sort -> s.copy(sortAccount = event.account, sortHere = event.here, unreadFirst = event.unreadFirst)
                is EngineEvent.OwnStatus -> s.copy(status = event.status)
                is EngineEvent.OwnProfile -> s.copy(displayName = event.displayName)
                is EngineEvent.Devices -> s.copy(devices = event.devices)
                is EngineEvent.RecoveryKey -> s.copy(recoveryWords = event.words)
                is EngineEvent.LoginLink -> s.copy(loginLink = ConnectionState.LoginLinkInfo(event.link, (event.seconds + 59) / 60))
                is EngineEvent.LinkRequested -> s.copy(linkRequested = true)
                is EngineEvent.PushKey -> s.copy(pushKey = event.key).also {
                    // Only a saved login can subscribe for background wake-ups.
                    if (stayingFor != null) {
                        later { appContext?.let { c -> fail.terrible.dev.hermod.push.Push.keyCame(c, event.key) } }
                    }
                }
                is EngineEvent.TalkTargets -> s.copy(selected = event.selected, held = event.held)
                is EngineEvent.Listening -> s.copy(listening = event.listening)
                is EngineEvent.PlayMissed -> s.copy(playMissed = event.on)
                is EngineEvent.Receipts -> s.copy(readReceipts = event.on)
                is EngineEvent.Closed -> {
                    later { session = null }
                    ConnectionState(address = s.address, ended = event.reason)
                }
                else -> s
            }
        }
        effects.forEach { it() }
    }

    /**
     * A message came: read aloud, as the desktop does, unless its conversation is muted or set not
     * to be read, or, when only the open one is read, it is not open. The phone's settings say
     * where a conversation does not.
     */
    private fun messageCame(sessionId: Int, s: ConnectionState, conversation: Target, item: HistoryItem) {
        val said = item.announcement ?: return
        val (muted, readAloud) = s.find(conversation)?.let { it.muted to it.readAloud } ?: (false to null)
        val p = Phone.settings.value
        if (muted || !(readAloud ?: p.readMessages)) return
        if (p.readFrom == ReadFrom.OPEN && conversation != s.open) return
        val id = item.id
        say(said, conversation.toJson()) {
            // A TTS callback can outlive the engine that supplied the item.
            alertScope.launch {
                synchronized(this@Connection) {
                    if (generation == sessionId) {
                        command("ReadItem", buildJsonObject {
                            put("conversation", target(conversation))
                            put("id", id)
                        })
                    }
                }
            }
        }
    }

    /** Whether nothing waits any more, read or heard here or on another device. */
    private fun cleared(before: ConnectionState, after: ConnectionState): Boolean =
        Waiting.cleared(Waiting.total(before.missed, before.unread), Waiting.total(after.missed, after.unread))

    /** The message notifications go: what they were for was read or heard. */
    private fun cancelMessages() {
        appContext?.let { Notifications.cancelMessages(it) }
    }

    /**
     * A new message or voice message while Hermod is on screen, for those who cannot hear its
     * sound: [alerts] tells the screen to flash, and the camera light blinks, as chosen.
     */
    private fun alert() {
        if (!Notifications.shown) return
        val p = Phone.settings.value
        if (p.flashScreen) mutableAlerts.tryEmit(Unit)
        val c = appContext ?: return
        if (p.cameraLight) alertScope.launch { blinkCameraLight(c) }
    }

    private val mutableAlerts = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val alertScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Each new message or voice message the screen should flash for. */
    val alerts: SharedFlow<Unit> = mutableAlerts.asSharedFlow()

    private var speaker: TtsSpeaker? = null

    /** Said by the screen reader, or by text-to-speech when chosen and it can speak. */
    private fun say(text: String, from: String? = null, done: (() -> Unit)? = null) {
        val c = appContext ?: return
        if (Phone.settings.value.speakWith == SpeakWith.TTS) {
            val tts = synchronized(this) { speaker ?: TtsSpeaker(c).also { speaker = it } }
            if (tts.speak(text, from, done)) return
        }
        c.tellScreenReader(text)
    }

    private class Events(private val generation: Int) : EventSink {
        override fun event(json: String) {
            val event = runCatching { EngineEvent.parse(json) }.getOrElse {
                Log.w(TAG, "an event the app cannot read: ${it.javaClass.simpleName}") // Not its text: it may quote secrets.
                return
            }
            handle(generation, event)
        }
    }
}

/** A release can arrive after the next press for a different conversation. */
internal fun ConnectionState.answerTalk(event: EngineEvent.Talking) = copy(
    talking = event.on,
    talkingTo = event.to.takeIf { event.on },
    requestedTalk = requestedTalk?.takeIf { !event.on && event.to != null && event.to != it },
)

/** No reviewed form or evidence crosses an account, role or connection change. */
internal fun ConnectionState.clearStaff() = copy(
    role = null, adminState = null, serverChannels = null, requestedReport = null, openedReport = null,
)

internal fun ConnectionState.openReport(event: EngineEvent.CaseDetail): ConnectionState {
    if (role == null || requestedReport != event.number) return this
    return copy(requestedReport = null, openedReport = event)
}
