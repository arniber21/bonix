# Programming Assignment 5 - Assembly Code Generation

## Metadata

Authors: Arnab Ghosh (ag2583), Adam Hoskin (amh445), Cam Mazzacane (clm357),
Shawn Zou (sz684).

### Tech Stack

- Language: Java 25
- Build Tool: Gradle
- Containerization: Docker
- Lexer Generator: JFlex
- CLI Library: PicoCLI

### Running the Program:

#### Using Gradle (preferred)

On your local machine, ensure you have installed the **Java 25** runtime. Then,
in our directory,
run the
`./etac-build` script (which just runs the `./gradlew installDist` command).
Then, you can run the
compiler using
`./etac`, which is copied from `/build/install/etac/bin/etac`.
You need to use the `linketa` script to actually run the generated programs.
For this reason, using the test harness might be a good idea.

## Summary

Our compiler finally generates Intel 64 ASM, which means that we can end-to-end
compile a program into assembly using
the dynamic-programming tiling algorithm shown in class. To that end, we also
created a `Pattern` abstraction
to make our tiling system easy to write and extend. As recommended in the
assignment description, we implement a basic, slow, spill-all register
allocator.
Finally, we combined it with a vanilla assembly emission. In addition to unit
tests for tiling, emission, and pattern matching, we leveraged our
previously-written E2E tests to ensure that our compiler produces correct code.

Finally, we added a few nice-to-haves to set us up for success in the next
assignment. These components are not related to this assignment:

- SSA IR, in between lowering and assembly generation. Right now, we perform a
  round-trip to and from SSA with zero optimizations in between
- Dataflow Analysis framework (CFG, Dominators, Solver) for the litany of
  optimizations we covered in class.

These do not affect code generation at the moment.

## Specification

### Changes

- We are only going to target Linux as a platform.
- Since we have a spill-all allocator, we don't actually touch any of the
  callee-saved registers. That means that we don't do any saving or restoring
  for callee-saved registers,
  since we don't have to. We will fix this when we have a real register
  allocator.
- We have dynamic frames in our register allocator. Static frames are easier to
  work with but would have required us to make a pre-pass to compute the frame
  layout (since we are
  spilling everything to the stack). Since the focus was making an inefficient
  but correct register allocator, we thought it was acceptable. For our real
  register allocator, we
  will use static layouts.
- We are not considering strength reduction tiles as optimizations, per Prof.
  Myers.

- `arr[f()] = g()` evaluates `f()` first, then `g()`
- `a, a = 2, 3` (assuming a declared before) is valid, since there's nothing against it.
  `a` is assigned `3` at the end of this statement.
- `i, arr[i] = f(), g()` uses the original value of `i` in `arr[i]`
- `a:int[], b:int[] = {1, 2, 3}, length(a)` is not allowed, since `a` is not defined
- `a:int[] = {1, 2, 3}; a, b:int = {1, 0}, length(a)` results in `b` getting `3` at the end

### Previous Assignment Bugs

We fixed a few problems from PA4:

- Swap did not get translated properly because of how we handled temporaries
  during IR generation (e.g. `x, y = y, x` requires `x` and `y` to be moved
  into a temporary first before we do the assignment). We added the
  requisite temporaries to enable the intended behavior.
- We did not mangle function names nor use mangled function names in
  CALL_STMT previously; now, that has been fixed.
- We ensured that the function is run for side effects with
  expressions of the form `_ = f(x)`

## Design and Implementation

### Architecture

#### Full Compiler Pipeline

The full compiler pipeline is as follows:

- We run the Lexer, generating a list of tokens
- We run the Parser on the Lexer output, generating an AST
- We run the TypeChecker on the AST, generating a Typed AST
    - Optionally, run the following optimizations:
        - Constant-folding (AST-level)
        - Expression
          simplification ($A \land \top \to A$, $A \lor \bot \to A$, $x + 0 \to x$,
          etc.)
        - Statement
          simplification ($\texttt{if}(false) \to \emptyset$, $\texttt{while}(false) \to \emptyset$,
          etc.)
- We run the IR Generator to produce canonicalized IR:
    - Optionally, run the following optimizations:
        - Constant-folding (IR-level)
- We run a round-trip conversion from SSA into non-SSA canonicalized IR
- We tile the canonicalized IR into a map from functions to lists of
  `Instruction`s.
- The ASM emitter takes the map and turns it into working Intel assembly

