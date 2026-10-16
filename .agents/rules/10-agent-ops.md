# Module 10: Agent Operating Rules & Living Documentation (`AGENT_OPS`)

**Applicability:** All AI coding agents, PR/MR workflows, refactoring tasks, and repository maintenance in `spring-launcher-app`.  
**Key Enforcement:** Git diff reviews, CI documentation checks, licensing compliance.  
**Review Gate:** Secondary Review Gate (Stage 3) & Release Gate.

---

## Overview

AI agents operate with high speed but must be constrained to prevent unnecessary scope creep, collateral modifications, and documentation drift. Changes must remain focused, atomic, and properly documented in living project records.

---

## Rules

### Rule 10.1: Minimal Scope & "No Moving Values" Guardrail
- **Minimal & Atomic Scope:** Keep modifications strictly limited to the problem stated in the task. Avoid unsolicited refactorings, premature generalizations, or formatting sweeps of unrelated files.
- **"No Moving Values" Guardrail:** When editing existing files, data structures, theme tokens, or manifests, never reorder, reformat, or drift untouched sibling declarations, imports, or tokens. Clean git diffs are essential for safe auditing.

### Rule 10.2: Mandatory Living Documentation Sync
- **Keep Project Documentation Synchronized:** Update `AGENTS.md` and `.agents/rules/` immediately whenever public APIs, architectural patterns, DI registrations, or dependencies are modified.
- **Zero Outdated Docs:** Treat outdated documentation as a quality violation equivalent to a broken build.

### Rule 10.3: Git & Credentials Safety
- **Never initiate commits autonomously** unless explicitly instructed by the user or task guidelines.
- When committing on instruction, include the Junie co-author trailer:
  ```bash
  git commit -m "feat: descriptive message" --trailer "Co-authored-by: Junie <junie@jetbrains.com>"
  ```
- **Never Touch Keystores or Service Account Files:** Keep `spring_launcher_release_key.jks`, `play-store-service-account.json`, and `local.properties` untracked and unmodified.

---

## Examples

### ❌ Non-Compliant

```diff
--- a/DataModule.kt
+++ b/DataModule.kt
-    singleOf(::AppInfoRepositoryImpl) { bind<AppInfoRepository>() }
-    singleOf(::LauncherProfileRepositoryImpl) { bind<LauncherProfileRepository>() }
+    singleOf(::LauncherProfileRepositoryImpl) { bind<LauncherProfileRepository>() } // ❌ Arbitrary reordering causes noisy diff
+    singleOf(::AppInfoRepositoryImpl) { bind<AppInfoRepository>() }
```

### ✅ Compliant

```diff
--- a/DataModule.kt
+++ b/DataModule.kt
     singleOf(::AppInfoRepositoryImpl) { bind<AppInfoRepository>() }
     singleOf(::LauncherProfileRepositoryImpl) { bind<LauncherProfileRepository>() }
+    singleOf(::NewRepositoryImpl) { bind<NewRepository>() }
```

---

## Verification & Audit Checklist

- [ ] Git diff contains zero unsolicited whitespace changes, reorderings, or moving values.
- [ ] Only files directly required for the task were modified.
- [ ] `AGENTS.md` and `.agents/rules/` updated if APIs, DI modules, or patterns changed.
- [ ] Secrets and release keystores untouched.
