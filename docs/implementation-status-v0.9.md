# Implementation status — v0.9.0

## Added in source
- **Trusted approval layer**: sensitive workspace tools (write, move, delete, unzip, replace) now suspend until the
  person answers a real dialog in the UI (`ApprovalGate`, 120 s timeout = deny). The old "typed confirmation phrase"
  mechanism was removed because prompt text is not a trusted channel. Default gate denies everything.
- **Streaming**: SSE streaming (`stream: true`) in `OpenAiCompatibleProvider`, including streamed tool-call assembly.
  The UI shows a live bubble. Only the user-visible answer streams (planner/reviewer drafts do not).
- **Room persistence**: chat history and notes moved from SharedPreferences to Room (`android_ai.db`) with one-time
  import of legacy data. New "الذاكرة" screen to view, delete, or clear notes.
- **Web search tool** (`web_search`): Brave Search API with the user's own key (Settings). Only the query text is sent;
  results carry source URLs, are capped, stripped of markup, and flagged to the model as untrusted data.
  The tool is offered to the model only when a key is configured.
- UI: dark theme follows system, auto-scroll, streaming indicator.
- Tool execution now runs on `Dispatchers.IO` (needed for network and Room).

## Not done
- Task queue is still in-memory (no WorkManager / persistence of queued tasks).
- No in-flight cancellation of running network calls.
- Room schema export is off; add migrations before changing entities.

## Verification
NOT VERIFIED: no Gradle/Android SDK/Kotlin compiler in the authoring environment. Only a brace-balance check was run.
Run `gradle test assembleDebug` locally; the new KSP plugin (2.0.21-1.0.28) and Room 2.6.1 need internet on first build.
Please report compile errors and I will fix them.

## v0.9.1 — device tools (`DeviceToolRuntime`)
Intent-based, approval-gated tools: `fetch_url` (HTTPS only, blocks private/loopback addresses, re-validates redirects,
20k-char text cap), `open_url`, `set_timer`, `set_alarm`, `create_calendar_event`, `dial_number`, `compose_email`,
`share_text`, `clipboard_write`, `web_page_search_hint`, plus read-only `device_info`.
The user completes calendar/dial/email actions in the target app; nothing is sent or called silently.
Only new permission: `com.android.alarm.permission.SET_ALARM` (normal permission). Still absent: SMS, contacts, clipboard
reading, shell. Not compiled or tested on a device.
