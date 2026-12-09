<p align="center">
  <img src="Pixel_gallery.png" width="120" alt="Pixel Gallery icon" />
</p>

<h1 align="center">Pixel Gallery</h1>

<p align="center">
  A private, offline-first Android gallery built with Jetpack Compose, Material 3 Expressive, and Kotlin.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-12%2B%20(API%2031%2B)-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 12+" />
  <img src="https://img.shields.io/badge/Target%20SDK-36-4285F4?style=for-the-badge&logo=android&logoColor=white" alt="Target SDK 36" />
  <img src="https://img.shields.io/badge/Kotlin-2.1-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203%20Expressive-1B6EF3?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
</p>

---

## Screenshots

> **Adding your screenshots:** Drag and drop your app screenshots directly into this section in GitHub's web editor, or save them inside the [`screenshots/`](screenshots/) folder using the filenames below and uncomment the `<img>` tags.

<table>
  <tr>
    <td align="center" width="33%">
      <strong>Photos &amp; Timeline</strong><br/>
      <!-- <img src="screenshots/photos_grid.png" width="240" alt="Photos grid view" /> -->
      <sub>Drop image here (<code>screenshots/photos_grid.png</code>)</sub>
    </td>
    <td align="center" width="33%">
      <strong>Albums &amp; Smart Albums</strong><br/>
      <!-- <img src="screenshots/albums_smart.png" width="240" alt="Albums and Smart Albums" /> -->
      <sub>Drop image here (<code>screenshots/albums_smart.png</code>)</sub>
    </td>
    <td align="center" width="33%">
      <strong>Full-Screen Viewer &amp; Details</strong><br/>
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
      <strong>Built-in Photo Editor</strong><br/>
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

## Highlights & Features

### Media Browsing & Organization
- **Expressive Timeline Grid**: Smoothly grouped date sections with configurable Day/Month column presets, badge/rounded/square tile styles, sticky date headers, and pixel-smooth drag-to-scroll scrollbar.
- **Albums & Favourites**: Automatic MediaStore bucket grouping, customizable gallery source album filtering, hidden albums support, pinned/favourited albums carousel, and album management actions (copy, move, rename, empty checks).
- **Recycle Bin**: Built-in Trash view with MediaStore trash/restore and permanent deletion workflows.
- **Smooth Onboarding**: Interactive Material 3 Expressive setup flow with background library pre-warming and permission guidance.

### Viewer, Player & Editor
- **Full-Screen Photo & Video Viewer**: Pinch-to-zoom (`zoomable`), smooth swipe pager, double-tap zoom, HDR/high-res Coil loading, and immersive overlay controls.
- **Built-in Video Player (Media3 ExoPlayer)**: Smooth playback with gesture/scrub controls and **export video frame** directly to your gallery.
- **Photo Editor & Cropper**: Built-in crop/rotate/transform (`:libs:cropper`) and non-destructive/copy image adjustments powered by Aire.
- **Inline Metadata & EXIF Editor**: Inspect resolution, size, storage path, camera/EXIF tags, and GPS coordinates in the Details sheet — plus edit filename, capture date/time, and metadata inline.
- **Wallpaper Shortcut**: Set images directly using Android's system wallpaper picker or quick Home/Lock screen sheet on supported devices.
- **Expressive Share Sheet**: Preview single or multi-item shares with quick actions including **Copy**, **Resize**, and **Hide Location (strip EXIF GPS)** before sharing.

### Smart Search & On-Device Intelligence
- **100% On-Device ML Indexing**: Background WorkManager indexing using ML Kit Image Labeling and Text Recognition (OCR) with zero cloud uploads.
- **Smart Albums & Suggestions**: Automatically generated smart categories (such as Documents, Receipts, Screenshots, Nature, Food, People, etc.) and rich search filtering across labels, recognized text, dates, albums, and media types.

### Privacy, Security & Customization
- **Secure Folder (Encrypted Vault)**: Hardware/PIN-protected vault with **App Lock** and **Biometric Unlock** (`androidx.biometric`), customizable auto-lock timeout, and isolated vault storage.
- **Dynamic Color & Custom Fallback Theme**: Follows Android 12+ Material You wallpaper colors, or uses a neutral-slate **Pixel Cobalt** theme when Dynamic Color is off — plus **AMOLED pure black** dark mode option.
- **In-App GitHub Updater**: Optional release check & changelog viewer against GitHub Releases (no background telemetry).

---

## Tech Stack

