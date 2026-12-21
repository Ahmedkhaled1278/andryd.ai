# Architecture overview

The application is split into a thin Android presentation layer and platform-neutral
Kotlin modules. The AI core is provider-agnostic: local and cloud model implementations
will implement `ModelProvider`. The execution layer exposes registered tools through
contracts; model output must never be executed as arbitrary shell or Kotlin code.

## Module boundaries
- domain: shared messages and task data
- ai: model provider abstraction and routing
- models: model metadata
- memory: memory repository contract
- planner/context: task planning and conversational context
- tools/execution: tool metadata and execution contracts
- security: risk classification and permission decisions
- androidbridge: Android capability abstraction
- voice/vision: modality contracts
- diagnostics: component health status
