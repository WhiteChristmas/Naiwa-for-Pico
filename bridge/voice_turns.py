"""Per-session wake words and bounded speech synthesis. No microphone access here."""
import asyncio
import re
import time

from commands import SIGNATURE


class WakeGate:
    """Use local ASR before passing a spoken turn to the agent."""

    def __init__(self, phrase, clock=time.monotonic):
        self.clock = clock
        self.deadline = 0
        self.phrase = phrase.strip()
        self.prefix = None
        if self.phrase:
            pattern = r"[\s，,、。.!！?？]*".join(
                "[蛙娃哇]" if ch == "蛙" else re.escape(ch) for ch in self.phrase
            )
            self.prefix = re.compile(pattern, re.I)

    def reset(self):
        self.deadline = 0

    def accept(self, text):
        """None ignores the segment, empty string acknowledges a standalone wake."""
        text = text.strip()
        if not text:
            return None
        if self.prefix is None:
            return text
        match = self.prefix.match(text)
        if match:
            request = text[match.end():].lstrip(" \t，,、。.!！?？：:～~")
            self.deadline = 0 if request else self.clock() + 10
            return request
        if self.clock() < self.deadline:
            self.reset()
            return text
        return None


def speech_parts(reply):
    """Keep short lines, signature audio and numbers intact. Limit requests per turn."""
    text = reply[:500].strip()
    if len(text) < 48 or text.endswith(SIGNATURE):
        return [text] if text else []
    parts = []
    start = 0
    for match in re.finditer(r'[。！？!?；;\n]+[”」’"]*|(?<!\d)\.(?=\s)', text):
        end = match.end()
        minimum = 12 if not parts else 60
        if end - start >= minimum and len(text) - end >= 10:
            parts.append(text[start:end].strip())
            start = end
            if len(parts) == 3:
                break
    parts.append(text[start:].strip())
    return parts


async def synthesize_ahead(speaker, reply, local):
    """Overlap at most one request with playback, including on slow providers."""
    parts = iter(speech_parts(reply))
    pending = None
    try:
        first = next(parts, None)
        if not first:
            return
        audio = await speaker.synthesize(first, local=local)
        for following in parts:
            if not audio:
                return
            pending = asyncio.create_task(speaker.synthesize(following, local=local))
            yield audio
            audio = await pending
            pending = None
        if audio:
            yield audio
    finally:
        if pending is not None:
            pending.cancel()
            await asyncio.gather(pending, return_exceptions=True)
