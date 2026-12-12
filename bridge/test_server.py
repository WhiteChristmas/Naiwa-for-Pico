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


if __name__ == "__main__":
    unittest.main()
