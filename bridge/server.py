"""Gemini 4 Live WebSocket bridge for the PICO Space Pro native voice client."""

from __future__ import annotations

import argparse
import asyncio
import contextlib
import json
import os
import subprocess
from pathlib import Path
from typing import Any

from dotenv import load_dotenv
from google import genai
from google.genai import types
import websockets
from websockets.asyncio.server import ServerConnection

BRIDGE_DIR = Path(__file__).resolve().parent
DEFAULT_WORKSPACE = Path(os.environ.get("PICO_WORKSPACE_ROOT", BRIDGE_DIR.parent)).resolve()
LIVE_MODEL = "gemini-4-live"
PORTABLE_JDK = Path.home() / ".pico" / "primer-cli" / "jdk" / "jdk-21.0.13.1+2"

SYSTEM_INSTRUCTION = """You are a helpful voice-controlled PC engineering assistant connected to a PICO Space Pro VR headset.
Respond concisely in the user's language (usually Chinese or English) because your replies are spoken aloud.
You can inspect workspace files, run safe dev commands (git, pico-cli, gradlew), or delegate coding prompts to Antigravity CLI.
Always report what you actually observed from tool results; never fabricate command output."""


def resolve_workspace_path(workspace: Path, relative_path: str) -> Path:
    """Resolve a path relative to workspace and reject directory traversal outside it."""
    candidate = (workspace / (relative_path or ".")).resolve()
    if candidate != workspace and workspace not in candidate.parents:
        raise ValueError(f"Path escapes workspace root: {relative_path}")
    return candidate


def run_subprocess_sync(cmd: list[str] | str, cwd: Path, timeout_sec: int, shell: bool = False) -> dict[str, Any]:
    """Run a command synchronously in a worker thread with portable JDK on env."""
    env = os.environ.copy()
    if PORTABLE_JDK.exists():
        env["JAVA_HOME"] = str(PORTABLE_JDK)
    try:
        proc = subprocess.run(
            cmd,
            cwd=str(cwd),
            env=env,
            shell=shell,
            capture_output=True,
            text=True,
            encoding="utf-8",
            errors="replace",
            timeout=timeout_sec,
        )
        stdout = (proc.stdout or "").strip()
        stderr = (proc.stderr or "").strip()
        return {
            "exit_code": proc.returncode,
            "stdout": stdout[-3500:] if len(stdout) > 3500 else stdout,
            "stderr": stderr[-1500:] if len(stderr) > 1500 else stderr,
        }
    except subprocess.TimeoutExpired:
        return {"exit_code": -1, "stdout": "", "stderr": f"Timed out after {timeout_sec}s"}
    except Exception as exc:  # noqa: BLE001
        return {"exit_code": -1, "stdout": "", "stderr": str(exc)}


async def execute_tool(name: str, args: dict[str, Any], workspace: Path) -> dict[str, Any]:
    """Execute a declared workspace/PC tool and return a JSON-serializable result dict."""
    try:
        if name == "list_workspace_files":
            rel = str(args.get("relative_dir") or ".")
            target = resolve_workspace_path(workspace, rel)
            if not target.is_dir():
                return {"error": f"Not a directory: {rel}"}
            entries = sorted(
                f"{item.name}/" if item.is_dir() else item.name
                for item in target.iterdir()
                if item.name not in {".git", ".gradle", "build", ".venv", "__pycache__"}
            )
            return {"directory": rel, "entries": entries[:80]}

        if name == "read_workspace_file":
            rel = str(args.get("relative_path") or "")
            max_lines = min(int(args.get("max_lines") or 120), 300)
            target = resolve_workspace_path(workspace, rel)
            if not target.is_file():
                return {"error": f"File not found: {rel}"}
            lines = target.read_text(encoding="utf-8", errors="replace").splitlines()
            truncated = len(lines) > max_lines
            return {
                "path": rel,
                "content": "\n".join(lines[:max_lines]),
                "truncated": truncated,
            }

        if name == "run_dev_command":
            command = str(args.get("command") or "").strip()
            if not command:
                return {"error": "Empty command"}
            lowered = command.lower()
            blocked = ("format ", "del /s", "rd /s", "rm -rf /", "shutdown", "reg delete")
            if any(token in lowered for token in blocked):
                return {"error": f"Blocked potentially destructive command: {command}"}
            return await asyncio.to_thread(
                run_subprocess_sync,
                ["powershell", "-NoProfile", "-Command", command],
                workspace,
                45,
                False,
            )

        if name == "run_antigravity_task":
            prompt = str(args.get("prompt") or "").strip()
            if not prompt:
                return {"error": "Empty prompt"}
            return await asyncio.to_thread(
                run_subprocess_sync,
                ["agy", "-p", prompt, "--output-format", "text"],
                workspace,
                120,
                False,
            )

        return {"error": f"Unknown tool: {name}"}
    except Exception as exc:  # noqa: BLE001
        return {"error": str(exc)}


