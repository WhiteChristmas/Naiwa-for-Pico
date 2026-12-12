# PicoSpatialExplorer

A native **PICO Spatial SDK** (`Android / Kotlin` + `SpatialUI`) voice-agent client for **PICO Space Pro**, paired with a PC-side **Gemini 4 Live** WebSocket bridge (`bridge/`) for hands-free voice interaction with your local development workspace.

## Features
- **Native SpatialUI Window (`1080×640` dp `DefaultWindowContainer`):** Built entirely with `com.pico.spatial.ui.design.*` and `PicoTheme` (no Material/Material3).
- **Bidirectional Voice Streaming:** Captures `16 kHz` mono PCM (`AudioRecord` + `AcousticEchoCanceler`) and plays `24 kHz` mono PCM (`AudioTrack`) with instant flush on barge-in.
- **PC Gemini 4 Live Bridge (`bridge/server.py`):** Connects via `google-genai` (`v1beta`, `gemini-4-live`) and exposes `NON_BLOCKING` workspace tools (`list_workspace_files`, `read_workspace_file`, `run_dev_command`, `run_codex_task`).
- **3D Avatar Panel (`AvatarPanel.kt`):** Uses `SpatialModelView` (`Resizability.FitInside`), automatically loading `app/src/main/assets/gemini_avatar.glb` when present locally and falling back to `assets/box.usdz`.

## Setup & Run

### 1. PC Bridge (`bridge/`)
For coding tasks, install [Codex CLI](https://developers.openai.com/codex/noninteractive/) on the bridge PC and run `codex login` under the same Windows account. Verify with `codex login status`. The bridge runs `codex exec --json --sandbox workspace-write` in the workspace, with a 180-second timeout. Gemini Live still handles voice.

1. Copy `bridge/.env.example` to `bridge/.env` and set your `GEMINI_API_KEY`:
   ```powershell
   cd bridge
   copy .env.example .env
   uv run python server.py --port 8765
   ```
2. Run bridge unit tests:
   ```powershell
   cd bridge
   uv run python -m unittest -v test_server.py
   ```

### 2. Android / PICO Spatial App (`app/`)
1. Set `JAVA_HOME` to JDK 21 and build/test:
   ```powershell
   .\gradlew.bat testDebugUnitTest assembleDebug
   ```
2. Install and launch on a connected PICO Space Pro:
   ```powershell
   pico-cli app install app\build\outputs\apk\debug\app-debug.apk --replace
   pico-cli app launch com.example.picospatialdemo.pa7f3c912
   ```

## 3D Model Attribution
The 3D character avatar display in this project uses a third-party model published on PlayBox (**not distributed in this Git repository**):

- **Model Name:** `Gemini & Chibi Gemini`
- **Author:** `Maobenyuanli`
- **Original Release Page:** https://www.aplaybox.com/details/model/j3wPUkMfSsD3 (PlayBox)
- **Usage Notes:** To respect the original author's copyright and distribution terms, `.gitignore` excludes `app/src/main/assets/gemini_avatar.glb`, and this repository only includes the loading logic and the placeholder model `box.usdz`. To use the 3D avatar, please download it from the release page above in compliance with the author's license terms, convert it to `.glb`, and place it at `app/src/main/assets/gemini_avatar.glb`.
