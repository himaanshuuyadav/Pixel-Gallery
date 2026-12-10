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
  <img src="https://img.shields.io/badge/Compose-Material%203%20Expressive-47607A?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Material 3 Expressive" />
  <img src="https://img.shields.io/badge/Kotlin-2.1-0842A0?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.1" />
</p>

<p align="center">
  <a href="#screenshots">Screenshots</a> •
  <a href="#material-3-expressive-design">Material 3 Expressive</a> •
  <a href="#features">Features</a> •
  <a href="#tech-stack">Tech Stack</a> •
  <a href="#building-from-source">Build</a> •
  <a href="#privacy">Privacy</a>
</p>

---

## Screenshots

> **Attach your screenshots:** Drag and drop images directly into this table using GitHub's web editor, or save them inside [`screenshots/`](screenshots/) using the filenames below and uncomment the `<img>` tags.

<table>
  <tr>
    <td align="center" width="33%">
      <strong>Photos &amp; Timeline</strong><br/>
      <!-- <img src="screenshots/photos_grid.png" width="240" alt="Photos grid view" /> -->
      <sub>Drop image here (<code>screenshots/photos_grid.png</code>)</sub>
    </td>
    <td align="center" width="33%">
      <strong>Albums &amp; Favourites</strong><br/>
      <!-- <img src="screenshots/albums_smart.png" width="240" alt="Albums and Favourites" /> -->
      <sub>Drop image here (<code>screenshots/albums_smart.png</code>)</sub>
    </td>
    <td align="center" width="33%">
      <strong>Viewer &amp; Inline EXIF</strong><br/>
      <!-- <img src="screenshots/media_viewer.png" width="240" alt="Full-screen viewer and EXIF editor" /> -->
      <sub>Drop image here (<code>screenshots/media_viewer.png</code>)</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <strong>On-Device Search &amp; OCR</strong><br/>
      <!-- <img src="screenshots/search_ml.png" width="240" alt="On-device search and OCR" /> -->
      <sub>Drop image here (<code>screenshots/search_ml.png</code>)</sub>
    </td>
    <td align="center" width="33%">
      <strong>Photo Editor &amp; Cropper</strong><br/>
      <!-- <img src="screenshots/photo_editor.png" width="240" alt="Photo editor and cropper" /> -->
      <sub>Drop image here (<code>screenshots/photo_editor.png</code>)</sub>
    </td>
    <td align="center" width="33%">
      <strong>Secure Folder &amp; Settings</strong><br/>
      <!-- <img src="screenshots/secure_folder.png" width="240" alt="Secure Folder and Material 3 Settings" /> -->
      <sub>Drop image here (<code>screenshots/secure_folder.png</code>)</sub>
    </td>
  </tr>
</table>

---

## Material 3 Expressive Design

Pixel Gallery isn't just styled after Material 3 — it uses Jetpack Compose **Material 3 Expressive (`1.5.0-alpha15`)** primitives and motion physics throughout the interface:

| Expressive Element | How It's Used in Pixel Gallery |
| --- | --- |
| **Morphing `MaterialShapes`** | Animated `Cookie6Sided`, `Cookie7Sided`, `Cookie9Sided`, `Clover8Leaf`, `SoftBurst`, and `Gem` shape morphs across onboarding, empty states, feedback pills, search indexing hero, and update sheets |
| **`HorizontalFloatingToolbar`** | Floating pill navigation bar that elevates smoothly above edge-to-edge media grids |
| **`HorizontalMultiBrowseCarousel`** | Expressive peek-carousel cards for favourite albums, album shelves, and search album results |
| **`LoadingIndicator` & `LinearWavyProgressIndicator`** | Organic morphing loading indicators and wavy progress tracks for in-app update downloads and background indexing |
| **`SplitButtonLayout` & Segmented Pills** | Single-row segmented split selectors across Grid Presets, Launch Tabs, Thumbnail Quality, Corner Styles, and Confirmation Actions |
| **Dynamic Color + Pixel Cobalt Fallback** | Wallpaper-driven Material You palettes on Android 12+, paired with a photo-true **Pixel Cobalt & Neutral Slate** fallback theme and optional **AMOLED pure black** dark mode |
| **Tonal Surface Hierarchy & Haze Blur** | Layered `surfaceContainer` tonal cards paired with translucent Haze overlays in the viewer and top bars |

