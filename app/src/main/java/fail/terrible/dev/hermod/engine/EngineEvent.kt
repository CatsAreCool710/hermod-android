// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.engine

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * The engine's events, as the control socket's JSON (hermod-core's `Event`): a bare string for
 * those without fields, such as `"Reconnecting"`, else `{"Name": fields}`. Only what the app shows
 * so far is read; the rest arrive as [Other], by name.
 */
sealed interface EngineEvent {
    data class Connected(
        val name: String,
        val address: String,
        val server: String,
        val resumed: Boolean,
        /** This account's place on the server's staff, if any. */
        val role: Role? = null,
        val web: Boolean = true,
    ) : EngineEvent
    /** This account's place on the server's staff changed. */
    data class AdminChanged(val role: Role?) : EngineEvent
    /** The server's channels, for its staff. */
    data class ServerChannels(val channels: List<ServerChannel>) : EngineEvent
    /** Evidence is a separate response, scoped to one read. */
    @Serializable
    data class CaseDetail(val number: Int, val detail: Evidence) : EngineEvent
    /** A channel's staff, owners first, and its rules in words. */
    data class ChannelStaff(val channel: String, val staff: List<StaffMember>, val summary: String) : EngineEvent
    /** The server's administration, for its admins. */
    data class Admin(val state: AdminState) : EngineEvent
    /** Channel invitations waiting for an answer, and whether contacts' invitations are taken at once. */
    /** [from]: whose contact requests and channel invites reach the account (anyone, server, contacts). */
    data class Invitations(val waiting: List<Invitation>, val autoJoin: Boolean, val from: String = "anyone") : EngineEvent
    /** The people and servers the account takes no requests or invites from. */
    data class Blocked(val people: List<String>, val domains: List<String>) : EngineEvent
    /** A report as it would be sent, in words, to read before sending. */
    data class ReportReview(val request: JsonObject, val text: String) : EngineEvent
    /** The reports not sent, which this device keeps as drafts. */
    data class ReportDrafts(val drafts: List<ReportDraft>, val asked: Boolean) : EngineEvent
    /** The reports this account sent, newest first, with a line for each. */
    data class SentReports(val count: Int, val lines: List<String>) : EngineEvent
    /** The reports this device keeps for a channel's staff. */
    data class ChannelReports(val channel: String, val reports: List<ChannelReport>) : EngineEvent
    /** People asking to add this account as a contact. */
    data class ContactRequests(val waiting: List<ContactRequest>) : EngineEvent
    data class Deafened(val on: Boolean) : EngineEvent
    /** Voice activity is on or off: on login and on every change. */
    data class Vox(val on: Boolean) : EngineEvent
    /** What the server is called, if anything: at login and when its owners change it. */
    data class ServerName(val name: String?) : EngineEvent
    /** Who can hear a conversation, as asked for. */
    data class Audience(val audience: AudienceInfo) : EngineEvent
    /** A channel's link, to share. */
    /** A new invite link to a channel, once: it can't be shown again. Never logged. */
    class ChannelLink(val channel: String, val link: String, val private: Boolean, val about: String = "", val appLink: String? = null) : EngineEvent {
        override fun toString() = "ChannelLink($channel)"
    }
    /** A channel's open invite links, and the lines that say them. */
    data class ChannelLinks(val channel: String, val links: List<TicketInfo>, val lines: List<String>) : EngineEvent
    /** A server's public list ([domain] null for the account's own). */
    data class PublicChannels(val domain: String?, val channels: List<ListedChannel>, val lines: List<String>) : EngineEvent
    /** Who asks to join a channel this account helps run; [asked] when it answers a request for them. */
    data class JoinRequests(val channel: String, val waiting: List<JoinRequest>, val lines: List<String>, val asked: Boolean) : EngineEvent
    /** A new pairing ticket for the server, once. Never logged. */
    class PairTicket(val ticket: String, val about: String) : EngineEvent {
        override fun toString() = "PairTicket"
    }
    /** A new contact link, once. Never logged. */
    class ContactLink(val link: String, val about: String) : EngineEvent {
        override fun toString() = "ContactLink"
    }
    /** The account's open contact links, and the lines that say them. */
    data class ContactLinks(val links: List<TicketInfo>, val lines: List<String>) : EngineEvent
    /** Safety words to compare: a contact's, or with [member] a channel member's, by address. */
    data class SafetyWords(val contact: String, val rows: List<SafetyRow>, val member: Boolean = false) : EngineEvent
    /** The server's message of the day, or none. */
    data class Motd(val text: String?) : EngineEvent
    /** The server invitations this account made. */
    data class Invites(val invites: List<InviteInfo>) : EngineEvent
    /** A new server invitation: its code and link. Never logged. */
    class InviteCreated(val invite: InviteInfo, val code: String, val link: String) : EngineEvent {
        override fun toString() = "InviteCreated(${invite.id})"
    }
    data object PasswordChanged : EngineEvent
    /** Keep on the server for: [keep] as asked, within the server's [most]; [changed] when a device just changed it. */
    data class Keep(val keep: Retention, val most: Retention, val changed: Boolean) : EngineEvent
    /** How long the server keeps a conversation's history; [changed] when it just changed, to be said. */
    data class RetentionOf(val conversation: Target, val retention: Retention, val changed: Boolean = false) : EngineEvent
    data object Reconnecting : EngineEvent
    data class Lists(val channels: List<Channel>, val contacts: List<Contact>) : EngineEvent
    data class Missed(val counts: Map<Target, Int>) : EngineEvent
    /** Messages not yet read on any of the account's devices, per conversation. */
    data class Unread(val counts: Map<Target, Int>) : EngineEvent
    data class LoginRefused(val refusal: String) : EngineEvent
    data class MailPrompt(val step: String, val detail: String = "") : EngineEvent
    class Email(val reply: MailReply) : EngineEvent
    data class SecondFactorNeeded(val totp: Boolean, val problem: String?) : EngineEvent
    /** The code to link this device with. Never logged. */
    class NeedsLink(val code: String) : EngineEvent {
        override fun toString() = "NeedsLink"
    }
    data object Linked : EngineEvent
    data class SignupPending(val address: String) : EngineEvent
    data class Say(val text: String) : EngineEvent
    data class Warning(val text: String) : EngineEvent
    data class Closed(val reason: String) : EngineEvent
    /** Worth a notification while Hermod isn't in front: a message, reaction, nudge or request. */
    data class Notify(val title: String, val body: String) : EngineEvent
    /** A turn of ours started ([on]) or ended, in [to]. */
    data class Talking(val on: Boolean, val to: Target?) : EngineEvent
    /** An item of a conversation's history came or changed; [live] when a message just came. */
    data class Item(val conversation: Target, val item: HistoryItem, val live: Boolean) : EngineEvent
    /** A conversation's history on this device, oldest first. */
    data class History(val conversation: Target, val items: List<HistoryItem>) : EngineEvent
    data class ItemRemoved(val conversation: Target, val id: Long) : EngineEvent
    /** How the lists are ordered: the account's order, and this device's own, which counts when set. */
    data class Sort(val account: SortOrder, val here: SortOrder?, val unreadFirst: Boolean = false) : EngineEvent
    /** The conversation chosen to talk to, as the engine keeps it. */
    /** [held]: the channel the push-to-talk key talks to now, in place of [selected], while scanning or talking back. */
    data class TalkTargets(val selected: Target?, val lastHeard: Target?, val held: Target? = null) : EngineEvent
    /** How the account listens to its channels; channels as the lists name them. */
    data class Listening(val listening: ListeningInfo) : EngineEvent
    /** Whether missed voice from contacts plays by itself on coming back. */
    data class PlayMissed(val on: Boolean) : EngineEvent
    /** Whether read receipts are on: the account's, on every device. */
    data class Receipts(val on: Boolean) : EngineEvent
    /** Our own status and display name, as set here or on another of our devices. */
    data class OwnStatus(val status: Status) : EngineEvent
    data class OwnProfile(val displayName: String) : EngineEvent
    /** The account's devices that stay logged in, newest first. */
    data class Devices(val devices: List<Device>) : EngineEvent
    /** A new recovery key's words, to show once. Never logged, never copied. */
    /** A one-time login for another device, for [seconds]: a secret, never logged. */
    class LoginLink(val link: String, val seconds: Int) : EngineEvent {
        override fun toString() = "LoginLink"
    }

    class RecoveryKey(val words: String) : EngineEvent {
        override fun toString() = "RecoveryKey"
    }
    /** A new device of the account waits to be linked: ask for its code. */
    data object LinkRequested : EngineEvent
    /** The server's VAPID key for pushes, after each welcome; null when it sends none. */
    data class PushKey(val key: String?) : EngineEvent
    /** The server's talk time limit in seconds, at login: a new channel offers nothing longer. */
    data class ServerTalkLimit(val seconds: Int) : EngineEvent
    data class VoiceInput(val limits: String) : EngineEvent
    /** Whether the account is local to its server, and whether the admins set it. */
    data class LocalAccount(val on: Boolean, val locked: Boolean, val domain: String) : EngineEvent
    /** Actions are local to this login. Never include their contents in a log. */
    sealed class Question(val question: String) : EngineEvent {
        final override fun toString() = if (this is Confirm) "Confirm" else "Question"
    }
    class Confirm(question: String, val command: String) : Question(question)
    class OwnershipOffered(val channel: String, val number: Long, text: String) : Question(text)
    class StaffClosure(val number: Long, question: String) : Question(question)
    class AccountReview(val number: Long, question: String) : Question(question)
    class EraseCopy(val number: Long, question: String) : Question(question)
    /** How many channels of each kind the account may create, and the lines that say so. */
    data class ChannelLimits(val limits: ChannelLimitsInfo) : EngineEvent
    /** What leaving a channel means (hermod-core's `Event::Leaving`), to ask about first. */
    data class Leaving(val info: LeaveInfo) : EngineEvent
    data class Other(val name: String) : EngineEvent

    companion object {
        internal val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): EngineEvent {
            val element = json.parseToJsonElement(text)
            if (element is JsonPrimitive) {
                return when (val name = element.content) {
                    "Reconnecting" -> Reconnecting
                    "Linked" -> Linked
                    "LinkRequested" -> LinkRequested
                    "PasswordChanged" -> PasswordChanged
                    else -> Other(name)
                }
            }
            val (name, body) = (element as JsonObject).entries.single()
            return when (name) {
                "Connected" -> json.decodeFromJsonElement<ConnectedBody>(body)
                    .let { Connected(it.name, it.address, it.server, it.resumed, it.role, it.web) }
                "AdminChanged" -> AdminChanged(json.decodeFromJsonElement<AdminChangedBody>(body).role)
                "CaseDetail" -> json.decodeFromJsonElement<CaseDetail>(body)
                "ServerChannels" -> ServerChannels(json.decodeFromJsonElement<List<ServerChannel>>(body))
                "ChannelStaff" -> json.decodeFromJsonElement<ChannelStaffBody>(body).let { ChannelStaff(it.channel, it.staff, it.summary) }
                "Admin" -> Admin(json.decodeFromJsonElement<AdminState>(body))
                "Invitations" -> json.decodeFromJsonElement<InvitationsBody>(body).let { Invitations(it.waiting, it.autoJoin, it.from) }
                "Blocked" -> json.decodeFromJsonElement<BlockedBody>(body).let { Blocked(it.people, it.domains) }
                "ReportReview" -> json.decodeFromJsonElement<ReportReviewBody>(body).let { ReportReview(it.request, it.text) }
                "ReportDrafts" -> json.decodeFromJsonElement<ReportDraftsBody>(body).let { ReportDrafts(it.drafts, it.asked) }
                "SentReports" -> json.decodeFromJsonElement<SentReportsBody>(body).let { SentReports(it.reports.size, it.lines) }
                "ChannelReports" -> json.decodeFromJsonElement<ChannelReportsBody>(body).let { ChannelReports(it.channel, it.reports) }
                "ContactRequests" -> ContactRequests(json.decodeFromJsonElement<ContactRequestsBody>(body).waiting)
                "Deafened" -> Deafened(body.jsonPrimitive.booleanOrNull ?: false)
                "Vox" -> Vox(body.jsonPrimitive.booleanOrNull ?: false)
                "ServerName" -> ServerName((body as? JsonPrimitive)?.contentOrNull)
                "Audience" -> Audience(json.decodeFromJsonElement<AudienceInfo>(body))
                "ChannelLink" -> json.decodeFromJsonElement<ChannelLinkBody>(body).let { ChannelLink(it.channel, it.link, it.private, it.about, it.appLink) }
                "ChannelLinks" -> json.decodeFromJsonElement<ChannelLinksBody>(body).let { ChannelLinks(it.channel, it.links, it.lines) }
                "PublicChannels" -> json.decodeFromJsonElement<PublicChannelsBody>(body).let { PublicChannels(it.domain, it.channels, it.lines) }
                "JoinRequests" -> json.decodeFromJsonElement<JoinRequestsBody>(body).let { JoinRequests(it.channel, it.waiting, it.lines, it.asked) }
                "ContactLink" -> json.decodeFromJsonElement<ContactLinkBody>(body).let { ContactLink(it.link, it.about) }
                "PairTicket" -> json.decodeFromJsonElement<PairTicketBody>(body).let { PairTicket(it.ticket, it.about) }
                "ContactLinks" -> json.decodeFromJsonElement<ContactLinksBody>(body).let { ContactLinks(it.links, it.lines) }
                "SafetyWords" -> json.decodeFromJsonElement<SafetyWordsBody>(body).let { SafetyWords(it.contact, it.words, it.member) }
                "Motd" -> Motd((body as? JsonPrimitive)?.contentOrNull)
                "Invites" -> Invites(json.decodeFromJsonElement<List<InviteInfo>>(body))
                "InviteCreated" -> json.decodeFromJsonElement<InviteCreatedBody>(body).let { InviteCreated(it.invite, it.code, it.link) }
                "Keep" -> json.decodeFromJsonElement<KeepBody>(body).let { Keep(it.keep, it.most, it.changed) }
                "Retention" -> json.decodeFromJsonElement<RetentionBody>(body).let { RetentionOf(it.conversation, it.retention, it.changed) }
                "Lists" -> json.decodeFromJsonElement<ListsBody>(body).let { Lists(it.channels, it.contacts) }
                "Missed" -> Missed(counts(body))
                "Unread" -> Unread(counts(body))
                "LoginRefused" -> LoginRefused(body.jsonPrimitive.content)
                "EmailPrompt" -> if (body is JsonPrimitive) MailPrompt(body.content) else {
                    val (step, detail) = (body as JsonObject).entries.single()
                    MailPrompt(step, detail.jsonPrimitive.content)
                }
                "Email" -> Email(json.decodeFromJsonElement<MailReply>(body))
                "SecondFactorNeeded" -> json.decodeFromJsonElement<SecondFactorBody>(body).let { SecondFactorNeeded(it.totp, it.problem) }
                "NeedsLink" -> NeedsLink(json.decodeFromJsonElement<CodeBody>(body).code)
                "SignupPending" -> SignupPending(json.decodeFromJsonElement<AddressBody>(body).address)
                "Say" -> Say(body.jsonPrimitive.content)
                "Warning" -> Warning(body.jsonPrimitive.content)
                "Closed" -> Closed(body.jsonPrimitive.content)
                "Notify" -> json.decodeFromJsonElement<NotifyBody>(body).let { Notify(it.title, it.body) }
                "OwnStatus" -> OwnStatus(json.decodeFromJsonElement<Status>(body))
                "OwnProfile" -> OwnProfile(json.decodeFromJsonElement<ProfileBody>(body).displayName)
                "Devices" -> Devices(json.decodeFromJsonElement<List<Device>>(body))
                "RecoveryKey" -> RecoveryKey(json.decodeFromJsonElement<WordsBody>(body).words)
                "LoginLink" -> json.decodeFromJsonElement<LoginLinkBody>(body).let { LoginLink(it.link, it.seconds) }
                "PushKey" -> PushKey((body as? JsonPrimitive)?.contentOrNull)
                "Talking" -> json.decodeFromJsonElement<TalkingBody>(body).let { Talking(it.on, it.to) }
                "Item" -> json.decodeFromJsonElement<ItemBody>(body).let { Item(it.conversation, HistoryItem.parse(it.item), it.live) }
                "History" -> json.decodeFromJsonElement<HistoryBody>(body).let { History(it.conversation, it.items.map(HistoryItem::parse)) }
                "ItemRemoved" -> json.decodeFromJsonElement<ItemRemovedBody>(body).let { ItemRemoved(it.conversation, it.id) }
                "Sort" -> json.decodeFromJsonElement<SortBody>(body).let { Sort(it.account, it.here, it.unread_first) }
                "VoiceInput" -> VoiceInput(body.toString())
                "ServerTalkLimit" -> ServerTalkLimit((body as? JsonPrimitive)?.intOrNull ?: 0)
                "LocalAccount" -> json.decodeFromJsonElement<LocalAccountBody>(body).let { LocalAccount(it.on, it.locked, it.domain) }
                "Confirm" -> json.decodeFromJsonElement<ConfirmBody>(body).let { Confirm(it.question, it.command.toString()) }
                "ChannelLimits" -> ChannelLimits(json.decodeFromJsonElement<ChannelLimitsInfo>(body))
                "OwnershipOffered" -> json.decodeFromJsonElement<OfferBody>(body).let { OwnershipOffered(it.channel, it.number, it.text) }
                "StaffClosure" -> json.decodeFromJsonElement<ReviewBody>(body).let { StaffClosure(it.number, it.question) }
                "AccountReview" -> json.decodeFromJsonElement<ReviewBody>(body).let { AccountReview(it.number, it.question) }
                "EraseCopy" -> json.decodeFromJsonElement<ReviewBody>(body).let { EraseCopy(it.number, it.question) }
                "Leaving" -> Leaving(json.decodeFromJsonElement<LeaveInfo>(body))
                "TalkTargets" -> json.decodeFromJsonElement<TalkTargetsBody>(body).let { TalkTargets(it.selected, it.lastHeard, it.held) }
                "Listening" -> Listening(json.decodeFromJsonElement<ListeningInfo>(body))
                "PlayMissed" -> PlayMissed(body.jsonPrimitive.boolean)
                "Receipts" -> Receipts(body.jsonPrimitive.boolean)
                else -> Other(name)
            }
        }
    }
}

