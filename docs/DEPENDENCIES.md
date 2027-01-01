# Dependencies — Zygma

Every third-party plugin and runtime library pinned in `gradle/libs.versions.toml` is listed below. All third-party dependencies use permissive open-source licenses compatible with Zygma's **GNU General Public License v3.0**.

## Build & Compiler Plugins

| Name | Plugin / Artifact | Version | License | Purpose |
| :--- | :--- | :--- | :--- | :--- |
| Android Gradle Plugin | `com.android.application` / `com.android.library` | `8.9.1` | Apache-2.0 | Builds `:app` and `:core:designsystem` Android modules. |
| Kotlin Gradle Plugin | `org.jetbrains.kotlin.android` / `jvm` | `1.9.24` | Apache-2.0 | Compiles Kotlin sources across `:app`, `:core:model`, and `:core:designsystem`. |
| Kotlin Serialization Plugin | `org.jetbrains.kotlin.plugin.serialization` | `1.9.24` | Apache-2.0 | Generates compile-time JSON serializers for `schemaVersion = 1` models. |
| Compose Compiler Extension | `androidx.compose.compiler` | `1.5.14` | Apache-2.0 | Jetpack Compose compiler extension paired with Kotlin `1.9.24`. |

## Runtime Libraries

| Name | Artifact | Version | License | Purpose |
| :--- | :--- | :--- | :--- | :--- |
| AndroidX Core KTX | `androidx.core:core-ktx` | `1.13.1` | Apache-2.0 | Kotlin extensions for Android framework APIs. |
| Jetpack Compose BOM | `androidx.compose:compose-bom` | `2024.06.00` | Apache-2.0 | Material 3 (`1.2.1`), UI, Foundation, Graphics, and Animation. |
| Activity Compose | `androidx.activity:activity-compose` | `1.9.1` | Apache-2.0 | Compose Activity hosting and Photo Picker / SAF contracts. |
| Lifecycle Runtime & ViewModel Compose | `androidx.lifecycle:lifecycle-runtime-ktx`, `lifecycle-runtime-compose`, `lifecycle-viewmodel-compose` | `2.8.4` | Apache-2.0 | Lifecycle-aware `StateFlow` collection (`collectAsStateWithLifecycle`) and ViewModels. |
| Navigation Compose | `androidx.navigation:navigation-compose` | `2.7.7` | Apache-2.0 | Multi-screen navigation and symmetric bottom-bar tab state restoration. |
| DataStore Preferences | `androidx.datastore:datastore-preferences` | `1.1.1` | Apache-2.0 | Local theme and settings persistence. |
| AndroidX Graphics Shapes | `androidx.graphics:graphics-shapes` | `1.0.1` | Apache-2.0 | Morphing vector polygon shapes for overlays and masks. |
| AndroidX Media3 | `androidx.media3:media3-exoplayer`, `media3-transformer`, `media3-effect` | `1.4.1` | Apache-2.0 | Offline playback, OpenGL ES effects, and hardware MP4 export. |
| Kotlinx Coroutines | `org.jetbrains.kotlinx:kotlinx-coroutines-core`, `kotlinx-coroutines-android` | `1.8.1` | Apache-2.0 | Structured concurrency for export, AI inference, and `MediaCodecList` probing. |
| Kotlinx Serialization JSON | `org.jetbrains.kotlinx:kotlinx-serialization-json` | `1.6.3` | Apache-2.0 | Deterministic `schemaVersion = 1` project/template JSON serialization. |
| Apache Commons Compress | `org.apache.commons:commons-compress` | `1.26.2` | Apache-2.0 | Bounded `.tar.bz2` extraction for SHA-256-verified offline ML models. |

## Native Offline ML Dependencies (Bootstrapped via `scripts/fetch_native_deps.sh`)

| Name | Version | License | Purpose |
| :--- | :--- | :--- | :--- |
| `sherpa-onnx` | `v2.0.2` (`arm64-v8a`) | Apache-2.0 | On-device ASR (SenseVoice, Parakeet, Omnilingual) and Silero VAD. |
| ONNX Runtime C API | `v17` (`arm64-v8a`) | MIT | On-device `U-2-Netp` Auto Cutout, `Depth Anything V2 Small`, `GTCRN`, and vocal separation. |
