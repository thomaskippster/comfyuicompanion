"""CPU Kokoro worker for Pixel. One process, one model load, stdin lines in, wav path out."""
from __future__ import annotations

import os
import sys
from pathlib import Path

def main() -> None:
    model = Path(os.environ["PIXEL_KOKORO_MODEL"])
    voices = Path(os.environ["PIXEL_KOKORO_VOICES"])
    voice = os.environ.get("PIXEL_KOKORO_VOICE", "af_bella")
    out_dir = Path(os.environ.get("PIXEL_KOKORO_OUT", os.environ.get("TEMP", ".")))
    out_dir.mkdir(parents=True, exist_ok=True)

    from kokoro_onnx import Kokoro
    import soundfile as sf

    kokoro = Kokoro(str(model), str(voices))
    print("READY", flush=True)
    index = 0
    for raw in sys.stdin:
        text = raw.strip()
        if not text or text == "QUIT":
            break
        samples, rate = kokoro.create(text, voice=voice, speed=1.08, lang="en-us")
        index += 1
        wav = out_dir / f"pixel-kokoro-{index}.wav"
        sf.write(wav, samples, rate)
        print(str(wav), flush=True)


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:
        print(f"ERROR {exc}", file=sys.stderr, flush=True)
        sys.exit(1)
