# Hex Android speech engine

Vendored from anomalyco/hex commit 04faf10dccfb654d90d9fca7d1f9e8c84afe3155.
MIT; see LICENSE. Native wrapper and Whisper patches are unchanged. CMake omits
the separate experimental Parakeet target. Whisper source and hash are pinned
in CMakeLists.txt. JNI names remain in the original ly.anoma.hex.speech package.
This is Hex Android’s default Whisper small Q5_1 decoding path, not its desktop
Parakeet engine or its optional text-rewriting pipeline.
