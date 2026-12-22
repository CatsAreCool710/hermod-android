// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import fail.terrible.dev.hermod.engine.reaches
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Forward
import androidx.compose.material.icons.filled.Gavel
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.JsonObjectBuilder
import fail.terrible.dev.hermod.engine.ChannelMakers
import fail.terrible.dev.hermod.engine.ServerChannel
import fail.terrible.dev.hermod.engine.Suspension
import fail.terrible.dev.hermod.engine.Staff
import fail.terrible.dev.hermod.engine.Role
import androidx.compose.material.icons.filled.Tune
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.JsonObject
import fail.terrible.dev.hermod.ui.kit.SwitchRow
import fail.terrible.dev.hermod.ui.kit.Choice
import fail.terrible.dev.hermod.ui.kit.ChoiceSetting
import fail.terrible.dev.hermod.ui.kit.LocalFeedback
import fail.terrible.dev.hermod.ui.kit.ConfirmDialog
import fail.terrible.dev.hermod.engine.EngineEvent
import fail.terrible.dev.hermod.engine.ServerSettings
import fail.terrible.dev.hermod.engine.VoiceQuality
import fail.terrible.dev.hermod.ui.kit.PagedScreen
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import fail.terrible.dev.hermod.ui.kit.AskFirstButton
import fail.terrible.dev.hermod.ui.kit.SectionRow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.focusable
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.ui.kit.FieldKind
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonElement
import fail.terrible.dev.hermod.ui.kit.DialogAction
import fail.terrible.dev.hermod.ui.kit.KitDialog
import fail.terrible.dev.hermod.ui.kit.RadioGroup
import fail.terrible.dev.hermod.engine.AccountInfo
import fail.terrible.dev.hermod.engine.AdminState
import fail.terrible.dev.hermod.engine.Connection
import fail.terrible.dev.hermod.engine.ConnectionState
import fail.terrible.dev.hermod.engine.SignupMode
import fail.terrible.dev.hermod.ui.kit.ButtonStyle
import fail.terrible.dev.hermod.ui.kit.ChoicePicker
import fail.terrible.dev.hermod.ui.kit.Heading
import fail.terrible.dev.hermod.ui.kit.KitButton
import fail.terrible.dev.hermod.ui.kit.KitField
import fail.terrible.dev.hermod.ui.kit.KitNumberField
import kotlinx.serialization.json.put

/**
 * The server's staff tools, as the desktop's: reports and channels for every moderator; accounts,
 * sign-ups, bots, announcements and blocked channel names for admins; the server's settings and
 * restarts for its owners. Each page shows when the engine says the staff role reaches a request
 * of its own ([action]). Laid out as the settings are: a list of pages, Back returning to the list
 * and to the button it left from.
 */
enum class AdminPage(val title: Int, val icon: ImageVector, val action: String, val fields: JsonObjectBuilder.() -> Unit = {}) {
    REPORTS(R.string.admin_reports, Icons.Filled.Flag, "case_detail", { put("id", "") }),
    CHANNELS(R.string.admin_channels, Icons.Filled.Forum, "public_channels"),
    SIGNUPS(R.string.admin_signups, Icons.Filled.HowToReg, "approve", { put("name", "") }),
    ACCOUNTS(R.string.admin_accounts, Icons.Filled.ManageAccounts, "disable", { put("name", "") }),
    BOTS(R.string.admin_bots, Icons.Filled.SmartToy, "approve_bot", { put("name", "") }),
    MESSAGES(R.string.admin_messages, Icons.Filled.Campaign, "announce", { put("text", "") }),
    BLOCKED(R.string.admin_blocked, Icons.Filled.Block, "block_name", { put("name", "") }),
    SETTINGS(R.string.server_settings, Icons.Filled.Tune, "set_settings", { put("change", buildJsonObject {}) }),
    SERVER(R.string.admin_server, Icons.Filled.Dns, "cancel_restart"),
    ;

    fun open(role: Role?) = Staff.may(role, action, fields)
}

@Composable
fun AdminScreen(state: ConnectionState, start: AdminPage? = null, onBack: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(start) }
    var cameFrom by remember { mutableStateOf<AdminPage?>(null) }
    // Back from the page More options opened returns there; from another, to the list of pages.
    val back = {
        val from = page
        when {
            from == AdminPage.REPORTS && state.openedReport != null -> Connection.clearReport()
            from != null && from != start -> {
                cameFrom = from
                page = null
            }
            else -> onBack()
        }
    }
    LaunchedEffect(state.role, state.address) {
        if (page?.open(state.role) == false) page = null
        if (state.role != null) Connection.adminState()
    }
    PagedScreen(stringResource(page?.title ?: R.string.admin_title), page, back) {
                val admin = state.adminState
                when {
                    state.role == null -> Text(stringResource(R.string.admin_not))
                    page == null -> AdminPages(state, cameFrom) { cameFrom = null; page = it }
                    page?.open(state.role) == false -> Text(stringResource(R.string.admin_not))
                    admin == null -> Text(stringResource(R.string.loading))
                    else -> when (page) {
                        AdminPage.REPORTS -> ReportsPage(admin, state.openedReport)
                        AdminPage.CHANNELS -> ChannelsPage(state.serverChannels, state.role)
                        AdminPage.BLOCKED -> BlockedPage(admin)
                        AdminPage.SIGNUPS -> SignupsPage(admin)
                        AdminPage.ACCOUNTS -> AccountsPage(admin, state.role)
                        AdminPage.BOTS -> BotsPage(admin)
                        AdminPage.MESSAGES -> MessagesPage()
                        AdminPage.SETTINGS -> { MailSettings(state.mail); ServerSettingsPage(admin.settings) }
                        AdminPage.SERVER -> ServerPage(state)
                        null -> Unit
                    }
                }
    }
}

