# Implementation status — v0.6

## Delivered in source
- Added typed model tool definitions and tool-call results to the AI contract.
- OpenAI Chat Completions-compatible provider now serializes tool schemas, parses `tool_calls`, and returns tool-call IDs/names/JSON arguments.
- Provider history now supports assistant tool-call messages and tool-result messages.
- Agent orchestration executes model-requested tools in a bounded loop (maximum three rounds).
- Only three local tools are exposed: calculator, save note, and list notes.
- Tool arguments are parsed as JSON and validated against an explicit allowlist. Unknown tool names and unexpected keys fail closed.
- Saving a note requires an explicit save/remember request in the user's original prompt.
- Existing explicit local commands remain available without cloud setup.
- No app-account or registration flow was introduced. Cloud provider credentials remain optional and user-configured.
- Version updated to 0.6.0 / versionCode 6.

## Privacy and security boundaries
- No shell, arbitrary code execution, contacts, SMS, location, or unrestricted Android device actions are exposed.
- Notes and chat remain in the existing local stores; this change adds no server-side chat persistence.
- Cloud prompts and tool results are sent to the configured provider when cloud mode is enabled. Do not send sensitive content unless the user accepts that provider's privacy terms.
- A configured provider must support the Chat Completions tool-calling format. Some OpenAI-compatible services/models may not support tools or may implement a different schema; those providers need a dedicated adapter.
- The API key is user-provided; no shared application key is bundled.

## Verification status
- ZIP integrity and source-level consistency checks are performed when packaging.
- Android compilation, Gradle unit tests, instrumentation tests, and APK generation require a working JDK/Gradle wrapper and Android SDK. These are not available in the current generation environment, so no successful build or APK is claimed.