/** A conversation: a channel or a contact, by name, as commands name them. */
@Serializable
data class Target(val kind: Kind, val name: String) {
    @Serializable
    enum class Kind {
        @SerialName("channel") CHANNEL,
        @SerialName("contact") CONTACT,
    }

    /** As commands take it: `{"kind":"channel","name":"Lobby"}`. */
    fun toJson(): String = EngineEvent.json.encodeToString(serializer(), this)

    companion object {
        fun fromJson(text: String): Target = EngineEvent.json.decodeFromString(serializer(), text)
    }
}

/** What channels and contacts both have, so either is found and read the same way. */
sealed interface Conversation {
    val name: String
    val muted: Boolean
    val volume: Int?
    /** This device's own volume for it, which counts instead of [volume] when set. */
    val localVolume: Int?
    val voiceMuted: Boolean
    /** Pinned on every device (the account's). */
    val pinned: Boolean
    /** This device's own pin, which counts instead of [pinned] when set. */
    val localPinned: Boolean?
    /** Whether its messages are read aloud as they come; null follows the app's setting. */
    val readAloud: Boolean?
    val target: Target

    /** How loud it plays here, in percent; null as it comes. */
    val playVolume get() = localVolume ?: volume
}

/** A channel in the list (hermod-proto's `ChannelInfo`). */
@Serializable
data class Channel(
    override val name: String,
    val online: Int = 0,
    @SerialName("can_hear") val canHear: Int = 0,
    /** This account's level on the channel's staff, if any. */
    val level: Role? = null,
    val private: Boolean = false,
    override val muted: Boolean = false,
    override val volume: Int? = null,
    @SerialName("local_volume") override val localVolume: Int? = null,
    @SerialName("voice_muted") override val voiceMuted: Boolean = false,
    override val pinned: Boolean = false,
    @SerialName("local_pinned") override val localPinned: Boolean? = null,
    @SerialName("read_aloud") override val readAloud: Boolean? = null,
    /** This account cannot reach it: it is local to its server, or the channel's server is away. */
    val unreachable: Boolean = false,
    /** Reports to the channel's admins are off. */
    @SerialName("no_reports") val noReports: Boolean = false,
    /** The name it has on its server's public list, when listed. */
    val listed: String? = null,
    /** Requests to join that wait, told only to its admins and owners. */
    val asking: Int = 0,
    @SerialName("no_join_requests") val noJoinRequests: Boolean = false,
    /** How far back people who join can read and hear: none, hour, day, week or all; null if not known yet. */
    @SerialName("newcomer_history") val newcomerHistory: String? = null,
    /** Guests get the history newcomers get. */
    @SerialName("guest_history") val guestHistory: Boolean = false,
    /** On its own server only (`&Name`), not reachable from other servers. */
    val local: Boolean = false,
    /** The domain of the server it is on, own or other. */
    val on: String? = null,
    /** The address of the owner who made it, once it has opened. */
    val maker: String? = null,
    /** How the maker is called: "you", or the name the app calls them by. */
    @SerialName("maker_name") val makerName: String? = null,
    /** This account's own name for it, said before its real name. */
    val nickname: String? = null,
    /** Disconnected by this account: still a member, with nothing coming from it. */
    val disconnected: Boolean = false,
    /** When this account's guest pass ends, in Unix seconds; null for a member. */
    @SerialName("guest_until") val guestUntil: Long? = null,
    /** This account only listens there: it cannot talk, write, react or nudge. */
    val listener: Boolean = false,
) : Conversation {
    override val target get() = Target(Target.Kind.CHANNEL, name)

    /** Its tab: private first, then local, else public (hermod-core's `Section::of_channel`). */
    val kind get() = when {
        private -> ChannelKind.PRIVATE
        local -> ChannelKind.LOCAL
        else -> ChannelKind.PUBLIC
    }
}

