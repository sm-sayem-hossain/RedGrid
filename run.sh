#!/bin/zsh
# Build & run RedGrid from the project root.
cd "$(dirname "$0")"
rm -rf out
mkdir -p out
javac -encoding UTF-8 -d out $(find src -name '*.java') || exit 1
java -Dfile.encoding=UTF-8 -cp out redgrid.Main
