#!/usr/bin/env bash
# Optional Linux launcher for environments where UNIX sockets are unavailable.
# Run at the repository root with JDK 21 and the prepared lab on PATH.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
tmp=$(mktemp -d)
export GRADLE_USER_HOME="${GRADLE_USER_HOME:-$HOME/.gradle}"
export DISPLAY=127.0.0.1:93 XAUTHORITY="$tmp/auth" LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null LP_NUM_THREADS=3
umask 077
touch "$XAUTHORITY"
xauth -i add "$DISPLAY" . "$(openssl rand -hex 16)"
Xorg :93 -nolisten unix -nolisten local -listen tcp -auth "$XAUTHORITY" -noreset -logfile "$tmp/X.log" >"$tmp/xorg.log" 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true' EXIT
sleep 1
kill -0 "$pid"
xdpyinfo >/dev/null
javac --add-exports=java.base/sun.nio.ch=ALL-UNNAMED -d "$tmp" "$here/InetOnly.java"
export JAVA_TOOL_OPTIONS="-Xbootclasspath/a:$tmp --add-exports=java.base/sun.nio.ch=ALL-UNNAMED -Djava.nio.channels.spi.SelectorProvider=InetOnly ${JAVA_TOOL_OPTIONS:-}"
echo "Display log $tmp/X.log"
"$@"
