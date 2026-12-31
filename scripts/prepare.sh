#!/bin/bash
# Fetches the pinned TinyASR source and English model, then builds the engine for Android (arm64).
# Needs: git, rustup with target aarch64-linux-android, ANDROID_HOME with NDK 27.0.12077973.
set -euo pipefail
REV=c2e03f26442ab2e4b9e14c3919a85eede2f86d84
MODEL=en-ru-uk
cd "$(dirname "$0")/.."
SRC=third_party/tinyasr
if [ "$(git -C $SRC rev-parse HEAD 2>/dev/null || true)" != "$REV" ] || [ ! -f "$SRC/.git/HEAD" ]; then
  rm -rf $SRC && mkdir -p $SRC
  git -C $SRC init -q
  git -C $SRC remote add origin https://github.com/dkaraush/tinyasr.git
  git -C $SRC sparse-checkout set --no-cone /src/ /include/ /Cargo.toml /LICENSE /README.md "/models/$MODEL.tzf.gz" /models/silero_vad.onnx.gz
  git -C $SRC fetch -q --depth 1 --filter=blob:none origin $REV
  git -C $SRC checkout -q FETCH_HEAD
fi
mkdir -p app/src/main/assets app/src/main/cpp/prebuilt
gunzip -c $SRC/models/$MODEL.tzf.gz > app/src/main/assets/model.tzf
gunzip -c $SRC/models/silero_vad.onnx.gz > app/src/main/assets/vad.onnx
cp $SRC/LICENSE app/src/main/assets/tinyasr-LICENSE.txt
HOST=$(ls "$ANDROID_HOME/ndk/27.0.12077973/toolchains/llvm/prebuilt" | head -1)
BIN="$ANDROID_HOME/ndk/27.0.12077973/toolchains/llvm/prebuilt/$HOST/bin"
export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$BIN/aarch64-linux-android26-clang"
(cd $SRC && cargo build --release --features c-api --target aarch64-linux-android)
cp $SRC/target/aarch64-linux-android/release/libtinyasr.a app/src/main/cpp/prebuilt/
ls -la app/src/main/assets app/src/main/cpp/prebuilt
