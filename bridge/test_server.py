"""Unit tests for the PC Gemini Live bridge server helpers."""

import asyncio
from pathlib import Path
import unittest

import server


class BridgeHelpersTest(unittest.TestCase):
    def setUp(self) -> None:
        self.workspace = Path(__file__).resolve().parent.parent

    def test_resolve_workspace_path_blocks_escape(self) -> None:
        with self.assertRaises(ValueError):
            server.resolve_workspace_path(self.workspace, "../../Windows/System32")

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