def build_live_config(thinking_level: str = "low") -> types.LiveConnectConfig:
    """Build Gemini 4 Live config with NON_BLOCKING workspace tools."""
    declarations = [
        types.FunctionDeclaration(
            name="list_workspace_files",
            description="List files and subdirectories inside the PICO project workspace.",
            behavior="NON_BLOCKING",
            parameters={
                "type": "OBJECT",
                "properties": {
                    "relative_dir": {
                        "type": "STRING",
                        "description": "Relative directory path inside the workspace (default '.')",
                    }
                },
            },
        ),
        types.FunctionDeclaration(
            name="read_workspace_file",
            description="Read a text file inside the PICO project workspace.",
            behavior="NON_BLOCKING",
            parameters={
                "type": "OBJECT",
                "properties": {
                    "relative_path": {"type": "STRING", "description": "File path relative to workspace"},
                    "max_lines": {"type": "INTEGER", "description": "Maximum lines to return (up to 300)"},
                },
                "required": ["relative_path"],
            },
        ),
        types.FunctionDeclaration(
            name="run_dev_command",
            description="Run a PowerShell command inside the workspace (e.g. git status, pico-cli, gradlew).",
            behavior="NON_BLOCKING",
            parameters={
                "type": "OBJECT",
                "properties": {
                    "command": {"type": "STRING", "description": "PowerShell command to execute"},
                },
                "required": ["command"],
            },
        ),
        types.FunctionDeclaration(
            name="run_antigravity_task",
            description="Delegate a multi-step coding or research prompt to Antigravity CLI (agy -p).",
            behavior="NON_BLOCKING",
            parameters={
                "type": "OBJECT",
                "properties": {
                    "prompt": {"type": "STRING", "description": "Task prompt for Antigravity CLI"},
                },
                "required": ["prompt"],
            },
        ),
    ]
    level = thinking_level.lower() if thinking_level.lower() in {"minimal", "low", "medium", "high"} else "low"
    return types.LiveConnectConfig(
        response_modalities=[types.Modality.AUDIO],
        system_instruction=types.Content(parts=[types.Part(text=SYSTEM_INSTRUCTION)]),
        thinking_config=types.ThinkingConfig(thinking_level=level),
        tools=[types.Tool(function_declarations=declarations)],
        input_audio_transcription=types.AudioTranscriptionConfig(),
        output_audio_transcription=types.AudioTranscriptionConfig(),
    )


async def send_json(ws: ServerConnection, payload: dict[str, Any]) -> None:
    """Safely send a JSON event to the connected VR client."""
    with contextlib.suppress(Exception):
        await ws.send(json.dumps(payload, ensure_ascii=False))


