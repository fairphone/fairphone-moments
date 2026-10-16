# Module 9: Testing, Verification & Code Coverage (`TESTING`)

**Applicability:** All unit tests, Robolectric tests, Koin module checks, and verification workflows in `spring-launcher-app`.  
**Key Enforcement:** Robolectric, JUnit, Koin Test, Android Lint.  
**Review Gate:** Automated Suite (Stage 1) & Review Gate (Stage 3).

---

## Overview

High-quality testing prevents regressions, enforces architecture boundaries, and verifies business logic behavior. Automated tests must be deterministic, cleanly isolated, and validate DI graph integrity and DataStore serialization.

---

## Rules

### Rule 9.1: Test Conventions & Frameworks
- **Frameworks:** Use JUnit 4/5, Robolectric (`@RunWith(RobolectricTestRunner::class)`), Mockito Kotlin / MockK, and `kotlinx-coroutines-test`.
- **Descriptive Naming Convention:** Name test functions following the Given-When-Then pattern:
  ```kotlin
  @Test
  fun `given [precondition] when [action] then [expected result]`()
  ```
- **Deterministic Coroutine Testing:** Use `runTest` and `StandardTestDispatcher` with `advanceUntilIdle()` to prevent timing flakiness.
- **Koin DI Graph Verification:** Verify Koin modules using `CheckKoinModulesTest` to catch missing injections before runtime.

### Rule 9.2: Mocking Boundaries
- Mock at the repository and use case boundaries.
- When testing `ProfileDataSource`, test with the real Protobuf DataStore instance to verify serialization fidelity.

---

## Examples

### ❌ Non-Compliant

```kotlin
// Vague test name, uses Thread.sleep, non-deterministic
@Test
fun testProfile() {
    viewModel.onModeSelected("1")
    Thread.sleep(1000) // ❌ Arbitrary delay causes flakiness
    assertNotNull(viewModel.screenState.value)
}
```

### ✅ Compliant

```kotlin
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ModeSwitcherViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val getActiveProfileUseCase: GetActiveProfileUseCase = mock()
    private val setActiveProfileUseCase: SetActiveProfileUseCase = mock()
    private lateinit var viewModel: ModeSwitcherViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        whenever(getActiveProfileUseCase.execute(Unit)).thenReturn(flowOf(mockProfile))
        viewModel = ModeSwitcherViewModel(getActiveProfileUseCase, setActiveProfileUseCase)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `given active profile when mode selected then updates active profile`() = runTest(testDispatcher) {
        whenever(setActiveProfileUseCase.execute("target_id")).thenReturn(Result.success(Unit))

        viewModel.onModeSelected("target_id")
        advanceUntilIdle()

        verify(setActiveProfileUseCase).execute("target_id")
    }
}
```

---

## Verification & Audit Checklist

- [ ] Tests follow `` `given [precondition] when [action] then [expected result]` `` naming.
- [ ] No `Thread.sleep()` in unit tests; `runTest` used.
- [ ] `./gradlew testDebugUnitTest --tests "com.fairphone.spring.launcher.CheckKoinModulesTest"` passes.
- [ ] `./gradlew testDebugUnitTest --tests "com.fairphone.spring.launcher.data.datasource.ProfileDataSourceTest"` passes.
