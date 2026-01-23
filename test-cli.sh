#!/bin/bash
# CLI Testing Script for Bonix Compiler
# This script demonstrates various CLI options and verifies they work

set -e  # Exit on error

echo "================================================"
echo "Bonix Compiler CLI Test Suite"
echo "================================================"
echo ""

# Colors for output
GREEN='\033[0;32m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Test 1: Help option
echo -e "${BLUE}Test 1: Testing --help option${NC}"
./gradlew run --args="--help" --quiet
echo -e "${GREEN}✓ Help test passed${NC}"
echo ""

# Test 2: Version option
echo -e "${BLUE}Test 2: Testing --version option${NC}"
./gradlew run --args="--version" --quiet
echo -e "${GREEN}✓ Version test passed${NC}"
echo ""

# Test 3: Single source file
echo -e "${BLUE}Test 3: Testing with single source file${NC}"
./gradlew run --args="src/test/resources/examples/hello.eta" --quiet
echo -e "${GREEN}✓ Single file test passed${NC}"
echo ""

# Test 4: Lex-only mode
echo -e "${BLUE}Test 4: Testing --lex flag${NC}"
./gradlew run --args="--lex src/test/resources/examples/hello.eta" --quiet
echo -e "${GREEN}✓ Lex-only test passed${NC}"
echo ""

# Test 5: Verbose mode
echo -e "${BLUE}Test 5: Testing verbose mode${NC}"
./gradlew run --args="-v src/test/resources/examples/fibonacci.eta" --quiet
echo -e "${GREEN}✓ Verbose test passed${NC}"
echo ""

# Test 6: Multiple files
echo -e "${BLUE}Test 6: Testing multiple source files${NC}"
./gradlew run --args="src/test/resources/examples/hello.eta src/test/resources/examples/arrays.eta" --quiet
echo -e "${GREEN}✓ Multiple files test passed${NC}"
echo ""

# Test 7: Diagnostic directory
echo -e "${BLUE}Test 7: Testing diagnostic directory option${NC}"
mkdir -p build/diagnostics
./gradlew run --args="-D build/diagnostics src/test/resources/examples/hello.eta" --quiet
echo -e "${GREEN}✓ Diagnostic directory test passed${NC}"
echo ""

# Test 8: Optimization levels
echo -e "${BLUE}Test 8: Testing optimization levels${NC}"
for level in 0 1 2 3; do
    echo "  Testing -O $level"
    ./gradlew run --args="-O $level src/test/resources/examples/hello.eta" --quiet
done
echo -e "${GREEN}✓ Optimization level tests passed${NC}"
echo ""

# Test 9: Combined options
echo -e "${BLUE}Test 9: Testing combined options${NC}"
./gradlew run --args="--lex -v -O 2 -D build/diagnostics src/test/resources/examples/unicode.eta" --quiet
echo -e "${GREEN}✓ Combined options test passed${NC}"
echo ""

echo "================================================"
echo -e "${GREEN}All CLI tests passed! ✓${NC}"
echo "================================================"