/** Which tab a channel is on. */
enum class ChannelKind { PRIVATE, PUBLIC, LOCAL }

/** A contact in the list (hermod-proto's `ContactInfo`). */
@Serializable
data class Contact(
    override val name: String,
    val address: String = "",
    @SerialName("display_name") val displayName: String? = null,
    val online: Boolean = false,
    val mutual: Boolean = false,
    val status: Status = Status(),
    val verified: Boolean = false,
    @SerialName("can_hear") val canHear: Boolean = false,
    val strangers: List<String> = emptyList(),
    override val muted: Boolean = false,
    override val volume: Int? = null,
    @SerialName("local_volume") override val localVolume: Int? = null,
    @SerialName("voice_muted") override val voiceMuted: Boolean = false,
    override val pinned: Boolean = false,
    @SerialName("local_pinned") override val localPinned: Boolean? = null,
    @SerialName("read_aloud") override val readAloud: Boolean? = null,
    /** A program, marked as a bot by the server's admins. */
    val bot: Boolean = false,
    /** Their server can't be reached now. */
    val unreachable: Boolean = false,
    /** On another server, which this account can't reach: it is local to its own server. */
    @SerialName("local_account") val localAccount: Boolean = false,
) : Conversation {
    override val target get() = Target(Target.Kind.CONTACT, name)

    /** The built-in contact that plays back what is said to it (hermod-proto's `ECHO`). */
    val isEcho get() = name == "Echo"
}

