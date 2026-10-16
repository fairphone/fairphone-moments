# Module 5: Data Persistence & Protocol Buffers (`DATA_STORAGE`)

**Applicability:** DataStore persistence, Protocol Buffers (`.proto`), serializers, and repositories in `spring-launcher-app`.  
**Key Enforcement:** Protobuf compilation, DataStore migrations, unit tests.  
**Review Gate:** Automated (Stage 1) & Review Gate (Stage 3).

---

## Overview

User profiles, modes, visible applications, sound settings, and wallpaper configurations in Fairphone Moments are persisted using **DataStore with Protocol Buffers (`.proto`)**. A broken schema or migration bug can reset user home screens or crash the launcher on boot. Backwards compatibility is mandatory for all schema modifications.

Schema file: `app/src/main/proto/launcher_profile.proto`

---

## Rules

### Rule 5.1: Strict Protobuf Backwards Compatibility
- **Never Change Existing Field Numbers:** Wire tags (e.g. `string id = 1;`) are immutable identifiers. Changing a tag corrupts existing user data deserialization.
- **Never Change Data Types:** Do not alter existing field types (e.g., from `string` to `int32`, or singular to `repeated`).
- **Never Delete Existing Fields:** Mark deprecated fields with `[deprecated = true]` or `reserved <tag_number>;`. Never reuse tag numbers.
- **Append New Fields with Unique Tags:** Always assign fresh, unused field numbers:
  ```protobuf
  bool reduce_brightness_enabled = 13;
  ```
- **Enum Defaults:** Always define tag `0` as the default / unspecified enum value (e.g., `CONTACT_TYPE_NONE = 0;`).

### Rule 5.2: Safe DataStore Serializers & Corruption Handling
- Always configure `ReplaceFileCorruptionHandler` returning `LauncherProfiles.getDefaultInstance()` to prevent startup crash loops on corrupted files.
- Register DataStore migrations in `DataModule.kt` (e.g. `MIGRATION_LAUNCHER_PROFILE_APPS`) when upgrading structures.
- Use `appPrefsDataStore` (`AppPrefsImpl`) for simple non-profile key-value settings.

### Rule 5.3: Error & Exception Handling
- Wrap DataStore and system I/O operations in `runCatching` or repository `Result` returns; never allow raw I/O exceptions to escape unhandled into ViewModels.

---

## Examples

### ❌ Non-Compliant

```protobuf
// ❌ VIOLATION: Reused tag 3 with a different type, breaking deserialization of existing profiles
message LauncherProfile {
    string id = 1;
    string name = 2;
    int32 icon_res_id = 3; // Previously: string icon = 3;
}
```

### ✅ Compliant

```protobuf
message LauncherProfile {
    string id = 1;
    string name = 2;
    string icon = 3;
    string bg_color1 = 4;
    string bg_color2 = 5;
    repeated LauncherProfileApp launcher_profile_apps = 6;
    ContactType allowed_contacts = 7;
    bool repeat_call_enabled = 8;
    string wallpaper_id = 9;
    DarkModeSetting ui_mode = 10;
    bool blue_light_filter_enabled = 11;
    SoundSetting sound_setting = 12;
    bool battery_saver_enabled = 13;
    bool reduce_brightness_enabled = 14; // ✅ Appended with new tag
}
```

---

## Verification & Audit Checklist

- [ ] Protobuf compilation passes: `./gradlew generateDebugProto`.
- [ ] No existing field numbers or field types altered in `launcher_profile.proto`.
- [ ] Default values provided for all new fields.
- [ ] `ProfileDataSourceTest` passes without assertion errors.
- [ ] DataStore corruption handlers configured.
