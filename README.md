# Naiwa for Pico

A native **PICO Spatial SDK** (`Android / Kotlin` + `SpatialUI`) voice-agent client for **PICO Space Pro**, paired with a PC-side **Gemini 4 Live** WebSocket bridge (`bridge/`) for hands-free voice interaction with your local development workspace.

## Features
- **Floating 3D Mascot + Separate Console Window:** `DefaultWindowContainer` runs as a transparent `Volumetric` mascot stage (`540×680×400` dp, `materialbackground=0`) with floating head speech subtitles and a 3-button foot dock (`开始听指令` / `打开面板` / `退出`), while `NaiwaPanelWindow` (`760×620` dp `Planar`) opens separately on demand. Built entirely with `com.pico.spatial.ui.design.*` and `PicoTheme` (no Material/Material3).
- **Bidirectional Voice Streaming:** Captures `16 kHz` mono PCM (`AudioRecord` + `AcousticEchoCanceler`) and plays `24 kHz` mono PCM (`AudioTrack`) with instant flush on barge-in.
- **PC Gemini 4 Live Bridge (`bridge/server.py`):** Connects via `google-genai` (`v1beta`, `gemini-4-live`) and exposes `NON_BLOCKING` workspace tools (`list_workspace_files`, `read_workspace_file`, `run_dev_command`, `run_codex_task`).
- **3D Avatar Panel (`AvatarPanel.kt`):** Uses `SpatialModelView` (`Resizability.FitInside`), showing 奶蛙 with a gentle idle animation and optional tap-to-laugh sound.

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

## 奶蛙 (Naiwa)
The bridge uses Gemini Live with Mandarin Chinese and the Leda preset. To change the voice, set `NAIWA_VOICE` in `bridge/.env`, restart the bridge and reconnect. No voice recording is needed.

The bundled `naiwa.glb` is a procedural fallback based on the supplied reference. For the full local experience, place the following optional files in `app/src/main/assets/` before building. Git ignores these files. They will be included in local APKs, so check the terms before distributing a build.

- [naiwa-refined.glb](https://github.com/gyz6666/naiwa-static-model/blob/ba57643fd21eb52de1d7fc0181717d5c833ad0ed/naiwa-refined.glb) by gyz6666 takes priority over the fallback. The [model terms](https://github.com/gyz6666/naiwa-static-model/blob/ba57643fd21eb52de1d7fc0181717d5c833ad0ed/LICENSE.md) restrict use to learning, practice and non-commercial purposes.
- [nailong-laugh.mp3](https://github.com/Lurek-st/codex-pet-naiwa-enhanced/blob/5dd3910c126a2adbffcf4aaa578fb1ff97efee54/assets/audio/nailong-laugh.mp3) from [Lurek-st's enhanced pet](https://github.com/Lurek-st/codex-pet-naiwa-enhanced#credits--致谢) enables a short laugh. Tap the avatar when disconnected or muted and idle. Tap again to stop. Third-party audio may have separate terms.

## Connecting on Windows
After configuring `bridge/.env`, double-click `start-naiwa.cmd` on a trusted private network and keep the window open. Check that the address in the headset settings matches the address printed in the console. Close the window to stop the bridge. The bridge exposes PC tools to clients that can reach its port. Do not expose it on public networks.

The headset retries lost PC connections after 1, 3 and 6 seconds. The bridge separately retries voice sessions, using a Gemini checkpoint when available. A voice outage leaves PC task updates active. A lost PC connection marks unfinished results as unknown. Requests are never automatically replayed.
