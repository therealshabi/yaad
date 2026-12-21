package com.technolifestyle.yaad

import com.androidengineers.agent_quickstart_android.rtc.VoiceDiagnostics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceDiagnosticsTest {
	private var now = 0L
	private val diagnostics = VoiceDiagnostics { now }.apply { startSession(agentUid = 42) }
	private val latest get() = diagnostics.turns.value.first()

	@Test
	fun measuresLastSpeechToFirstAgentAudioOnly() {
		diagnostics.agentAudio(42) // greeting
		diagnostics.assistantText(0)
		now = 500
		diagnostics.localSpeech()
		now = 900
		diagnostics.localSpeech()
		now = 1500
		diagnostics.userFinal(1, "When is the wedding?")
		now = 1600
		diagnostics.userFinal(1, "When is the wedding?")
		diagnostics.assistantText(0) // late greeting
		diagnostics.agentAudio(7)
		now = 2000
		diagnostics.assistantText(1)
		now = 2050
		diagnostics.assistantText(1)
		now = 2300
		diagnostics.agentAudio(42)
		now = 2400
		diagnostics.agentAudio(42)
		assertEquals(1, diagnostics.turns.value.size)
		assertEquals(600L, latest.hearingMs)
		assertEquals(500L, latest.thinkingMs)
		assertEquals(300L, latest.speakingMs)
		assertEquals(1400L, latest.totalMs)
	}

	@Test
	fun separatesTimeWaitingForApprovalFromResponseTime() {
		diagnostics.localSpeech()
		now = 500
		diagnostics.userFinal(1, "Add a task")
		now = 1200
		diagnostics.approvalShown()
		now = 5200
		diagnostics.approvalClosed()
		now = 6000
		diagnostics.assistantText(1)
		now = 6200
		diagnostics.agentAudio(42)
		assertEquals(1200L, latest.timeToApprovalMs)
		assertEquals(4000L, latest.approvalWaitMs)
		assertEquals(6200L, latest.totalMs)
		assertEquals(2200L, latest.withoutApprovalMs)
	}

	@Test
	fun doesNotInventMissingSignalsOrNegativeDurations() {
		diagnostics.userFinal(1, "First question")
		now = 500
		diagnostics.agentAudio(42)
		now = 600
		diagnostics.assistantText(1)
		assertNull(latest.hearingMs)
		assertNull(latest.totalMs)
		assertNull(latest.speakingMs)
		assertEquals(500L, latest.fromTranscriptMs)
	}

	@Test
	fun stoppedSessionsKeepHistoryButCannotReceiveNewEvents() {
		diagnostics.localSpeech()
		now = 500
		diagnostics.userFinal(1, "First question")
		diagnostics.endSession()
		diagnostics.agentAudio(42)
		assertNull(latest.totalMs)
		diagnostics.startSession(42)
		diagnostics.userFinal(1, "Another question")
		assertNull(latest.hearingMs)
		assertEquals(2, diagnostics.turns.value.size)
		assertEquals(2, latest.session)
		assertEquals(1, latest.number)
	}

	@Test
	fun formatsMissingAndFractionalSeconds() {
		diagnostics.localSpeech()
		now = 1400
		diagnostics.userFinal(1, "When is the wedding?")
		assertEquals("— · hear 1.4s", latest.summary())
	}
}
