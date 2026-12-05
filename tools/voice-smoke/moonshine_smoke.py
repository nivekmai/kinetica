#!/usr/bin/env python3
"""Offline host smoke test. Requires moonshine-voice==0.1.6; never downloads audio/models.

Pass --model-dir with the eight pinned assets and --audio with a mono PCM16 WAV.
Host timings are not phone benchmarks. Recognition-only, no formatting passes.
"""
import argparse
import array
import time
import wave
from moonshine_voice import Transcriber, ModelArch

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--model-dir', required=True)
parser.add_argument('--audio', required=True)
args = parser.parse_args()
with wave.open(args.audio) as wav:
    assert wav.getsampwidth() == 2 and wav.getnchannels() == 1, 'Expected mono PCM16'
    rate = wav.getframerate()
    pcm = array.array('h', wav.readframes(wav.getnframes()))
    import sys
    if sys.byteorder != 'little':
        pcm.byteswap()
    audio = [sample / 32768.0 for sample in pcm]
start = time.monotonic()
transcriber = Transcriber(args.model_dir, ModelArch.MEDIUM_STREAMING)
print('Host model load seconds:', round(time.monotonic() - start, 3))
try:
    transcriber.start()
    for offset in range(0, len(audio), rate // 2):
        transcriber.add_audio(audio[offset:offset + rate // 2], rate)
    result = transcriber.stop()
    assert result is not None
    for line in result.lines:
        print(line.text)
finally:
    transcriber.close()
