# Zygma — On-Device Smoke Test Checklist

Run this verification pass on a physical Android phone (API 26–36, ideally a 4 GB RAM device) using the APK built by GitHub Actions CI:

1. **Studio Home & Shared 3-Tab Navigation**
   - Switch between **Studio**, **Templates**, and **Settings** via the persistent bottom navigation bar and confirm tab state is preserved cleanly in both **Dark** and **Light** themes.
   - Create a project, import 2+ videos, return to Home, and verify the hero resume card, cached thumbnails, search/sort, rename, duplicate, and delete.
2. **1-Tap Offline Auto-Edit & Core Editing**
   - Open **Auto Edit** from the editor toolbar, test multiple vibes (`Fast Reel`, `Cinematic`, `Beat Drop`), apply, and verify 1-tap **Undo** restores the exact prior timeline.
   - Trim/split clips, test Face-Lock tracking or Auto Cutout frozen matte, apply a LUT + transition, and verify smooth live preview playback.
3. **Secondary Editor Sheets & Audio Studio**
   - Open **Volume / Audio Studio**, **Silence Cut**, **Voiceover**, **Beats**, and **Canvas** sheets; confirm crisp Obsidian-Crimson chips, readable contrast in Dark & Light modes, and live audio preview with EQ/denoise/auto-duck.
4. **Offline Captions & Templates**
   - Import `.srt`/`.lrc` or run an installed offline `sherpa-onnx` model in Airplane Mode; verify grapheme-safe Text Range Animators and viral lyric styles in preview and export.
   - Save a custom template, export/import a `.pmptemplate.zip`, and test **Apply style from template**.
5. **Hardware-Gated MP4 Export & 360dp / 1.3x Font Check**
   - Open **Export**, toggle `720p` / `1080p` / `4K`, `30fps` / `60fps`, and `H.264` / `HEVC`; confirm the **Hardware Encoder** row (`HW Encoded` / `SW Encoded` / `Exceeds HW Limit`), RAM headroom, and storage bar render without clipping at `1.0x` and `1.3x` system font scale.
   - Export an MP4 to Gallery in Airplane Mode and play it back to verify A/V sync, shaders, and captions.