@Serializable
data class Status(val availability: Availability = Availability.AVAILABLE, val message: String = "")

@Serializable
enum class Availability {
    @SerialName("available") AVAILABLE,
    @SerialName("away") AWAY,
    @SerialName("busy") BUSY,
    @SerialName("invisible") INVISIBLE,
}

@Serializable
private data class ConnectedBody(
    val name: String,
    val address: String,
    val server: String,
    val resumed: Boolean = false,
    val role: Role? = null,
    val web: Boolean = true,
)

@Serializable
private data class AdminChangedBody(val role: Role? = null)

@Serializable
private data class ChannelStaffBody(val channel: String, val staff: List<StaffMember> = emptyList(), val summary: String = "")

/**
 * A place on the staff of the server or of a channel (hermod-proto's `ServerRole` and channel
 * `Level`): each may do all the one before it may, and more.
 */
@Serializable
enum class Role {
    @SerialName("moderator") MODERATOR,
    @SerialName("admin") ADMIN,
    @SerialName("owner") OWNER,
    ;

    val word get() = name.lowercase()

    /** Whether this role reaches [needed]. */
    fun reaches(needed: Role) = ordinal >= needed.ordinal
}

/** Whether [role] reaches [needed]; no role reaches nothing. */
fun reaches(role: Role?, needed: Role) = role != null && role.reaches(needed)

