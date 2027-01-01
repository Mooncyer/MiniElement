# MiniElement

[![CI](https://github.com/Mooncyer/MiniElement/actions/workflows/ci.yml/badge.svg)](https://github.com/Mooncyer/MiniElement/actions/workflows/ci.yml)
[![License: AGPL-3.0-only](https://img.shields.io/badge/License-AGPL--3.0--only-blue.svg)](LICENSE)
[![Latest release](https://img.shields.io/github/v/release/Mooncyer/MiniElement?display_name=tag)](https://github.com/Mooncyer/MiniElement/releases)

MiniElement is a fully offline chemistry reference built for Android smartwatches using the [MiniUI 0.2.3-Beta](https://github.com/Mooncyer/MiniUI) native Kotlin View full-stack framework, also scaling smoothly to phones, tablets, and head units.

[中文 README](README.md)

## Highlights

- **Interactive Periodic Table (118 Elements)**: Hardware-accelerated 2D canvas (18×7 + La/Ac) with inertia scrolling, pinch-zoom, double-tap fit, filtering, multi-mode grouped list, vector `BohrAtomView`, and linked equation lookups.
- **Verified Equations (349)**: Covers Chinese PEP junior & senior high textbooks (180 inorganic, 32 principle/electrochemistry, 137 organic) checked for atom and charge balance, with two-level filters and bidirectional element/functional-group links.
- **Organic Functional Groups (20) & Ion Tests (26)**: Properties, reagents, observations, interference notes, zoomable frozen-header 2D solubility matrix (crown, double-tap-slide, pinch zoom, and double-tap reset), recursive-descent molar mass calculator, and reference sheet.
- **Watch Full-Stack & Predictive Back to Home**: Adopts `MiniSwipeBackLayout` (protecting `PeriodicTableView` and `SolubilityMatrixView`), `MiniBackDispatcher`, `MiniHomeExit` (`removeTask = true`), `MiniDialogSwipe`, translucent window theme, and new XML adaptive launcher icons.
- **Crown Dispatch & Progressive Settings**: Drops removed `CrownMode.OPPO`, adopts `MiniUI 0.2.3-Beta` `CrownDispatcher` (`STANDARD` / `VERTICAL_WHEEL` / `ROTARY_ENCODER`) with boundary pass-through, fixes periodic table and solubility matrix crown zoom direction (clockwise = zoom in, counter-clockwise = zoom out, anchored at screen center) alongside double-tap-slide, pinch, and double-tap smooth reset, and restructures Settings into progressive subpages (`Appearance`, `Crown & controls`, `Language`, `Periodic Table`, `About & updates`, `Restore defaults`) with a zero-network `ACTION_VIEW` update check.
- **Lifecycle & Cleanup**: Shuts down `loaderExecutor` after loading completes, stops canvas animations in `onStop()`, and clears cached datasets in `onTrimMemory()`. Removed the bundled legacy reference APK and wooden-fish easter egg.

## Download & Install

Download `MiniElement-v0.1.0-Beta.apk` and `SHA256SUMS.txt` from [GitHub Releases](https://github.com/Mooncyer/MiniElement/releases/latest):

> **Release naming & split policy**: Do not ship unnecessary ABI splits; APK filenames follow `MiniPic-v0.2.0.apk` (universal, no split) or `MiniPic-v0.2.0-armeabi-v7a.apk` (when split is required) — i.e., “如无必要，不再提供 ABI 分包；APK 文件命名应形如 `MiniPic-v0.2.0.apk`（无分包）或 `MiniPic-v0.2.0-armeabi-v7a.apk`（如有分包）”. This repo publishes a single universal APK (`MiniElement-v0.1.0-Beta.apk`).

```bash
sha256sum -c SHA256SUMS.txt
adb install -r MiniElement-v0.1.0-Beta.apk
```

> **Breaking upgrade note**: Starting with `0.1.0-Beta`, `applicationId` changed from `com.mooncyer.minielement` to **`mini.element`** (keeping `namespace` and Kotlin packages unchanged). **Overwrite upgrades from `0.0.1-Beta`–`0.0.4` are not supported; uninstall the old app before installing this version.**

## Permissions & Privacy

- **Zero permissions**: Requests no `INTERNET`, storage, or sensitive permissions; fully offline with zero ads or telemetry.
- "Check for updates" launches the Releases URL in the system browser (with a copy-URL fallback dialog when no browser is available).

## Stack & Requirements

| Item | Value |
| --- | --- |
| Application ID | `mini.element` (`namespace` remains `com.mooncyer.minielement`) |
| Version | `0.1.0-Beta` (`versionCode=6`) |
| UI Framework | [MiniUI 0.2.3-Beta](https://github.com/Mooncyer/MiniUI) (vendored Maven + SHA-256 verified) |
| Min / Target / Compile SDK | API 23 / API 30 / API 36 |
| ABIs | Single universal APK (no native `.so` libraries) |
| Toolchain | Kotlin `2.5.0`, AGP `9.5.3`, Gradle `9.9.4`, JDK 17+, Python 3 (offline packer) |

## Build From Source

`third_party/miniui-0.2.3-Beta/` bundles `MiniUI 0.2.3-Beta` and Gradle verifies `.sha256` sidecars automatically during configuration (invoking `tools/pack_assets.py` offline to pack datasets and strings into `c.bin` and `s.bin`):

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

Use `gradlew.bat` on Windows PowerShell. CI enforces PKCS#12 signing (`-PrequireReleaseSigning=true`) on `*-Beta` / `release/**` pushes and manual runs.

## Repository Layout

| Path | Purpose |
| --- | --- |
| [`app/src/data/`](app/src/data/) | Human-readable JSON source datasets (118 elements, 349 equations, 26 ions, 20 organic groups, reference data), packed into `assets/c.bin` at build time |
| [`app/src/strings/`](app/src/strings/) | Human-readable English/Chinese string XML sources, packed into `assets/s.bin` and `S.kt` at build time |
| [`tools/pack_assets.py`](tools/pack_assets.py) | Zero-dependency offline asset packer (columnar binary + LZMA1 + string table) |
| [`app/src/main/kotlin/`](app/src/main/kotlin/) | Native Kotlin View pages, custom 2D canvases, and pure-Kotlin LZMA1 decoder |
| [`app/src/test/`](app/src/test/) | 12 JVM unit tests (incl. lossless JSON ↔ binary round-trip, molar mass parser, WCAG AA contrast, crown zoom math) |
| [`third_party/miniui-0.2.3-Beta/`](third_party/miniui-0.2.3-Beta/) | Pinned MiniUI 0.2.3-Beta Maven repository and checksums |

## License

Licensed under [GNU Affero General Public License v3.0](LICENSE) (`AGPL-3.0-only`). Built on [MiniUI 0.2.3-Beta](https://github.com/Mooncyer/MiniUI) (`AGPL-3.0-only`).
