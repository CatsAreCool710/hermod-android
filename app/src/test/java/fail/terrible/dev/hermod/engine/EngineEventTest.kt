// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.engine

import fail.terrible.dev.hermod.settings.QualityChoice
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The engine's events, as hermod-core writes them for the control socket. */
class EngineEventTest {
    @Test
    fun uhqIsAnExplicitChoiceAndServerLimit() {
        val wire = "\"uhq\""
        assertEquals(VoiceQuality.UHQ, Json.decodeFromString(VoiceQuality.serializer(), wire))
        assertEquals(wire, Json.encodeToString(VoiceQuality.serializer(), VoiceQuality.UHQ))
        assertEquals(QualityChoice.UHQ, Json.decodeFromString(QualityChoice.serializer(), wire))
        assertEquals(wire, Json.encodeToString(QualityChoice.serializer(), QualityChoice.UHQ))
    }

    @Test
    fun onePrivateTicketOffersBothCopyActions() {
        val link = EngineEvent.parse("""{"ChannelLink":{"channel":"Den","private":true,"link":"https://example.org/open#channel/example.org/Den?k=test","app_link":"hermod://channel/example.org/Den#test"}}""") as EngineEvent.ChannelLink
        assertTrue(link.link.startsWith("https://"))
        assertTrue(link.appLink!!.startsWith("hermod://"))
        assertTrue(!link.toString().contains("test"))
    }

    @Test
    fun resendKeepsOnlyTheAddressInTheOpenForm() {
        val draft = fail.terrible.dev.hermod.ui.EmailEdit("kim@example.org").enteredCode("1")
        assertTrue(!draft.complete)
        val next = draft.withoutCode()
        assertTrue(next.address == draft.address && next.code.isEmpty())
        assertEquals("EmailEdit", next.toString())
        val waiting = MailState(requestingCode = true).receive(MailReply("change_code"))
        assertTrue(waiting.changing)
        assertTrue(!waiting.cancelChange().changing)
        val done = waiting.receive(MailReply("changed", verified = 123L))
        assertTrue(!done.changing && done.completed > waiting.completed)
        assertEquals(123L, done.status.verified)
    }

    @Test
    fun onlyPendingDeletionCanBeCanceled() {
        val reset = MailPending("reset", "one")
        val closure = MailPending("closure", "two")
        val account = MailState(status = MailStatus(pending = listOf(reset, closure)))
        assertEquals(closure, account.closure)
        assertEquals(null, account.receive(MailReply("status",status = MailStatus(pending = listOf(reset)))).closure)
    }

    @Test
    fun aLateCodeCannotReopenACanceledEmailForm() {
        val closed = MailState()
        assertEquals(closed, closed.receive(MailReply("change_code")))
    }

    @Test
    fun rulesAndCodePromptsPreserveTheirLabels() {
        val rules = EngineEvent.parse("""{"EmailPrompt":{"Rules":"Be kind."}}""") as EngineEvent.MailPrompt
        assertEquals("Be kind.", rules.detail)
        assertEquals("Code", (EngineEvent.parse("""{"EmailPrompt":{"Code":"Check your email."}}""") as EngineEvent.MailPrompt).step)
        assertEquals("Address", (EngineEvent.parse("""{"EmailPrompt":"Address"}""") as EngineEvent.MailPrompt).step)
    }

    @Test
    fun aDismissedClosureCanStillBeStoppedButNeverApproved() {
        val msg = EngineEvent.parse("""{"Email":{"event":"notice","pending":{"kind":"closure","id":"first","applies_at":1200}}}""") as EngineEvent.Email
        val noticed = MailState().receive(msg.reply)
        assertTrue(!noticed.notices.single().approvable)
        val dismissed = noticed.copy(notices = emptyList())
        assertEquals("first", dismissed.status.pending.single().id)
        val ready = MailPending("reset", "second", 1500)
        val requested = ready.copy(at = null)
        val both = dismissed.receive(MailReply("notice", pending = requested))
        assertTrue(!both.notices.single().approvable)
        val updated = both.receive(MailReply("notice", pending = ready))
        assertTrue(updated.notices.single().approvable)
        assertEquals(2, updated.status.pending.size)
        val after = updated.receive(MailReply("status", status = MailStatus()))
        assertTrue(after.status.pending.isEmpty() && after.notices.isEmpty())
    }

