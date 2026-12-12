# PicoSpatialDemo — Project Guidance

## Overview
`PicoSpatialDemo` is a starter PICO Spatial SDK (Android / Kotlin) application created with `pico-cli project create --sdk-type spatial --template planar`.

- **Application ID / Package:** `com.example.picospatialdemo.pa7f3c912` *(temporary demo identity; change only intentionally, as changing `applicationId` alters app identity and local data continuity)*
- **PICO Spatial SDK BOM:** `com.pico.spatial:bom:6.3.4` (`compileSdk = 35`, `minSdk = 35`, `targetSdk = 35`, ABI `arm64-v8a`)
- **Template Shape:** `planar` (`DefaultWindowContainer` with `1080x640` dp default size)

## Why This Structure
- `planar` was selected for a minimal, fast-to-verify Spatial quickstart in an empty workspace.
- `DefaultWindowContainer` in [Main.kt](app/src/main/java/com/example/picospatialdemo/pa7f3c912/Main.kt) hosts a 2D/SpatialUI window that can later be extended with 3D `SpatialView` content or migrated to `volumetric` / `stage` when full 3D or room-scale ECS scenes are needed.

## Key Files
- [SpatialApplication.kt](app/src/main/java/com/example/picospatialdemo/pa7f3c912/platform/SpatialApplication.kt) — `Application` subclass calling `launch(::mainApp)`.
- [LaunchActivity.kt](app/src/main/java/com/example/picospatialdemo/pa7f3c912/platform/LaunchActivity.kt) — `SpatialLaunchActivity` entry point.
- [Main.kt](app/src/main/java/com/example/picospatialdemo/pa7f3c912/Main.kt) — `mainApp(scope: SpatialAppScope)` wrapping `HomePage()` in `DefaultWindowContainer` and `PicoTheme`.
- [HomePage.kt](app/src/main/java/com/example/picospatialdemo/pa7f3c912/content/HomePage.kt) — root `@Composable` content slot.
- [AndroidManifest.xml](app/src/main/AndroidManifest.xml) — declares `SpatialApplication`, `LaunchActivity`, planar window-container metadata (`pico.spatial.windowcontainer.*`), and launcher icon arrays.
- [libs.versions.toml](gradle/libs.versions.toml) & [app/build.gradle.kts](app/build.gradle.kts) — dependencies (`spatial-core`, `spatial-ui-platform`, `spatial-ui-foundation`, `spatial-ui-design`, `spatial-ui-sense`, `spatial-ui-tracking`).

## Spatial SDK Capabilities Configured
- `DefaultWindowContainer` (`pico.spatial.windowcontainer.style = 1`, `Dynamic` world scale, `Material.Regular` background)
- `PicoTheme` (`com.pico.spatial.ui.design.PicoTheme`)
- Spatial core ECS, foundation, sense, and tracking dependencies ready in Gradle

## Mandatory UI Rule (SpatialUI Only)
- **All 2D UI must be built with SpatialUI** (`com.pico.spatial.ui.design.*`) wrapped in `PicoTheme { ... }`.
- **Use theme roles** (`PicoTheme.colorScheme.*`, `PicoTheme.typography.*`) instead of hardcoded colors or text sizes.
- **Material / Material3 is forbidden**: do not import or depend on `androidx.compose.material`, `androidx.compose.material3`, `MaterialTheme`, or `Scaffold`.

## Build, Install, and Run
Ensure `JAVA_HOME` points to JDK 21 (e.g., `C:\Users\xjcxh\.pico\primer-cli\jdk\jdk-21.0.13.1+2`):

```powershell
$env:JAVA_HOME = "C:\Users\xjcxh\.pico\primer-cli\jdk\jdk-21.0.13.1+2"
.\gradlew.bat assembleDebug
```

Debug APK output: `app\build\outputs\apk\debug\app-debug.apk`.
To install and run on a device or PICO emulator, use `pico-cli device list --format json` / `pico-cli emulator status --format json` and `pico-cli app install` / `pico-cli app launch` (or delegate to `pico-emulator-usage`).

## Next Evolution Paths
1. Populate `HomePage.kt` with SpatialUI components (`PicoTheme` + `com.pico.spatial.ui.design.*`).
2. Add lightweight 3D content inside the window via `SpatialView` / `SpatialModelView` (using `app/src/main/assets/box.usdz` or new assets).
3. Migrate to a `volumetric` container or `FullStage` when room-scale space, physics, or full ECS scenes are needed.
