# FoldScape Studio

Foldable-optimized Android wallpaper rotator and per-screen alignment studio (`com.foldstudio.wallpaper`), designed for the **Samsung Galaxy Z Fold 8** and other foldable Android devices.

## Features

- **Foldable Live Wallpaper Engine & Background Rotation**
  - Uses `FoldWallpaperService` (`WallpaperService`) as the primary live wallpaper engine, reacting to cover vs. main unfolded screen transitions, alongside a `WorkManager` background rotation scheduler (`WallpaperScheduler` / `WallpaperRotationWorker`).
  - Configurable rotation cadences: `15m`, `30m`, `1h`, `3h`, `6h`, `12h`, and `Every Day`.
  - Supports both **Sequential** and **Shuffle** playback order.
- **Per-Picture & Per-Screen Alignment Studio**
  - Configure independent alignments and crops for **Cover Screen** (`COVER_SCREEN`) and **Main Unfolded** (`MAIN_UNFOLDED`) displays (`separateFoldAlignments`), or mirror one framing across both.
  - Supports **Fill** (`ScaleMode.FILL`) and **Center** (`ScaleMode.CENTER`) scaling modes.
  - Interactive multi-touch pan and zoom directly on the preview screens, plus fine-tuning sliders and **Center / Reset Pan & Zoom** controls.
- **Device-Aware Bezel Preview**
  - Dual side-by-side Cover and Main bezel previews supporting both **Auto-Detect Device** dimensions (`DisplayManager` + `WindowManager.maximumWindowMetrics`) and a **Galaxy Z Fold 8** preset (`1080×2520` Cover / `1968×2184` Main).
- **Multiple Collections**
  - Create, switch, rename, and delete multiple wallpaper collections (`WallpaperCollection`).
- **Flexible Media Import (Including Files App & pCloud Drive)**
  - Import photos and folders via the Android Photo Picker, **Files app** (`ACTION_GET_CONTENT` / `OpenMultipleDocuments`), and directory trees (`OpenDocumentTree`), with single-pass local buffering so cloud `DocumentsProvider` streams such as **pCloud Drive** decode reliably.
- **Samsung One UI-Styled Adaptive Icon**
  - Custom adaptive launcher icon (`ic_launcher_background`, `ic_launcher_foreground`, `ic_launcher_monochrome`) and multi-density WebP mipmaps styled in One UI's rounded-squircle aesthetic.

## Requirements

- Android `minSdk` 26, `targetSdk` 35, `compileSdk` 36
- JDK 17

## Build & Test

Run the unit tests and build the debug APK:

```sh
./gradlew testDebugUnitTest assembleDebug
```
