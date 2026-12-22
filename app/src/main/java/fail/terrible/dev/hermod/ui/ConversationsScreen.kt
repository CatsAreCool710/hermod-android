// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Mic
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import fail.terrible.dev.hermod.ui.kit.IconMenuItem
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.AccountCircle
import fail.terrible.dev.hermod.ui.kit.TopAction
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.HearingDisabled
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Circle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import fail.terrible.dev.hermod.ui.kit.InfoDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.activity.compose.BackHandler
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.material3.adaptive.navigation.NavigableListDetailPaneScaffold
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import fail.terrible.dev.hermod.engine.SortOrder
import fail.terrible.dev.hermod.engine.Target
import fail.terrible.dev.hermod.engine.find
import fail.terrible.dev.hermod.ui.kit.Choice
import fail.terrible.dev.hermod.ui.kit.Heading
import fail.terrible.dev.hermod.ui.kit.RadioGroup
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.engine.Connection
import fail.terrible.dev.hermod.engine.ConnectionState
import fail.terrible.dev.hermod.ui.kit.ActionsMenuButton
import fail.terrible.dev.hermod.ui.kit.announcedWhenSettled
import androidx.compose.material3.IconButton
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import fail.terrible.dev.hermod.ui.kit.ChoiceChips
import fail.terrible.dev.hermod.ui.kit.KitButton
import fail.terrible.dev.hermod.ui.kit.KitSheet
import fail.terrible.dev.hermod.ui.kit.SwitchRow
import fail.terrible.dev.hermod.ui.kit.focusHighlight
import fail.terrible.dev.hermod.ui.kit.returnAfter
import fail.terrible.dev.hermod.ui.kit.rememberTellScreenReader