- **Language**: Kotlin 2.1 (`jvmTarget = 17`)
- **UI**: Jetpack Compose (BOM `2025.12.00`), Material 3 Expressive (`1.5.0-alpha15`), `graphics-shapes`, Haze blur (`1.7.2`)
- **Architecture**: MVVM with Room (`2.6.1`), Paging 3 (`3.2.1`), DataStore Preferences (`1.1.1`), Coroutines & Flow
- **Media & Image Processing**: Coil (`2.7.0`), Media3 ExoPlayer (`1.5.0`), Aire (`0.18.1`), Zoomable (`1.6.2`), ExifInterface (`1.3.7`), custom `:libs:cropper` & `:libs:gesture` modules
- **On-Device ML & Background**: ML Kit Image Labeling (`17.0.8`), ML Kit Text Recognition (`19.0.1`), WorkManager (`2.10.0`)
- **Security**: AndroidX Biometric (`1.1.0`)
- **Minimum SDK**: `31` (Android 12)
- **Target / Compile SDK**: `36` (Android 16)
- **Package Name**: `com.prantiux.pixelgallery`

---

## Permissions

Pixel Gallery uses Android scoped storage and requests only permissions required for local media features:

| Permission | API / Scope | Purpose |
| --- | --- | --- |
| `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO` | Android 13+ | Browse photos and videos in your library |
| `READ_MEDIA_VISUAL_USER_SELECTED` | Android 14+ | Support selected-media access mode |
| `READ_EXTERNAL_STORAGE` | Android 12 (`maxSdkVersion = 32`) | Browse local media on Android 12 / 12L |
| `ACCESS_MEDIA_LOCATION` | Android 12+ | Read EXIF GPS coordinates in Details (and strip them when sharing with Hide Location) |
| `MANAGE_MEDIA` *(optional)* | Android 12+ | Use Pixel Gallery's own custom confirmations for move to trash, delete, replace, and metadata edits instead of repeated system dialogs |
| `INTERNET`, `REQUEST_INSTALL_PACKAGES` *(optional)* | All supported | Check GitHub Releases for updates/changelogs and install downloaded APKs when requested |

---

## Project Structure

```text
Pixel Gallery/
├── app/
│   └── src/main/java/com/prantiux/pixelgallery/
│       ├── MainActivity.kt               # Entry point & system integration
│       ├── PixelGalleryApplication.kt    # App initialization & WorkManager config
│       ├── data/                         # MediaStore & Secure Vault repositories, Room, DataStore, updater
│       ├── domain/                       # Domain models & use cases
│       ├── image/                        # Image decoding & processing utilities
│       ├── media/                        # EXIF & inline metadata editor
│       ├── ml/                           # On-device ML Kit labeling & OCR workers
│       ├── model/                        # MediaItem, Album, SmartAlbum data classes
│       ├── navigation/                   # Compose Navigation graph
│       ├── search/                       # Search engine & filters
│       ├── share/                        # Custom share transforms (resize / strip EXIF)
│       ├── smartalbum/                   # Smart album generation logic
│       ├── viewmodel/                    # MediaViewModel & state management
│       └── ui/
│           ├── screens/                  # Photos, Albums, Favorites, Search, Recycle Bin, Secure Folder, Settings
│           ├── overlay/                  # Full-screen photo viewer & Media3 video player
│           ├── components/               # Bottom sheets, details/metadata sheet, update sheet, scrollbars
│           ├── theme/                    # Material 3 Expressive colors, typography & shapes
│           └── utils/                    # Permissions, ShareUtils, WallpaperUtils, formatters
├── libs/
│   ├── cropper/                          # Local image cropping module
│   └── gesture/                          # Local gesture handling module
└── screenshots/                          # App screenshots for documentation
```

---

## Building From Source

### Prerequisites

- **Android Studio**: Ladybug / Meerkat or newer
- **JDK**: 17+ (configured with `org.gradle.java.home` or `JAVA_HOME`)
- **Android SDK**: Platform & Build Tools for API 36 (minimum target device: Android 12 / API 31)

### Build & Run (Debug)

```bash
git clone https://github.com/himaanshuuyadav/Pixel-Gallery.git
cd Pixel-Gallery
./gradlew testDebugUnitTest
./gradlew installDebug
```

*(On Windows PowerShell, use `.\gradlew.bat` instead of `./gradlew`.)*

### Signed Release Build

`app/build.gradle.kts` reads signing credentials from `keystore.properties` (root or `app/`) or environment variables (`KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`). Both `*.jks` and `keystore.properties` are gitignored.

1. Copy `keystore.properties.example` to `keystore.properties` and fill in your keystore path, alias, and passwords.
2. Run:
   ```bash
   ./gradlew assembleRelease
   ```
3. The signed APK is generated at:
   `app/build/outputs/apk/release/app-release.apk`

---

## Privacy

- **No analytics, ads, or telemetry**
- **100% local media & AI processing** — photos, OCR text, labels, and Secure Folder items never leave your device
- **Minimal network access** — `INTERNET` permission is used strictly when checking GitHub Releases for app updates and changelogs

---

## Contributing & Feedback

Found a bug or have a feature suggestion? Open an issue in [Issues](https://github.com/himaanshuuyadav/Pixel-Gallery/issues).

---

<p align="center">
  Built with Kotlin &amp; Jetpack Compose by <a href="https://github.com/himaanshuuyadav">Prantiux (Himaanshu Yadav)</a>
</p>
