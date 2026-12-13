import asyncio
import json
import unittest
from pathlib import Path
from unittest.mock import AsyncMock

import websockets

from agent import AgentSession
from jobs import CodexJobs


class RecoveryTest(unittest.IsolatedAsyncioTestCase):
    async def asyncSetUp(self):
        self.jobs = CodexJobs()
        self.started = asyncio.Event()
        self.finish = asyncio.Event()
        self.cancelled = asyncio.Event()

        async def execute(name, args, root, on_progress):
            self.started.set()
            try:
                await self.finish.wait()
                await on_progress("正在检查结果")
                return {"stdout": "验证结束"}
            except asyncio.CancelledError:
                self.cancelled.set()
                raise

        self.execute = AsyncMock(side_effect=execute)

        async def connect(socket):
            agent = AgentSession(socket, Path.cwd(), None, None, None, None, self.execute, self.jobs)
            # Start a test double only on the initial socket.
            if socket.request.path == "/initial":
                agent.turn = asyncio.create_task(agent.run_tool("run_codex_task", {}))
            try:
                await agent.handle_client_messages()
            except websockets.ConnectionClosed:
                pass

        self.server = await websockets.serve(connect, "127.0.0.1", 0)
        self.url = f"ws://127.0.0.1:{self.server.sockets[0].getsockname()[1]}"

    async def asyncTearDown(self):
        self.finish.set()
        self.server.close()
        await self.server.wait_closed()

    async def tool(self, socket, status):
        async with asyncio.timeout(3):
            async for frame in socket:
                data = json.loads(frame)
                if data["type"] == "tool" and data["status"] == status:
                    return data
        self.fail("No task event")

    async def detach(self):
        async with websockets.connect(self.url + "/initial") as socket:
            await socket.send('{"type":"start"}')
            key = (await self.tool(socket, "running"))["id"]
            await asyncio.wait_for(self.started.wait(), 2)
            socket.transport.abort()
        async with asyncio.timeout(2):
            while self.jobs.active[key].owner is not None:
                await asyncio.sleep(.01)
        return key

    async def test_resume_running_and_finished_without_replay(self):
        key = await self.detach()
        start = json.dumps(dict(type="start", resume_tasks=[key, key]))
        async with websockets.connect(self.url) as socket:
            await socket.send(start)
            self.assertEqual(key, (await self.tool(socket, "running"))["id"])
            self.finish.set()
            done = await self.tool(socket, "done")
            self.assertIn("验证结束", done["summary"])
        async with websockets.connect(self.url) as socket:
            await socket.send(start)
            self.assertIn("已恢复", (await self.tool(socket, "done"))["summary"])
        self.execute.assert_awaited_once()

    async def test_disconnect_then_finish_offline(self):
        key = await self.detach()
        self.finish.set()
        async with asyncio.timeout(2):
            while key not in self.jobs.finished:
                await asyncio.sleep(.01)
        async with websockets.connect(self.url) as socket:
            await socket.send(json.dumps(dict(type="start", resume_tasks=[key])))
            self.assertEqual(key, (await self.tool(socket, "done"))["id"])
        self.execute.assert_awaited_once()

    async def test_unknown_task_does_not_start_work(self):
        async with websockets.connect(self.url) as socket:
            await socket.send(json.dumps(dict(type="start", resume_tasks=["0" * 32])))
            self.assertIn("未重新执行", (await self.tool(socket, "unknown"))["summary"])
        self.execute.assert_not_awaited()

    async def test_stop_cancels_attached_task(self):
        async with websockets.connect(self.url + "/initial") as socket:
            await socket.send('{"type":"start"}')
            await self.tool(socket, "running")
            await socket.send('{"type":"stop"}')
            await asyncio.wait_for(self.cancelled.wait(), 2)
