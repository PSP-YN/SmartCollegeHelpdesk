#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

if ! command -v javac >/dev/null 2>&1 || ! command -v java >/dev/null 2>&1; then
  echo "Install JDK 17 or newer first."
  exit 1
fi

rm -rf out
mkdir -p out
echo "Compiling all Java source files with Java 17..."
find src -name '*.java' -print0 | xargs -0 javac --release 17 -Xlint:all -Werror -encoding UTF-8 -d out
echo "Compilation successful."

if [[ "${1:-}" == "--test" ]]; then
  exec java -cp out helpdesk.Main --test
fi

exec java -cp out helpdesk.Main
