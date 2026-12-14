"""One-shot loopback fixture for the headset. No PC commands or model calls."""
import asyncio
import json
from pathlib import Path

import websockets

from agent import AgentSession


async def fixture(name, args, root, on_progress, on_cli):
    on_cli("stdout", json.dumps({"type": "item.started", "item": {
        "type": "command_execution", "command": "echo VR_CLI_OK"}}))
    on_cli("stdout", json.dumps({"type": "item.completed", "item": {
        "type": "command_execution", "exit_code": 0, "status": "completed",
        "aggregated_output": "VR_CLI_OK\n" + "中文测试" * 1024}}))
    on_cli("stderr", "fixture diagnostic")
    await on_progress("[1s] Codex\n命令结束 · echo VR_CLI_OK")
    await asyncio.sleep(60)
    return {"stdout": "timeout"}


async def main():
    finished = asyncio.Event()

    async def run(ws):
        agent = AgentSession(ws, Path.cwd(), None, None, None, None, fixture)

        async def launch():
            while not agent.started:
                await asyncio.sleep(.05)
            await agent.run_tool("run_codex_task", {})

        task = asyncio.create_task(launch())
        try:
            await agent.handle_client_messages()
        finally:
            task.cancel()
            await asyncio.gather(task, return_exceptions=True)
            finished.set()

    async with websockets.serve(run, "127.0.0.1", 18766):
        await asyncio.wait_for(finished.wait(), 180)


if __name__ == "__main__":
    asyncio.run(main())