/** One of a channel's staff. */
@Serializable
data class StaffMember(val address: String, val name: String = address, val level: Role = Role.OWNER)

/** Display information only. Rust resolves the choice against the reviewed revision. */
@Serializable
data class Suspension(val inherited: Boolean, val until: Long? = null)

/** A public listing. A stale form cannot silently switch to a new channel. */
@Serializable
data class ServerChannel(
    val reference: String,
    val revision: Long,
    val name: String,
    @SerialName("created_at") val createdAt: Long = 0,
    val owners: List<String> = emptyList(),
    val members: Int = 0,
    val online: Int = 0,
    val suspensions: List<Suspension>,
    @SerialName("joins_locked") val joinsLocked: Boolean,
    val delisted: Boolean,
    @SerialName("members_most") val membersMost: Int? = null,
)

/** The queue never carries a private routing address. */
@Serializable
data class ReportAbout(val kind: String, val address: String? = null) {
    val name get() = address?.takeIf { kind == "person" || kind == "channel" }
}

@Serializable
data class CaseSummary(
    val id: String,
    val about: ReportAbout,
    val category: String,
    val at: Long,
    val state: String,
    val forward: Boolean,
)

@Serializable
data class SubmittedItem(val from: String, val kind: String, val text: String? = null, val millis: Long = 0) {
    override fun toString() = "SubmittedItem"
}

