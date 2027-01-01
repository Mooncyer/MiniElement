# MiniElement

MiniElement is a fully offline periodic table and chemistry companion built for Android smartwatches using [MiniUI 0.2.0-Beta](https://github.com/Mooncyer/MiniUI) native Kotlin views.

[中文 README](README.md)

## Features

- **100% Offline & Private**: Zero network or storage permissions, zero ads, tiny APK footprint, fast cold start.
- **Interactive Periodic Table (118 Elements)**:
  - Hardware-accelerated 2D canvas (18 × 7 IUPAC layout + La/Ac block) with `OverScroller` inertial fling, pinch/button zoom, double-tap fit, and category/radioactivity filters.
  - Grouped list browsing (All, Category, Period, Group, Block, Phase at STP).
  - Rich element details: static vector Bohr shell diagram, noble-gas & full electron configurations, oxidation states, physical/atomic constants, discovery year, bilingual summaries, and linked equations.
- **Chemical Equations (349 Verified)**: Covers core mainland China PEP Junior High (9A/9B) and Senior High (Books 1/2, Selective 1/2/3) textbook reactions (180 inorganic, 32 principles/electrochemistry, 137 organic), verified for atom, charge, and polymer repeat-unit balance. Includes two-tier filtering (All / Junior / Inorganic / Principles / Organic + textbook volume or topic group) and textbook tags.
- **Ion Inspection Tests (26 Ions)**: Reagents, observations, flame test colors, interference notes, and verified equations.
- **Organic Functional Groups (20 Groups)**: Added alkanes and acid anhydrides alongside formula, structure, molar mass, polarity, solubility, typical reactions, lab identification tests, safety notes, and linked equations.
- **Solubility Table**: Ion lookup mode plus a 2D pannable matrix with frozen row/column headers (room temperature ~20°C).
- **Molar Mass Calculator**: Recursive-descent formula parser supporting `()`, `[]`, hydrates (`·`/`.`), and Unicode subscripts (`₀`–`₉`) with mass-percentage breakdown.
- **Reference Sheet**: Metal reactivity series, flame tests, pH indicators, and fundamental constants.
- **Watch-First & Multi-Screen**: Designed for `200dp` minimum width (including round watch safe insets) and scales smoothly to 2–4 columns on phones, tablets, and head units.
- **OPPO Watch Crown Support**: Integrates MiniUI `CrownDispatcher` defaulting to `OPPO` mode (`REL_WHEEL` multi-axis handling bypassing incompatible WearVision RSB paths), with `Y / X / Zoom` axis toggle on the grid, plus optional `STANDARD` rotary mode and `dp/unit` sensitivity slider.
- **Dark & Light Themes + Bilingual UI**: OLED-first dark mode and complete light mode (plus Follow System); category and solubility badges verified for WCAG AA (≥ 4.5:1) contrast. Complete English & Simplified Chinese localization with in-app switcher.
- **Performance & Targets**: `minSdk 23` (Android 6.0), `targetSdk 30` (Android 11), compatible with `armeabi-v7a` and `arm64-v8a` (pure Kotlin/Framework APK, zero native `.so` bloat). Zero idle redraws and elapsed-time animations supporting both 60Hz and 120Hz displays.
- **0.0.2-Beta Motion Upgrade**: Upgraded to `MiniUI 0.2.0-Beta` (`standardEasing` for pop/fullscreen-dialog exit and `push`/`pop` child cleanup + Z-order hardening), added `FADE_PREV` so previous-element navigation slides in from the left, and switched solubility/filter/group transitions to `MiniTransitions.swapContent`.
- **0.0.3 PEP Curriculum & Cross-Links**: Expanded to **349** verified PEP equations and **20** organic functional groups with two-tier domain/textbook/topic filtering, enriched search (textbook, reaction type, observations, functional group names), and bidirectional Equation ⇄ Functional Group / Element cross-links.
- **0.0.4 Watch UI/UX Audit & Polish**: Audited on a real `OWW211` (`189dp × 248dp`, Android 11) watch against smartwatch guidelines — raised two-column breakpoints to `>= 260dp` (and side-by-side detail KV cards to `>= 320dp`), localized the Chinese app name to **「周期表」** (English remains `MiniElement`), simplified the narrow-watch home header and periodic table grid (`[<] Table [⋮]` with a single-tap menu and non-clipping `34dp` bottom bar), converted filter/group pickers to single-tap lists with checkmarks, added calculator quick-insert symbols and a header copy button, replaced solubility matrix `Toast` with an inline live status bar, added left-edge swipe-back (isolated from canvases/sliders/scrollers), added boundary-aware crown dispatch guards, enforced `values-night` + `forceDarkAllowed="false"` + `ContextThemeWrapper`, and verified WCAG AA contrast across all semantic badges.

## Build

Requires JDK 17+ and Android SDK Platform 36 (Build Tools 36.0.0). The verified `MiniUI 0.2.0-Beta` Maven artifacts are bundled in `third_party/miniui-0.2.0-Beta/`.

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

On pushes to `*-Beta` / `release/**` branches or manual `workflow_dispatch`, GitHub Actions signs the release APK with PKCS#12 secrets via `-PrequireReleaseSigning=true`, runs `apksigner verify`, and uploads the APK + `SHA256SUMS.txt` as a review artifact.

## License

Licensed under [GNU AGPL-3.0-only](LICENSE). Built with [MiniUI 0.2.0-Beta](https://github.com/Mooncyer/MiniUI) (`AGPL-3.0-only`).