/**
 * The lists, as bottom tabs (see [MainTab]), and the open conversation.
 * On a phone held upright a conversation opens over the lists, and Back returns to them; on a wide
 * screen (landscape, a tablet) it opens beside them. Android's list-and-detail layout chooses.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun ConversationsScreen(state: ConnectionState, menu: MainMenu) {
    val navigator = rememberListDetailPaneScaffoldNavigator<String>()
    val scope = rememberCoroutineScope()
    val singlePane = navigator.scaffoldValue[ListDetailPaneScaffoldRole.List] == PaneAdaptedValue.Hidden ||
        navigator.scaffoldValue[ListDetailPaneScaffoldRole.Detail] == PaneAdaptedValue.Hidden
    val shownKey = navigator.currentDestination?.contentKey
    val listShownAlone = singlePane && navigator.currentDestination?.pane == ListDetailPaneScaffoldRole.List
    // Back to the lists on a phone: the conversation is closed, so its messages count as unread.
    LaunchedEffect(listShownAlone) { if (listShownAlone) Connection.close() }
    // Back from a conversation shown alone returns to the lists. Said here as well as by the
    // scaffold, which listens for back through a newer system than this app's activity has.
    BackHandler(enabled = navigator.canNavigateBack()) { scope.launch { navigator.navigateBack() } }
    // The service's notification has Talk, Reply and Quit.
    NavigableListDetailPaneScaffold(
        navigator = navigator,
        listPane = {
            NamedPane(stringResource(R.string.pane_conversations)) {
                ListsPane(state, menu) { target ->
                    Connection.open(target)
                    scope.launch { navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, target.toJson()) }
                }
            }
        },
        detailPane = {
            val target = shownKey?.let { runCatching { Target.fromJson(it) }.getOrNull() }
            // Named by the conversation open, or as the place one opens.
            NamedPane(target?.let { conversationName(LocalContext.current.resources, state, it) } ?: stringResource(R.string.pane_conversation)) {
                if (target == null) {
                    Text(stringResource(R.string.choose_conversation), Modifier.padding(24.dp))
                } else {
                    // After the app was away, the engine is asked for the history again.
                    LaunchedEffect(target) { if (state.open != target) Connection.open(target) }
                    ConversationScreen(
                        state,
                        target,
                        onBack = if (singlePane) ({ scope.launch { navigator.navigateBack() } }) else null,
                    )
                }
            }
        },
    )
}

/**
 * The lists as bottom tabs (Contacts, Channels, Requests), with More options for the tab shown.
 * Each tab keeps its own place in its list. [onOpen] opens a conversation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListsPane(state: ConnectionState, menu: MainMenu, onOpen: (Target) -> Unit) {
    val res = LocalContext.current.resources
    val context = LocalContext.current
    val phone by fail.terrible.dev.hermod.settings.Phone.settings.collectAsState()
    val input = TabsInput.of(state, phone.tabsOff)
    val shown = MainTabs.shown(input)
    var chosen by rememberSaveable { mutableStateOf(MainTab.CONTACTS) }
    val tab = chosen.takeIf { it in shown } ?: shown.first()
    // Sort and show: the order (the account's, or this phone's own) and the tab's filter.
    var sortOpen by rememberSaveable { mutableStateOf(false) }
    val sorts = tab != MainTab.REQUESTS
    val show = ListFilter.of(tab)
    val tell = rememberTellScreenReader()
    val tabFull = stringResource(tabFullName(tab))
    val showingAll = stringResource(R.string.showing_all, tabFull)
    fun showOn(t: MainTab, s: ListShow) {
        if (s == ListFilter.of(t)) return
        ListFilter.set(t, s)
        tell(
            when (s) {
                ListShow.ALL -> showingAll
                ListShow.UNREAD -> res.getQuantityString(R.plurals.showing_unread, waitingCount(state, t), tabFull, waitingCount(state, t))
                ListShow.ONLINE -> res.getQuantityString(R.plurals.showing_online, onlineCount(state, t), tabFull, onlineCount(state, t))
            },
        )
    }
    if (sortOpen && sorts) SortAndShowSheet(state, show, { showOn(tab, it) }) { sortOpen = false }
    var action by rememberSaveable { mutableStateOf<ListAction?>(null) }
    // Created channels start as the tab's kind; the tab is chosen further down.
    var dialogTab by remember { mutableStateOf<MainTab?>(null) }
    action?.let { ListActionDialog(it, state, onDismiss = { action = null }, tab = dialogTab) }
    // The guide's address, when no browser could open it.
    var unopened by rememberSaveable { mutableStateOf<String?>(null) }
    unopened?.let { url ->
        InfoDialog(title = stringResource(R.string.menu_help), onDismiss = { unopened = null }) {
            Text(stringResource(R.string.about_no_browser, url))
        }
    }
    // Each tab's own place in its list, kept while another is shown.
    val places = MainTab.entries.associateWith { t ->
        rememberSaveable(saver = LazyListState.Saver, key = "list-${t.name}") { LazyListState() }
    }
    var forRow by remember { mutableStateOf<Pair<Target, String>?>(null) }
    forRow?.let { (target, name) ->
        ConversationSettingsScreen(state, target, name) { forRow = null }
        return
    }
    val mayReports = state.role != null && AdminPage.REPORTS.open(state.role)
    val maySettings = state.role != null && AdminPage.SETTINGS.open(state.role)
    // The tabs come before the list for a screen reader, though they are at the bottom, so
    // reaching them does not take a swipe for every row: the top bar, the tabs, then the list.
    Scaffold(
        modifier = Modifier.semantics { isTraversalGroup = true },
        topBar = {
            TopAppBar(
                modifier = Modifier.semantics { traversalIndex = -2f },
                title = { Text(state.address) },
                actions = {
                    TopAction(stringResource(R.string.settings_account), Icons.Filled.AccountCircle, menu.account)
                    TopAction(stringResource(R.string.settings_title), Icons.Filled.Settings, menu.settings)
                    if (sorts) {
                        IconButton(onClick = { sortOpen = true }, modifier = Modifier.returnAfter(sortOpen).focusHighlight()) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = sortAndShowName(state, show))
                        }
                    }
                    ActionsMenuButton(stringResource(R.string.more_options)) { close ->
                        for (item in MainTabs.menu(
                            tab, state.role, mayReports, maySettings,
                            mayCreate = NewChannelKinds.offered(
                                tab.kind, state.channelLimits?.public?.allowed == true, state.localAccount,
                            ).isNotEmpty(),
                            mayUndo = System.currentTimeMillis() < state.undoUntil,
                        )) {
                            // Those two routes live together under Join channel.
                            if (item == MenuItem.JOIN_LINK || item == MenuItem.PUBLIC_LIST) continue
                            val (label, icon) = menuLabel(item, state)
                            IconMenuItem(label, icon) {
                                close()
                                when (item) {
                                    MenuItem.CREATE_CHANNEL -> { dialogTab = tab; action = ListAction.NEW_CHANNEL }
                                    MenuItem.FIND_CHANNEL -> action = ListAction.ADD_CHANNEL
                                    MenuItem.ADD_CONTACT -> action = ListAction.ADD_CONTACT
                                    MenuItem.JOIN_LINK -> action = ListAction.JOIN_LINK
                                    MenuItem.PUBLIC_LIST -> action = ListAction.PUBLIC_LIST
                                    MenuItem.LISTENING -> action = ListAction.LISTENING
                                    MenuItem.SHARE_CONTACT_LINK -> action = ListAction.CONTACT_LINK
                                    MenuItem.CONTACT_LINKS -> action = ListAction.CONTACT_LINKS
                                    MenuItem.MARK_ALL_READ -> Connection.markRead(null)
                                    MenuItem.UNDO_MARK -> Connection.undoMark()
                                    MenuItem.STATUS -> action = ListAction.STATUS
                                    MenuItem.DEAFEN -> Connection.setDeafened(!state.deafened)
                                    MenuItem.VOICE_ACTIVITY -> Connection.setVox(!state.vox)
                                    MenuItem.MESSAGE_OF_THE_DAY -> action = ListAction.MOTD
                                    MenuItem.REPORTS -> menu.admin(AdminPage.REPORTS)
                                    MenuItem.SERVER_SETTINGS -> menu.admin(AdminPage.SETTINGS)
                                    MenuItem.SERVER_STAFF -> menu.admin(null)
                                    MenuItem.SETTINGS -> menu.settings()
                                    MenuItem.HELP -> if (!openInBrowser(context, GUIDE)) unopened = GUIDE
                                    MenuItem.ABOUT -> menu.about()
                                    MenuItem.EXIT -> menu.exit()
                                }
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar(Modifier.semantics { traversalIndex = -1f }) {
                for (t in shown) {
                    val name = stringResource(tabName(t))
                    val full = stringResource(tabFullName(t))
                    val count = MainTabs.newCount(t, input)
                    val spoken = if (count > 0) stringResource(R.string.tab_new, full, count) else full
                    NavigationBarItem(
                        selected = t == tab,
                        onClick = { chosen = t },
                        icon = {
                            BadgedBox(badge = {
                                // Said with the tab's name instead, as "Requests, 2 new".
                                if (count > 0) Badge(Modifier.clearAndSetSemantics {}) { Text("$count") }
                            }) { Icon(tabIcon(t), contentDescription = null) }
                        },
                        label = { Text(name, Modifier.clearAndSetSemantics { contentDescription = spoken }) },
                    )
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (state.phase == ConnectionState.Phase.RECONNECTING) {
                val text = stringResource(R.string.reconnecting)
                Text(text, Modifier.padding(16.dp).announcedWhenSettled(text), color = MaterialTheme.colorScheme.error)
            }
            // Read out when it came (Connection); kept here to be found again.
            state.warning?.let { Text(it, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.error) }
            if (tab == MainTab.REQUESTS) {
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = places.getValue(tab), contentPadding = PaddingValues(16.dp)) {
                    item { RequestsList(state) }
                }
                return@Column
            }
            val channels = MainTabs.channelsOn(tab, state.channels)
            // The filter, as chips, for the one most used in a tap: the same as Show in Sort and show.
            ChoiceChips(
                listOf(
                    Choice(ListShow.ALL, stringResource(R.string.chip_all)),
                    Choice(ListShow.UNREAD, stringResource(R.string.chip_unread)),
                    Choice(ListShow.ONLINE, stringResource(R.string.chip_online)),
                ),
                show,
                { showOn(tab, it) },
                Modifier.padding(horizontal = 16.dp),
            )
            // The list's heading says the filter when there is one: "Contacts, online only".
            Heading(
                when (show) {
                    ListShow.ALL -> tabFull
                    ListShow.UNREAD -> stringResource(R.string.list_heading_unread, tabFull)
                    ListShow.ONLINE -> stringResource(R.string.list_heading_online, tabFull)
                },
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            // How many are online, and turns missed, before the list.
            Text(
                if (tab == MainTab.CONTACTS) ConversationRows.contactsTab(res, state.contacts, state.missed)
                else ConversationRows.channelsTab(res, channels, state.missed),
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge,
            )
            // In the order the engine sends: pinned first, then as the lists are sorted; filtered
            // as Show says, keeping the conversation open.
            val rows: List<Row> = if (tab.showsChannels) {
                ListFilter.filter(channels, show, { it.target }, ListFilter::online, state.open, { ListFilter.waiting(it.target, state.missed, state.unread) }).map {
                    Row(it.target, ChannelWords.spoken(it), ConversationRows.channel(res, it, state.missed[it.target] ?: 0, state.unread[it.target] ?: 0), it.pinned, it.localPinned)
                }
            } else {
                ListFilter.filter(state.contacts, show, { it.target }, ListFilter::online, state.open, { ListFilter.waiting(it.target, state.missed, state.unread) }).map {
                    Row(
                        it.target, ConversationRows.contactName(res, it, state.address.substringAfter('@', "").ifEmpty { null }),
                        ConversationRows.contact(res, it, state.missed[it.target] ?: 0, state.unread[it.target] ?: 0, state.address),
                        it.pinned, it.localPinned,
                    )
                }
            }
            if (rows.isEmpty() && show != ListShow.ALL && (channels.isNotEmpty() || (tab == MainTab.CONTACTS && state.contacts.isNotEmpty()))) {
                Text(stringResource(if (show == ListShow.UNREAD) R.string.filter_empty_unread else R.string.filter_empty, tabFull), Modifier.padding(16.dp))
                KitButton(label = stringResource(R.string.filter_show_all), onClick = { showOn(tab, ListShow.ALL) }, modifier = Modifier.padding(horizontal = 16.dp))
            } else if (rows.isEmpty()) {
                Text(
                    stringResource(tabEmpty(tab)),
                    Modifier.padding(16.dp),
                )
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = places.getValue(tab)) {
                items(rows, key = { it.target.toJson() }) { row ->
                    ConversationRow(row, state, row.target == state.open, onOpen) { forRow = row.target to row.name }
                }
            }
        }
    }
}

/** The user guide, which Help opens. */
private const val GUIDE = "https://github.com/CatsAreCool710/hermod-android/blob/dev/docs/index.md"

