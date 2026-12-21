# Implementation status — v0.5 (safe local tools)

## Added
- Allowlisted local tool runtime wired into AssistantEngine.
- Safe arithmetic parser (+, -, *, /, %, parentheses, unary signs); no eval or shell.
- Local notes store backed by Android SharedPreferences.
- Explicit commands: `احسب: 2 + 3 * 4`, `احفظ ملاحظة: ...`, `اعرض ملاحظاتي`.
- Notes are local-only and are not included in cloud chat history.
- Unit tests for arithmetic precedence, parentheses, division by zero, code-like input and input bounds.
- Application version 0.5.0.

## Safety boundaries
- No arbitrary shell execution, filesystem browsing, contacts, SMS, call placement, or background device control.
- Deleting all notes is intentionally not wired to a chat command because it is destructive.
- Tool execution is currently explicit-command routing, not model-issued function calling.
- Sensitive tools will require a separate user confirmation UI before being enabled.

## Not yet implemented
- Model-native function calling / tool-call loop.
- Room database and semantic long-term memory.
- On-device neural LLM runtime.
- Web search, speech input/output, image understanding, and autonomous coding/build pipeline.
- Android build and instrumentation verification; environment lacks Gradle/Android SDK.
