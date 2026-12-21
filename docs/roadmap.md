# Roadmap

## Completed foundations
- v0.4: specialized agent orchestration over a configured cloud model.
- v0.5: safe local calculator and private on-device notes.
- v0.6: model-native function calling with a strict local tool allowlist and bounded execution.

## Next phases
1. Add a user-visible permission/confirmation layer before any future sensitive or destructive tool.
2. Add durable structured memory using Room with explicit user controls and migrations.
3. Add a real web research tool with source URLs, freshness, and clear network disclosure.
4. Add project workspace and isolated build runner; never run model-generated shell commands directly on the phone.
5. Add optional on-device neural inference only with a real supported runtime and model weights.
6. Add voice/image/document input with explicit permission and data-flow disclosure.
7. Add provider adapters and compatibility tests for tool-calling differences.