/** A tab's short name, shown under its icon. */
private fun tabName(tab: MainTab) = when (tab) {
    MainTab.CONTACTS -> R.string.lists_contacts
    MainTab.PRIVATE -> R.string.tab_private
    MainTab.PUBLIC -> R.string.tab_public
    MainTab.LOCAL -> R.string.tab_local
    MainTab.REQUESTS -> R.string.tab_requests
}

/** A tab's whole name, as it's said: "Private channels". */
private fun tabFullName(tab: MainTab) = when (tab) {
    MainTab.PRIVATE -> R.string.tab_private_full
    MainTab.PUBLIC -> R.string.tab_public_full
    MainTab.LOCAL -> R.string.tab_local_full
    else -> tabName(tab)
}

private fun tabEmpty(tab: MainTab) = when (tab) {
    MainTab.PRIVATE -> R.string.lists_no_private
    MainTab.PUBLIC -> R.string.lists_no_public
    MainTab.LOCAL -> R.string.lists_no_local
    else -> R.string.lists_no_contacts
}

private fun tabIcon(tab: MainTab) = when (tab) {
    MainTab.CONTACTS -> Icons.Filled.People
    MainTab.PRIVATE -> Icons.Filled.Lock
    MainTab.PUBLIC -> Icons.Filled.Public
    MainTab.LOCAL -> Icons.Filled.Home
    MainTab.REQUESTS -> Icons.Filled.Mail
}

