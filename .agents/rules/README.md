# AI Agent Rules for Fairphone Moments (Spring Launcher)

This directory contains modular engineering rules and architectural constraints for AI agents and developers working on the Fairphone Moments (`spring-launcher-app`) codebase.

## Purpose

Prevent code creep, maintain architecture consistency, protect backwards compatibility of persisted data, and ensure high code quality across all contributions.

---

## Rule Index

| Module | File | Topic | Focus Areas |
| :--- | :--- | :--- | :--- |
| 1 | [`01-ai-docs.md`](01-ai-docs.md) | AI Documentation & Memory | Comment hygiene, ban on AI journey and reasoning in code, rule hierarchy |
| 2 | [`02-compose-ui.md`](02-compose-ui.md) | Jetpack Compose & UI | 100% Compose policy, UDF, FP6 previews, state hoisting |
| 3 | [`03-design-tokens.md`](03-design-tokens.md) | Design Tokens & Theming | `SpringLauncherTheme`, typography, dynamic wallpaper colors |
| 4 | [`04-architecture.md`](04-architecture.md) | Architecture & Clean Code | MVVM, `UseCase` and `FlowUseCase`, repository boundaries |
| 5 | [`05-data-storage.md`](05-data-storage.md) | Data & Protobuf Persistence | Proto schema evolution, backwards compatibility, DataStore |
| 6 | [`06-async-di.md`](06-async-di.md) | Coroutines, Flow & Koin DI | Koin module registration, Dispatcher discipline, StateFlow |
| 7 | [`07-a11y-l10n.md`](07-a11y-l10n.md) | Accessibility & Localization | String resources, content descriptions, large font scaling |
| 8 | [`08-security.md`](08-security.md) | Security & System Permissions | DND / Zen policies, notification listener, exported components |
| 9 | [`09-testing.md`](09-testing.md) | Testing & Verification | Robolectric unit tests, Koin `checkModules`, coroutine tests |
| 10 | [`10-agent-ops.md`](10-agent-ops.md) | Agent Workflows & Operations | Git safety, minimal diffs, non-destructive execution |
| 11 | [`11-agent-review.md`](11-agent-review.md) | Agent Review & Checklist | Pre-submission verification, linting, REUSE license checks |

---

## Core Architectural & Code Rules Summary

### Module 1: AI Comment Hygiene & Self-Explanatory Code ([`01-ai-docs.md`](01-ai-docs.md))
- Write self-documenting code with descriptive naming and concise functions (<50 LOC).
- **Strict Ban on AI Journey & Reasoning in Code:** Zero trial-and-error logs, prompts, session dates, or conversational residue in source comments.
- Explain "Why", never "What". Ban commented-out dead code and ASCII divider banners.
- Provide concise KDocs on public APIs; omit boilerplate on framework overrides.

### Module 2: Jetpack Compose & Fairphone 6 Previews ([`02-compose-ui.md`](02-compose-ui.md))
- All UI must be implemented in Jetpack Compose under `app/src/main/java/com/fairphone/spring/launcher/ui/`.
- Strictly no XML layout files under `res/layout/`.
- Screens must implement unidirectional data flow (UDF) with state hoisting.
- ViewModels must not hold `Context`, `View`, or Compose node references.
- Every new composable must have `@FP6Preview` and `@FP6PreviewDark` preview annotations.

### Module 3: Design Tokens, Theming & Typography ([`03-design-tokens.md`](03-design-tokens.md))
- Root theme: `SpringLauncherTheme` with `LocalUseDarkTheme`.
- No hardcoded hex color values; retrieve theme colors from `MaterialTheme.colorScheme` or dynamic profile wallpapers.
- Use Fairphone typography tokens from `LauncherTypography` (`DM Sans` and `Bricolage Grotesque`).
- Ban all emojis from code comments, log messages, and production UI labels.

