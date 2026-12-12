# PicoSpatialDemo

A native **PICO Spatial SDK** (`Android / Kotlin` + `SpatialUI`) voice-agent client for **PICO Space Pro**, paired with a PC-side **Gemini 4 Live** WebSocket bridge (`bridge/`) for hands-free voice interaction with your local development workspace.

## Features
- **Native SpatialUI Window (`1080×640` dp `DefaultWindowContainer`):** Built entirely with `com.pico.spatial.ui.design.*` and `PicoTheme` (no Material/Material3).
- **Bidirectional Voice Streaming:** Captures `16 kHz` mono PCM (`AudioRecord` + `AcousticEchoCanceler`) and plays `24 kHz` mono PCM (`AudioTrack`) with instant flush on barge-in.
- **PC Gemini 4 Live Bridge (`bridge/server.py`):** Connects via `google-genai` (`v1beta`, `gemini-4-live`) and exposes `NON_BLOCKING` workspace tools (`list_workspace_files`, `read_workspace_file`, `run_dev_command`, `run_antigravity_task`).
- **3D Avatar Panel (`AvatarPanel.kt`):** Uses `SpatialModelView` (`Resizability.FitInside`), automatically loading `app/src/main/assets/gemini_avatar.glb` when present locally and falling back to `assets/box.usdz`.

## Setup & Run

### 1. PC Bridge (`bridge/`)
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

## 模型来源声明 / 3D Model Attribution
本项目中的 3D 角色形象展示使用的是第三方创作者发布于模之屋的模型资源（**不包含在 Git 仓库分发中**）：

- **模型名称：** `Gemini 和 Q版Gemini`
- **作者：** `猫本原理`
- **原发布页：** https://www.aplaybox.com/details/model/j3wPUkMfSsD3 （模之屋 PlayBox）
- **使用说明：** 为尊重原作者版权与配布条款，`.gitignore` 已排除 `app/src/main/assets/gemini_avatar.glb`，本仓库仅保留加载逻辑与占位模型 `box.usdz`。如需使用该 3D 形象，请前往上述原发布页自行下载并遵守原作者的使用许可后，转换为 `.glb` 放入 `app/src/main/assets/gemini_avatar.glb`。
