# Security Policy

Zygma is an offline-first Android video editor designed to keep all user media, voiceovers, projects, and machine-learning inference strictly on-device.

---

## Supported Versions

Security fixes are released on the active `1.0.x` codebase (`arm64-v8a`).

| Version / Branch | Android Support | Native ML Runtime | Security Support |
| :--- | :--- | :--- | :--- |
| **`1.0.x`** (`Project-Media-Pro---Application-Code`) | Android 8.0 – 16 (`API 26 – 36`) | `sherpa-onnx v2.0.2` + ONNX Runtime C API v17 | **Supported** |
| Pre-rebuild legacy `main` builds | Legacy | Deprecated | Not supported |

---

## Reporting a Vulnerability

**Please do not report security vulnerabilities in public GitHub issues.**

1. Open a private report via **[GitHub Security Advisories](https://github.com/kxzyte01-cloud/Zygma/security/advisories/new)**.
2. Include the affected branch or commit SHA, Android version/device, reproduction steps, and a minimal proof-of-concept file or crash trace.
3. Zygma is maintained independently on a best-effort basis. Please allow reasonable time for triage and a verified patch before public disclosure.

<details>
<summary>Recommended Report Template</summary>

```text
Summary:          [Brief description of the issue]
Branch / Commit:  Project-Media-Pro---Application-Code @ <commit-or-version>
Device / OS:      [Device model, Android version / API level]
Component:        [Model Downloader / .pmp.zip Import / .pmptemplate.zip / JNI Bridge / Renderer]
Impact:           [Path traversal, native crash, unexpected network traffic, etc.]

Reproduction Steps:
1. ...
2. ...

Proof of Concept / Stack Trace:
[Attach minimal PoC or paste logcat output]
```

</details>

---

## Security Architecture & Enforced Controls

The following controls are enforced in code and verified by automated CI gates on every commit:

| Area | Enforced Control |
| :--- | :--- |
| **Network Isolation** | `android:usesCleartextTraffic="false"` app-wide; `ACCESS_NETWORK_STATE` removed from merged manifest (`tools:node="remove"`). Automated CI scans (`scripts/check_network_clients.py`) verify no analytics, telemetry, or unauthorized Kotlin/Java/C++ HTTP clients exist outside `OnnxModelManager.kt`. |
| **Model Download Integrity** | Opt-in `sherpa-onnx` and ONNX model downloads enforce HTTPS-only (rejecting plain HTTP and HTTPS-to-HTTP redirects up to `MAX_REDIRECTS = 5`), enforce header and streaming byte caps, verify pinned 64-hex **SHA-256** checksums **before** extraction (`extractVerifiedTarBz2Stream` with 2,000-entry and 3× size caps + symlink skip), and promote atomically under `SherpaNativeLock`. |
| **Local Storage & Backups** | All clips, projects, fonts, voiceovers, frozen roto mattes (`.zmat`), and models are stored in app-private storage. `AtomicFileStore` and `FrozenMatteStore` use atomic writes with `fsync` and reject backslash/path-traversal characters. `android:allowBackup="false"` and `@xml/data_extraction_rules` disable cloud backups and Android 12+ device-to-device transfers. |
| **Least-Privilege Permissions & IPC** | `MainActivity` exposes only `MAIN`/`LAUNCHER` (no unguarded deep links or external file-open intents); `ExportForegroundService` is `android:exported="false"`. `RECORD_AUDIO` is requested at runtime only when recording a voiceover. Hardware encoder capability probing (`AndroidHardwareEncoderProbe`) uses local `MediaCodecList` only. |
| **Untrusted Archive & Caption Validation** | `.pmp.zip` backups (`BackupArchiveIo`) and `.pmptemplate.zip` packs (`TemplatePackCodec`) enforce canonical path validation (Zip-Slip protection), `<= 255`-char safe names, decompressed byte/entry caps (`128` entries / `2 MiB` JSON / `250 MiB` total), strict media extension allowlists, and strip external `customFontPath`, `customMotionPackPath`, `imageUri`, and `logoUri` fields. |
| **Native JNI & Release Hardening** | All 6 JNI bridges (`app/src/main/cpp/*.cpp`) validate null/zero/negative lengths, use `int64_t` overflow-safe bounds checks, enforce fixed upper buffer caps, guard ONNX session lifetimes with `std::shared_ptr` + mutexes, release JNI arrays on all paths, and catch C++ exceptions at the JNI boundary. Release builds enable R8 minification, resource shrinking, and CI-verified 16 KB (`0x4000`) ELF page alignment. |

---

## Scope

| In Scope | Out of Scope |
| :--- | :--- |
| Zip-Slip path traversal, symlink escapes, or resource exhaustion in `.pmp.zip`, `.pmptemplate.zip`, model archive, or `.lrc` / `.srt` parsing. | Attacks requiring physical access to an unlocked device, root/ADB privileges, or a compromised OS. |
| HTTPS downgrade, redirect abuse, or SHA-256 verification bypasses in `OnnxModelManager.kt`. | Upstream defects in AndroidX Media3, `sherpa-onnx`, or ONNX Runtime unrelated to our configuration (reports to trigger version bumps are still welcome). |
| Unexpected outbound network activity, leaks outside app-private storage, or backup-exclusion regressions. | Stub debug builds compiled without running `scripts/fetch_native_deps.sh`. |
| Memory-safety flaws or native crashes triggered by malformed media or audio in JNI bridges or custom renderers. | Social engineering, phishing, or unofficial third-party APK redistributions. |

---

**Related Documents:** [`PRIVACY_POLICY.md`](PRIVACY_POLICY.md) · [`README.md`](README.md) · [`LICENSE`](LICENSE)
