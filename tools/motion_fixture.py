"""One-shot emulator fixture. No recognizer, microphone, credentials or tools."""
import asyncio
import json
import math
import struct

import websockets


async def main():
    finished = asyncio.Event()

    async def run(ws):
        try:
            async for msg in ws:
                if isinstance(msg, str) and json.loads(msg).get("type") == "start":
                    break
            await ws.send(json.dumps(dict(type="status", state="connected", audio_input=False)))
            await asyncio.sleep(.3)
            await ws.send(json.dumps(dict(type="pet", state="speaking", action="wave")))
            for frame in range(40):
                pcm = bytearray()
                for i in range(2400):
                    value = 1800 * math.sin(math.pi * i / 2400) ** 2 * math.sin(math.tau * i / 100)
                    pcm.extend(struct.pack("<h", round(value) if frame % 8 < 5 else 0))
                await ws.send(pcm)
                await asyncio.sleep(.1)
            await ws.send('{"type":"interrupt"}')
            await ws.send('{"type":"pet","state":"listening"}')
            await ws.wait_closed()
        finally:
            finished.set()

    async with websockets.serve(run, "127.0.0.1", 18765):
        await asyncio.wait_for(finished.wait(), 180)


if __name__ == "__main__":
    asyncio.run(main())