---

## Features

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>Browsing &amp; Organization</h3>
      <ul>
        <li><strong>Timeline Grid</strong>: Configurable Day/Month presets, square/rounded/expressive corners, sticky date headers, and pixel-smooth drag scrollbar</li>
        <li><strong>Albums &amp; Favourites</strong>: Automatic MediaStore buckets, hidden albums, custom gallery source selection, pinned Favourites carousel, and copy/move/rename actions</li>
        <li><strong>Recycle Bin</strong>: Safe Trash flow with instant restore and permanent delete controls</li>
        <li><strong>Expressive Onboarding</strong>: Interactive setup with background library pre-warming and <code>MANAGE_MEDIA</code> support</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>Viewer, Player &amp; Editor</h3>
      <ul>
        <li><strong>Photo Viewer</strong>: Smooth pager, pinch-to-zoom, double-tap zoom, and crisp Coil decoding</li>
        <li><strong>Video Player (Media3 ExoPlayer)</strong>: Fluid playback with scrub controls and direct <strong>Export Video Frame</strong> to gallery</li>
        <li><strong>Built-in Photo Editor</strong>: Crop/rotate (<code>:libs:cropper</code>) and Aire-powered adjustments</li>
        <li><strong>Inline Metadata &amp; EXIF Editor</strong>: Inspect camera, resolution, path, and GPS tags — and edit filename/timestamps inline</li>
        <li><strong>Expressive Share &amp; Wallpaper</strong>: Preview shares with <strong>Copy</strong>, <strong>Resize</strong>, and <strong>Hide Location (strip EXIF GPS)</strong>, plus direct system wallpaper picker</li>
      </ul>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>On-Device Smart Search</h3>
      <ul>
        <li><strong>100% Local ML Kit Indexing</strong>: Background WorkManager image labeling &amp; OCR text recognition with zero cloud uploads</li>
        <li><strong>Smart Albums</strong>: Auto-curated visual categories (Documents, Receipts, Screenshots, Nature, People, Food, etc.)</li>
        <li><strong>Rich Filtering</strong>: Search by objects, recognized text inside photos, dates, albums, or media type</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>Privacy, Security &amp; Updates</h3>
      <ul>
        <li><strong>Secure Folder</strong>: PIN &amp; Biometric-locked private vault with configurable auto-lock timeout</li>
        <li><strong>In-App Confirmations</strong>: Optional <code>MANAGE_MEDIA</code> integration replaces repetitive system dialogs with custom Expressive sheets</li>
        <li><strong>GitHub Releases Updater</strong>: Check for updates, view Markdown changelogs, and download signed APKs directly in-app</li>
      </ul>
    </td>
  </tr>
</table>

---

## Tech Stack

- **Language & JVM**: Kotlin `2.1` (`jvmTarget = 17`)
- **UI & Design**: Jetpack Compose BOM `2025.12.00`, Material 3 Expressive (`1.5.0-alpha15`), `androidx.graphics:graphics-shapes`, Haze `1.7.2`
- **Architecture & Data**: MVVM, Room `2.6.1`, Paging 3 (`3.2.1`), DataStore Preferences `1.1.1`, Kotlinx Serialization `1.7.3`
- **Media & Imaging**: Coil `2.7.0` (`coil-compose`, `coil-video`), Media3 ExoPlayer `1.5.0`, Aire `0.18.1`, Zoomable `1.6.2`, ExifInterface `1.3.7`, local `:libs:cropper` & `:libs:gesture` modules
- **On-Device ML & Jobs**: ML Kit Image Labeling `17.0.8`, ML Kit Text Recognition `19.0.1`, WorkManager `2.10.0`
- **Security**: AndroidX Biometric `1.1.0`
- **SDK Targets**: `minSdk = 31` (Android 12) · `targetSdk = 36` · `compileSdk = 36`
- **Package ID**: `com.prantiux.pixelgallery`

---

<details>
<summary><strong>Permissions Breakdown (Android 12+ Scoped Storage)</strong></summary>