### Module 4: Architecture, UDF & Clean Code ([`04-architecture.md`](04-architecture.md))
- Business logic resides in `UseCase<INPUT, RESULT>` and `FlowUseCase<INPUT, RESULT>` classes in `domain/usecase/`.
- Repositories encapsulate all data access (`ProfileDataSource`, `DeviceContactDataSource`, system managers).
- ViewModels expose read-only `StateFlow<ScreenState>`.
- File size guardrail: maintain $\le 500$ LOC per Kotlin file.

### Module 5: Data Persistence & Protocol Buffers ([`05-data-storage.md`](05-data-storage.md))
- The primary data schema is `app/src/main/proto/launcher_profile.proto`.
- **Never change existing field tag numbers or data types**.
- Append new fields with fresh tag numbers and appropriate defaults.
- Register DataStore migrations in `DataModule.kt` when required.
- Maintain corruption handling via `ReplaceFileCorruptionHandler { LauncherProfiles.getDefaultInstance() }`.

### Module 6: Concurrency & Koin Dependency Injection ([`06-async-di.md`](06-async-di.md))
- Koin is the sole DI framework. Do not introduce Hilt or Dagger.
- All new ViewModels must be registered in `UiModule.kt` (`viewModelOf`).
- All new UseCases must be registered in `DomainModule.kt` (`factoryOf` / `singleOf`).
- All new Repositories/DataSources must be registered in `DataModule.kt` (`singleOf` / `factoryOf`).
- Structured concurrency: rethrow `CancellationException` in all coroutine catch blocks; no `runBlocking` on Main thread.

### Module 7: Accessibility & Localization ([`07-a11y-l10n.md`](07-a11y-l10n.md))
- All user-facing strings must be in `res/values/strings.xml`.
- Provide meaningful `contentDescription` on interactive elements (or `null` on decorative elements).
- Ensure minimum touch target of 48x48dp.
- Support up to 200% font scaling tested with `@PreviewLightAugmentedFont` and `@PreviewDarkAugmentedFont`.

### Module 8: Security, Privacy & System Permissions ([`08-security.md`](08-security.md))
- Set `android:exported` explicitly on all activities, services, and receivers.
- Verify runtime and system permissions before invoking APIs (Contacts, Notification Policy / DND, Notification Listener).
- Specify `android:foregroundServiceType` on foreground services (Android 14+ / targetSdk 35).
- Never commit secrets, keystores (`*.jks`), or service account JSON files.

### Module 9: Testing & Verification Standards ([`09-testing.md`](09-testing.md))
- JUnit, Robolectric, Mockito Kotlin / MockK, and `kotlinx-coroutines-test`.
- Test naming: `` `given [precondition] when [action] then [expected result]` ``.
- Always verify Koin DI graph with `CheckKoinModulesTest` and DataStore with `ProfileDataSourceTest`.

### Module 10: Agent Operations & Safe Workflows ([`10-agent-ops.md`](10-agent-ops.md))
- Minimal, atomic diffs; strict adherence to the "No Moving Values" guardrail.
- Keep living documentation (`AGENTS.md` and `.agents/rules/`) synchronized with code changes.
- Never commit release keys or credentials.

### Module 11: Agent Code Review & Verification Gate ([`11-agent-review.md`](11-agent-review.md))
- Pre-submission gate evaluating: Regressions & Drift, Edge Cases & Boundaries, and Rule Compliance.

---

## How Agents Must Use These Rules

1. **Load Relevant Rules Before Coding**: When assigned a task involving UI, read `02-compose-ui.md` and `03-design-tokens.md`. For data or domain changes, read `04-architecture.md`, `05-data-storage.md`, and `06-async-di.md`.
2. **Follow Strict Project Boundaries**: Never introduce XML layouts, Hilt/Dagger annotations, or unmigrated proto alterations.
3. **Execute Mandatory Verification**: Always run Gradle unit tests, Koin module check, and REUSE lint checks before completing any task.
