#!/usr/bin/env python3
"""Prepare pinned Moonshine Android SDK; isolate its minimal ORT from sherpa's full ORT.

Only equal-length ELF string substitutions are used: offsets, alignment, symbols and
code remain unchanged. The renamed DT_NEEDED and DT_SONAME travel together.
"""
import hashlib
from pathlib import Path
import subprocess
import zipfile

ROOT = Path(__file__).resolve().parents[2] / 'build/voice-moonshine'
URL = 'https://repo.maven.apache.org/maven2/ai/moonshine/moonshine-voice/0.1.6/moonshine-voice-0.1.6.aar'
SHA256 = '65282ac1a1381ee99ecf1190f9059c9ef41684e8afb3fea90db8ca150865b52d'
OLD = b'libonnxruntime.so\0'
NEW = b'libmoonshineor.so\0'

def main():
    ROOT.mkdir(parents=True, exist_ok=True)
    source = ROOT / 'moonshine-voice-0.1.6.aar'
    if not source.exists():
        part = source.with_suffix('.part')
        subprocess.run(['curl', '-fLsS', '--retry', '3', URL, '-o', str(part)], check=True)
        assert hashlib.sha256(part.read_bytes()).hexdigest() == SHA256
        part.replace(source)
    assert hashlib.sha256(source.read_bytes()).hexdigest() == SHA256
    assert len(OLD) == len(NEW)
    with zipfile.ZipFile(source) as src, zipfile.ZipFile(ROOT / 'moonshine-isolated-0.1.6.aar', 'w', zipfile.ZIP_DEFLATED) as dst:
        for item in src.infolist():
            data = src.read(item)
            if item.filename.endswith('.so'):
                if item.filename.endswith(('/libmoonshine.so', '/libonnxruntime.so')):
                    assert OLD in data, item.filename
                data = data.replace(OLD, NEW)
                item.filename = item.filename.replace('libonnxruntime.so', 'libmoonshineor.so')
            dst.writestr(item, data)
    print('Verified Moonshine 0.1.6; isolated ORT ready for -PvoiceMoonshine=true')

if __name__ == '__main__':
    main()
