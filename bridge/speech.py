"""16 kHz microphone -> Silero VAD -> SenseVoice. TTS returns 24 kHz PCM."""
import asyncio
import base64
import os
from pathlib import Path
from threading import Lock

import numpy as np
import sherpa_onnx as sherpa
from google.genai import types

ROOT = Path(__file__).resolve().parent
MODELS = ROOT / "models"


class Endpoint:
    def __init__(self):
        cfg = sherpa.VadModelConfig()
        cfg.silero_vad.model = str(MODELS / "silero_vad.onnx")
        cfg.silero_vad.min_silence_duration = 0.52
        cfg.silero_vad.min_speech_duration = 0.22
        cfg.silero_vad.max_speech_duration = 20
        self.vad = sherpa.VoiceActivityDetector(cfg, buffer_size_in_seconds=30)

    def accept(self, pcm: bytes):
        if not pcm or len(pcm) % 2 or len(pcm) > 64000:
            return False, []
        vad = self.vad
        active = vad.is_speech_detected()
        vad.accept_waveform(np.frombuffer(pcm, dtype="<i2").astype(np.float32) / 32768)
        segments = []
        while not vad.empty():
            segments.append(np.array(vad.front.samples, dtype=np.float32))
            vad.pop()
        return not active and vad.is_speech_detected(), segments


class Recognizer:
    def __init__(self):
        self.lock = Lock()
        self.model = sherpa.OfflineRecognizer.from_sense_voice(
            model=str(MODELS / "model.int8.onnx"), tokens=str(MODELS / "tokens.txt"),
            num_threads=4, language="auto", use_itn=True,
        )

    def recognize(self, samples) -> str:
        with self.lock:
            stream = self.model.create_stream()
            stream.accept_waveform(16000, samples)
            self.model.decode_stream(stream)
            return stream.result.text.strip()


async def windows_speech(text: str) -> bytes:
    proc = await asyncio.create_subprocess_exec(
        "powershell.exe", "-NoProfile", "-NonInteractive", "-File", str(ROOT / "windows_voice.ps1"),
        stdin=asyncio.subprocess.PIPE, stdout=asyncio.subprocess.PIPE, stderr=asyncio.subprocess.PIPE,
        creationflags=0x08000000,
    )
    try:
        pcm, _ = await asyncio.wait_for(proc.communicate(base64.b64encode(text.encode()) + b"\n"), 18)
    finally:
        if proc.returncode is None:
            proc.kill()
            await proc.wait()
    if proc.returncode or not pcm:
        raise RuntimeError("Windows speech failed")
    return pcm


class Speaker:
    def __init__(self, client):
        self.client = client
        self.provider = os.getenv("NAIWA_TTS", "gemini").lower()

    async def synthesize(self, text: str, *, local: bool = False) -> bytes:
        if self.provider == "off":
            return b""
        if not local and self.provider == "gemini" and self.client:
            try:
                voice = types.PrebuiltVoiceConfig(voice_name=os.getenv("NAIWA_VOICE", "").strip() or "Leda")
                async with asyncio.timeout(12):
                    result = await self.client.aio.models.generate_content(
                        model=os.getenv("NAIWA_TTS_MODEL", "gemini-3.8-flash-tts"),
                        contents=text,
                        config=types.GenerateContentConfig(
                            response_modalities=["AUDIO"],
                            speech_config=types.SpeechConfig(voice_config=types.VoiceConfig(prebuilt_voice_config=voice)),
                        ),
                    )
                audio = b"".join(p.inline_data.data for p in result.candidates[0].content.parts
                                 if p.inline_data and p.inline_data.data)
                if audio:
                    return audio
            except Exception as exc:
                print(f"TTS fallback to Windows ({type(exc).__name__})", flush=True)
        return await windows_speech(text)