@Composable
private fun AdminPages(state: ConnectionState, cameFrom: AdminPage?, open: (AdminPage) -> Unit) {
    val ctx = LocalContext.current
    val uri = LocalUriHandler.current
    val admin = state.adminState
    for (p in AdminPage.entries.filter { it.open(state.role) }) {
        val count = when (p) {
            AdminPage.SIGNUPS -> admin?.pending?.size
            AdminPage.BOTS -> admin?.bots?.size
            AdminPage.REPORTS -> admin?.reports?.size
            else -> null
        }?.takeIf { it > 0 }
        val label = stringResource(p.title)
        SectionRow(
            label = if (count != null) stringResource(R.string.admin_page_waiting, label, count) else label,
            onClick = { open(p) },
            icon = p.icon,
            takeFocus = cameFrom == p,
        )
    }
    state.webPage("/admin")?.let { url ->
        KitButton(icon = Icons.Filled.OpenInBrowser, label = stringResource(R.string.admin_web), onClick = {
            runCatching { uri.openUri(url) }
        })
    }
}

/** Who may sign up (owners), and the sign-ups waiting for an admin. */
@Composable
private fun SignupsPage(admin: AdminState) {
    Heading(stringResource(R.string.admin_waiting))
    ItemsWithButtons(admin.pending, stringResource(R.string.admin_none_waiting), { p ->
        val line = if (p.note.isBlank()) p.name else stringResource(R.string.admin_signup_note, p.name, p.note)
        if (p.verifiedAt == null) line else stringResource(R.string.mail_verified_request, line)
    }) { p ->
        KitButton(
            icon = Icons.Filled.Check, label = stringResource(R.string.admin_approve),
            description = stringResource(R.string.admin_approve_named, p.name),
            onClick = { Connection.admin("approve") { put("name", p.name) } },
        )
        AskFirstButton(
            icon = Icons.Filled.Close, label = stringResource(R.string.admin_reject),
            description = stringResource(R.string.admin_reject_named, p.name),
            question = stringResource(R.string.ask_reject_signup, p.name),
            onConfirm = { Connection.admin("reject") { put("name", p.name) } },
        )
    }
}

/**
 * Every account: disabling or enabling one, for anyone not above this role, and (owners) each one's
 * place on the server's staff.
 */
@Composable
private fun AccountsPage(admin: AdminState, mine: Role?) {
    val setsRoles = Staff.may(mine, "set_role") { put("name", "") }
    var actingOn by remember { mutableStateOf<String?>(null) }
    actingOn?.let { StaffAccountDialog(it, it) { actingOn = null } }
    var pooling by remember { mutableStateOf<String?>(null) }
    pooling?.let { name ->
        OneFieldDialog(
            title = stringResource(R.string.admin_account_pool_named, name),
            label = stringResource(R.string.admin_account_pool_field),
            hint = stringResource(R.string.admin_account_pool_about),
            confirm = stringResource(R.string.save),
            kind = FieldKind.NUMBER,
            allowEmpty = true,
            onDismiss = { pooling = null },
        ) { typed ->
            Connection.admin("set_private_channels") { put("name", name); typed.toIntOrNull()?.let { put("most", it) } }
        }
    }
    var changing by remember { mutableStateOf<Pair<AccountInfo, Role?>?>(null) }
    var filter by remember { mutableStateOf("") }
    KitField(value = filter, onValueChange = { filter = it }, label = stringResource(R.string.filter_accounts), modifier = Modifier.fillMaxWidth())
    ItemsWithButtons(admin.accounts.filter { it.name.contains(filter.trim(), ignoreCase = true) }, stringResource(R.string.admin_no_accounts), { a ->
        listOfNotNull(
            a.name,
            a.role?.let { roleWord(it) },
            stringResource(R.string.admin_is_bot).takeIf { a.bot },
            stringResource(R.string.admin_is_disabled).takeIf { a.disabled },
            a.suspendedUntil?.let { stringResource(R.string.admin_is_suspended, ChannelWords.time(it, System.currentTimeMillis() / 1000)) },
            stringResource(R.string.admin_is_restricted).takeIf { a.restricted },
            stringResource(if (a.localLocked) R.string.admin_is_local_locked else R.string.admin_is_local).takeIf { a.local },
        ).joinToString(", ")
    }) { a ->
        // Nobody acts on someone above their own place; equals may.
        val notAbove = a.role == null || reaches(mine, a.role)
        if (notAbove && Staff.may(mine, "set_local_account") { put("name", a.name); put("local", true) }) {
            if (a.local) {
                KitButton(
                    icon = Icons.Filled.Public, label = stringResource(R.string.admin_account_federate),
                    description = stringResource(R.string.admin_account_federate_named, a.name),
                    onClick = { Connection.admin("set_local_account") { put("name", a.name); put("local", false) } },
                )
            } else {
                AskFirstButton(
                    icon = Icons.Filled.Home, label = stringResource(R.string.admin_account_local),
                    description = stringResource(R.string.admin_account_local_named, a.name),
                    question = stringResource(R.string.admin_account_local_ask, a.name),
                    onConfirm = { Connection.admin("set_local_account") { put("name", a.name); put("local", true) } },
                )
            }
            KitButton(
                icon = Icons.Filled.Lock, label = stringResource(R.string.admin_account_pool),
                description = stringResource(R.string.admin_account_pool_named, a.name),
                onClick = { pooling = a.name },
            )
        }
        if (notAbove) {
            KitButton(
                icon = Icons.Filled.Gavel, label = stringResource(R.string.staff_account_act),
                description = stringResource(R.string.staff_account_act_named, a.name),
                onClick = { actingOn = a.name },
            )
        }
        if (reaches(mine, Role.ADMIN) && notAbove) {
            KitButton(
                icon = Icons.Filled.Delete, label = stringResource(R.string.staff_review_closure),
                description = stringResource(R.string.staff_review_closure_named, a.name),
                onClick = { Connection.reviewClosure(a.name) },
            )
        }
        if (a.disabled) {
            KitButton(
                icon = Icons.Filled.CheckCircle, label = stringResource(R.string.admin_enable),
                description = stringResource(R.string.admin_enable_named, a.name),
                onClick = { Connection.admin("enable") { put("name", a.name) } },
            )
        } else if (notAbove) {
            AskFirstButton(
                icon = Icons.Filled.Block, label = stringResource(R.string.admin_disable),
                description = stringResource(R.string.admin_disable_named, a.name),
                title = stringResource(R.string.admin_disable_title, a.name),
                question = stringResource(R.string.admin_disable_body),
                onConfirm = { Connection.admin("disable") { put("name", a.name) } },
            )
        }
        // Owners make moderators and admins; owners themselves are made on the server, never from
        // the apps, and no owner's role is changed here (the protocol's SetRole).
        if (setsRoles && a.role != Role.OWNER) {
            RolePicker(stringResource(R.string.admin_role_of, a.name), a.role, highest = Role.ADMIN) { changing = a to it }
        }
    }
    changing?.let { (a, role) ->
        ConfirmDialog(
            title = stringResource(R.string.admin_role_of, a.name),
            body = if (role == null) stringResource(R.string.ask_no_role, a.name) else stringResource(R.string.ask_role, a.name, roleWord(role)),
            confirmLabel = stringResource(R.string.admin_role_change),
            onConfirm = { changing = null; Connection.setServerRole(a.name, role) },
            onDismiss = { changing = null },
        )
    }
}