/** A menu item's words and icon; Deafen and voice activity say what choosing them does now. */
@Composable
private fun menuLabel(item: MenuItem, state: ConnectionState): Pair<String, ImageVector> = when (item) {
    MenuItem.CREATE_CHANNEL -> stringResource(R.string.menu_new_channel) to Icons.Filled.AddCircle
    MenuItem.FIND_CHANNEL -> stringResource(R.string.menu_add_channel) to Icons.Filled.Tag
    MenuItem.ADD_CONTACT -> stringResource(R.string.menu_add_contact) to Icons.Filled.PersonAdd
    MenuItem.JOIN_LINK -> stringResource(R.string.menu_join_link) to Icons.Filled.QrCodeScanner
    MenuItem.PUBLIC_LIST -> stringResource(R.string.menu_public_list) to Icons.Filled.Public
    MenuItem.LISTENING -> stringResource(R.string.menu_listening) to Icons.Filled.Hearing
    MenuItem.SHARE_CONTACT_LINK -> stringResource(R.string.menu_contact_link) to Icons.Filled.Share
    MenuItem.CONTACT_LINKS -> stringResource(R.string.menu_contact_links) to Icons.Filled.Link
    MenuItem.STATUS -> stringResource(R.string.menu_status) to Icons.Filled.Circle
    MenuItem.DEAFEN -> if (state.deafened) stringResource(R.string.menu_undeafen) to Icons.Filled.Hearing
        else stringResource(R.string.menu_deafen) to Icons.Filled.HearingDisabled
    MenuItem.VOICE_ACTIVITY -> if (state.vox) stringResource(R.string.menu_vox_off) to Icons.Filled.MicOff
        else stringResource(R.string.menu_vox_on) to Icons.Filled.Mic
    MenuItem.MESSAGE_OF_THE_DAY -> stringResource(R.string.motd_title) to Icons.Filled.Campaign
    MenuItem.MARK_ALL_READ -> stringResource(R.string.mark_all_read) to Icons.Filled.DoneAll
    MenuItem.UNDO_MARK -> stringResource(R.string.undo_mark) to Icons.AutoMirrored.Filled.Undo
    MenuItem.REPORTS -> stringResource(R.string.admin_reports) to Icons.Filled.Flag
    MenuItem.SERVER_SETTINGS -> stringResource(R.string.server_settings) to Icons.Filled.Tune
    MenuItem.SERVER_STAFF -> stringResource(R.string.admin_title) to Icons.Filled.AdminPanelSettings
    MenuItem.SETTINGS -> stringResource(R.string.settings_title) to Icons.Filled.Settings
    MenuItem.HELP -> stringResource(R.string.menu_help) to Icons.AutoMirrored.Filled.HelpOutline
    MenuItem.ABOUT -> stringResource(R.string.menu_about) to Icons.Filled.Info
    MenuItem.EXIT -> stringResource(R.string.menu_exit) to Icons.AutoMirrored.Filled.ExitToApp
}

