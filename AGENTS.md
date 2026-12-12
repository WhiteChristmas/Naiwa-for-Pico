# Naiwa for Pico — Project Guidance

## Overview
`Naiwa for Pico` is a native PICO Spatial SDK (Android / Kotlin) voice-agent client paired with a PC-side Gemini 4 Live WebSocket bridge (`bridge/`), enabling hands-free voice control from a PICO Space Pro headset to the local Windows development workspace.

- **Application ID / Package:** `com.example.picospatialdemo.pa7f3c912` *(temporary demo identity; change only intentionally, as changing `applicationId` alters app identity and local data continuity)*
- **PICO Spatial SDK BOM:** `com.pico.spatial:bom:6.3.4` (`compileSdk = 35`, `minSdk = 35`, `targetSdk = 35`, ABI `arm64-v8a`)
- **Container Shape:** `volumetric` transparent mascot (`DefaultWindowContainer`, `540x680x400` dp, `materialbackground=0`) + separate `planar` console (`NaiwaPanelWindow`, `760x620` dp)

## Architecture
- [Main.kt](app/src/main/java/com/example/picospatialdemo/pa7f3c912/Main.kt) — thin `mainApp(scope)` entry declaring `DefaultWindowContainer` (`MascotStageScreen`) and `WindowContainer("NaiwaPanelWindow")` (`VoicePanelScreen`).
- [SpatialApplication.kt](app/src/main/java/com/example/picospatialdemo/pa7f3c912/platform/SpatialApplication.kt) & [LaunchActivity.kt](app/src/main/java/com/example/picospatialdemo/pa7f3c912/platform/LaunchActivity.kt) — Spatial SDK entry points; `SpatialApplication` holds the shared `VoiceViewModel` across both windows.
- [VoiceAudioEngine.kt](app/src/main/java/com/example/picospatialdemo/pa7f3c912/platform/VoiceAudioEngine.kt) — captures 16 kHz mono PCM (`AudioRecord` + `AcousticEchoCanceler`) and plays 24 kHz mono PCM (`AudioTrack`) with instant flush on barge-in.
- [VoiceModels.kt](app/src/main/java/com/example/picospatialdemo/pa7f3c912/domain/model/VoiceModels.kt) — domain models (`ConnectionPhase`, `SpeakerRole`, `TranscriptMessage`, `ToolActivity`, `VoiceBridgeEvent`).
- [VoiceAgentRepository.kt](app/src/main/java/com/example/picospatialdemo/pa7f3c912/data/repository/VoiceAgentRepository.kt) & [BridgeVoiceRepository.kt](app/src/main/java/com/example/picospatialdemo/pa7f3c912/data/repository/BridgeVoiceRepository.kt) — OkHttp WebSocket bridge client.
- `ui/voice/` — [MascotStageScreen.kt](app/src/main/java/com/example/picospatialdemo/pa7f3c912/ui/voice/MascotStageScreen.kt), [VoicePanelScreen.kt](app/src/main/java/com/example/picospatialdemo/pa7f3c912/ui/voice/VoicePanelScreen.kt), [VoiceViewModel.kt](app/src/main/java/com/example/picospatialdemo/pa7f3c912/ui/voice/VoiceViewModel.kt), [VoiceUiState.kt](app/src/main/java/com/example/picospatialdemo/pa7f3c912/ui/voice/VoiceUiState.kt), and stateless SpatialUI components under `ui/voice/components/` (including [AvatarPanel.kt](app/src/main/java/com/example/picospatialdemo/pa7f3c912/ui/voice/components/AvatarPanel.kt), which renders floating head subtitles, 3D `SpatialModelView` preferring `assets/naiwa-refined.glb` with `assets/naiwa.glb` fallback and optional `assets/nailong-laugh.mp3`, and the 3-button foot dock).
- [bridge/server.py](bridge/server.py) — Python `google-genai` (`v1beta`, `gemini-4-live`, `NON_BLOCKING` tools) WebSocket bridge server exposing workspace file/command/Codex CLI tools.

## Mandatory UI Rule (SpatialUI Only)
- **All 2D UI must be built with SpatialUI** (`com.pico.spatial.ui.design.*`) wrapped in `PicoTheme { ... }`.
- **Use theme roles** (`PicoTheme.colorScheme.*`, `PicoTheme.typography.*`) instead of hardcoded colors or text sizes.
- **Material / Material3 is forbidden**: do not import or depend on `androidx.compose.material`, `androidx.compose.material3`, `MaterialTheme`, or `Scaffold`.

## Build, Test, and Run
1. **Start the PC Bridge (`bridge/`):**
   Copy [bridge/.env.example](bridge/.env.example) to `bridge/.env` and set `GEMINI_API_KEY`, then run:
   ```powershell
   cd bridge
   uv run python server.py --port 8765
   ```
   Run bridge unit tests: `cd bridge; uv run python -m unittest -v test_server.py`.

2. **Build & Test Android App:**
   ```powershell
   $env:JAVA_HOME = "C:\Users\xjcxh\.pico\primer-cli\jdk\jdk-21.0.13.1+2"
   .\gradlew.bat testDebugUnitTest assembleDebug
   ```
   Install and launch on device:
   ```powershell
   pico-cli app install app\build\outputs\apk\debug\app-debug.apk --replace
   pico-cli app launch com.example.picospatialdemo.pa7f3c912
   ```