#### Tiling Algorithm

Our `Tiler` takes in a canonicalized `IRCompUnit` and turns it into a map from
function names to a `List<Instruction>` (the assembly output).
It directly performs the dynamic programming algorithm described in lecture to
pick the most optimal tiling of the functions. This ensures that the
lowest cost tiling arrangement is selected while keeping the tiling process
algorithmically efficient. When a pattern returns a match, we
extract the returned holes and recursively tile them.

#### Tiles

Our list of tiles is defined in `Tiles.java`, where we define a `Tile` class
that lets us modularly add tiles without worrying about the tiling algorithm or
other concerns.
Each tile, in addition to the sequence of instructions, has an associated cost,
function, and pattern.
Tiles are roughly split into categories:

- Leaves (values, temporaries)
- Arithmetic / logical operations
- Loads, moves, and stores
- Addressing-mode and LEA tiles
- Control-flow tiles
- Call / return tiles
- Sequence tiles for multi-statement patterns such as swaps

#### Patterns

We developed a "Pattern" abstraction to help the Tiler match on specific
tiles. That makes each tile easier to write as well as separate the logic of
what matches what from the tile itself. It is entirely contained in the
`Pattern` interface, which uses a sealed record class hierarchy. The basic
idea is to return a `Maybe.Some` with a list of hole subexpressions in
left-to-right order if it is correct, or a `Maybe.None` if the pattern does not
match. This lets us describe tiles in a declarative way: the pattern states
what IR shape must be present, and the tile emitter states how to turn the
matched IR node plus the recursively tiled holes into concrete x86
instructions. We also extended the pattern language with sequence matching and
temporary binding / reference patterns so that multi-statement idioms can still
fit inside the same abstraction rather than requiring ad hoc checks in the
tiler.

#### ABI / Calling Convention

We conform to the System V ABI and calling convention, which primarily
concerns function invocation. We target Linux.

Function-call lowering is handled in the tiler. The first six logical arguments
are moved into `rdi`, `rsi`, `rdx`, `rcx`, `r8`, and `r9`, and any remaining
arguments are pushed right-to-left onto the stack. We also maintain stack
alignment before a call by adding an extra 8-byte pad when the number of stack
arguments is odd. After the call, the tiler emits the corresponding stack
cleanup.

Return values follow the calling convention used throughout the course
infrastructure: the first return value is placed in `rax`, the second in `rdx`,
and any remaining return values are written through a hidden pointer passed by
the caller. Concretely, if a function returns more than two values, the caller
allocates a return buffer on the stack, passes its address as an extra leading
argument, and then reads the additional return values back into `_RV3`, `_RV4`,
etc. after the call.

Our spill-all allocator avoids having to restore callee-saved registers by only
using caller-saved scratch registers (`rax`, `r10`, `r11`) for rewriting instructions, while the
other ABI-defined registers are used only at call / return boundaries exactly as
required by the calling convention. As a result, we do not need explicit
callee-saved save/restore logic in this assignment.

#### Register Allocation

The Spill-All Register Allocator allocates registers in the most
conservative way possible: it pushes everything onto the stack whenever a
new location is needed. The allocator runs in two phases.

First, it scans the function and assigns every temporary a unique stack slot in
a `LinkedHashMap`, including temporaries that appear nested inside memory
operands. The resulting frame size is `8 * (#temps)`, rounded up to a multiple
of 16 to preserve ABI stack alignment.

Second, it rewrites every instruction so that no abstract temporaries remain.
Temps used as normal operands are loaded from their stack slots into scratch
registers before the rewritten instruction executes, and temps that are defined
are stored back afterward. For memory operands, any temporary base or index is
first loaded into a scratch register so that effective addresses are still valid
x86 memory operands. The allocator uses three scratch registers for this
materialization process: `rax`, `r10`, and `r11`.

`mov` instructions require a bit of special handling. Because x86 does not allow
arbitrary memory-to-memory moves, and because storing labels or 64-bit
immediates directly into memory is restricted, the allocator routes those cases
through a scratch register first. This keeps the allocator simple and guarantees
that the final instruction stream contains only legal x86-64 operands.

This allocator is intentionally inefficient, but it is straightforward to reason
about: every compiler temporary has a stable home on the stack, and scratch
registers are used only transiently while executing one rewritten instruction at
a time. Unfortunately, it makes the generated assembly ridiculously unreadable.

#### Assembly Emitter

