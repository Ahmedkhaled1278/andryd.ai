# Implementation status — v0.3

## Added
- OpenAI-compatible Chat Completions HTTP provider.
- User-configurable base URL, model name, API key, and enable switch.
- API key and provider settings stored with AndroidX EncryptedSharedPreferences
  backed by Android Keystore.
- Connectivity check and cloud/local routing.
- Local fallback when cloud is disabled, offline, or returns an error.
- Settings dialog in the Compose app.
- Unit tests for cloud settings defaults.

## Constraints
- Cloud access requires the user to supply a valid provider endpoint, model, and key.
- Provider compatibility varies; some providers use different request/response formats.
- Cloud prompt content is sent to the configured provider when cloud mode is enabled.
- No local neural LLM runtime is bundled yet. The offline fallback remains deterministic
  template logic, not a real language model.
- No Android automation tools are enabled yet.
- Android build and tests have not been executed in this environment.
