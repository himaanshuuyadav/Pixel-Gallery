<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/banner-dark.svg" />
    <source media="(prefers-color-scheme: light)" srcset="docs/banner-light.svg" />
    <img src="docs/banner-light.svg" alt="Pixel Gallery — Material 3 Expressive Android Gallery" width="100%" />
  </picture>
</p>

<p align="center">
  <a href="https://github.com/himaanshuuyadav/Pixel-Gallery/releases/latest">
    <img src="https://img.shields.io/badge/Download-Latest%20APK-1B6EF3?style=for-the-badge&logo=android&logoColor=white" alt="Download Latest APK" />
  </a>
  <img src="https://img.shields.io/badge/Android-12%2B%20(API%2031%2B)-006874?style=for-the-badge&logo=android&logoColor=white" alt="Android 12+" />
  <img src="https://img.shields.io/badge/Material%203-Expressive-47607A?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Material 3 Expressive" />
</p>

<p align="center">
  <a href="#screenshots">Screenshots</a> •
  <a href="#designed-with-material-3-expressive">Design</a> •
  <a href="#features">Features</a> •
  <a href="#building-from-source">Build</a> •
  <a href="#privacy">Privacy</a>
</p>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/divider-dark.svg" />
    <source media="(prefers-color-scheme: light)" srcset="docs/divider-light.svg" />
    <img src="docs/divider-light.svg" alt="" width="100%" />
  </picture>
</p>

## Screenshots

<p align="center">
  <img src="screenshots/photos_grid.jpg" width="260" hspace="6" vspace="6" alt="Photos & Timeline grid view" />
  <img src="screenshots/albums_smart.jpg" width="260" hspace="6" vspace="6" alt="Albums and Favourites" />
  <img src="screenshots/media_viewer.jpg" width="260" hspace="6" vspace="6" alt="Full-screen viewer and EXIF editor" />
  <img src="screenshots/search_ml.jpg" width="260" hspace="6" vspace="6" alt="On-device search and OCR" />
  <img src="screenshots/photo_editor.jpg" width="260" hspace="6" vspace="6" alt="Photo editor, cropper, and markup" />
  <img src="screenshots/secure_folder.jpg" width="260" hspace="6" vspace="6" alt="Privacy, App Lock, and Expressive Settings" />
</p>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/divider-dark.svg" />
    <source media="(prefers-color-scheme: light)" srcset="docs/divider-light.svg" />
    <img src="docs/divider-light.svg" alt="" width="100%" />
  </picture>
</p>

## Designed with Material 3 Expressive

Built with Jetpack Compose **Material 3 Expressive**, pairing fluid spring physics and adaptive shapes with wallpaper-matched **Dynamic Color**, a clean **Pixel Cobalt** fallback palette, and optional **AMOLED pure black** dark mode.

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/expressive-strip-dark.svg" />
    <source media="(prefers-color-scheme: light)" srcset="docs/expressive-strip-light.svg" />
    <img src="docs/expressive-strip-light.svg" alt="Material 3 Expressive Design Pillars" width="100%" />
  </picture>
</p>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/divider-dark.svg" />
    <source media="(prefers-color-scheme: light)" srcset="docs/divider-light.svg" />
    <img src="docs/divider-light.svg" alt="" width="100%" />
  </picture>
</p>

## Features

### Browsing & Organization
- **Adaptive Timeline Grid**: Day/Month presets, pinch-to-resize grid columns, sticky date headers, customizable corners, and smooth fast-scroll.
- **Albums & Favourites**: Automatic folder albums, hidden albums, custom gallery sources, pinned Favourites, and quick Copy/Move/Rename actions with one-tap **Undo**.
- **Recycle Bin**: Safe trash workflow with instant restore, empty bin controls, and Undo support when moving items to trash.

### Viewer, Player & Editor
- **Fluid Media Viewer**: Smooth pager, customizable double-tap zoom (`2x`, `3x`, `4x`, `Fit`), crisp decoding, and Motion Photo playback.
- **Built-in Photo Editor**: Crop, rotate, filters, color/lighting sliders, hold-to-compare original, and live markup brush/highlighter/eraser/text tools.
- **Video Player**: Powered by Media3 ExoPlayer with gesture seek and direct **Export Frame** to gallery.
- **Google Photos–Style Share Screen**: Shared-element viewer transition, multi-select item unchecking, **Hide location** (EXIF GPS strip), smart **Smaller size** toggle, clipboard **Copy**, and in-app app targets + system sheet.
- **Inline Metadata Editor & Wallpaper**: View camera/EXIF info, edit filenames/timestamps inline, or jump straight to the official system wallpaper picker.