    @Test
    fun makingAnAccountLocalReturnsOnlyTheConfirmedReview() {
        val command = """{"SetLocalAccount":{"on":true,"review":"AAECAwQFBgcICQoLDA0ODw"}}"""
        val event = EngineEvent.parse(
            """{"Confirm":{"question":"Keep Lobby and leave Workshop?","command":$command}}""",
        ) as EngineEvent.Confirm
        assertEquals(command, event.reply(true))
        assertEquals(null, event.reply(false))
        assertEquals(null, event.reply(null))
        assertEquals("Confirm", event.toString())
    }

    @Test
    fun aNumberedDecisionUsesOnlyTheDisplayedOfferOrReview() {
        val offer = EngineEvent.parse("""{"OwnershipOffered":{"channel":"Den","number":4,"text":"Take over?"}}""") as EngineEvent.OwnershipOffered
        assertEquals("Take over?", offer.question)
        assertEquals("""{"Ownership":{"channel":"Den","what":{"Accept":4}}}""", offer.reply(true))
        assertEquals("""{"Ownership":{"channel":"Den","what":{"Decline":4}}}""", offer.reply(false))
        assertEquals(null, offer.reply(null))
        assertEquals("Question", offer.toString())
        val erase = EngineEvent.parse("""{"EraseCopy":{"number":9,"question":"Erase this old copy?"}}""") as EngineEvent.EraseCopy
        assertEquals(null, erase.reply(false))
        assertEquals("""{"EraseCopy":9}""", erase.reply(true))
        val close = EngineEvent.parse("""{"StaffClosure":{"number":4294967295,"question":"Close?"}}""") as EngineEvent.StaffClosure
        assertEquals("""{"ConfirmClosure":4294967295}""", close.reply(true))
        assertEquals("""{"CancelClosure":4294967295}""", close.reply(false))
        val review = EngineEvent.parse("""{"AccountReview":{"number":7,"question":"Delete?"}}""") as EngineEvent.AccountReview
        assertEquals("""{"ConfirmAccount":7}""", review.reply(true))
        assertEquals("\"CancelAccount\"", review.reply(false))
        for (question in listOf(erase, close, review)) assertEquals("Question", question.toString())
    }

    @Test
    fun readsEventsWithoutFields() {
        assertEquals(EngineEvent.Reconnecting, EngineEvent.parse("\"Reconnecting\""))
        assertEquals(EngineEvent.Other("Linked2"), EngineEvent.parse("\"Linked2\""))
    }

    @Test
    fun readsSafetyWordsForAContactAndForAChannelMember() {
        val row = """{"address":"sam@example.org","words":["apple","river"]}"""
        val contact = EngineEvent.parse("""{"SafetyWords":{"contact":"sam","words":[$row]}}""") as EngineEvent.SafetyWords
        assertEquals("sam", contact.contact)
        assertEquals(false, contact.member)
        assertEquals(listOf("apple", "river"), contact.rows.single().words)
        val member = EngineEvent.parse("""{"SafetyWords":{"contact":"sam@example.org","member":true,"words":[$row]}}""") as EngineEvent.SafetyWords
        assertTrue(member.member)
        assertEquals("sam@example.org", member.contact)
    }

    @Test
    fun readsTheLists() {
        val json = """{"Lists":{"channels":[{"name":"Lobby","online":1,"can_hear":3,"private":true,"volume":150}],""" +
            """"contacts":[{"name":"kim","address":"kim@example.org","display_name":"Kim","online":true,"mutual":true,""" +
            """"status":{"availability":"away","message":"driving"},"verified":true,"can_hear":true}]}}"""
        val lists = EngineEvent.parse(json) as EngineEvent.Lists
        val lobby = lists.channels.single()
        assertEquals(Channel(name = "Lobby", online = 1, canHear = 3, private = true, volume = 150), lobby)
        val kim = lists.contacts.single()
        assertEquals(Availability.AWAY, kim.status.availability)
        assertEquals("Kim", kim.displayName)
        assertTrue(kim.verified)
    }

