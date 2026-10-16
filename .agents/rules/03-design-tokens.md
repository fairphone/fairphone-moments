# Module 3: Design Tokens, Theming & Typography (`DESIGN_TOKENS`)

**Applicability:** All UI surfaces, theme configurations, colors, and typography in `spring-launcher-app`.  
**Key Enforcement:** Android Lint, design tokens, static analysis.  
**Review Gate:** Automated (Stage 1), Device Gate (Stage 2) & Review Gate (Stage 3).

---

## Overview

Visual consistency and brand cohesion require strict adherence to design tokens. Hardcoded hex colors, raw pixel/dp measurements, and inconsistent typography create fragmented experiences, break dynamic theming support, and cause contrast defects on dark/light wallpaper backgrounds.

---

## Rules

### Rule 3.1: Single Source of Truth for Tokens
- All visual values (colors, spacing, typography, shapes, elevation) must map back to central design tokens (`SpringLauncherTheme`, `MaterialTheme.colorScheme`, and `LauncherTypography`).
- **No Hardcoded Hex Color Literals:** Never use `Color(0xFF...)` or `android.graphics.Color` directly in Compose screens, except when reading dynamic user-configured profile wallpaper gradient colors (`LauncherColors`).
- **No Hardcoded Dimensions:** Avoid arbitrary `dp` and `sp` numbers in layouts; use standard theme dimensions and typography definitions.
- **No Raw System Fonts:** Do not use `FontFamily.Default` or system fonts. All text styles use Fairphone fonts defined in `Type.kt` (`Bricolage Grotesque` and `DM Sans`).

### Rule 3.2: Material 3 Color Roles & Dynamic Theme Preference
- Map standard Material 3 roles (`primary`, `surface`, `onSurface`, `surfaceVariant`, `outline`, etc.) to theme tokens.
- Access the current theme preference via `LocalUseDarkTheme` composition local.
- For wallpaper-based gradients (`bgColor1`, `bgColor2`), use `WallpaperUtils` and `DeviceAppearanceManager` to determine legible text and button colors across dark and light wallpapers.

### Rule 3.3: Strict Icon & Asset Rules
- **Emoji Ban:** Ban all emojis from code comments, log messages, and production UI labels.
- Use accessible monochrome vector drawables conforming to Fairphone design assets.
- Icons must support automatic tinting via theme color tokens (e.g., `LocalContentColor.current` or `MaterialTheme.colorScheme.onSurface`).

---

## Examples

### ❌ Non-Compliant

```kotlin
// Raw hex color, hardcoded dp, emoji in label
@Composable
fun ModeTag(name: String) {
    Box(
        modifier = Modifier
            .background(Color(0xFFFFCC00))
            .padding(16.dp)
    ) {
        Text(text = "✨ $name", fontSize = 14.sp)
    }
}
```

### ✅ Compliant

```kotlin
@Composable
fun ModeTag(
    name: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.small,
        modifier = modifier.padding(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_focus),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}
```

---

## Verification & Audit Checklist

- [ ] Zero hexadecimal color literals in UI composable files (except dynamic profile gradients).
- [ ] No hardcoded `.sp` font sizes in layouts; all use `MaterialTheme.typography` / `LauncherTypography`.
- [ ] No emojis in code, logs, or UI text.
- [ ] Material 3 color roles and `SpringLauncherTheme` used consistently.