First, our emitter specifies to the assembler that we are using Intel syntax
for the generated assembly. We use the `.text` modifier to alert that we
are entering the code section of the program. It then emits each function with
its `.globl` declaration, label, and standard prologue.

We emit the body instructions relatively straightforwardly. After all functions
are emitted, the emitter appends a `.data` section for any
IR data blocks, aligning each block to 8 bytes and emitting each payload entry
with `.quad`. This separation keeps the tiler and allocator focused only on
instructions while the emitter handles final assembly syntax concerns.

#### Compiler Pipeline

We added code generation to the `CompilerPipeline` by writing a function that
took in the `IRCompUnit` and generated a String of the produced assembly.
First, we tile the canonical IR; then, we perform register allocation; finally,
we emit the assembly. This fits really nicely into the `CompilerPipeline`
abstraction we developed in the previous assignment.

## Testing

### E2E Testing w/ Docker

Because we had to run the `linketa` script to actually run compiled Eta
programs, we decided to use Claude Code to write a test harness that leverages
the "tagging" features of
JUnit to run our end-to-end tests through the provided Docker VM directly in
JUnit. These end-to-end test cases are exactly the test cases from the previous
assignment that were
tested using IR simulation, since they are compatible. The test harness runs
each of the generated assembly programs through `linketa` and ensures the output
matches the expected.
You need to install Docker to run these tests. **IMPORTANT:** to run these
tests, you can't just use the run all tests menu. You have to go to
`AsmDockerEndToEndCliTest` and
run it with the proper tag (which should pop up in a menu when you try to run it
from the file). You can also just use your own test harness.

### Unit Testing

Thankfully, a lot of the components for this assignment are individually
unit-testable. We wrote comprehensive
unit tests with good code coverage for the tiler, assembly emitter, tiling
algorithm, register allocator, and pattern matcher. They are located in the
`backend` package in the test directory.

We also wrote unit tests for the SSA conversion and de-conversion. I haven't
written unit tests for the Dataflow Analysis solver yet since it is not a part
of this assignment
and effort was better spent strengthening the testing for this assignment.

For PA5 specifically, we focused on edge cases that are difficult to validate
through end-to-end testing alone: addressing-mode folding, calls with many
arguments, multi-return lowering, branch lowering, stack cleanup and alignment,
spill-all rewriting of memory operands, and final formatting of tricky assembly
constructs such as `lea`, `setcc`, and indexed memory references.

## Work plan

We approached the assignment (using pair programming) in parallel around the main PA5 subsystems and
then
iterated once they were integrated:

- First, we got end-to-end assembly emission working at all by connecting
  tiling, register allocation, and final emission inside the compiler
  pipeline. We used a basic tiler before implementing a DP tiler.
- In parallel, we built out the tile catalogue and the pattern abstraction so
  that new instruction-selection cases could be added modularly.
- Once the backend could emit runnable programs, we strengthened the spill-all
  allocator and ABI handling so that calls, returns, and stack management were
  correct.
- Finally, we spent a large amount of time on testing, especially targeted unit
  tests for instruction selection and Docker-backed end-to-end tests for
  assembled binaries.

## AI usage

We uploaded a list of commonly used assembly instructions and their profiling
data to Claude Code, which Claude Code used to create and refine our tile set.
In particular, it did the menial work of adding the tiling costs manually from
the massive CSV.
Claude helped write us the test harness for Docker. It also wrote a lot of our
unit tests for the tiler, assembly emitter, and more.
A strategy we found was to run code coverage tools on our codebase, and ask
Claude to write unit tests that filled in the missing line coverage where it was
sufficiently
important (since a lot of the lines not covered are things that you don't really
need to be covered).

## Known problems

To our knowledge, we don't have any problems with code generation.
Some tiles are not heavily used, we noticed, but we think that a lot of this is
because we are performing zero optimizations. We think that unlocking
optimizations will allow
for much more beautiful generated assembly. Also, the spill-all register
allocator makes the assembly very annoying to read.

## Comments

It is super cool to finally see our compiler emit assembly. One of the programs,
`algo_enigma.eta`, took over 500 seconds on the IR interpreter normally and over
300 seconds on a
GraalVM native compiled image with profile guided optimization (which advantages
long-running programs). The generated assembly took three seconds; we think that
once we
perform real register allocation, we can start to match the performance of
languages like C for small programs. We are very excited to start performing
some optimizations. 
