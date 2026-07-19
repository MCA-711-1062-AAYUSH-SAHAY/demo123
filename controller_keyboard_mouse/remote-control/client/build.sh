#!/bin/sh
# Compiles the client into ./out
set -e
cd "$(dirname "$0")"
rm -rf out
mkdir -p out
javac -d out $(find src -name "*.java")
echo "Built -> $(pwd)/out"