/** A role, as a word to show: "Moderator", "Admin", "Owner". */
@Composable
internal fun roleWord(role: Role): String = stringResource(
    when (role) {
        Role.MODERATOR -> R.string.role_moderator
        Role.ADMIN -> R.string.role_admin
        Role.OWNER -> R.string.role_owner
    },
)

/** A choice of role, none included, up to [highest]: changing it calls [onPick]. */
@Composable
internal fun RolePicker(label: String, current: Role?, highest: Role = Role.OWNER, onPick: (Role?) -> Unit) {
    val choices = listOf<Pair<Role?, String>>(null to stringResource(R.string.role_none)) +
        Role.entries.filter { highest.reaches(it) }.map { it to roleWord(it) }
    ChoicePicker(label = label, choices = choices, current = current, onPick = { if (it != current) onPick(it) })
}

/** A report must be opened separately. The queue never contains evidence. */
@Composable
private fun ReportsPage(admin: AdminState, opened: EngineEvent.CaseDetail?) {
    var actingOn by remember { mutableStateOf<Pair<String, String>?>(null) }
    var receipt by remember { mutableStateOf<Int?>(null) }
    DisposableEffect(Unit) { onDispose { Connection.clearReport() } }
    var lastCase by remember { mutableStateOf<String?>(null) }
    val numbered = admin.reports.zip(admin.reportNumbers)
    val privateLabel = stringResource(R.string.admin_channel_invite_only)
    if (opened == null) {
        // The queue can change while details are open. Follow the case, even if its number changes.
        val last = numbered.firstOrNull { it.first.id == lastCase }?.second
        ItemsWithButtons(numbered, stringResource(R.string.admin_no_reports), { (r, number) ->
            val date = ChannelWords.time(r.at, System.currentTimeMillis() / 1000)
            val consent = stringResource(if (r.forward) R.string.case_can_forward else R.string.case_local)
            stringResource(R.string.admin_report_numbered, number, r.about.name ?: privateLabel, date, reportCategory(r.category), consent)
        }) { (r, number) ->
            key(r.id) {
                KitButton(
                    icon = Icons.Filled.Flag, label = stringResource(R.string.case_read, number),
                    modifier = rememberReturnFocus(number == last),
                    onClick = { Connection.readReport(number) },
                )
            }
        }
        if (admin.moreReports > 0) Text(pluralStringResource(R.plurals.admin_more_reports, admin.moreReports, admin.moreReports))
        receipt?.let { number ->
            KitButton(icon = Icons.Filled.Flag, label = stringResource(R.string.case_reopen, number), onClick = { Connection.readReport(number) })
        }
    }
    opened?.let { (number, detail) ->
        LaunchedEffect(detail.summary.id) { lastCase = detail.summary.id }
        val r = detail.summary
        val name = r.about.name ?: privateLabel
        val subject = stringResource(R.string.case_channel, number)
        key(r.id, detail.revision) {
            Heading(stringResource(R.string.case_details, number, name), modifier = rememberReturnFocus(true).focusable())
            if (detail.from.isNotBlank()) Text(stringResource(R.string.case_from, detail.from))
            detail.forwardedBy?.let { Text(stringResource(R.string.admin_report_from_server, it)) }
            detail.passedTo?.let { Text(stringResource(R.string.admin_report_passed_to, it)) }
            if (detail.note.isNotBlank()) Text(detail.note)
            if (detail.items.isNotEmpty()) Text(pluralStringResource(R.plurals.admin_report_items, detail.items.size, detail.items.size))
            for (item in detail.items) {
                val words = item.text ?: stringResource(R.string.case_voice, (item.millis + 999) / 1000)
                Text(stringResource(R.string.case_item, item.from, words))
            }
            if (r.state == "open") {
                KitButton(
                    icon = Icons.Filled.Check, label = stringResource(R.string.admin_report_dismiss),
                    description = stringResource(R.string.admin_report_dismiss_named, name),
                    onClick = { Connection.staffReport(number, buildJsonObject { put("resolve", "no_action") }) },
                )
                KitButton(
                    icon = Icons.Filled.Gavel, label = stringResource(R.string.admin_report_acted),
                    description = stringResource(R.string.admin_report_acted_named, name),
                    onClick = { Connection.staffReport(number, buildJsonObject { put("resolve", "acted") }) },
                )
                if (r.about.kind == "person" && r.about.name != null) {
                    KitButton(
                        icon = Icons.Filled.ManageAccounts, label = stringResource(R.string.staff_account_act),
                        description = stringResource(R.string.staff_account_act_named, name),
                        onClick = { actingOn = "#$number" to name },
                    )
                }
                if (r.forward && detail.destination != null && detail.forwardedBy == null && detail.passedTo == null) {
                    AskFirstButton(
                        icon = Icons.Filled.Forward, label = stringResource(R.string.admin_report_pass_on),
                        description = stringResource(R.string.admin_report_pass_on_named, name),
                        question = stringResource(R.string.admin_report_pass_on_ask, name),
                        destructive = false,
                        onConfirm = { Connection.staffReport(number, JsonPrimitive("forward")) },
                    )
                }
            }
            if (detail.revision != null) {
                if (r.state == "open") {
                    var suspending by remember { mutableStateOf(false) }
                    KitButton(icon = Icons.Filled.Pause, label = stringResource(R.string.admin_channel_suspend_named, subject),
                        onClick = { suspending = true })
                    if (suspending) OneFieldDialog(
                        title = stringResource(R.string.admin_channel_suspend_named, subject),
                        label = stringResource(R.string.admin_channel_suspend_reason),
                        hint = stringResource(R.string.admin_channel_suspend_about),
                        confirm = stringResource(R.string.admin_channel_suspend),
                        allowEmpty = true, onDismiss = { suspending = false },
                    ) { reason ->
                        receipt = number
                        Connection.caseChannel(number, buildJsonObject { put("Suspend", reason.trim()) })
                    }
                    AskFirstButton(
                        icon = Icons.Filled.Delete, label = stringResource(R.string.channel_delete_named, subject),
                        question = stringResource(R.string.ask_delete_channel, subject),
                        onConfirm = { Connection.caseChannel(number, JsonPrimitive("Close")) },
                    )
                }
                SuspensionButtons(subject, detail.suspensions) { Connection.caseChannel(number, it) }
            }
            KitButton(icon = Icons.Filled.Close, label = stringResource(R.string.case_close), onClick = Connection::clearReport)
        }
    }
    actingOn?.let { (who, said) -> StaffAccountDialog(who, said) { actingOn = null } }
}