class BridgeSession:
    """Manages one VR WebSocket client and its paired Gemini 4 Live session."""

    def __init__(self, ws: ServerConnection, client: genai.Client, workspace: Path) -> None:
        self.ws = ws
        self.client = client
        self.workspace = workspace
        self.muted = False
        self.session: Any = None
        self.live_cm: Any = None
        self.receiver_task: asyncio.Task[None] | None = None
        self.tool_tasks: set[asyncio.Task[None]] = set()

    async def start_live(self, thinking_level: str = "low") -> None:
        await self.close_live()
        await send_json(self.ws, {"type": "status", "state": "connecting", "detail": f"Connecting {LIVE_MODEL}..."})
        config = build_live_config(thinking_level=thinking_level)
        self.live_cm = self.client.aio.live.connect(model=LIVE_MODEL, config=config)
        self.session = await self.live_cm.__aenter__()
        self.receiver_task = asyncio.create_task(self._receive_loop())
        await send_json(
            self.ws,
            {"type": "status", "state": "connected", "detail": f"{LIVE_MODEL} ready ({self.workspace.name})"},
        )

    async def close_live(self) -> None:
        for task in list(self.tool_tasks):
            task.cancel()
        self.tool_tasks.clear()
        if self.receiver_task:
            self.receiver_task.cancel()
            with contextlib.suppress(asyncio.CancelledError):
                await self.receiver_task
            self.receiver_task = None
        if self.live_cm and self.session:
            with contextlib.suppress(Exception):
                await self.live_cm.__aexit__(None, None, None)
        self.session = None
        self.live_cm = None

    async def _handle_tool_call(self, call: Any) -> None:
        call_name = getattr(call, "name", "unknown")
        call_id = getattr(call, "id", None)
        call_args = dict(getattr(call, "args", None) or {})
        await send_json(
            self.ws,
            {"type": "tool", "name": call_name, "status": "running", "summary": json.dumps(call_args, ensure_ascii=False)},
        )
        result = await execute_tool(call_name, call_args, self.workspace)
        status = "error" if "error" in result and len(result) == 1 else "done"
        summary = json.dumps(result, ensure_ascii=False)
        if len(summary) > 220:
            summary = summary[:217] + "..."
        await send_json(self.ws, {"type": "tool", "name": call_name, "status": status, "summary": summary})
        if self.session:
            fn_resp = types.FunctionResponse(id=call_id, name=call_name, response=result)
            await self.session.send_tool_response(function_responses=[fn_resp])

    async def _receive_loop(self) -> None:
        assert self.session is not None
        try:
            while True:
                async for msg in self.session.receive():
                    if getattr(msg, "go_away", None):
                        await send_json(
                            self.ws,
                            {"type": "status", "state": "disconnected", "detail": "Live session GoAway received; reconnect."},
                        )
                        return

                    sc = getattr(msg, "server_content", None)
                    if sc:
                        if getattr(sc, "interrupted", False) is True:
                            await send_json(self.ws, {"type": "interrupt"})
                        if sc.input_transcription and sc.input_transcription.text:
                            await send_json(
                                self.ws,
                                {"type": "transcript", "role": "user", "text": sc.input_transcription.text},
                            )
                        if sc.output_transcription and sc.output_transcription.text:
                            await send_json(
                                self.ws,
                                {"type": "transcript", "role": "agent", "text": sc.output_transcription.text},
                            )
                        if sc.model_turn and sc.model_turn.parts:
                            for part in sc.model_turn.parts:
                                if part.inline_data and part.inline_data.data:
                                    await self.ws.send(part.inline_data.data)
                        status_val = getattr(sc, "interaction_status", None)
                        if status_val:
                            normalized = str(status_val).split(".")[-1].lower()
                            await send_json(
                                self.ws,
                                {
                                    "type": "status",
                                    "state": "thinking" if normalized == "in_progress" else "idle",
                                    "detail": f"interaction_status={normalized}",
                                },
                            )

                    tool_call = getattr(msg, "tool_call", None)
                    if tool_call and tool_call.function_calls:
                        for call in tool_call.function_calls:
                            task = asyncio.create_task(self._handle_tool_call(call))
                            self.tool_tasks.add(task)
                            task.add_done_callback(self.tool_tasks.discard)
        except asyncio.CancelledError:
            raise
        except Exception as exc:  # noqa: BLE001
            await send_json(self.ws, {"type": "status", "state": "error", "detail": f"Live receive ended: {exc}"})

    async def handle_client_messages(self) -> None:
        try:
            async for message in self.ws:
                if isinstance(message, bytes):
                    if self.session and not self.muted:
                        blob = types.Blob(data=message, mime_type="audio/pcm;rate=16000")
                        await self.session.send_realtime_input(audio=blob)
                else:
                    data = json.loads(message)
                    msg_type = data.get("type")
                    if msg_type == "start":
                        await self.start_live(str(data.get("thinking_level") or "low"))
                    elif msg_type == "stop":
                        if self.session:
                            with contextlib.suppress(Exception):
                                await self.session.send_realtime_input(audio_stream_end=True)
                        await self.close_live()
                        await send_json(self.ws, {"type": "status", "state": "disconnected", "detail": "Stopped by client"})
                    elif msg_type == "mute":
                        self.muted = bool(data.get("muted", False))
                        if self.muted and self.session:
                            with contextlib.suppress(Exception):
                                await self.session.send_realtime_input(audio_stream_end=True)
                        await send_json(
                            self.ws,
                            {"type": "status", "state": "muted" if self.muted else "listening", "detail": "Mic updated"},
                        )
                    elif msg_type == "text":
                        text = str(data.get("text") or "").strip()
                        if text:
                            if not self.session:
                                await self.start_live()
                            await send_json(self.ws, {"type": "transcript", "role": "user", "text": text})
                            await self.session.send_realtime_input(text=text)
        finally:
            await self.close_live()


async def serve(host: str, port: int, workspace: Path) -> None:
    load_dotenv(BRIDGE_DIR / ".env")
    if not os.environ.get("GEMINI_API_KEY"):
        raise SystemExit("Missing GEMINI_API_KEY. Set it in environment or bridge/.env before starting the bridge.")

    client = genai.Client(http_options={"api_version": "v1beta"})

    async def on_connect(ws: ServerConnection) -> None:
        bridge = BridgeSession(ws, client, workspace)
        await send_json(ws, {"type": "status", "state": "ready", "detail": f"Connected to bridge ({workspace})"})
        await bridge.handle_client_messages()

    print(f"PICO VR Voice Bridge listening on ws://{host}:{port} (workspace={workspace})")
    async with websockets.serve(on_connect, host, port, max_size=4 * 1024 * 1024):
        await asyncio.Future()


def main() -> None:
    parser = argparse.ArgumentParser(description="Gemini 4 Live WebSocket bridge for PICO Space Pro")
    parser.add_argument("--host", default="0.0.0.0", help="Bind host (default: 0.0.0.0)")
    parser.add_argument("--port", type=int, default=8765, help="Bind port (default: 8765)")
    parser.add_argument("--workspace", default=str(DEFAULT_WORKSPACE), help="Workspace root directory")
    args = parser.parse_args()
    asyncio.run(serve(args.host, args.port, Path(args.workspace).resolve()))


if __name__ == "__main__":
    main()
