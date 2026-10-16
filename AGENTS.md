<!--
SPDX-FileCopyrightText: 2026 FairPhone B.V.
SPDX-License-Identifier: EUPL-1.2
-->

# Project: Fairphone Moments (Spring Launcher)

This document provides mandatory engineering guidelines, architectural constraints, and verification workflows for AI agents and developers working on the Fairphone Moments (`spring-launcher-app`) codebase.

---

## 1. Project Overview & Quick Facts

Fairphone Moments is the mindful, customizable home screen experience developed for Fairphone devices. It provides an elegant, minimalist user interface centered around customizable focus profiles (modes), curated visible applications, contact filtering, and system Zen (Do Not Disturb) automation.

| Dimension | Specification |
| :--- | :--- |
| **Application ID** | `com.fairphone.spring.launcher` |
| **Source Package** | `com.fairphone.spring.launcher` |
| **Target / Compile SDK** | 35 (Android 15) |
| **Min SDK** | 35 |
| **Language** | Kotlin 2.x |
| **UI Framework** | **100% Jetpack Compose** with Material 3 (Strictly no XML layouts) |
| **Architecture** | Clean Architecture / MVVM (ViewModel + UseCase + Repository) |
| **Dependency Injection** | **Koin** (`koin-android`, `koin-androidx-compose`) |
| **Persistence** | DataStore with Protocol Buffers (`launcher_profile.proto`) + Preferences DataStore |
| **Asynchronous Engine** | Kotlin Coroutines & Flow |
| **Testing** | JUnit 4/5, Robolectric, Mockito Kotlin / MockK, `kotlinx-coroutines-test`, Koin Test |

---

## 2. Architecture & Tech Stack

```
┌────────────────────────────────────────────────────────┐
│                   Jetpack Compose UI                   │
│   (Screens, FP6 Previews, Material 3 SpringLauncherTheme)│
└───────────────────────────▲────────────────────────────┘
                            │ (Observes StateFlow / Dispatches Events)
┌───────────────────────────┴────────────────────────────┐
│                       ViewModels                       │
│      (UI State management, viewModelScope coroutines)  │
└───────────────────────────▲────────────────────────────┘
                            │ (Calls UseCases)
┌───────────────────────────┴────────────────────────────┐
│                      Domain Layer                      │
│     (UseCase<I, O>, FlowUseCase<I, O>, Zen Rules)     │
└───────────────────────────▲────────────────────────────┘
                            │ (Uses Repositories)
┌───────────────────────────┴────────────────────────────┐
│                       Data Layer                       │
│  (DataStore with Protobuf, Repositories, DataSources)   │
└────────────────────────────────────────────────────────┘
```

| Layer | Technologies / Libraries | Architectural Constraints |
| :--- | :--- | :--- |
| **UI & Presentation** | Jetpack Compose, Material 3, Navigation | No XML layouts. Use Unidirectional Data Flow (UDF). State hoisted to ViewModels. Screen composables accept state and event lambdas. |
| **ViewModels** | `androidx.lifecycle.ViewModel`, Koin `viewModelOf` | Never hold `Context`, `View`, or Compose node references. Expose read-only `StateFlow`. Use `viewModelScope`. |
| **Domain Layer** | Kotlin Coroutines, Kotlin `Result` | Single-responsibility Use Cases inheriting from `UseCase<I, R>` or `FlowUseCase<I, R>`. |
| **Data Layer** | DataStore, Protocol Buffers (`.proto`), Preferences DataStore | Repositories mediate all data access. Serializers handle protobuf serialization with fallback corruption handlers. |
| **Dependency Injection**| Koin DSL | All components registered in `di/DataModule.kt`, `di/DomainModule.kt`, or `di/UiModule.kt`. No Hilt/Dagger. |
| **System Integration** | Zen / DND Rules, NotificationListener, TileService | Strict permission handling (`READ_CONTACTS`, `isNotificationPolicyAccessGranted`). |

---

## 3. Project Structure

