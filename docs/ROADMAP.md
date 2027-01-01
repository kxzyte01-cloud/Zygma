# Zygma Roadmap

## Shipped on `Project-Media-Pro---Application-Code`
- **Foundations, Core Editing & Templates (v1.0.0 Core):** Multi-module Gradle architecture (`:app`, `:core:model`, `:core:designsystem`), `schemaVersion = 1` atomic JSON persistence, Media3 `1.4.1` preview & hardware MP4 export, custom templates (`.pmptemplate.zip`), portable project backups (`.pmp.zip`), 27 transitions, 47 kinetic/3D lyric styles, C++17 JNI DSP/ink engines, and opt-in SHA-256-pinned offline AI models (`U-2-Netp`, `Depth Anything V2 Small`, `GTCRN`, Spleeter/UVR, `sherpa-onnx v2.0.2`).
- **Passes A–D (Pro Motion, Face-Lock, Roto & Hardening):** `BreakIterator` grapheme-cluster Text Range Animators, RTL/BiDi preview/export parity, `FaceTrackScanner` + parent-linked face-lock & face blur, `setSpeed` face-track timestamp rescaling, Layer Styles, Track Mattes, and `FrozenMatteStore` atomic `.zmat` roto caching.
- **Pass F (1-Tap Offline Auto-Edit):** 5 deterministic offline vibes (`Fast Reel`, `Cinematic`, `Talking Head`, `Beat Drop`, `Vintage Vlog`) with beat-first pacing, smart clip trimming, alternating transitions, color looks, Ken Burns motion, audio fades, and animated captions.
- **Pass E, Pass G & Pass S (Obsidian-Crimson Studio UI):** 2-token Obsidian-Crimson dark & light palette, Studio Home hero card, shared 3-tab `StudioBottomNavigationBar` (`Studio` / `Templates` / `Settings`), WCAG AA dual-theme contrast, `strings.xml` externalization, and unified flat Slate styling across all modal sheets and `DockedEditorPanel`s.
- **Pass H (Real `MediaCodecList` Hardware Encoder Gating):** Cached API 26–36 safe `AndroidHardwareEncoderProbe` + pure-JVM `HardwareEncoderCapabilityEvaluator` surfacing live H.264/HEVC hardware acceleration, `HW Encoded` / `SW Encoded` / `Exceeds HW Limit` tags, and prioritized export guardrails.

## Planned Next
- **Landing Page Upgrade (`docs/index.html`):** Full Obsidian-Crimson showcase covering Auto-Edit, hardware encoder gating, face-lock, roto cutout, and offline security guarantees.
- **v1.1 Multi-Select Timeline & Desktop Exploration:** Multi-clip bulk selection (split/delete together) in `:core:model`, plus evaluating Compose Multiplatform Desktop sharing `:core:model`.
