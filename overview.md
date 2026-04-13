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

##### GraalVM Native Image (new) (very cool)

If you want improved binary performance (around ~30%, in our manual tests, with a long-running
program), we added a Gradle command (`nativeCompile`) that uses GraalVM to generate a native
executable. We ran through every single one of our tests and a few long-standing brute-force
algorithms, generating a `default.iprof` performance profile. When running the `nativeCompile`
command
in Gradle, you will utilize this generated `iprof` with the `PGO` option in GraalVM (profile guided
optimization) to build a faster binary. Requires GraalVM to be installed and is **NOT REQUIRED** at
all to run our program.

#### Using Docker / the Test Harness

Complete the following instructions from the project root directory (
`campiler`).
Ensure that you have Docker installed with the Docker Daemon running.

1. Build our Docker image using our custom `Dockerfile`:
   `docker build -t campiler-4120 .`
2. Run the image:
   `docker run -it -v <absolute path to shared folder>:/home/student/shared campiler-4120`
3. Ensure that the shared folder contains the compiler (this directory).
4. Enjoy your virtual experience (using the test harness)

To run the test harness from inside the Docker image, run from the **project
root**:

`./eth/eth -compilerpath . eth/tests/pa4/ethScript -v 9`

## Summary

Our compiler finally generates Intel 64 ASM, which means that we can end-to-end compile a program into assembly using
the dynamic-programming tiling algorithm showed in class. To that end, we also created a `Pattern` abstraction
to make our tiling system easy to write and extend. As recommended in the assignment description, we implement a basic, slow, spill-all register allocator. 
Finally, we combined it with a vanilla assembly emission. In addition to unit tests for tiling, emission, and pattern matching, we leveraged our
previously-written E2E tests to ensure that our compiler produces correct code.  

Finally, we added a few nice-to-haves to set us up for success in the next assignment: 
- SSA IR, in between lowering and assembly generation. Right now, we perform a round-trip to-from SSA with zero optimizations in between
- Dataflow Analysis framework (CFG, Dominators, Solver) for the litany of optimizations we covered in class

These do not affect code generation at the moment. 

## Specification

### Changes

Decided to 

## Design and Implementation

### Architecture

#### Full Compiler Pipeline

The full compiler pipeline is as follows:

- We run the Lexer, generating a list of tokens
- We run the Parser on the Lexer output, generating an AST
- We run the TypeChecker on the AST, generating a Typed AST
    - Optionally, run the following optimizations:
        - Constant-folding (AST-level)
        - Expression simplification ($A \land \top \to A$, $A \lor \bot \to A$, $x + 0 \to x$, etc.)
        - Statement
          simplification ($\texttt{it}(false) \to \emptyset$, $\texttt{while}(false) \to \emptyset$,
          etc.)
- We run the IR Generator to produce canonicalized IR:
    - Optionally, run the following optimizations:
        - Constant-folding (IR-level)
- We run a round-trip conversion from SSA into non-SSA canonicalized IR
- We tile the canonicalized IR into a list of `Instruction`s. 

#### Tiling Algorithm

Our `Tiler` takes in a canonicalized `IRCompUnit` and turns it into a map from function names to a `List<Expression>` (the assembly output).
It directly performs the dynamic programming algorithm described in lecture to pick the most optimal tiling of the functions. 

#### Tiles

Our list of tiles is defined in `Tiles.java`, where we define a `Tile` class that lets us modularly add tiles without worrying about the tiling algorithm or other concerns.
Each tile, in addition to the sequence of instructions, has an associated cost, function, and pattern.


#### Patterns

There were some inconsistencies between the Type Checker and the AST, which we realized when we
tried to debug a few errors. One of these errors was that we forgot to let the Typed AST allow
definitions and declarations, and standalone definitions. We fixed this in the new assignment,
requiring us to modify the type checking code slightly.

#### Compiler Pipeline

All compiler runs are orchestrated by `CompilerPipeline`, which is shared between `CliController`
and our test suite. `CliController` is responsible only for CLI-specific concerns — I/O,
resolving source paths, and wiring up the `StageListener` — while all compilation logic lives in
`CompilerPipeline`. The pipeline exposes a single entry point:

```java
public StageResult<IRCompUnit> compileStaged(
    String source, Stage targetStage, StageListener listener)
```

Modularizing the CLI allowed us to make the error handling more robust. Because of this, we no
longer throw ungraceful exceptions when things fail in unexpected places (a source of errors in
PA3). Now, whenever there is an error, it is handled much more gracefully.

We changed the compiler to only ever return the exit code 0. For some reason, the `eth` harness
tests fail when we use non-zero exit codes for errors. We don't know why this is the case, but to be
honest it is a small enough deal that we would rather just conform to the specification. It would be
nice if we could return non-zero exit codes.

#### IR Generation, IR Lowering, Basic Block Re-ordering

We generate MIR, lower to LIR, and perform basic block re-ordering exactly as given in the course
notes, with only a few caveats for array allocation (explained below). They are implemented as a
series of passes on the `IRNode` sealed interface record class hierarchy, which we converted from
the class in the given code. Each pass generates a new tree. There might be merit to turning this
into a visitor pattern, but I found the given approach a more elegant direct translation of the
formal specifications.

#### Array Allocation Strategy

For the most part, we follow the general lecture-given strategy for allocating arrays (-1 is length,
allocate all at a time, return base pointer, etc.). However, there is a snare in this strategy: if
we have an array of the form `arr: int[x][y][z]`, we need to initialize each of the positions to
arrays as well. We have to do this somewhat recursively through each level of $x, y, z$, etc. This
allocation strategy is quite involved, so we consolidated them into methods within the code (
`allocArray`, `allocSized`). `allocArray` is the typical array allocation, and `allocSized` has a
recursive call to support them. To know exactly what size to allocate, we had to modify the
`TypedASTNode` to thread through the size of a sized array (which we previously erased).

### Code design

#### Compiler Stage Chaining and Debug Emission

Passes through the compiler pipeline are chained monadically via `StageResult.flatMap`;
`determineTargetStage` maps CLI flag combinations to the furthest stage of the compiler which must
be run to achieve all specified output.

The central design decision is the Result monad pattern. Rather than scattering error checks, all
error interception and debug file emission is handled in a single `flatMap` implementation. This
keeps each stage a pure function from input to `Either<CompileError, Output>`, stopping on the first
failure but always flushing debug output for every stage that ran (whether it succeeded or failed).

### Programming

## Testing

### E2E Testing w/ Docker



### Unit Testing

Thankfully, a lot of the components for this assignment are individually unit-testable. We wrote comprehensive 
unit tests with good code coverage for the tiler, assembly emitter, tiling algorithm, register allocator, and pattern matcher. 
We also wrote unit tests for the non-required parts of the assignment: the  

## Work plan



## AI usage

We uploaded a list of commonly used assembly instructions and their profiling data to Claude Code, which Claude Code used to create and refine our tile set.
In particular, it did the menial work of adding the tiling costs manually from the massive CSV. 
Claude helped write us the test harness for Docker. It also wrote a lot of our unit tests for the tiler, assembly emitter, and more.  

## Known problems

To our knowledge, we don't have any problems with code generation. 
Not a lot of our tiles are heavily used, we noticed, but we think that a lot of this is because of  

## Comments

The PA3 feedback was late enough that the fix to the above issues (which were associated with PA3)
would have required a significant refactor in the type checker (see above) that we were not able to
complete in the time between receiving feedback and the PA4 due date.