```
spring-launcher-app/
├── Android.bp                            # AOSP platform build configuration (privileged prebuilt system app)
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/fairphone/spring/launcher/
│   │   │   │   ├── activity/            # Main entry point activities (Home, Settings, SwitchStateChange)
│   │   │   │   │   └── viewmodel/       # Activity ViewModels
│   │   │   │   ├── data/
│   │   │   │   │   ├── datasource/      # DataSources (Profile, Contacts)
│   │   │   │   │   ├── model/           # DTOs, Defaults, LauncherColors
│   │   │   │   │   ├── prefs/           # AppPrefs preferences
│   │   │   │   │   ├── repository/      # Repository implementations
│   │   │   │   │   └── serializer/      # Protobuf DataStore serializers
│   │   │   │   ├── di/                  # Koin modules (DataModule, DomainModule, UiModule)
│   │   │   │   ├── domain/usecase/      # Business logic use cases (base, contacts, profile)
│   │   │   │   ├── service/             # System services & notification listener
│   │   │   │   ├── ui/
│   │   │   │   │   ├── component/       # Reusable Compose widgets (buttons, cards, search, selector)
│   │   │   │   │   ├── icons/           # Vector icon sets (mode icons, nav icons)
│   │   │   │   │   ├── navigation/      # Compose navigation graphs and destinations
│   │   │   │   │   ├── screen/          # Feature screens (home, mode creator/switcher, onboarding, settings)
│   │   │   │   │   ├── state/           # UI state holders and layout states
│   │   │   │   │   ├── theme/           # SpringLauncherTheme, Color, Type
│   │   │   │   │   └── FP6Preview.kt    # Fairphone 6 Compose preview annotations
│   │   │   │   └── util/                # Appearance, Zen, Sound, User, Wallpaper managers
│   │   │   ├── proto/
│   │   │   │   └── launcher_profile.proto # Protobuf profile schema definition
│   │   │   └── res/                     # Drawables, fonts, strings, values
│   │   └── test/java/com/fairphone/spring/launcher/ # Unit & Koin module tests
│   └── build.gradle.kts
├── config/                               # OWASP dependency suppressions and license policies
├── fastlane/                             # Deployment automation lanes (internal, alpha, production)
├── gradle/libs.versions.toml             # Version catalog dependencies
├── scripts/                              # Developer and ADB automation scripts
│   ├── change-version.sh                # Semantic version updater
│   ├── disable_spring.sh                # ADB script to simulate hardware switch toggle off
│   ├── enable_spring.sh                 # ADB script to simulate hardware switch toggle on
│   └── get-version.sh                   # Version retrieval script
├── AGENTS.md                             # AI developer entry point (this file)
└── REUSE.toml                            # License compliance configuration
```

---

## 4. Modular AI Agent Rules Reference

Consult the modular AI agent rules and standards in [`.agents/rules/README.md`](.agents/rules/README.md) before making changes. The directory provides dedicated rules covering:
- AI comment hygiene and ban on AI journey/reasoning in code
- 100% Jetpack Compose UI policy and Fairphone 6 previews
- Design tokens, theming, and typography
- Clean Architecture, MVVM, and single-responsibility Use Cases
- Protobuf schema evolution and DataStore persistence safety
- Kotlin Coroutines, Flow, and Koin DI module registrations
- Accessibility (WCAG / large fonts) and localization
- Android security, system permissions, and DND/Zen management
- Unit testing with Robolectric and Koin dependency verification
- Non-destructive agent operations and review verification gates

---

## 5. Platform, Hardware & System Integration Details

### 5.1 Hardware Switch Integration & ADB Emulation
The launcher is deeply coupled with Fairphone's physical hardware focus switch / slider:
- **Switch Activity Entry Point:** `SwitchStateChangeActivity` manages state transitions triggered by the physical switch. Configured with `android:launchMode="singleInstance"`, transparent window styling (`@style/Theme.ActivityTransparent`), and background window blur via `setupWindowBlurListener()`.
- **Intent Contract:**
  - Intent Action: `com.fairphone.action.SHOW_SWITCH_BUTTON_HINT` (and `android.intent.action.MAIN`).
  - Extras:
    - `com.fairphone.spring.launcher.extra.switch_button_state` (String: `"ENABLED"` or `"DISABLED"`).
    - `com.fairphone.spring.launcher.extra.show_overlay` (Boolean: triggers `SwitchStateChangeOverlayScreen`).
