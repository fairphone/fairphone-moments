# Module 4: Architecture, Unidirectional Data Flow & Layering (`ARCHITECTURE`)

**Applicability:** All modules, packages, ViewModels, Use Cases, and Repositories in `spring-launcher-app`.  
**Key Enforcement:** Koin module verification, static analysis, code reviews.  
**Review Gate:** Automated (Stage 1) & Review Gate (Stage 3).

---

## Overview

A robust launcher application relies on clear architectural separation, predictable state propagation via Unidirectional Data Flow (UDF), and strict boundaries preventing business logic leakage into presentation or persistence frameworks. ViewModels must never leak Android UI references, and business operations must be encapsulated in testable Use Cases.

---

## Rules

### Rule 4.1: Clean Architecture Layer Boundaries
- **Presentation Layer:** Jetpack Compose screens, ViewModels, navigation events. Owns UI state and translates user interactions into Use Case invocations.
- **Domain Layer:** Pure business logic. Contains domain models, repository interfaces, and single-purpose UseCases inheriting from `UseCase<INPUT, RESULT>` or `FlowUseCase<INPUT, RESULT>`.
- **Data Layer:** Data sources (`ProfileDataSource`, `DeviceContactDataSource`), DataStore serializers, Protobuf models, and repositories (`LauncherProfileRepositoryImpl`, `AppInfoRepositoryImpl`). Hides persistence details behind repository interfaces.

### Rule 4.2: Unidirectional Data Flow (UDF)
- Follow the unidirectional data flow cycle:  
  $$\text{Compose UI} \longrightarrow \text{ViewModel Event} \longrightarrow \text{UseCase / Repository} \longrightarrow \text{DataStore} \longrightarrow \text{StateFlow} \longrightarrow \text{Compose UI}$$
- Expose a single immutable UI state model per screen via `StateFlow<UiState>` from ViewModels; never expose `MutableStateFlow`.
- ViewModels must **never** reference `Context`, `View`, `Activity`, or `Fragment`.

### Rule 4.3: File Modularity & Size Guardrail
- Maintain file modularity: enforce a hard limit of **500 Lines of Code (LOC)** per Kotlin file to prevent God classes.
- Extract complex sub-composables, settings items, and helper mappers into dedicated files.

---

## Examples

### ❌ Non-Compliant

```kotlin
// Domain usecase holding Android Activity context and leaking DataStore directly
class SetActiveModeUseCase(private val context: Context) {
    fun execute(modeId: String) {
        context.profileDataStore.updateData { ... }
    }
}
```

### ✅ Compliant

```kotlin
// Domain layer: UseCase inheriting from standard base class
class SetActiveProfileUseCase(
    private val repository: LauncherProfileRepository
) : UseCase<String, Unit>() {
    override suspend fun execute(params: String): Result<Unit> {
        return repository.setActiveProfile(params)
    }
}

// Presentation layer: ViewModel with single StateFlow and UDF
class ModeSwitcherViewModel(
    private val getActiveProfileUseCase: GetActiveProfileUseCase,
    private val setActiveProfileUseCase: SetActiveProfileUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow<ModeSwitcherUiState>(ModeSwitcherUiState.Loading)
    val uiState: StateFlow<ModeSwitcherUiState> = _uiState.asStateFlow()

    fun onModeSelected(profileId: String) {
        viewModelScope.launch {
            setActiveProfileUseCase.execute(profileId)
        }
    }
}
```

---

## Verification & Audit Checklist

- [ ] ViewModels expose read-only `StateFlow`, never `MutableStateFlow`.
- [ ] ViewModels hold zero references to Android lifecycle classes (`Context`, `Activity`, `View`).
- [ ] Business logic encapsulated in `UseCase` or `FlowUseCase` classes.
- [ ] Repositories encapsulate all data access and persistence details.
- [ ] All Kotlin files stay within the 500 LOC guardrail.