    @Test
    fun readsMissedTurnsAndTheEnd() {
        val missed = EngineEvent.parse("""{"Missed":[[{"kind":"channel","name":"Lobby"},2]]}""") as EngineEvent.Missed
        assertEquals(mapOf(Target(Target.Kind.CHANNEL, "Lobby") to 2), missed.counts)
        // Unread is counted as missed is, by the engine, for every device of the account.
        val unread = EngineEvent.parse("""{"Unread":[[{"kind":"contact","name":"Sam"},3]]}""") as EngineEvent.Unread
        assertEquals(mapOf(Target(Target.Kind.CONTACT, "Sam") to 3), unread.counts)
        assertEquals(EngineEvent.Unread(emptyMap()), EngineEvent.parse("""{"Unread":[]}"""))
        assertEquals(EngineEvent.LoginRefused("Invalid"), EngineEvent.parse("""{"LoginRefused":"Invalid"}"""))
        assertEquals(EngineEvent.Closed("Logged out."), EngineEvent.parse("""{"Closed":"Logged out."}"""))
        val link = EngineEvent.parse("""{"NeedsLink":{"code":"ABCD-1234"}}""") as EngineEvent.NeedsLink
        assertEquals("ABCD-1234", link.code)
        assertEquals("NeedsLink", link.toString())
        assertEquals(
            EngineEvent.SecondFactorNeeded(totp = true, problem = null),
            EngineEvent.parse("""{"SecondFactorNeeded":{"totp":true,"problem":null}}"""),
        )
    }

    @Test
    fun targetsAreWrittenAsCommandsTakeThem() {
        assertEquals("""{"kind":"contact","name":"kim"}""", Target(Target.Kind.CONTACT, "kim").toJson())
    }

    @Test
    fun aRefusalEndsOnlyThePressItAnswers() {
        val lobby = Target(Target.Kind.CHANNEL, "Lobby")
        val waiting = ConnectionState(requestedTalk = lobby)
        val refused = EngineEvent.parse(
            """{"Talking":{"on":false,"to":{"kind":"channel","name":"Lobby"},"scripted":false}}""",
        ) as EngineEvent.Talking
        assertEquals(ConnectionState(), waiting.answerTalk(refused))
        val next = ConnectionState(requestedTalk = Target(Target.Kind.CHANNEL, "Garden"))
        assertEquals(next, next.answerTalk(refused))
        val talking = waiting.answerTalk(EngineEvent.Talking(true, lobby))
        assertEquals(ConnectionState(talking = true, talkingTo = lobby), talking)
        assertEquals(ConnectionState(), talking.answerTalk(refused))
    }

    @Test
    fun talkingAndTheChosenConversationAreRead() {
        val lobby = Target(Target.Kind.CHANNEL, "Lobby")
        assertEquals(
            EngineEvent.Talking(true, lobby),
            EngineEvent.parse("""{"Talking":{"on":true,"to":{"kind":"channel","name":"Lobby"},"scripted":false}}"""),
        )
        assertEquals(EngineEvent.Talking(false, null), EngineEvent.parse("""{"Talking":{"on":false,"to":null,"scripted":false}}"""))
        assertEquals(
            EngineEvent.TalkTargets(lobby, null),
            EngineEvent.parse("""{"TalkTargets":{"mode":"Selected","selected":{"kind":"channel","name":"Lobby"},"last_heard":null}}"""),
        )
    }

    @Test
    fun theSortOrderIsRead() {
        assertEquals(
            EngineEvent.Sort(SortOrder.NAME, SortOrder.ONLINE_FIRST),
            EngineEvent.parse("""{"Sort":{"account":"name","here":"online_first"}}"""),
        )
        assertEquals(EngineEvent.Sort(SortOrder.RECENT, null), EngineEvent.parse("""{"Sort":{"account":"recent","here":null}}"""))
        assertEquals(
            EngineEvent.Sort(SortOrder.NAME, null, unreadFirst = true),
            EngineEvent.parse("""{"Sort":{"account":"name","here":null,"unread_first":true}}"""),
        )
        assertEquals("\"online_first\"", SortOrder.ONLINE_FIRST.toJson())
    }

