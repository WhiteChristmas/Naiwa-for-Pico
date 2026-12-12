"""One local orchestration session per headset, independent of Live sessions."""
import asyncio
import json
import time
import uuid
from collections import deque

from speech import Endpoint


class AgentSession:
    def __init__(self, ws, workspace, brain, speaker, recognizer, memory, execute):
        self.ws = ws
        self.workspace = workspace
        self.brain = brain
        self.speaker = speaker
        self.recognizer = recognizer
        self.memory = memory
        self.execute = execute
        self.history = deque(maxlen=12)
        self.tasks = set()
        self.turn = None
        self.listening = False
        self.endpoint = None
        self.muted = False
        self.started = False

    async def emit(self, kind, **fields):
        await self.ws.send(json.dumps({"type": kind, **fields}, ensure_ascii=False))

    async def mood(self, state):
        await self.emit("pet", state=state)

    async def interrupt(self):
        if self.turn and not self.turn.done():
            self.turn.cancel()
            await asyncio.gather(self.turn, return_exceptions=True)
            await self.emit("interrupt")

    async def run_tool(self, name, args):
        # Barge-in can cancel the spoken answer without reissuing a PC command.
        task = asyncio.create_task(self._tool(name, args))
        self.tasks.add(task)
        task.add_done_callback(self.tasks.discard)
        return await asyncio.shield(task)

    async def _tool(self, name, args):
        key = uuid.uuid4().hex
        start = time.monotonic()

        async def update(summary, status="running"):
            await self.emit("tool", id=key, name=name, status=status, summary=summary[:600])

        await update("正在执行…")
        await self.mood("working")
        try:
            result = await self.execute(name, args, self.workspace, on_progress=update)
        except Exception as exc:
            result = {"error": type(exc).__name__}
        error = "error" in result or result.get("exit_code", 0) != 0
        output = result.get("error") or result.get("stdout") or result.get("stderr")
        if not output:
            output = json.dumps(result, ensure_ascii=False)
        await update(f"[{time.monotonic() - start:.1f}s] {output}", "error" if error else "done")
        if not self.listening and (not self.turn or self.turn.done()):
            await self.mood("working" if len(self.tasks) > 1 else "idle")
        return result

    async def respond(self, text="", samples=None):
        try:
            if samples is not None:
                await self.mood("recognizing")
                text = await asyncio.to_thread(self.recognizer.recognize, samples)
            if not text:
                return
            await self.emit("transcript", role="user", text=text)
            await self.mood("thinking")
            reply = self.memory.command(text)
            local = reply is not None
            if local:
                self.history.clear()
            else:
                reply = await self.brain.answer(self.history, text, self.memory.facts(), self.run_tool)
                if not reply:
                    raise ValueError("Empty model response")
                self.history.extend([("user", text), ("assistant", reply)])
            await self.emit("transcript", role="agent", text=reply)
            await self.mood("happy")
            # Keep memory operations local. Never submit saved notes to cloud TTS.
            try:
                audio = await self.speaker.synthesize(reply[:500], local=local)
            except Exception:
                await self.emit("transcript", role="system", text="暂时无法朗读，回复已显示。")
                return
            if audio:
                await self.mood("speaking")
                for pos in range(0, len(audio), 4800):
                    chunk = audio[pos:pos + 4800]
                    await self.ws.send(chunk)
                    await asyncio.sleep(len(chunk) / 48000)
        except asyncio.CancelledError:
            raise
        except Exception as exc:
            print(f"Agent turn failed: {type(exc).__name__}", flush=True)
            await self.mood("error")
            await self.emit("transcript", role="system", text="这次处理失败了，请检查模型服务。已执行的任务不会自动重跑。")
            await asyncio.sleep(1)
        finally:
            if self.started:
                await self.mood("working" if self.tasks else "idle")

    async def handle_client_messages(self):
        try:
            async for message in self.ws:
                if isinstance(message, bytes):
                    if not self.started or self.muted or not self.endpoint:
                        continue
                    started, segments = self.endpoint.accept(message)
                    if started:
                        self.listening = True
                        await self.interrupt()
                        await self.mood("listening")
                    for samples in segments:
                        self.listening = False
                        await self.interrupt()
                        self.turn = asyncio.create_task(self.respond(samples=samples))
                    continue
                data = json.loads(message)
                kind = data.get("type")
                if kind == "start" and not self.started:
                    self.started = True
                    self.endpoint = Endpoint() if self.recognizer else None
                    await self.emit("status", state="connected", detail="本地助手已连接", audio_input=bool(self.endpoint))
                    if not self.endpoint:
                        await self.emit("transcript", role="system", text="本地语音模型未安装，暂时请用文字。")
                elif kind == "stop":
                    break
                elif kind == "mute":
                    self.listening = False
                    self.muted = bool(data.get("muted"))
                    if self.endpoint:
                        self.endpoint.vad.reset()
                    if self.muted and (not self.turn or self.turn.done()):
                        await self.mood("idle")
                elif kind == "text" and self.started:
                    text = str(data.get("text") or "").strip()
                    if text:
                        await self.interrupt()
                        self.turn = asyncio.create_task(self.respond(text=text))
        finally:
            self.started = False
            pending = list(self.tasks)
            if self.turn:
                pending.append(self.turn)
            for task in pending:
                task.cancel()
            await asyncio.gather(*pending, return_exceptions=True)