- **Switch Lifecycle Coordination:** Orchestrates focus mode DND activation (`handleDnd`), lockscreen wallpaper updates via `LockscreenWallpaperSwitcherWorker`, and overlay exit animations.
- **ADB Simulation Scripts:** In `scripts/`:
  - `enable_spring.sh [-o true|false]`: Simulates flipping the hardware switch to enabled.
  - `disable_spring.sh [-o true|false]`: Simulates flipping the hardware switch to disabled.

### 5.2 AOSP ROM Integration & System Privileges (`Android.bp`)
Beyond being a standalone application, the project is structured for platform / system image integration:
- **Platform Packaging (`Android.bp`):** Configures `SpringLauncher` as a prebuilt privileged platform application (`android_app_import` with `privileged: true`, `presigned: true`, `preprocessed: true`, and `dex_preopt: { enabled: false }`).
- **Privileged & Signature System Permissions (`AndroidManifest.xml`):**
  - `android.permission.INTERACT_ACROSS_USERS_FULL`: Enables cross-user queries across personal and managed enterprise work profiles.
  - `android.permission.WRITE_SECURE_SETTINGS` & `WRITE_SETTINGS`: Used by `DeviceAppearanceManagerImpl` to modify system secure settings (e.g. blue light filter `Settings.Secure.NIGHT_DISPLAY_ACTIVATED`).
  - `android.permission.MODIFY_DAY_NIGHT_MODE`: Toggles system-wide dark/light theme.
  - `android.permission.POWER_SAVER`: Controls device power-saving mode.
  - `android.permission.NETWORK_AIRPLANE_MODE`: Toggles airplane mode.
  - `android.permission.READ_WALLPAPER_INTERNAL` & `SET_WALLPAPER`: Accesses and updates internal wallpaper resources.
  - `android.permission.MODIFY_AUDIO_ROUTING`: Adjusts system audio routing.
- **Core Exported Activities:**
  - `SpringLauncherHomeActivity`: Primary home launcher (`ACTION_MAIN`, `CATEGORY_HOME`, `CATEGORY_DEFAULT`, `CATEGORY_LAUNCHER_APP`).
  - `LauncherSettingsActivity`: Settings screen (`com.fairphone.action.SPRING_LAUNCHER_SETTINGS`).

### 5.3 Android 15 (SDK 35) Zen / Priority Modes Architecture
The launcher provides tight integration with Android 15's notification policy features:
- **System DND Integration (`ZenNotificationManagerImpl`):** Interacts with Android 15's `NotificationManager` and `AutomaticZenRule` APIs to enforce profile focus modes at the OS level.
- **`ZenDeviceEffects`:** Applies display effects directly without app-level hacks:
  - Grayscale mode: `setShouldDisplayGrayscale(true)`.
  - Night mode / dark theme: `setShouldUseNightMode(true)`.
- **`ZenPolicy` Configuration:** Builds fine-grained priority interruption filters:
  - Contact mapping: `ContactType.CONTACT_TYPE_EVERYONE -> ZenPolicy.PEOPLE_TYPE_ANYONE`, `CONTACT_TYPE_STARRED -> ZenPolicy.PEOPLE_TYPE_STARRED`, `CONTACT_TYPE_ALL_CONTACTS -> ZenPolicy.PEOPLE_TYPE_CONTACTS`, etc.
  - Channel, media (`allowMedia(true)`), repeat caller (`allowRepeatCallers`), and visual suppression (`hideAllVisualEffects()`).
- **Orphan Zen Rule Reconciliation (`SweepOrphanZenRulesUseCase`):** Automatically clears forward orphans (lingering system rules after app storage reset) and reverse orphans (profiles referencing deleted system rules).
- **Bootstrap Concurrency (`BootstrapSpringLauncherUseCase`):** Registered as a Koin `single` using a coroutine `Mutex` to serialize initialization across concurrent entry points (`App.onCreate`, `HomeScreenViewModel`, and `SwitchStateChangeViewModel`).

### 5.4 Multi-User & Android Enterprise Work Profile Support
- **Multi-User App Discovery:** `AppInfoRepositoryImpl` discovers installed packages across all active user handles via `UserManager.getUserProfiles()`.
- **Managed Profile Detection:** `UserUtils.isManagedProfile` checks whether a `UserHandle` belongs to a managed work profile using reflection on `UserManager.isManagedProfile`.
- **Visual Work Badging:** Work profile apps are flagged in `AppInfo.isWorkApp` and decorated with `WorkAppBadge` in Compose UI.
- **Protobuf Schema Representation:** `LauncherProfileApp(packageName, isWorkApp)` distinguishes personal and managed work apps within each focus mode.