/** A report's category, as the apps word it. */
@Composable
private fun reportCategory(category: String): String = stringResource(
    when (category) {
        "spam" -> R.string.report_category_spam
        "hate" -> R.string.report_category_hate
        "sexual" -> R.string.report_category_sexual
        "impersonation" -> R.string.report_category_impersonation
        "illegal" -> R.string.report_category_illegal
        "other" -> R.string.report_category_other
        else -> R.string.report_category_harassment
    },
)

@Composable
private fun SuspensionButtons(subject: String, holds: List<Suspension>, send: (JsonElement) -> Unit) {
    holds.forEachIndexed { index, hold ->
        val number = index + 1
        val label = stringResource(
            if (hold.inherited) R.string.admin_lift_inherited else R.string.admin_lift_channel,
            number, subject,
        )
        val until = hold.until?.let { ChannelWords.time(it, System.currentTimeMillis() / 1000) }
        KitButton(
            icon = Icons.Filled.PlayArrow,
            label = if (until == null) label else stringResource(R.string.admin_hold_time, label, until),
            onClick = { send(buildJsonObject { put("Lift", number) }) },
        )
    }
}

/** Public channels only. Each form belongs to a specific revision. */
@Composable
private fun ChannelsPage(channels: List<ServerChannel>?, role: Role?) {
    val first = channels?.firstOrNull()
    val maySetLimit = remember(role, first) {
        first != null && Staff.may(role, "set_channel_members") {
            put("reference", first.reference)
            put("revision", first.revision)
            put("operation", "")
        }
    }
    val invalidLimit = stringResource(R.string.admin_channel_members_most_invalid)
    LaunchedEffect(Unit) { Connection.serverChannels() }
    var suspending by remember { mutableStateOf<ServerChannel?>(null) }
    var capping by remember { mutableStateOf<ServerChannel?>(null) }
    capping?.takeIf { maySetLimit && channels?.contains(it) == true }?.let { c ->
        OneFieldDialog(
            title = stringResource(R.string.admin_channel_members_most_named, c.name),
            label = stringResource(R.string.admin_channel_members_most_field),
            hint = stringResource(R.string.admin_channel_members_most_about),
            confirm = stringResource(R.string.save),
            kind = FieldKind.NUMBER,
            allowEmpty = true,
            onDismiss = { capping = null },
            validate = { value ->
                invalidLimit.takeIf { value.isNotEmpty() && (value.toIntOrNull() ?: -1) !in 0..100_000 }
            },
        ) { typed -> Connection.memberLimit(c, typed.toIntOrNull()) }
    }
    suspending?.takeIf { channels?.contains(it) == true }?.let { c ->
        val name = c.name
        OneFieldDialog(
            title = stringResource(R.string.admin_channel_suspend_named, name),
            label = stringResource(R.string.admin_channel_suspend_reason),
            hint = stringResource(R.string.admin_channel_suspend_about),
            confirm = stringResource(R.string.admin_channel_suspend),
            allowEmpty = true,
            onDismiss = { suspending = null },
        ) { reason -> Connection.listedChannel(c, buildJsonObject { put("Suspend", reason.trim()) }) }
    }
    if (channels == null) {
        Text(stringResource(R.string.loading))
        return
    }
    ItemsWithButtons(channels.sortedBy { it.name }, stringResource(R.string.admin_no_channels), { c ->
        listOfNotNull(
            c.name,
            pluralStringResource(R.plurals.admin_channel_members, c.members, c.members),
            stringResource(R.string.who_online, c.online),
            c.owners.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.admin_channel_owners, it.joinToString()) },
            stringResource(R.string.admin_channel_suspended).takeIf { c.suspensions.isNotEmpty() },
            stringResource(R.string.admin_delisted).takeIf { c.delisted },
            stringResource(R.string.admin_joins_locked).takeIf { c.joinsLocked },
            c.membersMost?.let { if (it == 0) stringResource(R.string.admin_channel_no_limit) else stringResource(R.string.admin_channel_limit, it) },
        ).joinToString(", ")
    }) { c ->
        val name = c.name
        key(c.reference, c.revision) {
            AskFirstButton(
                icon = Icons.Filled.Delete, label = stringResource(R.string.channel_delete),
                description = stringResource(R.string.channel_delete_named, name),
                question = stringResource(R.string.ask_delete_channel, name),
                onConfirm = { Connection.listedChannel(c, JsonPrimitive("Close")) },
            )
            if (maySetLimit) KitButton(
                icon = Icons.Filled.Groups, label = stringResource(R.string.admin_channel_members_most),
                description = stringResource(R.string.admin_channel_members_most_named, name),
                onClick = { capping = c },
            )
            KitButton(
                icon = Icons.Filled.Public,
                label = stringResource(if (c.delisted) R.string.admin_relist else R.string.admin_delist, name),
                onClick = { Connection.listedChannel(c, buildJsonObject { put("Delist", !c.delisted) }) },
            )
            KitButton(
                icon = Icons.Filled.Lock,
                label = stringResource(if (c.joinsLocked) R.string.admin_unlock else R.string.admin_lock, name),
                onClick = { Connection.listedChannel(c, buildJsonObject { put("LockJoins", !c.joinsLocked) }) },
            )
            SuspensionButtons(name, c.suspensions) { Connection.listedChannel(c, it) }
            KitButton(
                icon = Icons.Filled.Pause, label = stringResource(R.string.admin_channel_suspend),
                description = stringResource(R.string.admin_channel_suspend_named, name),
                onClick = { suspending = c },
            )
        }
    }
}

