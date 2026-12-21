/*
* Heidrun, an accessible IRC client for Android, based on HexDroid
* Copyright (C) 2026 boxlabs
* Copyright (C) 2026 Heidrun contributors
*
* This program is free software: you can redistribute it and/or modify
* it under the terms of the GNU General Public License as published by
* the Free Software Foundation, either version 3 of the License, or
* (at your option) any later version.
*
* This program is distributed in the hope that it will be useful,
* but WITHOUT ANY WARRANTY; without even the implied warranty of
* MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
* GNU General Public License for more details.
*
* You should have received a copy of the GNU General Public License
* along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package fail.terrible.dev.hermod.access

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import fail.terrible.dev.hermod.R
import java.util.concurrent.atomic.AtomicInteger

/**
 * Reads lines aloud with Android's text-to-speech engine, in order, at the accessibility
 * volume, for those who choose it over screen reader announcements. The engine starts on first
 * use; lines that come before it's ready wait for it.
 *
 * It never goes quiet for good: if the engine fails to start, [speak] says so by returning
 * false, so the caller can use the screen reader instead, and the engine is tried again a
 * minute later. A busy channel can't build an endless backlog: past [MAX_BACKLOG] lines
 * waiting, the old ones are dropped, as they are when the conversation changes or the app
 * goes to the background ([stop]).
 */
internal class TtsSpeaker(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var failedAtMs = 0L
    private var lastKey: String? = null
    private class Line(val text: String, val done: (() -> Unit)?)
    private val waiting = ArrayList<Line>()
    private val ids = AtomicInteger()
    /** Lines handed to the engine and not yet finished. */
    private val pending = SpokenLines()

    /**
     * Speaks [text], from the conversation [key]. Returns false when the engine can't be used
     * right now, so the caller can fall back to the screen reader.
     */
    @Synchronized
    fun speak(text: String, key: String? = null, done: (() -> Unit)? = null): Boolean {
        if (text.isBlank()) return true
        if (failedAtMs != 0L && System.currentTimeMillis() - failedAtMs < RETRY_AFTER_MS) return false
        // A new conversation starts afresh rather than after the old one's backlog.
        val flush = key != null && lastKey != null && key != lastKey
        lastKey = key ?: lastKey
        if (ready) {
            val queued = pending.size
            val replace = flush || queued >= MAX_BACKLOG
            val cut = if (replace) queued else 0
            if (say(Line(skippedFirst(cut, text), done), replace)) return true
            pending.clear()
            // The engine refused the line (its service died or restarted): drop it so the next
            // line starts a new one, and let the caller use the screen reader for this one.
            runCatching { tts?.shutdown() }
            tts = null
            ready = false
            return false
        }
        var cut = 0
        if (flush) { cut += waiting.size; waiting.clear() }
        if (waiting.size >= MAX_BACKLOG) { waiting.removeAt(0); cut++ }
        waiting.add(Line(skippedFirst(cut, text), done))
        if (tts == null) {
            failedAtMs = 0L
            val engine = TextToSpeech(context.applicationContext) { status -> onInit(status) }
            // With no engine to bind, Android fails it before returning it, so onInit has
            // already said so: this one is dead, and the screen reader says the line.
            if (failedAtMs != 0L) {
                runCatching { engine.shutdown() }
                return false
            }
            tts = engine
        }
        return true
    }


    @Synchronized
    private fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            // Give up on this engine for now; speak() returns false until it's time to retry.
            // It may come before the engine is kept, which speak() then shuts down.
            runCatching { tts?.shutdown() }
            tts = null
            ready = false
            waiting.clear()
            failedAtMs = System.currentTimeMillis()
            return
        }
        val engine = tts ?: return
        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) { pending.finish(utteranceId, true) }
            override fun onStop(utteranceId: String?, interrupted: Boolean) { pending.finish(utteranceId, false) }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { pending.finish(utteranceId, false) }
        })
        ready = true
        waiting.forEach { say(it, false) }
        waiting.clear()
    }

    /** [text], after how many lines were skipped to reach it, "Lines skipped: 3", when any were. */
    private fun skippedFirst(cut: Int, text: String): String =
        if (cut <= 0) text else context.getString(R.string.tts_lines_skipped, cut) + " " + text

    /** Hands [line] to the engine. A refusal drops its receipt. */
    private fun say(line: Line, flush: Boolean): Boolean {
        val engine = tts ?: return false
        if (flush) pending.clear()
        val mode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        val id = "line" + ids.incrementAndGet()
        pending.add(id, line.done)
        val result = runCatching { engine.speak(line.text, mode, null, id) }.getOrNull()
        if (result == TextToSpeech.SUCCESS) return true
        pending.finish(id, false)
        return false
    }

    @Synchronized
    fun shutdown() {
        pending.clear()
        runCatching { tts?.shutdown() }
        tts = null
        ready = false
        waiting.clear()
    }

    private companion object {
        /** Lines that may wait to be spoken before older ones are skipped, saying how many. */
        const val MAX_BACKLOG = 50
        /** How long after the engine failed to start before trying it again. */
        const val RETRY_AFTER_MS = 60_000L
    }
}

/** A stop, error, flush or shutdown retires an ID before any late callback. */
internal class SpokenLines {
    private val lines = mutableMapOf<String, (() -> Unit)?>()
    val size: Int get() = synchronized(this) { lines.size }

    @Synchronized
    fun add(id: String, done: (() -> Unit)?) { lines[id] = done }

    @Synchronized
    fun clear() { lines.clear() }

    fun finish(id: String?, completed: Boolean) {
        if (id == null) return
        val done = synchronized(this) { lines.remove(id) }
        if (completed) done?.invoke()
    }
}
