# Module 2: Jetpack Compose & UI Engineering (`COMPOSE_UI`)

**Applicability:** All Compose-based presentation layers, screens, and UI components in `spring-launcher-app`.  
**Key Enforcement:** Compose compiler metrics, Fairphone 6 UI preview inspection, Android Lint.  
**Review Gate:** Automated (Stage 1), Device Gate (Stage 2) & Review Gate (Stage 3).

---

## Overview

Fairphone Moments is built with a **100% Jetpack Compose UI** architecture. XML layout files, legacy Android Views, and Fragment-based UI are strictly prohibited. The launcher UI must remain responsive, visually consistent, and free from performance regressions caused by unnecessary recompositions across all launcher interactions (gestures, mode switching, wallpaper changes, search).

---

## Rules

### Rule 2.1: Compose-Only & Stateless-First Architecture
- **Strictly No XML Layouts:** Never add `.xml` layout files under `res/layout/`. All UI must be written as `@Composable` functions in Kotlin.
- **State Hoisting & UDF:** Composable screens must be stateless: accept immutable data models and emit actions via lambda callbacks (`onAction: (Action) -> Unit`).
- **Separate Screen Containers from Content:**
  - Screen composable collects ViewModel state and handles navigation callbacks.
  - Content composable receives pure state and event lambdas for previewability and testing.
- Never pass ViewModel instances directly into sub-composables or item renderers.

### Rule 2.2: Mandatory Fairphone 6 Previews (Light, Dark & Large Font)
- Every screen-level composable and custom component must include `@Preview` annotations using the standardized annotations in `FP6Preview.kt`:
  - `@FP6Preview` (Light mode on Fairphone 6 dimension `372x828dp`)
  - `@FP6PreviewDark` (Dark mode on Fairphone 6 dimension `372x828dp`)
  - `@PreviewLight` / `@PreviewDark` (Default dimension previews)
  - `@PreviewLightAugmentedFont` / `@PreviewDarkAugmentedFont` (Accessibility font scale `2.0f`)
- Ensure previews cover multiple dynamic states (default/content, loading, empty, and error).

### Rule 2.3: Recomposition & Stability Optimization
- Annotate UI state models and domain transfer models passed to composables with `@Immutable` or `@Stable`.
- Use stable collections (such as `ImmutableList` from `kotlinx.collections.immutable` or Kotlin lists with stable item keys) for list parameters to prevent unnecessary recompositions.
- Use `key` inside `LazyColumn` / `LazyRow` items (e.g. `items(apps, key = { it.id })`).
- Collect flows in UI using lifecycle-aware collectors (`collectAsStateWithLifecycle()`).
- Avoid heavy allocations inside recomposition loops; use `remember` and `derivedStateOf` where appropriate.

---

## Examples

### ❌ Non-Compliant

```kotlin
// Non-stateless: instantiates ViewModel inside reusable component
// Non-stable: uses raw MutableList and missing stable key
@Composable
fun ModeGrid(viewModel: ModeSwitcherViewModel = koinViewModel()) {
    val modes = viewModel.modes.collectAsState().value
    Column {
        modes.forEach { mode ->
            Text(text = mode.name)
        }
    }
}
```

### ✅ Compliant

```kotlin
@Composable
fun ModeSwitcherScreen(
    viewModel: ModeSwitcherViewModel = koinViewModel(),
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ModeSwitcherContent(
        state = uiState,
        onModeSelected = viewModel::onModeSelected,
        onOpenSettings = onOpenSettings,
        modifier = modifier,
    )
}

@Immutable
data class ModeSwitcherUiState(
    val modes: List<LauncherProfileUiModel> = emptyList(),
    val activeModeId: String = "",
    val isLoading: Boolean = false,
)

@Composable
fun ModeSwitcherContent(
    state: ModeSwitcherUiState,
    onModeSelected: (String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier) {
        items(state.modes, key = { it.id }) { mode ->
            ModeCard(
                mode = mode,
                isSelected = mode.id == state.activeModeId,
                onClick = { onModeSelected(mode.id) }
            )
        }
    }
}

@FP6Preview
@FP6PreviewDark
@Composable
private fun ModeSwitcherContentPreview() {
    SpringLauncherTheme {
        ModeSwitcherContent(
            state = ModeSwitcherUiState(
                modes = listOf(
                    LauncherProfileUiModel(id = "1", name = "Focus", icon = "ic_focus"),
                    LauncherProfileUiModel(id = "2", name = "Work", icon = "ic_work")
                ),
                activeModeId = "1"
            ),
            onModeSelected = {},
            onOpenSettings = {}
        )
    }
}
```

---

## Verification & Audit Checklist

- [ ] Zero XML layout files introduced in `res/layout/`.
- [ ] Both Light and Dark theme FP6 `@Preview` annotations present on all screens and components.
- [ ] UI models marked with `@Immutable` or `@Stable`.
- [ ] Lazy lists use explicit item keys (`key = { it.id }`).
- [ ] Stateless composables emit events via lambdas without direct ViewModel references.
- [ ] Flows collected with `collectAsStateWithLifecycle()`.