/** Names nobody may give a new public channel. */
@Composable
private fun BlockedPage(admin: AdminState) {
    var name by rememberSaveable { mutableStateOf("") }
    KitField(value = name, onValueChange = { name = it }, label = stringResource(R.string.admin_block_name_field),
        modifier = Modifier.fillMaxWidth())
    KitButton(icon = Icons.Filled.Block, label = stringResource(R.string.admin_block_name), onClick = {
        if (name.isNotBlank()) Connection.admin("block_name") { put("name", name.trim()) }
        name = ""
    })
    ItemsWithButtons(admin.blockedNames, stringResource(R.string.admin_no_blocked), { it }) { n ->
        KitButton(
            icon = Icons.Filled.Clear, label = stringResource(R.string.admin_unblock_name),
            description = stringResource(R.string.admin_unblock_named, n),
            onClick = { Connection.admin("unblock_name") { put("name", n) } },
        )
    }
}

/** Accounts asking to be marked as bots, and the bots there are. */
@Composable
private fun BotsPage(admin: AdminState) {
    Heading(stringResource(R.string.admin_waiting))
    ItemsWithButtons(admin.bots, stringResource(R.string.admin_none_waiting), { b ->
        if (b.about.isBlank()) b.name else stringResource(R.string.admin_signup_note, b.name, b.about)
    }) { b ->
        KitButton(
            icon = Icons.Filled.Check, label = stringResource(R.string.admin_approve),
            description = stringResource(R.string.admin_approve_named, b.name),
            onClick = { Connection.admin("approve_bot") { put("name", b.name) } },
        )
        AskFirstButton(
            icon = Icons.Filled.Close, label = stringResource(R.string.admin_reject),
            description = stringResource(R.string.admin_reject_named, b.name),
            question = stringResource(R.string.ask_reject_bot, b.name),
            onConfirm = { Connection.admin("reject_bot") { put("name", b.name) } },
        )
    }
    Heading(stringResource(R.string.admin_bots_now))
    ItemsWithButtons(admin.accounts.filter { it.bot }, stringResource(R.string.admin_no_bots), { it.name }) { b ->
        AskFirstButton(
            icon = Icons.Filled.SmartToy, label = stringResource(R.string.admin_unmark_bot),
            description = stringResource(R.string.admin_unmark_bot_named, b.name),
            question = stringResource(R.string.ask_unmark_bot, b.name),
            onConfirm = { Connection.admin("reject_bot") { put("name", b.name) } },
        )
    }
}

/** An announcement to everyone now, and the message of the day. */
@Composable
private fun MessagesPage() {
    var announcement by rememberSaveable { mutableStateOf("") }
    var motd by rememberSaveable { mutableStateOf("") }
    Heading(stringResource(R.string.admin_announce))
    KitField(value = announcement, onValueChange = { announcement = it }, label = stringResource(R.string.admin_announce_text), singleLine = false, modifier = Modifier.fillMaxWidth())
    KitButton(icon = Icons.Filled.Campaign, label = stringResource(R.string.admin_announce_send), enabled = announcement.isNotBlank(), onClick = {
        Connection.admin("announce") { put("text", announcement.trim()) }
        announcement = ""
    })
    Heading(stringResource(R.string.motd_title))
    KitField(value = motd, onValueChange = { motd = it }, label = stringResource(R.string.admin_motd_text), singleLine = false, modifier = Modifier.fillMaxWidth())
    KitButton(icon = Icons.Filled.Save, label = stringResource(R.string.admin_motd_set), enabled = motd.isNotBlank(), onClick = {
        Connection.admin("set_motd") { put("motd", motd.trim()) }
    })
    AskFirstButton(icon = Icons.Filled.Clear, label = stringResource(R.string.admin_motd_clear),
        question = stringResource(R.string.ask_clear_motd), onConfirm = { Connection.admin("set_motd") })
}

/**
 * The owners' Server settings, as the desktop's dialog: the name, who may sign up, the longest
 * turn, how much history is kept, invitations and announcements. Saved together; checked first
 * as the server will check them, and asked about first when less history would be kept, since
 * the rest is then deleted for everyone.
 */
