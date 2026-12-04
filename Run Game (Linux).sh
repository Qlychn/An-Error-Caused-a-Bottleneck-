#!/usr/bin/env bash
# Compile and run the libGDX game on Linux
set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

if ! command -v mvn &>/dev/null; then
    echo "Maven not found. Please install Maven."
    exit 1
fi

echo "Compiling..."
mvn -q -o compile

echo "Running game..."
mvn exec:java "-Dexec.mainClass=Main"