    @Test
    fun readsStaffRolesReportsAndChannels() {
        val connected = EngineEvent.parse(
            """{"Connected":{"name":"kim","address":"kim@example.org","server":"wss://example.org","role":"moderator","quic":true}}""",
        ) as EngineEvent.Connected
        assertEquals(Role.MODERATOR, connected.role)
        assertEquals(EngineEvent.AdminChanged(null), EngineEvent.parse("""{"AdminChanged":{}}"""))
        val lists = EngineEvent.parse("""{"Lists":{"channels":[{"name":"Lobby","level":"admin"},{"name":"Team"}],"contacts":[]}}""") as EngineEvent.Lists
        assertEquals(listOf(Role.ADMIN, null), lists.channels.map { it.level })
        val admin = (EngineEvent.parse(
            """{"Admin":{"pending":[],"accounts":[{"name":"sam","role":"owner","disabled":false,"local":true,"local_locked":true,"suspended_until":9}],"bots":[],""" +
                """"settings":{"signups":"closed","talk_seconds":60,"voice_quality":"high","voice_packet_ms":10,"history":{"text_days":0,"text_count":0,"voice_hours":0,"voice_count":0},""" +
                """"invites":{"members":false,"days":7,"per_member":0},"announcement_days":7,"refresh_hours":12,"idle_days":60,""" +
                """"channels":{"public":"admins","private":"nobody","private_per_account":5,"private_members":0,"auto_join":["Lobby"]}},""" +
                """"reports":[{"id":"019b0f5e-7c3a-7abc-8def-0123456789ab","about":{"kind":"person","address":"lee@example.org"},""" +
                """"category":"spam","state":"open","at":5,"forward":false}],""" +
                """"report_numbers":[4],"more_reports":2,""" +
                """"blocked_names":["admins"]}}""",
        ) as EngineEvent.Admin).state
        assertEquals(Role.OWNER, admin.accounts.single().role)
        assertEquals(12, admin.settings.refreshHours)
        assertEquals(60, admin.settings.idleDays)
        assertEquals(true, admin.accounts.single().localLocked)
        assertEquals(9L, admin.accounts.single().suspendedUntil)
        // Public members not said: 1,000, as a server starts.
        assertEquals(
            ChannelRules(ChannelMakers.ADMINS, ChannelMakers.NOBODY, privatePerAccount = 5, privateMembers = 0, publicMembers = 1000, autoJoin = listOf("Lobby")),
            admin.settings.channels,
        )
        val report = admin.reports.single()
        assertEquals("lee@example.org", report.about.name)
        assertEquals("spam", report.category)
        assertEquals(listOf(4), admin.reportNumbers)
        assertEquals(2, admin.moreReports)
        assertEquals(listOf("admins"), admin.blockedNames)
        val channels = EngineEvent.parse(
            """{"ServerChannels":[{"reference":"AAAAAAAAAAAAAAAAAAAAAA","revision":2,"name":"Lobby","created_at":1,"owners":["sam@example.org"],"members":4,"online":1,""" +
                """"suspensions":[{"hold":"AAAAAAAAAAAAAAAAAAAAAA","inherited":false},{"hold":"AQAAAAAAAAAAAAAAAAAAAA","inherited":true,"until":50}],"joins_locked":true,"delisted":false}]}""",
        ) as EngineEvent.ServerChannels
        assertEquals("Lobby", channels.channels.single().name)
        val channel = channels.channels.single()
        assertEquals(2L, channel.revision)
        assertTrue(channel.joinsLocked && !channel.delisted)
        assertEquals(listOf(Suspension(false), Suspension(true, 50)), channel.suspensions)
        assertTrue(runCatching { EngineEvent.parse("""{"ServerChannels":[{"room":"r2","members":2,"removed":["lee@example.org"]}]}""") }.isFailure)
        val opened = EngineEvent.parse(
            """{"CaseDetail":{"number":4,"detail":{"summary":{"id":"019b0f5e-7c3a-7abc-8def-0123456789ab","about":{"kind":"private_channel"},""" +
                """"category":"spam","state":"open","at":5,"forward":false},"from":"","note":"Every day.","forwarded_by":"example.net",""" +
                """"items":[{"from":"Sam","kind":"text","text":"buy now"}],"suspensions":[]}}}""",
        ) as EngineEvent.CaseDetail
        assertEquals(null, opened.detail.summary.about.name)
        assertEquals(null, ReportAbout("private_channel", "untrusted").name)
        assertEquals(null, opened.detail.revision)
        assertEquals("example.net", opened.detail.forwardedBy)
        assertEquals("buy now", opened.detail.items.single().text)
        assertTrue("buy now" !in opened.toString() && "Every day." !in opened.toString())
        val state = ConnectionState(role = Role.MODERATOR, adminState = admin, serverChannels = channels.channels)
        assertEquals(state, state.openReport(opened))
        val reviewed = state.copy(requestedReport = 4).openReport(opened)
        assertEquals(opened, reviewed.openedReport)
        assertEquals(ConnectionState(), reviewed.clearStaff())
        assertEquals(ConnectionState(), reviewed.clearStaff().openReport(opened))
        val staff = EngineEvent.parse(
            """{"ChannelStaff":{"channel":"Lobby","staff":[{"address":"sam@example.org","name":"Sam","level":"owner"}],"summary":"Owners: Sam."}}""",
        ) as EngineEvent.ChannelStaff
        assertEquals(StaffMember("sam@example.org", "Sam", Role.OWNER), staff.staff.single())
        assertTrue(Role.ADMIN.reaches(Role.MODERATOR) && !Role.MODERATOR.reaches(Role.ADMIN))
    }