| Permission | Scope | Purpose |
| --- | --- | --- |
| `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO` | Android 13+ | Browse photos and videos in your library |
| `READ_MEDIA_VISUAL_USER_SELECTED` | Android 14+ | Support selected-media access mode |
| `READ_EXTERNAL_STORAGE` | Android 12 (`maxSdkVersion = 32`) | Browse local media on Android 12 / 12L |
| `ACCESS_MEDIA_LOCATION` | Android 12+ | Read EXIF GPS tags in Details and strip GPS when sharing with **Hide Location** |
| `MANAGE_MEDIA` *(optional)* | Android 12+ | Use Pixel Gallery's own Expressive confirmations for trash, delete, replace, and metadata edits |
| `INTERNET`, `REQUEST_INSTALL_PACKAGES` *(optional)* | All supported | Fetch GitHub Releases & changelogs and launch downloaded APK updates when requested |

</details>

<details>
<summary><strong>Project Structure</strong></summary>

```text
Pixel Gallery/
├── app/src/main/java/com/prantiux/pixelgallery/
│   ├── MainActivity.kt               # Entry point & system integration
│   ├── PixelGalleryApplication.kt    # App initialization & WorkManager config
│   ├── data/                         # MediaStore & Vault repositories, Room, DataStore, GitHub updater
│   ├── domain/                       # Domain models & use cases
│   ├── image/                        # Image decoding & processing utilities
│   ├── media/                        # EXIF & inline metadata editor
│   ├── ml/                           # On-device ML Kit labeling & OCR workers
│   ├── model/                        # MediaItem, Album, SmartAlbum data classes
│   ├── navigation/                   # Compose Navigation graph & Floating Toolbar shell
│   ├── search/                       # Search engine & filters
│   ├── share/                        # Share transforms (resize / strip EXIF)
│   ├── smartalbum/                   # Smart album generation logic
│   ├── viewmodel/                    # MediaViewModel & UI state management
│   └── ui/
│       ├── screens/                  # Photos, Albums, Favorites, Search, Recycle Bin, Secure Folder, Settings
│       ├── overlay/                  # Full-screen viewer & Media3 video player
│       ├── components/               # Expressive sheets, details editor, loading indicators, scrollbars
│       ├── theme/                    # Material 3 Expressive colors, typography & shapes
│       └── utils/                    # Permissions, ShareUtils, WallpaperUtils, formatters
├── libs/
│   ├── cropper/                      # Local image cropping module
│   └── gesture/                      # Local gesture handling module
├── docs/                             # README Material 3 Expressive SVG banners
└── screenshots/                      # App screenshots
```

</details>

---

## Building From Source

### Prerequisites
- **Android Studio** Ladybug / Meerkat or newer
- **JDK 17+**
- **Android SDK 36** (minimum target device: **Android 12 / API 31**)

### Build & Run (Debug)
```bash
git clone https://github.com/himaanshuuyadav/Pixel-Gallery.git
cd Pixel-Gallery
./gradlew testDebugUnitTest
./gradlew installDebug
```
*(On Windows PowerShell, use `.\gradlew.bat` instead of `./gradlew`.)*

### Signed Release Build
[app/build.gradle.kts](app/build.gradle.kts) reads release signing config from `keystore.properties` (root or `app/`) or environment variables (`KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`). Both `*.jks` and `keystore.properties` are gitignored.

```bash
cp keystore.properties.example keystore.properties
# Fill in storeFile, storePassword, keyAlias, keyPassword
./gradlew assembleRelease
```
Output APK: `app/build/outputs/apk/release/app-release.apk`

---

## Privacy

- **Zero analytics, ads, or telemetry**
- **100% offline processing** — media, OCR text, ML labels, and Secure Folder contents never leave your device
- **Minimal network usage** — `INTERNET` is used solely when you check GitHub Releases for app updates or changelogs

---

<p align="center">
  <img src="Pixel_gallery.png" width="56" alt="Pixel Gallery icon" /><br/>
  Built with Kotlin &amp; Jetpack Compose Material 3 Expressive by <a href="https://github.com/himaanshuuyadav">Prantiux (Himaanshu Yadav)</a>
</p>
