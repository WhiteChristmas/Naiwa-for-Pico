import asyncio
import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import AsyncMock, patch

import httpx

from agent import AgentSession
from brain import Brain
from extensions import install_extensions
from memory import Memory
from speech import Speaker
from workspace_tools import execute_tool, tool_declarations


class AgentTest(unittest.IsolatedAsyncioTestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.db = self.root / "facts.db"
        self.memory = Memory(self.db, self.root)
        self.ws = AsyncMock()
        self.brain = AsyncMock()
        self.speaker = AsyncMock()
        self.speaker.synthesize.return_value = b""
        self.agent = AgentSession(self.ws, self.root, self.brain, self.speaker, None, self.memory, execute_tool)
        self.agent.started = True

    def messages(self):
        return [json.loads(c.args[0]) for c in self.ws.send.await_args_list if isinstance(c.args[0], str)]

    async def test_memory_is_explicit_scoped_and_persistent(self):
        await self.agent.respond("奶蛙，记住我喜欢简短回答。")
        self.brain.answer.assert_not_awaited()
        self.speaker.synthesize.assert_awaited_once_with("嗯呐，记住了。", local=True)
        self.assertEqual(["我喜欢简短回答"], Memory(self.db, self.root).facts())
        self.assertEqual([], Memory(self.db, self.root / "another").facts())
        self.brain.answer.return_value = "好呀"
        await self.agent.respond("介绍项目")
        self.assertEqual(["我喜欢简短回答"], self.brain.answer.await_args.args[2])
        self.assertEqual(["我喜欢简短回答"], self.memory.facts())
        await self.agent.respond("忘掉我喜欢简短回答")
        self.assertFalse(self.memory.facts())
        self.assertFalse(self.agent.history)

    def test_memory_limit_and_clear(self):
        for n in range(22):
            self.memory.command(f"记住偏好{n}")
        self.assertEqual(20, len(self.memory.facts()))
        self.assertNotIn("偏好0", self.memory.facts())
        self.assertIn("偏好21", self.memory.command("查看记忆"))
        self.memory.command("清空记忆")
        self.assertFalse(self.memory.facts())

    async def test_barge_in_stops_playback(self):
        self.brain.answer.return_value = "收到"
        self.speaker.synthesize.return_value = bytes(48000)
        self.agent.turn = asyncio.create_task(self.agent.respond("你好"))
        await asyncio.sleep(.03)
        await self.agent.interrupt()
        self.assertTrue(self.agent.turn.cancelled())
        self.assertEqual("interrupt", self.messages()[-1]["type"])
        self.assertIn("speaking", [m.get("state") for m in self.messages()])

    async def test_interrupt_does_not_replay_or_abort_tool(self):
        started, finish = asyncio.Event(), asyncio.Event()

        async def execute(*args, **kwargs):
            started.set()
            await finish.wait()
            return {"stdout": "complete"}

        self.agent.execute = AsyncMock(side_effect=execute)
        self.agent.turn = asyncio.create_task(self.agent.run_tool("run_codex_task", {}))
        await asyncio.wait_for(started.wait(), 1)
        await self.agent.interrupt()
        finish.set()
        await asyncio.gather(*self.agent.tasks)
        self.agent.execute.assert_awaited_once()
        self.assertEqual(["running", "done"], [m["status"] for m in self.messages() if m["type"] == "tool"])

    async def test_tts_failure_keeps_text(self):
        self.brain.answer.return_value = "已完成"
        self.speaker.synthesize.side_effect = RuntimeError()
        await self.agent.respond("测试")
        self.assertIn("已完成", [m.get("text") for m in self.messages()])
        self.assertEqual("idle", self.messages()[-1]["state"])

    async def test_local_tts_bypasses_cloud(self):
        client = AsyncMock()
        with patch("speech.windows_speech", new_callable=AsyncMock, return_value=b"ab"):
            self.assertEqual(b"ab", await Speaker(client).synthesize("查看记忆", local=True))
            client.aio.models.generate_content.assert_not_awaited()

    async def test_chat_completions_round_trip(self):
        install_extensions()
        with patch.dict("os.environ", {"NAIWA_LLM_URL": "http://localhost/v1/chat/completions",
                                       "NAIWA_LLM_MODEL": "local"}):
            brain = Brain(None, "assistant", tool_declarations())
        call = {"id": "1", "type": "function", "function": {"name": "local_time", "arguments": "{}"}}
        responses = [{"role": "assistant", "tool_calls": [call]}, {"role": "assistant", "content": "时间已查询"}]

        async def post(url, json):
            self.assertEqual("local", json["model"])
            if len(responses) == 1:
                self.assertIn("local_time", json["messages"][-1]["content"])
            return httpx.Response(200, request=httpx.Request("POST", url),
                                  json={"choices": [{"message": responses.pop(0)}]})

        with patch("httpx.AsyncClient.post", new_callable=AsyncMock, side_effect=post):
            answer = await brain.answer([], "时间", [], self.agent.run_tool)
        self.assertEqual("时间已查询", answer)
        self.assertEqual([], responses)
