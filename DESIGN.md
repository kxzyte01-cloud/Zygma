# DESIGN.md — Zygma

Visual design system specification for **Zygma** (Obsidian-Crimson Studio UI, Jetpack Compose Material 3 `1.2.1`).  
Canonical source of truth: `core/designsystem/src/main/kotlin/com/projectmediapro/core/designsystem/theme/`.

---

## 1. Visual Theme & Atmosphere
- **Aesthetic:** Precision Obsidian-Crimson dark studio (`#0A0C10` Obsidian canvas, `#121721` primary Slate surface, `#18202E` secondary Slate cards, `#1E2736` elevated controls) paired with **Zygma Crimson** (`#C81E1E` dark / `#B91C1C` light) as the single studio accent and **Calm Emerald** (`#34D399` dark / `#047857` light) reserved strictly for on-device `LOCAL` safety badges and healthy memory/encoder headroom.
- **2-Token Chrome Discipline:** Flat Slate surfaces with `tonalElevation = 0.dp` and crisp `1.dp` `outlineVariant` borders replace muddy Material 3 elevation tints. Chrome recedes behind the video preview; crimson marks active selection, playhead/cut blade, and primary CTAs.
- **Dual-Theme WCAG AA Parity:** Both Dark Studio (default) and Light Studio themes maintain WCAG AA text/icon contrast across chips, buttons, warning banners, and telemetry rows, with 48 dp minimum touch targets and 360 dp / 1.3x font-scale safety (`weight(1f, fill = false)`, `softWrap = false`, `TextOverflow.Ellipsis`).

## 2. Color Palette & Roles (`Color.kt`)

| Material 3 Role | Dark Token | Dark Hex | Light Token | Light Hex | Usage |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `primary` | `DarkPrimary` | `#C81E1E` | `LightPrimary` | `#B91C1C` | Active selection, primary CTAs, playhead/cut blade |
| `onPrimary` | `DarkOnPrimary` | `#FFFFFF` | `LightOnPrimary` | `#FFFFFF` | Text/icons on primary buttons |
| `primaryContainer` | `DarkPrimaryContainer` | `#5C1E26` | `LightPrimaryContainer` | `#FEE2E2` | Selected `FilterChip`s, segmented buttons, active pills |
| `onPrimaryContainer` | `DarkOnPrimaryContainer` | `#FECACA` | `LightOnPrimaryContainer` | `#7F1D1D` | Labels inside primary containers |
| `secondary` | `DarkSecondary` | `#94A3B8` | `LightSecondary` | `#334155` | Neutral studio metadata & secondary icons |
| `secondaryContainer` | `DarkSecondaryContainer` | `#1E2736` | `LightSecondaryContainer` | `#E2E8F0` | Neutral pill containers & secondary badges |
| `tertiary` | `DarkTertiary` | `#34D399` | `LightTertiary` | `#047857` | On-device `LOCAL` safety, installed AI models, healthy headroom |
| `tertiaryContainer` | `DarkTertiaryContainer` | `#0D2B22` | `LightTertiaryContainer` | `#D1FAE5` | `LOCAL` badge & safe-headroom containers |
| `onTertiaryContainer` | `DarkOnTertiaryContainer` | `#6EE7B7` | `LightOnTertiaryContainer` | `#064E3B` | Labels inside `LOCAL` / safe badges |
| `background` | `DarkBackground` | `#0A0C10` | `LightBackground` | `#F8FAFC` | Preview backdrop, root canvas |
| `surface` | `DarkSurface` | `#121721` | `LightSurface` | `#FFFFFF` | Top bars, bottom navigation bar, modal & docked sheets |
| `surfaceVariant` | `DarkSurfaceVariant` | `#18202E` | `LightSurfaceVariant` | `#E2E8F0` | Cards, telemetry blocks, unfocused controls |
| `outline` | `DarkOutline` | `#475569` | `LightOutline` | `#64748B` | Outlined buttons & prominent borders |
| `outlineVariant` | `DarkOutlineVariant` | `#273244` | `LightOutlineVariant` | `#CBD5E1` | `1.dp` card borders & horizontal dividers |
| `error` | `DarkAccentRed` | `#F87171` | `LightAccentRed` | `#DC2626` | Destructive actions & storage-full errors |

### Semantic Studio Accents
- `ZygmaCrimsonBright` (`#EF4444`): High-visibility playhead needle and active recording indicator.
- `ZygmaWarningAmber` (`#FBBF24`) / `ZygmaWarningAmberContainer` (`#3B280D`): Dark-theme export guardrails (software encoder fallback, 4 GB RAM warning); paired with Light-theme `#B45309` / `#FEF3C7` / `#78350F` for `>= 4.5:1` contrast.

## 3. Navigation & Sheet Architecture
- **Shared Top-Level Chrome (`StudioBottomNavigationBar`):** Persistent 3-tab M3 `NavigationBar` (`Studio`, `Templates`, `Settings`) with symmetric `graph.findStartDestination().id` state-saving tab switching across `HomeScreen`, `TemplatesScreen`, and `SettingsScreen`.
- **Modal Sheets (`EditorDialogHost`):** `RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)`, `tonalElevation = 0.dp`, height-capped per sheet (`0.86f` Export, `0.78f` Volume/Voiceover/Auto-Edit, `0.48f` compact controls).
- **Docked Panels (`DockedEditorPanel`):** `RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)`, `tonalElevation = 0.dp`, top `1.dp` `outlineVariant` hairline divider, swipe-down-to-close header, keeping the live video preview interactive above the panel.
- **Shared Chip Styling (`studioSheetChipColors()`):** Unified `primaryContainer` / `onPrimaryContainer` selection colors across `AutoEditSheet`, `BeatsSheet`, `VolumeSheet`, `SilenceCutSheet`, `VoiceoverSheet`, and `CanvasSheet`.

## 4. Typography & Timecode Discipline
- Monospace tabular figures (`MediaProTimecodeStyle`) for all timeline rulers, playhead readouts, duration pills, and export size/time estimates so live playback never causes horizontal jitter.
- Single-line truncation (`maxLines = 1`, `TextOverflow.Ellipsis`) with `Modifier.weight(1f, fill = false)` on label-value telemetry rows to prevent overlap on 360 dp phones at 1.3x system font scale.