### 5.5 Retail In-Store Demo Mode & WebView Showcase
- **Retail Mode Detection:** `Context.isDeviceInRetailDemoMode()` checks `DevicePolicyManager.isDeviceOwnerApp("com.fairphone.retaildemo2")`.
- **In-Store UI Showcase:** `HomeScreen` conditionally displays `FairphoneMomentsDemoCard` when retail demo mode is active.
- **In-App WebView (`FairphoneWebViewScreen`):**
  - Dynamic CSS injection: `hideHeaderAndFooter` and `disableOverflow` strip web headers/footers for a clean full-screen showcase.
  - Custom file picker: Implements `WebChromeClient.onShowFileChooser` with `ActivityResultContracts.OpenDocument` for in-web file uploads.
  - Navigation security and error handling via `FairphoneWebViewScreenState`.

---

## 6. Operating Rules for AI Agents

All autonomous agents and developers must strictly adhere to these 10 operating guardrails:

1. **Package & Layer Integrity:** Maintain canonical namespace `com.fairphone.spring.launcher`. Respect clean boundaries (UI $\rightarrow$ ViewModel $\rightarrow$ Domain UseCase $\rightarrow$ Repository / DataSource).
2. **100% Jetpack Compose Policy:** Strictly zero XML layouts under `res/layout/`. Build all UI components with Jetpack Compose and Material 3 design tokens.
3. **"No Moving Values" Diff Discipline:** Never alter existing hardcoded padding, animation durations, or dimension constants without explicit instruction or design spec requirement.
4. **Zero AI Reasoning / Journey Chatter in Code:** Comments must explain *Why*, never *What*. Ban trial-and-error logs, session notes, prompts, or AI internal reasoning from production source code.
5. **Minimal Atomic Change Scope:** Keep diffs concise and surgical. Adhere to the file size guardrail ($\le 500$ LOC per Kotlin file).
6. **Living Documentation Synchronization:** Keep `AGENTS.md` and `.agents/rules/` updated whenever architecture, build types, or system integrations evolve.
7. **Stateless UI with Light/Dark Previews:** Every screen composable must be stateless with hoisted events, accompanied by `@FP6Preview` and `@FP6PreviewDark` preview annotations.
8. **Permissions Governance & Justification:** Any new permission in `AndroidManifest.xml` must include a clear inline comment detailing why it is necessary and how runtime fallbacks are handled.
9. **Secret & Credential Protection:** Never commit release keys (`spring_launcher_release_key.jks`), passwords, or service account JSON files.
10. **Strict Execution of Verification Suites:** Never mark a task complete without executing the mandatory verification workflow (compilation, unit tests, Koin module verification, and REUSE licensing).

---

## 7. Three-Stage Verification & Review Gate

Before submitting code, execute this three-stage review gate:

### Stage 1: Automated Verification
- Run full unit tests: `./gradlew testDebugUnitTest`
- Verify Koin DI graph: `./gradlew testDebugUnitTest --tests "com.fairphone.spring.launcher.CheckKoinModulesTest"`
- Verify Protobuf persistence: `./gradlew testDebugUnitTest --tests "com.fairphone.spring.launcher.data.datasource.ProfileDataSourceTest"`
- Verify code compilation and proto generation: `./gradlew generateDebugProto assembleDebug`

### Stage 2: Static Analysis & Compliance
- Run Android Lint: `./gradlew lintDebug`
- Run SPDX licensing check: `reuse lint`

### Stage 3: Pre-Submission Review & Sign-Off
- **Regressions & Drift:** Check that existing features, themes, and persistence mechanisms remain intact.
- **Edge Cases & Boundaries:** Verify empty states, loading states, permission denials, and large font scaling.
- **Rule Compliance:** Confirm zero XML layouts, proper Koin registration, and no AI reasoning comments.

---

## 8. Common Tasks Pre-Flight Checklist

### Before Starting:
- Identify all impacted layers (UI, ViewModel, Domain UseCase, Repository, Protobuf schema, Koin modules).
- Check relevant modular rules in `.agents/rules/`.

