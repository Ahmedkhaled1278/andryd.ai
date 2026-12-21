# Android AI (v0.9.1)

Native Android assistant built with Kotlin, Jetpack Compose, Material 3, and Room (`android_ai.db`).

## Features
- **Arabic-first Compose Chat UI** with Material 3 theming (dynamic color on Android 12+), edge-to-edge layout, IME padding, and SSE streaming display.
- **Multi-agent orchestration** (`AgentOrchestrator`) routing complex prompts through planner, specialist role, and reviewer stages over a user-configured OpenAI-compatible HTTPS API.
- **Trusted approval layer** (`ApprovalGate`) requiring explicit in-app user dialog confirmation for sensitive workspace and device tools (120 s timeout defaults to deny).
- **Local persistence** via Room for chat history and private notes ("الذاكرة" screen with delete and clear-all support), with one-time migration from legacy SharedPreferences.
- **Encrypted settings** (`SecureSettingsStore`) using Android Keystore-backed `EncryptedSharedPreferences` for cloud API URL, model name, API key, and optional Brave Search key.
- **Bounded task queue** accepting up to 20 sequential prompts with live status, cancellation of queued tasks, and cleanup of finished entries.
- **Safe local tools** (`LocalToolRuntime` + `FileWorkspace`): bounded arithmetic calculator, notes, private path-confined file workspace (read, write, copy, move, delete, zip, unzip, tree, search, compare, file info, replace, static project audit), JSON validation, text analysis, SHA-256, Base64, URL encode/decode, current date/time, UUID v4, and optional Brave web search.
- **Intent-based device tools** (`DeviceToolRuntime`): `device_info`, HTTPS `fetch_url`, `open_url`, `set_timer`, `set_alarm`, `create_calendar_event`, `dial_number`, `compose_email`, `share_text`, `clipboard_write`, and `web_page_search_hint`.
- **Offline fallback** (`LocalFallbackProvider`) when cloud mode is disabled or offline.

## Build Configuration
- Gradle 9.3.1, Android Gradle Plugin 9.1.1 (built-in Kotlin 2.4.21), KSP 2.3.14
- Compile/Target SDK 36, Min SDK 26, JDK 17 bytecode target (JDK 21 runtime)
- Modules: `:app` and 13 `:core:*` Kotlin JVM modules

## Known Limitations
- Task queue is in-memory and does not persist across process death.
- Offline fallback is deterministic logic rather than an on-device neural LLM.
- In-flight cancellation of active cloud network calls is not implemented.
- Cloud AI and Brave Search require the user to supply their own API keys in Settings.