@Composable
private fun ServerSettingsPage(now: ServerSettings) {
    val tell = LocalFeedback.current
    val unchanged = stringResource(R.string.server_settings_unchanged)
    var name by rememberSaveable(now) { mutableStateOf(now.name.orEmpty()) }
    var description by rememberSaveable(now) { mutableStateOf(now.description.orEmpty()) }
    var accent by rememberSaveable(now) { mutableStateOf(now.accent.orEmpty()) }
    var accentDark by rememberSaveable(now) { mutableStateOf(now.accentDark.orEmpty()) }
    var signups by rememberSaveable(now) { mutableStateOf(now.signups) }
    var talk by rememberSaveable(now) { mutableIntStateOf(now.talkSeconds) }
    var textDays by rememberSaveable(now) { mutableIntStateOf(now.history.textDays.asInt()) }
    var textCount by rememberSaveable(now) { mutableIntStateOf(now.history.textCount.asInt()) }
    var voiceHours by rememberSaveable(now) { mutableIntStateOf(now.history.voiceHours.asInt()) }
    var voiceCount by rememberSaveable(now) { mutableIntStateOf(now.history.voiceCount.asInt()) }
    var members by rememberSaveable(now) { mutableStateOf(now.invites.members) }
    var inviteDays by rememberSaveable(now) { mutableIntStateOf(now.invites.days) }
    var perMember by rememberSaveable(now) { mutableIntStateOf(now.invites.perMember) }
    var announceDays by rememberSaveable(now) { mutableIntStateOf(now.announcementDays) }
    var refreshHours by rememberSaveable(now) { mutableIntStateOf(now.refreshHours) }
    var idleDays by rememberSaveable(now) { mutableIntStateOf(now.idleDays) }
    var voiceQuality by rememberSaveable(now) { mutableStateOf(now.voiceQuality) }
    var voicePacketMs by rememberSaveable(now) { mutableIntStateOf(now.voicePacketMs) }
    var publicMakers by rememberSaveable(now) { mutableStateOf(now.channels.public) }
    var privateMakers by rememberSaveable(now) { mutableStateOf(now.channels.private) }
    var privatePerAccount by rememberSaveable(now) { mutableIntStateOf(now.channels.privatePerAccount) }
    var privateMembers by rememberSaveable(now) { mutableIntStateOf(now.channels.privateMembers) }
    var publicMembers by rememberSaveable(now) { mutableIntStateOf(now.channels.publicMembers) }
    var autoJoin by rememberSaveable(now) { mutableStateOf(now.channels.autoJoin.joinToString(", ")) }
    var lessHistory by remember { mutableStateOf<JsonObject?>(null) }

    KitField(value = name, onValueChange = { name = it }, label = stringResource(R.string.server_settings_name),
        hint = stringResource(R.string.server_settings_name_about), modifier = Modifier.fillMaxWidth())
    KitField(value = description, onValueChange = { description = it }, label = stringResource(R.string.server_settings_description),
        hint = stringResource(R.string.server_settings_description_about), singleLine = false, modifier = Modifier.fillMaxWidth())
    KitField(value = accent, onValueChange = { accent = it }, label = stringResource(R.string.server_settings_accent),
        hint = stringResource(R.string.server_settings_accent_about), modifier = Modifier.fillMaxWidth())
    KitField(value = accentDark, onValueChange = { accentDark = it }, label = stringResource(R.string.server_settings_accent_dark),
        hint = stringResource(R.string.server_settings_accent_about), modifier = Modifier.fillMaxWidth())
    ChoiceSetting(
        label = stringResource(R.string.admin_signup_mode),
        choices = listOf(
            Choice(SignupMode.CLOSED, stringResource(R.string.admin_signup_closed)),
            Choice(SignupMode.APPROVAL, stringResource(R.string.admin_signup_approval)),
            Choice(SignupMode.OPEN, stringResource(R.string.admin_signup_open)),
        ),
        selected = signups,
        onSelect = { signups = it },
    )
    KitNumberField(value = talk, range = 1..600, onCommit = { talk = it }, label = stringResource(R.string.admin_talk_seconds),
        hint = stringResource(R.string.server_settings_talk_about))
    ChoiceSetting(
        label = stringResource(R.string.server_settings_voice_quality),
        choices = listOf(
            Choice(VoiceQuality.MINIMAL, stringResource(R.string.settings_quality_minimal), stringResource(R.string.settings_quality_minimal_about)),
            Choice(VoiceQuality.ULTRA_LOW, stringResource(R.string.settings_quality_ultra_low), stringResource(R.string.settings_quality_ultra_low_about)),
            Choice(VoiceQuality.VERY_LOW, stringResource(R.string.settings_quality_very_low), stringResource(R.string.settings_quality_very_low_about)),
            Choice(VoiceQuality.LOW, stringResource(R.string.settings_quality_low), stringResource(R.string.settings_quality_low_about)),
            Choice(VoiceQuality.MEDIUM, stringResource(R.string.settings_quality_medium), stringResource(R.string.settings_quality_medium_about)),
            Choice(VoiceQuality.STANDARD, stringResource(R.string.settings_quality_standard), stringResource(R.string.settings_quality_standard_about)),
            Choice(VoiceQuality.HIGH, stringResource(R.string.settings_quality_high), stringResource(R.string.settings_quality_high_about)),
            Choice(VoiceQuality.UHQ, stringResource(R.string.settings_quality_uhq), stringResource(R.string.settings_quality_uhq_about)),
        ),
        selected = voiceQuality,
        onSelect = { voiceQuality = it },
    )
    Text(stringResource(R.string.server_settings_voice_quality_about))
    ChoiceSetting(
        label = stringResource(R.string.server_settings_voice_packets),
        choices = listOf(
            Choice(10, stringResource(R.string.settings_packets_10), stringResource(R.string.settings_packets_10_about)),
            Choice(20, stringResource(R.string.settings_packets_20), stringResource(R.string.settings_packets_20_about)),
            Choice(40, stringResource(R.string.settings_packets_40), stringResource(R.string.settings_packets_40_about)),
        ),
        selected = voicePacketMs,
        onSelect = { voicePacketMs = it },
    )
    Text(stringResource(R.string.server_settings_voice_packets_about))
    Heading(stringResource(R.string.server_settings_history))
    KitNumberField(value = textDays, range = 0..3650, onCommit = { textDays = it }, label = stringResource(R.string.server_settings_text_days))
    KitNumberField(value = textCount, range = 0..1_000_000, onCommit = { textCount = it }, label = stringResource(R.string.server_settings_text_count))
    KitNumberField(value = voiceHours, range = 0..8760, onCommit = { voiceHours = it }, label = stringResource(R.string.server_settings_voice_hours))
    KitNumberField(value = voiceCount, range = 0..100_000, onCommit = { voiceCount = it }, label = stringResource(R.string.server_settings_voice_count))
    Heading(stringResource(R.string.server_settings_invites))
    SwitchRow(label = stringResource(R.string.server_settings_members_invite), checked = members, onCheckedChange = { members = it })
    KitNumberField(value = inviteDays, range = 1..365, onCommit = { inviteDays = it }, label = stringResource(R.string.server_settings_invite_days))
    KitNumberField(value = perMember, range = 0..1000, onCommit = { perMember = it }, label = stringResource(R.string.server_settings_per_member))
    KitNumberField(value = announceDays, range = 1..365, onCommit = { announceDays = it }, label = stringResource(R.string.server_settings_announcement_days))
    KitNumberField(value = refreshHours, range = 4..168, onCommit = { refreshHours = it }, label = stringResource(R.string.server_settings_refresh_hours))
    KitNumberField(value = idleDays, range = 30..365, onCommit = { idleDays = it }, label = stringResource(R.string.server_settings_idle_days))
    Heading(stringResource(R.string.server_settings_channels))
    val makers = listOf(
        Choice(ChannelMakers.EVERYONE, stringResource(R.string.makers_everyone)),
        Choice(ChannelMakers.STAFF, stringResource(R.string.makers_staff)),
        Choice(ChannelMakers.ADMINS, stringResource(R.string.makers_admins)),
        Choice(ChannelMakers.NOBODY, stringResource(R.string.makers_nobody)),
    )
    ChoiceSetting(stringResource(R.string.server_settings_public_makers), makers, publicMakers, { publicMakers = it })
    ChoiceSetting(stringResource(R.string.server_settings_private_makers), makers, privateMakers, { privateMakers = it })
    KitNumberField(value = privatePerAccount, range = 0..100_000, onCommit = { privatePerAccount = it }, label = stringResource(R.string.server_settings_private_per_account),
        hint = stringResource(R.string.server_settings_private_per_account_about))
    KitNumberField(value = privateMembers, range = 0..100_000, onCommit = { privateMembers = it }, label = stringResource(R.string.server_settings_private_members),
        hint = stringResource(R.string.server_settings_private_members_about))
    KitNumberField(value = publicMembers, range = 0..100_000, onCommit = { publicMembers = it }, label = stringResource(R.string.server_settings_public_members),
        hint = stringResource(R.string.server_settings_public_members_about))
    KitField(value = autoJoin, onValueChange = { autoJoin = it }, label = stringResource(R.string.server_settings_auto_join),
        hint = stringResource(R.string.server_settings_auto_join_about), modifier = Modifier.fillMaxWidth())

    KitButton(icon = Icons.Filled.Save, label = stringResource(R.string.save), style = ButtonStyle.FILLED, onClick = {
        // Only what changed, as the server's SettingsChange takes it.
        val change = buildJsonObject {
            val typed = name.trim()
            if (typed != now.name.orEmpty()) put("name", typed)
            val described = description.trim().replace(Regex("\\s+"), " ")
            if (described != now.description.orEmpty()) put("description", described)
            // The server checks each color's contrast and says which background one fails against.
            val light = accent.trim().lowercase()
            if (light != now.accent.orEmpty()) put("accent", light)
            val dark = accentDark.trim().lowercase()
            if (dark != now.accentDark.orEmpty()) put("accent_dark", dark)
            if (signups != now.signups) put("signups", EngineEvent.json.encodeToJsonElement(SignupMode.serializer(), signups))
            if (talk != now.talkSeconds) put("talk_seconds", talk)
            if (voiceQuality != now.voiceQuality) put("voice_quality", EngineEvent.json.encodeToJsonElement(VoiceQuality.serializer(), voiceQuality))
            if (voicePacketMs != now.voicePacketMs) put("voice_packet_ms", voicePacketMs)
            if (textDays.toLong() != now.history.textDays) put("text_days", textDays)
            if (textCount.toLong() != now.history.textCount) put("text_count", textCount)
            if (voiceHours.toLong() != now.history.voiceHours) put("voice_hours", voiceHours)
            if (voiceCount.toLong() != now.history.voiceCount) put("voice_count", voiceCount)
            if (members != now.invites.members) put("members_invite", members)
            if (inviteDays != now.invites.days) put("invite_days", inviteDays)
            if (perMember != now.invites.perMember) put("invites_per_member", perMember)
            if (announceDays != now.announcementDays) put("announcement_days", announceDays)
            if (refreshHours != now.refreshHours) put("refresh_hours", refreshHours)
            if (idleDays != now.idleDays) put("idle_days", idleDays)
            val makersJson = { m: ChannelMakers -> EngineEvent.json.encodeToJsonElement(ChannelMakers.serializer(), m) }
            if (publicMakers != now.channels.public) put("public_channels", makersJson(publicMakers))
            if (privateMakers != now.channels.private) put("private_channels", makersJson(privateMakers))
            if (privatePerAccount != now.channels.privatePerAccount) put("private_channels_per_account", privatePerAccount)
            if (privateMembers != now.channels.privateMembers) put("private_members_per_channel", privateMembers)
            if (publicMembers != now.channels.publicMembers) put("public_members_per_channel", publicMembers)
            val joins = autoJoin.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            if (joins != now.channels.autoJoin) put("auto_join", buildJsonArray { joins.forEach { add(it) } })
        }
        val check = Connection.checkServerSettings(now, change)
        when {
            check.problem != null -> tell(check.problem!!)
            !check.changes -> tell(unchanged)
            check.lessHistory -> lessHistory = change
            else -> Connection.setServerSettings(change)
        }
    })
    lessHistory?.let { change ->
        ConfirmDialog(
            title = stringResource(R.string.server_settings),
            body = stringResource(R.string.server_settings_less_history),
            confirmLabel = stringResource(R.string.save),
            onConfirm = { lessHistory = null; Connection.setServerSettings(change) },
            onDismiss = { lessHistory = null },
        )
    }
}

