"""CPU faster-whisper worker for Pixel. READY, then wav paths in, one transcript line out."""
from __future__ import annotations

import os
import sys
import wave
from pathlib import Path

import numpy as np


def load_wav(path: Path) -> np.ndarray:
    with wave.open(str(path), "rb") as wav:
        channels = wav.getnchannels()
        width = wav.getsampwidth()
        rate = wav.getframerate()
        frames = wav.readframes(wav.getnframes())
    if width == 2:
        audio = np.frombuffer(frames, dtype=np.int16).astype(np.float32) / 32768.0
    elif width == 1:
        audio = (np.frombuffer(frames, dtype=np.uint8).astype(np.float32) - 128.0) / 128.0
    elif width == 4:
        audio = np.frombuffer(frames, dtype=np.int32).astype(np.float32) / 2147483648.0
    else:
        raise ValueError(f"unsupported sample width {width}")
    if channels > 1:
        audio = audio.reshape(-1, channels).mean(axis=1)
    if rate != 16000 and audio.size:
        duration = audio.shape[0] / float(rate)
        target = max(1, int(round(duration * 16000)))
        old_x = np.linspace(0.0, 1.0, num=audio.shape[0], endpoint=False)
        new_x = np.linspace(0.0, 1.0, num=target, endpoint=False)
        audio = np.interp(new_x, old_x, audio).astype(np.float32)
    return audio


def transcribe(model, wav: Path, language: str | None) -> str:
    audio = load_wav(wav)
    if audio.size < 1600:
        return ""
    kwargs = {
        "beam_size": 5,
        "vad_filter": False,
        "condition_on_previous_text": False,
        "without_timestamps": True,
    }
    if language:
        kwargs["language"] = language
    segments, _info = model.transcribe(audio, **kwargs)
    text = " ".join(segment.text.strip() for segment in segments).strip()
    return " ".join(text.split())


def main() -> None:
    from faster_whisper import WhisperModel

    root = Path(os.environ.get("PIXEL_STT_ROOT", ".")).expanduser()
    root.mkdir(parents=True, exist_ok=True)
    model_name = os.environ.get("PIXEL_STT_MODEL", "small")
    language = os.environ.get("PIXEL_STT_LANGUAGE", "de").strip() or None
    if language and language.lower() in {"auto", "detect"}:
        language = None
    print(f"LOADING {model_name}", flush=True)
    model = WhisperModel(
        model_name,
        device="cpu",
        compute_type=os.environ.get("PIXEL_STT_COMPUTE", "int8"),
        download_root=str(root),
    )
    print("READY", flush=True)
    for raw in sys.stdin:
        line = raw.strip()
        if not line or line == "QUIT":
            break
        try:
            text = transcribe(model, Path(line), language)
            print(text if text else "EMPTY", flush=True)
        except Exception as exc:  # noqa: BLE001 - the Java side shows this to the user
            print(f"ERROR {exc}", flush=True)


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:  # noqa: BLE001
        print(f"ERROR {exc}", file=sys.stderr, flush=True)
        sys.exit(1)
