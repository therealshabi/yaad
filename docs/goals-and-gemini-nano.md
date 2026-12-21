# Yaad Goals and the Gemini Nano agent API

Checked against Google's Android guides on 21 December 2026. This is a mapping, not a switch of model backends. Yaad's normal agent and second opinion use Firebase AI. **Set reminders with Kotlin** uses neither model. The comparison calls the cloud agent.

## Where the loop went

In `agent/Agent.kt`, Yaad sends a message, receives calls, runs Kotlin tools, sends their results back and waits for a final answer. In ML Kit, `Agent.builder().setInstructions(...)` configures the equivalent of the system instructions. `AgentRunner` owns the observe → reason → act → evaluate loop. Use `runner.getOrCreateSession(id).runAsync(prompt)` for conversation history or `runner.runSingleTurnAsync(prompt)` for an isolated goal. A single user prompt can still trigger several tool calls.

Collect the `Flow<AgentEvent>` in the ViewModel. `FunctionCall` and `FunctionResponse` correspond to `Step.Calling` and `Step.Result`. `TextMessage` can contain partial text **or an intermediate step's completed text**. Wait for successful stream completion before treating the final message as `Step.Answer`. Map exceptions (including `MAX_TURNS_EXCEEDED`) to visible stopped/error states; propagate coroutine cancellation. Include an `else` for future event types.

## Which tools would run?

ML Kit discovers Android AppFunctions, not Firebase `FunctionDeclaration`s. Yaad already declares `searchNotes`. Start with just that ID. `listNotesByDateRange`, `listTasks`, `makePlan`, `createTask`, `setReminder` and `remember` are Kotlin tools today; they don't become discoverable by switching the runner. Expose only the necessary adapters, with short KDoc, typed parameters and bounded results. Restrict internal tools to `ACCESS_LEVEL_SELF` where supported. Keep checklist completion and the change ledger in Kotlin.

For a read-only prototype use `.enableAppFunctions(true).addAppFunctionId("searchNotes")`. For writes use `AppFunctionAgentTools.discover(enabledAppFunctionIds = …)` instead, wrap each sensitive `AgentTool(delegate)` and suspend in `execute` on `ApprovalGate.ask` **before** calling the delegate. Register the wrapped list with `addTools`, without automatic discovery. An event notifying the UI about a call is not an approval gate.

## The four brakes

1. **Turn limit:** `.setMaxTurns(8)` overrides ML Kit's default of 10. Verify counting semantics before comparing to Yaad's model calls (which include the second opinion).
2. **Token budget:** `AgentCompactionConfig.withTokenThreshold(...)` shrinks the context, not cumulative inference cost. Keep an app-level budget. If a hard pre-inference cutoff is required, retain the explicit loop with direct model access and token accounting.
3. **Repetition:** the guides don't document Yaad's repeated-name-and-arguments cutoff. Keep a per-run guard in the tool wrappers; cancel the run on a third identical request rather than executing it again.
4. **Stop:** cancel the collecting coroutine. `session.close()` also cancels active turns; close the runner when its owner is cleared. Cancellation cannot undo a reminder already scheduled.

`AgentSessionStore` can persist completed turns across restarts, but interrupted turns roll back in the session. That doesn't roll back Room or WorkManager. Keep Yaad's separate Room journal and fresh approvals on restart. Keep sessions app-private and out of backups.

## What stays on the phone?

The preview guide uses `com.google.mlkit:genai-agent:1.0.0-alpha2`, Android 14+ with eligible AICore/Gemini Nano 4 access, and Kotlin 2.1.20+. Preview devices may need the AICore Developer Preview and `PREVIEW` / `FAST` model selection. Tool support also depends on AppFunctions availability. Android version alone is not proof that the model is available.

Nano reasoning runs locally, but a tool can still call a server. A genuinely offline mode must use only local tools and replace `GeminiReviewer` with a separate tool-free local request (or explicitly disable review). Don't silently fall back to cloud inference.

## Sources

- [Overview and preview restrictions](https://developers.google.com/ml-kit/genai/agent/android)
- [Get started and device prerequisites](https://developers.google.com/ml-kit/genai/agent/android/get-started)
- [Tool discovery, access levels and human confirmation](https://developers.google.com/ml-kit/genai/agent/android/define-tools)
- [Streaming and errors](https://developers.google.com/ml-kit/genai/agent/android/streaming-events)
- [Sessions, rollback and compaction](https://developers.google.com/ml-kit/genai/agent/android/manage-sessions)