/** What the lists' menu opens beyond its own dialogs: the other screens, and leaving. */
class MainMenu(val settings: () -> Unit, val account: () -> Unit, val admin: (AdminPage?) -> Unit, val about: () -> Unit, val exit: () -> Unit)

/** A row of either list, as shown and read. */
private data class Row(
    val target: Target,
    val name: String,
    val details: String,
    val pinned: Boolean,
    val localPinned: Boolean?,
)

/**
 * One stop: its name and details, and whether it is the conversation open beside the lists.
 * Double tap (a tap) opens it. Pinning is in its actions (TalkBack's actions menu), and in a menu
 * on a long press.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(row: Row, state: ConnectionState, open: Boolean, onOpen: (Target) -> Unit, settings: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val pins = pinActions(row.target, row.pinned, row.localPinned)
    val marks = markActions(state, row.target)
    val item = state.find(row.target) ?: return
    var talk by remember { mutableStateOf(false) }
    if (talk) {
        InfoDialog(title = row.name, onDismiss = { talk = false }) {
            TalkButton(row.target, row.name, state.talking && state.talkingTo == row.target, state.requestedTalk == row.target)
        }
    }
    val extra = buildList<Pair<String, () -> Unit>> {
        if ((item as? fail.terrible.dev.hermod.engine.Channel)?.listener != true) {
            add(stringResource(R.string.talk_to, row.name) to { talk = true })
        }
        add(stringResource(if (item.muted) R.string.row_unmute else R.string.row_mute) to { Connection.setMuted(row.target, !item.muted) })
        add(stringResource(R.string.conversation_settings_menu) to settings)
    }
    val actions = extra + marks + pins
    Box {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .returnAfter(menu || talk)
                .combinedClickable(onClick = { onOpen(row.target) }, onLongClick = { menu = true })
                .clearAndSetSemantics {
                    contentDescription = "${row.name}, ${row.details}"
                    // Only the conversation open beside the lists is marked: rows open their
                    // conversation, so marking each would have TalkBack say "not selected" on every one.
                    if (open) selected = true
                    onClick { onOpen(row.target); true }
                    customActions = actions.map { (label, act) -> CustomAccessibilityAction(label) { act(); true } }
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // For the eye: a channel or a person, and pinned. The row is read as its name and details.
                Icon(
                    if (row.target.kind == Target.Kind.CHANNEL) Icons.Filled.Tag else Icons.Filled.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(Modifier.weight(1f)) {
                    Text(row.name, style = MaterialTheme.typography.bodyLarge)
                    Text(row.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (row.pinned || row.localPinned == true) {
                    Icon(Icons.Filled.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            for ((label, act) in extra) {
                IconMenuItem(label, Icons.Filled.Tune) { menu = false; act() }
            }
            for ((label, act) in marks) {
                IconMenuItem(label, Icons.Filled.DoneAll) { menu = false; act() }
            }
            for ((label, act) in pins) {
                IconMenuItem(label, Icons.Filled.PushPin) { menu = false; act() }
            }
        }
    }
}

/** Marking a conversation read and heard, or unread, on every device of the account. */
@Composable
internal fun markActions(state: ConnectionState, target: Target): List<Pair<String, () -> Unit>> =
    if (ListFilter.waiting(target, state.missed, state.unread)) {
        listOf(stringResource(R.string.mark_read) to { Connection.markRead(target) })
    } else {
        listOf(stringResource(R.string.mark_unread) to { Connection.markUnread(target) })
    }

