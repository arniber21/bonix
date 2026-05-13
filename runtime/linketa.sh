#!/usr/bin/env bash
#
# This is a very simple script that uses the system toolchain to link in a
# given .s file to the Eta runtime library, and uses etafilt to help decode
# error messages when a native filter is available.
#
# Use this like ./linketa.sh -o binary foo.s
#
set -euo pipefail

DIR="$(cd "$(dirname "$0")" && pwd)"
OS="$(uname)"

emit_linker_output() {
    local stderr_file="$1"
    local filter_bin="$2"

    if [ ! -s "$stderr_file" ]; then
        return
    fi

    if [ -x "$filter_bin" ]; then
        if ! "$filter_bin" <"$stderr_file" >&2; then
            cat "$stderr_file" >&2
        fi
    else
        cat "$stderr_file" >&2
    fi
}

run_link() {
    local filter_bin="$1"
    shift

    local stderr_file
    stderr_file="$(mktemp "${TMPDIR:-/tmp}/linketa.XXXXXX")"
    trap 'rm -f "$stderr_file"' EXIT

    set +e
    "$@" 2>"$stderr_file"
    local status=$?
    set -e

    emit_linker_output "$stderr_file" "$filter_bin"
    rm -f "$stderr_file"
    trap - EXIT
    exit "$status"
}

if [ "$OS" = "Darwin" ]; then
    BUILD_DIR="$("$DIR/build-macos-runtime.sh")"
    run_link "$BUILD_DIR/etafilt" \
        clang -arch x86_64 "$@" \
        "$BUILD_DIR/libeta.o" \
        "$BUILD_DIR/curses.o" \
        "$BUILD_DIR/libgc.a" \
        -lncurses -lpthread
else
    ABI_FLAG="$("$DIR/platform-flags.sh")"
    run_link "$DIR/etafilt" \
        gcc $ABI_FLAG "$@" -L"$DIR" -L"$DIR/ncurses-6.3/lib" -leta -lncurses -lpthread
fi
