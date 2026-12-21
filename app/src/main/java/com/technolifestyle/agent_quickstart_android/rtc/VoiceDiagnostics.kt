package com.androidengineers.agent_quickstart_android.rtc

import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** All timestamps are from the same phone clock, never Agora's server timestamps. */
internal data class VoiceTiming(
    val session: Int,
    val number: Int,
    val turnId: Long?,
    val question: String,
    val speechEnd: Long?,
    val finalTranscript: Long,
    val firstText: Long? = null,
    val firstAudio: Long? = null,
    val firstApproval: Long? = null,
    val approvalStart: Long? = null,
    val approvalWaitMs: Long = 0,
    val waitBeforeAudioMs: Long = 0,
    val finished: Boolean = false,
) {
    val hearingMs get() = speechEnd?.let { finalTranscript - it }
    val thinkingMs get() = firstText?.minus(finalTranscript)
    val speakingMs get() = firstText?.let { firstAudio?.minus(it) }?.takeIf { it >= 0 }
    val totalMs get() = speechEnd?.let { firstAudio?.minus(it) }
    val fromTranscriptMs get() = firstAudio?.minus(finalTranscript)
    val timeToApprovalMs get() = speechEnd?.let { firstApproval?.minus(it) }
    val withoutApprovalMs get() = totalMs?.minus(waitBeforeAudioMs)

    fun summary(): String = buildList {
        add(totalMs.seconds())
        hearingMs?.let { add("hear ${it.seconds()}") }
        thinkingMs?.let { add("think ${it.seconds()}") }
        speakingMs?.let { add("speak ${it.seconds()}") }
        if (approvalWaitMs > 0 || approvalStart != null) add("approval ${approvalWaitMs.seconds()}")
    }.joinToString(" · ")
}

internal fun Long?.seconds(): String {
    if (this == null || this < 0) return "—"
    return String.format(Locale.US, "%.1fs", this / 1000.0)
}

/** RTC, RTM and Compose callbacks arrive on different threads. Keep only recent turns in memory. */
internal class VoiceDiagnostics(private val now: () -> Long) {
    private val history = MutableStateFlow<List<VoiceTiming>>(emptyList())
    val turns = history.asStateFlow()
    private var session = 0
    private var number = 0
    private var agentUid: Int? = null
    private var lastSpeech: Long? = null
    private var lastAgentAudio: Long? = null
    private var lastAssistantId: Long? = null
    private val current get() = history.value.firstOrNull()?.takeIf { it.session == session && !it.finished }

    @Synchronized
    fun startSession(agentUid: Int) {
        session++
        number = 0
        this.agentUid = agentUid
        lastSpeech = null
        lastAgentAudio = null
        lastAssistantId = null
    }

    @Synchronized
    fun endSession() {
        finishTurn()
        agentUid = null
    }

    @Synchronized
    fun localSpeech() {
        if (agentUid != null) lastSpeech = now()
    }

    @Synchronized
    fun userFinal(turnId: Long?, text: String) {
        if (agentUid == null || text.isBlank()) return
        if (turnId != null && current?.turnId == turnId) return
        val time = now()
        finishTurn()
        // Don't use a stale noise spike from an earlier utterance if VAD missed this one.
        val end = lastSpeech?.takeIf { time - it <= 5_000 }
        lastSpeech = null
        val turn = VoiceTiming(session, ++number, turnId, text, end, time)
        history.value = listOf(turn) + history.value.take(29)
    }

    @Synchronized
    fun assistantText(turnId: Long?) {
        if (turnId != null && turnId == lastAssistantId) return
        lastAssistantId = turnId
        val turn = current ?: return
        if (turn.firstText == null) replace(turn.copy(firstText = now()))
    }

    @Synchronized
    fun agentAudio(uid: Int) {
        if (uid != agentUid) return
        val time = now()
        val previous = lastAgentAudio
        lastAgentAudio = time
        val turn = current ?: return
        // A previous answer may still be audible when the user talks over it.
        if (turn.firstAudio != null || (previous != null && time - previous < 250)) return
        val ongoingWait = turn.approvalStart?.let { time - it } ?: 0L
        replace(turn.copy(firstAudio = time, waitBeforeAudioMs = turn.approvalWaitMs + ongoingWait))
    }

    @Synchronized
    fun approvalShown() {
        val turn = current ?: return
        val time = now()
        if (turn.approvalStart == null) {
            replace(turn.copy(firstApproval = turn.firstApproval ?: time, approvalStart = time))
        }
    }

    @Synchronized
    fun approvalClosed() {
        val turn = current ?: return
        val start = turn.approvalStart ?: return
        replace(turn.copy(approvalStart = null, approvalWaitMs = turn.approvalWaitMs + (now() - start)))
    }

    private fun finishTurn() {
        approvalClosed()
        current?.let { replace(it.copy(finished = true)) }
    }

    private fun replace(turn: VoiceTiming) {
        history.value = listOf(turn) + history.value.drop(1)
    }
}
