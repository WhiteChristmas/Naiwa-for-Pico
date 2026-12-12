"""Unit tests for the PC Gemini Live bridge server helpers."""

import asyncio
import sys
from pathlib import Path
import unittest
from unittest.mock import patch

import server


class BridgeHelpersTest(unittest.TestCase):
    def setUp(self) -> None:
        self.workspace = Path(__file__).resolve().parent.parent

    def test_resolve_workspace_path_blocks_escape(self) -> None:
        with self.assertRaises(ValueError):
            server.resolve_workspace_path(self.workspace, "../../Windows/System32")

    def test_codex_dispatch(self) -> None:
        config = server.build_live_config()
        names = [fn.name for fn in config.tools[0].function_declarations]
        self.assertIn("run_codex_task", names)
        with patch("server.shutil.which", return_value="codex.exe"), patch("server.run_streaming_subprocess") as run:
            asyncio.run(server.execute_tool("run_codex_task", {"prompt": "修复测试"}, self.workspace))
            run.assert_awaited_once_with(
                ["codex.exe", "exec", "--json", "--sandbox", "workspace-write", "-"],
                self.workspace, 180, "修复测试", on_progress=None, codex_prompt="修复测试",
            )

    def test_codex_jsonl_and_utf8_stdin(self) -> None:
        script = """
import json, sys
prompt = sys.stdin.buffer.read().decode('utf-8')
for text in ['initial', prompt]:
    print(json.dumps({'type': 'item.completed', 'item': {'type': 'agent_message', 'text': text}}))
"""
        result = asyncio.run(server.run_streaming_subprocess(
            [sys.executable, "-c", script], self.workspace, 10, "test", codex_prompt="--检查\n测试"
        ))
        self.assertEqual({"exit_code": 0, "stdout": "--检查\n测试", "stderr": ""}, result)

    def test_codex_progress_and_failure(self) -> None:
        state = {}
        line = '{"type":"item.started","item":{"type":"command_execution","command":"git status"}}'
        self.assertIn("git status", server._format_codex_event(line, state))
        server._format_codex_event('{"type":"turn.failed","error":{"message":"login required"}}', state)
        self.assertEqual("login required", state["error"])

    def test_list_workspace_files_returns_root_entries(self) -> None:
        result = asyncio.run(server.execute_tool("list_workspace_files", {"relative_dir": "."}, self.workspace))
        self.assertIn("entries", result)
        self.assertIn("AGENTS.md", result["entries"])

    def test_run_dev_command_blocks_destructive_pattern(self) -> None:
        result = asyncio.run(server.execute_tool("run_dev_command", {"command": "shutdown /s /t 0"}, self.workspace))
        self.assertIn("error", result)

    def test_run_dev_command_allows_powershell_format_flags(self) -> None:
        result = asyncio.run(
            server.execute_tool("run_dev_command", {"command": "Get-Date -Format 'yyyy-MM-dd'"}, self.workspace)
        )
        self.assertEqual(0, result.get("exit_code"))
        self.assertRegex(result.get("stdout", ""), r"^\d{4}-\d{2}-\d{2}$")
        self.assertTrue(server.is_destructive_command("format c: /fs:ntfs"))
        self.assertFalse(server.is_destructive_command("pico-cli device list --format json"))

    def test_streaming_progress_callback_receives_updates(self) -> None:
        updates: list[str] = []

        async def collect(msg: str) -> None:
            updates.append(msg)

        result = asyncio.run(
            server.execute_tool(
                "run_dev_command",
                {"command": "Write-Output 'step1'; Start-Sleep -Milliseconds 900; Write-Output 'step2'"},
                self.workspace,
                on_progress=collect,
            )
        )
        self.assertEqual(0, result.get("exit_code"))
        self.assertTrue(any("step1" in item for item in updates))


if __name__ == "__main__":
    unittest.main()