@Serializable
data class Evidence(
    val summary: CaseSummary,
    val from: String,
    val note: String,
    val items: List<SubmittedItem>,
    val destination: String? = null,
    @SerialName("forwarded_by") val forwardedBy: String? = null,
    @SerialName("passed_to") val passedTo: String? = null,
    val revision: Long? = null,
    val suspensions: List<Suspension>,
) {
    override fun toString() = "Evidence"
}

/** The server as its admins see it (the engine's `Event::Admin`). */
@Serializable
data class AdminState(
    val pending: List<PendingSignup> = emptyList(),
    val accounts: List<AccountInfo> = emptyList(),
    val bots: List<PendingBot> = emptyList(),
    val settings: ServerSettings,
    val reports: List<CaseSummary> = emptyList(),
    /** This device's number for each report, which [Connection.staffReport] takes. */
    @SerialName("report_numbers") val reportNumbers: List<Int> = emptyList(),
    /** Open reports the server didn't send, as they didn't fit. */
    @SerialName("more_reports") val moreReports: Int = 0,
    @SerialName("blocked_names") val blockedNames: List<String> = emptyList(),
)

/** What a server's owners change from the apps (hermod-proto's `ServerSettings`). */
@Serializable
data class ServerSettings(
    val name: String? = null,
    /** A sentence or two on the web pages and before people sign up. */
    val description: String? = null,
    /** The web pages' color for links and buttons, light theme, as #rrggbb; null for Hermod's. */
    val accent: String? = null,
    /** The same for the dark theme. */
    @SerialName("accent_dark") val accentDark: String? = null,
    val signups: SignupMode = SignupMode.CLOSED,
    /** The talk time limit anywhere, in seconds. */
    @SerialName("talk_seconds") val talkSeconds: Int = 60,
    /** The highest voice quality anyone talks at on this server. */
    @SerialName("voice_quality") val voiceQuality: VoiceQuality,
    /** The shortest voice packets anyone sends, in ms: 10, 20 or 40. */
    @SerialName("voice_packet_ms") val voicePacketMs: Int,
    /** The most history kept for those who were away. */
    val history: Retention = Retention(0, 0, 0, 0),
    val invites: InviteRules = InviteRules(),
    /** Days an announcement waits for those not logged in. */
    @SerialName("announcement_days") val announcementDays: Int = 7,
    val channels: ChannelRules = ChannelRules(),
    /** Hours between fresh keys for conversations where something was said, 4 to 168. */
    @SerialName("refresh_hours") val refreshHours: Int = 24,
    /** Days a device may stay away before it is taken out of conversations, 30 to 365. */
    @SerialName("idle_days") val idleDays: Int = 90,
)

/** A voice quality, lowest first (hermod-proto's `VoiceQuality`). */
@Serializable
enum class VoiceQuality {
    @SerialName("minimal") MINIMAL, @SerialName("ultra_low") ULTRA_LOW, @SerialName("very_low") VERY_LOW,
    @SerialName("low") LOW, @SerialName("medium") MEDIUM, @SerialName("standard") STANDARD, @SerialName("high") HIGH,
    @SerialName("uhq") UHQ,
}

/** Who may make channels, and how many (hermod-proto's `ChannelRules`). */
@Serializable
data class ChannelRules(
    /** Who may list private channels in the public directory. */
    val public: ChannelMakers = ChannelMakers.STAFF,
    val private: ChannelMakers = ChannelMakers.EVERYONE,
    /** Most invite-only channels one account may have made and still have; 0 for no limit. */
    @SerialName("private_per_account") val privatePerAccount: Int = 25,
    /** Most members of one invite-only channel, and of one public channel; 0 for no limit. */
    @SerialName("private_members") val privateMembers: Int = 100,
    @SerialName("public_members") val publicMembers: Int = 1000,
    /** Public channels everyone joins once. */
    @SerialName("auto_join") val autoJoin: List<String> = emptyList(),
)

/** Who may make a kind of channel. */
@Serializable
enum class ChannelMakers {
    @SerialName("everyone") EVERYONE,
    @SerialName("staff") STAFF,
    @SerialName("admins") ADMINS,
    @SerialName("nobody") NOBODY,
}

/** Who may make server invitations, and for how long. */
@Serializable
data class InviteRules(
    /** Every account may invite, one person per invitation. */
    val members: Boolean = false,
    val days: Int = 7,
    @SerialName("per_member") val perMember: Int = 0,
)

/** Who may create an account on the server. */
@Serializable
enum class SignupMode {
    @SerialName("closed") CLOSED,
    @SerialName("approval") APPROVAL,
    @SerialName("open") OPEN,
}

@Serializable
data class PendingSignup(val name: String, val note: String = "", @SerialName("requested_at") val requestedAt: Long = 0,
    @SerialName("verified_at") val verifiedAt: Long? = null)

@Serializable
data class PendingBot(val name: String, val about: String = "", @SerialName("requested_at") val requestedAt: Long = 0)

@Serializable
data class AccountInfo(
    val name: String,
    /** Its place on the server's staff, if any. */
    val role: Role? = null,
    val disabled: Boolean = false,
    val bot: Boolean = false,
    @SerialName("suspended_until") val suspendedUntil: Long? = null,
    /** Kept out of public channels. */
    val restricted: Boolean = false,
    /** Local to this server; [localLocked] when the staff set it, so the person can't change it. */
    val local: Boolean = false,
    @SerialName("local_locked") val localLocked: Boolean = false,
)

