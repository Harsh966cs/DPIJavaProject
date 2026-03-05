#!/bin/bash
# Build script for DPI Engine Java
# This script compiles and optionally runs the project

set -e

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SRC_DIR="$PROJECT_DIR/src/main/java"
BIN_DIR="$PROJECT_DIR/bin"

echo ""
echo "╔══════════════════════════════════════════════════════════╗"
echo "║         DPI Engine Java - Build Script                   ║"
echo "╚══════════════════════════════════════════════════════════╝"
echo ""

# Create directories
mkdir -p "$BIN_DIR"

echo "[1/3] Compiling Java files..."

# Compile all Java files
javac -d "$BIN_DIR" -sourcepath "$SRC_DIR" $(find "$SRC_DIR" -name "*.java")

echo "[1/3] ✓ Compilation successful"

echo ""
echo "[2/3] Build summary:"
CLASS_COUNT=$(find "$BIN_DIR" -name "*.class" | wc -l)
echo "      Compiled $CLASS_COUNT class files"

echo ""
echo "[3/3] Ready to run!"
echo ""
echo "Usage examples:"
echo ""
echo "Simple version:"
echo "  java -cp \"$BIN_DIR\" com.dpi.SimpleDPIMain input.pcap output.pcap"
echo ""
echo "Multi-threaded version:"
echo "  java -cp \"$BIN_DIR\" com.dpi.MultiThreadedDPIMain input.pcap output.pcap"
echo ""
echo "With blocking rules:"
echo "  java -cp \"$BIN_DIR\" com.dpi.SimpleDPIMain input.pcap output.pcap \\"
echo "    --block-app YOUTUBE --block-domain facebook"
echo ""

# Optional: Run if arguments provided
if [ $# -gt 0 ]; then
    echo "Running: java -cp \"$BIN_DIR\" $@"
    echo ""
    java -cp "$BIN_DIR" "$@"
fi
