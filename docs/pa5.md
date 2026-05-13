# Programming Assignment 5 - Assembly Code Generation

## Metadata

Authors: Arnab Ghosh (ag2583), Adam Hoskin (amh445), Cam Mazzacane (clm357),
Shawn Zou (sz684).

### Tech Stack:

- Language: Java 25 (Java is a general-purpose programming language)
- Build Tool: Gradle (Gradle is a build automation tool for software projects)
- Containerization: Docker (Docker is a tool that packages software for
  consistent deployment)
- Lexer Generator: JFlex (JFlex generates lexical analyzers, or lexers, for
  Java)
- CLI Library: PicoCLI (PicoCLI is a library for creating command-line interface
  applications in Java)

### Running the Program:

#### Using Gradle (preferred)

On your local machine, ensure Java 25 is installed. In our directory, run the
./etac-build script. This script runs ./gradlew installDist. Afterward, you can
run the compiler using ./etac. This binary is copied from
/build/install/etac/bin/etac. To run the generated programs, use the linketa
script. Using the test harness is also recommended.

## Summary

Our compiler now generates Intel 64 ASM. We can compile a program into assembly
end-to-end using the dynamic-programming tiling algorithm from class. To support
this, we created a Pattern abstraction. This makes the tiling system easy to
write and extend. As recommended, we implemented a basic, slow, spill-all
register allocator. We combined this with a standard assembly emitter. We used
unit tests for tiling, emission, and pattern matching. We also leveraged prior
E2E tests to verify the correctness of our compiler.

Additionally, to prepare for the next assignment, we included a few enhancements
beyond the current requirements. These components are not part of this
assignment:

- SSA IR sits between lowering and assembly generation. At this stage, we do a
  round-trip to and from SSA with zero optimizations in between.
- We created a Dataflow Analysis framework. It includes constructing the Control
  Flow Graph (CFG), performing dominator analysis, and implementing a solver.
  These tools are for code optimizations discussed in class.

These do not affect code generation at the moment.

## Specification

### Changes

- We will only target Linux as a platform.
- Since we have a spill-all allocator, we don't actually touch any of the
  callee-saved registers. That means that we don't do any saving or restoring
  for callee-saved registers, since we don't have to. We will fix this when we
  have a real register allocator.
- We use dynamic frames in our register allocator. Static frames are easier to
  work with, but would require a pre-pass to compute the frame layout. This is
  because we spill everything to the stack. We focused on making an inefficient
  but correct allocator and accepted this tradeoff. For our real register
  allocator, we will use static layouts.
- We are not considering strength reduction tiles as optimizations, per Prof.
  Myers.
- `arr[f()] = g()` evaluates `f()` first, then `g()`
- `a, a = 2, 3` (assuming a declared before) is valid, since there's nothing
  against it.
  `a` is assigned `3` at the end of this statement.
- `i, arr[i] = f(), g()` uses the original value of `i` in `arr[i]`
- `a:int[], b:int[] = {1, 2, 3}, length(a)` is not allowed, since `a` is not
  defined
- `a:int[] = {1, 2, 3}; a, b:int = {1, 0}, length(a)` results in `b` getting `3`
  at the end

### Previous Assignment Bugs

We fixed a few problems from PA4:

- Swap did not get translated properly. That was due to how we handled
  temporaries during IR generation. For instance, x, y = y, x needs x and y to
  move into a temporary first before assignment. We added the required
  temporaries to get the intended behavior.
- We did not mangle function names nor use mangled function names in CALL_STMT
  previously; now, that has been fixed.
- We ensured that the function is run for side effects with expressions of the
  form _ = f(x)

## Design and Implementation

### Architecture

#### Full Compiler Pipeline

The full compiler pipeline is as follows:

- We run the Lexer to generate a list of tokens. We run the Parser on the Lexer
  output and generate an AST. We run the TypeChecker on the AST to generate a
  Typed AST. Optionally, run the following optimizations:
    - Constant-folding (AST-level), expression simplification
    - Statement simplification
- We run the IR Generator to produce canonicalized IR. At the IR level, we can
  optionally perform constant folding. We perform a round-trip between SSA and
  non-SSA canonicalized IR. We tile the canonicalized IR into a map from
  functions to lists of Instructions.
- The ASM emitter takes the map and generates working Intel assembly.

### Tiles