### On-Device Smart Search
- **100% Local ML Indexing**: Background object labeling and OCR text recognition run purely on-device via ML Kit — no cloud uploads.
- **Smart Categories & Instant Search**: Browse auto-grouped categories (Documents, Receipts, Screenshots, People, Nature, Food, etc.) and search by objects, text inside photos, dates, or folders.

### Privacy, Vault & Updates
- **Secure Folder**: Encrypted offline vault protected by PIN or Biometrics, screenshot blocking inside the vault, auto-lock timeout, and Undo support when moving items in or out.
- **Custom Confirmations (`MANAGE_MEDIA`)**: Optional Media Management access skips repetitive Android system popups for trash, delete, replace, and metadata edits.
- **In-App GitHub Updater**: Check for new releases, read changelogs, and download signed APK updates directly inside Settings.

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/divider-dark.svg" />
    <source media="(prefers-color-scheme: light)" srcset="docs/divider-light.svg" />
    <img src="docs/divider-light.svg" alt="" width="100%" />
  </picture>
</p>

## Privacy

- **Zero analytics, ads, or tracking**
- **100% offline media & AI** — photos, OCR text, smart labels, and Secure Folder files stay strictly on your device
- **Minimal network access** — `INTERNET` is used only when checking GitHub Releases for app updates

---

<details>
<summary><strong>Tech Stack &amp; Requirements</strong></summary>

- **Minimum OS:** Android 12+ (`minSdk = 31`, `targetSdk = 36`)
- **Language & UI:** Kotlin `2.1`, Jetpack Compose (`2025.12.00`), Material 3 Expressive, Haze blur
- **Storage & Caching:** Room `2.6.1`, Paging 3, DataStore Preferences, Coil `2.7.0`
- **Media, Editing & ML:** Media3 ExoPlayer, Aire, ExifInterface, Zoomable, ML Kit Image Labeling & Text Recognition, WorkManager, AndroidX Biometric
- **Package ID:** `com.prantiux.pixelgallery`

</details>

<details>
<summary><strong>Permissions Overview</strong></summary>

| Permission | Scope | Purpose |
| --- | --- | --- |
| `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO` | Android 13+ | Browse photos and videos on your device |
| `READ_MEDIA_VISUAL_USER_SELECTED` | Android 14+ | Support selected-media access mode |
| `READ_EXTERNAL_STORAGE` | Android 12 | Browse local media on Android 12 / 12L |
| `ACCESS_MEDIA_LOCATION` | Android 12+ | Read EXIF GPS tags in Details and strip GPS on share |
| `MANAGE_MEDIA` *(optional)* | Android 12+ | Use in-app confirmations instead of repetitive system dialogs |
| `INTERNET`, `REQUEST_INSTALL_PACKAGES` *(optional)* | Android 12+ | Check GitHub Releases and install downloaded app updates |

</details>

<details>
<summary><strong>Building From Source</strong></summary>

### Prerequisites
- **Android Studio** Ladybug / Meerkat or newer
- **JDK 17+** & **Android SDK 36**

### Debug Build
```bash
git clone https://github.com/himaanshuuyadav/Pixel-Gallery.git
cd Pixel-Gallery
./gradlew testDebugUnitTest
./gradlew installDebug
```
*(Use `.\gradlew.bat` on Windows PowerShell.)*

### Signed Release Build
Configure `keystore.properties` (root or `app/`) or environment variables (`KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`):
```bash
cp keystore.properties.example keystore.properties
./gradlew assembleRelease
```
Output APK: `app/build/outputs/apk/release/app-release.apk`

</details>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/divider-dark.svg" />
    <source media="(prefers-color-scheme: light)" srcset="docs/divider-light.svg" />
    <img src="docs/divider-light.svg" alt="" width="100%" />
  </picture>
</p>

<p align="center">
  <img src="Pixel_gallery.png" width="56" alt="Pixel Gallery icon" /><br/>
  Built with Kotlin &amp; Material 3 Expressive by <a href="https://github.com/himaanshuuyadav">Prantiux (Himaanshu Yadav)</a>
</p>
