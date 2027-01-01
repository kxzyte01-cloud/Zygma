# AI Governance Rules for Zygma

## 1. Branch lock
All active work happens on `Project-Media-Pro---Application-Code`. Never commit to or modify `main`. Do not push unless explicitly instructed. Every change lands on `Project-Media-Pro---Application-Code` (including patch ZIPs unpacked by `.github/workflows/apply-patch-zip.yml`) and is verified by CI.

## 2. Offline-first is the product, not a setting
Zygma is a **100% offline-first** Android video editor. All editing, Auto-Edit, playback, effects, face tracking, roto cutout, depth blur, captions, transcription, and hardware export run entirely on-device.

**The sole permitted runtime network paths** are optional, user-initiated **HTTPS** downloads of offline ML models (`sherpa-onnx` / ONNX Runtime) in Settings, implemented only in:
- `app/src/main/kotlin/com/projectmediapro/feature/captions/OnnxModelManager.kt`

There is **no analytics, no telemetry, no crash reporting, no ads, and no background networking** of any kind. Adding any other runtime network client is a build-breaking policy violation — CI runs `scripts/check_network_clients.py` (scanning Kotlin, Java, and first-party native C/C++ sources under `app/src/main/cpp/`) on every push.

## 3. Verification & Quality Gates
- Run `python3 scripts/prepush_check.py . --min-sdk 26 --allow-permissions` and `python3 scripts/check_network_clients.py --self-test` before packaging any patch ZIP.
- Preserve `schemaVersion = 1` backward compatibility on all `@Serializable` `:core:model` types.
- Keep `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`, Kotlin `1.9.24` (K1), Compose BOM `2024.06.00` (Material 3 `1.2.1`), and Media3 `1.4.1` compatibility across all edits.
- Never claim an unexecuted Gradle build, Android Lint, or device test passed.
