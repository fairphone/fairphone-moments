# Module 1: AI Comment Hygiene & Self-Explanatory Code (`AI_DOCS`)

**Applicability:** All projects, modules, and source files in `spring-launcher-app`.  
**Key Enforcement:** Code reviews, static analysis, REUSE license checks.  
**Review Gate:** Automated (Stage 1) & Review Gate (Stage 3).

---

## Overview

Code generated or modified by AI coding assistants and software engineers must be clear, human-readable, and free from synthetic conversational residue. The source repository is a permanent asset; AI reasoning, session dates, trial-and-error logs, and agent self-chatter do not belong in source code or production comments.

---

## Rules

### Rule 1.1: Self-Explanatory Code First
- Write self-documenting code using descriptive, role-based naming for classes, functions, and variables (e.g., `ActiveProfileHolder` instead of `DataHolder`; `ZenNotificationManager` instead of `Manager`).
- Keep functions concise (under ~50 lines where practical) and classes single-purpose.
- Prefer expressive Kotlin idioms (e.g., `when`, scope functions, sealed interfaces, descriptive predicates) over complex branching that requires inline commentary.

### Rule 1.2: Strict Ban on AI Journey & Reasoning in Code
- **Zero AI Journey Logs:** Never include trial-and-error logs, rejected alternatives, prompts, session dates, or agent thought processes in source comments.
- **No Conversation/Review Asides:** Do not write notes addressed to reviewers or other AI agents (e.g., `// Junie: Added this because step 2 failed`, `// AI-generated fix`).
- **Externalize Decisions:** Document architectural trade-offs, complex regex/math derivations, or design rationale in dedicated markdown files or PR descriptions, never in code comments.

### Rule 1.3: Explain "Why", Never "What"
- Inline comments must strictly explain non-obvious business constraints, hardware workarounds, or timing requirements (e.g., Zen rule synchronization timing, DataStore corruption recovery).
- Never write comments that merely restate code actions (e.g., avoid `// Loop through list`, `// Set loading to true`, `// Save profile to datastore`).
- Ban commented-out dead code. Rely on Git version control.
- Prohibit divider lines, banner comments, and ASCII art (e.g., `// -------------------`, `// ======`).

### Rule 1.4: Concise, Standardized KDoc
- Document every public interface, class, top-level function, and public API with concise KDocs (`/** ... */`).
- Focus KDoc on symbol intent, preconditions, edge cases, and constraints (e.g., threading, profile state requirements).
- Omit boilerplate KDocs on standard framework overrides (e.g., `onCreate()`, `onCleared()`).

### Rule 1.5: File Headers & License Compliance
- All new Kotlin source files must include standard Fairphone copyright and SPDX license headers:
  ```kotlin
  /*
   * Copyright (C) 2026 FairPhone B.V.
   *
   * SPDX-FileCopyrightText: 2026 FairPhone B.V.
   *
   * SPDX-License-Identifier: EUPL-1.2
   */
  ```

---

## Examples

### ❌ Non-Compliant

```kotlin
// Junie Agent - 2026-10-16: Tried using sharedFlow first but had race condition during profile switch.
// Switching to StateFlow as suggested by reviewer.
// -------------------------------------------------------------------
// Increment the mode switch counter
var c = 0 // counter variable
fun inc() {
    c++ // add one
}
```

### ✅ Compliant

```kotlin
/**
 * Tracks consecutive launcher profile transitions to debounce rapid mode switching.
 * Automatically resets after active Zen policy reconciliation completes.
 */
class ModeSwitchDebouncer {
    private var transitionCount = 0

    fun recordTransition() {
        // Enforce throttling after multiple rapid switches to avoid redundant DND rule broadcasts
        transitionCount++
    }
}
```

---

## Verification & Audit Checklist

- [ ] Zero mentions of AI tools, model names, dates, or prompts in comments.
- [ ] No commented-out code or ASCII divider lines.
- [ ] Comments explain business/hardware *why*, not mechanics *what*.
- [ ] Concise KDocs present on all public interfaces and classes.
- [ ] Valid SPDX copyright headers on all new files.
