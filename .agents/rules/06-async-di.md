# Module 6: Concurrency & Dependency Injection (`ASYNC_DI`)

**Applicability:** All asynchronous code, coroutines, Flow, and Koin dependency injection in `spring-launcher-app`.  
**Key Enforcement:** Android Lint coroutine checks, Koin `CheckKoinModulesTest`, unit tests.  
**Review Gate:** Automated (Stage 1) & Review Gate (Stage 3).

---

## Overview

Asynchronous execution and dependency injection are core foundations of the Fairphone Moments architecture. Improper coroutine scoping causes launcher freezes and ANRs, while broken DI registrations crash the launcher immediately on startup.

---

## Rules

### Rule 6.1: Coroutines & Structured Concurrency
- **Coroutines & Flow Only:** Use Kotlin Coroutines and `Flow` exclusively for asynchronous operations and reactive streams.
- **No `runBlocking` on Main Thread:** Prohibit `runBlocking` on the Android main thread or in ViewModels/Composables.
- **ViewModel Scoping:** Launch coroutines using `viewModelScope`.
- **Cancellation Preservation:** Always rethrow `CancellationException` when catching exceptions inside coroutine blocks. Swallowing `CancellationException` breaks structured concurrency and causes zombie coroutines.
- **Dispatcher Discipline:**
  - `Dispatchers.IO`: DataStore I/O, `ContentResolver` contact queries, Zen rule broadcasts.
  - `Dispatchers.Default`: Heavy computations (wallpaper luminance calculation, complex sorting).
  - `Dispatchers.Main`: UI state emissions and screen transitions.

### Rule 6.2: Clean Dependency Injection with Koin
- **Koin Only:** Use Koin exclusively. Do not introduce Hilt, Dagger, or manual Service Locators.
- **Module Organization:** Register dependencies in their dedicated Koin modules under `app/src/main/java/com/fairphone/spring/launcher/di/`:
  - `UiModule.kt`: ViewModels using `viewModelOf(::MyViewModel)`
  - `DomainModule.kt`: Use Cases using `factoryOf(::MyUseCase)` / `singleOf`
  - `DataModule.kt`: Repositories and DataSources using `singleOf(::MyRepoImpl) { bind<MyRepo>() }`
- **Mandatory DI Verification:** Run `CheckKoinModulesTest` after adding or modifying any injectable dependency.

---

## Examples

### ❌ Non-Compliant

```kotlin
// Swallowing CancellationException and missing Koin registration
fun loadData() {
    viewModelScope.launch {
        try {
            repository.fetchApps()
        } catch (e: Exception) { // ❌ Swallows CancellationException
            Log.e("Launcher", "Error: $e")
        }
    }
}
```

### ✅ Compliant

```kotlin
// Proper cancellation handling
fun loadData() {
    viewModelScope.launch {
        try {
            repository.fetchApps()
        } catch (e: CancellationException) {
            throw e // ✅ Must rethrow CancellationException
        } catch (e: Exception) {
            Log.e("Launcher", "Error loading apps", e)
        }
    }
}

// Clean Koin module registration in UiModule.kt
val uiModule = module {
    viewModelOf(::HomeScreenViewModel)
    viewModelOf(::ModeSwitcherViewModel)
}
```

---

## Verification & Audit Checklist

- [ ] Zero usage of `runBlocking` on the main thread.
- [ ] `CancellationException` is explicitly rethrown in all coroutine catch blocks.
- [ ] Flows collected with lifecycle awareness (`collectAsStateWithLifecycle`).
- [ ] All new ViewModels, Use Cases, and Repositories registered in appropriate Koin modules.
- [ ] `./gradlew testDebugUnitTest --tests "com.fairphone.spring.launcher.CheckKoinModulesTest"` passes cleanly.
