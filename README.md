# BytePeek

A lightweight Android storage analyzer built with Kotlin and Jetpack Compose. BytePeek visualizes internal storage usage with an interactive squarified treemap alongside a full per-app storage and cache breakdown.

## Features

- **Interactive Treemap (`Files` tab)**
  - Recursively scans internal storage on a background thread (`Dispatchers.IO`) with live progress updates and cancellation support.
  - Color-coded by file category: **Folders**, **Video**, **Images**, **Audio**, **APKs**, **Documents**, and **Other**.
  - Breadcrumb navigation to drill down into folders and jump back up at any level.
  - Groups tiny items (<1.5% of the current folder) into a tappable list so nothing is hidden or hard to tap.
  - File inspection bottom sheet with path, size, category, percentage of folder, and permanent delete with confirmation dialog.
- **Reconciled OS Storage Totals**
  - Uses `StorageStatsManager` to display actual device used / total storage at the root level.
  - Automatically calculates an **Apps / System / Protected** block to account for installed apps, OS partitions, and restricted directories (`/Android/data`, `/Android/obb`).
- **Apps & Cache Breakdown (`Apps & Cache` tab)**
  - Lists installed apps with individual sizes for **App**, **User Data**, and **Cache**.
  - Search/filter bar across all installed apps.
  - Tap any app to jump directly to its Android **App info** screen to clear cache or manage storage.

## Permissions Required

BytePeek requires two special Android permissions to function fully:

1. **All Files Access** (`MANAGE_EXTERNAL_STORAGE`) — Required to scan user-accessible folders in internal storage.
2. **Usage Data Access** (`PACKAGE_USAGE_STATS`) — Required to read per-app, data, and cache sizes via `StorageStatsManager`.
   - *Note for sideloaded APKs on Android 13+:* You may need to go to **Settings → Apps → BytePeek → (⋮) → Allow restricted settings** before Android lets you toggle Usage Data Access on.

## Limitations

Due to Android 11+ scoped storage restrictions, standard apps without root or Shizuku cannot read inside `/Android/data` or `/Android/obb`. BytePeek accounts for this space in the **Apps / System / Protected** treemap block on the root screen.

## Download & Install

Every push to `main` automatically builds and publishes a new APK via **GitHub Actions** (`.github/workflows/build-apk.yml`).

### From Releases (Recommended)
1. Go to the [**Releases**](../../releases) section on the right side of this repository.
2. Open the latest **`BytePeek v1.0.x`** release.
3. Download **`app-debug.apk`** directly on your Android device and install it.

### From Actions Artifacts (Alternative)
1. Open the **Actions** tab in this repository.
2. Select the latest successful **Build Android APK** run.
3. Scroll to **Artifacts**, download **`bytepeek-debug`**, extract the `.zip` archive, and install `app-debug.apk`.

## Tech Stack

- **Kotlin** & **Coroutines**
- **Jetpack Compose** & **Material 3**
- **Android `StorageStatsManager`** & `java.nio.file`
- **GitHub Actions** (Gradle `assembleDebug` CI build & automated GitHub Releases)
