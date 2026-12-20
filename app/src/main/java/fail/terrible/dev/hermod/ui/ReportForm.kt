// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import fail.terrible.dev.hermod.engine.EngineEvent
import fail.terrible.dev.hermod.engine.Target
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** What a report is about, as hermod-proto's `ReportCategory` words it. */
enum class ReportCategory(val word: String) {
    SPAM("spam"), HARASSMENT("harassment"), HATE("hate"), SEXUAL("sexual"),
    IMPERSONATION("impersonation"), ILLEGAL("illegal"), OTHER("other"),
}

/**
 * A report as the Report dialog fills it in, as the desktop's draft: about a person or a
 * channel, the items ticked, and where it may go. It starts staying on this account's server.
 */
data class ReportForm(
    val person: Boolean,
    val who: String,
    val conversation: Target?,
    val category: ReportCategory,
    val note: String = "",
    val picks: Set<Long> = emptySet(),
    /** The recordings of ticked voice messages go too. */
    val recordings: Boolean = true,
    val welcome: Boolean = !person,
    /** The other server a person is on, which the report may be passed on to; null on this one. */
    val other: String? = null,
    val pass: Boolean = false,
    val named: Boolean = false,
    val passNote: Boolean = false,
    val toStaff: Boolean = false,
    val staffNamed: Boolean = false,
    val block: Boolean = false,
) {
    /** The channel whose staff the report can also go to: the one a person's items are from. */
    val staffChannel: String? get() = conversation?.takeIf { person && it.kind == Target.Kind.CHANNEL }?.name

    val forward: String get() = when {
        other == null || !pass -> "no"
        named -> "with_name"
        else -> "allowed"
    }

    val tooLong: Boolean get() = note.trim().length > MOST_NOTE

    fun request(): JsonObject = buildJsonObject {
        put("about", buildJsonObject { put(if (person) "person" else "channel", who) })
        conversation?.let { put("conversation", EngineEvent.json.encodeToJsonElement(Target.serializer(), it)) }
        put("category", category.word)
        put("note", note.trim())
        put("items", buildJsonArray {
            picks.sorted().forEach { id -> add(buildJsonObject { put("item", id); put("audio", recordings) }) }
        })
        put("welcome", !person && welcome)
        put("forward", forward)
        put("forward_note", forward != "no" && passNote)
        put("channel_staff", toStaff && staffChannel != null)
        put("channel_staff_named", toStaff && staffNamed && staffChannel != null)
        put("block", block && person)
    }

    companion object {
        /** The longest note, in characters. */
        const val MOST_NOTE = 1000

        /** Someone who isn't a contact is most often reported for spam; otherwise harassment. */
        fun firstCategory(person: Boolean, contact: Boolean) =
            if (person && !contact) ReportCategory.SPAM else ReportCategory.HARASSMENT

        /** The other server of [address], or null when it's [own] or has no domain. */
        fun otherServer(address: String, own: String): String? =
            address.substringAfter('@', "").takeIf { it.isNotEmpty() && !it.equals(own, ignoreCase = true) }
    }
}