### When Implementing:
- Ensure UI composables accept state and emit event lambdas.
- Add `@FP6Preview` and `@FP6PreviewDark` to new composables.
- Create single-responsibility UseCases inheriting `UseCase<I, R>` or `FlowUseCase<I, R>`.
- **Register components immediately in Koin:**
  - ViewModels $\rightarrow$ `di/UiModule.kt`
  - UseCases $\rightarrow$ `di/DomainModule.kt`
  - Repositories/DataSources $\rightarrow$ `di/DataModule.kt`
- If modifying `launcher_profile.proto`, only append new fields with fresh tag numbers.
- Keep file sizes under 500 lines of code.

### Before Submitting:
- Run all commands in the Three-Stage Verification Gate.
- Ensure all new strings are localized in `res/values/strings.xml`.
- Confirm REUSE compliance (`reuse lint`).

---

## 9. Device Testing, Staging Build & Android CLI Verification

To test and verify changes on a physical Fairphone 6 device or emulator, leverage the following workflows:

### 9.1 Staging Build Type (`staging`)
The application defines a dedicated `staging` build variant in `app/build.gradle.kts`:
- **Same Application ID & Signing as Release:** Unlike `debug` (which adds `.debug` suffix), `staging` uses `com.fairphone.spring.launcher` and the release signing configuration (`spring_launcher_release_key.jks`).
- **Install on Top of Pre-installed / Production App:** Allows installing updates directly on top of the existing version running on a Fairphone 6 device without uninstalling, preserving existing user profile DataStore and system permissions.
- **Debuggable & Non-minified:** Configured with `isDebuggable = true` and `isMinifyEnabled = false`, enabling full logcat inspection, debugger attachment, and rapid iteration.

Build and install commands:
```bash
# Build the staging APK
./gradlew assembleStaging

# Install staging APK directly to connected device
./gradlew installStaging
```

### 9.2 Android CLI & Skill Integration
Use the `android` CLI tool or the `android` / `android-cli` skills to inspect and interact with connected Fairphone devices:

#### 1. Device Inspection & Status
```bash
# Check connected device information
android info

# Or via ADB
adb devices
```

#### 2. Deploying and Running
```bash
# Fast install using delta transfer
android install --apks=app/build/outputs/apk/staging/app-staging.apk

# Launch the main home launcher activity
android run --activity=com.fairphone.spring.launcher.activity.SpringLauncherHomeActivity
```

#### 3. Inspecting UI & Layout Tree
```bash
# Inspect current UI element hierarchy in structured JSON format
android layout --pretty

# Capture screen visually
android screen capture /tmp/fp6_screen.png
```

#### 4. Verifying Hardware Switch Actions via ADB
```bash
# Simulate hardware switch toggle to ENABLED (Moments mode active) with overlay
./scripts/enable_spring.sh -o true

# Simulate hardware switch toggle to DISABLED with overlay
./scripts/disable_spring.sh -o true
```

#### 5. Monitoring Logs & Catching Crashes
```bash
# Filter logs for Spring Launcher tags
adb logcat -s SpringLauncher:* AndroidRuntime:E
```

---

## 10. How to Make Changes Safely

### 1. UI & Navigation
- Implement new screens as `@Composable` functions under `ui/screen/<feature>/`.
- Define screen states with `@Immutable` / `@Stable` data classes.
- Standardize previews using annotations from `FP6Preview.kt`:
  ```kotlin
  @FP6Preview
  @FP6PreviewDark
  @Composable
  private fun MyScreenPreview() {
      SpringLauncherTheme {
          MyScreenContent(...)
      }
  }
  ```
- Declare any new activity in `AndroidManifest.xml` with explicit `android:exported`.

### 2. ViewModels & Dependency Injection (Koin)
- Create ViewModels in `ui/screen/<feature>/` or `activity/viewmodel/`.
- Inject dependencies through constructor parameters.
- **Register immediately in `di/UiModule.kt`**:
  ```kotlin
  val uiModule = module {
      viewModelOf(::MyNewViewModel)
  }
  ```
- **Register UseCases in `di/DomainModule.kt`**:
  ```kotlin
  val domainModule = module {
      factoryOf(::MyNewUseCase)
  }
  ```
- **Register Repositories/DataSources in `di/DataModule.kt`**:
  ```kotlin
  val dataModule = module {
      singleOf(::MyNewRepositoryImpl) { bind<MyNewRepository>() }
  }
  ```