/** What can be done about a conversation's pin: on every device, and on this phone, leaving out what it already is. */
@Composable
internal fun pinActions(target: Target, pinned: Boolean, localPinned: Boolean?): List<Pair<String, () -> Unit>> {
    val everywhere = if (pinned) {
        stringResource(R.string.unpin_everywhere) to { Connection.setPinned(target, false) }
    } else {
        stringResource(R.string.pin_everywhere) to { Connection.setPinned(target, true) }
    }
    val here = listOf(
        true to stringResource(R.string.pin_here),
        false to stringResource(R.string.unpin_here),
        null to stringResource(R.string.pin_as_account),
    ).filter { it.first != localPinned }
        .map { (value, label) -> label to { Connection.setLocalPinned(target, value) } }
    return listOf(everywhere) + here
}

/** How many of [tab]'s conversations have someone online, as Show online only shows them. */
private fun waitingCount(state: ConnectionState, tab: MainTab): Int =
    if (tab == MainTab.CONTACTS) state.contacts.count { ListFilter.waiting(it.target, state.missed, state.unread) }
    else MainTabs.channelsOn(tab, state.channels).count { ListFilter.waiting(it.target, state.missed, state.unread) }

private fun onlineCount(state: ConnectionState, tab: MainTab): Int =
    if (tab == MainTab.CONTACTS) state.contacts.count(ListFilter::online)
    else MainTabs.channelsOn(tab, state.channels).count(ListFilter::online)

