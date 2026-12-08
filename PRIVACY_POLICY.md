# Privacy Policy for FoldScape Studio

**Effective Date:** December 7, 2026  
**App Name:** FoldScape Studio (`com.evanlands.foldscape`)  
**Developer:** Evan Lands  
**Contact Email:** evan.lands@outlook.com  
**Source Repository:** https://github.com/InnerKobold/FoldWallpaperStudio

---

## 1. Overview

FoldScape Studio is a foldable-aware Android wallpaper rotation and alignment app. Your privacy is important to us. **FoldScape Studio does not collect, sell, rent, track, or transmit any personal data, usage analytics, advertising identifiers, or user content to the developer or to third parties.**

---

## 2. Information Accessed Locally on Your Device

All image processing and wallpaper configuration take place entirely on your device:

- **User-Selected Photos and Folders:**  
  When you choose images or connect a folder using Android's Photo Picker, Files app, or Storage Access Framework (including user-linked cloud storage providers such as pCloud Drive exposed through Android's document picker), FoldScape Studio accesses only the specific files or folders you explicitly select. Copies of selected images are normalized and stored locally in the app's private internal storage (`filesDir`) solely to render your chosen alignments and display your wallpapers.
- **Display Dimensions and Fold Posture:**  
  FoldScape Studio reads your device's screen dimensions and foldable posture locally using Android's WindowManager, DisplayManager, and Jetpack WindowManager APIs to size and switch between Cover Screen and Main Unfolded wallpaper crops. This hardware geometry stays strictly on your device.
- **App Preferences and Collections:**  
  Your collections, per-picture alignment settings (pan, zoom, scale mode, dim scrim), rotation cadence, shuffle/sequential state, and lock/fold-change preferences are stored locally in the app's private storage.

---

## 3. Permissions Used and Why

FoldScape Studio requests only permissions required for its core wallpaper functionality:

- **Wallpaper & Live Wallpaper (`SET_WALLPAPER`, `SET_WALLPAPER_HINTS`, `BIND_WALLPAPER`):**  
  Used to render and update your home screen and lock screen wallpapers via Android's `WallpaperManager` and the `FoldWallpaperService` live wallpaper engine.
- **Boot & Background Scheduling (`RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK`, `FOREGROUND_SERVICE`):**  
  Used by Android's `WorkManager` scheduler to keep your scheduled wallpaper rotation cadence active across device restarts.
- **Network State / Internet (`INTERNET`, `ACCESS_NETWORK_STATE`):**  
  Included in the manifest; no personal data, analytics, telemetry, or user images are transmitted by Google Play release builds. *(In open-source GitHub APK builds outside Google Play, optional update checks query GitHub Releases without sending personal information.)*

FoldScape Studio does **not** include any advertising SDKs, analytics trackers, crash-reporting services, or user accounts.

---

## 4. Third-Party Services & Cloud Storage Providers

If you choose to import wallpapers from a third-party cloud provider or file manager (such as pCloud Drive or Google Drive) through Android's system Files/document picker, your device communicates directly with that provider under your existing account and that provider's own privacy policy. FoldScape Studio receives read access only to the document URIs you select.

---

## 5. Data Storage, Security & Deletion

- All wallpaper images, collections, and configuration files remain inside your device's private app storage sandbox.
- Deleting a wallpaper item or collection inside FoldScape Studio removes the corresponding configuration and cleans up any imported local copy no longer used by another collection.
- Uninstalling FoldScape Studio permanently deletes its private local storage from your device (subject to Android's standard OS backup settings if device backup is enabled in your Android settings).

---

## 6. Children's Privacy

FoldScape Studio does not knowingly collect any personal information from anyone, including children under the age of 13. Because the app collects no personal data, it is safe for general audiences.

---

## 7. Changes to This Privacy Policy

If this Privacy Policy is updated in the future, the revised version and updated effective date will be posted at this location and in the app's source repository.

---

## 8. Contact Us

If you have any questions or concerns about this Privacy Policy, please contact:

- **Developer:** Evan Lands
- **Email:** evan.lands@outlook.com
- **Repository:** https://github.com/InnerKobold/FoldWallpaperStudio