Our tiles are defined in Tiles.java. We use a Tile class that lets us add tiles
modularly, without needing to handle the tiling algorithm or other concerns.
Each tile has instructions, an optimization cost, an execution function, and a
match pattern. Tile types include: Leaves (literal values, intermediate results,
or temporary variables); arithmetic or logical operation tiles; load, store, or
move tiles; address calculation (LEA) tiles; control-flow tiles; call/return
tiles; and sequence tiles for multi-statement patterns (such as swaps).

- Arithmetic / logical operations
- Loads, moves, and stores.
- Addressing-mode and LEA tiles
- Control-flow tiles
- Call / return tiles
- Sequence tiles for multi-statement patterns such as swaps

### Patterns

We developed a 'Pattern' abstraction to help the Tiler match code shapes to
tiles. This abstraction separates matching IR nodes from the generation of
instructions. It is part of the Pattern interface, which uses a hierarchy of
sealed record classes. The pattern returns a value of type Maybe. If matched, it
gives Some, which includes a list of subexpressions (holes) in left-to-right
order. If not matched, it gives a None. This lets us describe tiles
declaratively. The pattern specifies which IR shapes to match, and the tile
emitter explains how to generate x86 instructions for that pattern and its
recursively tiled holes. We also extended our pattern language to support
sequence matching for multi-statement idioms. We added empirical
binding/reference patterns, so complex cases remain in the same abstraction and
avoid ad hoc checks.

### Tiling Algorithm

Our `Tiler` takes in a canonicalized `IRCompUnit` and turns it into a map from
function names to a `List<Instruction>` (the assembly output). It directly
performs the dynamic programming algorithm described in lecture to pick the most
optimal tiling of the functions. This ensures that the lowest cost tiling
arrangement is selected while keeping the tiling process algorithmically
efficient. When a pattern returns a match, we extract the returned holes and
recursively tile them.

### ABI / Calling Convention

We follow the System V Application Binary Interface (ABI) and its calling
convention. This set of rules determines how functions are called, how arguments
and return values are passed, and how the stack is managed. Our generated code
is specifically targeted for Linux systems.

Function-call lowering is handled in the tiler. The first six logical arguments
are moved into rdi, rsi, rdx, rcx, r8, and r9. These are CPU registers used to
pass function arguments under the System V ABI. Any remaining arguments are
pushed onto the stack from right to left. We maintain stack alignment before a
call. If the number of stack arguments is odd, we add an extra 8-byte pad. After
the call, the tiler emits the epilogue.

Return values use the course calling convention. The first return value is
placed in rax. The second return value is placed in rdx. Other return values use
a pointer passed by the caller. If a function returns more than two values, the
caller allocates a return buffer on the stack, passes its address, and reads the
remaining return values into _RV3, _RV4, etc. after the call.

Our spill-all allocator avoids restoring callee-saved registers. It only uses
caller-saved scratch registers: rax, r10, and r11 to rewrite instructions. The
other ABI-defined registers are only used at call or return boundaries. They are
used as required by the calling convention. As a result, we do not need
callee-saved save/restore logic in this assignment.

### Register Allocation

The Spill-All Register Allocator assigns registers in the most conservative way
possible: whenever a new location for a temporary variable is needed, it pushes
the value onto the stack. The allocator operates in two phases.

First, it scans the function and assigns each temporary a unique stack slot in a
LinkedHashMap. This includes temporaries inside memory operands. The final frame
size is 8 times the number of temporaries, rounded up to the next multiple of 16
for ABI stack alignment.

Next, the allocator rewrites every instruction. No abstract temporaries remain
afterward. Temps used as operands are loaded from stack slots into scratch
registers before execution. Temps that are defined are stored afterward. For
memory operands, base or index temporaries are first loaded into a scratch
register. This ensures effective addresses are valid x86 operands. The allocator
uses rax, r10, and r11 as scratch registers for this process.

MOV instructions require special handling. x86 does not allow arbitrary
memory-to-memory moves. Storing labels or 64-bit immediates directly into memory
is also restricted. The allocator routes such cases through a scratch register.
This keeps the allocator simple and the final instruction stream legal.

This allocator is intentionally inefficient but easy to reason about. Every
compiler temporary has a stable stack location. Scratch registers are used only
for single-instruction execution. This makes the generated assembly harder to
read.

### Assembly Emitter

First, our emitter tells the assembler to use Intel syntax. We use the .text
modifier to enter the code section. Each function emitted by the emitter
includes a .globl declaration, a label, and a standard prologue.

