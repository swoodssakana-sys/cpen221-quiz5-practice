#!/usr/bin/env bash
# Runs the hidden tests for one mock.
#   bash run.sh 1              test your code in mock1-*/src
#   bash run.sh 1 --solution   test the model solution instead
set -e
cd "$(dirname "$0")"
if [ -z "$1" ]; then
  echo "usage: bash run.sh <mock number 1-5> [--solution]"; exit 2
fi
dir=$(ls -d mock"$1"-* 2>/dev/null | head -1)
if [ -z "$dir" ]; then echo "no folder mock$1-*"; exit 2; fi
out="build/mock$1"
rm -rf "$out" && mkdir -p "$out/src"
cp "$dir"/src/*.java "$out/src/"
if [ "$2" = "--solution" ]; then
  cp "$dir"/solution/*.java "$out/src/"
  echo "(testing the model solution)"
fi
main=$(basename "$(ls "$dir"/solution/*.java | head -1)")
javac -encoding UTF-8 -d "$out/classes" -sourcepath "common:$out/src:$dir/tests" "$dir/tests/GradingTests.java"
java -cp "$out/classes" GradingTests "$out/src/$main"