/** An order's name in Sort by. */
@Composable
private fun orderName(order: SortOrder): String = stringResource(
    when (order) {
        SortOrder.RECENT -> R.string.sort_recent
        SortOrder.NAME -> R.string.sort_name
        SortOrder.ONLINE_FIRST -> R.string.sort_online_first
        SortOrder.ADDED -> R.string.sort_added
    },
)

/** The Sort and show button's name, saying how the list is now: "Sort and show, most recent first". */
@Composable
private fun sortAndShowName(state: ConnectionState, show: ListShow): String {
    val order = orderName(state.sortHere ?: state.sortAccount).replaceFirstChar { it.lowercase() }
    val sorted = if (state.unreadFirst) stringResource(R.string.sort_show_unread_first, order) else order
    return when (show) {
        ListShow.ALL -> stringResource(R.string.sort_show_state, sorted)
        ListShow.UNREAD -> stringResource(R.string.sort_show_state_unread, sorted)
        ListShow.ONLINE -> stringResource(R.string.sort_show_state_online, sorted)
    }
}

/**
 * Sort and show, as a sheet: Sort by, which changes the account's order on every device, or this
 * phone's own while it has one; Show, the tab's filter; and whether this phone keeps an order of
 * its own, starting from the account's. The engine says each change of order and where it applies.
 */
@Composable
private fun SortAndShowSheet(state: ConnectionState, show: ListShow, setShow: (ListShow) -> Unit, onClose: () -> Unit) {
    val here = state.sortHere
    val now = here ?: state.sortAccount
    KitSheet(title = stringResource(R.string.sort_show), doneLabel = stringResource(R.string.setup_done), onDismiss = onClose) {
        Heading(stringResource(R.string.sort_by))
        RadioGroup(
            ListFilter.orders.map { Choice(it, orderName(it)) },
            now,
            { order -> if (order != now) { if (here != null) Connection.setLocalSort(order) else Connection.setSort(order) } },
        )
        SwitchRow(
            label = stringResource(R.string.unread_first),
            checked = state.unreadFirst,
            onCheckedChange = { Connection.setUnreadFirst(it) },
            description = stringResource(R.string.unread_first_about),
        )
        Heading(stringResource(R.string.show_heading))
        RadioGroup(
            listOf(
                Choice(ListShow.ALL, stringResource(R.string.show_all)),
                Choice(ListShow.UNREAD, stringResource(R.string.show_unread)),
                Choice(ListShow.ONLINE, stringResource(R.string.show_online)),
            ),
            show,
            setShow,
        )
        SwitchRow(
            label = stringResource(R.string.sort_here_only),
            checked = here != null,
            onCheckedChange = { on -> Connection.setLocalSort(if (on) state.sortAccount else null) },
            description = stringResource(R.string.sort_here_only_about),
        )
    }
}
