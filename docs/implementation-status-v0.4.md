# Implementation status — v0.4 (multi-agent foundation)

## Implemented in source
- Role-preserving model request contract with system instructions and bounded recent history.
- OpenAI Chat Completions-compatible provider sends system, user, and assistant messages.
- Multi-agent orchestration: role selection (general, analysis, planning, development, writing).
- Complex requests use planner -> specialist -> reviewer model-call pipeline.
- Explicit limitation language: the local fallback is deterministic and is not a neural model.
- Safer secure-settings reads without Kotlin non-null assertions.
- Unit tests for agent selection and multi-stage orchestration.

## Not yet implemented
- No bundled on-device neural model runtime or model weights.
- No web-search tool, browser, filesystem tool, or autonomous Android device actions.
- Tool execution contracts are not yet wired to the orchestrator.
- No Room-backed long-term memory, streaming UI, speech I/O, or image input pipeline.
- Cloud provider compatibility is limited to Chat Completions-compatible APIs.

## Build verification
Source-level changes were reviewed. A Gradle/Android build could not be run in the
current environment because Gradle and Android SDK are unavailable. Do not treat this
archive as a verified APK or release build.
