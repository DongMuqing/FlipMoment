#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
R="${FLIPMOMENT_RUSTC:-$PWD/sdk/local/bin/rustc}"
compile(){
  local abi="$1" target="$2" lib="$3/lib/$1/libmoment.so"
  mkdir -p "$3/lib/$abi"
  "$R" --edition=2021 --target "$target" --crate-type cdylib -C linker=rust-lld -C linker-flavor=ld.lld -C panic=abort -C opt-level=3 -C strip=symbols -C link-args='--no-undefined -soname libmoment.so -z max-page-size=16384 -z noexecstack -Bsymbolic' rust/lib.rs -o "$lib"
  readelf --dyn-syms -W "$lib" | awk '/Java_cn_shike_flipmoment_Engine_step/{print;ok=1}END{exit !ok}'
  readelf -lW "$lib" | awk '/LOAD/{if($NF!="0x4000") exit 1}'
}
compile arm64-v8a aarch64-linux-android "$1"
compile armeabi-v7a armv7-linux-androideabi "$1"
compile x86_64 x86_64-linux-android "$1"
compile x86 i686-linux-android "$1"