We emit the body instructions straightforwardly. After emitting all functions,
the emitter adds a .data section for IR data blocks. Each block is aligned to 8
bytes. Each payload entry is emitted with .quad. This separation lets the tiler
and allocator focus on instructions. The emitter handles the final assembly
syntax.

We added code generation to the CompilerPipeline by writing a function that took
in the IRCompUnit and generated a String of the produced assembly. First, we
tile the canonical IR; then, we perform register allocation; finally, we emit
the assembly. This fits really nicely into the CompilerPipeline abstraction we
developed in the previous assignment.

## Testing

### E2E Testing w/ Docker

Because we had to run the linketa script to actually run the compiled Eta
programs, we decided to use Claude Code to write a test harness that leverages
the "tagging" features of JUnit to run our end-to-end tests through the provided
Docker VM directly in JUnit. These end-to-end test cases are exactly the test
cases from the previous assignment that were tested using IR simulation, since
they are compatible. The test harness runs each of the generated assembly
programs through linketa and ensures the output matches the expected. You need
to install Docker to run these tests. IMPORTANT: To run these tests, you can't
just use the run all tests menu. You have to go to AsmDockerEndToEndCliTest and
run it with the proper tag (which should pop up in a menu when you try to run it
from the file). You can also just use your own test harness.

### Unit Testing

Thankfully, a lot of the components for this assignment are individually
unit-testable. We wrote comprehensive unit tests with good code coverage for the
tiler, assembly emitter, tiling algorithm, register allocator, and pattern
matcher. They are located in the backend package in the test directory.

We also wrote unit tests for the SSA conversion and de-conversion. We haven't
written unit tests for the Dataflow Analysis solver yet, since it is not a part
of this assignment. The effort would have been better spent strengthening the
testing for this assignment.

For PA5 specifically, we focused on edge cases that are difficult to validate
through end-to-end testing alone: addressing-mode folding, calls with many
arguments, multi-return lowering, branch lowering, stack cleanup, and alignment,
spill-all rewriting of memory operands, and final formatting of tricky assembly
constructs such as lea, setcc, and indexed memory references.

## Work plan

We approached the assignment in parallel around the main PA5 subsystems and then
iterated once they were integrated:

- First, we got end-to-end assembly emission working at all by connecting
  tiling, register allocation, and final emission inside the compiler pipeline.
  We used a basic tiler before implementing a DP tiler.
- In parallel, we built out the tile catalog and the pattern abstraction so that
  new instruction-selection cases could be added modularly.
- Once the backend could emit runnable programs, we strengthened the spill-all
  allocator and ABI handling so that calls, returns, and stack management were
  correct.
- Finally, we spent a large amount of time on testing, especially the targeted
  unit tests for instruction selection and Docker-backed end-to-end tests for
  assembled binaries.

Work was done through pair-programming, so everyone contributed to the project!

## AI usage

We uploaded a list of commonly used assembly instructions and their profiling
data to Claude Code, which Claude Code used to create and refine our tile set.
In particular, it did the menial work of adding the tiling costs manually from
the massive CSV. Claude helped write the test harness for Docker. It also wrote
a lot of our unit tests for the tiler, assembly emitter, and more. A strategy we
found was to run code coverage tools on our codebase, and ask Claude to write
unit tests that filled in the missing line coverage where it was sufficiently
important (since a lot of the lines not covered are things that you don't really
need to be covered).
In particular, it helped find a lot of the edge cases that we would not have
normally found because it was specifically trying to optimize for the
missing lines not covered.

Claude was also very helpful in helping design some abstractions (like the
Pattern system we used), and debug the generated assembly.

## Known problems

To our knowledge, we don't have any problems with code generation. Some tiles
are not heavily used, we noticed, but we think that a lot of this is because we
are performing zero optimizations. We think that unlocking optimizations will
allow for much more beautiful generated assembly. Also, the spill-all register
allocator makes the assembly very annoying to read.

## Comments

It is super cool to finally see our compiler emit assembly. One of the programs,
algo_enigma.eta took over 500 seconds on the IR interpreter and over 300 seconds
on a GraalVM native-compiled image with profile-guided optimization (which
benefits long-running programs). The generated assembly took 3 seconds; we think
that once we perform real register allocation, we can match the performance of
languages like C for small programs. We are very excited to start performing
some optimizations.
