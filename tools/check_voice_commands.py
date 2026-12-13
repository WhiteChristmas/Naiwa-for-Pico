"""Offline Windows smoke test for local Mandarin commands using synthesized input.

Run from the repo root with uv run --project bridge python tools/check_voice_commands.py.
Does not connect to a server, record the microphone, or run any assistant tools.
"""
import asyncio
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "bridge"))
from commands import GESTURES, PERFORMANCES, gesture_sequence, pet_reply
from runtime import load_recognizer
from speech import Endpoint, windows_speech


def recognize(rec, samples):
    # 24 kHz signed PCM from SAPI -> 16 kHz 20 ms microphone packets.
    x = np.frombuffer(samples, dtype="<i2")
    pcm = np.interp(np.arange(0, len(x), 1.5), np.arange(len(x)), x).astype("<i2")
    data = bytes(6400) + pcm.tobytes() + bytes(32000)
    endpoint = Endpoint()
    for start in range(0, len(data), 640):
        _, segments = endpoint.accept(data[start:start+640])
        for segment in segments:
            yield rec.recognize(segment)


def resolve(text):
    moves = gesture_sequence(text)
    if moves:
        return moves
    line = pet_reply(text)
    return tuple(move for move, reply in PERFORMANCES.items() if line == reply)


async def main():
    recognizer = load_recognizer()
    if not recognizer:
        raise SystemExit("Local ASR models are required.")
    cases = {phrases[0]: (move,) for move, (_, _, phrases) in GESTURES.items()}
    cases.update({
        "跳个舞": ("dance",),
        "说嘎嘎滴辣虾": ("gaga",),
        "先挥挥手，再鼓掌两次，最后鞠个躬": ("wave", "clap", "clap", "bow"),
        "先敬礼，然后跳个机械舞，最后说口头禅": ("salute", "robot", "gaga"),
        "不要挥手": (),
        "记住我喜欢跳舞": (),
    })
    failures = 0
    for phrase, expected in cases.items():
        samples = await windows_speech(f"奶蛙，{phrase}。")
        lines = list(recognize(recognizer, samples))
        if len(lines) != 1 or resolve(lines[0]) != expected:
            failures += 1
            print(f"{phrase} -> {lines} expected {expected}", flush=True)
    print(f"{len(cases) - failures}/{len(cases)} passed")
    return int(failures > 0)


if __name__ == "__main__":
    raise SystemExit(asyncio.run(main()))
