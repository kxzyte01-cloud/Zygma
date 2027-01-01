# Architecture Guide — Zygma

Zygma uses a modular, unidirectional-data-flow (UDF) architecture designed to keep domain logic pure JVM-testable, UI screens stateless, and preview/export deterministic on 4 GB RAM Android devices.

## Module Structure

- **`:app`** (`com.android.application`, `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`):
  - `AppContainer` — Manual dependency container initialized by `MediaProApplication` and wired into `AppNavHost` + shared `StudioBottomNavigationBar` (`Studio`, `Templates`, `Settings`).
  - `home/` — Obsidian-Crimson Studio Home with hero resume card, cached video thumbnails (`TimelineMediaCache`), metadata pills (`HomeMetadataFormatter`), search/sort, rename, duplicate, and delete.
  - `editor/` — Non-destructive multi-track studio (`EditorViewModel`, coordinators, `EditorScreen`, `EditorPreviewStage`, `EditorMultiTrackTimeline`, `EditorDialogHost`, `DockedEditorPanel`, `EditorAutoEditSheet`, `EditorAudioAndExportSheets`, `EditorClipEditSheets`, `EditorClipMaskSheet`, `EditorMorphShapeSheet`, `EditorBrushStrokeSheet`), Media3 `PreviewPlayer`, `AudioPreviewPlayer`, `LiveAudioEnhanceProcessor`, and `OfflineBeatDetector`.
  - `data/export/` — Media3 `1.4.1` `Transformer` export pipeline (`ExportPlan`, `Media3VideoExporter`, `ExportOverlayCompositor`, `HardwareEncoderCapabilities` / `AndroidHardwareEncoderProbe`, `ExportTelemetryMath`, shared `AudioDspChain`, `SoftClipAudioProcessor`, and OpenGL ES 3.0 `GlEffect`s).
  - `data/project/` & `data/media/` — Atomic file persistence (`AtomicFileStore`, `FileProjectRepository`), path-traversal-safe `ProjectMediaStorage`, `BackupArchiveIo`, `FrozenMatteStore`, `FaceTrackScanner`, and `ProjectMediaHealthChecker`.
  - `data/template/` & `template/` — Reusable custom templates (`ProjectTemplateSaver`, `TemplateProjectCreator`, `TemplatePackCodec`, `TemplatesScreen`, `TemplatePreviewBanner`, `UseTemplateScreen`).
  - `feature/captions/` — On-device `sherpa-onnx v2.0.2` Lyrics AI (`OnnxModelManager`, `SherpaNativeBridgeAdapter`, `LyricsIsolationAndAlignEngine`), `LyricsPacingEngine`, `CaptionCanvasRenderer`, `SrtCaptionCodec`, and `LrcCaptionCodec`.
  - `settings/` — Theme persistence (`DataStore`), `AppStorageInspector`, offline ML model manager UI, and bundled offline privacy policy.
  - `src/main/cpp/` — Native C++17 JNI engines (`libmediapro_whisper.so`) compiled with `-O3` and 16 KB ELF page alignment (`auto_cutout`, `depth_blur`, `ink_stroke`, `pitch_shift`, `source_sep`, `voice_denoise`).
- **`:core:model`** (Pure Kotlin/JVM — zero Android imports):
  - `schemaVersion = 1` backward-compatible `@Serializable` models (`Project`, `Track`, `Clip`, `Template`, `Slot`, `FaceTrack`, `AutoEditOptions`, `AudioEnhanceConfig`, `ClipVisualEffects`, `OverlayVisualStyle`, `TextRangeAnimatorConfig`, `SpeedRampPreset`).
  - Pure domain engines (`ProjectTimeline`, `TimelineSanitizer`, `UndoRedoManager`, `AutoEditEngine`, `BeatSyncEngine`, `ClipTransformEngine`, `TextRangeAnimator`, `MotionCurves`, `TemplateApplier`, `ProjectToTemplateConverter`, `StarterTemplates`).
- **`:core:designsystem`** (`com.android.library`, `compileSdk = 36`, `minSdk = 26`):
  - Obsidian-Crimson Material 3 color, spacing, shape, lane-color, and typography tokens (`Color.kt`, `LaneColors.kt`, `ProjectMediaProTheme`, `MediaProSpacing`, `MediaProShapes`, `MediaProTimecodeStyle`).
