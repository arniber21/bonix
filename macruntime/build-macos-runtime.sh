#!/usr/bin/env bash
set -euo pipefail

DIR="$(cd "$(dirname "$0")" && pwd)"
CACHE_DIR="${ETA_MACOS_RUNTIME_CACHE_DIR:-$DIR/.build/macos-x86_64}"
JOBS="${ETA_RUNTIME_BUILD_JOBS:-4}"

have_artifacts() {
    [ -f "$CACHE_DIR/libeta.o" ] &&
        [ -f "$CACHE_DIR/curses.o" ] &&
        [ -f "$CACHE_DIR/libgc.a" ] &&
        [ -x "$CACHE_DIR/etafilt" ]
}

if have_artifacts; then
    printf '%s\n' "$CACHE_DIR"
    exit 0
fi

TMPDIR_ROOT="${TMPDIR:-/tmp}"
BUILD_ROOT="$(mktemp -d "$TMPDIR_ROOT/eta-runtime-build.XXXXXX")"
trap 'rm -rf "$BUILD_ROOT"' EXIT

tar -xzf "$DIR/deps/gc-7.6.4.tar.gz" -C "$BUILD_ROOT"
tar -xzf "$DIR/deps/libatomic_ops-7.6.2.tar.gz" -C "$BUILD_ROOT"
mv "$BUILD_ROOT/libatomic_ops-7.6.2" "$BUILD_ROOT/gc-7.6.4/libatomic_ops"

mkdir -p "$BUILD_ROOT/gc-build"
(
    cd "$BUILD_ROOT/gc-build"
    CC='clang -arch x86_64' ../gc-7.6.4/configure --disable-shared --enable-static
    make -j"$JOBS"
)

STAGE_DIR="$CACHE_DIR.tmp.$$"
rm -rf "$STAGE_DIR"
mkdir -p "$STAGE_DIR"

GC_BUILD_DIR="$BUILD_ROOT/gc-build"
GC_SRC_DIR="$BUILD_ROOT/gc-7.6.4"

clang -arch x86_64 \
    -I "$DIR/libeta" \
    -I "$GC_BUILD_DIR/include" \
    -I "$GC_SRC_DIR/include" \
    -c "$DIR/libeta/libeta.c" \
    -o "$STAGE_DIR/libeta.o"

clang -arch x86_64 \
    -I "$DIR/libeta" \
    -I "$GC_BUILD_DIR/include" \
    -I "$GC_SRC_DIR/include" \
    -c "$DIR/libeta/curses.c" \
    -o "$STAGE_DIR/curses.o"

cp "$GC_BUILD_DIR/.libs/libgc.a" "$STAGE_DIR/libgc.a"
clang "$DIR/demangle/demangle.c" -o "$STAGE_DIR/etafilt"

rm -rf "$CACHE_DIR"
mv "$STAGE_DIR" "$CACHE_DIR"

printf '%s\n' "$CACHE_DIR"