    @Test
    fun readsChannelKindsAndWhatFederationAdds() {
        val lists = EngineEvent.parse(
            """{"Lists":{"channels":[""" +
                """{"name":"General","online":0,"local":true,"on":"example.org"},""" +
                """{"name":"#Den@example.net","online":1,"private":true,"on":"example.net","maker":"sam@example.net",""" +
                """"maker_name":"Sam","nickname":"Choir","asking":2,"guest_until":1700000000,"listener":true},""" +
                """{"name":"Lobby","online":0,"disconnected":true,"unreachable":true,"listed":"Lobby","no_join_requests":true,"newcomer_history":"week","guest_history":true}],""" +
                """"contacts":[{"name":"kim@example.net","online":false,"mutual":true,"local_account":true,"unreachable":true}]}}""",
        ) as EngineEvent.Lists
        val (general, den, lobby) = lists.channels
        assertEquals(ChannelKind.LOCAL, general.kind)
        assertEquals(ChannelKind.PRIVATE, den.kind)
        assertEquals(ChannelKind.PUBLIC, lobby.kind)
        assertEquals("Sam", den.makerName)
        assertEquals("Choir", den.nickname)
        assertEquals(2, den.asking)
        assertEquals(1_700_000_000L, den.guestUntil)
        assertTrue(den.listener && lobby.disconnected && lobby.unreachable && lobby.noJoinRequests)
        assertEquals("week", lobby.newcomerHistory)
        assertTrue(lobby.guestHistory && !den.guestHistory && den.newcomerHistory == null)
        assertTrue(lists.contacts.single().localAccount && lists.contacts.single().unreachable)
    }

    @Test
    fun readsTheServersListsTheAccountsReachAndQuestions() {
        val limits = """{"highest":"high","shortest":20,"channel":null,"adapted":null}"""
        assertEquals(EngineEvent.VoiceInput(limits), EngineEvent.parse("""{"VoiceInput":$limits}"""))
        assertEquals(EngineEvent.ServerTalkLimit(60), EngineEvent.parse("""{"ServerTalkLimit":60}"""))
        assertEquals(
            EngineEvent.LocalAccount(on = true, locked = true, domain = "example.org"),
            EngineEvent.parse("""{"LocalAccount":{"on":true,"locked":true,"domain":"example.org"}}"""),
        )
        val confirm = EngineEvent.parse(
            """{"Confirm":{"question":"Join test? One of example.org's public channels.","command":{"JoinLink":"hermod://channel/x"}}}""",
        ) as EngineEvent.Confirm
        assertEquals("Join test? One of example.org's public channels.", confirm.question)
        // The command goes back unchanged, and is never written out.
        assertEquals("""{"JoinLink":"hermod://channel/x"}""", confirm.command)
        assertEquals("Confirm", confirm.toString())
    }

    @Test
    fun readsKeepAsLongAsTheServerAllowsAndAConversationsChange() {
        val any = """{"text_days":4294967295,"text_count":4294967295,"voice_hours":4294967295,"voice_count":4294967295}"""
        val week = """{"text_days":7,"text_count":4294967295,"voice_hours":24,"voice_count":4294967295}"""
        val keep = EngineEvent.parse("""{"Keep":{"keep":$any,"most":$week,"changed":false}}""") as EngineEvent.Keep
        assertEquals(4294967295L, keep.keep.textDays)
        assertEquals(7L, keep.most.textDays)
        val kim = Target(Target.Kind.CONTACT, "kim")
        val opened = EngineEvent.parse("""{"Retention":{"conversation":{"kind":"contact","name":"kim"},"retention":$week,"changed":false}}""")
        assertEquals(EngineEvent.RetentionOf(kim, keep.most, changed = false), opened)
        val changed = EngineEvent.parse("""{"Retention":{"conversation":{"kind":"contact","name":"kim"},"retention":$week,"changed":true}}""")
        assertTrue((changed as EngineEvent.RetentionOf).changed)
    }

    @Test
    fun readsAnItemsServerNumber() {
        val item = HistoryItem.parse(
            kotlinx.serialization.json.Json.parseToJsonElement("""{"id":3,"room":"r","seq":42,"uid":"u","at":0,"from":"kim@example.org","name":"Kim","own":false,"kind":{"Voice":{"millis":900,"heard":true}}}"""),
        )
        assertEquals(42L, item.seq)
        assertTrue(!item.isMissed)
    }
}
