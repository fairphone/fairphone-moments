# Module 11: Agent Code Review & Verification Gate (`AGENT_REVIEW`)

**Applicability:** All AI-driven engineering tasks, PRs/MRs, and major refactoring across `spring-launcher-app`.  
**Key Enforcement:** Adversarial verification checklist, pre-submission gate.  
**Review Gate:** Final Gate (Stage 3).

---

## Overview

To guarantee enterprise-grade software quality, prevent regressions, and catch edge-case bugs early, every AI-driven change must pass an independent code review evaluation across three core pillars: Regressions & Drift, Edge Cases & Boundaries, and Rule Compliance.

---

## Rules

### Rule 11.1: Mandatory Verification Gate
Prior to declaring any task complete or submitting a Pull Request, all changes must pass local automated verification:
1. Debug build and Protobuf generation succeed (`./gradlew generateDebugProto assembleDebug`).
2. Unit tests and Koin module checks pass (`./gradlew testDebugUnitTest`).
3. Static analysis passes (`./gradlew lintDebug`).
4. REUSE licensing passes (`reuse lint`).

### Rule 11.2: Regression & Drift Detection (Pillar 1)
- **API & Contract Drift:** Verify that public signatures, UseCases, and DataStore Protobuf structures have not been modified in a way that breaks existing profile serialization.
- **No Moving Values:** Verify via `git diff` that unchanged sibling declarations, imports, or tokens were not accidentally reordered, drifted, or reformatted.

### Rule 11.3: Edge Case & Boundary Auditing (Pillar 2)
- **State Extremes:** Audit UI components for empty states, loading skeletons, and long text lengths.
- **Concurrency & Lifecycle:** Audit coroutine scopes for unhandled exceptions, failure to rethrow `CancellationException`, and proper lifecycle detachment (`collectAsStateWithLifecycle`).
- **Platform Edge Cases:** Verify handling of permission denials (Contacts, Notification Policy / DND) and Zen rule reconciliation.

### Rule 11.4: Strict Rule Compliance (Pillar 3)
- Verify 100% compliance with established project modules:
  - `AI_DOCS`: Zero AI journey comments, trial logs, or dates; concise KDocs on public APIs.
  - `COMPOSE_UI`: 100% Compose UI; `@FP6Preview` for both Light and Dark themes; stateless architecture.
  - `DESIGN_TOKENS`: No raw hex colors (except dynamic wallpaper gradients); all assets from vector design system.
  - `ARCHITECTURE`: Clean layer separation; single UI state flow; file length $\le 500$ LOC.
  - `DATA_STORAGE`: Protobuf backwards compatibility preserved; migrations registered in DataModule.
  - `ASYNC_DI`: Koin only; all dependencies registered in modules; structured concurrency.
  - `A11Y_L10N`: 48dp minimum touch target; externalized strings.
  - `SECURITY`: Exported components explicitly marked; permissions justified.

### Rule 11.5: Standardized Review Output Format

```markdown
### Code Review & Verification Report

#### Summary
[1-2 sentences summarizing the review scope and primary findings]

#### Pillar 1: Regressions & Drift
- [Pass or detail of any broken contracts, behavioral regressions, or moving values]

#### Pillar 2: Edge Cases & Boundaries
- [Pass or detail of unhandled state extremes, coroutine cancellation issues, lifecycle boundaries]

#### Pillar 3: Modular Rules & Verification Compliance
- [Pass or detail of rule violations (Modules 1-10) and verification status]

#### Verdict
**`APPROVED`** | **`REQUEST_CHANGES`**
```

---

## Verification & Audit Checklist

- [ ] Automated verification completed (compilation, unit tests, lint, REUSE license).
- [ ] No behavioral regressions or unexpected public contract modifications.
- [ ] No untouched lines or values moved in the diff.
- [ ] All error paths, loading states, and edge cases handled.
- [ ] Both Light and Dark theme FP6 `@Preview` annotations provided.
- [ ] Zero AI journey logs, reasoning asides, dates, or commented-out code.
- [ ] Structured review output emitted with clear verdict.