/** An invitation to a channel, waiting for an answer. */
@Serializable
data class Invitation(
    val id: String,
    val from: String,
    val channel: String,
    val private: Boolean = false,
    /** From a contact. */
    val contact: Boolean = false,
    /** From a contact whose safety words were compared. */
    val verified: Boolean = false,
    /** Who made the channel, as the sender says: a claim until it opens. */
    val maker: String? = null,
    /** The domain of the server the channel is on. */
    val on: String = "",
)

@Serializable
private data class InvitationsBody(
    val waiting: List<Invitation> = emptyList(),
    @SerialName("auto_join") val autoJoin: Boolean = false,
    val from: String = "anyone",
)

@Serializable
private data class BlockedBody(val people: List<String> = emptyList(), val domains: List<String> = emptyList())

@Serializable
private data class ReportReviewBody(val request: JsonObject, val text: String = "")

@Serializable
private data class ReportDraftsBody(val drafts: List<ReportDraft> = emptyList(), val asked: Boolean = false)

@Serializable
private data class SentReportsBody(val reports: List<JsonElement> = emptyList(), val lines: List<String> = emptyList())

@Serializable
private data class ChannelReportsBody(val channel: String, val reports: List<ChannelReport> = emptyList())

/** A report not sent (hermod-core's `ReportDraftShown`): [request] sends it again. */
@Serializable
data class ReportDraft(val number: Long, val at: Long = 0, val line: String = "", val reason: String = "", val request: JsonObject)

/** A report kept for a channel's staff (`ChannelReportShown`): [line] for a list, [text] whole. */
@Serializable
data class ChannelReport(val number: Long, val line: String = "", val text: String = "")

/** Someone asking to add this account as a contact. */
@Serializable
data class ContactRequest(
    val name: String,
    val address: String = "",
    @SerialName("display_name") val displayName: String? = null,
    val since: Long = 0,
)

@Serializable
private data class ContactRequestsBody(val waiting: List<ContactRequest> = emptyList())

/** Who can hear a conversation. */
@Serializable
data class AudienceInfo(
    val conversation: Target,
    val hearers: List<Hearer> = emptyList(),
    val online: Int = 0,
    val strangers: List<String> = emptyList(),
    /** Channel members who disconnected it: they hear nothing said there. */
    val disconnected: List<String> = emptyList(),
    /** Channel members playing another channel on every device: it's kept for them as missed voice. */
    val elsewhere: List<String> = emptyList(),
)

@Serializable
data class Hearer(
    val address: String,
    @SerialName("display_name") val displayName: String? = null,
    val devices: Int = 0,
    val bot: Boolean = false,
    val verified: Boolean = false,
    val online: Boolean = false,
)

@Serializable
private class ChannelLinkBody(val channel: String, val link: String, val private: Boolean = false, val about: String = "", @SerialName("app_link") val appLink: String? = null)

@Serializable
private data class ChannelLinksBody(val channel: String, val links: List<TicketInfo> = emptyList(), val lines: List<String> = emptyList())

@Serializable
private data class PublicChannelsBody(
    val domain: String? = null,
    val channels: List<ListedChannel> = emptyList(),
    val more: Boolean = false,
    val lines: List<String> = emptyList(),
)

@Serializable
private data class JoinRequestsBody(
    val channel: String,
    val waiting: List<JoinRequest> = emptyList(),
    val lines: List<String> = emptyList(),
    val asked: Boolean = false,
)

@Serializable
private class PairTicketBody(val ticket: String, val about: String = "")

@Serializable
private data class ContactLinkBody(val link: String, val about: String = "")

@Serializable
private data class ContactLinksBody(val links: List<TicketInfo> = emptyList(), val lines: List<String> = emptyList())

/** An open invite link or contact link (hermod-core's `TicketInfo`), never with its secret. */
@Serializable
data class TicketInfo(
    val id: Long,
    val by: String? = null,
    val label: String? = null,
    @SerialName("expires_at") val expiresAt: Long? = null,
    @SerialName("uses_left") val usesLeft: Int? = null,
    val used: Int = 0,
    val guest: Long? = null,
    val listener: Boolean = false,
)

/** An entry of a server's public list (hermod-core's `ListedChannel`). */
@Serializable
data class ListedChannel(
    val name: String,
    val description: String? = null,
    @SerialName("invite_only") val inviteOnly: Boolean = false,
    /** An invite-only channel that takes requests to join. */
    val requests: Boolean = false,
)

/** Someone who asks to join a channel (hermod-core's join request). */
@Serializable
data class JoinRequest(val address: String, val name: String? = null, val at: Long = 0)

/** One side's safety words, for a contact or a channel member. */
@Serializable
data class SafetyRow(val address: String, val own: Boolean = false, val words: List<String> = emptyList())

@Serializable
private data class SafetyWordsBody(val contact: String, val words: List<SafetyRow> = emptyList(), val member: Boolean = false)

/** A server invitation this account made. */
@Serializable
data class InviteInfo(
    val id: Long,
    @SerialName("uses_left") val usesLeft: Int = 0,
    val used: Int = 0,
    @SerialName("created_at") val createdAt: Long = 0,
    @SerialName("expires_at") val expiresAt: Long = 0,
    val by: String? = null,
)