/** The owners' own: restarting the server. */
@Composable
private fun ServerPage(state: ConnectionState) {
    // Owners pair other servers with this one: a ticket, shown once, for that server's operator.
    if (state.role == Role.OWNER) {
        var minutes by rememberSaveable { mutableIntStateOf(30) }
        var shown by remember { mutableStateOf(false) }
        Heading(stringResource(R.string.pair_heading))
        Text(stringResource(R.string.pair_about))
        KitNumberField(value = minutes, range = 1..1440, onCommit = { minutes = it }, label = stringResource(R.string.pair_minutes),
            hint = stringResource(R.string.pair_minutes_about))
        KitButton(icon = Icons.Filled.Link, label = stringResource(R.string.pair_make), onClick = { Connection.pairTicket(minutes); shown = true })
        val ticket = state.pairTicket
        if (shown && ticket != null) {
            LinkDialog(
                title = stringResource(R.string.pair_heading),
                about = ticket.about,
                link = ticket.link,
                secret = true,
                shareable = true,
                onDismiss = { Connection.forgetPairTicket(); shown = false },
            )
        }
    }
    var restartIn by rememberSaveable { mutableIntStateOf(5) }
    var reason by rememberSaveable { mutableStateOf("") }
    Heading(stringResource(R.string.admin_restart))
    KitNumberField(value = restartIn, range = 1..60, onCommit = { restartIn = it }, label = stringResource(R.string.admin_restart_minutes))
    KitField(value = reason, onValueChange = { reason = it }, label = stringResource(R.string.admin_restart_reason), modifier = Modifier.fillMaxWidth())
    AskFirstButton(icon = Icons.Filled.RestartAlt, label = stringResource(R.string.admin_restart_plan),
        question = pluralStringResource(R.plurals.ask_restart, restartIn, restartIn), onConfirm = {
        Connection.admin("plan_restart") {
            put("seconds", restartIn * 60)
            if (reason.isNotBlank()) put("reason", reason.trim())
        }
    })
    KitButton(icon = Icons.Filled.Cancel, label = stringResource(R.string.admin_restart_cancel), onClick = { Connection.admin("cancel_restart") })
}

