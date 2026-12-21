# Implementation status — v0.2

## Added
- Native Compose chat interface.
- ViewModel and UI state management.
- Local conversation persistence using Android SharedPreferences.
- Local fallback response provider with an explicit non-LLM label.
- Model routing contract integration.
- Clear conversation confirmation.
- Internet permission reserved for future opt-in cloud provider integration.
- Unit tests for local fallback behavior.

## Important limitations
- The local fallback is deterministic template logic, not a neural language model.
- Cloud provider networking is not yet implemented.
- No model weights are bundled.
- Conversation persistence currently uses SharedPreferences and is suitable only for
  this small foundation; a later phase should migrate to Room with encryption policy.
- No phone-control tools are enabled yet.
- Accessibility and privileged system integration are not implemented.
- Build and test execution still require a local Android SDK/Gradle environment.
