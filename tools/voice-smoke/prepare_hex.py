#!/usr/bin/env python3
"""Build Hex's pinned Android Whisper engine in isolation from llama.cpp's ggml."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
root = Path(__file__).resolve().parents[2]
p = argparse.ArgumentParser(description=__doc__)
p.add_argument('--sdk', default=os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT'))
a = p.parse_args()
if not a.sdk:
    props = (root / 'local.properties').read_text().splitlines()
    a.sdk = next(line.split('=', 1)[1] for line in props if line.startswith('sdk.dir='))
sdk = Path(a.sdk)
cmake = sdk / 'cmake/4.1.2/bin/cmake'
ndk = sdk / 'ndk/29.0.14206865'
build = root / 'build/voice-hex/native'
subprocess.run([str(cmake), '-S', str(root / 'third_party/hex-speech'), '-B', str(build), '-G', 'Ninja',
    '-DCMAKE_MAKE_PROGRAM=' + str(sdk / 'cmake/4.1.2/bin/ninja'),
    '-DCMAKE_TOOLCHAIN_FILE=' + str(ndk / 'build/cmake/android.toolchain.cmake'),
    '-DANDROID_ABI=arm64-v8a', '-DANDROID_PLATFORM=android-26', '-DANDROID_STL=c++_static',
    '-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON', '-DCMAKE_BUILD_TYPE=Release'], check=True)
subprocess.run([str(cmake), '--build', str(build), '--target', 'hexspeech', '-j4'], check=True)
out = root / 'build/voice-hex/jniLibs/arm64-v8a'
out.mkdir(parents=True, exist_ok=True)
shutil.copyfile(build / 'libhexspeech.so', out / 'libhexspeech.so')
print('Ready for -PvoiceHex=true')
