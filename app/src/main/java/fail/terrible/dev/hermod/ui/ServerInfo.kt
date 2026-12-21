// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.ui.kit.Heading
import fail.terrible.dev.hermod.ui.kit.announcedWhenSettled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What a server says about itself, as the engine reads it: labeled lines, or why not. */
internal data class ServerFacts(val lines: List<Pair<String, String>>, val problem: String?)

/** Each fact as one line of text, "Label: value", which a screen reader reads whole. */
internal fun factLines(facts: ServerFacts): List<String> = facts.lines.map { (label, value) -> "$label: $value" }

/** The domain to ask: the part after @ of an address, else the invite's domain; null for neither. */
internal fun serverToAsk(address: String, inviteDomain: String?): String? {
    val typed = address.trim()
    val domain = typed.substringAfter('@', "").trim()
    return domain.ifEmpty { inviteDomain?.trim()?.ifEmpty { null } }
}

private suspend fun readFacts(address: String): ServerFacts = withContext(Dispatchers.IO) {
    val info = uniffi.hermod_mobile.serverInfo(address)
    ServerFacts(info.lines.map { it.label to it.value }, info.problem)
}

/**
 * About this server: what the server for [address] (an address or a domain) says about itself,
 * under a heading, a line each, as text. Its logo is never shown. Read once each time it's shown.
 */
@Composable
fun ServerInfoSection(address: String) {
    var facts by remember(address) { mutableStateOf<ServerFacts?>(null) }
    LaunchedEffect(address) { facts = readFacts(address) }
    Heading(stringResource(R.string.current_server_info, stringResource(R.string.server_info_heading), address.substringAfterLast('@')))
    val shown = facts
    when {
        shown == null -> {
            val text = stringResource(R.string.server_info_reading, address)
            Text(text, Modifier.announcedWhenSettled(text))
        }
        shown.problem != null -> Text(shown.problem, color = MaterialTheme.colorScheme.error, modifier = Modifier.announcedWhenSettled(shown.problem))
        else -> factLines(shown).forEach { Text(it) }
    }
}