@Serializable
private class InviteCreatedBody(val invite: InviteInfo, val code: String, val link: String)


/**
 * How long history is kept: days and count of text messages, hours and count of voice messages.
 * Each is a u32 in the engine, whose most (4294967295, as long as the server allows) is past an Int.
 */
@Serializable
data class Retention(
    @SerialName("text_days") val textDays: Long,
    @SerialName("text_count") val textCount: Long,
    @SerialName("voice_hours") val voiceHours: Long,
    @SerialName("voice_count") val voiceCount: Long,
)

@Serializable
private data class KeepBody(val keep: Retention, val most: Retention, val changed: Boolean = false)

@Serializable
private data class RetentionBody(val conversation: Target, val retention: Retention, val changed: Boolean = false)

@Serializable
private data class ListsBody(val channels: List<Channel> = emptyList(), val contacts: List<Contact> = emptyList())

/** How the engine orders the lists (hermod-proto's `SortOrder`). They come already in order. */
@Serializable
enum class SortOrder {
    @SerialName("added") ADDED,
    @SerialName("name") NAME,
    @SerialName("online_first") ONLINE_FIRST,
    @SerialName("recent") RECENT,
    ;

    /** As commands take it, such as `"name"`. */
    fun toJson(): String = EngineEvent.json.encodeToString(serializer(), this)
}

@Serializable
private class SortBody(
    val account: SortOrder = SortOrder.ADDED,
    val here: SortOrder? = null,
    @Suppress("PropertyName") val unread_first: Boolean = false,
)

/** A device of the account that stays logged in. */
@Serializable
data class Device(
    val id: Long,
    val name: String,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("last_seen") val lastSeen: Long? = null,
    @SerialName("this_device") val thisDevice: Boolean = false,
)

// The bodies of the events that carry an object, as the engine writes them.
@Serializable private class SecondFactorBody(val totp: Boolean = false, val problem: String? = null)
@Serializable private class CodeBody(val code: String = "")
@Serializable private class AddressBody(val address: String = "")
/** A list of `[TARGET, count]`, as the engine counts per conversation. */
private fun counts(body: JsonElement): Map<Target, Int> = body.jsonArray.associate { pair ->
    val (target, count) = pair.jsonArray
    EngineEvent.json.decodeFromJsonElement<Target>(target) to (count.jsonPrimitive.intOrNull ?: 0)
}

@Serializable private class NotifyBody(val title: String = "", val body: String = "")
@Serializable private class ProfileBody(@SerialName("display_name") val displayName: String = "")
@Serializable private class WordsBody(val words: String = "")
@Serializable private class LoginLinkBody(val link: String = "", val seconds: Int = 0)
@Serializable private class TalkingBody(val on: Boolean = false, val to: Target? = null)
@Serializable private class ItemBody(val conversation: Target, val item: JsonElement, val live: Boolean = false)
@Serializable private class HistoryBody(val conversation: Target, val items: List<JsonElement> = emptyList())
@Serializable private class ItemRemovedBody(val conversation: Target, val id: Long = 0)
@Serializable private class TalkTargetsBody(
    val selected: Target? = null,
    @SerialName("last_heard") val lastHeard: Target? = null,
    val held: Target? = null,
)

/** hermod-core's `Event::Listening`; [mode] and [announce] as their words. */
@Serializable
data class ListeningInfo(
    val mode: String = "all",
    val scan: List<String> = emptyList(),
    val priority: String? = null,
    val hold: Int = 4,
    @SerialName("talk_back") val talkBack: Boolean = false,
    val announce: String = "speech",
)

@Serializable
private data class LocalAccountBody(val on: Boolean = false, val locked: Boolean = false, val domain: String = "")

@Serializable
private data class OfferBody(val channel: String, val number: Long, val text: String)

@Serializable
private data class ReviewBody(val number: Long, val question: String)

@Serializable
private data class ConfirmBody(val question: String, val command: kotlinx.serialization.json.JsonElement)

/** One pool of channels an account creates: whether it may, how many it has, and the most (0 for none). */
@Serializable
data class ChannelPool(val allowed: Boolean = true, val used: Int = 0, val most: Int = 0)

/** One of the others in a channel being left, who could be made its Owner. */
@Serializable
data class LeaveMember(val name: String, val address: String)

/**
 * What leaving [channel] means, and [question], the words to ask with. [kind] is `leave`
 * (others stay), `last_private` (leaving deletes the invite-only channel), `last_owner` (nobody
 * else is in a public channel this account owns, disconnect or delete) or `hand_over` (the only
 * Owner, with [members] in it: make one of them Owner, or delete; leaving alone isn't offered).
 */
@Serializable
data class LeaveInfo(
    val channel: String,
    val kind: String,
    val members: List<LeaveMember> = emptyList(),
    val question: String,
)

/** The account's channel pools (hermod-core's `Event::ChannelLimits`); [lines] say them. */
@Serializable
data class ChannelLimitsInfo(
    val public: ChannelPool = ChannelPool(),
    val private: ChannelPool = ChannelPool(),
    val lines: List<String> = emptyList(),
) {
    /** The line about one pool: "Private channels: 2 of 25 used." */
    fun line(pool: String): String? = lines.firstOrNull { it.startsWith(if (pool == "private") "Private" else "Public") }
}