### 3. Data & Storage (Protocol Buffers)
- The schema is located at `app/src/main/proto/launcher_profile.proto`.
- **Backwards Compatibility Rule**: Never change existing field numbers or field types. Only append new fields with fresh tag numbers and default values.
- Handle migrations in `DataModule.kt` (`Context.profileDataStore`).

### 4. Domain & Use Cases
- Implement business logic as Use Cases inheriting `UseCase<INPUT, RESULT>` or `FlowUseCase<INPUT, RESULT>`.
- Use Cases must have a single public `execute(...)` function.

### 5. System Permissions & Zen / DND Handling
- Always check `NotificationManager.isNotificationPolicyAccessGranted()` before attempting to modify `AutomaticZenRule` instances via `ZenNotificationManager`.
- Always check `READ_CONTACTS` before querying contacts via `DeviceContactDataSource`.

---

## 11. Build, Run, and Test Commands

| Command | Action |
| :--- | :--- |
| `./gradlew assembleDebug` | Build debug APK |
| `./gradlew assembleStaging` | Build staging APK (production package ID, debuggable, release-signed) |
| `./gradlew installDebug` | Install debug build to connected device / emulator |
| `./gradlew installStaging` | Install staging build on top of existing Fairphone production install |
| `./gradlew generateDebugProto` | Generate Protobuf Java & Kotlin Lite bindings |
| `./gradlew testDebugUnitTest` | Run all unit tests |
| `./gradlew testDebugUnitTest --tests "com.fairphone.spring.launcher.CheckKoinModulesTest"` | Verify Koin dependency injection graph |
| `./gradlew testDebugUnitTest --tests "com.fairphone.spring.launcher.data.datasource.ProfileDataSourceTest"` | Verify Protobuf DataStore persistence |
| `./gradlew lintDebug` | Run Android lint on debug variant |
| `./gradlew check` | Run all verification checks (unit tests + lint) |
| `reuse lint` | Validate SPDX license and copyright compliance |
| `./scripts/enable_spring.sh -o true` | Simulate hardware focus switch enabled via ADB |
| `./scripts/disable_spring.sh -o true` | Simulate hardware focus switch disabled via ADB |

---

## 12. Mandatory Verification Workflow for AI Agents

Every AI agent must execute this sequential verification workflow before concluding any task:

1. **Verify Code Compilation & Protos**:
   ```bash
   ./gradlew generateDebugProto assembleDebug
   ```
2. **Execute Unit Tests & DI Verification**:
   ```bash
   ./gradlew testDebugUnitTest --tests "com.fairphone.spring.launcher.CheckKoinModulesTest"
   ./gradlew testDebugUnitTest --tests "com.fairphone.spring.launcher.data.datasource.ProfileDataSourceTest"
   ```
3. **Execute Static Analysis & Lint**:
   ```bash
   ./gradlew lintDebug
   ```
4. **Validate REUSE License Compliance**:
   ```bash
   reuse lint
   ```

---

## 13. Do and Don't for AI Agents

#### Do:
- **Do** respect the 100% Compose UI policy.
- **Do** update Koin DI modules (`DataModule`, `DomainModule`, `UiModule`) whenever creating new classes.
- **Do** run `CheckKoinModulesTest` after adding new dependencies or ViewModels.
- **Do** maintain strict backwards compatibility when updating `launcher_profile.proto`.
- **Do** add `@FP6Preview` and `@FP6PreviewDark` to all new Compose components and screens.
- **Do** extract all user-facing strings to `res/values/strings.xml`.
- **Do** use `staging` build variant for on-device testing over existing installations.
- **Do** add standard Fairphone SPDX license headers to all new files.

#### Don't:
- **Don't** introduce XML layouts, ViewBinding, or Fragment-based UI.
- **Don't** introduce Hilt, Dagger, or manual Service Locators.
- **Don't** hold references to `Context`, `View`, or Compose nodes in ViewModels.
- **Don't** change existing Protobuf field numbers or data types.
- **Don't** hardcode colors, dimensions, or strings in Compose screens.
- **Don't** commit secrets, release keystores (`spring_launcher_release_key.jks`), or service account JSON files.
- **Don't** execute destructive git commands (`git reset --hard`, `git clean -fdx`).
