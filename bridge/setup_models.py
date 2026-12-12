"""Download pinned SenseVoice + Silero files, verify each before installation."""
import hashlib
import shutil
from pathlib import Path
from urllib.request import urlopen

ROOT = Path(__file__).resolve().parent / "models"
BASE = ("https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/"
        "resolve/2365baeacb507f821a0c8120fcee3d484dba7a07/")
FILES = {
    "model.int8.onnx": (BASE + "model.int8.onnx", "c71f0ce00bec95b07744e116345e33d8cbbe08cef896382cf907bf4b51a2cd51"),
    "tokens.txt": (BASE + "tokens.txt", "f449eb28dc567533d7fa59be34e2abca8784f771850c78a47fb731a31429a1dc"),
    "silero_vad.onnx": (
        "https://cdn.jsdelivr.net/gh/snakers4/silero-vad@v5.1.2/src/silero_vad/data/silero_vad.onnx",
        "2623a2953f6ff3d2c1e61740c6cdb7168133479b267dfef114a4a3cc5bdd788f",
    ),
}


def valid(path, expected):
    if not path.is_file():
        return False
    with path.open("rb") as file:
        return hashlib.file_digest(file, "sha256").hexdigest() == expected


def main():
    ROOT.mkdir(exist_ok=True)
    for name, (url, digest) in FILES.items():
        target = ROOT / name
        if not valid(target, digest):
            print("Downloading", name, flush=True)
            temp = target.with_suffix(".part")
            with urlopen(url, timeout=90) as response, temp.open("wb") as file:
                shutil.copyfileobj(response, file)
            if not valid(temp, digest):
                raise ValueError(f"Checksum mismatch for {name}")
            temp.replace(target)
        print("Verified", name)


if __name__ == "__main__":
    main()