/** Suspension lengths offered, in seconds, as the desktop's. */
private val SUSPEND_FOR = listOf(3600L, 86_400L, 3 * 86_400L, 7 * 86_400L, 30 * 86_400L)

/**
 * What the server's staff do to an account ([who], a name, an address or `#N` for whoever report
 * N is about; [said] names them): warn, suspend, keep out of public channels, or undo either.
 */
@Composable
private fun StaffAccountDialog(who: String, said: String, onDismiss: () -> Unit) {
    var act by remember { mutableStateOf("warn") }
    var text by remember { mutableStateOf("") }
    var length by remember { mutableLongStateOf(SUSPEND_FOR[1]) }
    val needed = stringResource(R.string.field_needed)
    KitDialog(
        title = stringResource(R.string.staff_account_title, said),
        onDismiss = onDismiss,
        confirm = DialogAction(
            stringResource(R.string.staff_account_do),
            destructive = act == "suspend" || act == "restrict",
            blockedBy = needed.takeIf { act == "warn" && text.isBlank() },
        ) {
            val sent: JsonElement = when (act) {
                "warn" -> buildJsonObject { put("warn", buildJsonObject { put("text", text.trim()) }) }
                "suspend" -> buildJsonObject { put("suspend", buildJsonObject { put("seconds", length); put("reason", text.trim()) }) }
                "restrict" -> buildJsonObject { put("restrict", buildJsonObject { put("reason", text.trim()) }) }
                else -> JsonPrimitive(act)
            }
            Connection.staffAccount(who, sent)
            onDismiss()
        },
    ) {
        RadioGroup(
            listOf(
                Choice("warn", stringResource(R.string.staff_account_warn), stringResource(R.string.staff_account_warn_about)),
                Choice("suspend", stringResource(R.string.staff_account_suspend), stringResource(R.string.staff_account_suspend_about)),
                Choice("unsuspend", stringResource(R.string.staff_account_unsuspend)),
                Choice("restrict", stringResource(R.string.staff_account_restrict), stringResource(R.string.staff_account_restrict_about)),
                Choice("unrestrict", stringResource(R.string.staff_account_unrestrict)),
            ),
            act,
            { act = it },
        )
        if (act == "suspend") {
            ChoiceSetting(
                stringResource(R.string.staff_account_how_long, said),
                SUSPEND_FOR.map { s ->
                    Choice(s, when (s) {
                        3600L -> stringResource(R.string.link_lasts_hour)
                        86_400L -> stringResource(R.string.link_lasts_day)
                        3 * 86_400L -> stringResource(R.string.staff_account_three_days)
                        7 * 86_400L -> stringResource(R.string.link_lasts_week)
                        else -> stringResource(R.string.staff_account_thirty_days)
                    })
                },
                length,
                { length = it },
            )
        }
        if (act == "warn" || act == "suspend" || act == "restrict") {
            KitField(
                value = text,
                onValueChange = { text = it },
                label = stringResource(
                    when (act) {
                        "warn" -> R.string.staff_account_warning
                        "suspend" -> R.string.staff_account_reason_told
                        else -> R.string.staff_account_reason_record
                    },
                ),
                singleLine = false,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** A retention's number as the fields take it: "as long as the server allows" is the most they hold. */
private fun Long.asInt(): Int = coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
